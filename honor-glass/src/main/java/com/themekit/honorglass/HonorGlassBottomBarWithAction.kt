package com.themekit.honorglass

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class BarActionZone { Bar, Action }

/**
 * Honor Contacts-style combined bottom navigation: a liquid-glass tab capsule on the left plus
 * the standalone circular glass action button on the right.
 *
 * Geometry mirrors Honor Contacts' HwBottomNavigationView transparency style:
 *  - the tab capsule is the calibrated 52dp capsule (46dp item + 3dp padding),
 *  - the right action is the 52dp HonorGlassButton (ExpandButton animator, 16dp press expansion),
 *  - gap between capsule and action = 12dp (`hwbottomnavigationview_right_view_margin`),
 *  - outer screen margin (18dp) and bottom inset are applied by the caller through [modifier].
 *
 * Smart layering: while the user is touching/dragging the tab capsule it is raised above the
 * action button; while touching/dragging the right button, the button stays above the capsule.
 * Default order matches Honor Contacts (right action added last, above the capsule). The active
 * side stays raised through the native spring-back and returns to the default order shortly
 * after the finger lifts.
 */
@Composable
fun HonorGlassBottomBarWithAction(
    selectedIndex: Int,
    onSelected: (index: Int) -> Unit,
    backdrop: Backdrop,
    tabsCount: Int,
    onActionClick: () -> Unit,
    actionContent: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    isBlurEnabled: Boolean = true,
    glassMode: Int = -1,
    actionGlassMode: Int = glassMode,
    accentColor: Color = MiuixTheme.colorScheme.primary,
    tabContentColor: Color = MiuixTheme.colorScheme.onSurface,
    surfaceContainer: Color = MiuixTheme.colorScheme.surfaceContainer,
    actionContentColor: Color = MiuixTheme.colorScheme.onSurface,
    actionEnabled: Boolean = true,
    actionSize: Dp = 52.dp,
    actionGap: Dp = 12.dp,
    actionFallbackColor: Int = 0x66FFFFFF,
    content: @Composable RowScope.((Int) -> Unit) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val barBounds = remember { mutableStateOf<Rect?>(null) }
    val actionBounds = remember { mutableStateOf<Rect?>(null) }
    val activeZone = remember { mutableStateOf<BarActionZone?>(null) }
    val releaseJob = remember { mutableStateOf<Job?>(null) }

    // Default order: action above capsule (Contacts adds the right view after the bar).
    // While touching the capsule -> capsule above action; while touching the action -> action above.
    val barZ = if (activeZone.value == BarActionZone.Bar) 2f else 1f
    val actionZ = if (activeZone.value == BarActionZone.Bar) 1f else 2f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var trackedId: PointerId? = null
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val id = trackedId
                        if (id == null) {
                            val down = event.changes.firstOrNull { it.pressed && !it.previousPressed }
                            if (down != null) {
                                val zone = when {
                                    barBounds.value?.contains(down.position) == true -> BarActionZone.Bar
                                    actionBounds.value?.contains(down.position) == true -> BarActionZone.Action
                                    else -> null
                                }
                                if (zone != null) {
                                    trackedId = down.id
                                    releaseJob.value?.cancel()
                                    activeZone.value = zone
                                }
                            }
                        } else {
                            val change = event.changes.firstOrNull { it.id == id }
                            if (change == null || (!change.pressed && change.previousPressed)) {
                                trackedId = null
                                val zone = activeZone.value
                                releaseJob.value?.cancel()
                                releaseJob.value = scope.launch {
                                    // Keep the active side raised while Honor's native press
                                    // expansion / spring-back is still retracting.
                                    delay(ZORDER_RELEASE_DELAY_MS)
                                    if (activeZone.value == zone) activeZone.value = null
                                }
                            }
                        }
                    }
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(actionGap),
    ) {
        HonorGlassBottomBar(
            modifier = Modifier
                .weight(1f)
                .zIndex(barZ)
                .onGloballyPositioned { barBounds.value = it.boundsInParent() },
            selectedIndex = selectedIndex,
            onSelected = onSelected,
            backdrop = backdrop,
            tabsCount = tabsCount,
            isBlurEnabled = isBlurEnabled,
            glassMode = glassMode,
            accentColor = accentColor,
            tabContentColor = tabContentColor,
            surfaceContainer = surfaceContainer,
            content = content,
        )
        HonorGlassButton(
            onClick = onActionClick,
            modifier = Modifier
                .zIndex(actionZ)
                .onGloballyPositioned { actionBounds.value = it.boundsInParent() },
            size = actionSize,
            glassMode = actionGlassMode,
            enabled = actionEnabled,
            fallbackColor = actionFallbackColor,
            contentColor = actionContentColor,
            content = actionContent,
        )
    }
}

private const val ZORDER_RELEASE_DELAY_MS = 500L
