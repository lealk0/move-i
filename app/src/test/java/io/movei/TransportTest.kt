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
}
