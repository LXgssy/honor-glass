// Vertical counterpart of HonorGlassBottomBar for the AI 随心握 side-bar mode.
// Reuses the same Honor native glass backdrops, selected pill and press-follow capsule.

package com.themekit.honorglass

import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.themekit.honorglass.animation.DampedDragAnimation
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.roundToInt

/** Same item semantics/layout as HonorGlassBottomBarItem, stacked vertically. */
@Composable
fun ColumnScope.HonorGlassSideBarItem(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    index: Int = -1,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scale = LocalHonorGlassTabScale.current
    val tokens = LocalHonorGlassTokens.current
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
            .fillMaxWidth()
            .height(tokens.sideItemHeight)
            .graphicsLayer {
                val s = scale(index)
                scaleX = s
                scaleY = s
            },
        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

@Composable
fun HonorGlassSideBar(
    modifier: Modifier = Modifier,
    selectedIndex: Int,
    onSelected: (index: Int) -> Unit,
    tabsCount: Int,
    glassMode: Int = -1,
    accentColor: Color = MiuixTheme.colorScheme.primary,
    tabContentColor: Color = MiuixTheme.colorScheme.onSurface,
    surfaceContainer: Color = MiuixTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.((Int) -> Unit) -> Unit,
) {
    val isInDark = isSystemInDarkTheme()
    val tokens = LocalHonorGlassTokens.current
    val pillShape = remember { CircleShape }
    val glassActive = glassMode == HonorGlassEngine.MODE_LIQUID || glassMode == HonorGlassEngine.MODE_FROSTED
    val density = LocalDensity.current
    val animationScope = rememberCoroutineScope()
    val view = LocalView.current

    var totalHeightPx by remember { mutableFloatStateOf(0f) }
    var tabHeightPx by remember { mutableFloatStateOf(0f) }

    var nativeGlassView by remember { mutableStateOf<View?>(null) }
    var nativeFollowView by remember { mutableStateOf<View?>(null) }
    var springDragScaleX by remember { mutableFloatStateOf(1f) }
    var springDragScaleY by remember { mutableFloatStateOf(1f) }
    var springDragReady by remember { mutableStateOf(false) }
    var springDragHelper by remember { mutableStateOf<HonorSpringDrag?>(null) }
    var glassScaleX by remember { mutableFloatStateOf(1f) }
    var glassScaleY by remember { mutableFloatStateOf(1f) }
    var glassTx by remember { mutableFloatStateOf(0f) }
    var glassTy by remember { mutableFloatStateOf(0f) }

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
            // Vertical sidebar: swap pointer axes so Honor's native spring drag wobbles
            // along the vertical drag direction instead of left-right.
            val helper = HonorSpringDrag.create(followView, swapAxes = true) { sx, sy ->
                springDragScaleX = sx
                springDragScaleY = sy
            }
            springDragHelper = helper
            if (helper != null) {
                helper.setMoveVelocityFactor(HonorGlassMotion.FOLLOW_DRAG_VELOCITY_FACTOR)
                springDragReady = true
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose { springDragHelper?.release() }
    }

    var currentIndex by remember { mutableIntStateOf(selectedIndex) }
    val onSelectedUpdated by rememberUpdatedState(onSelected)

    fun indexAt(positionY: Float): Int {
        if (tabHeightPx == 0f) return currentIndex
        val topPaddingPx = with(density) { tokens.barPadding.toPx() }
        return ((positionY - topPaddingPx) / tabHeightPx)
            .toInt()
            .coerceIn(0, tabsCount - 1)
    }

    var lastHapticIndex by remember { mutableIntStateOf(-1) }
    val dampedDragAnimation = remember(animationScope, tabsCount, glassActive) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedIndex.toFloat(),
            valueRange = 0f..(tabsCount - 1).toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 78f / 56f,
            liquidFollow = glassActive,
            canDrag = { offset -> offset.y in 0f..totalHeightPx },
            onDragStarted = { position ->
                val touchedIndex = indexAt(position.y)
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
            },
            onDragCancelled = {
                lastHapticIndex = -1
                updateValue(currentIndex.toFloat())
            },
            onDrag = { _, dragAmount ->
                if (tabHeightPx > 0f && dragAmount.y != 0f) {
                    val newTarget = (targetValue + dragAmount.y / tabHeightPx)
                        .coerceIn(0f, (tabsCount - 1).toFloat())
                    updateValue(newTarget, dragging = true)
                    if (glassActive) {
                        val hoveredIndex = newTarget.roundToInt().coerceIn(0, tabsCount - 1)
                        if (hoveredIndex != lastHapticIndex) {
                            lastHapticIndex = hoveredIndex
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        }
                    }
                }
            },
        )
    }

    val followAlpha = remember { Animatable(0f) }
    val followScaleX = remember { Animatable(1f) }
    val followScaleY = remember { Animatable(1f) }
    var pressStartTime by remember { mutableStateOf(0L) }
    val followGrowPx = with(density) { 16.dp.toPx() }
    val followBaseWidthPx = with(density) { tokens.sideIndicatorWidth.toPx() }
    val followBaseHeightPx = with(density) { tokens.sideIndicatorHeight.toPx() }
    val followTargetScaleX = 1f + followGrowPx / followBaseWidthPx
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

    val tabScaleProvider = remember(glassActive, tabHeightPx, dampedDragAnimation, followAlpha) {
        { index: Int ->
            if (glassActive && tabHeightPx > 0f) {
                val paddingPx = with(density) { tokens.barPadding.toPx() }
                val followCenter = paddingPx + (dampedDragAnimation.value + 0.5f) * tabHeightPx
                val tabCenter = paddingPx + (index + 0.5f) * tabHeightPx
                val distance = abs(followCenter - tabCenter)
                val proximity = (1f - distance / (tabHeightPx * 0.9f)).coerceAtLeast(0f)
                val alpha = followAlpha.value.coerceIn(0f, 1f)
                1f + proximity * HonorGlassMotion.TAB_PROXIMITY_SCALE * alpha
            } else {
                1f
            }
        }
    }

    Box(
        modifier = modifier
            .width(tokens.sideBarWidth)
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
            .then(dampedDragAnimation.modifier),
        contentAlignment = Alignment.TopStart,
    ) {
        if (glassActive) {
            HonorGlassBackdrop(
                mode = glassMode,
                modifier = Modifier.matchParentSize(),
                onNativeViewReady = { nativeGlassView = it },
            )
        }

        val selectedTintArgb = if (isInDark) 0x1FFFFFFF else 0x0F000000
        val selectedRadiusPx = with(density) { 28.dp.toPx() }

        if (tabHeightPx > 0f) {
            if (glassActive) {
                // Resting selected indicator (plain translucent pill, same as bottom bar).
                Box(
                    Modifier
                        .zIndex(0f)
                        .offset(x = tokens.barPadding, y = tokens.barPadding * 2)
                        .graphicsLayer {
                            translationX = glassTx
                            translationY = dampedDragAnimation.value * tabHeightPx + glassTy
                            scaleX = followScaleX.value * glassScaleX
                            scaleY = followScaleY.value * glassScaleY
                            alpha = (1f - followAlpha.value).coerceIn(0f, 1f)
                        }
                        .clip(pillShape)
                        .width(tokens.sideIndicatorWidth)
                        .height(tokens.sideIndicatorHeight),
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

                // Press-follow liquid glass capsule, identical native follow material as bottom bar.
                Box(
                    Modifier
                        .zIndex(3f)
                        .offset(x = tokens.barPadding, y = tokens.barPadding * 2)
                        .graphicsLayer {
                            val lag = (dampedDragAnimation.targetValue - dampedDragAnimation.value)
                                .coerceIn(-HonorGlassMotion.FOLLOW_DEFORM_LAG_LIMIT, HonorGlassMotion.FOLLOW_DEFORM_LAG_LIMIT)
                            val deformX = if (springDragReady) springDragScaleX else 1f - lag * HonorGlassMotion.FOLLOW_DEFORM_Y
                            val deformY = if (springDragReady) springDragScaleY else 1f + lag * HonorGlassMotion.FOLLOW_DEFORM_X
                            translationX = glassTx
                            translationY = dampedDragAnimation.value * tabHeightPx + glassTy
                            scaleX = followScaleX.value * deformX * glassScaleX
                            scaleY = followScaleY.value * deformY * glassScaleY
                            alpha = followAlpha.value.coerceIn(0f, 1f)
                        }
                        .width(tokens.sideIndicatorWidth)
                        .height(tokens.sideIndicatorHeight),
                ) {
                    HonorGlassBackdrop(
                        mode = glassMode,
                        modifier = Modifier.matchParentSize(),
                        cornerRadiusDp = 28f,
                        interactive = false,
                        followMaterial = true,
                        selectedMaterial = false,
                        fallbackColor = 0x40FFFFFF,
                        onNativeViewReady = { nativeFollowView = it },
                    )
                }
            } else {
                Box(
                    Modifier
                        .zIndex(0f)
                        .offset(x = tokens.barPadding, y = tokens.barPadding * 2)
                        .graphicsLayer {
                            translationY = dampedDragAnimation.value * tabHeightPx
                        }
                        .clip(pillShape)
                        .background(accentColor.copy(alpha = 0.15f), pillShape)
                        .width(tokens.sideIndicatorWidth)
                        .height(tokens.sideIndicatorHeight),
                )
            }
        }

        Column(
            Modifier
                .onGloballyPositioned { coords ->
                    totalHeightPx = coords.size.height.toFloat()
                    val paddingPx = with(density) { (tokens.barPadding * 2).toPx() }
                    tabHeightPx = ((totalHeightPx - paddingPx) / tabsCount).coerceAtLeast(0f)
                }
                .selectableGroup()
                .graphicsLayer {
                    translationX = glassTx
                    translationY = glassTy
                    scaleX = glassScaleX
                    scaleY = glassScaleY
                }
                .then(
                    if (glassActive) Modifier.background(Color.Transparent, pillShape)
                    else Modifier.background(surfaceContainer, pillShape)
                )
                .width(tokens.sideBarWidth)
                .padding(tokens.barPadding),
        ) {
            CompositionLocalProvider(
                LocalHonorGlassTabScale provides tabScaleProvider,
                LocalContentColor provides tabContentColor,
            ) {
                content(::activateTab)
            }
        }
    }
}