[简体中文](README.md) | [English](README_EN.md)

# MC Server One

**MC Server One（MSO）** 是面向 Android ARM64 手机和平板的 Minecraft Java 版服务端管理器：在手机上创建、启动和管理服务器，不需要 Termux 或 PRoot。

> **项目状态：持续开发中。** 下文以当前代码为准；CI 构建成功不代表已在所有设备上验证，部分功能仍需更多实机测试。

💬 **交流群：** QQ 群 1095107301（使用问题、反馈和测试交流）。Bug 与功能建议也欢迎提 [Issue](https://github.com/MinaseShiu/McServerOne/issues)。

## 主要功能

- **多实例：** 每个实例独立保存文件和配置，数量不设上限，取决于存储空间和设备性能。
- **核心安装：** Vanilla、Paper、Fabric、Forge、NeoForge、Quilt、CatServer、Arclight（插件+模组混合核心，来自官方下载站，GitHub Releases 作备用），按 Minecraft 版本选择，可显示或隐藏测试版。一个实例装好核心后不能切换核心，需要换核心请新建实例。安装被中断时，再次进入会识别未完成状态并清理残留，尽量保留世界、插件、模组和配置。
- **Java 运行环境：** 内置管理 Java 8、17、21、25，按 Minecraft 版本自动选择，也可按实例手动指定。原理见下方「技术原理」。
- **控制台：** 启动、停止、重启，实时日志与命令输入，全屏视图，常用命令菜单（点选后只填入输入框，由你确认再发送）。
- **玩家管理：** 在线名单、踢出、封禁、OP、白名单。
- **常用设置：** 名称、人数、端口、难度、模式、PVP、飞行、白名单、正版验证、种子、视距等；运行中受影响的项目会置灰，高级配置文件有独立入口。
- **下载来源：** 核心、模组、Java 统一使用“自动 / 官方 / 镜像”三种选择；自动模式会对原版、Forge、NeoForge 的真实文件测速，从最快的源开始，失败时自动换源。核心、模组、联机客户端的下载都可取消，取消后自动清理残留。设置里的“下载来源”是全局选择；下载页里另选官方或镜像时以下载页为准，下载页保持自动则跟随全局。没有镜像的核心（如 Paper）选镜像时使用官方。
- **检查更新：** 设置里可检查 GitHub 上比当前版本更新的正式版（忽略预发布）；可在应用内下载，按全局下载来源走镜像或官方，下载后校验 SHA-256（有则校验）、包名、签名一致和构建号后才调起系统安装器。服务器运行时不会安装。
- **世界与备份：** 切换、导入导出（ZIP）、删除、下载 CurseForge 世界；支持世界手动和自动备份（启动前、关闭后、运行中定时），恢复前自动备份当前世界。另提供完整实例备份，支持手动备份、导出、删除，以及恢复为新实例或覆盖恢复原实例；删除实例前可备份，覆盖恢复前自动备份。
- **模组：** 在应用内搜索 Modrinth 和 CurseForge，自动补全 Fabric API 前置，下载源可选自动、镜像、官方。
- **内网穿透：** 支持 SakuraFrp、OpenFrp、ChmlFrp 和 EasyTier，见下文。
- **语言选择：** 支持跟随系统、简体中文和 English；主要界面已逐步适配，部分页面和提示仍可能存在未翻译内容。
- **其他：** 浅色/深色主题，保活悬浮窗辅助，隐藏的本地 Shell（设置页导航栏连续完成 5 次齿轮动画进入，无 Root，仅限应用自身权限）。

> 世界备份只保护世界存档；完整实例备份用于保存实例文件和配置，可用于迁移或恢复。运行中定时世界备份会先请求服务器保存世界，可能造成短暂卡顿。 两类备份都保存在存储目录的 `world-backups` / `instance-backups` 下（MSO 模式即 `MSO/` 内），删除实例不会删掉它们；实例备份支持导入（备份页，或实例页右上角“导入实例备份”直接生成新实例）。

## 内网穿透

页面分为「控制台 / 服务商 / 隧道」三块，支持 SakuraFrp、OpenFrp、ChmlFrp 和 EasyTier：

- **控制台：** 连接状态、启动/停止、外网地址（可复制）、「随服务器自动启停」开关、日志预览。缺少条件时会直接指出并给出跳转。
- **服务商：** SakuraFrp、OpenFrp、ChmlFrp 和 EasyTier。各服务商配置独立保存；ChmlFrp 支持通过粘贴配置文件添加配置，可保存多个配置并分别启用或删除；EasyTier 支持创建或自定义房间，并生成供朋友加入的邀请信息；另可切换为「陶瓦联机」房间，生成房间码，玩家用 HMCL、PCL-CE、FCL、ZL2 等支持陶瓦联机的客户端输入房间码即可加入。
- **隧道：** 勾选按服务器分别保存，每台服务器记住自己的隧道；会检查隧道本地端口与服务器端口是否一致。

| 服务商 | 凭证 | 说明 |
| --- | --- | --- |
| SakuraFrp | 访问密钥 | 提供 Android 版 frpc |
| OpenFrp | 32 位用户密钥 | 官方只提供 Linux 版 frpc，应用会校验并试运行后再启用 |
| ChmlFrp | ChmlFrp 配置文件 | 支持粘贴配置、保存多个配置；客户端版本和节点兼容性可能影响连接 |
| EasyTier | 房间网络名与密钥 | 基于虚拟局域网；支持自定义节点、房主虚拟 IP、安全模式开关（默认关闭）和一键复制邀请信息，无需 VPN 权限 |
| EasyTier · 陶瓦联机 | 房间码 | 兼容陶瓦联机（Scaffolding 协议）的房主端：生成 `U/XXXX-XXXX-XXXX-XXXX` 房间码，默认使用陶瓦公共节点，玩家无需手动配置网络，房间页可看到在线玩家 |

服务商密钥及 EasyTier 房间密钥使用 Android Keystore 加密保存，日志中会被遮蔽。EasyTier 使用用户态网络栈运行，无需申请 VPN 权限；其连通性仍取决于节点、网络环境和 Android 后台策略。公网 FRP 服务商需自备账号和隧道。客户端下载支持 GitHub 镜像（打开页面时后台测速并缓存，从最快的开始下载，失败自动切换）和取消；OpenFrp 的 frpc 低于官方最新版本时会拒绝启动并提示更新。

## 技术原理

### 在 Android 上运行 Java

MSO 直接把 JVM 作为子进程运行，没有虚拟机或容器层。

1. **运行环境来源：** Java 8、17、21、25 的 Android ARM64 OpenJDK 取自社区维护的构建（GitHub Releases），应用内固定下载地址和 SHA-256，并提供多个镜像来源。Java 的管理（下载、重装、删除、占用空间）在设置里的“Java 运行环境”面板。解压到应用私有目录 `runtimes/jre-<版本>`。
2. **安装校验：** 校验 SHA-256；检查 `bin/java` 和 `libjvm.so` 是 AArch64 的 ELF 文件；确认 `release` 文件中的版本与所选一致；最后实际执行一次 `java -version`（20 秒超时），不通过就拒绝安装。
3. **能执行私有目录中的程序：** 应用的 `targetSdk` 固定为 28。Android 10 起，目标版本 29 及以上的应用不允许执行自己私有目录里的文件，保持 28 才能从应用目录直接启动 `java`。因此安装 Java 运行环境需要 **Android 10（API 29）或更新版本**，这个取舍也意味着应用不适合上架 Google Play。
4. **启动命令：** 在实例目录内执行 `java -Xms… -Xmx… [自定义 JVM 参数] -Djava.io.tmpdir=… -Duser.home=… -Djava.awt.headless=true -jar <核心>`；现代 Forge/NeoForge 使用 `@…/unix_args.txt`。内存限制为 128M 到 16G，`-jar`、`-cp`、`-javaagent` 等高风险参数会被拒绝。
5. **环境变量：** 设置 `JAVA_HOME`、`HOME`、`TMPDIR`，并把运行环境里含 `.so` 的目录加入 `LD_LIBRARY_PATH`。
6. **关闭堆指针标记（libnotag）：** Android 的堆指针带标记（Tagged Pointer），HotSpot 会把它截断，导致 libc 在 `free()` 里中止（Java 8 必现，Java 17 在联网或安装器阶段也会出现）。应用通过 `LD_PRELOAD` 预加载一个很小的 `libnotag.so`，它在构造函数里调用 `mallopt(M_BIONIC_SET_HEAP_TAGGING_LEVEL, NONE)`，在 JVM 分配内存之前关闭标记。源码见 `app/src/main/assets/native/notag.c.txt`。
7. **Java 8 使用 G1：** AArch64 的 OpenJDK 8 解释器在 Android 上使用 Parallel 或 Serial 收集器会崩溃（`Field too big for insn`），所以默认加 `-XX:+UseG1GC`，除非你自己指定了收集器。
8. **进程管理：** 服务端由 Android 前台服务托管，标准输入输出接到控制台。

### Forge/NeoForge 路径兼容

当实例路径包含中文等非 ASCII 字符时，MSO 会将 Forge/NeoForge 依赖库放到共享的 ASCII 路径，并调整启动参数，尽量避免加载器在处理非 ASCII 路径时启动失败。Forge 52+ 还会根据安装时保存的版本信息及服务端依赖清单生成启动参数。该处理仍需结合具体加载器版本和 Android 设备进行实机验证。

### Java 版本选择

| Minecraft 版本 | 默认 Java |
| --- | --- |
| 1.16.5 及以下 | 8 |
| 1.17 – 1.20.4 | 17 |
| 1.20.5 及以上（26 之前） | 21 |
| 26 及以上 | 25 |

旧版本只能用 Java 8，新版本要求不低于推荐版本；现代 Forge/NeoForge 不能用 Java 8，启动前会检查并提示。

### 其他

- frpc 是原生程序，用同样的方式作为子进程运行；Linux 版会通过环境变量使用 Android 的系统证书目录。
- EasyTier 的 `easytier-core` 作为独立原生进程运行，使用 `--no-tun` 用户态网络栈，不需要 VPN 权限；应用会先解析节点域名，再将 IP 地址交给客户端。
- 文件访问同时使用实际路径（服务端运行）和 Android 的文档授权（SAF，安装和恢复）。

## 使用手册

完整的图文步骤见 **[使用手册](https://minaseshiu.github.io/McServerOne/)**（GitHub Pages，源文件在 [`docs/`](docs)）。

## 快速开始

1. 从 [Releases](https://github.com/MinaseShiu/McServerOne/releases) 下载最新正式版 APK 并安装（预发布版本可能包含未充分验证的功能）。
2. 首次使用时选择服务器文件保存位置并授予文件访问权限。
3. 创建实例，选择核心和 Minecraft 版本，按提示安装对应的 Java。
4. 下载核心，确认 EULA，启动服务器。
5. 需要外网联机时，在「内网穿透」页配置服务商和隧道。

## 要求与限制

- Android ARM64（`arm64-v8a`），最低 Android 8.0；**安装 Java 运行环境需要 Android 10 或更高**。
- 只管理 Java 版服务端，不支持 Bedrock Dedicated Server。
- Forge、NeoForge、Quilt 的安装需要从上游下载较多依赖，网络不好时可能失败。
- 后台运行会受系统省电、厂商策略、内存回收和温度影响；悬浮窗保活只是辅助，不能保证不被杀。建议把 MSO 加入电池优化例外。
- 手机资源有限，请合理设置视距、人数和备份周期。
- 运行中部分设置和配置文件会锁定，需先停止服务器再修改。
- 语言选择已支持跟随系统、简体中文和 English，但国际化仍在完善中，部分界面、弹窗或提示可能暂时未完成翻译。

## 开发与反馈

- 构建记录：[GitHub Actions](https://github.com/MinaseShiu/McServerOne/actions)（CI 产物仅用于测试）。
- 问题请到 [Issues](https://github.com/MinaseShiu/McServerOne/issues) 反馈，并附：应用版本和构建号、Android 版本、核心名称和版本、Java 版本、操作步骤、相关日志（提交前请去掉路径、地址、密钥等敏感内容）。

## 许可证

MC Server One（MSO）项目自身代码采用 **GNU General Public License v3.0（GPL-3.0-only）** 授权。完整许可证条款见仓库根目录的 [LICENSE](LICENSE)。

GPL-3.0 是强互惠自由软件许可证：允许个人和组织使用、修改、复制和分发软件，也允许商业使用或收费分发；分发受 GPL 覆盖的修改版本或衍生作品时，必须遵守 GPL-3.0 的对应源码提供、许可证和版权声明等要求。仅在本地修改和使用、没有向他人传递作品时，通常不触发分发源码义务。

本许可证仅适用于 MSO 项目自身受版权保护的部分。第三方库、运行环境、服务端核心及其他随附组件仍分别适用其各自的许可证和条款，请在使用或再分发时单独核对。

## 免责声明

Minecraft 及相关名称、核心和加载器的商标与知识产权归各自权利人所有。MC Server One 是独立第三方项目，与 Mojang Studios、Microsoft 无官方关联。请遵守 Minecraft 最终用户许可协议及各核心、模组和插件的许可条款。
