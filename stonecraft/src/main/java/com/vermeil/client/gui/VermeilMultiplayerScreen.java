package com.vermeil.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.vermeil.VermeilMod;
import com.vermeil.client.VermeilSettingsStore;
import com.vermeil.client.gui.diorama.TitleDioramaRenderer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.server.LanServer;
import net.minecraft.client.server.LanServerDetection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;

/**
 * Custom Obsidian Studio Multiplayer Server Browser:
 * renders over the live 3D diorama with instant search filtering, live asynchronous server pinging,
 * 64x64 server icons, player count &amp; latency telemetry, LAN world auto-discovery, and direct
 * handoff to vanilla's {@code ConnectScreen}, {@code DirectJoinServerScreen}, and {@code ManageServerScreen}.
 */
public class VermeilMultiplayerScreen extends Screen {
	private static final int ROW_H = 44;
	private static final int ROW_GAP = 5;

	private static final class EntryItem {
		final ServerData server;
		final LanServer lan;

		EntryItem(final ServerData server, final LanServer lan) {
			this.server = server;
			this.lan = lan;
		}

		String name() {
			return lan != null ? ("LAN · " + lan.getMotd()) : server.name;
		}

		String ip() {
			return lan != null ? lan.getAddress() : server.ip;
		}

		boolean isSavedServer() {
			return server != null && lan == null;
		}
	}

	private final Screen parent;
	private final ServerStatusPinger pinger = new ServerStatusPinger();
	private final List<LanServer> lanServers = new ArrayList<>();
	private final List<EntryItem> visibleEntries = new ArrayList<>();
	private final Map<String, FaviconTexture> serverIcons = new HashMap<>();
	private final Map<String, byte[]> uploadedIconBytes = new HashMap<>();

	private ServerList serverList;
	private LanServerDetection.LanServerList lanList;
	private LanServerDetection.LanServerDetector lanDetector;

	private String search = "";
	private boolean searchFocused;
	private int selectedIdx = -1;
	private ServerData pendingServer;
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

	public VermeilMultiplayerScreen(final Screen parent) {
		super(Component.translatable("multiplayer.title"));
		this.parent = parent != null ? parent : new VermeilTitleScreen();
	}

	@Override
	protected void init() {
		panelW = Math.max(400, Math.min(560, this.width - 44));
		panelH = Math.max(224, this.height - 40);
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;

		searchX = panelX + 14;
		searchY = panelY + 38;
		searchW = panelW - 28;

		listTop = searchY + searchH + 8;
		listBottom = panelY + panelH - 38;

		if (serverList == null && this.minecraft != null) {
			loadAndPingServers();
			startLanDiscovery();
		} else {
			rebuildVisibleEntries();
		}
		VermeilScreens.setTextInputActive(this.minecraft, this, true, searchX, searchY, searchX + searchW, searchY + searchH);
	}

	private void loadAndPingServers() {
		if (this.minecraft == null) {
			return;
		}
		pinger.removeAll();
		serverList = new ServerList(this.minecraft);
		serverList.load();
		rebuildVisibleEntries();
		pingAllSavedServers();
	}

	private void pingAllSavedServers() {
		if (this.minecraft == null || serverList == null) {
			return;
		}
		pinger.removeAll();
		final EventLoopGroupHolder loop = EventLoopGroupHolder.remote(this.minecraft.options.useNativeTransport());
		for (int i = 0; i < serverList.size(); i++) {
			final ServerData sd = serverList.get(i);
			sd.motd = Component.literal("Pinging...");
			sd.ping = -1L;
			Util.ioPool().execute(() -> {
				try {
					pinger.pingServer(sd, () -> this.minecraft.execute(serverList::save), () -> {}, loop);
				} catch (Exception e) {
					sd.ping = -1L;
					sd.motd = Component.literal("Cannot resolve hostname");
				}
			});
		}
	}

	private void startLanDiscovery() {
		stopLanDiscovery();
		try {
			lanList = new LanServerDetection.LanServerList();
			lanDetector = new LanServerDetection.LanServerDetector(lanList);
			lanDetector.start();
		} catch (Exception e) {
			VermeilMod.LOGGER.warn("Unable to start LAN server discovery", e);
		}
	}

	private void stopLanDiscovery() {
		if (lanDetector != null) {
			lanDetector.interrupt();
			lanDetector = null;
		}
		lanList = null;
	}

	@Override
	public void tick() {
		super.tick();
		if (lanList != null) {
			final List<LanServer> dirty = lanList.takeDirtyServers();
			if (dirty != null) {
				lanServers.clear();
				lanServers.addAll(dirty);
				rebuildVisibleEntries();
			}
		}
		pinger.tick();
		syncServerFavicons();
	}

	private void syncServerFavicons() {
		if (this.minecraft == null || serverList == null) {
			return;
		}
		for (int i = 0; i < serverList.size(); i++) {
			final ServerData sd = serverList.get(i);
			final byte[] bytes = sd.getIconBytes();
			if (bytes == null || bytes == uploadedIconBytes.get(sd.ip)) {
				continue;
			}
			uploadedIconBytes.put(sd.ip, bytes);
			try {
				final NativeImage img = NativeImage.read(bytes);
				if (img.getWidth() == 64 && img.getHeight() == 64) {
					FaviconTexture fav = serverIcons.get(sd.ip);
					if (fav == null) {
						fav = FaviconTexture.forServer(this.minecraft.getTextureManager(), sd.ip);
						serverIcons.put(sd.ip, fav);
					}
					fav.upload(img);
				} else {
					img.close();
				}
			} catch (Exception ignored) {
			}
		}
	}

	private void closeFavicons() {
		for (FaviconTexture fav : serverIcons.values()) {
			try {
				fav.close();
			} catch (Exception ignored) {
			}
		}
		serverIcons.clear();
		uploadedIconBytes.clear();
	}

	@Override
	public void removed() {
		VermeilScreens.setTextInputActive(this.minecraft, this, false, 0, 0, 0, 0);
		pinger.removeAll();
		stopLanDiscovery();
		closeFavicons();
		super.removed();
	}

	//? if >=26.3 {
	@Override
	public boolean isInputCaptured() {
		return searchFocused || !search.isEmpty();
	}
	//?}

	private void rebuildVisibleEntries() {
		visibleEntries.clear();
		final String q = search.trim().toLowerCase();
		if (serverList != null) {
			for (int i = 0; i < serverList.size(); i++) {
				final ServerData sd = serverList.get(i);
				final String motd = sd.motd != null ? sd.motd.getString().toLowerCase() : "";
				if (q.isEmpty() || sd.name.toLowerCase().contains(q) || sd.ip.toLowerCase().contains(q) || motd.contains(q)) {
					visibleEntries.add(new EntryItem(sd, null));
				}
			}
		}
		for (LanServer lan : lanServers) {
			if (q.isEmpty() || lan.getMotd().toLowerCase().contains(q) || lan.getAddress().toLowerCase().contains(q)) {
				visibleEntries.add(new EntryItem(null, lan));
			}
		}
		if (visibleEntries.isEmpty()) {
			selectedIdx = -1;
		} else if (selectedIdx < 0 || selectedIdx >= visibleEntries.size()) {
			selectedIdx = 0;
		}
		final int contentH = visibleEntries.size() * (ROW_H + ROW_GAP);
		final int viewH = Math.max(1, listBottom - listTop);
		maxScroll = Math.max(0.0, contentH - viewH);
		scrollOffset = Math.max(0.0, Math.min(maxScroll, scrollOffset));
	}

	private EntryItem getSelectedEntry() {
		return (selectedIdx >= 0 && selectedIdx < visibleEntries.size()) ? visibleEntries.get(selectedIdx) : null;
	}

	private void playClick() {
		VermeilDraw.playClickSound(this.minecraft);
	}

	private void joinEntry(final EntryItem item) {
		if (this.minecraft == null || item == null) {
			return;
		}
		final ServerData data = item.server != null
			? item.server
			: new ServerData(item.lan.getMotd(), item.lan.getAddress(), ServerData.Type.LAN);
		ConnectScreen.startConnecting(
			this,
			this.minecraft,
			ServerAddress.parseString(data.ip),
			data,
			false,
			null
		);
	}

	private void openDirectConnect() {
		if (this.minecraft == null) {
			return;
		}
		pendingServer = new ServerData("Minecraft Server", this.minecraft.options.lastMpIp != null ? this.minecraft.options.lastMpIp : "", ServerData.Type.OTHER);
		VermeilScreens.openVanilla(
			this.minecraft,
			new DirectJoinServerScreen(this, accepted -> {
				if (accepted && pendingServer != null) {
					this.minecraft.options.lastMpIp = pendingServer.ip;
					this.minecraft.options.save();
					ConnectScreen.startConnecting(
						this, this.minecraft, ServerAddress.parseString(pendingServer.ip), pendingServer, true, null
					);
				} else {
					VermeilScreens.open(this.minecraft, this);
				}
			}, pendingServer)
		);
	}

	private void openAddServer() {
		if (this.minecraft == null || serverList == null) {
			return;
		}
		pendingServer = new ServerData("Minecraft Server", "", ServerData.Type.OTHER);
		VermeilScreens.openVanilla(
			this.minecraft,
			new ManageServerScreen(
				this,
				Component.translatable("manageServer.add.title"),
				accepted -> {
					if (accepted && pendingServer != null) {
						serverList.add(pendingServer, false);
						serverList.save();
						rebuildVisibleEntries();
						pingAllSavedServers();
					}
					VermeilScreens.open(this.minecraft, this);
				},
				pendingServer
			)
		);
	}

	private void openEditSelected() {
		final EntryItem sel = getSelectedEntry();
		if (this.minecraft == null || serverList == null || sel == null || !sel.isSavedServer()) {
			return;
		}
		final ServerData target = sel.server;
		pendingServer = new ServerData(target.name, target.ip, ServerData.Type.OTHER);
		pendingServer.copyFrom(target);
		VermeilScreens.openVanilla(
			this.minecraft,
			new ManageServerScreen(
				this,
				Component.translatable("manageServer.edit.title"),
				accepted -> {
					if (accepted && pendingServer != null) {
						target.name = pendingServer.name;
						target.ip = pendingServer.ip;
						target.copyFrom(pendingServer);
						serverList.save();
						rebuildVisibleEntries();
						pingAllSavedServers();
					}
					VermeilScreens.open(this.minecraft, this);
				},
				pendingServer
			)
		);
	}

	private void deleteSelected() {
		final EntryItem sel = getSelectedEntry();
		if (this.minecraft == null || serverList == null || sel == null || !sel.isSavedServer()) {
			return;
		}
		final ServerData target = sel.server;
		VermeilScreens.openVanilla(
			this.minecraft,
			new ConfirmScreen(
				confirmed -> {
					if (confirmed) {
						serverList.remove(target);
						serverList.save();
						rebuildVisibleEntries();
					}
					VermeilScreens.open(this.minecraft, this);
				},
				Component.translatable("selectServer.deleteQuestion"),
				Component.translatable("selectServer.deleteWarning", target.name),
				Component.translatable("selectServer.deleteButton"),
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

			// Refresh pill in top-right of header
			final int refW = 54;
			final int refX = searchX + searchW - refW;
			if (inRect(mx, my, refX, panelY + 7, refW, 19)) {
				playClick();
				loadAndPingServers();
				return true;
			}

			// Search bar
			if (inRect(mx, my, searchX, searchY, searchW, searchH)) {
				if (!search.isEmpty() && mx >= searchX + searchW - 20) {
					search = "";
					rebuildVisibleEntries();
					playClick();
				}
				searchFocused = true;
				VermeilScreens.setTextInputActive(this.minecraft, this, true, searchX, searchY, searchX + searchW, searchY + searchH);
				return true;
			}
			searchFocused = false;

			// Server rows
			if (my >= listTop && my <= listBottom && mx >= searchX && mx <= searchX + searchW) {
				for (int i = 0; i < visibleEntries.size(); i++) {
					final int ry = listTop + i * (ROW_H + ROW_GAP) - (int) Math.round(scrollOffset);
					if (inRect(mx, my, searchX, ry, searchW, ROW_H)) {
						final boolean alreadySelected = (i == selectedIdx);
						selectedIdx = i;
						playClick();
						if (doubled && alreadySelected) {
							joinEntry(visibleEntries.get(i));
						}
						return true;
					}
				}
			}

			// Footer action buttons: [Join Server] [Direct] [+ Add] [Edit] [Delete] [Back]
			final int btnY = panelY + panelH - 30;
			final int gap = 5;
			final int joinW = 88;
			final int subW = (searchW - joinW - gap * 5) / 5;
			final EntryItem sel = getSelectedEntry();
			final boolean hasSel = sel != null;
			final boolean isSaved = sel != null && sel.isSavedServer();

			int bx = searchX;
			if (inRect(mx, my, bx, btnY, joinW, 22) && hasSel) {
				playClick();
				joinEntry(sel);
				return true;
			}
			bx += joinW + gap;
			if (inRect(mx, my, bx, btnY, subW, 22)) {
				playClick();
				openDirectConnect();
				return true;
			}
			bx += subW + gap;
			if (inRect(mx, my, bx, btnY, subW, 22)) {
				playClick();
				openAddServer();
				return true;
			}
			bx += subW + gap;
			if (inRect(mx, my, bx, btnY, subW, 22) && isSaved) {
				playClick();
				openEditSelected();
				return true;
			}
			bx += subW + gap;
			if (inRect(mx, my, bx, btnY, subW, 22) && isSaved) {
				playClick();
				deleteSelected();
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
				rebuildVisibleEntries();
			} else {
				onClose();
			}
			return true;
		}
		if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
			final EntryItem sel = getSelectedEntry();
			if (sel != null) {
				playClick();
				joinEntry(sel);
				return true;
			}
		}
		if (key == InputConstants.KEY_F5) {
			playClick();
			loadAndPingServers();
			return true;
		}
		if (key == InputConstants.KEY_BACKSPACE && (searchFocused || !search.isEmpty())) {
			searchFocused = true;
			if (!search.isEmpty()) {
				search = search.substring(0, search.length() - 1);
				rebuildVisibleEntries();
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
			rebuildVisibleEntries();
			return true;
		}
		return super.charTyped(event);
	}

	private static String stripFormattingCodes(final String raw) {
		if (raw == null || raw.isEmpty()) {
			return "";
		}
		final StringBuilder sb = new StringBuilder(raw.length());
		for (int i = 0; i < raw.length(); i++) {
			final char c = raw.charAt(i);
			if (c == '§' && i + 1 < raw.length()) {
				i++;
				continue;
			}
			if (c == '\n' || c == '\r') {
				sb.append(" · ");
				continue;
			}
			sb.append(c);
		}
		return sb.toString().trim();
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

		d.panel(panelX, panelY, panelX + panelW, panelY + panelH, VermeilTheme.surfaceDrawer(), VermeilTheme.borderStrong());
		d.fill(panelX + 1, panelY + 1, panelX + panelW - 1, panelY + 32, VermeilTheme.surfaceSunken());
		d.fill(panelX + 1, panelY + 32, panelX + panelW - 1, panelY + 33, VermeilTheme.border());
		d.fill(searchX, panelY + 9, searchX + 3, panelY + 24, VermeilTheme.accent());
		d.scaledText("MULTIPLAYER", searchX + 9, panelY + 10, VermeilTheme.textBright(), 1.20F, true);

		final int refW = 54;
		final int refX = searchX + searchW - refW;
		d.tactileButton(refX, panelY + 7, refW, 19, "Refresh", false, inRect(mouseX, mouseY, refX, panelY + 7, refW, 19), true);

		// Search input
		d.fill(searchX, searchY, searchX + searchW, searchY + searchH, VermeilTheme.surfaceSunken());
		d.outline(searchX, searchY, searchX + searchW, searchY + searchH,
			(searchFocused || !search.isEmpty()) ? VermeilTheme.accent() : VermeilTheme.border());
		final boolean placeholder = search.isEmpty() && !searchFocused;
		d.text(
			placeholder ? "Filter servers or LAN games..." : search,
			searchX + 8,
			searchY + (searchH - d.lineHeight()) / 2 + 1,
			placeholder ? VermeilTheme.textFaint() : VermeilTheme.textBright(),
			false
		);
		if (!search.isEmpty()) {
			d.text("x", searchX + searchW - 13, searchY + 6, VermeilTheme.textMuted(), false);
		}

		// Server List
		d.enableScissor(panelX + 2, listTop, panelX + panelW - 2, listBottom);
		if (visibleEntries.isEmpty()) {
			final String empty = search.isEmpty()
				? "No servers added yet — click + Add or Direct Connect"
				: "No matching servers";
			d.text(empty, panelX + (panelW - d.textWidth(empty)) / 2, listTop + 34, VermeilTheme.textFaint(), false);
		} else {
			for (int i = 0; i < visibleEntries.size(); i++) {
				final EntryItem item = visibleEntries.get(i);
				final int ry = listTop + i * (ROW_H + ROW_GAP) - (int) Math.round(scrollOffset);
				if (ry + ROW_H < listTop || ry > listBottom) {
					continue;
				}
				final boolean selected = (i == selectedIdx);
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

				final int ix = searchX + 8;
				final int iy = ry + 6;
				final FaviconTexture fav = item.server != null ? serverIcons.get(item.server.ip) : null;
				if (fav != null) {
					d.blitStretched(fav.textureLocation(), ix, iy, 32, 32, -1);
				} else {
					d.fill(ix, iy, ix + 32, iy + 32, VermeilTheme.surfaceSunken());
					final String init = item.name().isEmpty() ? "S" : item.name().substring(0, 1).toUpperCase();
					d.scaledText(init, ix + 11, iy + 10, VermeilTheme.accent(), 1.3F, false);
				}
				d.outline(ix, iy, ix + 32, iy + 32, VermeilTheme.borderStrong());

				String rightStat = "LAN";
				int pingColor = VermeilTheme.SUCCESS;
				String subLine = item.ip();
				if (item.server != null) {
					final ServerData sd = item.server;
					final String players = sd.status != null && !sd.status.getString().isEmpty()
						? stripFormattingCodes(sd.status.getString())
						: "";
					final String pingStr = sd.ping >= 0L ? (sd.ping + " ms") : "...";
					rightStat = players.isEmpty() ? pingStr : (players + " · " + pingStr);
					pingColor = sd.ping < 0L ? VermeilTheme.textFaint() : (sd.ping < 90L ? VermeilTheme.SUCCESS : 0xFFE6B450);
					final String motd = sd.motd != null ? stripFormattingCodes(sd.motd.getString()) : "";
					subLine = motd.isEmpty() ? sd.ip : (motd + "  (" + sd.ip + ")");
				}

				final int statW = d.textWidth(rightStat);
				d.text(rightStat, searchX + searchW - statW - 10, ry + 8, pingColor, false);
				d.text(d.ellipsize(item.name(), searchW - 64 - statW), ix + 40, ry + 8, VermeilTheme.textBright(), false);
				d.text(d.ellipsize(subLine, searchW - 56), ix + 40, ry + 23, VermeilTheme.textMuted(), false);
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
		final int gap = 5;
		final int joinW = 88;
		final int subW = (searchW - joinW - gap * 5) / 5;
		final EntryItem sel = getSelectedEntry();
		final boolean hasSel = sel != null;
		final boolean isSaved = sel != null && sel.isSavedServer();

		int bx = searchX;
		d.tactileButton(bx, btnY, joinW, 22, "Join Server", true, hasSel && inRect(mouseX, mouseY, bx, btnY, joinW, 22), hasSel);
		bx += joinW + gap;
		d.tactileButton(bx, btnY, subW, 22, "Direct", false, inRect(mouseX, mouseY, bx, btnY, subW, 22), true);
		bx += subW + gap;
		d.tactileButton(bx, btnY, subW, 22, "+ Add", false, inRect(mouseX, mouseY, bx, btnY, subW, 22), true);
		bx += subW + gap;
		d.tactileButton(bx, btnY, subW, 22, "Edit", false, isSaved && inRect(mouseX, mouseY, bx, btnY, subW, 22), isSaved);
		bx += subW + gap;
		d.tactileButton(bx, btnY, subW, 22, "Delete", false, isSaved && inRect(mouseX, mouseY, bx, btnY, subW, 22), isSaved);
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
