package name.alexwayfer.customtv.ui.watch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints

/**
 * True while the content under the player stays composed out of sight, behind a mini player or in
 * picture-in-picture: it keeps its state and layout so expanding does not rebuild the chat, while nothing of it is
 * shown.
 */
internal val LocalPlayerContentHidden = compositionLocalOf { false }

/**
 * True while the player is animating from minimized back to full size, so sheets wait for its final bounds before
 * measuring their height cap.
 */
internal val LocalPlayerExpanding = compositionLocalOf { false }

/**
 * True while the content is the chat beside or over a full screen player. A sideways swipe there moves or hides
 * the whole chat, so a row does not take it for a reply.
 */
internal val LocalPlayerContentFullscreen = compositionLocalOf { false }

/** Whether the content under the player is composed; it is laid out once at full size before it may hide. */
internal fun playerContentComposed(
    inPictureInPicture: Boolean,
    compactSettled: Boolean,
    measuredFullSize: Boolean,
): Boolean = measuredFullSize || (!inPictureInPicture && !compactSettled)

/** Whether composed player content stays hidden at full size instead of drawing or taking input. */
internal fun playerContentHidden(
    inPictureInPicture: Boolean,
    compactSettled: Boolean,
    fullscreenChatHidden: Boolean,
): Boolean = inPictureInPicture || compactSettled || fullscreenChatHidden

/**
 * Whether the content under the player takes touches: only while the player rests at full size. A finger put down
 * beside a player on its way to or from the corner would otherwise open a sheet that stops at the moving player.
 */
internal fun playerContentTakesTouches(dragging: Boolean, progress: Float): Boolean = !dragging && progress <= 0f

/** Closes a sheet, popup, or picker of the player content when the content hides behind the mini player. */
@Composable
internal fun DismissWhenPlayerContentHidden(onDismiss: () -> Unit) {
    val hidden = LocalPlayerContentHidden.current
    val dismiss = rememberUpdatedState(onDismiss)
    LaunchedEffect(hidden) {
        if (hidden) dismiss.value()
    }
}

/**
 * Measures hidden content at its last full size inside a clipped zero-size box without drawing,
 * touches, or semantics, while still placing it so lazy layouts dispose scrolled-off compositions.
 */
internal fun Modifier.hiddenAtFullSize(hidden: Boolean, fullSize: Constraints): Modifier =
    if (!hidden) {
        this
    } else {
        clearAndSetSemantics { }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(Constraints.fixed(0, 0))
                layout(constraints.minWidth, constraints.minHeight) {
                    placeable.place(0, 0)
                }
            }
            .clipToBounds()
            .drawWithContent { }
            .layout { measurable, _ ->
                val placeable = measurable.measure(fullSize)
                layout(0, 0) {
                    placeable.place(0, 0)
                }
            }
    }
