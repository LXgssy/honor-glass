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
- `HonorGlassTheme` / `HonorGlassTokens` — 尺寸、阴影、圆角 token。
- `HonorGlassMotion` — 与测试 App 一致的弹簧与形变参数。
- `animation/`、`liquid/`、`modifier/` — 拖拽弹簧、交互高光、Miuix 液态镜头等内部实现。

## 使用

```kotlin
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
}
```

`app` 模块是现有 `HonorGlassBarTest` 测试 App，直接依赖 `:honor-glass`，不再包含重复的玻璃实现。
