package com.themekit.honorglass

import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.Animatable
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat

/** Official Honor MagicOS icon glyphs extracted from Honor Contacts (HnIconVectorDrawable). */
enum class HonorGlassGlyph {
    Search, Close, Dialer, Contacts, Favorites
}

/** Honor Contacts' official bottom tab glyphs (each has a selected AnimatedVectorDrawable). */
enum class HonorGlassTabGlyph {
    Dialer, Contacts, Favorites
}

@Composable
fun HonorGlassGlyph(
    glyph: HonorGlassGlyph,
    tint: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val res = when (glyph) {
        HonorGlassGlyph.Search -> R.drawable.honor_glyph_search
        HonorGlassGlyph.Close -> R.drawable.honor_glyph_close
        HonorGlassGlyph.Dialer -> R.drawable.honor_tab_dialer_unselected
        HonorGlassGlyph.Contacts -> R.drawable.honor_tab_contacts_unselected
        HonorGlassGlyph.Favorites -> R.drawable.honor_tab_favorites_unselected
    }
    Image(
        painter = painterResource(res),
        contentDescription = contentDescription,
        modifier = modifier,
        colorFilter = ColorFilter.tint(tint),
        contentScale = ContentScale.Fit,
    )
}

private fun selectedTabRes(glyph: HonorGlassTabGlyph): Int = when (glyph) {
    HonorGlassTabGlyph.Dialer -> R.drawable.honor_tab_dialer_selected_animated
    HonorGlassTabGlyph.Contacts -> R.drawable.honor_tab_contacts_selected_animated
    HonorGlassTabGlyph.Favorites -> R.drawable.honor_tab_favorites_selected_animated
}

private fun unselectedTabRes(glyph: HonorGlassTabGlyph): Int = when (glyph) {
    HonorGlassTabGlyph.Dialer -> R.drawable.honor_tab_dialer_unselected
    HonorGlassTabGlyph.Contacts -> R.drawable.honor_tab_contacts_unselected
    HonorGlassTabGlyph.Favorites -> R.drawable.honor_tab_favorites_unselected
}

/**
 * Official Honor bottom navigation tab icon.
 *
 * - unselected: static Honor unselected vector
 * - selected: Honor's original AnimatedVectorDrawable (tab_dialer / tab_list / tab_fav) and the
 *   official select animation is started when the tab becomes selected (phone wobble rotation,
 *   contacts bounce scale, favorites bounce scale)
 * - one uniform tint is applied with a SRC_IN color filter, so the same glyph follows the
 *   component's content / accent color in light & dark themes.
 */
@Composable
fun HonorGlassTabIcon(
    glyph: HonorGlassTabGlyph,
    selected: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
) {
    AndroidView(
        modifier = modifier
            .alpha(1f)
            .size(size),
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                setAdjustViewBounds(false)
            }
        },
        update = { view ->
            val res = if (selected) selectedTabRes(glyph) else unselectedTabRes(glyph)
            if (view.tag != res) {
                (view.drawable as? Animatable)?.stop()
                view.tag = res
                val drawable = ResourcesCompat.getDrawable(view.resources, res, view.context.theme)
                view.setImageDrawable(drawable)
                if (selected) (drawable as? Animatable)?.start()
            }
            view.colorFilter = PorterDuffColorFilter(tint.toArgbInt(), PorterDuff.Mode.SRC_IN)
        },
    )
}

private fun Color.toArgbInt(): Int = android.graphics.Color.argb(
    (alpha * 255f + 0.5f).toInt(),
    (red * 255f + 0.5f).toInt(),
    (green * 255f + 0.5f).toInt(),
    (blue * 255f + 0.5f).toInt(),
)
