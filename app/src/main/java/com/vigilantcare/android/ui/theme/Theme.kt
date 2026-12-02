package com.vigilantcare.android.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF7AD0FF),
    secondary = Color(0xFF6CE5B1),
    tertiary = Color(0xFFFFB4AB),
    background = Color(0xFF0A1017),
    surface = Color(0xFF131C26),
    surfaceVariant = Color(0xFF1C2836)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF006494),
    secondary = Color(0xFF006C4C),
    tertiary = Color(0xFFBA1A1A),
    background = Color(0xFFF4F8FC),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE0ECF8)
)

@Composable
fun VigilantCareTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        content = content
    )
}
