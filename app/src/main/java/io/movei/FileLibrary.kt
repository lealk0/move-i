package io.movei

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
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
    val color=MaterialTheme.colorScheme
    val type=MaterialTheme.typography
    val label=p::label
    val roots=remember(folders) { folders.associateBy { it.uri } }
    val results=remember(query,videos) {
        val q=normalize(query)
        if(q.isBlank()) videos else videos.filter { q in normalize(it.title+" "+it.path) }
    }
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(Cinema.current.edge.dp),
        verticalArrangement=Arrangement.spacedBy(Cinema.current.gap.dp)) {
        item {
            Text(label("Local files","Archivos locales"),style=type.headlineMedium)
            Text(label("Read-only scan. Titles are estimates from file names. No uploads or playback.",
                "Escaneo de solo lectura. Títulos estimados por nombre de archivo. Sin subidas ni reproducción."),
                color=color.onSurfaceVariant,style=type.bodySmall)
        }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                Button({picker.launch(null)},enabled=!status.busy,shape=MaterialTheme.shapes.small) {
                    Text(label("Add folder","Añadir carpeta"))
                }
                if(status.busy) TextButton(model::cancelScan) { Text(label("Cancel","Cancelar")) }
                else if(folders.isNotEmpty()) TextButton({model.refresh()}) { Text(label("Rescan","Reescanear")) }
            }
            if(status.busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(label("Scanning","Escaneando")+" · "+status.found)
            }
            if(status.errors>0) Text(label("Could not read some folders. Check access or reconnect storage.",
                "No se pudieron leer algunas carpetas. Revisa los permisos o reconecta la memoria."),color=color.error)
        }
        items(folders,key={it.uri}) { root ->
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(root.name,style=type.titleMedium)
                    if(!root.available && !status.busy) Text(label("Unavailable","No disponible"),color=color.error)
                }
                TextButton({remove=root},enabled=!status.busy) { Text(label("Forget","Olvidar")) }
            }
        }
        if(folders.isNotEmpty()) item {
            OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),singleLine=true,
                label={ Text(label("Search files","Buscar archivos")) })
            Text(label("Files","Archivos")+" · "+results.size,style=type.titleMedium,modifier=Modifier.padding(top=12.dp))
        }
        items(results) { file ->
            Column {
                val info=listOfNotNull(file.year?.toString(),file.edition,
                    file.season?.let { label("Season $it","Temporada $it") },
                    file.episodes.takeIf { it.isNotEmpty() }?.let { "Ep. $it" }).joinToString("  ·  ")
                Text(file.title.ifBlank { label("Review","Revisar") },style=type.titleMedium)
                if(info.isNotBlank()) Text(info,color=color.secondary,style=type.labelLarge)
                Text(file.path,style=type.bodySmall,color=color.onSurfaceVariant)
                if(!file.present || roots[file.root]?.available!=true)
                    Text(label("Unavailable","No disponible"),color=color.error,style=type.labelSmall)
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
