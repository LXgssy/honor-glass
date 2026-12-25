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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import kotlin.math.abs
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Honor liquid-glass standalone button (search, restore-default, dial, etc.).
 *
 * Mirrors Honor Contacts' ExpandButton / Honor Wallet's toolbar "+" control:
 * - the native HnVisualEffectLayout is interactive and uses the BUTTON animator repo
 *   (ExpandButtonAnimatorParamsRepo's ScaleType.BUTTON, 16dp press expansion),
 * - skipRenderLayer is false so Honor's native OUTER_SHADOW renders and follows the view's
 *   scale / translation / deformation while pressing and dragging,
 * - a topmost pointer layer consumes the gesture and forwards it to the native view, while the
 *   Compose icon layer mirrors the native scale / translation so the glyph stays attached.
 */
@Composable
fun HonorGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    glassMode: Int = HonorGlassEngine.MODE_LIQUID,
    enabled: Boolean = true,
    fallbackColor: Int = 0x66FFFFFF,
    contentColor: Color = MiuixTheme.colorScheme.onSurface,
    onInteractionActive: ((Boolean) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val tokens = LocalHonorGlassTokens.current
    val isInDark = isSystemInDarkTheme()
    val glassActive = glassMode == HonorGlassEngine.MODE_LIQUID ||
        glassMode == HonorGlassEngine.MODE_FROSTED
    val shape = remember { CircleShape }
    val touchSlop = LocalViewConfiguration.current.touchSlop
    var nativeGlassView by remember { mutableStateOf<View?>(null) }
    var glassScaleX by remember { mutableFloatStateOf(1f) }
    var glassScaleY by remember { mutableFloatStateOf(1f) }
    var glassTx by remember { mutableFloatStateOf(0f) }
    var glassTy by remember { mutableFloatStateOf(0f) }
    var pointerActive by remember { mutableStateOf(false) }

    val nativeReady = glassActive && nativeGlassView != null
    val nativeAtRest = abs(glassScaleX - 1f) < 0.001f && abs(glassScaleY - 1f) < 0.001f &&
        abs(glassTx) < 0.75f && abs(glassTy) < 0.75f
    val interactionActive = pointerActive || (nativeReady && !nativeAtRest)
    LaunchedEffect(interactionActive) { onInteractionActive?.invoke(interactionActive) }
    val clickAction = onClick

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

    // Native button expansion (16dp) and the native OUTER_SHADOW both draw outside the 44dp
    // AndroidView bounds; AndroidViewHolder clips children by default, so relax its parents.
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
    // While the native glass view is alive Honor's native shadow replaces the Compose one so
    // the shadow follows the control's scale / translation / deformation.
    val showComposeShadow = !nativeReady
    Box(
        modifier = modifier
            .size(size)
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
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (glassActive) {
            HonorGlassBackdrop(
                mode = glassMode,
                modifier = Modifier.matchParentSize(),
                cornerRadiusDp = (size / 2).value,
                interactive = enabled,
                skipRenderLayer = false,
                buttonAnimator = true,
                fallbackColor = fallbackColor,
                onNativeViewReady = { nativeGlassView = it },
            )
        } else {
            Box(Modifier.matchParentSize().background(Color(fallbackColor), shape))
        }
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        scaleX = glassScaleX
                        scaleY = glassScaleY
                        translationX = glassTx
                        translationY = glassTy
                    },
                contentAlignment = Alignment.Center,
                content = content,
            )
        }
        if (nativeReady && enabled) {
            // Topmost layer: consumes the raw Compose gesture before the AndroidView sees it,
            // then feeds the exact same AMOTION stream into Honor's native interactive view.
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
                            pointerActive = true
                            val downTime = SystemClock.uptimeMillis()
                            val startX = down.position.x
                            val startY = down.position.y
                            var lastX = startX
                            var lastY = startY
                            var moved = false
                            var canceled = false
                            sendButtonTouch(target, downTime, downTime, MotionEvent.ACTION_DOWN, lastX, lastY)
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
                                        sendButtonTouch(
                                            target, downTime, SystemClock.uptimeMillis(),
                                            MotionEvent.ACTION_MOVE, lastX, lastY,
                                        )
                                    }
                                } else {
                                    released = true
                                }
                            }
                            sendButtonTouch(
                                target,
                                downTime,
                                SystemClock.uptimeMillis(),
                                if (canceled) MotionEvent.ACTION_CANCEL else MotionEvent.ACTION_UP,
                                lastX,
                                lastY,
                            )
                            pointerActive = false
                            if (!moved && !canceled) clickAction()
                        }
                    },
            )
        }
    }
}

private fun sendButtonTouch(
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