package com.vermeil.client.gui.diorama;

import java.util.Random;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Hand-crafted 3-layer 3D voxel scenes built on continuous organic 2D heightfields
 * (zero straight horizontal cutoff cliffs!) with meandering diagonal streams, open starry horizon
 * skies, warm circular campfire pools, and real {@code 1x1x1} textured far-field forest ridges.
 */
public final class BuiltInDioramas {
	private BuiltInDioramas() {
	}

	// ═════════════════════════ 1. CHERRY SHRINE ═════════════════════════

	public static DioramaScene buildCherryShrine() {
		final int sx = 76;
		final int sy = 32;
		final int sz = 72;
		final DioramaScene s = new DioramaScene("cherry-grove", "Cherry Shrine", sx, sy, sz);

		s.skyZenithRgb = 0x091026;
		s.skyMidRgb = 0x182246;
		s.skyHorizonRgb = 0x34325C;
		s.fogRgb = 0x262B52;
		s.valleyMistRgb = 0x2E3868;
		s.fogStartDist = 15.5F;
		s.fogEndDist = 56.0F;
		s.valleyMistTopY = 7.4F;
		s.valleyMistStrength = 0.50F;

		s.sunDirX = -0.58F;
		s.sunDirY = 0.46F;
		s.sunDirZ = -0.67F;
		s.sunR = 0.42F;
		s.sunG = 0.38F;
		s.sunB = 0.60F;
		s.skyFillR = 0.15F;
		s.skyFillG = 0.19F;
		s.skyFillB = 0.36F;
		s.deepShadeR = 0.07F;
		s.deepShadeG = 0.09F;
		s.deepShadeB = 0.18F;
		s.blockLitR = 1.44F;
		s.blockLitG = 0.86F;
		s.blockLitB = 0.35F;

		s.grassTintRgb = 0x52924E;
		s.foliageTintRgb = 0x407840;
		s.waterTintRgb = 0x2B78B0;
		s.showMoon = true;
		s.showStars = true;
		s.showClouds = true;
		s.particleMood = DioramaScene.ParticleMood.CHERRY_PETALS;

		final int cx = sx / 2; // 38
		final int campZ = 51;

		s.playerX = s.worldX(cx + 2.05F);
		s.playerY = 9.0F;
		s.playerZ = s.worldZ(campZ - 0.6F);
		s.playerYawDeg = 20.0F;

		s.targetX = s.worldX(cx + 0.3F);
		s.targetY = 10.65F;
		s.targetZ = s.worldZ(campZ - 4.0F);
		s.camDistance = 11.4F;
		s.camBaseYawDeg = -5.0F;
		s.camBasePitchDeg = 4.6F;
		s.camFovDeg = 44.0F;

		if (DioramaStructureLoader.tryLoadInto(s)) {
			return s;
		}

		final Random rng = new Random(0xC8E221L);
		final BlockState stone = Blocks.STONE.defaultBlockState();
		final BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
		final BlockState mossyCobble = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
		final BlockState dirt = Blocks.DIRT.defaultBlockState();
		final BlockState coarseDirt = Blocks.COARSE_DIRT.defaultBlockState();
		final BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
		final BlockState moss = Blocks.MOSS_BLOCK.defaultBlockState();

		final int[][] topY = new int[sx][sz];
		for (int x = 0; x < sx; x++) {
			for (int z = 0; z < sz; z++) {
				topY[x][z] = -1;
			}
		}

		final int toriiX = cx + 2;
		final int toriiZ = 28;

		// Continuous organic 2D heightfield: ZERO straight horizontal Z-cutoff cliffs!
		for (int z = 4; z <= 63; z++) {
			final int halfSpan = Math.min(35, 14 + (64 - z) / 2);
			for (int x = Math.max(2, cx - halfSpan); x <= Math.min(sx - 3, cx + halfSpan); x++) {
				final float dx = x - cx;
				final float wave = (float) (Math.sin(x * 0.21 + z * 0.15) * 0.95 + Math.cos(x * 0.13 - z * 0.19) * 0.75);

				// 1. Gentle rolling base meadow sloping slightly from foreground down toward the valley
				float hf = 6.4F + wave * 0.85F;

				// 2. Organic curved foreground camp mound (smoothly blends to flat y = 8 around campfire & player!)
				final float contourWarp = (float) (Math.sin(dx * 0.22) * 1.9 + Math.cos(dx * 0.37) * 0.9);
				final float campDist = (float) Math.hypot(dx * 0.52F, (z - (campZ + 1.0F) + contourWarp * 0.55F) * 0.95F);
				final float campW = 1.0F - smoothstep(4.2F, 10.2F, campDist);
				hf = lerp(hf, 8.0F, campW);

				// 3. Diagonal meandering valley stream curving gracefully from front-left toward mid-right
				final float streamCenterZ = 39.2F + (float) Math.sin(dx * 0.12) * 3.1F - dx * 0.15F;
				final float streamDist = Math.abs(z - streamCenterZ);
				final float streamCut = 1.0F - smoothstep(1.2F, 5.2F, streamDist);
				hf -= streamCut * 2.5F * (1.0F - campW * 0.92F);

				// 4. Rounded Shrine Knoll beneath the Torii Gate on center-right
				final float shrineDist = (float) Math.hypot((x - toriiX) * 0.78F, (z - (toriiZ + 1.0F)) * 0.88F);
				final float shrineW = 1.0F - smoothstep(3.6F, 8.8F, shrineDist);
				hf = lerp(hf, 8.0F, shrineW);

				// 5. Receding 3rd-layer mountain foothills in the back (with soft valley saddle on left for starry sky!)
				if (z < 26) {
					final float backT = smoothstep(26.0F, 5.0F, z);
					final float ridgeShape = 5.6F + (float) Math.abs(Math.sin((x + 4) * 0.14)) * 3.8F + wave;
					final float valleySaddle = (float) Math.exp(-((dx + 6.5F) * (dx + 6.5F)) / 78.0F) * 4.4F;
					hf += backT * Math.max(0.5F, ridgeShape - valleySaddle);
				}

				// Keep immediate camp pad cleanly level at y = 8 for player & campfire
				if (Math.hypot(dx - 0.6F, z - campZ) < 4.4F) {
					hf = 8.0F;
				}
				topY[x][z] = Math.max(3, Math.min(18, Math.round(hf)));
			}
		}

		fillTerrainCrust(s, rng, topY, grass, moss, dirt, stone, cobble, mossyCobble, 5);

		// Foreground Campfire + Low Mossy Stone Seat + Explorer's Barrel & Lantern
		final int fireX = cx;
		final int fireZ = campZ;
		for (int ox = -2; ox <= 2; ox++) {
			for (int oz = -2; oz <= 2; oz++) {
				if (ox * ox + oz * oz <= 5 && topY[fireX + ox][fireZ + oz] == 8) {
					s.set(fireX + ox, 8, fireZ + oz, rng.nextFloat() < 0.55F ? coarseDirt : mossyCobble);
				}
			}
		}
		s.set(fireX, 8, fireZ, mossyCobble);
		s.set(fireX, 9, fireZ, Blocks.CAMPFIRE.defaultBlockState()
			.setValue(CampfireBlock.LIT, true)
			.setValue(CampfireBlock.FACING, Direction.SOUTH));
		s.emitters.add(new DioramaScene.Emitter(s.worldX(fireX + 0.5F), 9.55F, s.worldZ(fireZ + 0.5F), false, false));

		final BlockState mossySeat = Blocks.MOSSY_STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
		s.set(fireX - 2, 9, fireZ - 1, mossySeat);
		s.set(fireX - 2, 9, fireZ, mossySeat);

		s.set(cx + 4, 9, campZ - 2, Blocks.BARREL.defaultBlockState());
		s.set(cx + 4, 10, campZ - 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));

		// Framing cherry trees placed wide enough to keep the top-right UI bar floating cleanly over open sky!
		buildAiryCherryTree(s, rng, cx - 10, topY[cx - 10][campZ - 2], campZ - 2, 7, -1, -1);
		buildAiryCherryTree(s, rng, cx + 13, topY[cx + 13][campZ - 6], campZ - 6, 7, 1, -1);

		// Midground Shrine Approach & Flush Torii Gate on rounded hill (toriiX, toriiZ)
		final BlockState mossyBrick = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
		final BlockState stepStair = Blocks.MOSSY_STONE_BRICK_STAIRS.defaultBlockState()
			.setValue(StairBlock.FACING, Direction.NORTH)
			.setValue(StairBlock.HALF, Half.BOTTOM);
		for (int x = toriiX - 2; x <= toriiX + 2; x++) {
			s.set(x, 7, toriiZ + 4, mossyBrick);
			s.set(x, 7, toriiZ + 3, mossyBrick);
			s.set(x, 8, toriiZ + 3, stepStair);
			s.set(x, 8, toriiZ + 2, mossyBrick);
			s.set(x, 8, toriiZ + 1, mossyBrick);
			s.set(x, 8, toriiZ, mossyBrick);
		}
		buildFlushToriiGate(s, toriiX, 8, toriiZ);
		buildFlushStoneLantern(s, toriiX - 4, topY[toriiX - 4][toriiZ + 3], toriiZ + 3);
		buildFlushStoneLantern(s, toriiX + 4, topY[toriiX + 4][toriiZ + 3], toriiZ + 3);

		// Stepping stones & natural boulders softening the brook crossing
		for (int x = cx - 4; x <= cx + 6; x += 3) {
			final int bz = Math.round(39.2F + (float) Math.sin((x - cx) * 0.12) * 3.1F - (x - cx) * 0.15F);
			if (s.inBounds(x, 6, bz) && topY[x][bz] <= 6) {
				s.set(x, Math.max(5, topY[x][bz]), bz, mossyCobble);
			}
		}

		// Midground cherry trees flanking the shrine & misty stream
		buildAiryCherryTree(s, rng, toriiX + 7, topY[toriiX + 7][toriiZ], toriiZ, 7, -1, 1);
		buildAiryCherryTree(s, rng, cx - 10, topY[cx - 10][31], 31, 6, 1, 0);
		buildAiryCherryTree(s, rng, cx - 15, topY[cx - 15][25], 25, 7, 1, 1);

		// 3rd Layer: Real 1x1x1 textured far forest trees & distant warm shrine embers
		for (int gx = cx - 26; gx <= cx + 26; gx += 6) {
			for (int gz = 7; gz <= 21; gz += 6) {
				final int tx = gx + rng.nextInt(3) - 1;
				final int tz = gz + rng.nextInt(3) - 1;
				if (Math.abs(tx - (cx - 5)) < 4 && tz < 15) {
					continue;
				}
				if (tx > 4 && tx < sx - 5 && topY[tx][tz] >= 6) {
					if (rng.nextFloat() < 0.52F) {
						buildAiryCherryTree(s, rng, tx, topY[tx][tz], tz, 6, 1, 0);
					} else {
						buildDarkForestTree(s, rng, tx, topY[tx][tz], tz, 6);
					}
				}
			}
		}
		placeDistantLanternPost(s, cx - 7, topY[cx - 7][26], 26);
		placeDistantLanternPost(s, cx - 11, topY[cx - 11][19], 19);
		placeDistantLanternPost(s, cx + 10, topY[cx + 10][18], 18);

		scatterCherryFlora(s, rng, topY, cx, campZ);
		return s;
	}

	// ═════════════════════════ 2. SNOWY VILLAGE ═════════════════════════

	public static DioramaScene buildSnowyVillage() {
		final int sx = 76;
		final int sy = 32;
		final int sz = 72;
		final DioramaScene s = new DioramaScene("snowy-village", "Snowy Village", sx, sy, sz);

		s.skyZenithRgb = 0x070F22;
		s.skyMidRgb = 0x132446;
		s.skyHorizonRgb = 0x263C66;
		s.fogRgb = 0x1C3056;
		s.valleyMistRgb = 0x243E6C;
		s.fogStartDist = 15.5F;
		s.fogEndDist = 56.0F;
		s.valleyMistTopY = 7.3F;
		s.valleyMistStrength = 0.48F;

		s.sunDirX = 0.55F;
		s.sunDirY = 0.48F;
		s.sunDirZ = -0.68F;
		s.sunR = 0.34F;
		s.sunG = 0.44F;
		s.sunB = 0.68F;
		s.skyFillR = 0.14F;
		s.skyFillG = 0.21F;
		s.skyFillB = 0.40F;
		s.deepShadeR = 0.07F;
		s.deepShadeG = 0.10F;
		s.deepShadeB = 0.20F;
		s.blockLitR = 1.45F;
		s.blockLitG = 0.87F;
		s.blockLitB = 0.36F;

		s.grassTintRgb = 0x52806A;
		s.foliageTintRgb = 0x36644E;
		s.waterTintRgb = 0x2668A0;
		s.showMoon = true;
		s.showStars = true;
		s.showClouds = true;
		s.particleMood = DioramaScene.ParticleMood.SNOWFLAKES;

		final int cx = sx / 2; // 38
		final int campZ = 51;

		s.playerX = s.worldX(cx + 2.05F);
		s.playerY = 9.0F;
		s.playerZ = s.worldZ(campZ - 0.6F);
		s.playerYawDeg = 20.0F;

		s.targetX = s.worldX(cx + 0.3F);
		s.targetY = 10.60F;
		s.targetZ = s.worldZ(campZ - 4.0F);
		s.camDistance = 11.4F;
		s.camBaseYawDeg = -4.0F;
		s.camBasePitchDeg = 4.6F;
		s.camFovDeg = 44.0F;

		if (DioramaStructureLoader.tryLoadInto(s)) {
			return s;
		}

		final Random rng = new Random(0x5A0F12L);
		final BlockState stone = Blocks.STONE.defaultBlockState();
		final BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
		final BlockState snowBlock = Blocks.SNOW_BLOCK.defaultBlockState();
		final BlockState dirt = Blocks.DIRT.defaultBlockState();
		final BlockState snow1 = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1);
		final BlockState snow2 = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 2);

		final int[][] topY = new int[sx][sz];
		for (int x = 0; x < sx; x++) {
			for (int z = 0; z < sz; z++) {
				topY[x][z] = -1;
			}
		}

		// Continuous organic snowy valley heightfield (zero straight horizontal cutoff walls!)
		for (int z = 4; z <= 63; z++) {
			final int halfSpan = Math.min(35, 14 + (64 - z) / 2);
			for (int x = Math.max(2, cx - halfSpan); x <= Math.min(sx - 3, cx + halfSpan); x++) {
				final float dx = x - cx;
				final float wave = (float) (Math.sin(x * 0.20 + z * 0.15) * 0.9 + Math.cos(x * 0.13 - z * 0.18) * 0.75);

				float hf = 6.5F + wave * 0.8F;

				// 1. Organic curved foreground snowy camp bluff
				final float contourWarp = (float) (Math.cos(dx * 0.20) * 1.8 + Math.sin(dx * 0.34) * 0.9);
				final float campDist = (float) Math.hypot(dx * 0.52F, (z - (campZ + 1.0F) + contourWarp * 0.55F) * 0.95F);
				final float campW = 1.0F - smoothstep(4.2F, 10.2F, campDist);
				hf = lerp(hf, 8.0F, campW);

				// 2. Gentle diagonal curving alpine creek
				final float creekZ = 39.8F + (float) Math.sin(dx * 0.11 + 0.6) * 2.8F + dx * 0.12F;
				final float creekCut = 1.0F - smoothstep(1.1F, 4.8F, Math.abs(z - creekZ));
				hf -= creekCut * 2.4F * (1.0F - campW * 0.92F);

				// 3. Level snowy pad around right-hand Hero Alpine Cabin (cx+3..cx+9, z=28..34)
				final float cabinDist = (float) Math.hypot((x - (cx + 6.0F)) * 0.72F, (z - 31.0F) * 0.80F);
				final float cabinW = 1.0F - smoothstep(4.2F, 8.8F, cabinDist);
				hf = lerp(hf, 7.0F, cabinW);

				// 4. Receding 3rd-layer snowy spruce ridges in back
				if (z < 26) {
					final float backT = smoothstep(26.0F, 5.0F, z);
					final float ridgeShape = 5.8F + (float) Math.abs(Math.cos((x + 3) * 0.14)) * 3.8F + wave;
					final float valleySaddle = (float) Math.exp(-((dx + 5.0F) * (dx + 5.0F)) / 78.0F) * 4.5F;
					hf += backT * Math.max(0.5F, ridgeShape - valleySaddle);
				}

				if (Math.hypot(dx - 0.6F, z - campZ) < 4.4F) {
					hf = 8.0F;
				}
				topY[x][z] = Math.max(3, Math.min(18, Math.round(hf)));
			}
		}

		// Use SNOW_BLOCK as both surface & upper bank layer so zero raw dirt cliffs appear in snowdrifts!
		fillTerrainCrust(s, rng, topY, snowBlock, snowBlock, snowBlock, stone, cobble, stone, 5);

		for (int x = 3; x < sx - 3; x++) {
			for (int z = 4; z <= 61; z++) {
				final int h = topY[x][z];
				if (h >= 6 && s.get(x, h + 1, z).isAir()) {
					s.set(x, h + 1, z, rng.nextFloat() < 0.28F ? snow2 : snow1);
				}
			}
		}

		// Foreground cobbled campfire circle
		for (int ox = -3; ox <= 4; ox++) {
			for (int oz = -3; oz <= 3; oz++) {
				if (ox * ox + oz * oz <= 11) {
					final int px = cx + ox;
					final int pz = campZ + oz;
					if (topY[px][pz] == 8) {
						s.set(px, 9, pz, Blocks.AIR.defaultBlockState());
						if (ox * ox + oz * oz <= 6) {
							s.set(px, 8, pz, rng.nextFloat() < 0.65F ? cobble : Blocks.ANDESITE.defaultBlockState());
						}
					}
				}
			}
		}

		s.set(cx, 9, campZ, Blocks.CAMPFIRE.defaultBlockState()
			.setValue(CampfireBlock.LIT, true)
			.setValue(CampfireBlock.FACING, Direction.SOUTH));
		s.emitters.add(new DioramaScene.Emitter(s.worldX(cx + 0.5F), 9.55F, s.worldZ(campZ + 0.5F), false, false));

		final BlockState spruceSeat = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
		s.set(cx - 2, 9, campZ - 1, spruceSeat);
		s.set(cx - 2, 9, campZ, spruceSeat);

		s.set(cx + 4, 9, campZ - 2, Blocks.BARREL.defaultBlockState());
		s.set(cx + 4, 10, campZ - 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));

		// Outer framing pines (right pine placed slightly wider so top-right UI floats over starry sky!)
		buildSpruceTree(s, cx - 10, topY[cx - 10][campZ - 2] + 1, campZ - 2, 8);
		buildSpruceTree(s, cx + 12, topY[cx + 12][campZ - 5] + 1, campZ - 5, 8);

		// Hero Timber & Stone Alpine Cabin on RIGHT midground (grounded flush at y = 8 on the level y=7 pad)
		buildFlushAlpineCabin(s, cx + 3, 8, 28, Direction.SOUTH);

		// Opposing Village Lamp Posts leaning cleanly INWARD over the open snowy lane (zero tree/roof clipping)
		buildFlushLampPost(s, cx + 1, topY[cx + 1][35] + 1, 35, Direction.WEST);
		buildFlushLampPost(s, cx - 5, topY[cx - 5][32] + 1, 32, Direction.EAST);

		// Staggered midground snow pines (kept well clear of the open snowy lane & lamp arms)
		buildSpruceTree(s, cx - 8, topY[cx - 8][26] + 1, 26, 8);
		buildSpruceTree(s, cx - 12, topY[cx - 12][33] + 1, 33, 9);
		buildSpruceTree(s, cx + 12, topY[cx + 12][29] + 1, 29, 9);
		buildSpruceTree(s, cx - 15, topY[cx - 15][25] + 1, 25, 8);

		// 3rd Layer: Real 1x1x1 textured alpine spruce forest receding into blue-hour mist
		for (int gx = cx - 26; gx <= cx + 26; gx += 5) {
			for (int gz = 7; gz <= 21; gz += 5) {
				final int tx = gx + rng.nextInt(3) - 1;
				final int tz = gz + rng.nextInt(3) - 1;
				if (Math.abs(tx - (cx - 4)) < 4 && tz < 15) {
					continue;
				}
				if (tx > 4 && tx < sx - 5 && topY[tx][tz] >= 6) {
					buildSpruceTree(s, tx, topY[tx][tz] + 1, tz, 6 + rng.nextInt(3));
				}
			}
		}
		placeDistantLanternPost(s, cx - 5, topY[cx - 5][22], 22);
		placeDistantLanternPost(s, cx - 2, topY[cx - 2][16], 16);

		return s;
	}

	// ═════════════════════════ 3. LUSH CAVE ═════════════════════════

	public static DioramaScene buildLushCave() {
		final int sx = 68;
		final int sy = 30;
		final int sz = 68;
		final DioramaScene s = new DioramaScene("lush-cave", "Lush Cave", sx, sy, sz);

		s.enclosedInterior = true;
		s.skyZenithRgb = 0x1A384C;
		s.skyMidRgb = 0x142C3C;
		s.skyHorizonRgb = 0x0E2230;
		s.fogRgb = 0x0C1E2A;
		s.valleyMistRgb = 0x163848;
		s.fogStartDist = 14.0F;
		s.fogEndDist = 48.0F;
		s.valleyMistTopY = 7.0F;
		s.valleyMistStrength = 0.42F;

		s.sunDirX = -0.18F;
		s.sunDirY = 0.92F;
		s.sunDirZ = -0.34F;
		s.sunR = 0.58F;
		s.sunG = 0.78F;
		s.sunB = 0.88F;
		s.skyFillR = 0.12F;
		s.skyFillG = 0.22F;
		s.skyFillB = 0.30F;
		s.deepShadeR = 0.06F;
		s.deepShadeG = 0.10F;
		s.deepShadeB = 0.15F;
		s.blockLitR = 1.44F;
		s.blockLitG = 0.88F;
		s.blockLitB = 0.34F;

		s.grassTintRgb = 0x62B44E;
		s.foliageTintRgb = 0x509E42;
		s.waterTintRgb = 0x26A8B8;
		s.showMoon = false;
		s.showStars = false;
		s.showClouds = false;
		s.showSkylightBeam = true;
		s.particleMood = DioramaScene.ParticleMood.LUSH_SPORES;

		final int cx = sx / 2; // 34
		final int campZ = 48;

		s.playerX = s.worldX(cx + 2.05F);
		s.playerY = 9.0F;
		s.playerZ = s.worldZ(campZ - 0.6F);
		s.playerYawDeg = 20.0F;

		s.targetX = s.worldX(cx + 0.1F);
		s.targetY = 10.55F;
		s.targetZ = s.worldZ(campZ - 4.0F);
		s.camDistance = 11.2F;
		s.camBaseYawDeg = -4.0F;
		s.camBasePitchDeg = 4.4F;
		s.camFovDeg = 44.0F;

		s.beamX = s.worldX(cx - 1.5F);
		s.beamTopY = 18.5F;
		s.beamBotY = 5.9F;
		s.beamZ = s.worldZ(31.0F);

		if (DioramaStructureLoader.tryLoadInto(s)) {
			return s;
		}

		final Random rng = new Random(0x7058CA7EL);
		final BlockState stone = Blocks.STONE.defaultBlockState();
		final BlockState deepslate = Blocks.DEEPSLATE.defaultBlockState();
		final BlockState mossyCobble = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
		final BlockState moss = Blocks.MOSS_BLOCK.defaultBlockState();
		final BlockState clay = Blocks.CLAY.defaultBlockState();
		final BlockState water = Blocks.WATER.defaultBlockState();

		// Continuous organic cavern floor & curved mossy peninsula (zero straight horizontal cutoff!)
		for (int z = 5; z <= 59; z++) {
			final int halfW = Math.min(28, 13 + (60 - z) / 3);
			for (int x = Math.max(2, cx - halfW); x <= Math.min(sx - 3, cx + halfW); x++) {
				final float dx = x - cx;
				final float wallNoise = (float) (Math.sin(x * 0.29 + z * 0.21) * 1.3 + Math.cos(x * 0.19 - z * 0.25) * 1.0);

				// Organic grotto basin centered around (cx - 0.5, z = 34)
				final float poolDist = (float) Math.hypot((dx + 0.5F) * 0.78F, (z - 34.0F) * 0.88F);
				float floorF = 3.2F + smoothstep(6.0F, 13.5F, poolDist) * 4.4F + wallNoise * 0.55F;

				// Smooth curved foreground mossy peninsula around campZ
				final float penWarp = (float) (Math.sin(dx * 0.28) * 1.8 + Math.cos(dx * 0.42) * 0.8);
				final float campDist = (float) Math.hypot((dx - 0.5F) * 0.55F, (z - (campZ + 1.0F) + penWarp * 0.55F) * 0.95F);
				final float campW = 1.0F - smoothstep(4.2F, 9.2F, campDist);
				floorF = lerp(floorF, 8.0F, campW);

				if (z < 24) {
					floorF += (24 - z) * 0.14F;
				}
				if (Math.hypot(dx - 0.6F, z - campZ) < 4.3F) {
					floorF = 8.0F;
				}
				final int floorH = Math.max(3, Math.min(12, Math.round(floorF)));

				final float archPinch = (z >= 21 && z <= 25) ? 2.6F : 0.0F;
				final int ceilY = Math.max(floorH + 4, Math.round(18.2F - (dx * dx) * 0.028F - archPinch + wallNoise));

				for (int y = Math.max(1, floorH - 2); y <= floorH; y++) {
					if (y == floorH) {
						if (floorH <= 5 && z < 44) {
							s.set(x, y, z, rng.nextFloat() < 0.65F ? clay : moss);
						} else {
							s.set(x, y, z, rng.nextFloat() < 0.72F ? moss : mossyCobble);
						}
					} else {
						s.set(x, y, z, y < 5 ? deepslate : stone);
					}
				}
				for (int y = floorH + 1; y <= 5; y++) {
					s.set(x, y, z, water);
				}

				final float skyHoleDist = (float) Math.hypot(dx + 1.5F, z - 31.0F);
				final boolean isSideWall = Math.abs(dx) >= halfW - 2 || z <= 7;
				if (isSideWall) {
					for (int y = floorH + 1; y <= Math.min(sy - 2, ceilY + 2); y++) {
						s.set(x, y, z, rng.nextFloat() < 0.35F ? moss : (y < 11 ? deepslate : stone));
					}
				} else if (skyHoleDist > 3.4F && z <= 50) {
					for (int y = Math.min(sy - 3, ceilY); y <= Math.min(sy - 2, ceilY + 2); y++) {
						s.set(x, y, z, rng.nextFloat() < 0.48F ? moss : stone);
					}
				}
			}
		}

		// Foreground Mossy Ledge Camp
		for (int ox = -2; ox <= 2; ox++) {
			for (int oz = -2; oz <= 2; oz++) {
				if (ox * ox + oz * oz <= 5) {
					s.set(cx + ox, 8, campZ + oz, rng.nextFloat() < 0.6F ? mossyCobble : Blocks.COBBLESTONE.defaultBlockState());
				}
			}
		}
		s.set(cx, 9, campZ, Blocks.CAMPFIRE.defaultBlockState()
			.setValue(CampfireBlock.LIT, true)
			.setValue(CampfireBlock.FACING, Direction.SOUTH));
		s.emitters.add(new DioramaScene.Emitter(s.worldX(cx + 0.5F), 9.55F, s.worldZ(campZ + 0.5F), false, false));

		final BlockState mossySeat = Blocks.MOSSY_COBBLESTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
		s.set(cx - 2, 9, campZ - 1, mossySeat);
		s.set(cx - 2, 9, campZ, mossySeat);

		s.set(cx + 4, 9, campZ - 2, Blocks.BARREL.defaultBlockState());
		s.set(cx + 4, 10, campZ - 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));

		s.set(cx - 6, 9, campZ - 2, Blocks.FLOWERING_AZALEA.defaultBlockState());
		s.set(cx + 6, 9, campZ - 3, Blocks.FLOWERING_AZALEA.defaultBlockState());

		final BlockState vinePlant = Blocks.CAVE_VINES_PLANT.defaultBlockState().setValue(BlockStateProperties.BERRIES, false);
		final BlockState vinePlantLit = Blocks.CAVE_VINES_PLANT.defaultBlockState().setValue(BlockStateProperties.BERRIES, true);
		final BlockState vineTip = Blocks.CAVE_VINES.defaultBlockState().setValue(BlockStateProperties.BERRIES, false);
		final BlockState vineTipLit = Blocks.CAVE_VINES.defaultBlockState().setValue(BlockStateProperties.BERRIES, true);

		for (int i = 0; i < 54; i++) {
			final int vx = cx - 14 + rng.nextInt(29);
			final int vz = 10 + rng.nextInt(38);
			int ceil = -1;
			for (int y = sy - 3; y >= 10; y--) {
				if (!s.get(vx, y, vz).isAir() && s.get(vx, y - 1, vz).isAir()) {
					ceil = y;
					break;
				}
			}
			if (ceil < 11) {
				continue;
			}
			final int len = 2 + rng.nextInt(5);
			for (int k = 1; k <= len; k++) {
				final int vy = ceil - k;
				if (vy <= 7 || !s.get(vx, vy, vz).isAir()) {
					break;
				}
				if (k == len) {
					s.set(vx, vy, vz, rng.nextFloat() < 0.68F ? vineTipLit : vineTip);
				} else {
					s.set(vx, vy, vz, rng.nextFloat() < 0.34F ? vinePlantLit : vinePlant);
				}
			}
		}

		final int[][] pads = {{cx - 3, 36}, {cx + 1, 34}, {cx - 2, 30}, {cx + 3, 38}};
		for (int[] pad : pads) {
			if (s.get(pad[0], 5, pad[1]).is(Blocks.WATER) && s.get(pad[0], 6, pad[1]).isAir()) {
				s.set(pad[0], 6, pad[1], Blocks.BIG_DRIPLEAF.defaultBlockState());
			}
		}

		placeDistantLanternPost(s, cx - 5, 7, 17);
		placeDistantLanternPost(s, cx + 6, 7, 14);

		return s;
	}

	// ═════════════════════════ SHARED ARCHITECTURAL HELPERS ═════════════════════════

	private static float smoothstep(final float edge0, final float edge1, final float x) {
		final float t = Math.max(0.0F, Math.min(1.0F, (x - edge0) / (edge1 - edge0)));
		return t * t * (3.0F - 2.0F * t);
	}

	private static float lerp(final float a, final float b, final float t) {
		return a + (b - a) * t;
	}

	private static void fillTerrainCrust(
		final DioramaScene s,
		final Random rng,
		final int[][] topY,
		final BlockState primaryTop,
		final BlockState altTop,
		final BlockState subSoil,
		final BlockState deepRock,
		final BlockState altRock1,
		final BlockState altRock2,
		final int waterLevel
	) {
		final BlockState water = Blocks.WATER.defaultBlockState();
		for (int x = 1; x < s.sizeX - 1; x++) {
			for (int z = 1; z < s.sizeZ - 1; z++) {
				final int h = topY[x][z];
				if (h < 0) {
					continue;
				}
				int minNeighbor = h;
				if (topY[x - 1][z] >= 0) minNeighbor = Math.min(minNeighbor, topY[x - 1][z]);
				if (topY[x + 1][z] >= 0) minNeighbor = Math.min(minNeighbor, topY[x + 1][z]);
				if (topY[x][z - 1] >= 0) minNeighbor = Math.min(minNeighbor, topY[x][z - 1]);
				if (topY[x][z + 1] >= 0) minNeighbor = Math.min(minNeighbor, topY[x][z + 1]);

				final int startY = Math.max(0, Math.min(h - 2, minNeighbor - 1));
				for (int y = startY; y <= h; y++) {
					if (y == h) {
						if (h <= waterLevel - 1) {
							s.set(x, y, z, altRock1);
						} else if (h >= 14) {
							s.set(x, y, z, rng.nextFloat() < 0.55F ? altTop : deepRock);
						} else {
							s.set(x, y, z, rng.nextFloat() < 0.18F ? altTop : primaryTop);
						}
					} else if (y == h - 1 && h < 13) {
						s.set(x, y, z, subSoil);
					} else {
						final float r = rng.nextFloat();
						s.set(x, y, z, r < 0.25F ? altRock2 : (r < 0.50F ? altRock1 : deepRock));
					}
				}
				if (h < waterLevel && z >= 28 && z <= 46) {
					for (int wy = h + 1; wy <= waterLevel; wy++) {
						s.set(x, wy, z, water);
					}
				}
			}
		}
	}

	private static void buildFlushToriiGate(final DioramaScene s, final int centerX, final int baseY, final int z) {
		final BlockState pillar = Blocks.CRIMSON_STEM.defaultBlockState();
		final BlockState beam = Blocks.CRIMSON_PLANKS.defaultBlockState();
		final BlockState nukiBottomSlab = Blocks.CRIMSON_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
		final BlockState capSlab = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
		final BlockState capStairW = Blocks.DARK_OAK_STAIRS.defaultBlockState()
			.setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.BOTTOM);
		final BlockState capStairE = Blocks.DARK_OAK_STAIRS.defaultBlockState()
			.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.BOTTOM);
		final BlockState plinth = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
		final BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);

		final int leftX = centerX - 2;
		final int rightX = centerX + 2;

		s.set(leftX, baseY + 1, z, plinth);
		s.set(rightX, baseY + 1, z, plinth);

		for (int y = 2; y <= 5; y++) {
			s.set(leftX, baseY + y, z, pillar);
			s.set(rightX, baseY + y, z, pillar);
		}

		s.set(leftX - 1, baseY + 3, z, nukiBottomSlab);
		s.set(leftX + 1, baseY + 3, z, nukiBottomSlab);
		s.set(centerX, baseY + 3, z, beam);
		s.set(rightX - 1, baseY + 3, z, nukiBottomSlab);
		s.set(rightX + 1, baseY + 3, z, nukiBottomSlab);

		s.set(centerX, baseY + 4, z, Blocks.DARK_OAK_FENCE.defaultBlockState());

		for (int x = leftX - 1; x <= rightX + 1; x++) {
			s.set(x, baseY + 5, z, beam);
			s.set(x, baseY + 6, z, capSlab);
		}
		s.set(leftX - 2, baseY + 5, z, capStairW);
		s.set(rightX + 2, baseY + 5, z, capStairE);

		s.set(leftX + 1, baseY + 2, z, lantern);
		s.set(rightX - 1, baseY + 2, z, lantern);
	}

	private static void buildFlushStoneLantern(final DioramaScene s, final int x, final int groundY, final int z) {
		if (groundY < 3) {
			return;
		}
		s.set(x, groundY + 1, z, Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
		s.set(x, groundY + 2, z, Blocks.MOSSY_STONE_BRICK_WALL.defaultBlockState());
		s.set(x, groundY + 3, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
	}

	private static void buildFlushLampPost(final DioramaScene s, final int x, final int y0, final int z, final Direction armDir) {
		if (y0 < 3) {
			return;
		}
		final BlockState bottomSlab = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
		s.set(x, y0, z, Blocks.COBBLESTONE_WALL.defaultBlockState());
		s.set(x, y0 + 1, z, Blocks.SPRUCE_FENCE.defaultBlockState());
		s.set(x, y0 + 2, z, Blocks.SPRUCE_FENCE.defaultBlockState());
		s.set(x, y0 + 3, z, Blocks.SPRUCE_FENCE.defaultBlockState());
		s.set(x, y0 + 4, z, bottomSlab);
		final int ax = x + armDir.getStepX();
		final int az = z + armDir.getStepZ();
		s.set(ax, y0 + 4, az, bottomSlab);
		s.set(ax, y0 + 3, az, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	}

	private static void buildFlushAlpineCabin(final DioramaScene s, final int x0, final int y0, final int z0, final Direction front) {
		final BlockState log = Blocks.SPRUCE_LOG.defaultBlockState();
		final BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
		final BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
		final BlockState glow = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
		final BlockState glass = Blocks.GLASS.defaultBlockState();
		final BlockState snow = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1);

		final int w = 6, d = 6;
		for (int x = 0; x <= w; x++) {
			for (int z = 0; z <= d; z++) {
				// Grounded stone foundation under footprint so cabin never floats on gentle slope transitions!
				s.set(x0 + x, y0 - 1, z0 + z, cobble);
				s.set(x0 + x, y0 - 2, z0 + z, cobble);
				s.set(x0 + x, y0, z0 + z, Blocks.AIR.defaultBlockState());
				final boolean corner = (x == 0 || x == w) && (z == 0 || z == d);
				final boolean wall = (x == 0 || x == w || z == 0 || z == d);
				if (!wall) {
					continue;
				}
				for (int y = 0; y <= 3; y++) {
					final boolean isWin = (y == 1 || y == 2)
						&& ((front == Direction.SOUTH && z == d && x >= 2 && x <= 4)
							|| (z == 3 && (x == 0 || x == w)));
					if (isWin) {
						s.set(x0 + x, y0 + y, z0 + z, glass);
						final int ix = (x == 0) ? 1 : (x == w ? w - 1 : x);
						final int iz = (z == d) ? d - 1 : z;
						s.set(x0 + ix, y0 + y, z0 + iz, glow);
					} else if (corner) {
						s.set(x0 + x, y0 + y, z0 + z, log);
					} else {
						s.set(x0 + x, y0 + y, z0 + z, (y <= 1) ? cobble : planks);
					}
				}
			}
		}

		final BlockState roofS = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
		final BlockState roofN = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
		for (int step = 0; step <= 2; step++) {
			for (int x = -1; x <= w + 1; x++) {
				s.set(x0 + x, y0 + 4 + step, z0 + step - 1, roofN);
				s.set(x0 + x, y0 + 4 + step, z0 + d + 1 - step, roofS);
			}
			for (int z = step; z <= d - step; z++) {
				s.set(x0, y0 + 4 + step, z0 + z, planks);
				s.set(x0 + w, y0 + 4 + step, z0 + z, planks);
			}
		}
		final BlockState fullRidge = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
		for (int x = -1; x <= w + 1; x++) {
			s.set(x0 + x, y0 + 6, z0 + 3, fullRidge);
			s.set(x0 + x, y0 + 7, z0 + 3, snow);
		}

		s.set(x0 + 3, y0 + 3, z0 + d + 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));

		final int chX = x0 + 1, chZ = z0 + 2;
		for (int y = 4; y <= 7; y++) {
			s.set(chX, y0 + y, chZ, cobble);
		}
		s.set(chX, y0 + 8, chZ, Blocks.COBBLESTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
		s.emitters.add(new DioramaScene.Emitter(s.worldX(chX + 0.5F), y0 + 8.4F, s.worldZ(chZ + 0.5F), true, false));
	}

	private static void placeDistantLanternPost(final DioramaScene s, final int x, final int groundY, final int z) {
		if (groundY < 3 || !s.inBounds(x, groundY + 2, z)) {
			return;
		}
		s.set(x, groundY + 1, z, Blocks.SPRUCE_FENCE.defaultBlockState());
		s.set(x, groundY + 2, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
	}

	private static void buildAiryCherryTree(
		final DioramaScene s, final Random rng,
		final int baseX, final int groundY, final int baseZ,
		final int height, final int forkX, final int forkZ
	) {
		if (groundY < 3) {
			return;
		}
		final BlockState log = Blocks.CHERRY_LOG.defaultBlockState();
		final BlockState logX = log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
		final BlockState leaves = Blocks.CHERRY_LEAVES.defaultBlockState();

		for (int y = 1; y <= height - 2; y++) {
			s.set(baseX, groundY + y, baseZ, log);
		}
		final int splitY = groundY + height - 2;
		final int bx1 = baseX + forkX;
		s.set(bx1, splitY, baseZ, logX);
		s.set(bx1, splitY + 1, baseZ, log);
		s.set(bx1 + forkX, splitY + 2, baseZ, log);

		final int bx2 = baseX - forkX;
		final int bz2 = baseZ + forkZ;
		s.set(bx2, splitY, baseZ, logX);
		s.set(bx2, splitY + 1, bz2, log);

		placeCanopy(s, rng, bx1 + forkX, splitY + 3, baseZ, 2.8F, leaves);
		placeCanopy(s, rng, bx2, splitY + 2, bz2, 2.2F, leaves);
	}

	private static void buildDarkForestTree(
		final DioramaScene s, final Random rng,
		final int baseX, final int groundY, final int baseZ,
		final int height
	) {
		if (groundY < 3) {
			return;
		}
		final BlockState log = Blocks.DARK_OAK_LOG.defaultBlockState();
		final BlockState leaves = Blocks.DARK_OAK_LEAVES.defaultBlockState();
		for (int y = 1; y <= height - 1; y++) {
			s.set(baseX, groundY + y, baseZ, log);
		}
		placeCanopy(s, rng, baseX, groundY + height, baseZ, 2.6F, leaves);
	}

	private static void placeCanopy(
		final DioramaScene s, final Random rng,
		final int cx, final int cy, final int cz,
		final float radius, final BlockState leaves
	) {
		for (int dy = -1; dy <= 2; dy++) {
			final float r = (dy == 0) ? radius : (dy == 1 ? radius * 0.78F : radius * 0.48F);
			for (int dx = -4; dx <= 4; dx++) {
				for (int dz = -4; dz <= 4; dz++) {
					final float d = (float) Math.hypot(dx, dz);
					if (d <= r + (rng.nextFloat() * 0.38F - 0.14F)) {
						if (dy == -1 && d > r * 0.65F && rng.nextFloat() < 0.35F) {
							continue;
						}
						final int lx = cx + dx, ly = cy + dy, lz = cz + dz;
						if (s.inBounds(lx, ly, lz) && s.get(lx, ly, lz).isAir()) {
							s.set(lx, ly, lz, leaves);
						}
					}
				}
			}
		}
	}

	private static void buildSpruceTree(final DioramaScene s, final int x, final int y0, final int z, final int h) {
		if (!s.inBounds(x, y0, z) || y0 < 3) {
			return;
		}
		final BlockState log = Blocks.SPRUCE_LOG.defaultBlockState();
		final BlockState leaves = Blocks.SPRUCE_LEAVES.defaultBlockState();
		final BlockState snow = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1);

		for (int y = 0; y < h; y++) {
			s.set(x, y0 + y, z, log);
		}
		for (int y = 2; y <= h + 1; y++) {
			final int rad = (y >= h) ? 0 : (y >= h - 2 ? 1 : ((y % 2 == 0) ? 2 : 1));
			for (int dx = -rad; dx <= rad; dx++) {
				for (int dz = -rad; dz <= rad; dz++) {
					if (Math.abs(dx) + Math.abs(dz) > rad + 1 || (dx == 0 && dz == 0 && y < h)) {
						continue;
					}
					final int lx = x + dx, ly = y0 + y, lz = z + dz;
					if (s.inBounds(lx, ly, lz) && s.get(lx, ly, lz).isAir()) {
						s.set(lx, ly, lz, leaves);
						if (s.inBounds(lx, ly + 1, lz) && y >= h - 2 && s.get(lx, ly + 1, lz).isAir()) {
							s.set(lx, ly + 1, lz, snow);
						}
					}
				}
			}
		}
	}

	private static void scatterCherryFlora(
		final DioramaScene s,
		final Random rng,
		final int[][] topY,
		final int cx,
		final int campZ
	) {
		final BlockState shortGrass = Blocks.SHORT_GRASS.defaultBlockState();
		final BlockState fern = Blocks.FERN.defaultBlockState();
		final BlockState cornflower = Blocks.CORNFLOWER.defaultBlockState();
		final Direction[] horiz = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

		for (int x = cx - 16; x <= cx + 16; x++) {
			for (int z = 24; z <= 58; z++) {
				if (!s.inBounds(x, 0, z)) {
					continue;
				}
				final int h = topY[x][z];
				if (h < 5 || !s.get(x, h + 1, z).isAir()) {
					continue;
				}
				if (Math.hypot(x - (cx + 2.05F), z - (campZ - 0.6F)) < 1.8F
					|| Math.hypot(x - cx, z - campZ) < 1.8F) {
					continue;
				}
				final BlockState ground = s.get(x, h, z);
				if (ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.MOSS_BLOCK)) {
					final float r = rng.nextFloat();
					if (r < 0.22F) {
						BlockState petals = Blocks.PINK_PETALS.defaultBlockState();
						if (petals.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
							petals = petals.setValue(BlockStateProperties.HORIZONTAL_FACING, horiz[rng.nextInt(4)]);
						}
						if (petals.hasProperty(BlockStateProperties.FLOWER_AMOUNT)) {
							petals = petals.setValue(BlockStateProperties.FLOWER_AMOUNT, 1 + rng.nextInt(4));
						}
						s.set(x, h + 1, z, petals);
					} else if (r < 0.34F) {
						s.set(x, h + 1, z, shortGrass);
					} else if (r < 0.39F) {
						s.set(x, h + 1, z, fern);
					} else if (r < 0.42F) {
						s.set(x, h + 1, z, cornflower);
					}
				}
			}
		}
	}
}
