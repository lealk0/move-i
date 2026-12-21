package io.movei

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class TmdbTest {
    private val film=Lookup("Luna",false,null,emptyList(),2020)
    private val show=Lookup("Orion",true,2,listOf(5,6),null)
    private val hit=Candidate(8,"Moon","Luna",2020,"",false)
    @Test fun requiresUniqueResultAndDate() {
        assertEquals(hit,film.uniqueMatch(listOf(hit)))
        assertNull(film.uniqueMatch(listOf(hit,hit.copy(id=2))))
        assertEquals(hit,film.copy(year=null).uniqueMatch(listOf(hit)))
        assertNull(film.uniqueMatch(listOf(hit.copy(year=2019))))
        assertNull(show.copy(season=null).uniqueMatch(listOf(hit.copy(tv=true,title="Orion"))))
    }
    @Test fun tvEpisodeDataWithoutStillDownloads()=runBlocking {
        var calls=0
        val service=Tmdb({path,_ ->
            calls++
            JSONObject(when(path) {
                "search/tv" -> """{"results":[{"id":1,"name":"Orion"}]}"""
                "tv/1" -> """{"id":1,"genres":[],"overview":"Series","poster_path":"/p.jpg"}"""
                "tv/1/season/2" -> """{"episodes":[{"season_number":2,"episode_number":5,"name":"Five","still_path":"/5.jpg"},{"season_number":2,"episode_number":6,"name":"Six","still_path":"/6.jpg"}]}"""
                else -> error(path)
            })
        },{path,size->check(size!="w300");path})
        repeat(2) {
            val data=requireNotNull(service.automatic(show))
            assertEquals("/p.jpg",data.getString("poster"))
            assertEquals("Five",data.getJSONArray("episodes").getJSONObject(0).getString("title"))
            assertFalse(data.getJSONArray("episodes").getJSONObject(1).has("still"))
        }
        assertEquals(3,calls)
        val partial=requireNotNull(service.automatic(show.copy(episodes=listOf(7))))
        assertEquals("Series",partial.getString("summary"))
        assertEquals("/p.jpg",partial.getString("poster"))
        assertEquals(7,partial.getJSONArray("episodes").getJSONObject(0).getInt("number"))
    }
    @Test fun avoidSendingPathQueries()=runBlocking {
        val service=Tmdb({_,_-> error("Unexpected request")},{_,_->""})
        assertNull(service.automatic(film.copy(title="/private/name")))
    }
    @Test fun credentialsAndRateFailures()=runBlocking {
        for(code in listOf(401,429)) {
            val service=Tmdb({_,_->throw ProviderFailure(code)},{_,_->""})
            val ex=runCatching { service.test() }.exceptionOrNull()
            assertEquals(code,(ex as ProviderFailure).code)
        }
    }
    @Test fun movieWithMissingArtwork()=runBlocking {
        val service=Tmdb({path,query->
            if(path=="search/movie") {
                assertEquals("Luna",query)
                JSONObject("""{"results":[{"id":8,"title":"Moon","original_title":"Luna","release_date":"2020-01-01"}]}""")
            } else JSONObject("""{"id":8,"genres":[{"name":"Drama"}],"runtime":120,"poster_path":null}""")
        },{path,size->check(size!="w300");path})
        val data=requireNotNull(service.automatic(film))
        assertEquals("",data.getString("poster"))
        assertEquals("Drama",data.getString("genres"))
        assertEquals(120,data.getInt("minutes"))
    }
}
