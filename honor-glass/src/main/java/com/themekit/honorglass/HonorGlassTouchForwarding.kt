package com.themekit.honorglass

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Feeds the current pointer stream into the native HnVisualEffectLayout without consuming it,
 * so taps/drags still reach Compose while Honor's native animator effects see every MotionEvent.
 */
internal fun Modifier.forwardTouchToNativeGlass(
    viewProvider: () -> View?,
    onTouch: (MotionEvent) -> Unit = {},
): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        var activeId: PointerId? = null
        var downTime = 0L
        var lastX = 0f
        var lastY = 0f
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val target = viewProvider()
            val id = activeId
            if (id == null) {
                val down = event.changes.firstOrNull { it.pressed && !it.previousPressed }
                if (down != null) {
                    activeId = down.id
                    downTime = SystemClock.uptimeMillis()
                    lastX = down.position.x
                    lastY = down.position.y
                    sendNativeTouch(target, downTime, downTime, MotionEvent.ACTION_DOWN, lastX, lastY, onTouch)
                }
            } else {
                val change = event.changes.firstOrNull { it.id == id }
                if (change == null) {
                    sendNativeTouch(target, downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_CANCEL, lastX, lastY, onTouch)
                    activeId = null
                } else if (change.pressed) {
                    if (change.position != change.previousPosition) {
                        lastX = change.position.x
                        lastY = change.position.y
                        sendNativeTouch(target, downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_MOVE, lastX, lastY, onTouch)
                    }
                } else {
                    lastX = change.position.x
                    lastY = change.position.y
                    sendNativeTouch(target, downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, lastX, lastY, onTouch)
                    activeId = null
                }
            }
        }
    }
}

private fun sendNativeTouch(
    view: View?,
    downTime: Long,
    eventTime: Long,
    action: Int,
    x: Float,
    y: Float,
    onTouch: (MotionEvent) -> Unit,
) {
    val ev = MotionEvent.obtain(downTime, eventTime, action, x, y, 0)
    try {
        try {
            view?.dispatchTouchEvent(ev)
        } catch (_: Throwable) {
        }
        try {
            onTouch(ev)
        } catch (_: Throwable) {
        }
    } finally {
        ev.recycle()
    }
}
