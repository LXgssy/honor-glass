# honor-glass

面向荣耀设备（MagicOS 11 / Android 17）的原生流光通透（`HnVisualEffectLayout` / `Honor Glass`）Compose 组件库，以及用于真机对照的 `HonorGlassBarTest` 演示 App。

所有玻璃材质与动效走荣耀原生 SDK / 官方参数，不使用自写仿制效果。

## 模块

- `honor-glass`：可复用组件库
  - `HonorGlassBottomBar` / `HonorGlassBottomBarItem`：原生液态玻璃底栏，含拖拽弹簧、跟随胶囊、形变与阴影
  - `HonorGlassSideBar` / `HonorGlassSideBarItem`：侧边栏版本
  - `HonorGlassButton`：独立圆形玻璃按钮
  - `HonorGlassTabBar` / `HonorGlassTab`：顶部液态玻璃 Tab 栏
  - `HonorGlassSurface` / `HonorGlassBackdrop`：玻璃表面基础组件
  - `HonorGlassTheme` / `HonorGlassTokens` / `HonorGlassMotion`：尺寸、阴影、圆角与弹簧参数
- `app`：`HonorGlassBarTest` 演示 App，直接依赖 `:honor-glass`

## 构建

环境：JDK 17、Android SDK（compileSdk 37.2，buildTools 37.0.0）、Gradle 9.9.3。

```bash
./gradlew :app:assembleDebug
```

> 部分依赖版本（AGP 9.5.3、compileSdk 37.2、Miuix 0.9.5-rc06）较新，构建时请确保 Android SDK 与 Maven 依赖可访问。

## 说明

- 仅适配荣耀设备上的荣耀流光通透能力；非荣耀设备无法呈现原生材质。
- `honor-glass/src/main/assets/*.dex` 为荣耀透明明 SDK 运行所需文件，请勿删除。
- APK 使用仓库中的 `debug.keystore`（标准 debug 签名）签名。
