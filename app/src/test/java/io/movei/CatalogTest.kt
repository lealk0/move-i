package io.movei

import org.junit.Assert.*
import org.junit.Test

class CatalogTest {
    private val titles = Demo.titles
    @Test fun normalizesAccentAndCase() = assertEquals("ficcion", normalize("  FICCIÓN "))
    @Test fun findsByGenreAndYear() = assertEquals("Umbra", titles.single { it.matches("ficcion 2026") }.name)
    @Test fun findsEpisodeInEitherLanguage() {
        for (q in listOf("última inmersión","last dive")) assertEquals("Pelagia",titles.single { it.matches(q) }.name)
    }
    @Test fun allHaveStableIds() = assertEquals(titles.size,titles.distinctBy { it.id }.size)
    @Test fun emptyQueryReturnsAll() = assertTrue(titles.all { it.matches("") })
    @Test fun eachEpisodeHasItsOwnStill() = assertEquals((0..7).toList(), titles.flatMap { it.episodes }.map { it.frame }.sorted())
    @Test fun seasonNumbersAreDistinct() = assertEquals(listOf(1,2),titles[1].seasons)
}
