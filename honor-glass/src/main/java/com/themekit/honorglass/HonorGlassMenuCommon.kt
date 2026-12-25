package com.themekit.honorglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Menu metrics copied from Calendar's `HnNormalPopupWindow` / `HnNormalMenuLayout`:
 * `popup_window_min_width=200dp`, `popup_window_background_corner_radius=30dp`,
 * `menu_item_safe_space=8dp`, `menu_item_top_bottom_space=7dp` (+1dp safe scroll padding),
 * `menu_item_*_padding=16dp/10dp`, row minHeight 44dp, title 16sp, leading icon 18dp,
 * icon-text space 12dp, checkmark/arrow 20dp.
 */
internal val HonorMenuCornerRadius = 30.dp
internal val HonorMenuMinWidth = 200.dp
internal val HonorMenuRowHeight = 44.dp
internal val HonorMenuListPaddingH = 8.dp
internal val HonorMenuListPaddingV = 8.dp
internal val HonorMenuMarginH = 18.dp
internal val HonorMenuMarginTop = 32.dp
internal val HonorMenuMarginBottom = 30.dp
internal val HonorMenuFollowStartCorner = 18.dp
internal val HonorMenuMaxHeight = 500.dp

internal const val HONOR_MENU_ENTER_DELAY_MS = 50L

/** Surface colors from Calendar's `hnnormal_popup_window_background` (#e6f7f7f7 / #e6404040). */
/**
 * Official Contacts popup surface: `HnNormalPopupWindow` calls
 * `setViewStyleWithScenes(StyleType.FROSTED_GLASS_TRANSPARENCY, General | Immersive)`, so the
 * whole popup background is Honor's native frosted glass (real backdrop blur + adaptive frost,
 * 30dp radius, native outer shadow), not a solid `#E6F7F7F7` rectangle. The panel is laid out at
 * the animated bounds and corner radius every frame; `HonorGlassEngine` keeps the applied
 * HnGlassEffect and only updates the native radius while the spring morphs the shape.
 */
@Composable
internal fun HonorMenuSurface(
    leftPx: Float,
    topPx: Float,
    widthPx: Float,
    heightPx: Float,
    cornerRadiusPx: Float,
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
    scale: Float = 1f,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val density = LocalDensity.current
    val dark = isSystemInDarkTheme()
    val widthDp = with(density) { widthPx.coerceAtLeast(1f).toDp() }
    val heightDp = with(density) { heightPx.coerceAtLeast(1f).toDp() }
    val radiusDp = with(density) { cornerRadiusPx.coerceAtLeast(0f).toDp() }
    val radiusF = radiusDp.value.coerceAtLeast(0f)
    val shape = RoundedCornerShape(radiusDp)
    var nativeReady by remember { mutableStateOf(false) }
    val fallback = if (dark) 0xCC404040.toInt() else 0xCCF7F7F7.toInt()
    Box(
        modifier = modifier
            .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
            .size(widthDp, heightDp)
            .then(
                if (!nativeReady) {
                    Modifier.dropShadow(
                        shape = shape,
                        shadow = Shadow(
                            radius = 12.dp,
                            color = Color.Black,
                            alpha = if (dark) 0.24f else 0.14f,
                        ),
                    )
                } else Modifier
            )
            .graphicsLayer {
                this.alpha = alpha.coerceIn(0f, 1f)
                this.scaleX = scale
                this.scaleY = scale
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f)
            },
        contentAlignment = Alignment.TopStart,
    ) {
        HonorGlassBackdrop(
            mode = HonorGlassEngine.MODE_FROSTED,
            modifier = Modifier.matchParentSize(),
            cornerRadiusDp = radiusF,
            interactive = false,
            skipRenderLayer = false,
            useDefaultRepo = true,
            fallbackColor = fallback,
            onNativeViewReady = { nativeReady = it != null },
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(shape),
            contentAlignment = Alignment.TopStart,
            content = content,
        )
    }
}

/** Exact Calendar menu width: min 200dp, otherwise wrap content with icon / trailing slots. */
@Composable
internal fun rememberHonorMenuWidthPx(
    items: List<HonorGlassMenuItem>,
    minWidth: Dp?,
    density: Density,
): Int {
    val measurer = rememberTextMeasurer()
    val textStyle = remember { TextStyle(fontSize = 16.sp, lineHeight = 22.sp) }
    return remember(items, minWidth, density, measurer) {
        val hasTrailing = items.any { it.checked || it.trailingArrow }
        val basePadding = with(density) { (HonorMenuListPaddingH * 2f + 16.dp * 2f).toPx() }
        val leadingSlot = with(density) { (18.dp + 12.dp).toPx() }
        val trailingSlot = with(density) { (12.dp + 20.dp).toPx() }
        var maxWidth = 0f
        items.forEach { item ->
            val textWidth = measurer.measure(text = item.text, style = textStyle).size.width
            var row = basePadding + textWidth
            if (item.leadingIcon != null) row += leadingSlot
            if (hasTrailing) row += trailingSlot
            if (row > maxWidth) maxWidth = row
        }
        val minPx = with(density) { (minWidth ?: HonorMenuMinWidth).toPx() }
        ceil(maxOf(maxWidth, minPx)).toInt()
    }
}

internal fun honorMenuPanelHeightPx(itemCount: Int, density: Density): Int =
    with(density) {
        (44.dp * itemCount + HonorMenuListPaddingV * 2).roundToPx()
    }

/** Menu rows matching Calendar's `HnListDataAdapter` (`menu_item_middle_layout`). */
@Composable
internal fun HonorGlassMenuRows(
    items: List<HonorGlassMenuItem>,
    enabled: Boolean,
    contentColor: Color,
    accentColor: Color,
    destructiveColor: Color,
    modifier: Modifier = Modifier,
    onItemClick: (HonorGlassMenuItem) -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val pressedColor = if (dark) Color(0x1AFFFFFF) else Color(0x0D000000)
    val hasTrailingSlot = remember(items) { items.any { it.checked || it.trailingArrow } }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = HonorMenuListPaddingH, vertical = HonorMenuListPaddingV),
    ) {
        items.forEach { item ->
            val interaction = remember(item) { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val itemColor = when {
                !item.enabled -> contentColor.copy(alpha = 0.38f)
                item.destructive -> destructiveColor
                else -> contentColor
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HonorMenuRowHeight)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (pressed && enabled && item.enabled) pressedColor else Color.Transparent)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = item.enabled && enabled,
                        onClick = { onItemClick(item) },
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (item.leadingIcon != null) {
                    Box(
                        modifier = Modifier.size(18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CompositionLocalProvider(LocalContentColor provides itemColor) {
                            item.leadingIcon()
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                }
                Text(
                    text = item.text,
                    modifier = Modifier.weight(1f),
                    color = itemColor,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    maxLines = 1,
                )
                if (hasTrailingSlot) {
                    Spacer(Modifier.width(12.dp))
                    Box(
                        modifier = Modifier.size(20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            item.checked -> HonorMenuCheckmark(color = accentColor)
                            item.trailingArrow -> HonorMenuChevron(color = itemColor)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HonorMenuCheckmark(color: Color) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.16f, h * 0.52f)
            lineTo(w * 0.42f, h * 0.76f)
            lineTo(w * 0.86f, h * 0.26f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

@Composable
private fun HonorMenuChevron(color: Color) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.36f, h * 0.22f)
            lineTo(w * 0.64f, h * 0.50f)
            lineTo(w * 0.36f, h * 0.78f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = 1.8.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

/** Keeps a menu panel's already-scaled content clipped to the animated rounded surface. */
@Composable
internal fun HonorMenuContentLayer(
    finalWidthDp: Dp,
    finalHeightDp: Dp,
    scaleX: Float,
    scaleY: Float,
    alpha: Float,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .requiredSize(finalWidthDp, finalHeightDp)
            .graphicsLayer {
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                this.scaleX = scaleX
                this.scaleY = scaleY
                this.alpha = alpha.coerceIn(0f, 1f)
                clip = true
            },
        content = content,
    )
}