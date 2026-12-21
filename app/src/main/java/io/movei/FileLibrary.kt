package io.movei

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun FileLibrary(model:LibraryModel,p:Preferences) {
    val folders by model.folders.collectAsState(emptyList())
    val videos by model.videos.collectAsState(emptyList())
    val status by model.status.collectAsState()
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) {
        uri -> if(uri!=null) model.refresh(add=uri)
    }
    var remove by remember { mutableStateOf<Root?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val online=model.online
    val network by online.status.collectAsState()
    val cards by online.cards.collectAsState()
    var settings by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<LocalVideo?>(null) }
    var onlyMissing by rememberSaveable { mutableStateOf(false) }
    var scope by remember { mutableStateOf<Root?>(null) }
    val enabled by online.automatic.collectAsState()
    var consent by remember { mutableStateOf(false) }
    val color=MaterialTheme.colorScheme
    val type=MaterialTheme.typography
    val label=p::label
    val roots=remember(folders) { folders.associateBy { it.uri } }
    val results=remember(query,videos,cards,onlyMissing) {
        val q=normalize(query)
        videos.sortedWith(episodeOrder).filter { f ->
            val card=cards[f.key]?.takeIf { it.item.sourcePath==f.path }
            (!onlyMissing || card==null || card.data.optInt("id")==0) && (q.isBlank() || q in normalize(f.title+" "+f.path+" "+card?.title.orEmpty()))
        }
    }
    if(settings) Credentials(p,online) { settings=false }
    selected?.let { f -> MatchDialog(f,cards[f.key]?.takeIf { it.item.sourcePath==f.path },p,online) {selected=null} }
    if(consent) ScrapePanel(p,online,videos,scope) { consent=false }
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(Cinema.current.edge.dp),
        verticalArrangement=Arrangement.spacedBy(Cinema.current.gap.dp)) {
        item {
            Text(label("Local files","Archivos locales"),style=type.headlineMedium)
            Text(label("Use a folder per show, e.g. Orion (2025)/S1 EP1.mp4. Episodes appear in Series.",
                "Una carpeta por serie, por ejemplo Orion (2025)/S1 EP1.mp4. Consulta los capítulos en Series."),
                color=color.onSurfaceVariant,style=type.bodySmall)
        }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                Button({picker.launch(null)},enabled=!status.busy && !network.busy,shape=MaterialTheme.shapes.small) {
                    Text(label("Add folder","Añadir carpeta"))
                }
                if(status.busy) TextButton(model::cancelScan) { Text(label("Cancel","Cancelar")) }
                else if(folders.isNotEmpty()) TextButton({model.refresh()},enabled=!network.busy) { Text(label("Rescan","Reescanear")) }
            }
            if(status.busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(label("Scanning","Escaneando")+" · "+status.found)
            }
            if(status.errors>0) Text(label("Could not read some folders. Check access or reconnect storage.",
                "No se pudieron leer algunas carpetas. Revisa los permisos o reconecta la memoria."),color=color.error)
        }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                TextButton({settings=true}) {Text(if(network.linked) "TMDB" else label("Connect TMDB","Conectar TMDB"))}
                if(network.linked && videos.isNotEmpty()) TextButton({scope=null;consent=true},enabled=!status.busy && !network.busy) {
                    Text(label("Scrape library","Buscar fichas"))
                }
            }
            if(network.linked) ProviderStatus(p,online)
            if(cards.isNotEmpty() || onlyMissing) FilterChip(onlyMissing,{onlyMissing=!onlyMissing},{Text(label("Unmatched only","Sin identificar"))})
        }
        items(folders,key={it.uri}) { root ->
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(root.name,style=type.titleMedium)
                    if(!root.available && !status.busy) Text(label("Unavailable","No disponible"),color=color.error)
                }
                if(network.linked) {
                    if(root.uri in enabled) TextButton({online.setAuto(root.uri,false)},enabled=!network.busy) {
                        Text(label("Stop auto","Quitar auto"))
                    }
                    TextButton({scope=root;consent=true},enabled=!network.busy && !status.busy) {
                        Text(label("Scrape","Buscar"))
                    }
                }
                TextButton({remove=root},enabled=!status.busy && !network.busy) { Text(label("Forget","Olvidar")) }
            }
        }
        if(folders.isNotEmpty()) item {
            OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),singleLine=true,
                label={ Text(label("Search files","Buscar archivos")) })
            Text(label("Files","Archivos")+" · "+results.size,style=type.titleMedium,modifier=Modifier.padding(top=12.dp))
        }
        items(results) { file ->
            val card=cards[file.key]?.takeIf { it.item.sourcePath==file.path }
            Row(Modifier.fillMaxWidth().clickable(enabled=!status.busy && !network.busy) {selected=file},
                horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            if(file.episodes.isNotBlank()) {
                if(!p.spoilers) EpisodeFrame(online,file,0,Modifier.width(98.dp).aspectRatio(16/9f))
            } else if(card!=null) Artwork(online,card.data.optString("poster"),Modifier.width(66.dp).height(99.dp))
            Column {
                val info=if(card!=null && card.data.optInt("id")>0) listOfNotNull(
                    card.data.optInt("year").takeIf { it>0 }?.toString(),
                    if(card.series) "S"+card.data.optInt("season")+" · E"+card.data.numbers().joinToString(", ") else null,
                    file.edition).joinToString(" · ") else listOfNotNull(file.year?.toString(),file.edition,
                    file.season?.let { label("Season $it","Temporada $it") },
                    file.episodes.takeIf { it.isNotEmpty() }?.let { "Ep. $it" }).joinToString("  ·  ")
                Text(card?.title ?: file.title.ifBlank { label("Review","Revisar") },style=type.titleMedium)
                if(info.isNotBlank()) Text(info,color=color.secondary,style=type.labelLarge)
                Text(file.path,style=type.bodySmall,color=color.onSurfaceVariant)
                if(!file.present || roots[file.root]?.available!=true)
                    Text(label("Unavailable","No disponible"),color=color.error,style=type.labelSmall)
            }
            }
        }
    }
    remove?.let { root ->
        AlertDialog(onDismissRequest={remove=null},title={Text(root.name)},
            text={Text(label("Remove this index and release access? Original videos stay on your device.",
                "¿Quitar el índice y retirar el acceso? Los videos originales se conservarán."))},
            confirmButton={TextButton({model.refresh(remove=root);remove=null}) {Text(label("Forget","Olvidar"))}},
            dismissButton={TextButton({remove=null}) {Text(label("Cancel","Cancelar"))}})
    }
}
