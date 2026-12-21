package io.movei

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import org.json.JSONArray
import kotlinx.coroutines.runBlocking
import java.nio.file.Files

class SeasonTest {
    private fun file(path:String):LocalVideo {
        val h=Identification.parse(path)
        return LocalVideo("root",path,path,1,2,h.title,h.year,h.season,h.episodes.joinToString(", "),null)
    }
    @Test fun folderNamesAndNumbers() {
        for(tag in listOf("S1 EP1","T01 EP01","S01E01","S1E1","1x01","S1 EP1 - Pilot")) {
            assertEquals(Hint("Orion",2025,1,listOf(1)),Identification.parse("Series/Orion (2025)/$tag.mp4"))
        }
        assertEquals(Hint("Orion",2025,2,listOf(3)),Identification.parse("Orion (2025)/Season 2/EP3.mkv"))
        assertEquals(Hint("Orion",2025,0,listOf(8)),Identification.parse("Orion (2025)/S0 EP8.mp4"))
        assertEquals(Hint("One Piece",1999,null,listOf(1089)),Identification.parse("One Piece (1999)/EP1089.mkv"))
        assertEquals(Hint("Orion",2025,3,listOf(1)),Identification.parse("Orion (2025)/Orion.S03E01.mkv"))
        assertEquals(Hint("Interstellar",2014),Identification.parse("Movies/Interstellar (2014).mkv"))
    }
    @Test fun sortByNumberAndGroupSeasonFolders() {
        val files=listOf("Season 2/EP1","S1 EP10","S1 EP2","Season 1/01").map { file("TV/Orion (2025)/$it.mp4") }
        assertEquals(1,files.distinctBy { it.seriesKey() }.size)
        assertEquals(listOf("1:1","1:2","1:10","2:1"),files.sortedWith(episodeOrder).map { "${it.season}:${it.episodes}" })
    }
    @Test fun entireShowAndNewEpisodeUseSeasonCache()=runBlocking {
        val dir=Files.createTempDirectory("catalog-test").toFile()
        val calls=mutableListOf<String>()
        val pictures=mutableListOf<String>()
        fun service(refresh:Boolean=false):Tmdb {
            val cache=SeasonCache(dir,"es-ES",refresh)
            return Tmdb({path,q->cache.read(path) {
                calls.add(path)
                when(path) {
                    "search/tv" -> {
                        assertEquals("Orion",q)
                        JSONObject("""{"results":[{"id":1,"name":"Orion","first_air_date":"2025-01-01"}]}""")
                    }
                    "tv/1" -> JSONObject("""{"id":1,"genres":[],"poster_path":"/cover.jpg"}""")
                    else -> {
                        val s=path.substringAfterLast('/').toInt()
                        val episodes=JSONArray()
                        for(n in 101 downTo 1) episodes.put(JSONObject().put("episode_number",n).put("season_number",s)
                            .put("overview","Synopsis $s.$n").put("still_path","/ignored.jpg"))
                        JSONObject().put("episodes",episodes)
                    }
                }
            }},{path,_->pictures.add(path);path})
        }
        try {
            val api=service()
            for(s in 1..3) for(n in 1..100) {
                val data=requireNotNull(api.automatic(file("Orion (2025)/S$s EP$n.mp4").lookup()))
                assertEquals("Synopsis $s.$n",data.getJSONArray("episodes").getJSONObject(0).getString("summary"))
            }
            assertEquals(listOf("search/tv","tv/1","tv/1/season/1","tv/1/season/2","tv/1/season/3"),calls)
            assertEquals(listOf("/cover.jpg"),pictures)
            val remembered=Candidate(1,"Orion","",2025,"",true)
            val next=file("Orion (2025)/S3 EP101.mp4").lookup()
            assertEquals("Synopsis 3.101",service().details(next,remembered).getJSONArray("episodes").getJSONObject(0).getString("summary"))
            assertEquals(5,calls.size)
            service(true).details(next,remembered)
            assertEquals(7,calls.size)
        } finally { dir.deleteRecursively() }
    }
}
