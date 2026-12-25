package com.themekit.honorglass

import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.themekit.honorglass.animation.DampedDragAnimation
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.roundToInt

@Immutable
data class HonorGlassTab(
    val label: String,
    val icon: ImageVector? = null,
)

/**
 * Honor Wallet-style segmented glass top tab bar (卡包页“卡 / 码”分段切换条).
 *
 * Structure mirrors the native `HnTransparencyRadioGroup` used by Honor Wallet:
 * - the full-width capsule is the native Honor liquid-glass surface (BaseBarGlassRepo);
 * - the resting selection is an inset translucent capsule (light #0F000000 / dark #1FFFFFFF);
 * - pressing / dragging pops up a native follow glass capsule (FollowGlassRepo, the exact
 *   Wallet `ws7` material) which expands 8dp on each side, follows the finger with Honor's
 *   spring-drag deformation, and contracts back into the resting capsule on release;
 * - labels are 14sp, medium when selected, and scale up to 1.1x near the follow capsule.
 */
@Composable
fun HonorGlassTabBar(
    tabs: List<HonorGlassTab>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    glassMode: Int = HonorGlassEngine.MODE_LIQUID,
    height: Dp = 36.dp,
    tabContentColor: Color = MiuixTheme.colorScheme.onSurface,
    surfaceContainer: Color = MiuixTheme.colorScheme.surfaceContainer,
    /** Indices that render as action slots and can never own the selection capsule (e.g. "More"). */
    nonSelectableIndices: Set<Int> = emptySet(),
    /** Override the material brightness (e.g. injected dark video chrome over a light system theme). */
    useDarkMaterial: Boolean = isSystemInDarkTheme(),
) {
    if (tabs.isEmpty()) return
    val tabsCount = tabs.size
    val isInDark = useDarkMaterial
    val nonSelectable = remember(nonSelectableIndices) { nonSelectableIndices.toSet() }
    fun isSelectable(index: Int) = index !in nonSelectable
    fun nearestSelectable(raw: Int): Int {
        val clamped = raw.coerceIn(0, tabsCount - 1)
        if (isSelectable(clamped)) return clamped
        for (distance in 1..tabsCount) {
            val left = clamped - distance
            if (left >= 0 && isSelectable(left)) return left
            val right = clamped + distance
            if (right < tabsCount && isSelectable(right)) return right
        }
        return clamped
    }
    val tokens = LocalHonorGlassTokens.current
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val view = LocalView.current
    val animationScope = rememberCoroutineScope()

    val glassActive = glassMode == HonorGlassEngine.MODE_LIQUID ||
        glassMode == HonorGlassEngine.MODE_FROSTED
    val containerShape = remember(height) { CircleShape }
    val inset = tokens.barPadding
    val gap = tokens.barPadding * 2
    val pillHeight = (height - inset * 2).coerceAtLeast(0.dp)
    val insetPx = with(density) { inset.toPx() }
    val gapPx = with(density) { gap.toPx() }
    val pillHeightPx = with(density) { pillHeight.toPx() }
    val indicatorRadiusPx = with(density) { (pillHeight / 2).toPx() }
    val selectedTintArgb = if (isInDark) 0x1FFFFFFF else 0x0F000000

    var totalWidthPx by remember { mutableFloatStateOf(0f) }
    var slotWidthPx by remember { mutableFloatStateOf(0f) }
    val stepPx = slotWidthPx + gapPx
    val slotWidthDp = with(density) { slotWidthPx.toDp() }

    // Native glass press feedback (scale / micro-movement / glow) is driven by the native
    // HnVisualEffectLayout when the forwarded MotionEvents reach it.
    var nativeGlassView by remember { mutableStateOf<View?>(null) }
    var glassScaleX by remember { mutableFloatStateOf(1f) }
    var glassScaleY by remember { mutableFloatStateOf(1f) }
    var glassTx by remember { mutableFloatStateOf(0f) }
    var glassTy by remember { mutableFloatStateOf(0f) }

    // Native follow capsule + Honor's spring drag helper (same one used by the bottom bar).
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

    var currentIndex by remember { mutableIntStateOf(selectedIndex.coerceIn(0, tabsCount - 1)) }
    val onSelectedUpdated by rememberUpdatedState(onSelected)

    fun indexAt(positionX: Float): Int {
        if (slotWidthPx <= 0f) return currentIndex
        val logicalX = if (isLtr) positionX else totalWidthPx - positionX
        val relative = logicalX - insetPx
        if (relative <= 0f) return 0
        // Read slotWidthPx state here: gesture callbacks are remembered once and would
        // otherwise keep the initial 0-width step (gap only).
        val step = slotWidthPx + gapPx
        return (relative / step).toInt().coerceIn(0, tabsCount - 1)
    }

    var lastHapticIndex by remember { mutableIntStateOf(-1) }
    var pressedNonSelectable by remember { mutableIntStateOf(-1) }
    val dampedDragAnimation = remember(animationScope, tabsCount, density, isLtr, glassActive, nonSelectable) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedIndex.coerceIn(0, tabsCount - 1).toFloat(),
            valueRange = 0f..(tabsCount - 1).toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1f,
            liquidFollow = glassActive,
            canDrag = { offset -> offset.x in 0f..totalWidthPx },
            onDragStarted = { position ->
                val touchedIndex = indexAt(position.x)
                if (isSelectable(touchedIndex)) {
                    pressedNonSelectable = -1
                    lastHapticIndex = touchedIndex
                    if (glassActive) {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    }
                    updateValue(touchedIndex.toFloat())
                } else {
                    // Action slot (e.g. "More"): do not move the selection capsule onto it.
                    pressedNonSelectable = touchedIndex
                    lastHapticIndex = -1
                    updateValue(currentIndex.toFloat())
                }
            },
            onDragStopped = {
                val actionSlot = pressedNonSelectable
                pressedNonSelectable = -1
                if (actionSlot >= 0) {
                    onSelectedUpdated(actionSlot)
                    lastHapticIndex = -1
                    updateValue(currentIndex.toFloat())
                } else {
                    val targetIndex = nearestSelectable(targetValue.roundToInt())
                    if (currentIndex != targetIndex) {
                        currentIndex = targetIndex
                        onSelectedUpdated(targetIndex)
                    }
                    lastHapticIndex = -1
                    updateValue(targetIndex.toFloat())
                }
            },
            onDragCancelled = {
                pressedNonSelectable = -1
                lastHapticIndex = -1
                updateValue(currentIndex.toFloat())
            },
            onDrag = { _, dragAmount ->
                if (slotWidthPx > 0f && dragAmount.x != 0f) {
                    if (pressedNonSelectable >= 0) {
                        pressedNonSelectable = -1
                        updateValue(currentIndex.toFloat())
                    }
                    val dragStep = slotWidthPx + gapPx
                    val newTarget = (
                        targetValue + dragAmount.x / dragStep * if (isLtr) 1f else -1f
                        ).coerceIn(0f, (tabsCount - 1).toFloat())
                    updateValue(newTarget, dragging = true)
                    if (glassActive) {
                        springDragHelper?.setMoveVelocityFactor(HonorGlassMotion.FOLLOW_DRAG_VELOCITY_FACTOR)
                        val hoveredIndex = newTarget.roundToInt().coerceIn(0, tabsCount - 1)
                        if (hoveredIndex != lastHapticIndex && isSelectable(hoveredIndex)) {
                            lastHapticIndex = hoveredIndex
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        }
                    }
                }
            }
        )
    }

    // Press / drag follow capsule: Wallet pops the capsule out by 8dp on each side (16dp total),
    // crossfading from the resting capsule with critically damped alpha/scale springs, and shrinks
    // it back into the selected slot on release.
    val followAlpha = remember { Animatable(0f) }
    val followScaleX = remember { Animatable(1f) }
    val followScaleY = remember { Animatable(1f) }
    var pressStartTime by remember { mutableLongStateOf(0L) }
    val followGrowPx = with(density) { HonorGlassMotion.TAB_FOLLOW_GROW_DP.dp.toPx() }
    val followTargetScaleX = if (slotWidthPx > 0f) 1f + followGrowPx / slotWidthPx else 1f
    val followTargetScaleY = if (pillHeightPx > 0f) 1f + followGrowPx / pillHeightPx else 1f

    LaunchedEffect(dampedDragAnimation.isPressed, glassActive) {
        if (!glassActive) {
            followAlpha.snapTo(0f)
            followScaleX.snapTo(1f)
            followScaleY.snapTo(1f)
            return@LaunchedEffect
        }
        if (dampedDragAnimation.isPressed) {
            pressStartTime = SystemClock.uptimeMillis()
            springDragScaleX = 1f
            springDragScaleY = 1f
            launch {
                followAlpha.animateTo(
                    1f,
                    spring(
                        dampingRatio = HonorGlassMotion.TAB_FOLLOW_ALPHA_DAMPING,
                        stiffness = HonorGlassMotion.TAB_FOLLOW_ALPHA_STIFFNESS,
                        visibilityThreshold = 0.001f,
                    ),
                )
            }
            launch {
                followScaleX.animateTo(
                    followTargetScaleX,
                    spring(
                        dampingRatio = HonorGlassMotion.TAB_FOLLOW_SCALE_DAMPING,
                        stiffness = HonorGlassMotion.TAB_FOLLOW_SCALE_STIFFNESS,
                        visibilityThreshold = 0.001f,
                    ),
                )
            }
            launch {
                followScaleY.animateTo(
                    followTargetScaleY,
                    spring(
                        dampingRatio = HonorGlassMotion.TAB_FOLLOW_SCALE_DAMPING,
                        stiffness = HonorGlassMotion.TAB_FOLLOW_SCALE_STIFFNESS,
                        visibilityThreshold = 0.001f,
                    ),
                )
            }
        } else {
            val elapsed = SystemClock.uptimeMillis() - pressStartTime
            if (pressStartTime != 0L && elapsed < HonorGlassMotion.TAB_FOLLOW_GATE_MS) {
                delay(HonorGlassMotion.TAB_FOLLOW_GATE_MS - elapsed)
            }
            launch {
                followAlpha.animateTo(
                    0f,
                    spring(
                        dampingRatio = HonorGlassMotion.TAB_FOLLOW_ALPHA_DAMPING,
                        stiffness = HonorGlassMotion.TAB_FOLLOW_ALPHA_STIFFNESS,
                        visibilityThreshold = 0.001f,
                    ),
                )
            }
            launch {
                followScaleX.animateTo(
                    1f,
                    spring(
                        dampingRatio = HonorGlassMotion.TAB_FOLLOW_SCALE_DAMPING,
                        stiffness = HonorGlassMotion.TAB_FOLLOW_SCALE_STIFFNESS,
                        visibilityThreshold = 0.001f,
                    ),
                )
            }
            launch {
                followScaleY.animateTo(
                    1f,
                    spring(
                        dampingRatio = HonorGlassMotion.TAB_FOLLOW_SCALE_DAMPING,
                        stiffness = HonorGlassMotion.TAB_FOLLOW_SCALE_STIFFNESS,
                        visibilityThreshold = 0.001f,
                    ),
                )
            }
        }
    }

    LaunchedEffect(selectedIndex) {
        val target = nearestSelectable(selectedIndex)
        if (currentIndex != target) {
            currentIndex = target
            dampedDragAnimation.animateToValue(target.toFloat())
        }
    }

    fun tabScale(index: Int): Float {
        if (!glassActive || slotWidthPx <= 0f) return 1f
        if (!isSelectable(index)) return 1f
        val alpha = followAlpha.value.coerceIn(0f, 1f)
        if (alpha <= 0f) return 1f
        val followCenter = insetPx + (dampedDragAnimation.value + 0.5f) * stepPx
        val tabCenter = insetPx + (index + 0.5f) * stepPx
        val overlapWidth = (slotWidthPx + slotWidthPx * followScaleX.value) / 2f
        if (overlapWidth <= 0f) return 1f
        val proximity = (1f - abs(followCenter - tabCenter) / overlapWidth).coerceIn(0f, 1f)
        return 1f + proximity * proximity * HonorGlassMotion.SEGMENT_TAB_PROXIMITY_SCALE * alpha
    }

    Box(
        modifier = modifier
            .height(height)
            .onGloballyPositioned { coordinates ->
                val width = coordinates.size.width.toFloat()
                totalWidthPx = width
                val available = width - insetPx * 2f - gapPx * (tabsCount - 1).coerceAtLeast(0)
                slotWidthPx = (available / tabsCount).coerceAtLeast(0f)
            }
            .then(
                if (glassActive) {
                    Modifier.forwardTouchToNativeGlass(
                        viewProvider = { nativeGlassView },
                        onTouch = { event -> springDragHelper?.onTouch(event) },
                    )
                } else Modifier
            )
            // Drag / tap detection lives on the outer container so the glass overlays above the
            // tab Row never steal the gesture (same structure as the bottom bar).
            .then(dampedDragAnimation.modifier),
        contentAlignment = Alignment.CenterStart,
    ) {
        // Same Honor shadow token set as the bottom bar / standalone controls. It mirrors the
        // native glass view's scale / translation so the shadow follows press deformation.
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    scaleX = glassScaleX
                    scaleY = glassScaleY
                    translationX = glassTx
                    translationY = glassTy
                }
                .dropShadow(
                    shape = containerShape,
                    shadow = Shadow(
                        radius = tokens.shadowRadius,
                        color = Color.Black,
                        alpha = if (isInDark) tokens.shadowAlphaDark else tokens.shadowAlphaLight,
                    ),
                )
        )
        if (glassActive) {
            HonorGlassBackdrop(
                mode = glassMode,
                modifier = Modifier.matchParentSize(),
                cornerRadiusDp = (height / 2).value,
                interactive = true,
                onNativeViewReady = { nativeGlassView = it },
            )
        } else {
            Box(
                Modifier
                    .matchParentSize()
                    .background(surfaceContainer, containerShape),
            )
        }

        if (slotWidthPx > 0f) {
            // Resting selected indicator: inset translucent capsule with no blur layer, drawn
            // below the labels (matches Wallet's HnTransparencyRadioGroup rest indicator tint).
            Box(
                Modifier
                    .zIndex(0f)
                    .graphicsLayer {
                        translationX = insetPx + dampedDragAnimation.value * stepPx + glassTx
                        translationY = glassTy
                        val deformX = if (springDragReady) springDragScaleX else 1f
                        val deformY = if (springDragReady) springDragScaleY else 1f
                        scaleX = followScaleX.value * deformX * glassScaleX
                        scaleY = followScaleY.value * deformY * glassScaleY
                        alpha = (1f - followAlpha.value).coerceIn(0f, 1f)
                    }
                    .width(slotWidthDp)
                    .height(pillHeight),
            ) {
                AndroidView(
                    factory = { ctx ->
                        View(ctx).apply {
                            isClickable = false
                            isFocusable = false
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.RECTANGLE
                                cornerRadius = indicatorRadiusPx
                                setColor(selectedTintArgb)
                            }
                        }
                    },
                    update = { v ->
                        (v.background as? GradientDrawable)?.apply {
                            cornerRadius = indicatorRadiusPx
                            setColor(selectedTintArgb)
                        }
                    },
                    modifier = Modifier.matchParentSize(),
                )
            }

            if (glassActive) {
                // Follow capsule: native Honor liquid glass (FollowGlassRepo == Wallet ws7),
                // pops out on press, follows the finger and deforms during drag, then contracts.
                Box(
                    Modifier
                        .zIndex(3f)
                        .graphicsLayer {
                            translationX = insetPx + dampedDragAnimation.value * stepPx + glassTx
                            translationY = glassTy
                            val deformX: Float
                            val deformY: Float
                            if (springDragReady) {
                                deformX = springDragScaleX
                                deformY = springDragScaleY
                            } else {
                                val lag = (dampedDragAnimation.targetValue - dampedDragAnimation.value)
                                    .coerceIn(
                                        -HonorGlassMotion.FOLLOW_DEFORM_LAG_LIMIT,
                                        HonorGlassMotion.FOLLOW_DEFORM_LAG_LIMIT,
                                    )
                                deformX = 1f + lag * HonorGlassMotion.FOLLOW_DEFORM_X
                                deformY = 1f - lag * HonorGlassMotion.FOLLOW_DEFORM_Y
                            }
                            scaleX = followScaleX.value * deformX * glassScaleX
                            scaleY = followScaleY.value * deformY * glassScaleY
                            alpha = followAlpha.value.coerceIn(0f, 1f)
                        }
                        .width(slotWidthDp)
                        .height(pillHeight),
                ) {
                    HonorGlassBackdrop(
                        mode = glassMode,
                        modifier = Modifier.matchParentSize(),
                        cornerRadiusDp = (pillHeight / 2).value,
                        interactive = false,
                        followMaterial = true,
                        fallbackColor = 0x40FFFFFF,
                        onNativeViewReady = { nativeFollowView = it },
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .graphicsLayer {
                    translationX = glassTx
                    translationY = glassTy
                    scaleX = glassScaleX
                    scaleY = glassScaleY
                }
                .selectableGroup()
                .padding(horizontal = inset, vertical = inset),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == currentIndex && isSelectable(index)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val scale = tabScale(index)
                            scaleX = scale
                            scaleY = scale
                        }
                        .semantics(mergeDescendants = true) {
                            this.selected = selected
                            role = Role.Tab
                            onClick {
                                onSelectedUpdated(index)
                                true
                            }
                        }
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (tab.icon != null) {
                        Image(
                            painter = rememberVectorPainter(tab.icon),
                            contentDescription = tab.label,
                            modifier = Modifier.size(16.dp),
                            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tabContentColor),
                        )
                        Spacer(Modifier.width(2.dp))
                    }
                    Text(
                        text = tab.label,
                        color = tabContentColor,
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
