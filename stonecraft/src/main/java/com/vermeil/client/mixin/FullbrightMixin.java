package com.vermeil.client.mixin;

import com.vermeil.client.VermeilSettingsStore;
//? if >=26.1 {
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Boosts effective lightmap brightness when Vermeil Fullbright is enabled,
 * leaving the user's saved options.txt gamma completely untouched.
 */
@Mixin(LightmapRenderStateExtractor.class)
public class FullbrightMixin {
	@Inject(method = "extract", at = @At("TAIL"))
	private void vermeil$applyFullbright(final LightmapRenderState state, final float partialTicks, final CallbackInfo ci) {
		if (VermeilSettingsStore.isFullbrightEnabled()) {
			state.brightness = 15.0F;
			state.darknessEffectScale = 0.0F;
		}
	}
}
//?}
//? if <=1.21.11 {
/*import net.minecraft.client.OptionInstance;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LightTexture.class)
public class FullbrightMixin {
	@Redirect(
		method = "updateLightTexture",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;",
			ordinal = 0
		),
		require = 0
	)
	private Object vermeil$overrideGamma(final OptionInstance<?> instance) {
		if (VermeilSettingsStore.isFullbrightEnabled()) {
			return 15.0D;
		}
		return instance.get();
	}
}
*///?}
