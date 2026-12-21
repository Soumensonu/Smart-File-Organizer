package com.smartfileorganizer.core.ui.components

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Pure hit-test helper matching a pointer [offset] (in grid coordinates) to the hovered
 * item key inside [visibleItemsInfo], or `null` if no item lies under the finger.
 */
fun findGridItemKeyAtOffset(
    visibleItemsInfo: List<LazyGridItemInfo>,
    offset: Offset
): Any? {
    return visibleItemsInfo.firstOrNull { item ->
        val left = item.offset.x.toFloat()
        val top = item.offset.y.toFloat()
        val right = left + item.size.width.toFloat()
        val bottom = top + item.size.height.toFloat()
        offset.x in left..right && offset.y in top..bottom
    }?.key
}

/**
 * Modifier adding gallery-style long-press-and-slide multi-selection to a `LazyVerticalGrid`.
 * Long-pressing an item starts selection on that item; dragging over neighboring items selects
 * every hovered item (tracked with `lastHoveredKey` to avoid duplicate callbacks / flicker).
 */
fun Modifier.galleryDragSelect(
    gridState: LazyGridState,
    keysDependency: Any?,
    onSelectKey: (String) -> Unit
): Modifier = this.pointerInput(gridState, keysDependency) {
    var lastHoveredKey: String? = null
    detectDragGesturesAfterLongPress(
        onDragStart = { startOffset ->
            val hitKey = findGridItemKeyAtOffset(
                visibleItemsInfo = gridState.layoutInfo.visibleItemsInfo,
                offset = startOffset
            ) as? String
            if (hitKey != null) {
                lastHoveredKey = hitKey
                onSelectKey(hitKey)
            }
        },
        onDrag = { change, _ ->
            change.consume()
            val hitKey = findGridItemKeyAtOffset(
                visibleItemsInfo = gridState.layoutInfo.visibleItemsInfo,
                offset = change.position
            ) as? String
            if (hitKey != null && hitKey != lastHoveredKey) {
                lastHoveredKey = hitKey
                onSelectKey(hitKey)
            }
        },
        onDragEnd = {
            lastHoveredKey = null
        },
        onDragCancel = {
            lastHoveredKey = null
        }
    )
}
