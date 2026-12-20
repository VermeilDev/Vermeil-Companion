package com.vermeil.client.gui;

import com.vermeil.VermeilMod;
import com.vermeil.client.VermeilSettingsStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?}
//? if <=1.21.11 {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Lightweight Obsidian Studio corner pill shown on vanilla Title and Pause screens when custom
 * Vermeil Menus are disabled. Displays the active theme-synced Vermeil V logo and brand label
 * with quiet smoked-glass framing and zero visual heaviness.
 */
public class VermeilLogoButton extends AbstractButton {
	private static final Identifier LOGO_AURORA = logoId("neon_aurora");
	private static final Identifier LOGO_EMERALD = logoId("emerald");
	private static final Identifier LOGO_INFERNO = logoId("inferno");
	private static final Identifier LOGO_STEALTH = logoId("stealth");
	private static final Identifier LOGO_OCEAN = logoId("deep_ocean");
	private static final Identifier LOGO_VOID = logoId("void");

	private static final int ICON_SIZE = 12;
	private static final int TEX_SIZE = 64;
	public static final int PILL_HEIGHT = 20;

	private final Runnable action;

	public VermeilLogoButton(final int x, final int y, final Runnable action) {
		super(x, y, computeWidth(), PILL_HEIGHT, Component.literal("Vermeil"));
		this.action = action;
		this.setTooltip(Tooltip.create(Component.literal("Vermeil Settings (RShift)")));
	}

	private static Identifier logoId(final String name) {
		return Identifier.fromNamespaceAndPath(VermeilMod.MOD_ID, "textures/gui/logos/" + name + ".png");
	}

	private static Identifier activeThemeLogo() {
		final String theme = VermeilSettingsStore.getThemeId();
		if (theme == null) {
			return LOGO_AURORA;
		}
		return switch (theme) {
			case "emerald" -> LOGO_EMERALD;
			case "inferno" -> LOGO_INFERNO;
			case "stealth" -> LOGO_STEALTH;
			case "deep-ocean" -> LOGO_OCEAN;
			case "void" -> LOGO_VOID;
			default -> LOGO_AURORA;
		};
	}

	private static int computeWidth() {
		final Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.font == null) {
			return 64;
		}
		final Font font = mc.font;
		return 6 + ICON_SIZE + 5 + font.width("Vermeil") + 7;
	}

	@Override
	public void onPress(final InputWithModifiers input) {
		action.run();
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		this.defaultButtonNarrationText(output);
	}

	//? if >=26.4 {
	/*@Override
	protected void extractContents(final GuiGraphicsExtractor gfx) {
		final Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.font != null) {
			renderPill(new VermeilDraw(gfx, mc.font));
		}
	}
	*///?}
	//? if >=26.1 <=26.3 {
	@Override
	protected void extractContents(final GuiGraphicsExtractor gfx, final int mouseX, final int mouseY, final float delta) {
		final Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.font != null) {
			renderPill(new VermeilDraw(gfx, mc.font));
		}
	}
	//?}
	//? if <=1.21.11 {
	/*@Override
	protected void renderContents(final GuiGraphics gfx, final int mouseX, final int mouseY, final float delta) {
		final Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.font != null) {
			renderPill(new VermeilDraw(gfx, mc.font));
		}
	}
	*///?}

	private void renderPill(final VermeilDraw d) {
		final int x = this.getX();
		final int y = this.getY();
		final int w = this.getWidth();
		final int h = this.getHeight();
		final boolean hov = this.isHovered() || this.isFocused();

		// Whisper-light matte smoked-glass chip (calm rest, subtle lift on hover)
		final int bg = hov ? VermeilTheme.surfaceDrawer() : (0xA8000000 | (VermeilTheme.surfaceBase() & 0x00FFFFFF));
		final int border = hov ? VermeilTheme.borderStrong() : VermeilTheme.border();
		d.fill(x, y, x + w, y + h, bg);
		d.outline(x, y, x + w, y + h, border);
		if (hov) {
			d.fill(x + 1, y + 1, x + w - 1, y + 2, 0x16FFFFFF);
		}

		// Theme-synced Vermeil V emblem
		final int iconX = x + 6;
		final int iconY = y + (h - ICON_SIZE) / 2;
		d.blit(activeThemeLogo(), iconX, iconY, ICON_SIZE, ICON_SIZE, TEX_SIZE, TEX_SIZE, hov ? 0xFFFFFFFF : 0xDDE2E6EC);

		// Clean brand label (zero extra boxes or competing badges)
		final int labelX = iconX + ICON_SIZE + 5;
		final int textY = y + (h - d.lineHeight()) / 2 + 1;
		d.text("Vermeil", labelX, textY, hov ? VermeilTheme.textBright() : VermeilTheme.textMuted(), false);
	}
}
