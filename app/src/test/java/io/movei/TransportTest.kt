package io.movei

import kotlinx.coroutines.runBlocking
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

class TransportTest {
    @Test fun splitCredentialsAndCacheArtwork()=runBlocking {
        val requests=mutableListOf<Request>()
        val client=OkHttpClient.Builder().addInterceptor { chain ->
            val req=chain.request()
            requests.add(req)
            Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("""{"success":true,"results":[]}""".toResponseBody()).build()
        }.build()
        val dir=Files.createTempDirectory("movei-fixtures").toFile()
        try {
            val api=TmdbNetwork("test-only","es-ES",dir,client)
            val service=api.provider()
            service.test()
            service.search(Lookup("Luz & Mar",false,null,emptyList(),2020))
            assertEquals("/3/authentication",requests.first().url.encodedPath)
            assertEquals("/3/search/movie",requests.last().url.encodedPath)
            assertEquals("es-ES",requests.last().url.queryParameter("language"))
            assertEquals("Luz & Mar",requests.last().url.queryParameter("query"))
            assertTrue(requests.all { it.url.host=="api.themoviedb.org" && it.header("Authorization")=="Bearer test-only" })
            assertEquals("",api.image("/../../other.png","w300"))
            repeat(2) { assertEquals("w300-test.jpg",api.image("/test.jpg","w300")) }
            assertEquals(3,requests.size)
            assertEquals("image.tmdb.org",requests.last().url.host)
            assertNull(requests.last().header("Authorization"))
        } finally { dir.deleteRecursively() }
    }

    @Test fun localizedSeriesAndSeasonFallback()=runBlocking {
        val requests=mutableListOf<Request>()
        val client=OkHttpClient.Builder().addInterceptor { chain ->
            val req=chain.request()
            requests.add(req)
            val en=req.url.queryParameter("language")=="en-US"
            val body=when {
                req.url.host=="image.tmdb.org" -> "picture"
                req.url.encodedPath.endsWith("season/1") -> if(en)
                    """{"episodes":[{"season_number":1,"episode_number":2,"overview":"Second"},{"season_number":1,"episode_number":1,"overview":"First"}]}"""
                    else """{"episodes":[{"season_number":1,"episode_number":1,"name":"Uno","overview":"Primero"},{"season_number":1,"episode_number":2,"name":"Dos","overview":null}]}"""
                en -> """{"id":9,"overview":"The show"}"""
                else -> """{"id":9,"genres":[],"images":{"logos":[{"file_path":"/en.png","iso_639_1":"en"},{"file_path":"/es.png","iso_639_1":"es"}],"posters":[{"file_path":"/p.jpg"}],"backdrops":[{"file_path":"/b.jpg"}]}}"""
            }
            Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(body.toResponseBody()).build()
        }.build()
        val dir=Files.createTempDirectory("series").toFile()
        try {
            val api=TmdbNetwork("fixture","es-ES",java.io.File(dir,"art"),client).provider()
            val show=api.details(Lookup("Orión",true,1,listOf(1,2),null),Candidate(9,"Orión","",null,"",true))
            assertEquals("The show",show.getString("summary"))
            assertEquals("w500-es.png",show.getString("logo"))
            assertEquals("w780-b.jpg",show.getString("background"))
            assertEquals("w342-p.jpg",show.getString("poster"))
            val eps=show.getJSONArray("episodes")
            assertEquals("Primero",eps.getJSONObject(0).getString("summary"))
            assertEquals("Second",eps.getJSONObject(1).getString("summary"))
            assertEquals(7,requests.size)
        } finally {dir.deleteRecursively()}
    }
}
