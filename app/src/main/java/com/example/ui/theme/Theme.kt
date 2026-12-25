package com.example.ui.theme

import android.provider.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

val LocalReducedMotion = compositionLocalOf { false }

val OfiYaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

private val OfiYaLightColorScheme = lightColorScheme(
    primary = AmberPrimary,
    onPrimary = Charcoal950,
    primaryContainer = AmberContainer,
    onPrimaryContainer = AmberText,
    secondary = Charcoal800,
    onSecondary = Cream50,
    secondaryContainer = Cream200,
    onSecondaryContainer = Charcoal850,
    tertiary = AmberDark,
    onTertiary = Cream50,
    background = Cream50,
    onBackground = CharcoalText,
    surface = CreamCard,
    onSurface = CharcoalText,
    surfaceVariant = Cream100,
    onSurfaceVariant = CharcoalMuted,
    outline = CreamBorder,
    outlineVariant = Cream300,
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorBg,
    onErrorContainer = StatusError
)

private val OfiYaDarkColorScheme = darkColorScheme(
    primary = AmberLight,
    onPrimary = Charcoal950,
    primaryContainer = Charcoal700,
    onPrimaryContainer = AmberGlow,
    secondary = Cream200,
    onSecondary = Charcoal900,
    secondaryContainer = Charcoal800,
    onSecondaryContainer = Cream100,
    tertiary = AmberPrimary,
    onTertiary = Charcoal950,
    background = Charcoal950,
    onBackground = CreamText,
    surface = Charcoal900,
    onSurface = CreamText,
    surfaceVariant = Charcoal800,
    onSurfaceVariant = Cream300,
    outline = Charcoal600,
    outlineVariant = Charcoal700,
    error = StatusErrorLight,
    onError = Charcoal950,
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFCA5A5)
)

@Composable
fun OfiYaTheme(
    darkTheme: Boolean = false,
    userReducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemReducedMotion = remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
    val isReducedMotion = systemReducedMotion || userReducedMotion

    val colorScheme = if (darkTheme) OfiYaDarkColorScheme else OfiYaLightColorScheme

    CompositionLocalProvider(LocalReducedMotion provides isReducedMotion) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = OfiYaShapes,
            content = content
        )
    }
}
