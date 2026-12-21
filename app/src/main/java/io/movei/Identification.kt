package io.movei
data class Hint(val title: String, val year: Int? = null, val season: Int? = null,
                val episodes: List<Int> = emptyList(), val edition: String? = null)

object Identification {
    private val separators = Regex("""[._\s]+""")
    private val technical = """(?:480p|720p|1080[pi]|2160p|4k|x26[45]|h ?26[45]|hevc|av1|web[ -]?(?:dl|rip)|blu[ -]?ray|brrip|dvdrip|hdr10?\+?|hdr|sdr|aac\d*|dts|flac|dual audio)"""
    private val tags = Regex("""(?i)\s+$technical\b.*$""")
    private val bracket = Regex("""(?i)\s*\[(?:$technical(?:[ -].*)?|latino|multi|[0-9a-f]{8})]$""")
    private val group = Regex("""^\[[^\]]{1,64}]\s+""")
    private val year = Regex("""\s+(?:\(|\[)?((?:19|20)\d{2})(?:\)|])?$""")
    private val edition = Regex("""(?i)\s+(Director'?s Cut|Extended(?: Cut)?|Theatrical Cut|Edición extendida)$""")
    private val seasonal = Regex("""(?i)\b(?:(?:s|t|season|temporada)\s*((?:19|20)\d{2}|\d{1,2})\s*-?\s*(?:episode|episodio|cap[ií]tulo|ep|e)\s*|((?:19|20)\d{2}|\d{1,2})x)(\d{1,4})((?:ep?\d{1,4})*)(?:\s+(?!-?\s*(?:e\d|s\d|\d{1,2}x)).+)?$""")
    private val folder = Regex("""(?i)(?:season|temporada|s)\s*((?:19|20)\d{2}|\d{1,2})""")
    private val numbered = Regex("""(?i)(?:episode|episodio|cap[ií]tulo|ep|e)?\s*(\d{1,3})(?:\s+-\s+.*)?""")
    private val absolute = Regex("""(?i)^(.+?)\s+-\s+(?:(ova|special|especial)\s+)?(\d{1,4})$""")
    private val language = Regex("""(?i)\s+(latino|multi|castellano)$""")
    private fun normalizePart(s: String) = separators.replace(s," ").trim()

    private val release=Regex("""\s+[\[(]((?:19|20)\d{2})[)\]]$""")
    private val bareEpisode=Regex("""(?i)(?:ep|episode|episodio|cap[ií]tulo|e)\s*(\d{1,4})(?:\s+-\s+.*)?""")
    private fun series(raw:String,season:Int?,numbers:List<Int>,parent:String):Hint {
        val title=group.replace(raw,"")
        val year=release.find(title)
        val folderDate=release.find(parent)
        val base=release.replace(title,"")
        val inherited=if(base.equals(release.replace(parent,""),true)) folderDate else null
        return Hint(base,(year ?: inherited)?.groupValues?.get(1)?.toInt(),season,numbers)
    }

    fun parse(path: String): Hint {
        val parts = path.replace('\\','/').split('/')
        var clean = normalizePart(parts.last().substringBeforeLast('.'))
        while (bracket.containsMatchIn(clean)) clean = bracket.replace(clean,"").trim()
        clean = tags.replace(clean,"").trim()
        val withoutLanguage = language.replace(clean,"")
        if (year.containsMatchIn(withoutLanguage) || seasonal.containsMatchIn(withoutLanguage))
            clean = withoutLanguage
        val parent = normalizePart(parts.getOrNull(parts.lastIndex-1).orEmpty())
        val folderSeason = folder.matchEntire(parent)?.groupValues?.get(1)?.toInt()
        val fallback = if (folderSeason == null) parent else normalizePart(parts.getOrNull(parts.lastIndex-2).orEmpty())
        seasonal.find(clean)?.let {
            val (season,x,first,tail) = it.destructured
            val name = clean.take(it.range.first).trimEnd(' ','-').ifBlank { fallback }
            val episodes = listOf(first.toInt()) + tail.lowercase().split(Regex("ep?")).mapNotNull(String::toIntOrNull)
            return series(name, (season+x).toInt(), episodes, fallback)
        }
        if (folderSeason != null) numbered.matchEntire(clean)?.let {
            return series(fallback,folderSeason,listOf(it.groupValues[1].toInt()),fallback)
        }
        bareEpisode.matchEntire(clean)?.let {
            return series(fallback,folderSeason,listOf(it.groupValues[1].toInt()),fallback)
        }
        absolute.matchEntire(clean)?.let {
            val (name,special,n) = it.destructured
            if (special.isNotEmpty() || n.toInt() !in 1900..2099)
                return Hint(group.replace(name,""),season=if(special.isBlank()) null else 0,episodes=listOf(n.toInt()))
        }
        val cut = edition.find(clean)?.groupValues?.get(1)
        val name = edition.replace(clean,"")
        val release = year.find(name)?.groupValues?.get(1)?.toInt()
        return Hint(year.replace(name,"").trimEnd(' ','-'),release,edition=cut)
    }
}
