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

fun Lookup.uniqueMatch(results:List<Candidate>):Candidate? {
    if(title.isBlank() || (tv && (season==null || episodes.isEmpty())) || (!tv && year==null)) return null
    val target=normalize(title)
    return results.filter {
        it.tv==tv && (year==null || it.year==year) &&
            (normalize(it.title)==target || normalize(it.original)==target)
    }.singleOrNull()
}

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
    private val pages=object:LinkedHashMap<String,JSONObject>(16,0.75f,true) {
        override fun removeEldestEntry(eldest:MutableMap.MutableEntry<String,JSONObject>?)=size>20
    }
    private suspend fun page(path:String,q:String?=null):JSONObject {
        val key="$path?$q"
        return pages[key] ?: get(path,q).also { pages[key]=it }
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
        if(query.title.isBlank() || query.title.length>200 || '/' in query.title || '\\' in query.title ||
            (query.tv && query.season==null) || (!query.tv && query.year==null)) return null
        val results=search(query)
        val type=if(query.tv) "tv" else "movie"
        if(page("search/$type",query.title).optInt("total_pages",1)>1) return null
        val match=query.uniqueMatch(results) ?: return null
        return details(query,match)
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
            val list=page("tv/${match.id}/season/$season").rows("episodes")
            for(n in query.episodes) {
                val ep=list.singleOrNull { it.optInt("episode_number",-1)==n && it.optInt("season_number",-1)==season }
                    ?: throw ProviderFailure(404)
                episodes.put(JSONObject().put("number",n).put("title",ep.value("name"))
                    .put("summary",ep.value("overview")).put("minutes",ep.optInt("runtime"))
                    .put("still",picture(ep.value("still_path"),"w300")))
            }
        }
        return JSONObject().put("title",match.title).put("original",match.original)
            .put("year",match.year).put("id",match.id).put("tv",match.tv)
            .put("summary",source.value("overview")).put("minutes",source.optInt("runtime"))
            .put("genres",source.rows("genres").joinToString(" · ") { it.value("name") })
            .put("poster",picture(source.value("poster_path"),"w342"))
            .put("background",picture(source.value("backdrop_path"),"w780"))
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
    suspend fun api(path:String,query:String?):JSONObject {
        val url="https://api.themoviedb.org/3/".toHttpUrl().newBuilder().addPathSegments(path)
            .addQueryParameter("language",language)
        if(query!=null) url.addQueryParameter("query",query).addQueryParameter("include_adult","false")
        val req=Request.Builder().url(url.build()).header("Authorization","Bearer $token").build()
        return JSONObject(bytes(req,4_000_000).toString(Charsets.UTF_8))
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
    fun provider()=Tmdb(::api,::image)
}
