# MC Server One

**MC Server One** 是一款面向 **Android ARM64 手机和平板**的 Minecraft Java Edition 服务端管理应用。它让你可以直接在 Android 设备上创建和管理多个服务端实例、下载服务端核心、配置 Java 运行环境，并通过控制台启动和管理服务器。

> 项目仍在持续开发中。功能状态以仓库当前代码为准；CI 构建成功不等于已经在所有 Android 设备上完成实机验证。

## 项目状态

- 当前开发版本：**0.5.0.x**（CI 构建会自动追加 GitHub Actions Run Number，例如 `0.5.0.223`）。
- 主要平台：Android ARM64（`arm64-v8a`）。
- 最低 Android 版本：Android 8.0（API 26）。
- 项目仍处于迭代阶段，部分核心安装流程和设备兼容性可能存在限制。

## 功能

### 实例管理

- 创建和管理多个独立服务器实例。
- 为实例分别保存核心类型、Minecraft 版本及相关配置。
- 在主页和实例列表中查看实例状态。
- 启动、停止服务器，并查看实时控制台输出。
- 支持向运行中的服务器发送控制台命令。
- 支持服务器进程停止时保存和管理实例配置。

### 服务端核心与版本

当前代码包含以下核心的版本查询或安装流程：

| 核心 | 当前支持情况 |
| --- | --- |
| Vanilla | 支持版本查询与服务端下载 |
| Paper | 支持版本、Build 查询与服务端下载 |
| Fabric | 支持加载器版本查询与服务端下载 |
| Forge | 支持安装器下载及运行安装器生成服务端文件 |
| NeoForge | 支持安装器下载及运行安装器生成服务端文件 |
| Quilt | 支持查询 Minecraft / Loader 版本；通过官方 Quilt Installer 安装服务端、下载 server.jar 和 libraries，并生成 quilt-server-launch.jar |
| CatServer | 从官方 GitHub Releases 获取可用版本及服务端 JAR；目前提供的版本以官方发布附件为准（当前查到 1.12.2、1.16.5、1.18.2） |

Forge 和 NeoForge 安装时需要下载官方安装器并在设备上运行，安装过程还可能继续从上游站点下载依赖，因此需要网络连接和合适的 Java 运行环境。安装前会自动检查并准备对应的 Android ARM64 Java 运行时；安装器运行失败时会显示错误原因，并保留失败安装器文件供排查。Quilt 同样使用官方命令行安装器，当前安装器需要 Java 17；即使目标 Minecraft 版本使用较旧的 Java，安装阶段仍需先安装 Java 17。CatServer 使用官方 GitHub Releases 的现成服务端 JAR。具体可用版本取决于上游发布情况。

下载源选项包括官方源、部分核心适用的 BMCLAPI 镜像，以及自定义下载地址模板。不同核心可用的下载源并不完全相同：Quilt 当前使用官方 Meta / Maven 服务；CatServer 当前使用官方 GitHub Releases。

### Java 运行环境

应用提供 Android ARM64 环境下的 Java 运行时下载与安装：

| Java | 常见适用的 Minecraft 版本 |
| --- | --- |
| Java 8 | 1.16.5 及更早版本 |
| Java 17 | 1.17.x–1.20.4 |
| Java 21 | 1.20.5–1.21.x |
| Java 25 | 26.1 及更新版本 |

- 运行时按需下载并安装到应用私有目录；Forge / NeoForge 安装时会自动准备所需 Java。
- 安装时检查 SHA-256、Java 版本信息和运行环境文件。
- 启动前根据 Minecraft 版本提示或限制不匹配的 Java 主版本。


不同服务端核心、加载器或模组可能有额外要求，请以对应项目的说明为准。

### 文件与配置管理

- 浏览服务器实例目录和文件。
- 文件管理器采用只读方式，避免误操作直接修改或删除服务器文件。
- 通过配置管理界面查看和编辑支持的服务端配置。
- 支持手动保存配置；服务器运行期间会限制部分文件和设置修改。
- 支持常见玩家名单文件的结构化管理，包括 `ops.json`、`whitelist.json`、`banned-players.json` 和 `banned-ips.json`。
- 配置界面包含常见服务端配置项的中文说明；不同核心的配置格式和字段仍可能存在差异。

### 界面与偏好设置

- Jetpack Compose / Material 3 界面。
- 主页、服务器管理和设置页面。
- 支持浅色、深色和跟随系统显示模式。
- 支持多种主题颜色。
- 记住用户选择的服务器存储目录和实例信息。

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

项目使用 GitHub Actions 自动构建 Debug APK。向 `main` 分支推送代码后会触发构建。

- Workflow：<https://github.com/MinaseShiu/McServerOne/actions>
- 仓库：<https://github.com/MinaseShiu/McServerOne>
- APK Artifact 名称：`MC-Server-One-debug-APK`

下载方式：

1. 打开 Actions 页面。
2. 选择状态为成功（Success）的构建任务。
3. 在该次运行页面的 Artifacts 区域下载 `MC-Server-One-debug-APK`。
4. 将 APK 下载到 Android ARM64 设备并按系统提示安装。

CI 产物会使用构建编号生成版本号，格式为 `0.5.0.<构建编号>`。请优先下载最新且构建成功的任务；正在运行、失败或取消的任务不会提供可用的新 APK。

## 技术信息

- Kotlin
- Jetpack Compose / Material 3
- Android Gradle Plugin
- Minimum SDK：API 26
- Target SDK：API 28
- Native ABI：`arm64-v8a`
- Java / Kotlin 字节码目标：17
- 服务端进程由 Android 前台服务管理，并通过进程输入输出连接控制台。

## 存储与安全

- Minecraft 服务端实例和世界文件保存在用户选择的目录中。
- Java 运行环境安装在应用私有目录中。
- 应用需要用户授予所选目录的持久访问权限。
- 不要将服务器目录、日志或配置文件公开分享，其中可能包含服务器地址、玩家信息或其他敏感数据。
- 自定义下载地址仅应使用可信来源。

## 已知限制

- 目前仅面向 Android ARM64（`arm64-v8a`），不提供 x86 / x86_64 构建。
- Java 25 Android ARM64 运行时已接入；不同设备上的运行兼容性仍需实机验证。
- Quilt 安装依赖官方 Meta、Maven 和安装器运行期间所需的上游资源；安装器本身需要 Java 17。
- Forge / NeoForge / Quilt 安装过程依赖上游安装器和网络环境，可能因上游服务、依赖下载或设备兼容性而失败。
- CatServer 仅能安装官方 Releases 已发布服务端 JAR 对应的 Minecraft 版本；上游未发布的版本不会显示为可下载。
- Android 厂商的后台限制、内存管理和省电策略可能影响长时间运行的服务端。
- 应用界面目前以简体中文为主；基于 JSON 语言文件的可替换多语言系统尚未实现。

## 免责声明

Minecraft 是 Mojang Studios / Microsoft 的产品。本项目为独立的第三方工具，与 Mojang 或 Microsoft 没有官方关联。Minecraft、Forge、NeoForge、Fabric、Paper、Quilt 等名称和商标归其各自权利人所有。

本项目仍在积极开发中。请定期备份世界和重要配置；在正式或长期运行服务器前，建议先在目标设备上充分测试。
