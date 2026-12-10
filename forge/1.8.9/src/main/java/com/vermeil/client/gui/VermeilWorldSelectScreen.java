package com.vermeil.client.gui;

import com.vermeil.VermeilMod;
import com.vermeil.client.VermeilSettingsStore;
import com.vermeil.client.gui.diorama.TitleDioramaRenderer;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiCreateWorld;
import net.minecraft.client.gui.GuiRenameWorld;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiYesNo;
import net.minecraft.client.gui.GuiYesNoCallback;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.storage.ISaveFormat;
import net.minecraft.world.storage.SaveFormatComparator;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * Custom Obsidian Studio Singleplayer World Browser for Minecraft 1.8.9:
 * renders over the live 3D diorama with instant search filtering, game mode / cheat tags,
 * last-played timestamps, draggable scrollbar, and direct handoff to Create/Rename/Delete.
 */
public class VermeilWorldSelectScreen extends GuiScreen implements GuiYesNoCallback {
	private static final SimpleDateFormat DATE_FMT = new SimpleDateFormat("MMM d, yyyy · HH:mm");
	private static final int ROW_H = 42;
	private static final int ROW_GAP = 5;

	private final GuiScreen parent;
	private final List<SaveFormatComparator> allWorlds = new ArrayList<SaveFormatComparator>();
	private final List<SaveFormatComparator> filteredWorlds = new ArrayList<SaveFormatComparator>();

	private String search = "";
	private boolean searchFocused;
	private String selectedFileName;
	private long lastClickMs;
	private String lastClickedFileName;
	private double scrollOffset;
	private double maxScroll;
	private boolean draggingScrollbar;
	private double scrollbarGrabOffset;

	private int panelX, panelY, panelW, panelH;
	private int searchX, searchY, searchW, searchH = 20;
	private int listTop, listBottom;

	public VermeilWorldSelectScreen(final GuiScreen parent) {
		this.parent = parent != null ? parent : new VermeilTitleScreen();
	}

	@Override
	public void initGui() {
		Keyboard.enableRepeatEvents(true);
		panelW = Math.max(380, Math.min(540, this.width - 44));
		panelH = Math.max(220, this.height - 38);
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;

		searchX = panelX + 14;
		searchY = panelY + 36;
		searchW = panelW - 28;
		listTop = searchY + searchH + 8;
		listBottom = panelY + panelH - 36;

		reloadWorlds();
	}

	@Override
	public void onGuiClosed() {
		Keyboard.enableRepeatEvents(false);
	}

	private void reloadWorlds() {
		allWorlds.clear();
		if (this.mc == null) {
			return;
		}
		try {
			ISaveFormat fmt = this.mc.getSaveLoader();
			List<SaveFormatComparator> list = fmt.getSaveList();
			if (list != null) {
				allWorlds.addAll(list);
				Collections.sort(allWorlds);
			}
		} catch (Exception e) {
			VermeilMod.LOGGER.error("Failed to list 1.8.9 saves", e);
		}
		applyFilter();
	}

	private void applyFilter() {
		filteredWorlds.clear();
		String q = search.trim().toLowerCase();
		for (SaveFormatComparator w : allWorlds) {
			String dn = w.getDisplayName() != null ? w.getDisplayName().toLowerCase() : "";
			String fn = w.getFileName() != null ? w.getFileName().toLowerCase() : "";
			if (q.isEmpty() || dn.contains(q) || fn.contains(q)) {
				filteredWorlds.add(w);
			}
		}
		boolean found = false;
		for (SaveFormatComparator w : filteredWorlds) {
			if (w.getFileName().equals(selectedFileName)) {
				found = true;
				break;
			}
		}
		if (!found) {
			selectedFileName = filteredWorlds.isEmpty() ? null : filteredWorlds.get(0).getFileName();
		}
		int contentH = filteredWorlds.size() * (ROW_H + ROW_GAP);
		int viewH = Math.max(1, listBottom - listTop);
		maxScroll = Math.max(0.0, contentH - viewH);
		scrollOffset = Math.max(0.0, Math.min(maxScroll, scrollOffset));
	}

	private SaveFormatComparator getSelected() {
		if (selectedFileName == null) return null;
		for (SaveFormatComparator w : filteredWorlds) {
			if (selectedFileName.equals(w.getFileName())) return w;
		}
		return null;
	}

	private void playClick() {
		if (this.mc != null) {
			this.mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1.0F));
		}
	}

	private void launchWorld(final SaveFormatComparator w) {
		if (this.mc == null || w == null) return;
		this.mc.displayGuiScreen(null);
		if (this.mc.getSaveLoader().canLoadWorld(w.getFileName())) {
			String display = (w.getDisplayName() != null && !w.getDisplayName().isEmpty()) ? w.getDisplayName() : w.getFileName();
			this.mc.launchIntegratedServer(w.getFileName(), display, null);
		}
	}

	private int[] scrollbarThumbRect() {
		int trackH = Math.max(1, listBottom - listTop);
		int totalH = (int) Math.ceil(trackH + maxScroll);
		int thumbH = Math.max(24, (int) Math.round(trackH * (trackH / (double) Math.max(1, totalH))));
		int travel = Math.max(1, trackH - thumbH);
		int thumbY = listTop + (int) Math.round((scrollOffset / Math.max(1.0, maxScroll)) * travel);
		return new int[] {thumbY, thumbH};
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0 && maxScroll > 0.0) {
			scrollOffset = Math.max(0.0, Math.min(maxScroll, scrollOffset - (wheel > 0 ? 28.0 : -28.0)));
		}
	}

	@Override
	protected void mouseClicked(final int mx, final int my, final int button) throws IOException {
		super.mouseClicked(mx, my, button);
		if (button != 0) return;

		// Search box
		if (inRect(mx, my, searchX, searchY, searchW, searchH)) {
			if (!search.isEmpty() && mx >= searchX + searchW - 16) {
				search = "";
				scrollOffset = 0.0;
				applyFilter();
				playClick();
			} else {
				searchFocused = true;
			}
			return;
		}
		searchFocused = false;

		// Scrollbar
		if (maxScroll > 0.0 && inRect(mx, my, panelX + panelW - 10, listTop, 10, listBottom - listTop)) {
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

		// World list rows
		if (inRect(mx, my, searchX, listTop, searchW, listBottom - listTop)) {
			for (int i = 0; i < filteredWorlds.size(); i++) {
				int ry = listTop + i * (ROW_H + ROW_GAP) - (int) Math.round(scrollOffset);
				if (ry + ROW_H < listTop || ry > listBottom) continue;
				if (inRect(mx, my, searchX, ry, searchW, ROW_H)) {
					SaveFormatComparator w = filteredWorlds.get(i);
					long now = System.currentTimeMillis();
					boolean dbl = w.getFileName().equals(lastClickedFileName) && (now - lastClickMs) < 350L;
					selectedFileName = w.getFileName();
					lastClickedFileName = w.getFileName();
					lastClickMs = now;
					playClick();
					if (dbl) {
						launchWorld(w);
					}
					return;
				}
			}
		}

		// Footer buttons
		int btnY = panelY + panelH - 28;
		int gap = 6;
		int playW = 104, newW = 92;
		int subW = (searchW - playW - newW - gap * 4) / 3;
		int bx = searchX;
		SaveFormatComparator sel = getSelected();

		if (inRect(mx, my, bx, btnY, playW, 20) && sel != null) {
			playClick();
			launchWorld(sel);
			return;
		}
		bx += playW + gap;
		if (inRect(mx, my, bx, btnY, newW, 20)) {
			playClick();
			this.mc.displayGuiScreen(new GuiCreateWorld(this));
			return;
		}
		bx += newW + gap;
		if (inRect(mx, my, bx, btnY, subW, 20) && sel != null) {
			playClick();
			this.mc.displayGuiScreen(new GuiRenameWorld(this, sel.getFileName()));
			return;
		}
		bx += subW + gap;
		if (inRect(mx, my, bx, btnY, subW, 20) && sel != null) {
			playClick();
			String name = sel.getDisplayName() != null ? sel.getDisplayName() : sel.getFileName();
			this.mc.displayGuiScreen(new GuiYesNo(this, "Are you sure you want to delete this world?", "'" + name + "' will be lost forever!", 1));
			return;
		}
		bx += subW + gap;
		if (inRect(mx, my, bx, btnY, subW, 20)) {
			playClick();
			this.mc.displayGuiScreen(parent);
		}
	}

	@Override
	public void confirmClicked(final boolean result, final int id) {
		if (id == 1 && result) {
			SaveFormatComparator sel = getSelected();
			if (sel != null && this.mc != null) {
				ISaveFormat fmt = this.mc.getSaveLoader();
				fmt.flushCache();
				fmt.deleteWorldDirectory(sel.getFileName());
			}
		}
		this.mc.displayGuiScreen(this);
	}

	@Override
	protected void mouseClickMove(final int mx, final int my, final int btn, final long elapsed) {
		if (draggingScrollbar && maxScroll > 0.0) {
			updateScrollFromMouse(my);
		}
	}

	@Override
	protected void mouseReleased(final int mx, final int my, final int state) {
		super.mouseReleased(mx, my, state);
		draggingScrollbar = false;
	}

	private void updateScrollFromMouse(final int my) {
		int[] sb = scrollbarThumbRect();
		int travel = Math.max(1, (listBottom - listTop) - sb[1]);
		double ratio = (my - scrollbarGrabOffset - listTop) / (double) travel;
		scrollOffset = Math.max(0.0, Math.min(maxScroll, ratio * maxScroll));
	}

	@Override
	protected void keyTyped(final char typedChar, final int keyCode) throws IOException {
		if (keyCode == Keyboard.KEY_ESCAPE) {
			if (!search.isEmpty()) {
				search = "";
				scrollOffset = 0.0;
				applyFilter();
				return;
			}
			this.mc.displayGuiScreen(parent);
			return;
		}
		if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
			SaveFormatComparator sel = getSelected();
			if (sel != null) {
				playClick();
				launchWorld(sel);
			}
			return;
		}
		if (keyCode == Keyboard.KEY_BACK) {
			if (!search.isEmpty()) {
				search = search.substring(0, search.length() - 1);
				scrollOffset = 0.0;
				applyFilter();
			}
			return;
		}
		if (typedChar >= 32 && typedChar < 127 && search.length() < 36) {
			searchFocused = true;
			search += typedChar;
			scrollOffset = 0.0;
			applyFilter();
		}
	}

	@Override
	public void drawScreen(final int mouseX, final int mouseY, final float partialTicks) {
		String sceneId = VermeilSettingsStore.getTitleScene();
		if (TitleDioramaRenderer.isDioramaScene(sceneId)) {
			float normX = ((mouseX / (float) Math.max(1, this.width)) - 0.5F) * 2.0F;
			float normY = ((mouseY / (float) Math.max(1, this.height)) - 0.5F) * 2.0F;
			TitleDioramaRenderer.render(mc, sceneId, normX, normY, false, VermeilSettingsStore.isMenuEmbersEnabled());
		} else if (parent instanceof VermeilTitleScreen) {
			((VermeilTitleScreen) parent).renderBackdrop(mouseX, mouseY, partialTicks, false);
		} else {
			this.drawDefaultBackground();
		}

		VermeilDraw d = new VermeilDraw(mc, fontRendererObj);
		d.fill(0, 0, this.width, this.height, 0x52080A12);

		// Main modal panel
		d.fill(panelX, panelY, panelX + panelW, panelY + panelH, VermeilTheme.surfaceDrawer());
		d.outline(panelX, panelY, panelX + panelW, panelY + panelH, VermeilTheme.borderStrong());

		// Header
		d.fill(panelX + 14, panelY + 11, panelX + 16, panelY + 26, VermeilTheme.accent());
		d.text("SINGLEPLAYER", panelX + 22, panelY + 11, VermeilTheme.textBright(), true);
		String cnt = filteredWorlds.size() + " world" + (filteredWorlds.size() == 1 ? "" : "s");
		d.text(cnt, panelX + panelW - d.textWidth(cnt) - 14, panelY + 13, VermeilTheme.textMuted(), false);

		// Search
		d.fill(searchX, searchY, searchX + searchW, searchY + searchH, VermeilTheme.surfaceSunken());
		d.outline(searchX, searchY, searchX + searchW, searchY + searchH,
			(searchFocused || !search.isEmpty()) ? VermeilTheme.accent() : VermeilTheme.border());
		String shown = (search.isEmpty() && !searchFocused) ? "Search worlds..." : search;
		d.text(d.ellipsize(shown, searchW - 22), searchX + 8, searchY + 6,
			(search.isEmpty() && !searchFocused) ? VermeilTheme.textFaint() : VermeilTheme.textBright(), false);
		if (searchFocused && (System.currentTimeMillis() / 500L) % 2L == 0L) {
			int cx = searchX + 8 + d.textWidth(search);
			if (cx < searchX + searchW - 14) d.fill(cx, searchY + 5, cx + 1, searchY + searchH - 5, VermeilTheme.textBright());
		}
		if (!search.isEmpty()) {
			d.text("x", searchX + searchW - 12, searchY + 6, VermeilTheme.textMuted(), false);
		}

		// World List
		d.enableScissor(searchX - 1, listTop, searchX + searchW + 1, listBottom);
		if (filteredWorlds.isEmpty()) {
			String empty = allWorlds.isEmpty() ? "No worlds yet — click + New World to begin." : "No worlds match \"" + search + "\".";
			d.text(empty, searchX + (searchW - d.textWidth(empty)) / 2, listTop + 32, VermeilTheme.textMuted(), false);
		} else {
			for (int i = 0; i < filteredWorlds.size(); i++) {
				int ry = listTop + i * (ROW_H + ROW_GAP) - (int) Math.round(scrollOffset);
				if (ry + ROW_H < listTop || ry > listBottom) continue;
				SaveFormatComparator w = filteredWorlds.get(i);
				boolean sel = w.getFileName().equals(selectedFileName);
				boolean hov = inRect(mouseX, mouseY, searchX, ry, searchW, ROW_H);
				d.fill(searchX, ry, searchX + searchW, ry + ROW_H, sel ? VermeilTheme.surfaceRaised() : (hov ? VermeilTheme.surfacePanel() : VermeilTheme.surfaceSunken()));
				d.outline(searchX, ry, searchX + searchW, ry + ROW_H, sel ? VermeilTheme.accent() : (hov ? VermeilTheme.borderStrong() : VermeilTheme.border()));
				if (sel) d.fill(searchX, ry + 1, searchX + 3, ry + ROW_H - 1, VermeilTheme.accent());

				// Monogram badge (1.8.9 predates world icon.png)
				int ix = searchX + 8, iy = ry + 7;
				d.fill(ix, iy, ix + 28, iy + 28, VermeilTheme.surfacePanel());
				d.outline(ix, iy, ix + 28, iy + 28, VermeilTheme.border());
				String title = (w.getDisplayName() != null && !w.getDisplayName().isEmpty()) ? w.getDisplayName() : w.getFileName();
				String initial = title.substring(0, 1).toUpperCase();
				d.scaledText(initial, ix + 10, iy + 8, VermeilTheme.accent(), 1.35F, false);

				String dateStr = w.getLastTimePlayed() > 0L ? DATE_FMT.format(new Date(w.getLastTimePlayed())) : "";
				int dateW = d.textWidth(dateStr);
				d.text(dateStr, searchX + searchW - dateW - 10, ry + 8, VermeilTheme.textFaint(), false);

				d.text(d.ellipsize(title, searchW - 60 - dateW), ix + 36, ry + 8, VermeilTheme.textBright(), false);
				String mode = w.isHardcoreModeEnabled() ? "Hardcore" : (w.getEnumGameType() != null ? w.getEnumGameType().getName() : "Survival");
				String meta = w.getFileName() + " · " + Character.toUpperCase(mode.charAt(0)) + mode.substring(1) + (w.getCheatsEnabled() ? " · Cheats" : "");
				d.text(d.ellipsize(meta, searchW - 52), ix + 36, ry + 23, VermeilTheme.textMuted(), false);
			}
		}
		d.disableScissor();

		if (maxScroll > 0.0) {
			int[] sb = scrollbarThumbRect();
			int trackX = panelX + panelW - 7;
			boolean sbHov = draggingScrollbar || inRect(mouseX, mouseY, panelX + panelW - 10, listTop, 10, listBottom - listTop);
			d.fill(trackX, listTop, trackX + 4, listBottom, VermeilTheme.surfaceSunken());
			d.fill(trackX, sb[0], trackX + 4, sb[0] + sb[1],
				draggingScrollbar ? VermeilTheme.accent() : (sbHov ? VermeilTheme.textMuted() : VermeilTheme.borderStrong()));
		}

		// Footer
		d.fill(panelX + 1, panelY + panelH - 34, panelX + panelW - 1, panelY + panelH - 1, VermeilTheme.surfaceSunken());
		d.fill(panelX + 1, panelY + panelH - 34, panelX + panelW - 1, panelY + panelH - 33, VermeilTheme.border());

		int btnY = panelY + panelH - 28;
		int gap = 6;
		int playW = 104, newW = 92;
		int subW = (searchW - playW - newW - gap * 4) / 3;
		SaveFormatComparator sel = getSelected();
		boolean hasSel = sel != null;
		int bx = searchX;
		d.tactileButton(bx, btnY, playW, 20, "Play World", true, hasSel && inRect(mouseX, mouseY, bx, btnY, playW, 20), hasSel);
		bx += playW + gap;
		d.tactileButton(bx, btnY, newW, 20, "+ New World", false, inRect(mouseX, mouseY, bx, btnY, newW, 20), true);
		bx += newW + gap;
		d.tactileButton(bx, btnY, subW, 20, "Rename", false, hasSel && inRect(mouseX, mouseY, bx, btnY, subW, 20), hasSel);
		bx += subW + gap;
		d.tactileButton(bx, btnY, subW, 20, "Delete", false, hasSel && inRect(mouseX, mouseY, bx, btnY, subW, 20), hasSel);
		bx += subW + gap;
		d.tactileButton(bx, btnY, subW, 20, "Back", false, inRect(mouseX, mouseY, bx, btnY, subW, 20), true);
	}

	private static boolean inRect(final int mx, final int my, final int x, final int y, final int w, final int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}
}
