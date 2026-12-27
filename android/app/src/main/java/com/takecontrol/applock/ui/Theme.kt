package com.takecontrol.applock.ui

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

// Blue / black / white
val Blue = Color(0xFF2F6BFF)
val BlueDeep = Color(0xFF1746C9)
val BlueSoft = Color(0xFF8FB0FF)
val Ink = Color(0xFF080B12)
val InkSurface = Color(0xFF121722)
val InkSurface2 = Color(0xFF1B2232)
val Paper = Color(0xFFF4F6FB)

private val LightColors = lightColorScheme(
    primary = Blue, onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE7FF), onPrimaryContainer = Color(0xFF0B2A80),
    secondary = Ink, onSecondary = Color.White,
    background = Paper, onBackground = Ink,
    surface = Color.White, onSurface = Ink,
    surfaceVariant = Color(0xFFE9EDF7), onSurfaceVariant = Color(0xFF55607A),
    outline = Color(0xFFC8D0E2), error = Color(0xFFD93A3A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5B8CFF), onPrimary = Color(0xFF031243),
    primaryContainer = Color(0xFF16307A), onPrimaryContainer = Color(0xFFDDE7FF),
    secondary = Color.White, onSecondary = Ink,
    background = Ink, onBackground = Color(0xFFF2F5FF),
    surface = InkSurface, onSurface = Color(0xFFF2F5FF),
    surfaceVariant = InkSurface2, onSurfaceVariant = Color(0xFF9AA6C2),
    outline = Color(0xFF2B3550), error = Color(0xFFFF6B6B),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun AppTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let {
            WindowCompat.getInsetsController(it, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = AppShapes,
        content = content,
    )
}
