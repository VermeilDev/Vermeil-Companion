package com.vermeil.client.gui;

//? if >=26.3 {
import com.mojang.blaze3d.Blaze3D;
//?}
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
//? if <=26.2 {
/*import net.minecraft.util.Util;
*///?}
import com.vermeil.VermeilMod;
import com.vermeil.client.VermeilSettingsStore;
import com.vermeil.client.cape.VermeilCape;
import com.vermeil.client.gui.diorama.TitleDioramaRenderer;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.client.resources.language.LanguageManager;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;

/**
 * Centered Two-Pane Obsidian Studio Settings Workbench:
 * unifies Vermeil QoL features and ALL core Minecraft settings & submenus
 * (Appearance + Skin Layers, Gameplay, HUD, Video + Sodium/Iris, Audio, Controls + Keybinds,
 * Resource Packs, General [Accessibility + Language], and Mods) under one searchable Obsidian UI.
 */
public class VermeilSettingsScreen extends Screen {
	public static final int CAT_APPEARANCE = 0;
	public static final int CAT_GAMEPLAY = 1;
	public static final int CAT_HUD = 2;
	public static final int CAT_VIDEO = 3;
	public static final int CAT_AUDIO = 4;
	public static final int CAT_CONTROLS = 5;
	public static final int CAT_PACKS = 6;
	public static final int CAT_GENERAL = 7;
	public static final int CAT_MODS = 8;

	private static final String[] CATEGORIES = {
		"Interface", "QoL", "HUD", "Video", "Audio", "Controls", "Packs", "General", "Mods"
	};

	private enum ControlKind {
		SECTION,
		SCENE_GRID,
		HUD_PREVIEW,
		TOGGLE,
		SLIDER,
		CYCLE,
		MOD_CARD,
		KEYCAP_DECK,
		KEYBIND_FILTERS,
		KEYBIND_ROW,
		PACK_TOOLBAR,
		PACK_ROW,
		LANG_ROW
	}

	private static final class SettingItem {
		final int category;
		final String id;
		final String modId;
		final String title;
		final String desc;
		final String keywords;
		final ControlKind kind;
		final boolean fullWidth;
		final KeyMapping keyMapping;
		final Pack pack;
		final boolean packSelected;
		final String langCode;
		int x;
		int y;
		int w;
		int h;

		SettingItem(
			final int category,
			final String id,
			final String modId,
			final String title,
			final String desc,
			final String keywords,
			final ControlKind kind,
			final boolean fullWidth,
			final KeyMapping keyMapping,
			final Pack pack,
			final boolean packSelected,
			final String langCode
		) {
			this.category = category;
			this.id = id;
			this.modId = modId;
			this.title = title;
			this.desc = desc;
			this.keywords = (title + " " + desc + " " + keywords + " " + (modId != null ? modId : "") + " " + (langCode != null ? langCode : "")).toLowerCase();
			this.kind = kind;
			this.fullWidth = fullWidth;
			this.keyMapping = keyMapping;
			this.pack = pack;
			this.packSelected = packSelected;
			this.langCode = langCode;
		}
	}

	private final Screen parent;
	private final List<SettingItem> allItems = new ArrayList<>();
	private final List<SettingItem> laidOut = new ArrayList<>();
	private final int[] categoryCounts = new int[CATEGORIES.length];

	// Resource Pack working state (selectedPacks is ordered highest-priority first = top of UI)
	private static final Map<String, Identifier> PACK_ICON_CACHE = new HashMap<>();
	private final List<Pack> selectedPacks = new ArrayList<>();
	private final List<Pack> hiddenSelectedPacks = new ArrayList<>();
	private final List<Pack> availablePacks = new ArrayList<>();
	private boolean packsLoaded;
	private boolean packsDirty;

	private int activeCategory;
	private boolean pendingScrollToLanguage;
	private String activeKeybindFilter = "all";
	private String search = "";
	private boolean searchFocused;
	private double scrollOffset;
	private double maxScroll;
	private boolean draggingScrollbar;
	private double scrollbarGrabOffset;
	private String draggingSliderId;
	private KeyMapping rebindingKey;
	private boolean optionsDirty;

	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int headerH = 38;
	private int footerH = 30;
	private int sidebarW;
	private int contentX;
	private int contentW;
	private int listTop;
	private int listBottom;
	private int searchX;
	private int searchY;
	private int searchW;
	private int searchH = 20;
	private int doneBtnX;
	private int doneBtnY;
	private int doneBtnW = 66;
	private int doneBtnH = 20;
	private int vanillaBtnX;
	private int vanillaBtnY;
	private int vanillaBtnW = 86;
	private int vanillaBtnH = 18;

	public VermeilSettingsScreen(final Screen parent) {
		this(parent, CAT_APPEARANCE, false);
	}

	public VermeilSettingsScreen(final Screen parent, final int initialCategory) {
		this(parent, initialCategory, false);
	}

	public VermeilSettingsScreen(final Screen parent, final int initialCategory, final boolean scrollToLanguage) {
		super(Component.literal("Vermeil Settings"));
		this.parent = parent;
		this.activeCategory = Math.max(0, Math.min(CATEGORIES.length - 1, initialCategory));
		this.pendingScrollToLanguage = scrollToLanguage;
	}

	private void addSection(final int cat, final String label) {
		allItems.add(new SettingItem(cat, "sec_" + cat + "_" + label, null, label, "", "", ControlKind.SECTION, true, null, null, false, null));
	}

	private void addItem(
		final int cat,
		final String id,
		final String title,
		final String desc,
		final String keywords,
		final ControlKind kind,
		final boolean fullWidth
	) {
		allItems.add(new SettingItem(cat, id, null, title, desc, keywords, kind, fullWidth, null, null, false, null));
		if (kind != ControlKind.SECTION && kind != ControlKind.HUD_PREVIEW
			&& kind != ControlKind.KEYCAP_DECK && kind != ControlKind.KEYBIND_FILTERS
			&& kind != ControlKind.PACK_TOOLBAR) {
			categoryCounts[cat]++;
		}
	}

	private void addModCard(
		final int cat,
		final String id,
		final String modId,
		final String title,
		final String desc,
		final String keywords,
		final boolean fullWidth
	) {
		allItems.add(new SettingItem(cat, id, modId, title, desc, keywords, ControlKind.MOD_CARD, fullWidth, null, null, false, null));
		categoryCounts[cat]++;
	}

	private void addKeybindRow(final KeyMapping km, final String catLabel) {
		final String title = Component.translatable(km.getName()).getString();
		final String keyText = km.getTranslatedKeyMessage().getString();
		allItems.add(new SettingItem(
			CAT_CONTROLS,
			"kb_" + km.getName(),
			null,
			title,
			catLabel,
			"keybind hotkey control " + catLabel + " " + keyText,
			ControlKind.KEYBIND_ROW,
			true,
			km,
			null,
			false,
			null
		));
		categoryCounts[CAT_CONTROLS]++;
	}

	private void addPackRow(final Pack pack, final boolean selected) {
		final String title = pack.getTitle().getString();
		final String desc = pack.getDescription().getString();
		allItems.add(new SettingItem(
			CAT_PACKS,
			"pack_" + (selected ? "sel_" : "avail_") + pack.getId(),
			null,
			title,
			desc,
			"resource pack texture " + pack.getId(),
			ControlKind.PACK_ROW,
			true,
			null,
			pack,
			selected,
			null
		));
		categoryCounts[CAT_PACKS]++;
	}

	private void addLangRow(final String code, final LanguageInfo info) {
		final String title = info.name();
		final String desc = info.region() + " (" + code + ")";
		allItems.add(new SettingItem(
			CAT_GENERAL,
			"lang_" + code,
			null,
			title,
			desc,
			"language locale translate " + code + " " + info.name() + " " + info.region(),
			ControlKind.LANG_ROW,
			false,
			null,
			null,
			false,
			code
		));
		categoryCounts[CAT_GENERAL]++;
	}

	private static boolean isInternalHiddenPack(final Pack pack) {
		if (pack == null) {
			return true;
		}
		try {
			final java.lang.reflect.Method m = pack.getClass().getMethod("fabric_isHidden");
			if (Boolean.TRUE.equals(m.invoke(pack))) {
				return true;
			}
		} catch (Throwable ignored) {
		}
		try {
			final java.lang.reflect.Method m = pack.getClass().getMethod("isHidden");
			if (Boolean.TRUE.equals(m.invoke(pack))) {
				return true;
			}
		} catch (Throwable ignored) {
		}
		final String id = pack.getId();
		if ("vanilla".equals(id) || "fabric".equals(id) || "high_contrast".equals(id) || "programmer_art".equals(id)) {
			return false;
		}
		return pack.isRequired() && pack.getTitle().getString().startsWith("Fabric Mod ");
	}

	private void loadPacksFromRepository(final boolean reloadRepo) {
		if (this.minecraft == null) {
			return;
		}
		final PackRepository repo = this.minecraft.getResourcePackRepository();
		if (reloadRepo) {
			repo.reload();
		}
		selectedPacks.clear();
		hiddenSelectedPacks.clear();
		availablePacks.clear();
		final List<Pack> allSel = new ArrayList<>(repo.getSelectedPacks());
		// PackRepository stores lowest-priority first; UI shows highest-priority at the top
		for (int i = allSel.size() - 1; i >= 0; i--) {
			final Pack p = allSel.get(i);
			if (isInternalHiddenPack(p)) {
				hiddenSelectedPacks.add(p);
			} else {
				selectedPacks.add(p);
			}
		}
		for (Pack p : repo.getAvailablePacks()) {
			if (!allSel.contains(p) && !isInternalHiddenPack(p)) {
				availablePacks.add(p);
			}
		}
		packsLoaded = true;
		packsDirty = false;
	}

	private void applyResourcePacks() {
		if (this.minecraft == null || !packsDirty) {
			return;
		}
		final PackRepository repo = this.minecraft.getResourcePackRepository();
		final List<String> orderedIds = new ArrayList<>(selectedPacks.size() + hiddenSelectedPacks.size());
		// Preserve hidden internal mod packs at base priority, then apply user-ordered active packs
		for (int i = hiddenSelectedPacks.size() - 1; i >= 0; i--) {
			orderedIds.add(hiddenSelectedPacks.get(i).getId());
		}
		for (int i = selectedPacks.size() - 1; i >= 0; i--) {
			final String id = selectedPacks.get(i).getId();
			if (!orderedIds.contains(id)) {
				orderedIds.add(id);
			}
		}
		repo.setSelected(orderedIds);
		packsDirty = false;
		this.minecraft.options.updateResourcePacks(repo);
	}

	private Identifier getPackIcon(final Pack pack) {
		if (this.minecraft == null || pack == null) {
			return null;
		}
		final String id = pack.getId();
		if (PACK_ICON_CACHE.containsKey(id)) {
			return PACK_ICON_CACHE.get(id);
		}
		Identifier loaded = null;
		//? if >=26.3 {
		try (Stream<PackResources> stream = pack.open()) {
			final List<PackResources> resources = stream.toList();
			for (PackResources res : resources) {
				try (res) {
					if (loaded != null) {
						continue;
					}
					final IoSupplier<InputStream> iconSup = res.getRootResource("pack.png");
					if (iconSup == null) {
						continue;
					}
					try (InputStream in = iconSup.get()) {
						final NativeImage img = NativeImage.read(in);
						final String safeKey = id.replaceAll("[^a-z0-9_.-]", "_").toLowerCase();
						final Identifier texId = Identifier.fromNamespaceAndPath(
							VermeilMod.MOD_ID,
							"dynamic/pack_" + Integer.toHexString(id.hashCode()) + "_" + safeKey
						);
						VermeilDraw.registerDynamicTexture(this.minecraft, texId, texId.toString(), img);
						loaded = texId;
					}
				} catch (Exception ignored) {
				}
			}
		} catch (Exception ignored) {
		}
		//?}
		//? if <=26.2 {
		/*try (PackResources res = pack.open()) {
			final IoSupplier<InputStream> iconSup = res.getRootResource("pack.png");
			if (iconSup != null) {
				try (InputStream in = iconSup.get()) {
					final NativeImage img = NativeImage.read(in);
					final String safeKey = id.replaceAll("[^a-z0-9_.-]", "_").toLowerCase();
					final Identifier texId = Identifier.fromNamespaceAndPath(
						VermeilMod.MOD_ID,
						"dynamic/pack_" + Integer.toHexString(id.hashCode()) + "_" + safeKey
					);
					VermeilDraw.registerDynamicTexture(this.minecraft, texId, texId.toString(), img);
					loaded = texId;
				}
			}
		} catch (Exception ignored) {
		}
		*///?}
		PACK_ICON_CACHE.put(id, loaded);
		return loaded;
	}

	private void buildDefinitions() {
		allItems.clear();
		for (int i = 0; i < categoryCounts.length; i++) {
			categoryCounts[i] = 0;
		}

		// ── 0: VERMEIL Interface (3D Lobby Scene, Menus & Cosmetics) ──
		addSection(CAT_APPEARANCE, "TITLE SCENE");
		addItem(CAT_APPEARANCE, "title_scene", "3D Lobby Backdrop", "Choose your live 3D diorama or vanilla panorama", "scene background lobby cherry snowy lush cave", ControlKind.SCENE_GRID, true);
		addSection(CAT_APPEARANCE, "MENUS & COSMETICS");
		addItem(CAT_APPEARANCE, "custom_title", "Vermeil Menus", "Custom title, pause & browser UI", "menus theme ui screen", ControlKind.TOGGLE, false);
		addItem(CAT_APPEARANCE, "custom_cape", "Custom Cape", "Render your launcher cape live", "cloak cosmetic skin", ControlKind.TOGGLE, false);
		addItem(CAT_APPEARANCE, "title_player", "Show 3D Player", "Stand your character by the fire", "avatar model menu", ControlKind.TOGGLE, false);
		addItem(CAT_APPEARANCE, "menu_embers", "Scene Atmosphere", "Campfire embers, smoke & petals", "particles petals snow spores", ControlKind.TOGGLE, false);

		// ── 1: VERMEIL QoL ──
		addSection(CAT_GAMEPLAY, "OPTIC ZOOM & VISION");
		addItem(CAT_GAMEPLAY, "zoom_enabled", "Smooth Zoom (Hold C)", "Cinematic zoom + scroll wheel", "optifine spyglass camera", ControlKind.TOGGLE, false);
		addItem(CAT_GAMEPLAY, "fullbright", "Fullbright", "Clear vision in dark caves", "gamma nightvision light", ControlKind.TOGGLE, false);
		addItem(CAT_GAMEPLAY, "zoom_fov", "Zoom Magnification", "Target FOV while holding Zoom", "optic camera magnification", ControlKind.SLIDER, false);
		addItem(CAT_GAMEPLAY, "low_fire", "Low Fire Overlay", "Lower first-person flame height", "flame burn view", ControlKind.TOGGLE, false);
		addSection(CAT_GAMEPLAY, "CAMERA FEEL");
		addItem(CAT_GAMEPLAY, "fov_effects", "FOV Effects", "Sprint, speed & bow FOV shift", "dynamic fov speed", ControlKind.SLIDER, false);
		addItem(CAT_GAMEPLAY, "damage_tilt", "Damage Tilt", "Camera tilt when taking hits", "hurtcam shake tilt", ControlKind.SLIDER, false);

		// ── 2: HUD Overlay ──
		addItem(CAT_HUD, "hud_preview", "Live Preview", "", "", ControlKind.HUD_PREVIEW, true);
		addSection(CAT_HUD, "MINIMAL INFO PILL");
		addItem(CAT_HUD, "hud_enabled", "Enable Info Pill", "Clean top-left telemetry bar", "hud f3 overlay bar", ControlKind.TOGGLE, true);
		addItem(CAT_HUD, "hud_fps", "Show FPS", "Live framerate counter", "frames performance", ControlKind.TOGGLE, false);
		addItem(CAT_HUD, "hud_coords", "Show Coordinates", "X / Y / Z block position", "xyz location position", ControlKind.TOGGLE, false);
		addItem(CAT_HUD, "hud_facing", "Show Facing", "Cardinal direction (N/S/E/W)", "direction compass", ControlKind.TOGGLE, false);
		addItem(CAT_HUD, "hud_biome", "Show Biome", "Current world biome name", "world biome", ControlKind.TOGGLE, false);
		addItem(CAT_HUD, "hud_time", "Show Day & Clock", "In-game day and 24h time", "clock day time", ControlKind.TOGGLE, false);

		// ── 3: Minecraft Video (with 1-click Sodium & Iris integration cards + real mod icons!) ──
		if (ModSettingsBridge.hasSodiumVideo() || ModSettingsBridge.hasIrisShaders()) {
			addSection(CAT_VIDEO, "RENDER ENGINE & SHADERS");
			if (ModSettingsBridge.hasSodiumVideo()) {
				addModCard(CAT_VIDEO, "mod_video_sodium", "sodium", "Sodium Video Settings", "Advanced performance, chunk & quality UI", "sodium reeses video performance chunks fps", !ModSettingsBridge.hasIrisShaders());
			}
			if (ModSettingsBridge.hasIrisShaders()) {
				addModCard(CAT_VIDEO, "mod_video_iris", "iris", "Shader Packs (Iris)", "Load & configure shaders live", "iris shader packs optifine shadows", !ModSettingsBridge.hasSodiumVideo());
			}
		}
		addSection(CAT_VIDEO, "DISPLAY & PERFORMANCE");
		addItem(CAT_VIDEO, "mc_fov", "Field of View", "Base camera field of view", "fov camera quake angle", ControlKind.SLIDER, false);
		addItem(CAT_VIDEO, "mc_render_dist", "Render Distance", "Visible chunk radius", "chunks view distance fog", ControlKind.SLIDER, false);
		addItem(CAT_VIDEO, "mc_sim_dist", "Simulation Distance", "Active entity tick radius", "chunks ticks entities", ControlKind.SLIDER, false);
		addItem(CAT_VIDEO, "mc_max_fps", "Max Framerate", "Frame limit (260 = Unlimited)", "fps hz refresh cap", ControlKind.SLIDER, false);
		addItem(CAT_VIDEO, "mc_gamma", "Brightness", "Vanilla gamma level", "gamma dark light", ControlKind.SLIDER, false);
		addItem(CAT_VIDEO, "mc_gui_scale", "GUI Scale", "Interface scaling multiplier", "ui size scale", ControlKind.CYCLE, false);
		addItem(CAT_VIDEO, "mc_graphics", "Graphics Quality", "Fast, Fancy or Fabulous", "preset quality leaves", ControlKind.CYCLE, false);
		addItem(CAT_VIDEO, "mc_vsync", "VSync", "Sync frames to display Hz", "tearing monitor", ControlKind.TOGGLE, false);
		addItem(CAT_VIDEO, "mc_fullscreen", "Fullscreen", "Toggle fullscreen window", "window display monitor", ControlKind.TOGGLE, false);
		addSection(CAT_VIDEO, "WORLD DETAILS");
		addItem(CAT_VIDEO, "mc_clouds", "Clouds", "Off, Fast or Fancy clouds", "sky weather", ControlKind.CYCLE, false);
		addItem(CAT_VIDEO, "mc_particles", "Particles", "All, Decreased or Minimal", "effects performance", ControlKind.CYCLE, false);
		addItem(CAT_VIDEO, "mc_ao", "Smooth Lighting", "Ambient occlusion shading", "ao shadows lighting", ControlKind.TOGGLE, false);
		addItem(CAT_VIDEO, "mc_shadows", "Entity Shadows", "Shadows beneath mobs", "mobs players shadow", ControlKind.TOGGLE, false);
		addItem(CAT_VIDEO, "mc_bobbing", "View Bobbing", "Walking camera motion", "walk shake camera", ControlKind.TOGGLE, false);

		// ── 4: Minecraft Audio ──
		addSection(CAT_AUDIO, "VOLUME MIXER");
		addItem(CAT_AUDIO, "snd_master", "Master Volume", "Overall game output", "sound audio mute", ControlKind.SLIDER, true);
		addItem(CAT_AUDIO, "snd_music", "Music", "Soundtrack & menu music", "song ost", ControlKind.SLIDER, false);
		addItem(CAT_AUDIO, "snd_blocks", "Blocks", "Mining, placing & steps", "footsteps mining", ControlKind.SLIDER, false);
		addItem(CAT_AUDIO, "snd_hostile", "Hostile Mobs", "Monsters & threats", "zombies creepers", ControlKind.SLIDER, false);
		addItem(CAT_AUDIO, "snd_neutral", "Friendly Mobs", "Passive animals & farms", "animals cows sheep", ControlKind.SLIDER, false);
		addItem(CAT_AUDIO, "snd_players", "Players", "Combat, eating & players", "pvp footsteps", ControlKind.SLIDER, false);
		addItem(CAT_AUDIO, "snd_weather", "Weather", "Rain, thunder & wind", "rain storm", ControlKind.SLIDER, false);
		addItem(CAT_AUDIO, "snd_records", "Jukebox & Notes", "Music discs & note blocks", "discs records", ControlKind.SLIDER, false);
		addItem(CAT_AUDIO, "snd_ambient", "Ambient", "Cave & world ambience", "cave eerie", ControlKind.SLIDER, false);
		addSection(CAT_AUDIO, "ACCESSIBILITY & SPATIAL");
		addItem(CAT_AUDIO, "mc_subtitles", "Show Subtitles", "Closed captions for sounds", "captions accessibility", ControlKind.TOGGLE, false);
		addItem(CAT_AUDIO, "mc_dir_audio", "Directional Audio", "HRTF 3D spatial audio", "hrtf headphones stereo", ControlKind.TOGGLE, false);

		// ── 5: Controls (Hero Vermeil Keycap Cluster + Filter Pills + Mouse & Movement + Keybinds!) ──
		if (this.minecraft != null && this.minecraft.options != null && this.minecraft.options.keyMappings != null) {
			addItem(CAT_CONTROLS, "kb_deck", "Keycap Cluster", "", "keybind wasd mouse controls", ControlKind.KEYCAP_DECK, true);
			addItem(CAT_CONTROLS, "kb_filters", "Keybind Filters", "", "keybind filter category conflicts", ControlKind.KEYBIND_FILTERS, true);
		}
		addSection(CAT_CONTROLS, "MOUSE & MOVEMENT");
		addItem(CAT_CONTROLS, "mc_sensitivity", "Mouse Sensitivity", "Camera look speed", "aim dpi mouse", ControlKind.SLIDER, true);
		addItem(CAT_CONTROLS, "mc_toggle_sprint", "Toggle Sprint", "Tap sprint instead of hold", "run movement key", ControlKind.TOGGLE, false);
		addItem(CAT_CONTROLS, "mc_toggle_crouch", "Toggle Sneak", "Tap sneak instead of hold", "crouch shift movement", ControlKind.TOGGLE, false);
		addItem(CAT_CONTROLS, "mc_auto_jump", "Auto-Jump", "Auto-step up 1-block ledges", "jump step movement", ControlKind.TOGGLE, false);
		addItem(CAT_CONTROLS, "mc_invert_y", "Invert Mouse Y", "Flip vertical camera axis", "invert pitch mouse", ControlKind.TOGGLE, false);

		if (this.minecraft != null && this.minecraft.options != null && this.minecraft.options.keyMappings != null) {
			final Map<KeyMapping.Category, List<KeyMapping>> grouped = new LinkedHashMap<>();
			for (KeyMapping km : this.minecraft.options.keyMappings) {
				grouped.computeIfAbsent(km.getCategory(), k -> new ArrayList<>()).add(km);
			}
			for (Map.Entry<KeyMapping.Category, List<KeyMapping>> entry : grouped.entrySet()) {
				final String catName = entry.getKey().label().getString();
				addSection(CAT_CONTROLS, "KEYBINDS · " + catName.toUpperCase());
				for (KeyMapping km : entry.getValue()) {
					addKeybindRow(km, catName);
				}
			}
		}

		// ── 6: Resource Packs (Full Native Custom Pack Manager!) ──
		if (this.minecraft != null) {
			if (!packsLoaded) {
				loadPacksFromRepository(false);
			}
			addItem(CAT_PACKS, "pack_toolbar", "Resource Packs", "", "packs folder reload texture", ControlKind.PACK_TOOLBAR, true);
			addSection(CAT_PACKS, "ACTIVE PACKS (" + selectedPacks.size() + ")");
			for (Pack p : selectedPacks) {
				addPackRow(p, true);
			}
			addSection(CAT_PACKS, "AVAILABLE PACKS (" + availablePacks.size() + ")");
			for (Pack p : availablePacks) {
				addPackRow(p, false);
			}
		}

		// ── 7: General (Native Skin Layers + Accessibility + Searchable Language Picker!) ──
		addSection(CAT_GENERAL, "SKIN LAYERS");
		addItem(CAT_GENERAL, "skin_main_hand", "Main Hand", "Primary held item hand", "skin arm left right offhand", ControlKind.CYCLE, false);
		addItem(CAT_GENERAL, "skin_cape", "Cape Layer", "Show skin cape model layer", "skin cloak model", ControlKind.TOGGLE, false);
		addItem(CAT_GENERAL, "skin_jacket", "Jacket", "Outer torso skin layer", "skin torso coat", ControlKind.TOGGLE, false);
		addItem(CAT_GENERAL, "skin_hat", "Hat", "Outer head skin layer", "skin helmet head", ControlKind.TOGGLE, false);
		addItem(CAT_GENERAL, "skin_left_sleeve", "Left Sleeve", "Outer left arm skin layer", "skin arm sleeve", ControlKind.TOGGLE, false);
		addItem(CAT_GENERAL, "skin_right_sleeve", "Right Sleeve", "Outer right arm skin layer", "skin arm sleeve", ControlKind.TOGGLE, false);
		addItem(CAT_GENERAL, "skin_left_pants", "Left Pants", "Outer left leg skin layer", "skin leg pants", ControlKind.TOGGLE, false);
		addItem(CAT_GENERAL, "skin_right_pants", "Right Pants", "Outer right leg skin layer", "skin leg pants", ControlKind.TOGGLE, false);
		addSection(CAT_GENERAL, "ACCESSIBILITY");
		addItem(CAT_GENERAL, "acc_narrator", "Narrator", "Text-to-speech screen & chat reader", "accessibility voice tts", ControlKind.CYCLE, false);
		addItem(CAT_GENERAL, "acc_narrator_key", "Narrator Hotkey", "Toggle Narrator with Ctrl+B", "accessibility shortcut key", ControlKind.TOGGLE, false);
		addItem(CAT_GENERAL, "acc_high_contrast", "High Contrast UI", "Enhance contrast of game menus", "accessibility contrast vision", ControlKind.TOGGLE, false);
		addItem(CAT_GENERAL, "acc_hc_outline", "High Contrast Outline", "Brighter block selection outline", "accessibility contrast block", ControlKind.TOGGLE, false);
		addItem(CAT_GENERAL, "acc_dark_logo", "Monochrome Loading", "Dark Mojang Studios loading screen", "accessibility dark splash logo", ControlKind.TOGGLE, false);
		addItem(CAT_GENERAL, "acc_screen_fx", "Distortion Effects", "Nausea & Nether portal swirl intensity", "accessibility motion sickness portal", ControlKind.SLIDER, false);
		addItem(CAT_GENERAL, "acc_chat_opacity", "Chat Text Opacity", "Visibility of incoming chat messages", "accessibility chat alpha", ControlKind.SLIDER, false);
		addItem(CAT_GENERAL, "acc_text_bg", "Text Background Opacity", "Backing behind chat & tooltips", "accessibility background chat", ControlKind.SLIDER, false);
		addItem(CAT_GENERAL, "acc_notif_time", "Notification Time", "How long toast popups stay visible", "accessibility toast duration", ControlKind.SLIDER, false);

		if (this.minecraft != null) {
			final LanguageManager lm = this.minecraft.getLanguageManager();
			final String currentLang = lm.getSelected();
			addSection(CAT_GENERAL, "LANGUAGE");
			final LanguageInfo activeInfo = lm.getLanguages().get(currentLang);
			if (activeInfo != null) {
				addLangRow(currentLang, activeInfo);
			}
			for (Map.Entry<String, LanguageInfo> entry : lm.getLanguages().entrySet()) {
				if (!entry.getKey().equals(currentLang)) {
					addLangRow(entry.getKey(), entry.getValue());
				}
			}
		}

		// ── 8: Installed Mod Configs (auto-discovered via ModMenu + Sodium/Iris with real mod icons!) ──
		final List<ModSettingsBridge.ModConfigEntry> mods = ModSettingsBridge.discoverConfigurableMods();
		if (!mods.isEmpty()) {
			addSection(CAT_MODS, "INSTALLED MOD SETTINGS (" + mods.size() + ")");
			for (ModSettingsBridge.ModConfigEntry m : mods) {
				final String sub = m.version().isEmpty() ? m.description() : ("v" + m.version() + " · " + m.description());
				addModCard(CAT_MODS, "mod_cfg_" + m.id(), m.id(), m.name(), sub, "mod config " + m.id(), false);
			}
		}
	}

	@Override
	protected void init() {
		panelW = Math.max(412, Math.min(696, this.width - 32));
		panelH = Math.max(228, Math.min(444, this.height - 26));
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;

		sidebarW = panelW >= 540 ? 128 : 104;
		contentX = panelX + sidebarW + 12;
		contentW = panelW - sidebarW - 24;
		listTop = panelY + headerH + 8;
		listBottom = panelY + panelH - footerH - 6;

		searchW = Math.max(156, Math.min(264, panelW - 220));
		searchX = panelX + panelW - searchW - 12;
		searchY = panelY + (headerH - searchH) / 2;

		doneBtnX = panelX + panelW - doneBtnW - 12;
		doneBtnY = panelY + panelH - footerH + (footerH - doneBtnH) / 2;

		vanillaBtnX = panelX + 10;
		vanillaBtnY = panelY + panelH - footerH + (footerH - vanillaBtnH) / 2;

		syncNativeOptionsToStore();
		buildDefinitions();
		relayoutItems();

		if (pendingScrollToLanguage && activeCategory == CAT_GENERAL) {
			pendingScrollToLanguage = false;
			for (SettingItem item : laidOut) {
				if (item.kind == ControlKind.SECTION && "LANGUAGE".equals(item.title)) {
					scrollOffset = Math.max(0.0, Math.min(maxScroll, item.y));
					break;
				}
			}
		}

		VermeilScreens.setTextInputActive(this.minecraft, this, true, searchX, searchY, searchX + searchW, searchY + searchH);
	}

	private void syncNativeOptionsToStore() {
		if (this.minecraft != null && this.minecraft.options != null) {
			final float fovEff = this.minecraft.options.fovEffectScale().get().floatValue();
			if (Math.abs(fovEff - VermeilSettingsStore.getFovEffectsScale()) > 0.0005F) {
				VermeilSettingsStore.setFovEffectsScale(fovEff);
			}
			final float dmgTilt = this.minecraft.options.damageTiltStrength().get().floatValue();
			if (Math.abs(dmgTilt - VermeilSettingsStore.getDamageTiltScale()) > 0.0005F) {
				VermeilSettingsStore.setDamageTiltScale(dmgTilt);
			}
		}
	}

	@Override
	public void removed() {
		VermeilScreens.setTextInputActive(this.minecraft, this, false, 0, 0, 0, 0);
		super.removed();
	}

	private int visibleCategoryCount() {
		return categoryCounts[CAT_MODS] == 0 ? CATEGORIES.length - 1 : CATEGORIES.length;
	}

	/** Computes vertical spacing for the grouped sidebar (2 micro-headers + 8 or 9 category rows). */
	private int sidebarRowPitch() {
		final int bodyH = Math.max(80, (panelY + panelH - footerH) - (panelY + headerH + 1) - 34);
		return Math.min(21, Math.max(13, bodyH / Math.max(1, visibleCategoryCount())));
	}

	/** Returns the Y top of category index {@code idx} accounting for VERMEIL and MINECRAFT micro-headers. */
	private int sidebarCategoryY(final int idx) {
		final int rowPitch = sidebarRowPitch();
		final int header1H = 12;
		final int header2H = 17;
		final int sideTop = panelY + headerH + 5;
		int y = sideTop + header1H;
		for (int i = 0; i < idx; i++) {
			if (i == CAT_MODS && categoryCounts[CAT_MODS] == 0) {
				continue;
			}
			y += rowPitch;
			if (i == CAT_HUD) {
				y += header2H;
			}
		}
		return y;
	}

	private int[] scrollbarThumbRect() {
		final int viewH = Math.max(1, listBottom - listTop);
		if (maxScroll <= 0.0) {
			return new int[] {listTop, viewH};
		}
		final int barH = Math.max(22, Math.round(viewH * (viewH / (float) (viewH + maxScroll))));
		final int barY = listTop + Math.round((float) (scrollOffset / maxScroll) * (viewH - barH));
		return new int[] {barY, barH};
	}

	private String keybindFilterBucket(final KeyMapping km) {
		if (km == null) {
			return "misc";
		}
		final KeyMapping.Category cat = km.getCategory();
		if (cat == KeyMapping.Category.MOVEMENT) return "movement";
		if (cat == KeyMapping.Category.GAMEPLAY) return "gameplay";
		if (cat == KeyMapping.Category.INVENTORY || cat == KeyMapping.Category.CREATIVE) return "inventory";
		if (cat == KeyMapping.Category.MULTIPLAYER) return "multiplayer";
		if (cat == KeyMapping.Category.MISC || cat == KeyMapping.Category.SPECTATOR || cat == KeyMapping.Category.DEBUG) return "misc";
		return "mods";
	}

	private boolean hasModKeybinds() {
		if (this.minecraft == null || this.minecraft.options == null) {
			return false;
		}
		for (KeyMapping km : this.minecraft.options.keyMappings) {
			if ("mods".equals(keybindFilterBucket(km))) {
				return true;
			}
		}
		return false;
	}

	private int countKeybindConflicts() {
		if (this.minecraft == null || this.minecraft.options == null) {
			return 0;
		}
		int n = 0;
		for (KeyMapping km : this.minecraft.options.keyMappings) {
			if (isKeyConflict(km)) {
				n++;
			}
		}
		return n;
	}

	private List<String[]> keybindFilterPills() {
		final List<String[]> pills = new ArrayList<>();
		pills.add(new String[] {"all", "All"});
		pills.add(new String[] {"movement", "Movement"});
		pills.add(new String[] {"gameplay", "Gameplay"});
		pills.add(new String[] {"inventory", "Inventory"});
		pills.add(new String[] {"multiplayer", "Multiplayer"});
		pills.add(new String[] {"misc", "Misc"});
		if (hasModKeybinds()) {
			pills.add(new String[] {"mods", "Mods"});
		}
		final int conflicts = countKeybindConflicts();
		pills.add(new String[] {"conflicts", conflicts > 0 ? ("Conflicts (" + conflicts + ")") : "Conflicts"});
		return pills;
	}

	private int measureFilterPillsHeight(final int availW) {
		final List<String[]> pills = keybindFilterPills();
		int px = 0;
		int rows = 1;
		for (String[] p : pills) {
			final int pw = this.font.width(p[1]) + 12;
			if (px > 0 && px + pw > availW) {
				rows++;
				px = 0;
			}
			px += pw + 4;
		}
		return rows * 20 + 2;
	}

	//? if >=26.3 {
	@Override
	public boolean isInputCaptured() {
		return rebindingKey != null || searchFocused || !search.isEmpty();
	}
	//?}

	private void relayoutItems() {
		laidOut.clear();
		final String q = search.trim().toLowerCase();
		final boolean searching = !q.isEmpty();
		final int cols = contentW >= 326 ? 2 : 1;
		final int colGap = 8;
		final int colW = cols == 2 ? (contentW - colGap) / 2 : contentW;

		int curY = 0;
		int colIdx = 0;
		int rowMaxH = 0;

		for (SettingItem item : allItems) {
			if (searching) {
				if (item.kind == ControlKind.SECTION || item.kind == ControlKind.HUD_PREVIEW
					|| item.kind == ControlKind.KEYCAP_DECK || item.kind == ControlKind.KEYBIND_FILTERS
					|| item.kind == ControlKind.PACK_TOOLBAR || item.id.startsWith("mod_video_")) {
					continue;
				}
				if (!item.keywords.contains(q)) {
					continue;
				}
			} else {
				if (item.category != activeCategory) {
					continue;
				}
				// Apply interactive Keybind Category / Conflicts filter in Controls tab
				if (activeCategory == CAT_CONTROLS && !"all".equals(activeKeybindFilter)) {
					if (item.kind == ControlKind.SECTION || item.kind == ControlKind.SLIDER || item.kind == ControlKind.TOGGLE) {
						continue;
					}
					if (item.kind == ControlKind.KEYBIND_ROW) {
						if ("conflicts".equals(activeKeybindFilter)) {
							if (!isKeyConflict(item.keyMapping)) {
								continue;
							}
						} else if (!activeKeybindFilter.equals(keybindFilterBucket(item.keyMapping))) {
							continue;
						}
					}
				}
			}

			final int itemH = switch (item.kind) {
				case SECTION -> 16;
				case HUD_PREVIEW -> 34;
				case SCENE_GRID -> (contentW >= 340) ? 58 : 96;
				case TOGGLE, CYCLE -> 38;
				case MOD_CARD -> 42;
				case SLIDER -> 48;
				case KEYCAP_DECK -> 98;
				case KEYBIND_FILTERS -> measureFilterPillsHeight(contentW);
				case PACK_TOOLBAR -> 28;
				case KEYBIND_ROW -> 26;
				case PACK_ROW -> 42;
				case LANG_ROW -> 34;
			};

			final boolean spanFull = item.fullWidth || cols == 1 || item.kind == ControlKind.SECTION;
			if (spanFull) {
				if (colIdx > 0) {
					curY += rowMaxH + 6;
					colIdx = 0;
					rowMaxH = 0;
				}
				if (item.kind == ControlKind.SECTION && curY > 0) {
					curY += 4;
				}
				item.x = contentX;
				item.y = curY;
				item.w = contentW;
				item.h = itemH;
				laidOut.add(item);
				curY += itemH + (item.kind == ControlKind.SECTION || item.kind == ControlKind.KEYBIND_ROW ? 4 : 6);
			} else {
				item.x = contentX + colIdx * (colW + colGap);
				item.y = curY;
				item.w = colW;
				item.h = itemH;
				laidOut.add(item);
				rowMaxH = Math.max(rowMaxH, itemH);
				colIdx++;
				if (colIdx >= cols) {
					curY += rowMaxH + 6;
					colIdx = 0;
					rowMaxH = 0;
				}
			}
		}
		if (colIdx > 0) {
			curY += rowMaxH + 6;
		}

		final int viewH = Math.max(1, listBottom - listTop);
		maxScroll = Math.max(0.0, curY - viewH);
		scrollOffset = Math.max(0.0, Math.min(maxScroll, scrollOffset));
	}

	@Override
	public void onClose() {
		rebindingKey = null;
		flushVanillaOptionsIfNeeded();
		if (packsDirty) {
			applyResourcePacks();
		}
		if (parent instanceof VermeilTitleScreen && !VermeilSettingsStore.isCustomTitleScreenEnabled()) {
			VermeilScreens.openVanilla(this.minecraft, new TitleScreen(false));
			return;
		}
		if (parent instanceof TitleScreen && VermeilSettingsStore.isCustomTitleScreenEnabled()) {
			VermeilScreens.open(this.minecraft, new VermeilTitleScreen());
			return;
		}
		VermeilScreens.open(this.minecraft, parent);
	}

	private void flushVanillaOptionsIfNeeded() {
		if (optionsDirty && this.minecraft != null && this.minecraft.options != null) {
			optionsDirty = false;
			this.minecraft.options.save();
		}
	}

	private void playClick() {
		VermeilDraw.playClickSound(this.minecraft);
	}

	private boolean isKeyConflict(final KeyMapping km) {
		if (km == null || km.isUnbound() || this.minecraft == null || this.minecraft.options == null) {
			return false;
		}
		final boolean isDebug = km.getCategory() == KeyMapping.Category.DEBUG;
		for (KeyMapping other : this.minecraft.options.keyMappings) {
			if (other == km || other.isUnbound()) {
				continue;
			}
			// F3+key debug chords only conflict with other debug chords, never with normal gameplay keys!
			if ((other.getCategory() == KeyMapping.Category.DEBUG) != isDebug) {
				continue;
			}
			if (km.same(other)) {
				return true;
			}
		}
		return false;
	}

	private boolean hasAnyModifiedKeybind() {
		if (this.minecraft == null || this.minecraft.options == null) {
			return false;
		}
		for (KeyMapping km : this.minecraft.options.keyMappings) {
			if (!km.isDefault()) {
				return true;
			}
		}
		return false;
	}

	// ───────────────────────── State Read / Write ─────────────────────────

	private boolean getToggleValue(final String id) {
		final Options opt = this.minecraft != null ? this.minecraft.options : null;
		return switch (id) {
			case "custom_title" -> VermeilSettingsStore.isCustomTitleScreenEnabled();
			case "custom_cape" -> VermeilSettingsStore.isCapeEnabled();
			case "menu_embers" -> VermeilSettingsStore.isMenuEmbersEnabled();
			case "title_player" -> VermeilSettingsStore.isTitlePlayerEnabled();
			case "skin_cape" -> opt != null && opt.isModelPartEnabled(PlayerModelPart.CAPE);
			case "skin_jacket" -> opt != null && opt.isModelPartEnabled(PlayerModelPart.JACKET);
			case "skin_hat" -> opt != null && opt.isModelPartEnabled(PlayerModelPart.HAT);
			case "skin_left_sleeve" -> opt != null && opt.isModelPartEnabled(PlayerModelPart.LEFT_SLEEVE);
			case "skin_right_sleeve" -> opt != null && opt.isModelPartEnabled(PlayerModelPart.RIGHT_SLEEVE);
			case "skin_left_pants" -> opt != null && opt.isModelPartEnabled(PlayerModelPart.LEFT_PANTS_LEG);
			case "skin_right_pants" -> opt != null && opt.isModelPartEnabled(PlayerModelPart.RIGHT_PANTS_LEG);
			case "zoom_enabled" -> VermeilSettingsStore.isZoomEnabled();
			case "fullbright" -> VermeilSettingsStore.isFullbrightEnabled();
			case "low_fire" -> VermeilSettingsStore.isLowFireEnabled();
			case "hud_enabled" -> VermeilSettingsStore.isHudEnabled();
			case "hud_fps" -> VermeilSettingsStore.isHudShowFps();
			case "hud_coords" -> VermeilSettingsStore.isHudShowCoords();
			case "hud_facing" -> VermeilSettingsStore.isHudShowFacing();
			case "hud_biome" -> VermeilSettingsStore.isHudShowBiome();
			case "hud_time" -> VermeilSettingsStore.isHudShowTime();
			case "mc_vsync" -> opt != null && opt.enableVsync().get();
			case "mc_fullscreen" -> opt != null && opt.fullscreen().get();
			case "mc_ao" -> opt != null && opt.ambientOcclusion().get();
			case "mc_shadows" -> opt != null && opt.entityShadows().get();
			case "mc_bobbing" -> opt != null && opt.bobView().get();
			case "mc_subtitles" -> opt != null && opt.showSubtitles().get();
			case "mc_dir_audio" -> opt != null && opt.directionalAudio().get();
			case "mc_toggle_sprint" -> opt != null && opt.toggleSprint().get();
			case "mc_toggle_crouch" -> opt != null && opt.toggleCrouch().get();
			case "mc_auto_jump" -> opt != null && opt.autoJump().get();
			case "mc_invert_y" -> opt != null && opt.invertMouseY().get();
			case "acc_narrator_key" -> opt != null && opt.narratorHotkey().get();
			case "acc_high_contrast" -> opt != null && opt.highContrast().get();
			case "acc_hc_outline" -> opt != null && opt.highContrastBlockOutline().get();
			case "acc_dark_logo" -> opt != null && opt.darkMojangStudiosBackground().get();
			default -> false;
		};
	}

	private void flipToggle(final String id) {
		final boolean next = !getToggleValue(id);
		final Options opt = this.minecraft != null ? this.minecraft.options : null;
		switch (id) {
			case "custom_title" -> VermeilSettingsStore.setCustomTitleScreenEnabled(next);
			case "custom_cape" -> {
				VermeilSettingsStore.setCapeEnabled(next);
				if (this.minecraft != null) {
					VermeilCape.refresh(this.minecraft);
				}
			}
			case "menu_embers" -> VermeilSettingsStore.setMenuEmbersEnabled(next);
			case "title_player" -> VermeilSettingsStore.setTitlePlayerEnabled(next);
			case "skin_cape" -> setModelPart(opt, PlayerModelPart.CAPE, next);
			case "skin_jacket" -> setModelPart(opt, PlayerModelPart.JACKET, next);
			case "skin_hat" -> setModelPart(opt, PlayerModelPart.HAT, next);
			case "skin_left_sleeve" -> setModelPart(opt, PlayerModelPart.LEFT_SLEEVE, next);
			case "skin_right_sleeve" -> setModelPart(opt, PlayerModelPart.RIGHT_SLEEVE, next);
			case "skin_left_pants" -> setModelPart(opt, PlayerModelPart.LEFT_PANTS_LEG, next);
			case "skin_right_pants" -> setModelPart(opt, PlayerModelPart.RIGHT_PANTS_LEG, next);
			case "zoom_enabled" -> VermeilSettingsStore.setZoomEnabled(next);
			case "fullbright" -> VermeilSettingsStore.setFullbrightEnabled(next);
			case "low_fire" -> VermeilSettingsStore.setLowFireEnabled(next);
			case "hud_enabled" -> VermeilSettingsStore.setHudEnabled(next);
			case "hud_fps" -> VermeilSettingsStore.setHudShowFps(next);
			case "hud_coords" -> VermeilSettingsStore.setHudShowCoords(next);
			case "hud_facing" -> VermeilSettingsStore.setHudShowFacing(next);
			case "hud_biome" -> VermeilSettingsStore.setHudShowBiome(next);
			case "hud_time" -> VermeilSettingsStore.setHudShowTime(next);
			case "mc_vsync" -> {
				if (opt != null) {
					opt.enableVsync().set(next);
					optionsDirty = true;
				}
			}
			case "mc_fullscreen" -> {
				if (opt != null && this.minecraft != null) {
					opt.fullscreen().set(next);
					//? if >=26.1 {
					this.minecraft.getWindow().updateFullscreenIfChanged();
					//?}
					//? if <=1.21.11 {
					/*if (this.minecraft.getWindow().isFullscreen() != next) {
						this.minecraft.getWindow().toggleFullScreen();
					}
					*///?}
					optionsDirty = true;
				}
			}
			case "mc_ao" -> {
				if (opt != null) {
					opt.ambientOcclusion().set(next);
					optionsDirty = true;
				}
			}
			case "mc_shadows" -> {
				if (opt != null) {
					opt.entityShadows().set(next);
					optionsDirty = true;
				}
			}
			case "mc_bobbing" -> {
				if (opt != null) {
					opt.bobView().set(next);
					optionsDirty = true;
				}
			}
			case "mc_subtitles" -> {
				if (opt != null) {
					opt.showSubtitles().set(next);
					optionsDirty = true;
				}
			}
			case "mc_dir_audio" -> {
				if (opt != null) {
					opt.directionalAudio().set(next);
					optionsDirty = true;
				}
			}
			case "mc_toggle_sprint" -> {
				if (opt != null) {
					opt.toggleSprint().set(next);
					optionsDirty = true;
				}
			}
			case "mc_toggle_crouch" -> {
				if (opt != null) {
					opt.toggleCrouch().set(next);
					optionsDirty = true;
				}
			}
			case "mc_auto_jump" -> {
				if (opt != null) {
					opt.autoJump().set(next);
					optionsDirty = true;
				}
			}
			case "mc_invert_y" -> {
				if (opt != null) {
					opt.invertMouseY().set(next);
					optionsDirty = true;
				}
			}
			case "acc_narrator_key" -> {
				if (opt != null) {
					opt.narratorHotkey().set(next);
					optionsDirty = true;
				}
			}
			case "acc_high_contrast" -> {
				if (opt != null) {
					opt.highContrast().set(next);
					optionsDirty = true;
				}
			}
			case "acc_hc_outline" -> {
				if (opt != null) {
					opt.highContrastBlockOutline().set(next);
					optionsDirty = true;
				}
			}
			case "acc_dark_logo" -> {
				if (opt != null) {
					opt.darkMojangStudiosBackground().set(next);
					optionsDirty = true;
				}
			}
			default -> {}
		}
		flushVanillaOptionsIfNeeded();
		playClick();
	}

	private void setModelPart(final Options opt, final PlayerModelPart part, final boolean enabled) {
		if (opt != null) {
			opt.setModelPart(part, enabled);
			optionsDirty = true;
		}
	}

	private String getCycleLabel(final String id) {
		final Options opt = this.minecraft != null ? this.minecraft.options : null;
		if (opt == null) {
			return "-";
		}
		return switch (id) {
			case "skin_main_hand" -> opt.mainHand().get() == HumanoidArm.LEFT ? "Left" : "Right";
			case "acc_narrator" -> switch (opt.narrator().get()) {
				case OFF -> "Off";
				case ALL -> "All";
				case CHAT -> "Chat";
				case SYSTEM -> "System";
			};
			case "mc_gui_scale" -> {
				final int gs = opt.guiScale().get();
				yield gs == 0 ? "Auto" : (gs + "x");
			}
			case "mc_graphics" -> switch (opt.graphicsPreset().get()) {
				case FAST -> "Fast";
				case FANCY -> "Fancy";
				case FABULOUS -> "Fabulous";
				case CUSTOM -> "Custom";
			};
			case "mc_clouds" -> switch (opt.cloudStatus().get()) {
				case OFF -> "Off";
				case FAST -> "Fast";
				case FANCY -> "Fancy";
			};
			case "mc_particles" -> switch (opt.particles().get()) {
				case ALL -> "All";
				case DECREASED -> "Decreased";
				case MINIMAL -> "Minimal";
			};
			default -> "";
		};
	}

	private void stepCycle(final String id) {
		final Options opt = this.minecraft != null ? this.minecraft.options : null;
		if (opt == null || this.minecraft == null) {
			return;
		}
		switch (id) {
			case "skin_main_hand" -> opt.mainHand().set(
				opt.mainHand().get() == HumanoidArm.RIGHT ? HumanoidArm.LEFT : HumanoidArm.RIGHT
			);
			case "acc_narrator" -> {
				final NarratorStatus[] vals = NarratorStatus.values();
				opt.narrator().set(vals[(opt.narrator().get().ordinal() + 1) % vals.length]);
			}
			case "mc_gui_scale" -> {
				final int max = Math.max(1, this.minecraft.getWindow().calculateScale(0, this.minecraft.isEnforceUnicode()));
				opt.guiScale().set((opt.guiScale().get() + 1) % (max + 1));
			}
			case "mc_graphics" -> {
				final GraphicsPreset cur = opt.graphicsPreset().get();
				final GraphicsPreset next = switch (cur) {
					case FAST -> GraphicsPreset.FANCY;
					case FANCY -> GraphicsPreset.FABULOUS;
					case FABULOUS, CUSTOM -> GraphicsPreset.FAST;
				};
				opt.applyGraphicsPreset(next);
			}
			case "mc_clouds" -> {
				final CloudStatus[] vals = CloudStatus.values();
				opt.cloudStatus().set(vals[(opt.cloudStatus().get().ordinal() + 1) % vals.length]);
			}
			case "mc_particles" -> {
				final ParticleStatus[] vals = ParticleStatus.values();
				opt.particles().set(vals[(opt.particles().get().ordinal() + 1) % vals.length]);
			}
			default -> {}
		}
		optionsDirty = true;
		flushVanillaOptionsIfNeeded();
		playClick();
	}

	private float getSliderFraction(final String id) {
		final Options opt = this.minecraft != null ? this.minecraft.options : null;
		return switch (id) {
			case "fov_effects" -> VermeilSettingsStore.getFovEffectsScale();
			case "damage_tilt" -> VermeilSettingsStore.getDamageTiltScale();
			case "zoom_fov" -> (VermeilSettingsStore.getZoomFov() - 10.0F) / 40.0F;
			case "mc_fov" -> opt == null ? 0.5F : (opt.fov().get() - 30.0F) / 80.0F;
			case "mc_render_dist" -> opt == null ? 0.35F : (opt.renderDistance().get() - 2.0F) / 30.0F;
			case "mc_sim_dist" -> opt == null ? 0.25F : (opt.simulationDistance().get() - 5.0F) / 27.0F;
			case "mc_max_fps" -> opt == null ? 0.5F : (opt.framerateLimit().get() - 10.0F) / 250.0F;
			case "mc_gamma" -> opt == null ? 0.5F : opt.gamma().get().floatValue();
			case "mc_sensitivity" -> opt == null ? 0.5F : opt.sensitivity().get().floatValue();
			case "acc_screen_fx" -> opt == null ? 1.0F : opt.screenEffectScale().get().floatValue();
			case "acc_chat_opacity" -> opt == null ? 1.0F : opt.chatOpacity().get().floatValue();
			case "acc_text_bg" -> opt == null ? 0.5F : opt.textBackgroundOpacity().get().floatValue();
			case "acc_notif_time" -> opt == null ? 0.05F : (float) ((opt.notificationDisplayTime().get() - 0.5) / 9.5);
			case "snd_master" -> soundFrac(opt, SoundSource.MASTER);
			case "snd_music" -> soundFrac(opt, SoundSource.MUSIC);
			case "snd_blocks" -> soundFrac(opt, SoundSource.BLOCKS);
			case "snd_hostile" -> soundFrac(opt, SoundSource.HOSTILE);
			case "snd_neutral" -> soundFrac(opt, SoundSource.NEUTRAL);
			case "snd_players" -> soundFrac(opt, SoundSource.PLAYERS);
			case "snd_weather" -> soundFrac(opt, SoundSource.WEATHER);
			case "snd_records" -> soundFrac(opt, SoundSource.RECORDS);
			case "snd_ambient" -> soundFrac(opt, SoundSource.AMBIENT);
			default -> 0.0F;
		};
	}

	private static float soundFrac(final Options opt, final SoundSource src) {
		return opt == null ? 1.0F : opt.getSoundSourceOptionInstance(src).get().floatValue();
	}

	private String getSliderLabel(final String id) {
		final Options opt = this.minecraft != null ? this.minecraft.options : null;
		return switch (id) {
			case "fov_effects" -> Math.round(VermeilSettingsStore.getFovEffectsScale() * 100.0F) + "%";
			case "damage_tilt" -> Math.round(VermeilSettingsStore.getDamageTiltScale() * 100.0F) + "%";
			case "zoom_fov" -> VermeilSettingsStore.getZoomFov() + "°";
			case "mc_fov" -> opt == null ? "70°" : (opt.fov().get() + "°");
			case "mc_render_dist" -> opt == null ? "12 ch" : (opt.renderDistance().get() + " ch");
			case "mc_sim_dist" -> opt == null ? "12 ch" : (opt.simulationDistance().get() + " ch");
			case "mc_max_fps" -> {
				if (opt == null) yield "120";
				final int fps = opt.framerateLimit().get();
				yield fps >= 260 ? "Unlimited" : (fps + " FPS");
			}
			case "mc_gamma" -> opt == null ? "50%" : (Math.round(opt.gamma().get() * 100.0) + "%");
			case "mc_sensitivity" -> {
				if (opt == null) yield "100%";
				final int pct = (int) Math.round(opt.sensitivity().get() * 200.0);
				yield pct == 0 ? "*yawn*" : (pct == 200 ? "MAX" : (pct + "%"));
			}
			case "acc_screen_fx" -> opt == null ? "100%" : (Math.round(opt.screenEffectScale().get() * 100.0) + "%");
			case "acc_chat_opacity" -> opt == null ? "100%" : (Math.round(opt.chatOpacity().get() * 100.0) + "%");
			case "acc_text_bg" -> opt == null ? "50%" : (Math.round(opt.textBackgroundOpacity().get() * 100.0) + "%");
			case "acc_notif_time" -> opt == null ? "1.0x" : String.format("%.1fx", opt.notificationDisplayTime().get());
			default -> {
				if (id.startsWith("snd_")) {
					final int pct = Math.round(getSliderFraction(id) * 100.0F);
					yield pct == 0 ? "OFF" : (pct + "%");
				}
				yield "";
			}
		};
	}

	private void applySliderFraction(final String id, final float rawFraction) {
		final float f = Math.max(0.0F, Math.min(1.0F, rawFraction));
		final Options opt = this.minecraft != null ? this.minecraft.options : null;
		switch (id) {
			case "fov_effects" -> {
				final float stepped = Math.round(f * 20.0F) / 20.0F;
				VermeilSettingsStore.setFovEffectsScale(stepped);
				if (opt != null) {
					opt.fovEffectScale().set((double) stepped);
					optionsDirty = true;
				}
			}
			case "damage_tilt" -> {
				final float stepped = Math.round(f * 20.0F) / 20.0F;
				VermeilSettingsStore.setDamageTiltScale(stepped);
				if (opt != null) {
					opt.damageTiltStrength().set((double) stepped);
					optionsDirty = true;
				}
			}
			case "zoom_fov" -> VermeilSettingsStore.setZoomFov(Math.round(10.0F + f * 40.0F));
			case "mc_fov" -> {
				if (opt != null) {
					opt.fov().set(Math.round(30.0F + f * 80.0F));
					optionsDirty = true;
				}
			}
			case "mc_render_dist" -> {
				if (opt != null) {
					opt.renderDistance().set(Math.round(2.0F + f * 30.0F));
					optionsDirty = true;
				}
			}
			case "mc_sim_dist" -> {
				if (opt != null) {
					opt.simulationDistance().set(Math.round(5.0F + f * 27.0F));
					optionsDirty = true;
				}
			}
			case "mc_max_fps" -> {
				if (opt != null) {
					final int fps = Math.round((10.0F + f * 250.0F) / 10.0F) * 10;
					opt.framerateLimit().set(Math.max(10, Math.min(260, fps)));
					optionsDirty = true;
				}
			}
			case "mc_gamma" -> {
				if (opt != null) {
					opt.gamma().set((double) (Math.round(f * 100.0F) / 100.0F));
					optionsDirty = true;
				}
			}
			case "mc_sensitivity" -> {
				if (opt != null) {
					opt.sensitivity().set((double) (Math.round(f * 200.0F) / 200.0F));
					optionsDirty = true;
				}
			}
			case "acc_screen_fx" -> {
				if (opt != null) {
					opt.screenEffectScale().set((double) (Math.round(f * 20.0F) / 20.0F));
					optionsDirty = true;
				}
			}
			case "acc_chat_opacity" -> {
				if (opt != null) {
					opt.chatOpacity().set((double) (Math.round(f * 20.0F) / 20.0F));
					optionsDirty = true;
				}
			}
			case "acc_text_bg" -> {
				if (opt != null) {
					opt.textBackgroundOpacity().set((double) (Math.round(f * 20.0F) / 20.0F));
					optionsDirty = true;
				}
			}
			case "acc_notif_time" -> {
				if (opt != null) {
					final double val = Math.round((0.5 + f * 9.5) * 2.0) / 2.0;
					opt.notificationDisplayTime().set(Math.max(0.5, Math.min(10.0, val)));
					optionsDirty = true;
				}
			}
			case "snd_master" -> setSoundFrac(opt, SoundSource.MASTER, f);
			case "snd_music" -> setSoundFrac(opt, SoundSource.MUSIC, f);
			case "snd_blocks" -> setSoundFrac(opt, SoundSource.BLOCKS, f);
			case "snd_hostile" -> setSoundFrac(opt, SoundSource.HOSTILE, f);
			case "snd_neutral" -> setSoundFrac(opt, SoundSource.NEUTRAL, f);
			case "snd_players" -> setSoundFrac(opt, SoundSource.PLAYERS, f);
			case "snd_weather" -> setSoundFrac(opt, SoundSource.WEATHER, f);
			case "snd_records" -> setSoundFrac(opt, SoundSource.RECORDS, f);
			case "snd_ambient" -> setSoundFrac(opt, SoundSource.AMBIENT, f);
			default -> {}
		}
	}

	private void setSoundFrac(final Options opt, final SoundSource src, final float f) {
		if (opt != null) {
			opt.getSoundSourceOptionInstance(src).set((double) (Math.round(f * 100.0F) / 100.0F));
			optionsDirty = true;
		}
	}

	// ───────────────────────── Input ─────────────────────────

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubled) {
		if (rebindingKey != null) {
			rebindingKey.setKey(InputConstants.Type.MOUSE.getOrCreate(event.button()));
			KeyMapping.resetMapping();
			rebindingKey = null;
			optionsDirty = true;
			flushVanillaOptionsIfNeeded();
			playClick();
			return true;
		}

		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT || event.button() == 0) {
			final double mx = event.x();
			final double my = event.y();

			// Clicking outside the centered modal dismisses cleanly
			if (!inRect(mx, my, panelX, panelY, panelW, panelH)) {
				onClose();
				return true;
			}

			// Done footer button
			if (inRect(mx, my, doneBtnX, doneBtnY, doneBtnW, doneBtnH)) {
				playClick();
				onClose();
				return true;
			}

			// Subtle Vanilla Options fallback button in bottom-left footer
			if (inRect(mx, my, vanillaBtnX, vanillaBtnY, vanillaBtnW, vanillaBtnH) && this.minecraft != null) {
				flushVanillaOptionsIfNeeded();
				playClick();
				//? if >=26.1 && <=26.2 {
				/*VermeilScreens.openVanilla(this.minecraft, new OptionsScreen(this, this.minecraft.options, false));
				*///?} else {
				VermeilScreens.openVanilla(this.minecraft, new OptionsScreen(this, this.minecraft.options));
				//?}
				return true;
			}

			// Search box + clear [x]
			if (inRect(mx, my, searchX, searchY, searchW, searchH)) {
				if (!search.isEmpty() && mx >= searchX + searchW - 18) {
					search = "";
					scrollOffset = 0.0;
					relayoutItems();
					playClick();
				}
				searchFocused = true;
				VermeilScreens.setTextInputActive(this.minecraft, this, true, searchX, searchY, searchX + searchW, searchY + searchH);
				return true;
			}
			searchFocused = false;

			// Draggable right-edge scrollbar (click thumb to drag, click track to jump & drag!)
			if (maxScroll > 0.0 && inRect(mx, my, panelX + panelW - 10, listTop, 10, listBottom - listTop)) {
				final int[] sb = scrollbarThumbRect();
				final int viewH = Math.max(1, listBottom - listTop);
				if (my >= sb[0] && my <= sb[0] + sb[1]) {
					scrollbarGrabOffset = my - sb[0];
				} else {
					scrollbarGrabOffset = sb[1] * 0.5;
					final int travel = Math.max(1, viewH - sb[1]);
					final double frac = Math.max(0.0, Math.min(1.0, (my - listTop - scrollbarGrabOffset) / travel));
					scrollOffset = frac * maxScroll;
				}
				draggingScrollbar = true;
				return true;
			}

			// Left Sidebar Categories (grouped VERMEIL / MINECRAFT, hiding empty Mods tab)
			final int sideX = panelX + 8;
			final int sideW = sidebarW - 16;
			final int rowPitch = sidebarRowPitch();
			final int rowH = Math.max(12, rowPitch - 2);
			for (int i = 0; i < CATEGORIES.length; i++) {
				if (i == CAT_MODS && categoryCounts[CAT_MODS] == 0) {
					continue;
				}
				final int cy = sidebarCategoryY(i);
				if (inRect(mx, my, sideX, cy, sideW, rowH)) {
					activeCategory = i;
					if (!search.isEmpty()) {
						search = "";
					}
					scrollOffset = 0.0;
					relayoutItems();
					playClick();
					return true;
				}
			}

			// Right Scrollable Grid Items
			if (my >= listTop && my <= listBottom && mx >= contentX && mx <= contentX + contentW) {
				for (SettingItem item : laidOut) {
					final int ry = listTop + item.y - (int) Math.round(scrollOffset);
					if (!inRect(mx, my, item.x, ry, item.w, item.h)) {
						continue;
					}
					switch (item.kind) {
						case TOGGLE -> {
							flipToggle(item.id);
							return true;
						}
						case CYCLE -> {
							stepCycle(item.id);
							return true;
						}
						case MOD_CARD -> {
							flushVanillaOptionsIfNeeded();
							playClick();
							ModSettingsBridge.openModConfig(this.minecraft, item.modId, this);
							return true;
						}
						case SLIDER -> {
							final int sx = item.x + 10;
							final int sw = item.w - 20;
							draggingSliderId = item.id;
							applySliderFraction(item.id, (float) ((mx - sx) / Math.max(1, sw)));
							return true;
						}
						case SCENE_GRID -> {
							final List<String[]> scenes = SceneBackdrop.sceneList();
							for (int si = 0; si < scenes.size(); si++) {
								final int[] r = sceneTileRect(item.x, ry, item.w, si, scenes.size());
								if (inRect(mx, my, r[0], r[1], r[2], r[3])) {
									final String sid = scenes.get(si)[0];
									if (SceneBackdrop.isSceneAvailable(sid)) {
										VermeilSettingsStore.setTitleScene(sid);
										playClick();
									}
									return true;
								}
							}
						}
						case KEYCAP_DECK -> {
							handleKeycapDeckClick(item.x, ry, item.w, item.h, mx, my);
							return true;
						}
						case KEYBIND_FILTERS -> {
							handleKeybindFilterClick(item.x, ry, item.w, mx, my);
							return true;
						}
						case KEYBIND_ROW -> {
							if (item.keyMapping == null) {
								return true;
							}
							final int resetW = 42;
							final int bindW = 94;
							final int resetX = item.x + item.w - resetW - 6;
							final int bindX = resetX - bindW - 6;
							if (!item.keyMapping.isDefault() && inRect(mx, my, resetX, ry + 3, resetW, 20)) {
								item.keyMapping.setKey(item.keyMapping.getDefaultKey());
								KeyMapping.resetMapping();
								optionsDirty = true;
								flushVanillaOptionsIfNeeded();
								playClick();
								return true;
							}
							if (inRect(mx, my, bindX, ry + 3, bindW, 20)) {
								rebindingKey = item.keyMapping;
								searchFocused = false;
								playClick();
								return true;
							}
							return true;
						}
						case PACK_TOOLBAR -> {
							final int openW = 92;
							final int refW = 62;
							final int applyW = 86;
							if (inRect(mx, my, item.x, ry + 4, openW, 20) && this.minecraft != null) {
								playClick();
								//? if >=26.3 {
								Blaze3D.openPath(this.minecraft.getResourcePackDirectory());
								//?}
								//? if <=26.2 {
								/*Util.getPlatform().openPath(this.minecraft.getResourcePackDirectory());
								*///?}
								return true;
							}
							if (inRect(mx, my, item.x + openW + 6, ry + 4, refW, 20)) {
								playClick();
								loadPacksFromRepository(true);
								buildDefinitions();
								relayoutItems();
								return true;
							}
							if (packsDirty && inRect(mx, my, item.x + item.w - applyW, ry + 4, applyW, 20)) {
								playClick();
								applyResourcePacks();
								loadPacksFromRepository(false);
								buildDefinitions();
								relayoutItems();
								return true;
							}
							return true;
						}
						case PACK_ROW -> {
							if (item.pack == null) {
								return true;
							}
							if (item.packSelected) {
								final int idx = selectedPacks.indexOf(item.pack);
								if (idx < 0) {
									return true;
								}
								final int actionW = 54;
								final int arrowW = 18;
								final int actX = item.x + item.w - actionW - 7;
								final int downX = actX - arrowW - 4;
								final int upX = downX - arrowW - 3;
								if (!item.pack.isRequired() && inRect(mx, my, actX, ry + 11, actionW, 20)) {
									selectedPacks.remove(idx);
									availablePacks.add(0, item.pack);
									packsDirty = true;
									playClick();
									buildDefinitions();
									relayoutItems();
									return true;
								}
								if (!item.pack.isFixedPosition() && idx > 0 && !selectedPacks.get(idx - 1).isFixedPosition()
									&& inRect(mx, my, upX, ry + 11, arrowW, 20)) {
									Collections.swap(selectedPacks, idx, idx - 1);
									packsDirty = true;
									playClick();
									buildDefinitions();
									relayoutItems();
									return true;
								}
								if (!item.pack.isFixedPosition() && idx < selectedPacks.size() - 1
									&& !selectedPacks.get(idx + 1).isFixedPosition()
									&& inRect(mx, my, downX, ry + 11, arrowW, 20)) {
									Collections.swap(selectedPacks, idx, idx + 1);
									packsDirty = true;
									playClick();
									buildDefinitions();
									relayoutItems();
									return true;
								}
							} else {
								final int enableW = 62;
								final int enX = item.x + item.w - enableW - 7;
								if (inRect(mx, my, enX, ry + 11, enableW, 20)) {
									availablePacks.remove(item.pack);
									// Insert above non-fixed packs (respecting any top fixed pack)
									int insertAt = 0;
									while (insertAt < selectedPacks.size() && selectedPacks.get(insertAt).isFixedPosition()) {
										insertAt++;
									}
									selectedPacks.add(insertAt, item.pack);
									packsDirty = true;
									playClick();
									buildDefinitions();
									relayoutItems();
									return true;
								}
							}
							return true;
						}
						case LANG_ROW -> {
							if (this.minecraft != null && item.langCode != null) {
								final LanguageManager lm = this.minecraft.getLanguageManager();
								if (!item.langCode.equals(lm.getSelected())) {
									lm.setSelected(item.langCode);
									this.minecraft.options.languageCode = item.langCode;
									this.minecraft.options.save();
									this.minecraft.reloadResourcePacks();
									playClick();
									buildDefinitions();
									relayoutItems();
								}
							}
							return true;
						}
						default -> {}
					}
				}
			}
			return true;
		}
		return super.mouseClicked(event, doubled);
	}

	@Override
	public boolean mouseDragged(final MouseButtonEvent event, final double dx, final double dy) {
		if (draggingScrollbar && maxScroll > 0.0) {
			final int[] sb = scrollbarThumbRect();
			final int viewH = Math.max(1, listBottom - listTop);
			final int travel = Math.max(1, viewH - sb[1]);
			final double frac = Math.max(0.0, Math.min(1.0, (event.y() - listTop - scrollbarGrabOffset) / travel));
			scrollOffset = frac * maxScroll;
			return true;
		}
		if (draggingSliderId != null) {
			for (SettingItem item : laidOut) {
				if (draggingSliderId.equals(item.id)) {
					final int sx = item.x + 10;
					final int sw = item.w - 20;
					applySliderFraction(draggingSliderId, (float) ((event.x() - sx) / Math.max(1, sw)));
					return true;
				}
			}
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(final MouseButtonEvent event) {
		draggingScrollbar = false;
		if (draggingSliderId != null) {
			draggingSliderId = null;
			flushVanillaOptionsIfNeeded();
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(final double mouseX, final double mouseY, final double scrollX, final double scrollY) {
		if (maxScroll > 0.0 && inRect(mouseX, mouseY, panelX + sidebarW, listTop, panelW - sidebarW, listBottom - listTop)) {
			scrollOffset = Math.max(0.0, Math.min(maxScroll, scrollOffset - scrollY * 26.0));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		final int key = event.key();
		if (rebindingKey != null) {
			if (key == InputConstants.KEY_ESCAPE) {
				rebindingKey.setKey(InputConstants.UNKNOWN);
			} else {
				rebindingKey.setKey(InputConstants.getKey(event));
			}
			KeyMapping.resetMapping();
			rebindingKey = null;
			optionsDirty = true;
			flushVanillaOptionsIfNeeded();
			playClick();
			return true;
		}
		if (key == InputConstants.KEY_ESCAPE) {
			if (!search.isEmpty()) {
				search = "";
				searchFocused = false;
				scrollOffset = 0.0;
				relayoutItems();
			} else {
				onClose();
			}
			return true;
		}
		if (!searchFocused && key == InputConstants.KEY_RSHIFT) {
			if (VermeilScreens.tryConsumeRShift()) {
				onClose();
			}
			return true;
		}
		if (key == InputConstants.KEY_BACKSPACE && (searchFocused || !search.isEmpty())) {
			searchFocused = true;
			if (!search.isEmpty()) {
				search = search.substring(0, search.length() - 1);
				scrollOffset = 0.0;
				relayoutItems();
			}
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean keyReleased(final KeyEvent event) {
		VermeilScreens.releaseHotkey(event.key());
		return super.keyReleased(event);
	}

	@Override
	public boolean charTyped(final CharacterEvent event) {
		if (rebindingKey != null) {
			return true;
		}
		final int chr = event.codepoint();
		if (chr >= 32 && chr < 127 && search.length() < 30) {
			searchFocused = true;
			search += (char) chr;
			scrollOffset = 0.0;
			relayoutItems();
			return true;
		}
		return super.charTyped(event);
	}

	// ───────────────────────── Render ─────────────────────────

	private void renderWorkbench(final VermeilDraw d, final int mouseX, final int mouseY) {
		// Keep live 3D Title Scene running behind the centered workbench when opened from Title Screen!
		if (parent instanceof VermeilTitleScreen) {
			final String sceneId = VermeilSettingsStore.getTitleScene();
			if (SceneBackdrop.isDioramaActive(sceneId)) {
				TitleDioramaRenderer.arm(
					sceneId,
					0.0F,
					0.0F,
					VermeilSettingsStore.isTitlePlayerEnabled(),
					VermeilSettingsStore.isMenuEmbersEnabled()
				);
			}
		}

		// Soft smoked backdrop scrim so the centered Obsidian workbench pops crisply
		d.fill(0, 0, this.width, this.height, 0x7E070912);

		// Outer drop-shadow rim + Centered Obsidian Studio Frame
		d.fill(panelX - 3, panelY - 2, panelX + panelW + 3, panelY + panelH + 4, 0x4A000000);
		d.panel(panelX, panelY, panelX + panelW, panelY + panelH, VermeilTheme.surfaceDrawer(), VermeilTheme.borderStrong());

		// ── Top Studio Header Bar ──
		d.fill(panelX + 1, panelY + 1, panelX + panelW - 1, panelY + headerH, VermeilTheme.surfaceSunken());
		d.fill(panelX + 1, panelY + headerH, panelX + panelW - 1, panelY + headerH + 1, VermeilTheme.border());
		d.fill(panelX + 12, panelY + 10, panelX + 15, panelY + 28, VermeilTheme.accent());
		d.scaledText("SETTINGS", panelX + 21, panelY + 10, VermeilTheme.textBright(), 1.18F, true);
		final String verTag = "v" + VermeilMod.version();
		d.text(verTag, panelX + 21, panelY + 24, VermeilTheme.textFaint(), false);

		// Unified Search Input in Header
		d.fill(searchX, searchY, searchX + searchW, searchY + searchH, VermeilTheme.surfaceBase());
		d.outline(searchX, searchY, searchX + searchW, searchY + searchH,
			(searchFocused || !search.isEmpty()) ? VermeilTheme.accent() : VermeilTheme.border());
		final boolean showHint = search.isEmpty() && !searchFocused;
		final String shown = showHint ? "Search settings, keys, packs, langs..." : search;
		d.text(
			d.ellipsize(shown, searchW - 22),
			searchX + 7,
			searchY + (searchH - d.lineHeight()) / 2 + 1,
			showHint ? VermeilTheme.textFaint() : VermeilTheme.textBright(),
			false
		);
		if (searchFocused && rebindingKey == null && (System.currentTimeMillis() / 500L) % 2L == 0L) {
			final int cx = Math.min(searchX + searchW - 18, searchX + 7 + d.textWidth(search));
			d.fill(cx, searchY + 4, cx + 1, searchY + searchH - 4, VermeilTheme.accent());
		}
		if (!search.isEmpty()) {
			d.text("x", searchX + searchW - 12, searchY + 6, VermeilTheme.textMuted(), false);
		}

		// ── Left Category Sidebar ──
		final int bodyTop = panelY + headerH + 1;
		final int bodyBot = panelY + panelH - footerH;
		d.fill(panelX + 1, bodyTop, panelX + sidebarW, bodyBot, VermeilTheme.surfaceSunken());
		d.fill(panelX + sidebarW, bodyTop, panelX + sidebarW + 1, bodyBot, VermeilTheme.border());

		final int sideX = panelX + 8;
		final int sideW = sidebarW - 16;
		final int rowPitch = sidebarRowPitch();
		final int rowH = Math.max(12, rowPitch - 2);
		final int textOffY = Math.max(1, (rowH - d.lineHeight()) / 2 + 1);
		final boolean searching = !search.trim().isEmpty();
		d.enableScissor(panelX + 1, bodyTop, panelX + sidebarW, bodyBot);

		// VERMEIL micro-header
		final int h1Y = panelY + headerH + 5;
		d.text("VERMEIL", sideX + 4, h1Y + 2, VermeilTheme.accent(), false);
		final int h1LineX = sideX + 4 + d.textWidth("VERMEIL") + 5;
		if (h1LineX < sideX + sideW - 2) {
			d.fill(h1LineX, h1Y + 6, sideX + sideW - 2, h1Y + 7, VermeilTheme.border());
		}

		// MINECRAFT micro-header right above Video
		final int h2Y = sidebarCategoryY(CAT_VIDEO) - 14;
		d.text("MINECRAFT", sideX + 4, h2Y + 3, VermeilTheme.textFaint(), false);
		final int h2LineX = sideX + 4 + d.textWidth("MINECRAFT") + 5;
		if (h2LineX < sideX + sideW - 2) {
			d.fill(h2LineX, h2Y + 7, sideX + sideW - 2, h2Y + 8, VermeilTheme.border());
		}

		for (int i = 0; i < CATEGORIES.length; i++) {
			if (i == CAT_MODS && categoryCounts[CAT_MODS] == 0) {
				continue;
			}
			final int cy = sidebarCategoryY(i);
			final boolean active = !searching && (i == activeCategory);
			final boolean hov = inRect(mouseX, mouseY, sideX, cy, sideW, rowH);
			if (active) {
				d.fill(sideX, cy, sideX + sideW, cy + rowH, VermeilTheme.accentAlpha(30));
				d.fill(sideX, cy, sideX + 2, cy + rowH, VermeilTheme.accent());
			} else if (hov) {
				d.fill(sideX, cy, sideX + sideW, cy + rowH, VermeilTheme.surfaceRaised());
			}
			final int labelCol = active ? VermeilTheme.textBright() : (hov ? VermeilTheme.text() : VermeilTheme.textMuted());
			d.text(CATEGORIES[i], sideX + 8, cy + textOffY, labelCol, false);
			final String cnt = String.valueOf(categoryCounts[i]);
			d.text(cnt, sideX + sideW - d.textWidth(cnt) - 6, cy + textOffY, active ? VermeilTheme.accent() : VermeilTheme.textFaint(), false);
		}
		d.disableScissor();

		// ── Right Scrollable Card Canvas ──
		final String activeLangCode = this.minecraft != null ? this.minecraft.getLanguageManager().getSelected() : "";
		d.enableScissor(panelX + sidebarW + 2, listTop, panelX + panelW - 2, listBottom);
		for (SettingItem item : laidOut) {
			final int ry = listTop + item.y - (int) Math.round(scrollOffset);
			if (ry + item.h < listTop || ry > listBottom) {
				continue;
			}
			final boolean hovered = mouseY >= listTop && mouseY <= listBottom
				&& inRect(mouseX, mouseY, item.x, ry, item.w, item.h);

			switch (item.kind) {
				case SECTION -> {
					d.text(item.title, item.x + 1, ry + 4, VermeilTheme.textFaint(), false);
					final int lineX = item.x + d.textWidth(item.title) + 8;
					if (lineX < item.x + item.w - 4) {
						d.fill(lineX, ry + 8, item.x + item.w, ry + 9, VermeilTheme.border());
					}
				}
				case HUD_PREVIEW -> renderHudPreviewBanner(d, item.x, ry, item.w, item.h);
				case SCENE_GRID -> renderSceneSwatches(d, item.x, ry, item.w, mouseX, mouseY, hovered);
				case TOGGLE -> {
					d.panel(item.x, ry, item.x + item.w, ry + item.h,
						hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel(),
						hovered ? VermeilTheme.borderStrong() : VermeilTheme.border());
					final String label = searching ? (CATEGORIES[item.category] + " · " + item.title) : item.title;
					d.text(d.ellipsize(label, item.w - 50), item.x + 9, ry + 7, VermeilTheme.textBright(), false);
					d.text(d.ellipsize(item.desc, item.w - 50), item.x + 9, ry + 21, VermeilTheme.textMuted(), false);
					d.toggleSwitch(item.x + item.w - 38, ry + 11, 29, 16, getToggleValue(item.id), hovered);
				}
				case CYCLE -> {
					d.panel(item.x, ry, item.x + item.w, ry + item.h,
						hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel(),
						hovered ? VermeilTheme.borderStrong() : VermeilTheme.border());
					final String val = getCycleLabel(item.id);
					final int pillW = Math.max(46, d.textWidth(val) + 14);
					final String label = searching ? (CATEGORIES[item.category] + " · " + item.title) : item.title;
					d.text(d.ellipsize(label, item.w - pillW - 18), item.x + 9, ry + 7, VermeilTheme.textBright(), false);
					d.text(d.ellipsize(item.desc, item.w - pillW - 18), item.x + 9, ry + 21, VermeilTheme.textMuted(), false);
					d.tactileButton(item.x + item.w - pillW - 7, ry + 9, pillW, 20, val, false, hovered, true);
				}
				case MOD_CARD -> {
					d.panel(item.x, ry, item.x + item.w, ry + item.h,
						hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel(),
						hovered ? VermeilTheme.accent() : VermeilTheme.border());
					final int iconSize = 24;
					final int ix = item.x + 8;
					final int iy = ry + (item.h - iconSize) / 2;
					final Identifier iconTex = ModSettingsBridge.getModIcon(this.minecraft, item.modId);
					if (iconTex != null) {
						d.blitStretched(iconTex, ix, iy, iconSize, iconSize, -1);
					} else {
						d.fill(ix, iy, ix + iconSize, iy + iconSize, VermeilTheme.surfaceSunken());
						final String init = item.title.isEmpty() ? "M" : item.title.substring(0, 1).toUpperCase();
						d.text(init, ix + 9, iy + 8, VermeilTheme.accent(), false);
					}
					d.outline(ix, iy, ix + iconSize, iy + iconSize, VermeilTheme.borderStrong());
					final int tx = ix + iconSize + 8;
					final int textBudget = item.w - iconSize - 32;
					final String label = searching ? ("Mod · " + item.title) : item.title;
					d.text(d.ellipsize(label, textBudget), tx, ry + 8, VermeilTheme.textBright(), false);
					d.text(d.ellipsize(item.desc, textBudget), tx, ry + 22, VermeilTheme.textMuted(), false);
					d.text(">", item.x + item.w - 14, ry + 16, hovered ? VermeilTheme.accent() : VermeilTheme.textMuted(), false);
				}
				case SLIDER -> {
					d.panel(item.x, ry, item.x + item.w, ry + item.h,
						hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel(),
						hovered ? VermeilTheme.borderStrong() : VermeilTheme.border());
					final String val = getSliderLabel(item.id);
					final int valW = d.textWidth(val);
					final String label = searching ? (CATEGORIES[item.category] + " · " + item.title) : item.title;
					d.text(d.ellipsize(label, item.w - valW - 22), item.x + 9, ry + 7, VermeilTheme.textBright(), false);
					d.text(val, item.x + item.w - valW - 9, ry + 7, VermeilTheme.accent(), false);
					d.text(d.ellipsize(item.desc, item.w - 18), item.x + 9, ry + 19, VermeilTheme.textFaint(), false);
					d.slider(item.x + 9, ry + 32, item.w - 18, 12, getSliderFraction(item.id), hovered, item.id.equals(draggingSliderId));
				}
				case KEYCAP_DECK -> renderKeycapDeck(d, item.x, ry, item.w, item.h, mouseX, mouseY, hovered);
				case KEYBIND_FILTERS -> renderKeybindFilters(d, item.x, ry, item.w, mouseX, mouseY, hovered);
				case KEYBIND_ROW -> {
					if (item.keyMapping == null) {
						break;
					}
					final boolean listening = (rebindingKey == item.keyMapping);
					final boolean conflict = !listening && isKeyConflict(item.keyMapping);
					d.fill(item.x, ry, item.x + item.w, ry + item.h,
						listening ? VermeilTheme.accentAlpha(24) : (hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel()));
					d.outline(item.x, ry, item.x + item.w, ry + item.h,
						listening ? VermeilTheme.accent() : (conflict ? 0xFFE07A5F : VermeilTheme.border()));

					final int resetW = 42;
					final int bindW = 94;
					final int resetX = item.x + item.w - resetW - 6;
					final int bindX = resetX - bindW - 6;

					final String label = searching ? ("Key · " + item.title) : item.title;
					d.text(d.ellipsize(label, bindX - item.x - 12), item.x + 9, ry + 9, VermeilTheme.textBright(), false);

					final String keyText = listening ? "> Press... <" : item.keyMapping.getTranslatedKeyMessage().getString();
					final boolean bindHov = hovered && inRect(mouseX, mouseY, bindX, ry + 3, bindW, 20);
					d.tactileButton(bindX, ry + 3, bindW, 20, d.ellipsize(keyText, bindW - 10), listening, bindHov, true);
					if (conflict) {
						d.outline(bindX, ry + 3, bindX + bindW, ry + 23, 0xFFE07A5F);
					}

					final boolean canReset = !item.keyMapping.isDefault();
					final boolean resetHov = hovered && inRect(mouseX, mouseY, resetX, ry + 3, resetW, 20);
					d.tactileButton(resetX, ry + 3, resetW, 20, "Reset", false, resetHov, canReset);
				}
				case PACK_TOOLBAR -> {
					final int openW = 92;
					final int refW = 62;
					final int applyW = 86;
					d.tactileButton(item.x, ry + 4, openW, 20, "Open Folder", false,
						hovered && inRect(mouseX, mouseY, item.x, ry + 4, openW, 20), true);
					d.tactileButton(item.x + openW + 6, ry + 4, refW, 20, "Refresh", false,
						hovered && inRect(mouseX, mouseY, item.x + openW + 6, ry + 4, refW, 20), true);
					d.tactileButton(item.x + item.w - applyW, ry + 4, applyW, 20,
						packsDirty ? "Apply Packs" : "Applied",
						packsDirty,
						hovered && inRect(mouseX, mouseY, item.x + item.w - applyW, ry + 4, applyW, 20),
						packsDirty);
				}
				case PACK_ROW -> {
					if (item.pack == null) {
						break;
					}
					d.panel(item.x, ry, item.x + item.w, ry + item.h,
						hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel(),
						item.packSelected ? VermeilTheme.borderStrong() : VermeilTheme.border());
					if (item.packSelected) {
						d.fill(item.x + 1, ry + 1, item.x + 3, ry + item.h - 1, VermeilTheme.accent());
					}
					final int iconSize = 26;
					final int ix = item.x + 8;
					final int iy = ry + (item.h - iconSize) / 2;
					final Identifier packTex = getPackIcon(item.pack);
					if (packTex != null) {
						d.blitStretched(packTex, ix, iy, iconSize, iconSize, -1);
					} else {
						d.fill(ix, iy, ix + iconSize, iy + iconSize, VermeilTheme.surfaceSunken());
						d.text("P", ix + 10, iy + 9, VermeilTheme.textFaint(), false);
					}
					d.outline(ix, iy, ix + iconSize, iy + iconSize, VermeilTheme.borderStrong());

					final int tx = ix + iconSize + 8;
					final int rightReserve;
					if (item.packSelected) {
						final int idx = selectedPacks.indexOf(item.pack);
						final int actionW = 54;
						final int arrowW = 18;
						final int actX = item.x + item.w - actionW - 7;
						final int downX = actX - arrowW - 4;
						final int upX = downX - arrowW - 3;
						rightReserve = (item.x + item.w) - upX + 8;

						final boolean canUp = !item.pack.isFixedPosition() && idx > 0 && !selectedPacks.get(idx - 1).isFixedPosition();
						final boolean canDown = !item.pack.isFixedPosition() && idx >= 0 && idx < selectedPacks.size() - 1
							&& !selectedPacks.get(idx + 1).isFixedPosition();
						if (!item.pack.isFixedPosition()) {
							d.tactileButton(upX, ry + 11, arrowW, 20, "^", false,
								hovered && inRect(mouseX, mouseY, upX, ry + 11, arrowW, 20), canUp);
							d.tactileButton(downX, ry + 11, arrowW, 20, "v", false,
								hovered && inRect(mouseX, mouseY, downX, ry + 11, arrowW, 20), canDown);
						}
						if (item.pack.isRequired()) {
							d.text("Built-in", actX + 6, ry + 17, VermeilTheme.textFaint(), false);
						} else {
							d.tactileButton(actX, ry + 11, actionW, 20, "Remove", false,
								hovered && inRect(mouseX, mouseY, actX, ry + 11, actionW, 20), true);
						}
					} else {
						final int enableW = 62;
						final int enX = item.x + item.w - enableW - 7;
						rightReserve = enableW + 16;
						d.tactileButton(enX, ry + 11, enableW, 20, "+ Enable", false,
							hovered && inRect(mouseX, mouseY, enX, ry + 11, enableW, 20), true);
					}
					final int textBudget = Math.max(40, item.w - (tx - item.x) - rightReserve);
					d.text(d.ellipsize(item.title, textBudget), tx, ry + 8, VermeilTheme.textBright(), false);
					d.text(d.ellipsize(item.desc, textBudget), tx, ry + 22, VermeilTheme.textMuted(), false);
				}
				case LANG_ROW -> {
					final boolean selected = item.langCode != null && item.langCode.equals(activeLangCode);
					d.panel(item.x, ry, item.x + item.w, ry + item.h,
						selected ? VermeilTheme.accentAlpha(26) : (hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel()),
						selected ? VermeilTheme.accent() : (hovered ? VermeilTheme.borderStrong() : VermeilTheme.border()));
					if (selected) {
						d.fill(item.x + 1, ry + 1, item.x + 3, ry + item.h - 1, VermeilTheme.accent());
					}
					final int budget = item.w - 18;
					d.text(d.ellipsize(item.title, budget), item.x + 9, ry + 6,
						selected ? VermeilTheme.textBright() : VermeilTheme.text(), false);
					d.text(d.ellipsize(item.desc, budget), item.x + 9, ry + 19,
						selected ? VermeilTheme.accent() : VermeilTheme.textMuted(), false);
				}
			}
		}

		if (laidOut.isEmpty()) {
			final String empty = "No settings match \"" + search + "\"";
			d.text(d.ellipsize(empty, contentW - 12), contentX + 8, listTop + 24, VermeilTheme.textFaint(), false);
		}
		d.disableScissor();

		// Draggable Obsidian scrollbar (click track to jump, hold & drag thumb smoothly!)
		if (maxScroll > 0.0) {
			final int[] sb = scrollbarThumbRect();
			final int trackX = panelX + panelW - 6;
			final boolean sbHov = draggingScrollbar || inRect(mouseX, mouseY, panelX + panelW - 10, listTop, 10, listBottom - listTop);
			d.fill(trackX, listTop, trackX + 4, listBottom, VermeilTheme.surfaceSunken());
			final int thumbCol = draggingScrollbar
				? VermeilTheme.accent()
				: (sbHov ? VermeilTheme.textMuted() : VermeilTheme.borderStrong());
			d.fill(trackX, sb[0], trackX + 4, sb[0] + sb[1], thumbCol);
		}

		// ── Flush-Bottom Footer Bar ──
		final int footY = panelY + panelH - footerH;
		d.fill(panelX + 1, footY, panelX + panelW - 1, panelY + panelH - 1, VermeilTheme.surfaceSunken());
		d.fill(panelX + 1, footY, panelX + panelW - 1, footY + 1, VermeilTheme.border());

		// Subtle Classic MC Options fallback button in bottom-left footer
		d.tactileButton(
			vanillaBtnX, vanillaBtnY, vanillaBtnW, vanillaBtnH,
			"Vanilla Options",
			false,
			inRect(mouseX, mouseY, vanillaBtnX, vanillaBtnY, vanillaBtnW, vanillaBtnH),
			true
		);

		final String footHint = rebindingKey != null
			? "Press any key/mouse button · Esc unbinds"
			: (searching
				? (laidOut.size() + " matching · Esc to clear")
				: (packsDirty ? "Pending pack changes · click Apply or Done" : "Type anywhere to search · Auto-saves"));
		final int hintX = vanillaBtnX + vanillaBtnW + 10;
		final int hintBudget = doneBtnX - hintX - 10;
		if (hintBudget > 48) {
			d.text(d.ellipsize(footHint, hintBudget), hintX, footY + 11,
				(rebindingKey != null || packsDirty) ? VermeilTheme.accent() : VermeilTheme.textFaint(), false);
		}
		d.tactileButton(
			doneBtnX, doneBtnY, doneBtnW, doneBtnH,
			"Done",
			true,
			inRect(mouseX, mouseY, doneBtnX, doneBtnY, doneBtnW, doneBtnH),
			true
		);
	}

	/** Renders 4 visual biome-tinted Obsidian scene preview tiles (Single Affordance outline — no redundant checkmarks!). */
	private void renderSceneSwatches(
		final VermeilDraw d,
		final int x,
		final int y,
		final int w,
		final int mouseX,
		final int mouseY,
		final boolean areaHovered
	) {
		final List<String[]> scenes = SceneBackdrop.sceneList();
		final String active = VermeilSettingsStore.getTitleScene();
		for (int i = 0; i < scenes.size(); i++) {
			final int[] r = sceneTileRect(x, y, w, i, scenes.size());
			final String sid = scenes.get(i)[0];
			final String label = scenes.get(i)[1];
			final boolean selected = sid.equals(active);
			final boolean hov = areaHovered && inRect(mouseX, mouseY, r[0], r[1], r[2], r[3]);

			final int topCol;
			final int botCol;
			final int glowCol;
			switch (sid) {
				case "cherry-grove" -> {
					topCol = 0xFF1D2448;
					botCol = 0xFF5D3A5E;
					glowCol = 0xFFFF9838;
				}
				case "snowy-village" -> {
					topCol = 0xFF0E1D3D;
					botCol = 0xFF2E4D7C;
					glowCol = 0xFFFFB84D;
				}
				case "lush-cave" -> {
					topCol = 0xFF102834;
					botCol = 0xFF285C4E;
					glowCol = 0xFFFFC845;
				}
				default -> {
					topCol = 0xFF1E2232;
					botCol = 0xFF3A3E52;
					glowCol = 0xFFB8C0D8;
				}
			}

			d.panel(
				r[0], r[1], r[0] + r[2], r[1] + r[3],
				selected ? VermeilTheme.accentAlpha(26) : (hov ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel()),
				selected ? VermeilTheme.accent() : (hov ? VermeilTheme.borderStrong() : VermeilTheme.border())
			);

			final int swH = Math.max(18, r[3] - 20);
			d.fillGradient(r[0] + 3, r[1] + 3, r[0] + r[2] - 3, r[1] + 3 + swH, topCol, botCol);
			final int px = r[0] + r[2] / 2;
			final int py = r[1] + 3 + swH - 5;
			d.fill(px - 6, py - 1, px + 6, py + 4, (glowCol & 0x00FFFFFF) | 0x44000000);
			d.fill(px - 2, py, px + 2, py + 3, glowCol);

			final int tw = d.textWidth(label);
			final String clipped = d.ellipsize(label, r[2] - 8);
			final int cx = r[0] + Math.max(4, (r[2] - Math.min(tw, r[2] - 8)) / 2);
			d.text(clipped, cx, r[1] + r[3] - 13, selected ? VermeilTheme.textBright() : VermeilTheme.text(), false);
		}
	}

	private static int[] sceneTileRect(final int x, final int y, final int w, final int idx, final int count) {
		final boolean fourAcross = w >= 340;
		final int cols = fourAcross ? Math.min(4, count) : 2;
		final int gap = 6;
		final int tileW = (w - gap * (cols - 1)) / cols;
		final int tileH = fourAcross ? 56 : 45;
		final int col = idx % cols;
		final int row = idx / cols;
		return new int[] {x + col * (tileW + gap), y + row * (tileH + gap), tileW, tileH};
	}

	/** Live preview of the Minimal Info Pill right inside the HUD tab. */
	private void renderHudPreviewBanner(final VermeilDraw d, final int x, final int y, final int w, final int h) {
		d.fill(x, y, x + w, y + h, VermeilTheme.surfaceSunken());
		d.outline(x, y, x + w, y + h, VermeilTheme.border());
		d.text("PREVIEW", x + 8, y + (h - d.lineHeight()) / 2 + 1, VermeilTheme.textFaint(), false);

		final boolean enabled = VermeilSettingsStore.isHudEnabled();
		final List<String> parts = new ArrayList<>();
		if (VermeilSettingsStore.isHudShowFps()) parts.add("144 FPS");
		if (VermeilSettingsStore.isHudShowCoords()) parts.add("128, 64, -42");
		if (VermeilSettingsStore.isHudShowFacing()) parts.add("North");
		if (VermeilSettingsStore.isHudShowBiome()) parts.add("Cherry Grove");
		if (VermeilSettingsStore.isHudShowTime()) parts.add("Day 4 14:20");

		final String previewText = !enabled
			? "Info Pill Disabled"
			: (parts.isEmpty() ? "No fields enabled" : String.join(" · ", parts));
		final String clipped = d.ellipsize(previewText, w - 74);
		final int pw = d.textWidth(clipped) + 16;
		final int px = x + 56;
		final int py = y + 7;
		d.panel(px, py, px + pw, py + 20, enabled ? VermeilTheme.surfaceHud() : VermeilTheme.surfaceBase(),
			enabled ? VermeilTheme.borderStrong() : VermeilTheme.border());
		if (enabled) {
			d.fill(px + 1, py + 1, px + 3, py + 19, VermeilTheme.accent());
		}
		d.text(clipped, px + 8, py + 6, enabled ? VermeilTheme.textBright() : VermeilTheme.textFaint(), false);
	}

	private record KeycapSlot(int x, int y, int w, int h, KeyMapping key, String action, boolean compact) {
	}

	/** Single source of truth for the visual WASD + Action keycaps and 3-button Mouse schematic. */
	private List<KeycapSlot> buildKeycapSlots(final int x, final int y, final int w) {
		final List<KeycapSlot> slots = new ArrayList<>(14);
		if (this.minecraft == null || this.minecraft.options == null) {
			return slots;
		}
		final Options opt = this.minecraft.options;
		final int mouseAreaW = Math.min(84, Math.max(66, w / 4));
		final int kbX = x + 6;
		final int kbW = Math.max(120, w - mouseAreaW - 14);
		final int gap = 3;
		final int colW = (kbW - gap * 3) / 4;
		final int rowH = 21;

		// Row 1: Q (Drop), W (Fwd), E (Inv), F (Swap)
		final int r1y = y + 23;
		slots.add(new KeycapSlot(kbX, r1y, colW, rowH, opt.keyDrop, "Drop", false));
		slots.add(new KeycapSlot(kbX + (colW + gap), r1y, colW, rowH, opt.keyUp, "Fwd", false));
		slots.add(new KeycapSlot(kbX + (colW + gap) * 2, r1y, colW, rowH, opt.keyInventory, "Inv", false));
		slots.add(new KeycapSlot(kbX + (colW + gap) * 3, r1y, kbW - (colW + gap) * 3, rowH, opt.keySwapOffhand, "Swap", false));

		// Row 2: A (Left), S (Back), D (Right), Ctrl (Sprint)
		final int r2y = r1y + rowH + 3;
		slots.add(new KeycapSlot(kbX, r2y, colW, rowH, opt.keyLeft, "Left", false));
		slots.add(new KeycapSlot(kbX + (colW + gap), r2y, colW, rowH, opt.keyDown, "Back", false));
		slots.add(new KeycapSlot(kbX + (colW + gap) * 2, r2y, colW, rowH, opt.keyRight, "Right", false));
		slots.add(new KeycapSlot(kbX + (colW + gap) * 3, r2y, kbW - (colW + gap) * 3, rowH, opt.keySprint, "Sprint", false));

		// Row 3: Shift (Sneak), Space (Jump), T (Chat)
		final int r3y = r2y + rowH + 3;
		final int sneakW = Math.round((kbW - gap * 2) * 0.30F);
		final int jumpW = Math.round((kbW - gap * 2) * 0.45F);
		final int chatW = kbW - gap * 2 - sneakW - jumpW;
		slots.add(new KeycapSlot(kbX, r3y, sneakW, rowH, opt.keyShift, "Sneak", false));
		slots.add(new KeycapSlot(kbX + sneakW + gap, r3y, jumpW, rowH, opt.keyJump, "Jump", false));
		slots.add(new KeycapSlot(kbX + sneakW + gap + jumpW + gap, r3y, chatW, rowH, opt.keyChat, "Chat", false));

		// Right side: Interactive 3-Button Mouse Schematic (LMB Attack, MMB Pick, RMB Use)
		final int mx0 = kbX + kbW + 6;
		final int my0 = r1y;
		final int wheelW = 10;
		final int sideBtnW = Math.max(18, (mouseAreaW - wheelW - 8) / 2);
		final int wheelX = mx0 + 3 + sideBtnW + 1;
		final int rmbX = wheelX + wheelW + 1;
		final int rmbW = Math.max(18, (mx0 + mouseAreaW - 3) - rmbX);
		slots.add(new KeycapSlot(mx0 + 3, my0 + 3, sideBtnW, 33, opt.keyAttack, "Atk", true));
		slots.add(new KeycapSlot(wheelX, my0 + 7, wheelW, 25, opt.keyPickItem, "M3", true));
		slots.add(new KeycapSlot(rmbX, my0 + 3, rmbW, 33, opt.keyUse, "Use", true));
		return slots;
	}

	private void renderKeycapDeck(
		final VermeilDraw d,
		final int x,
		final int y,
		final int w,
		final int h,
		final int mouseX,
		final int mouseY,
		final boolean areaHovered
	) {
		d.panel(x, y, x + w, y + h, VermeilTheme.surfaceSunken(), VermeilTheme.border());

		// Header strip: title + status + Reset All button
		final int resetAllW = 78;
		final int resetAllX = x + w - resetAllW - 6;
		final String headTip = rebindingKey != null
			? "LISTENING · Press key or mouse (Esc clears)"
			: "KEYCAP DECK · Click any key or mouse button";
		d.text(d.ellipsize(headTip, resetAllX - x - 12), x + 7, y + 7,
			rebindingKey != null ? VermeilTheme.accent() : VermeilTheme.textFaint(), false);
		final boolean canReset = hasAnyModifiedKeybind();
		d.tactileButton(
			resetAllX, y + 4, resetAllW, 16,
			"Reset All",
			false,
			areaHovered && inRect(mouseX, mouseY, resetAllX, y + 4, resetAllW, 16),
			canReset
		);

		// Draw Mouse Chassis Frame behind the 3 mouse button slots
		final int mouseAreaW = Math.min(84, Math.max(66, w / 4));
		final int kbW = Math.max(120, w - mouseAreaW - 14);
		final int mx0 = x + 6 + kbW + 6;
		final int my0 = y + 23;
		final int mh = 69;
		d.fill(mx0, my0, mx0 + mouseAreaW, my0 + mh, VermeilTheme.surfaceBase());
		d.outline(mx0, my0, mx0 + mouseAreaW, my0 + mh, VermeilTheme.borderStrong());
		d.fill(mx0 + 3, my0 + 39, mx0 + mouseAreaW - 3, my0 + 40, VermeilTheme.border());
		// Subtle Vermeil hardware accent bar & label on mouse palm rest
		final int palmMidX = mx0 + mouseAreaW / 2;
		d.fill(palmMidX - 6, my0 + 46, palmMidX + 6, my0 + 48, VermeilTheme.accent());
		final String mouseTag = "MOUSE";
		d.text(mouseTag, palmMidX - d.textWidth(mouseTag) / 2, my0 + 54, VermeilTheme.textFaint(), false);

		// Draw all 14 live mechanical keycaps + mouse buttons
		for (KeycapSlot slot : buildKeycapSlots(x, y, w)) {
			final boolean hov = areaHovered && inRect(mouseX, mouseY, slot.x(), slot.y(), slot.w(), slot.h());
			drawMechanicalKeycap(d, slot, hov);
		}
	}

	private void drawMechanicalKeycap(final VermeilDraw d, final KeycapSlot slot, final boolean hovered) {
		final boolean listening = (rebindingKey != null && rebindingKey == slot.key());
		final boolean conflict = !listening && isKeyConflict(slot.key());
		final int yOff = hovered || listening ? 1 : 0;
		final int shelfH = hovered || listening ? 1 : 2;
		final int topY = slot.y() + yOff;
		final int botY = slot.y() + slot.h();
		final int bodyBot = botY - shelfH;

		final int bg = listening
			? VermeilTheme.accent()
			: (hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel());
		final int shelf = listening ? VermeilTheme.accentShelf() : VermeilTheme.keyShelf();
		final int border = listening
			? VermeilTheme.accent()
			: (conflict ? 0xFFE07A5F : (hovered ? VermeilTheme.borderStrong() : VermeilTheme.border()));

		// 3D Mechanical keycap shelf + cap face
		d.fill(slot.x(), bodyBot, slot.x() + slot.w(), botY, shelf);
		d.fill(slot.x(), topY, slot.x() + slot.w(), bodyBot, bg);
		d.outline(slot.x(), topY, slot.x() + slot.w(), bodyBot, border);
		if (!listening && bodyBot - topY > 4) {
			d.fill(slot.x() + 1, topY + 1, slot.x() + slot.w() - 1, topY + 2, 0x14FFFFFF);
		}

		if (slot.w() <= 14) {
			// Scroll wheel (MMB) vertical grip lines
			final int midX = slot.x() + slot.w() / 2;
			final int pipCol = listening ? VermeilTheme.accentContrast() : (conflict ? 0xFFE07A5F : VermeilTheme.textMuted());
			for (int gy = topY + 5; gy < bodyBot - 4; gy += 4) {
				d.fill(midX - 2, gy, midX + 2, gy + 1, pipCol);
			}
			return;
		}

		final String keyStr = listening ? "..." : shortKeyLabel(slot.key());
		final String clippedKey = d.ellipsize(keyStr, slot.w() - 6);
		final int keyCol = listening ? VermeilTheme.accentContrast() : (conflict ? 0xFFE07A5F : VermeilTheme.textBright());
		final int actCol = listening ? VermeilTheme.accentContrast() : VermeilTheme.textFaint();

		if (slot.compact()) {
			// Mouse LMB / RMB tall button: key glyph centered on top, action below
			d.text(clippedKey, slot.x() + (slot.w() - d.textWidth(clippedKey)) / 2, topY + 6, keyCol, false);
			final String clippedAct = d.ellipsize(slot.action(), slot.w() - 4);
			d.text(clippedAct, slot.x() + (slot.w() - d.textWidth(clippedAct)) / 2, topY + 18, actCol, false);
		} else {
			// Wide mechanical keycap: bound key on left, action micro-label on right (or centered if tight)
			final int kw = d.textWidth(clippedKey);
			final int aw = d.textWidth(slot.action());
			final int ty = topY + Math.max(2, (bodyBot - topY - d.lineHeight()) / 2 + 1);
			if (kw + aw + 10 <= slot.w()) {
				d.text(clippedKey, slot.x() + 4, ty, keyCol, false);
				d.text(slot.action(), slot.x() + slot.w() - aw - 4, ty, actCol, false);
			} else {
				d.text(clippedKey, slot.x() + Math.max(2, (slot.w() - kw) / 2), ty, keyCol, false);
			}
		}
	}

	private void handleKeycapDeckClick(
		final int x, final int y, final int w, final int h, final double mx, final double my
	) {
		final int resetAllW = 78;
		final int resetAllX = x + w - resetAllW - 6;
		if (hasAnyModifiedKeybind() && inRect(mx, my, resetAllX, y + 4, resetAllW, 16)
			&& this.minecraft != null && this.minecraft.options != null) {
			for (KeyMapping km : this.minecraft.options.keyMappings) {
				km.setKey(km.getDefaultKey());
			}
			KeyMapping.resetMapping();
			optionsDirty = true;
			flushVanillaOptionsIfNeeded();
			playClick();
			return;
		}
		for (KeycapSlot slot : buildKeycapSlots(x, y, w)) {
			if (inRect(mx, my, slot.x(), slot.y(), slot.w(), slot.h())) {
				rebindingKey = slot.key();
				searchFocused = false;
				playClick();
				return;
			}
		}
	}

	private static String shortKeyLabel(final KeyMapping km) {
		if (km == null || km.isUnbound()) {
			return "---";
		}
		final String raw = km.getTranslatedKeyMessage().getString();
		return switch (raw) {
			case "Left Shift" -> "LShift";
			case "Right Shift" -> "RShift";
			case "Left Control" -> "LCtrl";
			case "Right Control" -> "RCtrl";
			case "Left Alt" -> "LAlt";
			case "Right Alt" -> "RAlt";
			case "Left Button" -> "LMB";
			case "Right Button" -> "RMB";
			case "Middle Button" -> "MMB";
			case "Not Bound" -> "---";
			default -> raw;
		};
	}

	private void renderKeybindFilters(
		final VermeilDraw d,
		final int x,
		final int y,
		final int w,
		final int mouseX,
		final int mouseY,
		final boolean areaHovered
	) {
		final List<String[]> pills = keybindFilterPills();
		final int conflicts = countKeybindConflicts();
		int px = x;
		int py = y + 1;
		for (String[] p : pills) {
			final String id = p[0];
			final String label = p[1];
			final int pw = d.textWidth(label) + 12;
			if (px > x && px + pw > x + w) {
				px = x;
				py += 20;
			}
			final boolean active = id.equals(activeKeybindFilter);
			final boolean hov = areaHovered && inRect(mouseX, mouseY, px, py, pw, 17);
			final boolean isConflictAlert = "conflicts".equals(id) && conflicts > 0;
			final int bg = active
				? (isConflictAlert ? 0xFFE07A5F : VermeilTheme.accent())
				: (hov ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel());
			final int border = active
				? bg
				: (isConflictAlert ? 0xFFE07A5F : (hov ? VermeilTheme.borderStrong() : VermeilTheme.border()));
			final int textCol = active
				? VermeilTheme.accentContrast()
				: (isConflictAlert ? 0xFFE07A5F : (hov ? VermeilTheme.textBright() : VermeilTheme.textMuted()));

			d.fill(px, py, px + pw, py + 17, bg);
			d.outline(px, py, px + pw, py + 17, border);
			d.text(label, px + 6, py + 5, textCol, false);
			px += pw + 4;
		}
	}

	private void handleKeybindFilterClick(final int x, final int y, final int w, final double mx, final double my) {
		final List<String[]> pills = keybindFilterPills();
		int px = x;
		int py = y + 1;
		for (String[] p : pills) {
			final int pw = this.font.width(p[1]) + 12;
			if (px > x && px + pw > x + w) {
				px = x;
				py += 20;
			}
			if (inRect(mx, my, px, py, pw, 17)) {
				activeKeybindFilter = p[0];
				relayoutItems();
				playClick();
				return;
			}
			px += pw + 4;
		}
	}

	//? if >=26.4 {
	/*@Override
	public void extractBackground(final net.minecraft.client.gui.GuiGraphicsExtractor gfx) {
		if (parent instanceof VermeilTitleScreen title) {
			title.renderLiveBackdrop(new VermeilDraw(gfx, this.font), gfx.mouseX(), gfx.mouseY(), gfx.partialTicks(), false);
		}
	}

	@Override
	public void extractRenderState(final net.minecraft.client.gui.GuiGraphicsExtractor gfx) {
		if (parent instanceof VermeilTitleScreen title) {
			title.renderLiveBackdrop(new VermeilDraw(gfx, this.font), gfx.mouseX(), gfx.mouseY(), gfx.partialTicks(), false);
		}
		renderWorkbench(new VermeilDraw(gfx, this.font), gfx.mouseX(), gfx.mouseY());
	}
	*///?}
	//? if >=26.1 <=26.3 {
	@Override
	public void extractBackground(final net.minecraft.client.gui.GuiGraphicsExtractor gfx, final int mouseX, final int mouseY, final float delta) {
		if (parent instanceof VermeilTitleScreen title) {
			title.renderLiveBackdrop(new VermeilDraw(gfx, this.font), mouseX, mouseY, delta, false);
		}
	}

	@Override
	public void extractRenderState(final net.minecraft.client.gui.GuiGraphicsExtractor gfx, final int mouseX, final int mouseY, final float delta) {
		if (parent instanceof VermeilTitleScreen title) {
			title.renderLiveBackdrop(new VermeilDraw(gfx, this.font), mouseX, mouseY, delta, false);
		}
		renderWorkbench(new VermeilDraw(gfx, this.font), mouseX, mouseY);
	}
	//?}

	//? if <=1.21.11 {
	/*@Override
	public void renderBackground(final net.minecraft.client.gui.GuiGraphics gfx, final int mouseX, final int mouseY, final float delta) {
		if (parent instanceof VermeilTitleScreen title) {
			title.renderLiveBackdrop(new VermeilDraw(gfx, this.font), mouseX, mouseY, delta, false);
		}
	}

	@Override
	public void render(final net.minecraft.client.gui.GuiGraphics gfx, final int mouseX, final int mouseY, final float delta) {
		if (parent instanceof VermeilTitleScreen title) {
			title.renderLiveBackdrop(new VermeilDraw(gfx, this.font), mouseX, mouseY, delta, false);
		}
		renderWorkbench(new VermeilDraw(gfx, this.font), mouseX, mouseY);
	}
	*///?}

	private static boolean inRect(final double mx, final double my, final int x, final int y, final int w, final int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}
}
