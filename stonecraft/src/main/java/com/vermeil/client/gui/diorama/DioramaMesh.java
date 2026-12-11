package com.vermeil.client.gui.diorama;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColors;
//? if >=26.1 {
import net.minecraft.client.color.block.BlockTintSource;
//?}
import net.minecraft.client.model.geom.builders.UVPair;
//? if >=26.1 {
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
//?}
//? if <=1.21.11 {
/*import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
*///?}
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.joml.Vector3fc;

/**
 * Baked static 3D block mesh rendered through Minecraft's native {@code BLOCK} vertex format
 * ({@code RenderTypes.cutoutMovingBlock()} / {@code translucentMovingBlock()}) with:
 * <ul>
 *   <li>Twilight chiaroscuro grading: deep twilight indigo ambient + smooth circular
 *       radial campfire &amp; lantern light pools on foreground terrain.</li>
 *   <li>True per-vertex 3D camera-distance aerial fog + low-lying valley gorge mist over real
 *       {@code 1x1x1} textured Minecraft blocks across foreground, midground, and far ridges.</li>
 *   <li>Ray-marched directional cast shadows + 3D BFS sky/block occlusion + smooth 4-corner AO.</li>
 * </ul>
 */
public final class DioramaMesh {
	private static final int FULL_BRIGHT = 0x00F000F0;
	private static final Direction[] DIRECTIONS = Direction.values();

	private static final byte SWAY_NONE = 0;
	private static final byte SWAY_PLANT = 1;
	private static final byte SWAY_VINE = 2;
	private static final byte SWAY_LEAVES = 3;
	private static final byte SWAY_FLAME = 4;
	private static final byte SWAY_WATER = 5;

	private static final float[] SIN_LUT = new float[256];
	private static final float RAD_TO_LUT = 256.0F / (float) (Math.PI * 2.0);

	static {
		for (int i = 0; i < 256; i++) {
			SIN_LUT[i] = (float) Math.sin(i * (Math.PI * 2.0 / 256.0));
		}
	}

	private static float fastSin(final float rad) {
		return SIN_LUT[((int) Math.floor(rad * RAD_TO_LUT)) & 255];
	}

	private static float fastCos(final float rad) {
		return SIN_LUT[(((int) Math.floor(rad * RAD_TO_LUT)) + 64) & 255];
	}

	private static final class Buffer {
		float[] x = new float[16384];
		float[] y = new float[16384];
		float[] z = new float[16384];
		float[] u = new float[16384];
		float[] v = new float[16384];
		float[] br = new float[16384];
		float[] bg = new float[16384];
		float[] bb = new float[16384];
		float[] wr = new float[16384];
		float[] wg = new float[16384];
		float[] wb = new float[16384];
		float[] alpha = new float[16384];
		byte[] swayKind = new byte[16384];
		float[] swayAmp = new float[16384];
		int count;

		void ensure(final int extra) {
			if (count + extra <= x.length) {
				return;
			}
			final int next = Math.max(x.length * 2, count + extra);
			x = grow(x, next);
			y = grow(y, next);
			z = grow(z, next);
			u = grow(u, next);
			v = grow(v, next);
			br = grow(br, next);
			bg = grow(bg, next);
			bb = grow(bb, next);
			wr = grow(wr, next);
			wg = grow(wg, next);
			wb = grow(wb, next);
			alpha = grow(alpha, next);
			swayKind = growByte(swayKind, next);
			swayAmp = grow(swayAmp, next);
		}

		private static float[] grow(final float[] src, final int next) {
			final float[] dst = new float[next];
			System.arraycopy(src, 0, dst, 0, src.length);
			return dst;
		}

		private static byte[] growByte(final byte[] src, final int next) {
			final byte[] dst = new byte[next];
			System.arraycopy(src, 0, dst, 0, src.length);
			return dst;
		}

		void addVertex(
			final float vx, final float vy, final float vz,
			final float vu, final float vv,
			final float baseR, final float baseG, final float baseB,
			final float warmR, final float warmG, final float warmB,
			final float a, final byte kind, final float amp
		) {
			ensure(1);
			final int i = count++;
			x[i] = vx;
			y[i] = vy;
			z[i] = vz;
			u[i] = vu;
			v[i] = vv;
			br[i] = baseR;
			bg[i] = baseG;
			bb[i] = baseB;
			wr[i] = warmR;
			wg[i] = warmG;
			wb[i] = warmB;
			alpha[i] = a;
			swayKind[i] = kind;
			swayAmp[i] = amp;
		}

		void trim() {
			if (count < x.length) {
				final int n = Math.max(1, count);
				x = java.util.Arrays.copyOf(x, n);
				y = java.util.Arrays.copyOf(y, n);
				z = java.util.Arrays.copyOf(z, n);
				u = java.util.Arrays.copyOf(u, n);
				v = java.util.Arrays.copyOf(v, n);
				br = java.util.Arrays.copyOf(br, n);
				bg = java.util.Arrays.copyOf(bg, n);
				bb = java.util.Arrays.copyOf(bb, n);
				wr = java.util.Arrays.copyOf(wr, n);
				wg = java.util.Arrays.copyOf(wg, n);
				wb = java.util.Arrays.copyOf(wb, n);
				alpha = java.util.Arrays.copyOf(alpha, n);
				swayKind = java.util.Arrays.copyOf(swayKind, n);
				swayAmp = java.util.Arrays.copyOf(swayAmp, n);
			}
		}

		void emit(
			final PoseStack.Pose pose,
			final VertexConsumer vc,
			final float warmthPulse,
			final float timeSec,
			final boolean animateNature
		) {
			for (int i = 0; i < count; i++) {
				float vx = x[i];
				float vy = y[i];
				float vz = z[i];
				final byte k = swayKind[i];
				if (k != SWAY_NONE && (animateNature || k == SWAY_FLAME || k == SWAY_WATER)) {
					final float amp = swayAmp[i];
					switch (k) {
						case SWAY_PLANT -> {
							final float p = timeSec * 2.25F + vx * 0.45F + vz * 0.35F;
							final float gust = fastSin(timeSec * 0.92F + vx * 0.18F - vz * 0.22F);
							vx += (fastSin(p) * 0.056F + gust * 0.024F) * amp;
							vz += fastCos(p * 0.85F) * 0.032F * amp;
						}
						case SWAY_VINE -> {
							final float p = timeSec * 1.45F + vx * 0.55F + vz * 0.45F - vy * 0.25F;
							vx += fastSin(p) * 0.042F * amp;
							vz += fastCos(p * 0.90F) * 0.034F * amp;
						}
						case SWAY_LEAVES -> {
							final float p = timeSec * 1.55F + vx * 0.35F + vy * 0.25F + vz * 0.35F;
							vx += fastSin(p) * 0.020F * amp;
							vy += fastCos(p * 1.15F) * 0.011F * amp;
							vz += fastCos(p * 0.85F) * 0.016F * amp;
						}
						case SWAY_FLAME -> {
							final float p = timeSec * 7.6F + vx * 3.1F + vz * 2.7F;
							vx += fastSin(p) * 0.044F * amp;
							vy += fastCos(p * 1.35F) * 0.052F * amp;
							vz += fastCos(p * 0.95F) * 0.038F * amp;
						}
						case SWAY_WATER -> {
							final float p = timeSec * 2.35F + vx * 0.85F + vz * 0.65F;
							vy += fastSin(p) * 0.024F * amp;
						}
						default -> {}
					}
				}
				final int r = clampByte(br[i] + wr[i] * warmthPulse);
				final int g = clampByte(bg[i] + wg[i] * warmthPulse);
				final int b = clampByte(bb[i] + wb[i] * warmthPulse);
				final int a = clampByte(alpha[i]);
				vc.addVertex(pose, vx, vy, vz)
					.setColor(r, g, b, a)
					.setUv(u[i], v[i])
					.setLight(FULL_BRIGHT)
					.setNormal(0.0F, 1.0F, 0.0F);
			}
		}
	}

	private final Buffer solidCutout = new Buffer();
	private final Buffer translucent = new Buffer();
	private final List<TextureAtlasSprite> usedSprites = new ArrayList<>();
	private final List<float[]> campfireCenters = new ArrayList<>();

	public int solidVertexCount() {
		return solidCutout.count;
	}

	public int translucentVertexCount() {
		return translucent.count;
	}

	public List<TextureAtlasSprite> usedSprites() {
		return usedSprites;
	}

	public List<float[]> campfireCenters() {
		return campfireCenters;
	}

	public void emitSolidCutout(
		final PoseStack.Pose pose, final VertexConsumer vc, final float warmthPulse, final float timeSec, final boolean animateNature
	) {
		solidCutout.emit(pose, vc, warmthPulse, timeSec, animateNature);
	}

	public void emitTranslucent(
		final PoseStack.Pose pose, final VertexConsumer vc, final float warmthPulse, final float timeSec, final boolean animateNature
	) {
		translucent.emit(pose, vc, warmthPulse, timeSec, animateNature);
	}

	public static DioramaMesh bake(final Minecraft mc, final DioramaScene scene) {
		final DioramaMesh mesh = new DioramaMesh();
		if (mc == null || scene == null) {
			return mesh;
		}

		// 0. Guarantee physical block attachments & auto-connect fences, walls, and snowy grass
		scene.finalizeArchitecture();

		final float camX = scene.cameraWorldX();
		final float camY = scene.cameraWorldY();
		final float camZ = scene.cameraWorldZ();

		// 1. Propagate 3D BFS Sky-Light & Block-Light + collect glow halos & radial point lights
		final int total = scene.sizeX * scene.sizeY * scene.sizeZ;
		final byte[] skyLight = new byte[total];
		final byte[] blockLight = new byte[total];
		scene.halos.clear();
		scene.pointLights.clear();
		scene.petalAnchors.clear();
		propagateLightAndHalos(scene, skyLight, blockLight, camX, camY, camZ);

		final float sLen = (float) Math.sqrt(
			scene.sunDirX * scene.sunDirX + scene.sunDirY * scene.sunDirY + scene.sunDirZ * scene.sunDirZ);
		final float sunDx = sLen > 0.001F ? scene.sunDirX / sLen : -0.45F;
		final float sunDy = sLen > 0.001F ? scene.sunDirY / sLen : 0.65F;
		final float sunDz = sLen > 0.001F ? scene.sunDirZ / sLen : -0.60F;

		//? if >=26.1 {
		final BlockStateModelSet modelSet = mc.getModelManager().getBlockStateModelSet();
		final List<BlockStateModelPart> parts = new ArrayList<>(4);
		//?}
		//? if <=1.21.11 {
		/*final BlockModelShaper modelShaper = mc.getModelManager().getBlockModelShaper();
		final List<BlockModelPart> parts = new ArrayList<>(4);
		*///?}
		final BlockColors blockColors = mc.getBlockColors();

		final float fogR = ((scene.fogRgb >> 16) & 0xFF) / 255.0F;
		final float fogG = ((scene.fogRgb >> 8) & 0xFF) / 255.0F;
		final float fogB = (scene.fogRgb & 0xFF) / 255.0F;
		final float mistR = ((scene.valleyMistRgb >> 16) & 0xFF) / 255.0F;
		final float mistG = ((scene.valleyMistRgb >> 8) & 0xFF) / 255.0F;
		final float mistB = (scene.valleyMistRgb & 0xFF) / 255.0F;
		//? if >=26.1 {
		final TextureAtlasSprite waterSprite = modelSet.getParticleMaterial(Blocks.WATER.defaultBlockState()).sprite();
		//?}
		//? if <=1.21.11 {
		/*final BlockStateModel waterModel = modelShaper.getBlockModel(Blocks.WATER.defaultBlockState());
		final TextureAtlasSprite waterSprite = waterModel != null ? waterModel.particleIcon() : null;
		*///?}
		final Set<TextureAtlasSprite> spriteCollector = new LinkedHashSet<>();
		if (waterSprite != null) {
			spriteCollector.add(waterSprite);
		}

		for (int gy = 0; gy < scene.sizeY; gy++) {
			for (int gz = 0; gz < scene.sizeZ; gz++) {
				for (int gx = 0; gx < scene.sizeX; gx++) {
					final BlockState state = scene.get(gx, gy, gz);
					if (state.isAir()) {
						continue;
					}
					final float wx0 = scene.worldX(gx);
					final float wy0 = gy;
					final float wz0 = scene.worldZ(gz);

					// Locked camera looks toward -Z: blocks strictly behind the camera plane are never visible
					if (wz0 > camZ + 1.5F) {
						continue;
					}

					if (state.is(Blocks.WATER)) {
						if (scene.get(gx, gy + 1, gz).isAir() && waterSprite != null) {
							emitWaterTop(
								mesh.translucent, scene, skyLight, blockLight, waterSprite,
								gx, gy, gz, wx0, wy0 + 0.88F, wz0,
								sunDx, sunDy, sunDz,
								camX, camY, camZ, fogR, fogG, fogB, mistR, mistG, mistB
							);
						}
						continue;
					}

					if (state.is(Blocks.CHERRY_LEAVES) && scene.get(gx, gy - 1, gz).isAir()) {
						final float dLeaf = (float) Math.hypot(wx0 - camX, wz0 - camZ);
						if (dLeaf >= 5.0F && dLeaf <= 28.0F) {
							scene.petalAnchors.add(new float[] {wx0 + 0.5F, wy0 - 0.08F, wz0 + 0.5F});
						}
					}

					if (state.getBlock() instanceof CampfireBlock && (!state.hasProperty(CampfireBlock.LIT) || state.getValue(CampfireBlock.LIT))) {
						mesh.campfireCenters.add(new float[] {wx0 + 0.5F, wy0 + 0.0625F, wz0 + 0.5F});
					}

					//? if >=26.1 {
					final BlockStateModel model = modelSet.get(state);
					//?}
					//? if <=1.21.11 {
					/*final BlockStateModel model = modelShaper.getBlockModel(state);
					*///?}
					if (model == null) {
						continue;
					}
					parts.clear();
					final long seed = (gx * 3129871L) ^ (gz * 116129781L) ^ (gy * 42317861L);
					model.collectParts(RandomSource.create(seed), parts);

					final boolean isCaveVine = state.is(Blocks.CAVE_VINES) || state.is(Blocks.CAVE_VINES_PLANT);
					final boolean emissive = !isCaveVine && state.getLightEmission() >= 8;

					final float toCamX = camX - (wx0 + 0.5F);
					final float toCamY = camY - (wy0 + 0.5F);
					final float toCamZ = camZ - (wz0 + 0.5F);

					//? if >=26.1 {
					for (BlockStateModelPart part : parts) {
					//?}
					//? if <=1.21.11 {
					/*for (BlockModelPart part : parts) {
					*///?}
						for (Direction dir : DIRECTIONS) {
							// Locked-camera backface culling (2.2-block margin safely covers subtle breathing sway)
							if (dir.getStepX() * toCamX + dir.getStepY() * toCamY + dir.getStepZ() * toCamZ < -2.2F) {
								continue;
							}
							final BlockState neighbor = scene.get(gx + dir.getStepX(), gy + dir.getStepY(), gz + dir.getStepZ());
							if (isFullOccluder(neighbor)) {
								continue;
							}
							final List<BakedQuad> quads = part.getQuads(dir);
							if (!quads.isEmpty()) {
								emitQuads(
									mesh, spriteCollector, scene, skyLight, blockLight, blockColors, state, quads,
									gx, gy, gz, wx0, wy0, wz0, emissive,
									sunDx, sunDy, sunDz,
									camX, camY, camZ, fogR, fogG, fogB, mistR, mistG, mistB
								);
							}
						}
						final List<BakedQuad> general = part.getQuads(null);
						if (!general.isEmpty()) {
							emitQuads(
								mesh, spriteCollector, scene, skyLight, blockLight, blockColors, state, general,
								gx, gy, gz, wx0, wy0, wz0, emissive,
								sunDx, sunDy, sunDz,
								camX, camY, camZ, fogR, fogG, fogB, mistR, mistG, mistB
							);
						}
					}
				}
			}
		}

		mesh.solidCutout.trim();
		mesh.translucent.trim();
		mesh.usedSprites.addAll(spriteCollector);
		return mesh;
	}

	private static void propagateLightAndHalos(
		final DioramaScene s,
		final byte[] sky,
		final byte[] block,
		final float camX,
		final float camY,
		final float camZ
	) {
		final ArrayDeque<Integer> skyQ = new ArrayDeque<>(4096);
		final ArrayDeque<Integer> blkQ = new ArrayDeque<>(2048);

		for (int x = 0; x < s.sizeX; x++) {
			for (int z = 0; z < s.sizeZ; z++) {
				int curSky = 15;
				for (int y = s.sizeY - 1; y >= 0; y--) {
					final BlockState st = s.get(x, y, z);
					final int atten = lightAttenuation(st);
					if (atten >= 15) {
						break;
					}
					curSky = Math.max(0, curSky - atten);
					if (curSky > 0) {
						final int idx = s.index(x, y, z);
						sky[idx] = (byte) curSky;
						skyQ.add(idx);
					}
				}
			}
		}

		for (int y = 0; y < s.sizeY; y++) {
			for (int z = 0; z < s.sizeZ; z++) {
				for (int x = 0; x < s.sizeX; x++) {
					final BlockState st = s.get(x, y, z);
					final int emit = st.getLightEmission();
					if (emit > 0) {
						final int idx = s.index(x, y, z);
						block[idx] = (byte) Math.min(15, emit);
						blkQ.add(idx);

						final float wx = s.worldX(x + 0.5F);
						final float wz = s.worldZ(z + 0.5F);
						final float dist = (float) Math.sqrt(
							(wx - camX) * (wx - camX) + (y - camY) * (y - camY) + (wz - camZ) * (wz - camZ));

						if (st.getBlock() instanceof CampfireBlock
							&& st.hasProperty(CampfireBlock.LIT) && st.getValue(CampfireBlock.LIT)) {
							// Rich radial orange firelight pool on surrounding ground!
							s.pointLights.add(new DioramaScene.PointLight(wx, y + 0.65F, wz, 8.8F, 1.92F, 0.96F, 0.30F));
							if (dist < 42.0F) {
								s.halos.add(new DioramaScene.GlowHalo(wx, y + 0.55F, wz, 0xFF8424, 1.55F, 0.32F));
							}
						} else if (st.getBlock() instanceof LanternBlock) {
							s.pointLights.add(new DioramaScene.PointLight(wx, y + 0.45F, wz, 5.4F, 1.25F, 0.74F, 0.26F));
							if (dist < 48.0F) {
								final float fade = dist > 28.0F ? 0.18F : 0.28F;
								s.halos.add(new DioramaScene.GlowHalo(wx, y + 0.38F, wz, 0xFFAE42, 0.95F, fade));
							}
						} else if (st.hasProperty(BlockStateProperties.BERRIES) && st.getValue(BlockStateProperties.BERRIES)) {
							if (dist < 38.0F) {
								s.halos.add(new DioramaScene.GlowHalo(wx, y + 0.48F, wz, 0xFFB83E, 0.78F, 0.22F));
							}
						}
					}
				}
			}
		}

		bfsDiffuse(s, sky, skyQ, true);
		bfsDiffuse(s, block, blkQ, false);
	}

	private static void bfsDiffuse(final DioramaScene s, final byte[] grid, final ArrayDeque<Integer> q, final boolean isSky) {
		final int sx = s.sizeX;
		final int sz = s.sizeZ;
		final int strideY = sx * sz;
		while (!q.isEmpty()) {
			final int idx = q.poll();
			final int lvl = grid[idx] & 0xFF;
			if (lvl <= 1) {
				continue;
			}
			final int y = idx / strideY;
			final int rem = idx - y * strideY;
			final int z = rem / sx;
			final int x = rem - z * sx;

			for (Direction d : DIRECTIONS) {
				final int nx = x + d.getStepX();
				final int ny = y + d.getStepY();
				final int nz = z + d.getStepZ();
				if (!s.inBounds(nx, ny, nz)) {
					continue;
				}
				final int atten = lightAttenuation(s.get(nx, ny, nz));
				if (atten >= 15) {
					continue;
				}
				final int drop = (isSky && d == Direction.DOWN && lvl == 15) ? atten : Math.max(1, atten + 1);
				final int nextLvl = lvl - drop;
				if (nextLvl <= 0) {
					continue;
				}
				final int nIdx = s.index(nx, ny, nz);
				if (nextLvl > (grid[nIdx] & 0xFF)) {
					grid[nIdx] = (byte) nextLvl;
					q.add(nIdx);
				}
			}
		}
	}

	private static int lightAttenuation(final BlockState st) {
		if (st.isAir()) {
			return 0;
		}
		if (st.getBlock() instanceof LeavesBlock) {
			return 2;
		}
		if (st.is(Blocks.WATER) || st.is(Blocks.GLASS)) {
			return 1;
		}
		if (isFullOccluder(st)) {
			return 15;
		}
		return 0;
	}

	private static float traceSunVisibility(
		final DioramaScene scene,
		final float gx, final float gy, final float gz,
		final float fnx, final float fny, final float fnz,
		final float sunDx, final float sunDy, final float sunDz
	) {
		float rx = gx + fnx * 0.12F + sunDx * 0.25F;
		float ry = gy + fny * 0.12F + sunDy * 0.25F;
		float rz = gz + fnz * 0.12F + sunDz * 0.25F;
		float vis = 1.0F;
		final float step = 0.60F;
		for (int i = 0; i < 24; i++) {
			rx += sunDx * step;
			ry += sunDy * step;
			rz += sunDz * step;
			final int ix = (int) Math.floor(rx);
			final int iy = (int) Math.floor(ry);
			final int iz = (int) Math.floor(rz);
			if (!scene.inBounds(ix, iy, iz)) {
				return vis;
			}
			final BlockState st = scene.get(ix, iy, iz);
			if (st.isAir()) {
				continue;
			}
			if (st.getBlock() instanceof LeavesBlock) {
				vis *= 0.66F;
				if (vis < 0.12F) {
					return 0.08F;
				}
			} else if (isFullOccluder(st) || st.canOcclude()) {
				return 0.0F;
			}
		}
		return vis;
	}

	private static void emitQuads(
		final DioramaMesh mesh,
		final Set<TextureAtlasSprite> spriteCollector,
		final DioramaScene scene,
		final byte[] skyLight,
		final byte[] blockLight,
		final BlockColors blockColors,
		final BlockState state,
		final List<BakedQuad> quads,
		final int gx, final int gy, final int gz,
		final float wx0, final float wy0, final float wz0,
		final boolean emissive,
		final float sunDx, final float sunDy, final float sunDz,
		final float camX, final float camY, final float camZ,
		final float fogR, final float fogG, final float fogB,
		final float mistR, final float mistG, final float mistB
	) {
		final boolean isGroundedPlant = isSwayingPlant(state);
		final boolean isHangingVine = state.is(Blocks.CAVE_VINES) || state.is(Blocks.CAVE_VINES_PLANT);
		final boolean isCampfire = state.getBlock() instanceof CampfireBlock;
		final boolean isFoliage = state.getBlock() instanceof LeavesBlock;
		final boolean vineTopAnchored = isHangingVine && isFullOccluder(scene.get(gx, gy + 1, gz));

		for (BakedQuad quad : quads) {
			// Skip vanilla campfire's 4 angled X-crossed flame quads (y > 0.5); rendered cleanly as a single
			// upright animated vanilla campfire_fire.png sprite cradled inside the 3D wooden logs!
			if (isCampfire && (quad.position(0).y() > 0.5F || quad.position(1).y() > 0.5F
				|| quad.position(2).y() > 0.5F || quad.position(3).y() > 0.5F)) {
				continue;
			}
			//? if >=26.1 {
			final BakedQuad.MaterialInfo mat = quad.materialInfo();
			final TextureAtlasSprite qSprite = mat.sprite();
			final boolean isTranslucent = mat.layer() == ChunkSectionLayer.TRANSLUCENT;
			final boolean isTinted = mat.isTinted();
			final int tintIndex = mat.tintIndex();
			//?}
			//? if <=1.21.11 {
			/*final TextureAtlasSprite qSprite = quad.sprite();
			final boolean isTranslucent = state.is(Blocks.WATER)
				|| state.getBlock() instanceof StainedGlassPaneBlock
				|| state.is(Blocks.GLASS_PANE);
			final boolean isTinted = quad.isTinted();
			final int tintIndex = quad.tintIndex();
			*///?}
			if (qSprite != null) {
				spriteCollector.add(qSprite);
			}
			final Buffer dst = isTranslucent ? mesh.translucent : mesh.solidCutout;
			final Direction face = quad.direction();
			final float fnx = face.getStepX();
			final float fny = face.getStepY();
			final float fnz = face.getStepZ();

			float tintR = 1.0F;
			float tintG = 1.0F;
			float tintB = 1.0F;
			if (isTinted) {
				final int rgb = resolveTint(scene, blockColors, state, tintIndex);
				tintR = ((rgb >> 16) & 0xFF) / 255.0F;
				tintG = ((rgb >> 8) & 0xFF) / 255.0F;
				tintB = (rgb & 0xFF) / 255.0F;
			}

			final float overlayPush = (isTinted && state.is(Blocks.GRASS_BLOCK) && face != Direction.UP) ? 0.0022F : 0.0F;
			final float faceMul = (face == Direction.UP) ? 1.00F
				: (face == Direction.DOWN ? 0.60F : (face.getAxis() == Direction.Axis.X ? 0.78F : 0.88F));
			final float ndotl = Math.max(0.0F, fnx * sunDx + fny * sunDy + fnz * sunDz);

			dst.ensure(4);
			for (int vi = 0; vi < 4; vi++) {
				final Vector3fc p = quad.position(vi);
				final float lx = p.x();
				final float ly = p.y();
				final float lz = p.z();
				final float vx = wx0 + lx + fnx * overlayPush;
				final float vy = wy0 + ly + fny * overlayPush;
				final float vz = wz0 + lz + fnz * overlayPush;
				final long packedUv = quad.packedUV(vi);
				final float vu = UVPair.unpackU(packedUv);
				final float vv = UVPair.unpackV(packedUv);

				final float ao = emissive ? 1.0F : computeVertexAo(scene, gx, gy, gz, face, lx, ly, lz);
				final float skyVal = emissive ? 1.0F : sampleSmoothLight(scene, skyLight, gx, gy, gz, face, lx, ly, lz);
				final float blkVal = emissive ? 1.0F : sampleSmoothLight(scene, blockLight, gx, gy, gz, face, lx, ly, lz);

				final float sunAmt;
				if (emissive) {
					sunAmt = 0.0F;
				} else if (skyVal > 0.15F && (ndotl > 0.02F || isFoliage)) {
					final float sunVis = traceSunVisibility(scene, gx + lx, gy + ly, gz + lz, fnx, fny, fnz, sunDx, sunDy, sunDz);
					final float wrapNdotL = isFoliage ? (0.42F + 0.58F * ndotl) : (0.18F + 0.82F * ndotl);
					sunAmt = sunVis * wrapNdotL * skyVal;
				} else {
					sunAmt = 0.0F;
				}

				final float skyCurve = (float) Math.pow(skyVal, 1.15);
				final float blkCurve = (float) Math.pow(blkVal, 1.55);

				// Cool twilight ambient + directional moonlight/dusk rim
				float baseR = (scene.deepShadeR + (scene.skyFillR - scene.deepShadeR) * skyCurve) * faceMul * ao
					+ scene.sunR * sunAmt * (0.72F + 0.28F * ao);
				float baseG = (scene.deepShadeG + (scene.skyFillG - scene.deepShadeG) * skyCurve) * faceMul * ao
					+ scene.sunG * sunAmt * (0.72F + 0.28F * ao);
				float baseB = (scene.deepShadeB + (scene.skyFillB - scene.deepShadeB) * skyCurve) * faceMul * ao
					+ scene.sunB * sunAmt * (0.72F + 0.28F * ao);

				// Smooth Euclidean circular campfire/lantern pool blended with BFS occlusion
				float radR = 0.0F;
				float radG = 0.0F;
				float radB = 0.0F;
				if (!emissive && blkVal > 0.02F && !scene.pointLights.isEmpty()) {
					final float occGate = Math.min(1.0F, blkVal * 2.2F);
					for (int li = 0; li < scene.pointLights.size(); li++) {
						final DioramaScene.PointLight pl = scene.pointLights.get(li);
						final float dx = pl.x() - vx;
						final float dy = pl.y() - vy;
						final float dz = pl.z() - vz;
						final float d2 = dx * dx + dy * dy + dz * dz;
						final float r2 = pl.radius() * pl.radius();
						if (d2 >= r2) {
							continue;
						}
						final float d = (float) Math.sqrt(d2);
						final float t = 1.0F - (d / pl.radius());
						final float smooth = t * t * (0.45F + 0.55F * t);
						final float nFacing = isFoliage ? 0.85F
							: Math.max(0.32F, 0.45F + 0.55F * ((dx * fnx + dy * fny + dz * fnz) / Math.max(0.35F, d)));
						final float w = smooth * nFacing * occGate;
						radR += pl.r() * w;
						radG += pl.g() * w;
						radB += pl.b() * w;
					}
				}

				final boolean isCaveVine = state.is(Blocks.CAVE_VINES) || state.is(Blocks.CAVE_VINES_PLANT);
				final boolean litBerryVine = isCaveVine && state.getLightEmission() > 0;

				float warmR = (scene.blockLitR * blkCurve * (isCaveVine ? 0.62F : 0.42F) + radR) * (0.76F + 0.24F * ao);
				float warmG = (scene.blockLitG * blkCurve * (isCaveVine ? 0.58F : 0.42F) + radG) * (0.76F + 0.24F * ao);
				float warmB = (scene.blockLitB * blkCurve * (isCaveVine ? 0.46F : 0.42F) + radB) * (0.76F + 0.24F * ao);
				if (isCaveVine) {
					// Keep all cave vine segments cohesive and softly lit, with a gentle extra warmth on berries (never a jarring dark/bright stripe!)
					baseR += litBerryVine ? 0.30F : 0.16F;
					baseG += litBerryVine ? 0.28F : 0.19F;
					baseB += litBerryVine ? 0.14F : 0.12F;
				}

				if (emissive) {
					baseR = 1.16F;
					baseG = 0.96F;
					baseB = 0.72F;
					warmR = 0.10F;
					warmG = 0.06F;
					warmB = 0.02F;
				} else {
					baseR *= tintR;
					baseG *= tintG;
					baseB *= tintB;
					warmR *= (0.40F + 0.60F * tintR);
					warmG *= (0.40F + 0.60F * tintG);
					warmB *= (0.40F + 0.60F * tintB);

					// Gentle filmic shoulder on total combined exposure so highlights never blow out
					baseR = softTone(baseR);
					baseG = softTone(baseG);
					baseB = softTone(baseB);
					warmR = softTone(warmR);
					warmG = softTone(warmG);
					warmB = softTone(warmB);
				}

				// True 3D camera-distance aerial fog + valley gorge mist (2nd & 3rd depth layer trick!)
				final float cdx = vx - camX;
				final float cdy = (vy - camY) * 0.32F;
				final float cdz = vz - camZ;
				final float camDist = (float) Math.sqrt(cdx * cdx + cdy * cdy + cdz * cdz);

				// 1) Low-lying valley mist settles into dips beyond the foreground camp bluff
				if (scene.valleyMistStrength > 0.001F && camDist > 13.5F && vy < scene.valleyMistTopY) {
					final float distGate = smoothstep(13.5F, 22.0F, camDist);
					final float heightT = clamp01((scene.valleyMistTopY - vy) / 4.2F);
					final float vMist = heightT * distGate * scene.valleyMistStrength * (emissive ? 0.35F : 1.0F);
					baseR = baseR * (1.0F - vMist) + mistR * vMist;
					baseG = baseG * (1.0F - vMist) + mistG * vMist;
					baseB = baseB * (1.0F - vMist) + mistB * vMist;
					warmR *= (1.0F - vMist * 0.80F);
					warmG *= (1.0F - vMist * 0.80F);
					warmB *= (1.0F - vMist * 0.80F);
				}

				// 2) Smooth distance aerial perspective fog over real 1x1x1 textured midground & far trees/cliffs
				final float distT = smoothstep(scene.fogStartDist, scene.fogEndDist, camDist);
				final float fogBlend = Math.min(0.95F, distT * (0.88F + 0.12F * distT)) * (emissive ? 0.46F : 1.0F);
				if (fogBlend > 0.001F) {
					baseR = baseR * (1.0F - fogBlend) + fogR * fogBlend;
					baseG = baseG * (1.0F - fogBlend) + fogG * fogBlend;
					baseB = baseB * (1.0F - fogBlend) + fogB * fogBlend;
					warmR *= (1.0F - fogBlend * 0.88F);
					warmG *= (1.0F - fogBlend * 0.88F);
					warmB *= (1.0F - fogBlend * 0.88F);
				}

				byte vSwayKind = SWAY_NONE;
				float vSwayAmp = 0.0F;
				if (isGroundedPlant && ly > 0.12F) {
					// Keep plant roots locked to dirt while swaying upper blades & petals in the wind!
					vSwayKind = SWAY_PLANT;
					vSwayAmp = clamp01((ly - 0.08F) / 0.85F);
				} else if (isHangingVine) {
					final float hangWeight = vineTopAnchored ? clamp01(1.0F - ly) : (0.55F + 0.45F * (1.0F - ly));
					if (hangWeight > 0.05F) {
						vSwayKind = SWAY_VINE;
						vSwayAmp = hangWeight;
					}
				} else if (isFoliage) {
					vSwayKind = SWAY_LEAVES;
					vSwayAmp = 1.0F;
				}

				dst.addVertex(
					vx, vy, vz, vu, vv,
					baseR, baseG, baseB,
					warmR, warmG, warmB,
					isTranslucent ? 0.86F : 1.0F,
					vSwayKind, vSwayAmp
				);
			}
		}
	}

	private static boolean isSwayingPlant(final BlockState st) {
		return st.is(Blocks.SHORT_GRASS) || st.is(Blocks.TALL_GRASS)
			|| st.is(Blocks.FERN) || st.is(Blocks.LARGE_FERN)
			|| st.is(Blocks.POPPY) || st.is(Blocks.DANDELION)
			|| st.is(Blocks.CORNFLOWER) || st.is(Blocks.OXEYE_DAISY)
			|| st.is(Blocks.ALLIUM) || st.is(Blocks.BLUE_ORCHID)
			|| st.is(Blocks.AZURE_BLUET) || st.is(Blocks.PINK_TULIP)
			|| st.is(Blocks.WHITE_TULIP) || st.is(Blocks.RED_TULIP)
			|| st.is(Blocks.ORANGE_TULIP) || st.is(Blocks.LILY_OF_THE_VALLEY)
			|| st.is(Blocks.SWEET_BERRY_BUSH) || st.is(Blocks.SPORE_BLOSSOM)
			|| st.is(Blocks.SMALL_DRIPLEAF) || st.is(Blocks.BIG_DRIPLEAF)
			|| st.is(Blocks.CHERRY_SAPLING) || st.is(Blocks.SPRUCE_SAPLING);
	}

	private static void emitWaterTop(
		final Buffer dst,
		final DioramaScene scene,
		final byte[] skyLight,
		final byte[] blockLight,
		final TextureAtlasSprite sprite,
		final int gx, final int gy, final int gz,
		final float wx0, final float wy, final float wz0,
		final float sunDx, final float sunDy, final float sunDz,
		final float camX, final float camY, final float camZ,
		final float fogR, final float fogG, final float fogB,
		final float mistR, final float mistG, final float mistB
	) {
		final float u0 = sprite.getU0(), v0 = sprite.getV0();
		final float u1 = sprite.getU1(), v1 = sprite.getV1();
		final float tr = ((scene.waterTintRgb >> 16) & 0xFF) / 255.0F;
		final float tg = ((scene.waterTintRgb >> 8) & 0xFF) / 255.0F;
		final float tb = (scene.waterTintRgb & 0xFF) / 255.0F;

		final float[][] corners = {
			{0.0F, 0.0F, u0, v0},
			{0.0F, 1.0F, u0, v1},
			{1.0F, 1.0F, u1, v1},
			{1.0F, 0.0F, u1, v0}
		};
		dst.ensure(4);
		for (float[] c : corners) {
			final float lx = c[0], lz = c[1];
			final float vx = wx0 + lx, vz = wz0 + lz;
			final float sky = sampleSmoothLight(scene, skyLight, gx, gy, gz, Direction.UP, lx, 1.0F, lz);
			final float blk = (float) Math.pow(sampleSmoothLight(scene, blockLight, gx, gy, gz, Direction.UP, lx, 1.0F, lz), 1.35);
			final float sunVis = sky > 0.2F
				? traceSunVisibility(scene, gx + lx, gy + 0.9F, gz + lz, 0.0F, 1.0F, 0.0F, sunDx, sunDy, sunDz)
				: 0.0F;

			float r = tr * (scene.deepShadeR + (scene.skyFillR - scene.deepShadeR) * sky + scene.sunR * sunVis * 0.75F) * 1.45F;
			float g = tg * (scene.deepShadeG + (scene.skyFillG - scene.deepShadeG) * sky + scene.sunG * sunVis * 0.75F) * 1.50F;
			float b = tb * (scene.deepShadeB + (scene.skyFillB - scene.deepShadeB) * sky + scene.sunB * sunVis * 0.75F) * 1.55F;
			float wr = scene.blockLitR * blk * 0.65F;
			float wg = scene.blockLitG * blk * 0.62F;
			float wb = scene.blockLitB * blk * 0.48F;

			r = softTone(r);
			g = softTone(g);
			b = softTone(b);

			final float camDist = (float) Math.sqrt(
				(vx - camX) * (vx - camX) + (wy - camY) * (wy - camY) * 0.32F + (vz - camZ) * (vz - camZ));
			if (scene.valleyMistStrength > 0.001F && camDist > 13.5F && wy < scene.valleyMistTopY) {
				final float vMist = clamp01((scene.valleyMistTopY - wy) / 4.2F)
					* smoothstep(13.5F, 22.0F, camDist) * scene.valleyMistStrength * 0.75F;
				r = r * (1.0F - vMist) + mistR * vMist;
				g = g * (1.0F - vMist) + mistG * vMist;
				b = b * (1.0F - vMist) + mistB * vMist;
			}
			final float fogBlend = Math.min(0.94F, smoothstep(scene.fogStartDist, scene.fogEndDist, camDist));
			r = r * (1.0F - fogBlend) + fogR * fogBlend;
			g = g * (1.0F - fogBlend) + fogG * fogBlend;
			b = b * (1.0F - fogBlend) + fogB * fogBlend;
			wr *= (1.0F - fogBlend);
			wg *= (1.0F - fogBlend);
			wb *= (1.0F - fogBlend);

			dst.addVertex(vx, wy, vz, c[2], c[3], r, g, b, wr, wg, wb, 0.80F, SWAY_WATER, 1.0F);
		}
	}

	private static float sampleSmoothLight(
		final DioramaScene scene,
		final byte[] grid,
		final int gx, final int gy, final int gz,
		final Direction face,
		final float lx, final float ly, final float lz
	) {
		final int ox = gx + face.getStepX();
		final int oy = gy + face.getStepY();
		final int oz = gz + face.getStepZ();

		int s1x = 0, s1y = 0, s1z = 0;
		int s2x = 0, s2y = 0, s2z = 0;
		switch (face.getAxis()) {
			case Y -> {
				s1x = lx < 0.5F ? -1 : 1;
				s2z = lz < 0.5F ? -1 : 1;
			}
			case X -> {
				s1y = ly < 0.5F ? -1 : 1;
				s2z = lz < 0.5F ? -1 : 1;
			}
			case Z -> {
				s1x = lx < 0.5F ? -1 : 1;
				s2y = ly < 0.5F ? -1 : 1;
			}
		}

		int sum = 0;
		int cnt = 0;
		final int[][] offsets = {
			{0, 0, 0},
			{s1x, s1y, s1z},
			{s2x, s2y, s2z},
			{s1x + s2x, s1y + s2y, s1z + s2z}
		};
		for (int[] off : offsets) {
			final int sx = ox + off[0];
			final int sy = oy + off[1];
			final int sz = oz + off[2];
			if (!scene.inBounds(sx, sy, sz)) {
				sum += 15;
				cnt++;
			} else if (!isFullOccluder(scene.get(sx, sy, sz))) {
				sum += (grid[scene.index(sx, sy, sz)] & 0xFF);
				cnt++;
			}
		}
		if (cnt == 0) {
			return scene.inBounds(gx, gy, gz) ? ((grid[scene.index(gx, gy, gz)] & 0xFF) / 15.0F) : 0.85F;
		}
		return (sum / (float) cnt) / 15.0F;
	}

	private static float computeVertexAo(
		final DioramaScene scene,
		final int gx, final int gy, final int gz,
		final Direction face,
		final float lx, final float ly, final float lz
	) {
		final int ox = gx + face.getStepX();
		final int oy = gy + face.getStepY();
		final int oz = gz + face.getStepZ();

		int s1x = 0, s1y = 0, s1z = 0;
		int s2x = 0, s2y = 0, s2z = 0;
		switch (face.getAxis()) {
			case Y -> {
				s1x = lx < 0.5F ? -1 : 1;
				s2z = lz < 0.5F ? -1 : 1;
			}
			case X -> {
				s1y = ly < 0.5F ? -1 : 1;
				s2z = lz < 0.5F ? -1 : 1;
			}
			case Z -> {
				s1x = lx < 0.5F ? -1 : 1;
				s2y = ly < 0.5F ? -1 : 1;
			}
		}

		final boolean side1 = isAoOccluder(scene.get(ox + s1x, oy + s1y, oz + s1z));
		final boolean side2 = isAoOccluder(scene.get(ox + s2x, oy + s2y, oz + s2z));
		final boolean corner = isAoOccluder(scene.get(ox + s1x + s2x, oy + s1y + s2y, oz + s1z + s2z));

		final int occluders = (side1 && side2) ? 3 : ((side1 ? 1 : 0) + (side2 ? 1 : 0) + (corner ? 1 : 0));
		return switch (occluders) {
			case 0 -> 1.00F;
			case 1 -> 0.86F;
			case 2 -> 0.74F;
			default -> 0.62F;
		};
	}

	private static boolean isFullOccluder(final BlockState st) {
		if (st.isAir() || !st.canOcclude() || st.useShapeForLightOcclusion() || st.getBlock() instanceof LeavesBlock) {
			return false;
		}
		return Block.isShapeFullBlock(st.getOcclusionShape());
	}

	private static boolean isAoOccluder(final BlockState st) {
		if (st.isAir() || st.useShapeForLightOcclusion()) {
			return false;
		}
		return st.getBlock() instanceof LeavesBlock || (st.canOcclude() && Block.isShapeFullBlock(st.getOcclusionShape()));
	}

	private static int resolveTint(
		final DioramaScene scene,
		final BlockColors blockColors,
		final BlockState state,
		final int tintIndex
	) {
		if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN)) {
			return scene.grassTintRgb;
		}
		if (state.is(Blocks.CHERRY_LEAVES)) {
			return 0xFFFFFF;
		}
		if (state.getBlock() instanceof LeavesBlock) {
			return scene.foliageTintRgb;
		}
		//? if >=26.1 {
		final BlockTintSource src = blockColors.getTintSource(state, tintIndex);
		if (src != null) {
			final int c = src.color(state);
			if (c != -1) {
				return c;
			}
		}
		//?}
		//? if <=1.21.11 {
		/*final int c = blockColors.getColor(state, null, null, tintIndex);
		if (c != -1) {
			return c;
		}
		*///?}
		return 0xFFFFFF;
	}

	private static float softTone(final float x) {
		if (x <= 0.0F) {
			return 0.0F;
		}
		return x / (0.80F + 0.32F * x);
	}

	private static float smoothstep(final float edge0, final float edge1, final float x) {
		final float t = clamp01((x - edge0) / Math.max(0.001F, edge1 - edge0));
		return t * t * (3.0F - 2.0F * t);
	}

	private static float clamp01(final float v) {
		return v < 0.0F ? 0.0F : (v > 1.0F ? 1.0F : v);
	}

	private static int clampByte(final float v) {
		return Math.max(0, Math.min(255, Math.round(v * 255.0F)));
	}
}
