package com.themekit.honorglass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Honor liquid-glass centered dialog.
 *
 * Rendered inside [HonorGlassOverlayHost] (same window as the page), so the native Honor glass
 * panel genuinely blurs and refracts the page content behind it. A full-screen 42% dim scrim
 * closes on tap; the panel consumes its own taps. Panel scale/fade entrance uses a short spring.
 * Back press also dismisses.
 */
@Composable
fun HonorGlassDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    glassMode: Int = HonorGlassEngine.MODE_LIQUID,
    title: String? = null,
    text: String? = null,
    confirmText: String = "确定",
    dismissText: String? = "取消",
    onConfirm: (() -> Unit)? = null,
    dismissOnScrimClick: Boolean = true,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    if (!visible) return
    val host = LocalHonorGlassOverlayHost.current
        ?: error("HonorGlassDialog requires HonorGlassOverlayHost at the root of the screen")
    val id = remember { Any() }
    SideEffect {
        host.put(id) {
            HonorGlassDialogOverlay(
                modifier = modifier,
                glassMode = glassMode,
                title = title,
                text = text,
                confirmText = confirmText,
                dismissText = dismissText,
                onConfirm = onConfirm,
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
private fun HonorGlassDialogOverlay(
    modifier: Modifier,
    glassMode: Int,
    title: String?,
    text: String?,
    confirmText: String,
    dismissText: String?,
    onConfirm: (() -> Unit)?,
    dismissOnScrimClick: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(onBack = onDismissRequest)
    val contentColor = MiuixTheme.colorScheme.onSurface
    val accent = MiuixTheme.colorScheme.primary
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.92f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 380f),
        label = "glassDialogScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(150),
        label = "glassDialogAlpha",
    )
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
        contentAlignment = Alignment.Center,
    ) {
        HonorGlassContainer(
            modifier = modifier
                .padding(horizontal = 28.dp)
                .widthIn(min = 280.dp, max = 340.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                }
                // Consume taps on the panel body so only buttons / scrim dismiss.
                .clickable(
                    interactionSource = panelInteraction,
                    indication = null,
                    onClick = {},
                ),
            glassMode = glassMode,
            cornerRadius = 28.dp,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 22.dp),
            contentColor = contentColor,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (title != null) {
                    Text(
                        text = title,
                        color = contentColor,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (text != null) {
                    Text(
                        text = text,
                        color = contentColor.copy(alpha = 0.72f),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    )
                    Spacer(Modifier.height(18.dp))
                }
                content()
                if (dismissText != null || confirmText.isNotEmpty()) {
                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (dismissText != null) {
                            HonorGlassDialogAction(
                                text = dismissText,
                                color = contentColor,
                                modifier = Modifier.weight(1f),
                                onClick = onDismissRequest,
                            )
                        }
                        if (confirmText.isNotEmpty()) {
                            HonorGlassDialogAction(
                                text = confirmText,
                                color = accent,
                                modifier = Modifier.weight(1f),
                                onClick = { if (onConfirm != null) onConfirm() else onDismissRequest() },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HonorGlassDialogAction(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(21.dp))
            .background(color.copy(alpha = 0.12f))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = color, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}
