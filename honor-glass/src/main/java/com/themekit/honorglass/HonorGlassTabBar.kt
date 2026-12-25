package com.themekit.honorglass

import android.view.View
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

@Immutable
data class HonorGlassTab(
    val label: String,
    val icon: ImageVector? = null,
)

/**
 * Floating Honor liquid-glass top tab bar. The container uses the native liquid glass;
 * the selected tab highlight is the same clean translucent pill used by the bottom bar's
 * resting indicator (no blur layer).
 */
@Composable
fun HonorGlassTabBar(
    tabs: List<HonorGlassTab>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    glassMode: Int = HonorGlassEngine.MODE_LIQUID,
    height: Dp = 48.dp,
    accentColor: Color = MiuixTheme.colorScheme.primary,
    tabContentColor: Color = MiuixTheme.colorScheme.onSurface,
    surfaceContainer: Color = MiuixTheme.colorScheme.surfaceContainer,
) {
    if (tabs.isEmpty()) return
    val isInDark = isSystemInDarkTheme()
    val tokens = LocalHonorGlassTokens.current
    val density = LocalDensity.current
    val glassActive = glassMode == HonorGlassEngine.MODE_LIQUID ||
        glassMode == HonorGlassEngine.MODE_FROSTED
    val pillShape = remember { CircleShape }
    var totalWidthPx by remember { mutableFloatStateOf(0f) }
    var nativeView by remember { mutableStateOf<View?>(null) }
    val paddingPx = with(density) { tokens.barPadding.toPx() }
    val tabWidthPx = ((totalWidthPx - paddingPx * 2f) / tabs.size).coerceAtLeast(0f)
    val indicatorOffset by animateFloatAsState(
        targetValue = selectedIndex.coerceIn(0, tabs.lastIndex) * tabWidthPx,
        animationSpec = spring(
            dampingRatio = HonorGlassMotion.INDICATOR_DAMPING,
            stiffness = HonorGlassMotion.INDICATOR_STIFFNESS,
            visibilityThreshold = 0.01f,
        ),
        label = "HonorGlassTabIndicator",
    )

    Box(
        modifier = modifier
            .height(height)
            .dropShadow(
                shape = pillShape,
                shadow = Shadow(
                    radius = tokens.shadowRadius,
                    color = Color.Black,
                    alpha = if (isInDark) tokens.shadowAlphaDark else tokens.shadowAlphaLight,
                ),
            )
            .then(
                if (glassActive) {
                    Modifier.forwardTouchToNativeGlass(viewProvider = { nativeView })
                } else Modifier
            ),
    ) {
        if (glassActive) {
            HonorGlassBackdrop(
                mode = glassMode,
                modifier = Modifier.matchParentSize(),
                cornerRadiusDp = (height / 2).value,
                interactive = true,
                onNativeViewReady = { nativeView = it },
            )
        } else {
            Box(Modifier.matchParentSize().background(surfaceContainer, pillShape))
        }

        if (tabWidthPx > 0f) {
            val tabWidthDp = with(density) { tabWidthPx.toDp() }
            val selectedTint = if (isInDark) 0x1FFFFFFF else 0x0F000000
            Box(
                modifier = Modifier
                    .padding(tokens.barPadding)
                    .offset { IntOffset(indicatorOffset.roundToInt(), 0) }
                    .width(tabWidthDp)
                    .height((height - tokens.barPadding * 2).coerceAtLeast(0.dp))
                    .clip(pillShape)
                    .background(Color(selectedTint), pillShape),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { totalWidthPx = it.size.width.toFloat() }
                .selectableGroup()
                .padding(tokens.barPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == selectedIndex
                val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(
                            selected = selected,
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelected(index) },
                        )
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompositionLocalProvider(
                        LocalContentColor provides if (selected) accentColor else tabContentColor,
                    ) {
                        if (tab.icon != null) {
                            Image(
                                painter = rememberVectorPainter(tab.icon),
                                contentDescription = tab.label,
                                modifier = Modifier.size(18.dp),
                                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(LocalContentColor.current),
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = tab.label,
                            color = LocalContentColor.current,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}