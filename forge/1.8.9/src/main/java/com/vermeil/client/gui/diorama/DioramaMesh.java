package com.vermeil.client.gui.diorama;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockStainedGlassPane;
import net.minecraft.block.BlockVine;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockModelShapes;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;

/**
 * Baked static 3D block mesh for Minecraft 1.8.9 rendered straight into {@link WorldRenderer}
 * ({@code POSITION_TEX_COLOR}) using Minecraft's live {@code TextureMap.locationBlocksTexture}
 * atlas — supporting resource packs, animated fire/water sprites, 3D BFS sky/block light,
 * ray-marched cast shadows, circular campfire/lantern light pools, 3D aerial perspective fog +
 * valley mist, locked-camera backface culling, and shader-free wavy foliage/flames!
 */
public final class DioramaMesh {
	private static final EnumFacing[] FACES = EnumFacing.values();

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
		float[] x = new float[8192];
		float[] y = new float[8192];
		float[] z = new float[8192];
		float[] u = new float[8192];
		float[] v = new float[8192];
		float[] br = new float[8192];
		float[] bg = new float[8192];
		float[] bb = new float[8192];
		float[] wr = new float[8192];
		float[] wg = new float[8192];
		float[] wb = new float[8192];
		float[] alpha = new float[8192];
		byte[] swayKind = new byte[8192];
		float[] swayAmp = new float[8192];
		int count;

		void ensure(final int extra) {
			if (count + extra <= x.length) {
				return;
			}
			int next = Math.max(x.length * 2, count + extra);
			x = Arrays.copyOf(x, next);
			y = Arrays.copyOf(y, next);
			z = Arrays.copyOf(z, next);
			u = Arrays.copyOf(u, next);
			v = Arrays.copyOf(v, next);
			br = Arrays.copyOf(br, next);
			bg = Arrays.copyOf(bg, next);
			bb = Arrays.copyOf(bb, next);
			wr = Arrays.copyOf(wr, next);
			wg = Arrays.copyOf(wg, next);
			wb = Arrays.copyOf(wb, next);
			alpha = Arrays.copyOf(alpha, next);
			swayKind = Arrays.copyOf(swayKind, next);
			swayAmp = Arrays.copyOf(swayAmp, next);
		}

		void addVertex(
			final float vx, final float vy, final float vz,
			final float vu, final float vv,
			final float baseR, final float baseG, final float baseB,
			final float warmR, final float warmG, final float warmB,
			final float a, final byte kind, final float amp
		) {
			ensure(1);
			int i = count++;
			x[i] = vx; y[i] = vy; z[i] = vz;
			u[i] = vu; v[i] = vv;
			br[i] = baseR; bg[i] = baseG; bb[i] = baseB;
			wr[i] = warmR; wg[i] = warmG; wb[i] = warmB;
			alpha[i] = a;
			swayKind[i] = kind;
			swayAmp[i] = amp;
		}

		void trim() {
			if (count < x.length) {
				int n = Math.max(1, count);
				x = Arrays.copyOf(x, n); y = Arrays.copyOf(y, n); z = Arrays.copyOf(z, n);
				u = Arrays.copyOf(u, n); v = Arrays.copyOf(v, n);
				br = Arrays.copyOf(br, n); bg = Arrays.copyOf(bg, n); bb = Arrays.copyOf(bb, n);
				wr = Arrays.copyOf(wr, n); wg = Arrays.copyOf(wg, n); wb = Arrays.copyOf(wb, n);
				alpha = Arrays.copyOf(alpha, n);
				swayKind = Arrays.copyOf(swayKind, n); swayAmp = Arrays.copyOf(swayAmp, n);
			}
		}

		void emit(final WorldRenderer wrOut, final float warmthPulse, final float timeSec, final boolean animateNature) {
			for (int i = 0; i < count; i++) {
				float vx = x[i];
				float vy = y[i];
				float vz = z[i];
				byte k = swayKind[i];
				if (k != SWAY_NONE && (animateNature || k == SWAY_FLAME || k == SWAY_WATER)) {
					float amp = swayAmp[i];
					if (k == SWAY_PLANT) {
						float p = timeSec * 2.25F + vx * 0.45F + vz * 0.35F;
						float gust = fastSin(timeSec * 0.92F + vx * 0.18F - vz * 0.22F);
						vx += (fastSin(p) * 0.056F + gust * 0.024F) * amp;
						vz += fastCos(p * 0.85F) * 0.032F * amp;
					} else if (k == SWAY_VINE) {
						float p = timeSec * 1.45F + vx * 0.55F + vz * 0.45F - vy * 0.25F;
						vx += fastSin(p) * 0.042F * amp;
						vz += fastCos(p * 0.90F) * 0.034F * amp;
					} else if (k == SWAY_LEAVES) {
						float p = timeSec * 1.55F + vx * 0.35F + vy * 0.25F + vz * 0.35F;
						vx += fastSin(p) * 0.020F * amp;
						vy += fastCos(p * 1.15F) * 0.011F * amp;
						vz += fastCos(p * 0.85F) * 0.016F * amp;
					} else if (k == SWAY_FLAME) {
						float p = timeSec * 7.6F + vx * 3.1F + vz * 2.7F;
						vx += fastSin(p) * 0.044F * amp;
						vy += fastCos(p * 1.35F) * 0.052F * amp;
						vz += fastCos(p * 0.95F) * 0.038F * amp;
					} else if (k == SWAY_WATER) {
						float p = timeSec * 2.35F + vx * 0.85F + vz * 0.65F;
						vy += fastSin(p) * 0.024F * amp;
					}
				}
				int r = clampByte(br[i] + wr[i] * warmthPulse);
				int g = clampByte(bg[i] + wg[i] * warmthPulse);
				int b = clampByte(bb[i] + wb[i] * warmthPulse);
				int a = clampByte(alpha[i]);
				wrOut.pos(vx, vy, vz).tex(u[i], v[i]).color(r, g, b, a).endVertex();
			}
		}
	}

	private final Buffer solidCutout = new Buffer();
	private final Buffer translucent = new Buffer();
	private final java.util.List<float[]> fireCenters = new java.util.ArrayList<float[]>();

	public int solidVertexCount() { return solidCutout.count; }
	public int translucentVertexCount() { return translucent.count; }
	public java.util.List<float[]> fireCenters() { return fireCenters; }

	public void emitSolidCutout(final WorldRenderer wr, final float warmthPulse, final float timeSec, final boolean animateNature) {
		solidCutout.emit(wr, warmthPulse, timeSec, animateNature);
	}

	public void emitTranslucent(final WorldRenderer wr, final float warmthPulse, final float timeSec, final boolean animateNature) {
		translucent.emit(wr, warmthPulse, timeSec, animateNature);
	}

	public static DioramaMesh bake(final Minecraft mc, final DioramaScene scene) {
		DioramaMesh mesh = new DioramaMesh();
		if (mc == null || scene == null) {
			return mesh;
		}
		scene.finalizeArchitecture();

		float camX = scene.cameraWorldX();
		float camY = scene.cameraWorldY();
		float camZ = scene.cameraWorldZ();

		int total = scene.sizeX * scene.sizeY * scene.sizeZ;
		byte[] skyLight = new byte[total];
		byte[] blockLight = new byte[total];
		scene.halos.clear();
		scene.pointLights.clear();
		propagateLightAndHalos(scene, skyLight, blockLight);

		float sLen = (float) Math.sqrt(scene.sunDirX * scene.sunDirX + scene.sunDirY * scene.sunDirY + scene.sunDirZ * scene.sunDirZ);
		float sunDx = sLen > 0.001F ? scene.sunDirX / sLen : -0.45F;
		float sunDy = sLen > 0.001F ? scene.sunDirY / sLen : 0.65F;
		float sunDz = sLen > 0.001F ? scene.sunDirZ / sLen : -0.60F;

		BlockModelShapes shapes = mc.getBlockRendererDispatcher().getBlockModelShapes();
		TextureMap blocksAtlas = mc.getTextureMapBlocks();
		TextureAtlasSprite waterSprite = blocksAtlas.getAtlasSprite("minecraft:blocks/water_still");

		float fogR = ((scene.fogRgb >> 16) & 0xFF) / 255.0F;
		float fogG = ((scene.fogRgb >> 8) & 0xFF) / 255.0F;
		float fogB = (scene.fogRgb & 0xFF) / 255.0F;
		float mistR = ((scene.valleyMistRgb >> 16) & 0xFF) / 255.0F;
		float mistG = ((scene.valleyMistRgb >> 8) & 0xFF) / 255.0F;
		float mistB = (scene.valleyMistRgb & 0xFF) / 255.0F;

		for (int gy = 0; gy < scene.sizeY; gy++) {
			for (int gz = 0; gz < scene.sizeZ; gz++) {
				for (int gx = 0; gx < scene.sizeX; gx++) {
					IBlockState state = scene.get(gx, gy, gz);
					Block blk = state.getBlock();
					if (blk == Blocks.air) {
						continue;
					}
					float wx0 = scene.worldX(gx);
					float wy0 = gy;
					float wz0 = scene.worldZ(gz);
					if (wz0 > camZ + 1.5F) {
						continue;
					}
					if (blk == Blocks.water) {
						if (scene.get(gx, gy + 1, gz).getBlock() == Blocks.air && waterSprite != null) {
							emitWaterTop(
								mesh.translucent, scene, skyLight, blockLight, waterSprite,
								gx, gy, gz, wx0, wy0 + 0.88F, wz0,
								sunDx, sunDy, sunDz, camX, camY, camZ, fogR, fogG, fogB, mistR, mistG, mistB
							);
						}
						continue;
					}

					if (blk == Blocks.fire) {
						mesh.fireCenters.add(new float[] {wx0 + 0.5F, wy0, wz0 + 0.5F});
						continue;
					}

					IBakedModel model = shapes.getModelForState(state);
					if (model == null) {
						continue;
					}
					boolean emissive = blk == Blocks.fire || blk == Blocks.torch || blk.getLightValue() >= 8;
					float toCamX = camX - (wx0 + 0.5F);
					float toCamY = camY - (wy0 + 0.5F);
					float toCamZ = camZ - (wz0 + 0.5F);

					for (EnumFacing dir : FACES) {
						if (dir.getFrontOffsetX() * toCamX + dir.getFrontOffsetY() * toCamY + dir.getFrontOffsetZ() * toCamZ < -2.2F) {
							continue;
						}
						IBlockState neighbor = scene.get(gx + dir.getFrontOffsetX(), gy + dir.getFrontOffsetY(), gz + dir.getFrontOffsetZ());
						if (isFullOccluder(neighbor)) {
							continue;
						}
						List<BakedQuad> quads = model.getFaceQuads(dir);
						if (!quads.isEmpty()) {
							emitQuads(
								mesh, scene, skyLight, blockLight, state, quads,
								gx, gy, gz, wx0, wy0, wz0, emissive,
								sunDx, sunDy, sunDz, camX, camY, camZ, fogR, fogG, fogB, mistR, mistG, mistB
							);
						}
					}
					List<BakedQuad> general = model.getGeneralQuads();
					if (!general.isEmpty()) {
						emitQuads(
							mesh, scene, skyLight, blockLight, state, general,
							gx, gy, gz, wx0, wy0, wz0, emissive,
							sunDx, sunDy, sunDz, camX, camY, camZ, fogR, fogG, fogB, mistR, mistG, mistB
						);
					}
				}
			}
		}

		mesh.solidCutout.trim();
		mesh.translucent.trim();
		return mesh;
	}

	private static void propagateLightAndHalos(final DioramaScene s, final byte[] sky, final byte[] block) {
		ArrayDeque<Integer> skyQ = new ArrayDeque<Integer>(4096);
		ArrayDeque<Integer> blkQ = new ArrayDeque<Integer>(2048);

		for (int x = 0; x < s.sizeX; x++) {
			for (int z = 0; z < s.sizeZ; z++) {
				int curSky = 15;
				for (int y = s.sizeY - 1; y >= 0; y--) {
					IBlockState st = s.get(x, y, z);
					int atten = lightAttenuation(st);
					if (atten >= 15) {
						curSky = 0;
					} else if (atten > 0) {
						curSky = Math.max(0, curSky - atten);
					}
					int idx = s.index(x, y, z);
					if (curSky > 0) {
						sky[idx] = (byte) curSky;
						skyQ.add(idx);
					}
					Block b = st.getBlock();
					int em = b.getLightValue();
					if (em > 0) {
						block[idx] = (byte) em;
						blkQ.add(idx);
						float wx = s.worldX(x) + 0.5F, wy = y + 0.52F, wz = s.worldZ(z) + 0.5F;
						if (b == Blocks.fire) {
							s.pointLights.add(new DioramaScene.PointLight(wx, wy, wz, 10.5F, 1.12F, 0.62F, 0.22F));
							s.halos.add(new DioramaScene.GlowHalo(wx, wy + 0.08F, wz, 2.20F, 0xFF9436, 0.28F));
							s.halos.add(new DioramaScene.GlowHalo(wx, wy + 0.08F, wz, 1.00F, 0xFFD478, 0.34F));
						} else if (b == Blocks.torch) {
							s.pointLights.add(new DioramaScene.PointLight(wx, wy + 0.12F, wz, 6.5F, 0.85F, 0.54F, 0.24F));
							s.halos.add(new DioramaScene.GlowHalo(wx, wy + 0.14F, wz, 1.18F, 0xFFB046, 0.28F));
						} else if (b == Blocks.glowstone) {
							s.pointLights.add(new DioramaScene.PointLight(wx, wy, wz, 6.0F, 0.72F, 0.52F, 0.28F));
						}
					}
				}
			}
		}

		bfsSpread(s, sky, skyQ);
		bfsSpread(s, block, blkQ);
	}

	private static void bfsSpread(final DioramaScene s, final byte[] grid, final ArrayDeque<Integer> q) {
		while (!q.isEmpty()) {
			int idx = q.poll();
			int level = grid[idx] & 0xFF;
			if (level <= 1) continue;
			int x = idx % s.sizeX;
			int rem = idx / s.sizeX;
			int z = rem % s.sizeZ;
			int y = rem / s.sizeZ;
			for (EnumFacing d : FACES) {
				int nx = x + d.getFrontOffsetX();
				int ny = y + d.getFrontOffsetY();
				int nz = z + d.getFrontOffsetZ();
				if (!s.inBounds(nx, ny, nz)) continue;
				int step = Math.max(1, lightAttenuation(s.get(nx, ny, nz)));
				int next = level - step;
				if (next <= 0) continue;
				int nIdx = s.index(nx, ny, nz);
				if (next > (grid[nIdx] & 0xFF)) {
					grid[nIdx] = (byte) next;
					q.add(nIdx);
				}
			}
		}
	}

	private static int lightAttenuation(final IBlockState st) {
		Block b = st.getBlock();
		if (b == Blocks.air || b instanceof BlockBush || b instanceof BlockVine || b == Blocks.snow_layer || b == Blocks.waterlily) {
			return 0;
		}
		if (b instanceof BlockLeaves || b == Blocks.water || b instanceof BlockStainedGlassPane) {
			return 2;
		}
		return isFullOccluder(st) ? 15 : 1;
	}

	private static float traceSunVisibility(
		final DioramaScene s, final float ox, final float oy, final float oz,
		final float fnx, final float fny, final float fnz,
		final float sdx, final float sdy, final float sdz
	) {
		float vis = 1.0F;
		float sx = ox + fnx * 0.14F;
		float sy = oy + fny * 0.14F;
		float sz = oz + fnz * 0.14F;
		for (int step = 1; step <= 18; step++) {
			float dist = step * 0.65F;
			int bx = (int) Math.floor(sx + sdx * dist);
			int by = (int) Math.floor(sy + sdy * dist);
			int bz = (int) Math.floor(sz + sdz * dist);
			if (!s.inBounds(bx, by, bz)) {
				return vis;
			}
			IBlockState st = s.get(bx, by, bz);
			Block b = st.getBlock();
			if (b == Blocks.air || b instanceof BlockBush || b instanceof BlockVine) continue;
			if (b instanceof BlockLeaves) {
				vis *= 0.66F;
				if (vis < 0.12F) return 0.08F;
			} else if (isFullOccluder(st)) {
				return 0.0F;
			}
		}
		return vis;
	}

	private static void emitQuads(
		final DioramaMesh mesh, final DioramaScene scene,
		final byte[] skyLight, final byte[] blockLight,
		final IBlockState state, final List<BakedQuad> quads,
		final int gx, final int gy, final int gz,
		final float wx0, final float wy0, final float wz0,
		final boolean emissive,
		final float sunDx, final float sunDy, final float sunDz,
		final float camX, final float camY, final float camZ,
		final float fogR, final float fogG, final float fogB,
		final float mistR, final float mistG, final float mistB
	) {
		Block blk = state.getBlock();
		boolean isPlant = blk instanceof BlockBush;
		boolean isVine = blk instanceof BlockVine;
		boolean isLeaves = blk instanceof BlockLeaves;
		boolean isTranslucent = blk == Blocks.water || blk instanceof BlockStainedGlassPane || blk == Blocks.glass_pane;
		boolean vineTopAnchored = isVine && isFullOccluder(scene.get(gx, gy + 1, gz));
		Buffer dst = isTranslucent ? mesh.translucent : mesh.solidCutout;

		for (BakedQuad quad : quads) {
			EnumFacing face = quad.getFace() != null ? quad.getFace() : EnumFacing.UP;
			float fnx = face.getFrontOffsetX();
			float fny = face.getFrontOffsetY();
			float fnz = face.getFrontOffsetZ();

			float tintR = 1.0F, tintG = 1.0F, tintB = 1.0F;
			if (quad.hasTintIndex()) {
				int rgb = resolveTint(scene, state);
				tintR = ((rgb >> 16) & 0xFF) / 255.0F;
				tintG = ((rgb >> 8) & 0xFF) / 255.0F;
				tintB = (rgb & 0xFF) / 255.0F;
			}

			float overlayPush = (quad.hasTintIndex() && blk == Blocks.grass && face != EnumFacing.UP) ? 0.0022F : 0.0F;
			float faceMul = (face == EnumFacing.UP) ? 1.00F
				: (face == EnumFacing.DOWN ? 0.60F : (face.getAxis() == EnumFacing.Axis.X ? 0.78F : 0.88F));
			float ndotl = Math.max(0.0F, fnx * sunDx + fny * sunDy + fnz * sunDz);

			int[] vd = quad.getVertexData();
			int stride = vd.length / 4;
			dst.ensure(4);

			for (int vi = 0; vi < 4; vi++) {
				int off = vi * stride;
				float lx = Float.intBitsToFloat(vd[off]);
				float ly = Float.intBitsToFloat(vd[off + 1]);
				float lz = Float.intBitsToFloat(vd[off + 2]);
				float vu = Float.intBitsToFloat(vd[off + 4]);
				float vv = Float.intBitsToFloat(vd[off + 5]);

				float vx = wx0 + lx + fnx * overlayPush;
				float vy = wy0 + ly + fny * overlayPush;
				float vz = wz0 + lz + fnz * overlayPush;

				float ao = emissive ? 1.0F : computeVertexAo(scene, gx, gy, gz, face, lx, ly, lz);
				float skyVal = emissive ? 1.0F : sampleSmoothLight(scene, skyLight, gx, gy, gz, face, lx, ly, lz);
				float blkVal = emissive ? 1.0F : sampleSmoothLight(scene, blockLight, gx, gy, gz, face, lx, ly, lz);

				float sunAmt = 0.0F;
				if (!emissive && skyVal > 0.15F && (ndotl > 0.02F || isLeaves)) {
					float sunVis = traceSunVisibility(scene, gx + lx, gy + ly, gz + lz, fnx, fny, fnz, sunDx, sunDy, sunDz);
					float wrapNdotL = isLeaves ? (0.42F + 0.58F * ndotl) : (0.18F + 0.82F * ndotl);
					sunAmt = sunVis * wrapNdotL * skyVal;
				}

				float skyCurve = (float) Math.pow(skyVal, 1.15);
				float blkCurve = (float) Math.pow(blkVal, 1.55);

				float baseR = (scene.deepShadeR + (scene.skyFillR - scene.deepShadeR) * skyCurve) * faceMul * ao + scene.sunR * sunAmt * (0.72F + 0.28F * ao);
				float baseG = (scene.deepShadeG + (scene.skyFillG - scene.deepShadeG) * skyCurve) * faceMul * ao + scene.sunG * sunAmt * (0.72F + 0.28F * ao);
				float baseB = (scene.deepShadeB + (scene.skyFillB - scene.deepShadeB) * skyCurve) * faceMul * ao + scene.sunB * sunAmt * (0.72F + 0.28F * ao);

				float radR = 0.0F, radG = 0.0F, radB = 0.0F;
				if (!emissive && blkVal > 0.02F && !scene.pointLights.isEmpty()) {
					float occGate = Math.min(1.0F, blkVal * 2.2F);
					for (int li = 0; li < scene.pointLights.size(); li++) {
						DioramaScene.PointLight pl = scene.pointLights.get(li);
						float dx = pl.x - vx, dy = pl.y - vy, dz = pl.z - vz;
						float d2 = dx * dx + dy * dy + dz * dz;
						float r2 = pl.radius * pl.radius;
						if (d2 >= r2) continue;
						float d = (float) Math.sqrt(d2);
						float t = 1.0F - (d / pl.radius);
						float smooth = t * t * (0.45F + 0.55F * t);
						float nFacing = isLeaves ? 0.85F : Math.max(0.32F, 0.45F + 0.55F * ((dx * fnx + dy * fny + dz * fnz) / Math.max(0.35F, d)));
						float w = smooth * nFacing * occGate;
						radR += pl.r * w;
						radG += pl.g * w;
						radB += pl.b * w;
					}
				}

				float warmR = (scene.blockLitR * blkCurve * 0.42F + radR) * (0.76F + 0.24F * ao);
				float warmG = (scene.blockLitG * blkCurve * 0.42F + radG) * (0.76F + 0.24F * ao);
				float warmB = (scene.blockLitB * blkCurve * 0.42F + radB) * (0.76F + 0.24F * ao);

				if (emissive) {
					baseR = 1.12F; baseG = 0.94F; baseB = 0.68F;
					warmR = 0.10F; warmG = 0.06F; warmB = 0.02F;
				} else {
					baseR *= tintR; baseG *= tintG; baseB *= tintB;
					warmR *= (0.40F + 0.60F * tintR);
					warmG *= (0.40F + 0.60F * tintG);
					warmB *= (0.40F + 0.60F * tintB);
					baseR = softTone(baseR); baseG = softTone(baseG); baseB = softTone(baseB);
					warmR = softTone(warmR); warmG = softTone(warmG); warmB = softTone(warmB);
				}

				float cdx = vx - camX, cdy = (vy - camY) * 0.32F, cdz = vz - camZ;
				float camDist = (float) Math.sqrt(cdx * cdx + cdy * cdy + cdz * cdz);

				if (scene.valleyMistStrength > 0.001F && camDist > 13.5F && vy < scene.valleyMistTopY) {
					float vMist = clamp01((scene.valleyMistTopY - vy) / 4.2F)
						* smoothstep(13.5F, 22.0F, camDist) * scene.valleyMistStrength * (emissive ? 0.35F : 1.0F);
					baseR = baseR * (1.0F - vMist) + mistR * vMist;
					baseG = baseG * (1.0F - vMist) + mistG * vMist;
					baseB = baseB * (1.0F - vMist) + mistB * vMist;
					warmR *= (1.0F - vMist * 0.80F);
					warmG *= (1.0F - vMist * 0.80F);
					warmB *= (1.0F - vMist * 0.80F);
				}

				float distT = smoothstep(scene.fogStartDist, scene.fogEndDist, camDist);
				float fogBlend = Math.min(0.95F, distT * (0.88F + 0.12F * distT)) * (emissive ? 0.46F : 1.0F);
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
				if (isPlant && ly > 0.12F) {
					vSwayKind = SWAY_PLANT;
					vSwayAmp = clamp01((ly - 0.08F) / 0.85F);
				} else if (isVine) {
					float hangW = vineTopAnchored ? clamp01(1.0F - ly) : (0.55F + 0.45F * (1.0F - ly));
					if (hangW > 0.05F) {
						vSwayKind = SWAY_VINE;
						vSwayAmp = hangW;
					}
				} else if (isLeaves) {
					vSwayKind = SWAY_LEAVES;
					vSwayAmp = 1.0F;
				}

				dst.addVertex(vx, vy, vz, vu, vv, baseR, baseG, baseB, warmR, warmG, warmB, isTranslucent ? 0.84F : 1.0F, vSwayKind, vSwayAmp);
			}
		}
	}

	private static void emitWaterTop(
		final Buffer dst, final DioramaScene scene,
		final byte[] skyLight, final byte[] blockLight, final TextureAtlasSprite sprite,
		final int gx, final int gy, final int gz,
		final float wx0, final float wy, final float wz0,
		final float sunDx, final float sunDy, final float sunDz,
		final float camX, final float camY, final float camZ,
		final float fogR, final float fogG, final float fogB,
		final float mistR, final float mistG, final float mistB
	) {
		float u0 = sprite.getMinU(), v0 = sprite.getMinV(), u1 = sprite.getMaxU(), v1 = sprite.getMaxV();
		float tr = ((scene.waterTintRgb >> 16) & 0xFF) / 255.0F;
		float tg = ((scene.waterTintRgb >> 8) & 0xFF) / 255.0F;
		float tb = (scene.waterTintRgb & 0xFF) / 255.0F;
		float[][] corners = {{0, 0, u0, v0}, {0, 1, u0, v1}, {1, 1, u1, v1}, {1, 0, u1, v0}};
		dst.ensure(4);
		for (float[] c : corners) {
			float lx = c[0], lz = c[1];
			float vx = wx0 + lx, vz = wz0 + lz;
			float sky = sampleSmoothLight(scene, skyLight, gx, gy, gz, EnumFacing.UP, lx, 1.0F, lz);
			float blk = (float) Math.pow(sampleSmoothLight(scene, blockLight, gx, gy, gz, EnumFacing.UP, lx, 1.0F, lz), 1.35);
			float sunVis = sky > 0.2F ? traceSunVisibility(scene, gx + lx, gy + 0.9F, gz + lz, 0, 1, 0, sunDx, sunDy, sunDz) : 0.0F;
			float r = softTone(tr * (scene.deepShadeR + (scene.skyFillR - scene.deepShadeR) * sky + scene.sunR * sunVis * 0.75F) * 1.45F);
			float g = softTone(tg * (scene.deepShadeG + (scene.skyFillG - scene.deepShadeG) * sky + scene.sunG * sunVis * 0.75F) * 1.50F);
			float b = softTone(tb * (scene.deepShadeB + (scene.skyFillB - scene.deepShadeB) * sky + scene.sunB * sunVis * 0.75F) * 1.55F);
			float wr = scene.blockLitR * blk * 0.65F;
			float wg = scene.blockLitG * blk * 0.62F;
			float wb = scene.blockLitB * blk * 0.48F;

			float camDist = (float) Math.sqrt((vx - camX) * (vx - camX) + (wy - camY) * (wy - camY) * 0.32F + (vz - camZ) * (vz - camZ));
			float fogBlend = Math.min(0.94F, smoothstep(scene.fogStartDist, scene.fogEndDist, camDist));
			r = r * (1.0F - fogBlend) + fogR * fogBlend;
			g = g * (1.0F - fogBlend) + fogG * fogBlend;
			b = b * (1.0F - fogBlend) + fogB * fogBlend;
			wr *= (1.0F - fogBlend); wg *= (1.0F - fogBlend); wb *= (1.0F - fogBlend);
			dst.addVertex(vx, wy, vz, c[2], c[3], r, g, b, wr, wg, wb, 0.80F, SWAY_WATER, 1.0F);
		}
	}

	private static float sampleSmoothLight(
		final DioramaScene scene, final byte[] grid,
		final int gx, final int gy, final int gz, final EnumFacing face,
		final float lx, final float ly, final float lz
	) {
		int ox = gx + face.getFrontOffsetX();
		int oy = gy + face.getFrontOffsetY();
		int oz = gz + face.getFrontOffsetZ();
		int s1x = 0, s1y = 0, s1z = 0, s2x = 0, s2y = 0, s2z = 0;
		if (face.getAxis() == EnumFacing.Axis.Y) {
			s1x = lx < 0.5F ? -1 : 1; s2z = lz < 0.5F ? -1 : 1;
		} else if (face.getAxis() == EnumFacing.Axis.X) {
			s1y = ly < 0.5F ? -1 : 1; s2z = lz < 0.5F ? -1 : 1;
		} else {
			s1x = lx < 0.5F ? -1 : 1; s2y = ly < 0.5F ? -1 : 1;
		}
		int sum = 0, cnt = 0;
		int[][] offsets = {{0, 0, 0}, {s1x, s1y, s1z}, {s2x, s2y, s2z}, {s1x + s2x, s1y + s2y, s1z + s2z}};
		for (int[] off : offsets) {
			int sx = ox + off[0], sy = oy + off[1], sz = oz + off[2];
			if (!scene.inBounds(sx, sy, sz)) {
				sum += 15; cnt++;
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
		final DioramaScene scene, final int gx, final int gy, final int gz,
		final EnumFacing face, final float lx, final float ly, final float lz
	) {
		int ox = gx + face.getFrontOffsetX();
		int oy = gy + face.getFrontOffsetY();
		int oz = gz + face.getFrontOffsetZ();
		int s1x = 0, s1y = 0, s1z = 0, s2x = 0, s2y = 0, s2z = 0;
		if (face.getAxis() == EnumFacing.Axis.Y) {
			s1x = lx < 0.5F ? -1 : 1; s2z = lz < 0.5F ? -1 : 1;
		} else if (face.getAxis() == EnumFacing.Axis.X) {
			s1y = ly < 0.5F ? -1 : 1; s2z = lz < 0.5F ? -1 : 1;
		} else {
			s1x = lx < 0.5F ? -1 : 1; s2y = ly < 0.5F ? -1 : 1;
		}
		boolean side1 = isAoOccluder(scene.get(ox + s1x, oy + s1y, oz + s1z));
		boolean side2 = isAoOccluder(scene.get(ox + s2x, oy + s2y, oz + s2z));
		boolean corner = isAoOccluder(scene.get(ox + s1x + s2x, oy + s1y + s2y, oz + s1z + s2z));
		int occ = (side1 && side2) ? 3 : ((side1 ? 1 : 0) + (side2 ? 1 : 0) + (corner ? 1 : 0));
		if (occ == 0) return 1.00F;
		if (occ == 1) return 0.86F;
		if (occ == 2) return 0.74F;
		return 0.62F;
	}

	private static boolean isFullOccluder(final IBlockState st) {
		Block b = st.getBlock();
		return b != Blocks.air && b.isOpaqueCube() && b.isFullCube() && !(b instanceof BlockLeaves);
	}

	private static boolean isAoOccluder(final IBlockState st) {
		Block b = st.getBlock();
		return b instanceof BlockLeaves || (b != Blocks.air && b.isOpaqueCube() && b.isFullCube());
	}

	private static int resolveTint(final DioramaScene scene, final IBlockState state) {
		Block b = state.getBlock();
		if (b == Blocks.grass || b == Blocks.tallgrass || b == Blocks.double_plant) {
			return scene.grassTintRgb;
		}
		if (b instanceof BlockLeaves || b instanceof BlockVine || b == Blocks.waterlily) {
			return scene.foliageTintRgb;
		}
		return 0xFFFFFF;
	}

	private static float softTone(final float x) {
		return x <= 0.0F ? 0.0F : x / (0.80F + 0.32F * x);
	}

	private static float smoothstep(final float e0, final float e1, final float x) {
		float t = clamp01((x - e0) / Math.max(0.001F, e1 - e0));
		return t * t * (3.0F - 2.0F * t);
	}

	private static float clamp01(final float v) {
		return v < 0.0F ? 0.0F : (v > 1.0F ? 1.0F : v);
	}

	private static int clampByte(final float v) {
		return Math.max(0, Math.min(255, Math.round(v * 255.0F)));
	}
}
