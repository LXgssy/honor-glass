package com.themekit.honorglass

import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Honor liquid-glass standalone button (search, restore-default, dial, etc.).
 * It uses the native interactive HnVisualEffectLayout for press/drag deformation and mirrors
 * the native view's own scale/translation onto the Compose content so icons stay attached.
 */
@Composable
fun HonorGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    glassMode: Int = HonorGlassEngine.MODE_LIQUID,
    enabled: Boolean = true,
    fallbackColor: Int = 0x66FFFFFF,
    contentColor: Color = MiuixTheme.colorScheme.onSurface,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val tokens = LocalHonorGlassTokens.current
    val isInDark = isSystemInDarkTheme()
    val glassActive = glassMode == HonorGlassEngine.MODE_LIQUID ||
        glassMode == HonorGlassEngine.MODE_FROSTED
    val shape = remember { CircleShape }
    var nativeGlassView by remember { mutableStateOf<View?>(null) }
    var glassScaleX by remember { mutableFloatStateOf(1f) }
    var glassScaleY by remember { mutableFloatStateOf(1f) }
    var glassTx by remember { mutableFloatStateOf(0f) }
    var glassTy by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(nativeGlassView, glassActive) {
        val v = nativeGlassView
        if (!glassActive || v == null) {
            glassScaleX = 1f
            glassScaleY = 1f
            glassTx = 0f
            glassTy = 0f
            return@LaunchedEffect
        }
        while (isActive) {
            withFrameNanos {
                glassScaleX = v.scaleX
                glassScaleY = v.scaleY
                glassTx = v.translationX
                glassTy = v.translationY
            }
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(size)
            .dropShadow(
                shape = shape,
                shadow = Shadow(
                    radius = tokens.shadowRadius,
                    color = Color.Black,
                    alpha = if (isInDark) tokens.shadowAlphaDark else tokens.shadowAlphaLight,
                ),
            )
            .then(
                if (glassActive && enabled) {
                    Modifier.forwardTouchToNativeGlass(viewProvider = { nativeGlassView })
                } else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (glassActive) {
            HonorGlassBackdrop(
                mode = glassMode,
                modifier = Modifier.matchParentSize(),
                cornerRadiusDp = (size / 2).value,
                interactive = enabled,
                fallbackColor = fallbackColor,
                onNativeViewReady = { nativeGlassView = it },
            )
        } else {
            Box(Modifier.matchParentSize().background(Color(fallbackColor), shape))
        }
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        scaleX = glassScaleX
                        scaleY = glassScaleY
                        translationX = glassTx
                        translationY = glassTy
                    },
                contentAlignment = Alignment.Center,
                content = content,
            )
        }
    }
}