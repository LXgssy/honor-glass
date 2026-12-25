package com.themekit.honorglass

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

// HnPopupWindowOneShotAnimHelper exit springs.
internal val HonorWindowXExitSpring = honorPopupSpring(631.65f, 42.73f) // 0.85
internal val HonorWindowYExitSpring = honorPopupSpring(322.27f, 30.52f) // 0.85
internal val HonorBgExitSpring = honorPopupSpring(438.65f, 35.6f) // 0.85
internal val HonorBgCornerExitSpring = honorPopupSpring(438.65f, 41.89f) // 1.00
internal val HonorAnchorExitSpring = honorPopupSpring(438.65f, 41.89f) // 1.00
internal val HonorContentExitSpring = honorPopupSpring(631.65f, 50.27f) // 1.00

/** Bottom sheet curve measured from Calendar's "默认提醒时间" dialog enter animation. */
internal val HonorSheetScaleXSpring = honorPopupSpring(194.96f, 19.55f) // 0.70, slight X overshoot
internal val HonorSheetScaleYSpring = honorPopupSpring(194.96f, 22.34f) // 0.80
internal val HonorSheetTranslateSpring = honorPopupSpring(260f, 17.7f) // ~0.55, visible Y rebound
