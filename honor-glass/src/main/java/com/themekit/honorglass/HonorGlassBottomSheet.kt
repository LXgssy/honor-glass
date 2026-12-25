package com.themekit.honorglass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Honor liquid-glass floating bottom sheet.
 *
 * Enter curve follows Calendar's "默认提醒时间" (MagicOS bottom dialog): the dim scrim fades in
 * first (~220ms), then the sheet springs up from below (scale 0.83/0.80 -> 1 with slight
 * overshoot, Y translation 110dp -> 0 with rebound). Honor stripped liquid glass from that
 * dialog, so we keep the native Honor glass panel here and animate its shape with the same
 * width/height/corner springs as Honor's glass menu, which gives the glass a stretchy
 * press/rebound deformation while it opens.
 *
 * Rendered inside [HonorGlassOverlayHost] so the native glass samples the real page behind it.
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
    var active by remember { mutableStateOf(visible) }
    LaunchedEffect(visible) { if (visible) active = true }
    if (!visible && !active) return
    val host = LocalHonorGlassOverlayHost.current
        ?: error("HonorGlassBottomSheet requires HonorGlassOverlayHost at the root of the screen")
    val id = remember { Any() }
    SideEffect {
        host.put(id) {
            HonorGlassBottomSheetOverlay(
                modifier = modifier,
                visible = visible,
                glassMode = glassMode,
                title = title,
                showDragHandle = showDragHandle,
                dismissOnScrimClick = dismissOnScrimClick,
                onDismissRequest = onDismissRequest,
                onExitFinished = { active = false },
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
    visible: Boolean,
    glassMode: Int,
    title: String?,
    showDragHandle: Boolean,
    dismissOnScrimClick: Boolean,
    onDismissRequest: () -> Unit,
    onExitFinished: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(onBack = onDismissRequest)
    val contentColor = MiuixTheme.colorScheme.onSurface
    val density = LocalDensity.current
    val scrimAlpha = remember { Animatable(0f) }
    val scaleX = remember { Animatable(0f) }
    val scaleY = remember { Animatable(0f) }
    val translateY = remember { Animatable(0f) }
    val contentAlpha = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (visible) {
            coroutineScope {
                launch {
                    scrimAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                    )
                }
                launch {
                    delay(SHEET_ENTER_DELAY_MS)
                    scaleX.animateTo(1f, HonorSheetScaleXSpring)
                }
                launch {
                    delay(SHEET_ENTER_DELAY_MS)
                    scaleY.animateTo(1f, HonorSheetScaleYSpring)
                }
                launch {
                    delay(SHEET_ENTER_DELAY_MS)
                    translateY.animateTo(1f, HonorSheetTranslateSpring)
                }
                launch {
                    delay(SHEET_ENTER_DELAY_MS)
                    contentAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing),
                    )
                }
            }
        } else {
            coroutineScope {
                launch {
                    scrimAlpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    )
                }
                launch { scaleX.animateTo(0f, HonorBgExitSpring) }
                launch { scaleY.animateTo(0f, HonorBgExitSpring) }
                launch { translateY.animateTo(0f, HonorWindowYExitSpring) }
                launch {
                    contentAlpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
                    )
                }
            }
            onExitFinished()
        }
    }

    val scrimInteraction = remember { MutableInteractionSource() }
    val panelInteraction = remember { MutableInteractionSource() }
    val startTranslationPx = with(density) { SHEET_START_TRANSLATE.toPx() }
    val sx = (SHEET_START_SCALE_X + (1f - SHEET_START_SCALE_X) * scaleX.value).coerceAtLeast(0.2f)
    val sy = (SHEET_START_SCALE_Y + (1f - SHEET_START_SCALE_Y) * scaleY.value).coerceAtLeast(0.2f)
    val ty = startTranslationPx * (1f - translateY.value)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.22f * scrimAlpha.value.coerceIn(0f, 1f)))
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                enabled = dismissOnScrimClick && visible,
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
                    this.scaleX = sx
                    this.scaleY = sy
                    translationY = ty
                    alpha = contentAlpha.value.coerceIn(0f, 1f)
                }
                .clickable(
                    interactionSource = panelInteraction,
                    indication = null,
                    enabled = visible,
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

private const val SHEET_ENTER_DELAY_MS = 140L
private const val SHEET_START_SCALE_X = 0.83f
private const val SHEET_START_SCALE_Y = 0.80f
private val SHEET_START_TRANSLATE = 110.dp
