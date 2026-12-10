package com.vermeil.client.gui;

import com.vermeil.client.VermeilSettingsStore;

/**
 * Dynamic 6-theme Obsidian Studio color token engine matching Vermeil Launcher's {@code themes.css}
 * 1-to-1 ({@code neon-aurora}, {@code inferno}, {@code stealth}, {@code deep-ocean}, {@code void},
 * {@code emerald}). Syncs live from both {@code companion/vermeil-settings.json} and parent
 * {@code config.json}.
 */
public final class VermeilTheme {
	public record Palette(
		int surfaceBase,
		int surfaceDrawer,
		int surfacePanel,
		int surfaceSunken,
		int surfaceRaised,
		int surfaceHud,
		int border,
		int borderStrong,
		int keyBg,
		int keyHover,
		int keyShelf,
		int textBright,
		int text,
		int textMuted,
		int textFaint,
		int accent,
		int accentShelf,
		int accentContrast
	) {
	}

	private static final Palette NEON_AURORA = new Palette(
		0xFF0D0D12, 0xEC111119, 0xE615151C, 0xE609090E, 0xF01C1C26, 0xCC11111A,
		0xFF282838, 0xFF3C3C52, 0xFF23232E, 0xFF2B2B38, 0xFF09090E,
		0xFFF3F3F8, 0xFFE2E2EC, 0xFF9898AA, 0xFF646476,
		0xFF8270F5, 0xFF4B3AC0, 0xFFFFFFFF
	);

	private static final Palette INFERNO = new Palette(
		0xFF110E0D, 0xEE161110, 0xE8191413, 0xE8090605, 0xF0221B19, 0xCC161110,
		0xFF362A25, 0xFF523E36, 0xFF29201D, 0xFF332824, 0xFF090605,
		0xFFF6F0EC, 0xFFE8DDD6, 0xFFAD9B92, 0xFF75655D,
		0xFFDC7848, 0xFF8E401C, 0xFF1A0D07
	);

	private static final Palette STEALTH = new Palette(
		0xFF0D0E10, 0xEE121418, 0xE814161A, 0xE807080A, 0xF01C1F24, 0xCC121418,
		0xFF2A2E36, 0xFF414754, 0xFF24282F, 0xFF2D323B, 0xFF07080A,
		0xFFF2F4F7, 0xFFE2E6EC, 0xFF9BA2AD, 0xFF666D78,
		0xFFCCD3DE, 0xFF6D7584, 0xFF0F1114
	);

	private static final Palette DEEP_OCEAN = new Palette(
		0xFF0A0E15, 0xEE0E141D, 0xE8111721, 0xE806090F, 0xF018202E, 0xCC0E141D,
		0xFF212E42, 0xFF344866, 0xFF1E2838, 0xFF263246, 0xFF06090F,
		0xFFEEF3FA, 0xFFD9E4F2, 0xFF90A0B9, 0xFF5C6C85,
		0xFF5595F2, 0xFF2556A2, 0xFF071324
	);

	private static final Palette VOID = new Palette(
		0xFF0F0C14, 0xEE15101C, 0xE817121E, 0xE808050C, 0xF020192A, 0xCC15101C,
		0xFF31263F, 0xFF4B3A61, 0xFF281F34, 0xFF322741, 0xFF08050C,
		0xFFF4EFFA, 0xFFE5DAF2, 0xFFA698B6, 0xFF70627F,
		0xFFBA74E3, 0xFF6E3392, 0xFF180A21
	);

	private static final Palette EMERALD = new Palette(
		0xFF0A100E, 0xEE0E1512, 0xE8111916, 0xE8060A08, 0xF018231F, 0xCC0E1512,
		0xFF20332C, 0xFF324F44, 0xFF1C2924, 0xFF24342E, 0xFF060A08,
		0xFFEEF6F3, 0xFFD8EBE4, 0xFF91A89F, 0xFF5C7269,
		0xFF35B080, 0xFF1B6C4C, 0xFF07150F
	);

	// Semantic constants shared across all themes
	public static final int DANGER = 0xFFE05656;
	public static final int DANGER_SHELF = 0xFF8F2929;
	public static final int SUCCESS = 0xFF34D399;

	private VermeilTheme() {
	}

	public static Palette paletteFor(final String themeId) {
		if (themeId == null) {
			return NEON_AURORA;
		}
		return switch (themeId) {
			case "emerald" -> EMERALD;
			case "inferno" -> INFERNO;
			case "stealth" -> STEALTH;
			case "deep-ocean" -> DEEP_OCEAN;
			case "void" -> VOID;
			default -> NEON_AURORA;
		};
	}

	public static Palette current() {
		return paletteFor(VermeilSettingsStore.getThemeId());
	}

	public static int surfaceBase() {
		return current().surfaceBase();
	}

	public static int surfaceDrawer() {
		return current().surfaceDrawer();
	}

	public static int surfacePanel() {
		return current().surfacePanel();
	}

	public static int surfaceSunken() {
		return current().surfaceSunken();
	}

	public static int surfaceRaised() {
		return current().surfaceRaised();
	}

	public static int surfaceHud() {
		return current().surfaceHud();
	}

	public static int border() {
		return current().border();
	}

	public static int borderStrong() {
		return current().borderStrong();
	}

	public static int keyBg() {
		return current().keyBg();
	}

	public static int keyHover() {
		return current().keyHover();
	}

	public static int keyShelf() {
		return current().keyShelf();
	}

	public static int textBright() {
		return current().textBright();
	}

	public static int text() {
		return current().text();
	}

	public static int textMuted() {
		return current().textMuted();
	}

	public static int textFaint() {
		return current().textFaint();
	}

	public static int accent() {
		return VermeilSettingsStore.getAccentColor();
	}

	public static int accentShelf() {
		return VermeilSettingsStore.getAccentShelfColor();
	}

	/** Accent with custom alpha (0..255). */
	public static int accentAlpha(final int alpha) {
		return ((alpha & 0xFF) << 24) | (accent() & 0x00FFFFFF);
	}

	/** Dark or light text color with optimal contrast against the active accent. */
	public static int accentContrast() {
		int c = accent();
		int r = (c >> 16) & 0xFF;
		int g = (c >> 8) & 0xFF;
		int b = c & 0xFF;
		int luma = (r * 299 + g * 587 + b * 114) / 1000;
		return luma > 152 ? current().accentContrast() : 0xFFFFFFFF;
	}

	/** Mix two ARGB colors linearly by t in [0, 1]. */
	public static int lerpColor(final int a, final int b, final float t) {
		float k = Math.max(0.0F, Math.min(1.0F, t));
		int aa = (a >>> 24) & 0xFF;
		int ar = (a >>> 16) & 0xFF;
		int ag = (a >>> 8) & 0xFF;
		int ab = a & 0xFF;
		int ba = (b >>> 24) & 0xFF;
		int br = (b >>> 16) & 0xFF;
		int bg = (b >>> 8) & 0xFF;
		int bb = b & 0xFF;
		int oa = Math.round(aa + (ba - aa) * k);
		int or = Math.round(ar + (br - ar) * k);
		int og = Math.round(ag + (bg - ag) * k);
		int ob = Math.round(ab + (bb - ab) * k);
		return (oa << 24) | (or << 16) | (og << 8) | ob;
	}
}
