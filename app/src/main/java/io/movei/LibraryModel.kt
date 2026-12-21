package io.movei

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class Preferences(
    val spanish: Boolean,
    val banner: Boolean,
    val large: Boolean,
    val spoilers: Boolean,
    val saved: Set<String>,
    val watched: Set<String>
) {
    fun label(en: String, es: String) = if (spanish) es else en
}

class LibraryModel(app: Application) : AndroidViewModel(app) {
    private val storage=Storage(app)
    val online=MetadataModel(app,storage.dao,viewModelScope)
    val folders=storage.dao.folders()
    val videos=storage.dao.videos()
    private val scan=MutableStateFlow(ScanState())
    val status=scan.asStateFlow()
    private var task:Job?=null

    fun refresh(add:Uri?=null,remove:Root?=null) {
        if(task?.isActive==true || online.status.value.busy) return
        scan.value=ScanState(busy=true)
        task=viewModelScope.launch(Dispatchers.IO) {
            val resolver=getApplication<Application>().contentResolver
            var errors=0
            var total=0
            try {
                if(remove!=null) {
                    storage.dao.forget(remove.uri)
                    online.setAuto(remove.uri,false)
                    try {
                        resolver.releasePersistableUriPermission(Uri.parse(remove.uri),Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } catch (_:SecurityException) { /* Already revoked */ }
                    return@launch
                }
                if(add!=null) {
                    resolver.takePersistableUriPermission(add,Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    if(storage.dao.all().none { it.uri==add.toString() })
                        storage.dao.save(Root(add.toString(),add.lastPathSegment.orEmpty().substringAfterLast('/')))
                }
                for(root in storage.dao.all()) {
                    ensureActive()
                    try {
                        var count=0
                        storage.scan(root) {
                            count=it
                            scan.value=ScanState(true,total+it,errors)
                        }
                        total+=count
                    } catch(e:CancellationException) { throw e }
                    catch(_:Exception) {
                        errors++
                        storage.dao.save(root.copy(available=false))
                    }
                }
                val enabled=online.automatic.value
                if(enabled.isNotEmpty() && online.status.value.linked) {
                    val targets=enabled.flatMap { storage.dao.prior(it) }
                    if(targets.isNotEmpty()) withContext(Dispatchers.Main) { online.missing(targets,state.value.label("en-US","es-ES")) }
                }
            } catch(e:CancellationException) { throw e }
            catch(_:Exception) { errors++ }
            finally { scan.value=ScanState(false,total,errors) }
        }
    }
    fun cancelScan() { task?.cancel() }
    private val disk = app.getSharedPreferences("classic",0)
    private val state = MutableStateFlow(Preferences(
        disk.getBoolean("es", Locale.getDefault().language == "es"),
        disk.getBoolean("banner",true),disk.getBoolean("large",false),
        disk.getBoolean("spoilers",false),disk.getStringSet("saved",emptySet()).orEmpty(),
        disk.getStringSet("watched",emptySet()).orEmpty()
    ))
    val preferences = state.asStateFlow()
    init { refresh() }
    fun change(p: Preferences) {
        state.value = p
        disk.edit().putBoolean("es",p.spanish).putBoolean("banner",p.banner)
            .putBoolean("large",p.large).putBoolean("spoilers",p.spoilers)
            .putStringSet("saved",p.saved).putStringSet("watched",p.watched).apply()
    }
}
fun Set<String>.toggle(key: String) = if (key in this) this - key else this + key
data class ScanState(val busy:Boolean=false,val found:Int=0,val errors:Int=0)
