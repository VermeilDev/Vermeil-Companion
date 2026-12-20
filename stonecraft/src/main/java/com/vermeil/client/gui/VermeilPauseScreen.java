package com.vermeil.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.vermeil.VermeilMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
//? if >=26.3 {
import net.minecraft.client.gui.screens.WorldOptionsScreen;
//?}
//? if =26.2 {
/*import net.minecraft.client.gui.screens.options.WorldOptionsScreen;
*///?}
//? if <=26.1 {
/*import net.minecraft.client.gui.screens.ShareToLanScreen;
*///?}
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Custom Vermeil In-Game Pause Menu (Esc) — keeps the live 3D Minecraft world visible behind a
 * clean left-edge vignette rail instead of blocking the screen with a two-column button wall.
 */
public class VermeilPauseScreen extends Screen {
	private static final class PauseItem {
		final String label;
		final boolean primary;
		final boolean danger;
		final Runnable action;
		int x;
		int y;
		int w;
		int h;

		PauseItem(final String label, final boolean primary, final boolean danger, final Runnable action) {
			this.label = label;
			this.primary = primary;
			this.danger = danger;
			this.action = action;
		}
	}

	private final List<PauseItem> items = new ArrayList<>();
	private int railX;
	private int railTopY;
	private int railBotY;

	public VermeilPauseScreen() {
		super(Component.translatable("menu.game"));
	}

	@Override
	protected void init() {
		items.clear();
		items.add(new PauseItem("RESUME GAME", true, false, this::resumeGame));
		items.add(new PauseItem("SETTINGS", false, false, () ->
			VermeilScreens.open(this.minecraft, new VermeilSettingsScreen(this))));

		if (this.minecraft != null && this.minecraft.player != null) {
			items.add(new PauseItem("ADVANCEMENTS", false, false, () ->
				VermeilScreens.open(
					this.minecraft,
					new AdvancementsScreen(this.minecraft.player.connection.getAdvancements(), this)
				)));
			items.add(new PauseItem("STATISTICS", false, false, () ->
				VermeilScreens.open(
					this.minecraft,
					new StatsScreen(this, this.minecraft.player.getStats())
				)));
		}

		if (VermeilScreens.hasModsScreen()) {
			items.add(new PauseItem("MODS", false, false, () ->
				VermeilScreens.openModsScreen(this.minecraft, this)));
		}

		if (VermeilScreens.canOpenFriends(this.minecraft)) {
			final int pending = VermeilScreens.incomingFriendRequests(this.minecraft);
			final String friendsLabel = pending > 0 ? ("FRIENDS (" + Math.min(pending, 99) + ")") : "FRIENDS";
			items.add(new PauseItem(friendsLabel, false, false, () ->
				VermeilScreens.openFriends(this.minecraft, this)));
		}

		final boolean singleplayer = this.minecraft != null && this.minecraft.hasSingleplayerServer();
		if (singleplayer && this.minecraft.level != null) {
			items.add(new PauseItem("WORLD & LAN", false, false, () ->
				//? if >=26.2 {
				VermeilScreens.open(this.minecraft, new WorldOptionsScreen(this, this.minecraft.level))
				//?}
				//? if <=26.1 {
				/*VermeilScreens.open(this.minecraft, new ShareToLanScreen(this))
				*///?}
			));
		} else if (!singleplayer) {
			items.add(new PauseItem("SOCIAL", false, false, () ->
				VermeilScreens.open(this.minecraft, new SocialInteractionsScreen(this))));
		}

		items.add(new PauseItem(
			singleplayer ? "SAVE & QUIT" : "DISCONNECT",
			false,
			true,
			this::disconnectCleanly
		));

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
		VermeilDraw.playClickSound(this.minecraft);
	}

	private void resumeGame() {
		if (this.minecraft == null) {
			return;
		}
		VermeilScreens.open(this.minecraft, null);
		this.minecraft.mouseHandler.grabMouse();
	}

	private void disconnectCleanly() {
		if (this.minecraft == null) {
			return;
		}
		this.minecraft.getReportingContext().draftReportHandled(
			this.minecraft,
			this,
			() -> this.minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE),
			true
		);
	}

	private String currentSessionSubtitle() {
		if (this.minecraft == null) {
			return "Game Paused";
		}
		if (this.minecraft.hasSingleplayerServer() && this.minecraft.getSingleplayerServer() != null) {
			return "Singleplayer · " + this.minecraft.getSingleplayerServer().getWorldData().getLevelName();
		}
		final ServerData server = this.minecraft.getCurrentServer();
		if (server != null) {
			return "Multiplayer · " + server.name;
		}
		return "Game Paused";
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubled) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT || event.button() == 0) {
			final double mx = event.x();
			final double my = event.y();
			for (PauseItem item : items) {
				if (mx >= item.x && mx < item.x + item.w && my >= item.y && my < item.y + item.h) {
					clickSound();
					item.action.run();
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubled);
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (event.key() == InputConstants.KEY_ESCAPE) {
			resumeGame();
			return true;
		}
		if (event.key() == InputConstants.KEY_RSHIFT) {
			if (VermeilScreens.tryConsumeRShift()) {
				clickSound();
				VermeilScreens.open(this.minecraft, new VermeilSettingsScreen(this));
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

	private void renderPause(final VermeilDraw d, final int mouseX, final int mouseY) {
		// Directional left-weighted smoked vignette so the live 3D world remains clearly visible on the right!
		d.fill(0, 0, this.width, this.height, 0x52080A12);
		d.fill(0, 0, Math.min(this.width, railX + 210), this.height, 0x48080A12);

		// Header brand & active world/server session pill
		final int brandY = 20;
		d.fill(railX, brandY + 1, railX + 3, brandY + 25, VermeilTheme.accent());
		d.scaledText("PAUSED", railX + 10, brandY, VermeilTheme.textBright(), 1.55F, true);
		d.text(d.ellipsize(currentSessionSubtitle(), 240), railX + 10, brandY + 17, 0xCCCDD4E6, true);

		// Ornamental left hairline rail (zero overlapping corner pixels)
		final int lineCol = 0x44C8D4EE;
		d.fill(railX, railTopY + 2, railX + 1, railBotY + 6, lineCol);
		d.fill(railX + 1, railTopY + 2, railX + 5, railTopY + 3, lineCol);
		d.fill(railX + 1, railBotY + 5, railX + 7, railBotY + 6, lineCol);
		d.outline(railX + 7, railBotY + 3, railX + 12, railBotY + 8, lineCol);

		for (PauseItem item : items) {
			final boolean hovered = mouseX >= item.x && mouseX < item.x + item.w
				&& mouseY >= item.y && mouseY < item.y + item.h;
			if (item.danger && hovered) {
				d.fill(item.x, item.y + 1, item.x + item.w, item.y + item.h - 1, 0x2AE0565B);
				d.fill(item.x, item.y + 1, item.x + 3, item.y + item.h - 1, VermeilTheme.DANGER);
				d.scaledText(item.label, item.x + 12, item.y + 6, 0xFFFF9EA2, 1.12F, true);
			} else {
				d.openNavItem(item.x, item.y, item.w, item.h, item.label, item.primary, hovered);
			}
		}

		final String footer = "Esc resume · RShift settings · Vermeil v" + VermeilMod.version();
		d.text(footer, railX, this.height - 22, 0x99CDD4E6, true);
	}

	//? if >=26.4 {
	/*@Override
	public void extractBackground(final net.minecraft.client.gui.GuiGraphicsExtractor gfx) {
		// Never apply vanilla full-screen heavy blur!
	}

	@Override
	public void extractRenderState(final net.minecraft.client.gui.GuiGraphicsExtractor gfx) {
		renderPause(new VermeilDraw(gfx, this.font), gfx.mouseX(), gfx.mouseY());
		super.extractRenderState(gfx);
	}
	*///?}
	//? if >=26.1 <=26.3 {
	@Override
	public void extractBackground(final net.minecraft.client.gui.GuiGraphicsExtractor gfx, final int mouseX, final int mouseY, final float delta) {
		// Never apply vanilla full-screen heavy blur!
	}

	@Override
	public void extractRenderState(final net.minecraft.client.gui.GuiGraphicsExtractor gfx, final int mouseX, final int mouseY, final float delta) {
		renderPause(new VermeilDraw(gfx, this.font), mouseX, mouseY);
		super.extractRenderState(gfx, mouseX, mouseY, delta);
	}
	//?}

	//? if <=1.21.11 {
	/*@Override
	public void renderBackground(final net.minecraft.client.gui.GuiGraphics gfx, final int mouseX, final int mouseY, final float delta) {
		// Never apply vanilla full-screen heavy blur!
	}

	@Override
	public void render(final net.minecraft.client.gui.GuiGraphics gfx, final int mouseX, final int mouseY, final float delta) {
		renderPause(new VermeilDraw(gfx, this.font), mouseX, mouseY);
		super.render(gfx, mouseX, mouseY, delta);
	}
	*///?}
}
