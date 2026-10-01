package com.vermeil.client.mixin;

import com.vermeil.client.cape.VermeilCape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Makes the local player's cape render from the launcher's custom cape texture.
 */
@Mixin(value = AvatarRenderer.class, priority = 990)
public class AvatarRendererMixin {
	@Inject(
		method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
		at = @At("TAIL")
	)
	private void vermeil$applyCustomCape(final Avatar entity, final AvatarRenderState state, final float partialTicks, final CallbackInfo ci) {
		final Minecraft mc = Minecraft.getInstance();
		final boolean isLocal = entity == mc.player
			|| (mc.player == null && mc.getUser() != null && entity.getUUID().equals(mc.getUser().getProfileId()));
		if (!isLocal) {
			return;
		}
		if (VermeilCape.isActive()) {
			if (!state.isFallFlying) {
				state.showCape = true;
			}
			final PlayerSkin patched = VermeilCape.patchSkin(state.skin);
			if (patched != null) {
				state.skin = patched;
			}
		} else if (VermeilCape.isCapeDisabled()) {
			state.showCape = false;
			final PlayerSkin patched = VermeilCape.patchSkin(state.skin);
			if (patched != null) {
				state.skin = patched;
			}
		}
	}
}
