package com.vermeil.client.gui.diorama;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.WallSide;

/**
 * Self-contained 3D voxel diorama representing a scene's blocks, twilight chiaroscuro
 * lighting, true per-vertex camera-distance &amp; valley mist parameters, fixed cinematic camera shot,
 * grounded player position, and automatic block-connection / anti-floating architecture rules.
 */
public final class DioramaScene {
	public enum ParticleMood {
		CHERRY_PETALS,
		SNOWFLAKES,
		LUSH_SPORES,
		NONE
	}

	/** World-space emitter for rising campfire sparks or chimney smoke wisps. */
	public record Emitter(float x, float y, float z, boolean smokeOnly, boolean soul) {
	}

	/** Soft luminous glow halo positioned at foreground/midground lanterns, campfires, or glow-berries. */
	public record GlowHalo(float x, float y, float z, int rgb, float radius, float alpha) {
	}

	/** Smooth radial point light (campfire / hero lantern) for circular warm light pools. */
	public record PointLight(float x, float y, float z, float radius, float r, float g, float b) {
	}

	public final String id;
	public final String label;
	public final int sizeX;
	public final int sizeY;
	public final int sizeZ;
	private final BlockState[] blocks;

	public float playerX;
	public float playerY;
	public float playerZ;
	public float playerYawDeg;

	/** Fixed cinematic camera shot parameters (locked frustum — no user orbit dragging). */
	public float targetX;
	public float targetY;
	public float targetZ;
	public float camDistance = 10.5F;
	public float camBaseYawDeg = 0.0F;
	public float camBasePitchDeg = 12.0F;
	public float camFovDeg = 44.0F;

	/** Directional sun / moonlight vector (normalized in DioramaMesh) for cast shadows. */
	public float sunDirX = -0.52F;
	public float sunDirY = 0.50F;
	public float sunDirZ = -0.68F;

	/** Direct rim/moonlight tint (kept restrained so warm campfires &amp; lanterns pop cleanly). */
	public float sunR = 0.42F;
	public float sunG = 0.48F;
	public float sunB = 0.68F;

	/** Cool moody twilight hemisphere fill (deep indigo/teal). */
	public float skyFillR = 0.22F;
	public float skyFillG = 0.28F;
	public float skyFillB = 0.46F;

	/** Deep occluded shadow floor (skyLight=0, blockLight=0). */
	public float deepShadeR = 0.09F;
	public float deepShadeG = 0.12F;
	public float deepShadeB = 0.20F;

	/** Rich golden-amber block-light tint (campfires, lanterns, glowing windows, glow-berries). */
	public float blockLitR = 1.32F;
	public float blockLitG = 0.82F;
	public float blockLitB = 0.36F;

	/** Sky dome &amp; true 3D aerial-perspective distance fog palette (0xRRGGBB). */
	public int skyZenithRgb = 0x0B1328;
	public int skyMidRgb = 0x18294A;
	public int skyHorizonRgb = 0x2A3F66;
	public int fogRgb = 0x24385C;
	public int valleyMistRgb = 0x2A446B;

	/** Camera-distance aerial fog range (in blocks) + low-lying valley mist height. */
	public float fogStartDist = 15.5F;
	public float fogEndDist = 60.0F;
	public float valleyMistTopY = 7.2F;
	public float valleyMistStrength = 0.42F;

	public int grassTintRgb = 0x5E9E54;
	public int foliageTintRgb = 0x4A8644;
	public int waterTintRgb = 0x2E82B8;

	public boolean showMoon = true;
	public boolean showSun = false;
	public boolean showStars = true;
	public boolean showClouds = true;
	public boolean enclosedInterior = false;
	public boolean showSkylightBeam = false;
	public float beamX;
	public float beamTopY;
	public float beamBotY;
	public float beamZ;

	public ParticleMood particleMood = ParticleMood.CHERRY_PETALS;

	public final List<Emitter> emitters = new ArrayList<>();
	public final List<GlowHalo> halos = new ArrayList<>();
	public final List<PointLight> pointLights = new ArrayList<>();
	/** World-space {wx, wy, wz} undersides of visible CHERRY_LEAVES blocks for authentic petal drops. */
	public final List<float[]> petalAnchors = new ArrayList<>();

	public DioramaScene(final String id, final String label, final int sizeX, final int sizeY, final int sizeZ) {
		this.id = id;
		this.label = label;
		this.sizeX = sizeX;
		this.sizeY = sizeY;
		this.sizeZ = sizeZ;
		this.blocks = new BlockState[sizeX * sizeY * sizeZ];
		final BlockState air = Blocks.AIR.defaultBlockState();
		for (int i = 0; i < this.blocks.length; i++) {
			this.blocks[i] = air;
		}
	}

	public boolean inBounds(final int x, final int y, final int z) {
		return x >= 0 && x < sizeX && y >= 0 && y < sizeY && z >= 0 && z < sizeZ;
	}

	public int index(final int x, final int y, final int z) {
		return (y * sizeZ + z) * sizeX + x;
	}

	public BlockState get(final int x, final int y, final int z) {
		if (!inBounds(x, y, z)) {
			return Blocks.AIR.defaultBlockState();
		}
		return blocks[index(x, y, z)];
	}

	public void set(final int x, final int y, final int z, final BlockState state) {
		if (!inBounds(x, y, z)) {
			return;
		}
		blocks[index(x, y, z)] = state != null ? state : Blocks.AIR.defaultBlockState();
	}

	public float worldX(final float gx) {
		return gx - sizeX * 0.5F;
	}

	public float worldZ(final float gz) {
		return gz - sizeZ * 0.5F;
	}

	/** Computes fixed camera world X position. */
	public float cameraWorldX() {
		final float yawRad = (float) Math.toRadians(camBaseYawDeg);
		final float pitchRad = (float) Math.toRadians(camBasePitchDeg);
		return targetX + (float) (Math.sin(yawRad) * Math.cos(pitchRad)) * camDistance;
	}

	/** Computes fixed camera world Y position. */
	public float cameraWorldY() {
		final float pitchRad = (float) Math.toRadians(camBasePitchDeg);
		return targetY + (float) Math.sin(pitchRad) * camDistance;
	}

	/** Computes fixed camera world Z position. */
	public float cameraWorldZ() {
		final float yawRad = (float) Math.toRadians(camBaseYawDeg);
		final float pitchRad = (float) Math.toRadians(camBasePitchDeg);
		return targetZ + (float) (Math.cos(yawRad) * Math.cos(pitchRad)) * camDistance;
	}

	/**
	 * Post-processes all placed blocks so fences, walls, and snowy grass auto-connect just like
	 * a real Minecraft world, and repairs/removes any physically floating snow layers or lanterns!
	 */
	public void finalizeArchitecture() {
		// Pass 1: Remove any physically floating snow layers & guarantee lantern support flushness
		for (int y = 1; y < sizeY; y++) {
			for (int z = 0; z < sizeZ; z++) {
				for (int x = 0; x < sizeX; x++) {
					final BlockState st = get(x, y, z);
					if (st.isAir()) {
						continue;
					}
					if (st.getBlock() instanceof SnowLayerBlock) {
						final BlockState below = get(x, y - 1, z);
						if (!hasFlushTopSurface(below)) {
							set(x, y, z, Blocks.AIR.defaultBlockState());
							continue;
						}
						if (below.hasProperty(BlockStateProperties.SNOWY)) {
							set(x, y - 1, z, below.setValue(BlockStateProperties.SNOWY, true));
						}
					} else if (st.is(Blocks.SNOW_BLOCK)) {
						final BlockState below = get(x, y - 1, z);
						if (below.hasProperty(BlockStateProperties.SNOWY)) {
							set(x, y - 1, z, below.setValue(BlockStateProperties.SNOWY, true));
						}
					} else if (st.getBlock() instanceof LanternBlock) {
						final boolean hanging = st.hasProperty(LanternBlock.HANGING) && st.getValue(LanternBlock.HANGING);
						if (hanging) {
							final BlockState above = get(x, y + 1, z);
							if (above.isAir()) {
								set(x, y, z, Blocks.AIR.defaultBlockState());
							} else if (above.getBlock() instanceof SlabBlock
								&& above.getValue(SlabBlock.TYPE) == SlabType.TOP) {
								// Top slabs sit at y+1.5..y+2.0 which leaves a 0.5-block air gap above a hanging lantern!
								// Flip to BOTTOM (y+1.0..y+1.5) or DOUBLE if roofed so the chain touches flush at y+1.0.
								set(x, y + 1, z, above.setValue(SlabBlock.TYPE, SlabType.BOTTOM));
							}
						} else {
							final BlockState below = get(x, y - 1, z);
							if (below.isAir() || (below.getBlock() instanceof SlabBlock
								&& below.getValue(SlabBlock.TYPE) == SlabType.BOTTOM)) {
								set(x, y, z, Blocks.AIR.defaultBlockState());
							}
						}
					}
				}
			}
		}

		// Pass 2: Auto-connect Fences, Iron Bars / Panes, and Cobblestone/Stone Walls
		for (int y = 0; y < sizeY; y++) {
			for (int z = 0; z < sizeZ; z++) {
				for (int x = 0; x < sizeX; x++) {
					BlockState st = get(x, y, z);
					if (st.isAir()) {
						continue;
					}
					if (st.getBlock() instanceof FenceBlock) {
						st = st
							.setValue(CrossCollisionBlock.NORTH, canFenceConnect(get(x, y, z - 1)))
							.setValue(CrossCollisionBlock.SOUTH, canFenceConnect(get(x, y, z + 1)))
							.setValue(CrossCollisionBlock.WEST, canFenceConnect(get(x - 1, y, z)))
							.setValue(CrossCollisionBlock.EAST, canFenceConnect(get(x + 1, y, z)));
						set(x, y, z, st);
					} else if (st.getBlock() instanceof WallBlock) {
						final boolean n = canWallConnect(get(x, y, z - 1));
						final boolean s = canWallConnect(get(x, y, z + 1));
						final boolean w = canWallConnect(get(x - 1, y, z));
						final boolean e = canWallConnect(get(x + 1, y, z));
						final boolean straightNS = n && s && !w && !e;
						final boolean straightWE = w && e && !n && !s;
						final boolean hasAbove = !get(x, y + 1, z).isAir();
						final boolean up = hasAbove || !(straightNS || straightWE);
						st = st
							.setValue(WallBlock.UP, up)
							.setValue(WallBlock.NORTH, n ? WallSide.LOW : WallSide.NONE)
							.setValue(WallBlock.SOUTH, s ? WallSide.LOW : WallSide.NONE)
							.setValue(WallBlock.WEST, w ? WallSide.LOW : WallSide.NONE)
							.setValue(WallBlock.EAST, e ? WallSide.LOW : WallSide.NONE);
						set(x, y, z, st);
					}
				}
			}
		}
	}

	private static boolean hasFlushTopSurface(final BlockState st) {
		if (st.isAir() || st.is(Blocks.WATER) || st.getBlock() instanceof LanternBlock
			|| st.getBlock() instanceof FenceBlock || st.getBlock() instanceof WallBlock
			|| st.getBlock() instanceof SnowLayerBlock) {
			return false;
		}
		if (st.getBlock() instanceof SlabBlock) {
			final SlabType type = st.getValue(SlabBlock.TYPE);
			return type == SlabType.TOP || type == SlabType.DOUBLE;
		}
		return Block.isShapeFullBlock(st.getOcclusionShape()) || st.is(Blocks.CHERRY_LEAVES) || st.is(Blocks.SPRUCE_LEAVES);
	}

	private static boolean canFenceConnect(final BlockState neighbor) {
		if (neighbor.isAir()) {
			return false;
		}
		if (neighbor.getBlock() instanceof FenceBlock) {
			return true;
		}
		return neighbor.canOcclude() && Block.isShapeFullBlock(neighbor.getOcclusionShape());
	}

	private static boolean canWallConnect(final BlockState neighbor) {
		if (neighbor.isAir()) {
			return false;
		}
		if (neighbor.getBlock() instanceof WallBlock || neighbor.getBlock() instanceof FenceBlock) {
			return true;
		}
		return neighbor.canOcclude() && Block.isShapeFullBlock(neighbor.getOcclusionShape());
	}
}
