# MC Server One

MC Server One is an Android application for managing Minecraft Java Edition dedicated servers on ARM64 Android devices.

## Current version

Version 0.1.2 is an early, actively developed release. Current project capabilities include:

- Jetpack Compose / Material 3 interface with home, server management, and settings navigation.
- Independent server instances and per-instance configuration.
- Vanilla, Paper, Fabric, and Quilt server core selection and installation flows.
- Android ARM64 Java runtime downloads for Java 8, 17, and 21, with SHA-256 verification and installation checks.
- Kotlin foreground service using `ProcessBuilder` to launch the server process directly.
- Live server console input/output and graceful `stop` command handling.
- Per-instance Xms/Xmx, custom JVM arguments, and Minecraft server arguments.
- Persistent theme and appearance preferences.

Java 25 is not included yet. Minecraft releases that require Java 25 or newer are not currently supported.

## Java compatibility

The runtime manager currently offers:

| Java runtime | Typical Minecraft versions |
| --- | --- |
| Java 8 | 1.16.5 and older |
| Java 17 | 1.18–1.20.4 (also suitable for 1.17.x) |
| Java 21 | 1.20.5–1.21.x |

The exact requirement can vary by server core, loader, and mod. The app blocks launch when the detected Minecraft version requires a newer Java major version than the selected runtime.

Runtime archives are downloaded on demand to app-private storage. The app verifies SHA-256, Java version metadata, and ARM64 ELF architecture before accepting an installation.

## Build

GitHub Actions builds the debug APK when code is pushed to `main`. The APK artifact is named `MC-Server-One-debug-APK`.

## Technical baseline

- Kotlin
- Jetpack Compose and Material 3
- Android Gradle Plugin
- Minimum Android version: API 26
- Target Android version: API 28 (kept for the current private-directory Java executable strategy)
- Native ABI filter: `arm64-v8a`
- Java bytecode target: 17

## Storage and safety

Server world files remain in the user-selected server storage directory. Java runtimes are installed separately in app-private storage. The Minecraft EULA is not accepted automatically; the user must explicitly confirm it before the app writes `eula=true`.

## Project scope

This is a personal-interest project. Features are being added incrementally and should be treated as experimental until tested on the target Android device. A successful CI build does not replace on-device verification.
