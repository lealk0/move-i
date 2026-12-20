package io.movei

import android.app.Application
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
    private val disk = app.getSharedPreferences("classic",0)
    private val state = MutableStateFlow(Preferences(
        disk.getBoolean("es", Locale.getDefault().language == "es"),
        disk.getBoolean("banner",true),disk.getBoolean("large",false),
        disk.getBoolean("spoilers",false),disk.getStringSet("saved",emptySet()).orEmpty(),
        disk.getStringSet("watched",emptySet()).orEmpty()
    ))
    val preferences = state.asStateFlow()
    fun change(p: Preferences) {
        state.value = p
        disk.edit().putBoolean("es",p.spanish).putBoolean("banner",p.banner)
            .putBoolean("large",p.large).putBoolean("spoilers",p.spoilers)
            .putStringSet("saved",p.saved).putStringSet("watched",p.watched).apply()
    }
}
fun Set<String>.toggle(key: String) = if (key in this) this - key else this + key
