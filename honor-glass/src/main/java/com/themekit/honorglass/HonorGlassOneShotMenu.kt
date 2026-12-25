package com.themekit.honorglass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.max
import kotlin.math.roundToInt

private val HonorAnchorAlphaSpring = honorPopupSpring(1754.6f, 83.78f) // Android.widget.HnPopupWindowOneShotAnimHelper.ANCHOR_ALPHA_INTERPOLATOR

/**
 * Honor MagicOS one-shot overflow menu, matching Calendar main page's top-right three-dot menu.
 *
 * The circular glass trigger and the menu panel are one continuous surface (一镜到底):
 * - the panel starts as the exact trigger rect (same size, same circular corner radius),
 * - its bounds spring from the trigger rect to the final panel rect (top-right aligned to the
 *   trigger, expanding left/down) using the framework's WINDOW_X/Y, BG_WIDTH/HEIGHT and
 *   ANCHOR/CONTENT spring constants from `HnPopupWindowOneShotAnimHelper`,
 * - corner radius springs from half the button size to [menuCornerRadius] (30dp default),
 * - the button glyph cross-fades out while the menu content fades in (50ms delayed, like the
 *   framework), and the whole glass surface is laid out per frame so the native refraction
 *   stretches with the spring.
 * Dismiss reverses the springs and lands back exactly on the trigger before it is shown again.
 *
 * The trigger is rendered by this component; [buttonContent] is drawn both in the resting
 * circular glass button and inside the initial/final morph state so there is no visual seam.
 */
@Composable
fun HonorGlassOneShotMenu(
    items: List<HonorGlassMenuItem>,
    modifier: Modifier = Modifier,
    glassMode: Int = HonorGlassEngine.MODE_LIQUID,
    buttonSize: Dp = 48.dp,
    menuWidth: Dp = 200.dp,
    menuCornerRadius: Dp = 30.dp,
    buttonContent: @Composable BoxScope.() -> Unit,
) {
    val host = LocalHonorGlassOverlayHost.current
    var expanded by remember { mutableStateOf(false) }
    var active by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) { if (expanded) active = true }
    val anchorState = rememberHonorGlassMenuAnchorState()
    val id = remember { Any() }
    val triggerInteraction = remember { MutableInteractionSource() }
    val triggerContentColor = MiuixTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .size(buttonSize)
            .honorGlassMenuAnchor(anchorState)
            .graphicsLayer { alpha = if (active) 0f else 1f }
            .clickable(
                interactionSource = triggerInteraction,
                indication = null,
                enabled = !active && host != null,
                onClick = { expanded = true },
            ),
        contentAlignment = Alignment.Center,
    ) {
        HonorGlassContainer(
            modifier = Modifier.matchParentSize(),
            glassMode = glassMode,
            cornerRadius = buttonSize / 2,
            contentPadding = PaddingValues(0.dp),
            contentColor = triggerContentColor,
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
                content = buttonContent,
            )
        }
    }

    if ((expanded || active) && host != null) {
        SideEffect {
            host.put(id) {
                HonorGlassOneShotMenuOverlay(
                    items = items,
                    expanded = expanded,
                    anchorState = anchorState,
                    onDismissRequest = { expanded = false },
                    onExitFinished = { active = false },
                    modifier = Modifier,
                    glassMode = glassMode,
                    buttonSize = buttonSize,
                    menuWidth = menuWidth,
                    menuCornerRadius = menuCornerRadius,
                    anchorContent = buttonContent,
                )
            }
        }
        DisposableEffect(id) {
            onDispose { host.remove(id) }
        }
    }
}

@Composable
private fun HonorGlassOneShotMenuOverlay(
    items: List<HonorGlassMenuItem>,
    expanded: Boolean,
    anchorState: HonorGlassMenuAnchorState,
    onDismissRequest: () -> Unit,
    onExitFinished: () -> Unit,
    modifier: Modifier,
    glassMode: Int,
    buttonSize: Dp,
    menuWidth: Dp,
    menuCornerRadius: Dp,
    anchorContent: @Composable BoxScope.() -> Unit,
) {
    BackHandler(onBack = onDismissRequest)
    val density = LocalDensity.current
    val contentColor = MiuixTheme.colorScheme.onSurface
    val destructiveColor = Color(0xFFE5484D)
    var rootPosition by remember { mutableStateOf(Offset.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    val scrimInteraction = remember { MutableInteractionSource() }
    val panelInteraction = remember { MutableInteractionSource() }

    val marginPx = with(density) { 8.dp.roundToPx() }
    val panelWidthPx = with(density) { menuWidth.roundToPx() }
    val panelHeightPx = with(density) { (items.size * 44 + 20).dp.roundToPx() }
    val buttonCornerDp = buttonSize / 2

    val anchorBounds = anchorState.boundsInWindow
    val anchorLocal = remember(anchorBounds, rootPosition) {
        anchorBounds?.let {
            Rect(
                left = it.left - rootPosition.x,
                top = it.top - rootPosition.y,
                right = it.right - rootPosition.x,
                bottom = it.bottom - rootPosition.y,
            )
        }
    }
    val ready = rootSize.width > 0 && rootSize.height > 0 && anchorLocal != null
    val finalRect = remember(anchorLocal, ready, rootSize, panelWidthPx, panelHeightPx, marginPx) {
        if (!ready || anchorLocal == null) {
            Rect.Zero
        } else {
            val x = (anchorLocal.right - panelWidthPx)
                .coerceIn(marginPx.toFloat(), (rootSize.width - panelWidthPx - marginPx).coerceAtLeast(marginPx).toFloat())
                .roundToInt()
            val maxTop = (rootSize.height - panelHeightPx - marginPx).coerceAtLeast(marginPx)
            val preferTop = anchorLocal.top.roundToInt()
            val aboveTop = anchorLocal.bottom.roundToInt() - panelHeightPx
            // Calendar-style: align panel top with the trigger top and grow down. If there is
            // not enough room below, align bottoms and grow upward instead.
            val y = when {
                preferTop + panelHeightPx <= rootSize.height - marginPx -> preferTop.coerceAtLeast(marginPx)
                aboveTop >= marginPx -> aboveTop
                else -> maxTop
            }
            Rect(x.toFloat(), y.toFloat(), (x + panelWidthPx).toFloat(), (y + panelHeightPx).toFloat())
        }
    }
    val startRect = anchorLocal ?: Rect.Zero

    val centerXProgress = remember { Animatable(0f) }
    val centerYProgress = remember { Animatable(0f) }
    val bgWidthProgress = remember { Animatable(0f) }
    val bgHeightProgress = remember { Animatable(0f) }
    val cornerProgress = remember { Animatable(0f) }
    val bgAlphaProgress = remember { Animatable(0f) }
    val contentAlphaProgress = remember { Animatable(0f) }
    val anchorAlphaProgress = remember { Animatable(1f) }

    LaunchedEffect(expanded, ready) {
        if (!ready) return@LaunchedEffect
        if (expanded) {
            coroutineScope {
                launch { centerXProgress.animateTo(1f, HonorWindowXSpring) }
                launch { centerYProgress.animateTo(1f, HonorWindowYSpring) }
                launch {
                    delay(HONOR_MENU_ENTER_DELAY_MS)
                    bgWidthProgress.animateTo(1f, HonorBgWidthSpring)
                }
                launch {
                    delay(HONOR_MENU_ENTER_DELAY_MS)
                    bgHeightProgress.animateTo(1f, HonorBgHeightSpring)
                }
                launch { cornerProgress.animateTo(1f, HonorBgCornerSpring) }
                launch { bgAlphaProgress.animateTo(1f, HonorAnchorSpring) }
                launch {
                    delay(HONOR_MENU_ENTER_DELAY_MS)
                    contentAlphaProgress.animateTo(1f, HonorContentSpring)
                }
                launch { anchorAlphaProgress.animateTo(0f, HonorAnchorAlphaSpring) }
            }
        } else {
            coroutineScope {
                launch { centerXProgress.animateTo(0f, HonorWindowXExitSpring) }
                launch { centerYProgress.animateTo(0f, HonorWindowYExitSpring) }
                launch { bgWidthProgress.animateTo(0f, HonorBgExitSpring) }
                launch { bgHeightProgress.animateTo(0f, HonorBgExitSpring) }
                launch { cornerProgress.animateTo(0f, HonorBgCornerExitSpring) }
                launch { bgAlphaProgress.animateTo(0f, HonorAnchorExitSpring) }
                launch { contentAlphaProgress.animateTo(0f, HonorContentExitSpring) }
                launch {
                    delay(HONOR_MENU_ENTER_DELAY_MS)
                    anchorAlphaProgress.animateTo(1f, HonorAnchorExitSpring)
                }
            }
            onExitFinished()
        }
    }

    val startCenter = startRect.center
    val endCenter = finalRect.center
    val currentCenterX = startCenter.x + (endCenter.x - startCenter.x) * centerXProgress.value
    val currentCenterY = startCenter.y + (endCenter.y - startCenter.y) * centerYProgress.value
    val currentBgWidth = (startRect.width + (finalRect.width - startRect.width) * bgWidthProgress.value).coerceAtLeast(1f)
    val currentBgHeight = (startRect.height + (finalRect.height - startRect.height) * bgHeightProgress.value).coerceAtLeast(1f)
    val currentLeft = currentCenterX - currentBgWidth / 2f
    val currentTop = currentCenterY - currentBgHeight / 2f
    val scaleX = if (finalRect.width > 0f) currentBgWidth / finalRect.width else 1f
    val scaleY = if (finalRect.height > 0f) currentBgHeight / finalRect.height else 1f
    val animatedCorner = (buttonCornerDp.value + (menuCornerRadius.value - buttonCornerDp.value) * cornerProgress.value).coerceAtLeast(0f)
    val anchorFade = anchorAlphaProgress.value.coerceIn(0f, 1f)
    val bgAlpha = bgAlphaProgress.value.coerceIn(0f, 1f)
    val outerAlpha = max(bgAlpha, anchorFade)
    val contentLayerAlpha = bgAlpha * contentAlphaProgress.value.coerceIn(0f, 1f)
    val animatedWidth = with(density) { currentBgWidth.coerceAtLeast(1f).toDp() }
    val animatedHeight = with(density) { currentBgHeight.coerceAtLeast(1f).toDp() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                rootPosition = coordinates.positionInWindow()
                rootSize = coordinates.size
            }
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                enabled = expanded,
                onClick = onDismissRequest,
            ),
    ) {
        if (ready) {
            // 1) Native Honor glass surface animating real layout bounds + real corner radius,
            // starting exactly as the circular trigger and springing open into the panel shape.
            HonorGlassContainer(
                modifier = modifier
                    .offset { IntOffset(currentLeft.roundToInt(), currentTop.roundToInt()) }
                    .size(animatedWidth, animatedHeight)
                    .graphicsLayer { alpha = outerAlpha }
                    .clickable(
                        interactionSource = panelInteraction,
                        indication = null,
                        enabled = expanded,
                        onClick = {},
                    ),
                glassMode = glassMode,
                cornerRadius = animatedCorner.dp,
                contentPadding = PaddingValues(0.dp),
                contentColor = contentColor,
            ) {}

            // 2) Menu content (framework transform: scaled/translated with the surface, alpha
            // delayed 50ms by CONTENT_INTERPOLATOR).
            Box(
                modifier = modifier
                    .offset { IntOffset(finalRect.left.roundToInt(), finalRect.top.roundToInt()) }
                    .width(menuWidth)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        this.scaleX = scaleX
                        this.scaleY = scaleY
                        translationX = currentLeft - finalRect.left
                        translationY = currentTop - finalRect.top
                        alpha = contentLayerAlpha
                        clip = true
                    }
                    .padding(horizontal = 6.dp, vertical = 10.dp),
            ) {
                HonorGlassMenuRows(
                    items = items,
                    enabled = expanded,
                    contentColor = contentColor,
                    destructiveColor = destructiveColor,
                    onItemClick = { item ->
                        item.onClick()
                        onDismissRequest()
                    },
                )
            }

            // 3) Captured trigger glyph: normal (unscaled) size, centered on the trigger rect,
            // fading out while the panel opens / fading back in while it closes.
            if (anchorLocal != null && anchorFade > 0f) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(anchorLocal.left.roundToInt(), anchorLocal.top.roundToInt()) }
                        .size(
                            with(density) { anchorLocal.width.coerceAtLeast(1f).toDp() },
                            with(density) { anchorLocal.height.coerceAtLeast(1f).toDp() },
                        )
                        .graphicsLayer { alpha = anchorFade },
                    contentAlignment = Alignment.Center,
                ) {
                    CompositionLocalProvider(LocalContentColor provides contentColor) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                            content = anchorContent,
                        )
                    }
                }
            }
        }
    }
}
