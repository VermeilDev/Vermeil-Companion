package com.vermeil.client.mixin;

import com.vermeil.client.qol.VermeilZoom;
//? if >=26.1 {
import net.minecraft.client.Camera;
//?}
//? if <=1.21.11 {
/*import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Applies smooth hold-to-zoom FOV scaling without touching vanilla options.
 */
//? if >=26.1 {
@Mixin(Camera.class)
public class CameraZoomMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void vermeil$applyZoomFov(final float partialTicks, final CallbackInfoReturnable<Float> cir) {
		float base = cir.getReturnValueF();
		float modified = VermeilZoom.modifyFov(base);
		if (modified != base) {
			cir.setReturnValue(modified);
		}
	}
}
//?}
//? if <=1.21.11 {
/*@Mixin(GameRenderer.class)
public class CameraZoomMixin {
	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void vermeil$applyZoomFov(final Camera camera, final float partialTicks, final boolean useConfiguredFov, final CallbackInfoReturnable<Float> cir) {
		if (!useConfiguredFov) {
			return;
		}
		float base = cir.getReturnValueF();
		float modified = VermeilZoom.modifyFov(base);
		if (modified != base) {
			cir.setReturnValue(modified);
		}
	}
}
*///?}
