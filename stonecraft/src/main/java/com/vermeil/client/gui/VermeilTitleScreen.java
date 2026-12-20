package com.vermeil.client.gui;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import com.vermeil.VermeilMod;
import com.vermeil.client.VermeilSettingsStore;
import com.vermeil.client.audio.VermeilLobbyMusic;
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
	private int friendsPillX;
	private int friendsPillW;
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

	// Bottom-right floating spinning vinyl + hover-expand lobby music sleeve
	private static final int MUSIC_DISC_SIZE = 32;
	private static final int MUSIC_PILL_H = 32;
	private static final int MUSIC_SLEEVE_INSET_Y = 2; // 28px sleeve sits cleanly behind 32px disc poles
	private static final int MUSIC_BTN_W = 16;
	private static final int MUSIC_BTN_H = 18;
	private static final long MUSIC_PEEK_NANOS = 3_200_000_000L;
	private static final long MUSIC_HOLD_NANOS = 260_000_000L;
	private int musicTrayX;
	private int musicPillY;
	private int musicTrayW;
	private int musicDiscX;
	private int musicPrevX;
	private int musicPlayX;
	private int musicNextX;
	private int musicBtnY;
	private float musicExpand = 0.0F;
	private long musicAnimLastNanos = 0L;
	private long musicPeekUntilNanos = 0L;
	private long musicHoverHoldUntilNanos = 0L;
	private int musicLastSeenSeq = -1;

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
		navItems.add(new NavItem("REALMS", false, () ->
			VermeilScreens.openRealms(this.minecraft, this)));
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

			if (friendsPillW > 0 && inRect(mx, my, friendsPillX, topBarY, friendsPillW, topBarH)) {
				clickSound();
				VermeilScreens.openFriends(this.minecraft, this);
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

			if (VermeilSettingsStore.isLobbyMusicEnabled() && musicDiscX > 0) {
				if (inRect(mx, my, musicDiscX - 2, musicPillY - 1, MUSIC_DISC_SIZE + 4, MUSIC_PILL_H + 2)) {
					clickSound();
					VermeilLobbyMusic.togglePlayPause(this.minecraft);
					musicPeekUntilNanos = System.nanoTime() + MUSIC_PEEK_NANOS;
					return true;
				}
				if (musicExpand > 0.55F && musicTrayW > 0) {
					if (inRect(mx, my, musicPrevX, musicBtnY, MUSIC_BTN_W, MUSIC_BTN_H)) {
						clickSound();
						VermeilLobbyMusic.stepTrack(this.minecraft, -1);
						return true;
					}
					if (inRect(mx, my, musicNextX, musicBtnY, MUSIC_BTN_W, MUSIC_BTN_H)) {
						clickSound();
						VermeilLobbyMusic.stepTrack(this.minecraft, 1);
						return true;
					}
					if (inRect(mx, my, musicPlayX, musicBtnY, MUSIC_BTN_W, MUSIC_BTN_H)) {
						clickSound();
						VermeilLobbyMusic.togglePlayPause(this.minecraft);
						return true;
					}
				}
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

		// Top-right sleek smoked-glass bar: [Friends*] [Lang] [Scene] [Avatar + Username | Config]
		if (interactive) {
			final String userName = currentUserName();
			accountPillW = Math.max(96, d.textWidth(userName) + 66);
			accountPillX = this.width - accountPillW - 16;
			final String sceneName = activeSceneDisplayName();
			scenePillW = d.textWidth(sceneName) + 20;
			scenePillX = accountPillX - scenePillW - 6;
			langPillX = scenePillX - langPillW - 6;

			// 0. Optional Friends pill (Minecraft 26.3+ only, hidden cleanly on older versions)
			if (VermeilScreens.canOpenFriends(this.minecraft)) {
				final int pending = VermeilScreens.incomingFriendRequests(this.minecraft);
				final String fLabel = "Friends";
				final String badge = pending > 0 ? String.valueOf(Math.min(pending, 99)) : null;
				final int badgeW = badge != null ? (d.textWidth(badge) + 6) : 0;
				friendsPillW = d.textWidth(fLabel) + 14 + (badge != null ? badgeW + 5 : 0);
				friendsPillX = langPillX - friendsPillW - 6;

				final boolean frHov = inRect(mouseX, mouseY, friendsPillX, topBarY, friendsPillW, topBarH);
				d.panel(
					friendsPillX, topBarY, friendsPillX + friendsPillW, topBarY + topBarH,
					frHov ? VermeilTheme.surfaceRaised() : VermeilTheme.surfaceDrawer(),
					frHov ? VermeilTheme.accent() : VermeilTheme.border()
				);
				d.text(fLabel, friendsPillX + 7, topBarY + 7, frHov ? VermeilTheme.textBright() : VermeilTheme.textMuted(), false);
				if (badge != null) {
					final int bx = friendsPillX + friendsPillW - badgeW - 5;
					final int by = topBarY + 5;
					d.fill(bx, by, bx + badgeW, by + 12, VermeilTheme.accent());
					d.text(badge, bx + 3, by + 2, VermeilTheme.accentContrast(), false);
				}
			} else {
				friendsPillW = 0;
			}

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

		// Bottom-right floating rotating vinyl disc with hover-expand smoked-glass sleeve
		if (interactive && VermeilSettingsStore.isLobbyMusicEnabled()) {
			renderMusicPlayerPill(d, mouseX, mouseY);
		} else {
			musicTrayW = 0;
			musicDiscX = 0;
			musicExpand = 0.0F;
		}

		final String copy = "Mojang AB · Vermeil Companion";
		d.text(copy, this.width - d.textWidth(copy) - 16, this.height - 16, 0x88CDD4E6, true);
	}

	private void renderMusicPlayerPill(final VermeilDraw d, final int mouseX, final int mouseY) {
		final VermeilLobbyMusic.Track track = VermeilLobbyMusic.currentTrack();
		final boolean playing = VermeilLobbyMusic.isActivelyPlaying(this.minecraft);
		final boolean paused = VermeilLobbyMusic.isPaused();
		final boolean muted = VermeilLobbyMusic.isVolumeMuted(this.minecraft);
		final boolean showAsPlaying = !paused && !muted;
		final String sub = muted
			? "Muted in Audio"
			: (paused
				? ("Paused · " + VermeilLobbyMusic.currentTrackNumber() + "/" + VermeilLobbyMusic.trackCount())
				: (VermeilLobbyMusic.currentTrackNumber() + "/" + VermeilLobbyMusic.trackCount() + " · " + track.bpmLabel()));

		final long now = System.nanoTime();
		final float dt = musicAnimLastNanos == 0L
			? 0.016F
			: Math.min(0.1F, (now - musicAnimLastNanos) / 1_000_000_000.0F);
		musicAnimLastNanos = now;

		// Trigger a brief "Now Playing" sleeve peek when a track starts or changes
		final int seq = VermeilLobbyMusic.trackEventSeq();
		if (seq != musicLastSeenSeq) {
			musicLastSeenSeq = seq;
			if (seq > 0) {
				musicPeekUntilNanos = now + MUSIC_PEEK_NANOS;
			}
		}

		// Fixed right-anchored spinning vinyl disc (zero box behind it at rest)
		musicDiscX = this.width - 16 - MUSIC_DISC_SIZE;
		musicPillY = this.height - MUSIC_PILL_H - 25;
		final int discCenterX = musicDiscX + MUSIC_DISC_SIZE / 2;
		final float discCenterY = musicPillY + MUSIC_PILL_H / 2.0F;

		// Compute expanded sleeve geometry extending cleanly to the LEFT of the vinyl center
		final int textW = Math.max(d.textWidth(track.title()), d.textWidth(sub) + 7);
		final int controlsW = MUSIC_BTN_W * 3 + 4;
		final int sleeveRightPad = (MUSIC_DISC_SIZE / 2) + 8; // clears left edge of vinyl disc cleanly
		musicTrayW = Math.max(154, 10 + textW + 10 + controlsW + sleeveRightPad);
		musicTrayX = discCenterX - musicTrayW;
		musicBtnY = musicPillY + (MUSIC_PILL_H - MUSIC_BTN_H) / 2;
		musicNextX = musicDiscX - 7 - MUSIC_BTN_W;
		musicPlayX = musicNextX - 2 - MUSIC_BTN_W;
		musicPrevX = musicPlayX - 2 - MUSIC_BTN_W;

		final boolean discHov = inRect(mouseX, mouseY, musicDiscX - 4, musicPillY - 3, MUSIC_DISC_SIZE + 8, MUSIC_PILL_H + 6);
		final boolean expandedHov = musicExpand > 0.12F
			&& inRect(mouseX, mouseY, musicTrayX - 4, musicPillY - 4, (musicDiscX + MUSIC_DISC_SIZE + 4) - (musicTrayX - 4), MUSIC_PILL_H + 8);
		final boolean hovered = discHov || expandedHov;
		if (hovered) {
			musicHoverHoldUntilNanos = now + MUSIC_HOLD_NANOS;
		}
		final boolean peeking = now < musicPeekUntilNanos;
		final boolean holding = now < musicHoverHoldUntilNanos;
		final float targetExpand = (hovered || holding || peeking) ? 1.0F : 0.0F;
		musicExpand += (targetExpand - musicExpand) * Math.min(1.0F, dt * 13.0F);
		if (Math.abs(targetExpand - musicExpand) < 0.004F) {
			musicExpand = targetExpand;
		}

		// Slide-out smoked-glass sleeve clipped smoothly behind the right-side vinyl center
		final int sleeveY0 = musicPillY + MUSIC_SLEEVE_INSET_Y;
		final int sleeveY1 = musicPillY + MUSIC_PILL_H - MUSIC_SLEEVE_INSET_Y;
		musicBtnY = sleeveY0 + ((sleeveY1 - sleeveY0) - MUSIC_BTN_H) / 2;
		if (musicExpand > 0.01F) {
			final int visibleW = Math.max(1, Math.round(musicTrayW * musicExpand));
			final int clipX0 = discCenterX - visibleW;
			final int slideOffset = musicTrayW - visibleW;
			d.enableScissor(clipX0, sleeveY0, discCenterX, sleeveY1);
			final int sleeveX = musicTrayX + slideOffset;
			d.panel(
				sleeveX, sleeveY0, sleeveX + musicTrayW, sleeveY1,
				VermeilTheme.surfaceDrawer(),
				hovered ? VermeilTheme.borderStrong() : VermeilTheme.border()
			);

			final int textX = sleeveX + 9;
			d.text(track.title(), textX, sleeveY0 + 5, VermeilTheme.textBright(), false);
			final int dotCol = showAsPlaying ? VermeilTheme.accent() : VermeilTheme.textFaint();
			d.fill(textX, sleeveY0 + 17, textX + 4, sleeveY0 + 21, dotCol);
			d.text(sub, textX + 7, sleeveY0 + 15, showAsPlaying ? VermeilTheme.textMuted() : VermeilTheme.textFaint(), false);

			final int prevX = musicPrevX + slideOffset;
			final int playX = musicPlayX + slideOffset;
			final int nextX = musicNextX + slideOffset;
			drawMusicBtn(d, prevX, musicBtnY, hovered && inRect(mouseX, mouseY, musicPrevX, musicBtnY, MUSIC_BTN_W, MUSIC_BTN_H), false, -1);
			drawMusicBtn(d, playX, musicBtnY, hovered && inRect(mouseX, mouseY, musicPlayX, musicBtnY, MUSIC_BTN_W, MUSIC_BTN_H), showAsPlaying, 0);
			drawMusicBtn(d, nextX, musicBtnY, hovered && inRect(mouseX, mouseY, musicNextX, musicBtnY, MUSIC_BTN_W, MUSIC_BTN_H), false, 1);
			d.disableScissor();
		}

		// Floating spinning pixel-art Obsidian Vinyl disc (always on top, zero box at rest)
		final float angle = VermeilLobbyMusic.updateAndGetVinylAngle(this.minecraft);
		final int discTint = (playing || hovered) ? 0xFFFFFFFF : 0xB8CDD4E6;
		d.blitRotated(
			VermeilLobbyMusic.VINYL_TEXTURE,
			(float) discCenterX,
			discCenterY,
			MUSIC_DISC_SIZE, 128, 128, angle, discTint
		);

		// Compact status pip on the disc corner only when paused/muted and collapsed
		if (!showAsPlaying && musicExpand < 0.25F) {
			final int pipX = musicDiscX + MUSIC_DISC_SIZE - 9;
			final int pipY = musicPillY + MUSIC_PILL_H - 10;
			d.fill(pipX, pipY, pipX + 9, pipY + 9, 0xE00D0D14);
			d.outline(pipX, pipY, pipX + 9, pipY + 9, VermeilTheme.borderStrong());
			if (muted) {
				// Crisp muted slash bar
				d.fill(pipX + 2, pipY + 4, pipX + 7, pipY + 5, VermeilTheme.textMuted());
			} else {
				// Crisp pause bars ||
				d.fill(pipX + 2, pipY + 2, pipX + 4, pipY + 7, VermeilTheme.textBright());
				d.fill(pipX + 5, pipY + 2, pipX + 7, pipY + 7, VermeilTheme.textBright());
			}
		}
	}

	private static void drawMusicBtn(
		final VermeilDraw d,
		final int x,
		final int y,
		final boolean hovered,
		final boolean playing,
		final int kind
	) {
		final int bg = hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfaceSunken();
		final int border = hovered
			? (kind == 0 ? VermeilTheme.accent() : VermeilTheme.borderStrong())
			: VermeilTheme.border();
		d.fill(x, y, x + MUSIC_BTN_W, y + MUSIC_BTN_H, bg);
		d.outline(x, y, x + MUSIC_BTN_W, y + MUSIC_BTN_H, border);

		final int fg = hovered
			? (kind == 0 ? VermeilTheme.accent() : VermeilTheme.textBright())
			: VermeilTheme.textMuted();
		final int cx = x + MUSIC_BTN_W / 2;
		final int cy = y + MUSIC_BTN_H / 2;

		if (kind < 0) {
			// Prev icon: |<
			d.fill(cx - 4, cy - 3, cx - 3, cy + 4, fg);
			d.fill(cx - 1, cy - 1, cx, cy + 2, fg);
			d.fill(cx, cy - 2, cx + 1, cy + 3, fg);
			d.fill(cx + 1, cy - 3, cx + 3, cy + 4, fg);
		} else if (kind > 0) {
			// Next icon: >|
			d.fill(cx - 3, cy - 3, cx - 1, cy + 4, fg);
			d.fill(cx - 1, cy - 2, cx, cy + 3, fg);
			d.fill(cx, cy - 1, cx + 1, cy + 2, fg);
			d.fill(cx + 3, cy - 3, cx + 4, cy + 4, fg);
		} else if (playing) {
			// Pause icon: ||
			d.fill(cx - 3, cy - 3, cx - 1, cy + 4, fg);
			d.fill(cx + 1, cy - 3, cx + 3, cy + 4, fg);
		} else {
			// Play icon: >
			d.fill(cx - 2, cy - 3, cx, cy + 4, fg);
			d.fill(cx, cy - 2, cx + 2, cy + 3, fg);
			d.fill(cx + 2, cy - 1, cx + 3, cy + 2, fg);
		}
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
