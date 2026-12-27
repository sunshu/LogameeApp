# LogameeApp (React Native / Expo 分支)

> **声明**：本项目为 **逻辑帧（Logic Frame）** 网站的第三方非官方复刻客户端，仅用于个人学习与移动端阅读体验探索。所有课程、文章与社区内容均来自逻辑帧官网，请访问官方网站支持正版服务：[https://www.logamee.com/](https://www.logamee.com/)

本分支（`rn-expo`）基于 **React Native + Expo (SDK 52) + TypeScript** 实现，支持 **Android 与 iOS 双端**。

## 分支说明

| 分支 | 技术栈 | 目标平台 |
| --- | --- | --- |
| `main` | Kotlin + Jetpack Compose（原生） | Android |
| `rn-expo`（当前） | React Native + Expo + TypeScript | Android / iOS |
| `flutter` | Flutter 3 + Dart | Android / iOS |

## 功能特性

- **账号登录与访客浏览**：支持逻辑帧账号登录，持久化 Token 并同步至 WebView；支持访客模式浏览公开教材、问答与博客。
- **教材中心**：涵盖「我的教材」「多模态教材」「免费教材」三个视图，支持顶部继续学习快捷入口与本地缓存优先加载。
- **课程目录与沉浸阅读**：查看章节进度、收藏稍后阅读、浏览本课问答；正文页自动同步登录态并优化移动端表格、代码块与全屏视频体验。
- **问答社区与精选博客**：支持最新/热门排序、问题详情与回复列表，以及原生 Markdown 渲染的博客正文。
- **个人中心**：整合通知中心、稍后阅读列表、本地缓存清理与官网直达入口。

## 本地运行

```bash
npm install
npm run typecheck
npx expo start
```

- **iPhone 快速预览（无需签名）**：在 App Store 安装 **Expo Go**，扫描终端二维码即可直接真机运行。
- **Android / iOS 原生构建**：

```bash
npx expo run:android
npx expo run:ios
```

## CI/CD 自动构建（Android APK & iOS IPA）

推送到 `rn-expo` 分支或在 GitHub Actions 手动触发 `RN Expo Build (Android APK & iOS IPA)` 后，将自动产出：

1. **Android APK**：`LogameeApp-rn-v{version}.apk`（构建于 `ubuntu-latest`）。
2. **iOS 未签名 IPA**：`LogameeApp-rn-v{version}-ios-unsigned.ipa`（构建于 `macos-latest`，无需 Apple 开发者账号，可通过 AltStore / SideStore / Sideloadly / 爱思助手自签安装到 iPhone）。

如需构建正式签名的 iOS TestFlight / Ad-Hoc IPA，可配置 Apple 开发者证书至 GitHub Secrets 或使用 Expo EAS Build。
