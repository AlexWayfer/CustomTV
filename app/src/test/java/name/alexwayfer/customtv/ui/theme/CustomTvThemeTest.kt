package name.alexwayfer.customtv.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import name.alexwayfer.customtv.chat.ReadableChatColor
import name.alexwayfer.customtv.data.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomTvThemeTest {
    @Test
    fun amoledBlackIsOffByDefault() {
        assertFalse(AppSettings().amoledBlack)
    }

    @Test
    fun standardPaletteKeepsTwitchColorsAndOrderedSurfaceContainers() {
        val scheme = customTvColorScheme(amoledBlack = false)
        val colors = customTvColors(amoledBlack = false)

        assertEquals(TwitchBg, scheme.background)
        assertEquals(TwitchBg, colors.background)
        assertEquals(TwitchPurple, scheme.primary)
        assertEquals(TwitchPurple, scheme.secondaryContainer)
        assertEquals(Color.Transparent, scheme.surfaceTint)
        assertEquals(TwitchDivider, scheme.outlineVariant)
        assertEquals(ChatMention.compositeOver(TwitchBg), colors.mentionOnChat)
        assertOrderedLuminance(
            listOf(
                scheme.surfaceContainerLowest,
                scheme.background,
                scheme.surfaceContainerLow,
                scheme.surfaceContainer,
                scheme.surfaceContainerHigh,
                scheme.surfaceContainerHighest,
            ),
        )
    }

    @Test
    fun amoledPaletteUsesPureBlackBackgroundAndKeepsReadablePurpleText() {
        val scheme = customTvColorScheme(amoledBlack = true)
        val colors = customTvColors(amoledBlack = true)

        assertEquals(Color.Black, scheme.background)
        assertEquals(Color.Black, colors.background)
        assertEquals(Color.Black, scheme.surfaceContainerLowest)
        assertEquals(TwitchPurple, scheme.primary)
        assertEquals(TwitchPurpleHover, scheme.primaryContainer)
        assertEquals(Color.Transparent, scheme.surfaceTint)
        assertEquals(ChatMention.compositeOver(Color.Black), colors.mentionOnChat)
        assertOrderedLuminance(
            listOf(
                scheme.background,
                scheme.surfaceContainerLow,
                scheme.surfaceContainer,
                scheme.surfaceContainerHigh,
                scheme.surfaceContainerHighest,
            ),
        )
        listOf(
            scheme.background,
            scheme.surfaceContainerLow,
            scheme.surfaceContainer,
            scheme.surfaceContainerHigh,
            scheme.surfaceContainerHighest,
        ).forEach { surface ->
            assertTrue(ReadableChatColor.contrastRatio(TwitchPurpleText, surface) >= 6f)
        }
    }

    private fun assertOrderedLuminance(surfaces: List<Color>) {
        surfaces.zipWithNext { lower, higher ->
            assertTrue("$lower should be darker than $higher", lower.luminance() < higher.luminance())
        }
    }
}
