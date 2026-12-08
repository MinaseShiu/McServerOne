# MC Server One

MC Server One is an Android app project for managing Minecraft Java server files from an ARM64 Android phone.

## Current status

Version 0.1.0 is an early project foundation. It currently provides:
- A Jetpack Compose / Material 3 interface in Chinese.
- Android's folder picker for choosing a public storage location.
- Creation of a server folder skeleton:
  - `MC Server One/servers/server-001/`
  - `plugins/`, `mods/`, `logs/`, and `world/`
  - `eula.txt` (created with `eula=false`)
  - `server.properties`

**This version does not yet download or launch Minecraft server software, install Java, or run a server.** Those capabilities will be developed in later stages and tested on real ARM64 Android devices.

## Build

The GitHub Actions workflow builds a debug APK when code is pushed to `main`, and can also be started manually from the Actions tab.

The APK is uploaded as the workflow artifact named `MC-Server-One-debug-APK`.

## Technical baseline

- Kotlin
- Jetpack Compose and Material 3
- Android Gradle Plugin
- Minimum Android version: API 26
- Target Android version: API 35
- Native ABI filter: `arm64-v8a`
- Java bytecode target: 17

## Planned work

1. Improve storage permission handling and server directory management.
2. Add server software selection and safe download/install flows.
3. Add a compatible Java runtime manager for ARM64 Android.
4. Add server process lifecycle management and a live console.
5. Add plugin/mod management, backups, and additional server types.
6. Evaluate an optional PRoot + Ubuntu ARM64 environment for server software that needs a glibc-based userspace.

Large runtimes, Linux root filesystems, and server JAR files are intended to be downloaded on demand rather than bundled wholesale into the APK.

## Contributors

- [MinaseShiu](https://github.com/MinaseShiu) - project author and maintainer
- Claude (Anthropic AI assistant) - build fixes (Kotlin string template errors) and development assistance
