package io.movei

import android.app.Application
import java.io.File
import android.graphics.BitmapFactory
import android.net.Uri
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject

data class OnlineState(val linked:Boolean=false,val busy:Boolean=false,val message:Int=0,
                       val done:Int=0,val saved:Int=0,val review:Int=0,val matches:List<Candidate> = emptyList(),
                       val searched:Lookup?=null,val current:String="")

data class Card(val item:Metadata,val data:JSONObject) {
    val series get()=data.optBoolean("tv")
    val title get()=data.optString("title")
    val key get()=item.root to item.docId
}
val LocalVideo.key get()=root to docId

class MetadataModel(app:Application,private val dao:LibraryDao,private val scope:CoroutineScope) {
    private val resolver=app.contentResolver
    private val prefs=app.getSharedPreferences("scraping",0)
    private val active=MutableStateFlow(prefs.getStringSet("auto",emptySet()).orEmpty().toSet())
    val automatic=active.asStateFlow()
    fun setAuto(uri:String,on:Boolean) {
        active.update { if(on) it+uri else it-uri }
        prefs.edit().putStringSet("auto",active.value).apply()
    }
    private val vault=TokenStore(app)
    val frames=EpisodeFrames(app)
    val art=File(app.filesDir,"art")
    private val state=MutableStateFlow(OnlineState(vault.configured()))
    val status=state.asStateFlow()
    val cards=dao.metadata().map { rows ->
        rows.mapNotNull { runCatching { Card(it,JSONObject(it.payload)) }.getOrNull() }.associateBy { it.key }
    }.flowOn(Dispatchers.Default).stateIn(scope,SharingStarted.WhileSubscribed(5000),emptyMap())
    private var job:Job?=null

    private fun runTask(action:suspend ()->Unit) {
        if(job?.isActive==true) return
        state.value=OnlineState(vault.configured(),busy=true)
        job=scope.launch(Dispatchers.IO) {
            try { action() }
            catch(e:CancellationException) { state.update { it.copy(message=-2) }; throw e }
            catch(e:ProviderFailure) { state.update { it.copy(message=e.code) } }
            catch(_:Exception) { state.update { it.copy(message=-1) } }
            finally { state.update { it.copy(busy=false,linked=vault.configured()) } }
        }
    }
    fun cancel() { job?.cancel() }
    fun disconnect()=runTask {
        active.value=emptySet()
        prefs.edit().remove("auto").apply()
        vault.clear()
    }
    fun connect(token:String,lang:String)=runTask {
        val value=token.trim().ifEmpty { vault.read() }
        TmdbNetwork(value,lang,art).provider().test()
        if(token.isNotBlank()) vault.save(value)
        state.update { it.copy(message=1) }
    }
    private fun provider(lang:String,options:DownloadOptions=DownloadOptions(),refresh:Boolean=false)=TmdbNetwork(vault.read(),lang,art).provider(options,refresh)
    fun search(q:Lookup,lang:String)=runTask {
        val found=q.ranked(provider(lang).search(q))
        state.update { it.copy(matches=found,searched=q,message=if(found.isEmpty()) 2 else 0) }
    }
    private suspend fun prior(file:LocalVideo)=dao.item(file.root,file.docId)?.takeIf { it.sourcePath==file.path }
        ?.let { JSONObject(it.payload) }

    private suspend fun store(file:LocalVideo,lang:String,manual:Boolean,data:JSONObject) {
        currentCoroutineContext().ensureActive()
        dao.put(Metadata(file.root,file.docId,file.path,lang,manual,data.toString()))
    }
    fun confirm(file:LocalVideo,q:Lookup,choice:Candidate,lang:String,applySeries:Boolean)=runTask {
        val api=provider(lang)
        val details=api.details(q,choice).keepEdits(prior(file))
        details.put("reuseSeries",applySeries && choice.tv)
        store(file,lang,true,details)
        if(applySeries && choice.tv) {
            val siblings=dao.prior(file.root).filter { it.key!=file.key && it.episodes.isNotBlank() && it.seriesKey()==file.seriesKey() }
            batch(siblings,lang,api)
        } else state.update { it.copy(message=3) }
    }

    fun scrape(file:LocalVideo,lang:String)=runTask {
        val old=prior(file)
        val hit=old?.linkedCandidate()
        val api=provider(lang,refresh=hit!=null)
        val query=file.lookup()
        val details=if(hit!=null) {
            val q=query.copy(tv=hit.tv,season=if(hit.tv) old.optInt("season") else null,episodes=old.numbers())
            api.details(q,hit)
        } else try { api.automatic(query) } catch(e:ProviderFailure) {
            if(e.code!=404) throw e
            null
        }
        if(details==null) {
            val results=query.ranked(api.search(query))
            state.update { it.copy(matches=results,searched=query,message=if(results.isEmpty()) 2 else 5) }
        } else {
            store(file,lang,dao.item(file.root,file.docId)?.manual==true,details.keepEdits(old))
            if(query.tv && details.optBoolean("tv")) {
                val siblings=dao.prior(file.root).filter { it.key!=file.key && it.episodes.isNotBlank() && it.seriesKey()==file.seriesKey() }
                batch(siblings,lang,api,refresh=hit!=null)
            } else state.update { it.copy(message=3) }
        }
    }

    private fun local(file:LocalVideo):JSONObject {
        val episodes=org.json.JSONArray()
        for(n in file.lookup().episodes) episodes.put(JSONObject().put("number",n))
        return JSONObject().put("title",file.title).put("year",file.year).put("tv",file.episodes.isNotBlank())
            .put("season",file.season).put("episodes",episodes)
    }
    fun edit(file:LocalVideo,title:String,summary:String,lang:String,notes:Map<Int,String>)=runTask {
        val data=prior(file) ?: local(file)
        if(title!=data.optString("title") || data.optInt("id")==0) data.protect("title",title)
        if(summary!=data.optString("summary")) data.protect("summary",summary)
        val eps=data.getJSONArray("episodes")
        for(i in 0 until eps.length()) {
            val ep=eps.getJSONObject(i)
            val note=notes[ep.getInt("number")] ?: continue
            if(note!=ep.optString("summary")) ep.protect("summary",note)
        }
        store(file,lang,true,data)
        state.update { it.copy(message=3) }
    }
    fun artwork(file:LocalVideo,uri:Uri,field:String,lang:String)=runTask {
        require(field=="poster" || field=="background")
        require(uri.scheme=="content")
        val options=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,options) }
        require(options.outWidth in 1..16000 && options.outHeight in 1..16000)
        options.inJustDecodeBounds=false
        options.inSampleSize=1
        while(maxOf(options.outWidth,options.outHeight)/options.inSampleSize>1600) options.inSampleSize*=2
        val image=requireNotNull(resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,options) })
        art.mkdirs()
        val target=File(art,"custom-"+UUID.randomUUID()+".jpg")
        try { target.outputStream().use { check(image.compress(android.graphics.Bitmap.CompressFormat.JPEG,90,it)) } }
        finally { image.recycle() }
        val data=prior(file) ?: local(file)
        data.protect(field,target.name)
        store(file,lang,true,data)
        state.update { it.copy(message=3) }
    }
    fun unlink(file:LocalVideo)=runTask { dao.unlink(file.root,file.docId) }

    fun missing(files:List<LocalVideo>,lang:String,options:DownloadOptions=DownloadOptions(),refresh:Boolean=false)=
        runTask { batch(files,lang,provider(lang,options,refresh),refresh) }

    private suspend fun batch(files:List<LocalVideo>,lang:String,api:Tmdb,refresh:Boolean=false) {
        val stored=dao.existing().associateBy { it.root to it.docId }
        val available=dao.all().filter { it.available }.map { it.uri }.toSet()
        val choices=mutableMapOf<SeriesKey,MutableMap<Int,Candidate>>()
        val roots=files.mapTo(hashSetOf()) { it.root }
        for(root in roots) for(anchor in dao.prior(root)) {
            val meta=stored[anchor.key]?.takeIf { it.sourcePath==anchor.path } ?: continue
            val data=JSONObject(meta.payload)
            val hit=data.linkedCandidate() ?: continue
            if(!hit.tv || (meta.manual && !data.optBoolean("reuseSeries"))) continue
            choices.getOrPut(anchor.seriesKey()) { mutableMapOf() }[hit.id]=hit
        }
        val pending=mutableListOf<Metadata>()
        suspend fun flush() {
            if(pending.isNotEmpty()) {
                dao.putAll(pending.toList())
                pending.clear()
            }
        }
        try {
        for(file in files.sortedWith(episodeOrder)) {
            currentCoroutineContext().ensureActive()
            if(!file.present || file.root !in available) continue
            val record=stored[file.key]?.takeIf { it.sourcePath==file.path }
            val old=record?.let { JSONObject(it.payload) }
            val pinned=old?.linkedCandidate()
            if(pinned!=null && !refresh) continue
            val q=file.lookup()
            val remembered=if(q.tv) choices[file.seriesKey()] else null
            state.update { it.copy(current=file.title) }
            val data=try {
                when {
                    pinned!=null -> api.details(q.copy(tv=pinned.tv,season=if(pinned.tv) old.optInt("season") else null,episodes=old.numbers()),pinned)
                    remembered!=null && (remembered.size!=1 || q.season==null) -> null
                    remembered!=null -> api.details(q,remembered.values.single())
                    else -> api.automatic(q)
                }
            } catch(e:ProviderFailure) {
                if(e.code!=404) throw e
                null
            }
            if(data!=null) {
                pending.add(Metadata(file.root,file.docId,file.path,lang,record?.manual==true,data.keepEdits(old).toString()))
                if(pending.size>=50) flush()
            }
            state.update { it.copy(done=it.done+1,saved=it.saved+(if(data!=null) 1 else 0),
                review=it.review+(if(data==null) 1 else 0)) }
        }
        } finally { withContext(NonCancellable) { flush() } }
        state.update { it.copy(message=4,current="") }
    }
}
