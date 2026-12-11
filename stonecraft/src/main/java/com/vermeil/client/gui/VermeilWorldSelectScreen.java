package com.vermeil.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.vermeil.VermeilMod;
import com.vermeil.client.VermeilSettingsStore;
import com.vermeil.client.gui.diorama.TitleDioramaRenderer;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.NoticeWithLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;

/**
 * Custom Obsidian Studio Singleplayer World Browser:
 * renders over the live 3D diorama with instant search filtering, 64x64 world thumbnails,
 * game mode / version tags, and clean handoff to vanilla's Create &amp; Edit wizards.
 */
public class VermeilWorldSelectScreen extends Screen {
	private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm")
		.withZone(ZoneId.systemDefault());
	private static final int ROW_H = 44;
	private static final int ROW_GAP = 5;

	private final Screen parent;
	private final List<LevelSummary> allWorlds = new ArrayList<>();
	private final List<LevelSummary> filteredWorlds = new ArrayList<>();
	private final Map<String, FaviconTexture> worldIcons = new HashMap<>();

	private boolean loading = true;
	private String loadError;
	private String search = "";
	private boolean searchFocused;
	private String selectedLevelId;
	private double scrollOffset;
	private double maxScroll;
	private boolean draggingScrollbar;
	private double scrollbarGrabOffset;

	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int searchX;
	private int searchY;
	private int searchW;
	private int searchH = 22;
	private int listTop;
	private int listBottom;

	public VermeilWorldSelectScreen(final Screen parent) {
		super(Component.translatable("selectWorld.title"));
		this.parent = parent != null ? parent : new VermeilTitleScreen();
	}

	@Override
	protected void init() {
		panelW = Math.max(380, Math.min(540, this.width - 48));
		panelH = Math.max(220, this.height - 40);
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;

		searchX = panelX + 14;
		searchY = panelY + 38;
		searchW = panelW - 28;

		listTop = searchY + searchH + 8;
		listBottom = panelY + panelH - 38;

		if (allWorlds.isEmpty() && loading) {
			reloadWorlds();
		} else {
			applyFilter();
		}
		VermeilScreens.setTextInputActive(this.minecraft, this, true, searchX, searchY, searchX + searchW, searchY + searchH);
	}

	public void reloadWorlds() {
		if (this.minecraft == null) {
			return;
		}
		loading = true;
		loadError = null;
		try {
			final LevelStorageSource src = this.minecraft.getLevelSource();
			final LevelStorageSource.LevelCandidates candidates = src.findLevelCandidates();
			if (candidates.isEmpty()) {
				allWorlds.clear();
				loading = false;
				applyFilter();
				return;
			}
			src.loadLevelSummaries(candidates).whenComplete((summaries, err) -> {
				this.minecraft.execute(() -> {
					loading = false;
					allWorlds.clear();
					if (err != null) {
						loadError = err.getMessage();
						VermeilMod.LOGGER.error("Failed to load world summaries", err);
					} else if (summaries != null) {
						allWorlds.addAll(summaries);
						Collections.sort(allWorlds);
						loadIconsForWorlds();
					}
					applyFilter();
				});
			});
		} catch (Exception e) {
			loading = false;
			loadError = e.getMessage();
			VermeilMod.LOGGER.error("Could not enumerate worlds", e);
			applyFilter();
		}
	}

	private void loadIconsForWorlds() {
		if (this.minecraft == null) {
			return;
		}
		closeAllIcons();
		for (LevelSummary sum : allWorlds) {
			final Path iconPath = sum.getIcon();
			if (iconPath == null || !Files.isRegularFile(iconPath)) {
				continue;
			}
			try (InputStream in = Files.newInputStream(iconPath)) {
				final NativeImage img = NativeImage.read(in);
				if (img.getWidth() == 64 && img.getHeight() == 64) {
					final FaviconTexture fav = FaviconTexture.forWorld(this.minecraft.getTextureManager(), sum.getLevelId());
					fav.upload(img);
					worldIcons.put(sum.getLevelId(), fav);
				} else {
					img.close();
				}
			} catch (Exception ignored) {
			}
		}
	}

	private void closeAllIcons() {
		for (FaviconTexture fav : worldIcons.values()) {
			try {
				fav.close();
			} catch (Exception ignored) {
			}
		}
		worldIcons.clear();
	}

	@Override
	public void removed() {
		VermeilScreens.setTextInputActive(this.minecraft, this, false, 0, 0, 0, 0);
		closeAllIcons();
		super.removed();
	}

	//? if >=26.3 {
	@Override
	public boolean isInputCaptured() {
		return searchFocused || !search.isEmpty();
	}
	//?}

	private void applyFilter() {
		filteredWorlds.clear();
		final String q = search.trim().toLowerCase();
		for (LevelSummary s : allWorlds) {
			if (q.isEmpty()
				|| s.getLevelName().toLowerCase().contains(q)
				|| s.getLevelId().toLowerCase().contains(q)
				|| s.getInfo().getString().toLowerCase().contains(q)) {
				filteredWorlds.add(s);
			}
		}
		if (!filteredWorlds.isEmpty()) {
			boolean found = false;
			for (LevelSummary s : filteredWorlds) {
				if (s.getLevelId().equals(selectedLevelId)) {
					found = true;
					break;
				}
			}
			if (!found) {
				selectedLevelId = filteredWorlds.get(0).getLevelId();
			}
		} else {
			selectedLevelId = null;
		}
		final int contentH = filteredWorlds.size() * (ROW_H + ROW_GAP);
		final int viewH = Math.max(1, listBottom - listTop);
		maxScroll = Math.max(0.0, contentH - viewH);
		scrollOffset = Math.max(0.0, Math.min(maxScroll, scrollOffset));
	}

	private LevelSummary getSelectedWorld() {
		if (selectedLevelId == null) {
			return null;
		}
		for (LevelSummary s : filteredWorlds) {
			if (s.getLevelId().equals(selectedLevelId)) {
				return s;
			}
		}
		return null;
	}

	private void playClick() {
		VermeilDraw.playClickSound(this.minecraft);
	}

	private void launchWorld(final LevelSummary sum) {
		if (this.minecraft == null || sum == null || !sum.primaryActionActive()) {
			return;
		}
		if (sum instanceof LevelSummary.SymlinkLevelSummary) {
			VermeilScreens.open(
				this.minecraft,
				NoticeWithLinkScreen.createWorldSymlinkWarningScreen(() -> VermeilScreens.open(this.minecraft, this))
			);
			return;
		}
		this.minecraft.createWorldOpenFlows().openWorld(
			sum.getLevelId(),
			() -> VermeilScreens.open(this.minecraft, this)
		);
	}

	private void createNewWorld() {
		if (this.minecraft == null) {
			return;
		}
		CreateWorldScreen.openFresh(this.minecraft, () -> {
			allWorlds.clear();
			loading = true;
			VermeilScreens.open(this.minecraft, this);
		});
	}

	private void editSelectedWorld() {
		final LevelSummary sum = getSelectedWorld();
		if (this.minecraft == null || sum == null || !sum.canEdit()) {
			return;
		}
		try {
			final LevelStorageSource.LevelStorageAccess access =
				this.minecraft.getLevelSource().validateAndCreateAccess(sum.getLevelId());
			final EditWorldScreen edit = EditWorldScreen.create(this.minecraft, access, changed -> {
				try {
					access.close();
				} catch (Exception ignored) {
				}
				allWorlds.clear();
				loading = true;
				VermeilScreens.open(this.minecraft, this);
			});
			VermeilScreens.openVanilla(this.minecraft, edit);
		} catch (Exception e) {
			VermeilMod.LOGGER.error("Failed to open EditWorldScreen", e);
		}
	}

	private void deleteSelectedWorld() {
		final LevelSummary sum = getSelectedWorld();
		if (this.minecraft == null || sum == null || !sum.canDelete()) {
			return;
		}
		VermeilScreens.openVanilla(
			this.minecraft,
			new ConfirmScreen(
				confirmed -> {
					if (confirmed) {
						try (LevelStorageSource.LevelStorageAccess access =
							this.minecraft.getLevelSource().createAccess(sum.getLevelId())) {
							access.deleteLevel();
						} catch (Exception e) {
							VermeilMod.LOGGER.error("Failed to delete world {}", sum.getLevelId(), e);
						}
						allWorlds.clear();
						loading = true;
					}
					VermeilScreens.open(this.minecraft, this);
				},
				Component.translatable("selectWorld.deleteQuestion"),
				Component.translatable("selectWorld.deleteWarning", sum.getLevelName()),
				Component.translatable("selectWorld.deleteButton"),
				Component.translatable("gui.cancel")
			)
		);
	}

	@Override
	public void onClose() {
		VermeilScreens.open(this.minecraft, parent);
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubled) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT || event.button() == 0) {
			final double mx = event.x();
			final double my = event.y();

			// Draggable right-edge scrollbar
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

			// Search bar
			if (inRect(mx, my, searchX, searchY, searchW, searchH)) {
				if (!search.isEmpty() && mx >= searchX + searchW - 20) {
					search = "";
					applyFilter();
					playClick();
				}
				searchFocused = true;
				VermeilScreens.setTextInputActive(this.minecraft, this, true, searchX, searchY, searchX + searchW, searchY + searchH);
				return true;
			}
			searchFocused = false;

			// World rows
			if (my >= listTop && my <= listBottom && mx >= searchX && mx <= searchX + searchW) {
				for (int i = 0; i < filteredWorlds.size(); i++) {
					final int ry = listTop + i * (ROW_H + ROW_GAP) - (int) Math.round(scrollOffset);
					if (inRect(mx, my, searchX, ry, searchW, ROW_H)) {
						final LevelSummary sum = filteredWorlds.get(i);
						final boolean alreadySelected = sum.getLevelId().equals(selectedLevelId);
						selectedLevelId = sum.getLevelId();
						playClick();
						if (doubled && alreadySelected) {
							launchWorld(sum);
						}
						return true;
					}
				}
			}

			// Footer action buttons
			final int btnY = panelY + panelH - 30;
			final int gap = 6;
			final int playW = 104;
			final int newW = 92;
			final int subW = (searchW - playW - newW - gap * 4) / 3;

			int bx = searchX;
			final LevelSummary sel = getSelectedWorld();
			if (inRect(mx, my, bx, btnY, playW, 22) && sel != null && sel.primaryActionActive()) {
				playClick();
				launchWorld(sel);
				return true;
			}
			bx += playW + gap;
			if (inRect(mx, my, bx, btnY, newW, 22)) {
				playClick();
				createNewWorld();
				return true;
			}
			bx += newW + gap;
			if (inRect(mx, my, bx, btnY, subW, 22) && sel != null && sel.canEdit()) {
				playClick();
				editSelectedWorld();
				return true;
			}
			bx += subW + gap;
			if (inRect(mx, my, bx, btnY, subW, 22) && sel != null && sel.canDelete()) {
				playClick();
				deleteSelectedWorld();
				return true;
			}
			bx += subW + gap;
			if (inRect(mx, my, bx, btnY, subW, 22)) {
				playClick();
				onClose();
				return true;
			}
		}
		return super.mouseClicked(event, doubled);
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
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(final MouseButtonEvent event) {
		draggingScrollbar = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(final double mouseX, final double mouseY, final double scrollX, final double scrollY) {
		if (maxScroll > 0.0 && inRect(mouseX, mouseY, panelX, listTop, panelW, listBottom - listTop)) {
			scrollOffset = Math.max(0.0, Math.min(maxScroll, scrollOffset - scrollY * 26.0));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		final int key = event.key();
		if (key == InputConstants.KEY_ESCAPE) {
			if (!search.isEmpty()) {
				search = "";
				searchFocused = false;
				applyFilter();
			} else {
				onClose();
			}
			return true;
		}
		if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
			final LevelSummary sel = getSelectedWorld();
			if (sel != null && sel.primaryActionActive()) {
				playClick();
				launchWorld(sel);
				return true;
			}
		}
		if (key == InputConstants.KEY_BACKSPACE && (searchFocused || !search.isEmpty())) {
			searchFocused = true;
			if (!search.isEmpty()) {
				search = search.substring(0, search.length() - 1);
				applyFilter();
			}
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(final CharacterEvent event) {
		final int chr = event.codepoint();
		if (chr >= 32 && chr < 127 && search.length() < 32) {
			searchFocused = true;
			search += (char) chr;
			applyFilter();
			return true;
		}
		return super.charTyped(event);
	}

	private void renderBrowser(final VermeilDraw d, final int mouseX, final int mouseY) {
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
		d.fill(0, 0, this.width, this.height, 0x72070912);

		// Centered Obsidian Studio Workbench Panel
		d.panel(panelX, panelY, panelX + panelW, panelY + panelH, VermeilTheme.surfaceDrawer(), VermeilTheme.borderStrong());
		d.fill(panelX + 1, panelY + 1, panelX + panelW - 1, panelY + 32, VermeilTheme.surfaceSunken());
		d.fill(panelX + 1, panelY + 32, panelX + panelW - 1, panelY + 33, VermeilTheme.border());
		d.fill(searchX, panelY + 9, searchX + 3, panelY + 24, VermeilTheme.accent());
		d.scaledText("SINGLEPLAYER", searchX + 9, panelY + 10, VermeilTheme.textBright(), 1.20F, true);
		final String countStr = filteredWorlds.size() + (filteredWorlds.size() == 1 ? " world" : " worlds");
		d.text(countStr, searchX + searchW - d.textWidth(countStr), panelY + 12, VermeilTheme.textMuted(), false);

		// Search input
		d.fill(searchX, searchY, searchX + searchW, searchY + searchH, VermeilTheme.surfaceSunken());
		d.outline(searchX, searchY, searchX + searchW, searchY + searchH,
			(searchFocused || !search.isEmpty()) ? VermeilTheme.accent() : VermeilTheme.border());
		final boolean placeholder = search.isEmpty() && !searchFocused;
		d.text(
			placeholder ? "Filter worlds by name, folder, or mode..." : search,
			searchX + 8,
			searchY + (searchH - d.lineHeight()) / 2 + 1,
			placeholder ? VermeilTheme.textFaint() : VermeilTheme.textBright(),
			false
		);
		if (!search.isEmpty()) {
			d.text("x", searchX + searchW - 13, searchY + 6, VermeilTheme.textMuted(), false);
		}

		// World List
		d.enableScissor(panelX + 2, listTop, panelX + panelW - 2, listBottom);
		if (loading) {
			final String msg = "Loading worlds...";
			d.text(msg, panelX + (panelW - d.textWidth(msg)) / 2, listTop + 34, VermeilTheme.textMuted(), false);
		} else if (loadError != null) {
			d.text(d.ellipsize("Error: " + loadError, searchW - 16), searchX + 8, listTop + 26, VermeilTheme.DANGER, false);
		} else if (filteredWorlds.isEmpty()) {
			final String empty = search.isEmpty() ? "No worlds yet — click Create World to begin" : "No matching worlds";
			d.text(empty, panelX + (panelW - d.textWidth(empty)) / 2, listTop + 34, VermeilTheme.textFaint(), false);
		} else {
			for (int i = 0; i < filteredWorlds.size(); i++) {
				final LevelSummary sum = filteredWorlds.get(i);
				final int ry = listTop + i * (ROW_H + ROW_GAP) - (int) Math.round(scrollOffset);
				if (ry + ROW_H < listTop || ry > listBottom) {
					continue;
				}
				final boolean selected = sum.getLevelId().equals(selectedLevelId);
				final boolean hovered = mouseY >= listTop && mouseY <= listBottom
					&& inRect(mouseX, mouseY, searchX, ry, searchW, ROW_H);
				final int bg = selected
					? VermeilTheme.accentAlpha(26)
					: (hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel());
				final int border = selected
					? VermeilTheme.accent()
					: (hovered ? VermeilTheme.borderStrong() : VermeilTheme.border());
				d.panel(searchX, ry, searchX + searchW, ry + ROW_H, bg, border);
				if (selected) {
					d.fill(searchX, ry, searchX + 3, ry + ROW_H, VermeilTheme.accent());
				}

				// 32x32 world thumbnail
				final int ix = searchX + 8;
				final int iy = ry + 6;
				final FaviconTexture fav = worldIcons.get(sum.getLevelId());
				if (fav != null) {
					d.blitStretched(fav.textureLocation(), ix, iy, 32, 32, -1);
				} else {
					d.fill(ix, iy, ix + 32, iy + 32, VermeilTheme.surfaceSunken());
					final String init = sum.getLevelName().isEmpty() ? "W" : sum.getLevelName().substring(0, 1).toUpperCase();
					d.scaledText(init, ix + 11, iy + 10, VermeilTheme.accent(), 1.3F, false);
				}
				d.outline(ix, iy, ix + 32, iy + 32, VermeilTheme.borderStrong());

				final String dateStr = sum.getLastPlayed() > 0L
					? DATE_FMT.format(Instant.ofEpochMilli(sum.getLastPlayed()))
					: "";
				final int dateW = d.textWidth(dateStr);
				d.text(dateStr, searchX + searchW - dateW - 10, ry + 8, VermeilTheme.textFaint(), false);

				final String title = sum.getLevelName().isEmpty() ? sum.getLevelId() : sum.getLevelName();
				d.text(d.ellipsize(title, searchW - 64 - dateW), ix + 40, ry + 8, VermeilTheme.textBright(), false);
				final String meta = sum.getLevelId() + " · " + sum.getInfo().getString();
				d.text(d.ellipsize(meta, searchW - 56), ix + 40, ry + 23, VermeilTheme.textMuted(), false);
			}
		}
		d.disableScissor();

		if (maxScroll > 0.0) {
			final int[] sb = scrollbarThumbRect();
			final int trackX = panelX + panelW - 6;
			final boolean sbHov = draggingScrollbar || inRect(mouseX, mouseY, panelX + panelW - 10, listTop, 10, listBottom - listTop);
			d.fill(trackX, listTop, trackX + 4, listBottom, VermeilTheme.surfaceSunken());
			d.fill(trackX, sb[0], trackX + 4, sb[0] + sb[1],
				draggingScrollbar ? VermeilTheme.accent() : (sbHov ? VermeilTheme.textMuted() : VermeilTheme.borderStrong()));
		}

		// Action Footer Bar
		d.fill(panelX + 1, panelY + panelH - 36, panelX + panelW - 1, panelY + panelH - 1, VermeilTheme.surfaceSunken());
		d.fill(panelX + 1, panelY + panelH - 36, panelX + panelW - 1, panelY + panelH - 35, VermeilTheme.border());

		final int btnY = panelY + panelH - 30;
		final int gap = 6;
		final int playW = 104;
		final int newW = 92;
		final int subW = (searchW - playW - newW - gap * 4) / 3;
		final LevelSummary sel = getSelectedWorld();

		int bx = searchX;
		final boolean canPlay = sel != null && sel.primaryActionActive();
		d.tactileButton(bx, btnY, playW, 22, "Play World", true, canPlay && inRect(mouseX, mouseY, bx, btnY, playW, 22), canPlay);
		bx += playW + gap;
		d.tactileButton(bx, btnY, newW, 22, "+ New World", false, inRect(mouseX, mouseY, bx, btnY, newW, 22), true);
		bx += newW + gap;
		final boolean canEdit = sel != null && sel.canEdit();
		d.tactileButton(bx, btnY, subW, 22, "Edit", false, canEdit && inRect(mouseX, mouseY, bx, btnY, subW, 22), canEdit);
		bx += subW + gap;
		final boolean canDel = sel != null && sel.canDelete();
		d.tactileButton(bx, btnY, subW, 22, "Delete", false, canDel && inRect(mouseX, mouseY, bx, btnY, subW, 22), canDel);
		bx += subW + gap;
		d.tactileButton(bx, btnY, subW, 22, "Back", false, inRect(mouseX, mouseY, bx, btnY, subW, 22), true);
	}

	//? if >=26.4 {
	/*@Override
	public void extractBackground(final net.minecraft.client.gui.GuiGraphicsExtractor gfx) {
	}

	@Override
	public void extractRenderState(final net.minecraft.client.gui.GuiGraphicsExtractor gfx) {
		renderBrowser(new VermeilDraw(gfx, this.font), gfx.mouseX(), gfx.mouseY());
		super.extractRenderState(gfx);
	}
	*///?}
	//? if >=26.1 <=26.3 {
	@Override
	public void extractBackground(final net.minecraft.client.gui.GuiGraphicsExtractor gfx, final int mouseX, final int mouseY, final float delta) {
	}

	@Override
	public void extractRenderState(final net.minecraft.client.gui.GuiGraphicsExtractor gfx, final int mouseX, final int mouseY, final float delta) {
		renderBrowser(new VermeilDraw(gfx, this.font), mouseX, mouseY);
		super.extractRenderState(gfx, mouseX, mouseY, delta);
	}
	//?}

	//? if <=1.21.11 {
	/*@Override
	public void renderBackground(final net.minecraft.client.gui.GuiGraphics gfx, final int mouseX, final int mouseY, final float delta) {
	}

	@Override
	public void render(final net.minecraft.client.gui.GuiGraphics gfx, final int mouseX, final int mouseY, final float delta) {
		renderBrowser(new VermeilDraw(gfx, this.font), mouseX, mouseY);
		super.render(gfx, mouseX, mouseY, delta);
	}
	*///?}

	private static boolean inRect(final double mx, final double my, final int x, final int y, final int w, final int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}
}
