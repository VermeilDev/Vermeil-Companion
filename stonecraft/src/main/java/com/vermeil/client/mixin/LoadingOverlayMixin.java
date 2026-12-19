package com.vermeil.client.mixin;

import com.vermeil.client.VermeilSettingsStore;
import com.vermeil.client.gui.VermeilSplashRenderer;
import net.minecraft.client.Minecraft;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
//?}
//? if <=1.21.11 {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Screen;
//? if <=26.3 {
import net.minecraft.server.packs.resources.ReloadInstance;
//?}
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces Minecraft's default red Mojang loading splash with Vermeil's matte dark-mode boot
 * and resource-reload overlay whenever {@link VermeilSettingsStore#isDarkSplashEnabled()} is active.
 */
@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	//? if <=26.3 {
	@Shadow
	@Final
	private ReloadInstance reload;
	//?}

	@Shadow
	@Final
	private boolean fadeIn;

	@Shadow
	private float currentProgress;

	@Shadow
	private long fadeOutStart;

	@Shadow
	private long fadeInStart;

	//? if >=26.4 {
	/*@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void vermeil$renderDarkSplash264(final GuiGraphicsExtractor gfx, final CallbackInfo ci) {
		if (!VermeilSettingsStore.isDarkSplashEnabled() || ((Object) this).getClass() != LoadingOverlay.class) {
			return;
		}
		final int w = gfx.guiWidth();
		final int h = gfx.guiHeight();
		final long now = Util.getMillis();
		final float fadeOut = this.fadeOutStart > -1L ? (float) (now - this.fadeOutStart) / 1000.0F : -1.0F;
		final float fadeInP = this.fadeInStart > -1L ? (float) (now - this.fadeInStart) / 500.0F : -1.0F;
		final int bgRgb = VermeilSplashRenderer.backgroundRgb();
		final float contentAlpha;

		if (fadeOut >= 1.0F) {
			final Screen screen = this.minecraft.gui.screen();
			if (screen != null) {
				gfx.extractWithoutMouse(() -> screen.extractRenderStateWithTooltipAndSubtitles(gfx));
			} else {
				this.minecraft.gui.hud.extractDeferredSubtitles();
			}
			contentAlpha = 1.0F - Math.clamp(fadeOut - 1.0F, 0.0F, 1.0F);
			gfx.nextStratum();
			gfx.fill(0, 0, w, h, VermeilSplashRenderer.withAlpha(bgRgb, contentAlpha));
		} else if (this.fadeIn) {
			final Screen screen = this.minecraft.gui.screen();
			if (screen != null && fadeInP < 1.0F) {
				screen.extractRenderStateWithTooltipAndSubtitles(gfx);
			} else {
				this.minecraft.gui.hud.extractDeferredSubtitles();
			}
			final float bgAlpha = (float) Math.clamp((double) fadeInP, 0.15D, 1.0D);
			gfx.nextStratum();
			gfx.fill(0, 0, w, h, VermeilSplashRenderer.withAlpha(bgRgb, bgAlpha));
			contentAlpha = Math.clamp(fadeInP, 0.0F, 1.0F);
		} else {
			final int opaqueBg = 0xFF000000 | bgRgb;
			ARGB.setVector4fFromARGB32(
				this.minecraft.gameRenderer.gameRenderState().guiRenderState.clearColorOverride,
				opaqueBg
			);
			gfx.fill(0, 0, w, h, opaqueBg);
			contentAlpha = 1.0F;
		}

		final float barAlpha = fadeOut < 1.0F ? 1.0F - Math.clamp(fadeOut, 0.0F, 1.0F) : 0.0F;
		VermeilSplashRenderer.render(gfx, w, h, this.currentProgress, contentAlpha, barAlpha, this.fadeIn);
		ci.cancel();
	}
	*///?}

	//? if >=26.1 <=26.3 {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void vermeil$renderDarkSplash263(
		final GuiGraphicsExtractor gfx,
		final int mouseX,
		final int mouseY,
		final float partialTick,
		final CallbackInfo ci
	) {
		if (!VermeilSettingsStore.isDarkSplashEnabled() || ((Object) this).getClass() != LoadingOverlay.class) {
			return;
		}
		final int w = gfx.guiWidth();
		final int h = gfx.guiHeight();
		final long now = Util.getMillis();
		if (this.fadeIn && this.fadeInStart == -1L) {
			this.fadeInStart = now;
		}
		final float fadeOut = this.fadeOutStart > -1L ? (float) (now - this.fadeOutStart) / 1000.0F : -1.0F;
		final float fadeInP = this.fadeInStart > -1L ? (float) (now - this.fadeInStart) / 500.0F : -1.0F;
		final int bgRgb = VermeilSplashRenderer.backgroundRgb();
		final float contentAlpha;

		if (fadeOut >= 1.0F) {
			final Screen screen = this.minecraft.gui.screen();
			if (screen != null) {
				screen.extractRenderStateWithTooltipAndSubtitles(gfx, 0, 0, partialTick);
			} else {
				this.minecraft.gui.hud.extractDeferredSubtitles();
			}
			contentAlpha = 1.0F - Math.clamp(fadeOut - 1.0F, 0.0F, 1.0F);
			gfx.nextStratum();
			gfx.fill(0, 0, w, h, VermeilSplashRenderer.withAlpha(bgRgb, contentAlpha));
		} else if (this.fadeIn) {
			final Screen screen = this.minecraft.gui.screen();
			if (screen != null && fadeInP < 1.0F) {
				screen.extractRenderStateWithTooltipAndSubtitles(gfx, mouseX, mouseY, partialTick);
			} else {
				this.minecraft.gui.hud.extractDeferredSubtitles();
			}
			final float bgAlpha = (float) Math.clamp((double) fadeInP, 0.15D, 1.0D);
			gfx.nextStratum();
			gfx.fill(0, 0, w, h, VermeilSplashRenderer.withAlpha(bgRgb, bgAlpha));
			contentAlpha = Math.clamp(fadeInP, 0.0F, 1.0F);
		} else {
			final int opaqueBg = 0xFF000000 | bgRgb;
			ARGB.setVector4fFromARGB32(
				this.minecraft.gameRenderer.gameRenderState().guiRenderState.clearColorOverride,
				opaqueBg
			);
			gfx.fill(0, 0, w, h, opaqueBg);
			contentAlpha = 1.0F;
		}

		final float actual = this.reload.getActualProgress();
		this.currentProgress = Math.clamp(this.currentProgress * 0.95F + actual * 0.050000012F, 0.0F, 1.0F);

		final float barAlpha = fadeOut < 1.0F ? 1.0F - Math.clamp(fadeOut, 0.0F, 1.0F) : 0.0F;
		VermeilSplashRenderer.render(gfx, w, h, this.currentProgress, contentAlpha, barAlpha, this.fadeIn);

		if (fadeOut >= 2.0F) {
			this.minecraft.gui.setOverlay(null);
		}
		ci.cancel();
	}
	//?}

	//? if <=1.21.11 {
	/*@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void vermeil$renderDarkSplash121(
		final GuiGraphics gfx,
		final int mouseX,
		final int mouseY,
		final float partialTick,
		final CallbackInfo ci
	) {
		if (!VermeilSettingsStore.isDarkSplashEnabled() || ((Object) this).getClass() != LoadingOverlay.class) {
			return;
		}
		final int w = gfx.guiWidth();
		final int h = gfx.guiHeight();
		final long now = Util.getMillis();
		if (this.fadeIn && this.fadeInStart == -1L) {
			this.fadeInStart = now;
		}
		final float fadeOut = this.fadeOutStart > -1L ? (float) (now - this.fadeOutStart) / 1000.0F : -1.0F;
		final float fadeInP = this.fadeInStart > -1L ? (float) (now - this.fadeInStart) / 500.0F : -1.0F;
		final int bgRgb = VermeilSplashRenderer.backgroundRgb();
		final float contentAlpha;

		if (fadeOut >= 1.0F) {
			final Screen screen = this.minecraft.screen;
			if (screen != null) {
				screen.renderWithTooltipAndSubtitles(gfx, 0, 0, partialTick);
			} else {
				this.minecraft.gui.renderDeferredSubtitles();
			}
			contentAlpha = 1.0F - Math.clamp(fadeOut - 1.0F, 0.0F, 1.0F);
			gfx.nextStratum();
			gfx.fill(0, 0, w, h, VermeilSplashRenderer.withAlpha(bgRgb, contentAlpha));
		} else if (this.fadeIn) {
			final Screen screen = this.minecraft.screen;
			if (screen != null && fadeInP < 1.0F) {
				screen.renderWithTooltipAndSubtitles(gfx, mouseX, mouseY, partialTick);
			} else {
				this.minecraft.gui.renderDeferredSubtitles();
			}
			final float bgAlpha = (float) Math.clamp((double) fadeInP, 0.15D, 1.0D);
			gfx.nextStratum();
			gfx.fill(0, 0, w, h, VermeilSplashRenderer.withAlpha(bgRgb, bgAlpha));
			contentAlpha = Math.clamp(fadeInP, 0.0F, 1.0F);
		} else {
			gfx.fill(0, 0, w, h, 0xFF000000 | bgRgb);
			contentAlpha = 1.0F;
		}

		final float actual = this.reload.getActualProgress();
		this.currentProgress = Math.clamp(this.currentProgress * 0.95F + actual * 0.050000012F, 0.0F, 1.0F);

		final float barAlpha = fadeOut < 1.0F ? 1.0F - Math.clamp(fadeOut, 0.0F, 1.0F) : 0.0F;
		VermeilSplashRenderer.render(gfx, w, h, this.currentProgress, contentAlpha, barAlpha, this.fadeIn);

		if (fadeOut >= 2.0F) {
			this.minecraft.setOverlay(null);
		}
		ci.cancel();
	}
	*///?}
}
