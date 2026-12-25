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
    // Bottom bar metrics copied from Honor Contacts' HwBottomNavigationView transparency style:
    // single_item_height 52dp (= 46dp item + 2 * 3dp content padding), content_padding 3dp,
    // item_margin_offset 6dp (indicator is 12dp wider than an item slot), corner radius = height/2.
    val barHeight: Dp = 52.dp,
    val itemHeight: Dp = 46.dp,
    /** Shared top Tab / side bar inset (Wallet segmented tab uses 4dp). */
    val barPadding: Dp = 4.dp,
    /** Honor Contacts bottom bar content padding (3dp vertical, 3dp indicator horizontal inset). */
    val bottomBarPadding: Dp = 3.dp,
    /** Honor Contacts bottom bar item_margin_offset: selected / follow indicator extends 6dp each side. */
    val bottomBarItemMarginOffset: Dp = 6.dp,
    val indicatorCornerRadius: Dp = 23.dp,
    val baseCornerRadius: Dp = 26.dp,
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