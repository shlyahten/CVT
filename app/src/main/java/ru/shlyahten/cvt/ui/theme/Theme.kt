package ru.shlyahten.cvt.ui.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AutomotiveExpressiveColorScheme = darkColorScheme(
    primary = AutoCyan,
    onPrimary = Color(0xFF001F2E),
    primaryContainer = AutoCyanContainer,
    onPrimaryContainer = AutoOnCyanContainer,
    secondary = AutoEmerald,
    onSecondary = Color(0xFF00210E),
    secondaryContainer = AutoEmeraldContainer,
    onSecondaryContainer = AutoOnEmeraldContainer,
    tertiary = AutoAmber,
    onTertiary = Color(0xFF281600),
    tertiaryContainer = AutoAmberContainer,
    onTertiaryContainer = AutoOnAmberContainer,
    error = AutoRed,
    onError = Color.White,
    errorContainer = AutoRedContainer,
    onErrorContainer = AutoOnRedContainer,
    background = AutoBackground,
    onBackground = AutoTextPrimary,
    surface = AutoSurface,
    onSurface = AutoTextPrimary,
    surfaceVariant = AutoSurfaceCard,
    onSurfaceVariant = AutoTextSecondary,
    surfaceContainerLowest = AutoSurfaceLowest,
    surfaceContainerLow = AutoSurface,
    surfaceContainer = AutoSurfaceContainer,
    surfaceContainerHigh = AutoSurfaceCard,
    surfaceContainerHighest = AutoSurfaceHighest,
    outline = AutoBorder,
    outlineVariant = AutoBorderVariant,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CVTTheme(
    content: @Composable () -> Unit
) {
    MaterialExpressiveTheme(
        colorScheme = AutomotiveExpressiveColorScheme,
        motionScheme = MotionScheme.expressive(),
        shapes = ExpressiveShapes,
        typography = Typography,
        content = content,
    )
}
