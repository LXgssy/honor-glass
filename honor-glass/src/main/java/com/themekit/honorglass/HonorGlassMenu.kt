package com.themekit.honorglass

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

/** Anchor bounds state for [HonorGlassMenu]. Attach [honorGlassMenuAnchor] to the trigger. */
@Stable
class HonorGlassMenuAnchorState {
    internal var boundsInWindow by mutableStateOf<Rect?>(null)
}

@Composable
fun rememberHonorGlassMenuAnchorState(): HonorGlassMenuAnchorState = remember { HonorGlassMenuAnchorState() }

/** Records this composable's window bounds as the anchor for the nearest [HonorGlassMenu]. */
fun Modifier.honorGlassMenuAnchor(state: HonorGlassMenuAnchorState): Modifier =
    onGloballyPositioned { coordinates: LayoutCoordinates ->
        state.boundsInWindow = Rect(coordinates.positionInWindow(), coordinates.size.let { androidx.compose.ui.geometry.Size(it.width.toFloat(), it.height.toFloat()) })
    }

/**
 * Honor liquid-glass anchored dropdown menu.
 *
 * Rendered inside [HonorGlassOverlayHost] (same window) so the native glass panel blurs/refracts
 * the page behind it. The menu floats below the measured anchor (right-aligned to the anchor,
 * flipping above if bottom space is insufficient, 8dp screen margins). Tapping outside or back
 * dismisses; tapping an item runs its onClick and dismisses.
 *
 * Usage:
 * ```
 * val anchor = rememberHonorGlassMenuAnchorState()
 * Box {
 *     Button(modifier = Modifier.honorGlassMenuAnchor(anchor), onClick = { expanded = true })
 *     HonorGlassMenu(expanded, { expanded = false }, items, anchorState = anchor)
 * }
 * ```
 */
@Composable
fun HonorGlassMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<HonorGlassMenuItem>,
    modifier: Modifier = Modifier,
    anchorState: HonorGlassMenuAnchorState? = null,
    glassMode: Int = HonorGlassEngine.MODE_LIQUID,
    cornerRadius: Dp = 18.dp,
    menuWidth: Dp = 210.dp,
) {
    if (!expanded) return
    val host = LocalHonorGlassOverlayHost.current
        ?: error("HonorGlassMenu requires HonorGlassOverlayHost at the root of the screen")
    val id = remember { Any() }
    SideEffect {
        host.put(id) {
            HonorGlassMenuOverlay(
                items = items,
                anchorBounds = anchorState?.boundsInWindow,
                onDismissRequest = onDismissRequest,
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
    anchorBounds: Rect?,
    onDismissRequest: () -> Unit,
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
    val estimatedHeightPx = with(density) { (items.size * 48 + 12).dp.roundToPx() }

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
                onClick = onDismissRequest,
            ),
    ) {
        if (anchorBounds != null && rootSize.width > 0) {
            val anchorLeft = anchorBounds.left - rootPosition.x
            val anchorTop = anchorBounds.top - rootPosition.y
            val anchorRight = anchorBounds.right - rootPosition.x
            val anchorBottom = anchorBounds.bottom - rootPosition.y
            val x = (anchorRight - panelWidthPx)
                .coerceIn(marginPx.toFloat(), (rootSize.width - panelWidthPx - marginPx).coerceAtLeast(marginPx).toFloat())
                .roundToInt()
            val belowTop = anchorBottom + gapPx
            val y = if (belowTop + estimatedHeightPx <= rootSize.height - marginPx) {
                belowTop
            } else {
                (anchorTop - gapPx - estimatedHeightPx).coerceAtLeast(marginPx.toFloat())
            }.roundToInt()
            HonorGlassContainer(
                modifier = modifier
                    .offset { IntOffset(x, y) }
                    .width(menuWidth)
                    .clickable(
                        interactionSource = panelInteraction,
                        indication = null,
                        onClick = {},
                    ),
                glassMode = glassMode,
                cornerRadius = cornerRadius,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                contentColor = contentColor,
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
                                    enabled = item.enabled,
                                    onClick = {
                                        item.onClick()
                                        onDismissRequest()
                                    },
                                )
                                .alpha(if (item.enabled) 1f else 0.6f)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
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
        }
    }
}
