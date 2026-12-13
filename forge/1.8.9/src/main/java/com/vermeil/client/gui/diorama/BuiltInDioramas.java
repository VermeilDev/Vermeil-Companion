package com.vermeil.client.gui.diorama;

import java.util.Random;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.BlockFlower;
import net.minecraft.block.BlockNewLeaf;
import net.minecraft.block.BlockNewLog;
import net.minecraft.block.BlockOldLeaf;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockStoneBrick;
import net.minecraft.block.BlockStoneSlab;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.BlockVine;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.EnumFacing;

/**
 * Three clean, authentic Minecraft 1.8.9 3D twilight dioramas built 100% from real native 1.8.9 blocks
 * (no custom or faked blocks — real stone fire pits with burning fire, torches, glowstone, oak/spruce/dark-oak
 * woodlands, snow cabin, and mossy cavern):
 * <ol>
 *   <li>{@code cherry-grove}: Twilight Shrine — woodland camp + Nether Brick Torii shrine + valley</li>
 *   <li>{@code snowy-village}: Snowy Village — winter pine clearing + spruce cabin + snow ridges</li>
 *   <li>{@code lush-cave}: Lush Cave — mossy cobblestone cavern + skylight sunbeam + underground pool</li>
 * </ol>
 */
public final class BuiltInDioramas {
	private BuiltInDioramas() {
	}

	private static IBlockState sprucePlanks() {
		return Blocks.planks.getDefaultState().withProperty(BlockPlanks.VARIANT, BlockPlanks.EnumType.SPRUCE);
	}

	private static IBlockState darkOakPlanks() {
		return Blocks.planks.getDefaultState().withProperty(BlockPlanks.VARIANT, BlockPlanks.EnumType.DARK_OAK);
	}

	private static IBlockState oakLog() {
		return Blocks.log.getDefaultState().withProperty(BlockOldLog.VARIANT, BlockPlanks.EnumType.OAK);
	}

	private static IBlockState spruceLog() {
		return Blocks.log.getDefaultState().withProperty(BlockOldLog.VARIANT, BlockPlanks.EnumType.SPRUCE);
	}

	private static IBlockState darkOakLog() {
		return Blocks.log2.getDefaultState().withProperty(BlockNewLog.VARIANT, BlockPlanks.EnumType.DARK_OAK);
	}

	private static IBlockState oakLeaves() {
		return Blocks.leaves.getDefaultState().withProperty(BlockOldLeaf.VARIANT, BlockPlanks.EnumType.OAK);
	}

	private static IBlockState spruceLeaves() {
		return Blocks.leaves.getDefaultState().withProperty(BlockOldLeaf.VARIANT, BlockPlanks.EnumType.SPRUCE);
	}

	private static IBlockState darkOakLeaves() {
		return Blocks.leaves2.getDefaultState().withProperty(BlockNewLeaf.VARIANT, BlockPlanks.EnumType.DARK_OAK);
	}

	private static IBlockState mossyStoneBrick() {
		return Blocks.stonebrick.getDefaultState().withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.MOSSY);
	}

	private static IBlockState coarseDirt() {
		return Blocks.dirt.getDefaultState().withProperty(BlockDirt.VARIANT, BlockDirt.DirtType.COARSE_DIRT);
	}

	private static IBlockState shortGrass() {
		return Blocks.tallgrass.getDefaultState().withProperty(BlockTallGrass.TYPE, BlockTallGrass.EnumType.GRASS);
	}

	private static IBlockState fern() {
		return Blocks.tallgrass.getDefaultState().withProperty(BlockTallGrass.TYPE, BlockTallGrass.EnumType.FERN);
	}

	private static IBlockState redFlower(final BlockFlower.EnumFlowerType type) {
		return Blocks.red_flower.getDefaultState().withProperty(Blocks.red_flower.getTypeProperty(), type);
	}

	// ═══════════════════════════════════════════════════════════════════════════
	// 1. TWILIGHT SHRINE (id = "cherry-grove" for cross-version setting sync)
	// ═══════════════════════════════════════════════════════════════════════════

	public static DioramaScene buildTwilightShrine() {
		final int sx = 54, sy = 26, sz = 54;
		final DioramaScene s = new DioramaScene("cherry-grove", "Twilight Shrine", sx, sy, sz);
		final Random rng = new Random(189101L);

		s.skyZenithRgb = 0x101730;
		s.skyMidRgb = 0x1D2950;
		s.skyHorizonRgb = 0x33406E;
		s.fogRgb = 0x222D50;
		s.valleyMistRgb = 0x2F3B68;
		s.fogStartDist = 17.0F;
		s.fogEndDist = 50.0F;
		s.valleyMistTopY = 5.4F;
		s.valleyMistStrength = 0.48F;
		s.showStars = true;
		s.showMoon = true;
		s.showClouds = true;

		s.sunDirX = -0.34F; s.sunDirY = 0.72F; s.sunDirZ = -0.60F;
		s.sunR = 0.28F; s.sunG = 0.34F; s.sunB = 0.56F;
		s.skyFillR = 0.36F; s.skyFillG = 0.43F; s.skyFillB = 0.66F;
		s.deepShadeR = 0.14F; s.deepShadeG = 0.17F; s.deepShadeB = 0.28F;
		s.blockLitR = 1.24F; s.blockLitG = 0.78F; s.blockLitB = 0.34F;

		s.grassTintRgb = 0x6E9D4E;
		s.foliageTintRgb = 0x528246;
		s.particleKind = "firefly";

		final int cx = sx / 2;
		final int campZ = 39;

		final int[][] topY = new int[sx][sz];
		for (int gx = 0; gx < sx; gx++) {
			for (int gz = 0; gz < sz; gz++) {
				int dx = gx - cx;
				float dCamp = (float) Math.hypot(dx * 0.75F, gz - campZ);
				float h;
				if (gz >= 33) {
					h = 4.0F + Math.max(0.0F, (Math.abs(dx) - 7.5F) * 0.16F);
				} else if (gz >= 26) {
					float t = (33 - gz) / 7.0F;
					h = 4.0F + t * 0.8F + (float) Math.sin(gx * 0.24) * 0.45F;
				} else if (gz >= 18) {
					h = 6.0F + Math.max(0.0F, (Math.abs(dx) - 6.0F) * 0.34F);
				} else {
					float backT = (18 - gz) / 18.0F;
					h = 6.2F + backT * 7.8F + Math.max(0.0F, (Math.abs(dx) - 5.0F) * 0.25F)
						+ (float) (Math.sin(gx * 0.31 + gz * 0.22) * 1.15 + Math.cos(gx * 0.17 - gz * 0.29) * 0.85);
				}
				if (dCamp < 4.5F) h = 4.0F;
				int iy = Math.max(2, Math.min(sy - 8, Math.round(h)));
				topY[gx][gz] = iy;
				for (int y = 0; y <= iy; y++) {
					s.set(gx, y, gz, y == iy ? Blocks.grass : (y >= iy - 2 ? Blocks.dirt : Blocks.stone));
				}
			}
		}

		// Foreground camp clearing
		for (int gx = cx - 3; gx <= cx + 3; gx++) {
			for (int gz = campZ - 3; gz <= campZ + 3; gz++) {
				if (Math.hypot(gx - cx, gz - campZ) <= 2.9F) {
					s.set(gx, 4, gz, rng.nextInt(3) == 0 ? Blocks.mossy_cobblestone.getDefaultState() : coarseDirt());
				}
			}
		}

		// Stepping path from camp to Torii shrine
		for (int gz = 25; gz <= campZ - 3; gz++) {
			int px = cx + Math.round((float) Math.sin((gz - 25) * 0.35F) * 0.8F);
			s.set(px, topY[px][gz], gz, rng.nextBoolean() ? Blocks.mossy_cobblestone.getDefaultState() : coarseDirt());
			if (rng.nextInt(3) != 0) s.set(px - 1, topY[px - 1][gz], gz, coarseDirt());
		}

		// Native 1.8.9 stone fire pit (sunken netherrack + real Blocks.fire) + stone slab bench + oak crate with torch
		s.setFirePit(cx, 4, campZ);
		IBlockState brickSlab = Blocks.stone_slab.getDefaultState()
			.withProperty(BlockStoneSlab.VARIANT, BlockStoneSlab.EnumType.SMOOTHBRICK)
			.withProperty(BlockSlab.HALF, BlockSlab.EnumBlockHalf.BOTTOM);
		s.set(cx - 2, 5, campZ, brickSlab);
		s.set(cx - 2, 5, campZ + 1, brickSlab);
		s.set(cx + 3, 5, campZ - 1, sprucePlanks());
		s.set(cx + 3, 6, campZ - 1, Blocks.torch);

		// Nether Brick Torii Shrine on midground plateau (100% native 1.8.9 blocks)
		final int shZ = 22, shY = 6;
		for (int gx = cx - 4; gx <= cx + 4; gx++) {
			for (int gz = shZ - 2; gz <= shZ + 2; gz++) {
				for (int y = 0; y <= shY; y++) {
					s.set(gx, y, gz, y == shY ? (rng.nextInt(3) == 0 ? mossyStoneBrick() : Blocks.stonebrick.getDefaultState()) : Blocks.cobblestone.getDefaultState());
				}
				topY[gx][gz] = shY;
			}
		}
		for (int dy = 1; dy <= 5; dy++) {
			s.set(cx - 2, shY + dy, shZ, Blocks.nether_brick);
			s.set(cx + 2, shY + dy, shZ, Blocks.nether_brick);
		}
		for (int gx = cx - 3; gx <= cx + 3; gx++) {
			s.set(gx, shY + 4, shZ, Blocks.nether_brick);
			s.set(gx, shY + 6, shZ, Blocks.nether_brick);
		}
		s.set(cx - 4, shY + 6, shZ, Blocks.nether_brick_stairs.getDefaultState().withProperty(BlockStairs.FACING, EnumFacing.EAST).withProperty(BlockStairs.HALF, BlockStairs.EnumHalf.TOP));
		s.set(cx + 4, shY + 6, shZ, Blocks.nether_brick_stairs.getDefaultState().withProperty(BlockStairs.FACING, EnumFacing.WEST).withProperty(BlockStairs.HALF, BlockStairs.EnumHalf.TOP));
		for (int gx = cx - 4; gx <= cx + 4; gx++) {
			s.set(gx, shY + 7, shZ, Blocks.stone_slab.getDefaultState().withProperty(BlockStoneSlab.VARIANT, BlockStoneSlab.EnumType.NETHERBRICK).withProperty(BlockSlab.HALF, BlockSlab.EnumBlockHalf.BOTTOM));
		}
		// Classic 1.8.9 stone shrine lamp pillars with glowstone + slab cap & flanking torches
		s.set(cx - 4, shY + 1, shZ + 2, Blocks.cobblestone_wall);
		s.set(cx - 4, shY + 2, shZ + 2, Blocks.torch);
		s.set(cx + 4, shY + 1, shZ + 2, Blocks.cobblestone_wall);
		s.set(cx + 4, shY + 2, shZ + 2, Blocks.torch);
		s.set(cx - 1, shY + 1, shZ - 1, Blocks.cobblestone_wall);
		s.set(cx - 1, shY + 2, shZ - 1, Blocks.torch);
		s.set(cx + 1, shY + 1, shZ - 1, Blocks.cobblestone_wall);
		s.set(cx + 1, shY + 2, shZ - 1, Blocks.torch);

		// Authentic 1.8.9 oak & dark-oak woodland framing the shrine & valley
		int[][] trees = {
			{cx - 8, 30, 6}, {cx + 8, 29, 6},
			{cx - 12, 23, 7}, {cx + 12, 22, 7},
			{cx - 7, 17, 6}, {cx + 7, 16, 6},
			{cx - 16, 15, 7}, {cx + 16, 15, 7},
			{cx - 19, 28, 6}, {cx + 18, 31, 6},
			{cx - 10, 10, 7}, {cx + 11, 10, 7},
			{cx - 2, 8, 5}, {cx + 3, 9, 5}
		};
		for (int i = 0; i < trees.length; i++) {
			int tx = trees[i][0], tz = trees[i][1], th = trees[i][2];
			if (tx > 3 && tx < sx - 4 && tz > 3 && tz < sz - 4) {
				boolean dark = (i % 2 == 0);
				placeWoodlandTree(s, tx, topY[tx][tz] + 1, tz, th, dark ? darkOakLog() : oakLog(), dark ? darkOakLeaves() : oakLeaves(), rng);
			}
		}

		for (int i = 0; i < 20; i++) {
			int tx = 4 + rng.nextInt(sx - 8);
			int tz = 4 + rng.nextInt(13);
			if (Math.abs(tx - cx) < 4 && tz > 7) continue;
			placeWoodlandTree(s, tx, topY[tx][tz] + 1, tz, 5 + rng.nextInt(3), darkOakLog(), darkOakLeaves(), rng);
		}

		// Native tall grass, ferns & flowers
		for (int gx = 6; gx < sx - 6; gx++) {
			for (int gz = 14; gz < campZ + 5; gz++) {
				int y = topY[gx][gz];
				if (s.get(gx, y, gz).getBlock() != Blocks.grass || s.get(gx, y + 1, gz).getBlock() != Blocks.air) continue;
				if (Math.hypot(gx - cx, gz - campZ) < 3.4F || (Math.abs(gx - (cx + 1.5F)) < 1.3F && Math.abs(gz - campZ) < 1.4F)) continue;
				int r = rng.nextInt(100);
				if (r < 22) s.set(gx, y + 1, gz, shortGrass());
				else if (r < 28) s.set(gx, y + 1, gz, fern());
				else if (r < 32) s.set(gx, y + 1, gz, redFlower(BlockFlower.EnumFlowerType.POPPY));
				else if (r < 36) s.set(gx, y + 1, gz, redFlower(BlockFlower.EnumFlowerType.OXEYE_DAISY));
				else if (r < 39) s.set(gx, y + 1, gz, redFlower(BlockFlower.EnumFlowerType.BLUE_ORCHID));
			}
		}

		applyCanonicalStageCamera(s, cx, campZ);

		s.finalizeArchitecture();
		return s;
	}

	// ═══════════════════════════════════════════════════════════════════════════
	// 2. SNOWY VILLAGE ("snowy-village")
	// ═══════════════════════════════════════════════════════════════════════════

	public static DioramaScene buildSnowyVillage() {
		final int sx = 54, sy = 26, sz = 54;
		final DioramaScene s = new DioramaScene("snowy-village", "Snowy Village", sx, sy, sz);
		final Random rng = new Random(189202L);

		s.skyZenithRgb = 0x0C152B;
		s.skyMidRgb = 0x182A4D;
		s.skyHorizonRgb = 0x2F4C78;
		s.fogRgb = 0x1F3457;
		s.valleyMistRgb = 0x35517A;
		s.fogStartDist = 17.0F;
		s.fogEndDist = 50.0F;
		s.valleyMistTopY = 5.2F;
		s.valleyMistStrength = 0.44F;
		s.showStars = true;
		s.showMoon = true;
		s.showClouds = true;

		s.sunDirX = 0.30F; s.sunDirY = 0.72F; s.sunDirZ = -0.62F;
		s.sunR = 0.32F; s.sunG = 0.42F; s.sunB = 0.64F;
		s.skyFillR = 0.40F; s.skyFillG = 0.50F; s.skyFillB = 0.74F;
		s.deepShadeR = 0.16F; s.deepShadeG = 0.21F; s.deepShadeB = 0.34F;
		s.blockLitR = 1.28F; s.blockLitG = 0.80F; s.blockLitB = 0.34F;

		s.grassTintRgb = 0x628A6A;
		s.foliageTintRgb = 0x3F6A52;
		s.waterTintRgb = 0x2C588C;
		s.particleKind = "snow";

		final int cx = sx / 2;
		final int campZ = 39;
		final int[][] topY = new int[sx][sz];

		for (int gx = 0; gx < sx; gx++) {
			for (int gz = 0; gz < sz; gz++) {
				int dx = gx - cx;
				float dCamp = (float) Math.hypot(dx * 0.75F, gz - campZ);
				float h;
				if (gz >= 32) {
					h = 4.0F + Math.max(0.0F, (Math.abs(dx) - 8.0F) * 0.20F);
				} else if (gz >= 20) {
					h = 4.6F + Math.max(0.0F, (Math.abs(dx) - 7.0F) * 0.30F);
				} else {
					float backT = (20 - gz) / 20.0F;
					h = 5.2F + backT * 8.2F + Math.max(0.0F, (Math.abs(dx) - 5.0F) * 0.26F)
						+ (float) Math.sin(gx * 0.28 + gz * 0.21) * 1.1F;
				}
				if (dCamp < 4.5F) h = 4.0F;
				int iy = Math.max(2, Math.min(sy - 8, Math.round(h)));
				topY[gx][gz] = iy;
				for (int y = 0; y <= iy; y++) {
					s.set(gx, y, gz, y == iy ? Blocks.snow : (y >= iy - 2 ? Blocks.dirt : Blocks.stone));
				}
			}
		}

		for (int gx = cx - 3; gx <= cx + 3; gx++) {
			for (int gz = campZ - 3; gz <= campZ + 3; gz++) {
				if (Math.hypot(gx - cx, gz - campZ) <= 2.9F) {
					s.set(gx, 4, gz, rng.nextInt(3) == 0 ? Blocks.cobblestone.getDefaultState() : coarseDirt());
				}
			}
		}

		// Native 1.8.9 stone fire pit + matching 2-slab spruce bench + crate with torch
		s.setFirePit(cx, 4, campZ);
		IBlockState spruceSlab = Blocks.wooden_slab.getDefaultState()
			.withProperty(net.minecraft.block.BlockWoodSlab.VARIANT, BlockPlanks.EnumType.SPRUCE)
			.withProperty(BlockSlab.HALF, BlockSlab.EnumBlockHalf.BOTTOM);
		s.set(cx - 2, 5, campZ, spruceSlab);
		s.set(cx - 2, 5, campZ + 1, spruceSlab);
		s.set(cx + 3, 5, campZ - 1, sprucePlanks());
		s.set(cx + 3, 6, campZ - 1, Blocks.torch);

		// Cozy Snowy Spruce Cabin
		final int cabX0 = cx - 5, cabX1 = cx + 3, cabZ0 = 20, cabZ1 = 26, cabY = 5;
		for (int gx = cabX0 - 1; gx <= cabX1 + 1; gx++) {
			for (int gz = cabZ0 - 1; gz <= cabZ1 + 1; gz++) {
				for (int y = 0; y <= cabY; y++) s.set(gx, y, gz, y == cabY ? Blocks.cobblestone : Blocks.stone);
				topY[gx][gz] = cabY;
			}
		}
		IBlockState warmGlass = Blocks.stained_glass_pane.getDefaultState()
			.withProperty(net.minecraft.block.BlockStainedGlassPane.COLOR, EnumDyeColor.YELLOW);
		for (int dy = 1; dy <= 4; dy++) {
			for (int gx = cabX0; gx <= cabX1; gx++) {
				for (int gz = cabZ0; gz <= cabZ1; gz++) {
					boolean edgeX = (gx == cabX0 || gx == cabX1), edgeZ = (gz == cabZ0 || gz == cabZ1);
					if (!edgeX && !edgeZ) {
						s.set(gx, cabY + dy, gz, dy == 2 ? Blocks.glowstone.getDefaultState() : Blocks.air.getDefaultState());
						continue;
					}
					if (edgeX && edgeZ) s.set(gx, cabY + dy, gz, spruceLog());
					else if (dy == 1) s.set(gx, cabY + dy, gz, Blocks.cobblestone);
					else if (gz == cabZ1 && dy == 2 && (gx == cabX0 + 2 || gx == cabX1 - 2)) s.set(gx, cabY + dy, gz, warmGlass);
					else if (gz == cabZ1 && (dy == 1 || dy == 2) && gx == (cabX0 + cabX1) / 2) s.set(gx, cabY + dy, gz, darkOakPlanks());
					else s.set(gx, cabY + dy, gz, sprucePlanks());
				}
			}
		}
		for (int step = 0; step <= 3; step++) {
			int ry = cabY + 5 + step;
			for (int gx = cabX0 - 1; gx <= cabX1 + 1; gx++) {
				s.set(gx, ry, cabZ0 - 1 + step, Blocks.spruce_stairs.getDefaultState().withProperty(BlockStairs.FACING, EnumFacing.SOUTH));
				s.set(gx, ry, cabZ1 + 1 - step, Blocks.spruce_stairs.getDefaultState().withProperty(BlockStairs.FACING, EnumFacing.NORTH));
				if (step < 3) {
					s.set(gx, ry + 1, cabZ0 - 1 + step, Blocks.snow_layer.getDefaultState().withProperty(BlockSnow.LAYERS, 1));
					s.set(gx, ry + 1, cabZ1 + 1 - step, Blocks.snow_layer.getDefaultState().withProperty(BlockSnow.LAYERS, 1));
				}
			}
			for (int gz = cabZ0 + step; gz <= cabZ1 - step; gz++) {
				s.set(cabX0, ry, gz, sprucePlanks());
				s.set(cabX1, ry, gz, sprucePlanks());
			}
		}
		for (int dy = 1; dy <= 10; dy++) {
			s.set(cabX1 - 1, cabY + dy, cabZ0 + 1, dy % 2 == 0 ? Blocks.cobblestone : Blocks.stonebrick);
		}
		// Classic porch torches on fence posts
		s.set((cabX0 + cabX1) / 2 - 2, cabY + 1, cabZ1 + 1, Blocks.spruce_fence);
		s.set((cabX0 + cabX1) / 2 - 2, cabY + 2, cabZ1 + 1, Blocks.torch);
		s.set((cabX0 + cabX1) / 2 + 2, cabY + 1, cabZ1 + 1, Blocks.spruce_fence);
		s.set((cabX0 + cabX1) / 2 + 2, cabY + 2, cabZ1 + 1, Blocks.torch);

		int[][] pines = {
			{cx - 9, 31, 7}, {cx + 8, 30, 8},
			{cx - 12, 23, 8}, {cx + 9, 22, 8},
			{cx - 16, 17, 9}, {cx + 14, 18, 9},
			{cx - 7, 13, 8}, {cx + 7, 13, 8},
			{cx - 17, 29, 7}, {cx + 16, 29, 7},
			{cx - 11, 9, 8}, {cx + 11, 9, 8},
			{cx - 2, 7, 6}, {cx + 4, 8, 7}
		};
		for (int[] p : pines) {
			if (p[0] > 3 && p[0] < sx - 4 && p[1] > 3 && p[1] < sz - 4) {
				placeSprucePine(s, p[0], topY[p[0]][p[1]] + 1, p[1], p[2], true);
			}
		}

		for (int gx = 6; gx < sx - 6; gx++) {
			for (int gz = 10; gz < campZ + 4; gz++) {
				int y = topY[gx][gz];
				if (Math.hypot(gx - cx, gz - campZ) > 4.2F && s.get(gx, y, gz).getBlock() == Blocks.snow && s.get(gx, y + 1, gz).getBlock() == Blocks.air && rng.nextInt(4) == 0) {
					s.set(gx, y + 1, gz, Blocks.snow_layer.getDefaultState().withProperty(BlockSnow.LAYERS, 1 + rng.nextInt(2)));
				}
			}
		}

		applyCanonicalStageCamera(s, cx, campZ);

		s.finalizeArchitecture();
		return s;
	}

	// ═══════════════════════════════════════════════════════════════════════════
	// 3. LUSH CAVE ("lush-cave")
	// ═══════════════════════════════════════════════════════════════════════════

	public static DioramaScene buildLushCave() {
		final int sx = 46, sy = 22, sz = 46;
		final DioramaScene s = new DioramaScene("lush-cave", "Lush Cave", sx, sy, sz);
		final Random rng = new Random(189303L);

		s.skyZenithRgb = 0x0A1518;
		s.skyMidRgb = 0x102226;
		s.skyHorizonRgb = 0x142A2E;
		s.fogRgb = 0x0E1E22;
		s.valleyMistRgb = 0x183438;
		s.fogStartDist = 12.0F;
		s.fogEndDist = 34.0F;
		s.valleyMistTopY = 5.5F;
		s.valleyMistStrength = 0.42F;
		s.showStars = false;
		s.showMoon = false;
		s.showClouds = false;
		s.showSkylightBeam = true;

		s.sunDirX = 0.15F; s.sunDirY = 0.96F; s.sunDirZ = -0.22F;
		s.sunR = 0.26F; s.sunG = 0.46F; s.sunB = 0.40F;
		s.skyFillR = 0.22F; s.skyFillG = 0.34F; s.skyFillB = 0.32F;
		s.deepShadeR = 0.10F; s.deepShadeG = 0.16F; s.deepShadeB = 0.16F;
		s.blockLitR = 1.24F; s.blockLitG = 0.84F; s.blockLitB = 0.36F;

		s.grassTintRgb = 0x5BA852;
		s.foliageTintRgb = 0x4E9448;
		s.waterTintRgb = 0x267A78;
		s.particleKind = "spore";

		final int cx = sx / 2;
		final int campZ = 33;

		for (int gx = 0; gx < sx; gx++) {
			for (int gz = 0; gz < sz; gz++) {
				int dx = gx - cx, dz = gz - 20;
				float wallDist = (float) Math.hypot(dx / 15.5F, dz / 16.5F);
				boolean inPool = gz >= 15 && gz <= 26 && Math.abs(dx) <= 10;

				int floorY = inPool ? 2 : 4;
				if (gz < 15) floorY = 4 + Math.min(5, (15 - gz) / 2);
				if (Math.abs(dx) > 10 && gz < 31) floorY += Math.min(4, (Math.abs(dx) - 10) / 2);
				int ceilY = 16 - Math.round((float) (Math.sin(gx * 0.42) * 1.1 + Math.cos(gz * 0.37) * 1.1));
				boolean skylightHole = Math.hypot(dx, gz - 18) < 4.2F;

				for (int y = 0; y < sy; y++) {
					if (y <= floorY) {
						if (y == floorY && !inPool) {
							s.set(gx, y, gz, rng.nextInt(3) == 0 ? Blocks.mossy_cobblestone : Blocks.grass);
						} else {
							s.set(gx, y, gz, rng.nextInt(4) == 0 ? Blocks.mossy_cobblestone : Blocks.stone);
						}
					} else if (inPool && y <= 3) {
						s.set(gx, y, gz, Blocks.water);
					} else if ((wallDist > 1.05F && gz < campZ + 2) || (y >= ceilY && !skylightHole)) {
						boolean surface = (y == ceilY) || (wallDist < 1.18F);
						if (y == ceilY && rng.nextInt(26) == 0) {
							s.set(gx, y, gz, Blocks.glowstone);
						} else {
							s.set(gx, y, gz, (surface && rng.nextInt(2) == 0) ? Blocks.mossy_cobblestone : Blocks.stone);
						}
					}
				}
			}
		}

		for (int gx = cx - 3; gx <= cx + 3; gx++) {
			for (int gz = campZ - 2; gz <= campZ + 2; gz++) {
				if (Math.hypot(gx - cx, gz - campZ) <= 2.8F) {
					s.set(gx, 4, gz, rng.nextInt(2) == 0 ? Blocks.mossy_cobblestone.getDefaultState() : coarseDirt());
				}
			}
		}

		s.setFirePit(cx, 4, campZ);
		IBlockState cobbleSlab = Blocks.stone_slab.getDefaultState()
			.withProperty(BlockStoneSlab.VARIANT, BlockStoneSlab.EnumType.COBBLESTONE)
			.withProperty(BlockSlab.HALF, BlockSlab.EnumBlockHalf.BOTTOM);
		s.set(cx - 2, 5, campZ, cobbleSlab);
		s.set(cx - 2, 5, campZ + 1, cobbleSlab);
		s.set(cx + 3, 5, campZ - 1, sprucePlanks());
		s.set(cx + 3, 6, campZ - 1, Blocks.torch);
		s.set(cx - 2, 7, 13, Blocks.torch);

		IBlockState vineState = Blocks.vine.getDefaultState().withProperty(BlockVine.SOUTH, Boolean.TRUE);
		for (int gx = cx - 12; gx <= cx + 12; gx++) {
			for (int gz = 10; gz <= campZ - 3; gz++) {
				if (Math.hypot(gx - cx, gz - 18) < 4.0F || rng.nextInt(9) != 0) continue;
				int ceilY = -1;
				for (int y = sy - 2; y >= 9; y--) {
					if (s.get(gx, y, gz).getBlock() != Blocks.air && s.get(gx, y - 1, gz).getBlock() == Blocks.air) {
						ceilY = y - 1;
						break;
					}
				}
				if (ceilY < 10) continue;
				int len = 3 + rng.nextInt(5);
				for (int d = 0; d < len; d++) {
					int vy = ceilY - d;
					if (vy <= 6 || s.get(gx, vy, gz).getBlock() != Blocks.air) break;
					s.set(gx, vy, gz, vineState);
				}
			}
		}

		for (int gx = cx - 9; gx <= cx + 9; gx++) {
			for (int gz = 16; gz <= 26; gz++) {
				if (s.get(gx, 3, gz).getBlock() == Blocks.water && s.get(gx, 4, gz).getBlock() == Blocks.air && rng.nextInt(7) == 0) {
					s.set(gx, 4, gz, Blocks.waterlily);
				}
			}
		}
		for (int gx = cx - 10; gx <= cx + 10; gx++) {
			for (int gz = 27; gz <= campZ + 2; gz++) {
				if (Math.hypot(gx - cx, gz - campZ) < 3.3F) continue;
				if (s.get(gx, 4, gz).getBlock() == Blocks.grass && s.get(gx, 5, gz).getBlock() == Blocks.air && rng.nextInt(4) == 0) {
					s.set(gx, 5, gz, rng.nextBoolean() ? fern() : shortGrass());
				}
			}
		}

		s.skylightX = s.worldX(cx);
		s.skylightY = 15.0F;
		s.skylightZ = s.worldZ(18);

		applyCanonicalStageCamera(s, cx, campZ);

		s.finalizeArchitecture();
		return s;
	}

	/**
	 * Locks player, campfire, 2-slab bench, crate/torch, and camera frustum to bit-for-bit
	 * identical view-space coordinates across all 3 scenes (0.00px foreground drift).
	 */
	private static void applyCanonicalStageCamera(final DioramaScene s, final int cx, final int campZ) {
		s.targetX = s.worldX(cx) + 0.25F;
		s.targetY = 6.25F;
		s.targetZ = s.worldZ(campZ) - 1.80F;
		s.camBaseYawDeg = 0.0F;
		s.camBasePitchDeg = 7.20F;
		s.camDistance = 8.40F;
		s.camFovDeg = 46.0F;

		s.playerX = s.worldX(cx) + 1.72F;
		s.playerY = 5.0F;
		s.playerZ = s.worldZ(campZ) + 0.05F;
		s.playerYawDeg = 20.0F;
	}

	private static void placeWoodlandTree(
		final DioramaScene s, final int x, final int y, final int z, final int h,
		final IBlockState trunk, final IBlockState leaf, final Random rng
	) {
		for (int dy = 0; dy < h; dy++) s.set(x, y + dy, z, trunk);
		int cy = y + h - 1;
		for (int dy = -1; dy <= 2; dy++) {
			int rad = dy == 2 ? 1 : (dy == 1 ? 2 : 3);
			for (int dx = -rad; dx <= rad; dx++) {
				for (int dz = -rad; dz <= rad; dz++) {
					if (dx * dx + dz * dz <= rad * rad + 1) {
						if (dx == 0 && dz == 0 && dy < 1) continue;
						if (Math.abs(dx) == rad && Math.abs(dz) == rad && rng.nextBoolean()) continue;
						if (s.get(x + dx, cy + dy, z + dz).getBlock() == Blocks.air) s.set(x + dx, cy + dy, z + dz, leaf);
					}
				}
			}
		}
	}

	private static void placeSprucePine(final DioramaScene s, final int x, final int y, final int z, final int h, final boolean snowCaps) {
		IBlockState trunk = spruceLog();
		IBlockState leaf = spruceLeaves();
		IBlockState snow = Blocks.snow_layer.getDefaultState().withProperty(BlockSnow.LAYERS, 1);
		for (int dy = 0; dy < h; dy++) s.set(x, y + dy, z, trunk);
		for (int dy = 2; dy <= h + 1; dy++) {
			int fromTop = (h + 1) - dy;
			int rad = fromTop == 0 ? 0 : (fromTop <= 2 ? 1 : (fromTop <= 4 ? 2 : 3));
			for (int dx = -rad; dx <= rad; dx++) {
				for (int dz = -rad; dz <= rad; dz++) {
					if (Math.abs(dx) + Math.abs(dz) > rad + 1) continue;
					if (dx == 0 && dz == 0 && dy < h) continue;
					if (s.get(x + dx, y + dy, z + dz).getBlock() == Blocks.air) {
						s.set(x + dx, y + dy, z + dz, leaf);
						if (snowCaps && (dy == h + 1 || Math.abs(dx) == rad || Math.abs(dz) == rad)) {
							if (s.get(x + dx, y + dy + 1, z + dz).getBlock() == Blocks.air) {
								s.set(x + dx, y + dy + 1, z + dz, snow);
							}
						}
					}
				}
			}
		}
	}
}
