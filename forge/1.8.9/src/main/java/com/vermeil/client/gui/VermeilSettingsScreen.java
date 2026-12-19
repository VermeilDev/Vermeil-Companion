package com.vermeil.client.gui;

import com.vermeil.VermeilMod;
import com.vermeil.client.VermeilCape;
import com.vermeil.client.VermeilSettingsHook;
import com.vermeil.client.VermeilSettingsStore;
import com.vermeil.client.gui.diorama.TitleDioramaRenderer;
import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.resources.Language;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EnumPlayerModelParts;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.client.IModGuiFactory;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * Centered Obsidian Studio Unified Settings Workbench for Minecraft 1.8.9 (Forge):
 * 1-to-1 structural parity with modern Stonecraft — grouped sidebar ({@code VERMEIL}: Interface,
 * QoL, HUD + {@code MINECRAFT}: Video, Audio, Controls, Chat &amp; Online, Accessibility, Packs,
 * Language, Mods), Adaptive OptiFine Render-Engine Host, deferred mipmap/renderer reloads,
 * right-click backward cycling, and instant search.
 */
public class VermeilSettingsScreen extends GuiScreen {
	public static final int CAT_INTERFACE = 0;
	public static final int CAT_QOL = 1;
	public static final int CAT_HUD = 2;
	public static final int CAT_VIDEO = 3;
	public static final int CAT_AUDIO = 4;
	public static final int CAT_CONTROLS = 5;
	public static final int CAT_CHAT_ONLINE = 6;
	public static final int CAT_ACCESSIBILITY = 7;
	public static final int CAT_PACKS = 8;
	public static final int CAT_LANGUAGE = 9;
	public static final int CAT_MODS = 10;

	private static final String[] CAT_NAMES = {
		"Interface", "QoL", "HUD",
		"Video", "Audio", "Controls", "Chat & Online", "Accessibility", "Packs", "Language", "Mods"
	};
	private static final String[] SCENE_IDS = {"cherry-grove", "snowy-village", "lush-cave", "panorama"};
	private static final String[] SCENE_LABELS = {"Twilight Shrine", "Snowy Village", "Lush Cave", "Vanilla"};

	private enum Kind {
		HEADER, DISCLOSURE, ENGINE_HERO, ACTION_CARD, SCENE_PICKER, TOGGLE, SLIDER, CYCLE,
		KEY_CLUSTER, KEY_FILTER, KEYBIND, PACK_TOOLBAR, PACK_ROW, LANG_ROW, MOD_ROW
	}

	private static final class ModEntry {
		final ModContainer container;
		final Class<? extends GuiScreen> guiClass;

		ModEntry(final ModContainer container, final Class<? extends GuiScreen> guiClass) {
			this.container = container;
			this.guiClass = guiClass;
		}
	}

	private static final class SettingDef {
		final String id;
		final int category;
		final Kind kind;
		final String title;
		final String desc;
		final boolean fullWidth;
		final boolean collapsedChild;
		final KeyBinding keyBind;
		final String keyCategory;
		final ResourcePackRepository.Entry packEntry;
		final boolean packSelected;
		final int packSelIndex;
		final Language language;
		final ModEntry modEntry;

		SettingDef(final String id, final int cat, final Kind kind, final String title, final String desc, final boolean fullWidth) {
			this(id, cat, kind, title, desc, fullWidth, false, null, null, null, false, -1, null, null);
		}

		SettingDef(final String id, final int cat, final Kind kind, final String title, final String desc, final boolean fullWidth, final boolean collapsedChild) {
			this(id, cat, kind, title, desc, fullWidth, collapsedChild, null, null, null, false, -1, null, null);
		}

		SettingDef(
			final String id, final int cat, final Kind kind, final String title, final String desc, final boolean fullWidth,
			final boolean collapsedChild, final KeyBinding kb, final String kc, final ResourcePackRepository.Entry pe,
			final boolean pSel, final int pIdx, final Language lang, final ModEntry mod
		) {
			this.id = id;
			this.category = cat;
			this.kind = kind;
			this.title = title;
			this.desc = desc;
			this.fullWidth = fullWidth;
			this.collapsedChild = collapsedChild;
			this.keyBind = kb;
			this.keyCategory = kc;
			this.packEntry = pe;
			this.packSelected = pSel;
			this.packSelIndex = pIdx;
			this.language = lang;
			this.modEntry = mod;
		}
	}

	private static final class LaidOutItem {
		final SettingDef def;
		final int x, y, w, h;

		LaidOutItem(final SettingDef def, final int x, final int y, final int w, final int h) {
			this.def = def;
			this.x = x;
			this.y = y;
			this.w = w;
			this.h = h;
		}
	}

	private final GuiScreen parent;
	private final List<SettingDef> allDefs = new ArrayList<SettingDef>();
	private final List<LaidOutItem> laidOut = new ArrayList<LaidOutItem>();
	private final int[] catCounts = new int[CAT_NAMES.length];
	private final List<String> keyCategories = new ArrayList<String>();
	private final List<ResourcePackRepository.Entry> selectedPacks = new ArrayList<ResourcePackRepository.Entry>();
	private final List<ResourcePackRepository.Entry> availablePacks = new ArrayList<ResourcePackRepository.Entry>();
	private final List<ModEntry> configurableMods = new ArrayList<ModEntry>();

	private int activeCategory;
	private boolean vanillaVideoExpanded;
	private String activeKeyCategory = "ALL";
	private String search = "";
	private boolean searchFocused;
	private KeyBinding rebindingKey;
	private SettingDef draggingSlider;
	private int draggingSliderX, draggingSliderW;
	private boolean packsDirty;
	private boolean optionsDirty;
	private boolean rendererReloadPending;
	private boolean resourceReloadPending;

	private double scrollOffset, maxScroll;
	private boolean draggingScrollbar;
	private double scrollbarGrabOffset;

	private int winX, winY, winW, winH, sideW;
	private final int headH = 38;
	private final int footH = 32;
	private int contentX, contentY, contentW, contentH;
	private int searchX, searchY, searchW;
	private final int searchH = 20;
	private int doneX, doneY;
	private final int doneW = 74;
	private final int doneH = 20;
	private int vanillaX, vanillaY;
	private final int vanillaW = 104;
	private final int vanillaH = 20;

	public VermeilSettingsScreen(final GuiScreen parent) {
		this(parent, CAT_INTERFACE, false);
	}

	public VermeilSettingsScreen(final GuiScreen parent, final int initialCategory, final boolean scrollToLanguages) {
		this.parent = parent;
		this.activeCategory = scrollToLanguages ? CAT_LANGUAGE : Math.max(0, Math.min(CAT_NAMES.length - 1, initialCategory));
	}

	@Override
	public void initGui() {
		Keyboard.enableRepeatEvents(true);
		winW = Math.max(430, Math.min(660, this.width - 32));
		winH = Math.max(256, Math.min(416, this.height - 26));
		winX = (this.width - winW) / 2;
		winY = (this.height - winH) / 2;
		sideW = Math.max(112, Math.min(132, winW / 4));

		searchW = Math.min(228, winW - sideW - 140);
		searchX = winX + winW - searchW - 12;
		searchY = winY + (headH - searchH) / 2;

		contentX = winX + sideW + 12;
		contentY = winY + headH + 8;
		contentW = winW - sideW - 26;
		contentH = winH - headH - footH - 14;

		doneX = winX + winW - doneW - 12;
		doneY = winY + winH - footH + 6;
		vanillaX = winX + 10;
		vanillaY = doneY;

		loadPacksFromRepository(false);
		discoverConfigurableMods();
		buildDefinitions();
		relayoutItems();
	}

	@Override
	public void onGuiClosed() {
		Keyboard.enableRepeatEvents(false);
		flushVanillaOptionsIfNeeded(true);
	}

	private void flushVanillaOptionsIfNeeded(final boolean closing) {
		if (this.mc == null || this.mc.gameSettings == null) {
			return;
		}
		if (optionsDirty) {
			this.mc.gameSettings.saveOptions();
			optionsDirty = false;
		}
		if (rendererReloadPending) {
			rendererReloadPending = false;
			if (this.mc.renderGlobal != null) {
				this.mc.renderGlobal.loadRenderers();
			}
		}
		if (closing && resourceReloadPending) {
			resourceReloadPending = false;
			this.mc.getTextureMapBlocks().setMipmapLevels(this.mc.gameSettings.mipmapLevels);
			this.mc.refreshResources();
		}
	}

	private void loadPacksFromRepository(final boolean rescan) {
		selectedPacks.clear();
		availablePacks.clear();
		if (this.mc == null || this.mc.getResourcePackRepository() == null) return;
		ResourcePackRepository repo = this.mc.getResourcePackRepository();
		if (rescan) {
			repo.updateRepositoryEntriesAll();
		}
		List<ResourcePackRepository.Entry> enabled = new ArrayList<ResourcePackRepository.Entry>(repo.getRepositoryEntries());
		Collections.reverse(enabled);
		selectedPacks.addAll(enabled);
		for (ResourcePackRepository.Entry e : repo.getRepositoryEntriesAll()) {
			if (!selectedPacks.contains(e)) {
				availablePacks.add(e);
			}
		}
		packsDirty = false;
	}

	private void applyResourcePacks() {
		if (this.mc == null || this.mc.getResourcePackRepository() == null) return;
		List<ResourcePackRepository.Entry> toApply = new ArrayList<ResourcePackRepository.Entry>(selectedPacks);
		Collections.reverse(toApply);
		this.mc.getResourcePackRepository().setRepositories(toApply);
		this.mc.gameSettings.resourcePacks.clear();
		for (ResourcePackRepository.Entry e : toApply) {
			this.mc.gameSettings.resourcePacks.add(e.getResourcePackName());
		}
		this.mc.gameSettings.saveOptions();
		TitleDioramaRenderer.invalidateCache();
		this.mc.refreshResources();
		packsDirty = false;
	}

	private void discoverConfigurableMods() {
		configurableMods.clear();
		try {
			for (ModContainer mod : Loader.instance().getActiveModList()) {
				String id = mod.getModId();
				if ("mcp".equals(id) || "FML".equals(id) || "Forge".equals(id) || VermeilMod.MOD_ID.equals(id)) {
					continue;
				}
				IModGuiFactory factory = FMLClientHandler.instance().getGuiFactoryFor(mod);
				Class<? extends GuiScreen> cls = factory != null ? factory.mainConfigGuiClass() : null;
				if (cls != null) {
					configurableMods.add(new ModEntry(mod, cls));
				}
			}
		} catch (Throwable ignored) {
		}
	}

	private void buildDefinitions() {
		allDefs.clear();
		keyCategories.clear();
		keyCategories.add("ALL");

		// ── VERMEIL: Interface ──
		allDefs.add(new SettingDef("h_scene", CAT_INTERFACE, Kind.HEADER, "TITLE SCENE", "", true));
		allDefs.add(new SettingDef("scene_picker", CAT_INTERFACE, Kind.SCENE_PICKER, "Title Scene", "Choose live 3D twilight scene or vanilla panorama", true));
		allDefs.add(new SettingDef("h_ui", CAT_INTERFACE, Kind.HEADER, "VERMEIL INTERFACE", "", true));
		allDefs.add(new SettingDef("ui_menus", CAT_INTERFACE, Kind.TOGGLE, "Vermeil Menus", "Custom Obsidian Title, Pause & Browser screens", false));
		allDefs.add(new SettingDef("ui_cape", CAT_INTERFACE, Kind.TOGGLE, "Custom Cape", "Render your Vermeil launcher cape in-game", false));
		allDefs.add(new SettingDef("ui_player", CAT_INTERFACE, Kind.TOGGLE, "Show 3D Player", "Stand your character beside the campfire", false));
		allDefs.add(new SettingDef("ui_embers", CAT_INTERFACE, Kind.TOGGLE, "Particles & Sway", "Wavy foliage, petals, snow, spores & smoke", false));

		// ── VERMEIL: QoL (pure Vermeil features — FOV Effects moved cleanly to Accessibility) ──
		allDefs.add(new SettingDef("h_qol", CAT_QOL, Kind.HEADER, "OPTICS & VISIBILITY", "", true));
		allDefs.add(new SettingDef("qol_zoom", CAT_QOL, Kind.TOGGLE, "Smooth Zoom (Hold C)", "Cinematic zoom with scroll-wheel adjustment", false));
		allDefs.add(new SettingDef("qol_zoom_fov", CAT_QOL, Kind.SLIDER, "Zoom Magnification", "Default FOV while holding C", false));
		allDefs.add(new SettingDef("qol_fullbright", CAT_QOL, Kind.TOGGLE, "Fullbright", "Clear cave & night visibility", false));
		allDefs.add(new SettingDef("qol_low_fire", CAT_QOL, Kind.TOGGLE, "Low Fire", "Lower first-person fire overlay while burning", false));

		// ── VERMEIL: HUD ──
		allDefs.add(new SettingDef("h_hud", CAT_HUD, Kind.HEADER, "MINIMAL INFO PILL", "", true));
		allDefs.add(new SettingDef("hud_enabled", CAT_HUD, Kind.TOGGLE, "Enable Info Pill", "Compact Obsidian telemetry bar in top-left", true));
		allDefs.add(new SettingDef("hud_fps", CAT_HUD, Kind.TOGGLE, "Show FPS", "Current frames per second", false));
		allDefs.add(new SettingDef("hud_coords", CAT_HUD, Kind.TOGGLE, "Show Coordinates", "Player X, Y, Z position", false));
		allDefs.add(new SettingDef("hud_facing", CAT_HUD, Kind.TOGGLE, "Show Facing", "Cardinal compass direction", false));
		allDefs.add(new SettingDef("hud_biome", CAT_HUD, Kind.TOGGLE, "Show Biome", "Current world biome name", false));
		allDefs.add(new SettingDef("hud_time", CAT_HUD, Kind.TOGGLE, "Show World Time", "In-game 24-hour clock", false));

		// ── MINECRAFT: Video (Managed OptiFine Render Engine vs Full Vanilla) ──
		boolean hasOptiFine = OptiFineBridge.hasOptiFine();
		if (hasOptiFine) {
			allDefs.add(new SettingDef("h_vid_eng", CAT_VIDEO, Kind.HEADER, "MANAGED BY OPTIFINE", "", true));
			allDefs.add(new SettingDef("optifine_hero", CAT_VIDEO, Kind.ENGINE_HERO, "OptiFine Video Settings",
				OptiFineBridge.getVersion() + " · Video, quality, performance & animation settings are managed by OptiFine", true));
			if (OptiFineBridge.hasShaders()) {
				allDefs.add(new SettingDef("h_vid_layers", CAT_VIDEO, Kind.HEADER, "INTEGRATED LAYERS", "", true));
				allDefs.add(new SettingDef("optifine_shaders", CAT_VIDEO, Kind.ACTION_CARD, "Shader Packs (OptiFine)",
					"Load, toggle & configure shader packs live", true));
			}
		} else {
			allDefs.add(new SettingDef("h_vid_disp", CAT_VIDEO, Kind.HEADER, "DISPLAY", "", true));
			addQuickDisplayVideoDefs(false);
			addFullVanillaVideoDefs(false);
		}

		// ── MINECRAFT: Audio ──
		allDefs.add(new SettingDef("h_aud", CAT_AUDIO, Kind.HEADER, "SOUND MIXER", "", true));
		allDefs.add(new SettingDef("aud_master", CAT_AUDIO, Kind.SLIDER, "Master Volume", "Overall game volume", true));
		for (SoundCategory sc : SoundCategory.values()) {
			if (sc == SoundCategory.MASTER) continue;
			allDefs.add(new SettingDef("aud_" + sc.getCategoryName(), CAT_AUDIO, Kind.SLIDER, capitalize(sc.getCategoryName()), "Channel volume", false));
		}

		// ── MINECRAFT: Controls ──
		allDefs.add(new SettingDef("h_cluster", CAT_CONTROLS, Kind.HEADER, "ACTIVE KEYMAP OVERVIEW", "", true));
		allDefs.add(new SettingDef("key_cluster", CAT_CONTROLS, Kind.KEY_CLUSTER, "Keymap", "", true));
		allDefs.add(new SettingDef("h_ctl", CAT_CONTROLS, Kind.HEADER, "MOUSE & INPUT", "", true));
		allDefs.add(new SettingDef("mc_sens", CAT_CONTROLS, Kind.SLIDER, "Mouse Sensitivity", "Camera look speed", true));
		allDefs.add(new SettingDef("mc_invert_y", CAT_CONTROLS, Kind.TOGGLE, "Invert Mouse Y", "Flip vertical camera axis", false));
		allDefs.add(new SettingDef("mc_touch", CAT_CONTROLS, Kind.TOGGLE, "Touchscreen Mode", "Alternate inventory click layout", false));

		allDefs.add(new SettingDef("h_keys", CAT_CONTROLS, Kind.HEADER, "KEYBINDS", "", true));
		allDefs.add(new SettingDef("key_filter", CAT_CONTROLS, Kind.KEY_FILTER, "Filter", "", true));
		if (this.mc != null && this.mc.gameSettings != null && this.mc.gameSettings.keyBindings != null) {
			Map<String, List<KeyBinding>> grouped = new LinkedHashMap<String, List<KeyBinding>>();
			for (KeyBinding kb : this.mc.gameSettings.keyBindings) {
				String cat = kb.getKeyCategory();
				List<KeyBinding> list = grouped.get(cat);
				if (list == null) {
					list = new ArrayList<KeyBinding>();
					grouped.put(cat, list);
				}
				list.add(kb);
			}
			for (Map.Entry<String, List<KeyBinding>> entry : grouped.entrySet()) {
				String catKey = entry.getKey();
				keyCategories.add(catKey);
				for (KeyBinding kb : entry.getValue()) {
					String label = I18n.format(kb.getKeyDescription());
					String catLabel = I18n.format(catKey);
					allDefs.add(new SettingDef("kb_" + kb.getKeyDescription(), CAT_CONTROLS, Kind.KEYBIND, label, catLabel, false, false, kb, catKey, null, false, -1, null, null));
				}
			}
		}

		// ── MINECRAFT: Chat & Online ──
		allDefs.add(new SettingDef("h_chat", CAT_CHAT_ONLINE, Kind.HEADER, "CHAT DISPLAY", "", true));
		allDefs.add(new SettingDef("chat_vis", CAT_CHAT_ONLINE, Kind.CYCLE, "Chat Visibility", "Shown, Commands Only, or Hidden", false));
		allDefs.add(new SettingDef("chat_colors", CAT_CHAT_ONLINE, Kind.TOGGLE, "Chat Colors", "Render color codes in messages", false));
		allDefs.add(new SettingDef("chat_links", CAT_CHAT_ONLINE, Kind.TOGGLE, "Web Links", "Make URLs clickable in chat", false));
		allDefs.add(new SettingDef("chat_links_prompt", CAT_CHAT_ONLINE, Kind.TOGGLE, "Prompt on Links", "Ask before opening chat URLs", false));
		allDefs.add(new SettingDef("chat_opacity", CAT_CHAT_ONLINE, Kind.SLIDER, "Chat Opacity", "Opacity of chat messages", false));
		allDefs.add(new SettingDef("chat_scale", CAT_CHAT_ONLINE, Kind.SLIDER, "Chat Text Size", "Scale of rendered chat text", false));
		allDefs.add(new SettingDef("chat_width", CAT_CHAT_ONLINE, Kind.SLIDER, "Chat Width", "Horizontal width of chat box", false));
		allDefs.add(new SettingDef("chat_h_focused", CAT_CHAT_ONLINE, Kind.SLIDER, "Focused Height", "Chat height while typing", false));
		allDefs.add(new SettingDef("chat_h_unfocused", CAT_CHAT_ONLINE, Kind.SLIDER, "Unfocused Height", "Chat height during gameplay", false));
		allDefs.add(new SettingDef("h_online", CAT_CHAT_ONLINE, Kind.HEADER, "ONLINE & PRIVACY", "", true));
		allDefs.add(new SettingDef("online_reduced_debug", CAT_CHAT_ONLINE, Kind.TOGGLE, "Reduced Debug Info", "Hide coordinates & block info in F3", false));
		allDefs.add(new SettingDef("online_snooper", CAT_CHAT_ONLINE, Kind.TOGGLE, "Snooper Enabled", "Legacy Mojang diagnostic reporting", false));

		// ── MINECRAFT: Accessibility & Skin ──
		allDefs.add(new SettingDef("h_acc", CAT_ACCESSIBILITY, Kind.HEADER, "MOTION & FONT", "", true));
		if (hasOptiFine) {
			allDefs.add(new SettingDef("mc_fov", CAT_ACCESSIBILITY, Kind.SLIDER, "Field of View", "Base camera FOV (30 - 110)", false));
		}
		allDefs.add(new SettingDef("qol_fov_effects", CAT_ACCESSIBILITY, Kind.SLIDER, "FOV Effects Scale", "Sprint, Speed & bow-draw FOV intensity", false));
		allDefs.add(new SettingDef("acc_unicode", CAT_ACCESSIBILITY, Kind.TOGGLE, "Force Unicode Font", "Use uniform thin Unicode bitmap glyphs", false));
		allDefs.add(new SettingDef("h_skin", CAT_ACCESSIBILITY, Kind.HEADER, "SKIN CUSTOMIZATION", "", true));
		for (EnumPlayerModelParts part : EnumPlayerModelParts.values()) {
			String name = part.func_179326_d() != null ? part.func_179326_d().getFormattedText() : capitalize(part.getPartName());
			allDefs.add(new SettingDef("skin_" + part.name(), CAT_ACCESSIBILITY, Kind.TOGGLE, name, "Toggle skin layer visibility", false));
		}

		// ── MINECRAFT: Packs ──
		allDefs.add(new SettingDef("h_packs", CAT_PACKS, Kind.HEADER, "RESOURCE PACKS", "", true));
		allDefs.add(new SettingDef("pack_toolbar", CAT_PACKS, Kind.PACK_TOOLBAR, "Pack Actions", "", true));
		if (!selectedPacks.isEmpty()) {
			allDefs.add(new SettingDef("h_packs_on", CAT_PACKS, Kind.HEADER, "ACTIVE PACKS (TOP = HIGHEST PRIORITY)", "", true));
			for (int i = 0; i < selectedPacks.size(); i++) {
				ResourcePackRepository.Entry e = selectedPacks.get(i);
				String desc = EnumChatFormatting.getTextWithoutFormattingCodes(e.getTexturePackDescription());
				allDefs.add(new SettingDef("pack_sel_" + i, CAT_PACKS, Kind.PACK_ROW, e.getResourcePackName(), desc, true, false, null, null, e, true, i, null, null));
			}
		}
		allDefs.add(new SettingDef("h_packs_avail", CAT_PACKS, Kind.HEADER, "AVAILABLE PACKS", "", true));
		for (int i = 0; i < availablePacks.size(); i++) {
			ResourcePackRepository.Entry e = availablePacks.get(i);
			String desc = EnumChatFormatting.getTextWithoutFormattingCodes(e.getTexturePackDescription());
			allDefs.add(new SettingDef("pack_av_" + i, CAT_PACKS, Kind.PACK_ROW, e.getResourcePackName(), desc, true, false, null, null, e, false, i, null, null));
		}

		// ── MINECRAFT: Language (dedicated tab) ──
		allDefs.add(new SettingDef("h_lang", CAT_LANGUAGE, Kind.HEADER, "DISPLAY LANGUAGE", "", true));
		if (this.mc != null && this.mc.getLanguageManager() != null) {
			for (Language lang : this.mc.getLanguageManager().getLanguages()) {
				allDefs.add(new SettingDef(
					"lang_" + lang.getLanguageCode(), CAT_LANGUAGE, Kind.LANG_ROW,
					lang.toString(), lang.getLanguageCode(), false, false,
					null, null, null, false, -1, lang, null
				));
			}
		}

		// ── MINECRAFT: Mods ──
		allDefs.add(new SettingDef("h_mods", CAT_MODS, Kind.HEADER, "CONFIGURABLE FORGE MODS", "", true));
		if (hasOptiFine) {
			allDefs.add(new SettingDef("optifine_hero", CAT_MODS, Kind.ACTION_CARD, "OptiFine",
				OptiFineBridge.getVersion() + " · Open OptiFine Video Settings", false));
		}
		for (ModEntry m : configurableMods) {
			allDefs.add(new SettingDef(
				"mod_" + m.container.getModId(), CAT_MODS, Kind.MOD_ROW,
				m.container.getName(), "v" + m.container.getDisplayVersion() + " · " + m.container.getModId(), false, false,
				null, null, null, false, -1, null, m
			));
		}

		for (int i = 0; i < catCounts.length; i++) catCounts[i] = 0;
		for (SettingDef d : allDefs) {
			if (!d.collapsedChild
				&& d.kind != Kind.HEADER && d.kind != Kind.DISCLOSURE
				&& d.kind != Kind.KEY_FILTER && d.kind != Kind.KEY_CLUSTER && d.kind != Kind.PACK_TOOLBAR) {
				catCounts[d.category]++;
			}
		}
	}

	private void addQuickDisplayVideoDefs(final boolean collapsed) {
		allDefs.add(new SettingDef("mc_fov", CAT_VIDEO, Kind.SLIDER, "Field of View", "Base camera FOV (30 - 110)", false, collapsed));
		allDefs.add(new SettingDef("mc_gamma", CAT_VIDEO, Kind.SLIDER, "Brightness", "Vanilla gamma level", false, collapsed));
		allDefs.add(new SettingDef("mc_gui_scale", CAT_VIDEO, Kind.CYCLE, "GUI Scale", "Interface pixel scaling", false, collapsed));
		allDefs.add(new SettingDef("mc_fullscreen", CAT_VIDEO, Kind.TOGGLE, "Fullscreen", "Toggle fullscreen window mode", false, collapsed));
	}

	private void addFullVanillaVideoDefs(final boolean collapsed) {
		allDefs.add(new SettingDef("mc_render_dist", CAT_VIDEO, Kind.SLIDER, "Render Distance", "Loaded chunk radius", false, collapsed));
		allDefs.add(new SettingDef("mc_max_fps", CAT_VIDEO, Kind.SLIDER, "Max Framerate", "FPS cap or Unlimited", false, collapsed));
		allDefs.add(new SettingDef("mc_vsync", CAT_VIDEO, Kind.TOGGLE, "VSync", "Sync frame delivery to display refresh", false, collapsed));
		allDefs.add(new SettingDef("h_vid_qual", CAT_VIDEO, Kind.HEADER, "QUALITY & WORLD", "", true, collapsed));
		allDefs.add(new SettingDef("mc_graphics", CAT_VIDEO, Kind.CYCLE, "Graphics Quality", "Fast or Fancy foliage & rendering", false, collapsed));
		allDefs.add(new SettingDef("mc_ao", CAT_VIDEO, Kind.CYCLE, "Smooth Lighting", "Block corner ambient occlusion", false, collapsed));
		allDefs.add(new SettingDef("mc_clouds", CAT_VIDEO, Kind.CYCLE, "Clouds", "Off, Fast, or Fancy sky clouds", false, collapsed));
		allDefs.add(new SettingDef("mc_particles", CAT_VIDEO, Kind.CYCLE, "Particles", "All, Decreased, or Minimal", false, collapsed));
		allDefs.add(new SettingDef("mc_mipmaps", CAT_VIDEO, Kind.SLIDER, "Mipmap Levels", "Distance texture smoothing (reloads on close)", false, collapsed));
		allDefs.add(new SettingDef("mc_vbo", CAT_VIDEO, Kind.TOGGLE, "Use VBOs", "GPU vertex buffer chunk rendering", false, collapsed));
		allDefs.add(new SettingDef("mc_anaglyph", CAT_VIDEO, Kind.TOGGLE, "3D Anaglyph", "Red-cyan stereoscopic 3D mode", false, collapsed));
		allDefs.add(new SettingDef("mc_bobbing", CAT_VIDEO, Kind.TOGGLE, "View Bobbing", "Walking camera sway", false, collapsed));
		allDefs.add(new SettingDef("mc_shadows", CAT_VIDEO, Kind.TOGGLE, "Entity Shadows", "Soft circular ground shadows", false, collapsed));
	}

	private void relayoutItems() {
		laidOut.clear();
		String q = search.trim().toLowerCase(Locale.ROOT);
		boolean searching = !q.isEmpty();
		int cols = contentW >= 320 ? 2 : 1;
		int colGap = 8;
		int colW = cols == 2 ? (contentW - colGap) / 2 : contentW;

		int curY = 0, colIdx = 0, rowMaxH = 0;
		for (SettingDef d : allDefs) {
			if (!searching) {
				if (d.category != activeCategory) continue;
				if (d.collapsedChild && !vanillaVideoExpanded) continue;
				if (d.kind == Kind.KEYBIND && !"ALL".equals(activeKeyCategory) && !activeKeyCategory.equals(d.keyCategory)) continue;
			} else {
				if (d.kind == Kind.HEADER || d.kind == Kind.DISCLOSURE
					|| d.kind == Kind.KEY_FILTER || d.kind == Kind.KEY_CLUSTER || d.kind == Kind.PACK_TOOLBAR) {
					continue;
				}
				String hay = (d.title + " " + d.desc + " " + CAT_NAMES[d.category]).toLowerCase(Locale.ROOT);
				if (!hay.contains(q)) continue;
			}

			int itemH;
			switch (d.kind) {
				case HEADER: itemH = 18; break;
				case DISCLOSURE: itemH = 34; break;
				case ENGINE_HERO: itemH = 48; break;
				case ACTION_CARD: itemH = 40; break;
				case SCENE_PICKER: itemH = 34; break;
				case KEY_CLUSTER: itemH = 74; break;
				case KEY_FILTER: itemH = computeKeyFilterHeight(); break;
				case PACK_TOOLBAR: itemH = 26; break;
				case PACK_ROW: itemH = 40; break;
				case LANG_ROW: itemH = 28; break;
				case SLIDER: itemH = 44; break;
				case KEYBIND: itemH = 30; break;
				default: itemH = 38; break;
			}

			boolean full = d.fullWidth || cols == 1;
			if (full) {
				if (colIdx != 0) { curY += rowMaxH + 6; colIdx = 0; rowMaxH = 0; }
				laidOut.add(new LaidOutItem(d, contentX, curY, contentW, itemH));
				curY += itemH + (d.kind == Kind.HEADER ? 4 : 6);
			} else {
				int ix = contentX + colIdx * (colW + colGap);
				laidOut.add(new LaidOutItem(d, ix, curY, colW, itemH));
				rowMaxH = Math.max(rowMaxH, itemH);
				if (++colIdx >= cols) { curY += rowMaxH + 6; colIdx = 0; rowMaxH = 0; }
			}
		}
		if (colIdx != 0) curY += rowMaxH + 6;
		maxScroll = Math.max(0.0, curY - contentH);
		scrollOffset = Math.max(0.0, Math.min(maxScroll, scrollOffset));
	}

	private int computeKeyFilterHeight() {
		int px = 0, rows = 1;
		for (String cat : keyCategories) {
			String label = "ALL".equals(cat) ? "All" : shortCategoryName(cat);
			int pw = fontRendererObj.getStringWidth(label) + 12;
			if (px > 0 && px + pw > contentW) { px = 0; rows++; }
			px += pw + 4;
		}
		return rows * 18 + 2;
	}

	private int[] scrollbarThumbRect() {
		int trackH = Math.max(1, contentH);
		int totalH = (int) Math.ceil(contentH + maxScroll);
		int thumbH = Math.max(24, (int) Math.round(trackH * (trackH / (double) Math.max(1, totalH))));
		int travel = Math.max(1, trackH - thumbH);
		int thumbY = contentY + (int) Math.round((scrollOffset / Math.max(1.0, maxScroll)) * travel);
		return new int[] {thumbY, thumbH};
	}

	private void clickSound() {
		if (this.mc != null) {
			this.mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1.0F));
		}
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0 && maxScroll > 0.0) {
			scrollOffset = Math.max(0.0, Math.min(maxScroll, scrollOffset - (wheel > 0 ? 26.0 : -26.0)));
		}
	}

	@Override
	protected void mouseClicked(final int mx, final int my, final int button) throws IOException {
		if (rebindingKey != null) {
			rebindingKey.setKeyCode(-100 + button);
			KeyBinding.resetKeyBindingArrayAndHash();
			optionsDirty = true;
			rebindingKey = null;
			clickSound();
			return;
		}
		super.mouseClicked(mx, my, button);

		// Right-click steps CYCLE controls backward
		if (button == 1) {
			if (inRect(mx, my, contentX - 2, contentY, contentW + 4, contentH)) {
				for (LaidOutItem item : laidOut) {
					int ry = contentY + item.y - (int) Math.round(scrollOffset);
					if (item.def.kind == Kind.CYCLE && inRect(mx, my, item.x, ry, item.w, item.h)) {
						cycleValue(item.def.id, -1);
						clickSound();
						return;
					}
				}
			}
			return;
		}
		if (button != 0) return;

		if (inRect(mx, my, doneX, doneY, doneW, doneH)) {
			clickSound();
			flushVanillaOptionsIfNeeded(true);
			if (packsDirty) applyResourcePacks();
			this.mc.displayGuiScreen(parent);
			return;
		}
		if (inRect(mx, my, vanillaX, vanillaY, vanillaW, vanillaH)) {
			clickSound();
			flushVanillaOptionsIfNeeded(true);
			VermeilSettingsHook.openVanilla(this.mc, new GuiOptions(this, this.mc.gameSettings));
			return;
		}
		if (inRect(mx, my, searchX, searchY, searchW, searchH)) {
			if (!search.isEmpty() && mx >= searchX + searchW - 16) {
				search = "";
				scrollOffset = 0.0;
				relayoutItems();
				clickSound();
			} else {
				searchFocused = true;
			}
			return;
		}
		searchFocused = false;

		if (mx >= winX && mx < winX + sideW && my >= winY + headH && my < winY + winH - footH) {
			int hit = sidebarCategoryAt(my);
			if (hit >= 0) {
				activeCategory = hit;
				scrollOffset = 0.0;
				search = "";
				relayoutItems();
				clickSound();
				return;
			}
		}

		if (maxScroll > 0.0 && inRect(mx, my, winX + winW - 10, contentY, 10, contentH)) {
			int[] sb = scrollbarThumbRect();
			draggingScrollbar = true;
			if (my >= sb[0] && my <= sb[0] + sb[1]) {
				scrollbarGrabOffset = my - sb[0];
			} else {
				scrollbarGrabOffset = sb[1] * 0.5;
				updateScrollFromMouse(my);
			}
			return;
		}

		if (inRect(mx, my, contentX - 2, contentY, contentW + 4, contentH)) {
			for (LaidOutItem item : laidOut) {
				int ry = contentY + item.y - (int) Math.round(scrollOffset);
				if (ry + item.h < contentY || ry > contentY + contentH) continue;
				if (!inRect(mx, my, item.x, ry, item.w, item.h)) continue;
				switch (item.def.kind) {
					case ENGINE_HERO:
					case ACTION_CARD:
						clickSound();
						flushVanillaOptionsIfNeeded(false);
						if ("optifine_shaders".equals(item.def.id)) {
							OptiFineBridge.openOptiFineShaders(this.mc, this);
						} else {
							OptiFineBridge.openOptiFineVideo(this.mc, this);
						}
						return;
					case DISCLOSURE:
						vanillaVideoExpanded = !vanillaVideoExpanded;
						relayoutItems();
						clickSound();
						return;
					case SCENE_PICKER:
						int gap = 6;
						int tileW = (item.w - gap * (SCENE_IDS.length - 1)) / SCENE_IDS.length;
						for (int i = 0; i < SCENE_IDS.length; i++) {
							int tx = item.x + i * (tileW + gap);
							if (inRect(mx, my, tx, ry + 2, tileW, 28)) {
								VermeilSettingsStore.setTitleScene(SCENE_IDS[i]);
								clickSound();
								return;
							}
						}
						return;
					case TOGGLE:
						toggleValue(item.def.id);
						flushVanillaOptionsIfNeeded(false);
						clickSound();
						return;
					case CYCLE:
						cycleValue(item.def.id, 1);
						flushVanillaOptionsIfNeeded(false);
						clickSound();
						return;
					case SLIDER:
						int sx = item.x + 10, sw = item.w - 20;
						draggingSlider = item.def;
						draggingSliderX = sx;
						draggingSliderW = sw;
						applySliderNorm(item.def.id, (mx - sx) / (float) Math.max(1, sw));
						return;
					case KEY_FILTER:
						handleKeyFilterClick(item.x, ry, mx, my);
						return;
					case KEYBIND:
						if (item.def.keyBind != null) {
							int resetW = 16, btnW = 68;
							int resetX = item.x + item.w - resetW - 6;
							int bindX = resetX - btnW - 4;
							if (inRect(mx, my, resetX, ry + 6, resetW, 18)) {
								item.def.keyBind.setKeyCode(item.def.keyBind.getKeyCodeDefault());
								KeyBinding.resetKeyBindingArrayAndHash();
								optionsDirty = true;
								clickSound();
								return;
							}
							if (inRect(mx, my, bindX, ry + 6, btnW, 18)) {
								rebindingKey = item.def.keyBind;
								clickSound();
								return;
							}
						}
						return;
					case PACK_TOOLBAR:
						int openW = 92, refW = 62, applyW = 84;
						if (inRect(mx, my, item.x, ry + 3, openW, 20) && this.mc != null) {
							clickSound();
							openFolder(this.mc.getResourcePackRepository().getDirResourcepacks());
							return;
						}
						if (inRect(mx, my, item.x + openW + 6, ry + 3, refW, 20)) {
							clickSound();
							loadPacksFromRepository(true);
							buildDefinitions();
							relayoutItems();
							return;
						}
						if (packsDirty && inRect(mx, my, item.x + item.w - applyW, ry + 3, applyW, 20)) {
							clickSound();
							applyResourcePacks();
							loadPacksFromRepository(false);
							buildDefinitions();
							relayoutItems();
							return;
						}
						return;
					case PACK_ROW:
						handlePackRowClick(item, ry, mx, my);
						return;
					case LANG_ROW:
						if (item.def.language != null && this.mc != null) {
							clickSound();
							this.mc.getLanguageManager().setCurrentLanguage(item.def.language);
							this.mc.gameSettings.language = item.def.language.getLanguageCode();
							this.mc.gameSettings.saveOptions();
							this.mc.refreshResources();
						}
						return;
					case MOD_ROW:
						if (item.def.modEntry != null && this.mc != null) {
							clickSound();
							openModConfig(item.def.modEntry);
						}
						return;
					default:
						return;
				}
			}
		}
	}

	private void openModConfig(final ModEntry entry) {
		try {
			Constructor<? extends GuiScreen> ctor = entry.guiClass.getConstructor(GuiScreen.class);
			GuiScreen screen = ctor.newInstance(this);
			this.mc.displayGuiScreen(screen);
		} catch (Throwable t) {
			VermeilMod.LOGGER.warn("Could not open config screen for mod {}", entry.container.getModId(), t);
		}
	}

	private void handlePackRowClick(final LaidOutItem item, final int ry, final int mx, final int my) {
		SettingDef d = item.def;
		if (d.packEntry == null) return;
		if (d.packSelected) {
			int rmX = item.x + item.w - 24;
			int dnX = rmX - 20;
			int upX = dnX - 20;
			if (inRect(mx, my, rmX, ry + 10, 18, 20)) {
				selectedPacks.remove(d.packEntry);
				availablePacks.add(0, d.packEntry);
				packsDirty = true;
			} else if (inRect(mx, my, upX, ry + 10, 18, 20) && d.packSelIndex > 0) {
				Collections.swap(selectedPacks, d.packSelIndex, d.packSelIndex - 1);
				packsDirty = true;
			} else if (inRect(mx, my, dnX, ry + 10, 18, 20) && d.packSelIndex < selectedPacks.size() - 1) {
				Collections.swap(selectedPacks, d.packSelIndex, d.packSelIndex + 1);
				packsDirty = true;
			} else {
				return;
			}
		} else {
			availablePacks.remove(d.packEntry);
			selectedPacks.add(0, d.packEntry);
			packsDirty = true;
		}
		clickSound();
		buildDefinitions();
		relayoutItems();
	}

	private static void openFolder(final File dir) {
		if (dir == null) return;
		if (!dir.exists()) dir.mkdirs();
		try {
			if (Desktop.isDesktopSupported()) {
				Desktop.getDesktop().open(dir);
			}
		} catch (Exception ignored) {
		}
	}

	private void handleKeyFilterClick(final int startX, final int startY, final int mx, final int my) {
		int px = startX, py = startY;
		for (String cat : keyCategories) {
			String label = "ALL".equals(cat) ? "All" : shortCategoryName(cat);
			int pw = fontRendererObj.getStringWidth(label) + 12;
			if (px > startX && px + pw > startX + contentW) { px = startX; py += 18; }
			if (inRect(mx, my, px, py, pw, 15)) {
				activeKeyCategory = cat;
				scrollOffset = 0.0;
				relayoutItems();
				clickSound();
				return;
			}
			px += pw + 4;
		}
	}

	@Override
	protected void mouseClickMove(final int mx, final int my, final int btn, final long elapsed) {
		if (draggingScrollbar && maxScroll > 0.0) { updateScrollFromMouse(my); return; }
		if (draggingSlider != null) { applySliderNorm(draggingSlider.id, (mx - draggingSliderX) / (float) Math.max(1, draggingSliderW)); }
	}

	@Override
	protected void mouseReleased(final int mx, final int my, final int state) {
		super.mouseReleased(mx, my, state);
		draggingScrollbar = false;
		if (draggingSlider != null) {
			draggingSlider = null;
			flushVanillaOptionsIfNeeded(false);
		}
	}

	private void updateScrollFromMouse(final int my) {
		int[] sb = scrollbarThumbRect();
		int travel = Math.max(1, contentH - sb[1]);
		double ratio = (my - scrollbarGrabOffset - contentY) / (double) travel;
		scrollOffset = Math.max(0.0, Math.min(maxScroll, ratio * maxScroll));
	}

	@Override
	protected void keyTyped(final char typedChar, final int keyCode) throws IOException {
		if (rebindingKey != null) {
			rebindingKey.setKeyCode(keyCode == Keyboard.KEY_ESCAPE ? 0 : keyCode);
			KeyBinding.resetKeyBindingArrayAndHash();
			optionsDirty = true;
			rebindingKey = null;
			clickSound();
			return;
		}
		if (keyCode == Keyboard.KEY_ESCAPE) {
			if (!search.isEmpty()) {
				search = "";
				scrollOffset = 0.0;
				relayoutItems();
				return;
			}
			flushVanillaOptionsIfNeeded(true);
			if (packsDirty) applyResourcePacks();
			this.mc.displayGuiScreen(parent);
			return;
		}
		if (keyCode == Keyboard.KEY_RSHIFT && !searchFocused) {
			if (VermeilSettingsHook.tryConsumeRShift()) {
				flushVanillaOptionsIfNeeded(true);
				if (packsDirty) applyResourcePacks();
				this.mc.displayGuiScreen(parent);
			}
			return;
		}
		if (keyCode == Keyboard.KEY_BACK) {
			if (!search.isEmpty()) {
				search = search.substring(0, search.length() - 1);
				scrollOffset = 0.0;
				relayoutItems();
			}
			return;
		}
		if (typedChar >= 32 && typedChar < 127 && search.length() < 32) {
			searchFocused = true;
			search += typedChar;
			scrollOffset = 0.0;
			relayoutItems();
		}
	}

	// ───────────────────────── Setting Getters / Setters ─────────────────────────

	private boolean getBool(final String id) {
		GameSettings gs = this.mc != null ? this.mc.gameSettings : null;
		if ("ui_menus".equals(id)) return VermeilSettingsStore.isCustomTitleScreenEnabled();
		if ("ui_cape".equals(id)) return VermeilSettingsStore.isCapeEnabled();
		if ("ui_player".equals(id)) return VermeilSettingsStore.isTitlePlayerEnabled();
		if ("ui_embers".equals(id)) return VermeilSettingsStore.isMenuEmbersEnabled();
		if ("qol_zoom".equals(id)) return VermeilSettingsStore.isZoomEnabled();
		if ("qol_fullbright".equals(id)) return VermeilSettingsStore.isFullbrightEnabled();
		if ("qol_low_fire".equals(id)) return VermeilSettingsStore.isLowFireEnabled();
		if ("hud_enabled".equals(id)) return VermeilSettingsStore.isHudEnabled();
		if ("hud_fps".equals(id)) return VermeilSettingsStore.isHudShowFps();
		if ("hud_coords".equals(id)) return VermeilSettingsStore.isHudShowCoords();
		if ("hud_facing".equals(id)) return VermeilSettingsStore.isHudShowFacing();
		if ("hud_biome".equals(id)) return VermeilSettingsStore.isHudShowBiome();
		if ("hud_time".equals(id)) return VermeilSettingsStore.isHudShowTime();
		if (gs == null) return false;
		if ("mc_vsync".equals(id)) return gs.enableVsync;
		if ("mc_fullscreen".equals(id)) return gs.fullScreen;
		if ("mc_vbo".equals(id)) return gs.useVbo;
		if ("mc_anaglyph".equals(id)) return gs.anaglyph;
		if ("mc_bobbing".equals(id)) return gs.viewBobbing;
		if ("mc_shadows".equals(id)) return gs.entityShadows;
		if ("mc_invert_y".equals(id)) return gs.invertMouse;
		if ("mc_touch".equals(id)) return gs.touchscreen;
		if ("chat_colors".equals(id)) return gs.chatColours;
		if ("chat_links".equals(id)) return gs.chatLinks;
		if ("chat_links_prompt".equals(id)) return gs.chatLinksPrompt;
		if ("online_reduced_debug".equals(id)) return gs.reducedDebugInfo;
		if ("online_snooper".equals(id)) return gs.snooperEnabled;
		if ("acc_unicode".equals(id)) return gs.forceUnicodeFont;
		if (id.startsWith("skin_")) return gs.getModelParts().contains(EnumPlayerModelParts.valueOf(id.substring(5)));
		return false;
	}

	private void toggleValue(final String id) {
		boolean next = !getBool(id);
		GameSettings gs = this.mc != null ? this.mc.gameSettings : null;
		if ("ui_menus".equals(id)) { VermeilSettingsStore.setCustomTitleScreenEnabled(next); return; }
		if ("ui_cape".equals(id)) { VermeilSettingsStore.setCapeEnabled(next); VermeilCape.refresh(this.mc); return; }
		if ("ui_player".equals(id)) { VermeilSettingsStore.setTitlePlayerEnabled(next); return; }
		if ("ui_embers".equals(id)) { VermeilSettingsStore.setMenuEmbersEnabled(next); return; }
		if ("qol_zoom".equals(id)) { VermeilSettingsStore.setZoomEnabled(next); return; }
		if ("qol_fullbright".equals(id)) { VermeilSettingsStore.setFullbrightEnabled(next); return; }
		if ("qol_low_fire".equals(id)) { VermeilSettingsStore.setLowFireEnabled(next); return; }
		if ("hud_enabled".equals(id)) { VermeilSettingsStore.setHudEnabled(next); return; }
		if ("hud_fps".equals(id)) { VermeilSettingsStore.setHudShowFps(next); return; }
		if ("hud_coords".equals(id)) { VermeilSettingsStore.setHudShowCoords(next); return; }
		if ("hud_facing".equals(id)) { VermeilSettingsStore.setHudShowFacing(next); return; }
		if ("hud_biome".equals(id)) { VermeilSettingsStore.setHudShowBiome(next); return; }
		if ("hud_time".equals(id)) { VermeilSettingsStore.setHudShowTime(next); return; }
		if (gs == null) return;
		if ("mc_vsync".equals(id)) { gs.enableVsync = next; org.lwjgl.opengl.Display.setVSyncEnabled(next); optionsDirty = true; return; }
		if ("mc_fullscreen".equals(id)) {
			if (this.mc.isFullScreen() != next) this.mc.toggleFullscreen();
			gs.fullScreen = this.mc.isFullScreen();
			optionsDirty = true;
			return;
		}
		if ("mc_vbo".equals(id)) { gs.useVbo = next; optionsDirty = true; rendererReloadPending = true; return; }
		if ("mc_anaglyph".equals(id)) { gs.anaglyph = next; optionsDirty = true; resourceReloadPending = true; return; }
		if ("mc_bobbing".equals(id)) { gs.viewBobbing = next; optionsDirty = true; return; }
		if ("mc_shadows".equals(id)) { gs.entityShadows = next; optionsDirty = true; return; }
		if ("mc_invert_y".equals(id)) { gs.invertMouse = next; optionsDirty = true; return; }
		if ("mc_touch".equals(id)) { gs.touchscreen = next; optionsDirty = true; return; }
		if ("chat_colors".equals(id)) { gs.chatColours = next; optionsDirty = true; return; }
		if ("chat_links".equals(id)) { gs.chatLinks = next; optionsDirty = true; return; }
		if ("chat_links_prompt".equals(id)) { gs.chatLinksPrompt = next; optionsDirty = true; return; }
		if ("online_reduced_debug".equals(id)) { gs.reducedDebugInfo = next; optionsDirty = true; return; }
		if ("online_snooper".equals(id)) { gs.snooperEnabled = next; optionsDirty = true; return; }
		if ("acc_unicode".equals(id)) {
			gs.forceUnicodeFont = next;
			this.mc.fontRendererObj.setUnicodeFlag(this.mc.getLanguageManager().isCurrentLocaleUnicode() || gs.forceUnicodeFont);
			optionsDirty = true;
			return;
		}
		if (id.startsWith("skin_")) { gs.setModelPartEnabled(EnumPlayerModelParts.valueOf(id.substring(5)), next); optionsDirty = true; }
	}

	private String getCycleLabel(final String id) {
		GameSettings gs = this.mc != null ? this.mc.gameSettings : null;
		if (gs == null) return "-";
		if ("mc_gui_scale".equals(id)) return (new String[] {"Auto", "Small", "Normal", "Large"})[Math.abs(gs.guiScale) % 4];
		if ("mc_graphics".equals(id)) return gs.fancyGraphics ? "Fancy" : "Fast";
		if ("mc_ao".equals(id)) return (new String[] {"Off", "Minimum", "Maximum"})[Math.abs(gs.ambientOcclusion) % 3];
		if ("mc_clouds".equals(id)) return (new String[] {"Off", "Fast", "Fancy"})[Math.abs(gs.clouds) % 3];
		if ("mc_particles".equals(id)) return (new String[] {"All", "Decreased", "Minimal"})[Math.abs(gs.particleSetting) % 3];
		if ("chat_vis".equals(id)) {
			if (gs.chatVisibility == EntityPlayer.EnumChatVisibility.SYSTEM) return "Commands Only";
			if (gs.chatVisibility == EntityPlayer.EnumChatVisibility.HIDDEN) return "Hidden";
			return "Shown";
		}
		return "-";
	}

	private void cycleValue(final String id, final int delta) {
		GameSettings gs = this.mc != null ? this.mc.gameSettings : null;
		if (gs == null) return;
		if ("mc_gui_scale".equals(id)) {
			gs.guiScale = ((gs.guiScale + delta) % 4 + 4) % 4;
			optionsDirty = true;
			flushVanillaOptionsIfNeeded(false);
			this.mc.displayGuiScreen(new VermeilSettingsScreen(parent, activeCategory, false));
			return;
		}
		if ("mc_graphics".equals(id)) {
			gs.fancyGraphics = !gs.fancyGraphics;
			optionsDirty = true;
			rendererReloadPending = true;
			return;
		}
		if ("mc_ao".equals(id)) { gs.ambientOcclusion = ((gs.ambientOcclusion + delta) % 3 + 3) % 3; optionsDirty = true; rendererReloadPending = true; return; }
		if ("mc_clouds".equals(id)) { gs.clouds = ((gs.clouds + delta) % 3 + 3) % 3; optionsDirty = true; return; }
		if ("mc_particles".equals(id)) { gs.particleSetting = ((gs.particleSetting + delta) % 3 + 3) % 3; optionsDirty = true; return; }
		if ("chat_vis".equals(id)) {
			EntityPlayer.EnumChatVisibility[] vals = EntityPlayer.EnumChatVisibility.values();
			int cur = gs.chatVisibility != null ? gs.chatVisibility.ordinal() : 0;
			gs.chatVisibility = vals[((cur + delta) % vals.length + vals.length) % vals.length];
			optionsDirty = true;
		}
	}

	private float getSliderNorm(final String id) {
		GameSettings gs = this.mc != null ? this.mc.gameSettings : null;
		if ("qol_fov_effects".equals(id)) return VermeilSettingsStore.getFovEffectsScale();
		if ("qol_zoom_fov".equals(id)) return (VermeilSettingsStore.getZoomFov() - 10.0F) / 40.0F;
		if (gs == null) return 0.5F;
		if ("mc_fov".equals(id)) return (gs.fovSetting - 30.0F) / 80.0F;
		if ("mc_render_dist".equals(id)) return (gs.renderDistanceChunks - 2.0F) / 30.0F;
		if ("mc_max_fps".equals(id)) return (gs.limitFramerate - 10.0F) / 250.0F;
		if ("mc_gamma".equals(id)) return Math.max(0.0F, Math.min(1.0F, gs.gammaSetting));
		if ("mc_mipmaps".equals(id)) return Math.max(0.0F, Math.min(1.0F, gs.mipmapLevels / 4.0F));
		if ("mc_sens".equals(id)) return gs.mouseSensitivity;
		if ("chat_opacity".equals(id)) return gs.chatOpacity;
		if ("chat_scale".equals(id)) return gs.chatScale;
		if ("chat_width".equals(id)) return gs.chatWidth;
		if ("chat_h_focused".equals(id)) return gs.chatHeightFocused;
		if ("chat_h_unfocused".equals(id)) return gs.chatHeightUnfocused;
		if (id.startsWith("aud_")) {
			SoundCategory sc = SoundCategory.getCategory(id.substring(4));
			return sc != null ? gs.getSoundLevel(sc) : 1.0F;
		}
		return 0.5F;
	}

	private String getSliderLabel(final String id) {
		GameSettings gs = this.mc != null ? this.mc.gameSettings : null;
		if ("qol_fov_effects".equals(id)) return Math.round(VermeilSettingsStore.getFovEffectsScale() * 100.0F) + "%";
		if ("qol_zoom_fov".equals(id)) return VermeilSettingsStore.getZoomFov() + " deg";
		if (gs == null) return "";
		if ("mc_fov".equals(id)) return Math.round(gs.fovSetting) + " deg";
		if ("mc_render_dist".equals(id)) return gs.renderDistanceChunks + " ch";
		if ("mc_max_fps".equals(id)) return gs.limitFramerate >= 260 ? "Unlimited" : (gs.limitFramerate + " fps");
		if ("mc_gamma".equals(id)) return Math.round(Math.min(1.0F, gs.gammaSetting) * 100.0F) + "%";
		if ("mc_mipmaps".equals(id)) return gs.mipmapLevels == 0 ? "Off" : (gs.mipmapLevels + "x");
		if ("mc_sens".equals(id)) return Math.round(gs.mouseSensitivity * 200.0F) + "%";
		if ("chat_opacity".equals(id)) return Math.round(gs.chatOpacity * 90.0F + 10.0F) + "%";
		if ("chat_scale".equals(id)) return Math.round(gs.chatScale * 100.0F) + "%";
		if ("chat_width".equals(id)) return Math.round(gs.chatWidth * 280.0F + 40.0F) + "px";
		if ("chat_h_focused".equals(id)) return Math.round(gs.chatHeightFocused * 160.0F + 20.0F) + "px";
		if ("chat_h_unfocused".equals(id)) return Math.round(gs.chatHeightUnfocused * 160.0F + 20.0F) + "px";
		if (id.startsWith("aud_")) {
			SoundCategory sc = SoundCategory.getCategory(id.substring(4));
			return Math.round((sc != null ? gs.getSoundLevel(sc) : 1.0F) * 100.0F) + "%";
		}
		return "";
	}

	private void applySliderNorm(final String id, final float rawNorm) {
		float t = rawNorm < 0.0F ? 0.0F : (rawNorm > 1.0F ? 1.0F : rawNorm);
		GameSettings gs = this.mc != null ? this.mc.gameSettings : null;
		if ("qol_fov_effects".equals(id)) { VermeilSettingsStore.setFovEffectsScale(t); return; }
		if ("qol_zoom_fov".equals(id)) { VermeilSettingsStore.setZoomFov(Math.round(10.0F + t * 40.0F)); return; }
		if (gs == null) return;
		if ("mc_fov".equals(id)) { gs.fovSetting = Math.round(30.0F + t * 80.0F); optionsDirty = true; return; }
		if ("mc_render_dist".equals(id)) { gs.renderDistanceChunks = Math.round(2.0F + t * 30.0F); optionsDirty = true; return; }
		if ("mc_max_fps".equals(id)) {
			int step = Math.round(10.0F + t * 250.0F);
			gs.limitFramerate = Math.max(10, Math.min(260, (step / 10) * 10));
			optionsDirty = true;
			return;
		}
		if ("mc_gamma".equals(id)) { gs.gammaSetting = t; optionsDirty = true; return; }
		if ("mc_mipmaps".equals(id)) {
			int next = Math.max(0, Math.min(4, Math.round(t * 4.0F)));
			if (gs.mipmapLevels != next) {
				gs.mipmapLevels = next;
				optionsDirty = true;
				resourceReloadPending = true;
			}
			return;
		}
		if ("mc_sens".equals(id)) { gs.mouseSensitivity = t; optionsDirty = true; return; }
		if ("chat_opacity".equals(id)) { gs.chatOpacity = t; optionsDirty = true; return; }
		if ("chat_scale".equals(id)) { gs.chatScale = t; optionsDirty = true; return; }
		if ("chat_width".equals(id)) { gs.chatWidth = t; optionsDirty = true; return; }
		if ("chat_h_focused".equals(id)) { gs.chatHeightFocused = t; optionsDirty = true; return; }
		if ("chat_h_unfocused".equals(id)) { gs.chatHeightUnfocused = t; optionsDirty = true; return; }
		if (id.startsWith("aud_")) {
			SoundCategory sc = SoundCategory.getCategory(id.substring(4));
			if (sc != null) { gs.setSoundLevel(sc, t); optionsDirty = true; }
		}
	}

	private int sidebarRowPitch() {
		int avail = Math.max(120, winH - headH - footH - 34);
		return Math.max(12, Math.min(19, avail / CAT_NAMES.length));
	}

	private int sidebarCategoryAt(final int my) {
		int pitch = sidebarRowPitch();
		int y = winY + headH + 8 + 11;
		for (int i = 0; i < 3; i++) {
			if (my >= y && my < y + pitch) return i;
			y += pitch;
		}
		y += 15;
		for (int i = 3; i < CAT_NAMES.length; i++) {
			if (my >= y && my < y + pitch) return i;
			y += pitch;
		}
		return -1;
	}

	@Override
	public void drawScreen(final int mouseX, final int mouseY, final float partialTicks) {
		if (parent instanceof VermeilTitleScreen) {
			((VermeilTitleScreen) parent).renderBackdrop(mouseX, mouseY, partialTicks, false);
		} else if (this.mc != null && this.mc.theWorld == null && TitleDioramaRenderer.isDioramaScene(VermeilSettingsStore.getTitleScene())) {
			float nx = ((mouseX / (float) Math.max(1, this.width)) - 0.5F) * 2.0F;
			float ny = ((mouseY / (float) Math.max(1, this.height)) - 0.5F) * 2.0F;
			TitleDioramaRenderer.render(mc, VermeilSettingsStore.getTitleScene(), nx, ny, false, VermeilSettingsStore.isMenuEmbersEnabled());
		} else {
			this.drawDefaultBackground();
		}

		VermeilDraw d = new VermeilDraw(mc, fontRendererObj);
		d.fill(0, 0, this.width, this.height, 0x4E080A12);

		// Main frame
		d.fill(winX, winY, winX + winW, winY + winH, VermeilTheme.surfaceDrawer());
		d.fill(winX + 1, winY + 1, winX + sideW, winY + winH - 1, VermeilTheme.surfaceSunken());
		d.fill(winX + sideW, winY + 1, winX + sideW + 1, winY + winH - 1, VermeilTheme.border());
		d.fill(winX + 1, winY + headH, winX + winW - 1, winY + headH + 1, VermeilTheme.border());
		d.fill(winX + 1, winY + winH - footH, winX + winW - 1, winY + winH - footH + 1, VermeilTheme.border());
		d.outline(winX, winY, winX + winW, winY + winH, VermeilTheme.borderStrong());

		// Header brand
		d.fill(winX + 12, winY + 10, winX + 14, winY + 28, VermeilTheme.accent());
		d.text("SETTINGS", winX + 20, winY + 10, VermeilTheme.textBright(), true);
		d.text("v" + VermeilMod.VERSION, winX + 20, winY + 21, VermeilTheme.textMuted(), false);

		// Search
		d.fill(searchX, searchY, searchX + searchW, searchY + searchH, VermeilTheme.surfaceSunken());
		d.outline(searchX, searchY, searchX + searchW, searchY + searchH,
			(searchFocused || !search.isEmpty()) ? VermeilTheme.accent() : VermeilTheme.border());
		String shown = (search.isEmpty() && !searchFocused) ? "Search settings, mods, keys, langs..." : search;
		d.text(d.ellipsize(shown, searchW - 22), searchX + 7, searchY + 6,
			(search.isEmpty() && !searchFocused) ? VermeilTheme.textFaint() : VermeilTheme.textBright(), false);
		if (searchFocused && (System.currentTimeMillis() / 500L) % 2L == 0L) {
			int cx = searchX + 7 + d.textWidth(search);
			if (cx < searchX + searchW - 14) d.fill(cx, searchY + 5, cx + 1, searchY + searchH - 5, VermeilTheme.textBright());
		}
		if (!search.isEmpty()) d.text("x", searchX + searchW - 11, searchY + 6, VermeilTheme.textMuted(), false);

		// Grouped Sidebar
		d.enableScissor(winX + 1, winY + headH + 1, winX + sideW, winY + winH - footH);
		int pitch = sidebarRowPitch();
		int sy = winY + headH + 8;
		d.text("VERMEIL", winX + 12, sy, VermeilTheme.accent(), false);
		sy += 11;
		for (int i = 0; i < 3; i++) { drawSidebarRow(d, i, sy, pitch, mouseX, mouseY); sy += pitch; }
		sy += 4;
		d.text("MINECRAFT", winX + 12, sy, VermeilTheme.textFaint(), false);
		sy += 11;
		for (int i = 3; i < CAT_NAMES.length; i++) { drawSidebarRow(d, i, sy, pitch, mouseX, mouseY); sy += pitch; }
		d.disableScissor();

		// Scrollable content
		d.enableScissor(contentX - 2, contentY, contentX + contentW + 2, contentY + contentH);
		if (laidOut.isEmpty() && activeCategory == CAT_MODS && search.isEmpty()) {
			d.text("No other configurable Forge mods installed.", contentX + 8, contentY + 24, VermeilTheme.textMuted(), false);
		} else {
			for (LaidOutItem item : laidOut) {
				int ry = contentY + item.y - (int) Math.round(scrollOffset);
				if (ry + item.h < contentY || ry > contentY + contentH) continue;
				drawItem(d, item, ry, inRect(mouseX, mouseY, item.x, ry, item.w, item.h), mouseX, mouseY);
			}
		}
		d.disableScissor();

		if (maxScroll > 0.0) {
			int[] sb = scrollbarThumbRect();
			int trackX = winX + winW - 7;
			boolean sbHov = draggingScrollbar || inRect(mouseX, mouseY, winX + winW - 10, contentY, 10, contentH);
			d.fill(trackX, contentY, trackX + 4, contentY + contentH, VermeilTheme.surfaceSunken());
			d.fill(trackX, sb[0], trackX + 4, sb[0] + sb[1],
				draggingScrollbar ? VermeilTheme.accent() : (sbHov ? VermeilTheme.textMuted() : VermeilTheme.borderStrong()));
		}

		// Footer
		d.tactileButton(vanillaX, vanillaY, vanillaW, vanillaH, "Vanilla Options", false,
			inRect(mouseX, mouseY, vanillaX, vanillaY, vanillaW, vanillaH), true);
		String hint;
		int hintCol;
		if (rebindingKey != null) {
			hint = "Press any key or Esc to unbind...";
			hintCol = VermeilTheme.accent();
		} else if (resourceReloadPending) {
			hint = "Texture changes reload when closing Settings";
			hintCol = VermeilTheme.accent();
		} else if (packsDirty) {
			hint = "Pending pack changes · click Apply or Done";
			hintCol = VermeilTheme.accent();
		} else {
			hint = "Type anywhere to search · Right-click cycles back";
			hintCol = VermeilTheme.textMuted();
		}
		int hintMaxW = doneX - (vanillaX + vanillaW + 20);
		if (hintMaxW > 60) {
			d.text(d.ellipsize(hint, hintMaxW), vanillaX + vanillaW + 10, doneY + 6, hintCol, false);
		}
		d.tactileButton(doneX, doneY, doneW, doneH, "Done", true,
			inRect(mouseX, mouseY, doneX, doneY, doneW, doneH), true);
	}

	private void drawSidebarRow(final VermeilDraw d, final int idx, final int y, final int pitch, final int mx, final int my) {
		boolean active = search.isEmpty() && activeCategory == idx;
		boolean hov = inRect(mx, my, winX + 4, y, sideW - 8, pitch - 1);
		if (active) {
			d.fill(winX + 4, y, winX + sideW - 4, y + pitch - 1, VermeilTheme.surfaceRaised());
			d.fill(winX + 4, y, winX + 6, y + pitch - 1, VermeilTheme.accent());
		} else if (hov) {
			d.fill(winX + 4, y, winX + sideW - 4, y + pitch - 1, 0x16FFFFFF);
		}
		int ty = y + (pitch - 9) / 2;
		String cnt = String.valueOf(catCounts[idx]);
		int cntW = d.textWidth(cnt);
		d.text(d.ellipsize(CAT_NAMES[idx], sideW - cntW - 26), winX + 12, ty, active ? VermeilTheme.textBright() : VermeilTheme.textMuted(), active);
		d.text(cnt, winX + sideW - cntW - 10, ty, active ? VermeilTheme.accent() : VermeilTheme.textFaint(), false);
	}

	private void drawItem(final VermeilDraw d, final LaidOutItem item, final int ry, final boolean hov, final int mx, final int my) {
		SettingDef def = item.def;
		if (def.kind == Kind.HEADER) {
			d.text(def.title, item.x, ry + 5, VermeilTheme.textMuted(), false);
			int lx = item.x + d.textWidth(def.title) + 8;
			if (lx < item.x + item.w) d.fill(lx, ry + 9, item.x + item.w, ry + 10, VermeilTheme.border());
			return;
		}
		if (def.kind == Kind.DISCLOSURE) {
			d.fill(item.x, ry, item.x + item.w, ry + item.h, hov ? VermeilTheme.surfaceRaised() : VermeilTheme.surfaceSunken());
			d.outline(item.x, ry, item.x + item.w, ry + item.h, hov ? VermeilTheme.borderStrong() : VermeilTheme.border());
			d.text(vanillaVideoExpanded ? "v" : ">", item.x + 9, ry + 12, hov ? VermeilTheme.accent() : VermeilTheme.textMuted(), false);
			d.text(d.ellipsize(def.title, item.w - 30), item.x + 22, ry + 6, VermeilTheme.text(), false);
			d.text(d.ellipsize(def.desc, item.w - 30), item.x + 22, ry + 19, VermeilTheme.textFaint(), false);
			return;
		}
		if (def.kind == Kind.ENGINE_HERO) {
			d.fill(item.x, ry, item.x + item.w, ry + item.h, hov ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel());
			d.outline(item.x, ry, item.x + item.w, ry + item.h, hov ? VermeilTheme.accent() : VermeilTheme.borderStrong());
			d.fill(item.x + 1, ry + 1, item.x + 3, ry + item.h - 1, VermeilTheme.accent());
			int openW = 56;
			int openX = item.x + item.w - openW - 9;
			d.tactileButton(openX, ry + 14, openW, 20, "Open >", true, hov, true);
			d.text(d.ellipsize(def.title, openX - item.x - 18), item.x + 12, ry + 10, VermeilTheme.textBright(), true);
			d.text(d.ellipsize(def.desc, openX - item.x - 18), item.x + 12, ry + 25, VermeilTheme.textMuted(), false);
			return;
		}
		if (def.kind == Kind.ACTION_CARD) {
			d.fill(item.x, ry, item.x + item.w, ry + item.h, hov ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel());
			d.outline(item.x, ry, item.x + item.w, ry + item.h, hov ? VermeilTheme.accent() : VermeilTheme.border());
			d.text(d.ellipsize(def.title, item.w - 28), item.x + 10, ry + 8, VermeilTheme.textBright(), false);
			d.text(d.ellipsize(def.desc, item.w - 28), item.x + 10, ry + 22, VermeilTheme.textMuted(), false);
			d.text(">", item.x + item.w - 14, ry + 15, hov ? VermeilTheme.accent() : VermeilTheme.textMuted(), false);
			return;
		}
		if (def.kind == Kind.SCENE_PICKER) {
			String cur = VermeilSettingsStore.getTitleScene();
			int gap = 6;
			int tileW = (item.w - gap * (SCENE_IDS.length - 1)) / SCENE_IDS.length;
			for (int i = 0; i < SCENE_IDS.length; i++) {
				int tx = item.x + i * (tileW + gap);
				boolean sel = SCENE_IDS[i].equals(cur);
				boolean tHov = inRect(mx, my, tx, ry + 2, tileW, 28);
				d.tactileButton(tx, ry + 2, tileW, 28, SCENE_LABELS[i], sel, tHov, true);
			}
			return;
		}
		if (def.kind == Kind.KEY_CLUSTER) {
			drawKeyClusterOverview(d, item.x, ry, item.w, item.h);
			return;
		}
		if (def.kind == Kind.KEY_FILTER) {
			int px = item.x, py = ry;
			for (String cat : keyCategories) {
				String label = "ALL".equals(cat) ? "All" : shortCategoryName(cat);
				int pw = d.textWidth(label) + 12;
				if (px > item.x && px + pw > item.x + item.w) { px = item.x; py += 18; }
				boolean sel = cat.equals(activeKeyCategory);
				boolean pHov = inRect(mx, my, px, py, pw, 15);
				d.fill(px, py, px + pw, py + 15, sel ? VermeilTheme.accent() : (pHov ? VermeilTheme.surfaceRaised() : VermeilTheme.surfaceSunken()));
				d.outline(px, py, px + pw, py + 15, sel ? VermeilTheme.accent() : VermeilTheme.border());
				d.text(label, px + 6, py + 4, sel ? VermeilTheme.accentContrast() : VermeilTheme.text(), false);
				px += pw + 4;
			}
			return;
		}
		if (def.kind == Kind.PACK_TOOLBAR) {
			int openW = 92, refW = 62, applyW = 84;
			d.tactileButton(item.x, ry + 3, openW, 20, "Open Folder", false, inRect(mx, my, item.x, ry + 3, openW, 20), true);
			d.tactileButton(item.x + openW + 6, ry + 3, refW, 20, "Refresh", false, inRect(mx, my, item.x + openW + 6, ry + 3, refW, 20), true);
			d.tactileButton(item.x + item.w - applyW, ry + 3, applyW, 20, packsDirty ? "Apply Packs" : "Applied",
				packsDirty, packsDirty && inRect(mx, my, item.x + item.w - applyW, ry + 3, applyW, 20), packsDirty);
			return;
		}

		// Standard card background
		d.fill(item.x, ry, item.x + item.w, ry + item.h, hov ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel());
		d.outline(item.x, ry, item.x + item.w, ry + item.h, hov ? VermeilTheme.borderStrong() : VermeilTheme.border());

		if (def.kind == Kind.TOGGLE) {
			d.text(d.ellipsize(def.title, item.w - 48), item.x + 9, ry + 8, VermeilTheme.textBright(), false);
			d.text(d.ellipsize(def.desc, item.w - 48), item.x + 9, ry + 21, VermeilTheme.textMuted(), false);
			d.toggleSwitch(item.x + item.w - 37, ry + 12, getBool(def.id), hov);
		} else if (def.kind == Kind.SLIDER) {
			String val = getSliderLabel(def.id);
			int vw = d.textWidth(val);
			d.text(d.ellipsize(def.title, item.w - vw - 24), item.x + 9, ry + 7, VermeilTheme.textBright(), false);
			d.text(val, item.x + item.w - vw - 9, ry + 7, VermeilTheme.accent(), false);
			d.text(d.ellipsize(def.desc, item.w - 18), item.x + 9, ry + 18, VermeilTheme.textMuted(), false);
			d.slider(item.x + 10, ry + 29, item.w - 20, getSliderNorm(def.id), hov || draggingSlider == def);
		} else if (def.kind == Kind.CYCLE) {
			String val = getCycleLabel(def.id);
			int pillW = Math.min(Math.max(46, d.textWidth(val) + 12), Math.max(64, item.w / 2));
			d.text(d.ellipsize(def.title, item.w - pillW - 20), item.x + 9, ry + 8, VermeilTheme.textBright(), false);
			d.text(d.ellipsize(def.desc, item.w - pillW - 20), item.x + 9, ry + 21, VermeilTheme.textMuted(), false);
			int px = item.x + item.w - pillW - 8;
			d.fill(px, ry + 10, px + pillW, ry + 28, VermeilTheme.surfaceSunken());
			d.outline(px, ry + 10, px + pillW, ry + 28, hov ? VermeilTheme.accent() : VermeilTheme.border());
			String fitVal = d.ellipsize(val, pillW - 8);
			d.text(fitVal, px + (pillW - d.textWidth(fitVal)) / 2, ry + 15, VermeilTheme.textBright(), false);
		} else if (def.kind == Kind.KEYBIND && def.keyBind != null) {
			KeyBinding kb = def.keyBind;
			boolean listening = rebindingKey == kb;
			boolean conflict = !listening && hasKeyConflict(kb);
			int resetW = 16, btnW = 68;
			int resetX = item.x + item.w - resetW - 6;
			int bindX = resetX - btnW - 4;
			d.text(d.ellipsize(def.title, bindX - item.x - 12), item.x + 8, ry + 11, VermeilTheme.textBright(), false);
			String keyName = listening ? "> ... <" : GameSettings.getKeyDisplayString(kb.getKeyCode());
			d.fill(bindX, ry + 6, bindX + btnW, ry + 24, listening ? VermeilTheme.accent() : (conflict ? 0x44E05656 : VermeilTheme.surfaceSunken()));
			d.outline(bindX, ry + 6, bindX + btnW, ry + 24, listening ? VermeilTheme.accent() : (conflict ? VermeilTheme.DANGER : VermeilTheme.border()));
			String fitKey = d.ellipsize(keyName, btnW - 8);
			d.text(fitKey, bindX + (btnW - d.textWidth(fitKey)) / 2, ry + 11,
				listening ? VermeilTheme.accentContrast() : (conflict ? 0xFFFF9EA2 : VermeilTheme.textBright()), false);
			d.fill(resetX, ry + 6, resetX + resetW, ry + 24, VermeilTheme.surfaceSunken());
			d.outline(resetX, ry + 6, resetX + resetW, ry + 24, VermeilTheme.border());
			d.text("R", resetX + 5, ry + 11, kb.getKeyCode() == kb.getKeyCodeDefault() ? VermeilTheme.textFaint() : VermeilTheme.text(), false);
		} else if (def.kind == Kind.PACK_ROW && def.packEntry != null) {
			if (def.packSelected) d.fill(item.x, ry + 1, item.x + 3, ry + item.h - 1, VermeilTheme.accent());
			int ix = item.x + 8, iy = ry + 6;
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			GlStateManager.enableBlend();
			def.packEntry.bindTexturePackIcon(this.mc.getTextureManager());
			Gui.drawScaledCustomSizeModalRect(ix, iy, 0.0F, 0.0F, 64, 64, 28, 28, 64.0F, 64.0F);
			int rightReserve = def.packSelected ? 70 : 54;
			d.text(d.ellipsize(def.title, item.w - rightReserve - 42), ix + 34, ry + 8, VermeilTheme.textBright(), false);
			d.text(d.ellipsize(def.desc, item.w - rightReserve - 42), ix + 34, ry + 21, VermeilTheme.textMuted(), false);
			if (def.packSelected) {
				int rmX = item.x + item.w - 24, dnX = rmX - 20, upX = dnX - 20;
				d.tactileButton(upX, ry + 10, 18, 20, "^", false, inRect(mx, my, upX, ry + 10, 18, 20), def.packSelIndex > 0);
				d.tactileButton(dnX, ry + 10, 18, 20, "v", false, inRect(mx, my, dnX, ry + 10, 18, 20), def.packSelIndex < selectedPacks.size() - 1);
				d.tactileButton(rmX, ry + 10, 18, 20, "-", false, inRect(mx, my, rmX, ry + 10, 18, 20), true);
			} else {
				int addX = item.x + item.w - 48;
				d.tactileButton(addX, ry + 10, 40, 20, "+ Add", true, inRect(mx, my, addX, ry + 10, 40, 20), true);
			}
		} else if (def.kind == Kind.LANG_ROW && def.language != null) {
			Language cur = this.mc != null ? this.mc.getLanguageManager().getCurrentLanguage() : null;
			boolean isCur = cur != null && cur.getLanguageCode().equals(def.language.getLanguageCode());
			if (isCur) {
				d.outline(item.x, ry, item.x + item.w, ry + item.h, VermeilTheme.accent());
				d.fill(item.x, ry + 1, item.x + 3, ry + item.h - 1, VermeilTheme.accent());
			}
			d.text(d.ellipsize(def.title, item.w - 50), item.x + 9, ry + 10, isCur ? VermeilTheme.textBright() : VermeilTheme.text(), isCur);
			int cw = d.textWidth(def.desc);
			d.text(def.desc, item.x + item.w - cw - 8, ry + 10, isCur ? VermeilTheme.accent() : VermeilTheme.textFaint(), false);
		} else if (def.kind == Kind.MOD_ROW) {
			d.text(d.ellipsize(def.title, item.w - 26), item.x + 9, ry + 8, VermeilTheme.textBright(), false);
			d.text(d.ellipsize(def.desc, item.w - 26), item.x + 9, ry + 21, VermeilTheme.textMuted(), false);
			d.text(">", item.x + item.w - 14, ry + 14, hov ? VermeilTheme.accent() : VermeilTheme.textMuted(), false);
		}
	}

	private void drawKeyClusterOverview(final VermeilDraw d, final int x, final int y, final int w, final int h) {
		d.fill(x, y, x + w, y + h, VermeilTheme.surfaceSunken());
		d.outline(x, y, x + w, y + h, VermeilTheme.border());

		GameSettings gs = this.mc != null ? this.mc.gameSettings : null;
		if (gs == null) return;

		String kW = GameSettings.getKeyDisplayString(gs.keyBindForward.getKeyCode());
		String kA = GameSettings.getKeyDisplayString(gs.keyBindLeft.getKeyCode());
		String kS = GameSettings.getKeyDisplayString(gs.keyBindBack.getKeyCode());
		String kD = GameSettings.getKeyDisplayString(gs.keyBindRight.getKeyCode());
		String kSp = GameSettings.getKeyDisplayString(gs.keyBindJump.getKeyCode());
		String kSh = GameSettings.getKeyDisplayString(gs.keyBindSneak.getKeyCode());
		String kCt = GameSettings.getKeyDisplayString(gs.keyBindSprint.getKeyCode());
		String kInv = GameSettings.getKeyDisplayString(gs.keyBindInventory.getKeyCode());

		int kx = x + 12, ky = y + 8;
		drawKeycap(d, kx + 26, ky, 22, 18, kW, true);
		drawKeycap(d, kx + 52, ky, 22, 18, kInv, false);
		drawKeycap(d, kx, ky + 21, 22, 18, kA, true);
		drawKeycap(d, kx + 26, ky + 21, 22, 18, kS, true);
		drawKeycap(d, kx + 52, ky + 21, 22, 18, kD, true);
		drawKeycap(d, kx, ky + 43, 30, 18, kSh, false);
		drawKeycap(d, kx + 34, ky + 43, 30, 18, kCt, false);
		drawKeycap(d, kx + 68, ky + 43, 46, 18, kSp, true);

		int mx = x + Math.min(w - 76, 152), my = y + 9;
		d.fill(mx, my, mx + 52, my + 56, VermeilTheme.surfacePanel());
		d.outline(mx, my, mx + 52, my + 56, VermeilTheme.borderStrong());
		d.fill(mx + 2, my + 2, mx + 22, my + 24, VermeilTheme.accentAlpha(42));
		d.outline(mx + 2, my + 2, mx + 22, my + 24, VermeilTheme.accent());
		d.text("L", mx + 10, my + 9, VermeilTheme.textBright(), false);
		d.fill(mx + 24, my + 5, mx + 28, my + 21, VermeilTheme.accent());
		d.fill(mx + 30, my + 2, mx + 50, my + 24, VermeilTheme.accentAlpha(42));
		d.outline(mx + 30, my + 2, mx + 50, my + 24, VermeilTheme.accent());
		d.text("R", mx + 38, my + 9, VermeilTheme.textBright(), false);
		d.text("MOUSE", mx + 11, my + 36, VermeilTheme.textMuted(), false);

		int lx = mx + 64;
		if (lx + 60 < x + w) {
			int conflicts = countTotalConflicts();
			d.text("MOVEMENT & COMBAT", lx, y + 12, VermeilTheme.textMuted(), false);
			d.text(gs.keyBindings.length + " keybinds", lx, y + 26, VermeilTheme.textBright(), false);
			d.text(conflicts == 0 ? "0 conflicts" : (conflicts + " conflicts"), lx, y + 40,
				conflicts == 0 ? VermeilTheme.SUCCESS : VermeilTheme.DANGER, false);
			d.text("Hold C · Smooth Zoom", lx, y + 54, VermeilTheme.accent(), false);
		}
	}

	private void drawKeycap(final VermeilDraw d, final int x, final int y, final int w, final int h, final String label, final boolean accent) {
		d.fill(x, y + h - 2, x + w, y + h, VermeilTheme.keyShelf());
		d.fill(x, y, x + w, y + h - 2, accent ? VermeilTheme.accentAlpha(46) : VermeilTheme.keyBg());
		d.outline(x, y, x + w, y + h - 2, accent ? VermeilTheme.accent() : VermeilTheme.border());
		String fit = d.ellipsize(label, w - 4);
		d.text(fit, x + (w - d.textWidth(fit)) / 2, y + 4, VermeilTheme.textBright(), false);
	}

	private int countTotalConflicts() {
		if (this.mc == null || this.mc.gameSettings == null) return 0;
		int count = 0;
		for (KeyBinding kb : this.mc.gameSettings.keyBindings) {
			if (hasKeyConflict(kb)) count++;
		}
		return count;
	}

	private boolean hasKeyConflict(final KeyBinding target) {
		int code = target.getKeyCode();
		if (code == 0 || this.mc == null || this.mc.gameSettings == null) return false;
		for (KeyBinding other : this.mc.gameSettings.keyBindings) {
			if (other != target && other.getKeyCode() == code) return true;
		}
		return false;
	}

	private static String shortCategoryName(final String key) {
		String s = I18n.format(key);
		return s.length() > 14 ? (s.substring(0, 13) + ".") : s;
	}

	private static String capitalize(final String s) {
		return (s == null || s.isEmpty()) ? "" : (Character.toUpperCase(s.charAt(0)) + s.substring(1));
	}

	private static boolean inRect(final int mx, final int my, final int x, final int y, final int w, final int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return true;
	}
}
