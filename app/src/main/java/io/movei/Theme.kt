package io.movei

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class CinemaTheme(
    val name: String,
    val colors: ColorScheme,
    val type: Typography = Typography(),
    val edge: Int = 20,
    val gap: Int = 12,
    val poster: Int = 124,
    val ratio: Float = 2f / 3,
    val radius: Int = 6,
    val transitionMs: Int = 210
)

object Themes {
    private val classic = CinemaTheme("Move-i Classic", darkColorScheme(
        background = Color.Black, onBackground = Color.White,
        surface = Color(0xff101014), surfaceVariant = Color(0xff18181f),
        primary = Color(0xff8b5cf6), onPrimary = Color.Black,
        secondary = Color(0xffa78bfa), tertiary = Color(0xff6d28d9),
        onSurface = Color.White, onSurfaceVariant = Color(0xffb3b3b3),
        error = Color(0xffff5252)
    ))
    private val registry = mapOf(classic.name to classic)
    fun resolve(id: String) = registry[id] ?: classic
}
val Cinema = staticCompositionLocalOf { Themes.resolve("") }

@Composable
fun MoveTheme(content: @Composable () -> Unit) {
    val theme = Themes.resolve("Move-i Classic")
    val corner = RoundedCornerShape(theme.radius.dp)
    CompositionLocalProvider(Cinema provides theme) {
        MaterialTheme(theme.colors, Shapes(small = corner, medium = corner), theme.type, content)
    }
}
