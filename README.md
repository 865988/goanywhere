# GoAnywhere

GoAnywhere 是一款基于现代 Android 架构（Kotlin + Jetpack Compose Material 3 + Hilt + Room + DataStore + Android 16 / 16KB 页对齐）重构的开源免 Root 位置模拟工具，保留纯免费本地能力，无任何账号登录、会员或收费模块。

## 主要功能

- **地图选点与检索**：支持普通/卫星图层切换、地点关键词联想与搜索历史、长按逆地理编码地址卡片（收藏、复制、分享、一键传送）、手动输入 BD09 / WGS84 坐标。
- **多点路线模拟与 GPX 导入导出**：在地图上依次打点生成折线，支持步行/跑步/骑行速度切换、单次/循环模式、暂停/继续/停止，以及标准 GPX 1.1 文件导入导出。
- **防分析随机位置偏移与动态微漂移**：
  - 使用 `SecureRandom` + 二维椭圆截断高斯分布（无矩形边界特征），在历史选点、地图启动/传送时全局生效；
  - 可选开启运行时动态微漂移（Ornstein-Uhlenbeck 均值回归随机游走），模拟真实 GNSS 静止微漂移、海拔/精度/卫星数波动与动态推送节拍。
- **悬浮摇杆与快捷控制**：支持圆形模拟摇杆与八方向按键切换、一键折叠为迷你浮标、悬浮小地图与悬浮历史记录快速传送，通知栏支持显示/隐藏摇杆与一键停止。
- **历史记录管理**：支持关键字过滤、置顶/取消置顶、自定义重命名、过期自动清理（自动保护置顶项）以及 JSON 备份导出与恢复。

## 技术栈

- **语言与构建**：Kotlin 2.1 + Gradle Kotlin DSL (`.kts`) + Version Catalog (`gradle/libs.versions.toml`) + JDK 17
- **目标版本**：`minSdk 27` / `compileSdk 36` / `targetSdk 36`（Android 16），全量 `arm64-v8a` 动态库 16KB 页大小对齐
- **架构与组件**：Single-Activity Jetpack Compose (Material 3) + Type-Safe Navigation + Hilt DI + Room + Preferences DataStore + Retrofit + Kotlinx Serialization + Coroutines/Flow + `LifecycleService`

## 使用准备

1. 在手机「开发者选项 → 选择模拟位置信息应用」中选择 **GoAnywhere**；
2. 授予定位、悬浮窗与通知权限；
3. 在地图选点或规划路线后启动模拟。

## 本地编译

在项目根目录创建 `local.properties`（配置自己的百度地图开放平台 Android SDK AK 与安全码）及 `keystore.properties`（签名配置）：

```properties
# local.properties
MAPS_API_KEY=你的百度地图AK
MAPS_SAFE_CODE=签名SHA1;com.wei.goanywhere
```

```bash
./gradlew testDebugUnitTest assembleRelease
```

编译产物位于 `app/build/outputs/apk/release/goanywhere.apk`。

## 许可证

GPL-3.0-only
