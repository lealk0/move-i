package io.movei

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

internal data class LocalMovie(val file:LocalVideo,val card:Card?) {
    val id="film:"+file.root+"|"+file.docId
    val name=card?.title ?: file.title
}

@Composable
internal fun ListButton(model:LibraryModel,p:Preferences,id:String) {
    val saved=id in p.saved
    val label=if(saved) p.label("Remove from My list","Quitar de mi lista") else p.label("Add to My list","Añadir a mi lista")
    FilledIconButton({ model.change(p.copy(saved=p.saved.toggle(id))) },modifier=Modifier.size(48.dp),
        colors=IconButtonDefaults.filledIconButtonColors(containerColor=if(saved) MaterialTheme.colorScheme.primary.copy(.76f) else Color.White.copy(.12f),
            contentColor=Color.White)) {
        Icon(if(saved) Icons.Default.Check else Icons.Default.Add,label,Modifier.size(21.dp))
    }
}

@Composable
internal fun MoviePoster(model:LibraryModel,p:Preferences,movie:LocalMovie,modifier:Modifier,open:()->Unit) {
    val poster=movie.card?.data?.optString("poster").orEmpty()
    Box(modifier.aspectRatio(2/3f).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick=open)) {
        if(poster.isNotBlank()) Artwork(model.online,poster,Modifier.fillMaxSize())
        else if(!p.spoilers) EpisodeFrame(model.online,movie.file,0,Modifier.fillMaxSize())
        PosterLabel(movie.name,movie.id in p.saved)
    }
}

@Composable
internal fun BoxScope.PosterLabel(name:String,saved:Boolean) {
    Box(Modifier.matchParentSize().background(Brush.verticalGradient(.36f to Color.Transparent,1f to Color.Black.copy(.95f))))
    Text(name,Modifier.align(Alignment.BottomStart).padding(9.dp),maxLines=2,overflow=TextOverflow.Ellipsis,
        style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.Bold,color=Color.White)
    if(saved) Icon(Icons.Default.Check,null,Modifier.align(Alignment.TopEnd).padding(6.dp)
        .background(MaterialTheme.colorScheme.primary,RoundedCornerShape(20.dp)).padding(3.dp).size(15.dp),tint=Color.White)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MovieSheet(movie:LocalMovie,model:LibraryModel,p:Preferences,close:()->Unit) {
    var edit by remember(movie.id) { mutableStateOf(false) }
    if(edit) {
        MatchDialog(movie.file,movie.card,p,model.online) { edit=false }
        return
    }
    val data=movie.card?.data
    ModalBottomSheet(onDismissRequest=close,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=20.dp).padding(bottom=24.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)) {
            val bg=data?.optString("background").orEmpty()
            val area=Modifier.fillMaxWidth().heightIn(max=230.dp).aspectRatio(2.1f).clip(MaterialTheme.shapes.medium)
            if(bg.isNotBlank()) Artwork(model.online,bg,area)
            else if(!p.spoilers && movie.file.bytes>0) EpisodeFrame(model.online,movie.file,0,area)
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text(movie.name,Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                ListButton(model,p,movie.id)
            }
            val meta=listOfNotNull(data?.optInt("year")?.takeIf { it>0 } ?: movie.file.year,
                data?.optString("genres")?.takeIf { it.isNotBlank() },data?.optInt("minutes")?.takeIf { it>0 }?.let { "$it min" }).joinToString("   ·   ")
            if(meta.isNotBlank()) Text(meta,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.secondary)
            val plot=data?.optString("summary").orEmpty()
            if(plot.isNotBlank()) Text(plot,style=MaterialTheme.typography.bodyMedium)
            Button({edit=true}) { Text(p.label("Details & artwork","Ficha e imágenes")) }
        }
    }
}
