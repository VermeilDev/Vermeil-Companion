package com.vermeil.client.gui.settings;

import com.vermeil.client.VermeilSettingsStore;
import com.vermeil.client.audio.VermeilLobbyMusic;
import com.vermeil.client.cape.VermeilCape;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MusicToastDisplayState;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
//? if >=26.3 {
import net.minecraft.client.PreferredGraphicsApi;
import net.minecraft.client.PresenceSharing;
//?}
import net.minecraft.client.PrioritizeChunkUpdates;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.client.resources.language.LanguageManager;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.player.PlayerModelPart;

/**
 * Declarative builder producing the complete ordered list of {@link SettingNode}s across all
 * Vermeil and Minecraft categories, including Adaptive Render-Engine Host detection for Sodium,
 * Reese's Sodium Options, Embeddium, and Iris Shaders.
 */
public final class SettingsCatalogBuilder {
	public static final String GROUP_VANILLA_VIDEO = "vanilla_video_fallback";

	public interface HostCallbacks {
		void onOpenExternalScreen(Runnable opener);
		boolean isGroupExpanded(String groupKey);
		void toggleGroupExpanded(String groupKey);
	}

	private SettingsCatalogBuilder() {
	}

	public static List<SettingNode> buildAll(
		final Minecraft mc,
		final Screen screen,
		final PackManagerController packs,
		final HostCallbacks host
	) {
		final List<SettingNode> nodes = new ArrayList<>(256);
		final Options opt = mc != null ? mc.options : null;

		buildInterface(nodes, mc);
		buildQol(nodes);
		buildHud(nodes);
		buildVideo(nodes, mc, opt, screen, host);
		buildAudio(nodes, mc, opt);
		buildControls(nodes, opt);
		buildChatAndOnline(nodes, opt);
		buildAccessibility(nodes, opt);
		buildPacks(nodes, mc, packs);
		buildLanguages(nodes, mc);
		buildMods(nodes, mc, screen, host);

		return nodes;
	}

	// ───────────────────────── VERMEIL: INTERFACE ─────────────────────────

	private static void buildInterface(final List<SettingNode> nodes, final Minecraft mc) {
		final SettingCategory c = SettingCategory.INTERFACE;
		nodes.add(new SettingNode.SectionNode(c, "TITLE SCENE", null));
		nodes.add(new SettingNode.SceneGridNode(c));

		nodes.add(new SettingNode.SectionNode(c, "MENUS & COSMETICS", null));
		nodes.add(new SettingNode.ToggleNode(
			c, "custom_title", "Vermeil Menus", "Custom Title, Pause, Worlds & Options",
			"menu title pause worlds multiplayer obsidian", false, OptionFlag.NONE, null,
			VermeilSettingsStore::isCustomTitleScreenEnabled,
			VermeilSettingsStore::setCustomTitleScreenEnabled
		));
		nodes.add(new SettingNode.ToggleNode(
			c, "dark_splash", "Dark Boot Splash", "Obsidian dark loading screen on boot & reload",
			"splash loading boot intro dark mode mojang", false, OptionFlag.NONE, null,
			VermeilSettingsStore::isDarkSplashEnabled,
			VermeilSettingsStore::setDarkSplashEnabled
		));
		nodes.add(new SettingNode.ToggleNode(
			c, "lobby_music", "Lobby Music", "Original Vermeil soundtrack & vinyl player on menus",
			"music audio lobby soundtrack vinyl ost song", false, OptionFlag.NONE, null,
			VermeilSettingsStore::isLobbyMusicEnabled,
			v -> VermeilLobbyMusic.onSettingToggled(mc, v)
		));
		nodes.add(new SettingNode.CycleNode(
			c, "lobby_track", "Lobby Track", "Active menu soundtrack (matched per scene; skip anytime)",
			"music song track twilight obsidian starlight aurora", false, OptionFlag.NONE, null,
			() -> VermeilLobbyMusic.currentTrack().title(),
			delta -> VermeilLobbyMusic.stepTrack(mc, delta)
		));
		nodes.add(new SettingNode.ToggleNode(
			c, "custom_cape", "Custom Cape", "Render active cape from Vermeil Launcher",
			"cape cosmetic elytra cloak", false, OptionFlag.NONE, null,
			VermeilSettingsStore::isCapeEnabled,
			v -> {
				VermeilSettingsStore.setCapeEnabled(v);
				if (mc != null) {
					VermeilCape.refresh(mc);
				}
			}
		));
		nodes.add(new SettingNode.ToggleNode(
			c, "title_player", "Show 3D Player", "Display your live 3D character at camp",
			"player character avatar skin title", false, OptionFlag.NONE, null,
			VermeilSettingsStore::isTitlePlayerEnabled,
			VermeilSettingsStore::setTitlePlayerEnabled
		));
		nodes.add(new SettingNode.ToggleNode(
			c, "menu_embers", "Scene Atmosphere", "Campfire sparks, fireflies & snowfall",
			"embers particles sparkles snow ambient", false, OptionFlag.NONE, null,
			VermeilSettingsStore::isMenuEmbersEnabled,
			VermeilSettingsStore::setMenuEmbersEnabled
		));
		if (VideoEngineDetector.hasVideoEngine()) {
			nodes.add(new SettingNode.ToggleNode(
				c, "direct_video_engine", "Direct Video Engine",
				"Clicking Video tab jumps straight into Sodium/Embeddium",
				"sodium embeddium video shortcut direct", false, OptionFlag.NONE, null,
				VermeilSettingsStore::isDirectVideoEngineEnabled,
				VermeilSettingsStore::setDirectVideoEngineEnabled
			));
		}
	}

	// ───────────────────────── VERMEIL: QoL ─────────────────────────

	private static void buildQol(final List<SettingNode> nodes) {
		final SettingCategory c = SettingCategory.QOL;
		nodes.add(new SettingNode.SectionNode(c, "OPTICS & VISIBILITY", null));
		nodes.add(new SettingNode.ToggleNode(
			c, "zoom_enabled", "Smooth Zoom", "Hold C key for smooth optical zoom",
			"zoom optics spyglass key c", false, OptionFlag.NONE, null,
			VermeilSettingsStore::isZoomEnabled,
			VermeilSettingsStore::setZoomEnabled
		));
		nodes.add(new SettingNode.SliderNode(
			c, "zoom_fov", "Zoom Magnification", "Target field of view while holding C",
			"zoom fov magnification", false, OptionFlag.NONE, null,
			() -> VanillaOptionAdapter.clamp01((VermeilSettingsStore.getZoomFov() - 10.0F) / 40.0F),
			frac -> VermeilSettingsStore.setZoomFov(10 + Math.round(VanillaOptionAdapter.clamp01(frac) * 40.0F)),
			() -> VermeilSettingsStore.getZoomFov() + "°"
		));
		nodes.add(new SettingNode.ToggleNode(
			c, "fullbright", "Fullbright", "Max ambient brightness in caves & night",
			"gamma night vision cave bright light", false, OptionFlag.NONE, null,
			VermeilSettingsStore::isFullbrightEnabled,
			VermeilSettingsStore::setFullbrightEnabled
		));
		nodes.add(new SettingNode.ToggleNode(
			c, "low_fire", "Low Fire", "Keep burning screen overlay out of view",
			"fire flame burning pvp combat", false, OptionFlag.NONE, null,
			VermeilSettingsStore::isLowFireEnabled,
			VermeilSettingsStore::setLowFireEnabled
		));
	}

	// ───────────────────────── VERMEIL: HUD ─────────────────────────

	private static void buildHud(final List<SettingNode> nodes) {
		final SettingCategory c = SettingCategory.HUD;
		nodes.add(new SettingNode.SectionNode(c, "MINIMAL INFO PILL", null));
		nodes.add(new SettingNode.HudPreviewNode(c));
		nodes.add(new SettingNode.ToggleNode(
			c, "hud_enabled", "Enable Info Pill", "Show clean top-left Obsidian HUD pill",
			"hud overlay pill toggle", false, OptionFlag.NONE, null,
			VermeilSettingsStore::isHudEnabled,
			VermeilSettingsStore::setHudEnabled
		));
		nodes.add(new SettingNode.ToggleNode(
			c, "hud_fps", "FPS Counter", "Frames per second readout",
			"fps frames performance", false, OptionFlag.NONE, null,
			VermeilSettingsStore::isHudShowFps,
			VermeilSettingsStore::setHudShowFps
		));
		nodes.add(new SettingNode.ToggleNode(
			c, "hud_coords", "Coordinates", "Current X, Y, Z position",
			"xyz coords location position", false, OptionFlag.NONE, null,
			VermeilSettingsStore::isHudShowCoords,
			VermeilSettingsStore::setHudShowCoords
		));
		nodes.add(new SettingNode.ToggleNode(
			c, "hud_facing", "Facing Direction", "Compass cardinal (North/East/South/West)",
			"compass direction facing cardinal", false, OptionFlag.NONE, null,
			VermeilSettingsStore::isHudShowFacing,
			VermeilSettingsStore::setHudShowFacing
		));
		nodes.add(new SettingNode.ToggleNode(
			c, "hud_biome", "Current Biome", "Active world biome name",
			"biome terrain region", false, OptionFlag.NONE, null,
			VermeilSettingsStore::isHudShowBiome,
			VermeilSettingsStore::setHudShowBiome
		));
		nodes.add(new SettingNode.ToggleNode(
			c, "hud_time", "Day & Clock", "In-game day count and 24h world clock",
			"time clock day sunlight", false, OptionFlag.NONE, null,
			VermeilSettingsStore::isHudShowTime,
			VermeilSettingsStore::setHudShowTime
		));
	}

	// ───────────────────────── MINECRAFT: VIDEO ─────────────────────────

	private static void buildVideo(
		final List<SettingNode> nodes,
		final Minecraft mc,
		final Options opt,
		final Screen screen,
		final HostCallbacks host
	) {
		final SettingCategory c = SettingCategory.VIDEO;
		final VideoEngineDetector.EngineInfo engine = VideoEngineDetector.getActiveEngine();

		if (engine != null) {
			// Mode A: Managed Render-Engine Host — single clean Sodium/Embeddium hub + all integrated mod layers
			final String engineShort = "embeddium".equals(engine.modId()) ? "Embeddium" : "Sodium";
			nodes.add(new SettingNode.SectionNode(c, "MANAGED BY " + engineShort.toUpperCase(Locale.ROOT), null));

			final List<VideoEngineDetector.IntegratedLayer> layers = engine.integratedLayers();
			final String engineDesc = layers.isEmpty()
				? ("Video, quality & performance settings are managed by " + engineShort)
				: ("Video settings & " + layers.size() + " integrated mod layer" + (layers.size() == 1 ? "" : "s") + " managed by " + engineShort);
			final String verBadge = engine.version().isBlank() ? "Managed" : ("v" + engine.version());

			nodes.add(new SettingNode.EngineHeroNode(
				c,
				"engine_hero_" + engine.modId(),
				engine.modId(),
				engine.displayName(),
				engineDesc,
				verBadge,
				List.of(),
				"sodium embeddium reese video graphics performance quality chunks",
				() -> host.onOpenExternalScreen(() -> VideoEngineDetector.openVideoEngineForMod(mc, screen, engine.modId()))
			));

			if (!layers.isEmpty()) {
				nodes.add(new SettingNode.SectionNode(c, "INTEGRATED MOD LAYERS (" + layers.size() + ")", null));
				for (VideoEngineDetector.IntegratedLayer layer : layers) {
					final boolean isIris = ("iris".equals(layer.modId()) || "oculus".equals(layer.modId()))
						&& VideoEngineDetector.hasIrisShaders();
					final String title = isIris ? (layer.displayName() + " (Shaders)") : layer.displayName();
					final String desc = isIris
						? "Load, toggle & configure shader packs live"
						: layer.description();
					final String tag = isIris ? "Shaders" : ("In " + engineShort);
					nodes.add(new SettingNode.ActionCardNode(
						c,
						"engine_layer_" + layer.modId(),
						layer.modId(),
						title,
						desc,
						tag,
						"video layer " + engineShort + " " + layer.modId() + (isIris ? " shaders" : ""),
						false,
						() -> host.onOpenExternalScreen(() -> {
							if (isIris) {
								VideoEngineDetector.openIrisShaders(mc, screen);
							} else {
								VideoEngineDetector.openVideoEngineForMod(mc, screen, layer.sodiumConfigId());
							}
						})
					));
				}
			} else if (VideoEngineDetector.hasIrisShaders()) {
				nodes.add(new SettingNode.SectionNode(c, "SHADERS", null));
				nodes.add(new SettingNode.ActionCardNode(
					c, "engine_iris_shaders", "iris", "Shader Packs (Iris)",
					"Load, toggle & configure shader packs live", "Shaders",
					"iris shaders pack graphics lighting shadows", true,
					() -> host.onOpenExternalScreen(() -> VideoEngineDetector.openIrisShaders(mc, screen))
				));
			}
		} else if (opt != null) {
			// Mode B: Pure Vanilla Video Workbench (100% version-accurate, zero conflicts)
			if (VideoEngineDetector.hasIrisShaders()) {
				nodes.add(new SettingNode.SectionNode(c, "SHADERS", null));
				nodes.add(new SettingNode.ActionCardNode(
					c, "engine_iris_shaders", "iris", "Shader Packs (Iris)",
					"Load, toggle & configure shader packs live", "Shaders",
					"iris shaders pack graphics", true,
					() -> host.onOpenExternalScreen(() -> VideoEngineDetector.openIrisShaders(mc, screen))
				));
			}
			//? if >=26.3 {
			if (opt.isRestartRequiredToApplyVideoSettings()) {
				nodes.add(new SettingNode.BannerNode(
					c, "video_restart_banner",
					"Restart required for Graphics Backend changes",
					"Restart Minecraft to apply pending backend or DXGI display changes.",
					true, null
				));
			}
			//?}
			nodes.add(new SettingNode.SectionNode(c, "DISPLAY", null));
			addQuickDisplayOptions(nodes, mc, opt, null);
			addRemainingDisplayOptions(nodes, opt, null);
			addVanillaQualityAndWorldOptions(nodes, opt, null);
			addVanillaTextureAndPrefOptions(nodes, opt, null);
		}
	}

	private static void addQuickDisplayOptions(
		final List<SettingNode> nodes,
		final Minecraft mc,
		final Options opt,
		final String group
	) {
		final SettingCategory c = SettingCategory.VIDEO;
		nodes.add(VanillaOptionAdapter.intSlider(
			c, "mc_fov", opt.fov(), 30, 110, 1,
			v -> v == 70 ? "Normal (70°)" : (v == 110 ? "Quake Pro (110°)" : (v + "°")),
			"Field of View", "Base camera field of view", "fov camera zoom",
			OptionFlag.SAVE_OPTIONS, group
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "mc_gamma", opt.gamma(), 0.0, 1.0, 0.01,
			v -> {
				final int p = (int) Math.round(v * 100.0);
				if (p <= 0) return "Moody";
				if (p >= 100) return "Bright (100%)";
				return p + "%";
			},
			"Brightness", "Vanilla gamma brightness level", "brightness gamma moody bright",
			OptionFlag.SAVE_OPTIONS, group
		));
		nodes.add(new SettingNode.CycleNode(
			c, "mc_gui_scale", "GUI Scale", "Interface scaling multiplier",
			"gui scale ui size hud", false, OptionFlag.SAVE_OPTIONS, group,
			() -> {
				final int gs = opt.guiScale().get();
				return gs == 0 ? "Auto" : (gs + "x");
			},
			delta -> {
				if (mc == null) return;
				final int max = Math.max(1, mc.getWindow().calculateScale(0, mc.isEnforceUnicode()));
				final int next = Math.floorMod(opt.guiScale().get() + delta, max + 1);
				opt.guiScale().set(next);
			}
		));
		nodes.add(new SettingNode.ToggleNode(
			c, "mc_fullscreen", "Fullscreen", "Toggle fullscreen display mode",
			"fullscreen window monitor display", false, OptionFlag.SAVE_OPTIONS, group,
			() -> Boolean.TRUE.equals(opt.fullscreen().get()),
			next -> {
				opt.fullscreen().set(next);
				if (mc != null) {
					//? if >=26.1 {
					mc.getWindow().updateFullscreenIfChanged();
					//?}
					//? if <=1.21.11 {
					/*if (mc.getWindow().isFullscreen() != next) {
						mc.getWindow().toggleFullScreen();
					}
					*///?}
				}
			}
		));
	}

	private static void addRemainingDisplayOptions(
		final List<SettingNode> nodes,
		final Options opt,
		final String group
	) {
		final SettingCategory c = SettingCategory.VIDEO;
		if (group != null) {
			nodes.add(new SettingNode.SectionNode(c, "VANILLA DISPLAY & PERFORMANCE", group));
		}
		nodes.add(VanillaOptionAdapter.intSlider(
			c, "mc_max_fps", opt.framerateLimit(), 10, 260, 10,
			v -> v >= 260 ? "Unlimited" : (v + " FPS"),
			"Max Framerate", "Frame cap (260 = Unlimited)", "fps framerate cap limit",
			OptionFlag.SAVE_OPTIONS, group
		));
		nodes.add(VanillaOptionAdapter.cycle(
			c, "mc_inactivity_fps", opt.inactivityFpsLimit(), InactivityFpsLimit.values(),
			v -> v == InactivityFpsLimit.MINIMIZED ? "Minimized" : "AFK",
			"Reduce FPS When", "Lower framerate while minimized or AFK", "inactivity afk minimized fps power",
			OptionFlag.SAVE_OPTIONS, group
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_vsync", opt.enableVsync(),
			"VSync", "Sync frame delivery to display refresh rate", "vsync tear refresh hz",
			OptionFlag.SAVE_OPTIONS, group
		));
		//? if >=26.3 {
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_excl_fullscreen", opt.exclusiveFullscreen(),
			"Exclusive Fullscreen", "Direct display ownership (restart may apply)", "exclusive fullscreen borderless",
			OptionFlag.RESTART_HINT, group
		));
		nodes.add(VanillaOptionAdapter.cycle(
			c, "mc_gfx_backend", opt.preferredGraphicsBackend(), PreferredGraphicsApi.values(),
			v -> switch (v) {
				case DEFAULT -> "Auto";
				case OPENGL -> "OpenGL";
				case VULKAN -> "Vulkan";
			},
			"Graphics Backend", "Preferred GPU API (requires restart)", "backend vulkan opengl gpu api",
			OptionFlag.RESTART_HINT, group
		));
		//?}
		//? if >=26.4 {
		/*nodes.add(VanillaOptionAdapter.bool(
			c, "mc_dxgi_present", opt.preferDXGIPresent(),
			"Prefer DXGI Present", "Use Windows DXGI swapchain (requires restart)", "dxgi swapchain windows latency",
			OptionFlag.RESTART_HINT, group
		));
		*///?}
	}

	private static void addVanillaQualityAndWorldOptions(
		final List<SettingNode> nodes,
		final Options opt,
		final String group
	) {
		final SettingCategory c = SettingCategory.VIDEO;
		nodes.add(new SettingNode.SectionNode(c, "QUALITY & WORLD", group));

		// Properly binds OptionInstance<GraphicsPreset> via opt.graphicsPreset().set(next)
		nodes.add(VanillaOptionAdapter.cycle(
			c, "mc_graphics", opt.graphicsPreset(),
			new GraphicsPreset[] {GraphicsPreset.FAST, GraphicsPreset.FANCY, GraphicsPreset.FABULOUS},
			p -> switch (p) {
				case FAST -> "Fast";
				case FANCY -> "Fancy";
				case FABULOUS -> "Fabulous";
				case CUSTOM -> "Custom";
			},
			"Graphics Quality", "Preset for chunks, clouds, leaves & lighting",
			"graphics preset fast fancy fabulous custom quality",
			OptionFlag.RELOAD_RENDERER, group
		));
		nodes.add(VanillaOptionAdapter.intSlider(
			c, "mc_render_dist", opt.renderDistance(), 2, 32, 1,
			v -> v + " ch",
			"Render Distance", "Visible chunk radius", "render distance chunks view",
			OptionFlag.SAVE_OPTIONS, group
		));
		nodes.add(VanillaOptionAdapter.intSlider(
			c, "mc_sim_dist", opt.simulationDistance(), 5, 32, 1,
			v -> v + " ch",
			"Simulation Distance", "Active entity & block tick radius", "simulation distance chunks tick",
			OptionFlag.SAVE_OPTIONS, group
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "mc_entity_dist", opt.entityDistanceScaling(), 0.5, 5.0, 0.25,
			v -> Math.round(v * 100.0) + "%",
			"Entity Distance", "Render distance multiplier for mobs & entities", "entity distance mobs render",
			OptionFlag.SAVE_OPTIONS, group
		));
		nodes.add(VanillaOptionAdapter.cycle(
			c, "mc_clouds", opt.cloudStatus(), CloudStatus.values(),
			v -> switch (v) {
				case OFF -> "Off";
				case FAST -> "Fast";
				case FANCY -> "Fancy";
			},
			"Clouds", "Sky cloud rendering mode", "clouds sky weather",
			OptionFlag.SAVE_OPTIONS, group
		));
		nodes.add(VanillaOptionAdapter.intSlider(
			c, "mc_cloud_range", opt.cloudRange(), 2, 128, 2,
			v -> v + " ch",
			"Cloud Distance", "How far clouds extend across the sky", "cloud range distance sky",
			OptionFlag.SAVE_OPTIONS, group
		));
		nodes.add(VanillaOptionAdapter.intSlider(
			c, "mc_weather_radius", opt.weatherRadius(), 3, 10, 1,
			v -> v + " bl",
			"Weather Radius", "Radius of visible rain & snow particles", "weather rain snow radius",
			OptionFlag.SAVE_OPTIONS, group
		));
		nodes.add(VanillaOptionAdapter.cycle(
			c, "mc_particles", opt.particles(), ParticleStatus.values(),
			v -> switch (v) {
				case ALL -> "All";
				case DECREASED -> "Decreased";
				case MINIMAL -> "Minimal";
			},
			"Particles", "Particle density level", "particles effects",
			OptionFlag.SAVE_OPTIONS, group
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_ao", opt.ambientOcclusion(),
			"Smooth Lighting", "Ambient occlusion shading across blocks", "smooth lighting ao shading",
			OptionFlag.RELOAD_RENDERER, group
		));
		nodes.add(VanillaOptionAdapter.intSlider(
			c, "mc_biome_blend", opt.biomeBlendRadius(), 0, 7, 1,
			v -> v == 0 ? "Off" : ((v * 2 + 1) + "x" + (v * 2 + 1)),
			"Biome Blend", "Color blending radius between biomes", "biome blend grass foliage water",
			OptionFlag.RELOAD_RENDERER, group
		));
		nodes.add(VanillaOptionAdapter.cycle(
			c, "mc_chunk_builder", opt.prioritizeChunkUpdates(), PrioritizeChunkUpdates.values(),
			v -> switch (v) {
				case NONE -> "Threaded";
				case PLAYER_AFFECTED -> "Semi-Blocking";
				case NEARBY -> "Fully Blocking";
			},
			"Chunk Builder", "Scheduling strategy for chunk mesh rebuilds", "chunk builder prioritize updates threaded",
			OptionFlag.SAVE_OPTIONS, group
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "mc_chunk_fade", opt.chunkSectionFadeInTime(), 0.0, 2.0, 0.25,
			v -> v <= 0.01 ? "Off" : String.format(Locale.ROOT, "%.2fs", v),
			"Chunk Fade-In", "Smooth fade duration for newly loaded chunks", "chunk fade smooth popin",
			OptionFlag.SAVE_OPTIONS, group
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_cutout_leaves", opt.cutoutLeaves(),
			"Transparent Leaves", "Render fancy transparent foliage", "leaves cutout foliage fancy",
			OptionFlag.RELOAD_RENDERER, group
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_vignette", opt.vignette(),
			"Vignette", "Subtle darkened frame edges in dim light", "vignette shadow border",
			OptionFlag.SAVE_OPTIONS, group
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_transparency", opt.improvedTransparency(),
			"Improved Transparency", "Higher precision translucent water & glass sorting", "transparency fabulous glass water",
			OptionFlag.RELOAD_RENDERER, group
		));
		//? if >=26.4 {
		/*nodes.add(VanillaOptionAdapter.bool(
			c, "mc_improved_fog", opt.improvedFog(),
			"Improved Fog", "Enhanced atmospheric distance fog", "fog atmosphere weather",
			OptionFlag.SAVE_OPTIONS, group
		));
		*///?}
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_shadows", opt.entityShadows(),
			"Entity Shadows", "Ground drop-shadows under mobs & players", "shadows entities mobs",
			OptionFlag.SAVE_OPTIONS, group
		));
	}

	private static void addVanillaTextureAndPrefOptions(
		final List<SettingNode> nodes,
		final Options opt,
		final String group
	) {
		final SettingCategory c = SettingCategory.VIDEO;
		nodes.add(new SettingNode.SectionNode(c, "TEXTURES & PREFERENCES", group));

		nodes.add(VanillaOptionAdapter.intSlider(
			c, "mc_mipmaps", opt.mipmapLevels(), 0, 4, 1,
			v -> v == 0 ? "Off" : (v + "x"),
			"Mipmap Levels", "Texture smoothing at distance (reloads textures)", "mipmap texture antialiasing",
			OptionFlag.RELOAD_TEXTURES, group
		));
		nodes.add(VanillaOptionAdapter.cycle(
			c, "mc_tex_filter", opt.textureFiltering(), TextureFilteringMethod.values(),
			v -> switch (v) {
				case NONE -> "None";
				case RGSS -> "RGSS";
				case ANISOTROPIC -> "Anisotropic";
			},
			"Texture Filtering", "Texture sampling filter (reloads textures)", "texture filtering rgss anisotropic",
			OptionFlag.RELOAD_TEXTURES, group
		));
		nodes.add(VanillaOptionAdapter.intSlider(
			c, "mc_anisotropy", opt.maxAnisotropyBit(), 0, 4, 1,
			v -> v <= 0 ? "Off" : ((1 << v) + "x"),
			"Anisotropic Filtering", "Sharpens angled textures (reloads textures)", "anisotropic filtering sharp texture",
			OptionFlag.RELOAD_TEXTURES, group
		));
		nodes.add(VanillaOptionAdapter.intSlider(
			c, "mc_menu_blur", opt.menuBackgroundBlurriness(), 0, 10, 1,
			v -> v == 0 ? "Off" : (v + "px"),
			"Menu Background Blur", "Blur strength behind vanilla menu overlays", "menu blur background glass",
			OptionFlag.SAVE_OPTIONS, group
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_bobbing", opt.bobView(),
			"View Bobbing", "Camera walking bob animation", "bobbing camera walk motion",
			OptionFlag.SAVE_OPTIONS, group
		));
		nodes.add(VanillaOptionAdapter.cycle(
			c, "mc_attack_ind", opt.attackIndicator(), AttackIndicatorStatus.values(),
			v -> switch (v) {
				case OFF -> "Off";
				case CROSSHAIR -> "Crosshair";
				case HOTBAR -> "Hotbar";
			},
			"Attack Indicator", "Combat cooldown gauge position", "attack indicator crosshair hotbar combat",
			OptionFlag.SAVE_OPTIONS, group
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_autosave_ind", opt.showAutosaveIndicator(),
			"Autosave Indicator", "Show saving icon when singleplayer saves", "autosave indicator icon",
			OptionFlag.SAVE_OPTIONS, group
		));
	}

	// ───────────────────────── MINECRAFT: AUDIO ─────────────────────────

	private static void buildAudio(final List<SettingNode> nodes, final Minecraft mc, final Options opt) {
		if (opt == null) {
			return;
		}
		final SettingCategory c = SettingCategory.AUDIO;
		nodes.add(new SettingNode.SectionNode(c, "VOLUME MIXER", null));

		for (SoundSource src : SoundSource.values()) {
			final OptionInstance<Double> inst = opt.getSoundSourceOptionInstance(src);
			if (inst == null) {
				continue;
			}
			final String label = formatSoundSourceName(src);
			final String desc = src == SoundSource.MASTER ? "Global audio level" : (label + " channel volume");
			nodes.add(VanillaOptionAdapter.doubleSlider(
				c, "snd_" + src.getName(), inst, 0.0, 1.0, 0.01,
				v -> Math.round(v * 100.0) + "%",
				label, desc, "audio sound volume " + src.getName(),
				OptionFlag.SAVE_OPTIONS, null
			));
		}

		nodes.add(new SettingNode.SectionNode(c, "OUTPUT & ACCESSIBILITY", null));
		nodes.add(VanillaOptionAdapter.dynamicStringCycle(
			c, "mc_sound_device", opt.soundDevice(),
			() -> {
				final List<String> devices = new ArrayList<>();
				devices.add("");
				if (mc != null && mc.getSoundManager() != null) {
					devices.addAll(mc.getSoundManager().getAvailableSoundDevices());
				}
				return devices;
			},
			dev -> (dev == null || dev.isBlank()) ? "System Default" : shortenAudioDevice(dev),
			"Audio Device", "Output playback device", "audio device speaker headphones output",
			OptionFlag.RELOAD_SOUND, null
		));
		nodes.add(VanillaOptionAdapter.cycle(
			c, "mc_music_freq", opt.musicFrequency(), MusicManager.MusicFrequency.values(),
			v -> switch (v) {
				case DEFAULT -> "Default";
				case FREQUENT -> "Frequent";
				case CONSTANT -> "Constant";
			},
			"Music Frequency", "How often background soundtrack plays", "music frequency soundtrack",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.cycle(
			c, "mc_music_toast", opt.musicToast(), MusicToastDisplayState.values(),
			v -> switch (v) {
				case NEVER -> "Off";
				case PAUSE -> "Pause Only";
				case PAUSE_AND_TOAST -> "Pause & Toast";
			},
			"Now Playing Toast", "Show current soundtrack title banner", "music toast now playing song",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_subtitles", opt.showSubtitles(),
			"Show Subtitles", "Directional sound captions on HUD", "subtitles captions audio",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_dir_audio", opt.directionalAudio(),
			"Directional Audio", "HRTF spatial sound for headphones", "hrtf directional spatial 3d audio",
			OptionFlag.RELOAD_SOUND, null
		));
	}

	// ───────────────────────── MINECRAFT: CONTROLS ─────────────────────────

	private static void buildControls(final List<SettingNode> nodes, final Options opt) {
		if (opt == null) {
			return;
		}
		final SettingCategory c = SettingCategory.CONTROLS;
		nodes.add(new SettingNode.KeycapDeckNode(c));

		nodes.add(new SettingNode.SectionNode(c, "MOUSE & INPUT", null));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "mc_sensitivity", opt.sensitivity(), 0.0, 1.0, 0.005,
			v -> Math.round(v * 200.0) + "%",
			"Mouse Sensitivity", "Camera look speed multiplier", "mouse sensitivity aim look",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "mc_scroll_sens", opt.mouseWheelSensitivity(), 0.01, 10.0, 0.05,
			v -> String.format(Locale.ROOT, "%.2fx", v),
			"Scroll Sensitivity", "Hotbar & menu mouse wheel speed", "scroll wheel sensitivity hotbar",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_invert_y", opt.invertMouseY(),
			"Invert Mouse Y", "Flip vertical camera look axis", "invert mouse y vertical",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_invert_x", opt.invertMouseX(),
			"Invert Mouse X", "Flip horizontal camera look axis", "invert mouse x horizontal",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_discrete_scroll", opt.discreteMouseScroll(),
			"Discrete Scrolling", "Normalize high-res scroll wheels to 1 step", "discrete scroll wheel trackpad",
			OptionFlag.SAVE_OPTIONS, null
		));
		//? if <=1.21.11 {
		/*nodes.add(VanillaOptionAdapter.bool(
			c, "mc_raw_input", opt.rawMouseInput(),
			"Raw Mouse Input", "Bypass OS pointer acceleration", "raw mouse input dpi aim",
			OptionFlag.SAVE_OPTIONS, null
		));
		*///?}
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_cursor_changes", opt.allowCursorChanges(),
			"Allow Cursor Changes", "Let menus switch pointer shape on hover", "cursor pointer shape",
			OptionFlag.SAVE_OPTIONS, null
		));
		//? if >=26.3 {
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_quit_shortcuts", opt.quitShortcuts(),
			"Quit Shortcuts", "Allow OS quit keyboard shortcuts", "quit shortcut alt f4 cmd q",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_ctrl_right_click", opt.ctrlClickEmulatesRightClick(),
			"Ctrl+Click Right Click", "Treat Ctrl + Left Click as Right Click", "ctrl click right click mac",
			OptionFlag.SAVE_OPTIONS, null
		));
		//?}

		nodes.add(new SettingNode.SectionNode(c, "MOVEMENT & ACTIONS", null));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_toggle_sprint", opt.toggleSprint(),
			"Toggle Sprint", "Tap sprint key instead of holding", "sprint toggle hold run",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_toggle_crouch", opt.toggleCrouch(),
			"Toggle Sneak", "Tap sneak key instead of holding", "sneak crouch toggle hold",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_toggle_attack", opt.toggleAttack(),
			"Toggle Attack", "Tap attack key to keep mining/swinging", "attack mine toggle hold",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_toggle_use", opt.toggleUse(),
			"Toggle Use Item", "Tap use key to keep using/placing", "use place block toggle hold",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.intSlider(
			c, "mc_sprint_window", opt.sprintWindow(), 0, 10, 1,
			v -> v == 0 ? "Off" : (v + " ticks"),
			"Double-Tap Sprint Window", "Timing window for double-tap forward sprint", "double tap sprint window",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_auto_jump", opt.autoJump(),
			"Auto-Jump", "Automatically step up single blocks", "auto jump step movement",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "mc_op_tab", opt.operatorItemsTab(),
			"Operator Items Tab", "Show command blocks in Creative inventory", "operator creative command block",
			OptionFlag.SAVE_OPTIONS, null
		));

		// All Keybinds with interactive category + conflict filters
		nodes.add(new SettingNode.SectionNode(c, "KEYBINDS", null));
		nodes.add(new SettingNode.KeybindFiltersNode(c));

		final Map<KeyMapping.Category, List<KeyMapping>> grouped = new LinkedHashMap<>();
		for (KeyMapping km : opt.keyMappings) {
			grouped.computeIfAbsent(km.getCategory(), k -> new ArrayList<>()).add(km);
		}
		for (Map.Entry<KeyMapping.Category, List<KeyMapping>> entry : grouped.entrySet()) {
			final String catLabel = entry.getKey().label().getString();
			nodes.add(new SettingNode.SectionNode(c, catLabel.toUpperCase(Locale.ROOT), null));
			for (KeyMapping km : entry.getValue()) {
				final String title = Component.translatable(km.getName()).getString();
				final String keyText = km.getTranslatedKeyMessage().getString();
				nodes.add(new SettingNode.KeybindRowNode(c, km, title, catLabel, keyText));
			}
		}
	}

	// ───────────────────────── MINECRAFT: CHAT & ONLINE ─────────────────────────

	private static void buildChatAndOnline(final List<SettingNode> nodes, final Options opt) {
		if (opt == null) {
			return;
		}
		final SettingCategory c = SettingCategory.CHAT_ONLINE;
		nodes.add(new SettingNode.SectionNode(c, "CHAT DISPLAY", null));
		nodes.add(VanillaOptionAdapter.cycle(
			c, "chat_vis", opt.chatVisibility(), ChatVisiblity.values(),
			v -> switch (v) {
				case FULL -> "Shown";
				case SYSTEM -> "Commands Only";
				case HIDDEN -> "Hidden";
			},
			"Chat Visibility", "Show all chat, commands only, or hidden", "chat visibility hidden messages",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "chat_colors", opt.chatColors(),
			"Chat Colors", "Render color codes in chat messages", "chat colors formatting",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "chat_links", opt.chatLinks(),
			"Web Links", "Make URLs clickable in chat", "chat links url web",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "chat_links_prompt", opt.chatLinksPrompt(),
			"Prompt on Links", "Ask before opening chat URLs", "chat links confirm safety",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "chat_opacity", opt.chatOpacity(), 0.0, 1.0, 0.05,
			v -> Math.round(v * 100.0) + "%",
			"Chat Opacity", "Opacity of chat text messages", "chat opacity alpha",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "chat_text_bg", opt.textBackgroundOpacity(), 0.0, 1.0, 0.05,
			v -> Math.round(v * 100.0) + "%",
			"Text Background Opacity", "Backing tint behind chat & labels", "text background opacity",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "chat_scale", opt.chatScale(), 0.0, 1.0, 0.05,
			v -> Math.round(v * 100.0) + "%",
			"Chat Text Size", "Scale of rendered chat messages", "chat scale size font",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "chat_line_spacing", opt.chatLineSpacing(), 0.0, 1.0, 0.05,
			v -> Math.round(v * 100.0) + "%",
			"Line Spacing", "Extra vertical padding between chat lines", "chat line spacing",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "chat_width", opt.chatWidth(), 0.0, 1.0, 0.05,
			v -> Math.round(v * 280.0 + 40.0) + "px",
			"Chat Width", "Maximum horizontal width of chat box", "chat width box",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "chat_h_focused", opt.chatHeightFocused(), 0.0, 1.0, 0.05,
			v -> Math.round(v * 160.0 + 20.0) + "px",
			"Focused Height", "Chat box height while typing", "chat focused height",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "chat_h_unfocused", opt.chatHeightUnfocused(), 0.0, 1.0, 0.05,
			v -> Math.round(v * 160.0 + 20.0) + "px",
			"Unfocused Height", "Chat box height during gameplay", "chat unfocused height",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "chat_delay", opt.chatDelay(), 0.0, 6.0, 0.1,
			v -> v <= 0.05 ? "None" : String.format(Locale.ROOT, "%.1fs", v),
			"Chat Delay", "Delay before displaying incoming messages", "chat delay timer",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "chat_suggest", opt.autoSuggestions(),
			"Command Suggestions", "Auto-show command completions while typing", "chat command autocomplete suggestions",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "chat_hide_names", opt.hideMatchedNames(),
			"Hide Matched Names", "Hide messages from blocked players", "hide matched names block safety",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "chat_secure_only", opt.onlyShowSecureChat(),
			"Only Show Secure Chat", "Hide cryptographically unsigned chat messages", "secure chat signed safety",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "chat_save_drafts", opt.saveChatDrafts(),
			"Save Chat Drafts", "Keep unsent text when closing chat", "chat drafts unsent",
			OptionFlag.SAVE_OPTIONS, null
		));

		nodes.add(new SettingNode.SectionNode(c, "ONLINE & PRIVACY", null));
		nodes.add(VanillaOptionAdapter.bool(
			c, "online_listing", opt.allowServerListing(),
			"Allow Server Listings", "Display your username in multiplayer server lists", "server listing online privacy",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "online_reduced_debug", opt.reducedDebugInfo(),
			"Reduced Debug Info", "Hide coordinates & block info in F3 overlay", "reduced debug f3 privacy",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "online_realms_notif", opt.realmsNotifications(),
			"Realms Notifications", "Show Realms invite & news badges", "realms notifications invites",
			OptionFlag.SAVE_OPTIONS, null
		));
		//? if >=26.3 {
		nodes.add(VanillaOptionAdapter.bool(
			c, "online_ingame_notif", opt.inGameNotification(),
			"In-Game Notifications", "Show online social toast alerts", "notifications online social",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.cycle(
			c, "online_presence", opt.sharePresence(), PresenceSharing.values(),
			v -> switch (v) {
				case NONE -> "Off";
				case LIMITED -> "Limited";
				case ALL -> "All";
			},
			"Presence Sharing", "Control online status visibility", "presence status sharing privacy",
			OptionFlag.SAVE_OPTIONS, null
		));
		//?}
	}

	// ───────────────────────── MINECRAFT: ACCESSIBILITY ─────────────────────────

	private static void buildAccessibility(final List<SettingNode> nodes, final Options opt) {
		if (opt == null) {
			return;
		}
		final SettingCategory c = SettingCategory.ACCESSIBILITY;

		nodes.add(new SettingNode.SectionNode(c, "MOTION & VISUAL COMFORT", null));
		// When a Render Engine manages Video Settings, keep Field of View accessible here (Sodium does not host FOV)
		if (VideoEngineDetector.hasVideoEngine()) {
			nodes.add(VanillaOptionAdapter.intSlider(
				c, "mc_fov", opt.fov(), 30, 110, 1,
				v -> v == 70 ? "Normal (70°)" : (v == 110 ? "Quake Pro (110°)" : (v + "°")),
				"Field of View", "Base camera field of view", "fov camera zoom video",
				OptionFlag.SAVE_OPTIONS, null
			));
		}
		nodes.add(new SettingNode.SliderNode(
			c, "fov_effects", "FOV Effects", "Intensity of sprint, flight & speed FOV shifts",
			"fov sprint speed motion dynamic accessibility", false, OptionFlag.SAVE_OPTIONS, null,
			() -> opt.fovEffectScale().get().floatValue(),
			frac -> {
				final float clamped = VanillaOptionAdapter.clamp01(frac);
				opt.fovEffectScale().set((double) clamped);
				VermeilSettingsStore.setFovEffectsScale(clamped);
			},
			() -> Math.round(opt.fovEffectScale().get() * 100.0) + "%"
		));
		nodes.add(new SettingNode.SliderNode(
			c, "damage_tilt", "Damage Tilt", "Camera shake intensity when taking damage",
			"damage tilt hurt shake camera pvp accessibility", false, OptionFlag.SAVE_OPTIONS, null,
			() -> opt.damageTiltStrength().get().floatValue(),
			frac -> {
				final float clamped = VanillaOptionAdapter.clamp01(frac);
				opt.damageTiltStrength().set((double) clamped);
				VermeilSettingsStore.setDamageTiltScale(clamped);
			},
			() -> Math.round(opt.damageTiltStrength().get() * 100.0) + "%"
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "acc_screen_fx", opt.screenEffectScale(), 0.0, 1.0, 0.05,
			v -> Math.round(v * 100.0) + "%",
			"Distortion Effects", "Nausea & Nether portal wobble intensity", "distortion nausea portal wobble",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "acc_darkness_fx", opt.darknessEffectScale(), 0.0, 1.0, 0.05,
			v -> Math.round(v * 100.0) + "%",
			"Darkness Pulsing", "Warden darkness effect pulse strength", "darkness warden pulse",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "acc_glint_speed", opt.glintSpeed(), 0.0, 1.0, 0.05,
			v -> Math.round(v * 100.0) + "%",
			"Glint Speed", "Speed of enchantment shimmer animation", "enchantment glint shimmer speed",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "acc_glint_strength", opt.glintStrength(), 0.0, 1.0, 0.05,
			v -> Math.round(v * 100.0) + "%",
			"Glint Strength", "Visibility of enchantment shimmer", "enchantment glint shimmer strength",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "acc_pano_speed", opt.panoramaSpeed(), 0.0, 1.0, 0.05,
			v -> Math.round(v * 100.0) + "%",
			"Panorama Scroll Speed", "Rotation speed of vanilla panorama backdrop", "panorama speed menu rotation",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "acc_hide_lightning", opt.hideLightningFlash(),
			"Hide Lightning Flashes", "Disable full-screen sky flash during storms", "lightning flash photosensitivity storm",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "acc_hide_splash", opt.hideSplashTexts(),
			"Hide Splash Texts", "Disable yellow splash text on vanilla Title Screen", "splash text title screen",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "acc_rotate_minecart", opt.rotateWithMinecart(),
			"Rotate with Minecart", "Follow minecart turns with camera", "minecart camera rotate rail",
			OptionFlag.SAVE_OPTIONS, null
		));

		nodes.add(new SettingNode.SectionNode(c, "CONTRAST, NARRATOR & FONT", null));
		nodes.add(VanillaOptionAdapter.cycle(
			c, "acc_narrator", opt.narrator(), NarratorStatus.values(),
			v -> switch (v) {
				case OFF -> "Off";
				case ALL -> "All";
				case CHAT -> "Chat";
				case SYSTEM -> "System";
			},
			"Narrator", "Text-to-speech readout mode", "narrator tts speech voice",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "acc_narrator_key", opt.narratorHotkey(),
			"Narrator Hotkey", "Allow Ctrl+B to toggle Narrator", "narrator ctrl b hotkey",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "acc_high_contrast", opt.highContrast(),
			"High Contrast UI", "Enable Mojang High Contrast resource pack", "high contrast accessibility theme",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "acc_hc_outline", opt.highContrastBlockOutline(),
			"High Contrast Outline", "Bright cyan block selection wireframe", "block outline highlight wireframe",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "acc_dark_logo", opt.darkMojangStudiosBackground(),
			"Monochrome Loading", "Dark black Mojang loading screen", "monochrome dark mojang logo",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "acc_bg_chat_only", opt.backgroundForChatOnly(),
			"Background for Chat Only", "Apply text backdrop only to chat", "background chat subtitles",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.doubleSlider(
			c, "acc_notif_time", opt.notificationDisplayTime(), 0.5, 10.0, 0.5,
			v -> String.format(Locale.ROOT, "%.1fx", v),
			"Notification Time", "How long toast alerts remain visible", "notification toast duration",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "acc_unicode_font", opt.forceUnicodeFont(),
			"Force Unicode Font", "Use uniform thin Unicode bitmap glyphs", "unicode font text glyphs",
			OptionFlag.SAVE_OPTIONS, null
		));
		nodes.add(VanillaOptionAdapter.bool(
			c, "acc_jp_glyphs", opt.japaneseGlyphVariants(),
			"Japanese Glyph Variants", "Prefer Japanese CJK glyph forms", "japanese cjk font glyphs",
			OptionFlag.SAVE_OPTIONS, null
		));

		nodes.add(new SettingNode.SectionNode(c, "SKIN CUSTOMIZATION", null));
		nodes.add(VanillaOptionAdapter.cycle(
			c, "skin_main_hand", opt.mainHand(), HumanoidArm.values(),
			v -> v == HumanoidArm.LEFT ? "Left" : "Right",
			"Main Hand", "Primary hand in first & third person", "hand left right arm skin",
			OptionFlag.SAVE_OPTIONS, null
		));
		addModelPartToggle(nodes, c, opt, "skin_cape", PlayerModelPart.CAPE, "Cape Layer", "Show vanilla or Vermeil cape on back");
		addModelPartToggle(nodes, c, opt, "skin_jacket", PlayerModelPart.JACKET, "Jacket", "Outer torso skin overlay");
		addModelPartToggle(nodes, c, opt, "skin_hat", PlayerModelPart.HAT, "Hat", "Outer head skin overlay");
		addModelPartToggle(nodes, c, opt, "skin_left_sleeve", PlayerModelPart.LEFT_SLEEVE, "Left Sleeve", "Outer left arm overlay");
		addModelPartToggle(nodes, c, opt, "skin_right_sleeve", PlayerModelPart.RIGHT_SLEEVE, "Right Sleeve", "Outer right arm overlay");
		addModelPartToggle(nodes, c, opt, "skin_left_pants", PlayerModelPart.LEFT_PANTS_LEG, "Left Pants", "Outer left leg overlay");
		addModelPartToggle(nodes, c, opt, "skin_right_pants", PlayerModelPart.RIGHT_PANTS_LEG, "Right Pants", "Outer right leg overlay");
	}

	private static void addModelPartToggle(
		final List<SettingNode> nodes,
		final SettingCategory c,
		final Options opt,
		final String id,
		final PlayerModelPart part,
		final String title,
		final String desc
	) {
		nodes.add(new SettingNode.ToggleNode(
			c, id, title, desc, "skin layer model part " + title, false, OptionFlag.SAVE_OPTIONS, null,
			() -> opt.isModelPartEnabled(part),
			v -> opt.setModelPart(part, v)
		));
	}

	// ───────────────────────── MINECRAFT: PACKS ─────────────────────────

	private static void buildPacks(final List<SettingNode> nodes, final Minecraft mc, final PackManagerController packs) {
		final SettingCategory c = SettingCategory.PACKS;
		packs.ensureLoaded(mc);
		nodes.add(new SettingNode.PackToolbarNode(c));
		nodes.add(new SettingNode.SectionNode(c, "ACTIVE PACKS (TOP = HIGHEST PRIORITY)", null));
		for (Pack p : packs.selectedPacks()) {
			nodes.add(new SettingNode.PackRowNode(c, p, true));
		}
		if (!packs.availablePacks().isEmpty()) {
			nodes.add(new SettingNode.SectionNode(c, "AVAILABLE PACKS", null));
			for (Pack p : packs.availablePacks()) {
				nodes.add(new SettingNode.PackRowNode(c, p, false));
			}
		}
	}

	// ───────────────────────── MINECRAFT: LANGUAGE ─────────────────────────

	private static void buildLanguages(final List<SettingNode> nodes, final Minecraft mc) {
		if (mc == null) {
			return;
		}
		final SettingCategory c = SettingCategory.LANGUAGE;
		nodes.add(new SettingNode.SectionNode(c, "DISPLAY LANGUAGE", null));
		final LanguageManager lm = mc.getLanguageManager();
		for (Map.Entry<String, LanguageInfo> e : lm.getLanguages().entrySet()) {
			nodes.add(new SettingNode.LangRowNode(c, e.getKey(), e.getValue().name(), e.getValue().region()));
		}
	}

	// ───────────────────────── MINECRAFT: MODS ─────────────────────────

	private static void buildMods(
		final List<SettingNode> nodes,
		final Minecraft mc,
		final Screen screen,
		final HostCallbacks host
	) {
		final List<ModConfigRegistry.ModConfigEntry> mods = ModConfigRegistry.discoverConfigurableMods();
		if (mods.isEmpty()) {
			return;
		}
		final SettingCategory c = SettingCategory.MODS;
		nodes.add(new SettingNode.SectionNode(c, "INSTALLED MOD SETTINGS (" + mods.size() + ")", null));
		for (ModConfigRegistry.ModConfigEntry m : mods) {
			final String tag = m.hostedInVideoEngine()
				? "In Sodium"
				: (m.version().isBlank() ? "" : ("v" + m.version()));
			final String sub = m.hostedInVideoEngine()
				? ("Configured inside Sodium Video Settings · " + m.description())
				: m.description();
			nodes.add(new SettingNode.ActionCardNode(
				c,
				"mod_cfg_" + m.id(),
				m.id(),
				m.name(),
				sub,
				tag,
				"mod config " + m.id() + (m.hostedInVideoEngine() ? " sodium layer" : ""),
				false,
				() -> host.onOpenExternalScreen(() -> ModConfigRegistry.openModConfig(mc, m.id(), screen))
			));
		}
	}

	private static String formatSoundSourceName(final SoundSource src) {
		return switch (src) {
			case MASTER -> "Master Volume";
			case MUSIC -> "Music";
			case RECORDS -> "Jukebox / Note Blocks";
			case WEATHER -> "Weather";
			case BLOCKS -> "Blocks";
			case HOSTILE -> "Hostile Creatures";
			case NEUTRAL -> "Friendly Creatures";
			case PLAYERS -> "Players";
			case AMBIENT -> "Ambient / Environment";
			case VOICE -> "Voice / Speech";
			case UI -> "UI & Menus";
		};
	}

	private static String shortenAudioDevice(final String raw) {
		// OpenAL devices often start with "OpenAL Soft on "
		final String prefix = "OpenAL Soft on ";
		return raw.startsWith(prefix) ? raw.substring(prefix.length()) : raw;
	}
}
