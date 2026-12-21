package io.movei

import java.io.File
import java.io.IOException
import org.json.JSONObject
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Only public catalog data, scoped to the TMDB language and numeric series ID. */
class SeasonCache(private val dir:File,private val language:String,private val refresh:Boolean) {
    private val allowed=Regex("""tv/\d+(?:/season/\d+)?""")
    private val fetched=mutableSetOf<String>()
    suspend fun read(path:String,load:suspend ()->JSONObject):JSONObject {
        if(!allowed.matches(path) || !language.matches(Regex("[a-z]{2}-[A-Z]{2}"))) return load()
        val file=File(dir,language+"-"+path.replace('/','-')+".json")
        if((!refresh || path in fetched) && file.isFile && file.length() in 1L..4_000_000L) {
            val cached=runCatching { JSONObject(file.readText()) }.getOrNull()
            if(cached!=null) return cached
        }
        val data=load()
        val valid=if("/season/" in path) data.optJSONArray("episodes")!=null
            else data.optInt("id")==path.substringAfter('/').toInt()
        if(valid) try {
            dir.mkdirs()
            val temp=File.createTempFile("season-", ".tmp",dir)
            try {
                temp.writeText(data.toString())
                Files.move(temp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING)
                fetched.add(path)
            } finally { temp.delete() }
        } catch(_:IOException) { /* Catalog data can still be used if the cache is full. */ }
        return data
    }
}
