package name.alexwayfer.customtv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

@Immutable
data class CustomTvColors(
    val background: Color,
    val surfaceLow: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val surfaceHighest: Color,
    val divider: Color,
    val mentionOnChat: Color,
)

private val DarkCustomTvColors = CustomTvColors(
    background = TwitchBg,
    surfaceLow = TwitchSurfaceLow,
    surface = TwitchSurface,
    surfaceAlt = TwitchSurfaceAlt,
    surfaceHighest = TwitchSurfaceHighest,
    divider = TwitchDivider,
    mentionOnChat = ChatMentionOnChat,
)

private val AmoledCustomTvColors = CustomTvColors(
    background = Color.Black,
    surfaceLow = AmoledSurfaceLow,
    surface = AmoledSurface,
    surfaceAlt = AmoledSurfaceAlt,
    surfaceHighest = AmoledSurfaceHighest,
    divider = AmoledDivider,
    mentionOnChat = ChatMention.compositeOver(Color.Black),
)

internal val LocalCustomTvColors = staticCompositionLocalOf { DarkCustomTvColors }

val appColors: CustomTvColors
    @Composable
    @ReadOnlyComposable
    get() = LocalCustomTvColors.current

internal fun customTvColors(amoledBlack: Boolean): CustomTvColors =
    if (amoledBlack) AmoledCustomTvColors else DarkCustomTvColors
