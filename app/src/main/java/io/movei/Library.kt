package io.movei

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import kotlinx.coroutines.launch
import coil.compose.AsyncImage
import java.io.File

private val posters = listOf(R.drawable.art0,R.drawable.art1,R.drawable.art2,R.drawable.art3,R.drawable.art4,R.drawable.art5)
private val frames = listOf(R.drawable.frame0,R.drawable.frame1,R.drawable.frame2,R.drawable.frame3,R.drawable.frame4,R.drawable.frame5,R.drawable.frame6,R.drawable.frame7)
private val edge @Composable get() = Cinema.current.edge.dp
private val gap @Composable get() = Cinema.current.gap.dp
private val palette @Composable get() = MaterialTheme.colorScheme
private val type @Composable get() = MaterialTheme.typography
@Composable private fun Preferences.size() = (Cinema.current.poster * if (large) 1.3f else 1f).dp

@Composable
private fun Modifier.select(action: () -> Unit): Modifier {
    var focus by remember { mutableStateOf(false) }
    val corner = MaterialTheme.shapes.small
    return onFocusChanged { focus = it.isFocused }.clip(corner)
        .border(2.dp,if (focus) palette.secondary else Color.Transparent,corner).clickable(onClick = action)
}

@Composable
fun Library(model: LibraryModel) {
    val prefs by model.preferences.collectAsState()
    Shell(prefs.spanish) { page ->
        var selected by rememberSaveable(page) { mutableIntStateOf(-1) }
        var query by rememberSaveable { mutableStateOf("") }
        val back = { selected = -1 }
        BackHandler(selected != -1) { back() }
        val files by model.videos.collectAsState(emptyList())
        val cards by model.online.cards.collectAsState()
        val shows=remember(files,cards) { groupShows(files,cards) }
        var chosen by rememberSaveable(page) { mutableStateOf<String?>(null) }
        val current=shows.firstOrNull { it.id==chosen }
        val preview=selected == -1 && current==null && shows.isNotEmpty() && (page==Page.Home || page==Page.Shows)
        val top=WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
        val header=top+48.dp
        Box(Modifier.fillMaxSize()) {
            val duration = Cinema.current.transitionMs
            Crossfade(selected,modifier=Modifier.padding(top=if(preview) 0.dp else header),
                animationSpec=tween(duration),label="library") { id ->
                when(id) {
                    -3 -> FileLibrary(model,prefs)
                    -2 -> Settings(prefs,model::change,model.online)
                    -1 -> when {
                        current!=null -> {
                            BackHandler(selected == -1) { chosen=null }
                            ShowDetails(model,prefs,current) { chosen=null }
                        }
                        preview -> SeriesBrowser(model,prefs,shows,page==Page.Home,header) { chosen=it }
                        else -> Browse(model,page,prefs,query,{ query = it },{ selected = it },model::change)
                    }
                    else -> Details(Demo.titles.first { it.id == id },prefs,model::change)
                }
            }
            if(preview) Box(Modifier.fillMaxWidth().height(header+32.dp).background(Brush.verticalGradient(
                0f to Color.Black.copy(.65f), .58f to Color.Black.copy(.36f), 1f to Color.Transparent)))
            Row(Modifier.fillMaxWidth().padding(top=top).height(48.dp).padding(horizontal=gap),
                verticalAlignment=Alignment.CenterVertically) {
                if (selected != -1) IconButton(onClick = back) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack,prefs.label("Back","Volver"))
                }
                Text("move",fontSize=26.sp,fontWeight=FontWeight.Black,letterSpacing=(-1).sp)
                Text("-i",color=palette.secondary,fontSize=26.sp,fontWeight=FontWeight.Black)
                Spacer(Modifier.weight(1f))
                if (selected != -3) {
                    if(files.isEmpty()) Text("DEMO",style=type.labelSmall,color=palette.secondary,letterSpacing=2.sp)
                    TextButton({ selected = -3 }) { Text(prefs.label("Files","Archivos"),color=if(preview) Color.White else palette.secondary) }
                }
                if (selected != -2) IconButton({ selected = -2 }) {
                    Icon(Icons.Default.Settings,prefs.label("Settings","Ajustes"))
                }
            }
        }
    }
}

@Composable
private fun Browse(model:LibraryModel,page: Page, p: Preferences, query: String, edit: (String)->Unit, open: (Int)->Unit, change: (Preferences)->Unit) {
    val titles = Demo.titles
    val movies = titles.filterNot { it.series }
    val shows = titles.filter { it.series }
    val saved = titles.filter { it.id.toString() in p.saved }
    if (page == Page.Home) {
        LazyColumn(contentPadding=PaddingValues(bottom=edge),verticalArrangement=Arrangement.spacedBy(edge)) {
            item { MovieShelf(model,p) }
            if (p.banner) item { Hero(titles.first(),p,change,open) }
            listOf(Page.Saved to saved,Page.Movies to movies,Page.Shows to shows).forEach { (section,set) ->
                if (set.isNotEmpty()) item {
                    Text(p.label(section.en,section.es),Modifier.padding(horizontal=edge),style=type.titleLarge,fontWeight=FontWeight.Bold)
                    Spacer(Modifier.height(gap))
                    LazyRow(contentPadding=PaddingValues(horizontal=edge),horizontalArrangement=Arrangement.spacedBy(gap)) {
                        items(set,key={ it.id }) { t -> Poster(t,p,Modifier.width(p.size())) { open(t.id) } }
                    }
                }
            }
        }
    } else {
        val result = when (page) {
            Page.Saved -> saved
            Page.Shows -> shows
            Page.Movies -> movies
            else -> titles.filter { it.matches(query) }
        }
        Column(Modifier.padding(horizontal=edge),verticalArrangement=Arrangement.spacedBy(gap)) {
            if (page == Page.Search) {
                OutlinedTextField(query,edit,Modifier.fillMaxWidth(),singleLine=true,
                    label={ Text(p.label("Title, episode, year or genre","Título, episodio, año o género")) },
                    trailingIcon={ if (query.isNotEmpty()) IconButton({edit("")}) { Icon(Icons.Default.Clear,p.label("Clear","Borrar")) } })
            } else Text(p.label(page.en,page.es),style=type.headlineMedium,fontWeight=FontWeight.Bold)
            if (result.isEmpty()) Text(if (page == Page.Saved) p.label("Open a title and tap + to save it.","Abre una ficha y toca + para guardarla.")
                else p.label("No results. Try a title or year.","Sin resultados. Prueba con otro título o año."),color=palette.onSurfaceVariant)
            LazyVerticalGrid(GridCells.Adaptive(p.size()),horizontalArrangement=Arrangement.spacedBy(gap),
                verticalArrangement=Arrangement.spacedBy(gap),contentPadding=PaddingValues(bottom=edge)) {
                items(result,key={ it.id }) { t -> Poster(t,p,Modifier.fillMaxWidth()) { open(t.id) } }
            }
        }
    }
}

@Composable
private fun Poster(t: Title,p: Preferences,modifier: Modifier,open: ()->Unit) {
    Box(modifier.aspectRatio(Cinema.current.ratio).select(open)) {
        Image(painterResource(posters[t.id]),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0.4f to Color.Transparent,1f to palette.background.copy(alpha=.95f))))
        Text(t.name,Modifier.align(Alignment.BottomStart).padding(gap),style=type.titleMedium,fontWeight=FontWeight.Bold)
        if(t.id.toString() in p.saved) Icon(Icons.Default.Favorite,p.label("Saved","Guardado"),
            Modifier.align(Alignment.TopEnd).padding(gap).size(20.dp),tint=palette.secondary)
    }
}

@Composable
private fun Hero(t: Title,p: Preferences,change: (Preferences)->Unit,open: ((Int)->Unit)? = null) {
    val key=t.id.toString()
    val saved=key in p.saved
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide=maxWidth>560.dp
        val height=if(wide) 300.dp else 390.dp
        Image(painterResource(posters[t.id]),null,Modifier.fillMaxWidth().height(height),contentScale=ContentScale.Crop,
            alignment=if(wide) Alignment.Center else Alignment.TopCenter)
        val shade=listOf(palette.background,Color.Transparent)
        Box(Modifier.matchParentSize().background(if(wide) Brush.horizontalGradient(shade) else
            Brush.verticalGradient(0.2f to Color.Transparent,.8f to palette.background)))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth(if(wide) .6f else 1f).padding(horizontal=edge,vertical=gap),
            verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Text(t.name.uppercase(),style=type.headlineLarge,fontWeight=FontWeight.Black,letterSpacing=3.sp)
            val length=if(t.series) "${t.seasons.size} "+p.label(if(t.seasons.size==1)"season" else "seasons",if(t.seasons.size==1)"temporada" else "temporadas") else "${t.minutes} min"
            Text("${t.year}   •   ${t.genre(p.spanish)}   •   $length",style=type.labelLarge,color=palette.secondary)
            Text(t.summary(p.spanish),style=type.bodyMedium,maxLines=if(open==null) Int.MAX_VALUE else 3,overflow=TextOverflow.Ellipsis)
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(gap)) {
                if(open!=null) Button({open(t.id)},shape=MaterialTheme.shapes.small,
                    colors=ButtonDefaults.buttonColors(containerColor=palette.secondary)) {
                    Text(p.label("Details","Ver ficha"),fontWeight=FontWeight.Bold)
                }
                FilledTonalButton({change(p.copy(saved=p.saved.toggle(key)))},shape=MaterialTheme.shapes.small,
                    colors=ButtonDefaults.filledTonalButtonColors(containerColor=palette.surfaceVariant,contentColor=palette.onSurface)) {
                    Icon(if(saved) Icons.Default.Check else Icons.Default.Add,null,Modifier.size(18.dp))
                    Text(p.label(" My list"," Mi lista"))
                }
            }
        }
    }
}

@Composable
private fun Details(t: Title,p: Preferences,change: (Preferences)->Unit) {
    var season by rememberSaveable(t.id) { mutableIntStateOf(1) }
    LazyColumn(contentPadding=PaddingValues(bottom=edge),verticalArrangement=Arrangement.spacedBy(gap)) {
        item { Hero(t,p,change) }
        if (!t.series) item {
            val key = "movie-${t.id}"
            ToggleRow(p.label("Watched","Vista"),key in p.watched) { change(p.copy(watched=p.watched.toggle(key))) }
        } else {
            item {
                LazyRow(contentPadding=PaddingValues(horizontal=edge),horizontalArrangement=Arrangement.spacedBy(gap)) {
                    items(t.seasons) { number ->
                        FilterChip(season==number,{ season=number },{ Text(p.label("Season $number","Temporada $number")) })
                    }
                }
            }
            items(t.episodes.filter { it.season==season },key={it.frame}) { ep ->
                val key = "ep-${t.id}-$season-${ep.number}"
                val seen = key in p.watched
                val hide=p.spoilers && !seen
                Row(Modifier.padding(horizontal=edge).fillMaxWidth().select { change(p.copy(watched=p.watched.toggle(key))) }
                    .padding(vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(gap)) {
                    Box(Modifier.fillMaxWidth(.36f).widthIn(max=220.dp).aspectRatio(16/9f)
                        .clip(MaterialTheme.shapes.small).background(palette.surfaceVariant),contentAlignment=Alignment.Center) {
                        if(hide) Icon(Icons.Default.Lock,p.label("Hidden","Oculto"))
                        else Image(painterResource(frames[ep.frame]),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
                    }
                    Column {
                        Text("${ep.number}. ${ep.title(p.spanish)}",style=type.titleMedium)
                        Text("${ep.minutes} min",style=type.labelSmall,color=palette.onSurfaceVariant)
                        if(!hide) Text(ep.summary(p.spanish),style=type.bodySmall,color=palette.onSurfaceVariant)
                        Text(if(seen) p.label("✓ Watched","✓ Visto") else p.label("Mark watched","Marcar como visto"),
                            style=type.labelMedium,color=palette.secondary,modifier=Modifier.padding(top=6.dp))
                    }
                }
            }
        }
        item {
            Text(p.label("Demo only · No video file attached.","Solo demostración · Sin archivo de video."),
                Modifier.padding(horizontal=edge),style=type.bodySmall,color=palette.onSurfaceVariant)
        }
    }
}

@Composable
private fun ToggleRow(label: String,checked: Boolean,modify: ()->Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal=edge).select(modify).padding(vertical=6.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f))
        Switch(checked,onCheckedChange=null)
    }
}

@Composable
private fun Settings(p: Preferences,change: (Preferences)->Unit,online:MetadataModel) {
    var credentials by remember { mutableStateOf(false) }
    if(credentials) Credentials(p,online) { credentials=false }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical=gap)) {
        Text(p.label("Settings","Ajustes"),Modifier.padding(horizontal=edge),style=type.headlineMedium,fontWeight=FontWeight.Bold)
        Text(Cinema.current.name,Modifier.padding(edge),color=palette.secondary,style=type.titleMedium)
        Row(Modifier.padding(horizontal=edge),horizontalArrangement=Arrangement.spacedBy(gap)) {
            FilterChip(!p.spanish,{change(p.copy(spanish=false))},{Text("English")})
            FilterChip(p.spanish,{change(p.copy(spanish=true))},{Text("Español")})
        }
        TextButton({credentials=true},Modifier.padding(horizontal=gap)) { Text(p.label("Integrations · TMDB","Integraciones · TMDB")) }
        ToggleRow(p.label("Featured banner","Portada destacada"),p.banner) {change(p.copy(banner=!p.banner))}
        ToggleRow(p.label("Large posters","Pósteres grandes"),p.large) {change(p.copy(large=!p.large))}
        ToggleRow(p.label("Hide spoilers for unseen episodes","Ocultar detalles de episodios pendientes"),p.spoilers) {change(p.copy(spoilers=!p.spoilers))}
        Text(p.label("Move-i 1.0.0-alpha05 • Local library\nFictional titles and original illustrations. Your list and watched status stay on this device.",
            "Move-i 1.0.0-alpha05 • Biblioteca local\nTítulos ficticios e ilustraciones originales. Tu lista y el historial se guardan en este dispositivo."),
            Modifier.padding(edge),color=palette.onSurfaceVariant,style=type.bodyMedium)
    }
}

@Composable
private fun MovieShelf(model:LibraryModel,p:Preferences) {
    val files by model.videos.collectAsState(emptyList())
    val cards by model.online.cards.collectAsState()
    val mapped=remember(files,cards) {
        files.mapNotNull { file -> cards[file.key]?.takeIf { it.item.sourcePath==file.path && !it.series }?.let { file to it } }
    }
    if(mapped.isEmpty()) return
    var choice by remember { mutableStateOf<LocalVideo?>(null) }
    choice?.let { f -> MatchDialog(f,cards[f.key],p,model.online) { choice=null } }
    Column {
        Text(p.label("Your library","Tu biblioteca"),Modifier.padding(horizontal=edge),style=type.titleLarge)
        LazyRow(contentPadding=PaddingValues(horizontal=edge,vertical=gap),horizontalArrangement=Arrangement.spacedBy(gap)) {

            items(mapped) { (file,card) ->
                Column(Modifier.width(p.size()).select { choice=file }) {
                    val poster=card.data.optString("poster")
                    Box(Modifier.fillMaxWidth().aspectRatio(Cinema.current.ratio).background(palette.surfaceVariant),
                        contentAlignment=Alignment.Center) {
                        if(poster.isBlank()) Text(card.title) else Artwork(model.online,poster,Modifier.fillMaxSize())
                    }
                    Text(card.title,maxLines=1,overflow=TextOverflow.Ellipsis,style=type.titleSmall)

                }
            }
        }

    }
}

private data class Chapter(val file:LocalVideo,val season:Int?,val number:Int,val part:Int,
                           val title:String,val summary:String,val minutes:Int,val card:Card?)
private data class LocalShow(val id:String,val name:String,val episodes:List<Chapter>,val cover:Card?)

private fun groupShows(files:List<LocalVideo>,cards:Map<Pair<String,String>,Card>):List<LocalShow> {
    val groups=linkedMapOf<SeriesKey,MutableList<Chapter>>()
    for(file in files) {
        val card=cards[file.key]?.takeIf { it.item.sourcePath==file.path }
        if(card?.series==false || (card==null && file.episodes.isEmpty())) continue
        val data=card?.data
        val season=if(data!=null && !data.isNull("season")) data.optInt("season") else file.season
        val numbers=data?.numbers()?.takeIf { it.isNotEmpty() } ?: file.lookup().episodes
        for((index,n) in numbers.withIndex()) {
            val ep=data?.optJSONArray("episodes")?.optJSONObject(index)
            groups.getOrPut(file.seriesKey()) { mutableListOf() }.add(Chapter(file,season,n,index,
                ep?.optString("title").orEmpty(),ep?.optString("summary").orEmpty(),ep?.optInt("minutes") ?: 0,card))
        }
    }
    return groups.map { (key,rows) ->
        rows.sortWith(compareBy({it.season ?: Int.MAX_VALUE},{it.number},{it.file.path}))
        val entries=rows.mapNotNull { it.card }
        val base=entries.firstOrNull { it.data.optInt("id")>0 } ?: entries.firstOrNull()
        val cover=base?.let { card ->
            val data=org.json.JSONObject(card.data.toString())
            val related=entries.filter { it.data.optInt("id")==0 || it.data.optInt("id")==data.optInt("id") }
            for(field in listOf("title","poster","background","summary","logo","genres")) {
                val best=related.firstOrNull { it.data.optBoolean("custom_$field") }
                    ?: related.firstOrNull { it.data.optString(field).isNotBlank() }
                if(best!=null) data.put(field,best.data.optString(field))
            }
            card.copy(data=data)
        }
        LocalShow(key.toString(),cover?.title ?: rows.first().file.title,rows,cover)
    }.sortedBy { it.name.lowercase() }
}

@Composable
private fun ShowDetails(model:LibraryModel,p:Preferences,show:LocalShow,back:()->Unit) {
    val seasons=remember(show) { show.episodes.map { it.season ?: -1 }.distinct() }
    var selected by rememberSaveable(show.id) { mutableIntStateOf(seasons.first()) }
    val season=selected.takeIf { it in seasons } ?: seasons.first()
    val rows=remember(show,season) { show.episodes.filter { (it.season ?: -1)==season } }
    var editing by remember { mutableStateOf<Chapter?>(null) }
    val state by model.online.status.collectAsState()
    val scan by model.status.collectAsState()
    val folders by model.folders.collectAsState(emptyList())
    val l=p::label
    val first=rows.first()
    editing?.let { target ->
        val episode=show.episodes.firstOrNull { it.file.key==target.file.key } ?: target
        MatchDialog(episode.file,episode.card,p,model.online) {editing=null}
    }
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal=gap),verticalAlignment=Alignment.CenterVertically) {
            IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack,l("Back","Volver")) }
            Text(show.name,Modifier.weight(1f),style=type.titleLarge,fontWeight=FontWeight.Bold,maxLines=2)
            TextButton({ editing=first },enabled=!state.busy && !scan.busy) {Text(l("Details","Ficha"))}
        }
        LazyRow(contentPadding=PaddingValues(horizontal=edge),horizontalArrangement=Arrangement.spacedBy(gap)) {
            items(seasons) { n ->
                FilterChip(n==season,{selected=n},{Text(when(n) {
                    -1 -> l("Absolute","Absoluta")
                    0 -> l("Specials","Especiales")
                    else -> l("Season $n","Temporada $n")
                })})
            }
        }
        if(state.busy) ProviderStatus(p,model.online)
        key(season) {
            LazyColumn(Modifier.fillMaxWidth(),contentPadding=PaddingValues(horizontal=edge,vertical=gap),
                verticalArrangement=Arrangement.spacedBy(gap)) {
                item {
                    ShowArt(model,p,show,Modifier.fillMaxWidth().heightIn(max=220.dp).aspectRatio(2.35f).clip(MaterialTheme.shapes.medium))
                    Spacer(Modifier.height(gap))
                    Text(show.cover?.data?.optString("summary").orEmpty().ifBlank {
                        l("Open Details to add the series overview.","Abre Ficha para añadir la sinopsis de la serie.")
                    },style=type.bodyMedium,color=palette.onSurfaceVariant)
                }
                items(rows) { ep ->
                    val available=ep.file.present && folders.any { it.uri==ep.file.root && it.available }
                    Row(Modifier.fillMaxWidth().select { editing=ep }.padding(vertical=6.dp),
                        horizontalArrangement=Arrangement.spacedBy(gap),verticalAlignment=Alignment.CenterVertically) {
                        val frame=Modifier.widthIn(max=240.dp).fillMaxWidth(.41f).aspectRatio(16/9f).clip(MaterialTheme.shapes.small)
                        if(p.spoilers) Box(frame.background(palette.surfaceVariant),contentAlignment=Alignment.Center) {
                            Icon(Icons.Default.Lock,l("Hidden","Oculto"))
                        } else EpisodeFrame(model.online,ep.file,ep.part,frame)
                        Column(Modifier.weight(1f)) {
                            Text(l("Episode ","Episodio ")+ep.number,style=type.labelLarge,color=palette.secondary)
                            if(ep.title.isNotBlank()) Text(ep.title,style=type.titleMedium,fontWeight=FontWeight.Bold)
                            if(ep.minutes>0) Text("${ep.minutes} min",style=type.labelSmall)
                            if(!p.spoilers) Text(ep.summary.ifBlank {
                                l("Tap to add an overview","Toca para añadir una sinopsis")
                            },style=type.bodySmall,color=palette.onSurfaceVariant)
                            if(ep.title.isBlank()) Text(ep.file.path.substringAfterLast('/'),style=type.bodySmall,color=palette.onSurfaceVariant)
                            if(!available) Text(l("Unavailable","No disponible"),color=palette.error,style=type.labelSmall)
                        }
                    }
                    HorizontalDivider(color=palette.surfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ShowArt(model:LibraryModel,p:Preferences,show:LocalShow,modifier:Modifier,poster:Boolean=false) {
    val data=show.cover?.data
    val art=data?.optString(if(poster) "poster" else "background").orEmpty()
    val alternate=data?.optString(if(poster) "background" else "poster").orEmpty()
    val file=remember(art,alternate,model.online) {
        listOf(art,alternate).filter { it.isNotBlank() }.map { File(model.online.art,it) }.firstOrNull { it.isFile }
    }
    Box(modifier.background(Brush.linearGradient(listOf(palette.primaryContainer,palette.surface)))) {
        if(file!=null) AsyncImage(file,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
        else if(!p.spoilers) {
            val ep=show.episodes.firstOrNull { it.file.present && it.file.bytes>0 }
            if(ep!=null) EpisodeFrame(model.online,ep.file,ep.part,Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun SeriesBrowser(model:LibraryModel,p:Preferences,shows:List<LocalShow>,home:Boolean,header:Dp,open:(String)->Unit) {
    val pager=rememberPagerState(pageCount={shows.size})
    val index=pager.currentPage.coerceIn(shows.indices)
    val current=shows[index]
    val rail=rememberLazyListState()
    val scope=rememberCoroutineScope()
    val state by model.online.status.collectAsState()
    var settings by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LocalVideo?>(null) }
    var fetching by remember { mutableStateOf<String?>(null) }
    val cards by model.online.cards.collectAsState()
    val l=p::label
    if(settings) Credentials(p,model.online) {settings=false}
    editing?.let { f -> MatchDialog(f,cards[f.key],p,model.online) {editing=null} }
    LaunchedEffect(index) {
        if(rail.layoutInfo.visibleItemsInfo.none { it.index==index }) rail.scrollToItem(index)
    }
    LaunchedEffect(state.busy,state.message,fetching) {
        if(!state.busy && fetching!=null && state.message!=0) {
            if(state.message==5 || state.message==2) editing=shows.find { it.id==fetching }?.episodes?.first()?.file
            if(state.message in 1..4 && state.message!=2) fetching=null
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide=maxWidth>maxHeight
        val heroHeight=if(wide) (maxHeight-if(shows.size>1) 64.dp else 0.dp).coerceAtLeast(header+226.dp)
            else ((maxHeight-header)*.70f).coerceIn(360.dp,580.dp)+header
        val available=heroHeight-header
        val compact=available<335.dp
        val logoHeight=if(wide) (available*.39f).coerceIn(80.dp,184.dp)
            else (available*.32f).coerceIn(104.dp,156.dp)
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                HorizontalPager(pager,Modifier.fillMaxWidth().height(heroHeight),key={shows[it].id}) { page ->
                    val show=shows[page]
                    val data=show.cover?.data
                    val anchor=show.episodes.firstOrNull { it.card?.data?.optInt("id")?.let { id -> id>0 }==true }
                        ?: show.episodes.first()
                    val logo=data?.optString("logo").orEmpty()
                    val year=data?.optInt("year")?.takeIf { it>0 } ?: anchor.file.year
                    val count=show.episodes.size
                    val overview=data?.optString("summary").orEmpty()
                    Box(Modifier.fillMaxSize()) {
                        ShowArt(model,p,show,Modifier.fillMaxSize())
                        Box(Modifier.fillMaxSize().background(if(wide) Brush.horizontalGradient(
                            0f to Color.Black.copy(.88f),.34f to Color.Black.copy(.72f),.78f to Color.Transparent)
                            else Brush.verticalGradient(0f to Color.Transparent,.38f to Color.Black.copy(.45f),.85f to Color.Black)))
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.65f to Color.Transparent,1f to Color.Black.copy(.85f))))
                        Column(Modifier.align(if(wide) Alignment.CenterStart else Alignment.BottomStart)
                            .fillMaxWidth(if(wide) .62f else 1f).padding(top=header)
                            .padding(horizontal=edge,vertical=if(compact) 5.dp else 12.dp),
                            verticalArrangement=Arrangement.spacedBy(if(compact) 4.dp else 8.dp)) {
                            if(logo.isBlank() && !compact) Text("S E R I E S    /    "+(page+1)+"   ·   "+shows.size,
                                style=type.labelMedium,color=palette.secondary,fontWeight=FontWeight.Bold)
                            if(logo.isNotBlank()) AsyncImage(File(model.online.art,logo),show.name,
                                Modifier.fillMaxWidth(.95f).height(logoHeight),alignment=Alignment.CenterStart,contentScale=ContentScale.Fit)
                            else Text(show.name,fontSize=if(compact) 32.sp else 42.sp,lineHeight=44.sp,
                                fontWeight=FontWeight.Black,maxLines=if(compact) 1 else 2,overflow=TextOverflow.Ellipsis,color=Color.White)
                            Text(listOfNotNull(year?.toString(),data?.optString("genres")?.takeIf { it.isNotBlank() },
                                "$count "+l(if(count==1) "episode" else "episodes",if(count==1) "episodio" else "episodios")).joinToString("   ·   "),
                                style=type.labelLarge,maxLines=1,overflow=TextOverflow.Ellipsis,color=Color.White)
                            Text(overview.ifBlank {
                                if(state.linked) l("Find the poster and episode descriptions on TMDB.","Busca la portada y las sinopsis en TMDB.")
                                else l("Connect TMDB for artwork and descriptions, or edit details offline.","Conecta TMDB para obtener portadas y sinopsis o edita la ficha sin conexión.")
                            },modifier=Modifier.weight(1f,fill=false),style=type.bodyMedium,color=Color.White.copy(.94f),maxLines=if(compact) 3 else 5,overflow=TextOverflow.Ellipsis)
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                Button({open(show.id)},shape=MaterialTheme.shapes.small,colors=ButtonDefaults.buttonColors(Color.White,Color.Black),
                                    contentPadding=PaddingValues(horizontal=13.dp)) {
                                    Icon(Icons.Default.List,null,Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(l("Episodes","Episodios"),fontWeight=FontWeight.Bold)
                                }
                                FilledTonalButton({
                                    if(!state.linked) settings=true else {
                                        fetching=show.id
                                        model.online.scrape(anchor.file,p.language)
                                    }
                                },enabled=!state.busy,shape=MaterialTheme.shapes.small,contentPadding=PaddingValues(horizontal=11.dp)) {
                                    if(state.busy) CircularProgressIndicator(Modifier.size(16.dp),strokeWidth=2.dp)
                                    else if(state.linked) Icon(Icons.Default.Refresh,l("Refresh","Actualizar"),Modifier.size(17.dp))
                                    Text(if(state.linked) " TMDB" else l("Connect TMDB","Conectar TMDB"),maxLines=1)
                                }
                                IconButton({editing=anchor.file}) { Icon(Icons.Default.Info,l("Details","Ficha"),tint=Color.White) }
                            }
                            if(fetching==show.id && !state.busy && state.message<0 || fetching==show.id && state.message>=400)
                                Text(l("Could not update. Open Details to retry.","No se pudo actualizar. Abre Ficha para reintentar."),color=palette.error,style=type.bodySmall)
                        }
                    }
                }
            }
            if(!wide || shows.size>1) item {
                if(!wide) Text(l("Your library","Tu biblioteca"),Modifier.padding(horizontal=edge,vertical=8.dp),style=type.titleMedium,fontWeight=FontWeight.Bold)
                LazyRow(state=rail,contentPadding=PaddingValues(horizontal=edge,vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(shows,key={_,s->s.id}) { i,show ->
                        val interaction=remember { MutableInteractionSource() }
                        val hover by interaction.collectIsHoveredAsState()
                        fun preview() { if(i!=pager.currentPage) scope.launch { pager.animateScrollToPage(i) } }
                        LaunchedEffect(hover) { if(hover) preview() }
                        val selected=show.id==current.id
                        val shape=MaterialTheme.shapes.small
                        Box(Modifier.size(if(wide) 136.dp else 106.dp,if(wide) 52.dp else 148.dp)
                            .clip(shape).border(2.dp,if(selected) palette.secondary else Color.Transparent,shape)
                            .onFocusChanged { if(it.isFocused) preview() }.hoverable(interaction)
                            .clickable { if(selected) open(show.id) else preview() }) {
                            ShowArt(model,p,show,Modifier.fillMaxSize(),poster=!wide)
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent,Color.Black.copy(.94f)))))
                            Text(show.name,Modifier.align(Alignment.BottomStart).padding(8.dp),color=Color.White,style=type.labelLarge,maxLines=2,overflow=TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            if(home) item { MovieShelf(model,p) }
        }
    }
}
