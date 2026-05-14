package com.nazare.assistant

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Neon pink-blue palette: vibrant magenta-blue accent on clean white surfaces
private val LightColorScheme = lightColorScheme(
    primary = Color(0xFFA315C9),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF8E8FF),
    onPrimaryContainer = Color(0xFF2D004F),
    secondary = Color(0xFF2979FF),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE5EFFF),
    onSecondaryContainer = Color(0xFF001A3A),
    tertiary = Color(0xFFFF4081),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE0EB),
    onTertiaryContainer = Color(0xFF3E001D),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    surface = Color.White,
    onSurface = Color(0xFF1C1B1F),
    onSurfaceVariant = Color(0xFF49454F),
    surfaceContainerLowest = Color(0xFFF8F8F8),
    surfaceContainerLow = Color(0xFFF3F3F3),
    surfaceContainer = Color(0xFFEDEDED),
    surfaceContainerHigh = Color(0xFFE8E8E8),
    surfaceContainerHighest = Color(0xFFE2E2E2),
    outline = Color(0xFF79747E),
    outlineVariant = Color(0xFFCAC4D0),
    inverseSurface = Color(0xFF313033),
    inverseOnSurface = Color(0xFFF4EFF4),
    inversePrimary = Color(0xFFD7B9F7)
)

// Dark: deep surfaces with glowing neon accents
private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFE040FB),
    onPrimary = Color(0xFF3A0068),
    primaryContainer = Color(0xFF7B1FA2),
    onPrimaryContainer = Color(0xFFF3E5FC),
    secondary = Color(0xFF64B5F6),
    onSecondary = Color(0xFF002F5C),
    secondaryContainer = Color(0xFF004881),
    onSecondaryContainer = Color(0xFFE3F2FD),
    tertiary = Color(0xFFFF80AB),
    onTertiary = Color(0xFF5C0025),
    tertiaryContainer = Color(0xFF8C003B),
    onTertiaryContainer = Color(0xFFFFE0EB),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    surface = Color(0xFF121212),
    onSurface = Color(0xFFE6E1E5),
    onSurfaceVariant = Color(0xFFCAC4D0),
    surfaceContainerLowest = Color(0xFF0D0D0D),
    surfaceContainerLow = Color(0xFF151515),
    surfaceContainer = Color(0xFF1A1A1A),
    surfaceContainerHigh = Color(0xFF202020),
    surfaceContainerHighest = Color(0xFF262626),
    outline = Color(0xFF938F99),
    outlineVariant = Color(0xFF49454F),
    inverseSurface = Color(0xFFE6E1E5),
    inverseOnSurface = Color(0xFF313033),
    inversePrimary = Color(0xFF8B2FC9)
)

@Composable
fun NazareTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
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
        typography = Typography(),
        content = content
    )
}
