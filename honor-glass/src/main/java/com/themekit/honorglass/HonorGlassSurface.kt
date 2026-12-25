package com.themekit.honorglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Basic Honor native liquid-glass surface. Use it as a building block for custom controls:
 * it owns the shadow, the native HnVisualEffectLayout backdrop and optional touch forwarding.
 */
@Composable
fun HonorGlassSurface(
    modifier: Modifier = Modifier,
    glassMode: Int = HonorGlassEngine.MODE_LIQUID,
    cornerRadius: Dp = 28.dp,
    shape: Shape = RoundedCornerShape(cornerRadius),
    interactive: Boolean = true,
    followMaterial: Boolean = false,
    selectedMaterial: Boolean = false,
    fallbackColor: Int = 0xCC1B1F2A.toInt(),
    showShadow: Boolean = true,
    onNativeViewReady: (android.view.View?) -> Unit = {},
    content: @Composable BoxScope.() -> Unit = {},
) {
    val tokens = LocalHonorGlassTokens.current
    val isInDark = isSystemInDarkTheme()
    val glassActive = glassMode == HonorGlassEngine.MODE_LIQUID ||
        glassMode == HonorGlassEngine.MODE_FROSTED
    var nativeView by remember { mutableStateOf<android.view.View?>(null) }

    Box(
        modifier = modifier
            .then(
                if (showShadow) {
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
            .then(
                if (glassActive && interactive) {
                    Modifier.forwardTouchToNativeGlass(viewProvider = { nativeView })
                } else Modifier
            ),
    ) {
        if (glassActive) {
            HonorGlassBackdrop(
                mode = glassMode,
                modifier = Modifier.matchParentSize(),
                cornerRadiusDp = cornerRadius.value,
                interactive = interactive,
                followMaterial = followMaterial,
                selectedMaterial = selectedMaterial,
                fallbackColor = fallbackColor,
                onNativeViewReady = { view ->
                    nativeView = view
                    onNativeViewReady(view)
                },
            )
        } else {
            Box(Modifier.matchParentSize().background(Color(fallbackColor), shape))
        }
        content()
    }
}