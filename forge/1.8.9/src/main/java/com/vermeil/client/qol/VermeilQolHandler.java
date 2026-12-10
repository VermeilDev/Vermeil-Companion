package com.vermeil.client.qol;

import com.vermeil.client.VermeilSettingsStore;
import com.vermeil.client.gui.VermeilDraw;
import com.vermeil.client.gui.VermeilTheme;
import com.vermeil.client.gui.diorama.TitleDioramaRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.client.event.FOVUpdateEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderBlockOverlayEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

/**
 * Unified QoL &amp; Minimal Info Pill HUD handler for Minecraft 1.8.9 (Forge):
 * <ul>
 *   <li><b>Smooth Zoom (Hold C + scroll wheel)</b> via {@link FOVUpdateEvent} &amp; {@link MouseEvent}</li>
 *   <li><b>Fullbright</b> with automatic user gamma save/restore</li>
 *   <li><b>Low Fire</b> via {@link RenderBlockOverlayEvent}</li>
 *   <li><b>Minimal Info Pill HUD</b> via {@link RenderGameOverlayEvent.Post} (zero per-frame allocations)</li>
 * </ul>
 */
public final class VermeilQolHandler {
	public static final VermeilQolHandler INSTANCE = new VermeilQolHandler();

	private float currentZoomFactor = 1.0F;
	private float scrollTargetFov = -1.0F;
	private boolean wasZooming;
	private boolean savedSmoothCamera;

	private boolean fullbrightApplied;
	private float savedGamma = 1.0F;

	private long lastHudBuildMs;
	private String cachedHudLine = "";

	private VermeilQolHandler() {
	}

	@SubscribeEvent
	public void onClientTick(final TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END) {
			return;
		}
		VermeilSettingsStore.tickSync();

		Minecraft mc = Minecraft.getMinecraft();
		if (mc == null || mc.gameSettings == null) {
			return;
		}
		if (mc.theWorld != null) {
			TitleDioramaRenderer.releaseWhenInWorld();
		} else if (mc.getTextureManager() != null) {
			// Advance animated block sprites (campfire fire, water) live on the Title Screen!
			mc.getTextureManager().tick();
		}

		// Sync Fullbright cleanly while preserving user's real gammaSetting
		boolean wantFullbright = VermeilSettingsStore.isFullbrightEnabled();
		if (wantFullbright && !fullbrightApplied) {
			savedGamma = mc.gameSettings.gammaSetting;
			mc.gameSettings.gammaSetting = 12.0F;
			fullbrightApplied = true;
		} else if (!wantFullbright && fullbrightApplied) {
			mc.gameSettings.gammaSetting = savedGamma;
			fullbrightApplied = false;
		} else if (wantFullbright && mc.gameSettings.gammaSetting < 11.5F) {
			mc.gameSettings.gammaSetting = 12.0F;
		}

		// Smooth camera restore when zoom is released or GUI opens
		boolean zooming = isZoomHeld(mc);
		if (zooming && !wasZooming) {
			savedSmoothCamera = mc.gameSettings.smoothCamera;
			mc.gameSettings.smoothCamera = true;
			scrollTargetFov = VermeilSettingsStore.getZoomFov();
			wasZooming = true;
		} else if (!zooming && wasZooming) {
			mc.gameSettings.smoothCamera = savedSmoothCamera;
			scrollTargetFov = -1.0F;
			wasZooming = false;
		}
	}

	private boolean isZoomHeld(final Minecraft mc) {
		return mc != null
			&& mc.theWorld != null
			&& mc.currentScreen == null
			&& VermeilSettingsStore.isZoomEnabled()
			&& Keyboard.isKeyDown(Keyboard.KEY_C);
	}

	@SubscribeEvent
	public void onMouse(final MouseEvent event) {
		if (event.dwheel == 0) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		if (!isZoomHeld(mc)) {
			return;
		}
		if (scrollTargetFov < 0.0F) {
			scrollTargetFov = VermeilSettingsStore.getZoomFov();
		}
		float step = event.dwheel > 0 ? -2.5F : 2.5F;
		scrollTargetFov = MathHelper.clamp_float(scrollTargetFov + step, 6.0F, 55.0F);
		event.setCanceled(true);
	}

	@SubscribeEvent
	public void onFovUpdate(final FOVUpdateEvent event) {
		Minecraft mc = Minecraft.getMinecraft();
		boolean zooming = isZoomHeld(mc);
		float baseFov = (mc != null && mc.gameSettings != null && mc.gameSettings.fovSetting > 10.0F)
			? mc.gameSettings.fovSetting
			: 70.0F;
		float targetFov = scrollTargetFov > 0.0F ? scrollTargetFov : VermeilSettingsStore.getZoomFov();
		float desiredFactor = zooming ? MathHelper.clamp_float(targetFov / baseFov, 0.08F, 0.90F) : 1.0F;

		currentZoomFactor += (desiredFactor - currentZoomFactor) * 0.24F;
		if (!zooming && Math.abs(currentZoomFactor - 1.0F) < 0.004F) {
			currentZoomFactor = 1.0F;
		}
		if (currentZoomFactor < 0.999F) {
			event.newfov = event.newfov * currentZoomFactor;
		}
	}

	@SubscribeEvent
	public void onRenderBlockOverlay(final RenderBlockOverlayEvent event) {
		if (event.overlayType != RenderBlockOverlayEvent.OverlayType.FIRE || !VermeilSettingsStore.isLowFireEnabled()) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		if (mc == null) {
			return;
		}
		event.setCanceled(true);
		renderLoweredFire(mc);
	}

	private static void renderLoweredFire(final Minecraft mc) {
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer wr = tess.getWorldRenderer();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 0.9F);
		GlStateManager.depthFunc(519);
		GlStateManager.depthMask(false);
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		float size = 1.0F;
		for (int i = 0; i < 2; i++) {
			GlStateManager.pushMatrix();
			TextureAtlasSprite sprite = mc.getTextureMapBlocks().getAtlasSprite("minecraft:blocks/fire_layer_1");
			mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
			float u0 = sprite.getMinU();
			float u1 = sprite.getMaxU();
			float v0 = sprite.getMinV();
			float v1 = sprite.getMaxV();
			float x0 = (0.0F - size) / 2.0F;
			float x1 = x0 + size;
			float y0 = 0.0F - size / 2.0F;
			float y1 = y0 + size;
			float z = -0.5F;
			// Lower fire by 0.28 blocks so crosshairs and combat view stay completely clear
			GlStateManager.translate((float) (-(i * 2 - 1)) * 0.24F, -0.58F, 0.0F);
			GlStateManager.rotate((float) (i * 2 - 1) * 10.0F, 0.0F, 1.0F, 0.0F);
			wr.begin(7, DefaultVertexFormats.POSITION_TEX);
			wr.pos(x0, y0, z).tex(u1, v1).endVertex();
			wr.pos(x1, y0, z).tex(u0, v1).endVertex();
			wr.pos(x1, y1, z).tex(u0, v0).endVertex();
			wr.pos(x0, y1, z).tex(u1, v0).endVertex();
			tess.draw();
			GlStateManager.popMatrix();
		}
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.disableBlend();
		GlStateManager.depthMask(true);
		GlStateManager.depthFunc(515);
	}

	@SubscribeEvent
	public void onRenderHud(final RenderGameOverlayEvent.Post event) {
		if (event.type != RenderGameOverlayEvent.ElementType.ALL || !VermeilSettingsStore.isHudEnabled()) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		if (mc == null || mc.thePlayer == null || mc.theWorld == null || mc.gameSettings.showDebugInfo) {
			return;
		}

		long now = System.currentTimeMillis();
		if (now - lastHudBuildMs >= 200L) {
			lastHudBuildMs = now;
			cachedHudLine = buildHudText(mc);
		}
		if (cachedHudLine.isEmpty()) {
			return;
		}

		VermeilDraw d = new VermeilDraw(mc, mc.fontRendererObj);
		int padX = 7;
		int w = d.textWidth(cachedHudLine) + padX * 2 + 2;
		int h = 18;
		int x = 8;
		int y = 8;

		d.fill(x, y, x + w, y + h, VermeilTheme.surfaceHud());
		d.outline(x, y, x + w, y + h, VermeilTheme.border());
		d.fill(x, y + 1, x + 2, y + h - 1, VermeilTheme.accent());
		d.text(cachedHudLine, x + padX + 1, y + 5, VermeilTheme.textBright(), true);
	}

	private static String buildHudText(final Minecraft mc) {
		StringBuilder sb = new StringBuilder(64);
		if (VermeilSettingsStore.isHudShowFps()) {
			sb.append(Minecraft.getDebugFPS()).append(" FPS");
		}
		if (VermeilSettingsStore.isHudShowCoords()) {
			if (sb.length() > 0) sb.append("  |  ");
			sb.append(MathHelper.floor_double(mc.thePlayer.posX)).append(", ")
				.append(MathHelper.floor_double(mc.thePlayer.posY)).append(", ")
				.append(MathHelper.floor_double(mc.thePlayer.posZ));
		}
		if (VermeilSettingsStore.isHudShowFacing()) {
			if (sb.length() > 0) sb.append("  |  ");
			int dir = MathHelper.floor_double((double) (mc.thePlayer.rotationYaw * 4.0F / 360.0F) + 0.5D) & 3;
			String[] dirs = {"S", "W", "N", "E"};
			sb.append(dirs[dir]);
		}
		if (VermeilSettingsStore.isHudShowBiome()) {
			if (sb.length() > 0) sb.append("  |  ");
			BlockPos pos = new BlockPos(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ);
			BiomeGenBase biome = mc.theWorld.getBiomeGenForCoords(pos);
			sb.append(biome != null ? biome.biomeName : "Unknown");
		}
		if (VermeilSettingsStore.isHudShowTime()) {
			if (sb.length() > 0) sb.append("  |  ");
			long ticks = (mc.theWorld.getWorldTime() + 6000L) % 24000L;
			int hour = (int) (ticks / 1000L);
			int min = (int) ((ticks % 1000L) * 60L / 1000L);
			sb.append(String.format("%02d:%02d", hour, min));
		}
		return sb.toString();
	}
}
