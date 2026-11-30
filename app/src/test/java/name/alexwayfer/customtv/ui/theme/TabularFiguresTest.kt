package name.alexwayfer.customtv.ui.theme

import android.app.Application
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.sp
import name.alexwayfer.customtv.ui.ComposeHost
import name.alexwayfer.customtv.ui.watch.appendChatTimestamp
import name.alexwayfer.customtv.ui.watch.player.StreamLiveMeta
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class TabularFiguresTest {
    @get:Rule(order = 0)
    val host = ComposeHost()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @Test
    fun tabularFiguresPreservesTypographyPropertiesAndSetsTnum() {
        val base = Typography.labelMedium
        val tabular = base.tabularFigures()

        assertEquals(base.fontSize, tabular.fontSize)
        assertEquals(base.fontWeight, tabular.fontWeight)
        assertEquals("tnum", tabular.fontFeatureSettings)
    }

    @Test
    fun chatTimestampUsesTabularFigures() {
        val text = buildAnnotatedString {
            appendChatTimestamp("12:34", 12.sp)
        }

        assertEquals("tnum", text.spanStyles.single().item.fontFeatureSettings)
    }

    @Test
    fun streamLiveMetaRendersViewersAndUptimeWithTabularFigures() {
        compose.setContent {
            CustomTvTheme {
                StreamLiveMeta(
                    startedAtMillis = 1_000L,
                    viewerCount = 1_234,
                    sharedViewerCount = 5_678,
                )
            }
        }

        val expected = java.text.NumberFormat.getIntegerInstance().format(1_234)
        val layouts = mutableListOf<TextLayoutResult>()
        val node = compose.onNodeWithText(expected, useUnmergedTree = true).fetchSemanticsNode()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        assertEquals("tnum", layouts.single().layoutInput.style.fontFeatureSettings)
    }
}
