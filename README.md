<div align="center">

# Vermeil Companion Mod ✦

**The official Minecraft: Java Edition client companion mod for the [Vermeil Launcher](https://vermeillauncher.app/).**

[![License](https://img.shields.io/badge/license-GPL--3.0-10b981?style=flat-square&logo=gnu&logoColor=white&labelColor=181622)](LICENSE)
[![Loaders](https://img.shields.io/badge/loaders-Fabric%20%7C%20NeoForge%20%7C%20Forge-24c8db?style=flat-square&labelColor=181622)](#supported-matrix)
[![Java](https://img.shields.io/badge/java-8%20%26%2025-b07219?style=flat-square&logo=openjdk&logoColor=white&labelColor=181622)](#toolchains)
[![Launcher](https://img.shields.io/badge/launcher-Vermeil%20Launcher-8b5cf6?style=flat-square&labelColor=181622)](https://github.com/VermeilDev/Vermeil-Launcher)

</div>

---

### 🌟 Overview

The **Vermeil Companion Mod** is a lightweight, zero-overhead client mod that connects running Minecraft instances directly to the Vermeil desktop launcher. It enables real-time custom cape rendering, seamless settings synchronization, and launcher client integration without degrading render performance or introducing game-loop stutter.

---

### ✨ Features

* 🎴 **Custom Cape Rendering:** Renders custom static and animated player capes designed in the launcher's 3D Character Studio.
* ⚡ **Zero-Overhead Memory Footprint:** Uses native texture registration and render-state extraction rather than intrusive tick handlers.
* 🎛️ **Launcher Sync:** Seamlessly reads instance settings and runtime flags via `-Dvermeil.dataDir`.
* 🛡️ **PvP & Camera Ergonomics:** Smooth dynamic FOV adjustments and client options backported to legacy PvP versions.
* 🌐 **Multi-Loader Support:** First-class support for modern Fabric, NeoForge, and legacy 1.8.9 PvP Forge.

---

### 🗺️ Supported Matrix

| Project | Minecraft Versions | Loaders | JDK | Hook Mechanism |
| :--- | :--- | :--- | :---: | :--- |
| **`stonecutter/`** | 26.1, 26.2, 26.3, 1.21.11 | **Fabric**, **NeoForge** | 25 | Render-state injection (`AvatarRenderer.extractRenderState`) |
| **`forge/1.8.9/`** | 1.8.9 | **Forge** | 8 | ASM Coremod redirect (`AbstractClientPlayer.getLocationCape`) |

---

### 🛠️ Toolchains & Building

#### 1. Modern Multi-Loader (`stonecutter/`)
Requires **JDK 25** (Adoptium / Temurin) and Gradle wrapper.

```bash
cd stonecutter

# Build all Fabric & NeoForge jars into build/libs/
./gradlew chiseledBuildAndCollect

# Run modern development test client
./gradlew runClient
```

#### 2. Legacy Forge 1.8.9 (`forge/1.8.9/`)
Requires **JDK 8** and classic ForgeGradle 2.

```bash
cd forge/1.8.9

# One-time bootstrap & MCP decomp workspace
./gradlew setupDecompWorkspace --no-daemon

# Build legacy Forge jar into build/libs/
./gradlew build --no-daemon
```

---

### 🚀 Distribution & Launcher Lifecycle

Vermeil uses a **download-on-demand** architecture:
1. Every release tag (`v*`) triggers GitHub Actions to compile all project targets.
2. A cryptographic `companion-manifest.json` is generated with SHA-1 hashes, file sizes, and loader compatibility.
3. The Vermeil desktop launcher fetches the manifest at launch, verifies the matching jar via SHA-1, and places it into the instance's `.minecraft/mods/` directory.

---

### 💖 Acknowledgements & Built With

The Vermeil Companion Mod builds on the incredible tooling created by the Minecraft modding community:
* **[Stonecraft](https://stonecraft.meza.gg/)** by [meza](https://github.com/meza) — Modern multi-loader and multi-version Gradle workspace orchestration.
* **[Stonecutter](https://github.com/kikugie/stonecutter)** by [kikugie](https://github.com/kikugie) — Active version controller, conditional preprocessor, and matrix compiler.
* **[Architectury Loom](https://github.com/architectury/architectury-loom)** — Advanced Gradle plugin for modern Minecraft mod compilation.
* **[Fabric](https://fabricmc.net/)**, **[NeoForge](https://neoforged.net/)**, and **[Minecraft Forge](https://files.minecraftforge.net/)** — Mod loader foundations.

---

### 📜 License

Licensed under the **GNU General Public License v3.0** (GPL-3.0). See [LICENSE](LICENSE) for details.
