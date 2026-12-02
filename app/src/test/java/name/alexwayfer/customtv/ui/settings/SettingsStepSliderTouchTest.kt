package name.alexwayfer.customtv.ui.settings

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import name.alexwayfer.customtv.ui.ComposeHost
import name.alexwayfer.customtv.ui.dragInSteps
import name.alexwayfer.customtv.ui.theme.CustomTvTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SettingsStepSliderTouchTest {
    @get:Rule(order = 0)
    val host = ComposeHost()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @Test
    fun draggingAcrossStepsPerformsLightHapticTicksOnlyOnStepChanges() {
        val ticks = mutableListOf<HapticFeedbackType>()
        val haptics = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                ticks += hapticFeedbackType
            }
        }
        var chosen = 3
        compose.setContent {
            CustomTvTheme {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    Box(Modifier.width(240.dp)) {
                        SettingsStepSlider(
                            title = "Threshold",
                            valueText = { it.toString() },
                            value = chosen,
                            valueRange = 1f..5f,
                            steps = 3,
                            resolve = { it.coerceIn(1, 5) },
                            onChange = { chosen = it },
                            onPreview = {},
                        )
                    }
                }
            }
        }

        assertTrue(ticks.isEmpty())

        val slider = compose.onNodeWithContentDescription("Threshold")
        compose.dragInSteps(slider, dx = 20.dp, dy = 0.dp, steps = 5)

        assertEquals(5, chosen)
        assertEquals(listOf(HapticFeedbackType.SegmentFrequentTick, HapticFeedbackType.SegmentFrequentTick), ticks)
    }
}
