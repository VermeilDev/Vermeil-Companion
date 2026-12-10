package com.vermeil.client.gui;

import com.vermeil.VermeilMod;
import com.vermeil.client.VermeilSettingsHook;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiShareToLan;
import net.minecraft.client.gui.achievement.GuiAchievements;
import net.minecraft.client.gui.achievement.GuiStats;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.GuiModList;
import org.lwjgl.input.Keyboard;

/**
 * Custom Obsidian Studio Pause Menu (Esc) for Minecraft 1.8.9:
 * keeps the live 3D world visible behind a clean left-edge vignette rail.
 */
public class VermeilPauseScreen extends GuiScreen {
	private static final class PauseItem {
		final String label;
		final boolean primary;
		final boolean danger;
		final Runnable action;
		int x, y, w, h;

		PauseItem(final String label, final boolean primary, final boolean danger, final Runnable action) {
			this.label = label;
			this.primary = primary;
			this.danger = danger;
			this.action = action;
		}
	}

	private final List<PauseItem> items = new ArrayList<PauseItem>();
	private int railX;
	private int railTopY;
	private int railBotY;

	@Override
	public void initGui() {
		items.clear();
		items.add(new PauseItem("RESUME GAME", true, false, new Runnable() {
			@Override public void run() { resumeGame(); }
		}));
		items.add(new PauseItem("SETTINGS", false, false, new Runnable() {
			@Override public void run() { mc.displayGuiScreen(new VermeilSettingsScreen(VermeilPauseScreen.this)); }
		}));
		if (mc != null && mc.thePlayer != null) {
			items.add(new PauseItem("ACHIEVEMENTS", false, false, new Runnable() {
				@Override public void run() { mc.displayGuiScreen(new GuiAchievements(VermeilPauseScreen.this, mc.thePlayer.getStatFileWriter())); }
			}));
			items.add(new PauseItem("STATISTICS", false, false, new Runnable() {
				@Override public void run() { mc.displayGuiScreen(new GuiStats(VermeilPauseScreen.this, mc.thePlayer.getStatFileWriter())); }
			}));
		}
		items.add(new PauseItem("MODS", false, false, new Runnable() {
			@Override public void run() { mc.displayGuiScreen(new GuiModList(VermeilPauseScreen.this)); }
		}));

		final boolean singleplayer = mc != null && mc.isSingleplayer();
		if (singleplayer && mc.getIntegratedServer() != null && !mc.getIntegratedServer().getPublic()) {
			items.add(new PauseItem("OPEN TO LAN", false, false, new Runnable() {
				@Override public void run() { mc.displayGuiScreen(new GuiShareToLan(VermeilPauseScreen.this)); }
			}));
		}

		items.add(new PauseItem(singleplayer ? "SAVE & QUIT" : "DISCONNECT", false, true, new Runnable() {
			@Override public void run() { disconnectCleanly(); }
		}));

		railX = Math.max(26, Math.min(44, this.width / 18));
		int totalH = 0;
		for (int i = 0; i < items.size(); i++) {
			totalH += (items.get(i).primary ? 26 : 21) + (i < items.size() - 1 ? 3 : 0);
		}
		int curY = Math.max(66, (this.height - totalH) / 2 + 12);
		railTopY = curY;
		for (PauseItem item : items) {
			item.x = railX + 8;
			item.y = curY;
			item.w = 162;
			item.h = item.primary ? 26 : 21;
			curY += item.h + 3;
		}
		railBotY = curY - 3;
	}

	private void clickSound() {
		if (this.mc != null) {
			this.mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1.0F));
		}
	}

	private void resumeGame() {
		if (this.mc == null) {
			return;
		}
		this.mc.displayGuiScreen(null);
		this.mc.setIngameFocus();
	}

	private void disconnectCleanly() {
		if (this.mc == null) {
			return;
		}
		boolean singleplayer = this.mc.isSingleplayer();
		if (this.mc.theWorld != null) {
			this.mc.theWorld.sendQuittingDisconnectingPacket();
		}
		this.mc.loadWorld(null);
		if (singleplayer) {
			this.mc.displayGuiScreen(new GuiMainMenu());
		} else {
			this.mc.displayGuiScreen(new GuiMultiplayer(new GuiMainMenu()));
		}
	}

	private String currentSessionSubtitle() {
		if (this.mc == null) {
			return "Game Paused";
		}
		if (this.mc.isSingleplayer() && this.mc.getIntegratedServer() != null) {
			return "Singleplayer · " + this.mc.getIntegratedServer().getWorldName();
		}
		ServerData server = this.mc.getCurrentServerData();
		if (server != null) {
			return "Multiplayer · " + server.serverName;
		}
		return "Game Paused";
	}

	@Override
	protected void mouseClicked(final int mouseX, final int mouseY, final int mouseButton) throws java.io.IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		if (mouseButton != 0) {
			return;
		}
		for (PauseItem item : items) {
			if (mouseX >= item.x && mouseX < item.x + item.w && mouseY >= item.y && mouseY < item.y + item.h) {
				clickSound();
				item.action.run();
				return;
			}
		}
	}

	@Override
	protected void keyTyped(final char typedChar, final int keyCode) throws java.io.IOException {
		if (keyCode == Keyboard.KEY_ESCAPE) {
			resumeGame();
			return;
		}
		if (keyCode == Keyboard.KEY_RSHIFT) {
			if (VermeilSettingsHook.tryConsumeRShift()) {
				clickSound();
				mc.displayGuiScreen(new VermeilSettingsScreen(this));
			}
		}
	}

	@Override
	public void drawScreen(final int mouseX, final int mouseY, final float partialTicks) {
		VermeilDraw d = new VermeilDraw(mc, fontRendererObj);

		d.fill(0, 0, this.width, this.height, 0x48080A12);
		d.gradientH(0, 0, Math.min(this.width, railX + 260), this.height, 0x8A080A12, 0x00080A12);

		int brandY = 20;
		d.fill(railX, brandY + 1, railX + 3, brandY + 25, VermeilTheme.accent());
		d.scaledText("PAUSED", railX + 10, brandY, VermeilTheme.textBright(), 1.55F, true);
		d.text(d.ellipsize(currentSessionSubtitle(), 240), railX + 10, brandY + 17, 0xCCCDD4E6, true);

		int lineCol = 0x44C8D4EE;
		d.fill(railX, railTopY + 2, railX + 1, railBotY + 6, lineCol);
		d.fill(railX + 1, railTopY + 2, railX + 5, railTopY + 3, lineCol);
		d.fill(railX + 1, railBotY + 5, railX + 7, railBotY + 6, lineCol);
		d.outline(railX + 7, railBotY + 3, railX + 12, railBotY + 8, lineCol);

		for (PauseItem item : items) {
			boolean hov = mouseX >= item.x && mouseX < item.x + item.w && mouseY >= item.y && mouseY < item.y + item.h;
			if (item.danger && hov) {
				d.fill(item.x, item.y + 1, item.x + item.w, item.y + item.h - 1, 0x2AE0565B);
				d.fill(item.x, item.y + 1, item.x + 3, item.y + item.h - 1, VermeilTheme.DANGER);
				d.scaledText(item.label, item.x + 12, item.y + 6, 0xFFFF9EA2, 1.12F, true);
			} else {
				d.openNavItem(item.x, item.y, item.w, item.h, item.label, item.primary, hov);
			}
		}

		d.text("Esc resume · RShift settings · Vermeil v" + VermeilMod.VERSION, railX, this.height - 22, 0x99CDD4E6, true);
	}

	@Override
	public boolean doesGuiPauseGame() {
		return true;
	}
}
