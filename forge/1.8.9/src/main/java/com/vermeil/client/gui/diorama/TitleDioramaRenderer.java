package com.vermeil.client.gui.diorama;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.vermeil.VermeilMod;
import com.vermeil.client.VermeilCape;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Map;
import java.util.Random;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.SkinManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.GLU;
import org.lwjgl.util.glu.Project;

/**
 * Full-screen 3D voxel diorama + live 3D player renderer for Minecraft 1.8.9 Title Screen:
 * renders directly inside {@code GuiScreen.drawScreen} using OpenGL depth-tested perspective
 * projection, authentic vanilla Moon &amp; Clouds textures, animated fire/water, wavy nature,
 * drifting 3D embers/petals/snow/spores, and the user's real skin + custom cape on a live
 * mouse-tracking {@link ModelPlayer}.
 */
public final class TitleDioramaRenderer {
	private static final int PARTICLE_COUNT = 64;
	private static final int EMITTER_PARTICLE_COUNT = 24;
	private static final int STAR_COUNT = 80;

	private static final ResourceLocation VANILLA_MOON_PHASES = new ResourceLocation("textures/environment/moon_phases.png");
	private static final ResourceLocation VANILLA_CLOUDS = new ResourceLocation("textures/environment/clouds.png");
	private static final ResourceLocation VANILLA_FIRE_TEX = new ResourceLocation("textures/blocks/fire_layer_0.png");
	private static final ResourceLocation DYNAMIC_MOON_TEX = new ResourceLocation(VermeilMod.MOD_ID, "dynamic/diorama_moon_189");

	private static String cachedSceneId;
	private static Object cachedModelManagerIdentity;
	private static DioramaScene cachedScene;
	private static DioramaMesh cachedMesh;
	private static boolean moonDynamicAttempted;
	private static boolean moonDynamicReady;
	private static boolean cloudMaskAttempted;
	private static int fireFrames = 32;
	private static boolean[] cloudMask;
	private static int cloudMaskW;
	private static int cloudMaskH;

	private static final ModelPlayer CLASSIC_MODEL = new ModelPlayer(0.0F, false);
	private static final ModelPlayer SLIM_MODEL = new ModelPlayer(0.0F, true);
	private static boolean skinRequested;
	private static volatile ResourceLocation resolvedSkin;
	private static volatile ResourceLocation resolvedMojangCape;
	private static volatile boolean resolvedSlim;

	private static float curHeadYaw;
	private static float curHeadPitch;
	private static float curCamParallaxX;
	private static float curCamParallaxY;
	private static final long START_NANOS = System.nanoTime();
	private static long lastFrameNanos = START_NANOS;

	private static final float[] STAR_AZ = new float[STAR_COUNT];
	private static final float[] STAR_EL = new float[STAR_COUNT];
	private static final float[] STAR_PH = new float[STAR_COUNT];
	private static final float[] STAR_SZ = new float[STAR_COUNT];

	private static final float[] PX = new float[PARTICLE_COUNT];
	private static final float[] PY = new float[PARTICLE_COUNT];
	private static final float[] PZ = new float[PARTICLE_COUNT];
	private static final float[] PVX = new float[PARTICLE_COUNT];
	private static final float[] PVY = new float[PARTICLE_COUNT];
	private static final float[] PVZ = new float[PARTICLE_COUNT];
	private static final float[] PPHASE = new float[PARTICLE_COUNT];
	private static final boolean[] PEMITTER = new boolean[PARTICLE_COUNT];
	private static boolean particlesSeededForScene;

	static {
		Random rng = new Random(0x5645524DL);
		for (int i = 0; i < STAR_COUNT; i++) {
			STAR_AZ[i] = rng.nextFloat() * (float) (Math.PI * 2.0);
			STAR_EL[i] = 0.18F + rng.nextFloat() * 1.15F;
			STAR_PH[i] = rng.nextFloat() * 6.283F;
			STAR_SZ[i] = 0.22F + rng.nextFloat() * 0.30F;
		}
		for (int i = 0; i < PARTICLE_COUNT; i++) {
			PVX[i] = (rng.nextFloat() - 0.5F) * 0.34F;
			PVY[i] = 0.42F + rng.nextFloat() * 0.48F;
			PVZ[i] = (rng.nextFloat() - 0.5F) * 0.34F;
			PPHASE[i] = rng.nextFloat() * 6.283F;
			PEMITTER[i] = i >= PARTICLE_COUNT - EMITTER_PARTICLE_COUNT;
		}
	}

	private TitleDioramaRenderer() {
	}

	public static boolean isDioramaScene(final String sceneId) {
		return "cherry-grove".equals(sceneId) || "snowy-village".equals(sceneId) || "lush-cave".equals(sceneId);
	}

	public static void releaseWhenInWorld() {
		if (cachedScene != null || cachedMesh != null) {
			cachedSceneId = null;
			cachedScene = null;
			cachedMesh = null;
			particlesSeededForScene = false;
		}
	}

	public static void invalidateCache() {
		cachedSceneId = null;
		cachedScene = null;
		cachedMesh = null;
		particlesSeededForScene = false;
		moonDynamicAttempted = false;
		moonDynamicReady = false;
		cloudMaskAttempted = false;
		cloudMask = null;
	}

	public static ResourceLocation getPlayerSkinLocation(final Minecraft mc) {
		ensureSkinLoaded(mc);
		if (resolvedSkin != null) {
			return resolvedSkin;
		}
		if (mc != null && mc.getSession() != null && mc.getSession().getProfile() != null && mc.getSession().getProfile().getId() != null) {
			return DefaultPlayerSkin.getDefaultSkin(mc.getSession().getProfile().getId());
		}
		return DefaultPlayerSkin.getDefaultSkinLegacy();
	}

	private static void ensureSkinLoaded(final Minecraft mc) {
		if (skinRequested || mc == null || mc.getSession() == null) {
			return;
		}
		skinRequested = true;
		final GameProfile profile = mc.getSession().getProfile();
		if (profile == null) {
			return;
		}
		if (profile.getId() != null) {
			resolvedSkin = DefaultPlayerSkin.getDefaultSkin(profile.getId());
			resolvedSlim = "slim".equals(DefaultPlayerSkin.getSkinType(profile.getId()));
		}
		try {
			Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> cached = mc.getSkinManager().loadSkinFromCache(profile);
			if (cached != null && cached.containsKey(MinecraftProfileTexture.Type.SKIN)) {
				MinecraftProfileTexture tex = cached.get(MinecraftProfileTexture.Type.SKIN);
				resolvedSkin = mc.getSkinManager().loadSkin(tex, MinecraftProfileTexture.Type.SKIN);
				String model = tex.getMetadata("model");
				resolvedSlim = "slim".equals(model);
			}
			mc.getSkinManager().loadProfileTextures(profile, new SkinManager.SkinAvailableCallback() {
				@Override
				public void skinAvailable(
					final MinecraftProfileTexture.Type type,
					final ResourceLocation location,
					final MinecraftProfileTexture profileTexture
				) {
					if (type == MinecraftProfileTexture.Type.SKIN) {
						resolvedSkin = location;
						String model = profileTexture != null ? profileTexture.getMetadata("model") : null;
						resolvedSlim = "slim".equals(model);
					} else if (type == MinecraftProfileTexture.Type.CAPE) {
						resolvedMojangCape = location;
					}
				}
			}, false);
		} catch (Exception e) {
			VermeilMod.LOGGER.debug("Could not fetch profile skin on Title Screen", e);
		}
	}

	public static void render(
		final Minecraft mc,
		final String sceneId,
		final float normMouseX,
		final float normMouseY,
		final boolean showPlayer,
		final boolean showParticles
	) {
		if (mc == null || mc.displayWidth <= 0 || mc.displayHeight <= 0) {
			return;
		}
		ensureSceneAndMesh(mc, sceneId);
		ensureMoonTexture(mc);
		ensureCloudMask(mc);
		if (cachedScene == null || cachedMesh == null) {
			return;
		}

		DioramaScene scene = cachedScene;
		DioramaMesh mesh = cachedMesh;

		long now = System.nanoTime();
		float timeSec = (now - START_NANOS) / 1_000_000_000.0F;
		float dt = Math.min(0.05F, Math.max(0.001F, (now - lastFrameNanos) / 1_000_000_000.0F));
		lastFrameNanos = now;

		curCamParallaxX += (normMouseX - curCamParallaxX) * 0.08F;
		curCamParallaxY += (normMouseY - curCamParallaxY) * 0.08F;
		float swayYaw = (float) Math.sin(timeSec * 0.22) * 0.55F + curCamParallaxX * 0.95F;
		float swayPitch = (float) Math.cos(timeSec * 0.18) * 0.30F + curCamParallaxY * 0.55F;

		float yawDeg = scene.camBaseYawDeg + swayYaw;
		float pitchDeg = Math.max(-4.0F, Math.min(32.0F, scene.camBasePitchDeg + swayPitch));
		float yawRad = (float) Math.toRadians(yawDeg);
		float pitchRad = (float) Math.toRadians(pitchDeg);
		float horiz = (float) Math.cos(pitchRad) * scene.camDistance;
		float camX = scene.targetX + (float) Math.sin(yawRad) * horiz;
		float camY = scene.targetY + (float) Math.sin(pitchRad) * scene.camDistance;
		float camZ = scene.targetZ + (float) Math.cos(yawRad) * horiz;

		// Camera basis vectors (forward, right, up)
		float fx = scene.targetX - camX, fy = scene.targetY - camY, fz = scene.targetZ - camZ;
		float fLen = (float) Math.sqrt(fx * fx + fy * fy + fz * fz);
		if (fLen < 0.001F) fLen = 1.0F;
		fx /= fLen; fy /= fLen; fz /= fLen;
		float rx = -fz, ry = 0.0F, rz = fx;
		float rLen = (float) Math.sqrt(rx * rx + rz * rz);
		if (rLen < 0.001F) { rx = 1.0F; rz = 0.0F; rLen = 1.0F; }
		rx /= rLen; rz /= rLen;
		float ux = ry * fz - rz * fy;
		float uy = rz * fx - rx * fz;
		float uz = rx * fy - ry * fx;

		float warmthPulse = 0.96F + 0.04F * (float) Math.sin(timeSec * 2.3);

		// Save 2D GUI GL state & switch to 3D perspective
		GlStateManager.matrixMode(GL11.GL_PROJECTION);
		GlStateManager.pushMatrix();
		GlStateManager.loadIdentity();
		Project.gluPerspective(scene.camFovDeg, (float) mc.displayWidth / (float) Math.max(1, mc.displayHeight), 0.05F, 240.0F);

		GlStateManager.matrixMode(GL11.GL_MODELVIEW);
		GlStateManager.pushMatrix();
		GlStateManager.loadIdentity();
		GLU.gluLookAt(camX, camY, camZ, scene.targetX, scene.targetY, scene.targetZ, 0.0F, 1.0F, 0.0F);

		float clearR = ((scene.skyZenithRgb >> 16) & 0xFF) / 255.0F;
		float clearG = ((scene.skyZenithRgb >> 8) & 0xFF) / 255.0F;
		float clearB = (scene.skyZenithRgb & 0xFF) / 255.0F;
		GlStateManager.clearColor(clearR, clearG, clearB, 1.0F);
		GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);

		GlStateManager.enableDepth();
		GlStateManager.depthFunc(GL11.GL_LEQUAL);
		GlStateManager.depthMask(true);
		GlStateManager.disableLighting();
		GlStateManager.disableFog();
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
		GlStateManager.shadeModel(GL11.GL_SMOOTH);

		Tessellator tess = Tessellator.getInstance();
		WorldRenderer wr = tess.getWorldRenderer();

		// 1. Sky Dome + Twinkling Stars + Smooth Moon Radial Glow
		GlStateManager.disableTexture2D();
		GlStateManager.disableCull();
		GlStateManager.depthMask(false);
		wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
		drawSkyDomeAndStars(wr, scene, camX, camY, camZ, rx, ry, rz, ux, uy, uz, timeSec);
		tess.draw();

		// 1b. Authentic Vanilla Moon Texture
		GlStateManager.enableTexture2D();
		if (scene.showMoon) {
			mc.getTextureManager().bindTexture(moonDynamicReady ? DYNAMIC_MOON_TEX : VANILLA_MOON_PHASES);
			wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
			drawVanillaMoon(wr, camX, camY, camZ, rx, ry, rz, ux, uy, uz);
			tess.draw();
		}

		// 1c. True 3D extruded vanilla Minecraft Fancy Clouds (sampled directly from clouds.png!)
		if (scene.showClouds && cloudMask != null) {
			GlStateManager.disableTexture2D();
			wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
			drawFancy3DClouds(wr, scene, camX, camY, camZ, timeSec);
			tess.draw();
			GlStateManager.enableTexture2D();
		}

		// 2. Baked 3D Solid/Cutout Voxel Diorama
		GlStateManager.depthMask(true);
		GlStateManager.enableAlpha();
		GlStateManager.alphaFunc(GL11.GL_GREATER, 0.48F);
		mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
		if (mesh.solidVertexCount() > 0) {
			wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
			mesh.emitSolidCutout(wr, warmthPulse, timeSec, showParticles);
			tess.draw();
		}

		// 2b. Single crisp upright animated vanilla fire sprite per fire pit (zero multi-face clutter)
		if (!mesh.fireCenters().isEmpty()) {
			mc.getTextureManager().bindTexture(VANILLA_FIRE_TEX);
			wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
			drawAnimatedFireSprites(wr, mesh, rx, rz, timeSec);
			tess.draw();
		}

		// 3. Baked Translucent Blocks (Water, Stained Glass)
		GlStateManager.depthMask(false);
		GlStateManager.disableAlpha();
		if (mesh.translucentVertexCount() > 0) {
			wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
			mesh.emitTranslucent(wr, warmthPulse, timeSec, showParticles);
			tess.draw();
		}

		// 4. Player Contact Shadow + Campfire/Lantern Radial Halos + Cave Skylight Beam
		GlStateManager.disableTexture2D();
		wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
		if (showPlayer) {
			drawPlayerGroundShadow(wr, scene.playerX, scene.playerY + 0.015F, scene.playerZ);
		}
		for (DioramaScene.GlowHalo h : scene.halos) {
			drawRadialDisc(wr, h.x, h.y, h.z, rx, ry, rz, ux, uy, uz, h.radius, h.rgb, Math.round(h.alpha * warmthPulse * 255.0F));
		}
		if (scene.showSkylightBeam) {
			drawSkylightBeam(wr, scene, rx, ry, rz);
		}
		tess.draw();

		// 5. Drifting 3D World Particles (Cherry Petals, Campfire Smoke/Sparks, Snow, Cave Spores)
		if (showParticles) {
			updateParticles(scene, dt, timeSec);
			wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
			drawParticles(wr, scene, rx, ry, rz, ux, uy, uz, timeSec);
			tess.draw();
		}

		// 6. Live 3D Player standing beside campfire with real skin + Vermeil custom cape
		GlStateManager.enableTexture2D();
		GlStateManager.depthMask(true);
		GlStateManager.enableAlpha();
		GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
		if (showPlayer) {
			renderLivePlayer(mc, scene, normMouseX, normMouseY, timeSec);
		}

		// Restore 2D GUI GL state cleanly (clear depth so 2D UI never clips against 3D diorama)
		GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
		GlStateManager.disableLighting();
		GlStateManager.disableDepth();
		GlStateManager.enableCull();
		GlStateManager.enableTexture2D();
		GlStateManager.enableBlend();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.shadeModel(GL11.GL_FLAT);

		GlStateManager.matrixMode(GL11.GL_PROJECTION);
		GlStateManager.popMatrix();
		GlStateManager.matrixMode(GL11.GL_MODELVIEW);
		GlStateManager.popMatrix();
	}

	private static void ensureSceneAndMesh(final Minecraft mc, final String sceneId) {
		Object modelId = mc.getBlockRendererDispatcher().getBlockModelShapes().getModelManager();
		if (sceneId.equals(cachedSceneId) && modelId == cachedModelManagerIdentity && cachedMesh != null) {
			return;
		}
		cachedSceneId = sceneId;
		cachedModelManagerIdentity = modelId;
		particlesSeededForScene = false;
		if ("snowy-village".equals(sceneId)) {
			cachedScene = BuiltInDioramas.buildSnowyVillage();
		} else if ("lush-cave".equals(sceneId)) {
			cachedScene = BuiltInDioramas.buildLushCave();
		} else {
			cachedScene = BuiltInDioramas.buildTwilightShrine();
		}
		cachedMesh = DioramaMesh.bake(mc, cachedScene);
	}

	/** Extracts the crisp full-moon tile from vanilla 1.8.9 {@code moon_phases.png} with black halo stripped to alpha=0. */
	private static void ensureMoonTexture(final Minecraft mc) {
		if (moonDynamicAttempted) {
			return;
		}
		moonDynamicAttempted = true;
		try {
			IResource res = mc.getResourceManager().getResource(VANILLA_MOON_PHASES);
			if (res == null) return;
			BufferedImage src;
			try (InputStream in = res.getInputStream()) {
				src = ImageIO.read(in);
			}
			if (src == null) return;
			int tileW = src.getWidth() / 4;
			int tileH = src.getHeight() / 2;
			if (tileW <= 0 || tileH <= 0) return;
			DynamicTexture dyn = new DynamicTexture(tileW, tileH);
			int[] out = dyn.getTextureData();
			for (int y = 0; y < tileH; y++) {
				for (int x = 0; x < tileW; x++) {
					int px = src.getRGB(x, y);
					int r = (px >> 16) & 0xFF;
					int g = (px >> 8) & 0xFF;
					int b = px & 0xFF;
					int maxC = Math.max(r, Math.max(g, b));
					out[y * tileW + x] = maxC >= 64 ? (0xFF000000 | (r << 16) | (g << 8) | b) : 0x00000000;
				}
			}
			dyn.updateDynamicTexture();
			mc.getTextureManager().loadTexture(DYNAMIC_MOON_TEX, dyn);
			moonDynamicReady = true;
		} catch (Exception e) {
			VermeilMod.LOGGER.debug("Could not extract alpha moon texture", e);
		}
	}

	private static void renderLivePlayer(
		final Minecraft mc, final DioramaScene scene,
		final float normMouseX, final float normMouseY, final float timeSec
	) {
		ResourceLocation skin = getPlayerSkinLocation(mc);
		ModelPlayer model = resolvedSlim ? SLIM_MODEL : CLASSIC_MODEL;

		float targetHeadYaw = -normMouseX * 26.0F;
		float targetHeadPitch = normMouseY * 14.0F;
		curHeadYaw += (targetHeadYaw - curHeadYaw) * 0.14F;
		curHeadPitch += (targetHeadPitch - curHeadPitch) * 0.14F;

		GlStateManager.pushMatrix();
		GlStateManager.translate(scene.playerX, scene.playerY, scene.playerZ);
		// ModelPlayer faces -Z locally; rotate 180 deg so player faces +Z (camera), angled slightly toward the fire pit
		GlStateManager.rotate(180.0F - scene.playerYawDeg, 0.0F, 1.0F, 0.0F);
		// ModelPlayer in MC 1.8.9 has origin at Y=1.501 blocks and +Y pointing down!
		GlStateManager.translate(0.0F, 1.501F, 0.0F);
		GlStateManager.scale(-0.9375F, -0.9375F, 0.9375F);

		// Soft warm campfire directional lighting on the player
		GlStateManager.enableLighting();
		RenderHelper.enableStandardItemLighting();
		GlStateManager.color(1.0F, 0.96F, 0.90F, 1.0F);
		GlStateManager.disableCull();

		float s = 0.0625F;
		float idleArm = (float) Math.sin(timeSec * 1.4F) * 0.045F;
		float idleZ = 0.04F + (float) Math.cos(timeSec * 1.1F) * 0.025F;

		model.isSneak = false;
		model.isRiding = false;
		model.bipedHead.rotateAngleY = (float) Math.toRadians(curHeadYaw);
		model.bipedHead.rotateAngleX = (float) Math.toRadians(curHeadPitch);
		model.bipedHeadwear.rotateAngleY = model.bipedHead.rotateAngleY;
		model.bipedHeadwear.rotateAngleX = model.bipedHead.rotateAngleX;

		model.bipedBody.rotateAngleX = 0.0F; model.bipedBody.rotateAngleY = 0.0F; model.bipedBody.rotateAngleZ = 0.0F;
		model.bipedBodyWear.rotateAngleX = 0.0F; model.bipedBodyWear.rotateAngleY = 0.0F; model.bipedBodyWear.rotateAngleZ = 0.0F;

		model.bipedRightArm.rotateAngleX = idleArm; model.bipedRightArm.rotateAngleY = 0.0F; model.bipedRightArm.rotateAngleZ = idleZ;
		model.bipedRightArmwear.rotateAngleX = idleArm; model.bipedRightArmwear.rotateAngleY = 0.0F; model.bipedRightArmwear.rotateAngleZ = idleZ;

		model.bipedLeftArm.rotateAngleX = -idleArm; model.bipedLeftArm.rotateAngleY = 0.0F; model.bipedLeftArm.rotateAngleZ = -idleZ;
		model.bipedLeftArmwear.rotateAngleX = -idleArm; model.bipedLeftArmwear.rotateAngleY = 0.0F; model.bipedLeftArmwear.rotateAngleZ = -idleZ;

		model.bipedRightLeg.rotateAngleX = 0.0F; model.bipedRightLeg.rotateAngleY = 0.0F; model.bipedRightLeg.rotateAngleZ = 0.0F;
		model.bipedRightLegwear.rotateAngleX = 0.0F; model.bipedRightLegwear.rotateAngleY = 0.0F; model.bipedRightLegwear.rotateAngleZ = 0.0F;
		model.bipedLeftLeg.rotateAngleX = 0.0F; model.bipedLeftLeg.rotateAngleY = 0.0F; model.bipedLeftLeg.rotateAngleZ = 0.0F;
		model.bipedLeftLegwear.rotateAngleX = 0.0F; model.bipedLeftLegwear.rotateAngleY = 0.0F; model.bipedLeftLegwear.rotateAngleZ = 0.0F;

		mc.getTextureManager().bindTexture(skin);
		model.bipedHead.render(s);
		model.bipedHeadwear.render(s);
		model.bipedBody.render(s);
		model.bipedBodyWear.render(s);
		model.bipedRightArm.render(s);
		model.bipedRightArmwear.render(s);
		model.bipedLeftArm.render(s);
		model.bipedLeftArmwear.render(s);
		model.bipedRightLeg.render(s);
		model.bipedRightLegwear.render(s);
		model.bipedLeftLeg.render(s);
		model.bipedLeftLegwear.render(s);

		// Render Vermeil custom cape (or Mojang cape if enabled)
		ResourceLocation capeTex = null;
		if (VermeilCape.isActive()) {
			capeTex = VermeilCape.CAPE_ID;
		} else if (!VermeilCape.isCapeDisabled() && resolvedMojangCape != null) {
			capeTex = resolvedMojangCape;
		}
		if (capeTex != null) {
			GlStateManager.pushMatrix();
			GlStateManager.translate(0.0F, 0.0F, 0.125F);
			float flap = 8.0F + (float) Math.sin(timeSec * 1.6F) * 3.0F;
			GlStateManager.rotate(flap, 1.0F, 0.0F, 0.0F);
			GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
			mc.getTextureManager().bindTexture(capeTex);
			model.renderCape(s);
			GlStateManager.popMatrix();
		}

		RenderHelper.disableStandardItemLighting();
		GlStateManager.disableLighting();
		GlStateManager.popMatrix();
	}

	private static void drawSkyDomeAndStars(
		final WorldRenderer wr, final DioramaScene scene,
		final float camX, final float camY, final float camZ,
		final float rx, final float ry, final float rz,
		final float ux, final float uy, final float uz,
		final float timeSec
	) {
		int segs = 48;
		float r = 178.0F;
		int zenith = scene.skyZenithRgb, mid = scene.skyMidRgb, horizon = scene.skyHorizonRgb, fog = scene.fogRgb;
		int deepFog = darkenRgb(fog, 0.72F);
		float[] bandY = {112.0F, 44.0F, 12.0F, -2.0F, -24.0F, -82.0F};
		int[] bandCol = {zenith, mid, horizon, fog, fog, deepFog};

		for (int b = 0; b < bandY.length - 1; b++) {
			float y0 = camY + bandY[b], y1 = camY + bandY[b + 1];
			int c0 = bandCol[b], c1 = bandCol[b + 1];
			for (int s = 0; s < segs; s++) {
				float a0 = (float) (s * Math.PI * 2.0 / segs);
				float a1 = (float) ((s + 1) * Math.PI * 2.0 / segs);
				float x0 = camX + (float) Math.cos(a0) * r, z0 = camZ + (float) Math.sin(a0) * r;
				float x1 = camX + (float) Math.cos(a1) * r, z1 = camZ + (float) Math.sin(a1) * r;
				quadColor(wr, x0, y0, z0, c0, 255, x1, y0, z1, c0, 255, x1, y1, z1, c1, 255, x0, y1, z0, c1, 255);
			}
		}

		if (scene.showStars) {
			float sr = 166.0F;
			for (int i = 0; i < STAR_COUNT; i++) {
				float az = STAR_AZ[i], el = STAR_EL[i];
				float sx = camX + (float) (Math.cos(az) * Math.cos(el)) * sr;
				float sy = camY + (float) Math.sin(el) * sr;
				float sz = camZ + (float) (Math.sin(az) * Math.cos(el)) * sr;
				float twinkle = 0.50F + 0.50F * (float) Math.sin(timeSec * 1.4F + STAR_PH[i]);
				billboardColor(wr, sx, sy, sz, rx, ry, rz, ux, uy, uz, STAR_SZ[i], 0xDCE8FF, Math.round(twinkle * 185.0F));
			}
		}

		if (scene.showMoon) {
			float mx = camX + 3.5F, my = camY + 26.5F, mz = camZ - 156.0F;
			drawRadialDisc(wr, mx, my, mz, rx, ry, rz, ux, uy, uz, 22.0F, 0x6E8FD6, 22);
			drawRadialDisc(wr, mx, my, mz, rx, ry, rz, ux, uy, uz, 12.5F, 0x9CB8EE, 36);
			drawRadialDisc(wr, mx, my, mz, rx, ry, rz, ux, uy, uz, 7.2F, 0xD2E2FF, 48);
		}
	}

	private static void drawVanillaMoon(
		final WorldRenderer wr,
		final float camX, final float camY, final float camZ,
		final float rx, final float ry, final float rz,
		final float ux, final float uy, final float uz
	) {
		float cx = camX + 3.5F, cy = camY + 26.5F, cz = camZ - 154.0F;
		float half = 19.5F;
		float u1 = moonDynamicReady ? 1.0F : 0.25F;
		float v1 = moonDynamicReady ? 1.0F : 0.50F;
		float rX = rx * half, rY = ry * half, rZ = rz * half;
		float uX = ux * half, uY = uy * half, uZ = uz * half;

		wr.pos(cx - rX + uX, cy - rY + uY, cz - rZ + uZ).tex(0.0, 0.0).color(242, 246, 255, 255).endVertex();
		wr.pos(cx - rX - uX, cy - rY - uY, cz - rZ - uZ).tex(0.0, v1).color(242, 246, 255, 255).endVertex();
		wr.pos(cx + rX - uX, cy + rY - uY, cz + rZ - uZ).tex(u1, v1).color(242, 246, 255, 255).endVertex();
		wr.pos(cx + rX + uX, cy + rY + uY, cz + rZ + uZ).tex(u1, 0.0).color(242, 246, 255, 255).endVertex();
	}

	private static void ensureCloudMask(final Minecraft mc) {
		if (cloudMaskAttempted) {
			return;
		}
		cloudMaskAttempted = true;
		try {
			IResource res = mc.getResourceManager().getResource(VANILLA_CLOUDS);
			if (res == null) return;
			BufferedImage src;
			try (InputStream in = res.getInputStream()) {
				src = ImageIO.read(in);
			}
			if (src == null) return;
			int rawW = src.getWidth(), rawH = src.getHeight();
			if (rawW <= 0 || rawH <= 0) return;
			int w = Math.min(256, rawW), h = Math.min(256, rawH);
			boolean[] mask = new boolean[w * h];
			for (int y = 0; y < h; y++) {
				int sy = (y * rawH) / h;
				for (int x = 0; x < w; x++) {
					int sx = (x * rawW) / w;
					int a = (src.getRGB(sx, sy) >>> 24) & 0xFF;
					mask[y * w + x] = a >= 128;
				}
			}
			cloudMaskW = w;
			cloudMaskH = h;
			cloudMask = mask;
		} catch (Exception e) {
			VermeilMod.LOGGER.debug("Could not sample clouds.png mask", e);
		}
		try {
			IResource fRes = mc.getResourceManager().getResource(VANILLA_FIRE_TEX);
			if (fRes != null) {
				BufferedImage fImg;
				try (InputStream in = fRes.getInputStream()) {
					fImg = ImageIO.read(in);
				}
				if (fImg != null && fImg.getWidth() > 0 && fImg.getHeight() >= fImg.getWidth()) {
					fireFrames = Math.max(1, fImg.getHeight() / fImg.getWidth());
				}
			}
		} catch (Exception ignored) {
			fireFrames = 32;
		}
	}

	private static void drawAnimatedFireSprites(
		final WorldRenderer wr, final DioramaMesh mesh, final float rx, final float rz, final float timeSec
	) {
		float bx = rx, bz = rz;
		float len = (float) Math.hypot(bx, bz);
		if (len > 0.001F) { bx /= len; bz /= len; } else { bx = 1.0F; bz = 0.0F; }
		int frames = Math.max(1, fireFrames);
		int frame = ((int) Math.floor(timeSec * 16.0F)) % frames;
		float v0 = frame / (float) frames;
		float v1 = (frame + 1) / (float) frames;
		float halfW = 0.48F;
		float height = 1.02F;
		for (float[] c : mesh.fireCenters()) {
			float cx = c[0], y0 = c[1], cz = c[2], y1 = y0 + height;
			float dx = bx * halfW, dz = bz * halfW;
			wr.pos(cx - dx, y1, cz - dz).tex(0.0, v0).color(255, 255, 255, 255).endVertex();
			wr.pos(cx - dx, y0, cz - dz).tex(0.0, v1).color(255, 255, 255, 255).endVertex();
			wr.pos(cx + dx, y0, cz + dz).tex(1.0, v1).color(255, 255, 255, 255).endVertex();
			wr.pos(cx + dx, y1, cz + dz).tex(1.0, v0).color(255, 255, 255, 255).endVertex();
		}
	}

	private static boolean isCloudSolid(final int x, final int z) {
		if (cloudMask == null || cloudMaskW <= 0 || cloudMaskH <= 0) return false;
		int wx = ((x % cloudMaskW) + cloudMaskW) % cloudMaskW;
		int wz = ((z % cloudMaskH) + cloudMaskH) % cloudMaskH;
		return cloudMask[wz * cloudMaskW + wx];
	}

	private static void drawFancy3DClouds(
		final WorldRenderer wr, final DioramaScene scene,
		final float camX, final float camY, final float camZ, final float timeSec
	) {
		float cellSize = 2.8F;
		float thickness = 1.05F;
		float y0 = camY + 18.8F;
		float y1 = y0 + thickness;

		float driftCells = timeSec * 0.24F + 41.5F;
		int baseIx = (int) Math.floor(driftCells);
		float fracX = (driftCells - baseIx) * cellSize;
		int baseIz = 58;

		int frontCol = blendRgb(0xBDD2F8, scene.skyHorizonRgb, 0.15F);
		int sideCol = blendRgb(0x88A3D8, scene.skyMidRgb, 0.28F);
		int botCol = blendRgb(0x526A9E, scene.skyMidRgb, 0.44F);
		int maxAlpha = 224;

		for (int gz = -38; gz <= 2; gz++) {
			int cz = baseIz + gz;
			float z0 = camZ + gz * cellSize;
			float z1 = z0 + cellSize;
			for (int gx = -30; gx < 0; gx++) {
				emitFancyCloudCell(wr, camX, camZ, baseIx + gx, cz, camX + gx * cellSize - fracX, cellSize, y0, y1, z0, z1, frontCol, sideCol, botCol, maxAlpha);
			}
			for (int gx = 30; gx >= 0; gx--) {
				emitFancyCloudCell(wr, camX, camZ, baseIx + gx, cz, camX + gx * cellSize - fracX, cellSize, y0, y1, z0, z1, frontCol, sideCol, botCol, maxAlpha);
			}
		}
	}

	private static void emitFancyCloudCell(
		final WorldRenderer wr, final float camX, final float camZ,
		final int cx, final int cz, final float x0, final float cellSize,
		final float y0, final float y1, final float z0, final float z1,
		final int frontCol, final int sideCol, final int botCol, final int maxAlpha
	) {
		if (!isCloudSolid(cx, cz)) return;
		float x1 = x0 + cellSize;
		int a = cloudAlpha((x0 + x1) * 0.5F - camX, (z0 + z1) * 0.5F - camZ, maxAlpha);
		if (a <= 2) return;
		if (x1 < camX && !isCloudSolid(cx + 1, cz)) {
			quadColor(wr, x1, y1, z1, sideCol, a, x1, y0, z1, sideCol, a, x1, y0, z0, sideCol, a, x1, y1, z0, sideCol, a);
		} else if (x0 > camX && !isCloudSolid(cx - 1, cz)) {
			quadColor(wr, x0, y1, z0, sideCol, a, x0, y0, z0, sideCol, a, x0, y0, z1, sideCol, a, x0, y1, z1, sideCol, a);
		}
		quadColor(wr, x0, y0, z0, botCol, a, x1, y0, z0, botCol, a, x1, y0, z1, botCol, a, x0, y0, z1, botCol, a);
		if (z1 < camZ && !isCloudSolid(cx, cz + 1)) {
			quadColor(wr, x0, y1, z1, frontCol, a, x0, y0, z1, frontCol, a, x1, y0, z1, frontCol, a, x1, y1, z1, frontCol, a);
		}
	}

	private static int cloudAlpha(final float dx, final float dz, final int maxAlpha) {
		float dist = (float) Math.hypot(dx, dz);
		if (dist >= 112.0F) return 0;
		if (dist <= 58.0F) return maxAlpha;
		float t = 1.0F - (dist - 58.0F) / 54.0F;
		return Math.round(t * t * maxAlpha);
	}

	private static void drawPlayerGroundShadow(final WorldRenderer wr, final float cx, final float cy, final float cz) {
		int segs = 14;
		float rad = 0.52F;
		for (int i = 0; i < segs; i++) {
			float a0 = (float) (i * Math.PI * 2.0 / segs);
			float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs);
			float x0 = cx + (float) Math.cos(a0) * rad, z0 = cz + (float) Math.sin(a0) * rad;
			float x1 = cx + (float) Math.cos(a1) * rad, z1 = cz + (float) Math.sin(a1) * rad;
			quadColor(wr, cx, cy, cz, 0x05060C, 130, x0, cy, z0, 0x05060C, 0, x1, cy, z1, 0x05060C, 0, cx, cy, cz, 0x05060C, 130);
		}
	}

	private static void drawSkylightBeam(final WorldRenderer wr, final DioramaScene scene, final float rx, final float ry, final float rz) {
		float tx = scene.skylightX, ty = scene.skylightY, tz = scene.skylightZ;
		float bx = tx - 1.2F, by = 3.5F, bz = tz + 1.4F;
		float wTop = 2.4F, wBot = 4.2F;
		quadColor(
			wr,
			tx - rx * wTop, ty - ry * wTop, tz - rz * wTop, 0xA8F0D8, 36,
			tx + rx * wTop, ty + ry * wTop, tz + rz * wTop, 0xA8F0D8, 36,
			bx + rx * wBot, by + ry * wBot, bz + rz * wBot, 0x80D8C0, 0,
			bx - rx * wBot, by - ry * wBot, bz - rz * wBot, 0x80D8C0, 0
		);
	}

	private static void updateParticles(final DioramaScene scene, final float dt, final float timeSec) {
		Random rng = new Random(System.nanoTime() ^ 0x5A17L);
		if (!particlesSeededForScene) {
			particlesSeededForScene = true;
			for (int i = 0; i < PARTICLE_COUNT; i++) {
				respawnParticle(scene, i, rng, true);
			}
			return;
		}
		for (int i = 0; i < PARTICLE_COUNT; i++) {
			if (PEMITTER[i]) {
				PY[i] += PVY[i] * dt * 2.2F;
				PX[i] += (PVX[i] + (float) Math.sin(timeSec * 2.4F + PPHASE[i]) * 0.25F) * dt;
				PZ[i] += PVZ[i] * dt;
				if (PY[i] > scene.fireY + 4.4F) {
					respawnParticle(scene, i, rng, false);
				}
			} else if ("snow".equals(scene.particleKind)) {
				PY[i] -= PVY[i] * dt * 2.1F;
				PX[i] += (float) Math.sin(timeSec * 0.9F + PPHASE[i]) * 0.35F * dt;
				if (PY[i] < 3.6F) respawnParticle(scene, i, rng, false);
			} else {
				PY[i] += (float) Math.sin(timeSec * 0.7F + PPHASE[i]) * 0.25F * dt;
				PX[i] += (float) Math.cos(timeSec * 0.5F + PPHASE[i]) * 0.22F * dt;
			}
		}
	}

	private static void respawnParticle(final DioramaScene scene, final int i, final Random rng, final boolean scatterY) {
		if (PEMITTER[i]) {
			PX[i] = scene.fireX + (rng.nextFloat() - 0.5F) * 0.42F;
			PY[i] = scene.fireY + (scatterY ? rng.nextFloat() * 4.0F : rng.nextFloat() * 0.25F);
			PZ[i] = scene.fireZ + (rng.nextFloat() - 0.5F) * 0.42F;
			return;
		}
		PX[i] = scene.targetX + (rng.nextFloat() - 0.5F) * 20.0F;
		PY[i] = scatterY ? (4.5F + rng.nextFloat() * 8.5F) : 13.5F;
		PZ[i] = scene.targetZ + (rng.nextFloat() - 0.5F) * 16.0F - 3.0F;
	}

	private static void drawParticles(
		final WorldRenderer wr, final DioramaScene scene,
		final float rx, final float ry, final float rz,
		final float ux, final float uy, final float uz,
		final float timeSec
	) {
		for (int i = 0; i < PARTICLE_COUNT; i++) {
			if (PEMITTER[i]) {
				float life = Math.max(0.0F, Math.min(1.0F, (PY[i] - scene.fireY) / 4.4F));
				boolean spark = (i & 1) == 0;
				int col = spark ? 0xFFA238 : 0x7E889E;
				float sz = spark ? (0.045F * (1.0F - life * 0.5F)) : (0.11F + life * 0.14F);
				int a = Math.round((1.0F - life) * (spark ? 235.0F : 95.0F));
				billboardColor(wr, PX[i], PY[i], PZ[i], rx, ry, rz, ux, uy, uz, sz, col, a);
			} else if ("snow".equals(scene.particleKind)) {
				billboardColor(wr, PX[i], PY[i], PZ[i], rx, ry, rz, ux, uy, uz, 0.065F, 0xE6F0FF, 195);
			} else if ("spore".equals(scene.particleKind)) {
				float pulse = 0.55F + 0.45F * (float) Math.sin(timeSec * 2.0F + PPHASE[i]);
				billboardColor(wr, PX[i], PY[i], PZ[i], rx, ry, rz, ux, uy, uz, 0.055F, 0xB6F5C4, Math.round(pulse * 195.0F));
			} else {
				float pulse = 0.50F + 0.50F * (float) Math.sin(timeSec * 2.2F + PPHASE[i]);
				billboardColor(wr, PX[i], PY[i], PZ[i], rx, ry, rz, ux, uy, uz, 0.050F, 0xFFE28A, Math.round(pulse * 210.0F));
			}
		}
	}

	private static void drawRadialDisc(
		final WorldRenderer wr, final float cx, final float cy, final float cz,
		final float rx, final float ry, final float rz,
		final float ux, final float uy, final float uz,
		final float radius, final int rgb, final int centerAlpha
	) {
		if (centerAlpha <= 1) return;
		int segs = 16;
		for (int i = 0; i < segs; i++) {
			float a0 = (float) (i * Math.PI * 2.0 / segs);
			float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs);
			float c0 = (float) Math.cos(a0) * radius, s0 = (float) Math.sin(a0) * radius;
			float c1 = (float) Math.cos(a1) * radius, s1 = (float) Math.sin(a1) * radius;
			quadColor(
				wr,
				cx, cy, cz, rgb, centerAlpha,
				cx + rx * c0 + ux * s0, cy + ry * c0 + uy * s0, cz + rz * c0 + uz * s0, rgb, 0,
				cx + rx * c1 + ux * s1, cy + ry * c1 + uy * s1, cz + rz * c1 + uz * s1, rgb, 0,
				cx, cy, cz, rgb, centerAlpha
			);
		}
	}

	private static void billboardColor(
		final WorldRenderer wr, final float cx, final float cy, final float cz,
		final float rx, final float ry, final float rz,
		final float ux, final float uy, final float uz,
		final float half, final int rgb, final int alpha
	) {
		float rX = rx * half, rY = ry * half, rZ = rz * half;
		float uX = ux * half, uY = uy * half, uZ = uz * half;
		quadColor(
			wr,
			cx - rX + uX, cy - rY + uY, cz - rZ + uZ, rgb, alpha,
			cx - rX - uX, cy - rY - uY, cz - rZ - uZ, rgb, alpha,
			cx + rX - uX, cy + rY - uY, cz + rZ - uZ, rgb, alpha,
			cx + rX + uX, cy + rY + uY, cz + rZ + uZ, rgb, alpha
		);
	}

	private static void quadColor(
		final WorldRenderer wr,
		final float x0, final float y0, final float z0, final int c0, final int a0,
		final float x1, final float y1, final float z1, final int c1, final int a1,
		final float x2, final float y2, final float z2, final int c2, final int a2,
		final float x3, final float y3, final float z3, final int c3, final int a3
	) {
		wr.pos(x0, y0, z0).color((c0 >> 16) & 0xFF, (c0 >> 8) & 0xFF, c0 & 0xFF, a0).endVertex();
		wr.pos(x1, y1, z1).color((c1 >> 16) & 0xFF, (c1 >> 8) & 0xFF, c1 & 0xFF, a1).endVertex();
		wr.pos(x2, y2, z2).color((c2 >> 16) & 0xFF, (c2 >> 8) & 0xFF, c2 & 0xFF, a2).endVertex();
		wr.pos(x3, y3, z3).color((c3 >> 16) & 0xFF, (c3 >> 8) & 0xFF, c3 & 0xFF, a3).endVertex();
	}

	private static int darkenRgb(final int rgb, final float f) {
		int r = Math.round(((rgb >> 16) & 0xFF) * f);
		int g = Math.round(((rgb >> 8) & 0xFF) * f);
		int b = Math.round((rgb & 0xFF) * f);
		return (r << 16) | (g << 8) | b;
	}

	private static int blendRgb(final int a, final int b, final float t) {
		int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
		int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
		return (Math.round(ar + (br - ar) * t) << 16) | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
	}
}
