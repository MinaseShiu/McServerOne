# MC Server One

**MC Server One** 是面向 Android ARM64 手机和平板的 Minecraft Java Edition 服务端管理器。可创建实例、安装服务端核心、管理 Java 环境，并通过控制台启动和管理服务器。

> 项目仍在持续开发中。GitHub Actions 构建成功不代表已在所有设备上完成实机验证。

## 主要功能

- 支持多个独立服务端实例。
- 支持 Vanilla、Paper、Fabric、Forge、NeoForge、Quilt、CatServer。
- 提供 Java 8、17、21、25 ARM64 运行环境下载与管理。
- 支持核心下载源选择、部分镜像源及 SHA-256 校验。
- 支持控制台启动、停止服务器和发送命令。
- 提供隐藏的本地 Shell 终端：在设置导航栏连续完成 5 次齿轮动画可进入；应用权限范围内执行，不提供 Root 权限。
- 支持常见服务端配置编辑，以及调用手机文件管理器打开世界、插件和模组目录。
- 支持浅色、深色和跟随系统主题。

## 使用方式

1. 安装 APK，选择服务器文件的保存目录并授权。
2. 创建实例，选择服务端核心和 Minecraft 版本。
3. 按提示安装适用的 Java 运行环境。
4. 下载核心、确认 Minecraft EULA，然后启动服务器。

## 联机限制

**当前版本不支持远程联机功能，也不会自动配置公网访问。** 若要让外网玩家连接，需要自行使用第三方 FRP 软件建立内网穿透；也可以通过 Termux 自行配置和运行 FRP 代理。请自行配置映射地址、端口及相关安全策略。

## 平台与限制

- 目前仅支持 Android ARM64（`arm64-v8a`），最低 Android 8.0（API 26）。
- Forge、NeoForge、Quilt 安装时仍需从上游站点下载依赖，可能受网络和设备环境影响。
- Android 厂商的后台限制、省电策略和内存管理可能影响长时间运行的服务器。
- 一个实例安装核心后不支持直接更换核心；如需其他核心，请新建实例。
- 请定期备份世界和重要配置。

## 构建与下载

- 仓库：<https://github.com/MinaseShiu/McServerOne>
- Actions：<https://github.com/MinaseShiu/McServerOne/actions>
- 成功的 Actions 运行会提供 `MC-Server-One-debug-APK` Artifact。进入成功的构建记录，在 Artifacts 区域下载 APK。
- 普通 CI 版本号基于最新正式版和构建编号生成；推送 `v*` 标签时使用标签作为正式版本号。

## 免责声明

Minecraft 及相关核心、加载器的名称和商标归各自权利人所有。本项目为独立第三方工具，与 Mojang Studios / Microsoft 无官方关联。
