package com.example.poncheralosperez.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Nueva paleta de colores para la Ponchera (Modo Oscuro)
private val DarkColorScheme = darkColorScheme(
    primary = PoncheraOrange,
    background = PoncheraOrange,
    onPrimary = PoncheraBlack,
    onBackground = PoncheraBlack,
    surface = PoncheraOrange,
    onSurface = PoncheraBlack
)

// Nueva paleta de colores para la Ponchera (Modo Claro)
private val LightColorScheme = lightColorScheme(
    primary = PoncheraOrange,
    background = PoncheraOrange,
    onPrimary = PoncheraBlack,
    onBackground = PoncheraBlack,
    surface = PoncheraOrange,
    onSurface = PoncheraBlack
)

@Composable
fun PoncheraLosPerezTheme(
    darkTheme: Boolean = isSystemInDarkTheme(), 
    dynamicColor: Boolean = false, // Desactivamos el color dinámico de Android 12+
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            // Usamos nuestro color naranja para la barra de estado
            window.statusBarColor = colorScheme.primary.toArgb() 
            // Aseguramos que los iconos de la barra de estado sean legibles (claros u oscuros)
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}