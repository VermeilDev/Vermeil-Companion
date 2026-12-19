package com.vermeil.client.gui;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import com.vermeil.VermeilMod;
import com.vermeil.client.VermeilSettingsStore;
import com.vermeil.client.gui.diorama.TitleDioramaRenderer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * Custom Vermeil Title Screen — Obsidian Studio open composition:
 * <ul>
 *   <li>Locked cinematic 3D voxel diorama with real 3-layer distance/valley fog &amp; radial firelight.</li>
 *   <li>Open lower-left typographic navigation rail (no heavy button boxes obstructing the 3D scene!).</li>
 *   <li>Sleek smoked-glass top-right Account + Scene Switcher + Unified Settings bar.</li>
 * </ul>
 */
public class VermeilTitleScreen extends Screen {
	private static final class NavItem {
		final String label;
		final boolean primary;
		final Runnable action;
		int x;
		int y;
		int w;
		int h;

		NavItem(final String label, final boolean primary, final Runnable action) {
			this.label = label;
			this.primary = primary;
			this.action = action;
		}
	}

	private final List<NavItem> navItems = new ArrayList<>();
	private final MenuEmbers embers = new MenuEmbers();
	private final TitlePlayerRenderer fallbackPlayerRenderer = new TitlePlayerRenderer();
	private Supplier<PlayerSkin> faceSkinLookup;

	private int railX;
	private int railTopY;
	private int railBotY;

	private int hintSettingsX;
	private int hintSettingsW;
	private int hintSceneX;
	private int hintSceneW;
	private int hintY;

	private int topBarY = 18;
	private int topBarH = 22;
	private int langPillX;
	private int langPillW = 38;
	private int scenePillX;
	private int scenePillW;
	private int accountPillX;
	private int accountPillW;

	private int playerX0;
	private int playerY0;
	private int playerX1;
	private int playerY1;

	public VermeilTitleScreen() {
		super(Component.translatable("narrator.screen.title"));
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	protected void init() {
		navItems.clear();
		navItems.add(new NavItem("PLAY", true, () ->
			VermeilScreens.open(this.minecraft, new VermeilWorldSelectScreen(this))));
		navItems.add(new NavItem("MULTIPLAYER", false, () ->
			VermeilScreens.open(this.minecraft, new VermeilMultiplayerScreen(this))));
		if (VermeilScreens.hasModsScreen()) {
			navItems.add(new NavItem("MODS", false, () ->
				VermeilScreens.openModsScreen(this.minecraft, this)));
		}
		navItems.add(new NavItem("SETTINGS", false, this::openDrawer));
		navItems.add(new NavItem("QUIT", false, () ->
			this.minecraft.stop()));

		railX = Math.max(24, Math.min(42, this.width / 20));
		final int navW = 148;
		hintY = this.height - 26;

		int totalH = 0;
		for (int i = 0; i < navItems.size(); i++) {
			totalH += (navItems.get(i).primary ? 26 : 21) + (i < navItems.size() - 1 ? 3 : 0);
		}
		int curY = Math.max(68, hintY - totalH - 14);
		railTopY = curY;
		for (NavItem item : navItems) {
			item.x = railX + 8;
			item.y = curY;
			item.w = navW;
			item.h = item.primary ? 26 : 21;
			curY += item.h + 3;
		}
		railBotY = curY - 3;

		hintSettingsX = railX;
		hintSettingsW = 92;
		hintSceneX = hintSettingsX + hintSettingsW + 12;
		hintSceneW = 80;

		final String userName = currentUserName();
		accountPillW = Math.max(96, this.font.width(userName) + 66);
		accountPillX = this.width - accountPillW - 16;

		final String sceneName = activeSceneDisplayName();
		scenePillW = this.font.width(sceneName) + 22;
		scenePillX = accountPillX - scenePillW - 6;

		langPillX = scenePillX - langPillW - 6;

		final int stageLeft = railX + navW + 24;
		final int stageRight = Math.max(stageLeft + 140, this.width - 240);
		final int stageW = Math.max(130, Math.min(230, stageRight - stageLeft));
		final int centerX = stageLeft + (stageRight - stageLeft) / 2;
		playerX0 = centerX - stageW / 2;
		playerX1 = centerX + stageW / 2;
		playerY0 = Math.max(56, Math.round(this.height * 0.22F));
		playerY1 = Math.min(this.height - 34, playerY0 + Math.max(160, Math.round(this.height * 0.62F)));
	}

	private String currentUserName() {
		return this.minecraft != null && this.minecraft.getUser() != null
			? this.minecraft.getUser().getName()
			: "Player";
	}

	private String activeSceneDisplayName() {
		final String cur = VermeilSettingsStore.getTitleScene();
		for (String[] pair : SceneBackdrop.sceneList()) {
			if (pair[0].equals(cur)) {
				return pair[1];
			}
		}
		return "Cherry Shrine";
	}

	private Identifier resolveFaceSkinTexture() {
		if (this.minecraft == null) {
			return null;
		}
		try {
			if (faceSkinLookup == null) {
				final GameProfile profile = this.minecraft.getGameProfile();
				faceSkinLookup = this.minecraft.getSkinManager().createLookup(profile, false);
			}
			final PlayerSkin skin = faceSkinLookup.get();
			if (skin != null && skin.body() != null) {
				return skin.body().texturePath();
			}
		} catch (Exception ignored) {
		}
		return null;
	}

	private void clickSound() {
		VermeilDraw.playClickSound(this.minecraft);
	}

	public void openDrawer() {
		clickSound();
		VermeilScreens.open(this.minecraft, new VermeilSettingsScreen(this));
	}

	private void cycleTitleScene() {
		final List<String[]> list = SceneBackdrop.sceneList();
		if (list.isEmpty()) {
			return;
		}
		final String cur = VermeilSettingsStore.getTitleScene();
		int idx = 0;
		for (int i = 0; i < list.size(); i++) {
			if (list.get(i)[0].equals(cur)) {
				idx = i;
				break;
			}
		}
		final String next = list.get((idx + 1) % list.size())[0];
		VermeilSettingsStore.setTitleScene(next);
		clickSound();
		init();
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubled) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT || event.button() == 0) {
			final double mx = event.x();
			final double my = event.y();

			for (NavItem item : navItems) {
				if (inRect(mx, my, item.x, item.y, item.w, item.h)) {
					clickSound();
					item.action.run();
					return true;
				}
			}

			if (inRect(mx, my, accountPillX, topBarY, accountPillW, topBarH)
				|| inRect(mx, my, hintSettingsX, hintY, hintSettingsW, 16)) {
				openDrawer();
				return true;
			}

			if (inRect(mx, my, scenePillX, topBarY, scenePillW, topBarH)
				|| inRect(mx, my, hintSceneX, hintY, hintSceneW, 16)) {
				cycleTitleScene();
				return true;
			}

			if (inRect(mx, my, langPillX, topBarY, langPillW, topBarH)) {
				clickSound();
				VermeilScreens.open(
					this.minecraft,
					new VermeilSettingsScreen(this, com.vermeil.client.gui.settings.SettingCategory.LANGUAGE)
				);
				return true;
			}
		}
		return super.mouseClicked(event, doubled);
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (event.key() == InputConstants.KEY_RSHIFT) {
			if (VermeilScreens.tryConsumeRShift()) {
				openDrawer();
			}
			return true;
		}
		if (event.key() == InputConstants.KEY_TAB) {
			if (VermeilScreens.tryConsumeTab()) {
				cycleTitleScene();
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

	public void renderLiveBackdrop(final VermeilDraw d, final int mouseX, final int mouseY, final float delta, final boolean interactive) {
		final String sceneId = VermeilSettingsStore.getTitleScene();
		final boolean use3dDiorama = SceneBackdrop.isDioramaActive(sceneId);

		if (use3dDiorama) {
			final float normX = this.width > 0 ? ((mouseX / (float) this.width) - 0.5F) * 2.0F : 0.0F;
			final float normY = this.height > 0 ? ((mouseY / (float) this.height) - 0.5F) * 2.0F : 0.0F;
			TitleDioramaRenderer.arm(
				sceneId,
				Math.max(-1.0F, Math.min(1.0F, normX)),
				Math.max(-1.0F, Math.min(1.0F, normY)),
				VermeilSettingsStore.isTitlePlayerEnabled(),
				VermeilSettingsStore.isMenuEmbersEnabled()
			);
			// Soft lower vignette so lower-left navigation typography stays razor-sharp against any terrain!
			final int vigH = Math.min(130, Math.round(this.height * 0.42F));
			d.fillGradient(0, this.height - vigH, this.width, this.height, 0x00070912, 0x86070912);
			d.fillGradient(0, 0, this.width, 46, 0x52070912, 0x00070912);
		} else {
			//? if >=26.4 {
			/*this.extractPanorama(d.raw());
			*///?}
			//? if >=26.1 <=26.3 {
			this.extractPanorama(d.raw(), delta);
			//?}
			//? if <=1.21.11 {
			/*this.renderPanorama(d.raw(), delta);
			*///?}
			d.fillGradient(0, 0, this.width, this.height, 0x450B0B11, 0x840B0B11);
			if (VermeilSettingsStore.isMenuEmbersEnabled()) {
				embers.render(d, this.width, this.height, MenuEmbers.Mood.EMBERS);
			}
			if (VermeilSettingsStore.isTitlePlayerEnabled()) {
				final int zoneH = playerY1 - playerY0;
				final int scale = Math.max(34, Math.min(72, Math.round(zoneH * 0.34F)));
				fallbackPlayerRenderer.render(d, this.minecraft, playerX0, playerY0, playerX1, playerY1, scale, mouseX, mouseY);
			}
		}

		// Top-left minimal Vermeil wordmark + version
		final int brandY = 15;
		d.fill(railX, brandY + 1, railX + 3, brandY + 23, VermeilTheme.accent());
		d.scaledText("VERMEIL", railX + 9, brandY, VermeilTheme.textBright(), 1.55F, true);
		final String mcVer = SharedConstants.getCurrentVersion().name();
		d.text("Minecraft " + mcVer + " · v" + VermeilMod.version(), railX + 9, brandY + 16, 0xBBCDD4E6, true);

		// Ornamental left hairline bracket (zero overlapping corner pixels)
		final int lineCol = 0x44C8D4EE;
		d.fill(railX, railTopY + 2, railX + 1, railBotY + 6, lineCol);
		d.fill(railX + 1, railTopY + 2, railX + 5, railTopY + 3, lineCol);
		d.fill(railX + 1, railBotY + 5, railX + 7, railBotY + 6, lineCol);
		d.outline(railX + 7, railBotY + 3, railX + 12, railBotY + 8, lineCol);

		for (NavItem item : navItems) {
			final boolean hovered = interactive && inRect(mouseX, mouseY, item.x, item.y, item.w, item.h);
			d.openNavItem(item.x, item.y, item.w, item.h, item.label, item.primary, hovered);
		}

		// Bottom-left keycap hints (Settings [RShift]  Scene [Tab])
		final boolean setHintHov = interactive && inRect(mouseX, mouseY, hintSettingsX, hintY, hintSettingsW, 16);
		final int w1 = d.keycapHint(hintSettingsX, hintY, "Settings", "RShift", setHintHov);
		hintSettingsW = w1;
		hintSceneX = hintSettingsX + w1 + 12;
		final boolean scnHintHov = interactive && inRect(mouseX, mouseY, hintSceneX, hintY, hintSceneW, 16);
		hintSceneW = d.keycapHint(hintSceneX, hintY, "Scene", "Tab", scnHintHov);

		// Top-right sleek smoked-glass bar: [Lang] [Scene] [Avatar + Username | Settings]
		if (interactive) {
			final String userName = currentUserName();
			accountPillW = Math.max(96, d.textWidth(userName) + 66);
			accountPillX = this.width - accountPillW - 16;
			final String sceneName = activeSceneDisplayName();
			scenePillW = d.textWidth(sceneName) + 20;
			scenePillX = accountPillX - scenePillW - 6;
			langPillX = scenePillX - langPillW - 6;

			// 1. Language pill
			final boolean langHov = inRect(mouseX, mouseY, langPillX, topBarY, langPillW, topBarH);
			d.panel(
				langPillX, topBarY, langPillX + langPillW, topBarY + topBarH,
				langHov ? VermeilTheme.surfaceRaised() : VermeilTheme.surfaceDrawer(),
				langHov ? VermeilTheme.borderStrong() : VermeilTheme.border()
			);
			final int lw = d.textWidth("Lang");
			d.text("Lang", langPillX + (langPillW - lw) / 2, topBarY + 7, langHov ? VermeilTheme.textBright() : VermeilTheme.textMuted(), false);

			// 2. Active 3D Scene switcher pill
			final boolean scnHov = inRect(mouseX, mouseY, scenePillX, topBarY, scenePillW, topBarH);
			d.panel(
				scenePillX, topBarY, scenePillX + scenePillW, topBarY + topBarH,
				scnHov ? VermeilTheme.surfaceRaised() : VermeilTheme.surfaceDrawer(),
				scnHov ? VermeilTheme.accent() : VermeilTheme.border()
			);
			d.fill(scenePillX + 7, topBarY + 9, scenePillX + 11, topBarY + 13, VermeilTheme.accent());
			d.text(sceneName, scenePillX + 15, topBarY + 7, scnHov ? VermeilTheme.textBright() : VermeilTheme.text(), false);

			// 3. Account & Settings pill with real 2D Minecraft skin face
			final boolean accHov = inRect(mouseX, mouseY, accountPillX, topBarY, accountPillW, topBarH);
			d.panel(
				accountPillX, topBarY, accountPillX + accountPillW, topBarY + topBarH,
				accHov ? VermeilTheme.surfaceRaised() : VermeilTheme.surfaceDrawer(),
				accHov ? VermeilTheme.accent() : VermeilTheme.borderStrong()
			);
			final Identifier faceTex = resolveFaceSkinTexture();
			d.playerFace(faceTex, accountPillX + 5, topBarY + 4, 14);
			d.outline(accountPillX + 4, topBarY + 3, accountPillX + 20, topBarY + 19, 0x66000000);
			d.text(currentUserName(), accountPillX + 24, topBarY + 7, VermeilTheme.textBright(), false);
			final String cfg = "Config";
			d.text(cfg, accountPillX + accountPillW - d.textWidth(cfg) - 7, topBarY + 7, VermeilTheme.accent(), false);
		}

		final String copy = "Mojang AB · Vermeil Companion";
		d.text(copy, this.width - d.textWidth(copy) - 16, this.height - 16, 0x88CDD4E6, true);
	}

	public void switchToVanillaTitle() {
		VermeilScreens.openVanilla(this.minecraft, new TitleScreen(false));
	}

	//? if >=26.4 {
	/*@Override
	public void extractBackground(final net.minecraft.client.gui.GuiGraphicsExtractor gfx) {
	}

	@Override
	public void extractRenderState(final net.minecraft.client.gui.GuiGraphicsExtractor gfx) {
		renderLiveBackdrop(new VermeilDraw(gfx, this.font), gfx.mouseX(), gfx.mouseY(), gfx.partialTicks(), true);
		super.extractRenderState(gfx);
	}
	*///?}
	//? if >=26.1 <=26.3 {
	@Override
	public void extractBackground(final net.minecraft.client.gui.GuiGraphicsExtractor gfx, final int mouseX, final int mouseY, final float delta) {
	}

	@Override
	public void extractRenderState(final net.minecraft.client.gui.GuiGraphicsExtractor gfx, final int mouseX, final int mouseY, final float delta) {
		renderLiveBackdrop(new VermeilDraw(gfx, this.font), mouseX, mouseY, delta, true);
		super.extractRenderState(gfx, mouseX, mouseY, delta);
	}
	//?}

	//? if <=1.21.11 {
	/*@Override
	public void renderBackground(final net.minecraft.client.gui.GuiGraphics gfx, final int mouseX, final int mouseY, final float delta) {
	}

	@Override
	public void render(final net.minecraft.client.gui.GuiGraphics gfx, final int mouseX, final int mouseY, final float delta) {
		renderLiveBackdrop(new VermeilDraw(gfx, this.font), mouseX, mouseY, delta, true);
		super.render(gfx, mouseX, mouseY, delta);
	}
	*///?}

	private static boolean inRect(final double mx, final double my, final int x, final int y, final int w, final int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}
}
