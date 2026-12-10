package com.vermeil.client.mixin;

import com.vermeil.client.qol.VermeilZoom;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Routes scroll wheel to zoom depth while the zoom key is held and scales
 * mouse turn speed smoothly for steady aiming while zoomed.
 */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void vermeil$zoomScroll(final long window, final double scrollX, final double scrollY, final CallbackInfo ci) {
		if (VermeilZoom.handleScroll(scrollY)) {
			ci.cancel();
		}
	}

	@ModifyVariable(method = "turnPlayer", at = @At("HEAD"), argsOnly = true)
	private double vermeil$zoomSensitivity(final double movementTime) {
		return movementTime * VermeilZoom.sensitivityScale();
	}
}
