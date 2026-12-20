package io.movei

/** A local hint, never a confirmed provider match. Null season means absolute numbering. */
data class Hint(val title: String, val year: Int? = null, val season: Int? = null,
                val episodes: List<Int> = emptyList(), val edition: String? = null)

object Identification {
    private val tags = Regex("""(?i)\s+(?:480p|720p|1080p|2160p|x26[45]|hevc|av1|web[ -]?dl|blu[ -]?ray|latino|dual audio)\b.*$""")
    private val year = Regex("""\s+\(?((?:19|20)\d{2})\)?$""")
    private val edition = Regex("""(?i)\s+(Director'?s Cut|Extended(?: Cut)?|Theatrical Cut)$""")
    private val seasonal = Regex("""(?i)^(.*?)(?:\s*-?\s*\b)(?:s|t|season\s*|temporada\s*)?(\d{1,2})\s*-?\s*(?:episode|cap[ií]tulo|e|x)\s*(\d{1,4})((?:e\d{1,4})*)$""")
    private val folder = Regex("""(?i)(?:season|temporada|s)\s*(\d{1,2})""")
    private val absolute = Regex("""(?i)^(.+?)\s+-\s+(?:(ova|special|especial)\s+)?(\d{1,4})$""")

    fun parse(path: String): Hint {
        val parts = path.replace('\\','/').split('/')
        val base = parts.last().substringBeforeLast('.').replace(Regex("[._ ]+")," ").trim()
        val clean = tags.replace(base,"")
        val parent = parts.dropLast(1).lastOrNull().orEmpty()
        val folderSeason = folder.matchEntire(parent)?.groupValues?.get(1)?.toInt()
        val fallback = if (folderSeason == null) parent else parts.dropLast(2).lastOrNull().orEmpty()
        seasonal.matchEntire(clean)?.let {
            val (name,s,n,tail) = it.destructured
            val episodes = listOf(n.toInt()) + tail.lowercase().split("e").mapNotNull(String::toIntOrNull)
            return Hint(name.trimEnd(' ','-').ifBlank { fallback },season=s.toInt(),episodes=episodes)
        }
        if (folderSeason != null && clean.toIntOrNull() != null && clean.length <= 3)
            return Hint(fallback,season=folderSeason,episodes=listOf(clean.toInt()))
        absolute.matchEntire(clean)?.let {
            val (name,special,n) = it.destructured
            return Hint(name,season=if(special.isBlank()) null else 0,episodes=listOf(n.toInt()))
        }
        val cut = edition.find(clean)?.groupValues?.get(1)
        val name = edition.replace(clean,"")
        val release = year.find(name)?.groupValues?.get(1)?.toInt()
        return Hint(year.replace(name,"").trim(),release,edition=cut)
    }
}
