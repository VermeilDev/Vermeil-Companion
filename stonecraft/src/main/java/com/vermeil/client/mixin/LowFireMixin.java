package com.vermeil.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vermeil.client.VermeilSettingsStore;
import net.minecraft.client.renderer.ScreenEffectRenderer;
//? if >=26.2 {
import net.minecraft.client.renderer.SubmitNodeCollector;
//?}
//? if <=26.1 {
/*import net.minecraft.client.renderer.MultiBufferSource;
*///?}
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lowers the first-person fire overlay when Vermeil Low Fire is enabled.
 */
@Mixin(ScreenEffectRenderer.class)
public class LowFireMixin {
	//? if >=26.2 {
	@Inject(method = "submitFire", at = @At("HEAD"))
	private static void vermeil$lowerFire(
		final PoseStack poseStack,
		final SubmitNodeCollector collector,
		final TextureAtlasSprite sprite,
		final CallbackInfo ci
	) {
		if (VermeilSettingsStore.isLowFireEnabled()) {
			poseStack.translate(0.0F, -0.30F, 0.0F);
		}
	}
	//?}
	//? if <=26.1 {
	/*@Inject(method = "renderFire", at = @At("HEAD"))
	private static void vermeil$lowerFire(
		final PoseStack poseStack,
		final MultiBufferSource buffers,
		final TextureAtlasSprite sprite,
		final CallbackInfo ci
	) {
		if (VermeilSettingsStore.isLowFireEnabled()) {
			poseStack.translate(0.0F, -0.30F, 0.0F);
		}
	}
	*///?}
}
