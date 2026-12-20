package io.movei

import java.text.Normalizer

data class Copy(val en: String, val es: String) {
    operator fun invoke(spanish: Boolean) = if (spanish) es else en
}

data class Episode(val season: Int, val number: Int, val title: Copy, val summary: Copy, val minutes: Int, val frame: Int)

data class Title(val id: Int, val name: String, val year: Int, val genre: Copy, val summary: Copy,
                 val minutes: Int = 0, val episodes: List<Episode> = emptyList()) {
    val series get() = episodes.isNotEmpty()
    val seasons get() = episodes.map { it.season }.distinct().sorted()
    private val terms by lazy {
        normalize("$name $year ${genre.en} ${genre.es} " + episodes.joinToString(" ") { it.title.en + " " + it.title.es })
    }
    fun matches(query: String) = normalize(query).split(' ').all { it in terms }
}

fun normalize(value: String): String = Normalizer.normalize(value.lowercase(), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "").trim()

object Demo {
    val titles = listOf(
        Title(0,"Umbra",2026,Copy("Sci-fi","Ciencia ficción"),
            Copy("An eclipse strands a surveyor on a silent moon. Then her radio picks up her own voice, twelve hours ahead.",
                "Un eclipse deja a una exploradora aislada en una luna. Su radio capta su propia voz con doce horas de adelanto."),111),
        Title(1,"Pelagia",2025,Copy("Documentary","Documental"),
            Copy("A research crew follows the sounds of the deep Pacific.","Un equipo científico sigue los sonidos del Pacífico profundo."), episodes = listOf(
                Episode(1,1,Copy("First song","Primer canto"),Copy("A calf learns its pod’s call.","Una cría aprende el canto de su grupo."),41,0),
                Episode(1,2,Copy("Storm front","Tormenta"),Copy("A squall scatters the instruments.","El temporal dispersa los sensores."),38,1),
                Episode(2,1,Copy("Lanterns","Faroles"),Copy("A drifting colony lights up the bay.","Una colonia a la deriva ilumina la bahía."),47,2),
                Episode(2,2,Copy("Last dive","Última inmersión"),Copy("The crew retrieves a lost recorder.","El equipo recupera una grabadora perdida."),39,3))),
        Title(2,"After Rain",2024,Copy("Thriller","Suspenso"),Copy("A courier has one night to find the owner of an unmarked envelope.","Una mensajera tiene una noche para encontrar al dueño de un sobre sin nombre."),97),
        Title(3,"Meridian",2023,Copy("Adventure","Aventura"),Copy("Two sisters retrace a route erased from every map.","Dos hermanas siguen una ruta borrada de todos los mapas."),124),
        Title(4,"Northwood",2026,Copy("Mystery","Misterio"),Copy("Every winter a different cabin appears in the woods.","Cada invierno aparece una cabaña distinta en el bosque."), episodes = listOf(
                Episode(1,1,Copy("The clearing","El claro"),Copy("A ranger finds a light beyond the trail.","Una guardabosques ve una luz al final del camino."),52,4),
                Episode(1,2,Copy("True north","Norte real"),Copy("A broken compass points home.","Una brújula rota apunta a casa."),43,5),
                Episode(1,3,Copy("Still water","Agua quieta"),Copy("A rowboat returns empty.","Un bote regresa vacío."),49,6),
                Episode(1,4,Copy("Night watch","Vigilia"),Copy("Two search teams cross paths.","Dos patrullas se encuentran en el bosque."),55,7))),
        Title(5,"Zenith",2025,Copy("Drama","Drama"),Copy("On the last night at a mountain observatory, two friends keep a childhood promise.","En la última noche del observatorio, dos amigos cumplen una promesa de infancia."),103)
    )
}
