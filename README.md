# LogameeApp (Flutter 分支)

> **声明**：本项目为 **逻辑帧（Logic Frame）** 网站的第三方非官方复刻客户端，仅用于个人学习与移动端阅读体验探索。所有课程、文章与社区内容均来自逻辑帧官网，请访问官方网站支持正版服务：[https://www.logamee.com/](https://www.logamee.com/)

本分支（`flutter`）基于 **Flutter 3 + Dart + Material 3** 实现，支持 **Android 与 iOS 双端**。

## 分支说明

| 分支 | 技术栈 | 目标平台 |
| --- | --- | --- |
| `main` | Kotlin + Jetpack Compose（原生） | Android |
| `rn-expo` | React Native + Expo + TypeScript | Android / iOS |
| `flutter`（当前） | Flutter 3 + Dart | Android / iOS |

## 功能特性

- **账号登录与访客浏览**：支持逻辑帧账号登录与持久化会话，并自动同步至 WebView；支持访客模式浏览公开教材、问答与博客。
- **教材中心**：提供「我的教材」「多模态教材」「免费教材」切换，支持顶部继续学习快捷横幅与本地缓存优先加载。
- **课程目录与沉浸阅读**：展示章节与学习进度、支持稍后阅读收藏与本课问答；阅读页自动同步登录态并优化移动端表格与代码块排版。
- **问答社区与精选博客**：支持最新/热门排序、问题详情与回复查看，以及原生 Markdown 渲染的博客阅读体验。
- **个人中心**：内置通知中心、稍后阅读列表、本地缓存清理与逻辑帧官网入口。

## 本地运行

```bash
flutter pub get
flutter analyze
flutter test
flutter run
```

## CI/CD 自动构建（Android APK & iOS IPA）

推送到 `flutter` 分支或在 GitHub Actions 手动触发 `Flutter Build (Android APK & iOS IPA)` 后，将自动产出：

1. **Android APK**：`LogameeApp-flutter-v{version}.apk`（构建于 `ubuntu-latest`）。
2. **iOS 未签名 IPA**：`LogameeApp-flutter-v{version}-ios-unsigned.ipa`（构建于 `macos-latest`，无需 Apple 开发者账号，可通过 AltStore / SideStore / Sideloadly / 爱思助手自签安装到 iPhone）。

如需构建正式签名的 iOS TestFlight / Ad-Hoc IPA，可配置 Apple 开发者证书与描述文件至 GitHub Secrets，并在 workflow 中启用签名导出。
