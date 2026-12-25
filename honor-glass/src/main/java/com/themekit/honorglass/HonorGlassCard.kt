package com.themekit.honorglass

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewParent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Honor liquid-glass content card.
 *
 *  - onClick == null: static glass card (same native material + native OUTER_SHADOW as
 *    [HonorGlassContainer]); only the Column content layout and default padding are fixed.
 *  - onClick != null: clickable card using Honor's native interactive HnVisualEffectLayout
 *    (MICRO 3dp scaling, micro movement, deformation, glow, spring-back, native OUTER_SHADOW).
 *    A topmost pointer layer consumes the gesture, forwards the exact MotionEvent stream to the
 *    native view and invokes onClick on a tap; the Column content mirrors the native
 *    scale / translation every frame so text stays glued to the glass while pressing/dragging.
 *
 * For cards that contain their own buttons / inputs, use [HonorGlassContainer] instead so the
 * children keep receiving touches directly.
 */
@Composable
fun HonorGlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    glassMode: Int = HonorGlassEngine.MODE_LIQUID,
    cornerRadius: Dp = 24.dp,
    shape: Shape = RoundedCornerShape(cornerRadius),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    contentColor: Color = MiuixTheme.colorScheme.onSurface,
    fallbackColor: Int? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = LocalHonorGlassTokens.current
    val isInDark = isSystemInDarkTheme()
    val glassActive = glassMode == HonorGlassEngine.MODE_LIQUID ||
        glassMode == HonorGlassEngine.MODE_FROSTED
    val clickable = onClick != null
    val resolvedFallback = fallbackColor
        ?: if (isInDark) 0xCC1B1F2A.toInt() else 0xF5FFFFFF.toInt()
    val touchSlop = LocalViewConfiguration.current.touchSlop

    var nativeGlassView by remember { mutableStateOf<View?>(null) }
    var glassScaleX by remember { mutableFloatStateOf(1f) }
    var glassScaleY by remember { mutableFloatStateOf(1f) }
    var glassTx by remember { mutableFloatStateOf(0f) }
    var glassTy by remember { mutableFloatStateOf(0f) }
    val nativeReady = glassActive && nativeGlassView != null
    val showComposeShadow = !nativeReady

    // Mirror the native interactive glass transform onto the Compose content layer.
    LaunchedEffect(nativeGlassView, glassActive) {
        val v = nativeGlassView
        if (!glassActive || v == null) {
            glassScaleX = 1f
            glassScaleY = 1f
            glassTx = 0f
            glassTy = 0f
            return@LaunchedEffect
        }
        while (isActive) {
            withFrameNanos {
                glassScaleX = v.scaleX
                glassScaleY = v.scaleY
                glassTx = v.translationX
                glassTy = v.translationY
            }
        }
    }

    // Native press expansion and OUTER_SHADOW draw outside the 24dp card bounds;
    // AndroidViewHolder clips children by default, so relax its parents (same as Button/Input).
    LaunchedEffect(nativeGlassView) {
        val v = nativeGlassView ?: return@LaunchedEffect
        v.post {
            var parent: ViewParent? = v.parent
            var depth = 0
            while (parent is ViewGroup && depth < 6) {
                parent.clipChildren = false
                parent.clipToPadding = false
                parent = parent.parent
                depth++
            }
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val clickAction: () -> Unit = { onClick?.invoke() }

    Box(
        modifier = modifier
            .then(
                if (showComposeShadow) {
                    Modifier.dropShadow(
                        shape = shape,
                        shadow = Shadow(
                            radius = tokens.shadowRadius,
                            color = Color.Black,
                            alpha = if (isInDark) tokens.shadowAlphaDark else tokens.shadowAlphaLight,
                        ),
                    )
                } else Modifier
            )
            .then(
                if (clickable) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        enabled = enabled,
                        role = Role.Button,
                        onClick = clickAction,
                    )
                } else Modifier
            ),
    ) {
        if (glassActive) {
            HonorGlassBackdrop(
                mode = glassMode,
                modifier = Modifier.matchParentSize(),
                cornerRadiusDp = cornerRadius.value,
                interactive = clickable && enabled,
                skipRenderLayer = false,
                fallbackColor = resolvedFallback,
                onNativeViewReady = { nativeGlassView = it },
            )
        } else {
            Box(Modifier.matchParentSize().background(Color(resolvedFallback), shape))
        }
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Column(
                modifier = Modifier
                    .padding(contentPadding)
                    .graphicsLayer {
                        scaleX = glassScaleX
                        scaleY = glassScaleY
                        translationX = glassTx
                        translationY = glassTy
                    },
                content = content,
            )
        }
        if (nativeReady && clickable && enabled) {
            // Topmost layer: consumes the raw Compose gesture before the AndroidView sees it,
            // feeds the same MotionEvent stream into Honor's native interactive view, and fires
            // onClick on a tap. Same pattern as HonorGlassButton.
            Box(
                Modifier
                    .matchParentSize()
                    .pointerInput(nativeGlassView, enabled, touchSlop) {
                        val target = nativeGlassView ?: return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial,
                            )
                            down.consume()
                            val downTime = SystemClock.uptimeMillis()
                            val startX = down.position.x
                            val startY = down.position.y
                            var lastX = startX
                            var lastY = startY
                            var moved = false
                            var canceled = false
                            sendCardTouch(target, downTime, downTime, MotionEvent.ACTION_DOWN, lastX, lastY)
                            var released = false
                            while (!released) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null) {
                                    canceled = true
                                    break
                                }
                                event.changes.forEach { it.consume() }
                                lastX = change.position.x
                                lastY = change.position.y
                                if (change.pressed) {
                                    val dx = lastX - startX
                                    val dy = lastY - startY
                                    if (dx * dx + dy * dy > touchSlop * touchSlop) moved = true
                                    if (change.position != change.previousPosition) {
                                        sendCardTouch(
                                            target, downTime, SystemClock.uptimeMillis(),
                                            MotionEvent.ACTION_MOVE, lastX, lastY,
                                        )
                                    }
                                } else {
                                    released = true
                                }
                            }
                            sendCardTouch(
                                target,
                                downTime,
                                SystemClock.uptimeMillis(),
                                if (canceled) MotionEvent.ACTION_CANCEL else MotionEvent.ACTION_UP,
                                lastX,
                                lastY,
                            )
                            if (!moved && !canceled) clickAction()
                        }
                    },
            )
        }
    }
}

private fun sendCardTouch(
    view: View,
    downTime: Long,
    eventTime: Long,
    action: Int,
    x: Float,
    y: Float,
) {
    val ev = MotionEvent.obtain(downTime, eventTime, action, x, y, 0)
    try {
        view.dispatchTouchEvent(ev)
    } catch (_: Throwable) {
    } finally {
        ev.recycle()
    }
}
