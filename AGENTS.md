# Vermeil Companion — Master Agent & Architecture Guide

**Vermeil Companion** is the official in-game Minecraft: Java Edition client mod for the [Vermeil Launcher](https://github.com/VermeilDev/Vermeil-Launcher). It provides animated capes, cosmetics, and client integrations with zero game-loop latency.

This document is the single source of truth for AI agents (Antigravity, Gemini) and the project maintainer when working within `vermeil-companion`.

> **Workspace Terminology & Multi-Repository Architecture:**
> 1. **Multi-Repository Architecture:** When working with sibling repositories, configure workspace or project resources to reference sibling directories rather than copying external project files into the companion mod directory.
> 2. **Desktop Launcher Boundary Invariant:** The client companion mod codebase (`vermeil-companion`) is strictly Java, Gradle, Stonecraft / Stonecutter, and ForgeGradle 2. The desktop launcher is maintained in its dedicated sibling repository ([`VermeilDev/Vermeil-Launcher`](https://github.com/VermeilDev/Vermeil-Launcher)) in Rust (Tauri 2) and SolidJS (TypeScript).
>    - All Rust backend logic, Tauri IPC commands, SolidJS UI screens, and Tactile Bento CSS live exclusively in `Vermeil-Launcher`.
>    - All Java mod source code, Mixins, ASM transformers, and Gradle build scripts live exclusively in `vermeil-companion`.
>    - If a user prompt asks to edit, debug, or build the desktop launcher, operate directly in the `Vermeil-Launcher` sibling workspace (`../Vermeil-Launcher`).
>    - Within the launcher repo, this companion mod is strictly a runtime download dependency consumed via `launcher/src-tauri/src/services/companion_mod.rs`.

---

## 1. Core Philosophy: "Ponytail" Lazy Senior Dev Mode

*(Efficiency philosophy and decision ladder adapted from [DietrichGebert/ponytail](https://github.com/DietrichGebert/ponytail) by Dietrich Gebert).*

Lazy means efficient, not careless. The best code is the code never written.

### The Ladder (stop at the first rung that holds):
1. **Does this need to be built at all?** (YAGNI)
2. **Does it already exist in this codebase?** Reuse existing helpers, utils, or Mixin targets.
3. **Does the standard library or Minecraft client already do this?** Use it.
4. **Does a native engine feature cover it?** Use it.
5. **Does an already-installed dependency solve it?** Use it.
6. **Can this be one line?** Make it one line.
7. **Only then:** write the minimum code that works.

### Java Modding Invariants:
- **Stonecutter Preprocessor Preservation:** Stonecutter preprocessor comments (`//? if ...`) are **NOT** dead code. They are active in alternative version-loader target nodes. Never delete them merely because the currently selected target doesn't execute them.
- **Root Cause over Symptomatic Fixes:** If a Mixin target fails across Minecraft versions, investigate the underlying game engine refactor (e.g. `AvatarRenderer.extractRenderState` in 26.x vs `RenderPlayer` in legacy) rather than adding redundant wrapper Mixins.
- **Zero Game-Loop Overhead:** Never insert heavy computation, file I/O, or blocking network calls into client tick loops or render methods (`render`, `extractRenderState`, `tick`). All data hydration happens asynchronously or at instance startup.
- **Code Preservation:** Never eagerly delete shared helpers or utility methods across `com.vermeil` packages. Verify all target nodes before removing code.

---

## 2. Project Architecture & Loader Isolation

```
vermeil-companion/
├── stonecraft/              # Modern multi-loader (Fabric & NeoForge) via Stonecraft & Stonecutter
│   ├── src/                 # Shared Java source (preprocessed by Stonecutter)
│   ├── versions/            # Per-version dependency manifests (1.21.11, 26.1, 26.2, 26.3)
│   ├── build.gradle.kts     # Stonecraft central build script
│   └── settings.gradle.kts
├── forge/1.8.9/             # Legacy PvP coremod (Java 8, ForgeGradle 2, ASM transformer)
├── scripts/                 # Verification and privacy check scripts
│   └── check-privacy.mjs    # Secret, token, and absolute path hygiene scanner
├── .agents/skills/          # Mod-specific AI skills (stonecraft, minecraft-mod)
├── .github/workflows/       # Automated CI build and release pipelines
├── CHANGELOG.md             # Living changelog
├── CONTRIBUTING.md          # Closed contribution policy
└── README.md                # Public project overview
```

### Modern Multi-Loader (`stonecraft/`) vs Legacy Forge 1.8.9 (`forge/1.8.9/`):

1. **Modern Multi-Loader (`stonecraft/`)**:
   - Powered by **Stonecraft** and **Stonecutter**.
   - Unifies modern Minecraft releases across **Fabric** and **NeoForge** (1.21.11, 26.1, 26.2, 26.3) with a single shared Java codebase and conditional preprocessor comments (`//? if fabric`, `//? if neoforge`).
   - Matrix builds are compiled with a single command: `.\stonecraft\gradlew.bat -p stonecraft chiseledBuildAndCollect`.
   - **Always use the `stonecraft` skill** when working on files under `stonecraft/`.

2. **Legacy PvP Forge 1.8.9 (`forge/1.8.9/`) — STRICTLY ISOLATED**:
   - Forge 1.8.9 requires Java 8, Gradle 3.1, ForgeGradle 2.1, MCP mappings (`stable_22`), and an ASM Coremod (`AbstractClientPlayer.getLocationCape` redirect).
   - **PERMANENT RULE**: NEVER attempt to import, merge, or unify Forge 1.8.9 into Stonecraft. Stonecraft requires Java 17+ and Mojang official mappings (1.14.4+). Forge 1.8.9 must remain completely standalone in `forge/1.8.9/`.

### Active Targets Matrix:

| Project | Minecraft Range | Loader | Java Toolchain | Hook Mechanism |
| :--- | :--- | :--- | :--- | :--- |
| `stonecraft/` | 1.21.11, 26.1, 26.2, 26.3 | Fabric & NeoForge | JDK 25 (Temurin) | `AvatarRenderer.extractRenderState` / DynamicTexture |
| `forge/1.8.9/` | 1.8.9 | Forge | JDK 8 | ASM coremod redirect of `getLocationCape` |

---

## 3. Launcher Integration & IPC Contract

The companion mod interacts with `Vermeil-Launcher` via a lightweight, local-only filesystem contract:

1. **Data Directory Path:** Passed at game launch via JVM system property:
   ```text
   -Dvermeil.dataDir=<path>
   ```
   Defaults to `%LOCALAPPDATA%\Vermeil\companion\` (Windows) or `~/.local/share/Vermeil/companion/` (Linux).
2. **Settings Synchronization:** The desktop launcher writes `vermeil-settings.json` on instance launch. The companion mod reads this file asynchronously at startup to hydrate client options (FOV zoom, video settings, Discord Rich Presence).
3. **Capes & Cosmetics:** The desktop launcher bakes and crops static and animated capes into `cape/cape.png` and `cape/meta.json` within the companion data directory. The mod loads the texture into Minecraft's `TextureManager` and binds it to the local player.
4. **Download-on-Demand Distribution:** Mod jars are **never** bundled into the launcher binary. When a release tag (`v*`) is pushed to `vermeil-companion`, GitHub Actions compiles all targets and publishes jars named `vermeil-<loader>-<modVersion>+<mcVersion>.jar` alongside a verified `companion-manifest.json` with SHA-1 hashes. The launcher downloads the matching jar on demand.

---

## 4. Shared Ecosystem Policies & Standards

### Zero Telemetry & Privacy-First:
- The companion mod transmits zero analytics, zero telemetry, and zero tracking data.
- Never add external network connections or phone-home pings. All state exchanges remain local to the user's filesystem.

### Closed Contribution Policy:
- As detailed in `CONTRIBUTING.md`, `vermeil-companion` maintains a **Closed Contribution Policy**.
- External pull requests are automatically closed with instructions for independent forks under the GPLv3 license.
- AI agents and maintainers must not invite external PR submissions.

### Stealth Git Workflow & Conventional Commits:
- Follow Conventional Commits: `type(scope): imperative summary under 70 chars`.
- Local commits are created autonomously once verification gates pass.
- Pushing to remote (`git push`) strictly requires explicit user confirmation.
- Never leak internal AI prompts, conversation IDs, or local absolute machine paths into commit messages or repository history.

---

## 5. Verification Gates & Build Commands

Before committing any changes to `vermeil-companion`, run these verification gates:

1. **Privacy & Path Scanner:**
   ```powershell
   node scripts/check-privacy.mjs
   ```
   Must pass with zero violations.
2. **Modern Multi-Loader Build (Stonecraft):**
   ```powershell
   $env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-25.0.3.9-hotspot"
   .\stonecraft\gradlew.bat -p stonecraft chiseledBuildAndCollect
   ```
   Must compile all Fabric and NeoForge matrix targets with `BUILD SUCCESSFUL`.
3. **Legacy Forge 1.8.9 Build:**
   ```powershell
   $env:JAVA_HOME = "<path-to-jdk8>"
   .\forge\1.8.9\gradlew.bat -p forge\1.8.9 build --no-daemon
   ```
   Must compile cleanly with `BUILD SUCCESSFUL`.

---

## 6. Available Skills & Cross-Repository Ecosystem Navigation

### Companion Mod Skills (in `.agents/skills/`):
- `stonecraft`: Working with the Stonecraft + Stonecutter multi-loader pipeline across Fabric and NeoForge.
- `minecraft-mod`: Java, Fabric Loom, ForgeGradle 2, Mixins, ASM coremods, dynamic textures, and game hooks.

### Sibling Launcher Skills (in `../Vermeil-Launcher/.agents/skills/`):
- `add-mod-loader`: Adding new mod loader support to the launcher backend.
- `add-tauri-command`: Tauri IPC commands connecting Rust services to SolidJS frontend.
- `content-source-parity`: Modrinth, CurseForge, and local archive parity.
- `ui-restraint`: Vermeil Tactile Bento design system rules and invariants.
- `git-workflow`: Master Git workflow, release tagging, and stealth commit hygiene.
- `security-audit`: Dependency vulnerability scanning and secret leak detection.
- `dependencies`: Managing Rust crates, npm packages, and system prerequisites.
- `refactoring`: Cross-boundary refactoring and safe module extraction.

When an end-to-end task involves both launcher UI/IPC and in-game companion mod behavior, switch between sibling workspaces cleanly, maintain strict boundary separation, and run verification gates in both repositories.
