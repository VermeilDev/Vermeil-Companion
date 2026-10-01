# Vermeil Companion — Architecture & Development Rule

**Vermeil Companion** is the in-game Minecraft: Java Edition client mod for the [Vermeil Launcher](https://github.com/VermeilDev/Vermeil-Launcher). It provides animated capes, cosmetics, and client integrations with zero game-loop latency.

> **Workspace Context:** This repository (`VermeilDev/vermeil-companion`) is a separate Antigravity workspace resource alongside the launcher repo. When the user says "add a folder to the workspace," they mean **register it in the Antigravity project config** (`~/.gemini/config/projects/<id>.json`), NOT copy files into this directory.

## Structure

```
vermeil-companion/
├── stonecraft/           # Modern multi-loader (Fabric & NeoForge) via Stonecraft/Stonecutter
│   ├── src/              # Shared Java source (preprocessed by Stonecutter)
│   ├── versions/         # Per-version dependency manifests
│   ├── build.gradle.kts  # Stonecraft central build script
│   └── settings.gradle.kts
├── forge/1.8.9/          # Legacy PvP coremod (Java 8, ForgeGradle 2, ASM)
├── .github/workflows/    # CI release pipeline
├── CHANGELOG.md
└── README.md
```

## Key Rules

1. **Stonecutter preprocessor comments (`//? if ...`) are NOT dead code.** They are active in other version-loader target nodes. Never delete them.
2. **Forge 1.8.9 is PERMANENTLY ISOLATED.** Never merge it into Stonecraft. Different Java version (8 vs 25), different mappings (MCP vs Mojang), different toolchain.
3. **Always use the `stonecraft` skill** when working on `stonecraft/` files.
4. **Mod id:** `vermeil`. **Package root:** `com.vermeil`.
5. **Distribution:** Download-on-demand via GitHub Releases. Jars never ship inside the launcher binary.
6. **Single Canonical Mechanism & Code Restraint:** When a workflow or subsystem is superseded, maintain one canonical mechanism rather than keeping duplicate parallel structures. Never eagerly delete shared helpers, utilities, or preprocessor branches (`//? if ...`) merely because an active target doesn't call them.
