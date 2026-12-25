package com.themekit.honorglass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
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
 * Honor Contacts "通话记录合并" popup menu, reverse-engineered from
 * `DisplayModeActivity.showMergeModeMenu` -> `com.android.contacts.widget.PopupWindow`
 * (`showNormalPopup`) -> `HnNormalPopupWindow.showAsDropDown` (MenuType.CASCADING_FIRST_LEVEL).
 *
 * - Surface is Contacts' `HnNormalPopupWindow.setViewStyleWithScenes(
 *   StyleType.FROSTED_GLASS_TRANSPARENCY, SceneType.General | SceneType.Immersive)`: the whole
 *   popup background is native frosted glass (real backdrop blur, adaptive frost, 30dp corner,
 *   native outer shadow), not a solid `#E6F7F7F7` panel.
 * - It is a normal dropdown popup (not a follow-morph): the panel sits at its final bounds and
 *   uses the framework `HwAnimation.DropDownDown` style (`menu_grow_fade_in` /
 *   `menu_shrink_fade_out`): whole surface + content scale 0.6 <-> 1 around center and fade
 *   0 <-> 1 over 250ms with the official interpolators (enter alpha cubic-bezier(.33,0,.67,1),
 *   enter scale AccelerateDecelerate; exit alpha cubic-bezier(.23,1,.32,1), exit scale
 *   cubic_deceleration_curve .215,.61,.355,1).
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
    val alphaProgress = remember { Animatable(0f) }
    val scaleProgress = remember { Animatable(0f) }

    LaunchedEffect(expanded, ready) {
        if (!ready) return@LaunchedEffect
        if (expanded) {
            coroutineScope {
                launch {
                    alphaProgress.animateTo(
                        1f,
                        tween(HONOR_MENU_POPUP_DURATION_MS, easing = HonorMenuGrowAlphaEasing),
                    )
                }
                launch {
                    scaleProgress.animateTo(
                        1f,
                        tween(HONOR_MENU_POPUP_DURATION_MS, easing = HonorMenuGrowScaleEasing),
                    )
                }
            }
        } else {
            coroutineScope {
                launch {
                    alphaProgress.animateTo(
                        0f,
                        tween(HONOR_MENU_POPUP_DURATION_MS, easing = HonorMenuShrinkAlphaEasing),
                    )
                }
                launch {
                    scaleProgress.animateTo(
                        0f,
                        tween(HONOR_MENU_POPUP_DURATION_MS, easing = HonorMenuShrinkScaleEasing),
                    )
                }
            }
            onExitFinished()
        }
    }

    val surfaceAlpha = alphaProgress.value.coerceIn(0f, 1f)
    val surfaceScale = HONOR_MENU_POPUP_START_SCALE +
        (1f - HONOR_MENU_POPUP_START_SCALE) * scaleProgress.value.coerceIn(0f, 1f)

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
                leftPx = finalRect.left,
                topPx = finalRect.top,
                widthPx = finalRect.width,
                heightPx = finalRect.height,
                cornerRadiusPx = with(density) { cornerRadius.toPx() },
                alpha = surfaceAlpha,
                scale = surfaceScale,
                modifier = modifier.clickable(
                    interactionSource = panelInteraction,
                    indication = null,
                    enabled = expanded,
                    onClick = {},
                ),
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