package com.vermeil.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Obsidian Studio 2D drawing primitives for Minecraft 1.8.9 (Java 8 / GL11):
 * non-overlapping 1px outlines, 3D tactile buttons, left-rail nav items,
 * toggle switches, smooth sliders, and resolution-aware GL scissor clipping.
 */
public final class VermeilDraw {
	private final Minecraft mc;
	private final FontRenderer font;

	public VermeilDraw(final Minecraft mc, final FontRenderer font) {
		this.mc = mc;
		this.font = font;
	}

	public void fill(final int x0, final int y0, final int x1, final int y1, final int color) {
		Gui.drawRect(x0, y0, x1, y1, color);
	}

	/** Smooth horizontal linear gradient (zero hard vertical seam!). */
	public void gradientH(final int x0, final int y0, final int x1, final int y1, final int leftColor, final int rightColor) {
		float la = ((leftColor >>> 24) & 0xFF) / 255.0F;
		float lr = ((leftColor >> 16) & 0xFF) / 255.0F;
		float lg = ((leftColor >> 8) & 0xFF) / 255.0F;
		float lb = (leftColor & 0xFF) / 255.0F;
		float ra = ((rightColor >>> 24) & 0xFF) / 255.0F;
		float rr = ((rightColor >> 16) & 0xFF) / 255.0F;
		float rg = ((rightColor >> 8) & 0xFF) / 255.0F;
		float rb = (rightColor & 0xFF) / 255.0F;
		GlStateManager.disableTexture2D();
		GlStateManager.enableBlend();
		GlStateManager.disableAlpha();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.shadeModel(GL11.GL_SMOOTH);
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer wr = tess.getWorldRenderer();
		wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
		wr.pos(x1, y0, 0.0D).color(rr, rg, rb, ra).endVertex();
		wr.pos(x0, y0, 0.0D).color(lr, lg, lb, la).endVertex();
		wr.pos(x0, y1, 0.0D).color(lr, lg, lb, la).endVertex();
		wr.pos(x1, y1, 0.0D).color(rr, rg, rb, ra).endVertex();
		tess.draw();
		GlStateManager.shadeModel(GL11.GL_FLAT);
		GlStateManager.enableAlpha();
		GlStateManager.enableTexture2D();
	}

	/** Draws the player's crisp 8x8 skin face + outer hat layer from a 64x64/64x32 skin texture. */
	public void playerFace(final ResourceLocation skin, final int x, final int y, final int size) {
		if (mc == null || skin == null) return;
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.enableBlend();
		mc.getTextureManager().bindTexture(skin);
		Gui.drawScaledCustomSizeModalRect(x, y, 8.0F, 8.0F, 8, 8, size, size, 64.0F, 64.0F);
		Gui.drawScaledCustomSizeModalRect(x, y, 40.0F, 8.0F, 8, 8, size, size, 64.0F, 64.0F);
	}

	/** 1px crisp perimeter outline with strictly non-overlapping corners (zero double-blended bright dots). */
	public void outline(final int x0, final int y0, final int x1, final int y1, final int color) {
		if (x1 <= x0 || y1 <= y0) {
			return;
		}
		Gui.drawRect(x0, y0, x1, y0 + 1, color);
		if (y1 - y0 > 1) {
			Gui.drawRect(x0, y1 - 1, x1, y1, color);
		}
		if (y1 - y0 > 2) {
			Gui.drawRect(x0, y0 + 1, x0 + 1, y1 - 1, color);
			if (x1 - x0 > 1) {
				Gui.drawRect(x1 - 1, y0 + 1, x1, y1 - 1, color);
			}
		}
	}

	public void text(final String s, final int x, final int y, final int color, final boolean shadow) {
		if (s == null || s.isEmpty()) {
			return;
		}
		font.drawString(s, (float) x, (float) y, color, shadow);
	}

	public void scaledText(final String s, final int x, final int y, final int color, final float scale, final boolean shadow) {
		if (s == null || s.isEmpty()) {
			return;
		}
		if (scale == 1.0F) {
			font.drawString(s, (float) x, (float) y, color, shadow);
			return;
		}
		GlStateManager.pushMatrix();
		GlStateManager.scale(scale, scale, 1.0F);
		font.drawString(s, x / scale, y / scale, color, shadow);
		GlStateManager.popMatrix();
	}

	public int textWidth(final String s) {
		return s == null ? 0 : font.getStringWidth(s);
	}

	public String ellipsize(final String s, final int maxW) {
		if (s == null || maxW <= 0) {
			return "";
		}
		if (font.getStringWidth(s) <= maxW) {
			return s;
		}
		String dots = "...";
		int dotW = font.getStringWidth(dots);
		if (maxW <= dotW) {
			return dots;
		}
		return font.trimStringToWidth(s, maxW - dotW) + dots;
	}

	public void enableScissor(final int x0, final int y0, final int x1, final int y1) {
		if (mc == null) {
			return;
		}
		ScaledResolution sr = new ScaledResolution(mc);
		int sf = sr.getScaleFactor();
		int sx = x0 * sf;
		int sy = mc.displayHeight - y1 * sf;
		int sw = Math.max(0, (x1 - x0) * sf);
		int sh = Math.max(0, (y1 - y0) * sf);
		GL11.glEnable(GL11.GL_SCISSOR_TEST);
		GL11.glScissor(sx, sy, sw, sh);
	}

	public void disableScissor() {
		GL11.glDisable(GL11.GL_SCISSOR_TEST);
	}

	public void tactileButton(
		final int x, final int y, final int w, final int h,
		final String label, final boolean primary, final boolean hovered, final boolean enabled
	) {
		int depth = (hovered && enabled) ? 1 : 2;
		int topY = y + (2 - depth);
		int faceH = h - 2;

		int bg;
		int shelf;
		int fg;
		if (!enabled) {
			bg = VermeilTheme.surfaceSunken();
			shelf = VermeilTheme.keyShelf();
			fg = VermeilTheme.textFaint();
		} else if (primary) {
			bg = VermeilTheme.accent();
			shelf = VermeilTheme.accentShelf();
			fg = VermeilTheme.accentContrast();
		} else {
			bg = hovered ? VermeilTheme.keyHover() : VermeilTheme.keyBg();
			shelf = VermeilTheme.keyShelf();
			fg = hovered ? VermeilTheme.textBright() : VermeilTheme.text();
		}

		if (depth > 0) {
			fill(x, topY + faceH, x + w, topY + faceH + depth, shelf);
		}
		fill(x, topY, x + w, topY + faceH, bg);
		outline(x, topY, x + w, topY + faceH, (primary && enabled) ? VermeilTheme.accent() : VermeilTheme.border());

		String fit = ellipsize(label, w - 10);
		int tx = x + (w - textWidth(fit)) / 2;
		int ty = topY + (faceH - 8) / 2;
		text(fit, tx, ty, fg, primary && enabled && fg == 0xFFFFFFFF);
	}

	public void openNavItem(
		final int x, final int y, final int w, final int h,
		final String label, final boolean primary, final boolean hovered
	) {
		int slide = hovered ? 4 : 0;
		if (hovered) {
			fill(x, y + 1, x + w, y + h - 1, VermeilTheme.accentAlpha(34));
			fill(x, y + 1, x + 3, y + h - 1, VermeilTheme.accent());
		} else if (primary) {
			fill(x, y + 2, x + 3, y + h - 2, VermeilTheme.accent());
		}
		float scale = primary ? 1.24F : 1.06F;
		int col = (hovered || primary) ? VermeilTheme.textBright() : 0xDCE8ECF6;
		int ty = y + (h - Math.round(8.0F * scale)) / 2;
		scaledText(label, x + 10 + slide, ty, col, scale, true);
	}

	public void toggleSwitch(final int x, final int y, final boolean on, final boolean hovered) {
		int w = 28;
		int h = 14;
		fill(x, y, x + w, y + h, on ? VermeilTheme.accent() : VermeilTheme.surfaceSunken());
		outline(x, y, x + w, y + h, on ? VermeilTheme.accent() : (hovered ? VermeilTheme.borderStrong() : VermeilTheme.border()));
		int kx = on ? (x + w - 12) : (x + 2);
		int ky = y + 2;
		fill(kx, ky + 9, kx + 10, ky + 10, 0x55000000);
		fill(kx, ky, kx + 10, ky + 9, on ? VermeilTheme.accentContrast() : VermeilTheme.textBright());
	}

	public void slider(final int x, final int y, final int w, final float norm, final boolean hovered) {
		float t = norm < 0.0F ? 0.0F : (norm > 1.0F ? 1.0F : norm);
		int trackY = y + 5;
		fill(x, trackY, x + w, trackY + 3, VermeilTheme.surfaceSunken());
		int fillW = Math.round(t * w);
		if (fillW > 0) {
			fill(x, trackY, x + fillW, trackY + 3, VermeilTheme.accent());
		}
		int knobW = 6;
		int kx = x + Math.round(t * (w - knobW));
		fill(kx, y + 1, kx + knobW, y + 12, hovered ? VermeilTheme.textBright() : VermeilTheme.text());
		outline(kx, y + 1, kx + knobW, y + 12, VermeilTheme.borderStrong());
	}
}
