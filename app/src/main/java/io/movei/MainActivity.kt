package io.movei

import android.os.Bundle
import androidx.activity.viewModels
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private val model by viewModels<LibraryModel>()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MoveTheme { Library(model) } }
    }
}

enum class Page(val en: String, val es: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Home("Home","Inicio",Icons.Default.Home),
    Movies("Movies","Películas",Icons.Default.PlayArrow),
    Shows("Series","Series",Icons.AutoMirrored.Filled.List),
    Saved("My list","Mi lista",Icons.Default.Favorite),
    Search("Search","Buscar",Icons.Default.Search)
}

@Composable
fun Shell(spanish: Boolean, content: @Composable (Page) -> Unit) {
    var page by rememberSaveable { mutableStateOf(Page.Home) }
    BackHandler(page != Page.Home) { page = Page.Home }
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.background, modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) {
            val wide = maxWidth > maxHeight || maxWidth >= 720.dp
            Row {
                if (wide) NavigationRail(windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top), containerColor = colors.surface) {
                    Page.entries.forEach { p ->
                        NavigationRailItem(page == p, { page = p },
                            { Icon(p.icon, if (spanish) p.es else p.en) },
                            colors = NavigationRailItemDefaults.colors(indicatorColor = colors.tertiary, selectedIconColor = colors.onSurface))
                    }
                }
                Column {
                    Box(Modifier.weight(1f).fillMaxWidth()) { content(page) }
                    if (!wide) NavigationBar(windowInsets = WindowInsets(0), containerColor = colors.surface) {
                        Page.entries.forEach { p ->
                            NavigationBarItem(page == p, { page = p }, { Icon(p.icon, null) },
                                label = { Text(if (spanish) p.es else p.en, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(indicatorColor = colors.tertiary, selectedIconColor = colors.onSurface))
                        }
                    }
                }
            }
        }
    }
}
