package com.boratreino.feature.today

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.boratreino.core.model.TodayOrderRules
import kotlin.math.abs
import com.boratreino.core.ui.R as CoreUiR

/** The list after a drag moved [offset] pixels from the dragged row's current slot. */
internal data class ReorderStep(val order: List<Long>, val offset: Float)

/**
 * Drag arithmetic, plain so it runs on the JVM. The row [id] sits in [order] and is dragged [offset] px away from its
 * slot; [heights] holds each row's height in px. Whenever the middle of the dragged row passes the middle of its
 * neighbour the two swap, and the offset is taken from the new slot so the row stays under the finger.
 */
internal fun reorderStep(order: List<Long>, id: Long, offset: Float, heights: Map<Long, Int>): ReorderStep {
    var step = ReorderStep(order, offset)
    while (true) step = swapOnce(step, id, heights) ?: return step
}

/** One swap of the dragged row with the neighbour it has passed; null when it has passed none. */
private fun swapOnce(step: ReorderStep, id: Long, heights: Map<Long, Int>): ReorderStep? {
    val list = step.order
    val index = list.indexOf(id)
    val own = heights[id] ?: return null
    val below = list.getOrNull(index + 1)?.let { heights[it] }
    val above = list.getOrNull(index - 1)?.let { heights[it] }
    return when {
        index < 0 -> null
        below != null && step.offset > (own + below) / 2f ->
            ReorderStep(TodayOrderRules.moved(list, index, index + 1), step.offset - below)
        above != null && step.offset < -(own + above) / 2f ->
            ReorderStep(TodayOrderRules.moved(list, index, index - 1), step.offset + above)
        else -> null
    }
}

/** How a long press ended: [held] when the finger never moved (the row menu opens), else the new [order] if it changed. */
internal data class DragEnd(val held: Boolean, val order: List<Long>?)

/** What one [ReorderColumn] knows about the drag in progress. */
@Stable
internal class ReorderState {
    var draggingId by mutableStateOf<Long?>(null)
        private set
    var offset by mutableFloatStateOf(0f)
        private set

    /** The order shown while dragging, and kept after the drop until the list itself has caught up. */
    var order by mutableStateOf<List<Long>?>(null)
        private set

    /** Row heights in px, filled by layout; not state, only read while dragging. */
    val heights = HashMap<Long, Int>()
    private var travelled = 0f
    private var startOrder: List<Long> = emptyList()

    fun start(id: Long, current: List<Long>) {
        draggingId = id
        offset = 0f
        travelled = 0f
        startOrder = current
        order = current
    }

    fun drag(dy: Float) {
        val id = draggingId ?: return
        val current = order ?: return
        travelled += abs(dy)
        val step = reorderStep(current, id, offset + dy, heights)
        order = step.order
        offset = step.offset
    }

    fun end(slop: Float): DragEnd {
        draggingId ?: return DragEnd(held = false, order = null)
        val held = travelled <= slop
        val result = order?.takeIf { !held && it != startOrder }
        draggingId = null
        offset = 0f
        if (result == null) order = null
        return DragEnd(held, result)
    }

    fun cancel() {
        draggingId = null
        offset = 0f
        order = null
    }

    /** The list has changed: forget the order kept after a drop. */
    fun settle() {
        if (draggingId == null) order = null
    }
}

/**
 * A column of rows that can be reordered by long press and drag. [ids] is the order given by the screen; [row] draws
 * one row from its id and position. While a row is dragged it is lifted and the others shift.
 * A long press released without moving calls [onHold] (the row menu); a drop in a new place calls [onReorder] with the
 * whole new order. With [enabled] false the rows are drawn as they are, with no gesture.
 */
@Composable
internal fun ReorderColumn(
    ids: List<Long>,
    enabled: Boolean,
    onReorder: (List<Long>) -> Unit,
    onHold: (Long) -> Unit,
    modifier: Modifier = Modifier,
    /** The TalkBack action that opens the row menu (its label); null when the rows have no menu. */
    optionsLabel: String? = null,
    row: @Composable (id: Long, position: Int) -> Unit,
) {
    val state = remember { ReorderState() }
    val slop = LocalViewConfiguration.current.touchSlop
    val haptics = LocalHapticFeedback.current
    val moveUpLabel = stringResource(CoreUiR.string.move_up)
    val moveDownLabel = stringResource(CoreUiR.string.move_down)
    val shown = state.order?.takeIf { it.size == ids.size && it.toSet() == ids.toSet() } ?: ids
    val latestShown by rememberUpdatedState(shown)
    val latestReorder by rememberUpdatedState(onReorder)
    val latestHold by rememberUpdatedState(onHold)
    LaunchedEffect(ids) { state.settle() }
    Column(modifier) {
        shown.forEachIndexed { position, id ->
            key(id) {
                val dragging = state.draggingId == id
                Box(
                    Modifier
                        // TalkBack cannot drag: the same actions are offered as custom actions.
                        .semantics(mergeDescendants = true) {
                            customActions = if (!enabled) {
                                emptyList()
                            } else {
                                rowActions(
                                    position, shown.lastIndex,
                                    optionsLabel?.let { it to { latestHold(id) } },
                                    moveUpLabel to { latestReorder(TodayOrderRules.moved(latestShown, position, position - 1)) },
                                    moveDownLabel to { latestReorder(TodayOrderRules.moved(latestShown, position, position + 1)) },
                                )
                            }
                        }
                        .onSizeChanged { state.heights[id] = it.height }
                        .then(
                            if (!enabled) {
                                Modifier
                            } else {
                                // Before graphicsLayer, so the touch area stays where the row was while it is drawn lifted.
                                Modifier.pointerInput(id) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            state.start(id, latestShown)
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            state.drag(amount.y)
                                        },
                                        onDragEnd = {
                                            val end = state.end(slop)
                                            if (end.held) latestHold(id) else end.order?.let { latestReorder(it) }
                                        },
                                        onDragCancel = { state.cancel() },
                                    )
                                }
                            },
                        )
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer {
                            if (dragging) {
                                translationY = state.offset
                                scaleX = DRAG_SCALE
                                scaleY = DRAG_SCALE
                            }
                        }
                        .then(
                            if (dragging) {
                                Modifier.shadow(DRAG_ELEVATION).background(MaterialTheme.colorScheme.background)
                            } else {
                                Modifier
                            },
                        ),
                ) { row(id, position) }
            }
        }
    }
}

/** The custom accessibility actions of a row: Options (when given), Move up (not on the first) and Move down (not on the last). */
private fun rowActions(
    position: Int,
    last: Int,
    options: Pair<String, () -> Unit>?,
    up: Pair<String, () -> Unit>,
    down: Pair<String, () -> Unit>,
): List<CustomAccessibilityAction> = listOfNotNull(
    options,
    up.takeIf { position > 0 },
    down.takeIf { position < last },
).map { (label, run) -> CustomAccessibilityAction(label) { run(); true } }

private const val DRAG_SCALE = 1.02f
private val DRAG_ELEVATION = 6.dp
