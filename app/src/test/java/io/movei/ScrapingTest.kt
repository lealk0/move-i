package io.movei

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ScrapingTest {
    val anime=Candidate(1,"One Piece","One Piece",1999,"",true)
    val remake=anime.copy(id=2,year=2023)
    val series=Lookup("One Piece",true,1,listOf(2),null)

    @Test fun protectRemakesAndMissingNumbers() {
        assertNull(series.uniqueMatch(listOf(remake,anime)))
        assertEquals(anime,series.copy(year=1999).uniqueMatch(listOf(remake,anime)))
        assertNull(series.copy(season=null).uniqueMatch(listOf(anime)))
        assertNull(series.copy(year=2021).uniqueMatch(listOf(anime)))
    }
    @Test fun rankByEvidence() {
        val movie=Candidate(88,"Interstellar","Interstellar",2014,"",false)
        val query=Lookup("Interstelar",false,null,emptyList(),2014)
        assertEquals(movie,query.uniqueMatch(listOf(movie)))
        assertNull(query.copy(year=null).uniqueMatch(listOf(movie)))
        assertNull(query.copy(title="Interstellar 2").uniqueMatch(listOf(movie)))
        assertEquals(movie,query.copy(title="INTERSTELLAR!",year=null).uniqueMatch(listOf(movie)))
    }
    @Test fun yearlessTitleSearchAndAbsoluteReview()=runBlocking {
        val calls=mutableListOf<String>()
        val api=Tmdb({path,q->
            calls.add(path)
            JSONObject(when(path) {
                "search/movie" -> """{"results":[{"title":"$q","id":5}]}"""
                "movie/5" -> """{"id":5,"genres":[]}"""
                "search/tv" -> """{"results":[{"name":"One Piece","id":1}]}"""
                else -> error(path)
            })
        },{_,_->""})
        assertEquals(5,api.automatic(Lookup("Solaris",false,null,emptyList(),null))!!.getInt("id"))
        assertNull(api.automatic(series.copy(season=null)))
        assertEquals(listOf("search/movie","movie/5","search/tv"),calls)
    }
    @Test fun protectedFieldsSurviveRefresh() {
        val old=JSONObject().put("id",1).put("summary","old")
        old.protect("title","Mi título")
        old.protect("poster","cover.jpg")
        val fresh=JSONObject().put("id",1).put("summary","updated").keepEdits(old)
        assertEquals("Mi título",fresh.getString("title"))
        assertEquals("cover.jpg",fresh.getString("poster"))
        assertEquals("updated",fresh.getString("summary"))
        assertFalse(DownloadOptions(background=false).accepts("w780"))
    }
    @Test fun scopeFollowsShowDirectories() {
        val f=LocalVideo("root","1","TV/Orion/Season 1/01.mkv",1,2,"Orion",null,1,"1",null)
        assertEquals(f.seriesKey(),f.copy(path="TV/Orion/Temporada 2/03.mkv").seriesKey())
        assertNotEquals(f.seriesKey(),f.copy(year=1999).seriesKey())
        assertNotEquals(f.seriesKey(),f.copy(path="TV/Other/Season 2/01.mkv").seriesKey())
        assertNotEquals(f.seriesKey(),f.copy(root="sd").seriesKey())
    }
    @Test fun namedEpisodesAndCalendarSeasons() {
        assertEquals(Hint("Breaking Bad",season=1,episodes=listOf(1)),Identification.parse("Breaking.Bad.S01E01.Pilot.1080p.mkv"))
        assertEquals(Hint("One Piece",1999,1999,listOf(2)),Identification.parse("One Piece (1999) - S1999E02.mkv"))
        assertEquals(Hint("Naruto",season=2008,episodes=listOf(8)),Identification.parse("Naruto/Season 2008/08.mp4"))
    }
}
