package io.movei

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp

@Composable
fun Option(label:String,value:Boolean,change:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
        Switch(value,change)
    }
}

@Composable
fun ScrapePanel(p:Preferences,model:MetadataModel,files:List<LocalVideo>,root:Root?,close:()->Unit) {
    val l=p::label
    val enabled by model.automatic.collectAsState()
    var auto by remember { mutableStateOf(root!=null && root.uri in enabled) }
    var refresh by remember { mutableStateOf(false) }
    var poster by remember { mutableStateOf(true) }
    var background by remember { mutableStateOf(true) }
    val targets=files.filter { it.present && (root==null || it.root==root.uri) }
    AlertDialog(onDismissRequest=close,title={Text(root?.name ?: l("All folders","Todas las carpetas"))},
        text={LazyColumn {
            item {
                Text(l("Send recognized titles to TMDB. Videos and paths stay on this device.",
                    "Enviar títulos detectados a TMDB. Los videos y las rutas se quedan en el dispositivo."))
                Text(l("Metadata","Fichas"),Modifier.padding(top=12.dp),color=MaterialTheme.colorScheme.secondary)
                Option(l("Refresh existing matches","Actualizar fichas existentes"),refresh) {refresh=it}
                Text(l("Manual edits and matches stay protected.","Se conservan tus correcciones manuales."),style=MaterialTheme.typography.bodySmall)
                Text(l("Download with this batch","Descargar en este lote"),Modifier.padding(top=12.dp),color=MaterialTheme.colorScheme.secondary)
                Option(l("Posters","Pósteres"),poster) {poster=it}
                Option(l("Backdrops","Fondos"),background) {background=it}
                Text(l("Episode frames come from your videos. Descriptions are loaded by season.",
                    "Los fotogramas salen de tus videos. Las descripciones se consultan por temporada."),style=MaterialTheme.typography.bodySmall)
                if(root!=null) {
                    Option(l("Auto-scrape this folder","Búsqueda automática en esta carpeta"),auto) {auto=it}
                    Text(l("When enabled, each scan including startup sends missing titles and downloads all available artwork.",
                        "Al activarla, cada escaneo, incluido el de inicio, consulta títulos pendientes y descarga todas las imágenes disponibles."),style=MaterialTheme.typography.bodySmall)
                }
            }
        }},
        confirmButton={TextButton({
            if(root!=null) model.setAuto(root.uri,auto)
            model.missing(targets,p.language,DownloadOptions(poster,background),refresh)
            close()
        }) {Text(if(refresh) l("Re-scrape","Actualizar") else l("Scrape missing","Buscar pendientes"))}},
        dismissButton={TextButton(close) {Text(l("Cancel","Cancelar"))}})
}

@Composable
fun EditDetails(file:LocalVideo,card:Card?,p:Preferences,model:MetadataModel,close:()->Unit) {
    var title by remember { mutableStateOf(card?.title ?: file.title) }
    var summary by remember { mutableStateOf(card?.data?.optString("summary").orEmpty()) }
    val notes=remember {
        mutableStateMapOf<Int,String>().apply {
            val eps=card?.data?.optJSONArray("episodes")
            if(eps==null) file.lookup().episodes.forEach { put(it,"") }
            else for(i in 0 until eps.length()) {
                val ep=eps.getJSONObject(i)
                put(ep.getInt("number"),ep.optString("summary"))
            }
        }
    }
    AlertDialog(onDismissRequest=close,title={Text(p.label("Edit metadata","Editar ficha"))},
        text={LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)) {
            item {OutlinedTextField(title,{title=it.take(200)},singleLine=true,label={Text(p.label("Title","Título"))})}
            item {OutlinedTextField(summary,{summary=it.take(5000)},minLines=3,maxLines=7,label={Text(p.label("Overview","Sinopsis"))})}
            for(n in notes.keys.sorted()) item {
                OutlinedTextField(notes[n].orEmpty(),{notes[n]=it.take(5000)},minLines=2,maxLines=6,
                    label={Text(p.label("Episode $n overview","Sinopsis del episodio $n"))})
            }
        }},
        confirmButton={TextButton({model.edit(file,title.trim(),summary,p.language,notes.toMap());close()},enabled=title.isNotBlank()) {Text(p.label("Save","Guardar"))}},
        dismissButton={TextButton(close) {Text(p.label("Cancel","Cancelar"))}})
}
