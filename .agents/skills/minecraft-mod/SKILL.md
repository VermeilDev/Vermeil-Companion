---
name: minecraft-mod
description: Work on the Vermeil Companion Minecraft mod (Java/Fabric/Forge/Mixin). Use when writing or changing mod code, adding a cape/render feature, hooking the game with a Mixin or coremod, resolving mappings, or building/running the mod with Gradle. Relevant terms include fabric, forge, mixin, coremod, java, gradle, loom, forgegradle, cape, render, companion, genSources, setupDecompWorkspace, runClient.
---

# Working on the Vermeil Companion Mod

This repository (`VermeilDev/Vermeil-Companion`) is the dedicated home for the Vermeil Companion in-game client mod.
The modern multi-loader suite lives under `stonecraft/` (Fabric & NeoForge) and the legacy 1.8.9 PvP project
under `forge/1.8.9/`. Mod id is `vermeil`, package root `com.vermeil`.

## Toolchain (exact, pinned)

These are the real versions each project builds with. Don't substitute from
memory — check that project's `gradle.properties` and `build.gradle` for the
current pins.

- **JDK 25** (Temurin/Adoptium). The latest Minecraft (26.1.x) requires Java 25.
  `build.gradle` sets `options.release = 25` and `sourceCompatibility = 25`.
- **Gradle via the project wrapper** (`gradlew` / `gradlew.bat`) — do not rely on
  a system Gradle. Loom drives the Gradle version.
- **Fabric Loom / Architectury Loom** (`loom_version` in `gradle.properties`).
- **Official Mojang mappings** (deobfuscated real names) — NOT Yarn. Method and
  class names you see in genSources output are the names you use in code.
- **MC / loader** versions are pinned in `gradle.properties` or dependency properties
  (`minecraft_version`, `loader_version`). Pin exact values
  from official Fabric/NeoForge develop pages.

## Building and Running from the Dev Shell

JDK 25 is on PATH in the dev shell, so the mod CAN be built and smoke-tested here.
Treat mod code as **unverified until built and run in-game**.

Gradle resolves the project from the **current working directory**, not from where
`gradlew` lives — so always pass `-p <project-dir>`. All commands below assume
CWD is the companion repo root.

- Modern multi-loader matrix build (Fabric & NeoForge):
  `.\stonecraft\gradlew.bat -p stonecraft chiseledBuildAndCollect`
  → builds mod jars in `stonecraft/build/libs/`. Expect `BUILD SUCCESSFUL`.
- Modern dev client run:
  `.\stonecraft\gradlew.bat -p stonecraft runClient`
- Legacy Forge 1.8.9 build:
  `.\forge\1.8.9\gradlew.bat -p forge\1.8.9 build --no-daemon`
- Use `git -C` for git; run `gradlew` with `-p`. PowerShell shell — chain with
  `;`, never `&&`.

## Architecture: Modern Multi-Loader vs Legacy Forge 1.8.9

The companion mod uses a clear two-tier structure:

1. **Modern Multi-Loader (`stonecraft/`)**:
   Powered by **Stonecraft** and **Stonecutter**. Unifies modern Minecraft versions across **Fabric** and **NeoForge** (26.1, 26.2, 26.3, 1.21.11) with a single shared Java codebase, conditional preprocessor comments (`//? if fabric`, `//? if neoforge`), and matrix collection via `chiseledBuildAndCollect`.
   **Always use the `stonecraft` skill** when working on files under `stonecraft/`.

2. **Legacy PvP Forge 1.8.9 (`forge/1.8.9/`) — STRICTLY ISOLATED**:
   Forge 1.8.9 requires Java 8, Gradle 3.1, ForgeGradle 2.1, MCP mappings, and an ASM Coremod. It CANNOT be unified with modern versions or run inside Stonecraft (Stonecraft requires Java 17+ and Mojang official mappings). It remains standalone in `forge/1.8.9/`.

Active Projects:

| Project | Minecraft range | Loader | Java | Hook mechanism |
|---------|-----------------|--------|------|----------------|
| `stonecraft/` | 26.1, 26.2, 26.3, 1.21.11 | Fabric & NeoForge | 25 (21 for 1.21.x) | render-state (`AvatarRenderer.extractRenderState`) |
| `forge/1.8.9/` | 1.8.9 | Forge | 8 | coremod ASM redirect of `AbstractClientPlayer.getLocationCape` |

The Forge 1.8.9 project is the legacy-PvP variant (that audience runs Forge for
the OptiFine/performance-mod ecosystem). Its toolchain and hook mechanism differ
from the Fabric projects — see **Forge 1.8.9 (legacy toolchain)** below.

## Forge 1.8.9 (legacy toolchain)

`forge/1.8.9/` is the odd one out — everything below about Loom,
JDK 25/21, Mojang mappings, and Mixins is **Fabric-only**. Forge 1.8.9 uses:

- **Classic ForgeGradle 2** (`net.minecraftforge.gradle:ForgeGradle:2.1-SNAPSHOT`
  from `https://maven.minecraftforge.net`) on **Gradle 3.1** (pinned in the
  wrapper), running on **JDK 8**. Newer Gradle/JDK can't run this toolchain.
- **MCP mappings** (`mappings = stable_22`), not Mojang official. `gradlew
  setupDecompWorkspace` (not `genSources`) generates the MCP-mapped sources; the
  CSV/SRG maps live under `~/.gradle/caches/minecraft/de/oceanlabs/mcp/`.
- **A coremod, not a Mixin.** 1.8.9 predates the Mixin toolchain. The cape hook is
  an FML core plugin (`com.vermeil.asm.VermeilLoadingPlugin`) registering an
  `IClassTransformer` (`VermeilCapeTransformer`) that injects a redirect at the
  head of `AbstractClientPlayer.getLocationCape()` — when the local player has an
  active custom cape, it returns our `vermeil:cape` location so vanilla
  `LayerCape` draws our texture; otherwise vanilla logic runs unchanged. The jar
  manifest carries `FMLCorePlugin` + `FMLCorePluginContainsFMLMod`.
- **Dev-vs-prod method names.** The transformer runs after FML's deobf remapper
  (`SortingIndex(1001)`), so it targets the MCP name in dev (`getLocationCape`)
  and the SRG name in production (`func_110303_q`), chosen via the
  `fml.deobfuscatedEnvironment` blackboard flag. Class/field *class* names
  (`net.minecraft.*`) are stable across both. ASM frames: read `EXPAND_FRAMES`,
  write `COMPUTE_MAXS`, and supply the one branch-target frame by hand (don't
  recompute the whole class — it forces classloading mid-transform).

Build/run with JDK 8 (the JVM that boots Gradle 3.1 must be Java 8, so
set `JAVA_HOME`, not just `org.gradle.java.home`), and `--no-daemon`:

```powershell
$env:JAVA_HOME = "<path-to-jdk8>"
$p = "forge\1.8.9"
.\$p\gradlew.bat -p $p setupDecompWorkspace --no-daemon   # one-time bootstrap + MCP sources
.\$p\gradlew.bat -p $p build --no-daemon                  # -> build/libs/vermeil-<modVer>+1.8.9.jar
.\$p\gradlew.bat -p $p runClient --no-daemon              # dev client (coremod loaded via fml.coreMods.load)
```

The decompile step (`:decompileMc`) is memory-hungry — `gradle.properties` sets
`-Xmx3G` (it OOMs at 1G). CI strips the `org.gradle.java.home` pin and supplies
JDK 8 via `JAVA_HOME_8_X64` (see `.github/workflows/release.yml`).

## Research before hooking: verify mappings, never guess

The hard unknown in mod work is always **the exact class/method the game renders
through on a specific version**. Resolve it from evidence, not memory:

1. `gradlew.bat genSources` to generate decompiled, Mojang-mapped sources.
2. Inspect the relevant classes — read the decompiled source and/or `javap` the
   compiled classes to confirm method names, descriptors, field types, and
   record/constructor shapes.
3. When a method has multiple overloads (bridge methods), confirm the exact
   descriptor you're targeting so the Mixin binds the right one.
4. Only then write the Mixin against names you've verified exist.

Mapping/API details differ between versions; what's true for 26.1.x is not
assumed true for 1.8.9. Re-verify per target version.

## Mixin conventions

- Client-side mixins go in a client mixin config (e.g. `vermeil.client.mixins.json`),
  wired into `fabric.mod.json` under `"mixins"`. Add the config back when you add
  the first client mixin — Loom warns about an empty client resources dir until
  then; that warning is benign.
- Hook the narrowest seam that achieves the goal (a render-state extraction tail,
  not a wholesale renderer override). Preserve vanilla behavior for every case
  your feature doesn't own.
- Prefer code-generated/`DynamicTexture` resources registered under a `vermeil:`
  identifier over shipping binary assets, when practical. Exceptions are the
  pre-encoded streaming lobby tracks (`assets/vermeil/sounds/music/*.ogg`) and
  the `128×128` pixel-art vinyl disc (`assets/vermeil/textures/gui/vinyl_disc.png`).

## Lobby Music & Bundled Audio Workflow

The modern `stonecraft/` build bundles a 4-track ambient lobby soundtrack (`twilight_shrine`, `obsidian_pulse`, `starlight_embers`, `aurora_horizon`):

- **Assets & Registration:**
  - Streaming `.ogg` tracks live in `stonecraft/src/main/resources/assets/vermeil/sounds/music/` alongside `LICENSE.txt` (CC0 1.0).
  - Registered in `stonecraft/src/main/resources/assets/vermeil/sounds.json` with `"stream": true` so Minecraft streams from disk without loading uncompressed PCM into RAM.
  - Played via `AbstractTickableSoundInstance` (`SoundSource.MUSIC`, `canStartSilent() == true`) inside `com.vermeil.client.audio.VermeilLobbyMusic` for smooth equal-power sine/cosine fade-in, fade-out, and crossfade transitions (no Fabric/NeoForge loader-specific sound registry boilerplate needed; works identically on `1.21.11`, `26.3`, and `26.4`).
  - Scene-paired defaults: `cherry-grove` → `twilight_shrine`, `snowy-village` → `aurora_horizon`, `lush-cave` → `starlight_embers`, `panorama` → `obsidian_pulse` (switching scenes crossfades to that scene's signature track; users can still skip freely at any time).
  - Vanilla menu music is suppressed cleanly in `MusicManagerMixin` only while `VermeilLobbyMusic.shouldControlMenuMusic(mc)` is true.
  - Title Screen rotating vinyl disc renders `assets/vermeil/textures/gui/vinyl_disc.png` (`128×128` nearest-neighbor) using `VermeilDraw.blitRotated` (`gfx.pose()` `Matrix3x2fStack`).
- **Regenerating Tracks:**
  1. Edit & run `node scripts/gen-lobby-music.mjs <outDir>` (pure Node.js DSP, zero deps, deterministic WAV masters).
  2. Encode with `ffmpeg -y -i <in>.wav -c:a libvorbis -q:a 4 -metadata TITLE="..." -metadata ARTIST="VermeilDev" -metadata ALBUM="Vermeil Lobby OST" -metadata DATE="2026" -metadata LICENSE="CC0-1.0" <out>.ogg`.
  3. Update SHA-256 hashes in both `AUDIO-LICENSE.md` and `stonecraft/src/main/resources/assets/vermeil/sounds/music/LICENSE.txt`.
- **Licensing Boundary:** Bundled audio is strictly **CC0 1.0 Universal** (public domain), separate from the mod's **GPL-3.0** Java code. Never claim GPL/copyright on the audio files or register them with Content ID.

## Java code conventions

| Context | Convention | Example |
|---------|-----------|---------|
| Packages | lowercase, `com.vermeil[.client]` | `com.vermeil.client` |
| Classes | PascalCase | `VermeilModClient` |
| Methods/fields/vars | camelCase | `onInitializeClient` |
| Constants | SCREAMING_SNAKE | `MOD_ID` |

- Common (both-environment) init in `com.vermeil.VermeilMod`; client-only init in
  `com.vermeil.client.VermeilModClient`. Keep client-only code in the `client`
  source set.
- Log with the mod's SLF4J `LOGGER` (`VermeilMod.LOGGER`), not `System.out`.
- Javadoc the entrypoints and any non-obvious hook with *what our code does* —
  never frame it as derived from another mod/client (see Originality below).

## Distribution

The jar does NOT ship inside the launcher binary. Model is **download-on-demand**:
`.github/workflows/release.yml` (triggered by a `v*` tag or manual dispatch) builds
every project and uploads each `vermeil-<modVersion>+<low>.jar` plus a generated
`companion-manifest.json` to a GitHub release.
The launcher fetches the matching jar (SHA-1-verified) into the instance's `mods/`.
The jar filename is set by `base.archivesName = 'vermeil'` + `version =
"<modVersion>+<low>"` in `build.gradle` (where `<low>` is the lowest supported
version, split from the `mc_range` property).

## Originality (strict)

All mod code, comments, commits, and research notes describe what **our** code
does. Never reference, compare to, or reimplement another launcher's, client's, or
mod's source. Research only from official sources: Fabric/Quilt/NeoForge/Forge
docs, Mojang mappings, the Minecraft Wiki, Architectury. Third-party services and
APIs (Modrinth, CurseForge, Mojang endpoints) may be named normally.

## Verification checklist

- `gradlew.bat build` → `BUILD SUCCESSFUL`.
- `gradlew.bat runClient` → loads with no crash; feature visible; clean exit.
- Zero new warnings introduced.
- Mappings/hook targets confirmed from genSources/`javap`, not memory.
- Committed and pushed (Conventional Commits, scope e.g. `stonecutter`, `forge`, `cape`, `mod`).
- Releasing: See `CHANGELOG.md` alongside `gradle.properties` when cutting a release tag (`v*`).
