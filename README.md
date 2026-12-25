# LogameeApp (Android 原生版 · Kotlin + Jetpack Compose)

逻辑帧（[logamee.com](https://www.logamee.com/)）轻量 Android 客户端，采用 **Kotlin + Jetpack Compose + Material 3** 实现。

## 📱 扫码下载最新版 APK

![扫码下载最新版 APK](https://api.qrserver.com/v1/create-qr-code/?size=220x220&data=https://github.com/sunshu/LogameeApp/releases/latest/download/LogameeApp-release.apk)

- **最新版直链**：[LogameeApp-release.apk](https://github.com/sunshu/LogameeApp/releases/latest/download/LogameeApp-release.apk)
- **历史版本**：[GitHub Releases](https://github.com/sunshu/LogameeApp/releases)

## 功能概览

- **账号登录与本地会话**：对接 `POST /api/v1/auth/login`，使用 DataStore 持久化 JWT Token，支持免登录先逛逛。
- **教材模块**：
  - **我的教材**（`GET /course-enrollments/my-courses`）：展示已购/已学课程进度与「继续学习」快捷入口。
  - **多模态教材 / 免费教材**（`GET /courses/public`）：浏览全部公开与免费数字教材。
- **课程目录页**（对齐 `/course-intermediate/{courseId}`）：
  - 展示课程头图、学习进度条、「上次读到 / 继续学习」卡片；
  - 折叠式章节目录（含已完成打勾、字数/时长、视频/习题标签）与本课程答疑 Tab。
- **沉浸式教材阅读器（WebView 混排）**：
  - 自动在 `https://www.logamee.com` 域下注入 `localStorage.auth_token` 复用登录态；
  - 完整兼容原站 AES-256-GCM 加密会话、Typora 锦绣排版、代码高亮、KaTeX 公式、点击加载 VOD 视频（含全屏播放）、划线印记与学习位置同步。
- **问答社区 & 博客（纯原生渲染）**：
  - 问答列表（最新/热门）、问答详情与回复（自动解析 `<<<LF_QA_FIELDS_SEP_v1>>>` 结构化字段）；
  - 博客列表与原生 Markdown 正文阅读（支持标题、图文、代码块、引用、列表）。
- **个人中心**：用户信息展示、消息通知中心入口与退出登录。

## 本地构建

- 环境要求：Android Studio Ladybug+ / JDK 17+ / Android SDK 35
- 命令行打包 Debug APK：

```bash
./gradlew assembleDebug
```

产物路径：`app/build/outputs/apk/debug/app-debug.apk`

## CI/CD 自动打包（GitHub Actions）

仓库已配置 [.github/workflows/android-build.yml](.github/workflows/android-build.yml) 及签名 Secrets（`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`）：

- **每次推送 `main` 或手动触发（Actions → Run workflow）**：自动构建并上传正式签名的 `LogameeApp-release-<run_number>.apk`（在对应 Actions Run 页面底部 **Artifacts** 处直接下载安装）。
- **外部 PR（无 Secrets 权限时）**：自动回退为构建 Debug APK 验证编译。
- **推送版本标签（如 `git tag v0.1.0 && git push origin v0.1.0`）**：自动创建 GitHub Release 并附带正式签名 Release APK。

