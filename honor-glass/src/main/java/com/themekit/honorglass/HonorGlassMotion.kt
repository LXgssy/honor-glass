package com.themekit.honorglass

/**
 * Shared spring and deformation constants for the Honor liquid-glass components.
 * These values mirror the ones verified against Honor's native HnVisualEffectLayout
 * in HonorGlassBarTest (the original liquid-glass playground).
 */
object HonorGlassMotion {
    const val INDICATOR_DAMPING = 0.8f
    const val INDICATOR_STIFFNESS = 194.96f

    const val DRAG_DAMPING = 0.5f
    const val DRAG_STIFFNESS = 986.96f

    const val FOLLOW_ALPHA_DAMPING = 1f
    const val FOLLOW_ALPHA_STIFFNESS = 438.65f

    const val FOLLOW_SCALE_X_DAMPING = 0.48f
    const val FOLLOW_SCALE_Y_DAMPING = 0.42f
    const val FOLLOW_SCALE_STIFFNESS = 300f

    const val FOLLOW_GATE_MS = 180L
    const val FOLLOW_GROW_DP = 16f
    const val FOLLOW_DEFORM_LAG_LIMIT = 0.6f
    const val FOLLOW_DEFORM_X = 0.30f
    const val FOLLOW_DEFORM_Y = 0.12f

    const val FOLLOW_DRAG_VELOCITY_FACTOR = 0.03f
    const val TAB_PROXIMITY_SCALE = 0.2f
    const val RUBBER_BAND_DP = 4f

    const val TAB_FOLLOW_GROW_DP = 16f
    const val TAB_FOLLOW_ALPHA_DAMPING = 1f
    const val TAB_FOLLOW_ALPHA_STIFFNESS = 438.65f
    const val TAB_FOLLOW_SCALE_DAMPING = 1f
    const val TAB_FOLLOW_SCALE_STIFFNESS = 438.65f
    const val TAB_FOLLOW_GATE_MS = 150L
    const val SEGMENT_TAB_PROXIMITY_SCALE = 0.1f
}
