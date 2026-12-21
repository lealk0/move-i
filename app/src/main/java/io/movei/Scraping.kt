package io.movei

import org.json.JSONObject

/** Title comparisons ignore punctuation and accents, but keep numbers and word boundaries. */
private val punctuation=Regex("[^\\p{L}\\p{N}]+")
fun searchKey(title:String)=normalize(title).replace(punctuation," ").trim()

private fun similarity(a:String,b:String):Int {
    if(a.isEmpty() || b.isEmpty()) return 0
    if(a==b) return 100
    if(a.length>200 || b.length>200) return 0
    val row=IntArray(b.length+1) { it }
    for(i in a.indices) {
        var diagonal=row[0]
        row[0]=i+1
        for(j in b.indices) {
            val prior=row[j+1]
            row[j+1]=minOf(prior+1,row[j]+1,diagonal+if(a[i]==b[j]) 0 else 1)
            diagonal=prior
        }
    }
    return 100-row.last()*100/maxOf(a.length,b.length)
}

fun Lookup.score(hit:Candidate):Int {
    if(tv!=hit.tv) return 0
    val target=searchKey(title)
    val titleScore=maxOf(similarity(target,searchKey(hit.title)),similarity(target,searchKey(hit.original)))
    return when {
        year!=null && hit.year!=year -> titleScore-25
        year==null && titleScore!=100 -> titleScore-10
        else -> titleScore
    }
}

fun Lookup.ranked(hits:List<Candidate>)=hits.distinctBy { it.tv to it.id }.sortedByDescending { score(it) }

fun Lookup.uniqueMatch(results:List<Candidate>):Candidate? {
    if(title.isBlank() || tv && (season==null || episodes.isEmpty())) return null
    val sorted=ranked(results)
    val best=sorted.firstOrNull() ?: return null
    val score=score(best)
    if(score<90 || (year!=null && best.year!=year)) return null
    if(score<100 && (year==null || searchKey(title).length<8 ||
        Regex("\\d+").findAll(title).map { it.value }.toList()!=Regex("\\d+").findAll(best.title).map { it.value }.toList())) return null
    if(sorted.size>1 && score-score(sorted[1])<8) return null
    return best
}

data class SeriesKey(val root:String,val directory:String,val title:String,val year:Int?)
private val seasonFolder=Regex("""(?i)(season|temporada|s)[ ._]*\d{1,4}""")
fun LocalVideo.seriesKey():SeriesKey {
    val parent=path.substringBeforeLast('/',"")
    val directory=if(seasonFolder.matches(parent.substringAfterLast('/'))) parent.substringBeforeLast('/',"") else parent
    return SeriesKey(root,directory,searchKey(title),year)
}

fun JSONObject.linkedCandidate():Candidate? {
    val id=optInt("id")
    if(id<=0) return null
    return Candidate(id,optString("title"),optString("original"),optInt("year").takeIf { it>0 },optString("summary"),optBoolean("tv"))
}

fun JSONObject.numbers():List<Int> {
    val array=optJSONArray("episodes") ?: return emptyList()
    return List(array.length()) { array.getJSONObject(it).getInt("number") }
}

fun JSONObject.protect(field:String,value:String) {
    put(field,value)
    put("custom_$field",true)
}

/** Re-fetching cannot silently erase an edited field or a custom image. */
fun JSONObject.keepEdits(previous:JSONObject?):JSONObject {
    if(previous==null) return this
    for(field in listOf("poster","background","logo")) if(optString(field).isBlank() && optInt("id")==previous.optInt("id")) put(field,previous.optString(field))
    for(field in listOf("title","summary","poster","background")) {
        if(previous.optBoolean("custom_$field")) protect(field,previous.optString(field))
    }
    if(optInt("id")==previous.optInt("id") && optInt("season")==previous.optInt("season") || previous.optInt("id")==0) {
        val old=previous.optJSONArray("episodes")
        val fresh=optJSONArray("episodes")
        if(old!=null && fresh!=null) for(i in 0 until fresh.length()) {
            val ep=fresh.getJSONObject(i)
            val saved=(0 until old.length()).map { old.getJSONObject(it) }
                .firstOrNull { it.optInt("number")==ep.optInt("number") } ?: continue
            if(saved.optBoolean("custom_summary")) ep.protect("summary",saved.optString("summary"))
            else if(ep.optString("summary").isBlank()) ep.put("summary",saved.optString("summary"))
        }
    }
    if(previous.optBoolean("reuseSeries") && previous.optInt("id")==optInt("id")) put("reuseSeries",true)
    return this
}

data class DownloadOptions(val poster:Boolean=true,val background:Boolean=true) {
    fun accepts(size:String)=when(size) {
        "w342" -> poster
        "w780","w500" -> background
        else -> false
    }
}

val episodeOrder = compareBy<LocalVideo>({ searchKey(it.title) },{ it.year ?: 0 },
    { it.season ?: Int.MAX_VALUE },{ it.episodes.substringBefore(',').toIntOrNull() ?: Int.MAX_VALUE },{ it.path })
