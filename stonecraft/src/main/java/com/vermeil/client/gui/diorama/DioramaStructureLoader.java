package com.vermeil.client.gui.diorama;

import com.vermeil.VermeilMod;
import com.vermeil.client.VermeilSettingsStore;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Loads standard Minecraft Structure Block {@code .nbt} files into a {@link DioramaScene}.
 *
 * <p>Checks {@code companion/scenes/<id>.nbt} on disk first (so users or builders can drop
 * custom in-game Structure Block exports directly into their Vermeil scenes folder), then
 * falls back to bundled jar structures at {@code /vermeil_structures/<id>.nbt}.
 */
public final class DioramaStructureLoader {
	private DioramaStructureLoader() {
	}

	/**
	 * Attempts to load a vanilla {@code .nbt} structure for {@code scene.id} and stamp it
	 * centered into {@code scene}. Returns {@code true} if a structure file was found and loaded.
	 */
	public static boolean tryLoadInto(final DioramaScene scene) {
		final CompoundTag root = readStructureTag(scene.id);
		if (root == null) {
			return false;
		}
		try {
			final ListTag sizeTag = root.getListOrEmpty("size");
			if (sizeTag.size() < 3) {
				return false;
			}
			final int structX = sizeTag.getIntOr(0, 0);
			final int structY = sizeTag.getIntOr(1, 0);
			final int structZ = sizeTag.getIntOr(2, 0);
			if (structX <= 0 || structY <= 0 || structZ <= 0) {
				return false;
			}

			final ListTag palTag = root.getListOrEmpty("palette");
			final BlockState[] palette = new BlockState[palTag.size()];
			for (int i = 0; i < palTag.size(); i++) {
				palette[i] = parsePaletteEntry(palTag.getCompoundOrEmpty(i));
			}

			final int offX = (scene.sizeX - structX) / 2;
			final int offY = Math.max(0, Math.min(scene.sizeY - structY, 2));
			final int offZ = (scene.sizeZ - structZ) / 2;

			final ListTag blocksTag = root.getListOrEmpty("blocks");
			for (int i = 0; i < blocksTag.size(); i++) {
				final CompoundTag b = blocksTag.getCompoundOrEmpty(i);
				final int palIdx = b.getIntOr("state", -1);
				if (palIdx < 0 || palIdx >= palette.length) {
					continue;
				}
				final BlockState st = palette[palIdx];
				if (st.isAir() || st.is(Blocks.STRUCTURE_VOID)) {
					continue;
				}
				final ListTag posTag = b.getListOrEmpty("pos");
				if (posTag.size() < 3) {
					continue;
				}
				final int gx = offX + posTag.getIntOr(0, 0);
				final int gy = offY + posTag.getIntOr(1, 0);
				final int gz = offZ + posTag.getIntOr(2, 0);
				scene.set(gx, gy, gz, st);

				if (st.getBlock() instanceof CampfireBlock
					&& st.hasProperty(CampfireBlock.LIT)
					&& st.getValue(CampfireBlock.LIT)) {
					scene.emitters.add(new DioramaScene.Emitter(
						scene.worldX(gx + 0.5F), gy + 0.55F, scene.worldZ(gz + 0.5F),
						false, st.is(Blocks.SOUL_CAMPFIRE)
					));
				}
			}

			// Snap player vertically onto the highest solid surface at (playerX, playerZ)
			final int pgx = Math.max(0, Math.min(scene.sizeX - 1, Math.round(scene.playerX + scene.sizeX * 0.5F)));
			final int pgz = Math.max(0, Math.min(scene.sizeZ - 1, Math.round(scene.playerZ + scene.sizeZ * 0.5F)));
			for (int y = scene.sizeY - 2; y >= 1; y--) {
				if (!scene.get(pgx, y, pgz).isAir() && scene.get(pgx, y + 1, pgz).isAir()) {
					scene.playerY = y + 1.0F;
					break;
				}
			}
			VermeilMod.LOGGER.info("Loaded vanilla structure .nbt for scene '{}' ({}x{}x{})", scene.id, structX, structY, structZ);
			return true;
		} catch (Exception e) {
			VermeilMod.LOGGER.warn("Failed to parse structure .nbt for scene '{}'", scene.id, e);
			return false;
		}
	}

	private static CompoundTag readStructureTag(final String id) {
		final Path userFile = VermeilSettingsStore.scenesDir().resolve(id + ".nbt");
		if (Files.isRegularFile(userFile)) {
			try {
				return NbtIo.readCompressed(userFile, NbtAccounter.unlimitedHeap());
			} catch (Exception e) {
				VermeilMod.LOGGER.warn("Failed reading user structure {}", userFile, e);
			}
		}
		try (InputStream in = DioramaStructureLoader.class.getResourceAsStream("/vermeil_structures/" + id + ".nbt")) {
			if (in != null) {
				return NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
			}
		} catch (Exception e) {
			VermeilMod.LOGGER.warn("Failed reading bundled structure '{}'", id, e);
		}
		return null;
	}

	private static BlockState parsePaletteEntry(final CompoundTag entry) {
		final String name = entry.getStringOr("Name", "minecraft:air");
		if ("minecraft:air".equals(name) || "minecraft:cave_air".equals(name)) {
			return Blocks.AIR.defaultBlockState();
		}
		final StringBuilder spec = new StringBuilder(name);
		final CompoundTag props = entry.getCompoundOrEmpty("Properties");
		if (!props.isEmpty()) {
			spec.append('[');
			boolean first = true;
			for (String key : props.keySet()) {
				final String val = props.getStringOr(key, "");
				if (!val.isEmpty()) {
					if (!first) {
						spec.append(',');
					}
					first = false;
					spec.append(key).append('=').append(val);
				}
			}
			spec.append(']');
		}
		try {
			return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, spec.toString(), false).blockState();
		} catch (Exception e) {
			try {
				return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, name, false).blockState();
			} catch (Exception ignored) {
				return Blocks.AIR.defaultBlockState();
			}
		}
	}
}
