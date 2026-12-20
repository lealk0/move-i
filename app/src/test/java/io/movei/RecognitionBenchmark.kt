package io.movei

import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Synthetic regression matrix, not a measure of accuracy on a user's library. */
class RecognitionBenchmark {
    private data class Sample(val group: String, val path: String, val expected: Hint)
    private fun samples() = buildList {
        val left = "Agua|Éter|Bajo|Luz|Planeta|Vía|Área 51|Calle 13|Año|Mañana|Sky|East|Black|Last|Lost|Seven|Blue|Project 42|Wild|Deep|Ocean|Crimson|Final|Night|River".split('|')
        val right = "Sur|Ámbar|Lunar|Oscuro|Cero|Azul|Polar|Digital|Mar|Andes|Moon|Road|Station|Crossing|Fall|Harbor|Signal|Horizon|Light|City".split('|')
        for ((i,a) in left.withIndex()) for ((j,b) in right.withIndex()) {
            val k = i * right.size + j
            val name = "$a $b"
            val dots = name.replace(' ','.')
            val y=1950+k%76
            val s=k%12+1
            val e=k%24+1
            val ss=s.toString().padStart(2,'0')
            val ee=e.toString().padStart(2,'0')
            val movie=Hint(name,y)
            val show=Hint(name,season=s,episodes=listOf(e))
            fun sample(group:String,path:String,hint:Hint) { add(Sample(group,path,hint)) }
            sample("movie","$name ($y).mkv",movie)
            sample("movie","$dots.$y.1080p.x265.mp4",movie)
            sample("movie","${dots.replace('.','_')}_${y}_2160p_HEVC.mov",movie)
            sample("movie","$name [$y] [1080p].avi",movie)
            sample("edition","$dots.$y.Directors.Cut.mkv",movie.copy(edition="Directors Cut"))
            sample("edition","$name ($y) Extended Cut 4K HDR.mkv",movie.copy(edition="Extended Cut"))
            sample("series","$dots.S${ss}E$ee.mkv",show)
            sample("series","$name ${s}x$ee.mp4",show)
            sample("series","$name - Season $s - Episode $e.mp4",show)
            sample("series","$name.T${ss}E$ee.720p.mkv",show)
            sample("series","$name Temporada $s Capítulo $e.webm",show)
            sample("series","$name S${ss}E$ee - The Return.mkv",show)
            sample("multiple","$dots.S${ss}E${ee}E${e+1}.mkv",show.copy(episodes=listOf(e,e+1)))
            sample("folders","$name/Season $s/$ee.mkv",show)
            sample("folders","$name/Temporada $s/Episodio $ee - Inicio.mp4",show)
            sample("anime","$name - ${k+1000}.mkv",Hint(name,episodes=listOf(k+1000)))
            sample("anime","[Subs] $name - ${k+1} [720p] [A13B56CD].mkv",Hint(name,episodes=listOf(k+1)))
            sample("special","$name - OVA $ee.mkv",show.copy(season=0))
            sample("noisy","$dots.$y.WEBRip.AAC2.0.mkv",movie)
            sample("noisy","$name ($y) [Latino] [HEVC].mp4",movie)
        }
    }

    @Test fun tenThousandNames() {
        val cases=samples()
        assertEquals(10000,cases.size)
        assertEquals(10000,cases.map { it.path }.distinct().size)
        val failed=cases.filter { Identification.parse(it.path)!=it.expected }
        cases.groupBy { it.group }.forEach { (g,rows) ->
            println("$g: ${rows.size-failed.count { it.group==g }}/${rows.size}")
        }
        failed.distinctBy { it.group }.forEach { println("${it.path} => ${Identification.parse(it.path)}") }
        System.getenv("MOVEI_MATRIX")?.let { path ->
            File(path).bufferedWriter().use { out ->
                out.appendLine("category\tpath\texpected\tactual\tpass")
                cases.forEach { c ->
                    val result=Identification.parse(c.path)
                    out.appendLine("${c.group}\t${c.path}\t${c.expected}\t$result\t${result==c.expected}")
                }
            }
        }
        assertTrue("${failed.size} mismatches",failed.isEmpty())
    }
}
