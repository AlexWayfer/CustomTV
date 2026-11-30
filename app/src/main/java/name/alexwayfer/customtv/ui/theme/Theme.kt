package name.alexwayfer.customtv.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

internal fun customTvColorScheme(amoledBlack: Boolean): ColorScheme {
    val palette = customTvColors(amoledBlack)
    val lowest = if (amoledBlack) Color.Black else TwitchSurfaceLowest
    return darkColorScheme(
        primary = TwitchPurple,
        onPrimary = Color.White,
        primaryContainer = TwitchPurpleHover,
        onPrimaryContainer = Color.White,
        secondary = TwitchTextSecondary,
        onSecondary = Color.White,
        secondaryContainer = TwitchPurple,
        onSecondaryContainer = Color.White,
        background = palette.background,
        onBackground = TwitchText,
        surface = palette.surface,
        onSurface = TwitchText,
        surfaceVariant = palette.surfaceAlt,
        onSurfaceVariant = TwitchTextSecondary,
        surfaceTint = Color.Transparent,
        surfaceContainerLowest = lowest,
        surfaceContainerLow = palette.surfaceLow,
        surfaceContainer = palette.surface,
        surfaceContainerHigh = palette.surfaceAlt,
        surfaceContainerHighest = palette.surfaceHighest,
        outline = TwitchTextSecondary,
        outlineVariant = palette.divider,
        error = TwitchLive,
    )
}

@Composable
fun CustomTvTheme(amoledBlack: Boolean = false, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalCustomTvColors provides customTvColors(amoledBlack)) {
        MaterialTheme(
            colorScheme = customTvColorScheme(amoledBlack),
            typography = Typography,
            content = content,
        )
    }
}
