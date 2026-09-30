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
