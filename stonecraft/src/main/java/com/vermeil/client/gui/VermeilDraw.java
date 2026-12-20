package com.vermeil.client.gui;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
//? if >=26.4 {
/*import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
*///?}
//? if >=26.1 <=26.3 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
//?}
//? if <=1.21.11 {
/*import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
*///?}
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

/**
 * Thin version-safe drawing facade over {@code GuiGraphicsExtractor} (26.1+) and
 * {@code GuiGraphics} (1.21.11) for Vermeil's Obsidian Studio UI.
 */
public final class VermeilDraw {
	//? if >=26.1 {
	private final GuiGraphicsExtractor gfx;
	//?}
	//? if <=1.21.11 {
	/*private final GuiGraphics gfx;
	*///?}
	private final Font font;

	//? if >=26.1 {
	public VermeilDraw(final GuiGraphicsExtractor gfx, final Font font) {
		this.gfx = gfx;
		this.font = font;
	}

	public GuiGraphicsExtractor raw() {
		return gfx;
	}
	//?}

	//? if <=1.21.11 {
	/*public VermeilDraw(final GuiGraphics gfx, final Font font) {
		this.gfx = gfx;
		this.font = font;
	}

	public GuiGraphics raw() {
		return gfx;
	}
	*///?}

	public Font font() {
		return font;
	}

	public void fill(final int x0, final int y0, final int x1, final int y1, final int color) {
		gfx.fill(x0, y0, x1, y1, color);
	}

	public void fillGradient(final int x0, final int y0, final int x1, final int y1, final int top, final int bottom) {
		gfx.fillGradient(x0, y0, x1, y1, top, bottom);
	}

	public void outline(final int x0, final int y0, final int x1, final int y1, final int color) {
		if (x1 <= x0 || y1 <= y0) {
			return;
		}
		gfx.fill(x0, y0, x1, y0 + 1, color);
		if (y1 - y0 > 1) {
			gfx.fill(x0, y1 - 1, x1, y1, color);
		}
		if (y1 - y0 > 2) {
			gfx.fill(x0, y0 + 1, x0 + 1, y1 - 1, color);
			if (x1 - x0 > 1) {
				gfx.fill(x1 - 1, y0 + 1, x1, y1 - 1, color);
			}
		}
	}

	/** Draw an Obsidian Studio hardware card with 1px frame and subtle top rim highlight. */
	public void panel(final int x0, final int y0, final int x1, final int y1, final int bg, final int border) {
		fill(x0, y0, x1, y1, bg);
		outline(x0, y0, x1, y1, border);
		fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, 0x10FFFFFF);
	}

	/**
	 * Open typographic navigation row — zero heavy button box blocking the 3D scene!
	 * Features a clean 3px accent bar + subtle horizontal glow wash on hover/primary and crisp drop-shadowed text.
	 */
	public void openNavItem(
		final int x,
		final int y,
		final int w,
		final int h,
		final String label,
		final boolean primary,
		final boolean hovered
	) {
		if (hovered) {
			fill(x, y + 1, x + w, y + h - 1, VermeilTheme.accentAlpha(34));
			fill(x, y + 1, x + 3, y + h - 1, VermeilTheme.accent());
		} else if (primary) {
			fill(x, y + 3, x + 2, y + h - 3, VermeilTheme.accent());
		}

		final float scale = primary ? 1.45F : 1.12F;
		final int textX = x + (hovered ? 12 : (primary ? 9 : 8));
		final int glyphH = Math.round(font.lineHeight * scale);
		final int textY = y + (h - glyphH) / 2 + 1;
		final int color = hovered
			? 0xFFFFFFFF
			: (primary ? VermeilTheme.textBright() : 0xFFD0D7E8);
		scaledText(label, textX, textY, color, scale, true);
	}

	/** Compact keycap badge for [RShift] or [Tab] hotkey prompt pills. */
	public int keycapHint(final int x, final int y, final String actionLabel, final String keyText, final boolean hovered) {
		final int actW = textWidth(actionLabel);
		text(actionLabel, x, y + 3, hovered ? VermeilTheme.textBright() : 0xBBCDD4E6, true);
		final int kx = x + actW + 5;
		final int kw = textWidth(keyText) + 8;
		final int kh = 14;
		fill(kx, y, kx + kw, y + kh, hovered ? VermeilTheme.accent() : VermeilTheme.surfacePanel());
		outline(kx, y, kx + kw, y + kh, hovered ? VermeilTheme.accent() : VermeilTheme.borderStrong());
		text(keyText, kx + 4, y + 3, hovered ? VermeilTheme.accentContrast() : VermeilTheme.textBright(), false);
		return (kx + kw) - x;
	}

	/** Draw a tactile 3D mechanical button with 2px/1px bottom shelf. */
	public void tactileButton(
		final int x,
		final int y,
		final int w,
		final int h,
		final String label,
		final boolean primary,
		final boolean hovered,
		final boolean enabled
	) {
		int shelf = primary ? VermeilTheme.accentShelf() : VermeilTheme.keyShelf();
		int bg = primary
			? (hovered ? VermeilTheme.lerpColor(VermeilTheme.accent(), 0xFFFFFFFF, 0.12F) : VermeilTheme.accent())
			: (hovered ? VermeilTheme.keyHover() : VermeilTheme.keyBg());
		int border = primary
			? VermeilTheme.lerpColor(VermeilTheme.accent(), 0xFFFFFFFF, 0.25F)
			: (hovered ? VermeilTheme.borderStrong() : VermeilTheme.border());
		int fg = primary ? VermeilTheme.accentContrast() : (hovered ? VermeilTheme.textBright() : VermeilTheme.text());

		if (!enabled) {
			bg = VermeilTheme.surfaceSunken();
			border = VermeilTheme.border();
			fg = VermeilTheme.textFaint();
		}

		int lift = (enabled && hovered) ? 1 : 0;
		int shelfH = enabled ? (hovered ? 1 : 2) : 0;
		int by = y + lift;
		int bh = h - 2;

		if (shelfH > 0) {
			fill(x, by + bh, x + w, by + bh + shelfH, shelf);
		}
		fill(x, by, x + w, by + bh, bg);
		outline(x, by, x + w, by + bh, border);
		if (enabled) {
			fill(x + 1, by + 1, x + w - 1, by + 2, primary ? 0x44FFFFFF : 0x18FFFFFF);
		}
		int tw = textWidth(label);
		text(label, x + (w - tw) / 2, by + (bh - font.lineHeight) / 2 + 1, fg, false);
	}

	/** Draw a clean tactile toggle switch with physical knob. */
	public void toggleSwitch(final int x, final int y, final int w, final int h, final boolean on, final boolean hovered) {
		int trackBg = on
			? VermeilTheme.accentAlpha(hovered ? 92 : 68)
			: (hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfaceSunken());
		int trackBorder = on
			? VermeilTheme.accent()
			: (hovered ? VermeilTheme.borderStrong() : VermeilTheme.border());
		fill(x, y, x + w, y + h, trackBg);
		outline(x, y, x + w, y + h, trackBorder);

		int pad = 2;
		int knobW = h - pad * 2;
		int knobH = h - pad * 2;
		int knobX = on ? (x + w - pad - knobW) : (x + pad);
		int knobY = y + pad;
		int knobColor = on ? VermeilTheme.accent() : (hovered ? 0xFFB6B6C8 : 0xFF7B7B92);
		int knobShelf = on ? VermeilTheme.accentShelf() : 0xFF0A0A10;

		fill(knobX, knobY + knobH - 1, knobX + knobW, knobY + knobH, knobShelf);
		fill(knobX, knobY, knobX + knobW, knobY + knobH - 1, knobColor);
	}

	/** Draw a clean horizontal slider with accent fill and mechanical thumb. */
	public void slider(final int x, final int y, final int w, final int h, final float fraction, final boolean hovered, final boolean dragging) {
		float f = Math.max(0.0F, Math.min(1.0F, fraction));
		int trackY = y + (h - 4) / 2;
		int fillW = Math.round(w * f);

		fill(x, trackY, x + w, trackY + 4, VermeilTheme.surfaceSunken());
		outline(x, trackY, x + w, trackY + 4, VermeilTheme.border());
		if (fillW > 0) {
			fill(x, trackY, x + fillW, trackY + 4, VermeilTheme.accent());
		}

		int thumbW = 8;
		int thumbH = 12;
		int thumbX = Math.max(x, Math.min(x + w - thumbW, x + fillW - thumbW / 2));
		int thumbY = y + (h - thumbH) / 2;
		int thumbColor = (hovered || dragging)
			? VermeilTheme.lerpColor(VermeilTheme.accent(), 0xFFFFFFFF, 0.18F)
			: VermeilTheme.accent();

		fill(thumbX, thumbY + thumbH - 2, thumbX + thumbW, thumbY + thumbH, VermeilTheme.accentShelf());
		fill(thumbX, thumbY, thumbX + thumbW, thumbY + thumbH - 2, thumbColor);
		fill(thumbX + 1, thumbY + 1, thumbX + thumbW - 1, thumbY + 2, 0x55FFFFFF);
	}

	public void text(final String s, final int x, final int y, final int color, final boolean shadow) {
		//? if >=26.1 {
		gfx.text(font, s, x, y, color, shadow);
		//?}
		//? if <=1.21.11 {
		/*gfx.drawString(font, s, x, y, color, shadow);
		*///?}
	}

	/** Truncates text cleanly with an ellipsis so long world/server names never overflow panels. */
	public String ellipsize(final String s, final int maxWidth) {
		if (s == null || s.isEmpty() || textWidth(s) <= maxWidth) {
			return s == null ? "" : s;
		}
		final String dots = "...";
		final int budget = Math.max(4, maxWidth - textWidth(dots));
		return font.plainSubstrByWidth(s, budget) + dots;
	}

	public void scaledText(final String s, final int x, final int y, final int color, final float scale, final boolean shadow) {
		if (scale == 1.0F) {
			text(s, x, y, color, shadow);
			return;
		}
		gfx.pose().pushMatrix();
		gfx.pose().scale(scale, scale);
		text(s, Math.round(x / scale), Math.round(y / scale), color, shadow);
		gfx.pose().popMatrix();
	}

	public int textWidth(final String s) {
		return font.width(s);
	}

	public int lineHeight() {
		return font.lineHeight;
	}

	public void enableScissor(final int x0, final int y0, final int x1, final int y1) {
		gfx.enableScissor(x0, y0, x1, y1);
	}

	public void disableScissor() {
		gfx.disableScissor();
	}

	/** Draws a normalized UV region [u0..u1, v0..v1] into [x..x+w, y..y+h]. */
	public void blitUv(
		final Identifier texture,
		final int x,
		final int y,
		final int w,
		final int h,
		final float u0,
		final float u1,
		final float v0,
		final float v1
	) {
		//? if >=26.1 {
		gfx.blit(texture, x, y, x + w, y + h, u0, u1, v0, v1);
		//?}
		//? if <=1.21.11 {
		/*gfx.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u0 * 64.0F, v0 * 64.0F, w, h, Math.round((u1 - u0) * 64.0F), Math.round((v1 - v0) * 64.0F), 64, 64, -1);
		*///?}
	}

	/** Draws the 2D Minecraft player face + hat layer from a 64x64 skin texture. */
	public void playerFace(final Identifier skinTexture, final int x, final int y, final int size) {
		if (skinTexture == null) {
			fill(x, y, x + size, y + size, VermeilTheme.accent());
			return;
		}
		blitUv(skinTexture, x, y, size, size, 0.125F, 0.250F, 0.125F, 0.250F);
		blitUv(skinTexture, x, y, size, size, 0.625F, 0.750F, 0.125F, 0.250F);
	}

	public void blit(
		final Identifier texture,
		final int x,
		final int y,
		final int w,
		final int h,
		final int texW,
		final int texH,
		final int tint
	) {
		//? if >=26.4 {
		/*gfx.blit(GuiPipeline.TEXTURED, texture, x, y, 0.0F, 0.0F, w, h, texW, texH, texW, texH, tint);
		*///?}
		//? if <=26.3 {
		gfx.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F, w, h, texW, texH, texW, texH, tint);
		//?}
	}

	/** Draws a square texture rotated smoothly around its screen-space center (e.g. spinning vinyl disc). */
	public void blitRotated(
		final Identifier texture,
		final float centerX,
		final float centerY,
		final int size,
		final int texW,
		final int texH,
		final float angleRad,
		final int tint
	) {
		final int half = size / 2;
		gfx.pose().pushMatrix();
		gfx.pose().translate(centerX, centerY);
		gfx.pose().rotate(angleRad);
		blit(texture, -half, -half, size, size, texW, texH, tint);
		gfx.pose().popMatrix();
	}

	/** Version-safe static NativeImage registration into Minecraft's TextureManager (takes ownership of {@code image}). */
	public static void registerDynamicTexture(
		final Minecraft mc,
		final Identifier id,
		final String label,
		final NativeImage image
	) {
		if (mc == null || image == null) {
			return;
		}
		//? if >=26.4 {
		/*try (image) {
			final TextureResources res = TextureResources.from2dImage(() -> label, image);
			mc.getTextureManager().registerProvider(id, new ExternalTextureProvider(res));
		}
		*///?}
		//? if <=26.3 {
		mc.getTextureManager().register(id, new DynamicTexture(() -> label, image));
		//?}
	}

	/** Version-safe UI button click sound across 1.21.11–26.4+. */
	public static void playClickSound(final Minecraft mc) {
		if (mc == null) {
			return;
		}
		//? if >=26.4 {
		/*mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
		*///?}
		//? if <=26.3 {
		mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
		//?}
	}

	/** Stretch-blit a full texture (0..1 UV) into a target screen rectangle. */
	public void blitStretched(
		final Identifier texture,
		final int x,
		final int y,
		final int w,
		final int h,
		final int tint
	) {
		blitUv(texture, x, y, w, h, 0.0F, 1.0F, 0.0F, 1.0F);
	}
}
