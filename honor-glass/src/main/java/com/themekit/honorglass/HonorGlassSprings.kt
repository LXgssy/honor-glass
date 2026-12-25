package com.themekit.honorglass

import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.PathInterpolator
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import kotlin.math.sqrt

/**
 * Honor MagicOS popup / menu springs, taken from the framework's
 * `android.widget.HnPopupWindowOneShotAnimHelper` (`SpringInterpolator(stiffness, damping, ...)`).
 * Compose's spring uses the same mass-spring model, with dampingRatio = c / (2 * sqrt(k)).
 */
internal fun honorPopupSpring(stiffness: Float, damping: Float): SpringSpec<Float> = spring(
    dampingRatio = (damping / (2f * sqrt(stiffness))).coerceIn(0.05f, 1f),
    stiffness = stiffness,
    visibilityThreshold = 0.001f,
)

// HnPopupWindowOneShotAnimHelper enter springs.
internal val HonorWindowXSpring = honorPopupSpring(194.96f, 20.94f) // damping ratio 0.75
internal val HonorWindowYSpring = honorPopupSpring(322.27f, 26.93f) // 0.75
internal val HonorBgWidthSpring = honorPopupSpring(194.96f, 19.55f) // 0.70
internal val HonorBgHeightSpring = honorPopupSpring(194.96f, 22.34f) // 0.80
internal val HonorBgCornerSpring = honorPopupSpring(246.74f, 31.42f) // 1.00
internal val HonorAnchorSpring = honorPopupSpring(438.65f, 41.89f) // 1.00
internal val HonorContentSpring = honorPopupSpring(631.65f, 50.27f) // 1.00
internal val HonorAnchorAlphaSpring = honorPopupSpring(1754.6f, 83.78f) // ANCHOR_ALPHA_INTERPOLATOR

// HnPopupWindowOneShotAnimHelper exit springs.
internal val HonorWindowXExitSpring = honorPopupSpring(631.65f, 42.73f) // 0.85
internal val HonorWindowYExitSpring = honorPopupSpring(322.27f, 30.52f) // 0.85
internal val HonorBgExitSpring = honorPopupSpring(438.65f, 35.6f) // 0.85
internal val HonorBgCornerExitSpring = honorPopupSpring(438.65f, 41.89f) // 1.00
internal val HonorAnchorExitSpring = honorPopupSpring(438.65f, 41.89f) // 1.00
internal val HonorContentExitSpring = honorPopupSpring(631.65f, 50.27f) // 1.00

// Contacts "通话记录合并" popup uses the framework HwAnimation.DropDownDown style
// (`res/anim/menu_grow_fade_in.xml` / `menu_shrink_fade_out.xml`):
//   enter: scale 0.6 -> 1 (250ms, default AccelerateDecelerate) + alpha 0 -> 1 (250ms, cubic-bezier .33,0,.67,1)
//   exit:  scale 1 -> 0.6 (250ms, cubic_deceleration_curve .215,.61,.355,1) + alpha 1 -> 0 (250ms, cubic-bezier .23,1,.32,1)
internal const val HONOR_MENU_POPUP_DURATION_MS = 250
internal const val HONOR_MENU_POPUP_START_SCALE = 0.6f

private val menuGrowAlphaInterpolator = PathInterpolator(0.33f, 0f, 0.67f, 1f)
private val menuGrowScaleInterpolator = AccelerateDecelerateInterpolator()
private val menuShrinkAlphaInterpolator = PathInterpolator(0.23f, 1f, 0.32f, 1f)
private val menuShrinkScaleInterpolator = PathInterpolator(0.215f, 0.61f, 0.355f, 1f)

internal val HonorMenuGrowAlphaEasing = Easing { menuGrowAlphaInterpolator.getInterpolation(it) }
internal val HonorMenuGrowScaleEasing = Easing { menuGrowScaleInterpolator.getInterpolation(it) }
internal val HonorMenuShrinkAlphaEasing = Easing { menuShrinkAlphaInterpolator.getInterpolation(it) }
internal val HonorMenuShrinkScaleEasing = Easing { menuShrinkScaleInterpolator.getInterpolation(it) }
