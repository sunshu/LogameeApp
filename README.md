<div align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_logamee_logo.png" alt="逻辑帧 Logo" width="88" />
  <h1>逻辑帧 · LogameeApp</h1>
  <p>
    <strong><a href="https://www.logamee.com/">逻辑帧 Logic Frame</a></strong> 非官方 Android 原生复刻客户端<br />
    基于 <b>Kotlin + Jetpack Compose + Material 3</b> 构建，专为移动端沉浸式阅读与离线听书而做
  </p>

  <p>
    <a href="https://github.com/sunshu/LogameeApp/releases/latest">
      <img src="https://img.shields.io/github/v/release/sunshu/LogameeApp?style=flat-square&color=264783&label=Latest%20Release" alt="Latest Release" />
    </a>
    <a href="https://github.com/sunshu/LogameeApp/actions/workflows/android-build.yml">
      <img src="https://img.shields.io/github/actions/workflow/status/sunshu/LogameeApp/android-build.yml?style=flat-square&label=Android%20CI" alt="Android CI" />
    </a>
    <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.0" />
    <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  </p>
</div>

> **声明**：本项目为面向 **逻辑帧（Logic Frame）** 的**非官方第三方复刻客户端**，仅用于个人学习与提升移动端阅读体验，与官方无隶属关系。所有教材、问答、博客及商标版权均归属逻辑帧官方所有。
>
> **逻辑帧官方网站**：https://www.logamee.com/

---

## 扫码下载体验

<table>
  <tr>
    <td align="center" width="210">
      <img src="https://api.qrserver.com/v1/create-qr-code/?size=180x180&data=https://github.com/sunshu/LogameeApp/releases/latest" alt="扫码下载最新版 APK" width="168" />
    </td>
    <td>
      <h3>获取最新版正式签名 APK</h3>
      <ul>
        <li><b>最新版本页</b>：<a href="https://github.com/sunshu/LogameeApp/releases/latest">GitHub Latest Release</a>（产物自带版本号，如 <code>LogameeApp-v0.0.19-release.apk</code>）</li>
        <li><b>历史版本</b>：<a href="https://github.com/sunshu/LogameeApp/releases">全部 Releases 归档</a></li>
        <li><b>覆盖安装与在线升级</b>：所有正式版均使用同一签名密钥构建，支持在 App 内直接检测更新、下载安装，也可直接切换体验 Flutter / RN Expo 版本。</li>
      </ul>
    </td>
  </tr>
</table>

---

## 多技术栈分支

本仓库维护三种技术栈实现分支，核心功能与视觉风格保持对齐，满足 Android 原生体验与 Android / iOS 跨平台需求：

| 分支 | 技术栈 | 支持平台 | 构建产物（GitHub Actions） |
| :--- | :--- | :--- | :--- |
| [`main`](https://github.com/sunshu/LogameeApp/tree/main)（当前） | Kotlin + Jetpack Compose（原生） | Android | 正式签名 Release APK（含 Releases 自动发版） |
| [`rn-expo`](https://github.com/sunshu/LogameeApp/tree/rn-expo) | React Native + Expo SDK 52 + TypeScript | Android / iOS | Android APK + iOS 未签名 IPA（另支持 Expo Go 扫码真机运行） |
| [`flutter`](https://github.com/sunshu/LogameeApp/tree/flutter) | Flutter 3 + Dart + Material 3 | Android / iOS | Android APK + iOS 未签名 IPA |

> **iOS 安装说明**：`rn-expo` 与 `flutter` 分支均已配置基于 GitHub Actions `macos-latest` 的云端自动构建，无需 Apple 开发者账号即可产出未签名 `.ipa`（可在 [Releases](https://github.com/sunshu/LogameeApp/releases) 或 [Actions 页面](https://github.com/sunshu/LogameeApp/actions) 下载后使用 AltStore / SideStore / Sideloadly / 爱思助手自签安装到 iPhone）；若拥有 Apple 开发者账号，配置证书与描述文件后即可构建正式签名包。

---

## 核心特性

| 模块 | 说明 |
| :--- | :--- |
| **教材与学习进度** | 支持「我的教材 / 多模态教材 / 免费教材」切换，展示学习进度条、上次阅读锚点与「最近学习」一键继续入口 |
| **课程目录页** | 章节折叠手风琴、每章完成度统计、小节字数/时长与「视频 / 习题 / 试读」标签、课程答疑 Tab |
| **沉浸式正文阅读** | WebView 无缝复用登录态，支持多模态教材正文、数学公式、代码高亮、交互课件、横向滚动表格与横屏全屏视频播放 |
| **离线拟人听书（TTS）** | 支持课程正文、离线教材与博客一键听书；支持在「我的 → 听书语音设置」中应用内下载 **Sherpa-ONNX** 离线中文多说话人神经语音包（约 30 MB，6 组男女主播，断网免费）并自动以系统 TTS 兜底；支持拖动进度条、页面跟随滚动高亮、倍速、定时关闭、后台通知栏控制与非阅读页固定按钮一键返回原文 |
| **图片手势查看与保存** | 课程正文与原生 Markdown 中的图片均支持全屏双指缩放、拖拽浏览、双击放大与一键保存至手机相册 |
| **离线下载与稍后阅读** | 支持在课程目录按节或整章缓存图文教材，断网秒开离线阅读；支持将博客与问答加入「稍后阅读」书架 |
| **问答与博客（原生）** | 问答社区支持最新 / 热门排序、下拉无限分页加载与讲师回复展示；博客内置自研轻量 Compose Markdown 阅读器 |
| **应用内更新与版本切换** | 启动自动检查更新并支持忽略版本，在「我的」页可随时切换下载原生版 / Flutter 版 / RN Expo 版，支持自建 Cloudflare Worker 加速与 GitHub 直连回退 |
| **四层缓存与会话保护** | SWR 内存+磁盘接口缓存 + OkHttp 30 MB HTTP 缓存 + Coil 80 MB 图片/SVG 缓存 + WebView 静态资源缓存；全局 401 失效弹窗提示重登且保留本地离线教材；个人中心隐藏真实账号昵称，展示可点击切换的励志语录 |

---

## 应用截图

<div align="center">
  <table>
    <tr>
      <td align="center">
        <img src="docs/screenshots/01-login.jpg" width="190" alt="登录页" /><br />
        <sub><b>登录页</b></sub>
      </td>
      <td align="center">
        <img src="docs/screenshots/02-my-courses.jpg" width="190" alt="我的教材" /><br />
        <sub><b>我的教材与进度</b></sub>
      </td>
      <td align="center">
        <img src="docs/screenshots/03-courses.jpg" width="190" alt="多模态教材" /><br />
        <sub><b>多模态教材库</b></sub>
      </td>
      <td align="center">
        <img src="docs/screenshots/04-qa-detail.jpg" width="190" alt="问答详情" /><br />
        <sub><b>问答社区与讲师回复</b></sub>
      </td>
    </tr>
    <tr>
      <td align="center">
        <img src="docs/screenshots/05-blog-list.jpg" width="190" alt="逻辑帧博客" /><br />
        <sub><b>逻辑帧博客</b></sub>
      </td>
      <td align="center">
        <img src="docs/screenshots/06-blog-detail.jpg" width="190" alt="博客正文" /><br />
        <sub><b>原生 Markdown 阅读</b></sub>
      </td>
      <td align="center">
        <img src="docs/screenshots/07-notifications.jpg" width="190" alt="消息中心" /><br />
        <sub><b>消息通知中心</b></sub>
      </td>
      <td align="center">
        <sub>原生 Android 沉浸体验<br />支持横屏视频全屏、离线听书与手势看图</sub>
      </td>
    </tr>
  </table>
</div>

---

## 技术栈与本地构建

- **UI 与架构**：Kotlin 2.0 + Jetpack Compose + Material 3 + Navigation Compose
- **网络与序列化**：Retrofit 2 + OkHttp 4 + `kotlinx.serialization`
- **图片与存储**：Coil (`coil-compose` + `coil-svg`) + Jetpack DataStore + 本地磁盘缓存
- **离线神经语音**：Sherpa-ONNX (`v2.0.4`) + Apache Commons Compress（模型包由用户按需在应用内下载，不内置进 APK）
- **环境要求**：Android Studio Ladybug+ / JDK 17+ / Android SDK 35

> **本地构建前准备**：`app/libs/sherpa-onnx.aar` 已加入 `.gitignore`（CI 构建时会自动下载），首次在本地编译请先下载该运行库：

```bash
mkdir -p app/libs
curl -fL "https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/sherpa-onnx-static-link-onnxruntime-2.0.4.aar" \
  -o app/libs/sherpa-onnx.aar

# 本地编译 Debug APK（输出自动携带版本号：LogameeApp-v<versionName>-debug.apk）
./gradlew assembleDebug
```

输出目录：`app/build/outputs/apk/debug/`

---

## CI/CD 自动打包与更新加速

- **自动构建与发版**（[.github/workflows/android-build.yml](.github/workflows/android-build.yml)）：
  - **推送 `main` / 手动触发**：自动拉取 `sherpa-onnx.aar`，使用 GitHub Secrets 正式签名密钥构建 `LogameeApp-v<version>-build<run>-release.apk` 并上传至 Actions Artifacts。
  - **推送版本标签**：执行 `git tag v0.0.x && git push origin v0.0.x`，自动构建正式签名包 `LogameeApp-v0.0.x-release.apk`，发布 GitHub Release 并生成扫码二维码。
- **可选自建下载加速**（[cloudflare-worker/worker.js](cloudflare-worker/worker.js)）：
  - 仓库附带仅限代理本仓库 Releases API 与安装包的 Cloudflare Worker 脚本，可自行部署以改善国内网络下的更新检查与下载速度，未配置或不可用时会自动回退至 GitHub 直连。
