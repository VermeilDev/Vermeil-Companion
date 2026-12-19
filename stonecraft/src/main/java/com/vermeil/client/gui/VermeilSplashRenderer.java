package com.vermeil.client.gui;

import com.vermeil.VermeilMod;
import com.vermeil.client.VermeilSettingsStore;
import java.util.Locale;
import net.minecraft.SharedConstants;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?}
//? if >=26.4 {
/*import net.minecraft.client.gui.GuiPipeline;
*///?}
//? if <=1.21.11 {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}
import net.minecraft.client.gui.screens.LoadingOverlay;
//? if <=26.3 {
import net.minecraft.client.renderer.RenderPipelines;
//?}

/**
 * Renders Vermeil's matte dark-mode boot &amp; resource-reload splash overlay while preserving
 * Minecraft's official Mojang Studios brand logo ({@link LoadingOverlay#MOJANG_STUDIOS_LOGO_LOCATION}).
 *
 * <p>Metadata typography and progress chrome are drawn with pure integer-aligned quads (zero
 * {@code FontManager} atlas dependency), guaranteeing razor-sharp visuals from frame 0 before
 * resource packs or font sheets finish initializing.
 */
public final class VermeilSplashRenderer {
	private static final int WHITE = 0x00FFFFFF;

	//? if fabric {
	private static final String LOADER_NAME = "FABRIC";
	//?}
	//? if neoforge {
	/*private static final String LOADER_NAME = "NEOFORGE";
	*///?}

	private VermeilSplashRenderer() {
	}

	/** Active dark background RGB (0x00RRGGBB) aligned to Vermeil's active theme surface. */
	public static int backgroundRgb() {
		return VermeilTheme.surfaceBase() & 0x00FFFFFF;
	}

	public static int withAlpha(final int rgb, final float alpha) {
		final int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
		return (a << 24) | (rgb & 0x00FFFFFF);
	}

	//? if >=26.1 {
	public static void render(
		final GuiGraphicsExtractor gfx,
		final int width,
		final int height,
		final float progress,
		final float contentAlpha,
		final float barAlpha,
		final boolean isReload
	) {
		renderContent(
			gfx::fill,
			(cx, logoTop, halfW, logoH, tint) -> {
				//? if >=26.4 {
				/*gfx.blit(
					GuiPipeline.MOJANG_LOGO,
					LoadingOverlay.MOJANG_STUDIOS_LOGO_LOCATION,
					cx - halfW, logoTop, -0.0625F, 0.0F, halfW, logoH, 120, 60, 120, 120, tint
				);
				gfx.blit(
					GuiPipeline.MOJANG_LOGO,
					LoadingOverlay.MOJANG_STUDIOS_LOGO_LOCATION,
					cx, logoTop, 0.0625F, 60.0F, halfW, logoH, 120, 60, 120, 120, tint
				);
				*///?}
				//? if <=26.3 {
				gfx.blit(
					RenderPipelines.MOJANG_LOGO,
					LoadingOverlay.MOJANG_STUDIOS_LOGO_LOCATION,
					cx - halfW, logoTop, -0.0625F, 0.0F, halfW, logoH, 120, 60, 120, 120, tint
				);
				gfx.blit(
					RenderPipelines.MOJANG_LOGO,
					LoadingOverlay.MOJANG_STUDIOS_LOGO_LOCATION,
					cx, logoTop, 0.0625F, 60.0F, halfW, logoH, 120, 60, 120, 120, tint
				);
				//?}
			},
			width, height, progress, contentAlpha, barAlpha, isReload
		);
	}
	//?}

	//? if <=1.21.11 {
	/*public static void render(
		final GuiGraphics gfx,
		final int width,
		final int height,
		final float progress,
		final float contentAlpha,
		final float barAlpha,
		final boolean isReload
	) {
		renderContent(
			gfx::fill,
			(cx, logoTop, halfW, logoH, tint) -> {
				gfx.blit(
					RenderPipelines.MOJANG_LOGO,
					LoadingOverlay.MOJANG_STUDIOS_LOGO_LOCATION,
					cx - halfW, logoTop, -0.0625F, 0.0F, halfW, logoH, 120, 60, 120, 120, tint
				);
				gfx.blit(
					RenderPipelines.MOJANG_LOGO,
					LoadingOverlay.MOJANG_STUDIOS_LOGO_LOCATION,
					cx, logoTop, 0.0625F, 60.0F, halfW, logoH, 120, 60, 120, 120, tint
				);
			},
			width, height, progress, contentAlpha, barAlpha, isReload
		);
	}
	*///?}

	@FunctionalInterface
	private interface RectFiller {
		void fill(int x0, int y0, int x1, int y1, int color);
	}

	@FunctionalInterface
	private interface LogoBlitter {
		void blit(int cx, int logoTop, int halfW, int logoH, int tint);
	}

	private static void renderContent(
		final RectFiller filler,
		final LogoBlitter logoBlitter,
		final int width,
		final int height,
		final float progress,
		final float contentAlpha,
		final float barAlpha,
		final boolean isReload
	) {
		if (contentAlpha <= 0.01F) {
			return;
		}

		final float p = Math.max(0.0F, Math.min(1.0F, progress));
		final int cx = width / 2;
		final int cy = height / 2;
		final int bgRgb = backgroundRgb();
		final boolean compact = width < 320 || height < 200;

		// 1. Official Mojang Studios logo (4:1 aspect ratio, vanilla texture)
		final double logoHFloat = Math.min((double) width * 0.72D, (double) height) * 0.19D;
		final int logoH = Math.max(24, (int) Math.round(logoHFloat));
		final int logoW = (int) Math.round(logoHFloat * 4.0D);
		final int halfW = logoW / 2;

		final int subGap = compact ? 3 : 5;
		final int barGap = compact ? 12 : 16;
		final int barH = compact ? 8 : 9;
		final int stageGap = compact ? 7 : 9;
		final int belowLogoH = subGap + 7 + barGap + barH + stageGap + 7;
		final int logoTop = Math.max(12, cy - (logoH + belowLogoH) / 2);

		logoBlitter.blit(cx, logoTop, halfW, logoH, withAlpha(WHITE, contentAlpha));

		// 2. Subtitle: "JAVA EDITION <mc> · <loader> · VERMEIL COMPANION"
		final String mcVer = safeMcVersion();
		final String subtitle = "JAVA EDITION " + mcVer + " · " + LOADER_NAME + " · VERMEIL COMPANION";
		final int subScale = 1;
		final int subTracking = compact ? 1 : 2;
		final int subW = measureText(subtitle, subScale, subTracking);
		final String fittedSub = subW <= width - 24
			? subtitle
			: ("JAVA " + mcVer + " · " + LOADER_NAME + " · VERMEIL");
		final int fittedSubW = measureText(fittedSub, subScale, subTracking);
		final int subY = logoTop + logoH + subGap;
		drawText(filler, fittedSub, cx - fittedSubW / 2, subY, subScale, subTracking, withAlpha(WHITE, contentAlpha * 0.56F));

		// 3. Crisp white-bordered rectangular progress bar + dynamic stage caption
		if (barAlpha > 0.01F) {
			final float effectiveBarAlpha = barAlpha * contentAlpha;
			final int barW = Math.min(280, Math.max(150, Math.min(width - 64, (int) Math.round(logoW * 0.78D))));
			final int barX0 = cx - barW / 2;
			final int barY0 = subY + 7 + barGap;
			final int barX1 = barX0 + barW;
			final int barY1 = barY0 + barH;

			final int borderColor = withAlpha(WHITE, effectiveBarAlpha * 0.88F);
			final int trackColor = withAlpha(bgRgb, effectiveBarAlpha);
			final int fillColor = withAlpha(WHITE, effectiveBarAlpha);

			// Inner dark well + crisp 1px white outline
			filler.fill(barX0 + 1, barY0 + 1, barX1 - 1, barY1 - 1, trackColor);
			drawOutline(filler, barX0, barY0, barX1, barY1, borderColor);

			// Solid inner fill bar with 2px breathing room inside the border
			final int innerPad = 2;
			final int maxFillW = Math.max(0, (barW - innerPad * 2));
			final int fillW = Math.round(maxFillW * p);
			if (fillW > 0) {
				filler.fill(
					barX0 + innerPad,
					barY0 + innerPad,
					barX0 + innerPad + fillW,
					barY1 - innerPad,
					fillColor
				);
			}

			// 4. Stage caption centered cleanly beneath the bar
			final String stage = stageText(p, mcVer, isReload);
			final int stageW = measureText(stage, 1, 1);
			final int stageY = barY1 + stageGap;
			drawText(filler, stage, cx - stageW / 2, stageY, 1, 1, withAlpha(WHITE, effectiveBarAlpha * 0.46F));
		}
	}

	private static void drawOutline(
		final RectFiller filler,
		final int x0,
		final int y0,
		final int x1,
		final int y1,
		final int color
	) {
		filler.fill(x0, y0, x1, y0 + 1, color);
		filler.fill(x0, y1 - 1, x1, y1, color);
		filler.fill(x0, y0 + 1, x0 + 1, y1 - 1, color);
		filler.fill(x1 - 1, y0 + 1, x1, y1 - 1, color);
	}

	private static String safeMcVersion() {
		try {
			final String name = SharedConstants.getCurrentVersion().name();
			return name != null && !name.isBlank() ? name.toUpperCase(Locale.ROOT) : "JAVA";
		} catch (Throwable ignored) {
			return "JAVA";
		}
	}

	private static String stageText(final float progress, final String mcVer, final boolean isReload) {
		if (isReload) {
			if (progress < 0.55F) {
				return "RELOADING RESOURCE PACKS...";
			}
			if (progress < 0.92F) {
				return "FINALIZING RESOURCES...";
			}
			return "READY";
		}
		if (progress < 0.42F) {
			return "INITIALIZING " + LOADER_NAME + " " + mcVer + "...";
		}
		if (progress < 0.84F) {
			return "LOADING VERMEIL COMPANION V" + VermeilMod.version().toUpperCase(Locale.ROOT) + "...";
		}
		if (VermeilSettingsStore.isCustomTitleScreenEnabled()) {
			final String sceneId = VermeilSettingsStore.getTitleScene();
			if (SceneBackdrop.isDioramaActive(sceneId)) {
				for (String[] entry : SceneBackdrop.sceneList()) {
					if (entry[0].equals(sceneId)) {
						return "READY - ENTERING " + entry[1].toUpperCase(Locale.ROOT);
					}
				}
			}
		}
		return "READY";
	}

	// ─── Procedural 5x7 Geometric Monospace Pixel Font (Frame-0 Safe) ──────

	private static int measureText(final String s, final int scale, final int tracking) {
		if (s == null || s.isEmpty()) {
			return 0;
		}
		int total = 0;
		for (int i = 0; i < s.length(); i++) {
			total += glyphWidth(s.charAt(i)) * scale;
			if (i + 1 < s.length()) {
				total += tracking;
			}
		}
		return total;
	}

	private static void drawText(
		final RectFiller filler,
		final String s,
		final int startX,
		final int startY,
		final int scale,
		final int tracking,
		final int color
	) {
		if (s == null || s.isEmpty() || ((color >>> 24) & 0xFF) == 0) {
			return;
		}
		int cx = startX;
		for (int i = 0; i < s.length(); i++) {
			final char ch = Character.toUpperCase(s.charAt(i));
			final byte[] rows = glyphRows(ch);
			final int gw = glyphWidth(ch);
			if (rows != null) {
				for (int ry = 0; ry < 7; ry++) {
					final int bits = rows[ry] & 0xFF;
					if (bits == 0) {
						continue;
					}
					final int py0 = startY + ry * scale;
					int runStart = -1;
					for (int rx = 0; rx <= gw; rx++) {
						final boolean on = rx < gw && ((bits >> (gw - 1 - rx)) & 1) != 0;
						if (on && runStart < 0) {
							runStart = rx;
						} else if (!on && runStart >= 0) {
							filler.fill(
								cx + runStart * scale,
								py0,
								cx + rx * scale,
								py0 + scale,
								color
							);
							runStart = -1;
						}
					}
				}
			}
			cx += gw * scale + tracking;
		}
	}

	private static int glyphWidth(final char ch) {
		return switch (Character.toUpperCase(ch)) {
			case ' ' -> 3;
			case '.', '·', 'I' -> 3;
			case '-' -> 4;
			default -> 5;
		};
	}

	private static byte[] glyphRows(final char ch) {
		return switch (ch) {
			case 'A' -> new byte[] {0x0E, 0x11, 0x11, 0x1F, 0x11, 0x11, 0x11};
			case 'B' -> new byte[] {0x1E, 0x11, 0x11, 0x1E, 0x11, 0x11, 0x1E};
			case 'C' -> new byte[] {0x0E, 0x11, 0x10, 0x10, 0x10, 0x11, 0x0E};
			case 'D' -> new byte[] {0x1E, 0x11, 0x11, 0x11, 0x11, 0x11, 0x1E};
			case 'E' -> new byte[] {0x1F, 0x10, 0x10, 0x1E, 0x10, 0x10, 0x1F};
			case 'F' -> new byte[] {0x1F, 0x10, 0x10, 0x1E, 0x10, 0x10, 0x10};
			case 'G' -> new byte[] {0x0E, 0x11, 0x10, 0x17, 0x11, 0x11, 0x0F};
			case 'H' -> new byte[] {0x11, 0x11, 0x11, 0x1F, 0x11, 0x11, 0x11};
			case 'I' -> new byte[] {0x07, 0x02, 0x02, 0x02, 0x02, 0x02, 0x07};
			case 'J' -> new byte[] {0x07, 0x02, 0x02, 0x02, 0x12, 0x12, 0x0C};
			case 'K' -> new byte[] {0x11, 0x12, 0x14, 0x18, 0x14, 0x12, 0x11};
			case 'L' -> new byte[] {0x10, 0x10, 0x10, 0x10, 0x10, 0x10, 0x1F};
			case 'M' -> new byte[] {0x11, 0x1B, 0x15, 0x15, 0x11, 0x11, 0x11};
			case 'N' -> new byte[] {0x11, 0x19, 0x15, 0x13, 0x11, 0x11, 0x11};
			case 'O' -> new byte[] {0x0E, 0x11, 0x11, 0x11, 0x11, 0x11, 0x0E};
			case 'P' -> new byte[] {0x1E, 0x11, 0x11, 0x1E, 0x10, 0x10, 0x10};
			case 'Q' -> new byte[] {0x0E, 0x11, 0x11, 0x11, 0x15, 0x12, 0x0D};
			case 'R' -> new byte[] {0x1E, 0x11, 0x11, 0x1E, 0x14, 0x12, 0x11};
			case 'S' -> new byte[] {0x0F, 0x10, 0x10, 0x0E, 0x01, 0x01, 0x1E};
			case 'T' -> new byte[] {0x1F, 0x04, 0x04, 0x04, 0x04, 0x04, 0x04};
			case 'U' -> new byte[] {0x11, 0x11, 0x11, 0x11, 0x11, 0x11, 0x0E};
			case 'V' -> new byte[] {0x11, 0x11, 0x11, 0x11, 0x11, 0x0A, 0x04};
			case 'W' -> new byte[] {0x11, 0x11, 0x11, 0x15, 0x15, 0x1B, 0x11};
			case 'X' -> new byte[] {0x11, 0x11, 0x0A, 0x04, 0x0A, 0x11, 0x11};
			case 'Y' -> new byte[] {0x11, 0x11, 0x0A, 0x04, 0x04, 0x04, 0x04};
			case 'Z' -> new byte[] {0x1F, 0x01, 0x02, 0x04, 0x08, 0x10, 0x1F};
			case '0' -> new byte[] {0x0E, 0x11, 0x13, 0x15, 0x19, 0x11, 0x0E};
			case '1' -> new byte[] {0x04, 0x0C, 0x04, 0x04, 0x04, 0x04, 0x0E};
			case '2' -> new byte[] {0x0E, 0x11, 0x01, 0x06, 0x08, 0x10, 0x1F};
			case '3' -> new byte[] {0x1E, 0x01, 0x01, 0x0E, 0x01, 0x01, 0x1E};
			case '4' -> new byte[] {0x02, 0x06, 0x0A, 0x12, 0x1F, 0x02, 0x02};
			case '5' -> new byte[] {0x1F, 0x10, 0x1E, 0x01, 0x01, 0x11, 0x0E};
			case '6' -> new byte[] {0x0E, 0x10, 0x1E, 0x11, 0x11, 0x11, 0x0E};
			case '7' -> new byte[] {0x1F, 0x01, 0x02, 0x04, 0x08, 0x08, 0x08};
			case '8' -> new byte[] {0x0E, 0x11, 0x11, 0x0E, 0x11, 0x11, 0x0E};
			case '9' -> new byte[] {0x0E, 0x11, 0x11, 0x0F, 0x01, 0x02, 0x0C};
			case '.' -> new byte[] {0x00, 0x00, 0x00, 0x00, 0x00, 0x02, 0x02};
			case '·' -> new byte[] {0x00, 0x00, 0x00, 0x02, 0x00, 0x00, 0x00};
			case '-' -> new byte[] {0x00, 0x00, 0x00, 0x0F, 0x00, 0x00, 0x00};
			case '&' -> new byte[] {0x0C, 0x12, 0x14, 0x08, 0x15, 0x12, 0x0D};
			case '+' -> new byte[] {0x00, 0x04, 0x04, 0x1F, 0x04, 0x04, 0x00};
			case '_' -> new byte[] {0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x1F};
			case '/' -> new byte[] {0x01, 0x02, 0x02, 0x04, 0x08, 0x08, 0x10};
			default -> null;
		};
	}
}
