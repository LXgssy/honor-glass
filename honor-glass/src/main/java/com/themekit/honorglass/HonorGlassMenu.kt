package com.themekit.honorglass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

data class HonorGlassMenuItem(
    val text: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
    val leadingIcon: (@Composable () -> Unit)? = null,
    /** Calendar CHECKMARK single-choice style: a 20dp check appears at the row end. */
    val checked: Boolean = false,
    /** Calendar ARROW style: a 20dp right chevron appears at the row end. */
    val trailingArrow: Boolean = false,
)

/** Anchor bounds state for [HonorGlassMenu] / [HonorGlassOneShotMenu]. */
@Stable
class HonorGlassMenuAnchorState {
    internal var boundsInWindow by mutableStateOf<Rect?>(null)
    internal var cornerRadius by mutableStateOf<Dp?>(null)
}

@Composable
fun rememberHonorGlassMenuAnchorState(): HonorGlassMenuAnchorState = remember { HonorGlassMenuAnchorState() }

/** Records this composable's window bounds as the anchor for the nearest glass menu. */
fun Modifier.honorGlassMenuAnchor(state: HonorGlassMenuAnchorState): Modifier =
    onGloballyPositioned { coordinates: LayoutCoordinates ->
        state.boundsInWindow = Rect(
            offset = coordinates.positionInWindow(),
            size = Size(coordinates.size.width.toFloat(), coordinates.size.height.toFloat()),
        )
    }

/**
 * Honor Contacts "通话记录合并" popup follow menu, reverse-engineered from
 * `DisplayModeActivity.showMergeModeMenu` -> `com.android.contacts.widget.PopupWindow`
 * (`showNormalPopup`) -> `HnNormalPopupWindow.showAsDropDown` + `HnPopupWindowOneShotAnimHelper`.
 *
 * - Surface is Contacts' `HnNormalPopupWindow.setViewStyleWithScenes(
 *   StyleType.FROSTED_GLASS_TRANSPARENCY, SceneType.General | SceneType.Immersive)`: the whole
 *   popup background is native frosted glass (real backdrop blur, adaptive frost, 30dp corner,
 *   native outer shadow), not a solid `#E6F7F7F7` panel.
 * - Panel is laid out per frame at the animated bounds and real corner radius; its content is
 *   scaled with the panel (as PopupBackgroundView wraps the content view in framework).
 * - Start rect is the framework's 36dp square at the anchor corner closest to the menu center.
 * - Enter springs: WINDOW_X/Y move the center; BG_HEIGHT grows immediately while BG_WIDTH starts
 *   after the framework's 50ms delay; corner radius 18dp -> 30dp; follow BG alpha uses ANCHOR
 *   spring; content alpha uses CONTENT spring with 50ms delay.
 * - Exit reverses with the framework's *_EXIT springs.
 */
@Composable
fun HonorGlassMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<HonorGlassMenuItem>,
    modifier: Modifier = Modifier,
    anchorState: HonorGlassMenuAnchorState? = null,
    @Suppress("UNUSED_PARAMETER") glassMode: Int = HonorGlassEngine.MODE_LIQUID,
    cornerRadius: Dp = HonorMenuCornerRadius,
    menuWidth: Dp? = null,
    accentColor: Color = MiuixTheme.colorScheme.primary,
) {
    var active by remember { mutableStateOf(expanded) }
    LaunchedEffect(expanded) { if (expanded) active = true }
    if (!expanded && !active) return
    val host = LocalHonorGlassOverlayHost.current
        ?: error("HonorGlassMenu requires HonorGlassOverlayHost at the root of the screen")
    val id = remember { Any() }
    SideEffect {
        host.put(id) {
            HonorGlassMenuOverlay(
                items = items,
                expanded = expanded,
                anchorState = anchorState,
                onDismissRequest = onDismissRequest,
                onExitFinished = { active = false },
                modifier = modifier,
                cornerRadius = cornerRadius,
                menuWidth = menuWidth,
                accentColor = accentColor,
            )
        }
    }
    DisposableEffect(id) {
        onDispose { host.remove(id) }
    }
}

@Composable
private fun HonorGlassMenuOverlay(
    items: List<HonorGlassMenuItem>,
    expanded: Boolean,
    anchorState: HonorGlassMenuAnchorState?,
    onDismissRequest: () -> Unit,
    onExitFinished: () -> Unit,
    modifier: Modifier,
    cornerRadius: Dp,
    menuWidth: Dp?,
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
    val cornerSquarePx = with(density) { 36.dp.roundToPx() }

    val anchorBounds = anchorState?.boundsInWindow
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
    val ready = rootSize.width > 0 && rootSize.height > 0
    val finalRect = remember(anchorLocal, rootSize, panelWidthPx, panelHeightPx, marginHPx, marginTopPx, marginBottomPx) {
        if (!ready) {
            Rect.Zero
        } else {
            val anchor = anchorLocal ?: Rect(
                rootSize.width / 2f,
                rootSize.height / 2f,
                rootSize.width / 2f,
                rootSize.height / 2f,
            )
            // Official showAsDropDown(anchor, 0, 0, Gravity.TOP) + popup_window_margin_*.
            val maxLeft = (rootSize.width - panelWidthPx - marginHPx)
                .coerceAtLeast(marginHPx)
                .toFloat()
            val x = anchor.left.coerceIn(marginHPx.toFloat(), maxLeft).roundToInt()
            val belowTop = anchor.bottom
            val aboveTop = anchor.top - panelHeightPx
            val maxTop = (rootSize.height - panelHeightPx - marginBottomPx)
                .toFloat()
                .coerceAtLeast(marginTopPx.toFloat())
            val y = when {
                belowTop + panelHeightPx <= rootSize.height - marginBottomPx -> belowTop
                aboveTop >= marginTopPx -> aboveTop
                else -> maxTop
            }.roundToInt()
            Rect(x.toFloat(), y.toFloat(), (x + panelWidthPx).toFloat(), (y + panelHeightPx).toFloat())
        }
    }
    val anchorRect = anchorLocal ?: if (ready) {
        Rect(
            finalRect.right - cornerSquarePx,
            finalRect.top,
            finalRect.right,
            finalRect.top + cornerSquarePx,
        )
    } else Rect.Zero

    // Exact HnPopupWindowOneShotAnimHelper follow start rect: a 36dp square at the anchor
    // corner nearest to the decor center (or the whole anchor if it is <= 36dp in either axis).
    val animAnchorRect = remember(anchorRect, finalRect, cornerSquarePx) {
        val decorCenter = finalRect.center
        val anchorCenter = anchorRect.center
        if (anchorRect.width <= cornerSquarePx || anchorRect.height <= cornerSquarePx) {
            anchorRect
        } else {
            val above = decorCenter.y < anchorCenter.y
            val left = decorCenter.x < anchorCenter.x
            when {
                above && left -> Rect(anchorRect.right - cornerSquarePx, anchorRect.top, anchorRect.right, anchorRect.top + cornerSquarePx)
                above -> Rect(anchorRect.left, anchorRect.top, anchorRect.left + cornerSquarePx, anchorRect.top + cornerSquarePx)
                left -> Rect(anchorRect.right - cornerSquarePx, anchorRect.bottom - cornerSquarePx, anchorRect.right, anchorRect.bottom)
                else -> Rect(anchorRect.left, anchorRect.bottom - cornerSquarePx, anchorRect.left + cornerSquarePx, anchorRect.bottom)
            }
        }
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

    val decorCenter = finalRect.center
    val anchorCenter = animAnchorRect.center
    val currentCenterX = anchorCenter.x + (decorCenter.x - anchorCenter.x) * centerXProgress.value
    val currentCenterY = anchorCenter.y + (decorCenter.y - anchorCenter.y) * centerYProgress.value
    val currentBgWidth = (animAnchorRect.width + (finalRect.width - animAnchorRect.width) * bgWidthProgress.value).coerceAtLeast(1f)
    val currentBgHeight = (animAnchorRect.height + (finalRect.height - animAnchorRect.height) * bgHeightProgress.value).coerceAtLeast(1f)
    val currentLeft = currentCenterX - currentBgWidth / 2f
    val currentTop = currentCenterY - currentBgHeight / 2f
    val scaleX = if (finalRect.width > 0f) currentBgWidth / finalRect.width else 1f
    val scaleY = if (finalRect.height > 0f) currentBgHeight / finalRect.height else 1f
    val animatedCornerPx = with(density) {
        (HonorMenuFollowStartCorner.value + (cornerRadius.value - HonorMenuFollowStartCorner.value) * cornerProgress.value)
            .coerceAtLeast(0f)
            .dp.toPx()
    }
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