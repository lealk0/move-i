package io.movei

import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

private val colors @Composable get()=MaterialTheme.colorScheme
private val fonts @Composable get()=MaterialTheme.typography
private val inset @Composable get()=Cinema.current.edge.dp
private val corners=RoundedCornerShape(10.dp)

internal fun LocalShow.tileInfo(p:Preferences):String {
    val n=episodes.size
    val year=cover?.data?.optInt("year")?.takeIf { it>0 } ?: episodes.firstOrNull()?.file?.year
    return listOfNotNull(year, p.count(n)).joinToString("  ·  ")
}

internal fun LocalMovie.tileInfo(p:Preferences):String {
    val data=card?.data
    val length=data?.optInt("minutes")?.takeIf { it>0 }?.let { "$it min" }
    val genre=data?.optString("genres")?.substringBefore(" · ")?.takeIf { it.isNotBlank() }
    return listOfNotNull(data?.optInt("year")?.takeIf { it>0 } ?: file.year,
        length ?: genre ?: p.label("Movie","Película")).joinToString("  ·  ")
}

@Composable
internal fun WideTile(name:String,saved:Boolean,width:Dp,info:String,selected:Boolean=false,
                      preview:()->Unit={},open:()->Unit,art:@Composable ()->Unit) {
    val interaction=remember { MutableInteractionSource() }
    val hover by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val active=focused || hover
    val expanded=active || selected || pressed
    val latestPreview by rememberUpdatedState(preview)
    LaunchedEffect(active) {
        if(active) {
            kotlinx.coroutines.delay(110)
            latestPreview()
        }
    }
    val scale by animateFloatAsState(when { pressed->.98f; active->1.075f; selected->1.025f; else->1f },
        tween(if(pressed) 85 else 210),label="Tile focus")
    val shape=RoundedCornerShape(8.dp)
    Box(Modifier.width(width).aspectRatio(16/9f).zIndex(if(active) 2f else if(selected) 1f else 0f)
        .graphicsLayer { scaleX=scale;scaleY=scale }
        .clip(shape).background(colors.surfaceVariant)
        .border(2.dp,when {active->Color.White; selected->colors.secondary; else->Color.Transparent},shape)
        .onFocusChanged { focused=it.isFocused }
        .clickable(interactionSource=interaction,indication=null,onClick=open)) {
        art()
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            .12f to Color.Transparent,.50f to Color.Black.copy(.24f),
            .79f to Color.Black.copy(.74f),1f to Color.Black.copy(.94f))))
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal=10.dp,vertical=7.dp)) {
            Text(name,style=fonts.labelLarge,fontWeight=FontWeight.Bold,color=Color.White,
                maxLines=1,overflow=TextOverflow.Ellipsis)
            AnimatedVisibility(visible=expanded) {
                Text(info,style=fonts.labelSmall,color=Color.White.copy(.90f),
                    maxLines=1,overflow=TextOverflow.Ellipsis)
            }
        }
        if(saved) Icon(Icons.Default.Check,null,Modifier.align(Alignment.TopEnd).padding(6.dp)
            .background(colors.primary,RoundedCornerShape(20.dp)).padding(3.dp).size(14.dp),tint=Color.White)
    }
}

@Composable
internal fun MovieArt(model:LibraryModel,p:Preferences,movie:LocalMovie) {
    val data=movie.card?.data
    val path=data?.optString("background").orEmpty().ifBlank { data?.optString("poster").orEmpty() }
    if(path.isNotBlank()) Artwork(model.online,path,Modifier.fillMaxSize())
    else if(!p.spoilers && movie.file.bytes>0) EpisodeFrame(model.online,movie.file,0,Modifier.fillMaxSize())
}

private fun Preferences.seasonName(n:Int)=when(n) {
    -1 -> label("Absolute","Absoluta")
    0 -> label("Specials","Especiales")
    else -> label("Season $n","Temporada $n")
}
private fun Preferences.count(n:Int)=if(n==1) label("1 episode","1 episodio") else label("$n episodes","$n episodios")
private val Chapter.mark get()="episode:"+file.root+"|"+file.docId+"|"+number

@Composable
private fun SeasonPicker(p:Preferences,seasons:List<Int>,season:Int,choose:(Int)->Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        if(seasons.size==1) Text(p.seasonName(season),style=fonts.titleSmall,color=colors.secondary)
        else TextButton({ expanded=true },shape=corners,
            colors=ButtonDefaults.textButtonColors(containerColor=colors.surfaceVariant,contentColor=colors.onSurface),
            contentPadding=PaddingValues(horizontal=14.dp)) {
            Text(p.seasonName(season),fontWeight=FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Default.ArrowDropDown,null)
        }
        if(expanded) {
            val menuScroll=rememberScrollState()
            DropdownMenu(expanded=true,onDismissRequest={expanded=false},scrollState=menuScroll,
                modifier=Modifier.heightIn(max=330.dp).widthIn(min=190.dp)) {
                for(n in seasons) DropdownMenuItem(
                    text={Text(p.seasonName(n),color=if(n==season) colors.secondary else colors.onSurface)},
                    trailingIcon={if(n==season) Icon(Icons.Default.Check,null,tint=colors.secondary)},
                    onClick={expanded=false;choose(n)})
            }
        }
    }
}

@Composable
private fun Tabs(p:Preferences,tab:Int,modifier:Modifier,select:(Int)->Unit) {
    val labels=listOf(p.label("Episodes","Episodios"),p.label("Related","Relacionados"),p.label("Details","Detalles"))
    Row(modifier.selectableGroup().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(20.dp)) {
        labels.forEachIndexed { i,name ->
            val current=tab==i
            Box(Modifier.height(48.dp).width(IntrinsicSize.Max).selectable(current,role=Role.Tab,onClick={select(i)}),
                contentAlignment=Alignment.Center) {
                Text(name,style=fonts.titleSmall,fontWeight=if(current) FontWeight.Bold else FontWeight.Medium,
                    color=if(current) colors.onSurface else colors.onSurfaceVariant)
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp)
                    .background(if(current) colors.secondary else Color.Transparent,corners))
            }
        }
    }
}

@Composable
internal fun ShowDetails(model:LibraryModel,p:Preferences,show:LocalShow,shows:List<LocalShow>,movies:List<LocalMovie>,
                         back:()->Unit,files:()->Unit,open:(String)->Unit,film:(String)->Unit) {
    val seasons=remember(show) { show.episodes.map { it.season ?: -1 }.distinct() }
    var selected by rememberSaveable(show.id) { mutableIntStateOf(seasons.first()) }
    val season=selected.takeIf { it in seasons } ?: seasons.first()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Chapter?>(null) }
    var inspecting by rememberSaveable { mutableStateOf<String?>(null) }
    val folders by model.folders.collectAsState(emptyList())
    val sections=rememberSaveableStateHolder()
    val l=p::label
    editing?.let { target ->
        val fresh=show.episodes.firstOrNull { it.mark==target.mark } ?: target
        MatchDialog(fresh.file,fresh.card,p,model.online) { editing=null }
    }
    inspecting?.let { key -> show.episodes.firstOrNull { it.mark==key } }?.let { ep ->
        EpisodeSheet(model,p,ep,{ inspecting=null },{ inspecting=null;editing=ep })
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide=maxWidth>=560.dp
        val usable=maxWidth-inset*2
        val frameWidth=if(wide) (usable*.28f).coerceAtMost(226.dp)
            else (usable*.37f).coerceAtMost(150.dp)
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically) {
                IconButton(back) {Icon(Icons.AutoMirrored.Filled.ArrowBack,l("Back","Volver"))}
                Text(show.name,Modifier.weight(1f).padding(end=8.dp),style=if(wide) fonts.titleLarge else fonts.titleMedium,
                    fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                ListButton(model,p,show.id)
                IconButton(files) {Icon(painterResource(R.drawable.folder_outline),l("Files","Archivos"))}
            }
            Row(Modifier.fillMaxWidth().padding(horizontal=inset),verticalAlignment=Alignment.CenterVertically) {
                Tabs(p,tab,Modifier.weight(1f)) { tab=it }
                if(wide && tab==0) SeasonPicker(p,seasons,season) { selected=it }
            }
            val page=tab to if(tab==0) season else 0
            Crossfade(page,modifier=Modifier.weight(1f).fillMaxWidth(),
                animationSpec=tween(Cinema.current.transitionMs),label="Series section") { (section,n) ->
                sections.SaveableStateProvider("$section/$n") {
                    when(section) {
                        0 -> {
                            val rows=remember(show,n) { show.episodes.filter { (it.season ?: -1)==n } }
                            Column {
                                if(!wide) Row(Modifier.fillMaxWidth().padding(horizontal=inset).heightIn(min=52.dp),
                                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                                    SeasonPicker(p,seasons,n) { selected=it }
                                    Text(p.count(rows.size),style=fonts.labelMedium,color=colors.onSurfaceVariant)
                                }
                                LazyColumn(Modifier.fillMaxWidth(),contentPadding=PaddingValues(horizontal=inset-6.dp,vertical=8.dp),
                                    verticalArrangement=Arrangement.spacedBy(if(wide) 6.dp else 10.dp)) {
                                    items(rows,key={it.mark}) { ep ->
                                        val available=ep.file.present && folders.any {it.uri==ep.file.root && it.available}
                                        EpisodeRow(model,p,ep,available,wide,frameWidth) { inspecting=ep.mark }
                                    }
                                }
                            }
                        }
                        1 -> Related(model,p,show,shows,movies,open,film)
                        else -> SeriesInfo(model,p,show,wide) {
                            editing=show.episodes.firstOrNull { it.card!=null } ?: show.episodes.first()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeImage(model:LibraryModel,p:Preferences,ep:Chapter,modifier:Modifier) {
    val watched=ep.mark in p.watched
    Box(modifier.aspectRatio(16/9f).clip(corners).background(colors.surfaceVariant)) {
        if(p.spoilers && !watched) Icon(Icons.Default.Lock,p.label("Hidden","Oculto"),Modifier.align(Alignment.Center))
        else EpisodeFrame(model.online,ep.file,ep.part,Modifier.fillMaxSize())
        if(watched) Icon(Icons.Default.Check,p.label("Watched","Visto"),
            Modifier.align(Alignment.TopEnd).padding(6.dp).background(colors.primary,corners).padding(3.dp).size(16.dp),tint=Color.White)
        if(ep.minutes>0) Text("${ep.minutes} min",Modifier.align(Alignment.BottomEnd).padding(5.dp)
            .background(Color.Black.copy(.8f),RoundedCornerShape(4.dp)).padding(horizontal=5.dp,vertical=2.dp),
            style=fonts.labelSmall,color=Color.White)
    }
}

@Composable
private fun EpisodeRow(model:LibraryModel,p:Preferences,ep:Chapter,available:Boolean,wide:Boolean,frameWidth:Dp,open:()->Unit) {
    var focused by remember { mutableStateOf(false) }
    val description=if(p.spoilers && ep.mark !in p.watched) "" else ep.summary
    val title=ep.title.ifBlank { ep.file.path.substringAfterLast('/') }
    Column(Modifier.fillMaxWidth().clip(corners).background(if(focused) colors.surfaceVariant else Color.Transparent)
        .border(2.dp,if(focused) colors.secondary else Color.Transparent,corners)
        .onFocusChanged {focused=it.isFocused}.clickable(onClick=open).padding(6.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(if(wide) 18.dp else 12.dp)) {
            EpisodeImage(model,p,ep,Modifier.width(frameWidth))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(p.label("Episode ","Episodio ")+ep.number,style=fonts.labelMedium,color=colors.secondary)
                Text(title,style=if(wide) fonts.titleMedium else fonts.titleSmall,fontWeight=FontWeight.Bold,
                    maxLines=2,overflow=TextOverflow.Ellipsis)
                if(!available) Text(p.label("Unavailable","No disponible"),style=fonts.labelSmall,color=colors.error)
                if(wide && description.isNotBlank()) Text(description,style=fonts.bodyMedium,
                    color=colors.onSurfaceVariant,maxLines=3,overflow=TextOverflow.Ellipsis)
            }
        }
        if(!wide && description.isNotBlank()) Text(description,Modifier.padding(top=9.dp),style=fonts.bodyMedium,
            color=colors.onSurfaceVariant,maxLines=3,overflow=TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EpisodeSheet(model:LibraryModel,p:Preferences,ep:Chapter,close:()->Unit,edit:()->Unit) {
    val l=p::label
    val watched=ep.mark in p.watched
    ModalBottomSheet(onDismissRequest=close,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=inset).padding(bottom=18.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(p.seasonName(ep.season ?: -1)+"   ·   "+l("Episode ","Episodio ")+ep.number,style=fonts.labelLarge,color=colors.secondary)
            Text(ep.title.ifBlank {ep.file.path.substringAfterLast('/')},style=fonts.headlineSmall,fontWeight=FontWeight.Bold)
            EpisodeImage(model,p,ep,Modifier.align(Alignment.CenterHorizontally).widthIn(max=380.dp).fillMaxWidth())
            if(!p.spoilers || watched) Text(ep.summary.ifBlank {l("No overview available.","Sin sinopsis disponible.")},style=fonts.bodyMedium)
            Button({model.change(p.copy(watched=p.watched.toggle(ep.mark)))}) {
                Text(if(watched) l("Mark unwatched","Marcar como pendiente") else l("Mark watched","Marcar como visto"))
            }
            TextButton(edit) {Text(l("Edit details & TMDB","Editar ficha y TMDB"))}
        }
    }
}

private fun Card?.genreSet()=this?.data?.optString("genres").orEmpty().split('·')
    .map { searchKey(it) }.filter { it.isNotBlank() }.toSet()

@Composable
private fun Related(model:LibraryModel,p:Preferences,show:LocalShow,shows:List<LocalShow>,movies:List<LocalMovie>,
                    open:(String)->Unit,film:(String)->Unit) {
    val genres=remember(show) {show.cover.genreSet()}
    val relatedShows=remember(show,shows) {
        shows.filter { it.id!=show.id && it.cover.genreSet().any(genres::contains) }
            .sortedByDescending { it.cover.genreSet().intersect(genres).size }
    }
    val relatedMovies=remember(show,movies) {
        movies.filter { it.card.genreSet().any(genres::contains) }
            .sortedByDescending { it.card.genreSet().intersect(genres).size }
    }
    if(relatedShows.isEmpty() && relatedMovies.isEmpty()) {
        Text(p.label("No other titles in your library share these genres yet.",
            "Aún no hay otros títulos con géneros en común en tu biblioteca."),Modifier.padding(inset),color=colors.onSurfaceVariant)
        return
    }
    LazyVerticalGrid(GridCells.Adaptive(155.dp),contentPadding=PaddingValues(inset),
        verticalArrangement=Arrangement.spacedBy(16.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
        items(relatedShows,key={it.id}) { other ->
            WideTile(other.name,other.id in p.saved,300.dp,other.tileInfo(p),open={open(other.id)}) {
                ShowArt(model,p,other,Modifier.fillMaxSize())
            }
        }
        items(relatedMovies,key={it.id}) { movie ->
            WideTile(movie.name,movie.id in p.saved,300.dp,movie.tileInfo(p),open={film(movie.id)}) {MovieArt(model,p,movie)}
        }
    }
}

@Composable
private fun SeriesInfo(model:LibraryModel,p:Preferences,show:LocalShow,wide:Boolean,edit:()->Unit) {
    val info=show.cover?.data
    val year=info?.optInt("year")?.takeIf {it>0} ?: show.episodes.first().file.year
    val meta=listOfNotNull(year,info?.optString("genres")?.takeIf {it.isNotBlank()},p.count(show.episodes.size)).joinToString("  ·  ")
    val body:@Composable ()->Unit={
        Text(show.name,style=fonts.headlineSmall,fontWeight=FontWeight.Bold)
        Text(meta,style=fonts.labelLarge,color=colors.secondary)
        Text(info?.optString("summary").orEmpty().ifBlank {p.label("No series overview yet.","Sin sinopsis de la serie.")},
            style=fonts.bodyLarge,color=colors.onSurfaceVariant)
        FilledTonalButton(edit) {Text(p.label("Edit details & TMDB","Editar ficha y TMDB"))}
    }
    val panel=Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(inset)
    val art=Modifier.aspectRatio(16/9f).clip(corners)
    if(wide) Row(panel,horizontalArrangement=Arrangement.spacedBy(22.dp)) {
        ShowArt(model,p,show,Modifier.fillMaxWidth(.40f).then(art))
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp)) { body() }
    } else Column(panel,verticalArrangement=Arrangement.spacedBy(12.dp)) {
        ShowArt(model,p,show,Modifier.fillMaxWidth().then(art))
        body()
    }
}
