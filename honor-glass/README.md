# honor-glass

荣耀 MagicOS 11 原生流光通透（HnVisualEffectLayout / HnGlassEffect）Compose 组件库。
底层仍复用 `honor-glass-sdk` 的透明 SDK 与自定义 Follow/Selected/Base 材质仓库。

## 模块结构

- `HonorGlassEngine` — 动态加载 assets 中的荣耀透明明 SDK dex 并应用材质。
- `HonorGlassBackdrop` / `HonorGlassSurface` — 原生液态玻璃表面。
- `HonorGlassBottomBar` + `HonorGlassBottomBarItem` — 原生液态玻璃底栏。尺寸对齐荣耀「联系人」HwBottomNavigationView 透明样式：总高 52dp、内容高 46dp、上下/指示器内边距 3dp、item_margin_offset 6dp（选中/跟随胶囊比单个 Tab 宽 12dp）、胶囊圆角 26dp、选中指示器圆角 23dp，屏幕左右边距 18dp。
- `HonorGlassBottomBarWithAction` — 荣耀联系人风格的组合底栏：左侧 `HonorGlassBottomBar` 胶囊（weight 1）+ 12dp 间距 + 右侧 52dp `HonorGlassButton` 独立圆钮（ExpandButton 16dp 按压扩张）；外层左右 18dp 边距由调用方 modifier 控制。触摸/拖拽底栏时底栏 zIndex 抬到按钮之上，触摸/拖拽按钮时按钮在底栏之上，松手后 500ms 回落到默认层级（按钮在上，同联系人 addView 顺序）。
- `HonorGlassSideBar` + `HonorGlassSideBarItem` — 侧边栏版本（用于 AI 随心握等场景）。
- `HonorGlassButton` — 独立圆形玻璃按钮（搜索、恢复默认等），带原生按压/拖拽形变。
- `HonorGlassContainer` — 静态荣耀液态玻璃容器（默认 24dp 圆角、16dp 内边距、原生 OUTER_SHADOW，承载任意内容，子控件保持正常点击）。
- `HonorGlassCard` — 液态玻璃内容卡片（默认 24dp 圆角、16dp 内边距）；`onClick != null` 时为可点击卡片，使用原生交互玻璃（MICRO 3dp 缩放、微位移、形变、发光、松手回弹、原生外阴影跟随），内容逐帧镜像原生缩放/位移。卡片内若还有按钮/输入框请改用 `HonorGlassContainer`。
- `HonorGlassInput` — 荣耀「信息」App 页面顶部同款液态玻璃输入框（38dp 胶囊、18dp 荣耀搜索/清空图标、14sp 文字、14sp 占位符、聚焦/清空/IME 搜索）。交互与信息 App 的 `HwSearchView`（`StylableLayout` / `search_plate`）一致：`HnVisualEffectLayout` 原生交互 + `SearchViewAnimatorParamsRepo`（MICRO 3dp 按压缩放、微位移、超界形变、发光、松手弹簧回弹、原生外阴影跟随移动形变），按压反馈为原生高光/发光（官方搜索条按下只会轻微变亮，没有变暗遮罩）；拖动超过 touchSlop 后消费 move 阻止外层列表滚动，文字/图标层逐帧镜像原生缩放位移与阴影保持贴合。
- `HonorGlassTabBar` + `HonorGlassTab` — 荣耀钱包卡包页同款顶部液态玻璃分段 Tab 栏（36dp 全圆角容器、14sp 文字、按压/拖拽弹出 8dp 原生跟随胶囊并带弹簧拉扯形变）。
- `HonorGlassIcons.kt` — 荣耀官方图标字形（`HonorGlassGlyph`：Search / Close / Dialer / Contacts / Favorites，静态绘图）与底栏官方 Tab 图标（`HonorGlassTabGlyph` + `HonorGlassTabIcon`）：未选中使用官方静态向量，选中时加载从荣耀「联系人」APK 提取的官方 `AnimatedVectorDrawable` 播放选中动画（电话听筒摆动、联系人缩放/位移、收藏 Star 弹跳，带官方 20 段 pathInterpolator）。`HonorGlassInput` 的搜索/清空图标已换成官方 `honor_glyph_search` / `honor_glyph_close`。
- `HonorGlassBottomSheet` — 荣耀液态玻璃底部弹窗。弹出曲线对齐日历「默认提醒时间」的官方底部弹窗：遮罩先淡入（220ms），面板延迟 140ms 后从下方 110dp 以 scaleX 0.83 / scaleY 0.80 弹起（宽度/高度/位移分别使用荣耀弹窗 spring，带过冲回弹），关闭反向回收。原生玻璃面板按每帧真实尺寸和圆角重新布局，玻璃折射与外阴影会随形变一起拉伸回弹。12dp 左右边距 + 底部导航栏 inset、28dp 圆角、拖动把手。
- `HonorGlassMenu` + `HonorGlassMenuItem` — 荣耀液态玻璃跟随菜单（日历设置「一周开始日」同款）。动效直接取自系统框架 `HnPopupWindowOneShotAnimHelper` 的 follow-menu 弹簧组：面板中心用 WINDOW_X/Y 弹簧从锚点中心移到菜单位置；背景宽高从锚点 36dp 角块（锚点小于 36dp 时取整个锚点）用 BG_WIDTH/HEIGHT 弹簧展开（延迟 50ms）；圆角从 18dp 弹簧到 30dp；背景 alpha 用 ANCHOR critical spring，内容 alpha 用 CONTENT critical spring（延迟 50ms）。玻璃面板每帧按动画尺寸与圆角真实布局，原生折射与外阴影随弹簧拉伸回弹；关闭使用框架 exit 弹簧反向收回锚点。支持下方右对齐、空间不足翻到上方、8dp 屏幕边距；44dp 行高、20×2dp 纵向内边距、支持前置图标与 destructive 红色项。
- `HonorGlassOneShotMenu` — 荣耀 MagicOS「一镜到底」三点溢出菜单（日历主页右上角同款）：组件自绘圆形玻璃触发按钮（`buttonContent` 传三竖点等图标），点击后玻璃表面从触发按钮的精确矩形/圆形圆角（`buttonSize/2`）连续弹簧形变到菜单面板（默认右对齐触发按钮、优先顶部对齐向下展开，空间不足则底部对齐向上展开），圆角弹簧到 30dp，按钮图标淡出、菜单内容延迟 50ms 淡入；关闭时弹簧缩回触发按钮并把图标淡回，然后才显示原按钮，全程无割裂。同样使用框架的 WINDOW_X/Y、BG_WIDTH/HEIGHT、ANCHOR、CONTENT 进入/退出弹簧。
- `HonorGlassOverlayHost` — 屏内覆盖层宿主（**必须包在页面根部**）。荣耀原生玻璃只能在同窗口采样背后像素，Android Dialog/Popup 独立窗口会导致玻璃失效，因此 `HonorGlassBottomSheet` / `HonorGlassMenu` / `HonorGlassOneShotMenu` 全部通过此宿主在同一窗口内叠在页面之上渲染，实现真正的原生模糊与折射。
- `HonorGlassTheme` / `HonorGlassTokens` — 尺寸、阴影、圆角 token。
- `HonorGlassMotion` — 与测试 App 一致的弹簧与形变参数。
- `animation/`、`liquid/`、`modifier/` — 拖拽弹簧、交互高光、Miuix 液态镜头等内部实现。

## 使用

```kotlin
HonorGlassOverlayHost {          // 放在页面根部，玻璃弹窗/底部弹窗/菜单才能在同一个窗口里采样背后内容
    HonorGlassTheme {
    HonorGlassBottomBar(
        selectedIndex = selected,
        onSelected = { selected = it },
        backdrop = backdrop,
        tabsCount = tabs.size,
    ) { activate -> /* HonorGlassBottomBarItem */ }

    HonorGlassButton(onClick = {}, size = 48.dp) { /* icon */ }

    HonorGlassInput(
        value = query,
        onValueChange = { query = it },
        placeholder = "搜索信息",
    )

        HonorGlassTabBar(
            tabs = listOf(HonorGlassTab("推荐"), HonorGlassTab("关注")),
            selectedIndex = tab,
            onSelected = { tab = it },
        )

        // 官方图标：静态字形
        HonorGlassGlyph(HonorGlassGlyph.Search, tint = Color.Black, modifier = Modifier.size(24.dp))
        // 官方底栏图标：选中播放官方 AVD 动画
        HonorGlassTabIcon(HonorGlassTabGlyph.Dialer, selected = true, tint = Color.Black)

        // 玻璃底部弹窗
        HonorGlassBottomSheet(visible = showSheet, onDismissRequest = { showSheet = false }, title = "标题") {
            Text("内容")
        }

        // 玻璃菜单
        val menuAnchor = rememberHonorGlassMenuAnchorState()
        Box {
            HonorGlassButton(
                modifier = Modifier.honorGlassMenuAnchor(menuAnchor),
                onClick = { showMenu = true },
            ) { /* icon */ }
            HonorGlassMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                anchorState = menuAnchor,
                items = listOf(HonorGlassMenuItem("复制", onClick = { /* ... */ })),
            )
        }

        // 一镜到底三点菜单（组件自带圆形玻璃触发按钮）
        HonorGlassOneShotMenu(
            items = listOf(HonorGlassMenuItem("设置", onClick = { /* ... */ })),
        ) {
            // 三竖点图标
        }
    }
}
```

`app` 模块是现有 `HonorGlassBarTest` 测试 App，直接依赖 `:honor-glass`，不再包含重复的玻璃实现。
