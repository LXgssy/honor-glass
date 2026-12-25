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
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.isActive
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Honor Messages (信息) top search input, rebuilt on the native Honor liquid-glass backdrop.
 *
 * Geometry and colors copy HwSearchView's transparency style (Widget.Magic.HwSearchView.
 * Transparency.Base): 38dp capsule, 12dp start / 8dp end padding, 18dp search glyph with 4dp
 * gap, 14sp medium text, 38% black placeholder and a 36dp clear button using Honor's
 * regular close glyph. The editable text layer is a normal Compose BasicTextField so IME,
 * selection, cursor and accessibility behave natively.
 *
 * The glass backdrop is Honor's interactive HnVisualEffectLayout using the Messages search
 * animator repo (SearchViewAnimatorParamsRepo): MICRO 3dp scaling, micro movement, edge
 * deformation, glow and spring-back, with skipRenderLayer=false so the native OUTER_SHADOW
 * moves and deforms with the capsule. Pointer input is observed at the Main pass: taps go to
 * the Compose text / clear children first, and once a drag passes touch slop on non-text area
 * the moves are consumed so the parent list does not scroll while the glass is pulled (like
 * StylableLayout's requestDisallowInterceptTouchEvent). The content layer mirrors the native
 * view's scale / translation every frame so text and glyphs stay attached to the glass.
 */
@Composable
fun HonorGlassInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "搜索",
    enabled: Boolean = true,
    height: Dp = 38.dp,
    cornerRadius: Dp = 22.dp,
    glassMode: Int = HonorGlassEngine.MODE_LIQUID,
    showSearchIcon: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    showClearButton: Boolean = true,
    onClear: (() -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    keyboardActions: KeyboardActions? = null,
    textStyle: TextStyle? = null,
    fallbackColor: Int = 0x80FFFFFF.toInt(),
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val tokens = LocalHonorGlassTokens.current
    val isInDark = isSystemInDarkTheme()
    val glassActive = glassMode == HonorGlassEngine.MODE_LIQUID ||
        glassMode == HonorGlassEngine.MODE_FROSTED
    val primaryText = Color(if (isInDark) 0xE5FFFFFF.toInt() else 0xE5000000.toInt())
    val placeholderText = Color(if (isInDark) 0x61FFFFFF else 0x61000000)
    val glyphColor = Color(if (isInDark) 0x61FFFFFF else 0x61000000)
    val clearColor = Color(if (isInDark) 0x8CFFFFFF.toInt() else 0x8C000000.toInt())
    val cursorColor = MiuixTheme.colorScheme.primary
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val focusRequester = remember { FocusRequester() }
    val containerInteractionSource = remember { MutableInteractionSource() }
    val textPressed by interactionSource.collectIsPressedAsState()
    val containerPressed by containerInteractionSource.collectIsPressedAsState()
    val pressed = textPressed || containerPressed

    var nativeGlassView by remember { mutableStateOf<View?>(null) }
    var glassScaleX by remember { mutableFloatStateOf(1f) }
    var glassScaleY by remember { mutableFloatStateOf(1f) }
    var glassTx by remember { mutableFloatStateOf(0f) }
    var glassTy by remember { mutableFloatStateOf(0f) }
    val nativeReady = glassActive && nativeGlassView != null

    val resolvedTextStyle = textStyle ?: TextStyle(
        color = primaryText,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 20.sp,
    )
    val clear: () -> Unit = {
        onValueChange("")
        onClear?.invoke()
    }
    val actions = keyboardActions ?: KeyboardActions(onSearch = { onSearch?.invoke() })

    // Mirror the native interactive glass transform onto the Compose text / glyph layer.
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

    // Native press expansion, drag deformation and OUTER_SHADOW all draw outside the 38dp
    // AndroidView bounds; relax AndroidViewHolder's default clipping (same as HonorGlassButton).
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

    val showComposeShadow = !nativeReady
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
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
            .pointerInput(nativeGlassView, enabled, glassActive) {
                val target = nativeGlassView
                if (!glassActive || !enabled || target == null) return@pointerInput
                awaitEachGesture {
                    // Observe at Main pass: descendants (BasicTextField / clear button) get taps and
                    // text gestures first; once a drag passes touch slop on non-text area we consume
                    // the move so the page does not scroll while the glass is being pulled.
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Main,
                    )
                    val downTime = SystemClock.uptimeMillis()
                    val downX = down.position.x
                    val downY = down.position.y
                    var lastX = downX
                    var lastY = downY
                    var dragging = false
                    sendInputTouch(target, downTime, downTime, MotionEvent.ACTION_DOWN, lastX, lastY)
                    var released = false
                    while (!released) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null) {
                            sendInputTouch(
                                target, downTime, SystemClock.uptimeMillis(),
                                MotionEvent.ACTION_CANCEL, lastX, lastY,
                            )
                            released = true
                        } else {
                            lastX = change.position.x
                            lastY = change.position.y
                            val dx = lastX - downX
                            val dy = lastY - downY
                            if (!dragging && dx * dx + dy * dy > touchSlop * touchSlop) {
                                dragging = true
                            }
                            if (change.position != change.previousPosition) {
                                sendInputTouch(
                                    target, downTime, SystemClock.uptimeMillis(),
                                    MotionEvent.ACTION_MOVE, lastX, lastY,
                                )
                            }
                            if (change.pressed) {
                                if (dragging) {
                                    event.changes.forEach { c ->
                                        if (!c.isConsumed) c.consume()
                                    }
                                }
                            } else {
                                sendInputTouch(
                                    target, downTime, SystemClock.uptimeMillis(),
                                    MotionEvent.ACTION_UP, lastX, lastY,
                                )
                                released = true
                            }
                        }
                    }
                }
            }
    ) {
        if (glassActive) {
            HonorGlassBackdrop(
                mode = glassMode,
                modifier = Modifier.matchParentSize(),
                cornerRadiusDp = cornerRadius.value,
                interactive = enabled,
                skipRenderLayer = false,
                buttonAnimator = false,
                searchAnimator = true,
                fallbackColor = fallbackColor,
                onNativeViewReady = { nativeGlassView = it },
            )
        } else {
            Box(Modifier.matchParentSize().background(Color(fallbackColor), shape))
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    scaleX = glassScaleX
                    scaleY = glassScaleY
                    translationX = glassTx
                    translationY = glassTy
                },
        ) {
            // Tap target covering the whole capsule so touches never fall through to the
            // AndroidView (which would feed the native animator twice); taps on glyph/padding
            // focus the field, taps on the text/clear child keep their own native behaviour.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = containerInteractionSource,
                        indication = null,
                        enabled = enabled,
                        onClick = { focusRequester.requestFocus() },
                    ),
            ) {
                // Matches hwsearchview_search_bg_actived's 5% pressed scrim.
                if (pressed) {
                    Box(Modifier.fillMaxSize().background(Color(0x0C000000), shape))
                }
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 12.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (leadingIcon != null) {
                        leadingIcon()
                        Spacer(Modifier.width(4.dp))
                    } else if (showSearchIcon) {
                        HonorGlyph(
                            vector = HonorSearchGlyph,
                            tint = glyphColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester),
                        enabled = enabled,
                        singleLine = true,
                        textStyle = resolvedTextStyle,
                        keyboardOptions = keyboardOptions,
                        keyboardActions = actions,
                        interactionSource = interactionSource,
                        cursorBrush = SolidColor(cursorColor),
                        decorationBox = { innerTextField ->
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                                if (value.isEmpty()) {
                                    Text(
                                        text = placeholder,
                                        color = placeholderText,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                innerTextField()
                            }
                        },
                    )
                    if (trailingIcon != null) {
                        trailingIcon()
                    }
                    if (showClearButton && value.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .padding(2.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    enabled = enabled,
                                    role = Role.Button,
                                    onClick = clear,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            HonorGlyph(
                                vector = HonorClearGlyph,
                                tint = clearColor,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun sendInputTouch(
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

@Composable
private fun HonorGlyph(
    vector: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.graphics.vector.rememberVectorPainter(vector),
        contentDescription = null,
        modifier = modifier,
        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint),
    )
}

private val HonorSearchGlyph: ImageVector
    get() = Icons.Rounded.Search

private val HonorClearGlyph: ImageVector
    get() = Icons.Rounded.Close
