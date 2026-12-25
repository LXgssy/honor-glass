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
 * Honor Contacts phone tab top-right three-dot one-shot menu, reverse-engineered from
 * `DialpadFragment.hookOverflowMenuButton`: `HnNormalPopupWindow` +
 * `HnPopOneShotAnimUtils.setReserveType(view, DEFAULT)` +
 * `setViewStyleWithScenes(FROSTED_GLASS_TRANSPARENCY, General | Immersive)` + `show(true)`,
 * animated by the framework `HnPopupWindowOneShotAnimHelper` /
 * `HnMenuOneshotTransMaterialUtil`.
 *
 * - Trigger button and menu panel both use Honor's native frosted glass material, so the
 *   one-shot morph has no material seam.
 * - The panel starts as the exact trigger rect + circular corner radius and springs to the final
 *   panel bounds: WINDOW_X/Y move its center, BG_HEIGHT grows immediately, BG_WIDTH is delayed by
 *   50ms like the framework, and corner radius springs from button radius to 30dp.
 * - The panel content is inside the scaling surface (PopupBackgroundView wraps contentView in
 *   framework), fading in with CONTENT spring after 50ms.
 * - The captured trigger glyph stays unscaled at the anchor and fades out with the fast
 *   ANCHOR_ALPHA spring on show; on dismiss content fades out, the panel springs back to the
 *   trigger rect, and the glyph fades back in after 50ms.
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
            .graphicsLayer { alpha = if (active) 0f else 1f }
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
                    buttonSize = buttonSize,
                    menuWidth = menuWidth,
                    menuCornerRadius = menuCornerRadius,
                    accentColor = accentColor,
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
    buttonSize: Dp,
    menuWidth: Dp?,
    menuCornerRadius: Dp,
    accentColor: Color,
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

    val marginHPx = with(density) { HonorMenuMarginH.roundToPx() }
    val marginTopPx = with(density) { HonorMenuMarginTop.roundToPx() }
    val marginBottomPx = with(density) { HonorMenuMarginBottom.roundToPx() }
    val panelWidthPx = rememberHonorMenuWidthPx(items, menuWidth, density)
    val panelHeightPx = honorMenuPanelHeightPx(items.size, density)
    val startCornerDp = buttonSize / 2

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

    val centerXProgress = remember { Animatable(0f) }
    val centerYProgress = remember { Animatable(0f) }
    val bgWidthProgress = remember { Animatable(0f) }
    val bgHeightProgress = remember { Animatable(0f) }
    val cornerProgress = remember { Animatable(0f) }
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
                launch { bgHeightProgress.animateTo(1f, HonorBgHeightSpring) }
                launch { cornerProgress.animateTo(1f, HonorBgCornerSpring) }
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
                launch { contentAlphaProgress.animateTo(0f, HonorContentExitSpring) }
                launch {
                    delay(HONOR_MENU_ENTER_DELAY_MS)
                    anchorAlphaProgress.animateTo(1f, HonorAnchorExitSpring)
                }
            }
            onExitFinished()
        }
    }

    val startRect = anchorLocal ?: Rect.Zero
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
    val animatedCornerPx = with(density) {
        (startCornerDp.value + (menuCornerRadius.value - startCornerDp.value) * cornerProgress.value)
            .coerceAtLeast(0f)
            .dp.toPx()
    }
    val contentAlpha = contentAlphaProgress.value.coerceIn(0f, 1f)
    val anchorFade = anchorAlphaProgress.value.coerceIn(0f, 1f)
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
            // 1) Official translucent panel surface, laid out at the animated trigger -> panel
            // bounds and real corner radius; content scales with it and is clipped to the radius.
            HonorMenuSurface(
                leftPx = currentLeft,
                topPx = currentTop,
                widthPx = currentBgWidth,
                heightPx = currentBgHeight,
                cornerRadiusPx = animatedCornerPx,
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

            // 2) Captured trigger glyph: stays at the original trigger rect (unscaled), fading out
            // while the panel opens and fading back in after 50ms while it lands back on the
            // trigger on dismiss.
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