# We Rise DFW

> **翻译版本：** [English](README.md) · [Español](README.es.md) · [العربية](README.ar.md) · [中文](README.zh.md)

一款面向达拉斯 / 沃思堡（DFW）地区的开源 Android 应用，根据用户当前位置展示附近的**食物**、**衣物**和**庇护所**
等服务提供机构。由 **We Rise DFW**（Shane W. Watson）开发，按 MIT
许可证免费开放——见 [LICENSE](LICENSE)。

## 立项原因

DFW 地区有许多人——包括正面临住房、食品、康复或突发流离失所等困境的群体——既没有充裕的时间，也没有稳定的网络或手机来翻阅冗长的服务目录。We
Rise DFW 的目标是提供一种快速、低门槛的方式，让他们立刻看到身边可用的资源。

> **想了解如何使用本应用？** 请查看 [USER_GUIDE.zh.md](USER_GUIDE.zh.md) ——面向最终用户编写，无需技术背景。本
> README 面向开发者。

## 隐私第一

- 仅在用户点击 **搜索** 或 **在线查找更多** 时读取一次位置。
- **绝不写入磁盘**，绝不记录日志，绝不发送给 Overpass API，也不分享给任何由本应用添加的分析服务。
- 本地 Room 数据库只缓存服务提供机构的列表（以便离线使用）；用户位置不在缓存范围内。
- **在线查找更多** 使用 **固定的 DFW 边界框**（`DfwBounds`）查询 OpenStreetMap 的 Overpass API，不会将任何用户坐标发送出设备。
- 翻译通过 Google ML Kit 在设备本地完成，服务机构文本不会离开手机，街道地址保持英文原文以确保地图导航准确。请注意：Google ML Kit SDK（`com.google.mlkit:translate`）自带诊断遥测组件（`MlKitInitProvider` / `datatransport`），可能会按 [ML Kit Android 数据披露](https://developers.google.com/ml-kit/android-data-disclosure) 向 Google 发送技术诊断和使用指标（设备/应用信息、每次安装标识符、延迟、错误代码）。
- 其他对外网络请求仅来自 OpenStreetMap 地图瓦片、显式触发的 Overpass API 查询以及 ML Kit 的一次性语言模型下载。

## 功能

- 三个标签页：**食物**、**衣物**、**庇护所**
- 用户可调节搜索半径（1–25 英里）
- 信仰背景的服务提供机构标有十字图标，并可在设置中选择是否包含
- 当前营业状态：开放时显示绿点，关闭时显示红点，时间未知时显示灰点
- 点击地址 → 在默认地图应用中打开（保密庇护所隐藏导航按钮）
- 点击电话 → 在默认拨号应用中打开
- 点击网站 → 在默认浏览器中打开（校验 `http`/`https`）
- 上半屏地图，绿/红/灰大头针匹配当前选中的标签，并显示 OpenStreetMap 版权署名
- 黑红配色方案（Material 3 Dark）
- 严格限制在 DFW 都会区；超出此范围时地图会显示"超出范围"提示
- **在线查找更多** 按钮可从 OpenStreetMap 拉取额外的服务提供机构并合并到本地缓存
- **语言选择器**支持约 59 种语言，使用 Google ML Kit 在设备上翻译（默认英语）

## 技术栈

- Kotlin · AndroidX · 经典 XML 视图与 ViewBinding（刻意保留——可保持安装包小、代码易读）
- 最低 SDK 24（Android 7.0）· 目标 SDK 37 (Android 17)
- [OSMDroid](https://github.com/osmdroid/osmdroid) —— 地图渲染，无需 API 密钥
- [Room](https://developer.android.com/training/data-storage/room) —— 本地缓存数据库
- 平台 `LocationManager`（经由 `LocationManagerCompat`）—— 单次定位读取，本路径不依赖 Google Play Services
- [ML Kit Translation](https://developers.google.com/ml-kit/language/translation) —— 设备端翻译
- [Overpass API](https://overpass-api.de/) —— 免费的 OpenStreetMap 查询端点，被在线搜索按钮使用

## 构建与运行

1. 克隆仓库并在 Android Studio 中通过 `File → Open` 打开 `We-Rise-DFW` 文件夹。
2. 让 Gradle 使用内置 wrapper（Gradle 9.9.4）完成同步。首次同步会下载依赖项，可能耗时几分钟。
3. 在 Android 7.0 (API 24) 及以上的设备或模拟器上运行。已针对 Android 17 进行优化。

命令行构建（Windows 请使用 `gradlew.bat`）：

```bash
./gradlew assembleDebug          # 构建调试 APK
./gradlew testDebugUnitTest      # JVM 单元测试
./gradlew lintDebug              # Android Lint
./gradlew connectedAndroidTest   # 仪器化测试（需要设备或模拟器）
```

## 向内置列表添加更多服务

编辑 `app/src/main/java/com/riseup/werisedfw/data/SeedData.kt`。每条记录包含稳定的 `id`
、名称、分类、地址、电话、营业时间、经纬度、信仰标记、简介和网站。营业时间格式见 `util/HoursParser.kt`。检查清单见 [CONTRIBUTING.md](CONTRIBUTING.md#adding-or-updating-providers)。

## 翻译

设置界面提供语言选择器，列出 Google ML Kit 在设备上支持的约 59 种语言。默认是英语（不翻译）。

当用户首次选择非英语语言时，ML Kit 会下载对应的语言模型（仅一次，约 10–30 MB）。之后翻译完全在设备上进行。翻译结果按
`(语言, 原文)` 缓存在本地 Room 数据库中，因此每个短语只会经过 ML Kit 一次。

如果你想用其他翻译器（例如支持 ML Kit 集合之外的语言），可以实现 `i18n/Translator.kt` 中的 `Translator`
接口，并替换 `TranslatorFactory.get()` 中的构造参数。

## 在线搜索

**在线查找更多** 按钮会向 OpenStreetMap 的 [Overpass API](https://overpass-api.de/) 发起查询，搜索带有
`social_facility=food_bank | soup_kitchen | clothing_bank | shelter`（以及若干相关 amenity
标签）的节点、路径和关系（`nwr`），查询范围为 **固定的 DFW 边界框**（`DfwBounds`）。查询结果会被映射到相同的 `Service`
数据结构，并合并到本地缓存中（不会覆盖内置条目），因此会与内置列表一起出现在常规搜索结果与地图上。

Overpass API 是社区维护的免费资源。由于查询使用固定的 DFW 边界框，不会将用户坐标发送到 `overpass-api.de`，位置本身也不会保存在设备上。

## 文档

- [USER_GUIDE.zh.md](USER_GUIDE.zh.md) —— 终端用户指南（主屏幕、搜索流程、设置、隐私、故障排查）。
- [README.zh.md](README.zh.md) —— 本文档，面向开发者。
- [CONTRIBUTING.md](CONTRIBUTING.md) —— 如何反馈 bug、搭建开发环境和提交 PR。
- [SECURITY.md](SECURITY.md) —— 如何私下报告安全漏洞。
- [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) —— 社区行为准则（Contributor Covenant 2.1）。
- [LICENSE](LICENSE) —— MIT 许可证文本。

## 许可证

基于 [MIT 许可证](LICENSE) 发布。版权所有 © 2026 Shane W Watson。

你可以自由使用、复制、修改、合并、发布、分发、再许可与销售本软件，前提是保留版权与许可声明完整不变。

## 状态

这是一个个人开源项目，**按"原样"提供**，不附带任何担保，也不承诺提供后续支持、更新或缺陷修复。欢迎提交
Pull Request，但不保证会被合并。

## 致谢

- `SeedData.kt` 中的 DFW 服务提供机构都是真实存在、从事关键工作的组织，欢迎直接支持它们。
- 地图数据 © [OpenStreetMap](https://www.openstreetmap.org/copyright) 贡献者。
- 翻译模型 © Google，依据 ML Kit 条款分发。

