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
        Column {
            Row(Modifier.fillMaxWidth().padding(horizontal = gap),verticalAlignment=Alignment.CenterVertically) {
                if (selected != -1) IconButton(onClick = back) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack,prefs.label("Back","Volver"))
                }
                Text("move",fontSize=26.sp,fontWeight=FontWeight.Black,letterSpacing=(-1).sp)
                Text("-i",color=palette.secondary,fontSize=26.sp,fontWeight=FontWeight.Black)
                Spacer(Modifier.weight(1f))
                if (selected != -3) {
                    Text("DEMO",style=type.labelSmall,color=palette.secondary,letterSpacing=2.sp)
                    TextButton({ selected = -3 }) { Text(prefs.label("Files","Archivos"),color=palette.secondary) }
                }
                if (selected != -2) IconButton({ selected = -2 }) {
                    Icon(Icons.Default.Settings,prefs.label("Settings","Ajustes"))
                }
            }
            val duration = Cinema.current.transitionMs
            Crossfade(selected, animationSpec=tween(duration),label="library") { id ->
                when(id) {
                    -3 -> FileLibrary(model,prefs)
                    -2 -> Settings(prefs,model::change,model.online)
                    -1 -> Browse(model,page,prefs,query,{ query = it },{ selected = it },model::change)
                    else -> Details(Demo.titles.first { it.id == id },prefs,model::change)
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
            item { LocalShelf(model,p) }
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
        Text(p.label("Move-i 1.0.0-alpha04 • Local library\nFictional titles and original illustrations. Your list and watched status stay on this device.",
            "Move-i 1.0.0-alpha04 • Biblioteca local\nTítulos ficticios e ilustraciones originales. Tu lista y el historial se guardan en este dispositivo."),
            Modifier.padding(edge),color=palette.onSurfaceVariant,style=type.bodyMedium)
    }
}

@Composable
private fun LocalShelf(model:LibraryModel,p:Preferences) {
    val files by model.videos.collectAsState(emptyList())
    val cards by model.online.cards.collectAsState()
    val mapped=remember(files,cards) {
        files.mapNotNull { file -> cards[file.key]?.takeIf { it.item.sourcePath==file.path }?.let { file to it } }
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
                    if(card.series) {
                        val eps=card.data.getJSONArray("episodes")
                        val nums=(0 until eps.length()).joinToString(", ") { eps.getJSONObject(it).optInt("number").toString() }
                        Text("S"+card.data.optInt("season")+" · E"+nums,color=palette.secondary)
                    }
                }
            }
        }
        Text(p.label("Demo collection","Colección de muestra"),Modifier.padding(horizontal=edge),style=type.labelMedium,color=palette.onSurfaceVariant)
    }
}
