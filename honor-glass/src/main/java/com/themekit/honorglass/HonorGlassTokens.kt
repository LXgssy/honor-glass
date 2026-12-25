package com.themekit.honorglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Design tokens shared by all Honor liquid-glass components.
 * Override them through [HonorGlassTheme] instead of hard-coding sizes in each screen.
 */
@Immutable
data class HonorGlassTokens(
    val barHeight: Dp = 64.dp,
    val itemHeight: Dp = 56.dp,
    val barPadding: Dp = 4.dp,
    val indicatorCornerRadius: Dp = 28.dp,
    val baseCornerRadius: Dp = 32.dp,
    val shadowRadius: Dp = 10.dp,
    val shadowAlphaDark: Float = 0.2f,
    val shadowAlphaLight: Float = 0.1f,
    val sideBarWidth: Dp = 72.dp,
    val sideItemHeight: Dp = 64.dp,
    val sideIndicatorWidth: Dp = 64.dp,
    val sideIndicatorHeight: Dp = 56.dp,
) {
    companion object {
        val Default: HonorGlassTokens = HonorGlassTokens()
    }
}

val LocalHonorGlassTokens = staticCompositionLocalOf { HonorGlassTokens.Default }

@Composable
fun HonorGlassTheme(
    tokens: HonorGlassTokens = HonorGlassTokens.Default,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalHonorGlassTokens provides tokens,
        content = content,
    )
}