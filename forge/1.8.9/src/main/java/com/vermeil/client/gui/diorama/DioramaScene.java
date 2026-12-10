package com.vermeil.client.gui.diorama;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;

/**
 * Self-contained 3D voxel diorama volume for Minecraft 1.8.9 Title Screen rendering.
 * Uses strictly native 1.8.9 {@link IBlockState}s with zero custom/faked blocks.
 */
public final class DioramaScene {
	public static final class GlowHalo {
		public final float x, y, z, radius, alpha;
		public final int rgb;

		public GlowHalo(final float x, final float y, final float z, final float radius, final int rgb, final float alpha) {
			this.x = x; this.y = y; this.z = z; this.radius = radius; this.rgb = rgb; this.alpha = alpha;
		}
	}

	public static final class PointLight {
		public final float x, y, z, radius, r, g, b;

		public PointLight(final float x, final float y, final float z, final float radius, final float r, final float g, final float b) {
			this.x = x; this.y = y; this.z = z; this.radius = radius; this.r = r; this.g = g; this.b = b;
		}
	}

	public final String id;
	public final String displayName;
	public final int sizeX;
	public final int sizeY;
	public final int sizeZ;
	private final IBlockState[] grid;

	public float camBaseYawDeg = 0.0F;
	public float camBasePitchDeg = 8.0F;
	public float camDistance = 9.0F;
	public float camFovDeg = 46.0F;
	public float targetX = 0.0F;
	public float targetY = 3.2F;
	public float targetZ = 0.0F;

	public float playerX = 1.65F;
	public float playerY = 2.0F;
	public float playerZ = 0.35F;
	public float playerYawDeg = 20.0F;

	public int skyZenithRgb = 0x101730;
	public int skyMidRgb = 0x1C284C;
	public int skyHorizonRgb = 0x2F3F6E;
	public int fogRgb = 0x222D4E;
	public int valleyMistRgb = 0x2B3860;
	public float fogStartDist = 18.0F;
	public float fogEndDist = 52.0F;
	public float valleyMistTopY = 5.0F;
	public float valleyMistStrength = 0.45F;

	public boolean showStars = true;
	public boolean showMoon = true;
	public boolean showClouds = true;
	public boolean showSkylightBeam = false;
	public float skylightX = 0.0F;
	public float skylightY = 12.0F;
	public float skylightZ = -8.0F;

	public float sunDirX = -0.35F;
	public float sunDirY = 0.72F;
	public float sunDirZ = -0.58F;
	public float sunR = 0.28F, sunG = 0.34F, sunB = 0.56F;
	public float skyFillR = 0.36F, skyFillG = 0.44F, skyFillB = 0.68F;
	public float deepShadeR = 0.14F, deepShadeG = 0.17F, deepShadeB = 0.28F;
	public float blockLitR = 1.15F, blockLitG = 0.76F, blockLitB = 0.36F;

	public int grassTintRgb = 0x6AA84F;
	public int foliageTintRgb = 0x568A45;
	public int waterTintRgb = 0x3669A8;

	public String particleKind = "firefly";
	public float fireX = 0.5F;
	public float fireY = 5.4F;
	public float fireZ = 0.5F;

	public final List<GlowHalo> halos = new ArrayList<GlowHalo>();
	public final List<PointLight> pointLights = new ArrayList<PointLight>();

	public DioramaScene(final String id, final String displayName, final int sizeX, final int sizeY, final int sizeZ) {
		this.id = id;
		this.displayName = displayName;
		this.sizeX = sizeX;
		this.sizeY = sizeY;
		this.sizeZ = sizeZ;
		this.grid = new IBlockState[sizeX * sizeY * sizeZ];
		IBlockState air = Blocks.air.getDefaultState();
		for (int i = 0; i < this.grid.length; i++) {
			this.grid[i] = air;
		}
	}

	public boolean inBounds(final int x, final int y, final int z) {
		return x >= 0 && x < sizeX && y >= 0 && y < sizeY && z >= 0 && z < sizeZ;
	}

	public int index(final int x, final int y, final int z) {
		return (y * sizeZ + z) * sizeX + x;
	}

	public IBlockState get(final int x, final int y, final int z) {
		if (!inBounds(x, y, z)) {
			return Blocks.air.getDefaultState();
		}
		return grid[index(x, y, z)];
	}

	public void set(final int x, final int y, final int z, final IBlockState state) {
		if (inBounds(x, y, z) && state != null) {
			grid[index(x, y, z)] = state;
		}
	}

	public void set(final int x, final int y, final int z, final Block block) {
		set(x, y, z, block.getDefaultState());
	}

	public void setFirePit(final int gx, final int groundY, final int gz) {
		set(gx, groundY, gz, Blocks.netherrack);
		set(gx, groundY + 1, gz, Blocks.fire);
		fireX = worldX(gx) + 0.5F;
		fireY = groundY + 1.35F;
		fireZ = worldZ(gz) + 0.5F;
	}

	public float worldX(final int gx) { return gx - sizeX * 0.5F; }
	public float worldZ(final int gz) { return gz - sizeZ * 0.5F; }

	public float cameraWorldX() {
		float yawRad = (float) Math.toRadians(camBaseYawDeg);
		float pitchRad = (float) Math.toRadians(camBasePitchDeg);
		return targetX + (float) (Math.sin(yawRad) * Math.cos(pitchRad)) * camDistance;
	}

	public float cameraWorldY() {
		float pitchRad = (float) Math.toRadians(camBasePitchDeg);
		return targetY + (float) Math.sin(pitchRad) * camDistance;
	}

	public float cameraWorldZ() {
		float yawRad = (float) Math.toRadians(camBaseYawDeg);
		float pitchRad = (float) Math.toRadians(camBasePitchDeg);
		return targetZ + (float) (Math.cos(yawRad) * Math.cos(pitchRad)) * camDistance;
	}

	/** Removes any floating plants/snow that lack solid ground underneath. */
	public void finalizeArchitecture() {
		IBlockState air = Blocks.air.getDefaultState();
		for (int y = 1; y < sizeY; y++) {
			for (int z = 0; z < sizeZ; z++) {
				for (int x = 0; x < sizeX; x++) {
					IBlockState st = get(x, y, z);
					Block b = st.getBlock();
					if (b instanceof BlockBush || b instanceof BlockSnow) {
						Block below = get(x, y - 1, z).getBlock();
						if (below == Blocks.air || below == Blocks.water || below instanceof BlockBush || below instanceof BlockLeaves) {
							set(x, y, z, air);
						}
					}
				}
			}
		}
	}
}
