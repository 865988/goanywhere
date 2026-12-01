# GoAnywhere

GoAnywhere 是基于开源项目 [zcshou/GoGoGo](https://github.com/zcshou/GoGoGo) 进行**全面现代化重构与功能扩展**的 Android 免 Root 位置模拟工具。项目采用 100% Kotlin + Jetpack Compose (Material 3) + Hilt + Room + DataStore 架构重写，面向 Android 16+（16KB 页大小对齐），纯本地免费使用，无任何账号登录、广告或收费模块。

- **最新自动构建 APK 下载**：[goanywhere.apk (latest)](https://github.com/865988/goanywhere/releases/download/latest/goanywhere.apk)
- **历史发布版本**：[GitHub Releases](https://github.com/865988/goanywhere/releases)

## 相比原版的主要重构与新增功能

- **全面架构现代化**：从旧版 Java + XML Activity 完整重写为 Single-Activity Jetpack Compose (Material 3)、Type-Safe Navigation、Hilt 依赖注入、Room 数据库、Preferences DataStore、Coroutines/Flow 与 `LifecycleService`，构建系统迁移至 Gradle Kotlin DSL + Version Catalog，支持 Android 16+ 与 16KB 内存页对齐。
- **地图选点与检索**：启动直达当前真实定位；支持普通/卫星图层切换、地点关键词联想与搜索历史、长按逆地理编码地址卡片（收藏、复制、分享、一键传送）、手动输入 BD09 / WGS84 坐标。
- **多点路线模拟、常用路线与 GPX**：支持地图依次标点生成折线、步行/跑步/骑行速度切换、单次/循环模式、暂停/继续/停止、常用路线本地收藏与一键加载，以及标准 GPX 1.1 导入导出。
- **防分析随机位置偏移与动态微漂移**：
  - 使用 `SecureRandom` + 二维椭圆截断高斯分布（无矩形边界特征），在选点、历史记录与启动/传送模拟时生效；
  - 可选开启运行时动态微漂移（Ornstein-Uhlenbeck 均值回归随机游走），模拟真实 GNSS 静止微漂移、海拔/精度/卫星数波动与动态推送节拍。
- **悬浮摇杆与快捷控制**：支持圆形模拟摇杆与方向按键切换、自由拖动并记忆上次位置、透明度调节（30%–100%）、一键折叠为迷你浮标、悬浮小地图与悬浮历史记录快速传送；支持下拉状态栏**快捷开关磁贴（Quick Settings Tile）**与通知栏快捷停止。
- **定时停止与权限一站式引导**：支持设置 15 / 30 / 60 / 120 分钟后自动停止模拟；设置页内置「权限与环境检查」面板，提供定位、GPS、悬浮窗、通知、忽略电池优化等一键直达入口及开发者模式分步开启引导。
- **历史记录管理与更新检查**：支持关键字过滤、置顶/取消置顶、自定义重命名、过期自动清理（自动保护置顶项）、JSON 备份导出/恢复，以及应用内一键检查 GitHub Release 新版本。

## 技术栈

- **语言与构建**：Kotlin 2.1 + Gradle Kotlin DSL (`.kts`) + Version Catalog (`gradle/libs.versions.toml`) + JDK 17
- **目标版本**：`minSdk 36` / `compileSdk 36` / `targetSdk 36`（Android 16+），全量 `arm64-v8a` 动态库 16KB 页大小对齐
- **核心组件**：Jetpack Compose (Material 3) + Type-Safe Navigation + Hilt + Room + Preferences DataStore + Kotlinx Serialization + Coroutines/Flow + `LifecycleService` + `TileService`

## 使用准备

1. 在手机「开发者选项 → 选择模拟位置信息应用」中选择 **GoAnywhere**（如未开启开发者模式，应用内会提供分步引导与「关于手机」快捷入口）；
2. 在设置页「权限与环境检查」中一键开启定位、GPS、悬浮窗、通知及忽略电池优化；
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

## 致谢与衍生说明（Acknowledgements）

- 本项目基于 [zcshou/GoGoGo](https://github.com/zcshou/GoGoGo) 衍生重构，感谢原作者开源的创意与基础资源。
- 在原项目基础上，本项目进行了核心架构重写（Java → Kotlin / Compose / Hilt / Room / DataStore）并独立新增了路线规划、常用路线、GPX、高斯随机偏移与动态漂移、快捷磁贴、定时停止、权限引导、自动检查更新等功能。

## 免责声明

本项目仅供个人学习、Android 定位相关开发与测试使用，请勿用于任何违反法律法规或破坏第三方服务规则的用途。使用本项目产生的一切后果由使用者自行承担。

## 许可证

本项目遵循原项目协议，继续以 [GNU General Public License v3.0 (GPL-3.0)](LICENSE) 开源发布。
