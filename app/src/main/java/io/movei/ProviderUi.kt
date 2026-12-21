package io.movei

import androidx.compose.foundation.layout.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import java.io.File

val Preferences.language get()=label("en-US","es-ES")

@Composable
fun ProviderStatus(p:Preferences,online:MetadataModel) {
    val state by online.status.collectAsState()
    val l=p::label
    if(state.busy) {
        if(state.current.isNotBlank()) Text(state.current,style=MaterialTheme.typography.titleSmall)
        LinearProgressIndicator(Modifier.fillMaxWidth())
        TextButton(onClick=online::cancel) { Text(l("Cancel","Cancelar")) }
    }
    if(state.done>0 || state.message==4) {
        Text(l("Saved","Guardadas")+" · "+state.saved+"    "+l("Review","Revisar")+" · "+state.review)
    }
    val text=when(state.message) {
        0,4 -> ""
        1 -> l("Connection verified","Conexión verificada")
        2 -> l("No matches. Try another title.","Sin resultados. Prueba otro título.")
        3 -> l("Details saved","Ficha guardada")
        -2 -> l("Canceled","Cancelado")
        5 -> l("Review the matches below.","Revisa las coincidencias.")
        401,403 -> l("Check your TMDB read token.","Revisa tu token de lectura de TMDB.")
        404 -> l("Title or episode not found.","Título o episodio no encontrado.")
        429 -> l("TMDB request limit reached. Retry later.","Límite de TMDB alcanzado. Reintenta más tarde.")
        else -> l("Request failed. Check the connection and retry.","Falló la solicitud. Revisa la conexión e inténtalo de nuevo.")
    }
    if(text.isNotEmpty()) Text(text,color=if(state.message in 1..3) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error)
}

@Composable
fun Credentials(p:Preferences,online:MetadataModel,onClose:()->Unit) {
    val state by online.status.collectAsState()
    val l=p::label
    var token by remember { mutableStateOf("") }
    val links=LocalUriHandler.current
    val logo=ImageRequest.Builder(LocalContext.current).data("file:///android_asset/tmdb.svg")
        .decoderFactory(SvgDecoder.Factory()).build()
    androidx.compose.ui.window.Dialog(onDismissRequest=onClose,properties=DialogProperties(
        securePolicy=androidx.compose.ui.window.SecureFlagPolicy.SecureOn)) {
        Surface(shape=MaterialTheme.shapes.medium) {
            LazyColumn(contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                item { Text(l("Integrations · TMDB","Integraciones · TMDB"),style=MaterialTheme.typography.titleLarge) }
                item { Text(if(state.linked) l("Token saved on this device","Token guardado en este dispositivo")
                    else l("Optional · Disconnected","Opcional · Desconectado"),color=MaterialTheme.colorScheme.secondary) }
                item { Text(l("Manual searches and enabled folder scans send titles, language and episode references. Never paths or videos. Disconnecting keeps downloaded details.",
                    "Las consultas manuales y las carpetas con búsqueda automática envían títulos, idioma y referencias de episodios. Nunca se envían rutas ni videos. Desconectar conserva las fichas."),style=MaterialTheme.typography.bodySmall) }
                item {
                    OutlinedTextField(token,{token=it},label={Text("API Read Access Token")},singleLine=true,
                        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),
                        visualTransformation=PasswordVisualTransformation(),enabled=!state.busy)
                    TextButton({links.openUri("https://www.themoviedb.org/settings/api")}) { Text(l("TMDB API settings","Configuración API de TMDB")) }
                }
                item {
                    Button({online.connect(token,p.language);token=""},enabled=!state.busy && (token.isNotBlank() || state.linked)) {
                        Text(if(token.isBlank()) l("Test connection","Probar conexión") else l("Test and save","Probar y guardar"))
                    }
                    if(state.linked) TextButton({token="";online.disconnect()},enabled=!state.busy) { Text(l("Disconnect","Desconectar")) }
                    ProviderStatus(p,online)
                }
                item {
                    Text(l("Credits","Créditos"),style=MaterialTheme.typography.labelSmall)
                    AsyncImage(logo,"TMDB",Modifier.width(86.dp).height(22.dp))
                    Text("This product uses the TMDB API but is not endorsed or certified by TMDB.",style=MaterialTheme.typography.bodySmall)
                    TextButton(onClose) { Text(l("Close","Cerrar")) }
                }
            }
        }
    }
}

@Composable
fun Artwork(model:MetadataModel,name:String,modifier:Modifier) {
    if(name.isNotBlank()) AsyncImage(File(model.art,name),null,modifier,contentScale=ContentScale.Crop)
}

@Composable
fun MatchDialog(file:LocalVideo,card:Card?,p:Preferences,online:MetadataModel,close:()->Unit) {
    val state by online.status.collectAsState()
    val l=p::label
    var title by rememberSaveable { mutableStateOf(file.title.take(200)) }
    var tv by rememberSaveable { mutableStateOf(file.episodes.isNotEmpty()) }
    var season by rememberSaveable { mutableStateOf(file.season?.toString().orEmpty()) }
    var numbers by rememberSaveable { mutableStateOf(file.episodes) }
    var edit by rememberSaveable { mutableStateOf(false) }
    var local by remember { mutableStateOf(false) }
    var remove by remember { mutableStateOf(false) }
    var reuse by rememberSaveable { mutableStateOf(file.episodes.isNotEmpty()) }
    var field by rememberSaveable { mutableStateOf("poster") }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if(uri!=null) online.artwork(file,uri,field,p.language)
    }
    if(local) {
        EditDetails(file,card,p,online) {local=false}
        return
    }
    if(remove) {
        AlertDialog(onDismissRequest={remove=false},title={Text(l("Remove metadata?","¿Eliminar la ficha?"))},
            text={Text(l("Your video stays on the device. Automatic scanning may match it again.",
                "Tu video se conservará. El escaneo automático puede volver a identificarlo."))},
            confirmButton={TextButton({online.unlink(file);close()}) {Text(l("Remove","Eliminar"))}},
            dismissButton={TextButton({remove=false}) {Text(l("Cancel","Cancelar"))}})
        return
    }
    var settings by remember { mutableStateOf(false) }
    val q=Lookup(title.trim(),tv,if(tv) season.toIntOrNull() else null,
        if(tv) numbers.split(',').mapNotNull { it.trim().toIntOrNull() } else emptyList(),file.year)
    val valid=title.isNotBlank() && '/' !in title && '\\' !in title &&
        (!tv || (q.season!=null && q.season in 0..2099 && q.episodes.isNotEmpty() &&
            q.episodes.size==numbers.split(',').size && q.episodes.all { it in 1..9999 }))
    if(settings) {
        Credentials(p,online) { settings=false }
        return
    }
    LaunchedEffect(state.message,state.searched) {
        if(state.message==5 && state.searched==q) edit=true
        if(state.message==3) edit=false
    }
    AlertDialog(onDismissRequest=close,confirmButton={TextButton(close) { Text(l("Close","Cerrar")) }},
        text={
            LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                item { Text(card?.title ?: file.title,style=MaterialTheme.typography.titleLarge) }
                if(card!=null && !edit) {
                    val data=card.data
                    item {
                        Artwork(online,data.optString("background"),Modifier.fillMaxWidth().aspectRatio(16/9f))
                        Text(listOf(data.optString("year"),data.optString("genres")).filter { it.isNotEmpty() }.joinToString(" · "),
                            color=MaterialTheme.colorScheme.secondary)
                        val minutes=data.optInt("minutes")
                        if(minutes>0) Text("$minutes min",style=MaterialTheme.typography.labelLarge)
                        Text(data.optString("summary"))

                    }
                    val eps=data.getJSONArray("episodes")
                    items(eps.length()) { index ->
                        val ep=eps.getJSONObject(index)
                        Column {
                            if(!p.spoilers) EpisodeFrame(online,file,index,Modifier.fillMaxWidth().aspectRatio(16/9f))
                            Text("S"+data.optInt("season")+" E"+ep.optInt("number")+" · "+ep.optString("title"))
                            if(ep.optInt("minutes")>0) Text(ep.optInt("minutes").toString()+" min",style=MaterialTheme.typography.labelSmall)
                            if(!p.spoilers) Text(ep.optString("summary"),style=MaterialTheme.typography.bodySmall)
                        }
                    }
                    if(data.optInt("id")>0) item {
                        Text("TMDB · "+data.optInt("id")+" · "+card.item.language,style=MaterialTheme.typography.labelSmall)
                    }
                }
                if(!edit) {
                    item {
                        if(card==null && file.episodes.isNotEmpty() && !p.spoilers) EpisodeFrame(online,file,0,Modifier.fillMaxWidth().aspectRatio(16/9f))
                        Text(file.path,style=MaterialTheme.typography.bodySmall)
                        if(state.linked) {
                            Button({online.scrape(file,p.language)},enabled=!state.busy) {
                                Text(if((card?.data?.optInt("id") ?: 0)>0) l("Re-scrape","Actualizar ficha") else if(file.episodes.isNotEmpty()) l("Match series","Buscar serie") else l("Scrape","Buscar ficha"))
                            }
                            TextButton({edit=true},enabled=!state.busy) {Text(l("Manual search","Búsqueda manual"))}
                        } else Button({settings=true}) { Text(l("Connect TMDB","Conectar TMDB")) }
                        ProviderStatus(p,online)
                    }
                    item {
                        Column {
                            TextButton({local=true},enabled=!state.busy) {Text(l("Edit metadata","Editar ficha"))}
                            TextButton({field="poster";picker.launch("image/*")},enabled=!state.busy) {Text(l("Change poster","Cambiar póster"))}
                            TextButton({field="background";picker.launch("image/*")},enabled=!state.busy) {Text(l("Change backdrop","Cambiar fondo"))}
                            if(card!=null) TextButton({remove=true},enabled=!state.busy) {Text(l("Remove metadata","Eliminar ficha"))}
                        }
                    }
                } else {
                    if(!state.linked) item {
                        Button({settings=true}) { Text(l("Connect TMDB","Conectar TMDB")) }
                    } else {
                        item {
                            OutlinedTextField(title,{title=it.take(200)},singleLine=true,label={Text(l("Title","Título"))})
                            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                FilterChip(!tv,{tv=false},{Text(l("Movie","Película"))})
                                FilterChip(tv,{tv=true},{Text(l("Series","Serie"))})
                            }
                            if(tv) {
                                OutlinedTextField(season,{season=it.take(4)},singleLine=true,label={Text(l("Season","Temporada"))})
                                OutlinedTextField(numbers,{numbers=it.take(50)},singleLine=true,label={Text(l("Episodes (1,2)","Episodios (1,2)"))})
                            }
                            if(tv && file.episodes.isNotBlank()) Option(l("Use for missing episodes of this title in this folder","Aplicar a episodios pendientes del mismo título y carpeta"),reuse) {reuse=it}
                            Button({online.search(q,p.language)},enabled=title.isNotBlank() && '/' !in title && '\\' !in title && !state.busy) { Text(l("Search TMDB","Buscar en TMDB")) }
                            if(tv && !valid) Text(l("Confirm season and episode numbers to save.","Indica temporada y episodios para guardar."))
                            ProviderStatus(p,online)
                        }
                        if(state.searched?.title==q.title && state.searched?.tv==q.tv) items(state.matches) { hit ->
                            Column {
                                Text(listOfNotNull(hit.title,hit.year).joinToString(" · "),style=MaterialTheme.typography.titleMedium)
                                Text(hit.overview,maxLines=3,style=MaterialTheme.typography.bodySmall)
                                TextButton({online.confirm(file,q,hit,p.language,reuse && tv);edit=false},enabled=valid && !state.busy) {
                                    Text(l("Use this match","Usar esta ficha")+" · "+hit.id)
                                }
                            }
                        }
                    }
                }
            }
        })
}
