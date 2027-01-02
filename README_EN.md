# MC Server One

[简体中文](README.md) | **English**

**MC Server One (MSO)** is a Minecraft Java Edition server manager for Android ARM64 phones and tablets. Create, start, and manage servers directly on your Android device—without Termux or PRoot.

> **Project status: In active development.** The information below describes the current code. A successful CI build does not mean the app has been tested on every device; some features still need more real-device testing.

💬 **Community:** QQ group 1095107301 (usage help, feedback and testing; mostly Chinese). Bug reports and feature requests are also welcome as [Issues](https://github.com/MinaseShiu/McServerOne/issues).

## Features

- **Multiple instances:** Each instance stores its files and configuration separately. There is no fixed instance limit; the practical limit depends on storage and device performance.
- **Server software installation:** Vanilla, Paper, Fabric, Forge, NeoForge, Quilt, CatServer, and Arclight (a hybrid plugin-and-mod loader, primarily from its official download site, with GitHub Releases as a fallback). Choose by Minecraft version and optionally show or hide preview builds. Once an instance has a server core installed, its core type cannot be switched; create a new instance to use another core. If installation is interrupted, opening the instance again detects the incomplete installation and cleans up residual files while attempting to preserve worlds, plugins, mods, and configuration.
- **Java runtimes:** Manage Java 8, 17, 21, and 25. MSO selects a runtime automatically based on the Minecraft version, or you can assign one per instance. See [Technical details](#technical-details).
- **Console:** Start, stop, and restart servers; view live logs; send commands; use a full-screen console and a menu of common commands. Selecting a command only fills the input field—you confirm before it is sent.
- **Player management:** View online players, kick or ban players, manage OP status, and manage the whitelist.
- **Common settings:** Server name, player limit, port, difficulty, game mode, PvP, flight, whitelist, online-mode authentication, seed, view distance, and more. Settings affected by a running server are disabled while it is running; advanced configuration files have a separate entry.
- **Download sources:** Server cores, mods, and Java share three source choices: Auto, Official, and Mirror. The source selected in Settings is global. A specific choice on a download page takes precedence; Auto on the download page follows the global setting. If a core has no mirror (Paper, for example), choosing Mirror falls back to the official source.
- **App updates:** Check GitHub for newer stable releases (pre-releases are ignored) and download updates in the app. Downloads follow the global source setting and are verified for SHA-256 when available, package name, matching signature, and build number before the system installer is opened. Updates are not installed while a server is running.
- **Worlds and backups:** Switch, import, export (ZIP), delete, and download CurseForge worlds. Worlds support manual and automatic backups (before startup, after shutdown, and periodically while running). The current world is backed up automatically before restoration. MSO also supports full-instance backups: create, export, and delete backups; restore as a new instance or overwrite the original. An instance can be backed up before deletion, and the current instance is backed up automatically before an overwrite restore. The Backups tab switches between world backups and full-instance backups (named by core-version), and backups can be imported. World downloads have a detail page (description, screenshots, file picker) with switch / replace / import-only modes.
- **Mods:** Search Modrinth and CurseForge in the app. Fabric API dependencies are added automatically when needed. Choose Auto, Mirror, or Official as the download source. The detail page shows the description, screenshots, a version picker (filterable by Release/Beta/Alpha) and dependency switches; installed mods are marked **Installed**. Searches race the mirror and official sources and are cached.
- **Tunneling / Direct connect:** Tunnels via SakuraFrp, OpenFrp, ChmlFrp, and EasyTier; experimental direct connect checks IPv6/IPv4 and UPnP and can set up Cloudflare DNS. See [Tunneling](#tunneling).
- **Languages:** Follow system language, Simplified Chinese, or English. The main interface is being localized progressively; some pages and messages may still be untranslated.
- **Other:** Light and dark themes, an overlay window to help keep the app alive, and a hidden local Shell (open it by completing the gear animation in the Settings navigation bar five times; no root access, limited to the app's own permissions).

> World backups protect only world saves. Full-instance backups preserve instance files and configuration for migration or restoration. Periodic world backups while the server is running ask the server to save the world first, which may cause a brief pause.

## Tunneling

The page has two tabs, **Tunnel** and **Direct connect**; the selected tab is remembered. The Tunnel tab is divided into **Console / Providers / Tunnels** and supports SakuraFrp, OpenFrp, ChmlFrp, and EasyTier.

- **Console:** Connection status, start/stop controls, public address (copyable), a “start and stop with server” option, and a log preview. If a prerequisite is missing, MSO explains what is needed and provides a shortcut to the relevant page.
- **Providers:** SakuraFrp, OpenFrp, ChmlFrp, and EasyTier. Each provider's configuration is stored separately. ChmlFrp supports adding a configuration by pasting its configuration file; multiple configurations can be saved, enabled, or deleted independently. EasyTier lets you create or customize a room and generate invitation details for friends; you can also switch to a **Terracotta** room that produces a room code, which players enter in HMCL, PCL-CE, FCL, ZL2 or any other client that supports Terracotta.
- **Tunnels:** Tunnel selections are saved per server instance, so each server remembers its own tunnel. MSO checks whether the tunnel's local port matches the server port.

| Provider | Credential | Notes |
| --- | --- | --- |
| SakuraFrp | Access key | Provides an Android frpc client |
| OpenFrp | 32-character user key | The official client is Linux-only; MSO validates it and performs a test run before enabling it |
| ChmlFrp | ChmlFrp configuration file | Supports pasted configurations and multiple saved profiles; client version and node compatibility may affect connectivity |
| EasyTier | Room network name and secret | Virtual LAN; supports custom peers, host virtual IP, a secure-mode switch (off by default), and a copyable invitation; no VPN permission required |
| EasyTier · Terracotta | Room code | Host side of Terracotta (Scaffolding protocol): generates a `U/XXXX-XXXX-XXXX-XXXX` room code and uses the Terracotta public nodes; players need no manual network setup, and the room page lists who is online |

Provider credentials and the EasyTier room secret are encrypted with Android Keystore and masked in logs. EasyTier uses a user-space network stack and does not request VPN permission; connectivity still depends on peers, network conditions, and Android background-process policies. FRP providers require your own account and tunnel. Client downloads use GitHub mirrors (ranked by a background speed test, cached, with automatic fallback) and can be cancelled; an OpenFrp frpc older than the latest official version is refused with an update prompt.

### Direct connect (experimental)

Meant for an idle phone left at home on Wi-Fi:

- **Check:** A verdict card says whether direct connection is possible. It detects public IPv6, public IPv4 and carrier-grade NAT (100.64.0.0/10, which cannot accept inbound connections), and self-tests the local port while the server runs.
- **UPnP:** Creates and renews a port mapping on routers that support it and shows the external address.
- **Domain:** Creates Cloudflare A/AAAA records, optionally a `_minecraft._tcp` SRV record (so the port can be omitted), and can update DNS automatically after the server starts. The API token is encrypted with Android Keystore and never logged.
- **Limits:** Inbound connections depend on your network. Mobile data usually blocks them, home gateway firewalls may block inbound IPv6, and friends need IPv6 too when using it. Use a tunnel when these conditions are not met.

## Technical details

### Running Java on Android

MSO launches the JVM directly as a child process; it does not use a virtual machine or container layer.

1. **Runtime sources:** Android ARM64 OpenJDK builds for Java 8, 17, 21, and 25 are obtained from community-maintained builds on GitHub Releases. MSO pins download URLs and SHA-256 hashes and provides multiple mirrors. Manage runtimes (download, reinstall, or delete, and check storage usage) in the **Java Runtime** panel in Settings. Runtimes are extracted to the app's private `runtimes/jre-<version>` directory.
2. **Installation verification:** MSO verifies SHA-256, checks that `bin/java` and `libjvm.so` are AArch64 ELF files, checks the version in the `release` file, and runs `java -version` (20-second timeout). Installation is rejected if a check fails.
3. **Executing programs from the app's private directory:** The app's `targetSdk` is fixed at 28. Starting with Android 10, apps targeting API 29 or later cannot execute files from their own private directories. Keeping the target SDK at 28 allows MSO to launch `java` directly from its app directory. Therefore, installing a Java runtime requires **Android 10 (API 29) or later**. This trade-off also means the app is not suitable for Google Play distribution.
4. **Launch command:** MSO runs `java -Xms… -Xmx… [custom JVM arguments] -Djava.io.tmpdir=… -Duser.home=… -Djava.awt.headless=true -jar <core>` in the instance directory. Modern Forge/NeoForge uses `@…/unix_args.txt`. Memory limits range from 128 MB to 16 GB. High-risk arguments such as `-jar`, `-cp`, and `-javaagent` are rejected when entered as custom arguments.
5. **Environment variables:** Sets `JAVA_HOME`, `HOME`, and `TMPDIR`, and adds runtime directories containing `.so` files to `LD_LIBRARY_PATH`.
6. **Disabling heap pointer tagging (libnotag):** Android uses tagged heap pointers. HotSpot may truncate these pointers, causing Bionic libc to abort inside `free()` (reproducible with Java 8 and also seen with Java 17 during networking or installer operations). Before the JVM allocates memory, MSO preloads a small `libnotag.so` through `LD_PRELOAD`. Its constructor calls `mallopt(M_BIONIC_SET_HEAP_TAGGING_LEVEL, NONE)` to disable heap tagging. Source: `app/src/main/assets/native/notag.c.txt`.
7. **G1 for Java 8:** The AArch64 OpenJDK 8 interpreter can crash on Android with the Parallel or Serial garbage collector (`Field too big for insn`). MSO therefore enables `-XX:+UseG1GC` by default unless you specify another collector.
8. **Process management:** The server runs under an Android foreground service, with standard input and output connected to the console.

### Forge/NeoForge path compatibility

When an instance path contains non-ASCII characters, such as Chinese characters, MSO places Forge/NeoForge libraries in a shared ASCII-only directory and adjusts the launch arguments to help avoid loader startup failures caused by non-ASCII paths. For Forge 52+, launch arguments are also generated from the saved version metadata and the server-side dependency list. This handling still needs real-device testing with specific loader versions.

### Java version selection

| Minecraft version | Default Java |
| --- | --- |
| 1.16.5 and earlier | 8 |
| 1.17 – 1.20.4 | 17 |
| 1.20.5 and later (before 26) | 21 |
| 26 and later | 25 |

Older Minecraft versions can only use Java 8. Newer versions require at least the recommended Java version. Modern Forge/NeoForge cannot use Java 8; MSO checks the runtime before startup and displays a warning when necessary.

### Other implementation details

- frpc is a native executable launched as a child process in the same way. For Linux builds, environment variables are used to access Android's system certificate directory.
- EasyTier's `easytier-core` runs as a separate native process with the `--no-tun` user-space network stack, so no VPN permission is required. MSO resolves peer hostnames first and passes their IP addresses to the client.
- File access uses both real filesystem paths (for running servers) and Android's Storage Access Framework (SAF) document permissions (for installation and restoration).

## User manual

A step-by-step user manual (Simplified Chinese for now) is published at **[minaseshiu.github.io/McServerOne](https://minaseshiu.github.io/McServerOne/)**; its source is in [`docs/`](docs).

## Quick start

1. Download and install the latest stable APK from [Releases](https://github.com/MinaseShiu/McServerOne/releases). Pre-release builds may contain features that have not been fully tested.
2. On first launch, choose where server files will be stored and grant the required file access.
3. Create an instance, choose a server core and Minecraft version, and install the required Java runtime when prompted.
4. Download the core, accept the EULA, and start the server.
5. To allow players outside your local network to connect, configure a provider and tunnel on the **Tunneling** page.

## Requirements and limitations

- Android ARM64 (`arm64-v8a`), Android 8.0 or later. **Installing a Java runtime requires Android 10 or later.**
- Manages Minecraft Java Edition servers only; Bedrock Dedicated Server is not supported.
- Installing Forge, NeoForge, and Quilt requires downloading many upstream dependencies and may fail on unstable networks.
- Background execution is affected by battery-saving settings, vendor-specific policies, memory reclamation, and device temperature. The overlay window is only an aid and cannot guarantee that Android will keep the app alive. Exempt MSO from battery optimization if possible.
- Mobile devices have limited resources. Set view distance, player count, and backup intervals accordingly.
- Some settings and configuration files are locked while the server is running. Stop the server before changing them.
- System language, Simplified Chinese, and English are available, but localization is still in progress. Some screens, dialogs, and messages may not yet be translated.

## Development and feedback

- Build history: [GitHub Actions](https://github.com/MinaseShiu/McServerOne/actions) (CI artifacts are for testing only).
- Report issues through [GitHub Issues](https://github.com/MinaseShiu/McServerOne/issues). Include the app version and build number, Android version, server core and version, Java version, reproduction steps, and relevant logs. Remove sensitive information such as file paths, addresses, and keys before submitting logs.

## License

The code of MC Server One (MSO) itself is licensed under the **GNU General Public License v3.0 (GPL-3.0-only)**. See the [LICENSE](LICENSE) file in the repository root for the complete terms.

GPL-3.0 is a strong copyleft free-software license. It allows individuals and organizations to use, modify, copy, and distribute the software, including for commercial purposes and paid distribution. When distributing modified versions or derivative works covered by GPL, distributors must comply with the applicable GPL-3.0 requirements, including providing the Corresponding Source and retaining license and copyright notices. Merely modifying and using the software privately, without conveying it to others, generally does not trigger the source-distribution obligations.

This license applies only to the portions of the MSO project that are copyrighted by the project. Third-party libraries, runtimes, server software, and other bundled components remain subject to their respective licenses and terms; review those separately before use or redistribution.

## Disclaimer

Minecraft and the related names, server software, and loaders are trademarks and intellectual property of their respective owners. MC Server One is an independent third-party project and is not affiliated with or endorsed by Mojang Studios or Microsoft.
