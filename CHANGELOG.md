## 0.5.0

### Added
- **Original Lobby Soundtrack (CC0 1.0 Public Domain)**: Bundles 4 original, procedurally synthesized streaming Ogg Vorbis menu tracks (**Twilight Shrine**, **Obsidian Pulse**, **Starlight Embers**, and **Aurora Horizon**) paired to each Title Screen scene, with smooth equal-power fade-in, fade-out, and crossfade transitions. Automatically yields to vanilla music in-world and respects Minecraft's Master and Music volume sliders. Dedicated to the public domain under CC0 1.0 (free for videos, streams, and gameplay; see `AUDIO-LICENSE.md`).
- **Floating Rotating Vinyl Player**: Adds a frameless spinning pixel-art vinyl disc to the bottom-right of the Title Screen that peeks briefly on track changes and smoothly expands on hover into playback controls (`Prev`, `Play/Pause`, `Next`). Toggleable and selectable under **Settings → Interface → Lobby Music / Lobby Track**.
- **Realms & Version-Aware Friends Navigation**: Added **Realms** to the custom Title Screen across all modern versions (`1.21.11`, `26.3`, `26.4`), and native **Friends** access (with live incoming request counts) to both the Title Screen and Pause Screen on Minecraft `26.3+`.

### Changed
- **Vanilla Menu Settings Button**: Replaced the vanilla-style square button next to `Quit Game` with a lightweight top-left `[ V  Vermeil ]` smoked-glass pill displaying the active theme-synced Vermeil logo (preventing layout shifts or overlap across versions and modpacks), and enabled the `RShift` settings shortcut on vanilla Title and Pause screens.
- **Mod Icon**: Replaced the placeholder mod icon with the official Vermeil emblem in Fabric Mod Menu and NeoForge Mods lists.

## 0.4.1

### Added
- **Dark Boot Splash**: Replaces the bright crimson loading screen with a matte dark boot splash featuring the official white Mojang Studios logo, version/loader subtitle, bordered progress bar, and live resource-loading stage readout across `1.21.11`, `26.3`, and `26.4` (Fabric, Quilt & NeoForge). Toggleable under **Settings → Interface → Dark Boot Splash**.

### Fixed
- **Clean Frame-0 Maximized Startup**: Applies `-Dvermeil.startMaximized=true` directly at native window creation (SDL3 `SDL_WINDOW_MAXIMIZED` on `26.3`/`26.4` and GLFW `GLFW_MAXIMIZED` on `1.21.11`) and skips the initial windowed shrink during startup, eliminating the mid-splash resize flash and framebuffer distortion when launched maximized.

## 0.4.0

### Added
- **Adaptive Render-Engine Video Host**: Automatically detects Sodium (`0.6`–`0.9+`), Reese's Sodium Options, Embeddium, Iris Shaders, and Forge `1.8.9` OptiFine. When a render engine manages video settings, the **Video** tab displays a clean engine hub alongside only the mods that genuinely register settings pages inside it — clicking any integrated layer jumps straight to that mod's tab in Sodium/RSO (or straight into Iris/OptiFine Shaders).
- **Direct Video Engine Shortcut**: Optional toggle in **Interface** allowing the **Video** sidebar tab to jump directly into Sodium/Embeddium.
- **Cross-Loader Mod Config Discovery**: Added native NeoForge `IConfigScreenFactory` discovery and real mod icon loading (`1.21.11`, `26.3`, `26.4`) alongside Fabric ModMenu and Forge `1.8.9` `IModGuiFactory`.
- **Full Vanilla Settings Coverage**: Added missing vanilla categories and controls across `1.21.11`, `26.3`, `26.4`, and `1.8.9` — including **Chat & Online**, expanded **Accessibility** & Font controls, **Mouse** input options (`Invert X`, `Scroll Sensitivity`, `Discrete Scroll`, `Toggle Attack/Use`, `Sprint Window`, `1.21.11` Raw Input, `26.3+` Quit Shortcuts), dynamic **Audio** channel mixer + Audio Device / Music Frequency / Now Playing Toast, and full **Video** options (`Mipmap Levels`, `Texture Filtering`, `Anisotropic Filtering`, `Biome Blend`, `Entity Distance`, `Chunk Builder`, `Cloud Distance`, `Weather Radius`, `Cutout Leaves`, `Vignette`, `Improved Transparency`, `Menu Blur`, `Attack/Autosave Indicators`, plus `26.3+` Exclusive Fullscreen / Graphics Backend and `26.4+` Improved Fog / Prefer DXGI Present).
- **Dedicated Language Tab & Right-Click Cycling**: Split Language out of General into its own searchable tab, and added right-click backward stepping on all cycle buttons.

### Changed
- **Modular Settings Architecture**: Rebuilt `VermeilSettingsScreen` around declarative typed option bindings (`OptionInstance<T>`), extracting `VideoEngineDetector`, `ModConfigRegistry`, `SettingsCatalogBuilder`, `PackManagerController`, and `KeybindSectionRenderer`.
- **Reordered Sidebar Categories**: Grouped settings cleanly into **VERMEIL** (`Interface`, `QoL`, `HUD`) and **MINECRAFT** (`Video`, `Audio`, `Controls`, `Chat & Online`, `Accessibility`, `Packs`, `Language`, `Mods`), moving vanilla `FOV Effects` and `Damage Tilt` out of Vermeil QoL into Accessibility and keeping `Field of View` accessible under Accessibility whenever Sodium/OptiFine manages Video.
- **Deferred Reload & Restart Handling**: Properly flushes deferred texture reloads (`Mipmap Levels`, `Texture Filtering`, `Anisotropic Filtering`), renderer updates, audio reloads, and restart-required notices for graphics backend changes.

### Fixed
- **Stuck `Graphics Quality` ("Custom") Button**: Fixed cycling `Graphics Quality` by routing through `options.graphicsPreset().set(next)` instead of bypassing the `OptionInstance` state, resolving the bug where clicking `Custom` left the label stuck while resetting quality options to `Fast`.
- **Modern Minecraft (`26.3+`) Click Handling**: Fixed mouse button detection to use symbolic `InputConstants.MOUSE_BUTTON_LEFT` / `MOUSE_BUTTON_RIGHT` cleanly across both GLFW (`1.21.11`) and SDL3 (`26.3+`).

## 0.3.2

### Fixed
- **Seamless 3D Diorama Scene Transitions**: Unified the camera framing, player position, campfire, 2-slab bench, and barrel/lantern anchors across all three Title Screen dioramas (**Cherry Shrine / Twilight Shrine**, **Snowy Village**, and **Lush Cave**) on both modern (`1.21.11`, `26.3`, `26.4`) and legacy Forge `1.8.9` builds so switching scenes keeps the foreground camp stage locked in place without camera or prop jumps.
- **Continuous Campfire Embers & Dynamic Account Pill**: Preserved rising campfire sparks and smoke across scene switches, and adjusted the top-right account pill width dynamically to fit the active username.

## 0.3.1

### Added
- **Minecraft `26.4` Support (Fabric, Quilt & NeoForge)**: Added full `26.4` support (updated Stonecraft `1.15.10`, Stonecutter `0.10.1`, Gradle `9.9.4`, `GuiPipeline.TEXTURED`, `TextureResources` / `ExternalTextureProvider`, `RenderPassLayouts.COLOR_DEPTH`, and single-arg `extract*` GUI/HUD signatures).

### Changed
- **Supported Version Matrix**: Dropped legacy `26.1` (`26.1`–`26.1.2`) and `26.2` targets. Active supported versions are now **`1.8.9`** (Forge), **`1.21.11`**, **`26.3`**, and **`26.4`** (Fabric, Quilt, NeoForge).

### Fixed
- **Minecraft 1.21.11 Startup Crash (`Missing elements in vertex: Normal`)**: Fixed a crash when opening the Title Screen on Minecraft `1.21.11` (NeoForge, Fabric, and Quilt) caused by `DioramaMesh` omitting the `Normal` vertex attribute required by `1.21.11`'s `DefaultVertexFormat.BLOCK` layout.

## 0.3.0

Major companion mod revamp bringing real-time 3D Title Screen dioramas, Obsidian Studio menus, unified searchable settings, QoL utilities, and an optional minimal HUD across modern Fabric/NeoForge (`1.21.11`, `26.1`–`26.3`) and legacy Forge `1.8.9`.

### Added
- **3D Voxel Title Screen Dioramas**: Full-screen, depth-tested 3D scenes (**Cherry Shrine / Twilight Shrine**, **Snowy Village**, **Lush Cave**, plus classic vanilla panorama) featuring organic heightfields, directional twilight shadows, warm radial campfire and lantern lighting, animated campfire fire sprites, 3D extruded vanilla-style clouds, vanilla full moon, gentle ambient particles, and your live 3D mouse-tracking player character wearing your active custom cape.
- **Obsidian Studio Custom Menus**: Cohesive custom Title Screen, In-Game Pause Menu, Singleplayer World Selector, and Multiplayer Server List with launcher accent theme synchronization (`config.json`).
- **Unified Searchable Settings (`RShift`)**: Centered modal settings hub combining Vermeil options (`Interface`, `QoL`, `HUD`) with Minecraft settings (`Video`, `Audio`, `Controls` with interactive keycap cluster + mouse diagram, `Packs`, `General` with Skin Layers and inline searchable Language picker, and `Mods` integration).
- **Quality of Life & Minimal HUD**: Smooth camera zoom (`Hold C` with mouse-wheel magnification), Fullbright toggle (restores gamma cleanly on disable), Low Fire overlay reduction, Dynamic FOV slider across all versions, and a compact optional HUD pill (FPS, coordinates, biome, facing direction, and armor durability).
- **Legacy Forge 1.8.9 Parity**: Full 3D native-block Title Screen dioramas, live 3D player with custom cape rendering, Obsidian Studio menus, unified settings, QoL features, and HUD ported to Java 8 / Forge `1.8.9`.

### Performance & Compatibility
- **Zero In-World Title Overhead**: Automatically releases baked 3D diorama meshes from heap memory as soon as you join a world.
- **Sodium & Mod Ecosystem Compatibility**: Native animated sprite rendering and automatic discovery of installed mod config screens (e.g., Sodium Video Settings, Mod Menu / Forge mod screens).

## 0.2.5

Companion mod jars for the in-game cape feature. Installed automatically by the launcher; not meant to be downloaded by hand.

### Compatibility & Bug Fixes

- **Wavey Capes & Entity Skin Query Compatibility**: Added `AbstractClientPlayerMixin` to hook `AbstractClientPlayer.getSkin()` directly on the entity. Third-party mods like Wavey Capes replace vanilla's `CapeLayer` and query `((ClientAvatarEntity) entity).getSkin()` directly instead of reading `AvatarRenderState.skin`. Hooking the player entity's `getSkin()` ensures custom cape textures and dynamic cloth wave physics work together seamlessly.
- **Centralized Skin Patching & Invalidation**: Consolidated `PlayerSkin` caching and custom cape patching into `VermeilCape.patchSkin(...)`, guaranteeing identical, zero-alloc state across `AvatarRenderer` and `AbstractClientPlayer`.

## 0.2.4

### Performance & Compatibility

- **Cloth Physics Mod Compatibility & Zero-GC Cape Extraction**: Cached the local player's `PlayerSkin` instance in `AvatarRendererMixin` to maintain a stable reference across frames, eliminating the ~144 allocations/sec GC churn and resolving frame-time jitter / micro-stutters when paired with cape cloth physics mods (e.g. Wavey Capes, Physics Mod Pro).
- **Elytra Flight Guard**: Added `!state.isFallFlying` check before asserting `state.showCape = true`, properly hiding the cape during Elytra flight and preventing visual clipping or dual-simulation mesh collision.
- **Asynchronous File Signature Polling**: Moved the 20-tick (1-second) `currentSignature()` check to `Util.backgroundExecutor()`, completely eliminating filesystem `stat()` calls and disk I/O latency from the game's render thread.
- **Instant Frame Slicing**: Replaced the nested pixel loop in `cropFrame` with a single native memory block copy (`NativeImage.copyRect`), eliminating up to 1.8 million JNI method hops during animated cape reloads and removing redundant color channel byte swapping.
- **Mixin Priority**: Set `AvatarRendererMixin` priority to `990` so custom cape textures are extracted cleanly ahead of downstream cosmetic and physics mods.

## 0.2.3

Companion mod jars for the in-game cape feature. Installed automatically by the launcher; not meant to be downloaded by hand.

### Fixed

- **Cape Toggle & Search on Modern Minecraft (26.x)**: Fixed mouse button detection in `VermeilSettingsScreen` to accept `InputConstants.MOUSE_BUTTON_LEFT` (value `1` in modern Minecraft) alongside `0`, resolving an issue where clicking the in-game cape ON/OFF toggle or search input was completely ignored on Fabric and NeoForge 26.x.
