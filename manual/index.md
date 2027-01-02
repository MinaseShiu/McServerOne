---
title: 首页
layout: home
nav_order: 1
---

<div class="hero">
<h1>MC Server One</h1>
<p class="tagline">在手机上开一台 Minecraft Java 服务器</p>
<p class="sub">直接在 Android ARM64 手机或平板上创建、启动和管理服务器，不需要 Termux 或 PRoot。</p>
<div class="hero-btns"><a class="btn brand" href="install.html">快速上手</a><a class="btn" href="https://github.com/MinaseShiu/McServerOne/releases" target="_blank" rel="noopener">下载 APK</a></div>
</div>

<div class="features">
<div class="feature"><h3>多实例多核心</h3><p>Vanilla、Paper、Fabric、Forge、NeoForge、Quilt、CatServer、Arclight。</p></div>
<div class="feature"><h3>自动管理 Java</h3><p>按 Minecraft 版本自动安装并选择 Java 8 / 17 / 21 / 25。</p></div>
<div class="feature"><h3>一键联机</h3><p>内置 SakuraFrp、OpenFrp、ChmlFrp 和 EasyTier。</p></div>
<div class="feature"><h3>备份与模组</h3><p>世界与实例备份，应用内搜索 Modrinth 与 CurseForge。</p></div>
</div>

## 什么是 MSO

**MC Server One（MSO）** 让你直接在 Android ARM64 手机或平板上创建、启动和管理 Minecraft Java 版服务器，不需要 Termux 或 PRoot。

这份手册按“从零开始”的顺序编写：先安装，再建服、开服，最后联机和日常维护。第一次使用建议从头读到「联机」，其余章节按需查阅。

{: .note }
MSO 仍在持续开发中。CI 构建成功不代表已在所有设备上验证，遇到问题请先看 [常见问题与排错](troubleshooting)，仍无法解决再到 [Issues](https://github.com/MinaseShiu/McServerOne/issues) 反馈。

## 你需要什么

| 项目 | 要求 |
| --- | --- |
| 设备 | Android ARM64（`arm64-v8a`）手机或平板 |
| 系统 | 最低 Android 8.0；**安装 Java 运行环境需要 Android 10 或更高** |
| 存储 | 服务器核心、Java、世界和备份都占空间，建议预留数 GB |
| 网络 | 下载核心、模组和 Java 需要联网；让朋友加入需要联机方案，见 [联机](tunnel) |

## 章节导航

1. [安装与首次设置](install)：安装 APK、授权存储位置、后台运行设置
2. [创建实例并安装核心](create)：选核心和版本、安装 Java、下载来源
3. [启动与控制台](run)：开服、停服、命令、玩家名单
4. [服务器设置](settings)：名称、端口、难度、内存和启动参数
5. [世界与备份](worlds)：切换世界、自动备份、完整实例备份
6. [模组与插件](mods)：搜索并安装 Modrinth、CurseForge 内容
7. [联机](tunnel)：SakuraFrp、OpenFrp、ChmlFrp、EasyTier、陶瓦联机、公网直连
8. [应用设置与更新](app-settings)：主题、语言、下载来源、检查更新
9. [常见问题与排错](troubleshooting)

遇到问题或想反馈，欢迎加入 QQ 交流群 1095107301，或到 [GitHub Issues](https://github.com/MinaseShiu/McServerOne/issues) 提问。
