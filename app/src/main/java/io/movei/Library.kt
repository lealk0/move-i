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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateDpAsState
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
    val screens=rememberSaveableStateHolder()
    Shell(prefs.spanish) { page ->
        var selected by rememberSaveable(page) { mutableIntStateOf(-1) }
        var query by rememberSaveable { mutableStateOf("") }
        val back = { selected = -1 }
        BackHandler(selected != -1) { back() }
        val files by model.videos.collectAsState(emptyList())
        val cards by model.online.cards.collectAsState()
        val shows=remember(files,cards) { groupShows(files,cards) }
        val movies=remember(files,cards) {
            files.mapNotNull { file ->
                val card=cards[file.key]?.takeIf { it.item.sourcePath==file.path }
                if(card?.series ?: file.episodes.isNotEmpty()) null else LocalMovie(file,card)
            }
        }
        var movieId by rememberSaveable { mutableStateOf<String?>(null) }
        val movie=movies.firstOrNull { it.id==movieId }
        if(movie!=null) MovieSheet(movie,model,prefs) { movieId=null }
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
                        preview -> screens.SaveableStateProvider(page.name) {
                            SeriesBrowser(model,prefs,shows,if(page==Page.Home) movies else emptyList(),header,
                                {movieId=it},{chosen=it})
                        }
                        files.isNotEmpty() -> screens.SaveableStateProvider(page.name+"Grid") {
                            Collection(model,prefs,page,shows,movies,query,{query=it},{chosen=it},{movieId=it})
                        }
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
                    if(preview) IconButton({ selected = -3 }) {
                        Icon(painterResource(R.drawable.folder_outline),prefs.label("Files","Archivos"),tint=Color.White)
                    } else TextButton({ selected = -3 }) { Text(prefs.label("Files","Archivos"),color=palette.secondary) }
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
            ListButton(model,p,show.id)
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
private fun SeriesBrowser(model:LibraryModel,p:Preferences,shows:List<LocalShow>,movies:List<LocalMovie>,header:Dp,film:(String)->Unit,open:(String)->Unit) {
    val pager=rememberPagerState(pageCount={shows.size})
    val index=pager.currentPage.coerceIn(shows.indices)
    val current=shows[index]
    val rail=rememberLazyListState()
    val scope=rememberCoroutineScope()
    val state by model.online.status.collectAsState()
    var info by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<LocalVideo?>(null) }
    val cards by model.online.cards.collectAsState()
    val l=p::label
    info?.let { id -> shows.firstOrNull { it.id==id } }?.let { show ->
        Overview(model,p,show,{info=null},{info=null;open(show.id)},{
            info=null
            editing=(show.episodes.firstOrNull { (it.card?.data?.optInt("id") ?: 0)>0 } ?: show.episodes.first()).file
        })
    }
    editing?.let { f -> MatchDialog(f,cards[f.key],p,model.online) {editing=null} }
    LaunchedEffect(index) {
        if(rail.layoutInfo.visibleItemsInfo.none { it.index==index }) rail.scrollToItem(index)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide=maxWidth>maxHeight
        val heroHeight=if(wide) (maxHeight-if(shows.size>1) 70.dp else 0.dp).coerceAtLeast(header+226.dp)
            else ((maxHeight-header)*.66f).coerceIn(335.dp,550.dp)+header
        val available=heroHeight-header
        // Ease into the exact shelf color before the artwork ends. Keep the
        // fade behind text, buttons and posters, even while swiping.
        val shelfColor=palette.background
        val bottomFade=remember(shelfColor) {
            Brush.verticalGradient(
                .54f to shelfColor.copy(alpha=0f),
                .60f to shelfColor.copy(alpha=.05f),
                .68f to shelfColor.copy(alpha=.23f),
                .76f to shelfColor.copy(alpha=.50f),
                .84f to shelfColor.copy(alpha=.77f),
                .92f to shelfColor.copy(alpha=.95f),
                .96f to shelfColor.copy(alpha=.992f),
                .985f to shelfColor,
                1f to shelfColor
            )
        }
        val compact=available<335.dp
        val logoHeight=if(wide) (available*.39f).coerceIn(80.dp,184.dp)
            else (available*.32f).coerceIn(104.dp,156.dp)
        val scroll=rememberLazyListState()
        val cardWidth=if(wide) 134.dp else if(p.large) 136.dp else ((maxWidth-edge*2-24.dp)/3.12f).coerceIn(98.dp,138.dp)
        LazyColumn(Modifier.fillMaxSize(),state=scroll) {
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
                    Box(Modifier.fillMaxSize().graphicsLayer {
                        val shift=kotlin.math.abs(pager.currentPage-page+pager.currentPageOffsetFraction)
                        alpha=1f-.34f*shift.coerceIn(0f,1f)
                    }) {
                        ShowArt(model,p,show,Modifier.fillMaxSize())
                        Box(Modifier.fillMaxSize().background(if(wide) Brush.horizontalGradient(
                            0f to Color.Black.copy(.92f),.32f to Color.Black.copy(.73f),.76f to Color.Transparent)
                            else Brush.verticalGradient(0f to Color.Transparent,.30f to Color.Transparent,.63f to Color.Black.copy(.74f),.97f to Color.Black)))
                        Box(Modifier.matchParentSize().background(bottomFade))
                        Column(Modifier.align(if(wide) Alignment.CenterStart else Alignment.BottomStart)
                            .widthIn(min=316.dp).fillMaxWidth(if(wide) .59f else 1f).padding(top=header)
                            .padding(horizontal=edge,vertical=if(compact) 5.dp else 12.dp),
                            verticalArrangement=Arrangement.spacedBy(if(compact) 4.dp else 8.dp)) {
                            if(logo.isNotBlank()) AsyncImage(File(model.online.art,logo),show.name,
                                Modifier.fillMaxWidth(.95f).height(logoHeight),alignment=Alignment.CenterStart,contentScale=ContentScale.Fit)
                            else Text(show.name,fontSize=if(compact) 32.sp else 42.sp,lineHeight=44.sp,
                                fontWeight=FontWeight.Black,maxLines=if(compact) 1 else 2,overflow=TextOverflow.Ellipsis,color=Color.White)
                            Text(listOfNotNull(year?.toString(),data?.optString("genres")?.split(" · ")?.take(if(wide) 2 else 1)?.joinToString("  ·  ")?.takeIf { it.isNotBlank() },
                                "$count "+l(if(count==1) "episode" else "episodes",if(count==1) "episodio" else "episodios")).joinToString("   ·   "),
                                style=type.labelLarge,maxLines=1,overflow=TextOverflow.Ellipsis,color=Color.White)
                            if(overview.isNotBlank()) Text(overview,Modifier.weight(1f,fill=false).clickable { info=show.id },
                                style=type.bodyMedium,color=Color.White.copy(.88f),maxLines=if(compact) 2 else 3,overflow=TextOverflow.Ellipsis)
                            else TextButton({editing=anchor.file},contentPadding=PaddingValues(0.dp)) {
                                Text(if(state.linked) l("Find details on TMDB","Buscar ficha en TMDB")
                                    else l("Add artwork and descriptions","Añadir portada y sinopsis"))
                            }
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                Button({open(show.id)},Modifier.height(48.dp).widthIn(min=136.dp),
                                    shape=RoundedCornerShape(12.dp),colors=ButtonDefaults.buttonColors(Color.White,Color.Black),
                                    contentPadding=PaddingValues(horizontal=18.dp)) {
                                    Icon(Icons.Default.List,null,Modifier.size(21.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(l("Episodes","Episodios"),fontWeight=FontWeight.Bold)
                                }
                                ListButton(model,p,show.id)
                                FilledIconButton({info=show.id},Modifier.size(48.dp),
                                    colors=IconButtonDefaults.filledIconButtonColors(containerColor=Color.White.copy(.16f),contentColor=Color.White)) {
                                    Icon(Icons.Default.Info,l("Details","Ficha"))
                                }
                            }
                            if(!compact) PositionDots(page,shows.size)
                        }
                    }
                }
            }
            if(!wide || shows.size>1) item {
                if(!wide) Row(Modifier.fillMaxWidth().padding(horizontal=edge,vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
                    Text(l("Your library","Tu biblioteca"),Modifier.weight(1f),style=type.titleLarge,fontWeight=FontWeight.Bold)
                    Text(shows.size.toString(),style=type.labelLarge,color=palette.secondary)
                }
                LazyRow(state=rail,contentPadding=PaddingValues(horizontal=edge,vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(shows,key={_,s->s.id}) { i,show ->
                        val interaction=remember { MutableInteractionSource() }
                        val hover by interaction.collectIsHoveredAsState()
                        fun preview() { if(i!=pager.currentPage) scope.launch { pager.animateScrollToPage(i) } }
                        LaunchedEffect(hover) { if(hover) preview() }
                        val selected=show.id==current.id
                        val shape=RoundedCornerShape(10.dp)
                        Box(Modifier.size(cardWidth,if(wide) 58.dp else cardWidth*1.5f)
                            .clip(shape).border(2.dp,if(selected) palette.secondary else Color.Transparent,shape)
                            .onFocusChanged { if(it.isFocused) preview() }.hoverable(interaction)
                            .clickable { if(selected) open(show.id) else { preview(); scope.launch { scroll.animateScrollToItem(0) } } }) {
                            ShowArt(model,p,show,Modifier.fillMaxSize(),poster=!wide)
                            PosterLabel(show.name,show.id in p.saved)
                        }
                    }
                }
            }
            if(movies.isNotEmpty()) item {
                Text(l("Movies","Películas"),Modifier.padding(horizontal=edge,vertical=8.dp),style=type.titleMedium,fontWeight=FontWeight.Bold)
                LazyRow(contentPadding=PaddingValues(horizontal=edge,vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(gap)) {
                    items(movies,key={it.id}) { movie ->
                        MoviePoster(model,p,movie,Modifier.width(if(p.large) 138.dp else 106.dp)) { film(movie.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Collection(model:LibraryModel,p:Preferences,page:Page,shows:List<LocalShow>,movies:List<LocalMovie>,
                       query:String,edit:(String)->Unit,open:(String)->Unit,film:(String)->Unit) {
    val l=p::label
    val term=if(page==Page.Search) searchKey(query) else ""
    val results=remember(page,term,shows,p.saved) {
        shows.filter { show ->
            page!=Page.Movies && (page!=Page.Saved || show.id in p.saved) &&
                (term.isBlank() || searchKey(listOf(show.name,show.cover?.data?.optString("genres").orEmpty(),
                    show.cover?.data?.optString("year") ?: show.episodes.first().file.year?.toString().orEmpty()).joinToString(" ")).contains(term)
                    || show.episodes.any { searchKey(it.title).contains(term) })
        }
    }
    val films=remember(page,term,movies,p.saved) {
        movies.filter { m ->
            page!=Page.Shows && (page!=Page.Saved || m.id in p.saved) &&
                (term.isBlank() || searchKey(listOf(m.name,m.card?.data?.optString("genres").orEmpty(),
                    m.card?.data?.optString("year") ?: m.file.year?.toString().orEmpty()).joinToString(" ")).contains(term))
        }
    }
    Column(Modifier.padding(horizontal=edge),verticalArrangement=Arrangement.spacedBy(gap)) {
        Text(if(page==Page.Home) l("Your library","Tu biblioteca") else l(page.en,page.es),
            style=type.headlineSmall,fontWeight=FontWeight.Bold)
        if(page==Page.Search) OutlinedTextField(query,edit,Modifier.fillMaxWidth(),singleLine=true,
            shape=RoundedCornerShape(16.dp),leadingIcon={ Icon(Icons.Default.Search,null) },
            placeholder={ Text(l("Title, episode, year or genre","Título, episodio, año o género")) },
            trailingIcon={ if(query.isNotEmpty()) IconButton({edit("")}) {Icon(Icons.Default.Clear,l("Clear","Borrar"))} })
        if(results.isEmpty() && films.isEmpty()) Text(when(page) {
            Page.Saved -> l("Tap + on a series or movie to save it here.","Toca + en una serie o película para guardarla aquí.")
            Page.Movies -> l("No movies in your folders.","No hay películas en tus carpetas.")
            Page.Shows -> l("No series in your folders.","No hay series en tus carpetas.")
            else -> l("No results in your library.","Sin resultados en tu biblioteca.")
        },color=palette.onSurfaceVariant)
        val grid=rememberLazyGridState()
        LaunchedEffect(term) { if(grid.firstVisibleItemIndex>0) grid.scrollToItem(0) }
        LazyVerticalGrid(GridCells.Adaptive(if(p.large) 144.dp else 100.dp),state=grid,
            horizontalArrangement=Arrangement.spacedBy(gap),verticalArrangement=Arrangement.spacedBy(gap),
            contentPadding=PaddingValues(bottom=edge)) {
            items(results,key={it.id}) { show ->
                Box(Modifier.fillMaxWidth().aspectRatio(2/3f).select {open(show.id)}) {
                    ShowArt(model,p,show,Modifier.fillMaxSize(),poster=true)
                    PosterLabel(show.name,show.id in p.saved)
                }
            }
            items(films,key={it.id}) { m -> MoviePoster(model,p,m,Modifier.fillMaxWidth()) { film(m.id) } }
        }
    }
}

@Composable
private fun PositionDots(page:Int,total:Int) {
    if(total<2) return
    val size=minOf(7,total)
    val start=(page-size/2).coerceIn(0,total-size)
    Row(Modifier.padding(vertical=4.dp),horizontalArrangement=Arrangement.spacedBy(5.dp),
        verticalAlignment=Alignment.CenterVertically) {
        repeat(size) { i ->
            val selected=i+start==page
            val width by animateDpAsState(if(selected) 18.dp else 5.dp,label="Series position")
            Box(Modifier.size(width,5.dp).background(if(selected) palette.secondary else Color.White.copy(.42f),CircleShape))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Overview(model:LibraryModel,p:Preferences,show:LocalShow,close:()->Unit,episodes:()->Unit,manage:()->Unit) {
    val l=p::label
    val data=show.cover?.data
    ModalBottomSheet(onDismissRequest=close,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal=edge).padding(bottom=24.dp),
            verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement=Arrangement.spacedBy(16.dp),verticalAlignment=Alignment.CenterVertically) {
                ShowArt(model,p,show,Modifier.width(96.dp).aspectRatio(2/3f).clip(RoundedCornerShape(10.dp)),poster=true)
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(show.name,style=type.headlineSmall,fontWeight=FontWeight.Bold)
                    val year=data?.optInt("year")?.takeIf { it>0 } ?: show.episodes.first().file.year
                    val meta=listOfNotNull(year,data?.optString("genres")?.takeIf { it.isNotBlank() }).joinToString("  ·  ")
                    if(meta.isNotEmpty()) Text(meta,style=type.bodySmall,color=palette.onSurfaceVariant)
                    Text(l("Episodes","Episodios")+"  ·  "+show.episodes.size,color=palette.secondary,style=type.labelLarge)
                }
            }
            Text(data?.optString("summary").orEmpty().ifBlank {
                l("Find artwork and descriptions on TMDB or edit them offline.","Busca imágenes y sinopsis en TMDB o edítalas sin conexión.")
            },style=type.bodyMedium)
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(gap)) {
                Button(episodes,Modifier.weight(1f),colors=ButtonDefaults.buttonColors(Color.White,Color.Black)) {
                    Text(l("Episodes","Episodios"))
                }
                ListButton(model,p,show.id)
            }
            TextButton(manage) {Text(l("Edit details & TMDB","Editar ficha y TMDB"))}
        }
    }
}
