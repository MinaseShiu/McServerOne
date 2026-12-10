# MC Server One

**MC Server One** 是一款面向 **Android ARM64 手机和平板**的 Minecraft Java Edition 服务端管理应用。它让你可以直接在 Android 设备上创建和管理多个服务端实例、下载服务端核心、配置 Java 运行环境，并通过控制台启动和管理服务器。

> 项目仍在持续开发中。功能状态以仓库当前代码为准；CI 构建成功不等于已经在所有 Android 设备上完成实机验证。

## 项目状态

- 版本号规则：以最新发布的正式版（GitHub Release）为基准，CI 构建追加 GitHub Actions Run Number。例如最新正式版是 `v2.0.1`，构建版本就是 `v2.0.1.<构建编号>`；推送 `v*` 标签发布正式版时，版本号即为标签名。
- 主要平台：Android ARM64（`arm64-v8a`）。
- 最低 Android 版本：Android 8.0（API 26）。
- 项目仍处于迭代阶段，部分核心安装流程和设备兼容性可能存在限制。

## 应用特色

- **手机上直接开服**：不依赖 Termux 或 proot，应用自带 Java 8 / 17 / 21 / 25 运行时管理，创建实例、下载核心、启动、控制台一站完成。
- **支持 1.12.2 到最新版本**：按 Minecraft 版本自动推荐 Java（≤1.16.5 → Java 8，1.17–1.20.4 → Java 17，1.20.5–1.21.x → Java 21，26.1+ → Java 25），启动时若 Java 不兼容会提示并可一键切换。
- **多种服务端核心**：Vanilla、Paper、Fabric、Forge、NeoForge、Quilt、CatServer，支持官方源、BMCLAPI 镜像与自定义下载地址。
- **多实例、并行下载**：每个实例独立保存核心、版本和启动参数，多个实例可以同时下载核心，互不阻塞；运行中的实例不受其他实例下载影响。
- **按实例隔离的运行状态与日志**：每个实例单独显示自己的启动 / 在线 / 退出状态；启动新实例时重置本次控制台，不会把上一个实例的日志混入新实例。删除实例时同时清除该实例残留的运行状态。
- **配置与目录访问**：通过服务器设置查看和编辑常见配置；实例详情页可直接调用 Android 文件管理器打开服务器根目录、世界目录，以及适用核心的插件 / 模组目录。
- **Forge / NeoForge / Quilt 安装可追踪**：安装器失败时弹出可复制的完整原因（含安装器日志片段），安装成功后自动删除安装器文件，避免之后误用。
- **Material 3 界面**：采用 Material 3 组件，核心图标随应用打包；支持浅色、深色和跟随系统的显示模式。

## 功能

### 实例管理

- 创建和管理多个独立服务器实例。
- 实例显示名称支持中文；服务器实际目录统一使用稳定的英文实例编号（如 `server-001`），避免中文路径导致部分 Forge / NeoForge 启动组件解析 URI 失败。
- 旧版本以实例名称作为物理目录名的实例，会在应用启动且服务器未运行时尝试迁移到对应英文编号目录；若存储提供程序不支持重命名，会保留原目录并提示迁移失败。
- 可在服务器列表的删除模式中（仅选择一个实例时）或实例详情页重命名实例；重命名只更改应用内显示名称，不移动服务器目录。
- 为实例分别保存核心类型、Minecraft 版本、Java 版本和启动参数。
- 实例详情中可设置内存（单位统一为 M，默认 Xms 1024M / Xmx 2048M，并提供 1024 / 2048 / 3072 / 4096M 快捷选项）、JVM 参数和服务端参数。
- 在主页和实例列表中查看实例状态。
- 主页会先使用本地保存的实例选择和核心信息显示上次的实例；目录迁移、恢复扫描和实例同步在后台继续，不再用“正在准备实例目录”遮挡主页内容。
- 启动、停止服务器，并查看实时控制台输出。
- 支持向运行中的服务器发送控制台命令。
- 支持服务器进程停止时保存和管理实例配置。

### 服务端核心与版本

当前代码包含以下核心的版本查询或安装流程：

| 核心 | 当前支持情况 |
| --- | --- |
| Vanilla | Minecraft 官方原版服务端，不含额外插件或模组加载器；支持版本查询与服务端下载 |
| Paper | 基于 Spigot 的高性能服务端，适合插件服；支持版本、Build 查询与服务端下载 |
| Fabric | 轻量模组加载器，适合 Fabric 模组服务端；支持加载器版本查询与服务端下载 |
| Forge | 经典模组加载器；支持安装器下载及运行安装器生成服务端文件 |
| NeoForge | 面向新版本 Minecraft 的模组加载器；支持安装器下载及运行安装器生成服务端文件 |
| Quilt | 基于 Fabric 生态的开源模组加载器；支持查询 Minecraft / Loader 版本，通过官方 Quilt Installer 安装服务端 |
| CatServer | Forge 与 Bukkit/Spigot 混合核心，可同时运行模组和插件；从官方 GitHub Releases 获取服务端 JAR |

Forge 和 NeoForge 安装时需要下载官方安装器并在设备上运行，安装过程还可能继续从上游站点下载依赖，因此需要网络连接和合适的 Java 运行环境。Quilt 同样使用官方命令行安装器，当前安装器需要 Java 17；即使目标 Minecraft 版本使用较旧的 Java，安装阶段仍需先安装 Java 17。CatServer 使用官方 GitHub Releases 的现成服务端 JAR。具体可用版本取决于上游发布情况。

- 核心安装会写入临时恢复标记。若下载或 Forge / NeoForge / Quilt 安装阶段因网络异常、应用被关闭或进程被系统回收而中断，会立即尝试清理；若进程无法执行清理，则应用每次启动时都会扫描全部实例目录。只有检测到未完成安装标记且未达到安装完成阶段时，才会清理核心安装产物（包括 shim、installer、libraries 和启动脚本）；已完成安装的 Forge / NeoForge shim 会保留，避免破坏正常启动文件。清理时保留实例基础文件及 world、mods、plugins、config、logs 等用户数据目录。
- 每个实例安装一种服务端核心后即固定使用该核心，不支持在原实例内直接替换核心；如需使用其他核心，请新建实例，避免模组、插件、依赖库和配置文件发生不兼容。实例是否已安装核心会根据实际启动目标或服务端 JAR 文件检查，不再仅凭 installer 文件或旧缓存判断。

下载源选项包括官方源、部分核心适用的 BMCLAPI 镜像，以及自定义下载地址模板。不同核心可用的下载源并不完全相同：Quilt 当前使用官方 Meta / Maven 服务；CatServer 当前使用官方 GitHub Releases。

### Java 运行环境

应用提供 Android ARM64 环境下的 Java 运行时下载与安装：

| Java | 常见适用的 Minecraft 版本 |
| --- | --- |
| Java 8 | 1.16.5 及更早版本 |
| Java 17 | 1.17.x–1.20.4 |
| Java 21 | 1.20.5–1.21.x |
| Java 25 | 26.1 及更新版本 |

- 运行时按需下载并安装到应用私有目录；Java 8、17、21、25 可分别并行下载和安装，同一版本不会重复启动安装任务。
- 设置中通过选择器选择 Java 下载来源：官方 GitHub、GH-Proxy、GH-Proxy.com、ghproxy.net，或自动选择并按顺序回退。
- 自动选择会先尝试镜像源，最后回退到官方 GitHub；来源选择会保存到应用设置。
- 无论使用哪个来源，下载完成后都必须通过固定 SHA-256 校验，校验失败的文件不会安装。
- 安装时检查 SHA-256、Java 版本信息和运行环境文件。
- 启动前根据 Minecraft 版本提示或限制不匹配的 Java 主版本；每个实例默认使用当前版本推荐的 Java。
- 现代 Forge / NeoForge（`@libraries/.../unix_args.txt` 启动方式）需要 Java 9 以上，选择 Java 8 时会直接提示而不是启动失败。
- 所有 Java 运行时都会预加载一个小型原生垫片 `libnotag.so`，关闭 Android 的堆指针标记（heap tagging），否则 HotSpot 会因 `Pointer tag … was truncated` 崩溃（退出码 134）。
- Java 25 使用 HostCraft OpenJDK Android ARM64 构建；下载后仍会执行 SHA-256、ARM64 ELF、版本和 JVM 启动自检。

不同服务端核心、加载器或模组可能有额外要求，请以对应项目的说明为准。

### 目录与配置访问

- 实例详情页可直接调用 Android 文件管理器打开服务器根目录、世界目录，以及适用核心的插件 / 模组目录；世界目录读取 `server.properties` 中的 `level-name`。
- Paper、CatServer 实例提供插件目录入口；Fabric、Forge、NeoForge、Quilt、CatServer 实例提供模组目录入口。CatServer 同时显示插件与模组目录。
- 如果手机上有多个文件管理器支持打开该目录，Android 会显示应用选择界面；用户选择“始终”后，后续由 Android 使用默认应用打开。
- 通过独立的服务器设置界面查看和编辑支持的服务端配置。
- 支持手动保存配置；服务器运行期间会限制部分文件和设置修改。
- 支持常见玩家名单文件的结构化管理，包括 `ops.json`、`whitelist.json`、`banned-players.json` 和 `banned-ips.json`。
- 配置界面包含常见服务端配置项的中文说明；不同核心的配置格式和字段仍可能存在差异。

## 使用说明

1. 安装 APK 并打开应用。
2. 在设置中选择用于保存服务器实例和世界文件的目录，并授予目录访问权限。
3. 创建一个服务器实例。
4. 选择服务端核心、Minecraft 版本及所需的加载器或 Build。
5. 根据提示安装合适的 Java 运行环境。
6. 下载服务端核心，等待安装完成。
7. 阅读并确认 Minecraft EULA 后，再启动服务器。
8. 在控制台查看日志，并在服务器运行时发送命令或正常停止服务器。

**注意：** 应用不会替用户自动接受 Minecraft EULA。首次运行前需要用户自行阅读并明确确认相关协议。

## 构建与下载

项目使用 GitHub Actions 自动构建 APK。向 `main` 分支推送代码、提交 Pull Request 或手动触发（workflow_dispatch）都会触发构建。构建时会自动下载各核心的官方图标并打包进 APK；仓库中 `app/src/main/assets/core-icons/` 内已有的同名图片（如 `vanilla.png`）优先于自动下载的图标。

- Workflow：<https://github.com/MinaseShiu/McServerOne/actions>
- 仓库：<https://github.com/MinaseShiu/McServerOne>
- APK Artifact 名称：`MC-Server-One-debug-APK`（Debug）和 `MC-Server-One-release-APK`（Release，经 R8 优化，启动和界面更流畅；仅在 CI 配置了签名时可直接安装）

下载方式：

1. 打开 Actions 页面。
2. 选择状态为成功（Success）的构建任务。
3. 在该次运行页面的 Artifacts 区域下载 `MC-Server-One-debug-APK`。
4. 将 APK 下载到 Android ARM64 设备并按系统提示安装。

普通 CI 构建使用 `0.5.0.<构建编号>` 作为版本号；推送 `v*` 格式的正式版本标签（例如 `v2.0.0`）时，APK 的版本名直接使用标签。应用底部会自动判断版本名是否已有 `v` 前缀，避免显示成 `vv2.0.0`。请优先下载最新且构建成功的任务；正在运行、失败或取消的任务不会提供可用的新 APK。

## 技术信息

- Kotlin
- Jetpack Compose / Material 3
- Android Gradle Plugin、Gradle Kotlin DSL
- Coil（图片加载）、Apache Commons Compress / XZ（运行时解压）、AndroidX ProfileInstaller
- 原生垫片 `libnotag.so`（C，使用 clang + lld 构建，随应用 assets 分发）
- Minimum SDK：API 26
- Target SDK：API 28
- Native ABI：`arm64-v8a`
- Java / Kotlin 字节码目标：17
- 服务端进程由 Android 前台服务管理，并通过进程输入输出连接控制台。
- Forge / NeoForge / Quilt 通过官方安装器以子进程方式在实例目录中运行，并记录启动目标（`server-info.json` 的 `launchTarget`）。
- 安装器阶段使用 C1 JIT 等轻量 JVM 参数并持有唤醒锁，以降低在手机上的耗时和被系统中断的概率。
- 应用版本号由最新正式版与 CI 运行编号生成：`<最新 Release 标签>.<GITHUB_RUN_NUMBER>`；无法获取 Release 时回退为 `0.5.0.<编号>`。

## 存储与安全

- Minecraft 服务端实例和世界文件保存在用户选择的目录中。
- Java 运行环境安装在应用私有目录中。
- 应用需要用户授予所选目录的持久访问权限。
- 不要将服务器目录、日志或配置文件公开分享，其中可能包含服务器地址、玩家信息或其他敏感数据。
- 自定义下载地址仅应使用可信来源。

## 已知限制

- 目前仅面向 Android ARM64（`arm64-v8a`），不提供 x86 / x86_64 构建。
- Java 25 运行时来自第三方 Android ARM64 OpenJDK 构建，设备兼容性仍需实机验证。
- Quilt 安装依赖官方 Meta、Maven 和安装器运行期间所需的上游资源；安装器本身需要 Java 17。
- Forge / NeoForge / Quilt 安装过程依赖上游安装器和网络环境，可能因上游服务、依赖下载或设备兼容性而失败。
- CatServer 仅能安装官方 Releases 已发布服务端 JAR 对应的 Minecraft 版本；上游未发布的版本不会显示为可下载。
- Forge / NeoForge 安装器在手机上解压和下载较慢（可能需要数分钟），请保持应用在前台。
- Android 厂商的后台限制、内存管理和省电策略可能影响长时间运行的服务端。
- 应用界面目前以简体中文为主；基于 JSON 语言文件的可替换多语言系统尚未实现。

## 免责声明

Minecraft 是 Mojang Studios / Microsoft 的产品。本项目为独立的第三方工具，与 Mojang 或 Microsoft 没有官方关联。Minecraft、Forge、NeoForge、Fabric、Paper、Quilt 等名称和商标归其各自权利人所有。

本项目仍在积极开发中。请定期备份世界和重要配置；在正式或长期运行服务器前，建议先在目标设备上充分测试。
