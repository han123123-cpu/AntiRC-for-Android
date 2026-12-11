# AntiRC for Android

<p align="center">
  <img src="docs/app_icon.png" width="128" height="128" alt="AntiRC for Android" />
</p>

<p align="center">
  <strong>在 Android 手机上随时掌控电脑端的 Antigravity</strong><br/>
  外网免配置直连 · 原生相机扫码 · 全量中文适配 · 浅色 / 深色主题
</p>

<p align="center">
  <a href="https://github.com/han123123-cpu/AntiRC-for-Android/releases/latest">
    <img src="https://img.shields.io/badge/Releases-下载最新%20APK-2563EB?style=for-the-badge&logo=android&logoColor=white" alt="Download APK" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/License-MIT-22C55E?style=for-the-badge" alt="MIT License" />
</p>

---

## 功能特性

- **外网免配置直连**：接入 Antigravity 远程控制通道，无论是 4G/5G 移动网络还是任意 Wi-Fi，都无需公网 IP 或手动端口映射即可连接电脑端。
- **扫码与剪贴板秒连**：内置 CameraX + ML Kit 原生相机扫码配对；支持剪贴板远程链接自动探测，复制链接后切回 App 即可一触即连。
- **全量中文界面适配**：原生界面支持中英文自动切换；同时内置 6,351 条中文词典与轻量分片 DOM 翻译引擎，对远程控制页面的设置、菜单、变更审查与状态提示进行实时汉化，并自动避开对话正文、代码块与登录页。
- **外观主题自由切换**：基于 Material 3 提供「跟随系统 / 浅色 / 深色」三档主题，自动同步状态栏与导航栏图标亮暗及远程网页外观。
- **专为手机端打磨的细节**：
  - **会话后台保活**：返回设备大厅后保持当前会话连接，再次进入同一设备即可瞬开；
  - **软键盘精准避让**：基于 `WindowInsets.ime` 适配输入法高度，打字时不遮挡底部输入框；
  - **Google 登录与多账户兼容**：内置安全 Chrome User-Agent 适配与 `/u/<index>/` 多账户会话路径自动恢复；
  - **实用工具**：支持设备历史管理（重命名/删除）、网页与原生精简对话双视图切换、文件/图片上传以及保持屏幕常亮防休眠。

## 快速上手

1. **安装 App**：前往 [GitHub Releases](https://github.com/han123123-cpu/AntiRC-for-Android/releases/latest) 下载最新的 `.apk` 安装包并安装到 Android 手机。
2. **电脑端开启远程控制**：打开电脑端 Antigravity，依次进入 **设置 → 应用 → 启用远程控制**，界面将生成配对二维码与连接链接。
3. **配对连接**：打开手机上的 **AntiRC for Android**，点击「扫码连接」扫描屏幕二维码，或复制连接链接后点击首页顶部的剪贴板快捷卡片即可直连。

## 项目结构

```text
AntiRC-for-Android/
├── app/src/main/
│   ├── AndroidManifest.xml                  # 权限声明、启动图标与软键盘模式
│   ├── assets/
│   │   └── antigravity-dict-zh.json         # 内置中文界面词典数据
│   ├── java/com/antirc/android/
│   │   ├── MainActivity.kt                  # 应用入口、会话保活、剪贴板监听与常亮控制
│   │   ├── bridge/ConversationBridge.kt     # WebView 双向桥接、分片词典与轻量汉化引擎
│   │   ├── data/AppRepository.kt            # 连接历史与偏好设置持久化
│   │   ├── model/Models.kt                  # 连接记录、设置项与对话快照模型
│   │   ├── utils/UrlHelper.kt               # URL 清洗、安全 UA 与多账户路径恢复
│   │   └── ui/
│   │       ├── theme/Theme.kt               # Material 3 浅色 / 深色主题配色
│   │       └── screens/
│   │           ├── ConnectScreen.kt         # 连接大厅、历史设备管理与外观设置
│   │           ├── QRScannerScreen.kt       # CameraX + ML Kit 原生扫码界面
│   │           └── RemoteWebScreen.kt       # 远程 WebView 容器与原生精简对话视图
│   └── res/                                 # 中英文字符串资源与多分辨率自适应图标
├── docs/app_icon.png                        # 应用图标展示图
├── build.gradle.kts / settings.gradle.kts   # Gradle 构建配置
└── LICENSE                                  # MIT 开源许可证
```

## 本地构建

### 环境要求
- **JDK 17**
- **Android SDK**（`compileSdk 35` / `minSdk 26`）

### 编译 Debug APK

```bash
# Windows PowerShell
.\gradlew.bat assembleDebug

# macOS / Linux
./gradlew assembleDebug
```

编译完成后，安装包位于 `app/build/outputs/apk/debug/app-debug.apk`。

## 许可证

本项目采用 [MIT License](LICENSE) 开源许可协议。
