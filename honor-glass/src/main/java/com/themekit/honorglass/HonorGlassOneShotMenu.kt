package com.themekit.honorglass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

/**
 * Honor Contacts phone tab top-right three-dot menu, reverse-engineered from
 * `DialpadFragment.hookOverflowMenuButton`: `HnNormalPopupWindow` +
 * `HnPopOneShotAnimUtils.setReserveType(view, DEFAULT)` +
 * `setViewStyleWithScenes(FROSTED_GLASS_TRANSPARENCY, General | Immersive)` + `show(true)`.
 *
 * The reserve tag type 0 makes framework `PopupWindow.showAsDropDown` set
 * `HnPopupWindowOneShotAnimHelper.setIsFollowAnim(true)` (one-shot + follow path):
 * - Trigger button and panel share the native frosted glass material.
 * - Start rect is the framework follow-mode 36dp square at the anchor corner nearest the panel
 *   center, centered on the trigger center; corner radius starts at 18dp -> 30dp.
 * - WINDOW_X/Y springs move the center; BG_HEIGHT springs immediately, BG_WIDTH is delayed 50ms;
 *   background alpha uses the ANCHOR spring, content alpha uses CONTENT spring delayed 50ms;
 *   content scales with the panel surface.
 * - The original trigger stays visible underneath while the panel grows over it (no captured
 *   anchor fade); on dismiss the panel shrinks/fades back to the 36dp square, revealing it again.
 */
@Composable
fun HonorGlassOneShotMenu(
    items: List<HonorGlassMenuItem>,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") glassMode: Int = HonorGlassEngine.MODE_LIQUID,
    buttonSize: Dp = 40.dp,
    menuWidth: Dp? = null,
    menuCornerRadius: Dp = HonorMenuCornerRadius,
    accentColor: Color = MiuixTheme.colorScheme.primary,
    buttonContent: @Composable BoxScope.() -> Unit,
) {
    val host = LocalHonorGlassOverlayHost.current
    var expanded by remember { mutableStateOf(false) }
    var active by remember { mutableStateOf(false) }
    val anchorState = rememberHonorGlassMenuAnchorState()
    val id = remember { Any() }
    val triggerInteraction = remember { MutableInteractionSource() }
    val triggerContentColor = MiuixTheme.colorScheme.onSurface
    val density = LocalDensity.current
    val buttonPx = with(density) { buttonSize.toPx() }

    Box(
        modifier = modifier
            .size(buttonSize)
            .honorGlassMenuAnchor(anchorState)
            .clickable(
                interactionSource = triggerInteraction,
                indication = null,
                enabled = !active && host != null,
                onClick = {
                    expanded = true
                    active = true
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        HonorMenuSurface(
            leftPx = 0f,
            topPx = 0f,
            widthPx = buttonPx,
            heightPx = buttonPx,
            cornerRadiusPx = buttonPx / 2f,
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalContentColor provides triggerContentColor) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                        content = buttonContent,
                    )
                }
            }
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
                    menuWidth = menuWidth,
                    menuCornerRadius = menuCornerRadius,
                    accentColor = accentColor,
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
    menuWidth: Dp?,
    menuCornerRadius: Dp,
    accentColor: Color,
) {
    BackHandler(onBack = onDismissRequest)
    val density = LocalDensity.current
    val contentColor = MiuixTheme.colorScheme.onSurface
    val destructiveColor = Color(0xFFE5484D)
    var rootPosition by remember { mutableStateOf(Offset.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    val scrimInteraction = remember { MutableInteractionSource() }
    val panelInteraction = remember { MutableInteractionSource() }

    val marginHPx = with(density) { HonorMenuMarginH.roundToPx() }
    val marginTopPx = with(density) { HonorMenuMarginTop.roundToPx() }
    val marginBottomPx = with(density) { HonorMenuMarginBottom.roundToPx() }
    val panelWidthPx = rememberHonorMenuWidthPx(items, menuWidth, density)
    val panelHeightPx = honorMenuPanelHeightPx(items.size, density)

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
    val finalRect = remember(anchorLocal, ready, rootSize, panelWidthPx, panelHeightPx, marginHPx, marginTopPx, marginBottomPx) {
        if (!ready || anchorLocal == null) {
            Rect.Zero
        } else {
            val maxLeft = (rootSize.width - panelWidthPx - marginHPx)
                .coerceAtLeast(marginHPx)
                .toFloat()
            val x = (anchorLocal.right - panelWidthPx)
                .coerceIn(marginHPx.toFloat(), maxLeft)
                .roundToInt()
            val maxTop = (rootSize.height - panelHeightPx - marginBottomPx)
                .toFloat()
                .coerceAtLeast(marginTopPx.toFloat())
            val preferTop = anchorLocal.top
            val aboveTop = anchorLocal.bottom - panelHeightPx
            // Calendar-style: panel top aligns with the trigger top and grows down/left. If there
            // is not enough room below, align bottoms and grow upward instead.
            val y = when {
                preferTop + panelHeightPx <= rootSize.height - marginBottomPx -> preferTop.coerceAtLeast(marginTopPx.toFloat())
                aboveTop >= marginTopPx -> aboveTop
                else -> maxTop
            }.roundToInt()
            Rect(x.toFloat(), y.toFloat(), (x + panelWidthPx).toFloat(), (y + panelHeightPx).toFloat())
        }
    }

    val cornerSquarePx = with(density) { 36.dp.toPx() }
    // Exact framework follow-mode anchor rect: a 36dp square at the anchor corner nearest the
    // decor center (or the anchor itself when <= 36dp in either axis).
    val startRect = remember(anchorLocal, finalRect, cornerSquarePx) {
        anchorLocal?.let { anchor ->
            if (anchor.width <= cornerSquarePx || anchor.height <= cornerSquarePx) {
                anchor
            } else {
                val anchorCenter = anchor.center
                val left = finalRect.center.x < anchorCenter.x
                val above = finalRect.center.y < anchorCenter.y
                when {
                    left && above -> Rect(anchor.right - cornerSquarePx, anchor.top, anchor.right, anchor.top + cornerSquarePx)
                    left && !above -> Rect(anchor.right - cornerSquarePx, anchor.bottom - cornerSquarePx, anchor.right, anchor.bottom)
                    !left && above -> Rect(anchor.left, anchor.top, anchor.left + cornerSquarePx, anchor.top + cornerSquarePx)
                    else -> Rect(anchor.left, anchor.bottom - cornerSquarePx, anchor.left + cornerSquarePx, anchor.bottom)
                }
            }
        } ?: Rect.Zero
    }

    val centerXProgress = remember { Animatable(0f) }
    val centerYProgress = remember { Animatable(0f) }
    val bgWidthProgress = remember { Animatable(0f) }
    val bgHeightProgress = remember { Animatable(0f) }
    val cornerProgress = remember { Animatable(0f) }
    val bgAlphaProgress = remember { Animatable(0f) }
    val contentAlphaProgress = remember { Animatable(0f) }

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
                launch { bgHeightProgress.animateTo(1f, HonorBgHeightSpring) }
                launch { cornerProgress.animateTo(1f, HonorBgCornerSpring) }
                launch { bgAlphaProgress.animateTo(1f, HonorAnchorSpring) }
                launch {
                    delay(HONOR_MENU_ENTER_DELAY_MS)
                    contentAlphaProgress.animateTo(1f, HonorContentSpring)
                }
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
            }
            onExitFinished()
        }
    }

    val anchorLocalValue = anchorLocal ?: Rect.Zero
    // Framework follow mode starts the square centered on the full anchor center, then moves the
    // center to the final panel center while width/height spring to the final bounds.
    val startCenter = anchorLocalValue.center
    val endCenter = finalRect.center
    val currentCenterX = startCenter.x + (endCenter.x - startCenter.x) * centerXProgress.value
    val currentCenterY = startCenter.y + (endCenter.y - startCenter.y) * centerYProgress.value
    val startWidth = startRect.width.coerceAtLeast(1f)
    val startHeight = startRect.height.coerceAtLeast(1f)
    val currentBgWidth = (startWidth + (finalRect.width - startWidth) * bgWidthProgress.value).coerceAtLeast(1f)
    val currentBgHeight = (startHeight + (finalRect.height - startHeight) * bgHeightProgress.value).coerceAtLeast(1f)
    val currentLeft = currentCenterX - currentBgWidth / 2f
    val currentTop = currentCenterY - currentBgHeight / 2f
    val scaleX = if (finalRect.width > 0f) currentBgWidth / finalRect.width else 1f
    val scaleY = if (finalRect.height > 0f) currentBgHeight / finalRect.height else 1f
    val startCornerPx = with(density) { 18.dp.toPx() }
    val endCornerPx = with(density) { menuCornerRadius.toPx() }
    val animatedCornerPx = startCornerPx + (endCornerPx - startCornerPx) * cornerProgress.value.coerceIn(0f, 1f)
    val surfaceAlpha = bgAlphaProgress.value.coerceIn(0f, 1f)
    val contentAlpha = contentAlphaProgress.value.coerceIn(0f, 1f)
    val finalWidthDp = with(density) { finalRect.width.coerceAtLeast(1f).toDp() }
    val finalHeightDp = with(density) { finalRect.height.coerceAtLeast(1f).toDp() }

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
        if (ready && finalRect.width > 0f && finalRect.height > 0f) {
            // Native frosted glass panel at the spring-animated bounds/radius; content scales
            // with the panel and fades in after the framework's 50ms delay. The trigger stays
            // visible underneath and is revealed as the panel shrinks back.
            HonorMenuSurface(
                leftPx = currentLeft,
                topPx = currentTop,
                widthPx = currentBgWidth,
                heightPx = currentBgHeight,
                cornerRadiusPx = animatedCornerPx,
                alpha = surfaceAlpha,
                modifier = modifier.clickable(
                    interactionSource = panelInteraction,
                    indication = null,
                    enabled = expanded,
                    onClick = {},
                ),
            ) {
                HonorMenuContentLayer(
                    finalWidthDp = finalWidthDp,
                    finalHeightDp = finalHeightDp,
                    scaleX = scaleX,
                    scaleY = scaleY,
                    alpha = contentAlpha,
                ) {
                    HonorGlassMenuRows(
                        items = items,
                        enabled = expanded,
                        contentColor = contentColor,
                        accentColor = accentColor,
                        destructiveColor = destructiveColor,
                        onItemClick = { item ->
                            item.onClick()
                            onDismissRequest()
                        },
                    )
                }
            }
        }
    }

}