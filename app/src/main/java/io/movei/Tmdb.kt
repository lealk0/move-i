package io.movei

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*

data class Candidate(val id:Int,val title:String,val original:String,val year:Int?,val overview:String,val tv:Boolean)
data class Lookup(val title:String,val tv:Boolean,val season:Int?,val episodes:List<Int>,val year:Int?)
fun LocalVideo.lookup()=Lookup(title,episodes.isNotEmpty(),season,episodes.split(", ").mapNotNull { it.toIntOrNull() },year)

class ProviderFailure(val code:Int):IOException()

interface Provider {
    suspend fun test()
    suspend fun search(query:Lookup):List<Candidate>
    suspend fun details(query:Lookup,match:Candidate):JSONObject
}

private fun JSONObject.value(key:String)=if(isNull(key)) "" else optString(key)
private fun JSONObject.rows(key:String):List<JSONObject> {
    val array=getJSONArray(key)
    return List(array.length()) { array.getJSONObject(it) }
}

class Tmdb(
    private val get:suspend (String,String?)->JSONObject,
    private val picture:suspend (String,String)->String
): Provider {
    private val resolved=mutableMapOf<Triple<String,Int?,Boolean>,Candidate?>()
    private val absent=mutableSetOf<String>()
    private val artwork=mutableMapOf<Pair<String,String>,String>()
    private suspend fun art(path:String,size:String):String {
        if(path.isBlank()) return ""
        return artwork[path to size] ?: picture(path,size).also { artwork[path to size]=it }
    }
    private var activeSeason=""
    private var index=emptyMap<Int,JSONObject>()
    private suspend fun seasonIndex(id:Int,season:Int):Map<Int,JSONObject> {
        val path="tv/$id/season/$season"
        if(activeSeason!=path) {
            val episodes=try { page(path).rows("episodes") } catch(e:ProviderFailure) {
                if(e.code!=404) throw e
                emptyList()
            }
            val rows=episodes.filter { it.optInt("season_number",-1)==season }
            index=rows.groupBy { it.optInt("episode_number",-1) }.filterValues { it.size==1 }.mapValues { it.value.first() }
            activeSeason=path
        }
        return index
    }
    private val pages=object:LinkedHashMap<String,JSONObject>(16,0.75f,true) {
        override fun removeEldestEntry(eldest:MutableMap.MutableEntry<String,JSONObject>?)=size>20
    }
    private suspend fun page(path:String,q:String?=null):JSONObject {
        val key="$path?$q"
        if(key in absent) throw ProviderFailure(404)
        return try { pages[key] ?: get(path,q).also { pages[key]=it } }
        catch(e:ProviderFailure) { if(e.code==404) absent.add(key); throw e }
    }

    override suspend fun test() {
        if(!get("authentication",null).getBoolean("success")) throw ProviderFailure(401)
    }

    override suspend fun search(query:Lookup):List<Candidate> {
        require(query.title.isNotBlank() && query.title.length<=200 && '/' !in query.title && '\\' !in query.title)
        val type=if(query.tv) "tv" else "movie"
        val field=if(query.tv) "name" else "title"
        val date=if(query.tv) "first_air_date" else "release_date"
        val result=page("search/$type",query.title)
        val rows=result.rows("results")
        return rows.filter { it.optInt("id")>0 && it.value(field).isNotBlank() }.map {
            Candidate(it.getInt("id"),it.getString(field),it.value("original_$field"),
                it.value(date).take(4).toIntOrNull(),it.value("overview"),query.tv)
        }
    }

    suspend fun automatic(query:Lookup):JSONObject? {
        if(query.title.isBlank() || query.title.length>200 || '/' in query.title || '\\' in query.title) return null
        if(query.tv && (query.season==null || query.episodes.isEmpty())) return null
        val key=Triple(query.title,query.year,query.tv)
        if(key !in resolved) {
            val results=search(query)
            val type=if(query.tv) "tv" else "movie"
            resolved[key]=if(page("search/$type",query.title).optInt("total_pages",1)>1) null
                else query.uniqueMatch(results)
        }
        return details(query,resolved[key] ?: return null)
    }

    override suspend fun details(query:Lookup,match:Candidate):JSONObject {
        require(query.tv==match.tv)
        val kind=if(match.tv) "tv" else "movie"
        val source=page("$kind/${match.id}")
        require(source.getInt("id")==match.id)
        val episodes=org.json.JSONArray()
        if(match.tv) {
            val season=requireNotNull(query.season)
            require(query.episodes.isNotEmpty())
            val list=seasonIndex(match.id,season)
            for(n in query.episodes) {
                val ep=list[n] ?: JSONObject()
                episodes.put(JSONObject().put("number",n).put("title",ep.value("name"))
                    .put("summary",ep.value("overview")).put("minutes",ep.optInt("runtime")))
            }
        }
        val localTitle=source.value(if(match.tv) "name" else "title").ifBlank { match.title }
        return JSONObject().put("title",localTitle).put("original",match.original)
            .put("year",match.year).put("id",match.id).put("tv",match.tv)
            .put("summary",source.value("overview").ifBlank { match.overview }).put("minutes",source.optInt("runtime"))
            .put("genres",source.rows("genres").joinToString(" · ") { it.value("name") })
            .put("poster",art(source.value("poster_path"),"w342"))
            .put("background",art(source.value("backdrop_path"),"w780"))
            .put("logo",art(source.value("moveLogo"),"w500"))
            .put("season",query.season).put("episodes",episodes)
    }
}

class TmdbNetwork(private val token:String,private val language:String,private val dir:File,
    private val http:OkHttpClient=client) {
    companion object {
        private val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .callTimeout(18,TimeUnit.SECONDS).build()
        private val safe=Regex("""/[a-zA-Z0-9_-]{1,120}\.(jpg|png|webp)""")
    }
    private suspend fun bytes(request:Request,limit:Int):ByteArray {
        delay(150)
        val data=http.newCall(request).execute().use { response ->
            if(!response.isSuccessful) throw ProviderFailure(response.code)
            val source=response.body?.source() ?: throw IOException()
            if(source.request(limit.toLong()+1)) throw IOException()
            source.readByteArray()
        }
        currentCoroutineContext().ensureActive()
        return data
    }
    suspend fun api(path:String,query:String?,locale:String=language):JSONObject {
        val url="https://api.themoviedb.org/3/".toHttpUrl().newBuilder().addPathSegments(path)
            .addQueryParameter("language",locale)
        if(path.matches(Regex("tv/[0-9]+")) && locale==language) {
            url.addQueryParameter("append_to_response","images")
                .addQueryParameter("include_image_language",locale.take(2)+",en,null")
        }
        if(query!=null) url.addQueryParameter("query",query).addQueryParameter("include_adult","false")
        val req=Request.Builder().url(url.build()).header("Authorization","Bearer $token").build()
        return JSONObject(bytes(req,4_000_000).toString(Charsets.UTF_8))
    }
    // Keep only selected image paths in the cache. An optional translation
    // request covers the entire season, including episodes out of local order.
    private suspend fun localized(path:String,query:String?):JSONObject {
        val data=api(path,query)
        if(!path.startsWith("tv/")) return data
        val images=data.remove("images") as? JSONObject
        fun pick(field:String,order:List<String>):String {
            val candidates=images?.optJSONArray(field) ?: return ""
            return (0 until candidates.length()).mapNotNull { candidates.optJSONObject(it) }
                .filter { safe.matches(it.value("file_path")) }
                .minByOrNull { order.indexOf(it.value("iso_639_1")).let { n -> if(n<0) 9 else n } }
                ?.value("file_path").orEmpty()
        }
        val languages=listOf(language.take(2),"en","")
        if(images!=null) {
            data.put("moveLogo",pick("logos",languages))
            if(data.value("poster_path").isBlank()) data.put("poster_path",pick("posters",languages))
            val background=pick("backdrops",listOf("")+languages)
            if(background.isNotBlank()) data.put("backdrop_path",background)
        }
        if(language.startsWith("en")) return data
        val season="/season/" in path
        val missing=if(season) data.rows("episodes").filter {
            it.value("overview").isBlank() || it.value("name").isBlank()
        } else listOf(data).filter { it.value("overview").isBlank() || it.value("poster_path").isBlank() }
        if(missing.isEmpty()) return data
        val other=try { api(path,query,"en-US") } catch(e:IOException) {
            currentCoroutineContext().ensureActive()
            return data
        }
        val lookup=if(season) other.rows("episodes").associateBy {
            it.optInt("season_number") to it.optInt("episode_number")
        } else emptyMap()
        for(row in missing) {
            val alt=if(!season) other else lookup[row.optInt("season_number") to row.optInt("episode_number")] ?: continue
            for(key in listOf("overview","name","poster_path","backdrop_path"))
                if(row.value(key).isBlank() && alt.value(key).isNotBlank()) row.put(key,alt.value(key))
        }
        return data
    }
    suspend fun image(path:String,size:String):String {
        if(!safe.matches(path)) return ""
        val file=File(dir,size+"-"+path.drop(1))
        if(file.isFile && file.length()>0) return file.name
        return try {
            val req=Request.Builder().url("https://image.tmdb.org/t/p/$size$path").build()
            val content=bytes(req,5_000_000)
            dir.mkdirs()
            val temp=File(dir,file.name+".part")
            temp.writeBytes(content)
            if(temp.renameTo(file)) file.name else ""
        } catch(e:ProviderFailure) {
            if(e.code==429) throw e
            ""
        } catch(_:IOException) { "" }
    }
    fun provider(options:DownloadOptions=DownloadOptions(),refresh:Boolean=false):Tmdb {
        val cache=SeasonCache(File(dir.parentFile,"catalog"),language,refresh)
        return Tmdb({path,q -> cache.read(path) { localized(path,q) } }) { path,size ->
            if(options.accepts(size)) image(path,size) else ""
        }
    }
}
