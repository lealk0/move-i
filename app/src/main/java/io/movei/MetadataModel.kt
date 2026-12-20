package io.movei

import android.app.Application
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject

data class OnlineState(val linked:Boolean=false,val busy:Boolean=false,val message:Int=0,
                       val done:Int=0,val saved:Int=0,val review:Int=0,val matches:List<Candidate> = emptyList(),
                       val searched:Lookup?=null)

data class Card(val item:Metadata,val data:JSONObject) {
    val series get()=data.optBoolean("tv")
    val title get()=data.optString("title")
    val key get()=item.root to item.docId
}
val LocalVideo.key get()=root to docId

class MetadataModel(app:Application,private val dao:LibraryDao,private val scope:CoroutineScope) {
    private val vault=TokenStore(app)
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
    fun disconnect()=runTask { vault.clear() }
    fun connect(token:String,lang:String)=runTask {
        val value=token.trim().ifEmpty { vault.read() }
        TmdbNetwork(value,lang,art).provider().test()
        if(token.isNotBlank()) vault.save(value)
        state.update { it.copy(message=1) }
    }
    private fun provider(lang:String)=TmdbNetwork(vault.read(),lang,art).provider()
    fun search(q:Lookup,lang:String)=runTask {
        val found=provider(lang).search(q)
        state.update { it.copy(matches=found,searched=q,message=if(found.isEmpty()) 2 else 0) }
    }
    fun confirm(file:LocalVideo,q:Lookup,choice:Candidate,lang:String)=runTask {
        val details=provider(lang).details(q,choice)
        dao.put(Metadata(file.root,file.docId,file.path,lang,true,details.toString()))
        state.update { it.copy(message=3) }
    }
    fun unlink(file:LocalVideo)=runTask { dao.unlink(file.root,file.docId) }

    /** Only explicit user action starts a batch. Never replace an existing link. */
    fun missing(files:List<LocalVideo>,lang:String)=runTask {
        val api=provider(lang)
        val existing=dao.existing().mapTo(hashSetOf()) { it.root to it.docId }
        val available=dao.all().filter { it.available }.map { it.uri }.toSet()
        for(file in files) {
            currentCoroutineContext().ensureActive()
            if(!file.present || file.root !in available || file.key in existing) continue
            val data=try { api.automatic(file.lookup()) } catch(e:ProviderFailure) {
                if(e.code!=404) throw e
                null
            }
            if(data!=null) dao.put(Metadata(file.root,file.docId,file.path,lang,false,data.toString()))
            state.update { it.copy(done=it.done+1,saved=it.saved+(if(data!=null) 1 else 0),
                review=it.review+(if(data==null) 1 else 0)) }
        }
        state.update { it.copy(message=4) }
    }
}
