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

The **Vermeil Companion Mod** is a lightweight, zero-overhead client mod that connects running Minecraft instances directly to the Vermeil desktop launcher. It delivers real-time 3D Title Screen dioramas, Obsidian Studio in-game menus, a unified searchable settings hub (`RShift`), custom cape rendering, lightweight QoL utilities, and live launcher theme synchronization without degrading gameplay performance.

---

### ✨ Features

* 🏔️ **3D Voxel Title Dioramas & Lobby Soundtrack:** Real-time depth-tested 3D scenes (Cherry Shrine, Snowy Village, Lush Cave) with 3D extruded clouds, radial firelight, ambient particles, your live mouse-tracking player character, and a built-in 4-track ambient lobby soundtrack with a rotating pixel vinyl player — automatically released and silenced in-world.
* 🖥️ **Obsidian Studio Menus & Unified Settings (`RShift`):** Custom Title, Pause, World Select, and Multiplayer screens paired with a centered searchable settings hub covering Vermeil options, vanilla controls/video/audio/packs/language, and third-party mod screens.
* 🎴 **Custom Cape Rendering:** Renders custom static and animated player capes designed in the launcher's 3D Character Studio with full cloth-physics mod compatibility.
* 🔭 **Lightweight QoL & Minimal HUD:** Smooth camera zoom (`Hold C`), Fullbright, Low Fire overlay reduction, Dynamic FOV control across all versions, and an optional compact HUD pill.
* 🎨 **Live Launcher Sync:** Automatically syncs accent themes, capes, and runtime settings via `-Dvermeil.dataDir`.
* 🌐 **Multi-Loader Support:** First-class support for modern Fabric, Quilt, NeoForge (`1.21.11`, `26.3`, `26.4`), and legacy `1.8.9` Forge.

---

### 🗺️ Supported Matrix

| Project | Minecraft Versions | Loaders | JDK | Hook Mechanism |
| :--- | :--- | :--- | :---: | :--- |
| **`stonecraft/`** | 26.4, 26.3, 1.21.11 | **Fabric**, **NeoForge** | 25 | Render-state injection (`AvatarRenderer.extractRenderState`) |
| **`forge/1.8.9/`** | 1.8.9 | **Forge** | 8 | ASM Coremod redirect (`AbstractClientPlayer.getLocationCape`) |

---

### 🛠️ Toolchains & Building

#### 1. Modern Multi-Loader (`stonecraft/`)
Requires **JDK 25** (Adoptium / Temurin) and Gradle wrapper.

```bash
cd stonecraft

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

* **Source Code:** Licensed under the **GNU General Public License v3.0** (GPL-3.0). See [LICENSE](LICENSE) for details.
* **Bundled Lobby Music (`assets/vermeil/sounds/music/*.ogg`):** Dedicated to the public domain under **CC0 1.0 Universal** — free to use in videos, streams, and gameplay with zero Content ID / DMCA restrictions. See [AUDIO-LICENSE.md](AUDIO-LICENSE.md) for provenance, SHA-256 hashes, and the deterministic DSP generator script ([`scripts/gen-lobby-music.mjs`](scripts/gen-lobby-music.mjs)).
