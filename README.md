# HMCL-Meow

**Hello Minecraft! Launcher (Meow Edition)** · `3.18.0-meow`

[![License](https://img.shields.io/badge/License-GPL--3.0--or--later%20WITH%20HMCL%20Additional%20Terms-blue.svg)](LICENSE)
[![Java](https://img.shields.io/badge/Java-21%2B-orange.svg)](https://adoptium.net/)
[![JavaFX](https://img.shields.io/badge/OpenJFX-23.0.2-6DB33F.svg)](https://openjfx.io/)
[![MeowLang](https://img.shields.io/badge/Source-Pure%20.docx%20MeowLang-ff69b4.svg)](https://github.com/Glavo/MeowLang)

> [!IMPORTANT]
> **非官方衍生版本声明（GPLv3 §5(a) & §7(c)）**  
> 本项目（**HMCL-Meow `3.18.0-meow`**）是基于 [HMCL-dev/HMCL](https://github.com/HMCL-dev/HMCL) 3.18 开发版与 [Glavo/MeowLang](https://github.com/Glavo/MeowLang) 的**非官方**独立复刻版本（修改日期：2026-12-18）。  
> 请勿向 HMCL 官方仓库、Issue 或社区反馈由本衍生版引起的问题。

---

## 项目简介

**HMCL-Meow** 是一个使用 **[MeowLang](https://github.com/Glavo/MeowLang)**（以 Microsoft Word `.docx` 富文本“猫叫”为语法的编程语言）编写的完整 Minecraft 启动器，基于 **Java 21**、**OpenJFX 23** 与 **MonetFX 0.4.0** 运行，并对照 **HMCL 3.18 开发版** 复刻了核心交互、控件体系与主题系统。

本项目的全部 15 个启动器业务与界面模块均以纯 `.docx` Word 文档形式存放在 [`hmcl/`](hmcl/) 目录中（仓库内不包含任何 `.meow` 文本源码），同时 100% 兼容上游 `MeowLang` 的原始示例文档。

---

## 核心特性

### 界面与 Material You 动态主题
- **无边框透明主窗体**：8px 圆角可拖拽/缩放窗体，支持不透明主色与 `:transparent` 半透明壁纸透出切换、返回/主页/刷新导航栏，以及右上角任务列表 / 帮助 / 最小化 / 关闭按钮。
- **MonetFX 0.4.0 动态配色**：实时计算 Material 3 色彩变量，支持 **6 种色彩模式**（保真 / 点缀 / 鲜艳 / 中性 / 水果沙拉 / 彩虹）、**浅色 / 深色 / 跟随系统**、壁纸自动取色、内置主题包（`hmcl.default`、`hmcl.classic`）以及 `.hmcl-theme` 主题包导入导出。
- **HMCL 3.18 控件与页面**：完整实现 `ComponentList`、`ComponentSublist`、`LineSwitch`、`LineSelectButton`、`AdvancedListItem`、`MemoryStatusBar`、`ListPaneBase` 等常用控件，涵盖主页、任务管理、账户列表、游戏列表、实例管理（8 标签页）、资源下载（6 标签页）、启动器设置（8 设置页）、Terracotta、NBT 编辑器、日志窗口与崩溃诊断窗口。

### 账户、下载与启动能力
- **三类账户体系**：离线账户（自定义 UUID 与皮肤裁切）、微软正版 Device Code OAuth 登录、外置登录（Yggdrasil / Authlib-Injector）。
- **版本与模组生态**：自动扫描本地 JDK/JRE 并支持 Eclipse Temurin Java 8/17/21 下载；支持 Fabric / Quilt / Forge / NeoForge 安装、OptiFine 查询、BMCLAPI / Mojang 多线程并发下载、Modrinth API v2 与 `.mrpack` 整合包安装。
- **完整启动流程**：版本隔离、窗口分辨率与全屏设置、服务器直连、启动脚本导出、日志分级过滤与崩溃诊断。

---

## 快速开始

### 环境要求
- **JDK 21** 或更高版本（Windows / macOS / Linux 均支持，Gradle 会自动匹配当前平台与架构的 OpenJFX 依赖）

### 方式一：通过 Gradle 直接运行

```bash
# 克隆仓库
git clone https://github.com/com-in/HMCL-MeowEdition.git
cd HMCL-MeowEdition

# 直接启动 HMCL-Meow（自动加载 hmcl/main.docx）
./gradlew runHmcl
```

> Windows PowerShell 请将 `./gradlew` 替换为 `.\gradlew.bat`。

### 方式二：打包独立 JAR 运行

```bash
# 在项目根目录生成 hmcl-meow.jar 与 hmcl-meow.sh
./gradlew meow

# 启动图形界面（无参数时自动加载 hmcl/main.docx）
java -jar hmcl-meow.jar
```

### 命令行工具与测试

```bash
# 运行启动器命令行自检
java -jar hmcl-meow.jar hmcl/main.docx --headless-check

# 反汇编查看任意 .docx 文件解析后的 MeowLang AST
java -jar hmcl-meow.jar --dump hmcl/main.docx

# 运行上游 MeowLang 示例（兼容原版语法）
java -jar hmcl-meow.jar demo/HelloWorld.docx

# 运行单元测试（包含纯 .docx 检查与 GPLv3/HMCL 附加条款合规测试）
./gradlew test
```

---

## 项目结构

```text
HMCL-MeowEdition/
├── hmcl/                         # 15 个纯 .docx 启动器源码模块与资源
│   ├── main.docx                 # 入口、模块加载、自检与截屏验收
│   ├── config.docx               # 配置持久化、多目录、主题包与外观设置
│   ├── svg_theme.docx            # SVG 图标集、MonetFX CSS 生成与主题包解析
│   ├── auth.docx                 # 离线 / 微软 OAuth / Yggdrasil 外置登录
│   ├── java_detect.docx          # JDK/JRE 检测与 Temurin 自动安装
│   ├── minecraft.docx            # 版本 JSON、模组元数据、NBT 存档、SLP Ping
│   ├── modloader.docx            # Fabric / Quilt / Forge / NeoForge / OptiFine
│   ├── downloader.docx           # BMCLAPI / Mojang 下载器、Modrinth 与 .mrpack
│   ├── launcher.docx             # 游戏启动、Authlib-Injector、脚本导出与崩溃诊断
│   ├── ui_widgets.docx           # 通用 UI 控件、TaskManager、弹窗、日志与崩溃窗
│   ├── ui_account_game.docx      # 账户列表页与游戏列表页
│   ├── ui_instance.docx          # 实例详情页（设置/安装/模组/资源包/世界/光影/截图/服务器）
│   ├── ui_download.docx          # 下载中心页（游戏/整合包/模组/资源包/光影/世界）
│   ├── ui_settings_tools.docx    # 启动器设置、主题管理、Terracotta 与 NBT 编辑器
│   ├── ui_decorator_root.docx    # 主窗体、任务页、根容器与主页
│   └── assets/                   # 图标、壁纸与 NBT 图标资源
├── src/
│   ├── main/java/org/glavo/meow/ # 扩展后的 MeowLang 解释器与 JavaFX/MonetFX 标准库
│   └── test/java/org/glavo/meow/ # 自动化与许可证合规测试
├── demo/HelloWorld.docx          # 上游 MeowLang 原版示例文档
├── LICENSE                       # GNU GPLv3 + HMCL 附加条款原文
└── NOTICE                        # 详细修改声明、分项目授权与第三方致谢
```

---

## 开源协议与各项目授权说明

本仓库整体作为衍生组合作品在 **[GNU GPLv3](https://www.gnu.org/licenses/gpl-3.0.html)**（`GPL-3.0-or-later`）下发布，并严格遵守 **Hello Minecraft! Launcher 附加条款**（完整原文见根目录 [LICENSE](LICENSE) 及打包产物 `hmcl-meow.jar` 内的 `/LICENSE`，完整版权与修改清单见 [NOTICE](NOTICE)）。

由于本仓库整合了多个上游开源项目、资源文件与第三方库，各部分对应的授权协议如下：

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

### 3. HMCL 附加条款履行说明（依据 GPLv3 第七条）

1. **合理修改名称或版本号（GPLv3 §7(c)）**：软件名称、窗口标题、关于页标题与启动器品牌已显式修改为 **`HMCL-Meow`** / **`Hello Minecraft! Launcher (Meow Edition)`**，版本号修改为 **`3.18.0-meow`**（定义于 `hmcl/config.docx`），并在反馈页与关于页明确标注非官方修改版说明。
2. **保留原版版权声明（GPLv3 §7(b)）**：完整保留原版 HMCL 显示的版权声明 **`Copyright (C) 2013-2026 The HMCL Authors`**、用户协议链接（`https://docs.hmcl.net/eula/hmcl.html`）与 GPLv3 开源声明，并在「关于 → 法律声明」中提供可交互查阅的 `LICENSE` 原文窗口。

本程序按“原样”发布，**不提供任何明示或暗示的担保（NO WARRANTY）**，详见 [LICENSE](LICENSE) 第 15–16 条。
