package com.themekit.honorglass

import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Native Honor glass surface used as the floating bar's background.
 * The HnVisualEffectLayout is created at runtime from the embedded transparency SDK.
 */
@Composable
fun HonorGlassBackdrop(
    mode: Int,
    modifier: Modifier = Modifier,
    cornerRadiusDp: Float = 32f,
    interactive: Boolean = true,
    followMaterial: Boolean = false,
    selectedMaterial: Boolean = false,
    skipRenderLayer: Boolean = true,
    buttonAnimator: Boolean = false,
    searchAnimator: Boolean = false,
    useDefaultRepo: Boolean = false,
    scene: String = "AUTO",
    fallbackColor: Int = 0xCC1B1F2A.toInt(),
    onNativeViewReady: (View?) -> Unit = {},
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val radiusPx = with(density) { cornerRadiusDp.dp.toPx() }
    val shape = remember(cornerRadiusDp) { RoundedCornerShape(cornerRadiusDp.dp) }
    val engine = remember { HonorGlassEngine.get(context) }
    val dark = isSystemInDarkTheme()
    var applied by remember { mutableStateOf(false) }

    // Non-Honor devices (or a failed SDK load) never try to run Honor's DexClassLoader payload;
    // they get a self-contained Compose glass approximation: mode-specific gradient fill plus a
    // crisp rim highlight. Layout, content, clicks and Compose shadows stay identical.
    val fallbackBrush = remember(mode, dark) {
        val colors = when (mode) {
            HonorGlassEngine.MODE_FROSTED -> if (dark) {
                listOf(Color(0xE64C5058), Color(0xE6373A40))
            } else {
                listOf(Color(0xF5FFFFFF), Color(0xE8EFF2F7))
            }
            HonorGlassEngine.MODE_LIQUID -> if (dark) {
                listOf(Color(0xD93D4453), Color(0xC6242831))
            } else {
                listOf(Color(0xE6FFFFFF), Color(0xCFE8EEFB))
            }
            else -> listOf(Color(fallbackColor), Color(fallbackColor))
        }
        Brush.verticalGradient(colors)
    }
    val fallbackBorder = if (dark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.72f)

    if (!engine.isLoaded) {
        LaunchedEffect(Unit) { onNativeViewReady(null) }
        Box(
            modifier = modifier
                .background(fallbackBrush, shape)
                .border(0.75.dp, fallbackBorder, shape)
        )
        return
    }
    val nativeView: View = remember {
        engine.createLayout(radiusPx) ?: FrameLayout(context)
    }
    LaunchedEffect(nativeView, applied, mode) {
        onNativeViewReady(
            if (engine.isLoaded && applied && mode != HonorGlassEngine.MODE_OFF) nativeView else null
        )
    }
    DisposableEffect(nativeView) {
        onDispose { onNativeViewReady(null) }
    }
    AndroidView(
        factory = { nativeView },
        modifier = modifier,
        update = { v ->
            applied = engine.apply(
                v, mode, radiusPx, interactive, followMaterial, selectedMaterial,
                skipRenderLayer, buttonAnimator, searchAnimator, useDefaultRepo, scene,
            )
            if (!applied) {
                v.background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    if (mode == HonorGlassEngine.MODE_FROSTED) {
                        if (dark) intArrayOf(0xE64C5058.toInt(), 0xE6373A40.toInt())
                        else intArrayOf(0xF5FFFFFF.toInt(), 0xE8EFF2F7.toInt())
                    } else if (dark) {
                        intArrayOf(0xD93D4453.toInt(), 0xC6242831.toInt())
                    } else {
                        intArrayOf(0xE6FFFFFF.toInt(), 0xCFE8EEFB.toInt())
                    }
                ).apply {
                    cornerRadius = radiusPx
                    setStroke((1 * density.density).toInt(), (if (dark) 0x2EFFFFFF else 0x80FFFFFF).toInt())
                }
            }
        }
    )
}