package com.vermeil.client.mixin;

import com.vermeil.client.gui.VermeilDraw;
import com.vermeil.client.gui.VermeilHudOverlay;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
//? if >=26.2 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
//?}
//? if 26.1 {
/*import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
*///?}
//? if <=1.21.11 {
/*import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the optional minimal Vermeil corner telemetry pill on the in-game HUD.
 */
//? if >=26.4 {
/*@Mixin(Hud.class)
public class GuiHudMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void vermeil$renderHud(final GuiGraphicsExtractor gfx, final CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		VermeilHudOverlay.render(new VermeilDraw(gfx, mc.font), mc);
	}
}
*///?}
//? if >=26.2 <=26.3 {
@Mixin(Hud.class)
public class GuiHudMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void vermeil$renderHud(final GuiGraphicsExtractor gfx, final DeltaTracker delta, final CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		VermeilHudOverlay.render(new VermeilDraw(gfx, mc.font), mc);
	}
}
//?}
//? if 26.1 {
/*@Mixin(Gui.class)
public class GuiHudMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void vermeil$renderHud(final GuiGraphicsExtractor gfx, final DeltaTracker delta, final CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		VermeilHudOverlay.render(new VermeilDraw(gfx, mc.font), mc);
	}
}
*///?}
//? if <=1.21.11 {
/*@Mixin(Gui.class)
public class GuiHudMixin {
	@Inject(method = "render", at = @At("TAIL"))
	private void vermeil$renderHud(final GuiGraphics gfx, final DeltaTracker delta, final CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		VermeilHudOverlay.render(new VermeilDraw(gfx, mc.font), mc);
	}
}
*///?}
