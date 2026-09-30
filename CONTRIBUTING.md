# Contributing to Vermeil Companion

Thank you for your interest in contributing to the **Vermeil Companion Mod**!

The companion mod is a multi-loader Minecraft: Java Edition client mod powering custom capes, cosmetics, and client integrations for [Vermeil Launcher](https://github.com/VermeilDev/Vermeil-Launcher).

---

## 🛠️ Architecture & Toolchains

The codebase is split into two distinct tiers:

1. **Modern Multi-Loader Matrix (`stonecutter/`)**:
   - Built with **Stonecraft 1.13.1** + **Stonecutter 0.9.8** + **Architectury Loom**.
   - Compiles across **Fabric** and **NeoForge** for Minecraft releases `1.21.11`, `26.1`, `26.2`, `26.3`.
   - Requires **JDK 25** (Adoptium Temurin).
   - Uses Stonecutter comments (`//? if fabric`, `//? if neoforge`). **Never delete commented lines**—they are active branches for other target versions.

2. **Legacy PvP Forge 1.8.9 (`forge/1.8.9/`) — Strictly Isolated**:
   - Uses classic **ForgeGradle 2** on **Gradle 3.1**, running on **JDK 8**.
   - Uses an ASM Coremod (`AbstractClientPlayer.getLocationCape` bytecode injection).
   - **Never attempt to merge Forge 1.8.9 into Stonecraft.** It must remain standalone.

---

## 💻 Building and Testing Locally

Ensure JDK 25 and JDK 8 are installed on your machine.

### Modern Matrix Build (Fabric & NeoForge)
```bash
cd stonecutter
./gradlew chiseledBuildAndCollect
```
Artifacts will be emitted to `stonecutter/build/libs/`.

To launch the test client:
```bash
./gradlew runClient
```

### Legacy Forge 1.8.9 Build
```bash
cd forge/1.8.9
./gradlew setupDecompWorkspace --no-daemon  # one-time decomp
./gradlew build --no-daemon
```

---

## 📝 Contribution Guidelines

1. **Conventional Commits**: Format commit messages using conventional prefixes:
   - `feat(stonecutter): ...` or `feat(cape): ...`
   - `fix(neoforge): ...`
   - `docs: ...`
2. **Zero Game-Loop Overhead**: Mod code must execute with zero tick latency. Use render-state extraction and dynamic texture registration instead of polling tick handlers.
3. **No Private Paths**: Never commit absolute user paths or machine-specific directories.
4. **Code of Conduct**: All participants must follow our [Code of Conduct](CODE_OF_CONDUCT.md).
