package io.movei

import org.junit.Assert.*
import org.junit.Test

class IdentificationTest {
    @Test fun movies() {
        for (s in listOf("Interstellar (2014).mkv","Interstellar.2014.1080p.x265.mkv","Interstellar_2014_2160p_HEVC.mkv"))
            assertEquals(Hint("Interstellar",2014),Identification.parse(s))
        assertEquals(Hint("Interestelar",2014),Identification.parse("Interestelar (2014) Latino.mp4"))
        assertEquals(Hint("Interstellar",2014,edition="Directors Cut"),Identification.parse("Interstellar.2014.Directors.Cut.mkv"))
    }
    @Test fun series() {
        for(s in listOf("S01E04","1x04","T01E04","Temporada 1 Capítulo 4","- Season 01 - Episode 04"))
            assertEquals(Hint("Breaking Bad",season=1,episodes=listOf(4)),Identification.parse("Breaking.Bad.$s.mkv"))
    }
    @Test fun multi() = assertEquals(listOf(4,5),Identification.parse("Breaking.Bad.S01E04E05.mkv").episodes)
    @Test fun folders() = assertEquals(Hint("Breaking Bad",season=2,episodes=listOf(5)),Identification.parse("Breaking Bad/Season 2/05.mkv"))
    @Test fun anime() {
        assertEquals(Hint("One Piece",episodes=listOf(1089)),Identification.parse("One Piece - 1089.mkv"))
        assertEquals(0,Identification.parse("Series Name - OVA 01.mkv").season)
    }
    @Test fun numbers() {
        assertEquals("1917",Identification.parse("1917 (2019).mkv").title)
        assertEquals("2001 A Space Odyssey",Identification.parse("2001.A.Space.Odyssey.1968.mkv").title)
    }
    @Test fun avoidFalseMatches() {
        assertEquals("1917",Identification.parse("1917.mkv").title)
        assertEquals("Latino",Identification.parse("Latino.mp4").title)
        assertEquals("Barrio Latino",Identification.parse("Barrio Latino.mkv").title)
        assertEquals(Hint("Destino",2024),Identification.parse("Destino - 2024.mkv"))
        assertEquals(Hint("Alien 3"),Identification.parse("Alien 3.mp4"))
        assertNull(Identification.parse("Title S01E03-E99.mkv").season)
    }
    @Test fun additionalNames() {
        assertEquals(Hint("El Niño",2001),Identification.parse("El_Niño.[2001].WEB-DL.1080p.webm"))
        assertEquals(Hint("Série",season=0,episodes=listOf(5)),Identification.parse("Série\\Season 00\\E05.mkv"))
        assertEquals(Hint("Dark",season=3,episodes=listOf(9)),Identification.parse("Dark/Temporada 3/Capitulo 9.mp4"))
        assertEquals(Hint("Z",season=1,episodes=listOf(4,5)),Identification.parse("Z.s01e04e05 - End.mkv"))
    }
}
