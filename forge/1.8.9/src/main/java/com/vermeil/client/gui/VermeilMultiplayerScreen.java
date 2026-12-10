package com.vermeil.client.gui;

import com.vermeil.VermeilMod;
import com.vermeil.client.VermeilSettingsStore;
import com.vermeil.client.gui.diorama.TitleDioramaRenderer;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import javax.imageio.ImageIO;
import javax.xml.bind.DatatypeConverter;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenAddServer;
import net.minecraft.client.gui.GuiScreenServerList;
import net.minecraft.client.gui.GuiYesNo;
import net.minecraft.client.gui.GuiYesNoCallback;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.network.LanServerDetector;
import net.minecraft.client.network.OldServerPinger;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * Custom Obsidian Studio Multiplayer Server Browser for Minecraft 1.8.9:
 * renders over the live 3D diorama with instant search, async server pinging, Base64 64x64
 * server favicons, player count &amp; latency telemetry, LAN discovery, and draggable scrollbar.
 */
public class VermeilMultiplayerScreen extends GuiScreen implements GuiYesNoCallback {
	private static final int ROW_H = 44;
	private static final int ROW_GAP = 5;

	private static final ExecutorService PING_POOL = Executors.newFixedThreadPool(4, new ThreadFactory() {
		@Override
		public Thread newThread(final Runnable r) {
			Thread t = new Thread(r, "Vermeil-Server-Ping");
			t.setDaemon(true);
			return t;
		}
	});

	private static final class EntryItem {
		final ServerData server;
		final LanServerDetector.LanServer lan;

		EntryItem(final ServerData server, final LanServerDetector.LanServer lan) {
			this.server = server;
			this.lan = lan;
		}

		String name() { return lan != null ? ("LAN · " + lan.getServerMotd()) : server.serverName; }
		String ip() { return lan != null ? lan.getServerIpPort() : server.serverIP; }
		boolean isSaved() { return server != null && lan == null; }
	}

	private final GuiScreen parent;
	private final OldServerPinger pinger = new OldServerPinger();
	private final List<LanServerDetector.LanServer> lanServers = new ArrayList<LanServerDetector.LanServer>();
	private final List<EntryItem> visibleEntries = new ArrayList<EntryItem>();
	private final Map<String, ResourceLocation> serverIcons = new HashMap<String, ResourceLocation>();
	private final Map<String, String> uploadedB64 = new HashMap<String, String>();

	private ServerList serverList;
	private LanServerDetector.LanServerList lanList;
	private LanServerDetector.ThreadLanServerFind lanThread;

	private String search = "";
	private boolean searchFocused;
	private int selectedIdx = -1;
	private long lastClickMs;
	private int lastClickedIdx = -1;
	private ServerData pendingServer;
	private int pendingAction; // 1=direct, 2=add, 3=edit, 4=delete
	private double scrollOffset;
	private double maxScroll;
	private boolean draggingScrollbar;
	private double scrollbarGrabOffset;

	private int panelX, panelY, panelW, panelH;
	private int searchX, searchY, searchW, searchH = 20;
	private int listTop, listBottom;

	public VermeilMultiplayerScreen(final GuiScreen parent) {
		this.parent = parent != null ? parent : new VermeilTitleScreen();
	}

	@Override
	public void initGui() {
		Keyboard.enableRepeatEvents(true);
		panelW = Math.max(400, Math.min(560, this.width - 40));
		panelH = Math.max(224, this.height - 38);
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;

		searchX = panelX + 14;
		searchY = panelY + 36;
		searchW = panelW - 28;
		listTop = searchY + searchH + 8;
		listBottom = panelY + panelH - 36;

		if (serverList == null && this.mc != null) {
			loadAndPing();
			startLanDiscovery();
		} else {
			rebuildVisible();
		}
	}

	private void loadAndPing() {
		pinger.clearPendingNetworks();
		serverList = new ServerList(this.mc);
		serverList.loadServerList();
		rebuildVisible();
		for (int i = 0; i < serverList.countServers(); i++) {
			final ServerData sd = serverList.getServerData(i);
			sd.serverMOTD = "Pinging...";
			sd.pingToServer = -1L;
			PING_POOL.execute(new Runnable() {
				@Override
				public void run() {
					try {
						pinger.ping(sd);
					} catch (Exception e) {
						sd.pingToServer = -1L;
						sd.serverMOTD = EnumChatFormatting.DARK_RED + "Can't resolve hostname";
					}
				}
			});
		}
	}

	private void startLanDiscovery() {
		stopLanDiscovery();
		try {
			lanList = new LanServerDetector.LanServerList();
			lanThread = new LanServerDetector.ThreadLanServerFind(lanList);
			lanThread.start();
		} catch (Exception e) {
			VermeilMod.LOGGER.warn("Unable to start LAN server discovery", e);
		}
	}

	private void stopLanDiscovery() {
		if (lanThread != null) {
			lanThread.interrupt();
			lanThread = null;
		}
		lanList = null;
	}

	@Override
	public void updateScreen() {
		super.updateScreen();
		if (lanList != null && lanList.getWasUpdated()) {
			lanServers.clear();
			lanServers.addAll(lanList.getLanServers());
			lanList.setWasNotUpdated();
			rebuildVisible();
		}
		pinger.pingPendingNetworks();
		syncFavicons();
	}

	private void syncFavicons() {
		if (this.mc == null || serverList == null) return;
		for (int i = 0; i < serverList.countServers(); i++) {
			ServerData sd = serverList.getServerData(i);
			String b64 = sd.getBase64EncodedIconData();
			if (b64 == null || b64.equals(uploadedB64.get(sd.serverIP))) continue;
			uploadedB64.put(sd.serverIP, b64);
			try {
				byte[] raw = DatatypeConverter.parseBase64Binary(b64);
				BufferedImage img = ImageIO.read(new ByteArrayInputStream(raw));
				if (img != null && img.getWidth() == 64 && img.getHeight() == 64) {
					ResourceLocation loc = new ResourceLocation(VermeilMod.MOD_ID, "srv_icon_" + Integer.toHexString(sd.serverIP.hashCode()));
					this.mc.getTextureManager().loadTexture(loc, new DynamicTexture(img));
					serverIcons.put(sd.serverIP, loc);
				}
			} catch (Exception ignored) {
			}
		}
	}

	@Override
	public void onGuiClosed() {
		Keyboard.enableRepeatEvents(false);
		pinger.clearPendingNetworks();
		stopLanDiscovery();
	}

	private void rebuildVisible() {
		visibleEntries.clear();
		String q = search.trim().toLowerCase();
		if (serverList != null) {
			for (int i = 0; i < serverList.countServers(); i++) {
				ServerData sd = serverList.getServerData(i);
				String motd = sd.serverMOTD != null ? EnumChatFormatting.getTextWithoutFormattingCodes(sd.serverMOTD).toLowerCase() : "";
				if (q.isEmpty() || sd.serverName.toLowerCase().contains(q) || sd.serverIP.toLowerCase().contains(q) || motd.contains(q)) {
					visibleEntries.add(new EntryItem(sd, null));
				}
			}
		}
		for (LanServerDetector.LanServer lan : lanServers) {
			if (q.isEmpty() || lan.getServerMotd().toLowerCase().contains(q) || lan.getServerIpPort().toLowerCase().contains(q)) {
				visibleEntries.add(new EntryItem(null, lan));
			}
		}
		if (visibleEntries.isEmpty()) {
			selectedIdx = -1;
		} else if (selectedIdx < 0 || selectedIdx >= visibleEntries.size()) {
			selectedIdx = 0;
		}
		int contentH = visibleEntries.size() * (ROW_H + ROW_GAP);
		int viewH = Math.max(1, listBottom - listTop);
		maxScroll = Math.max(0.0, contentH - viewH);
		scrollOffset = Math.max(0.0, Math.min(maxScroll, scrollOffset));
	}

	private EntryItem getSelected() {
		return (selectedIdx >= 0 && selectedIdx < visibleEntries.size()) ? visibleEntries.get(selectedIdx) : null;
	}

	private void playClick() {
		if (this.mc != null) {
			this.mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1.0F));
		}
	}

	private void joinEntry(final EntryItem item) {
		if (this.mc == null || item == null) return;
		ServerData data = item.server != null ? item.server : new ServerData(item.lan.getServerMotd(), item.lan.getServerIpPort(), true);
		this.mc.displayGuiScreen(new GuiConnecting(this, this.mc, data));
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

		// Top-right Refresh pill
		int refW = 54, refX = panelX + panelW - refW - 14, refY = panelY + 10;
		if (inRect(mx, my, refX, refY, refW, 18)) {
			playClick();
			loadAndPing();
			return;
		}

		// Search box
		if (inRect(mx, my, searchX, searchY, searchW, searchH)) {
			if (!search.isEmpty() && mx >= searchX + searchW - 16) {
				search = "";
				scrollOffset = 0.0;
				rebuildVisible();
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

		// Rows
		if (inRect(mx, my, searchX, listTop, searchW, listBottom - listTop)) {
			for (int i = 0; i < visibleEntries.size(); i++) {
				int ry = listTop + i * (ROW_H + ROW_GAP) - (int) Math.round(scrollOffset);
				if (ry + ROW_H < listTop || ry > listBottom) continue;
				if (inRect(mx, my, searchX, ry, searchW, ROW_H)) {
					long now = System.currentTimeMillis();
					boolean dbl = (i == lastClickedIdx) && (now - lastClickMs) < 350L;
					selectedIdx = i;
					lastClickedIdx = i;
					lastClickMs = now;
					playClick();
					if (dbl) joinEntry(visibleEntries.get(i));
					return;
				}
			}
		}

		// Footer buttons
		int btnY = panelY + panelH - 28;
		int gap = 5, joinW = 88;
		int subW = (searchW - joinW - gap * 5) / 5;
		EntryItem sel = getSelected();
		int bx = searchX;

		if (inRect(mx, my, bx, btnY, joinW, 20) && sel != null) {
			playClick();
			joinEntry(sel);
			return;
		}
		bx += joinW + gap;
		if (inRect(mx, my, bx, btnY, subW, 20)) {
			playClick();
			pendingAction = 1;
			pendingServer = new ServerData("Minecraft Server", "", false);
			this.mc.displayGuiScreen(new GuiScreenServerList(this, pendingServer));
			return;
		}
		bx += subW + gap;
		if (inRect(mx, my, bx, btnY, subW, 20)) {
			playClick();
			pendingAction = 2;
			pendingServer = new ServerData("Minecraft Server", "", false);
			this.mc.displayGuiScreen(new GuiScreenAddServer(this, pendingServer));
			return;
		}
		bx += subW + gap;
		if (inRect(mx, my, bx, btnY, subW, 20) && sel != null && sel.isSaved()) {
			playClick();
			pendingAction = 3;
			pendingServer = new ServerData(sel.server.serverName, sel.server.serverIP, false);
			pendingServer.copyFrom(sel.server);
			this.mc.displayGuiScreen(new GuiScreenAddServer(this, pendingServer));
			return;
		}
		bx += subW + gap;
		if (inRect(mx, my, bx, btnY, subW, 20) && sel != null && sel.isSaved()) {
			playClick();
			pendingAction = 4;
			this.mc.displayGuiScreen(new GuiYesNo(this, "Are you sure you want to remove this server?", "'" + sel.server.serverName + "' will be removed.", 4));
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
		if (result) {
			if (pendingAction == 1 && pendingServer != null) {
				pendingAction = 0;
				this.mc.displayGuiScreen(new GuiConnecting(this, this.mc, pendingServer));
				return;
			}
			if (pendingAction == 2 && pendingServer != null && serverList != null) {
				serverList.addServerData(pendingServer);
				serverList.saveServerList();
				loadAndPing();
			} else if (pendingAction == 3 && pendingServer != null && serverList != null) {
				EntryItem sel = getSelected();
				if (sel != null && sel.server != null) {
					sel.server.copyFrom(pendingServer);
					serverList.saveServerList();
					loadAndPing();
				}
			} else if (pendingAction == 4 && serverList != null) {
				EntryItem sel = getSelected();
				if (sel != null && sel.server != null) {
					for (int i = 0; i < serverList.countServers(); i++) {
						if (serverList.getServerData(i) == sel.server) {
							serverList.removeServerData(i);
							serverList.saveServerList();
							loadAndPing();
							break;
						}
					}
				}
			}
		}
		pendingAction = 0;
		pendingServer = null;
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
				rebuildVisible();
				return;
			}
			this.mc.displayGuiScreen(parent);
			return;
		}
		if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
			EntryItem sel = getSelected();
			if (sel != null) {
				playClick();
				joinEntry(sel);
			}
			return;
		}
		if (keyCode == Keyboard.KEY_BACK) {
			if (!search.isEmpty()) {
				search = search.substring(0, search.length() - 1);
				scrollOffset = 0.0;
				rebuildVisible();
			}
			return;
		}
		if (typedChar >= 32 && typedChar < 127 && search.length() < 36) {
			searchFocused = true;
			search += typedChar;
			scrollOffset = 0.0;
			rebuildVisible();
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

		d.fill(panelX, panelY, panelX + panelW, panelY + panelH, VermeilTheme.surfaceDrawer());
		d.outline(panelX, panelY, panelX + panelW, panelY + panelH, VermeilTheme.borderStrong());

		// Header
		d.fill(panelX + 14, panelY + 11, panelX + 16, panelY + 26, VermeilTheme.accent());
		d.text("MULTIPLAYER", panelX + 22, panelY + 11, VermeilTheme.textBright(), true);

		int refW = 54, refX = panelX + panelW - refW - 14, refY = panelY + 10;
		d.tactileButton(refX, refY, refW, 18, "Refresh", false, inRect(mouseX, mouseY, refX, refY, refW, 18), true);

		// Search
		d.fill(searchX, searchY, searchX + searchW, searchY + searchH, VermeilTheme.surfaceSunken());
		d.outline(searchX, searchY, searchX + searchW, searchY + searchH,
			(searchFocused || !search.isEmpty()) ? VermeilTheme.accent() : VermeilTheme.border());
		String shown = (search.isEmpty() && !searchFocused) ? "Search servers..." : search;
		d.text(d.ellipsize(shown, searchW - 22), searchX + 8, searchY + 6,
			(search.isEmpty() && !searchFocused) ? VermeilTheme.textFaint() : VermeilTheme.textBright(), false);
		if (searchFocused && (System.currentTimeMillis() / 500L) % 2L == 0L) {
			int cx = searchX + 8 + d.textWidth(search);
			if (cx < searchX + searchW - 14) d.fill(cx, searchY + 5, cx + 1, searchY + searchH - 5, VermeilTheme.textBright());
		}
		if (!search.isEmpty()) {
			d.text("x", searchX + searchW - 12, searchY + 6, VermeilTheme.textMuted(), false);
		}

		// Server list
		d.enableScissor(searchX - 1, listTop, searchX + searchW + 1, listBottom);
		if (visibleEntries.isEmpty()) {
			String empty = "No servers found — click + Add or Direct to connect.";
			d.text(empty, searchX + (searchW - d.textWidth(empty)) / 2, listTop + 32, VermeilTheme.textMuted(), false);
		} else {
			for (int i = 0; i < visibleEntries.size(); i++) {
				int ry = listTop + i * (ROW_H + ROW_GAP) - (int) Math.round(scrollOffset);
				if (ry + ROW_H < listTop || ry > listBottom) continue;
				EntryItem item = visibleEntries.get(i);
				boolean sel = i == selectedIdx;
				boolean hov = inRect(mouseX, mouseY, searchX, ry, searchW, ROW_H);
				d.fill(searchX, ry, searchX + searchW, ry + ROW_H, sel ? VermeilTheme.surfaceRaised() : (hov ? VermeilTheme.surfacePanel() : VermeilTheme.surfaceSunken()));
				d.outline(searchX, ry, searchX + searchW, ry + ROW_H, sel ? VermeilTheme.accent() : (hov ? VermeilTheme.borderStrong() : VermeilTheme.border()));
				if (sel) d.fill(searchX, ry + 1, searchX + 3, ry + ROW_H - 1, VermeilTheme.accent());

				int ix = searchX + 8, iy = ry + 6;
				ResourceLocation icon = item.server != null ? serverIcons.get(item.server.serverIP) : null;
				if (icon != null) {
					GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
					GlStateManager.enableBlend();
					this.mc.getTextureManager().bindTexture(icon);
					Gui.drawScaledCustomSizeModalRect(ix, iy, 0.0F, 0.0F, 64, 64, 32, 32, 64.0F, 64.0F);
				} else {
					d.fill(ix, iy, ix + 32, iy + 32, VermeilTheme.surfacePanel());
					d.outline(ix, iy, ix + 32, iy + 32, VermeilTheme.border());
					String init = item.name().isEmpty() ? "S" : item.name().substring(0, 1).toUpperCase();
					d.scaledText(init, ix + 11, iy + 10, VermeilTheme.accent(), 1.35F, false);
				}

				String rightStat = item.lan != null ? "LAN" : "";
				int pingCol = VermeilTheme.textMuted();
				String sub = item.ip();
				if (item.server != null) {
					if (item.server.pingToServer >= 0L) {
						String pop = item.server.populationInfo != null ? EnumChatFormatting.getTextWithoutFormattingCodes(item.server.populationInfo) : "";
						rightStat = (pop.isEmpty() ? "" : (pop + " · ")) + item.server.pingToServer + "ms";
						pingCol = item.server.pingToServer < 80L ? VermeilTheme.SUCCESS : (item.server.pingToServer < 180L ? 0xFFF5B74C : VermeilTheme.DANGER);
					}
					if (item.server.serverMOTD != null && !item.server.serverMOTD.isEmpty()) {
						sub = EnumChatFormatting.getTextWithoutFormattingCodes(item.server.serverMOTD).replace('\n', ' ');
					}
				}
				int statW = d.textWidth(rightStat);
				d.text(rightStat, searchX + searchW - statW - 10, ry + 8, pingCol, false);
				d.text(d.ellipsize(item.name(), searchW - 64 - statW), ix + 40, ry + 8, VermeilTheme.textBright(), false);
				d.text(d.ellipsize(sub, searchW - 56), ix + 40, ry + 24, VermeilTheme.textMuted(), false);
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
		int gap = 5, joinW = 88;
		int subW = (searchW - joinW - gap * 5) / 5;
		EntryItem sel = getSelected();
		boolean hasSel = sel != null;
		boolean isSaved = sel != null && sel.isSaved();
		int bx = searchX;
		d.tactileButton(bx, btnY, joinW, 20, "Join Server", true, hasSel && inRect(mouseX, mouseY, bx, btnY, joinW, 20), hasSel);
		bx += joinW + gap;
		d.tactileButton(bx, btnY, subW, 20, "Direct", false, inRect(mouseX, mouseY, bx, btnY, subW, 20), true);
		bx += subW + gap;
		d.tactileButton(bx, btnY, subW, 20, "+ Add", false, inRect(mouseX, mouseY, bx, btnY, subW, 20), true);
		bx += subW + gap;
		d.tactileButton(bx, btnY, subW, 20, "Edit", false, isSaved && inRect(mouseX, mouseY, bx, btnY, subW, 20), isSaved);
		bx += subW + gap;
		d.tactileButton(bx, btnY, subW, 20, "Delete", false, isSaved && inRect(mouseX, mouseY, bx, btnY, subW, 20), isSaved);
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
