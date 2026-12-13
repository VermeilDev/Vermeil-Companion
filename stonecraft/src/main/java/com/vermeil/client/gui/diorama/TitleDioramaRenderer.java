package com.vermeil.client.gui.diorama;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
//? if >=26.3 {
import com.mojang.renderpearl.api.commands.RenderPass;
//?}
import com.vermeil.VermeilMod;
import com.vermeil.client.cape.VermeilCape;
import com.vermeil.client.gui.VermeilDraw;
import java.io.InputStream;
import java.util.Optional;
//? if >=26.3 {
import java.util.OptionalDouble;
//?}
import java.util.Random;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
//? if >=26.1 {
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
//?}
//? if <=1.21.11 {
/*import net.minecraft.client.renderer.CachedPerspectiveProjectionMatrixBuffer;
*///?}
import net.minecraft.client.renderer.SubmitNodeStorage;
//? if >=26.4 {
/*import net.minecraft.client.renderer.RenderPassLayouts;
*///?}
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.rendertype.RenderTypes;
//? if >=26.1 {
import net.minecraft.client.renderer.state.level.CameraRenderState;
//?}
//? if <=1.21.11 {
/*import net.minecraft.client.renderer.state.CameraRenderState;
*///?}
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
//? if >=26.2 {
import net.minecraft.world.entity.EntityTypes;
//?}
//? if <=26.1 {
/*import net.minecraft.world.entity.EntityType;
*///?}
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
//? if >=26.2 {
import org.joml.Vector4f;
//?}

/**
 * Renders Vermeil's full-screen, depth-tested 3D voxel diorama behind the Title Screen UI
 * using a locked cinematic camera frustum (subtle breathing + mouse head-tracking,
 * zero user orbit dragging so edges are never exposed).
 */
public final class TitleDioramaRenderer {
	private static final int FULL_BRIGHT = 0x00F000F0;
	private static final int PARTICLE_COUNT = 64;
	private static final int EMITTER_PARTICLE_COUNT = 24;
	private static final int STAR_COUNT = 80;
	private static final Identifier VANILLA_MOON_TEX =
		Identifier.withDefaultNamespace("textures/environment/celestial/moon/full_moon.png");
	private static final Identifier VANILLA_SUN_TEX =
		Identifier.withDefaultNamespace("textures/environment/celestial/sun.png");
	private static final Identifier DYNAMIC_MOON_TEX =
		Identifier.fromNamespaceAndPath(VermeilMod.MOD_ID, "dynamic/diorama_moon");
	private static final Identifier DYNAMIC_SUN_TEX =
		Identifier.fromNamespaceAndPath(VermeilMod.MOD_ID, "dynamic/diorama_sun");
	private static final Identifier VANILLA_CLOUDS_TEX =
		Identifier.withDefaultNamespace("textures/environment/clouds.png");
	private static final Identifier VANILLA_CAMPFIRE_FIRE_TEX =
		Identifier.withDefaultNamespace("textures/block/campfire_fire.png");
	private static boolean moonDynamicReady;
	private static boolean sunDynamicReady;
	private static int campfireFireFrames = 8;
	private static boolean[] cloudMask;
	private static int cloudMaskW;
	private static int cloudMaskH;
	private static boolean sodiumSpriteLookupDone;
	private static Object sodiumSpriteUtilInstance;
	private static java.lang.reflect.Method sodiumMarkSpriteActive;

	private static boolean armed;
	private static String armedSceneId = "cherry-grove";
	private static float armedMouseX;
	private static float armedMouseY;
	private static boolean armedShowPlayer = true;
	private static boolean armedShowParticles = true;

	private static String cachedSceneId;
	private static Object cachedModelSetIdentity;
	private static DioramaScene cachedScene;
	private static DioramaMesh cachedMesh;

	private static Object cachedParticleAtlasIdentity;
	private static final TextureAtlasSprite[] CHERRY_SPRITES = new TextureAtlasSprite[8];
	private static final TextureAtlasSprite[] SMOKE_SPRITES = new TextureAtlasSprite[8];
	private static TextureAtlasSprite flameSprite;
	private static TextureAtlasSprite lavaSprite;
	private static TextureAtlasSprite glowSprite;
	private static TextureAtlasSprite snowSprite;

	//? if >=26.1 {
	private static final Projection PROJECTION = new Projection();
	private static ProjectionMatrixBuffer projectionUbo;
	//?}
	//? if <=1.21.11 {
	/*private static CachedPerspectiveProjectionMatrixBuffer projectionUbo;
	*///?}
	//? if >=26.2 {
	private static final SubmitNodeStorage SUBMIT = new SubmitNodeStorage();
	//?}

	private static final AvatarRenderState PLAYER_STATE = new AvatarRenderState();
	private static Supplier<PlayerSkin> skinLookup;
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
	private static boolean emitterParticlesSeeded;

	static {
		final Random rng = new Random(0x5645524DL);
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

	public static void invalidateCache() {
		cachedSceneId = null;
		cachedScene = null;
		cachedMesh = null;
		particlesSeededForScene = false;
		emitterParticlesSeeded = false;
	}

	/**
	 * Frees the baked Title Screen diorama scene and vertex arrays as soon as the player enters a
	 * world so gameplay keeps 100% of its heap memory with zero idle Title Screen overhead.
	 */
	public static void releaseWhenInWorld() {
		if (cachedScene != null || cachedMesh != null) {
			cachedSceneId = null;
			cachedScene = null;
			cachedMesh = null;
			particlesSeededForScene = false;
			emitterParticlesSeeded = false;
		}
	}

	/**
	 * Advances animated vanilla block textures (campfire flames, lit logs, lanterns, water, crimson
	 * wood) on the Title Screen even when {@code mc.level == null}, and notifies Sodium's
	 * {@code SpriteUtil.markSpriteActive} so "Animate Only Visible Textures" keeps them alive!
	 */
	public static void tickAnimatedTextures(final Minecraft mc) {
		if (mc == null || mc.level != null || cachedMesh == null) {
			return;
		}
		ensureSodiumSpriteUtil();
		if (sodiumSpriteUtilInstance != null && sodiumMarkSpriteActive != null) {
			for (TextureAtlasSprite sp : cachedMesh.usedSprites()) {
				try {
					sodiumMarkSpriteActive.invoke(sodiumSpriteUtilInstance, sp);
				} catch (Throwable ignored) {
				}
			}
		}
		//? if <=26.3 {
		if (mc.getTextureManager() != null) {
			mc.getTextureManager().tick();
		}
		//?}
	}

	private static void ensureSodiumSpriteUtil() {
		if (sodiumSpriteLookupDone) {
			return;
		}
		sodiumSpriteLookupDone = true;
		try {
			final Class<?> cls = Class.forName("net.caffeinemc.mods.sodium.api.texture.SpriteUtil");
			sodiumSpriteUtilInstance = cls.getField("INSTANCE").get(null);
			sodiumMarkSpriteActive = cls.getMethod("markSpriteActive", TextureAtlasSprite.class);
		} catch (Throwable ignored) {
			sodiumSpriteUtilInstance = null;
			sodiumMarkSpriteActive = null;
		}
	}

	public static void arm(
		final String sceneId,
		final float normMouseX,
		final float normMouseY,
		final boolean showPlayer,
		final boolean showParticles
	) {
		armed = true;
		armedSceneId = sceneId;
		armedMouseX = normMouseX;
		armedMouseY = normMouseY;
		armedShowPlayer = showPlayer;
		armedShowParticles = showParticles;
	}

	public static void renderIfArmed(final FeatureRenderDispatcher dispatcher) {
		if (!armed || dispatcher == null) {
			return;
		}
		armed = false;

		final Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.gameRenderer == null) {
			return;
		}
		//? if >=26.2 {
		final RenderTarget target = mc.gameRenderer.mainRenderTarget();
		//?}
		//? if <=26.1 {
		/*final RenderTarget target = mc.getMainRenderTarget();
		*///?}
		if (target == null || target.width <= 0 || target.height <= 0) {
			return;
		}

		ensureSceneAndMesh(mc, armedSceneId);
		ensureParticleSprites(mc);
		if (cachedScene == null || cachedMesh == null) {
			return;
		}
		final DioramaScene scene = cachedScene;
		final DioramaMesh mesh = cachedMesh;

		final long now = System.nanoTime();
		final float timeSec = (now - START_NANOS) / 1_000_000_000.0F;
		final float dt = Math.min(0.05F, Math.max(0.001F, (now - lastFrameNanos) / 1_000_000_000.0F));
		lastFrameNanos = now;

		if (projectionUbo == null) {
			//? if >=26.1 {
			projectionUbo = new ProjectionMatrixBuffer("Vermeil 3D Diorama");
			//?}
			//? if <=1.21.11 {
			/*projectionUbo = new CachedPerspectiveProjectionMatrixBuffer("Vermeil 3D Diorama", 0.05F, 220.0F);
			*///?}
		}

		// Fixed cinematic camera with ultra-subtle breathing + damped mouse micro-parallax (never exposes scene bounds!)
		curCamParallaxX += (armedMouseX - curCamParallaxX) * 0.08F;
		curCamParallaxY += (armedMouseY - curCamParallaxY) * 0.08F;
		final float swayYaw = (float) Math.sin(timeSec * 0.22) * 0.55F + curCamParallaxX * 0.95F;
		final float swayPitch = (float) Math.cos(timeSec * 0.18) * 0.30F + curCamParallaxY * 0.55F;

		final float yawDeg = scene.camBaseYawDeg + swayYaw;
		final float pitchDeg = clamp(scene.camBasePitchDeg + swayPitch, -4.0F, 32.0F);
		final float yawRad = (float) Math.toRadians(yawDeg);
		final float pitchRad = (float) Math.toRadians(pitchDeg);
		final float horiz = (float) Math.cos(pitchRad) * scene.camDistance;
		final float camX = scene.targetX + (float) Math.sin(yawRad) * horiz;
		final float camY = scene.targetY + (float) Math.sin(pitchRad) * scene.camDistance;
		final float camZ = scene.targetZ + (float) Math.cos(yawRad) * horiz;

		final Matrix4f viewMatrix = new Matrix4f().lookAt(
			camX, camY, camZ,
			scene.targetX, scene.targetY, scene.targetZ,
			0.0F, 1.0F, 0.0F
		);
		final Quaternionf camOrientation = viewMatrix.getNormalizedRotation(new Quaternionf()).conjugate();
		final Vector3f camRight = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camOrientation);
		final Vector3f camUp = new Vector3f(0.0F, 1.0F, 0.0F).rotate(camOrientation);

		final float warmthPulse = 0.96F + 0.04F * (float) Math.sin(timeSec * 2.3);

		RenderSystem.backupProjectionMatrix();
		final Matrix4fStack mvStack = RenderSystem.getModelViewStack();
		mvStack.pushMatrix();
		mvStack.identity();

		try {
			//? if >=26.1 {
			PROJECTION.setupPerspective(0.05F, 220.0F, scene.camFovDeg, (float) target.width, (float) target.height);
			RenderSystem.setProjectionMatrix(projectionUbo.getBuffer(PROJECTION), ProjectionType.PERSPECTIVE);
			//?}
			//? if <=1.21.11 {
			/*RenderSystem.setProjectionMatrix(
				projectionUbo.getBuffer(target.width, target.height, scene.camFovDeg),
				ProjectionType.PERSPECTIVE
			);
			*///?}
			//? if >=26.2 {
			mc.gameRenderer.lighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
			final SubmitNodeStorage submit = SUBMIT;
			//?}
			//? if <=26.1 {
			/*mc.gameRenderer.getLighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
			final SubmitNodeStorage submit = dispatcher.getSubmitNodeStorage();
			*///?}

			final PoseStack worldPose = new PoseStack();
			worldPose.mulPose(viewMatrix);

			// 1. Smooth 48-segment twilight sky dome, twinkling stars, and soft celestial aura
			submit.submitCustomGeometry(worldPose, RenderTypes.debugQuads(), (pose, vc) ->
				drawSkyDomeAndStars(pose, vc, scene, camX, camY, camZ, camRight, camUp, timeSec)
			);

			// 1b. Authentic vanilla Minecraft Moon / Sun texture (black padding converted to clean RGBA alpha)
			if (scene.showMoon || scene.showSun) {
				final Identifier celestialTex = scene.showSun
					? (sunDynamicReady ? DYNAMIC_SUN_TEX : VANILLA_SUN_TEX)
					: (moonDynamicReady ? DYNAMIC_MOON_TEX : VANILLA_MOON_TEX);
				submit.submitCustomGeometry(worldPose, RenderTypes.text(celestialTex), (pose, vc) ->
					drawVanillaCelestial(pose, vc, scene, camX, camY, camZ, camRight, camUp)
				);
			}

			// 1c. True 3D extruded vanilla Minecraft Fancy Clouds (sampled directly from clouds.png!)
			if (scene.showClouds && cloudMask != null) {
				submit.submitCustomGeometry(worldPose, RenderTypes.debugQuads(), (pose, vc) ->
					drawFancy3DClouds(pose, vc, scene, camX, camY, camZ, timeSec)
				);
			}

			// 2. Baked 3-layer 1x1x1 textured voxel diorama with true 3D aerial fog & wavy nature
			if (mesh.solidVertexCount() > 0) {
				submit.submitCustomGeometry(
					worldPose,
					RenderTypes.cutoutMovingBlock(),
					(pose, vc) -> mesh.emitSolidCutout(pose, vc, warmthPulse, timeSec, armedShowParticles)
				);
			}

			// 2b. Single crisp upright animated vanilla campfire_fire.png sprite cradled inside each 3D campfire
			if (!mesh.campfireCenters().isEmpty()) {
				submit.submitCustomGeometry(
					worldPose,
					RenderTypes.text(VANILLA_CAMPFIRE_FIRE_TEX),
					(pose, vc) -> drawAnimatedCampfireFlames(pose, vc, mesh, camRight, timeSec)
				);
			}

			// 3. Baked translucent blocks (rippling river/lake water, cottage window panes)
			if (mesh.translucentVertexCount() > 0) {
				submit.submitCustomGeometry(
					worldPose,
					RenderTypes.translucentMovingBlock(),
					(pose, vc) -> mesh.emitTranslucent(pose, vc, warmthPulse, timeSec, armedShowParticles)
				);
			}

			// 4. Player contact shadow, soft lantern/campfire glow halos, and cave skylight sunbeam
			submit.submitCustomGeometry(worldPose, RenderTypes.debugQuads(), (pose, vc) -> {
				if (armedShowPlayer) {
					drawPlayerGroundShadow(pose, vc, scene.playerX, scene.playerY + 0.015F, scene.playerZ);
				}
				drawGlowHalos(pose, vc, scene, camRight, camUp, warmthPulse);
				if (scene.showSkylightBeam) {
					drawSkylightBeam(pose, vc, scene, camRight);
				}
			});

			// 5. Native Minecraft textured particles (petals, smoke, sparks, snowflakes, spores)
			if (armedShowParticles) {
				updateParticles(scene, dt, timeSec);
				submit.submitCustomGeometry(
					worldPose,
					RenderTypes.text(TextureAtlas.LOCATION_PARTICLES),
					(pose, vc) -> drawTexturedParticles(pose, vc, scene, camX, camY, camZ, camRight, camUp, timeSec)
				);
			}

			// 6. Live 3D Player standing beside the foreground campfire
			if (armedShowPlayer) {
				submitLivePlayer(mc, scene, worldPose, camOrientation, timeSec, submit);
			}

			//? if >=26.4 {
			/*final float clearR = ((scene.skyZenithRgb >> 16) & 0xFF) / 255.0F;
			final float clearG = ((scene.skyZenithRgb >> 8) & 0xFF) / 255.0F;
			final float clearB = (scene.skyZenithRgb & 0xFF) / 255.0F;
			try (FeatureRenderDispatcher.PreparedFrame frame = dispatcher.prepareFrame(submit);
				RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
					() -> "Vermeil 3D Diorama",
					RenderPassLayouts.COLOR_DEPTH,
					target.getColorTextureView(),
					Optional.of(new Vector4f(clearR, clearG, clearB, 1.0F)),
					target.getDepthTextureView(),
					OptionalDouble.of(0.0)
				)) {
				RenderSystem.bindDefaultUniforms(pass);
				FeatureRenderDispatcher.renderAllFeatures(pass, frame);
			}
			if (target.getDepthTexture() != null) {
				RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(target.getDepthTexture(), 0.0);
			}
			*///?}
			//? if =26.3 {
			final float clearR = ((scene.skyZenithRgb >> 16) & 0xFF) / 255.0F;
			final float clearG = ((scene.skyZenithRgb >> 8) & 0xFF) / 255.0F;
			final float clearB = (scene.skyZenithRgb & 0xFF) / 255.0F;
			try (FeatureRenderDispatcher.PreparedFrame frame = dispatcher.prepareFrame(submit);
				RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
					() -> "Vermeil 3D Diorama",
					target.getColorTextureView(),
					Optional.of(new Vector4f(clearR, clearG, clearB, 1.0F)),
					target.getDepthTextureView(),
					OptionalDouble.of(0.0)
				)) {
				RenderSystem.bindDefaultUniforms(pass);
				FeatureRenderDispatcher.renderAllFeatures(pass, frame);
			}
			if (target.getDepthTexture() != null) {
				RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(target.getDepthTexture(), 0.0);
			}
			//?}
			//? if =26.2 {
			/*final float clearR = ((scene.skyZenithRgb >> 16) & 0xFF) / 255.0F;
			final float clearG = ((scene.skyZenithRgb >> 8) & 0xFF) / 255.0F;
			final float clearB = (scene.skyZenithRgb & 0xFF) / 255.0F;
			if (target.getColorTexture() != null && target.getDepthTexture() != null) {
				RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
					target.getColorTexture(),
					new Vector4f(clearR, clearG, clearB, 1.0F),
					target.getDepthTexture(),
					0.0
				);
			}
			dispatcher.renderAllFeatures(submit);
			if (target.getDepthTexture() != null) {
				RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(target.getDepthTexture(), 0.0);
			}
			*///?}
			//? if <=26.1 {
			/*if (target.getColorTexture() != null && target.getDepthTexture() != null) {
				RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
					target.getColorTexture(),
					(0xFF << 24) | (scene.skyZenithRgb & 0x00FFFFFF),
					target.getDepthTexture(),
					1.0
				);
			}
			dispatcher.renderAllFeatures();
			mc.renderBuffers().bufferSource().endBatch();
			if (target.getDepthTexture() != null) {
				RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(target.getDepthTexture(), 1.0);
			}
			*///?}
		} catch (Exception e) {
			VermeilMod.LOGGER.error("Vermeil 3D diorama render error", e);
		} finally {
			mvStack.popMatrix();
			RenderSystem.restoreProjectionMatrix();
		}
	}

	private static void ensureSceneAndMesh(final Minecraft mc, final String sceneId) {
		//? if >=26.1 {
		final Object modelIdentity = mc.getModelManager().getBlockStateModelSet();
		//?}
		//? if <=1.21.11 {
		/*final Object modelIdentity = mc.getModelManager().getBlockModelShaper();
		*///?}
		if (sceneId.equals(cachedSceneId) && modelIdentity == cachedModelSetIdentity && cachedMesh != null) {
			return;
		}
		final DioramaScene prevScene = cachedScene;
		cachedSceneId = sceneId;
		cachedModelSetIdentity = modelIdentity;
		particlesSeededForScene = false;
		try {
			if ("snowy-village".equals(sceneId)) {
				cachedScene = BuiltInDioramas.buildSnowyVillage();
			} else if ("lush-cave".equals(sceneId)) {
				cachedScene = BuiltInDioramas.buildLushCave();
			} else {
				cachedScene = BuiltInDioramas.buildCherryShrine();
			}
			// Preserve rising campfire sparks & smoke mid-flight across seamless scene switches!
			if (emitterParticlesSeeded && prevScene != null && !prevScene.emitters.isEmpty() && !cachedScene.emitters.isEmpty()) {
				final DioramaScene.Emitter oldEm = prevScene.emitters.get(0);
				final DioramaScene.Emitter newEm = cachedScene.emitters.get(0);
				final float dx = newEm.x() - oldEm.x();
				final float dy = newEm.y() - oldEm.y();
				final float dz = newEm.z() - oldEm.z();
				for (int i = 0; i < PARTICLE_COUNT; i++) {
					if (PEMITTER[i]) {
						PX[i] += dx;
						PY[i] += dy;
						PZ[i] += dz;
					}
				}
			}
			// Ensure player body faces toward the camera angled slightly toward the campfire
			cachedScene.playerYawDeg = 20.0F;
			cachedMesh = DioramaMesh.bake(mc, cachedScene);
			VermeilMod.LOGGER.info(
				"Baked Vermeil 3D diorama '{}' ({} solid verts, {} translucent verts, {} halos)",
				cachedScene.id, cachedMesh.solidVertexCount(), cachedMesh.translucentVertexCount(), cachedScene.halos.size()
			);
		} catch (Exception e) {
			VermeilMod.LOGGER.error("Failed to bake Vermeil 3D diorama '{}'", sceneId, e);
			cachedScene = null;
			cachedMesh = null;
		}
	}

	private static void ensureParticleSprites(final Minecraft mc) {
		try {
			final TextureAtlas atlas = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES);
			if (atlas == cachedParticleAtlasIdentity) {
				return;
			}
			cachedParticleAtlasIdentity = atlas;
			for (int i = 0; i < CHERRY_SPRITES.length; i++) {
				CHERRY_SPRITES[i] = atlas.getSprite(Identifier.withDefaultNamespace("cherry_" + i));
			}
			for (int i = 0; i < SMOKE_SPRITES.length; i++) {
				SMOKE_SPRITES[i] = atlas.getSprite(Identifier.withDefaultNamespace("big_smoke_" + i));
			}
			flameSprite = atlas.getSprite(Identifier.withDefaultNamespace("flame"));
			lavaSprite = atlas.getSprite(Identifier.withDefaultNamespace("lava"));
			glowSprite = atlas.getSprite(Identifier.withDefaultNamespace("glow"));
			snowSprite = atlas.getSprite(Identifier.withDefaultNamespace("generic_4"));
			moonDynamicReady = buildAlphaCelestialTexture(mc, VANILLA_MOON_TEX, DYNAMIC_MOON_TEX);
			sunDynamicReady = buildAlphaCelestialTexture(mc, VANILLA_SUN_TEX, DYNAMIC_SUN_TEX);
			loadCloudMask(mc);
			loadCampfireFrameCount(mc);
		} catch (Exception e) {
			VermeilMod.LOGGER.warn("Could not resolve particle atlas sprites", e);
		}
	}

	/**
	 * Converts Minecraft's black-background additive moon/sun PNG (from the active resource pack!)
	 * into a crisp straight-alpha RGBA DynamicTexture so {@link RenderTypes#text} renders the pixel-art
	 * craters and soft pixel halo with zero black square.
	 */
	private static boolean buildAlphaCelestialTexture(
		final Minecraft mc, final Identifier sourceId, final Identifier targetId
	) {
		try {
			final Optional<Resource> opt = mc.getResourceManager().getResource(sourceId);
			if (opt.isEmpty()) {
				return false;
			}
			final NativeImage img;
			try (InputStream in = opt.get().open()) {
				img = NativeImage.read(in);
			}
			final int w = img.getWidth();
			final int h = img.getHeight();
			final int corner = img.getPixel(0, 0);
			final int cornerA = (corner >>> 24) & 0xFF;
			final int cornerMax = Math.max((corner >> 16) & 0xFF, Math.max((corner >> 8) & 0xFF, corner & 0xFF));
			if (cornerA >= 245 && cornerMax <= 10) {
				for (int y = 0; y < h; y++) {
					for (int x = 0; x < w; x++) {
						final int px = img.getPixel(x, y);
						final int r = (px >> 16) & 0xFF;
						final int g = (px >> 8) & 0xFF;
						final int b = px & 0xFF;
						final int maxC = Math.max(r, Math.max(g, b));
						// Keep ONLY the crisp pixel-art moon/sun face (maxC >= 64) opaque; discard the
						// dark additive-only outer halo pixels so our smooth radial sky aura blends cleanly!
						if (maxC >= 64) {
							img.setPixel(x, y, (0xFF << 24) | (r << 16) | (g << 8) | b);
						} else {
							img.setPixel(x, y, 0x00000000);
						}
					}
				}
			}
			VermeilDraw.registerDynamicTexture(mc, targetId, targetId.toString(), img);
			return true;
		} catch (Exception e) {
			VermeilMod.LOGGER.warn("Could not prepare alpha celestial texture {}", sourceId, e);
			return false;
		}
	}

	private static void submitLivePlayer(
		final Minecraft mc,
		final DioramaScene scene,
		final PoseStack worldPose,
		final Quaternionf camOrientation,
		final float timeSec,
		final SubmitNodeStorage submit
	) {
		if (skinLookup == null) {
			final GameProfile profile = mc.getGameProfile();
			skinLookup = mc.getSkinManager().createLookup(profile, false);
		}
		final PlayerSkin baseSkin = skinLookup.get();
		if (baseSkin == null) {
			return;
		}
		PlayerSkin finalSkin = VermeilCape.patchSkin(baseSkin);
		if (finalSkin == null) {
			finalSkin = baseSkin;
		}

		final float targetHeadYaw = -armedMouseX * 26.0F;
		final float targetHeadPitch = armedMouseY * 14.0F;
		curHeadYaw += (targetHeadYaw - curHeadYaw) * 0.14F;
		curHeadPitch += (targetHeadPitch - curHeadPitch) * 0.14F;

		//? if >=26.2 {
		PLAYER_STATE.entityType = EntityTypes.PLAYER;
		//?}
		//? if <=26.1 {
		/*PLAYER_STATE.entityType = EntityType.PLAYER;
		*///?}
		PLAYER_STATE.skin = finalSkin;
		PLAYER_STATE.scale = 1.0F;
		PLAYER_STATE.ageScale = 1.0F;
		PLAYER_STATE.ageInTicks = timeSec * 20.0F;
		PLAYER_STATE.lightCoords = FULL_BRIGHT;
		PLAYER_STATE.showHat = true;
		PLAYER_STATE.showJacket = true;
		PLAYER_STATE.showLeftPants = true;
		PLAYER_STATE.showRightPants = true;
		PLAYER_STATE.showLeftSleeve = true;
		PLAYER_STATE.showRightSleeve = true;
		PLAYER_STATE.showCape = VermeilCape.isActive() || (!VermeilCape.isCapeDisabled() && finalSkin.cape() != null);
		PLAYER_STATE.capeFlap = 5.5F + (float) Math.sin(timeSec * 1.6F) * 2.4F;
		PLAYER_STATE.capeLean = 13.0F + (float) Math.sin(timeSec * 1.1F) * 3.0F;
		PLAYER_STATE.capeLean2 = (float) Math.cos(timeSec * 0.9F) * 2.0F;
		PLAYER_STATE.bodyRot = scene.playerYawDeg;
		PLAYER_STATE.yRot = curHeadYaw;
		PLAYER_STATE.xRot = curHeadPitch;

		final CameraRenderState camState = new CameraRenderState();
		camState.orientation = new Quaternionf(camOrientation);

		worldPose.pushPose();
		worldPose.translate(scene.playerX, scene.playerY, scene.playerZ);
		mc.getEntityRenderDispatcher().submit(PLAYER_STATE, camState, 0.0, 0.0, 0.0, worldPose, submit);
		worldPose.popPose();
	}

	private static void drawSkyDomeAndStars(
		final PoseStack.Pose pose, final VertexConsumer vc,
		final DioramaScene scene,
		final float camX, final float camY, final float camZ,
		final Vector3f camRight, final Vector3f camUp,
		final float timeSec
	) {
		final int segs = 48;
		final float r = 178.0F;
		final int zenith = scene.skyZenithRgb;
		final int mid = scene.skyMidRgb;
		final int horizon = scene.skyHorizonRgb;
		final int fog = scene.fogRgb;
		final int deepFog = darkenRgb(fog, 0.72F);

		final float[] bandY = {112.0F, 44.0F, 12.0F, -2.0F, -24.0F, -82.0F};
		final int[] bandCol = {zenith, mid, horizon, fog, fog, deepFog};

		for (int b = 0; b < bandY.length - 1; b++) {
			final float y0 = camY + bandY[b];
			final float y1 = camY + bandY[b + 1];
			final int c0 = bandCol[b], c1 = bandCol[b + 1];
			for (int s = 0; s < segs; s++) {
				final float a0 = (float) (s * Math.PI * 2.0 / segs);
				final float a1 = (float) ((s + 1) * Math.PI * 2.0 / segs);
				final float x0 = camX + (float) Math.cos(a0) * r, z0 = camZ + (float) Math.sin(a0) * r;
				final float x1 = camX + (float) Math.cos(a1) * r, z1 = camZ + (float) Math.sin(a1) * r;
				quadColor(pose, vc, x0, y0, z0, c0, 255, x1, y0, z1, c0, 255, x1, y1, z1, c1, 255, x0, y1, z0, c1, 255);
			}
		}

		final float capTop = camY + bandY[0];
		quadColor(pose, vc, camX - r, capTop, camZ - r, zenith, 255, camX + r, capTop, camZ - r, zenith, 255, camX + r, capTop, camZ + r, zenith, 255, camX - r, capTop, camZ + r, zenith, 255);
		final float capBot = camY + bandY[bandY.length - 1];
		quadColor(pose, vc, camX - r, capBot, camZ + r, deepFog, 255, camX + r, capBot, camZ + r, deepFog, 255, camX + r, capBot, camZ - r, deepFog, 255, camX - r, capBot, camZ - r, deepFog, 255);

		if (scene.showStars) {
			final float sr = 166.0F;
			for (int i = 0; i < STAR_COUNT; i++) {
				final float az = STAR_AZ[i], el = STAR_EL[i];
				final float sx = camX + (float) (Math.cos(az) * Math.cos(el)) * sr;
				final float sy = camY + (float) Math.sin(el) * sr;
				final float sz = camZ + (float) (Math.sin(az) * Math.cos(el)) * sr;
				final float twinkle = 0.50F + 0.50F * (float) Math.sin(timeSec * 1.4F + STAR_PH[i]);
				billboardColor(pose, vc, sx, sy, sz, camRight, camUp, STAR_SZ[i], 0xDCE8FF, Math.round(twinkle * 185.0F));
			}
		}

		if (scene.showMoon || scene.showSun) {
			// Silky multi-ring atmospheric glow sitting cleanly behind the crisp pixel-art Moon/Sun face
			final float mx = camX + 3.5F, my = camY + 26.5F, mz = camZ - 156.0F;
			final int haloOuter = scene.showSun ? 0xFFB85C : 0x6E8FD6;
			final int haloMid = scene.showSun ? 0xFFD47E : 0x9CB8EE;
			final int haloInner = scene.showSun ? 0xFFF0BE : 0xD2E2FF;
			drawRadialDisc(pose, vc, mx, my, mz, camRight, camUp, 22.0F, haloOuter, 20);
			drawRadialDisc(pose, vc, mx, my, mz, camRight, camUp, 12.5F, haloMid, 34);
			drawRadialDisc(pose, vc, mx, my, mz, camRight, camUp, 7.2F, haloInner, 46);
		}
	}

	private static void drawVanillaCelestial(
		final PoseStack.Pose pose, final VertexConsumer vc,
		final DioramaScene scene,
		final float camX, final float camY, final float camZ,
		final Vector3f camRight, final Vector3f camUp
	) {
		// Framed inside the open starry twilight gap (below top HUD bar, cleanly above shrine/cottage roofline)
		final float cx = camX + 3.5F;
		final float cy = camY + 26.5F;
		final float cz = camZ - 154.0F;
		// 32x32 full_moon.png has the crisp 8x8 pixel moon in its center (25% of quad) + subtle pixel glow
		final float half = scene.showSun ? 22.0F : 19.5F;
		final float rx = camRight.x * half, ry = camRight.y * half, rz = camRight.z * half;
		final float ux = camUp.x * half, uy = camUp.y * half, uz = camUp.z * half;
		final int r = scene.showSun ? 255 : 242;
		final int g = scene.showSun ? 244 : 246;
		final int b = scene.showSun ? 216 : 255;

		// Emit CCW facing camera (TL -> BL -> BR -> TR) for RenderTypes.text()
		vc.addVertex(pose, cx - rx + ux, cy - ry + uy, cz - rz + uz).setColor(r, g, b, 255).setUv(0.0F, 0.0F).setLight(FULL_BRIGHT);
		vc.addVertex(pose, cx - rx - ux, cy - ry - uy, cz - rz - uz).setColor(r, g, b, 255).setUv(0.0F, 1.0F).setLight(FULL_BRIGHT);
		vc.addVertex(pose, cx + rx - ux, cy + ry - uy, cz + rz - uz).setColor(r, g, b, 255).setUv(1.0F, 1.0F).setLight(FULL_BRIGHT);
		vc.addVertex(pose, cx + rx + ux, cy + ry + uy, cz + rz + uz).setColor(r, g, b, 255).setUv(1.0F, 0.0F).setLight(FULL_BRIGHT);
	}

	/** Reads the active resource pack's {@code campfire_fire.png} dimensions to determine exact frame count. */
	private static void loadCampfireFrameCount(final Minecraft mc) {
		try {
			final Optional<Resource> opt = mc.getResourceManager().getResource(VANILLA_CAMPFIRE_FIRE_TEX);
			if (opt.isEmpty()) {
				campfireFireFrames = 8;
				return;
			}
			try (InputStream in = opt.get().open(); NativeImage img = NativeImage.read(in)) {
				final int w = img.getWidth();
				final int h = img.getHeight();
				if (w > 0 && h >= w) {
					campfireFireFrames = Math.max(1, h / w);
				}
			}
		} catch (Exception ignored) {
			campfireFireFrames = 8;
		}
	}

	/**
	 * Renders a single crisp, upright camera-facing vanilla {@code campfire_fire.png} animated sprite
	 * per campfire (exact vanilla 10 FPS frame stepping, zero overlapping angled X-cross side faces,
	 * depth-tested cleanly inside the 3D wooden logs even under Sodium's texture culling).
	 */
	private static void drawAnimatedCampfireFlames(
		final PoseStack.Pose pose, final VertexConsumer vc,
		final DioramaMesh mesh, final Vector3f camRight, final float timeSec
	) {
		float rx = camRight.x;
		float rz = camRight.z;
		final float len = (float) Math.hypot(rx, rz);
		if (len > 0.001F) {
			rx /= len;
			rz /= len;
		} else {
			rx = 1.0F;
			rz = 0.0F;
		}
		final int frames = Math.max(1, campfireFireFrames);
		final int frame = ((int) Math.floor(timeSec * 10.0F)) % frames;
		final float v0 = frame / (float) frames;
		final float v1 = (frame + 1) / (float) frames;
		final float halfW = 0.46F;
		final float height = 1.00F;

		for (float[] c : mesh.campfireCenters()) {
			final float cx = c[0];
			final float y0 = c[1];
			final float cz = c[2];
			final float y1 = y0 + height;
			final float dx = rx * halfW;
			final float dz = rz * halfW;

			// Emit upright quad facing camera (TL -> BL -> BR -> TR)
			vc.addVertex(pose, cx - dx, y1, cz - dz).setColor(255, 255, 255, 255).setUv(0.0F, v0).setLight(FULL_BRIGHT);
			vc.addVertex(pose, cx - dx, y0, cz - dz).setColor(255, 255, 255, 255).setUv(0.0F, v1).setLight(FULL_BRIGHT);
			vc.addVertex(pose, cx + dx, y0, cz + dz).setColor(255, 255, 255, 255).setUv(1.0F, v1).setLight(FULL_BRIGHT);
			vc.addVertex(pose, cx + dx, y1, cz + dz).setColor(255, 255, 255, 255).setUv(1.0F, v0).setLight(FULL_BRIGHT);
		}
	}

	/** Samples Minecraft's active {@code clouds.png} into a 2D occupancy grid for true 3D Fancy Clouds. */
	private static void loadCloudMask(final Minecraft mc) {
		try {
			final Optional<Resource> opt = mc.getResourceManager().getResource(VANILLA_CLOUDS_TEX);
			if (opt.isEmpty()) {
				return;
			}
			try (InputStream in = opt.get().open(); NativeImage img = NativeImage.read(in)) {
				final int rawW = img.getWidth();
				final int rawH = img.getHeight();
				if (rawW <= 0 || rawH <= 0) {
					return;
				}
				final int w = Math.min(256, rawW);
				final int h = Math.min(256, rawH);
				final boolean[] mask = new boolean[w * h];
				for (int y = 0; y < h; y++) {
					final int sy = (y * rawH) / h;
					for (int x = 0; x < w; x++) {
						final int sx = (x * rawW) / w;
						final int px = img.getPixel(sx, sy);
						final int a = (px >>> 24) & 0xFF;
						mask[y * w + x] = a >= 128;
					}
				}
				cloudMaskW = w;
				cloudMaskH = h;
				cloudMask = mask;
			}
		} catch (Exception e) {
			VermeilMod.LOGGER.warn("Could not sample clouds.png mask for 3D clouds", e);
		}
	}

	private static boolean isCloudSolid(final int x, final int z) {
		if (cloudMask == null || cloudMaskW <= 0 || cloudMaskH <= 0) {
			return false;
		}
		final int wx = ((x % cloudMaskW) + cloudMaskW) % cloudMaskW;
		final int wz = ((z % cloudMaskH) + cloudMaskH) % cloudMaskH;
		return cloudMask[wz * cloudMaskW + wx];
	}

	/**
	 * Renders authentic Minecraft 3D extruded Fancy Clouds sampled from {@code clouds.png},
	 * with per-face directional twilight shading (bright moonlit +Z front walls, medium ±X side
	 * bevels, deep shaded -Y underside), exact back-to-front painter's ordering, and horizon fade.
	 */
	private static void drawFancy3DClouds(
		final PoseStack.Pose pose, final VertexConsumer vc,
		final DioramaScene scene,
		final float camX, final float camY, final float camZ,
		final float timeSec
	) {
		// Exact vanilla Minecraft Fancy Clouds proportions (3:1 cell-to-height) matching high-sky scale
		final float cellSize = 2.8F;
		final float thickness = 1.05F;
		final float y0 = camY + 18.8F;
		final float y1 = y0 + thickness;

		final float driftCells = timeSec * 0.24F + 41.5F;
		final int baseIx = (int) Math.floor(driftCells);
		final float fracX = (driftCells - baseIx) * cellSize;
		final int baseIz = 58;

		// Distinct 3-tone directional shading so vertical cloud walls & undersides read cleanly in 3D
		final int frontCol = blendRgb(0xBDD2F8, scene.skyHorizonRgb, 0.15F);
		final int sideCol = blendRgb(0x88A3D8, scene.skyMidRgb, 0.28F);
		final int botCol = blendRgb(0x526A9E, scene.skyMidRgb, 0.44F);
		final int maxAlpha = 224;
		final float fadeStart = 58.0F;
		final float fadeEnd = 112.0F;

		// Painter's order: farthest Z (-38) to nearest Z (+2), outer X inward toward center X (0)
		for (int gz = -38; gz <= 2; gz++) {
			final int cz = baseIz + gz;
			final float z0 = camZ + gz * cellSize;
			final float z1 = z0 + cellSize;
			for (int gx = -30; gx < 0; gx++) {
				emitFancyCloudCell(pose, vc, camX, camZ, baseIx + gx, cz, camX + gx * cellSize - fracX, cellSize, y0, y1, z0, z1, frontCol, sideCol, botCol, maxAlpha, fadeStart, fadeEnd);
			}
			for (int gx = 30; gx >= 0; gx--) {
				emitFancyCloudCell(pose, vc, camX, camZ, baseIx + gx, cz, camX + gx * cellSize - fracX, cellSize, y0, y1, z0, z1, frontCol, sideCol, botCol, maxAlpha, fadeStart, fadeEnd);
			}
		}
	}

	private static void emitFancyCloudCell(
		final PoseStack.Pose pose, final VertexConsumer vc,
		final float camX, final float camZ,
		final int cx, final int cz,
		final float x0, final float cellSize,
		final float y0, final float y1,
		final float z0, final float z1,
		final int frontCol, final int sideCol, final int botCol,
		final int maxAlpha, final float fadeStart, final float fadeEnd
	) {
		if (!isCloudSolid(cx, cz)) {
			return;
		}
		final float x1 = x0 + cellSize;
		final int a = cloudHorizonAlpha((x0 + x1) * 0.5F - camX, (z0 + z1) * 0.5F - camZ, fadeStart, fadeEnd, maxAlpha);
		if (a <= 2) {
			return;
		}
		// Side bevel facing camera (+X when left of camera, -X when right of camera)
		if (x1 < camX && !isCloudSolid(cx + 1, cz)) {
			quadColor(pose, vc, x1, y1, z1, sideCol, a, x1, y0, z1, sideCol, a, x1, y0, z0, sideCol, a, x1, y1, z0, sideCol, a);
		} else if (x0 > camX && !isCloudSolid(cx - 1, cz)) {
			quadColor(pose, vc, x0, y1, z0, sideCol, a, x0, y0, z0, sideCol, a, x0, y0, z1, sideCol, a, x0, y1, z1, sideCol, a);
		}
		// Underside (-Y) — always visible since clouds sit above camera
		quadColor(pose, vc, x0, y0, z0, botCol, a, x1, y0, z0, botCol, a, x1, y0, z1, botCol, a, x0, y0, z1, botCol, a);
		// Front vertical wall (+Z) facing camera — bright moonlit 3D rim!
		if (z1 < camZ && !isCloudSolid(cx, cz + 1)) {
			quadColor(pose, vc, x0, y1, z1, frontCol, a, x0, y0, z1, frontCol, a, x1, y0, z1, frontCol, a, x1, y1, z1, frontCol, a);
		}
	}

	private static int cloudHorizonAlpha(
		final float dx, final float dz, final float fadeStart, final float fadeEnd, final int maxAlpha
	) {
		final float dist = (float) Math.hypot(dx, dz);
		if (dist >= fadeEnd) {
			return 0;
		}
		if (dist <= fadeStart) {
			return maxAlpha;
		}
		final float t = 1.0F - (dist - fadeStart) / (fadeEnd - fadeStart);
		return Math.round(t * t * maxAlpha);
	}

	private static void drawGlowHalos(
		final PoseStack.Pose pose, final VertexConsumer vc,
		final DioramaScene scene,
		final Vector3f camRight, final Vector3f camUp,
		final float warmthPulse
	) {
		for (DioramaScene.GlowHalo h : scene.halos) {
			final int alpha = Math.round(h.alpha() * warmthPulse * 255.0F);
			drawRadialDisc(pose, vc, h.x(), h.y(), h.z(), camRight, camUp, h.radius(), h.rgb(), alpha);
		}
	}

	private static void drawRadialDisc(
		final PoseStack.Pose pose, final VertexConsumer vc,
		final float cx, final float cy, final float cz,
		final Vector3f right, final Vector3f up,
		final float radius, final int rgb, final int centerAlpha
	) {
		final int segs = 10;
		for (int i = 0; i < segs; i++) {
			final float a0 = (float) (i * Math.PI * 2.0 / segs);
			final float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs);
			final float c0 = (float) Math.cos(a0) * radius, s0 = (float) Math.sin(a0) * radius;
			final float c1 = (float) Math.cos(a1) * radius, s1 = (float) Math.sin(a1) * radius;
			final float x0 = cx + right.x * c0 + up.x * s0, y0 = cy + right.y * c0 + up.y * s0, z0 = cz + right.z * c0 + up.z * s0;
			final float x1 = cx + right.x * c1 + up.x * s1, y1 = cy + right.y * c1 + up.y * s1, z1 = cz + right.z * c1 + up.z * s1;
			quadColor(pose, vc, cx, cy, cz, rgb, centerAlpha, x0, y0, z0, rgb, 0, x1, y1, z1, rgb, 0, cx, cy, cz, rgb, centerAlpha);
		}
	}

	private static void drawSkylightBeam(
		final PoseStack.Pose pose, final VertexConsumer vc,
		final DioramaScene scene, final Vector3f camRight
	) {
		final float tx = scene.beamX, ty = scene.beamTopY, tz = scene.beamZ;
		final float bx = scene.beamX - 1.4F, by = scene.beamBotY, bz = scene.beamZ + 1.0F;
		final float topW = 2.8F, botW = 4.8F;
		final int col = 0xC6F2FF;
		final float[] offsets = {-1.0F, -0.38F, 0.38F, 1.0F};
		final int[] topA = {0, 30, 30, 0};
		final int[] botA = {0, 10, 10, 0};
		for (int k = 0; k < 3; k++) {
			final float o0 = offsets[k], o1 = offsets[k + 1];
			quadColor(
				pose, vc,
				tx + camRight.x * (topW * o0), ty, tz + camRight.z * (topW * o0), col, topA[k],
				tx + camRight.x * (topW * o1), ty, tz + camRight.z * (topW * o1), col, topA[k + 1],
				bx + camRight.x * (botW * o1), by, bz + camRight.z * (botW * o1), col, botA[k + 1],
				bx + camRight.x * (botW * o0), by, bz + camRight.z * (botW * o0), col, botA[k]
			);
		}
	}

	private static void drawPlayerGroundShadow(
		final PoseStack.Pose pose, final VertexConsumer vc,
		final float px, final float py, final float pz
	) {
		final float r = 0.44F;
		final int segs = 10;
		for (int i = 0; i < segs; i++) {
			final float a0 = (float) (i * Math.PI * 2.0 / segs);
			final float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs);
			quadColor(
				pose, vc,
				px, py, pz, 0x05060C, 110,
				px + (float) Math.cos(a0) * r, py, pz + (float) Math.sin(a0) * r, 0x05060C, 0,
				px + (float) Math.cos(a1) * r, py, pz + (float) Math.sin(a1) * r, 0x05060C, 0,
				px, py, pz, 0x05060C, 110
			);
		}
	}

	private static void updateParticles(final DioramaScene scene, final float dt, final float timeSec) {
		final boolean hasEmitters = !scene.emitters.isEmpty();
		final float anchorX = scene.targetX;
		final float anchorY = scene.playerY;
		final float anchorZ = scene.targetZ;

		if (!particlesSeededForScene) {
			particlesSeededForScene = true;
			final boolean seedEmittersNow = !emitterParticlesSeeded;
			if (hasEmitters) {
				emitterParticlesSeeded = true;
			}
			final boolean hasLeafAnchors = !scene.petalAnchors.isEmpty();
			for (int i = 0; i < PARTICLE_COUNT; i++) {
				if (PEMITTER[i] && hasEmitters) {
					if (seedEmittersNow) {
						final DioramaScene.Emitter em = scene.emitters.get(i % scene.emitters.size());
						PX[i] = em.x() + (float) Math.sin(i * 7.1F) * 0.22F;
						PY[i] = em.y() + ((i * 0.37F) % 3.2F);
						PZ[i] = em.z() + (float) Math.cos(i * 9.3F) * 0.22F;
					}
				} else if (scene.particleMood == DioramaScene.ParticleMood.CHERRY_PETALS && hasLeafAnchors) {
					final float[] a = scene.petalAnchors.get((i * 17) % scene.petalAnchors.size());
					final float fallDist = (i * 0.67F) % 4.6F;
					PX[i] = a[0] + fallDist * 0.32F;
					PY[i] = Math.max(anchorY + 0.1F, a[1] - fallDist);
					PZ[i] = a[2] + fallDist * 0.12F;
				} else {
					PX[i] = anchorX - 8.5F + ((i * 1.63F) % 17.0F);
					PY[i] = anchorY + 0.5F + ((i * 0.91F) % 6.5F);
					PZ[i] = anchorZ - 11.0F + ((i * 1.47F) % 16.0F);
				}
			}
		}

		for (int i = 0; i < PARTICLE_COUNT; i++) {
			PPHASE[i] += dt * 1.8F;
			if (PEMITTER[i] && hasEmitters) {
				final DioramaScene.Emitter em = scene.emitters.get(i % scene.emitters.size());
				final boolean isSmoke = em.smokeOnly() || (i % 3 == 0);
				final float maxRise = em.smokeOnly() ? 5.2F : (isSmoke ? 4.2F : 3.0F);
				PX[i] += ((isSmoke ? 0.18F : 0.06F) + PVX[i] * 0.34F + (float) Math.sin(PPHASE[i] * (isSmoke ? 0.75F : 1.5F)) * 0.20F) * dt;
				PY[i] += (isSmoke ? (0.56F + PVY[i] * 0.20F) : (0.74F + PVY[i] * 0.42F)) * dt;
				PZ[i] += (PVZ[i] * 0.32F + (float) Math.cos(PPHASE[i] * (isSmoke ? 0.75F : 1.5F)) * 0.18F) * dt;
				if (PY[i] > em.y() + maxRise || PY[i] < em.y() - 0.5F || Math.hypot(PX[i] - em.x(), PZ[i] - em.z()) > 2.8F) {
					PX[i] = em.x() + (float) Math.sin(i * 19.3F + timeSec * 1.7F) * 0.22F;
					PY[i] = em.y() + 0.08F;
					PZ[i] = em.z() + (float) Math.cos(i * 23.7F + timeSec * 1.7F) * 0.22F;
				}
				continue;
			}

			switch (scene.particleMood) {
				case CHERRY_PETALS -> {
					// Delicate breeze flutter beneath real CHERRY_LEAVES canopies!
					PX[i] += (0.28F + (float) Math.sin(PPHASE[i] * 0.9F + i) * 0.22F) * dt;
					PY[i] -= (0.34F + PVY[i] * 0.16F) * dt;
					PZ[i] += (0.10F + (float) Math.cos(PPHASE[i] * 0.75F + i) * 0.16F) * dt;
					if (PY[i] < anchorY - 1.2F || PX[i] > anchorX + 12.0F) {
						if (!scene.petalAnchors.isEmpty()) {
							final int pick = Math.abs((i * 31 + Math.round(timeSec * 11.0F)) % scene.petalAnchors.size());
							final float[] a = scene.petalAnchors.get(pick);
							PX[i] = a[0] + ((i % 3) - 1) * 0.25F;
							PY[i] = a[1];
							PZ[i] = a[2] + (((i / 3) % 3) - 1) * 0.25F;
						} else {
							PX[i] = anchorX - 9.0F + ((i * 1.73F + timeSec * 0.5F) % 16.0F);
							PY[i] = anchorY + 4.5F + (i % 4) * 0.7F;
							PZ[i] = anchorZ - 11.0F + ((i * 2.41F + timeSec * 0.4F) % 15.0F);
						}
					}
				}
				case SNOWFLAKES -> {
					PX[i] += (float) Math.sin(PPHASE[i] * 0.85F) * 0.24F * dt;
					PY[i] -= (0.52F + PVY[i] * 0.32F) * dt;
					PZ[i] += (float) Math.cos(PPHASE[i] * 0.65F) * 0.20F * dt;
					if (PY[i] < anchorY - 0.5F) {
						PX[i] = anchorX - 9.0F + ((i * 1.97F) % 18.0F);
						PY[i] = anchorY + 6.5F + (i % 4) * 1.0F;
						PZ[i] = anchorZ - 11.0F + ((i * 2.83F) % 16.0F);
					}
				}
				case LUSH_SPORES -> {
					PX[i] += (float) Math.sin(PPHASE[i] * 0.65F + i) * 0.20F * dt;
					PY[i] += (float) Math.cos(PPHASE[i] * 0.80F + i) * 0.14F * dt;
					PZ[i] += (float) Math.sin(PPHASE[i] * 0.55F - i) * 0.20F * dt;
					if (PY[i] < anchorY - 0.5F || PY[i] > anchorY + 7.0F) {
						PX[i] = anchorX - 7.0F + ((i * 1.83F) % 14.0F);
						PY[i] = anchorY + 0.6F + (i % 6) * 0.9F;
						PZ[i] = anchorZ - 11.0F + ((i * 2.17F) % 15.0F);
					}
				}
				case NONE -> {
				}
			}
		}
	}

	private static void drawTexturedParticles(
		final PoseStack.Pose pose, final VertexConsumer vc,
		final DioramaScene scene,
		final float camX, final float camY, final float camZ,
		final Vector3f camRight, final Vector3f camUp,
		final float timeSec
	) {
		final boolean hasEmitters = !scene.emitters.isEmpty();
		for (int i = 0; i < PARTICLE_COUNT; i++) {
			final float cdx = PX[i] - camX, cdy = PY[i] - camY, cdz = PZ[i] - camZ;
			final float distSq = cdx * cdx + cdy * cdy + cdz * cdz;
			if (distSq < 9.0F) {
				continue;
			}
			final float distFade = clamp(1.0F - ((float) Math.sqrt(distSq) - 18.0F) / 16.0F, 0.22F, 1.0F);

			if (PEMITTER[i] && hasEmitters) {
				final DioramaScene.Emitter em = scene.emitters.get(i % scene.emitters.size());
				final boolean isSmoke = em.smokeOnly() || (i % 3 == 0);
				final float maxRise = em.smokeOnly() ? 5.2F : (isSmoke ? 4.2F : 3.0F);
				final float life = clamp((PY[i] - em.y()) / maxRise, 0.0F, 1.0F);
				if (isSmoke) {
					final TextureAtlasSprite sp = SMOKE_SPRITES[Math.min(SMOKE_SPRITES.length - 1, (int) (life * SMOKE_SPRITES.length))];
					final float fadeIn = Math.min(1.0F, life * 4.0F);
					final int alpha = Math.round(fadeIn * (1.0F - life) * (em.smokeOnly() ? 105.0F : 76.0F) * distFade);
					if (sp != null && alpha > 6) {
						final int smokeCol = em.smokeOnly() ? 0xB8C2D6 : 0xB4BAC8;
						billboardSprite(pose, vc, PX[i], PY[i], PZ[i], camRight, camUp, 0.14F + life * 0.20F, 0.0F, sp, smokeCol, alpha);
					}
				} else {
					final TextureAtlasSprite sp = (i % 2 == 0 && lavaSprite != null)
						? lavaSprite
						: (flameSprite != null ? flameSprite : glowSprite);
					final int alpha = Math.round((1.0F - life * life) * 235.0F * distFade);
					if (sp != null && alpha > 10) {
						final int emberCol = blendRgb(0xFFE066, 0xFF5618, life);
						final float size = (i % 2 == 0 ? 0.068F : 0.052F) * (1.0F - life * 0.45F);
						billboardSprite(pose, vc, PX[i], PY[i], PZ[i], camRight, camUp, size, 0.0F, sp, emberCol, alpha);
					}
				}
				continue;
			}

			switch (scene.particleMood) {
				case CHERRY_PETALS -> {
					final TextureAtlasSprite sp = CHERRY_SPRITES[i % CHERRY_SPRITES.length];
					if (sp != null) {
						// Delicate, twilight-lit tumbling petal falling softly from real cherry leaves!
						final float groundFade = clamp((PY[i] - (scene.playerY - 1.1F)) / 1.1F, 0.0F, 1.0F);
						final float size = 0.048F + (i % 3) * 0.008F;
						final float rot = PPHASE[i] * 0.65F + i * 0.7F;
						final int alpha = Math.round(178.0F * distFade * groundFade);
						if (alpha > 8) {
							billboardSprite(pose, vc, PX[i], PY[i], PZ[i], camRight, camUp, size, rot, sp, 0xC6A0B8, alpha);
						}
					}
				}
				case SNOWFLAKES -> {
					if (snowSprite != null) {
						billboardSprite(pose, vc, PX[i], PY[i], PZ[i], camRight, camUp, 0.062F, 0.0F, snowSprite, 0xDCE8FC, Math.round(185.0F * distFade));
					}
				}
				case LUSH_SPORES -> {
					if (glowSprite != null) {
						final float glow = 0.45F + 0.55F * (float) Math.sin(timeSec * 2.0F + PPHASE[i]);
						final int col = (i % 3 == 0) ? 0x9EF074 : 0xFCD658;
						billboardSprite(pose, vc, PX[i], PY[i], PZ[i], camRight, camUp, 0.068F, 0.0F, glowSprite, col, Math.round(glow * 195.0F * distFade));
					}
				}
				case NONE -> {
				}
			}
		}
	}

	private static void billboardSprite(
		final PoseStack.Pose pose, final VertexConsumer vc,
		final float cx, final float cy, final float cz,
		final Vector3f right, final Vector3f up,
		final float half, final float rotRad, final TextureAtlasSprite sp,
		final int rgb, final int alpha
	) {
		final float cos = rotRad == 0.0F ? 1.0F : (float) Math.cos(rotRad);
		final float sin = rotRad == 0.0F ? 0.0F : (float) Math.sin(rotRad);
		final float rx = (right.x * cos + up.x * sin) * half;
		final float ry = (right.y * cos + up.y * sin) * half;
		final float rz = (right.z * cos + up.z * sin) * half;
		final float ux = (up.x * cos - right.x * sin) * half;
		final float uy = (up.y * cos - right.y * sin) * half;
		final float uz = (up.z * cos - right.z * sin) * half;
		final int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
		final float u0 = sp.getU0(), v0 = sp.getV0(), u1 = sp.getU1(), v1 = sp.getV1();
		// CCW facing camera (TL -> BL -> BR -> TR) so RenderTypes.text() backface culling keeps 100% of particles!
		vc.addVertex(pose, cx - rx + ux, cy - ry + uy, cz - rz + uz).setColor(r, g, b, alpha).setUv(u0, v0).setLight(FULL_BRIGHT);
		vc.addVertex(pose, cx - rx - ux, cy - ry - uy, cz - rz - uz).setColor(r, g, b, alpha).setUv(u0, v1).setLight(FULL_BRIGHT);
		vc.addVertex(pose, cx + rx - ux, cy + ry - uy, cz + rz - uz).setColor(r, g, b, alpha).setUv(u1, v1).setLight(FULL_BRIGHT);
		vc.addVertex(pose, cx + rx + ux, cy + ry + uy, cz + rz + uz).setColor(r, g, b, alpha).setUv(u1, v0).setLight(FULL_BRIGHT);
	}

	private static void billboardColor(
		final PoseStack.Pose pose, final VertexConsumer vc,
		final float cx, final float cy, final float cz,
		final Vector3f right, final Vector3f up,
		final float half, final int rgb, final int alpha
	) {
		final float rx = right.x * half, ry = right.y * half, rz = right.z * half;
		final float ux = up.x * half, uy = up.y * half, uz = up.z * half;
		quadColor(
			pose, vc,
			cx - rx + ux, cy - ry + uy, cz - rz + uz, rgb, alpha,
			cx + rx + ux, cy + ry + uy, cz + rz + uz, rgb, alpha,
			cx + rx - ux, cy + ry - uy, cz + rz - uz, rgb, alpha,
			cx - rx - ux, cy - ry - uy, cz - rz - uz, rgb, alpha
		);
	}

	private static void quadColor(
		final PoseStack.Pose pose, final VertexConsumer vc,
		final float x0, final float y0, final float z0, final int rgb0, final int a0,
		final float x1, final float y1, final float z1, final int rgb1, final int a1,
		final float x2, final float y2, final float z2, final int rgb2, final int a2,
		final float x3, final float y3, final float z3, final int rgb3, final int a3
	) {
		vc.addVertex(pose, x0, y0, z0).setColor((rgb0 >> 16) & 0xFF, (rgb0 >> 8) & 0xFF, rgb0 & 0xFF, a0);
		vc.addVertex(pose, x1, y1, z1).setColor((rgb1 >> 16) & 0xFF, (rgb1 >> 8) & 0xFF, rgb1 & 0xFF, a1);
		vc.addVertex(pose, x2, y2, z2).setColor((rgb2 >> 16) & 0xFF, (rgb2 >> 8) & 0xFF, rgb2 & 0xFF, a2);
		vc.addVertex(pose, x3, y3, z3).setColor((rgb3 >> 16) & 0xFF, (rgb3 >> 8) & 0xFF, rgb3 & 0xFF, a3);
	}

	private static int darkenRgb(final int rgb, final float mul) {
		final int r = Math.min(255, Math.round(((rgb >> 16) & 0xFF) * mul));
		final int g = Math.min(255, Math.round(((rgb >> 8) & 0xFF) * mul));
		final int b = Math.min(255, Math.round((rgb & 0xFF) * mul));
		return (r << 16) | (g << 8) | b;
	}

	private static int blendRgb(final int a, final int b, final float t) {
		final int r = Math.round(((a >> 16) & 0xFF) * (1.0F - t) + ((b >> 16) & 0xFF) * t);
		final int g = Math.round(((a >> 8) & 0xFF) * (1.0F - t) + ((b >> 8) & 0xFF) * t);
		final int bl = Math.round((a & 0xFF) * (1.0F - t) + (b & 0xFF) * t);
		return (r << 16) | (g << 8) | bl;
	}

	private static float clamp(final float v, final float lo, final float hi) {
		return Math.max(lo, Math.min(hi, v));
	}
}
