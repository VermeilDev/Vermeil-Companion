package com.vermeil.client.gui;

import com.vermeil.client.VermeilSettingsStore;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;

/**
 * Clean, non-intrusive top-left Obsidian Studio telemetry pill (FPS, XYZ, Facing,
 * Biome, Day/Time). Caches formatted output between frames for zero-allocation in-game rendering
 * and automatically hides when F1 or F3 debug overlays are active.
 */
public final class VermeilHudOverlay {
	private static final Map<String, String> BIOME_NAME_CACHE = new HashMap<>(64);
	private static final StringBuilder SB = new StringBuilder(96);

	private static int lastMask = -1;
	private static int lastFps = Integer.MIN_VALUE;
	private static int lastBx = Integer.MIN_VALUE;
	private static int lastBy = Integer.MIN_VALUE;
	private static int lastBz = Integer.MIN_VALUE;
	private static String lastDir = "";
	private static long lastDay = Long.MIN_VALUE;
	private static int lastHour = -1;
	private static int lastMin = -1;
	private static String cachedBiome = "";
	private static String cachedText = "";
	private static int cachedTextW = 0;

	private VermeilHudOverlay() {
	}

	public static void render(final VermeilDraw d, final Minecraft mc) {
		if (mc == null || mc.player == null || mc.level == null) {
			return;
		}
		if (!VermeilSettingsStore.isHudEnabled()) {
			return;
		}
		//? if <26.2 {
		/*if (mc.options.hideGui) {
			return;
		}
		*///?}
		if (mc.getDebugOverlay() != null && mc.getDebugOverlay().showDebugScreen()) {
			return;
		}

		final boolean showFps = VermeilSettingsStore.isHudShowFps();
		final boolean showCoords = VermeilSettingsStore.isHudShowCoords();
		final boolean showFacing = VermeilSettingsStore.isHudShowFacing();
		final boolean showBiome = VermeilSettingsStore.isHudShowBiome();
		final boolean showTime = VermeilSettingsStore.isHudShowTime();
		final int mask = (showFps ? 1 : 0) | (showCoords ? 2 : 0) | (showFacing ? 4 : 0)
			| (showBiome ? 8 : 0) | (showTime ? 16 : 0);
		if (mask == 0) {
			return;
		}

		final int fps = showFps ? mc.getFps() : 0;
		final BlockPos pos = (showCoords || showBiome) ? mc.player.blockPosition() : BlockPos.ZERO;
		final int bx = pos.getX();
		final int by = pos.getY();
		final int bz = pos.getZ();
		final String dir = showFacing ? cardinal(mc.player.getYRot()) : "";

		long day = 0L;
		int hour = 0;
		int min = 0;
		if (showTime) {
			//? if >=26.1 {
			final long dayTime = mc.level.getOverworldClockTime();
			//?}
			//? if <=1.21.11 {
			/*final long dayTime = mc.level.getDayTime();
			*///?}
			day = dayTime / 24000L + 1L;
			final long ticksOfDay = (dayTime + 6000L) % 24000L;
			hour = (int) (ticksOfDay / 1000L);
			min = (int) ((ticksOfDay % 1000L) * 60L / 1000L);
		}

		final boolean posChanged = bx != lastBx || by != lastBy || bz != lastBz;
		if (showBiome && (posChanged || mask != lastMask)) {
			final Holder<Biome> holder = mc.level.getBiome(pos);
			cachedBiome = holder.unwrapKey()
				.map(k -> BIOME_NAME_CACHE.computeIfAbsent(k.identifier().getPath(), VermeilHudOverlay::formatBiome))
				.orElse("Unknown");
		}

		if (mask != lastMask || fps != lastFps || posChanged || !dir.equals(lastDir)
			|| day != lastDay || hour != lastHour || min != lastMin) {
			lastMask = mask;
			lastFps = fps;
			lastBx = bx;
			lastBy = by;
			lastBz = bz;
			lastDir = dir;
			lastDay = day;
			lastHour = hour;
			lastMin = min;

			SB.setLength(0);
			if (showFps) {
				SB.append(fps).append(" FPS");
			}
			if (showCoords) {
				if (!SB.isEmpty()) SB.append("  |  ");
				SB.append(bx).append(", ").append(by).append(", ").append(bz);
				if (showFacing) {
					SB.append(" (").append(dir).append(')');
				}
			} else if (showFacing) {
				if (!SB.isEmpty()) SB.append("  |  ");
				SB.append(dir);
			}
			if (showBiome) {
				if (!SB.isEmpty()) SB.append("  |  ");
				SB.append(cachedBiome);
			}
			if (showTime) {
				if (!SB.isEmpty()) SB.append("  |  ");
				SB.append("Day ").append(day).append(" · ");
				if (hour < 10) SB.append('0');
				SB.append(hour).append(':');
				if (min < 10) SB.append('0');
				SB.append(min);
			}
			cachedText = SB.toString();
			cachedTextW = d.textWidth(cachedText);
		}

		if (cachedText.isEmpty()) {
			return;
		}

		final int x = 10;
		final int y = 10;
		final int h = 20;
		final int w = cachedTextW + 18;

		d.fill(x, y, x + w, y + h, VermeilTheme.surfaceHud());
		d.outline(x, y, x + w, y + h, VermeilTheme.borderStrong());
		d.fill(x, y + 1, x + 2, y + h - 1, VermeilTheme.accent());
		d.text(cachedText, x + 10, y + (h - d.lineHeight()) / 2 + 1, VermeilTheme.textBright(), false);
	}

	private static String cardinal(final float yawDeg) {
		final float wrapped = ((yawDeg % 360.0F) + 360.0F) % 360.0F;
		if (wrapped >= 337.5F || wrapped < 22.5F) return "S";
		if (wrapped < 67.5F) return "SW";
		if (wrapped < 112.5F) return "W";
		if (wrapped < 157.5F) return "NW";
		if (wrapped < 202.5F) return "N";
		if (wrapped < 247.5F) return "NE";
		if (wrapped < 292.5F) return "E";
		return "SE";
	}

	private static String formatBiome(final String rawPath) {
		final StringBuilder sb = new StringBuilder(rawPath.length());
		boolean upper = true;
		for (int i = 0; i < rawPath.length(); i++) {
			final char c = rawPath.charAt(i);
			if (c == '_') {
				if (!sb.isEmpty()) {
					sb.append(' ');
				}
				upper = true;
			} else {
				sb.append(upper ? Character.toUpperCase(c) : c);
				upper = false;
			}
		}
		return sb.toString();
	}
}
