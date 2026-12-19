package com.vermeil.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.vermeil.VermeilMod;
import com.vermeil.client.VermeilSettingsStore;
import com.vermeil.client.gui.diorama.TitleDioramaRenderer;
import com.vermeil.client.gui.settings.KeybindSectionRenderer;
import com.vermeil.client.gui.settings.ModConfigRegistry;
import com.vermeil.client.gui.settings.OptionFlag;
import com.vermeil.client.gui.settings.PackManagerController;
import com.vermeil.client.gui.settings.SettingCategory;
import com.vermeil.client.gui.settings.SettingNode;
import com.vermeil.client.gui.settings.SettingsCatalogBuilder;
import com.vermeil.client.gui.settings.VideoEngineDetector;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.LanguageManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Centered Two-Pane Obsidian Studio Settings Workbench backed by declarative {@link SettingNode}s,
 * Mojang {@code OptionInstance} adapters, an Adaptive Render-Engine Host (Sodium/RSO/Embeddium/Iris),
 * and cross-loader mod configuration discovery (Fabric ModMenu + NeoForge IConfigScreenFactory).
 */
public class VermeilSettingsScreen extends Screen {
	private static final SettingCategory[] CATEGORIES = SettingCategory.values();

	private final Screen parent;
	private final PackManagerController packs = new PackManagerController();
	private final List<SettingNode> allNodes = new ArrayList<>();
	private final List<SettingNode> laidOut = new ArrayList<>();
	private final int[] categoryCounts = new int[CATEGORIES.length];
	private final Set<String> expandedGroups = new HashSet<>();

	private SettingCategory activeCategory;
	private String activeKeybindFilter = "all";
	private String search = "";
	private boolean searchFocused;
	private double scrollOffset;
	private double maxScroll;
	private boolean draggingScrollbar;
	private double scrollbarGrabOffset;
	private SettingNode.SliderNode draggingSlider;
	private KeyMapping rebindingKey;

	// Deferred vanilla lifecycle flags
	private boolean optionsDirty;
	private boolean rendererReloadPending;
	private boolean textureReloadPending;
	private boolean soundReloadPending;
	private boolean restartHintActive;

	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private final int headerH = 38;
	private final int footerH = 30;
	private int sidebarW;
	private int contentX;
	private int contentW;
	private int listTop;
	private int listBottom;
	private int searchX;
	private int searchY;
	private int searchW;
	private final int searchH = 20;
	private int doneBtnX;
	private int doneBtnY;
	private final int doneBtnW = 66;
	private final int doneBtnH = 20;
	private int vanillaBtnX;
	private int vanillaBtnY;
	private final int vanillaBtnW = 86;
	private final int vanillaBtnH = 18;

	public VermeilSettingsScreen(final Screen parent) {
		this(parent, SettingCategory.INTERFACE);
	}

	public VermeilSettingsScreen(final Screen parent, final SettingCategory initialCategory) {
		super(Component.literal("Vermeil Settings"));
		this.parent = parent;
		this.activeCategory = initialCategory != null ? initialCategory : SettingCategory.INTERFACE;
	}

	private final SettingsCatalogBuilder.HostCallbacks hostCallbacks = new SettingsCatalogBuilder.HostCallbacks() {
		@Override
		public void onOpenExternalScreen(final Runnable opener) {
			flushPendingOptionChanges(false);
			playClick();
			opener.run();
		}

		@Override
		public boolean isGroupExpanded(final String groupKey) {
			return expandedGroups.contains(groupKey);
		}

		@Override
		public void toggleGroupExpanded(final String groupKey) {
			if (!expandedGroups.add(groupKey)) {
				expandedGroups.remove(groupKey);
			}
			relayoutItems();
		}
	};

	@Override
	protected void init() {
		panelW = Math.max(412, Math.min(712, this.width - 32));
		panelH = Math.max(236, Math.min(452, this.height - 24));
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;

		sidebarW = panelW >= 540 ? 132 : 108;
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
		rebuildCatalog();
		relayoutItems();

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
			//? if >=26.3 {
			if (this.minecraft.options.isRestartRequiredToApplyVideoSettings()) {
				restartHintActive = true;
			}
			//?}
		}
	}

	private void rebuildCatalog() {
		allNodes.clear();
		for (int i = 0; i < categoryCounts.length; i++) {
			categoryCounts[i] = 0;
		}
		allNodes.addAll(SettingsCatalogBuilder.buildAll(this.minecraft, this, packs, hostCallbacks));
		for (SettingNode n : allNodes) {
			if (n.countsInBadge()) {
				categoryCounts[n.category.ordinal()]++;
			}
		}
		if (activeCategory == SettingCategory.MODS && categoryCounts[SettingCategory.MODS.ordinal()] == 0) {
			activeCategory = SettingCategory.INTERFACE;
		}
	}

	@Override
	public void removed() {
		VermeilScreens.setTextInputActive(this.minecraft, this, false, 0, 0, 0, 0);
		super.removed();
	}

	//? if >=26.3 {
	@Override
	public boolean isInputCaptured() {
		return rebindingKey != null || searchFocused || !search.isEmpty();
	}
	//?}

	private boolean isCategoryVisible(final SettingCategory cat) {
		return cat != SettingCategory.MODS || categoryCounts[SettingCategory.MODS.ordinal()] > 0;
	}

	private int visibleCategoryCount() {
		int count = 0;
		for (SettingCategory cat : CATEGORIES) {
			if (isCategoryVisible(cat)) {
				count++;
			}
		}
		return Math.max(1, count);
	}

	private int sidebarRowPitch() {
		final int bodyH = Math.max(96, (panelY + panelH - footerH) - (panelY + headerH + 1) - 34);
		return Math.min(20, Math.max(12, bodyH / visibleCategoryCount()));
	}

	private int sidebarCategoryY(final SettingCategory target) {
		final int rowPitch = sidebarRowPitch();
		final int header1H = 12;
		final int header2H = 16;
		final int sideTop = panelY + headerH + 5;
		int y = sideTop + header1H;
		for (SettingCategory cat : CATEGORIES) {
			if (cat == target) {
				return y;
			}
			if (!isCategoryVisible(cat)) {
				continue;
			}
			y += rowPitch;
			if (cat == SettingCategory.HUD) {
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

	private void relayoutItems() {
		laidOut.clear();
		final String q = search.trim().toLowerCase(Locale.ROOT);
		final boolean searching = !q.isEmpty();
		final int cols = contentW >= 326 ? 2 : 1;
		final int colGap = 8;
		final int colW = cols == 2 ? (contentW - colGap) / 2 : contentW;

		int curY = 0;
		int colIdx = 0;
		int rowMaxH = 0;

		for (SettingNode node : allNodes) {
			if (searching) {
				if (!node.searchable() || !node.keywords.contains(q)) {
					continue;
				}
			} else {
				if (node.category != activeCategory) {
					continue;
				}
				if (node.collapseGroup != null && !expandedGroups.contains(node.collapseGroup)) {
					continue;
				}
				if (activeCategory == SettingCategory.CONTROLS && !"all".equals(activeKeybindFilter)) {
					if (node instanceof SettingNode.SectionNode
						|| node instanceof SettingNode.SliderNode
						|| node instanceof SettingNode.ToggleNode) {
						continue;
					}
					if (node instanceof SettingNode.KeybindRowNode kb) {
						if ("conflicts".equals(activeKeybindFilter)) {
							if (!KeybindSectionRenderer.isConflict(this.minecraft, kb.keyMapping)) {
								continue;
							}
						} else if (!activeKeybindFilter.equals(KeybindSectionRenderer.filterBucket(kb.keyMapping))) {
							continue;
						}
					}
				}
			}

			final int itemH = measureNodeHeight(node);
			final boolean spanFull = node.fullWidth || cols == 1 || node instanceof SettingNode.SectionNode;
			if (spanFull) {
				if (colIdx > 0) {
					curY += rowMaxH + 6;
					colIdx = 0;
					rowMaxH = 0;
				}
				if (node instanceof SettingNode.SectionNode && curY > 0) {
					curY += 4;
				}
				node.x = contentX;
				node.y = curY;
				node.w = contentW;
				node.h = itemH;
				laidOut.add(node);
				final int gapAfter = (node instanceof SettingNode.SectionNode || node instanceof SettingNode.KeybindRowNode) ? 4 : 6;
				curY += itemH + gapAfter;
			} else {
				node.x = contentX + colIdx * (colW + colGap);
				node.y = curY;
				node.w = colW;
				node.h = itemH;
				laidOut.add(node);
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

	private int measureNodeHeight(final SettingNode node) {
		if (node instanceof SettingNode.SectionNode) return 16;
		if (node instanceof SettingNode.DisclosureNode) return 34;
		if (node instanceof SettingNode.BannerNode) return 34;
		if (node instanceof SettingNode.EngineHeroNode hero) return hero.layerNames.isEmpty() ? 52 : 72;
		if (node instanceof SettingNode.HudPreviewNode) return 34;
		if (node instanceof SettingNode.SceneGridNode) return contentW >= 340 ? 58 : 96;
		if (node instanceof SettingNode.ToggleNode || node instanceof SettingNode.CycleNode) return 38;
		if (node instanceof SettingNode.ActionCardNode) return 42;
		if (node instanceof SettingNode.SliderNode) return 48;
		if (node instanceof SettingNode.KeycapDeckNode) return 98;
		if (node instanceof SettingNode.KeybindFiltersNode) {
			return KeybindSectionRenderer.measureFilterPillsHeight(this.minecraft, this.font, contentW);
		}
		if (node instanceof SettingNode.PackToolbarNode) return 28;
		if (node instanceof SettingNode.KeybindRowNode) return 26;
		if (node instanceof SettingNode.PackRowNode) return 42;
		if (node instanceof SettingNode.LangRowNode) return 34;
		return 38;
	}

	private void recordOptionFlag(final OptionFlag flag, final boolean immediateFlush) {
		switch (flag) {
			case NONE -> {}
			case SAVE_OPTIONS -> optionsDirty = true;
			case RELOAD_RENDERER -> {
				optionsDirty = true;
				rendererReloadPending = true;
			}
			case RELOAD_TEXTURES -> {
				optionsDirty = true;
				textureReloadPending = true;
			}
			case RELOAD_SOUND -> {
				optionsDirty = true;
				soundReloadPending = true;
			}
			case RESIZE_DISPLAY -> optionsDirty = true;
			case RESTART_HINT -> {
				optionsDirty = true;
				restartHintActive = true;
			}
		}
		if (immediateFlush) {
			flushPendingOptionChanges(false);
		}
	}

	private void flushPendingOptionChanges(final boolean closingScreen) {
		if (this.minecraft == null || this.minecraft.options == null) {
			return;
		}
		if (optionsDirty) {
			optionsDirty = false;
			this.minecraft.options.save();
		}
		if (rendererReloadPending) {
			rendererReloadPending = false;
			//? if <=1.21.11 {
			/*if (this.minecraft.levelRenderer != null) {
				this.minecraft.levelRenderer.allChanged();
			}
			*///?}
		}
		if (soundReloadPending) {
			soundReloadPending = false;
			if (this.minecraft.getSoundManager() != null) {
				this.minecraft.getSoundManager().reload();
			}
		}
		if (closingScreen && textureReloadPending) {
			textureReloadPending = false;
			this.minecraft.updateMaxMipLevel(this.minecraft.options.mipmapLevels().get());
			this.minecraft.delayTextureReload();
		}
	}

	@Override
	public void onClose() {
		rebindingKey = null;
		flushPendingOptionChanges(true);
		if (packs.isDirty()) {
			packs.apply(this.minecraft);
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

	private void playClick() {
		VermeilDraw.playClickSound(this.minecraft);
	}

	// ───────────────────────── Input Handling ─────────────────────────

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubled) {
		if (rebindingKey != null) {
			rebindingKey.setKey(InputConstants.Type.MOUSE.getOrCreate(event.button()));
			KeyMapping.resetMapping();
			rebindingKey = null;
			recordOptionFlag(OptionFlag.SAVE_OPTIONS, true);
			playClick();
			return true;
		}

		final boolean leftClick = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
		final boolean rightClick = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
		if (!leftClick && !rightClick) {
			return super.mouseClicked(event, doubled);
		}

		final double mx = event.x();
		final double my = event.y();

		// Right-click steps CycleNode backwards without closing screen
		if (rightClick) {
			if (my >= listTop && my <= listBottom && mx >= contentX && mx <= contentX + contentW) {
				for (SettingNode node : laidOut) {
					final int ry = listTop + node.y - (int) Math.round(scrollOffset);
					if (node instanceof SettingNode.CycleNode cyc && inRect(mx, my, node.x, ry, node.w, node.h)) {
						cyc.stepAction.accept(-1);
						recordOptionFlag(cyc.flag, true);
						playClick();
						return true;
					}
				}
			}
			return super.mouseClicked(event, doubled);
		}

		// Left-click outside centered frame closes cleanly
		if (!inRect(mx, my, panelX, panelY, panelW, panelH)) {
			onClose();
			return true;
		}

		if (inRect(mx, my, doneBtnX, doneBtnY, doneBtnW, doneBtnH)) {
			playClick();
			onClose();
			return true;
		}

		if (inRect(mx, my, vanillaBtnX, vanillaBtnY, vanillaBtnW, vanillaBtnH) && this.minecraft != null) {
			flushPendingOptionChanges(true);
			playClick();
			//? if >=26.1 && <=26.2 {
			/*VermeilScreens.openVanilla(this.minecraft, new OptionsScreen(this, this.minecraft.options, false));
			*///?} else {
			VermeilScreens.openVanilla(this.minecraft, new OptionsScreen(this, this.minecraft.options));
			//?}
			return true;
		}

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

		// Draggable scrollbar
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

		// Sidebar categories
		final int sideX = panelX + 8;
		final int sideW = sidebarW - 16;
		final int rowH = Math.max(11, sidebarRowPitch() - 2);
		for (SettingCategory cat : CATEGORIES) {
			if (!isCategoryVisible(cat)) {
				continue;
			}
			final int cy = sidebarCategoryY(cat);
			if (inRect(mx, my, sideX, cy, sideW, rowH)) {
				if (cat == SettingCategory.VIDEO
					&& VermeilSettingsStore.isDirectVideoEngineEnabled()
					&& VideoEngineDetector.hasVideoEngine()) {
					flushPendingOptionChanges(false);
					playClick();
					VideoEngineDetector.openVideoEngine(this.minecraft, this);
					return true;
				}
				activeCategory = cat;
				if (!search.isEmpty()) {
					search = "";
				}
				scrollOffset = 0.0;
				relayoutItems();
				playClick();
				return true;
			}
		}

		// Content canvas nodes
		if (my >= listTop && my <= listBottom && mx >= contentX && mx <= contentX + contentW) {
			for (SettingNode node : laidOut) {
				final int ry = listTop + node.y - (int) Math.round(scrollOffset);
				if (!inRect(mx, my, node.x, ry, node.w, node.h)) {
					continue;
				}
				return handleNodeClick(node, ry, mx, my);
			}
		}
		return true;
	}

	private boolean handleNodeClick(final SettingNode node, final int ry, final double mx, final double my) {
		if (node instanceof SettingNode.ToggleNode tog) {
			tog.setter.accept(!tog.getter.getAsBoolean());
			recordOptionFlag(tog.flag, true);
			playClick();
			return true;
		}
		if (node instanceof SettingNode.CycleNode cyc) {
			cyc.stepAction.accept(1);
			recordOptionFlag(cyc.flag, true);
			playClick();
			return true;
		}
		if (node instanceof SettingNode.SliderNode sld) {
			draggingSlider = sld;
			final int sx = node.x + 10;
			final int sw = Math.max(1, node.w - 20);
			sld.fractionSetter.accept((float) ((mx - sx) / sw));
			recordOptionFlag(sld.flag, false);
			return true;
		}
		if (node instanceof SettingNode.EngineHeroNode hero) {
			hero.onOpen.run();
			return true;
		}
		if (node instanceof SettingNode.ActionCardNode card) {
			card.onClick.run();
			return true;
		}
		if (node instanceof SettingNode.DisclosureNode disc) {
			disc.onToggle.run();
			playClick();
			return true;
		}
		if (node instanceof SettingNode.SceneGridNode) {
			final List<String[]> scenes = SceneBackdrop.sceneList();
			for (int si = 0; si < scenes.size(); si++) {
				final int[] r = sceneTileRect(node.x, ry, node.w, si, scenes.size());
				if (inRect(mx, my, r[0], r[1], r[2], r[3])) {
					final String sid = scenes.get(si)[0];
					if (SceneBackdrop.isSceneAvailable(sid)) {
						VermeilSettingsStore.setTitleScene(sid);
						playClick();
					}
					return true;
				}
			}
			return true;
		}
		if (node instanceof SettingNode.KeycapDeckNode) {
			final int resetAllW = 78;
			final int resetAllX = node.x + node.w - resetAllW - 6;
			if (KeybindSectionRenderer.hasAnyModified(this.minecraft)
				&& inRect(mx, my, resetAllX, ry + 4, resetAllW, 16)
				&& this.minecraft != null && this.minecraft.options != null) {
				for (KeyMapping km : this.minecraft.options.keyMappings) {
					km.setKey(km.getDefaultKey());
				}
				KeyMapping.resetMapping();
				recordOptionFlag(OptionFlag.SAVE_OPTIONS, true);
				playClick();
				return true;
			}
			for (KeybindSectionRenderer.KeycapSlot slot : KeybindSectionRenderer.buildKeycapSlots(this.minecraft, node.x, ry, node.w)) {
				if (inRect(mx, my, slot.x(), slot.y(), slot.w(), slot.h())) {
					rebindingKey = slot.key();
					searchFocused = false;
					playClick();
					return true;
				}
			}
			return true;
		}
		if (node instanceof SettingNode.KeybindFiltersNode) {
			final String picked = KeybindSectionRenderer.hitTestFilterPills(this.minecraft, this.font, node.x, ry, node.w, mx, my);
			if (picked != null) {
				activeKeybindFilter = picked;
				relayoutItems();
				playClick();
			}
			return true;
		}
		if (node instanceof SettingNode.KeybindRowNode kb && kb.keyMapping != null) {
			final int resetW = 42;
			final int bindW = 94;
			final int resetX = node.x + node.w - resetW - 6;
			final int bindX = resetX - bindW - 6;
			if (!kb.keyMapping.isDefault() && inRect(mx, my, resetX, ry + 3, resetW, 20)) {
				kb.keyMapping.setKey(kb.keyMapping.getDefaultKey());
				KeyMapping.resetMapping();
				recordOptionFlag(OptionFlag.SAVE_OPTIONS, true);
				playClick();
				return true;
			}
			if (inRect(mx, my, bindX, ry + 3, bindW, 20)) {
				rebindingKey = kb.keyMapping;
				searchFocused = false;
				playClick();
				return true;
			}
			return true;
		}
		if (node instanceof SettingNode.PackToolbarNode) {
			final int openW = 92;
			final int refW = 62;
			final int applyW = 86;
			if (inRect(mx, my, node.x, ry + 4, openW, 20)) {
				playClick();
				packs.openPackFolder(this.minecraft);
				return true;
			}
			if (inRect(mx, my, node.x + openW + 6, ry + 4, refW, 20)) {
				playClick();
				packs.load(this.minecraft, true);
				rebuildCatalog();
				relayoutItems();
				return true;
			}
			if (packs.isDirty() && inRect(mx, my, node.x + node.w - applyW, ry + 4, applyW, 20)) {
				playClick();
				packs.apply(this.minecraft);
				packs.load(this.minecraft, false);
				rebuildCatalog();
				relayoutItems();
				return true;
			}
			return true;
		}
		if (node instanceof SettingNode.PackRowNode pr && pr.pack != null) {
			if (pr.selected) {
				final int actionW = 54;
				final int arrowW = 18;
				final int actX = node.x + node.w - actionW - 7;
				final int downX = actX - arrowW - 4;
				final int upX = downX - arrowW - 3;
				if (!pr.pack.isRequired() && inRect(mx, my, actX, ry + 11, actionW, 20) && packs.removePack(pr.pack)) {
					playClick();
					rebuildCatalog();
					relayoutItems();
					return true;
				}
				if (inRect(mx, my, upX, ry + 11, arrowW, 20) && packs.moveUp(pr.pack)) {
					playClick();
					rebuildCatalog();
					relayoutItems();
					return true;
				}
				if (inRect(mx, my, downX, ry + 11, arrowW, 20) && packs.moveDown(pr.pack)) {
					playClick();
					rebuildCatalog();
					relayoutItems();
					return true;
				}
			} else {
				final int enableW = 62;
				final int enX = node.x + node.w - enableW - 7;
				if (inRect(mx, my, enX, ry + 11, enableW, 20) && packs.enablePack(pr.pack)) {
					playClick();
					rebuildCatalog();
					relayoutItems();
					return true;
				}
			}
			return true;
		}
		if (node instanceof SettingNode.LangRowNode lang && this.minecraft != null && lang.langCode != null) {
			final LanguageManager lm = this.minecraft.getLanguageManager();
			if (!lang.langCode.equals(lm.getSelected())) {
				lm.setSelected(lang.langCode);
				this.minecraft.options.languageCode = lang.langCode;
				this.minecraft.options.save();
				this.minecraft.reloadResourcePacks();
				playClick();
				rebuildCatalog();
				relayoutItems();
			}
			return true;
		}
		return true;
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
		if (draggingSlider != null) {
			final int sx = draggingSlider.x + 10;
			final int sw = Math.max(1, draggingSlider.w - 20);
			draggingSlider.fractionSetter.accept((float) ((event.x() - sx) / sw));
			recordOptionFlag(draggingSlider.flag, false);
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(final MouseButtonEvent event) {
		draggingScrollbar = false;
		if (draggingSlider != null) {
			final OptionFlag f = draggingSlider.flag;
			draggingSlider = null;
			recordOptionFlag(f, true);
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
			recordOptionFlag(OptionFlag.SAVE_OPTIONS, true);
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
		if (parent instanceof VermeilTitleScreen) {
			final String sceneId = VermeilSettingsStore.getTitleScene();
			if (SceneBackdrop.isDioramaActive(sceneId)) {
				TitleDioramaRenderer.arm(
					sceneId, 0.0F, 0.0F,
					VermeilSettingsStore.isTitlePlayerEnabled(),
					VermeilSettingsStore.isMenuEmbersEnabled()
				);
			}
		}

		// Smoked backdrop scrim + Obsidian Studio Frame
		d.fill(0, 0, this.width, this.height, 0x7E070912);
		d.fill(panelX - 3, panelY - 2, panelX + panelW + 3, panelY + panelH + 4, 0x4A000000);
		d.panel(panelX, panelY, panelX + panelW, panelY + panelH, VermeilTheme.surfaceDrawer(), VermeilTheme.borderStrong());

		// Top Studio Header
		d.fill(panelX + 1, panelY + 1, panelX + panelW - 1, panelY + headerH, VermeilTheme.surfaceSunken());
		d.fill(panelX + 1, panelY + headerH, panelX + panelW - 1, panelY + headerH + 1, VermeilTheme.border());
		d.fill(panelX + 12, panelY + 10, panelX + 15, panelY + 28, VermeilTheme.accent());
		d.scaledText("SETTINGS", panelX + 21, panelY + 10, VermeilTheme.textBright(), 1.18F, true);
		d.text("v" + VermeilMod.version(), panelX + 21, panelY + 24, VermeilTheme.textFaint(), false);

		// Unified Search Box
		d.fill(searchX, searchY, searchX + searchW, searchY + searchH, VermeilTheme.surfaceBase());
		d.outline(searchX, searchY, searchX + searchW, searchY + searchH,
			(searchFocused || !search.isEmpty()) ? VermeilTheme.accent() : VermeilTheme.border());
		final boolean showHint = search.isEmpty() && !searchFocused;
		final String shown = showHint ? "Search settings, mods, keys, langs..." : search;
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

		renderSidebar(d, mouseX, mouseY);
		renderCanvas(d, mouseX, mouseY);
		renderFooter(d, mouseX, mouseY);
	}

	private void renderSidebar(final VermeilDraw d, final int mouseX, final int mouseY) {
		final int bodyTop = panelY + headerH + 1;
		final int bodyBot = panelY + panelH - footerH;
		d.fill(panelX + 1, bodyTop, panelX + sidebarW, bodyBot, VermeilTheme.surfaceSunken());
		d.fill(panelX + sidebarW, bodyTop, panelX + sidebarW + 1, bodyBot, VermeilTheme.border());

		final int sideX = panelX + 8;
		final int sideW = sidebarW - 16;
		final int rowH = Math.max(11, sidebarRowPitch() - 2);
		final int textOffY = Math.max(1, (rowH - d.lineHeight()) / 2 + 1);
		final boolean searching = !search.trim().isEmpty();

		d.enableScissor(panelX + 1, bodyTop, panelX + sidebarW, bodyBot);

		final int h1Y = panelY + headerH + 5;
		d.text("VERMEIL", sideX + 4, h1Y + 2, VermeilTheme.accent(), false);
		final int h1LineX = sideX + 4 + d.textWidth("VERMEIL") + 5;
		if (h1LineX < sideX + sideW - 2) {
			d.fill(h1LineX, h1Y + 6, sideX + sideW - 2, h1Y + 7, VermeilTheme.border());
		}

		final int h2Y = sidebarCategoryY(SettingCategory.VIDEO) - 13;
		d.text("MINECRAFT", sideX + 4, h2Y + 2, VermeilTheme.textFaint(), false);
		final int h2LineX = sideX + 4 + d.textWidth("MINECRAFT") + 5;
		if (h2LineX < sideX + sideW - 2) {
			d.fill(h2LineX, h2Y + 6, sideX + sideW - 2, h2Y + 7, VermeilTheme.border());
		}

		for (SettingCategory cat : CATEGORIES) {
			if (!isCategoryVisible(cat)) {
				continue;
			}
			final int cy = sidebarCategoryY(cat);
			final boolean active = !searching && (cat == activeCategory);
			final boolean hov = inRect(mouseX, mouseY, sideX, cy, sideW, rowH);
			if (active) {
				d.fill(sideX, cy, sideX + sideW, cy + rowH, VermeilTheme.accentAlpha(30));
				d.fill(sideX, cy, sideX + 2, cy + rowH, VermeilTheme.accent());
			} else if (hov) {
				d.fill(sideX, cy, sideX + sideW, cy + rowH, VermeilTheme.surfaceRaised());
			}
			final int labelCol = active ? VermeilTheme.textBright() : (hov ? VermeilTheme.text() : VermeilTheme.textMuted());
			final String cnt = String.valueOf(categoryCounts[cat.ordinal()]);
			final int cntW = d.textWidth(cnt);
			d.text(d.ellipsize(cat.label(), sideW - cntW - 18), sideX + 8, cy + textOffY, labelCol, false);
			d.text(cnt, sideX + sideW - cntW - 6, cy + textOffY, active ? VermeilTheme.accent() : VermeilTheme.textFaint(), false);
		}
		d.disableScissor();
	}

	private void renderCanvas(final VermeilDraw d, final int mouseX, final int mouseY) {
		final boolean searching = !search.trim().isEmpty();
		final String activeLangCode = this.minecraft != null ? this.minecraft.getLanguageManager().getSelected() : "";

		d.enableScissor(panelX + sidebarW + 2, listTop, panelX + panelW - 2, listBottom);
		for (SettingNode node : laidOut) {
			final int ry = listTop + node.y - (int) Math.round(scrollOffset);
			if (ry + node.h < listTop || ry > listBottom) {
				continue;
			}
			final boolean hovered = mouseY >= listTop && mouseY <= listBottom
				&& inRect(mouseX, mouseY, node.x, ry, node.w, node.h);
			renderNode(d, node, ry, mouseX, mouseY, hovered, searching, activeLangCode);
		}

		if (laidOut.isEmpty()) {
			final String empty = "No settings match \"" + search + "\"";
			d.text(d.ellipsize(empty, contentW - 12), contentX + 8, listTop + 24, VermeilTheme.textFaint(), false);
		}
		d.disableScissor();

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
	}

	private void renderNode(
		final VermeilDraw d,
		final SettingNode node,
		final int ry,
		final int mouseX,
		final int mouseY,
		final boolean hovered,
		final boolean searching,
		final String activeLangCode
	) {
		if (node instanceof SettingNode.SectionNode) {
			d.text(node.title, node.x + 1, ry + 4, VermeilTheme.textFaint(), false);
			final int lineX = node.x + d.textWidth(node.title) + 8;
			if (lineX < node.x + node.w - 4) {
				d.fill(lineX, ry + 8, node.x + node.w, ry + 9, VermeilTheme.border());
			}
			return;
		}
		if (node instanceof SettingNode.BannerNode banner) {
			final int tint = banner.warning ? 0x26E09F3E : VermeilTheme.accentAlpha(22);
			final int stripe = banner.warning ? 0xFFE09F3E : VermeilTheme.accent();
			d.panel(node.x, ry, node.x + node.w, ry + node.h, tint, stripe);
			d.fill(node.x + 1, ry + 1, node.x + 3, ry + node.h - 1, stripe);
			d.text(d.ellipsize(banner.title, node.w - 18), node.x + 10, ry + 6, VermeilTheme.textBright(), false);
			d.text(d.ellipsize(banner.desc, node.w - 18), node.x + 10, ry + 19, VermeilTheme.textMuted(), false);
			return;
		}
		if (node instanceof SettingNode.DisclosureNode disc) {
			final boolean open = disc.expandedGetter.getAsBoolean();
			d.panel(node.x, ry, node.x + node.w, ry + node.h,
				hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfaceSunken(),
				hovered ? VermeilTheme.borderStrong() : VermeilTheme.border());
			final String caret = open ? "v" : ">";
			d.text(caret, node.x + 9, ry + 12, hovered ? VermeilTheme.accent() : VermeilTheme.textMuted(), false);
			d.text(d.ellipsize(disc.title, node.w - 30), node.x + 22, ry + 6, VermeilTheme.text(), false);
			d.text(d.ellipsize(disc.desc, node.w - 30), node.x + 22, ry + 19, VermeilTheme.textFaint(), false);
			return;
		}
		if (node instanceof SettingNode.EngineHeroNode hero) {
			d.panel(node.x, ry, node.x + node.w, ry + node.h,
				hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel(),
				hovered ? VermeilTheme.accent() : VermeilTheme.borderStrong());
			d.fill(node.x + 1, ry + 1, node.x + 3, ry + node.h - 1, VermeilTheme.accent());

			final int iconSize = 28;
			final int ix = node.x + 10;
			final int iy = ry + 11;
			final Identifier iconTex = ModConfigRegistry.getModIcon(this.minecraft, hero.modId);
			if (iconTex != null) {
				d.blitStretched(iconTex, ix, iy, iconSize, iconSize, -1);
			} else {
				d.fill(ix, iy, ix + iconSize, iy + iconSize, VermeilTheme.surfaceSunken());
				final String init = hero.title.isEmpty() ? "S" : hero.title.substring(0, 1).toUpperCase(Locale.ROOT);
				d.text(init, ix + 11, iy + 10, VermeilTheme.accent(), false);
			}
			d.outline(ix, iy, ix + iconSize, iy + iconSize, VermeilTheme.borderStrong());

			final int openW = 54;
			final int openX = node.x + node.w - openW - 9;
			d.tactileButton(openX, ry + 14, openW, 20, "Open >", true, hovered, true);

			final int tx = ix + iconSize + 9;
			final int textBudget = Math.max(40, openX - tx - 10);
			final String verStr = hero.versionBadge;
			final int verW = verStr.isBlank() ? 0 : (d.textWidth(verStr) + 10);
			d.text(d.ellipsize(hero.title, Math.max(30, textBudget - verW - 4)), tx, ry + 10, VermeilTheme.textBright(), false);
			if (verW > 0) {
				final int vx = tx + Math.min(d.textWidth(hero.title), Math.max(30, textBudget - verW - 4)) + 6;
				if (vx + verW <= openX - 6) {
					d.fill(vx, ry + 9, vx + verW, ry + 20, VermeilTheme.accentAlpha(30));
					d.outline(vx, ry + 9, vx + verW, ry + 20, VermeilTheme.accent());
					d.text(verStr, vx + 5, ry + 11, VermeilTheme.accent(), false);
				}
			}
			d.text(d.ellipsize(hero.desc, textBudget), tx, ry + 25, VermeilTheme.textMuted(), false);

			// Integrated Mod Layers Chip Strip (Iris, Sodium Extra, Entity Culling, etc.)
			if (!hero.layerNames.isEmpty()) {
				final int chipY = ry + 48;
				d.fill(node.x + 10, chipY - 4, node.x + node.w - 10, chipY - 3, VermeilTheme.border());
				int cx = node.x + 10;
				final String prefix = "Layers:";
				d.text(prefix, cx, chipY + 3, VermeilTheme.textFaint(), false);
				cx += d.textWidth(prefix) + 6;
				final int maxX = node.x + node.w - 12;
				int shown = 0;
				for (int i = 0; i < hero.layerNames.size(); i++) {
					final String name = hero.layerNames.get(i);
					final int cw = d.textWidth(name) + 10;
					final int remaining = hero.layerNames.size() - i;
					if (cx + cw > maxX - (remaining > 1 ? 34 : 0)) {
						final String more = "+" + remaining + " more";
						if (cx + d.textWidth(more) + 6 <= maxX) {
							d.text(more, cx + 2, chipY + 3, VermeilTheme.textFaint(), false);
						}
						break;
					}
					d.fill(cx, chipY, cx + cw, chipY + 15, VermeilTheme.surfaceSunken());
					d.outline(cx, chipY, cx + cw, chipY + 15, VermeilTheme.border());
					d.text(name, cx + 5, chipY + 4, VermeilTheme.text(), false);
					cx += cw + 4;
					shown++;
				}
				if (shown == 0 && !hero.layerNames.isEmpty()) {
					d.text(hero.layerNames.size() + " installed", cx, chipY + 3, VermeilTheme.textMuted(), false);
				}
			}
			return;
		}
		if (node instanceof SettingNode.HudPreviewNode) {
			renderHudPreviewBanner(d, node.x, ry, node.w, node.h);
			return;
		}
		if (node instanceof SettingNode.SceneGridNode) {
			renderSceneSwatches(d, node.x, ry, node.w, mouseX, mouseY, hovered);
			return;
		}
		if (node instanceof SettingNode.ToggleNode tog) {
			d.panel(node.x, ry, node.x + node.w, ry + node.h,
				hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel(),
				hovered ? VermeilTheme.borderStrong() : VermeilTheme.border());
			final String label = searching ? (node.category.label() + " · " + node.title) : node.title;
			d.text(d.ellipsize(label, node.w - 50), node.x + 9, ry + 7, VermeilTheme.textBright(), false);
			d.text(d.ellipsize(node.desc, node.w - 50), node.x + 9, ry + 21, VermeilTheme.textMuted(), false);
			d.toggleSwitch(node.x + node.w - 38, ry + 11, 29, 16, tog.getter.getAsBoolean(), hovered);
			return;
		}
		if (node instanceof SettingNode.CycleNode cyc) {
			d.panel(node.x, ry, node.x + node.w, ry + node.h,
				hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel(),
				hovered ? VermeilTheme.borderStrong() : VermeilTheme.border());
			final String val = cyc.labelGetter.get();
			final int pillW = Math.min(Math.max(46, d.textWidth(val) + 14), Math.max(64, node.w / 2));
			final String label = searching ? (node.category.label() + " · " + node.title) : node.title;
			d.text(d.ellipsize(label, node.w - pillW - 18), node.x + 9, ry + 7, VermeilTheme.textBright(), false);
			d.text(d.ellipsize(node.desc, node.w - pillW - 18), node.x + 9, ry + 21, VermeilTheme.textMuted(), false);
			d.tactileButton(node.x + node.w - pillW - 7, ry + 9, pillW, 20, d.ellipsize(val, pillW - 8), false, hovered, true);
			return;
		}
		if (node instanceof SettingNode.SliderNode sld) {
			d.panel(node.x, ry, node.x + node.w, ry + node.h,
				hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel(),
				hovered ? VermeilTheme.borderStrong() : VermeilTheme.border());
			final String val = sld.labelGetter.get();
			final int valW = d.textWidth(val);
			final String label = searching ? (node.category.label() + " · " + node.title) : node.title;
			d.text(d.ellipsize(label, node.w - valW - 22), node.x + 9, ry + 7, VermeilTheme.textBright(), false);
			d.text(val, node.x + node.w - valW - 9, ry + 7, VermeilTheme.accent(), false);
			d.text(d.ellipsize(node.desc, node.w - 18), node.x + 9, ry + 19, VermeilTheme.textFaint(), false);
			d.slider(node.x + 9, ry + 32, node.w - 18, 12, sld.fractionGetter.getAsFloat(), hovered, draggingSlider == sld);
			return;
		}
		if (node instanceof SettingNode.ActionCardNode card) {
			d.panel(node.x, ry, node.x + node.w, ry + node.h,
				hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel(),
				hovered ? VermeilTheme.accent() : VermeilTheme.border());
			final int iconSize = 24;
			final int ix = node.x + 8;
			final int iy = ry + (node.h - iconSize) / 2;
			final Identifier iconTex = ModConfigRegistry.getModIcon(this.minecraft, card.modId);
			if (iconTex != null) {
				d.blitStretched(iconTex, ix, iy, iconSize, iconSize, -1);
			} else {
				d.fill(ix, iy, ix + iconSize, iy + iconSize, VermeilTheme.surfaceSunken());
				final String init = card.title.isEmpty() ? "M" : card.title.substring(0, 1).toUpperCase(Locale.ROOT);
				d.text(init, ix + 9, iy + 8, VermeilTheme.accent(), false);
			}
			d.outline(ix, iy, ix + iconSize, iy + iconSize, VermeilTheme.borderStrong());

			final int tx = ix + iconSize + 8;
			final boolean hasTag = card.tag != null && !card.tag.isBlank();
			final int tagW = hasTag ? (d.textWidth(card.tag) + 10) : 0;
			final int rightReserve = 18 + (hasTag ? tagW + 6 : 0);
			final int textBudget = Math.max(40, node.w - (tx - node.x) - rightReserve);
			final String label = searching ? ("Mod · " + card.title) : card.title;
			d.text(d.ellipsize(label, textBudget), tx, ry + 8, VermeilTheme.textBright(), false);
			d.text(d.ellipsize(card.desc, node.w - (tx - node.x) - 20), tx, ry + 22, VermeilTheme.textMuted(), false);
			if (hasTag) {
				final int tagX = node.x + node.w - 16 - tagW - 4;
				final boolean accentTag = card.tag.startsWith("In ") || "Shaders".equals(card.tag);
				d.fill(tagX, ry + 7, tagX + tagW, ry + 18, accentTag ? VermeilTheme.accentAlpha(26) : VermeilTheme.surfaceSunken());
				d.outline(tagX, ry + 7, tagX + tagW, ry + 18, accentTag ? VermeilTheme.accent() : VermeilTheme.border());
				d.text(card.tag, tagX + 5, ry + 9, accentTag ? VermeilTheme.accent() : VermeilTheme.textFaint(), false);
			}
			d.text(">", node.x + node.w - 14, ry + 16, hovered ? VermeilTheme.accent() : VermeilTheme.textMuted(), false);
			return;
		}
		if (node instanceof SettingNode.KeycapDeckNode) {
			KeybindSectionRenderer.renderKeycapDeck(this.minecraft, d, node.x, ry, node.w, node.h, mouseX, mouseY, hovered, rebindingKey);
			return;
		}
		if (node instanceof SettingNode.KeybindFiltersNode) {
			KeybindSectionRenderer.renderFilterPills(this.minecraft, d, node.x, ry, node.w, mouseX, mouseY, hovered, activeKeybindFilter);
			return;
		}
		if (node instanceof SettingNode.KeybindRowNode kb && kb.keyMapping != null) {
			final boolean listening = (rebindingKey == kb.keyMapping);
			final boolean conflict = !listening && KeybindSectionRenderer.isConflict(this.minecraft, kb.keyMapping);
			d.fill(node.x, ry, node.x + node.w, ry + node.h,
				listening ? VermeilTheme.accentAlpha(24) : (hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel()));
			d.outline(node.x, ry, node.x + node.w, ry + node.h,
				listening ? VermeilTheme.accent() : (conflict ? 0xFFE07A5F : VermeilTheme.border()));

			final int resetW = 42;
			final int bindW = 94;
			final int resetX = node.x + node.w - resetW - 6;
			final int bindX = resetX - bindW - 6;
			final String label = searching ? ("Key · " + node.title) : node.title;
			d.text(d.ellipsize(label, bindX - node.x - 12), node.x + 9, ry + 9, VermeilTheme.textBright(), false);

			final String keyText = listening ? "> Press... <" : kb.keyMapping.getTranslatedKeyMessage().getString();
			final boolean bindHov = hovered && inRect(mouseX, mouseY, bindX, ry + 3, bindW, 20);
			d.tactileButton(bindX, ry + 3, bindW, 20, d.ellipsize(keyText, bindW - 10), listening, bindHov, true);
			if (conflict) {
				d.outline(bindX, ry + 3, bindX + bindW, ry + 23, 0xFFE07A5F);
			}
			final boolean canReset = !kb.keyMapping.isDefault();
			final boolean resetHov = hovered && inRect(mouseX, mouseY, resetX, ry + 3, resetW, 20);
			d.tactileButton(resetX, ry + 3, resetW, 20, "Reset", false, resetHov, canReset);
			return;
		}
		if (node instanceof SettingNode.PackToolbarNode) {
			final int openW = 92;
			final int refW = 62;
			final int applyW = 86;
			d.tactileButton(node.x, ry + 4, openW, 20, "Open Folder", false,
				hovered && inRect(mouseX, mouseY, node.x, ry + 4, openW, 20), true);
			d.tactileButton(node.x + openW + 6, ry + 4, refW, 20, "Refresh", false,
				hovered && inRect(mouseX, mouseY, node.x + openW + 6, ry + 4, refW, 20), true);
			d.tactileButton(node.x + node.w - applyW, ry + 4, applyW, 20,
				packs.isDirty() ? "Apply Packs" : "Applied",
				packs.isDirty(),
				hovered && inRect(mouseX, mouseY, node.x + node.w - applyW, ry + 4, applyW, 20),
				packs.isDirty());
			return;
		}
		if (node instanceof SettingNode.PackRowNode pr && pr.pack != null) {
			d.panel(node.x, ry, node.x + node.w, ry + node.h,
				hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel(),
				pr.selected ? VermeilTheme.borderStrong() : VermeilTheme.border());
			if (pr.selected) {
				d.fill(node.x + 1, ry + 1, node.x + 3, ry + node.h - 1, VermeilTheme.accent());
			}
			final int iconSize = 26;
			final int ix = node.x + 8;
			final int iy = ry + (node.h - iconSize) / 2;
			final Identifier packTex = packs.getPackIcon(this.minecraft, pr.pack);
			if (packTex != null) {
				d.blitStretched(packTex, ix, iy, iconSize, iconSize, -1);
			} else {
				d.fill(ix, iy, ix + iconSize, iy + iconSize, VermeilTheme.surfaceSunken());
				d.text("P", ix + 10, iy + 9, VermeilTheme.textFaint(), false);
			}
			d.outline(ix, iy, ix + iconSize, iy + iconSize, VermeilTheme.borderStrong());

			final int tx = ix + iconSize + 8;
			final int rightReserve;
			if (pr.selected) {
				final int idx = packs.selectedPacks().indexOf(pr.pack);
				final int actionW = 54;
				final int arrowW = 18;
				final int actX = node.x + node.w - actionW - 7;
				final int downX = actX - arrowW - 4;
				final int upX = downX - arrowW - 3;
				rightReserve = (node.x + node.w) - upX + 8;
				final boolean canUp = !pr.pack.isFixedPosition() && idx > 0 && !packs.selectedPacks().get(idx - 1).isFixedPosition();
				final boolean canDown = !pr.pack.isFixedPosition() && idx >= 0 && idx < packs.selectedPacks().size() - 1
					&& !packs.selectedPacks().get(idx + 1).isFixedPosition();
				if (!pr.pack.isFixedPosition()) {
					d.tactileButton(upX, ry + 11, arrowW, 20, "^", false,
						hovered && inRect(mouseX, mouseY, upX, ry + 11, arrowW, 20), canUp);
					d.tactileButton(downX, ry + 11, arrowW, 20, "v", false,
						hovered && inRect(mouseX, mouseY, downX, ry + 11, arrowW, 20), canDown);
				}
				if (pr.pack.isRequired()) {
					d.text("Built-in", actX + 6, ry + 17, VermeilTheme.textFaint(), false);
				} else {
					d.tactileButton(actX, ry + 11, actionW, 20, "Remove", false,
						hovered && inRect(mouseX, mouseY, actX, ry + 11, actionW, 20), true);
				}
			} else {
				final int enableW = 62;
				final int enX = node.x + node.w - enableW - 7;
				rightReserve = enableW + 16;
				d.tactileButton(enX, ry + 11, enableW, 20, "+ Enable", false,
					hovered && inRect(mouseX, mouseY, enX, ry + 11, enableW, 20), true);
			}
			final int textBudget = Math.max(40, node.w - (tx - node.x) - rightReserve);
			d.text(d.ellipsize(node.title, textBudget), tx, ry + 8, VermeilTheme.textBright(), false);
			d.text(d.ellipsize(node.desc, textBudget), tx, ry + 22, VermeilTheme.textMuted(), false);
			return;
		}
		if (node instanceof SettingNode.LangRowNode lang) {
			final boolean selected = lang.langCode != null && lang.langCode.equals(activeLangCode);
			d.panel(node.x, ry, node.x + node.w, ry + node.h,
				selected ? VermeilTheme.accentAlpha(26) : (hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel()),
				selected ? VermeilTheme.accent() : (hovered ? VermeilTheme.borderStrong() : VermeilTheme.border()));
			if (selected) {
				d.fill(node.x + 1, ry + 1, node.x + 3, ry + node.h - 1, VermeilTheme.accent());
			}
			final int budget = node.w - 18;
			d.text(d.ellipsize(node.title, budget), node.x + 9, ry + 6,
				selected ? VermeilTheme.textBright() : VermeilTheme.text(), false);
			d.text(d.ellipsize(node.desc, budget), node.x + 9, ry + 19,
				selected ? VermeilTheme.accent() : VermeilTheme.textMuted(), false);
		}
	}

	private void renderFooter(final VermeilDraw d, final int mouseX, final int mouseY) {
		final int footY = panelY + panelH - footerH;
		final boolean searching = !search.trim().isEmpty();
		d.fill(panelX + 1, footY, panelX + panelW - 1, panelY + panelH - 1, VermeilTheme.surfaceSunken());
		d.fill(panelX + 1, footY, panelX + panelW - 1, footY + 1, VermeilTheme.border());

		d.tactileButton(
			vanillaBtnX, vanillaBtnY, vanillaBtnW, vanillaBtnH,
			"Vanilla Options", false,
			inRect(mouseX, mouseY, vanillaBtnX, vanillaBtnY, vanillaBtnW, vanillaBtnH), true
		);

		final String footHint;
		final int hintCol;
		if (rebindingKey != null) {
			footHint = "Press any key/mouse button · Esc unbinds";
			hintCol = VermeilTheme.accent();
		} else if (searching) {
			footHint = laidOut.size() + " matching · Esc to clear";
			hintCol = VermeilTheme.textFaint();
		} else if (restartHintActive) {
			footHint = "Restart Minecraft to apply Graphics Backend changes";
			hintCol = 0xFFE09F3E;
		} else if (textureReloadPending) {
			footHint = "Texture changes will reload when closing Settings";
			hintCol = VermeilTheme.accent();
		} else if (packs.isDirty()) {
			footHint = "Pending pack changes · click Apply or Done";
			hintCol = VermeilTheme.accent();
		} else {
			footHint = "Type anywhere to search · Right-click cycles back";
			hintCol = VermeilTheme.textFaint();
		}

		final int hintX = vanillaBtnX + vanillaBtnW + 10;
		final int hintBudget = doneBtnX - hintX - 10;
		if (hintBudget > 48) {
			d.text(d.ellipsize(footHint, hintBudget), hintX, footY + 11, hintCol, false);
		}
		d.tactileButton(
			doneBtnX, doneBtnY, doneBtnW, doneBtnH,
			"Done", true,
			inRect(mouseX, mouseY, doneBtnX, doneBtnY, doneBtnW, doneBtnH), true
		);
	}

	private void renderSceneSwatches(
		final VermeilDraw d, final int x, final int y, final int w,
		final int mouseX, final int mouseY, final boolean areaHovered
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
				case "cherry-grove" -> { topCol = 0xFF1D2448; botCol = 0xFF5D3A5E; glowCol = 0xFFFF9838; }
				case "snowy-village" -> { topCol = 0xFF0E1D3D; botCol = 0xFF2E4D7C; glowCol = 0xFFFFB84D; }
				case "lush-cave" -> { topCol = 0xFF102834; botCol = 0xFF285C4E; glowCol = 0xFFFFC845; }
				default -> { topCol = 0xFF1E2232; botCol = 0xFF3A3E52; glowCol = 0xFFB8C0D8; }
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
