package com.themekit.honorglass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Honor liquid-glass floating bottom sheet.
 *
 * Rendered inside [HonorGlassOverlayHost] (same window as the page) so the native glass sheet
 * blurs/refracts the real page underneath. Full-screen dim scrim + bottom-aligned floating glass
 * sheet (28dp corners, 12dp side margins, navigation-bar inset). Slides up with a short spring
 * while the scrim fades in. Scrim tap / back dismisses; sheet body consumes its own taps.
 */
@Composable
fun HonorGlassBottomSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    glassMode: Int = HonorGlassEngine.MODE_LIQUID,
    title: String? = null,
    showDragHandle: Boolean = true,
    dismissOnScrimClick: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!visible) return
    val host = LocalHonorGlassOverlayHost.current
        ?: error("HonorGlassBottomSheet requires HonorGlassOverlayHost at the root of the screen")
    val id = remember { Any() }
    SideEffect {
        host.put(id) {
            HonorGlassBottomSheetOverlay(
                modifier = modifier,
                glassMode = glassMode,
                title = title,
                showDragHandle = showDragHandle,
                dismissOnScrimClick = dismissOnScrimClick,
                onDismissRequest = onDismissRequest,
                content = content,
            )
        }
    }
    DisposableEffect(id) {
        onDispose { host.remove(id) }
    }
}

@Composable
private fun HonorGlassBottomSheetOverlay(
    modifier: Modifier,
    glassMode: Int,
    title: String?,
    showDragHandle: Boolean,
    dismissOnScrimClick: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(onBack = onDismissRequest)
    val contentColor = MiuixTheme.colorScheme.onSurface
    val density = LocalDensity.current
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(160),
        label = "glassSheetAlpha",
    )
    val slideDp by animateDpAsState(
        targetValue = if (shown) 0.dp else 56.dp,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
        label = "glassSheetSlide",
    )
    val slidePx = with(density) { slideDp.toPx() }
    val scrimInteraction = remember { MutableInteractionSource() }
    val panelInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f * alpha))
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                enabled = dismissOnScrimClick,
                onClick = onDismissRequest,
            ),
    ) {
        HonorGlassContainer(
            modifier = modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                .graphicsLayer {
                    translationY = slidePx
                    this.alpha = alpha
                }
                .clickable(
                    interactionSource = panelInteraction,
                    indication = null,
                    onClick = {},
                ),
            glassMode = glassMode,
            cornerRadius = 28.dp,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 22.dp),
            contentColor = contentColor,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (showDragHandle) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .size(width = 36.dp, height = 4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(contentColor.copy(alpha = 0.22f)),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                }
                if (title != null) {
                    Text(
                        text = title,
                        color = contentColor,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(10.dp))
                }
                content()
            }
        }
    }
}
