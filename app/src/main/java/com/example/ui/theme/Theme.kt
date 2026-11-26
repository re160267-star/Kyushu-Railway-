package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = DarkShinkansenBlue,
    onPrimary = Color(0xFF002F57),
    primaryContainer = Color(0xFF0A3A63),
    onPrimaryContainer = Color(0xFFD6E9FF),
    secondary = DarkEmerald,
    onSecondary = Color(0xFF003824),
    secondaryContainer = Color(0xFF0B4E37),
    onSecondaryContainer = Color(0xFFB5F4D9),
    tertiary = DarkKyushuCrimson,
    onTertiary = Color(0xFF560010),
    tertiaryContainer = Color(0xFF7D081C),
    onTertiaryContainer = Color(0xFFFFD9DC),
    background = DarkRailBg,
    onBackground = DarkInkPrimary,
    surface = DarkRailSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkRailSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    outline = Color(0xFF394354)
)

private val LightColorScheme = lightColorScheme(
    primary = ShinkansenBlue,
    onPrimary = Color.White,
    primaryContainer = ShinkansenBlueContainer,
    onPrimaryContainer = ShinkansenOnBlueContainer,
    secondary = NishitetsuEmerald,
    onSecondary = Color.White,
    secondaryContainer = NishitetsuEmeraldContainer,
    onSecondaryContainer = NishitetsuOnEmeraldContainer,
    tertiary = KyushuCrimson,
    onTertiary = Color.White,
    tertiaryContainer = KyushuCrimsonContainer,
    onTertiaryContainer = KyushuOnCrimsonContainer,
    background = WashiBackground,
    onBackground = InkPrimary,
    surface = WashiSurface,
    onSurface = InkPrimary,
    surfaceVariant = WashiSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = WashiBorder
)

@Composable
fun KyushuRailTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
