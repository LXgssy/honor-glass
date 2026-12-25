package com.themekit.honorglass

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Non-interactive Honor liquid-glass panel for grouping arbitrary content.
 *
 * Uses the native HnVisualEffectLayout with skipRenderLayer = false so Honor's own
 * OUTER_SHADOW is attached to the panel (instead of a Compose dropShadow), and renders the
 * fallback fill + Compose shadow only while the native glass is not ready/already off.
 * Children keep normal Compose input; put buttons / inputs / cards inside freely.
 *
 * @param cornerRadius native glass corner radius (default 24dp)
 * @param contentPadding padding applied inside the glass panel (default 16dp)
 */
@Composable
fun HonorGlassContainer(
    modifier: Modifier = Modifier,
    glassMode: Int = HonorGlassEngine.MODE_LIQUID,
    cornerRadius: Dp = 24.dp,
    shape: Shape = RoundedCornerShape(cornerRadius),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    contentColor: Color = MiuixTheme.colorScheme.onSurface,
    fallbackColor: Int? = null,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = LocalHonorGlassTokens.current
    val isInDark = isSystemInDarkTheme()
    val glassActive = glassMode == HonorGlassEngine.MODE_LIQUID ||
        glassMode == HonorGlassEngine.MODE_FROSTED
    val resolvedFallback = fallbackColor
        ?: if (isInDark) 0xCC1B1F2A.toInt() else 0xF5FFFFFF.toInt()
    var nativeReady by remember { mutableStateOf(false) }
    val showComposeShadow = !(glassActive && nativeReady)

    Box(
        modifier = modifier.then(
            if (showComposeShadow) {
                Modifier.dropShadow(
                    shape = shape,
                    shadow = Shadow(
                        radius = tokens.shadowRadius,
                        color = Color.Black,
                        alpha = if (isInDark) tokens.shadowAlphaDark else tokens.shadowAlphaLight,
                    ),
                )
            } else Modifier
        )
    ) {
        if (glassActive) {
            HonorGlassBackdrop(
                mode = glassMode,
                modifier = Modifier.matchParentSize(),
                cornerRadiusDp = cornerRadius.value,
                interactive = false,
                skipRenderLayer = false,
                fallbackColor = resolvedFallback,
                onNativeViewReady = { nativeReady = it != null },
            )
        } else {
            Box(Modifier.matchParentSize().background(Color(resolvedFallback), shape))
        }
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Box(
                modifier = Modifier.padding(contentPadding),
                contentAlignment = contentAlignment,
                content = content,
            )
        }
    }
}
