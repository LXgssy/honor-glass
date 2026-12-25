package com.themekit.honorglass

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Tints the selected/follow indicator region on the single content layer via an offscreen
 * SrcAtop mask, ported from ThemeExtractor's `SelectedAccentMask.kt`.
 *
 * Only existing icon/text pixels are recolored; transparent areas stay transparent, so there is
 * never a second copy of the content layer (no ghosting / misalignment) and the native glass
 * capsule remains above the single content layer, keeping its refraction on the tinted icons.
 */
internal fun Modifier.honorSelectedAccentMask(
    accentColor: Color,
    center: () -> Offset,
    maskSize: () -> Size,
    cornerRadiusPx: () -> Float,
    scaleX: () -> Float = { 1f },
    scaleY: () -> Float = { 1f },
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val c = center()
        val s = maskSize()
        val r = cornerRadiusPx().coerceAtMost(minOf(s.width, s.height) / 2f)
        val path = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(
                        c.x - s.width / 2f,
                        c.y - s.height / 2f,
                        c.x + s.width / 2f,
                        c.y + s.height / 2f,
                    ),
                    cornerRadius = CornerRadius(r, r),
                ),
            )
        }
        withTransform({ scale(scaleX(), scaleY(), pivot = c) }) {
            clipPath(path) {
                drawRect(color = accentColor, blendMode = BlendMode.SrcAtop)
            }
        }
    }
