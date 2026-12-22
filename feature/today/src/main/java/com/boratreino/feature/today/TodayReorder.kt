package com.boratreino.feature.today

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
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

/** The id of the row under [y] in a column whose rows, top to bottom, are [order] with the given [heights]; null when none. */
internal fun rowAt(order: List<Long>, heights: Map<Long, Int>, y: Float): Long? {
    var top = 0f
    for (id in order) {
        val height = heights[id] ?: return null
        if (y < top + height) return id
        top += height
    }
    return null
}

/** True when the pointer went up or moved beyond the touch slop from [down]: it was a tap or a scroll, not a long press. */
private suspend fun AwaitPointerEventScope.endedOrMoved(down: PointerInputChange): Boolean {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val change = event.changes.firstOrNull { it.id == down.id } ?: return true
        if (change.changedToUpIgnoreConsumed() || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
            return true
        }
    }
}

/**
 * The column's one gesture: a long press on a row, then a drag. It runs in the Initial pass on the column itself (which
 * does not move while a row is lifted, so the finger's movement is measured against a steady frame), and consumes the
 * events after the long press so the row's own click never fires. A press that is released or moves before the long
 * press is left alone: the row's click or the list's scroll takes it.
 */
private suspend fun PointerInputScope.reorderGestures(
    state: ReorderState,
    shown: () -> List<Long>,
    onStart: () -> Unit,
    onHold: (Long) -> Unit,
    onReorder: (List<Long>) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val id = rowAt(shown(), state.heights, down.position.y) ?: return@awaitEachGesture
        if (withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { endedOrMoved(down) } != null) return@awaitEachGesture
        onStart()
        state.start(id, shown())
        var finished = false
        while (!finished) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
            if (change == null) {
                state.cancel()
                return@awaitEachGesture
            }
            finished = change.changedToUpIgnoreConsumed()
            val moved = change.positionChange().y
            change.consume()
            if (!finished) state.drag(moved)
        }
        val end = state.end(viewConfiguration.touchSlop)
        if (end.held) onHold(id) else end.order?.let(onReorder)
    }
}

/**
 * A column of rows that can be reordered by long press and drag. [ids] is the order given by the screen; [row] draws
 * one row from its id, its position and a modifier it must put on the node that holds the row's text and click (it
 * carries the TalkBack actions: Options, Move up, Move down). While a row is dragged it is lifted and the others shift.
 * A long press released without moving calls [onHold] (the row menu); a drop in a new place calls [onReorder] with the
 * whole new order. With [enabled] false the rows are drawn as they are, with no gesture and no custom actions.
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
    row: @Composable (id: Long, position: Int, rowModifier: Modifier) -> Unit,
) {
    val state = remember { ReorderState() }
    val haptics = LocalHapticFeedback.current
    val moveUpLabel = stringResource(CoreUiR.string.move_up)
    val moveDownLabel = stringResource(CoreUiR.string.move_down)
    val shown = state.order?.takeIf { it.size == ids.size && it.toSet() == ids.toSet() } ?: ids
    val latestShown by rememberUpdatedState(shown)
    val latestReorder by rememberUpdatedState(onReorder)
    val latestHold by rememberUpdatedState(onHold)
    LaunchedEffect(ids) { state.settle() }
    val gestures = if (enabled) {
        Modifier.pointerInput(Unit) {
            reorderGestures(
                state,
                shown = { latestShown },
                onStart = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                onHold = { latestHold(it) },
                onReorder = { latestReorder(it) },
            )
        }
    } else {
        Modifier
    }
    Column(modifier.then(gestures)) {
        shown.forEachIndexed { position, id ->
            key(id) {
                val dragging = state.draggingId == id
                // TalkBack cannot drag: the same moves (and the menu) are offered as custom actions on the row's own node.
                val actions = if (!enabled) {
                    Modifier
                } else {
                    Modifier.semantics {
                        customActions = rowActions(
                            position, shown.lastIndex,
                            optionsLabel?.let { it to { latestHold(id) } },
                            moveUpLabel to { latestReorder(TodayOrderRules.moved(latestShown, position, position - 1)) },
                            moveDownLabel to { latestReorder(TodayOrderRules.moved(latestShown, position, position + 1)) },
                        )
                    }
                }
                Box(
                    Modifier
                        .onSizeChanged { state.heights[id] = it.height }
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
                ) { row(id, position, actions) }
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
