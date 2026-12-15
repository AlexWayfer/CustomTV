package name.alexwayfer.customtv.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import name.alexwayfer.customtv.R
import name.alexwayfer.customtv.data.singleLineChatterComment

/** Five 48dp rows fit before the dropdown scrolls. */
private val SUGGESTIONS_MAX_HEIGHT = 240.dp
private val SUGGESTIONS_MARGIN = 4.dp
private const val MENU_ENTER_SCALE_MS = 120
private const val MENU_ENTER_ALPHA_MS = 30
private const val MENU_EXIT_MS = 75
private const val MENU_CLOSED_SCALE = 0.8f
private const val CENTER_PIVOT = 0.5f

/** A comment on one assignment, with its subject named for accessibility, no line breaks, and optional autocomplete. */
@Composable
internal fun ChatterAssignmentCommentField(
    value: String,
    subject: String,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    suggestions: List<String> = emptyList(),
    @StringRes labelRes: Int = R.string.chatter_labels_comment,
    @StringRes descriptionRes: Int = R.string.chatter_labels_comment_for,
    onDone: (() -> Unit)? = null,
) {
    val description = stringResource(descriptionRes, subject)
    val filtered = remember(suggestions, value) { filterChatterCommentSuggestions(suggestions, value) }
    var focused by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var anchorWidthPx by remember { mutableIntStateOf(0) }
    val interactionSource = remember { MutableInteractionSource() }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect {
            if (it is PressInteraction.Release) menuExpanded = true
        }
    }
    val expandedState = remember { MutableTransitionState(false) }
    expandedState.targetState = enabled && menuExpanded && filtered.isNotEmpty()
    Box(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {
                onValueChange(singleLineChatterComment(it))
                if (focused) menuExpanded = true
            },
            enabled = enabled,
            singleLine = true,
            label = { Text(stringResource(labelRes)) },
            keyboardOptions = KeyboardOptions(imeAction = if (onDone != null) ImeAction.Done else ImeAction.Default),
            keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
            interactionSource = interactionSource,
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { anchorWidthPx = it.width }
                .onFocusChanged {
                    focused = it.isFocused
                    menuExpanded = it.isFocused
                }
                .semantics { contentDescription = description },
        )
        if (expandedState.currentState || expandedState.targetState) {
            CommentSuggestionsPopup(
                expandedState = expandedState,
                suggestions = filtered,
                anchorWidthPx = anchorWidthPx,
                onPick = {
                    onValueChange(it)
                    menuExpanded = false
                },
                onDismiss = { menuExpanded = false },
            )
        }
    }
}

@Composable
private fun CommentSuggestionsPopup(
    expandedState: MutableTransitionState<Boolean>,
    suggestions: List<String>,
    anchorWidthPx: Int,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val marginPx = with(density) { SUGGESTIONS_MARGIN.roundToPx() }
    var placedAbove by remember { mutableStateOf(false) }
    val positionProvider = remember(imeBottomPx, marginPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val placement = commentSuggestionsPopupPlacement(
                    anchorBounds,
                    windowSize,
                    popupContentSize,
                    imeBottomPx,
                    marginPx,
                )
                placedAbove = placement.above
                return placement.offset
            }
        }
    }
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false),
    ) {
        CommentSuggestionsCard(
            expandedState = expandedState,
            suggestions = suggestions,
            anchorWidthPx = anchorWidthPx,
            placedAbove = placedAbove,
            onPick = onPick,
        )
    }
}

@Composable
private fun CommentSuggestionsCard(
    expandedState: MutableTransitionState<Boolean>,
    suggestions: List<String>,
    anchorWidthPx: Int,
    placedAbove: Boolean,
    onPick: (String) -> Unit,
) {
    val transition = rememberTransition(expandedState, label = "commentSuggestions")
    val scale by transition.animateFloat(
        transitionSpec = {
            if (false isTransitioningTo true) {
                tween(durationMillis = MENU_ENTER_SCALE_MS, easing = LinearOutSlowInEasing)
            } else {
                tween(durationMillis = MENU_EXIT_MS)
            }
        },
        label = "scale",
    ) { expanded -> if (expanded) 1f else MENU_CLOSED_SCALE }
    val alpha by transition.animateFloat(
        transitionSpec = {
            if (false isTransitioningTo true) {
                tween(durationMillis = MENU_ENTER_ALPHA_MS)
            } else {
                tween(durationMillis = MENU_EXIT_MS)
            }
        },
        label = "alpha",
    ) { expanded -> if (expanded) 1f else 0f }
    val shown = if (placedAbove) suggestions.asReversed() else suggestions
    Surface(
        shape = MenuDefaults.shape,
        color = MenuDefaults.containerColor,
        tonalElevation = MenuDefaults.TonalElevation,
        shadowElevation = MenuDefaults.ShadowElevation,
        modifier = Modifier
            .width(with(LocalDensity.current) { anchorWidthPx.toDp() })
            .heightIn(max = SUGGESTIONS_MAX_HEIGHT)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
                transformOrigin = TransformOrigin(CENTER_PIVOT, if (placedAbove) 1f else 0f)
            },
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState(), reverseScrolling = placedAbove)) {
            shown.forEach { suggestion ->
                DropdownMenuItem(
                    text = { Text(suggestion, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = { onPick(suggestion) },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}
