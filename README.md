# HMCL-Meow (`Hello Minecraft! Launcher (Meow Edition)`) `3.18.0-meow`

> **非官方修改复刻版声明（GPLv3 §5(a) & §7(c)）**：本项目（**HMCL-Meow `3.18.0-meow`**）是基于 [HMCL-dev/HMCL](https://github.com/HMCL-dev/HMCL) 3.18 开发版与 [Glavo/MeowLang](https://github.com/Glavo/MeowLang) 的**非官方**独立复刻版本（修改日期：2026-12-18）。请勿向 HMCL 官方仓库或群组反馈由本衍生版引起的问题。

基于 [Glavo/MeowLang](https://github.com/Glavo/MeowLang)（微软 Word `.docx` 富文本“猫叫”编程语言）、**OpenJFX 23** 与 **MonetFX 0.4.0**，对照 [HMCL-dev/HMCL](https://github.com/HMCL-dev/HMCL) **3.18 开发版** 进行所有控件、UI 与界面 1:1 复刻的完整 Minecraft 启动器。

**全部 15 个 HMCL 业务逻辑、账户认证、加载器安装、资源下载、MonetFX 主题包与 3.18 界面源码均以纯 `.docx` Microsoft Word 文档形式存放在 `hmcl/` 目录下（仓库内无任何 `.meow` 文本源码）。**

## 1:1 复刻的 HMCL 3.18 开发版核心控件与界面

- **`MainWindowPane` 窗体与标题栏**：`8px` 圆角透明无边框窗体（可拖拽/缩放）、支持不透明主色与 `:transparent` 半透明壁纸透出切换、返回/主页/刷新动态导航栏、右上角精确 4 键（**任务列表** / **帮助** / **最小化** / **关闭**）。
- **MonetFX 0.4.0 Material You 动态配色与主题包系统**：实时计算全部 55 个 `-monet-*` Material 3 变量，完整支持 **6 种色彩模式**（保真 / 点缀 / 鲜艳 / 中性 / 水果沙拉 / 彩虹）、**浅色 / 深色 / 跟随系统**、**主题色提取（含跟随背景壁纸自动取色）**、**内置主题包**（`hmcl.default`、`hmcl.classic` 含 2021 / 2016 透明顶栏 / 2015 经典橙）及 `.hmcl-theme` 导入导出。
- **完整 `ui/construct/` 控件体系**：`ComponentList`、`ComponentSublist`（可折叠手风琴）、`LineButton`、`LineSwitch`（Material 3 带对勾药丸开关）、`LineSelectButton`（带标题与说明的自定义浮层下拉菜单）、`LinePane`、`AdvancedListItem`（支持选中高亮药丸与 Outlined/Filled SVG 图标自动切换）、`ClassTitle`、`HintPane`、`Tag`、`MemoryStatusBar`、`ListPaneBase` 工具栏与实时搜索。
- **全部核心界面**：`RootPage` + `MainPage`（滚轮快速切实例、右键菜单、精确 `230×57` 双段「启动游戏 ▲」悬浮按钮）、`TaskManagerPage`、`AccountListPage`（5 图标账户卡片）、`GameListPage`、`GameInstancePage`（8 标签页）、`DownloadPage`（6 标签页）、`LauncherSettingsPage`（8 设置页含 `PersonalizationPage` & `ThemePackManagementPage` & `JavaManagementPage` & `AboutPage`）、`TerracottaPage`、`NBTEditorPage`、`LogWindow`（5 级日志过滤）与 `GameCrashWindow`。

## 纯 `.docx` 源码模块（共 15 个 Word 文档，1222 个样式化猫叫符号）

| `.docx` 源码文件 | 职责 |
|---|---|
| `hmcl/main.docx` | 主入口、模块加载、`--headless-check` 自检与 `--capture` 多屏截屏验收 |
| `hmcl/config.docx` | `hmcl-meow.json` 读写、多游戏目录、三类账户、3.18 主题包/MonetFX 外观、预设与代理配置 |
| `hmcl/svg_theme.docx` | 官方 HMCL 3.18 `SVG.java`（含 Outlined/Filled 双形态与 Lucide 图标）、MonetFX 动态 CSS 生成器与主题包解析 |
| `hmcl/auth.docx` | 离线账户（自定义 UUID 与皮肤裁切）、微软正版 Device Code OAuth、外置登录 Yggdrasil |
| `hmcl/java_detect.docx` | 全平台 JDK/JRE 扫描与 Eclipse Temurin Java 8/17/21 自动下载安装 |
| `hmcl/minecraft.docx` | 版本 JSON/`inheritsFrom`/`patches` 解析、模组 JAR 元数据、GZip NBT 存档、资源包、截图、SLP Ping 与局域网扫描 |
| `hmcl/modloader.docx` | Fabric / Quilt / Forge / NeoForge 自动安装与 OptiFine 查询 |
| `hmcl/downloader.docx` | BMCLAPI / Mojang 多线程并发下载、Modrinth API v2 与 `.mrpack` 整合包安装 |
| `hmcl/launcher.docx` | 版本隔离、全屏/分辨率、Authlib-Injector、服务器直连、启动脚本导出与崩溃诊断 |
| `hmcl/ui_widgets.docx` | 1:1 `ui/construct` 控件库、`TaskManager`、窗内 `JFXDialogLayout`、Snackbar、`LogWindow` 与 `GameCrashWindow` |
| `hmcl/ui_account_game.docx` | 1:1 `AccountListPage` 与 `GameListPage`（含 `ListPaneBase` 工具栏与带图标右键菜单） |
| `hmcl/ui_instance.docx` | 1:1 `GameInstancePage`（游戏设置 / 自动安装 / 模组 / 资源包 / 世界 / 光影包 / 截图 / 服务器 8 大标签页） |
| `hmcl/ui_download.docx` | 1:1 `DownloadPage`（游戏 / 整合包 / 模组 / 资源包 / 光影包 / 世界 6 大标签页） |
| `hmcl/ui_settings_tools.docx` | 1:1 `LauncherSettingsPage`（8 设置页）、`ThemePackManagementPage`、`TerracottaPage` 与 `NBTEditorPage` |
| `hmcl/ui_decorator_root.docx` | 1:1 `MainWindowPane`、`TaskManagerPage`、`RootPage` 与 `MainPage` |

## 运行方式

```powershell
# 直接运行根目录打包好的独立 JAR（自动加载 hmcl/main.docx）
java -jar hmcl-meow.jar

# 命令行自检
java -jar hmcl-meow.jar hmcl/main.docx --headless-check

# 反汇编查看任意 .docx 文件解析后的 MeowLang AST
java -jar hmcl-meow.jar --dump hmcl/main.docx

# 运行原版 MeowLang 示例（100% 兼容）
java -jar hmcl-meow.jar demo/HelloWorld.docx
```

## 开源协议与各项目授权说明

本仓库整体作为衍生组合作品在 [GNU GPLv3](https://www.gnu.org/licenses/gpl-3.0.html)（`GPL-3.0-or-later`）下发布，并严格遵守 **Hello Minecraft! Launcher 附加条款**（完整原文见根目录 [LICENSE](LICENSE) 及打包产物 `hmcl-meow.jar` 内的 `/LICENSE`，完整版权与修改清单见 [NOTICE](NOTICE)）。

由于本仓库整合了多个上游开源项目、资源文件与第三方库，各部分对应的原始授权协议如下表所示：

### 1. 仓库内源码与资源分项目授权

| 仓库路径 / 模块 | 来源项目 | 版权声明 | 协议（SPDX） | 说明 |
|---|---|---|---|---|
| `hmcl/*.docx`（15 个启动器模块） | **HMCL-Meow**（基于 [HMCL-dev/HMCL](https://github.com/HMCL-dev/HMCL) 3.18 复刻） | `Copyright (C) 2013-2026 The HMCL Authors`<br>`Copyright (C) 2026 HMCL-Meow Contributors` | `GPL-3.0-or-later WITH AdditionRef-HMCL` | 遵循 GNU GPLv3 及 HMCL 附加条款 |
| `hmcl/assets/**`（界面图标、壁纸、NBT 图标等） | [HMCL-dev/HMCL](https://github.com/HMCL-dev/HMCL) | `Copyright (C) 2013-2026 The HMCL Authors`（部分第三方加载器/平台徽标版权归各自权利人所有） | `GPL-3.0-or-later WITH AdditionRef-HMCL` | 复用自 HMCL 仓库资源 |
| `hmcl/svg_theme.docx` 中的矢量图标路径 | HMCL `SVG.java` / [Material Symbols](https://fonts.google.com/icons) / [Lucide](https://lucide.dev) | Google LLC / Lucide Contributors / The HMCL Authors | `Apache-2.0` / `ISC` / `GPL-3.0-or-later WITH AdditionRef-HMCL` | SVG 路径数据来自上游图标集与 HMCL |
| `src/main/java/org/glavo/meow/**`（解释器核心） | [Glavo/MeowLang](https://github.com/Glavo/MeowLang)（经本仓库修改扩展） | `Copyright (C) 2025 Glavo`<br>`Copyright (C) 2026 HMCL-Meow Contributors` | 原项目 `GPL-3.0-or-later`；组合作品 `GPL-3.0-or-later WITH AdditionRef-HMCL` | 已在源码文件头及 `NOTICE` 标明修改日期（2026-12-18） |
| `src/main/java/org/glavo/meow/stdlib/**`、`src/test/**` | **HMCL-Meow** 新增运行时标准库与测试 | `Copyright (C) 2026 HMCL-Meow Contributors` | `GPL-3.0-or-later WITH AdditionRef-HMCL` | 随本仓库一并开源 |
| `demo/HelloWorld.docx` | [Glavo/MeowLang](https://github.com/Glavo/MeowLang) 示例文档 | `Copyright (C) 2025 Glavo` | `CC-BY-SA-4.0`（[CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)） | 独立示例文件，保留上游 CC BY-SA 4.0 授权 |
| `gradle/wrapper/**`、`gradlew`、`gradlew.bat` | [Gradle](https://gradle.org) | `Copyright (C) Gradle Inc.` | `Apache-2.0` | 构建脚本包装器 |

### 2. 第三方依赖库授权（构建与运行时）

| 依赖库 | 项目地址 | 版本 | 协议（SPDX） |
|---|---|---|---|
| **MonetFX** | [Glavo/MonetFX](https://github.com/Glavo/MonetFX) | `0.4.0` | `Apache-2.0` |
| **OpenJFX** (`javafx-base/graphics/controls`) | [OpenJFX](https://openjfx.io) | `23.0.2` | `GPL-2.0-only WITH Classpath-exception-2.0` |
| **Kala ANSI / Kala Template** | [Glavo/kala-common](https://github.com/Glavo/kala-common) | `0.2.0` | `Apache-2.0` |
| **Apache POI (`poi-ooxml`)** | [Apache POI](https://poi.apache.org) | `5.4.1` | `Apache-2.0` |
| **Apache Log4j 2 (`log4j-core`)** | [Apache Log4j](https://logging.apache.org/log4j/) | `2.24.3` | `Apache-2.0` |
| **Google Gson** | [google/gson](https://github.com/google/gson) | `2.11.0` | `Apache-2.0` |
| **FlatLaf** | [JFormDesigner/FlatLaf](https://www.formdev.com/flatlaf/) | `3.5.4` | `Apache-2.0` |
| **JLine 3** | [jline/jline3](https://github.com/jline/jline3) | `3.30.4` | `BSD-3-Clause` |
| **JUnit 5**（仅测试） | [junit-team/junit5](https://junit.org/junit5/) | `5.10.0` | `EPL-2.0` |
| **Gradle Shadow Plugin**（仅构建） | [GradleUp/shadow](https://github.com/GradleUp/shadow) | `9.0.0-beta17` | `Apache-2.0` |

### 3. HMCL 附加条款（依据 GPLv3 第七条）

1. **当你分发该程序的修改版本时，你必须以一种合理的方式修改该程序的名称或版本号，以示其与原始版本不同。（依据 GPLv3, 7(c)）**
   - 本项目已将软件名称、窗口标题、关于页标题与启动器品牌显式修改为 **`HMCL-Meow`** / **`Hello Minecraft! Launcher (Meow Edition)`**，版本号修改为 **`3.18.0-meow`**（定义于 `hmcl/config.docx`），并在反馈页与关于页明确标注非官方修改版说明。
2. **你不得移除该程序所显示的版权声明。（依据 GPLv3, 7(b)）**
   - 本程序完整保留原版 HMCL 显示的版权声明 **`Copyright (C) 2013-2026 The HMCL Authors`**、用户协议链接（`https://docs.hmcl.net/eula/hmcl.html`）、GPL v3 开源声明，并在「关于 → 法律声明」中提供可交互查阅的 `LICENSE` 原文窗口。

本程序按“原样”发布，**不提供任何明示或暗示的担保（NO WARRANTY）**，详见 [LICENSE](LICENSE) 第 15–16 条。
