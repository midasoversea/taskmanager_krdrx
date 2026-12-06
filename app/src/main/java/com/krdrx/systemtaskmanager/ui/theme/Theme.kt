package com.krdrx.systemtaskmanager.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.krdrx.systemtaskmanager.core.AccentPreset
import com.krdrx.systemtaskmanager.core.ThemeMode

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp)
)

@Composable
fun SystemTaskManagerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentPreset: AccentPreset = AccentPreset.TURQUOISE,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val primaryLight = Color(accentPreset.lightPrimary)
    val primaryDark = Color(accentPreset.darkPrimary)

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = primaryDark,
            onPrimary = Color(0xFF003731),
            primaryContainer = Color(0xFF004D40),
            onPrimaryContainer = Color(0xFFB2DFDB),
            secondary = Color(0xFF80CBC4),
            onSecondary = Color(0xFF003731),
            secondaryContainer = Color(0xFF152C2A),
            onSecondaryContainer = Color(0xFFCCE8E3),
            background = Color(0xFF0F1415),
            surface = Color(0xFF13191A),
            surfaceVariant = Color(0xFF1B2426),
            onSurface = Color(0xFFE6EEEE),
            onSurfaceVariant = Color(0xFFA7B8BA),
            outlineVariant = Color(0xFF283537)
        )
    } else {
        lightColorScheme(
            primary = primaryLight,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD6F0EC),
            onPrimaryContainer = Color(0xFF00251A),
            secondary = Color(0xFF00897B),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE3F3F1),
            onSecondaryContainer = Color(0xFF0A332F),
            background = Color(0xFFF6F9F9),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFEBF2F2),
            onSurface = Color(0xFF162022),
            onSurfaceVariant = Color(0xFF4B5D60),
            outlineVariant = Color(0xFFD2E0E0)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = AppShapes,
        content = content
    )
}
