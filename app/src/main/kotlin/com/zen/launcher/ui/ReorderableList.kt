package com.zen.launcher.ui

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/** Tracks one list row being dragged by its handle and moves it past the rows it crosses. */
@Stable
class ReorderState(private val list: LazyListState) {
    var draggedKey by mutableStateOf<Any?>(null)
        private set
    var offset by mutableFloatStateOf(0f)
        private set

    /** Set on every composition, so a drag always works on the current order. */
    var canMoveTo: (Any) -> Boolean = { false }
    var onMove: (from: Any, to: Any) -> Unit = { _, _ -> }
    var onDone: () -> Unit = {}

    fun start(key: Any) {
        draggedKey = key
        offset = 0f
    }

    fun drag(delta: Float) {
        val key = draggedKey ?: return
        offset += delta
        val items = list.layoutInfo.visibleItemsInfo
        val dragged = items.find { it.key == key } ?: return
        val center = dragged.offset + offset + dragged.size / 2f
        val target = items.find { it.key != key && canMoveTo(it.key) && center in it } ?: return
        // Move only once past the middle, or rows of different heights would flip back and forth.
        val movingDown = target.offset > dragged.offset
        val middle = target.offset + target.size / 2f
        if (if (movingDown) center < middle else center > middle) return
        onMove(key, target.key)
        val newTop = if (movingDown) target.offset + target.size - dragged.size else target.offset
        offset -= newTop - dragged.offset
    }

    fun end() {
        draggedKey = null
        offset = 0f
        onDone()
    }

    private operator fun LazyListItemInfo.contains(y: Float) = y >= offset && y <= offset + size
}

fun Modifier.dragHandle(state: ReorderState, key: Any): Modifier = pointerInput(state, key) {
    detectDragGestures(
        onDragStart = { state.start(key) },
        onDragEnd = { state.end() },
        onDragCancel = { state.end() }
    ) { change, amount ->
        change.consume()
        state.drag(amount.y)
    }
}

/** Moves [item] to where [target] is now, shifting the ones in between. */
fun <T> List<T>.moved(item: T, target: T): List<T> {
    val from = indexOf(item)
    val to = indexOf(target)
    if (from < 0 || to < 0) return this
    return toMutableList().also { it.add(to, it.removeAt(from)) }
}
