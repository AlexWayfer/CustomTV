package name.alexwayfer.customtv.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** Tracks whether any modal sheet or overlay using [NoSheetWindowDim] is currently open. */
@Stable
internal class OpenSheetTracker {
    private var openCount by mutableIntStateOf(0)
    val anyOpen: Boolean get() = openCount > 0

    fun onOpen() {
        openCount++
    }

    fun onClose() {
        openCount = (openCount - 1).coerceAtLeast(0)
    }
}

internal val LocalOpenSheetTracker = compositionLocalOf<OpenSheetTracker?> { null }

@Composable
internal fun ProvideOpenSheetTracker(content: @Composable () -> Unit) {
    val tracker = remember { OpenSheetTracker() }
    CompositionLocalProvider(LocalOpenSheetTracker provides tracker, content = content)
}
