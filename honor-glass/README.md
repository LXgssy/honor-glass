# honor-glass

荣耀 MagicOS 11 原生流光通透（HnVisualEffectLayout / HnGlassEffect）Compose 组件库。
底层仍复用 `honor-glass-sdk` 的透明 SDK 与自定义 Follow/Selected/Base 材质仓库。

## 模块结构

- `HonorGlassEngine` — 动态加载 assets 中的荣耀透明明 SDK dex 并应用材质。
- `HonorGlassBackdrop` / `HonorGlassSurface` — 原生液态玻璃表面。
- `HonorGlassBottomBar` + `HonorGlassBottomBarItem` — 原生液态玻璃底栏。尺寸对齐荣耀「联系人」HwBottomNavigationView 透明样式：总高 52dp、内容高 46dp、上下/指示器内边距 3dp、item_margin_offset 6dp（选中/跟随胶囊比单个 Tab 宽 12dp）、胶囊圆角 26dp、选中指示器圆角 23dp，屏幕左右边距 18dp。选中/跟随指示器内的图标与文字采用 ThemeExtractor 同款单层 `SrcAtop` 遮罩内变色（`HonorGlassSelectedMask.kt`）：只绘制一层底栏内容，用离屏层在胶囊路径内把已有图标/文字像素染成 `accentColor`，不再复制第二层内容；胶囊的玻璃层位于内容层上方，因此变色图标会保留原生玻璃折射，且变色前后逐像素对齐、无重影，遮罩中心按外层 `glassScale` 反算避免边缘溢出。
- `HonorGlassBottomBarWithAction` — 荣耀联系人风格的组合底栏：左侧 `HonorGlassBottomBar` 胶囊（weight 1）+ 12dp 间距 + 右侧 52dp `HonorGlassButton` 独立圆钮（ExpandButton 16dp 按压扩张）；外层左右 18dp 边距由调用方 modifier 控制。触摸/拖拽底栏时底栏 zIndex 抬到按钮之上，触摸/拖拽按钮时按钮在底栏之上，松手后 500ms 回落到默认层级（按钮在上，同联系人 addView 顺序）。
- `HonorGlassSideBar` + `HonorGlassSideBarItem` — 侧边栏版本（用于 AI 随心握等场景）。
- `HonorGlassButton` — 独立圆形玻璃按钮（搜索、恢复默认等），带原生按压/拖拽形变。
- `HonorGlassContainer` — 静态荣耀液态玻璃容器（默认 24dp 圆角、16dp 内边距、原生 OUTER_SHADOW，承载任意内容，子控件保持正常点击）。
- `HonorGlassCard` — 液态玻璃内容卡片（默认 24dp 圆角、16dp 内边距）；`onClick != null` 时为可点击卡片，使用原生交互玻璃（MICRO 3dp 缩放、微位移、形变、发光、松手回弹、原生外阴影跟随），内容逐帧镜像原生缩放/位移。卡片内若还有按钮/输入框请改用 `HonorGlassContainer`。
- `HonorGlassInput` — 荣耀「信息」App 页面顶部同款液态玻璃输入框（38dp 胶囊、18dp 荣耀搜索/清空图标、14sp 文字、14sp 占位符、聚焦/清空/IME 搜索）。交互与信息 App 的 `HwSearchView`（`StylableLayout` / `search_plate`）一致：`HnVisualEffectLayout` 原生交互 + `SearchViewAnimatorParamsRepo`（MICRO 3dp 按压缩放、微位移、超界形变、发光、松手弹簧回弹、原生外阴影跟随移动形变），按压反馈为原生高光/发光（官方搜索条按下只会轻微变亮，没有变暗遮罩）；拖动超过 touchSlop 后消费 move 阻止外层列表滚动，文字/图标层逐帧镜像原生缩放位移与阴影保持贴合。
- `HonorGlassTabBar` + `HonorGlassTab` — 荣耀钱包卡包页同款顶部液态玻璃分段 Tab 栏（36dp 全圆角容器、14sp 文字、按压/拖拽弹出 8dp 原生跟随胶囊并带弹簧拉扯形变）。
- `HonorGlassIcons.kt` — 荣耀官方图标字形（`HonorGlassGlyph`：Search / Close / Dialer / Contacts / Favorites，静态绘图）与底栏官方 Tab 图标（`HonorGlassTabGlyph` + `HonorGlassTabIcon`）：未选中使用官方静态向量，选中时加载从荣耀「联系人」APK 提取的官方 `AnimatedVectorDrawable` 播放选中动画（电话听筒摆动、联系人缩放/位移、收藏 Star 弹跳，带官方 20 段 pathInterpolator）。`HonorGlassInput` 的搜索/清空图标已换成官方 `honor_glyph_search` / `honor_glyph_close`。
- `HonorGlassMenu` + `HonorGlassMenuItem` — 荣耀「联系人」设置 →「通话记录合并」弹窗同款菜单（`DisplayModeActivity.showMergeModeMenu` → `PopupWindow.showNormalPopup` → `HnNormalPopupWindow.showAsDropDown` 普通 dropdown 弹窗）。材质改为联系人官方 `HnNormalPopupWindow` 的 `setViewStyleWithScenes(StyleType.FROSTED_GLASS_TRANSPARENCY, SceneType.General | SceneType.Immersive)`：整块面板是原生磨砂玻璃（真实背景模糊 + 自适应霜面 + 30dp 圆角 + 原生外阴影），不再使用 `#E6F7F7F7` / `#E6404040` 实色面；`HonorGlassEngine` 使用 SDK 默认 Frosted HighGrade 材质，并将材质、内容和缩放动画合成同一层，缩放淡入淡出时不会重建 HnGlassEffect。菜单行/尺寸沿用官方参数：最小宽 200dp、自动按最宽行测量（含 18dp 前置图标 + 12dp 间距 / 20dp 尾部图标 + 12dp 间距）、左右内边距 8dp + 行内 16dp、上下 8dp、行高 44dp、标题 16sp；支持前置图标、`checked` 勾选项（如「按时间」/「按联系人」）、`trailingArrow` 右箭头、destructive 红色项与按压背景。动效采用联系人该弹窗实际走的普通 dropdown 窗口动画 `HwAnimation.DropDownDown`（`res/anim/menu_grow_fade_in.xml` / `menu_shrink_fade_out.xml`）：面板固定在最终位置（贴锚点右上展开、屏幕边距 18dp/上 32dp/下 30dp），整块磨砂玻璃材质与内容一起以面板中心为轴缩放 0.6→1、透明度 0→1，时长 250ms；进入 alpha 用 cubic-bezier(.33,0,.67,1)、scale 用 AccelerateDecelerate，退出 alpha 用 cubic-bezier(.23,1,.32,1)、scale 用 cubic_deceleration_curve(.215,.61,.355,1)。
- `HonorGlassOneShotMenu` — 荣耀「联系人」电话页右上角三点「一镜到底」菜单，按 `DialpadFragment.hookOverflowMenuButton` → `HnNormalPopupWindow` + `HnPopOneShotAnimUtils(DEFAULT)` + `HnPopupWindowOneShotAnimHelper` / `HnMenuOneshotTransMaterialUtil` 逆向重写。触发按钮与菜单面板共用同一块联系人官方 `FROSTED_GLASS_TRANSPARENCY` 原生磨砂玻璃材质，因此一镜到底形变过程没有材质断层。`ReserveType.DEFAULT` 使框架 `PopupWindow.showAsDropDown` 进入 `HnPopupWindowOneShotAnimHelper` 的 one-shot + follow 路径：面板从锚点最近角对应的 36dp 方块（以触发按钮中心为初始中心）、18dp 起始圆角出发，WINDOW_X/Y 弹簧移动中心，BG_HEIGHT 立即展开、BG_WIDTH 延迟 50ms，圆角弹簧到 30dp；背景 alpha 从 0→1 用 ANCHOR 弹簧，内容 alpha 从 0→1 用 CONTENT 弹簧并延迟 50ms，内容随面板非等比缩放；触发按钮保持可见，由逐渐长大的磨砂面板自然覆盖，不绘制额外捕获图标淡出；关闭时面板弹簧缩回 36dp 方块并淡出，重新露出触发按钮。面板默认按内容自动测宽（如 7 项带前置图标 + 一个右箭头为 222dp）、顶部与按钮顶对齐、右对齐并在空间不足时向上展开。
- `HonorGlassOverlayHost` — 屏内覆盖层宿主（**必须包在页面根部**）。`HonorGlassMenu` / `HonorGlassOneShotMenu` 通过此宿主在同一窗口内叠在页面之上渲染；覆盖层同时负责点击外部关闭和面板点击不穿透。
- `HonorGlassTheme` / `HonorGlassTokens` — 尺寸、阴影、圆角 token。
- `HonorGlassMotion` — 与测试 App 一致的弹簧与形变参数。
- `animation/`、`liquid/`、`modifier/` — 拖拽弹簧、交互高光、Miuix 液态镜头等内部实现。

## 使用

```kotlin
HonorGlassOverlayHost {          // 放在页面根部，菜单覆盖层才能在同一窗口内渲染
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

        // 官方弹窗菜单（联系人「通话记录合并」同款磨砂玻璃材质与弹簧）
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
                items = listOf(
                    HonorGlassMenuItem("按时间", checked = true, onClick = { /* ... */ }),
                    HonorGlassMenuItem("按联系人", onClick = { /* ... */ }),
                ),
            )
        }

        // 一镜到底三点菜单（组件自带 40dp 圆形按钮，联系人电话页右上角同款）
        HonorGlassOneShotMenu(
            items = listOf(
                HonorGlassMenuItem("筛选", trailingArrow = true, onClick = { /* ... */ }),
                HonorGlassMenuItem("设置", onClick = { /* ... */ }),
            ),
        ) {
            // 三竖点图标
        }
    }
}
```

`app` 模块是现有 `HonorGlassBarTest` 测试 App，直接依赖 `:honor-glass`，不再包含重复的玻璃实现。

## 工程化 / 接入（1.0.9）

### 1. dex 源码构建
- `sdk-src/repos/com/themekit/honorglasstest/`：`BaseBarGlassRepo.java`、`FollowGlassRepo.java`、`SelectedGlassRepo.java` 三个材质仓库源码。
- `sdk-src/stubs/`：编译期最小 stub（`k5.*`、`androidx.core.graphics.*`、`BaseHighGradeMaterialRepo`），只用于编译 repo dex。
- `src/main/java/androidx/core/graphics/{d0,f0,g,i,q,s}.java`：荣耀透明明 SDK dex 运行时需要的 BlendMode 兼容类（与旧 `honor-glass-sdk` AAR 一致），会打进 AAR 并由 consumer rules keep。
- Gradle 任务 `:honor-glass:buildHonorRepoDex`（`preBuild` 自动依赖）：`javac` 编译 stub + 仓库源码 → SDK `build-tools/37.0.0/d8 --min-api 33` → 生成 `build/generated/honorRepoAssets/honor_follow_repo.dex` 与 `honor_selected_repo.dex`，自动并入 AAR assets。
- `src/main/assets/honor_transparency.dex` 仍是厂商提取的底层透明明 SDK blob（无公开可编译源码）。
- 没有 `ANDROID_HOME` 时会读取 `local.properties` 的 `sdk.dir`，再回退 `~/android-sdk`。

### 2. Maven 发布 / 消费
```bash
# 发布到本地 Maven 仓库：<repo-root>/build/maven-repo
JAVA_HOME=/path/to/jdk17 ANDROID_HOME=/path/to/android-sdk \
  ./gradlew :honor-glass:publish --offline
```
- 坐标：`com.themekit:honor-glass:1.0.9`，publication 名 `release`，含 AAR + sources jar + POM/module 元数据。
- 离线环境跳过 `extractReleaseAnnotations`（缺少 lint-gradle 缓存），由 `stubHonorReleaseAnnotations` 生成空 typedefs 供 `syncReleaseLibJars` 使用；不发布 javadoc jar（避免依赖 dokka 下载）。
- 使用方：
```kotlin
// settings.gradle.kts dependencyResolutionManagement.repositories
maven { url = uri(rootProject.layout.projectDirectory.dir("maven-repo")) }
// app/build.gradle.kts
implementation("com.themekit:honor-glass:1.0.9") {
    exclude(group = "top.yukonga.miuix.kmp") // 使用方已有 Miuix 版本时
}
```
- 可选 GitHub Packages：提供 `-Pgpr.user=<owner> -Pgpr.key=<token>` 时会额外发布到 `https://maven.pkg.github.com/LXgssy/honor-glass`。

### 3. R8 / 混淆
- `honor-glass/consumer-rules.pro` 随 AAR 自动进入使用方，keep `HonorGlassEngine`、`HonorSpringDrag`、token / data 类及 public API；embedded `assets/*.dex` 在运行时由 `DexClassLoader` 加载，不受 R8 影响。
- `HonorGlassEngine` 通过反射访问 Honors SDK / repo 类，consumer rules 对 `com.hihonor.**`、`k5.**`、`u5.**` 关闭 missing-class 警告。
- 使用方 release 混淆后仍应保留 `io.github.offlineglass.hook.ModernHookEntry` 等 LSPosed 入口（属于使用方规则）。

### 4. 非荣耀设备回退
- `HonorGlassEngine.isHonorDevice()` 检查 `Build.MANUFACTURER` / `Build.BRAND` 是否包含 `HONOR`；非荣耀设备 `initialize` 直接跳过 SDK 加载，`isLoaded = false`，不再尝试读取 assets/启动 `DexClassLoader`。
- `HonorGlassBackdrop` 在 `!engine.isLoaded` 时回退 Compose 渐变玻璃：`MODE_FROSTED` / `MODE_LIQUID` 按深色/浅色主题给出不同渐变与亮边描边；`HonorGlassButton` / `HonorGlassTabBar` / `HonorGlassBottomBar` 等保留布局、点击、Compose 阴影与内容逻辑。
- `HonorSpringDrag.create` 在框架类不存在时返回 `null`，调用方弹簧形变自动回退到 Compose 近似，不会崩溃。

### 5. LSPosed 模块内使用
```kotlin
// ModernHookEntry / onModuleLoaded 时，宿主进程读不到模块 APK 的 assets
com.themekit.honorglass.HonorGlassEngine.initialize(moduleApplicationInfo?.sourceDir)
val engine = HonorGlassEngine.get(context)
val glass = engine.createLayout(radiusPx)
engine.apply(glass, HonorGlassEngine.MODE_LIQUID, radiusPx, interactive = true)
engine.setColorModeListener(glass) { dark -> /* 原生取色回调 */ }
```
`initialize` 后引擎优先从模块 APK `assets/` 读取 dex；正常 App 进程仍从 AAR 的 `context.assets` 读取。

### 6. R8 额外保留项（1.0.3）
- `androidx.dynamicanimation.animation.**` 必须保留：荣耀透明 SDK 的 asset dex 通过 `HnVisualEffectLayout.setVisualEffect` 反射使用 `FloatPropertyCompat` 等类，使用方若没有静态引用，R8 会裁掉这些类导致 `NoClassDefFoundError`，表现为动态玻璃被禁用、只剩 Compose fallback / 阴影。
- `androidx.core.graphics.{d0,f0,g,i,q,s}` 必须保留：SDK dex / 材质仓库使用的 BlendMode 兼容类。
- 两部分已写入 `consumer-rules.pro`，使用方无需重复配置；如果使用方有自定义 `proguard-rules.pro` 覆盖，需避免 `-assumenosideeffects` 或 `-dontwarn` 把它们移除。

- `HonorGlassTabBar`（1.0.4）：新增 `nonSelectableIndices`（动作槽位，如“更多”，不参与选中胶囊/拖拽吸附）与 `useDarkMaterial`（宿主深色视频场景覆盖系统浅色主题），供注入式页面（抖音顶部 Tab 栏）直接使用。

- 1.0.5：将 `forwardTouchToNativeGlass` 移出 `HonorGlassBottomBar.kt`，避免 `HonorGlassTabBar` 在 Miuix 0.9.3 使用方加载仅 0.9.5 才有的 `EdgeStroke`。

- 1.0.6：`HonorGlassBottomBar` 移除 Miuix 0.9.5 专有的 `EdgeStroke` 依赖，兼容 LiquidTab 使用的 Miuix 0.9.3 运行时。

- 1.0.7：`HonorGlassBottomBar` 的原生液态玻璃路径不再调用 Miuix 0.9.5 的 `rememberLayerBackdrop`（仅非玻璃回退路径调用），修复在 Miuix 0.9.3 使用方（LiquidTab）中的 `NoSuchMethodError`。

- 1.0.8：原生玻璃路径不再构造 `CombinedBackdrop`（其 `Backdrop.drawBackdrop` 签名在 Miuix 0.9.3/0.9.5 间不同），仅在 Miuix 回退路径使用；修复 LiquidTab 0.9.3 运行时崩溃。

- 1.0.9：`HonorGlassBottomBar` 原生玻璃路径不再构造 `InteractiveHighlight`（依赖 Miuix 0.9.5 的 `RuntimeShader_androidKt`），修复 LiquidTab 0.9.3 运行时 `NoClassDefFoundError`。
