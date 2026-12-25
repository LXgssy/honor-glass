package com.themekit.honorglass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * In-window overlay host for Honor popup menus (HonorGlassMenu / HonorGlassOneShotMenu).
 *
 * Honor's native glass (HnGlassEffect) samples the pixels behind the control inside the same
 * window. Android Dialog / Popup create separate windows, so native glass placed in them cannot
 * see the page underneath and renders almost transparent. All Honor glass overlays are therefore
 * composed as siblings above the page content inside this host, in the same window.
 *
 * Put [HonorGlassOverlayHost] at the root of your screen (wrapping the page content). It fills
 * the available size and stacks all active overlays above the content in registration order.
 */
@Stable
class HonorGlassOverlayHost {
    internal data class Entry(val id: Any, val content: @Composable () -> Unit)

    internal val entries = mutableStateListOf<Entry>()

    internal fun put(id: Any, content: @Composable () -> Unit) {
        val index = entries.indexOfFirst { it.id === id }
        if (index >= 0) {
            entries[index] = Entry(id, content)
        } else {
            entries.add(Entry(id, content))
        }
    }

    internal fun remove(id: Any) {
        entries.removeAll { it.id === id }
    }
}

val LocalHonorGlassOverlayHost = staticCompositionLocalOf<HonorGlassOverlayHost?> { null }

@Composable
fun HonorGlassOverlayHost(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val host = remember { HonorGlassOverlayHost() }
    CompositionLocalProvider(LocalHonorGlassOverlayHost provides host) {
        Box(modifier = modifier.fillMaxSize()) {
            content()
            host.entries.forEach { entry ->
                key(entry.id) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        entry.content()
                    }
                }
            }
        }
    }
}
