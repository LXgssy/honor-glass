package com.themekit.honorglass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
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
import kotlin.math.roundToInt

data class HonorGlassMenuItem(
    val text: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
    val leadingIcon: (@Composable () -> Unit)? = null,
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
 * Honor liquid-glass anchored follow menu.
 *
 * Motion is the exact decompiled MagicOS `HnPopupWindowOneShotAnimHelper` follow-menu spring set
 * (the one used by Calendar Settings -> "一周开始日"):
 * - window X/Y springs move the panel center from the anchor center to the menu center,
 * - background width/height springs grow the panel from a 36dp corner square of the anchor
 *   (or the anchor rect itself when it is smaller than 36dp) to the full menu rect, with a 50ms
 *   start delay on width/height like the framework,
 * - corner radius springs from 18dp to [cornerRadius] (Honor popup default 30dp),
 * - background alpha uses the ANCHOR spring, content alpha uses the CONTENT spring (50ms delay).
 * The native Honor glass panel is laid out per frame at the animated shape, so the glass
 * refraction stretches/rebounds with the spring (not a static bitmap scale).
 * Dismiss reverses with the framework's exit springs.
 */
@Composable
fun HonorGlassMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<HonorGlassMenuItem>,
    modifier: Modifier = Modifier,
    anchorState: HonorGlassMenuAnchorState? = null,
    glassMode: Int = HonorGlassEngine.MODE_LIQUID,
    cornerRadius: Dp = 30.dp,
    menuWidth: Dp = 200.dp,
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
                glassMode = glassMode,
                cornerRadius = cornerRadius,
                menuWidth = menuWidth,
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
    glassMode: Int,
    cornerRadius: Dp,
    menuWidth: Dp,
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
    val gapPx = with(density) { 6.dp.roundToPx() }
    val panelWidthPx = with(density) { menuWidth.roundToPx() }
    // Row min height 44dp + 10dp top/bottom container padding.
    val panelHeightPx = with(density) { (items.size * 44 + 20).dp.roundToPx() }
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
    val finalRect = remember(anchorLocal, rootSize, panelWidthPx, panelHeightPx, marginPx, gapPx) {
        if (!ready) {
            Rect.Zero
        } else {
            val anchor = anchorLocal ?: Rect(
                rootSize.width / 2f,
                rootSize.height / 2f,
                rootSize.width / 2f,
                rootSize.height / 2f,
            )
            val x = (anchor.right - panelWidthPx)
                .coerceIn(marginPx.toFloat(), (rootSize.width - panelWidthPx - marginPx).coerceAtLeast(marginPx).toFloat())
                .roundToInt()
            val belowTop = anchor.bottom + gapPx
            val y = if (belowTop + panelHeightPx <= rootSize.height - marginPx) {
                belowTop
            } else {
                (anchor.top - gapPx - panelHeightPx).coerceAtLeast(marginPx.toFloat())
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

    // Exact HnPopupWindowOneShotAnimHelper follow-menu start rect: a 36dp square at the
    // anchor corner nearest to the menu center (or the whole anchor if it is <= 36dp).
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
    val anchorCenter = anchorRect.center
    val currentCenterX = anchorCenter.x + (decorCenter.x - anchorCenter.x) * centerXProgress.value
    val currentCenterY = anchorCenter.y + (decorCenter.y - anchorCenter.y) * centerYProgress.value
    val currentBgWidth = (animAnchorRect.width + (finalRect.width - animAnchorRect.width) * bgWidthProgress.value).coerceAtLeast(1f)
    val currentBgHeight = (animAnchorRect.height + (finalRect.height - animAnchorRect.height) * bgHeightProgress.value).coerceAtLeast(1f)
    val currentLeft = currentCenterX - currentBgWidth / 2f
    val currentTop = currentCenterY - currentBgHeight / 2f
    val scaleX = if (finalRect.width > 0f) currentBgWidth / finalRect.width else 1f
    val scaleY = if (finalRect.height > 0f) currentBgHeight / finalRect.height else 1f
    val startCorner = 18f
    val animatedCorner = (startCorner + (cornerRadius.value - startCorner) * cornerProgress.value).coerceAtLeast(0f)

    val bgAlpha = bgAlphaProgress.value.coerceIn(0f, 1f)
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
            // 1) Native glass surface: laid out at the animated bounds and real corner radius
            // every frame, so Honor's HnGlassEffect refraction + OUTER_SHADOW genuinely deform
            // and rebound with the spring instead of scaling a bitmap.
            HonorGlassContainer(
                modifier = modifier
                    .offset { IntOffset(currentLeft.roundToInt(), currentTop.roundToInt()) }
                    .size(animatedWidth, animatedHeight)
                    .graphicsLayer { alpha = bgAlpha }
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

            // 2) Menu content: follows the exact framework transform (scaled + translated with
            // the background, alpha delayed 50ms by CONTENT_INTERPOLATOR).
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
        }
    }
}

@Composable
internal fun HonorGlassMenuRows(
    items: List<HonorGlassMenuItem>,
    enabled: Boolean,
    contentColor: Color,
    destructiveColor: Color,
    onItemClick: (HonorGlassMenuItem) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        items.forEach { item ->
            val interaction = remember(item) { MutableInteractionSource() }
            val itemColor = when {
                !item.enabled -> contentColor.copy(alpha = 0.38f)
                item.destructive -> destructiveColor
                else -> LocalContentColor.current
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = item.enabled && enabled,
                        onClick = { onItemClick(item) },
                    )
                    .alpha(if (item.enabled) 1f else 0.6f)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (item.leadingIcon != null) {
                    item.leadingIcon()
                    Spacer(Modifier.width(10.dp))
                }
                Text(text = item.text, color = itemColor, fontSize = 14.sp)
            }
        }
    }
}

internal const val HONOR_MENU_ENTER_DELAY_MS = 50L
