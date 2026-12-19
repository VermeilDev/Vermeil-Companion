package com.vermeil.client.gui;

import com.vermeil.VermeilMod;
import com.vermeil.client.VermeilSettingsHook;
import com.vermeil.client.VermeilSettingsStore;
import com.vermeil.client.gui.diorama.TitleDioramaRenderer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.GuiModList;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.Project;

/**
 * Custom Obsidian Studio Title Screen for Minecraft 1.8.9 (Forge):
 * full-screen depth-tested 3D voxel diorama + live mouse-tracking 3D player with custom cape +
 * smooth horizontal vignette + left nav rail + top-right Lang / Scene / Profile chips.
 */
public class VermeilTitleScreen extends GuiScreen {
	private static final String[] SCENE_ORDER = {"cherry-grove", "snowy-village", "lush-cave", "panorama"};
	private static final String[] SCENE_LABELS = {"Twilight Shrine", "Snowy Village", "Lush Cave", "Vanilla"};

	private static final ResourceLocation[] PANORAMA_PATHS = {
		new ResourceLocation("textures/gui/title/background/panorama_0.png"),
		new ResourceLocation("textures/gui/title/background/panorama_1.png"),
		new ResourceLocation("textures/gui/title/background/panorama_2.png"),
		new ResourceLocation("textures/gui/title/background/panorama_3.png"),
		new ResourceLocation("textures/gui/title/background/panorama_4.png"),
		new ResourceLocation("textures/gui/title/background/panorama_5.png")
	};

	private static final int EMBER_COUNT = 28;
	private static final float[] EMBER_X = new float[EMBER_COUNT];
	private static final float[] EMBER_Y = new float[EMBER_COUNT];
	private static final float[] EMBER_SPD = new float[EMBER_COUNT];
	private static final float[] EMBER_PHASE = new float[EMBER_COUNT];
	private static final int[] EMBER_SZ = new int[EMBER_COUNT];

	static {
		Random rng = new Random(0x5645524DL);
		for (int i = 0; i < EMBER_COUNT; i++) {
			EMBER_X[i] = rng.nextFloat();
			EMBER_Y[i] = rng.nextFloat();
			EMBER_SPD[i] = 0.015F + rng.nextFloat() * 0.032F;
			EMBER_PHASE[i] = rng.nextFloat() * 6.283F;
			EMBER_SZ[i] = rng.nextBoolean() ? 2 : 1;
		}
	}

	private static final class NavItem {
		final String label;
		final boolean primary;
		final Runnable action;
		int x, y, w, h;

		NavItem(final String label, final boolean primary, final Runnable action) {
			this.label = label;
			this.primary = primary;
			this.action = action;
		}
	}

	private final List<NavItem> navItems = new ArrayList<NavItem>();
	private float panoramaTimer;
	private int railX, railTopY, railBotY;
	private int langX, langY, langW, langH;
	private int sceneX, sceneY, sceneW, sceneH;
	private int profileX, profileY, profileW, profileH;

	@Override
	public void initGui() {
		navItems.clear();
		navItems.add(new NavItem("PLAY", true, new Runnable() {
			@Override public void run() { mc.displayGuiScreen(new VermeilWorldSelectScreen(VermeilTitleScreen.this)); }
		}));
		navItems.add(new NavItem("MULTIPLAYER", false, new Runnable() {
			@Override public void run() { mc.displayGuiScreen(new VermeilMultiplayerScreen(VermeilTitleScreen.this)); }
		}));
		navItems.add(new NavItem("MODS", false, new Runnable() {
			@Override public void run() { mc.displayGuiScreen(new GuiModList(VermeilTitleScreen.this)); }
		}));
		navItems.add(new NavItem("SETTINGS", false, new Runnable() {
			@Override public void run() { mc.displayGuiScreen(new VermeilSettingsScreen(VermeilTitleScreen.this)); }
		}));
		navItems.add(new NavItem("QUIT", false, new Runnable() {
			@Override public void run() { mc.shutdown(); }
		}));

		railX = Math.max(22, Math.min(36, this.width / 22));
		int totalH = 0;
		for (int i = 0; i < navItems.size(); i++) {
			totalH += (navItems.get(i).primary ? 26 : 20) + (i < navItems.size() - 1 ? 3 : 0);
		}
		int curY = Math.max(92, this.height - totalH - 42);
		railTopY = curY;
		for (NavItem item : navItems) {
			item.x = railX + 8;
			item.y = curY;
			item.w = 136;
			item.h = item.primary ? 26 : 20;
			curY += item.h + 3;
		}
		railBotY = curY - 3;
		layoutTopChips();
	}

	private void layoutTopChips() {
		String user = (mc != null && mc.getSession() != null) ? mc.getSession().getUsername() : "Player";
		String sceneLabel = currentSceneLabel();
		profileH = 20;
		profileW = Math.max(108, fontRendererObj.getStringWidth(user + "  Config") + 32);
		profileX = this.width - profileW - 14;
		profileY = 14;

		sceneH = 20;
		sceneW = Math.max(76, fontRendererObj.getStringWidth(sceneLabel) + 22);
		sceneX = profileX - sceneW - 6;
		sceneY = 14;

		langH = 20;
		langW = 36;
		langX = sceneX - langW - 6;
		langY = 14;
	}

	private String currentSceneLabel() {
		String id = VermeilSettingsStore.getTitleScene();
		for (int i = 0; i < SCENE_ORDER.length; i++) {
			if (SCENE_ORDER[i].equals(id)) {
				return SCENE_LABELS[i];
			}
		}
		return SCENE_LABELS[0];
	}

	private void cycleScene() {
		String cur = VermeilSettingsStore.getTitleScene();
		int idx = 0;
		for (int i = 0; i < SCENE_ORDER.length; i++) {
			if (SCENE_ORDER[i].equals(cur)) {
				idx = (i + 1) % SCENE_ORDER.length;
				break;
			}
		}
		VermeilSettingsStore.setTitleScene(SCENE_ORDER[idx]);
		layoutTopChips();
	}

	@Override
	public void updateScreen() {
		panoramaTimer += 1.0F;
	}

	private void clickSound() {
		if (this.mc != null) {
			this.mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1.0F));
		}
	}

	@Override
	protected void mouseClicked(final int mouseX, final int mouseY, final int mouseButton) throws java.io.IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		if (mouseButton != 0) {
			return;
		}
		for (NavItem item : navItems) {
			if (inRect(mouseX, mouseY, item.x, item.y, item.w, item.h)) {
				clickSound();
				item.action.run();
				return;
			}
		}
		if (inRect(mouseX, mouseY, langX, langY, langW, langH)) {
			clickSound();
			mc.displayGuiScreen(new VermeilSettingsScreen(this, VermeilSettingsScreen.CAT_LANGUAGE, false));
			return;
		}
		if (inRect(mouseX, mouseY, sceneX, sceneY, sceneW, sceneH)) {
			clickSound();
			cycleScene();
			return;
		}
		if (inRect(mouseX, mouseY, profileX, profileY, profileW, profileH)) {
			clickSound();
			mc.displayGuiScreen(new VermeilSettingsScreen(this));
		}
	}

	@Override
	protected void keyTyped(final char typedChar, final int keyCode) throws java.io.IOException {
		if (keyCode == Keyboard.KEY_RSHIFT) {
			if (VermeilSettingsHook.tryConsumeRShift()) {
				clickSound();
				mc.displayGuiScreen(new VermeilSettingsScreen(this));
			}
			return;
		}
		if (keyCode == Keyboard.KEY_TAB) {
			if (VermeilSettingsHook.tryConsumeTab()) {
				clickSound();
				cycleScene();
			}
		}
	}

	@Override
	public void drawScreen(final int mouseX, final int mouseY, final float partialTicks) {
		renderBackdrop(mouseX, mouseY, partialTicks, true);
		layoutTopChips();

		VermeilDraw d = new VermeilDraw(mc, fontRendererObj);

		// Top-left Vermeil Wordmark
		int brandY = 16;
		d.fill(railX, brandY + 1, railX + 3, brandY + 25, VermeilTheme.accent());
		d.scaledText("VERMEIL", railX + 10, brandY, VermeilTheme.textBright(), 1.55F, true);
		d.text("Minecraft 1.8.9 · v" + VermeilMod.VERSION, railX + 10, brandY + 17, 0xCCCDD4E6, true);

		// Top-right Lang + Scene + Profile chips
		boolean langHov = inRect(mouseX, mouseY, langX, langY, langW, langH);
		d.fill(langX, langY, langX + langW, langY + langH, langHov ? VermeilTheme.surfaceRaised() : VermeilTheme.surfaceHud());
		d.outline(langX, langY, langX + langW, langY + langH, langHov ? VermeilTheme.accent() : VermeilTheme.border());
		d.text("Lang", langX + (langW - d.textWidth("Lang")) / 2, langY + 6, langHov ? VermeilTheme.textBright() : VermeilTheme.text(), true);

		boolean scHov = inRect(mouseX, mouseY, sceneX, sceneY, sceneW, sceneH);
		d.fill(sceneX, sceneY, sceneX + sceneW, sceneY + sceneH, scHov ? VermeilTheme.surfaceRaised() : VermeilTheme.surfaceHud());
		d.outline(sceneX, sceneY, sceneX + sceneW, sceneY + sceneH, scHov ? VermeilTheme.accent() : VermeilTheme.border());
		d.fill(sceneX + 7, sceneY + 8, sceneX + 11, sceneY + 12, VermeilTheme.accent());
		d.text(currentSceneLabel(), sceneX + 15, sceneY + 6, scHov ? VermeilTheme.textBright() : VermeilTheme.text(), true);

		boolean profHov = inRect(mouseX, mouseY, profileX, profileY, profileW, profileH);
		d.fill(profileX, profileY, profileX + profileW, profileY + profileH, profHov ? VermeilTheme.surfaceRaised() : VermeilTheme.surfaceHud());
		d.outline(profileX, profileY, profileX + profileW, profileY + profileH, profHov ? VermeilTheme.accent() : VermeilTheme.border());
		d.fill(profileX, profileY + 1, profileX + 2, profileY + profileH - 1, VermeilTheme.accent());
		d.playerFace(TitleDioramaRenderer.getPlayerSkinLocation(mc), profileX + 6, profileY + 4, 12);
		String user = (mc != null && mc.getSession() != null) ? mc.getSession().getUsername() : "Player";
		d.text(user, profileX + 22, profileY + 6, VermeilTheme.textBright(), true);
		int cfgW = d.textWidth("Config");
		d.text("Config", profileX + profileW - cfgW - 7, profileY + 6, VermeilTheme.accent(), true);

		// Ornamental left hairline rail
		int lineCol = 0x44C8D4EE;
		d.fill(railX, railTopY + 2, railX + 1, railBotY + 6, lineCol);
		d.fill(railX + 1, railTopY + 2, railX + 5, railTopY + 3, lineCol);
		d.fill(railX + 1, railBotY + 5, railX + 7, railBotY + 6, lineCol);
		d.outline(railX + 7, railBotY + 3, railX + 12, railBotY + 8, lineCol);

		for (NavItem item : navItems) {
			boolean hov = inRect(mouseX, mouseY, item.x, item.y, item.w, item.h);
			d.openNavItem(item.x, item.y, item.w, item.h, item.label, item.primary, hov);
		}

		// Bottom hotkey hints & legal footer
		int footY = this.height - 19;
		int hx = railX;
		d.text("Settings", hx, footY, 0xAACDD4E6, true);
		hx += d.textWidth("Settings") + 5;
		int k1w = d.textWidth("RShift") + 8;
		d.fill(hx, footY - 2, hx + k1w, footY + 10, VermeilTheme.surfaceHud());
		d.outline(hx, footY - 2, hx + k1w, footY + 10, VermeilTheme.border());
		d.text("RShift", hx + 4, footY, VermeilTheme.textBright(), false);
		hx += k1w + 10;

		d.text("Scene", hx, footY, 0xAACDD4E6, true);
		hx += d.textWidth("Scene") + 5;
		int k2w = d.textWidth("Tab") + 8;
		d.fill(hx, footY - 2, hx + k2w, footY + 10, VermeilTheme.surfaceHud());
		d.outline(hx, footY - 2, hx + k2w, footY + 10, VermeilTheme.border());
		d.text("Tab", hx + 4, footY, VermeilTheme.textBright(), false);

		String legal = "Mojang AB · Vermeil Companion";
		d.text(legal, this.width - d.textWidth(legal) - 14, footY, 0x88CDD4E6, true);
	}

	/** Renders the live 3D voxel diorama (or vanilla panorama) + smooth gradient vignette. */
	public void renderBackdrop(final int mouseX, final int mouseY, final float partialTicks, final boolean showPlayer) {
		String sceneId = VermeilSettingsStore.getTitleScene();
		VermeilDraw d = new VermeilDraw(mc, fontRendererObj);

		if (TitleDioramaRenderer.isDioramaScene(sceneId)) {
			float normX = ((mouseX / (float) Math.max(1, this.width)) - 0.5F) * 2.0F;
			float normY = ((mouseY / (float) Math.max(1, this.height)) - 0.5F) * 2.0F;
			TitleDioramaRenderer.render(
				mc,
				sceneId,
				normX,
				normY,
				showPlayer && VermeilSettingsStore.isTitlePlayerEnabled(),
				VermeilSettingsStore.isMenuEmbersEnabled()
			);
			// Ultra-smooth directional left vignette so nav rail stays razor-sharp without any hard seam!
			d.gradientH(0, 0, Math.min(this.width, Math.max(220, this.width / 3)), this.height, 0x7A070912, 0x00070912);
			return;
		}

		// Vanilla Panorama fallback with smooth vignette + optional embers
		renderPanoramaCube(partialTicks);
		d.fill(0, 0, this.width, this.height, 0x48080A12);
		d.gradientH(0, 0, Math.min(this.width, Math.max(240, this.width / 3)), this.height, 0x78080A12, 0x00080A12);

		if (VermeilSettingsStore.isMenuEmbersEnabled()) {
			float t = (System.currentTimeMillis() % 600000L) / 1000.0F;
			int accentRgb = VermeilTheme.accent() & 0x00FFFFFF;
			for (int i = 0; i < EMBER_COUNT; i++) {
				float yNorm = 1.0F - ((EMBER_Y[i] + t * EMBER_SPD[i]) % 1.0F);
				float xNorm = (EMBER_X[i] + (float) Math.sin(t * 0.7F + EMBER_PHASE[i]) * 0.018F + 1.0F) % 1.0F;
				int px = Math.round(xNorm * this.width);
				int py = Math.round(yNorm * this.height);
				float edgeFade = Math.min(1.0F, Math.min(yNorm * 4.0F, (1.0F - yNorm) * 4.0F));
				int alpha = Math.max(20, Math.min(175, Math.round(edgeFade * 150.0F)));
				int sz = EMBER_SZ[i];
				d.fill(px, py, px + sz, py + sz, (alpha << 24) | accentRgb);
			}
		}
	}

	private void renderPanoramaCube(final float partialTicks) {
		GlStateManager.disableAlpha();
		GlStateManager.matrixMode(GL11.GL_PROJECTION);
		GlStateManager.pushMatrix();
		GlStateManager.loadIdentity();
		Project.gluPerspective(85.0F, (float) this.width / (float) Math.max(1, this.height), 0.05F, 10.0F);
		GlStateManager.matrixMode(GL11.GL_MODELVIEW);
		GlStateManager.pushMatrix();
		GlStateManager.loadIdentity();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.rotate(180.0F, 1.0F, 0.0F, 0.0F);
		GlStateManager.enableBlend();
		GlStateManager.disableCull();
		GlStateManager.depthMask(false);
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

		GlStateManager.rotate((float) Math.sin((panoramaTimer + partialTicks) / 400.0F) * 25.0F + 20.0F, 1.0F, 0.0F, 0.0F);
		GlStateManager.rotate(-(panoramaTimer + partialTicks) * 0.1F, 0.0F, 1.0F, 0.0F);

		Tessellator tess = Tessellator.getInstance();
		WorldRenderer wr = tess.getWorldRenderer();
		for (int face = 0; face < 6; face++) {
			GlStateManager.pushMatrix();
			if (face == 1) GlStateManager.rotate(90.0F, 0.0F, 1.0F, 0.0F);
			if (face == 2) GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
			if (face == 3) GlStateManager.rotate(-90.0F, 0.0F, 1.0F, 0.0F);
			if (face == 4) GlStateManager.rotate(90.0F, 1.0F, 0.0F, 0.0F);
			if (face == 5) GlStateManager.rotate(-90.0F, 1.0F, 0.0F, 0.0F);

			this.mc.getTextureManager().bindTexture(PANORAMA_PATHS[face]);
			wr.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR);
			wr.pos(-1.0D, -1.0D, 1.0D).tex(0.0D, 0.0D).color(255, 255, 255, 255).endVertex();
			wr.pos(1.0D, -1.0D, 1.0D).tex(1.0D, 0.0D).color(255, 255, 255, 255).endVertex();
			wr.pos(1.0D, 1.0D, 1.0D).tex(1.0D, 1.0D).color(255, 255, 255, 255).endVertex();
			wr.pos(-1.0D, 1.0D, 1.0D).tex(0.0D, 1.0D).color(255, 255, 255, 255).endVertex();
			tess.draw();
			GlStateManager.popMatrix();
		}

		GlStateManager.depthMask(true);
		GlStateManager.enableCull();
		GlStateManager.enableAlpha();
		GlStateManager.matrixMode(GL11.GL_PROJECTION);
		GlStateManager.popMatrix();
		GlStateManager.matrixMode(GL11.GL_MODELVIEW);
		GlStateManager.popMatrix();
	}

	private static boolean inRect(final int mx, final int my, final int x, final int y, final int w, final int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}
}
