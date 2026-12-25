package com.themekit.honorglasstest

import android.graphics.Color as AndroidColor
import android.widget.Toast
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsControllerCompat
import top.yukonga.miuix.kmp.basic.Text
import com.themekit.honorglass.HonorGlassBottomBar
import com.themekit.honorglass.HonorGlassBottomBarItem
import com.themekit.honorglass.HonorGlassBottomBarWithAction
import com.themekit.honorglass.HonorGlassBottomSheet
import com.themekit.honorglass.HonorGlassGlyph
import com.themekit.honorglass.HonorGlassMenu
import com.themekit.honorglass.HonorGlassMenuItem
import com.themekit.honorglass.HonorGlassOneShotMenu
import com.themekit.honorglass.HonorGlassOverlayHost
import com.themekit.honorglass.rememberHonorGlassMenuAnchorState
import com.themekit.honorglass.honorGlassMenuAnchor
import com.themekit.honorglass.HonorGlassTabGlyph
import com.themekit.honorglass.HonorGlassTabIcon
import com.themekit.honorglass.R as HonorGlassR
import com.themekit.honorglass.HonorGlassButton
import com.themekit.honorglass.HonorGlassCard
import com.themekit.honorglass.HonorGlassContainer
import com.themekit.honorglass.HonorGlassEngine
import com.themekit.honorglass.HonorGlassInput
import com.themekit.honorglass.HonorGlassSideBar
import com.themekit.honorglass.HonorGlassSideBarItem
import com.themekit.honorglass.HonorGlassTab
import com.themekit.honorglass.HonorGlassTabBar
import com.themekit.honorglass.HonorGlassTheme
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ),
        )
        setContent {
            val dark = isSystemInDarkTheme()
            val controller = remember {
                ThemeController(
                    colorSchemeMode = ColorSchemeMode.MonetSystem,
                    keyColor = Color(0xFF3482FF),
                    paletteStyle = ThemePaletteStyle.TonalSpot,
                )
            }
            MiuixTheme(controller = controller) {
                val insets = WindowInsetsControllerCompat(window, window.decorView)
                insets.isAppearanceLightStatusBars = !dark
                insets.isAppearanceLightNavigationBars = !dark
                HonorGlassOverlayHost {
                    HonorGlassTestScreen()
                }
            }
        }
    }
}

private data class DemoTab(
    val label: String,
    val glyph: HonorGlassTabGlyph,
    val colors: List<Color>,
)

private val demoTabs = listOf(
    DemoTab("电话", HonorGlassTabGlyph.Dialer, listOf(Color(0xFFFF7A18), Color(0xFFFF2D7A), Color(0xFF7B3CFF))),
    DemoTab("联系人", HonorGlassTabGlyph.Contacts, listOf(Color(0xFF00C2A8), Color(0xFF0066FF), Color(0xFF4B2BFF))),
    DemoTab("收藏", HonorGlassTabGlyph.Favorites, listOf(Color(0xFFFFB300), Color(0xFFFF4D4D), Color(0xFFD500F9))),
)

private fun modeName(mode: Int): String = when (mode) {
    HonorGlassEngine.MODE_LIQUID -> "液态玻璃"
    HonorGlassEngine.MODE_FROSTED -> "磨砂玻璃"
    else -> "关闭（普通胶囊）"
}

private fun nextMode(mode: Int): Int = (mode + 1) % 3

@Composable
private fun HonorGlassTestScreen() {
    var selectedIndex by remember { mutableIntStateOf(0) }
    var glassMode by remember { mutableIntStateOf(HonorGlassEngine.MODE_LIQUID) }
    var gripEnabled by remember { mutableStateOf(false) }
    var sidebarOnRight by remember { mutableStateOf(true) }
    val context = LocalContext.current
    val engine = remember { HonorGlassEngine.get(context) }
    val grip = remember { SmartGripController(context) }
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    val listState = rememberLazyListState()
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (navInset != 0.dp) 8.dp + navInset else 28.dp
    val density = LocalDensity.current

    DisposableEffect(gripEnabled) {
        if (gripEnabled) grip.start() else grip.stop()
        onDispose { grip.stop() }
    }

    // 哪只手握持就把侧边栏移到哪边；双手/未握持保持上一次的单手握持侧（默认右侧）。
    LaunchedEffect(gripEnabled, grip.gripCode) {
        if (gripEnabled) {
            when (grip.gripCode) {
                1 -> sidebarOnRight = false
                2 -> sidebarOnRight = true
            }
        }
    }

    val barShiftDp = if (gripEnabled) when (grip.gripCode) {
        1 -> -16
        2 -> 16
        3 -> 0
        else -> 0
    } else 0

    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val sideOffset by animateDpAsState(
        targetValue = if (gripEnabled && sidebarOnRight) {
            (screenWidthDp - 72 - 24).coerceAtLeast(0).dp
        } else 0.dp,
        label = "sideBarOffset",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(pageBackdrop),
        ) {
            HonorDemoPage(
                tabIndex = selectedIndex,
                listState = listState,
                bottomPadding = bottomPadding,
                glassMode = glassMode,
                onCycleGlass = { glassMode = nextMode(glassMode) },
                gripEnabled = gripEnabled,
                sidebarOnRight = sidebarOnRight,
                onToggleGrip = { gripEnabled = !gripEnabled },
                engine = engine,
                grip = grip,
            )
        }

        // AI 随心握：悬浮“握”指示球，跟随握持手移动（仅开启 AI 随心握时显示）
        if (gripEnabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 28.dp, bottom = bottomPadding + 84.dp)
                    .size(52.dp)
                    .graphicsLayer {
                        // 仅做视觉指示：左手往左、右手靠右、双手居中
                        translationX = when (grip.gripCode) {
                            1 -> -with(density) { 240.dp.toPx() }
                            2 -> 0f
                            3 -> -with(density) { 140.dp.toPx() }
                            else -> 0f
                        }
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF00C6FF), Color(0xFF0072FF))),
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "握", color = Color.White, fontSize = 18.sp)
            }
        }

        if (gripEnabled) {
            // AI 随心握开启：底栏切换为侧边栏，并跟随握持手滑到左侧或右侧。
            HonorGlassSideBar(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = 12.dp + sideOffset, y = 120.dp),
                selectedIndex = selectedIndex,
                onSelected = { selectedIndex = it },
                tabsCount = demoTabs.size,
                glassMode = glassMode,
            ) { activateTab ->
                demoTabs.forEachIndexed { index, tab ->
                    HonorGlassSideBarItem(
                        selected = selectedIndex == index,
                        onClick = { activateTab(index) },
                        index = index,
                    ) {
                        HonorGlassTabIcon(
    glyph = tab.glyph,
    selected = selectedIndex == index,
    tint = LocalContentColor.current,
    size = 24.dp,
)
                        Text(text = tab.label, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1)
                    }
                }
            }
        } else {
            // 原来的单独底栏，放在组合控件上方（垂直位置上方，不是 z 轴层级上方）
            HonorGlassBottomBar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 18.dp, end = 18.dp, bottom = bottomPadding + 64.dp)
                    .fillMaxWidth(),
                selectedIndex = selectedIndex,
                onSelected = { selectedIndex = it },
                backdrop = pageBackdrop,
                tabsCount = demoTabs.size,
                isBlurEnabled = isRuntimeShaderSupported(),
                glassMode = glassMode,
            ) { activateTab ->
                demoTabs.forEachIndexed { index, tab ->
                    HonorGlassBottomBarItem(
                        selected = selectedIndex == index,
                        onClick = { activateTab(index) },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp),
                        index = index,
                    ) {
                        HonorGlassTabIcon(
    glyph = tab.glyph,
    selected = selectedIndex == index,
    tint = LocalContentColor.current,
    size = 24.dp,
)
                        Text(text = tab.label, fontSize = 9.sp, lineHeight = 12.sp, maxLines = 1)
                    }
                }
            }
            HonorGlassBottomBarWithAction(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 18.dp, end = 18.dp, bottom = bottomPadding)
                    .fillMaxWidth()
                    .graphicsLayer { translationX = with(density) { barShiftDp.dp.toPx() } },
                selectedIndex = selectedIndex,
                onSelected = { selectedIndex = it },
                backdrop = pageBackdrop,
                tabsCount = demoTabs.size,
                onActionClick = { Toast.makeText(context, "右侧搜索按钮", Toast.LENGTH_SHORT).show() },
                actionContent = {
                    Image(
                        painter = painterResource(HonorGlassR.drawable.honor_glyph_search),
                        contentDescription = "搜索",
                        modifier = Modifier.size(24.dp),
                        colorFilter = ColorFilter.tint(LocalContentColor.current),
                    )
                },
                isBlurEnabled = isRuntimeShaderSupported(),
                glassMode = glassMode,
            ) { activateTab ->
                demoTabs.forEachIndexed { index, tab ->
                    HonorGlassBottomBarItem(
                        selected = selectedIndex == index,
                        onClick = { activateTab(index) },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp),
                        index = index,
                    ) {
                        HonorGlassTabIcon(
    glyph = tab.glyph,
    selected = selectedIndex == index,
    tint = LocalContentColor.current,
    size = 24.dp,
)
                        Text(text = tab.label, fontSize = 9.sp, lineHeight = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun HonorDemoPage(
    tabIndex: Int,
    listState: androidx.compose.foundation.lazy.LazyListState,
    bottomPadding: androidx.compose.ui.unit.Dp,
    glassMode: Int,
    onCycleGlass: () -> Unit,
    gripEnabled: Boolean,
    sidebarOnRight: Boolean,
    onToggleGrip: () -> Unit,
    engine: HonorGlassEngine,
    grip: SmartGripController,
) {
    val tab = demoTabs[tabIndex]
    val cs = MiuixTheme.colorScheme
    var sampleTab by remember { mutableIntStateOf(0) }
    var sampleQuery by remember { mutableStateOf("") }
    var sampleCardClicks by remember { mutableIntStateOf(0) }
    var showGlassSheet by remember { mutableStateOf(false) }
    var showGlassMenu by remember { mutableStateOf(false) }
    var overlayAction by remember { mutableStateOf("") }
    val glassMenuAnchor = rememberHonorGlassMenuAnchorState()

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding + if (gripEnabled) 110.dp else 180.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(tab.colors))
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
            ) {
                Text(text = "荣耀原生液态玻璃底栏", color = Color.White, fontSize = 26.sp, lineHeight = 32.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "当前页面：${tab.label} · 第 ${tabIndex + 1} / ${demoTabs.size} 页",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 14.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "底栏使用荣耀通透 SDK，自写液态玻璃已替换为系统原生材质。上下滑动页面，让彩色卡片从胶囊下方穿过。",
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
        }

        // 荣耀通透 + AI 随心握 状态面板
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(cs.surface)
                    .padding(16.dp),
            ) {
                Text(
                    text = "荣耀通透 SDK：" + if (engine.isLoaded) "已加载" else "未加载",
                    color = cs.onSurface,
                    fontSize = 15.sp,
                )
                Text(
                    text = "当前材质：${modeName(glassMode)}" +
                        if (engine.lastError.isNotEmpty()) " · ${engine.lastError}" else "",
                    color = if (engine.lastError.isEmpty()) cs.onSurface else Color(0xFFD32F2F),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x334482FF))
                        .clickable { onCycleGlass() }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(text = "切换材质：液态 / 磨砂 / 关闭", color = cs.onSurface, fontSize = 13.sp)
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x144482FF))
                        .clickable { onToggleGrip() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(text = "AI 随心握", color = cs.onSurface, fontSize = 14.sp)
                        Text(
                            text = if (gripEnabled) {
                                "已开启 · 底栏为${if (sidebarOnRight) "右侧" else "左侧"}边栏，跟随握持手切换"
                            } else {
                                "已关闭 · 底栏停靠在底部"
                            },
                            color = cs.onSurface.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .width(46.dp)
                            .height(26.dp)
                            .clip(CircleShape)
                            .background(
                                if (gripEnabled) Color(0xFF3482FF) else Color(0x33777777)
                            ),
                        contentAlignment = if (gripEnabled) Alignment.CenterEnd else Alignment.CenterStart,
                    ) {
                        Box(
                            Modifier
                                .padding(3.dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "AI 随心握支持状态：${grip.supportLabel()}",
                    color = cs.onSurface,
                    fontSize = 15.sp,
                )
                Text(
                    text = "监听：" + if (grip.registered) "已注册" else "未注册" +
                        if (grip.error.isNotEmpty()) " · ${grip.error}" else "",
                    color = if (grip.error.isEmpty()) cs.onSurface else Color(0xFFD32F2F),
                    fontSize = 13.sp,
                )
                Text(
                    text = "当前握姿：${grip.gripLabel()}  ·  len=${grip.eventLength}",
                    color = cs.onSurface,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                Text(
                    text = "原始值：" + grip.valuesPreview.ifEmpty { "暂无" },
                    color = cs.onSurface.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
                if (grip.events.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    grip.events.forEach { e ->
                        Text(text = "· $e", color = cs.onSurface.copy(alpha = 0.7f), fontSize = 11.sp, lineHeight = 15.sp)
                    }
                } else {
                    Text(text = "等待握姿回调…", color = cs.onSurface.copy(alpha = 0.6f), fontSize = 12.sp)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x33FF8F00))
                        .clickable { grip.stop(); grip.start() }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(text = "重新检测随心握", color = cs.onSurface, fontSize = 13.sp)
                }

                Spacer(Modifier.height(16.dp))
                Text(text = "组件库 · 顶部 Tab / 独立玻璃按钮", color = cs.onSurface, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HonorGlassTabBar(
                        modifier = Modifier.weight(1f),
                        tabs = listOf(
                            HonorGlassTab("推荐"),
                            HonorGlassTab("关注"),
                            HonorGlassTab("直播"),
                        ),
                        selectedIndex = sampleTab,
                        onSelected = { sampleTab = it },
                        glassMode = glassMode,
                    )
                    HonorGlassButton(
                        onClick = {},
                        size = 44.dp,
                        glassMode = glassMode,
                    ) {
                        Image(
                            painter = painterResource(HonorGlassR.drawable.honor_glyph_search),
                            contentDescription = "搜索",
                            modifier = Modifier.size(20.dp),
                            colorFilter = ColorFilter.tint(LocalContentColor.current),
                        )
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "组件库 · 信息同款顶部玻璃输入框",
                    color = cs.onSurface,
                    fontSize = 14.sp,
                )
                Spacer(Modifier.height(8.dp))
                HonorGlassInput(
                    value = sampleQuery,
                    onValueChange = { sampleQuery = it },
                    placeholder = "搜索信息",
                    glassMode = glassMode,
                )
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "组件库 · 玻璃容器 / 卡片",
                    color = cs.onSurface,
                    fontSize = 14.sp,
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFFFF9A8B), Color(0xFFFFCF86), Color(0xFF9BE15D),
                                    Color(0xFF6DD5FA), Color(0xFFB39DFF),
                                )
                            )
                        )
                        .padding(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        HonorGlassContainer(
                            modifier = Modifier.fillMaxWidth(),
                            glassMode = glassMode,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Image(
                                    painter = painterResource(HonorGlassR.drawable.honor_tab_dialer_unselected),
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    colorFilter = ColorFilter.tint(LocalContentColor.current),
                                )
                                Column {
                                    Text(text = "HonorGlassContainer", fontSize = 15.sp)
                                    Text(
                                        text = "静态玻璃容器 · 可承载任意内容",
                                        fontSize = 12.sp,
                                        color = LocalContentColor.current.copy(alpha = 0.65f),
                                    )
                                }
                            }
                        }
                        HonorGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { sampleCardClicks++ },
                            glassMode = glassMode,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Image(
                                    painter = painterResource(HonorGlassR.drawable.honor_tab_favorites_unselected),
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    colorFilter = ColorFilter.tint(LocalContentColor.current),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = "HonorGlassCard", fontSize = 15.sp)
                                    Text(
                                        text = "可点击玻璃卡片 · 已点击 $sampleCardClicks 次",
                                        fontSize = 12.sp,
                                        color = LocalContentColor.current.copy(alpha = 0.65f),
                                    )
                                }
                                Text(
                                    text = "›",
                                    fontSize = 22.sp,
                                    color = LocalContentColor.current.copy(alpha = 0.5f),
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "组件库 · 底部弹窗 / 玻璃菜单 / 三点一镜到底菜单",
                    color = cs.onSurface,
                    fontSize = 14.sp,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DemoOverlayTrigger("底部弹窗") { showGlassSheet = true }
                    Spacer(Modifier.weight(1f))
                    Box {
                        DemoOverlayTrigger(
                            text = "玻璃菜单",
                            modifier = Modifier.honorGlassMenuAnchor(glassMenuAnchor),
                        ) { showGlassMenu = true }
                        HonorGlassMenu(
                            expanded = showGlassMenu,
                            onDismissRequest = { showGlassMenu = false },
                            anchorState = glassMenuAnchor,
                            glassMode = glassMode,
                            items = listOf(
                                HonorGlassMenuItem(
                                    text = "复制",
                                    onClick = { overlayAction = "菜单：复制" },
                                    leadingIcon = {
                                        HonorGlassGlyph(
                                            glyph = HonorGlassGlyph.Search,
                                            tint = cs.onSurface,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                ),
                                HonorGlassMenuItem(
                                    text = "收藏",
                                    onClick = { overlayAction = "菜单：收藏" },
                                    leadingIcon = {
                                        HonorGlassGlyph(
                                            glyph = HonorGlassGlyph.Favorites,
                                            tint = cs.onSurface,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                ),
                                HonorGlassMenuItem(
                                    text = "删除",
                                    onClick = { overlayAction = "菜单：删除" },
                                    destructive = true,
                                ),
                            ),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "三点一镜到底菜单 · 日历主页右上角",
                        color = cs.onSurface.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                    )
                    HonorGlassOneShotMenu(
                        glassMode = glassMode,
                        items = listOf(
                            HonorGlassMenuItem(
                                text = "跳转到指定日期",
                                onClick = { overlayAction = "三点菜单：跳转到指定日期" },
                                leadingIcon = {
                                    HonorGlassGlyph(
                                        glyph = HonorGlassGlyph.Search,
                                        tint = cs.onSurface,
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                            ),
                            HonorGlassMenuItem(
                                text = "课程表",
                                onClick = { overlayAction = "三点菜单：课程表" },
                                leadingIcon = {
                                    HonorGlassGlyph(
                                        glyph = HonorGlassGlyph.Contacts,
                                        tint = cs.onSurface,
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                            ),
                            HonorGlassMenuItem(
                                text = "账户管理",
                                onClick = { overlayAction = "三点菜单：账户管理" },
                                leadingIcon = {
                                    HonorGlassGlyph(
                                        glyph = HonorGlassGlyph.Dialer,
                                        tint = cs.onSurface,
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                            ),
                            HonorGlassMenuItem(
                                text = "订阅管理",
                                onClick = { overlayAction = "三点菜单：订阅管理" },
                                leadingIcon = {
                                    HonorGlassGlyph(
                                        glyph = HonorGlassGlyph.Favorites,
                                        tint = cs.onSurface,
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                            ),
                            HonorGlassMenuItem(
                                text = "筛选",
                                onClick = { overlayAction = "三点菜单：筛选" },
                                leadingIcon = {
                                    HonorGlassGlyph(
                                        glyph = HonorGlassGlyph.Search,
                                        tint = cs.onSurface,
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                            ),
                            HonorGlassMenuItem(
                                text = "打印",
                                onClick = { overlayAction = "三点菜单：打印" },
                                leadingIcon = {
                                    HonorGlassGlyph(
                                        glyph = HonorGlassGlyph.Close,
                                        tint = cs.onSurface,
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                            ),
                            HonorGlassMenuItem(
                                text = "设置",
                                onClick = { overlayAction = "三点菜单：设置" },
                                leadingIcon = {
                                    HonorGlassGlyph(
                                        glyph = HonorGlassGlyph.Contacts,
                                        tint = cs.onSurface,
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                            ),
                        ),
                    ) {
                        ThreeDotsGlyph(tint = LocalContentColor.current)
                    }
                }
                if (overlayAction.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "上次操作：$overlayAction",
                        color = cs.onSurface.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                    )
                }
            }
            HonorGlassBottomSheet(
                visible = showGlassSheet,
                onDismissRequest = { showGlassSheet = false },
                title = "荣耀液态玻璃底部弹窗",
                glassMode = glassMode,
            ) {
                Text(
                    text = "HonorGlassBottomSheet 从底部弹出，复用 HonorGlassContainer 的原生材质、圆角与阴影。",
                    color = LocalContentColor.current.copy(alpha = 0.72f),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DemoOverlayTrigger("关闭", Modifier.weight(1f)) { showGlassSheet = false }
                    DemoOverlayTrigger("确定", Modifier.weight(1f)) {
                        overlayAction = "底部弹窗：确定"
                        showGlassSheet = false
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(22.dp)),
            ) {
                listOf(
                    Color(0xFFFF3B30), Color(0xFFFF9500), Color(0xFFFFCC00), Color(0xFF34C759),
                    Color(0xFF00C7BE), Color(0xFF007AFF), Color(0xFFAF52DE), Color(0xFFFF2D55),
                ).forEach { color ->
                    Box(modifier = Modifier.weight(1f).height(54.dp).background(color))
                }
            }
        }

        items(24) { i -> DemoRow(index = i, tabColor = tab.colors[i % tab.colors.size]) }

        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp),
            ) {
                Text(text = "HONOR GLASS", color = cs.onBackground, fontSize = 40.sp, lineHeight = 44.sp)
                Text(
                    text = "0123456789 · 原生模糊 / 折射",
                    color = cs.onBackground.copy(alpha = 0.8f),
                    fontSize = 20.sp,
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.fillMaxWidth().height(40.dp).background(Color.Black, RoundedCornerShape(8.dp)),
                ) {
                    Text(
                        text = "黑色色块看高光与边缘",
                        color = Color.White,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        }
    }
}


@Composable
private fun ThreeDotsGlyph(tint: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        repeat(3) {
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(tint),
            )
        }
    }
}

@Composable
private fun DemoOverlayTrigger(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.13f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = MiuixTheme.colorScheme.primary, fontSize = 13.sp)
    }
}

@Composable
private fun DemoRow(index: Int, tabColor: Color) {
    val cs = MiuixTheme.colorScheme
    val emoji = when (index % 4) { 0 -> "●"; 1 -> "◆"; 2 -> "▲"; else -> "■" }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(cs.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(tabColor, tabColor.copy(alpha = 0.55f)))),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = emoji, color = Color.White, fontSize = 20.sp)
        }
        Column(Modifier.weight(1f)) {
            Text(text = "玻璃测试条目 ${index + 1}", color = cs.onSurface, fontSize = 16.sp, lineHeight = 21.sp)
            Text(
                text = "彩色内容会从浮动胶囊下方经过，观察荣耀原生材质的模糊与折射",
                color = cs.onSurface.copy(alpha = 0.68f),
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
        }
    }
}
