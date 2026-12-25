// Adapted from compose-miuix-ui example (IosLiquidGlassNavigationBar) — Apache 2.0.

package com.themekit.honorglass

import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.themekit.honorglass.liquid.InnerShadow
import com.themekit.honorglass.liquid.innerShadow
import com.themekit.honorglass.liquid.lens
import com.themekit.honorglass.liquid.rememberCombinedBackdrop
import com.themekit.honorglass.liquid.vibrancy
import com.themekit.honorglass.animation.DampedDragAnimation
import com.themekit.honorglass.animation.InteractiveHighlight
import androidx.compose.foundation.isSystemInDarkTheme
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.EdgeLightSource
import top.yukonga.miuix.kmp.material.EdgePeak
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.drawEdgeStroke
import top.yukonga.miuix.kmp.material.sensor.rememberDeviceTilt
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

val LocalHonorGlassTabScale = staticCompositionLocalOf<(Int) -> Float> { { 1f } }

private val iosIndicatorSpecular = EdgeStroke(
    width = 1.dp,
    bevel = 2.dp,
    color = Color.White.copy(alpha = 0.12f),
    primary = EdgeLightSource(0.5f, -0.3f, -0.05f),
    secondary = EdgeLightSource(0.5f, 0.8f, -0.5f, intensity = 0.4f),
    peak = EdgePeak.Dual,
)

// The reference point used by the EdgeStroke shader.
private const val LIGHT_REF_X = 0.5f
private const val LIGHT_REF_Y = 0.7f
private const val GRAVITY_DIR_THRESHOLD_SQ = 0.01f // |g_xy| > 0.1, ≈ 6° tilt
private const val GRAVITY_ANGLE_STEP_RAD = (3.0 * PI / 180.0).toFloat()

/** Tracks gravity for the rim's primary light with a clockwise offset. */
@Composable
private fun rememberQuantizedGravityAngle(): State<Float> {
    val tiltState = rememberDeviceTilt()
    return remember(tiltState) {
        derivedStateOf {
            val tilt = tiltState.value
            val magnitudeSquared = tilt.gravityX * tilt.gravityX + tilt.gravityY * tilt.gravityY
            if (magnitudeSquared > GRAVITY_DIR_THRESHOLD_SQ) {
                (atan2(tilt.gravityY, tilt.gravityX) / GRAVITY_ANGLE_STEP_RAD).roundToInt() * GRAVITY_ANGLE_STEP_RAD
            } else {
                (-PI / 2).toFloat()
            }
        }
    }
}

@Composable
private fun rememberGravityRotatedHighlight(
    base: EdgeStroke = iosIndicatorSpecular,
    extraDegrees: Float = 0f,
): State<EdgeStroke> {
    val angle = rememberQuantizedGravityAngle()
    return remember(angle, base, extraDegrees) {
        derivedStateOf {
            val rad = angle.value + (extraDegrees * PI / 180.0).toFloat()
            base.copy(primary = base.primary.copy(x = LIGHT_REF_X + cos(rad), y = LIGHT_REF_Y + sin(rad)))
        }
    }
}

@Composable
fun RowScope.HonorGlassBottomBarItem(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    index: Int = -1,
    content: @Composable ColumnScope.() -> Unit
) {
    val scale = LocalHonorGlassTabScale.current
    Column(
        modifier
            .semantics(mergeDescendants = true) {
                this.selected = selected
                role = Role.Tab
                onClick {
                    onClick()
                    true
                }
            }
            .onKeyEvent { event ->
                val activationKey = event.key == Key.Enter ||
                        event.key == Key.NumPadEnter || event.key == Key.Spacebar
                if (activationKey) {
                    if (event.type == KeyEventType.KeyUp) onClick()
                    true
                } else false
            }
            .focusable()
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer {
                val scale = scale(index)
                scaleX = scale
                scaleY = scale
            },
        verticalArrangement = Arrangement.spacedBy(0.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}

@Composable
fun HonorGlassBottomBar(
    modifier: Modifier = Modifier,
    selectedIndex: Int,
    onSelected: (index: Int) -> Unit,
    backdrop: Backdrop,
    tabsCount: Int,
    isBlurEnabled: Boolean = true,
    glassMode: Int = -1,
    accentColor: Color = MiuixTheme.colorScheme.primary,
    tabContentColor: Color = MiuixTheme.colorScheme.onSurface,
    surfaceContainer: Color = MiuixTheme.colorScheme.surfaceContainer,
    content: @Composable RowScope.((Int) -> Unit) -> Unit
) {
    val isInDark = isSystemInDarkTheme()
    val tokens = LocalHonorGlassTokens.current
    val pillShape = remember { CircleShape }
    val glassActive = glassMode == HonorGlassEngine.MODE_LIQUID || glassMode == HonorGlassEngine.MODE_FROSTED
    val containerColor = if (isBlurEnabled) {
        surfaceContainer.copy(0.4f)
    } else {
        surfaceContainer
    }

    val tabsBackdrop = rememberLayerBackdrop()
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()

    var tabWidthPx by remember { mutableFloatStateOf(0f) }
    var totalWidthPx by remember { mutableFloatStateOf(0f) }

    // The official Honor press feedback (scale / micro-movement / deformation / glow) is owned by
    // the native HnVisualEffectLayout style engine. It only runs when MotionEvents reach that view.
    var nativeGlassView by remember { mutableStateOf<View?>(null) }
    var glassScaleX by remember { mutableFloatStateOf(1f) }
    var glassScaleY by remember { mutableFloatStateOf(1f) }
    var glassTx by remember { mutableFloatStateOf(0f) }
    var glassTy by remember { mutableFloatStateOf(0f) }

    val view = LocalView.current
    var nativeFollowView by remember { mutableStateOf<View?>(null) }
    var springDragScaleX by remember { mutableFloatStateOf(1f) }
    var springDragScaleY by remember { mutableFloatStateOf(1f) }
    var springDragReady by remember { mutableStateOf(false) }
    var springDragHelper by remember { mutableStateOf<HonorSpringDrag?>(null) }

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

    LaunchedEffect(nativeFollowView, glassActive) {
        springDragHelper?.release()
        springDragHelper = null
        springDragReady = false
        springDragScaleX = 1f
        springDragScaleY = 1f
        val followView = nativeFollowView
        if (glassActive && followView != null) {
            val helper = HonorSpringDrag.create(followView) { sx, sy ->
                springDragScaleX = sx
                springDragScaleY = sy
            }
            springDragHelper = helper
            springDragReady = helper != null
        }
    }
    DisposableEffect(Unit) {
        onDispose { springDragHelper?.release() }
    }

    val offsetAnimation = remember { Animatable(0f) }
    val rubberBandPx = with(density) { HonorGlassMotion.RUBBER_BAND_DP.dp.toPx() }
    val panelOffset by remember(rubberBandPx) {
        derivedStateOf {
            if (totalWidthPx == 0f) {
                0f
            } else {
                val fraction = (offsetAnimation.value / totalWidthPx).fastCoerceIn(-1f, 1f)
                rubberBandPx * fraction.sign * EaseOut.transform(abs(fraction))
            }
        }
    }

    var currentIndex by remember { mutableIntStateOf(selectedIndex) }
    val onSelectedUpdated by rememberUpdatedState(onSelected)

    fun indexAt(positionX: Float): Int {
        if (tabWidthPx == 0f) return currentIndex
        val horizontalPaddingPx = with(density) { (tokens.bottomBarPadding + tokens.bottomBarItemMarginOffset).toPx() }
        val logicalX = if (isLtr) positionX else totalWidthPx - positionX
        return ((logicalX - horizontalPaddingPx) / tabWidthPx)
            .toInt()
            .coerceIn(0, tabsCount - 1)
    }

    var lastHapticIndex by remember { mutableIntStateOf(-1) }
    val dampedDragAnimation = remember(animationScope, tabsCount, density, isLtr, glassActive) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedIndex.toFloat(),
            valueRange = 0f..(tabsCount - 1).toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 62f / 46f,
            liquidFollow = glassActive,
            canDrag = { offset ->
                offset.x in 0f..totalWidthPx
            },
            onDragStarted = { position ->
                val touchedIndex = indexAt(position.x)
                lastHapticIndex = touchedIndex
                if (glassActive) {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }
                updateValue(touchedIndex.toFloat())
            },
            onDragStopped = {
                val targetIndex = targetValue.roundToInt().coerceIn(0, tabsCount - 1)
                if (currentIndex != targetIndex) {
                    currentIndex = targetIndex
                    onSelectedUpdated(targetIndex)
                }
                lastHapticIndex = -1
                updateValue(targetIndex.toFloat())
                animationScope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }
            },
            onDragCancelled = {
                lastHapticIndex = -1
                updateValue(currentIndex.toFloat())
                animationScope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }
            },
            onDrag = { _, dragAmount ->
                if (tabWidthPx > 0f && dragAmount.x != 0f) {
                    val newTarget = (
                        targetValue + dragAmount.x / tabWidthPx * if (isLtr) 1f else -1f
                        ).coerceIn(0f, (tabsCount - 1).toFloat())
                    updateValue(newTarget, dragging = true)
                    if (glassActive) {
                        springDragHelper?.setMoveVelocityFactor(HonorGlassMotion.FOLLOW_DRAG_VELOCITY_FACTOR)
                        val hoveredIndex = newTarget.roundToInt().coerceIn(0, tabsCount - 1)
                        if (hoveredIndex != lastHapticIndex) {
                            lastHapticIndex = hoveredIndex
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        }
                    }
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                }
            }
        )
    }

    // Follow glass capsule: pops up under the finger on press / drag, stays slightly larger
    // than the selected pill, and shrinks/fades back into the selected indicator on release.
    val followAlpha = remember { Animatable(0f) }
    val followScaleX = remember { Animatable(1f) }
    val followScaleY = remember { Animatable(1f) }
    var pressStartTime by remember { mutableStateOf(0L) }
    val followGrowPx = with(density) { HonorGlassMotion.FOLLOW_GROW_DP.dp.toPx() }
    val followBaseHeightPx = with(density) { tokens.itemHeight.toPx() }
    val followTargetScaleX = if (tabWidthPx > 0f) 1f + followGrowPx / tabWidthPx else 1f
    val followTargetScaleY = 1f + followGrowPx / followBaseHeightPx

    LaunchedEffect(dampedDragAnimation.isPressed) {
        if (dampedDragAnimation.isPressed) {
            pressStartTime = SystemClock.uptimeMillis()
            springDragScaleX = 1f
            springDragScaleY = 1f
            launch {
                followAlpha.animateTo(
                    1f,
                    spring(dampingRatio = HonorGlassMotion.FOLLOW_ALPHA_DAMPING, stiffness = HonorGlassMotion.FOLLOW_ALPHA_STIFFNESS, visibilityThreshold = 0.001f),
                )
            }
            launch {
                followScaleX.animateTo(
                    followTargetScaleX,
                    spring(dampingRatio = HonorGlassMotion.FOLLOW_SCALE_X_DAMPING, stiffness = HonorGlassMotion.FOLLOW_SCALE_STIFFNESS, visibilityThreshold = 0.001f),
                )
            }
            launch {
                followScaleY.animateTo(
                    followTargetScaleY,
                    spring(dampingRatio = HonorGlassMotion.FOLLOW_SCALE_Y_DAMPING, stiffness = HonorGlassMotion.FOLLOW_SCALE_STIFFNESS, visibilityThreshold = 0.001f),
                )
            }
        } else {
            val elapsed = SystemClock.uptimeMillis() - pressStartTime
            if (pressStartTime != 0L && elapsed < HonorGlassMotion.FOLLOW_GATE_MS) {
                delay(HonorGlassMotion.FOLLOW_GATE_MS - elapsed)
            }
            launch {
                followAlpha.animateTo(
                    0f,
                    spring(dampingRatio = HonorGlassMotion.FOLLOW_ALPHA_DAMPING, stiffness = HonorGlassMotion.FOLLOW_ALPHA_STIFFNESS, visibilityThreshold = 0.001f),
                )
            }
            launch {
                followScaleX.animateTo(
                    1f,
                    spring(dampingRatio = HonorGlassMotion.FOLLOW_SCALE_X_DAMPING, stiffness = HonorGlassMotion.FOLLOW_SCALE_STIFFNESS, visibilityThreshold = 0.001f),
                )
            }
            launch {
                followScaleY.animateTo(
                    1f,
                    spring(dampingRatio = HonorGlassMotion.FOLLOW_SCALE_Y_DAMPING, stiffness = HonorGlassMotion.FOLLOW_SCALE_STIFFNESS, visibilityThreshold = 0.001f),
                )
            }
        }
    }

    LaunchedEffect(selectedIndex) {
        if (currentIndex != selectedIndex) {
            currentIndex = selectedIndex
            dampedDragAnimation.animateToValue(selectedIndex.toFloat())
        }
    }

    fun activateTab(index: Int) {
        if (index !in 0 until tabsCount) return
        if (currentIndex != index) {
            currentIndex = index
            onSelectedUpdated(index)
        }
        dampedDragAnimation.animateToValue(index.toFloat())
    }

    val interactiveHighlight = remember(animationScope, tabWidthPx, dampedDragAnimation) {
        InteractiveHighlight(
            animationScope = animationScope,
            position = { size, _ ->
                Offset(
                    if (isLtr) (dampedDragAnimation.value + 0.5f) * tabWidthPx + panelOffset
                    else size.width - (dampedDragAnimation.value + 0.5f) * tabWidthPx + panelOffset,
                    size.height / 2f
                )
            }
        )
    }

    val baseHighlight = rememberGravityRotatedHighlight(extraDegrees = -45f)
    val pillHighlight = rememberGravityRotatedHighlight(extraDegrees = 90f)

    val combinedBackdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop)

    val tabScaleProvider = remember(glassActive, tabWidthPx, dampedDragAnimation, followAlpha) {
        { index: Int ->
            if (glassActive && tabWidthPx > 0f) {
                val paddingPx = (tokens.bottomBarPadding + tokens.bottomBarItemMarginOffset).value * density.density
                val followCenter = paddingPx + (dampedDragAnimation.value + 0.5f) * tabWidthPx
                val tabCenter = paddingPx + (index + 0.5f) * tabWidthPx
                val distance = abs(followCenter - tabCenter)
                val proximity = (1f - distance / (tabWidthPx * 0.9f)).coerceAtLeast(0f)
                val alpha = followAlpha.value.coerceIn(0f, 1f)
                1f + proximity * HonorGlassMotion.TAB_PROXIMITY_SCALE * alpha
            } else {
                lerp(1f, 1.2f, dampedDragAnimation.pressProgress)
            }
        }
    }

    Box(
        modifier = modifier
            .width(IntrinsicSize.Min)
            // Draw the bar shadow behind the native glass. Applying dropShadow to the foreground
            // Row (as before) painted a 10% black pill over the glass and made it look grey.
            .dropShadow(
                shape = pillShape,
                shadow = Shadow(
                    radius = tokens.shadowRadius,
                    color = Color.Black,
                    alpha = if (isInDark) tokens.shadowAlphaDark else tokens.shadowAlphaLight,
                ),
            )
            .then(
                if (glassActive) Modifier.forwardTouchToNativeGlass(
                    viewProvider = { nativeGlassView },
                    onTouch = { event -> springDragHelper?.onTouch(event) },
                ) else Modifier
            )
            // Attach drag detection to the outer container so overlays drawn above the tab Row
            // (selected/follow glass capsules) cannot steal the gesture from the drag handler.
            .then(dampedDragAnimation.modifier),
        contentAlignment = Alignment.CenterStart
    ) {
        if (glassActive) {
            HonorGlassBackdrop(
                mode = glassMode,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { translationX = panelOffset },
                cornerRadiusDp = tokens.baseCornerRadius.value,
                onNativeViewReady = { nativeGlassView = it },
            )
        }
        if (glassActive && tabWidthPx > 0f) {
            val tabWidthDp = with(density) { tabWidthPx.toDp() }
            val indicatorWidthDp = tabWidthDp + tokens.bottomBarItemMarginOffset * 2
            // Resting selected indicator: clean translucent pill with no blur/glass layer.
            // Tint matches SelectedGlassRepo's blur colours (light #000 alpha 15, dark #FFF
            // alpha 31) so the resting highlight keeps the same tone, but the content under
            // it stays sharp instead of being blurred. Draw it as a plain Android View so it
            // sits in the same native-view z order above the bar's AndroidView glass.
            val selectedTintArgb = if (isInDark) 0x1FFFFFFF else 0x0F000000
            val selectedRadiusPx = with(density) { tokens.indicatorCornerRadius.toPx() }
            Box(
                Modifier
                    // Official Reader order: HnSelectedIndicator is child index 0, below the
                    // item icon/text views, so its highlight never hides the label.
                    .zIndex(0f)
                    .padding(horizontal = tokens.bottomBarPadding)
                    .graphicsLayer {
                        val progressOffset = dampedDragAnimation.value * tabWidthPx
                        translationX = if (isLtr) progressOffset + panelOffset + glassTx else -progressOffset + panelOffset + glassTx
                        translationY = glassTy
                        val deformX = if (springDragReady) springDragScaleX else 1f
                        val deformY = if (springDragReady) springDragScaleY else 1f
                        // Shares the follow capsule's official zoom / spring-drag deformation.
                        scaleX = followScaleX.value * deformX * glassScaleX
                        scaleY = followScaleY.value * deformY * glassScaleY
                        alpha = (1f - followAlpha.value).coerceIn(0f, 1f)
                    }
                    .clip(pillShape)
                    .height(tokens.itemHeight)
                    .width(indicatorWidthDp)
            ) {
                AndroidView(
                    factory = { ctx ->
                        View(ctx).apply {
                            isClickable = false
                            isFocusable = false
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.RECTANGLE
                                cornerRadius = selectedRadiusPx
                                setColor(selectedTintArgb)
                            }
                        }
                    },
                    update = { v ->
                        (v.background as? GradientDrawable)?.apply {
                            cornerRadius = selectedRadiusPx
                            setColor(selectedTintArgb)
                        }
                    },
                    modifier = Modifier.matchParentSize(),
                )
            }

            // Follow indicator: native Honor liquid-glass capsule that pops up on press,
            // follows the finger with spring/stretch during drag, and contracts on release.
            // The native OUTER_SHADOW effect provides the shadow; a Compose dropShadow here
            // would sit behind the transparent glass and darken the capsule interior.
            Box(
                Modifier
                    .zIndex(3f)
                    .padding(horizontal = tokens.bottomBarPadding)
                    .graphicsLayer {
                        val progressOffset = dampedDragAnimation.value * tabWidthPx
                        translationX = if (isLtr) progressOffset + panelOffset + glassTx else -progressOffset + panelOffset + glassTx
                        translationY = glassTy
                        val deformX: Float
                        val deformY: Float
                        if (springDragReady) {
                            deformX = springDragScaleX
                            deformY = springDragScaleY
                        } else {
                            val lag = (dampedDragAnimation.targetValue - dampedDragAnimation.value)
                                .coerceIn(-HonorGlassMotion.FOLLOW_DEFORM_LAG_LIMIT, HonorGlassMotion.FOLLOW_DEFORM_LAG_LIMIT)
                            deformX = 1f + lag * HonorGlassMotion.FOLLOW_DEFORM_X
                            deformY = 1f - lag * HonorGlassMotion.FOLLOW_DEFORM_Y
                        }
                        scaleX = followScaleX.value * deformX * glassScaleX
                        scaleY = followScaleY.value * deformY * glassScaleY
                        alpha = followAlpha.value.coerceIn(0f, 1f)
                    }
                    .height(tokens.itemHeight)
                    .width(indicatorWidthDp)
            ) {
                HonorGlassBackdrop(
                    mode = glassMode,
                    modifier = Modifier.matchParentSize(),
                    cornerRadiusDp = tokens.indicatorCornerRadius.value,
                    interactive = false,
                    followMaterial = true,
                    selectedMaterial = false,
                        fallbackColor = 0x40FFFFFF,
                    onNativeViewReady = { nativeFollowView = it },
                )
            }

            // Mask coloring: a duplicate content layer clipped to the selected/follow indicator
            // shape, tinted with the accent color so only the covered icons/labels change color.
            // Mirrors Gallery's official indicator path clipping; drawn above the glass capsule.
            HonorGlassAccentMask(
                outerModifier = Modifier
                    .zIndex(4f)
                    .padding(horizontal = tokens.bottomBarPadding)
                    .graphicsLayer {
                        val progressOffset = dampedDragAnimation.value * tabWidthPx
                        translationX = if (isLtr) progressOffset + panelOffset + glassTx else -progressOffset + panelOffset + glassTx
                        translationY = glassTy
                        val deformX: Float
                        val deformY: Float
                        if (springDragReady) {
                            deformX = springDragScaleX
                            deformY = springDragScaleY
                        } else {
                            val lag = (dampedDragAnimation.targetValue - dampedDragAnimation.value)
                                .coerceIn(-HonorGlassMotion.FOLLOW_DEFORM_LAG_LIMIT, HonorGlassMotion.FOLLOW_DEFORM_LAG_LIMIT)
                            deformX = 1f + lag * HonorGlassMotion.FOLLOW_DEFORM_X
                            deformY = 1f - lag * HonorGlassMotion.FOLLOW_DEFORM_Y
                        }
                        scaleX = followScaleX.value * deformX * glassScaleX
                        scaleY = followScaleY.value * deformY * glassScaleY
                    },
                tabWidthPx = tabWidthPx,
                totalWidthPx = totalWidthPx,
                index = dampedDragAnimation.value,
                isLtr = isLtr,
                accentColor = accentColor,
                tabContentColor = tabContentColor,
                tabScaleProvider = tabScaleProvider,
                content = content,
                activateTab = ::activateTab,
            )
        }
        Row(
            Modifier
                .onGloballyPositioned { layoutCoordinates ->
                    totalWidthPx = layoutCoordinates.size.width.toFloat()
                    val contentWidthPx = totalWidthPx - with(density) { ((tokens.bottomBarPadding + tokens.bottomBarItemMarginOffset) * 2).toPx() }
                    tabWidthPx = (contentWidthPx / tabsCount).coerceAtLeast(0f)
                }
                .selectableGroup()
                .graphicsLayer {
                    translationX = panelOffset + glassTx
                    translationY = glassTy
                    scaleX = glassScaleX
                    scaleY = glassScaleY
                }
                .then(
                    when {
                        glassActive -> Modifier.background(Color.Transparent, pillShape)
                        isBlurEnabled -> Modifier.drawBackdrop(
                            backdrop = backdrop,
                            shape = { pillShape },
                            effects = {
                                padding = maxOf(padding, 40.dp.toPx())
                                vibrancy()
                                blur(4.dp.toPx(), 4.dp.toPx())
                                lens(
                                    refractionHeight = 24.dp.toPx(),
                                    refractionAmount = 24.dp.toPx(),
                                )
                            },
                            onDrawFront = { drawEdgeStroke(pillShape, baseHighlight.value, 0.75f) },
                            layerBlock = {
                                val width = size.width.coerceAtLeast(1f)
                                val s = lerp(1f, 1f + 16.dp.toPx() / width, dampedDragAnimation.pressProgress)
                                scaleX = s
                                scaleY = s
                            },
                            onDrawSurface = { drawRect(containerColor) },
                        )

                        else -> Modifier.background(containerColor, pillShape)
                    }
                )
                .then(
                    if (isBlurEnabled && !glassActive) {
                        interactiveHighlight.modifier.then(interactiveHighlight.gestureModifier)
                    } else Modifier
                )
                .then(
                    // Remove the default-tinted content under the indicator pill; the accent
                    // layer above repaints exactly that path (same as Gallery's official
                    // DIFFERENCE/inside path clipping) so there is no dark ghost under blue text.
                    if (tabWidthPx > 0f && totalWidthPx > 0f) {
                        Modifier.drawWithContent {
                            val index = dampedDragAnimation.value
                            val deformX: Float
                            val deformY: Float
                            if (glassActive) {
                                if (springDragReady) {
                                    deformX = springDragScaleX
                                    deformY = springDragScaleY
                                } else {
                                    val lag = (dampedDragAnimation.targetValue - dampedDragAnimation.value)
                                        .coerceIn(-HonorGlassMotion.FOLLOW_DEFORM_LAG_LIMIT, HonorGlassMotion.FOLLOW_DEFORM_LAG_LIMIT)
                                    deformX = 1f + lag * HonorGlassMotion.FOLLOW_DEFORM_X
                                    deformY = 1f - lag * HonorGlassMotion.FOLLOW_DEFORM_Y
                                }
                            } else {
                                deformX = 1f
                                deformY = 1f
                            }
                            val scaleFactorX = if (glassActive) followScaleX.value * deformX else 1f
                            val scaleFactorY = if (glassActive) followScaleY.value * deformY else 1f
                            val insetPx = with(density) {
                                (tokens.bottomBarPadding + tokens.bottomBarItemMarginOffset).toPx()
                            }
                            val indicatorWidthPx = tabWidthPx + with(density) {
                                (tokens.bottomBarItemMarginOffset * 2).toPx()
                            }
                            val itemHeightPx = with(density) { tokens.itemHeight.toPx() }
                            val barHeightPx = with(density) { tokens.barHeight.toPx() }
                            val cx = insetPx + (index + 0.5f) * tabWidthPx
                            val cy = barHeightPx / 2f
                            val halfW = indicatorWidthPx * scaleFactorX / 2f
                            val halfH = itemHeightPx * scaleFactorY / 2f
                            val path = Path().apply {
                                addRoundRect(
                                    RoundRect(
                                        rect = Rect(cx - halfW, cy - halfH, cx + halfW, cy + halfH),
                                        cornerRadius = CornerRadius(halfH, halfH),
                                    )
                                )
                            }
                            clipPath(path, ClipOp.Difference) {
                                this@drawWithContent.drawContent()
                            }
                        }
                    } else Modifier
                )
                .height(tokens.barHeight)
                .padding(
                    horizontal = tokens.bottomBarPadding + tokens.bottomBarItemMarginOffset,
                    vertical = tokens.bottomBarPadding,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(
                LocalHonorGlassTabScale provides tabScaleProvider,
                LocalContentColor provides tabContentColor,
            ) {
                content(::activateTab)
            }
        }

        if (isBlurEnabled && !glassActive) {
            CompositionLocalProvider(
                LocalHonorGlassTabScale provides tabScaleProvider,
                LocalContentColor provides accentColor,
            ) {
                Row(
                    Modifier
                        .clearAndSetSemantics {}
                        .alpha(0f)
                        .layerBackdrop(tabsBackdrop)
                        .graphicsLayer {
                            translationX = panelOffset + glassTx
                            translationY = glassTy
                            scaleX = glassScaleX
                            scaleY = glassScaleY
                        }
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { pillShape },
                            effects = {
                                vibrancy()
                                blur(4.dp.toPx(), 4.dp.toPx())
                                lens(
                                    refractionHeight = 24.dp.toPx(),
                                    refractionAmount = 24.dp.toPx(),
                                )
                            },
                            onDrawSurface = { drawRect(containerColor) },
                        )
                        .then(interactiveHighlight.modifier)
                        .height(tokens.itemHeight)
                        .padding(horizontal = tokens.bottomBarPadding + tokens.bottomBarItemMarginOffset),
                    verticalAlignment = Alignment.CenterVertically,
                    content = { content(::activateTab) }
                )
            }
        }

        if (tabWidthPx > 0f && !glassActive) {
            val tabWidthDp = with(density) { tabWidthPx.toDp() }
            val indicatorWidthDp = tabWidthDp + tokens.bottomBarItemMarginOffset * 2
            if (isBlurEnabled) {
                Box(
                    Modifier
                        .padding(horizontal = tokens.bottomBarPadding)
                        .graphicsLayer {
                            val progressOffset = dampedDragAnimation.value * tabWidthPx
                            translationX = if (isLtr) progressOffset + panelOffset else -progressOffset + panelOffset
                        }
                        .drawBackdrop(
                            backdrop = combinedBackdrop,
                            shape = { pillShape },
                            effects = {
                                val progress = dampedDragAnimation.pressProgress
                                lens(
                                    refractionHeight = 10.dp.toPx() * progress,
                                    refractionAmount = 14.dp.toPx() * progress,
                                    depthEffect = true,
                                    chromaticAberration = 0.5f,
                                )
                            },
                            onDrawFront = { drawEdgeStroke(pillShape, pillHighlight.value, dampedDragAnimation.pressProgress) },
                            layerBlock = {
                                scaleX = dampedDragAnimation.scaleX
                                scaleY = dampedDragAnimation.scaleY
                                val velocity = dampedDragAnimation.velocity / 10f
                                scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                                scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                            },
                            onDrawSurface = {
                                val progress = dampedDragAnimation.pressProgress
                                drawRect(
                                    color = if (!isInDark) Color.Black.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.1f),
                                    alpha = 1f - progress,
                                )
                                drawRect(Color.Black.copy(alpha = 0.03f * progress))
                            },
                        )
                        .innerShadow(shape = pillShape) {
                            InnerShadow(
                                radius = 8.dp * dampedDragAnimation.pressProgress,
                                color = Color.Black.copy(alpha = 0.15f),
                                alpha = dampedDragAnimation.pressProgress,
                            )
                        }
                        .height(tokens.itemHeight)
                        .width(indicatorWidthDp)
                )
                HonorGlassAccentMask(
                    outerModifier = Modifier
                        .padding(horizontal = tokens.bottomBarPadding)
                        .graphicsLayer {
                            val progressOffset = dampedDragAnimation.value * tabWidthPx
                            translationX = if (isLtr) progressOffset + panelOffset else -progressOffset + panelOffset
                        },
                    tabWidthPx = tabWidthPx,
                    totalWidthPx = totalWidthPx,
                    index = dampedDragAnimation.value,
                    isLtr = isLtr,
                    accentColor = accentColor,
                    tabContentColor = tabContentColor,
                    tabScaleProvider = tabScaleProvider,
                    content = content,
                    activateTab = ::activateTab,
                )
            } else {
                val nonBlurOuter = Modifier
                    .padding(horizontal = tokens.bottomBarPadding)
                    .graphicsLayer {
                        val progressOffset = dampedDragAnimation.value * tabWidthPx
                        translationX = if (isLtr) progressOffset + panelOffset else -progressOffset + panelOffset
                    }
                Box(
                    nonBlurOuter
                        .clip(pillShape)
                        .background(accentColor.copy(alpha = 0.15f), pillShape)
                        .height(tokens.itemHeight)
                        .width(indicatorWidthDp),
                )
                HonorGlassAccentMask(
                    outerModifier = nonBlurOuter,
                    tabWidthPx = tabWidthPx,
                    totalWidthPx = totalWidthPx,
                    index = dampedDragAnimation.value,
                    isLtr = isLtr,
                    accentColor = accentColor,
                    tabContentColor = tabContentColor,
                    tabScaleProvider = tabScaleProvider,
                    content = content,
                    activateTab = ::activateTab,
                )
            }
        }
    }
}

/**
 * Official-style mask coloring: duplicates the tab Row under the indicator's pill clip and paints
 * it with [accentColor], aligned to the real tab slots (including bottomBarItemMarginOffset), so
 * only the icons/labels covered by the selected/follow capsule are recolored.
 */
@Composable
private fun HonorGlassAccentMask(
    outerModifier: Modifier,
    tabWidthPx: Float,
    totalWidthPx: Float,
    index: Float,
    isLtr: Boolean,
    accentColor: Color,
    tabContentColor: Color,
    tabScaleProvider: (Int) -> Float,
    content: @Composable RowScope.((Int) -> Unit) -> Unit,
    activateTab: (Int) -> Unit,
) {
    if (tabWidthPx <= 0f || totalWidthPx <= 0f) return
    val density = LocalDensity.current
    val tokens = LocalHonorGlassTokens.current
    val pillShape = remember { CircleShape }
    val tabWidthDp = with(density) { tabWidthPx.toDp() }
    val indicatorWidthDp = tabWidthDp + tokens.bottomBarItemMarginOffset * 2
    val indicatorWidthPx = tabWidthPx + with(density) { (tokens.bottomBarItemMarginOffset * 2).toPx() }
    val innerOffsetXPx = if (isLtr) {
        -(index * tabWidthPx)
    } else {
        index * tabWidthPx - (totalWidthPx - indicatorWidthPx)
    }
    val innerOffsetYPx = 0f
    val totalWidthDp = with(density) { totalWidthPx.toDp() }
    Box(
        modifier = outerModifier
            .clip(pillShape)
            .height(tokens.itemHeight)
            .width(indicatorWidthDp),
        contentAlignment = Alignment.TopStart,
    ) {
        CompositionLocalProvider(
            LocalHonorGlassTabScale provides tabScaleProvider,
            LocalContentColor provides accentColor,
        ) {
            Row(
                modifier = Modifier
                    .clearAndSetSemantics {}
                    .requiredWidth(totalWidthDp)
                    .height(tokens.barHeight)
                    .graphicsLayer {
                        translationX = innerOffsetXPx
                        translationY = innerOffsetYPx
                    }
                    .padding(
                        horizontal = tokens.bottomBarPadding + tokens.bottomBarItemMarginOffset,
                        vertical = tokens.bottomBarPadding,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                content = { content(activateTab) },
            )
        }
    }
}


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
