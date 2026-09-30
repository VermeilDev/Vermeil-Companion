package com.vermeil.client.mixin;

import com.vermeil.client.cape.VermeilCape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ensures any entity skin queries for the local player return the custom cape.
 *
 * <p>This provides compatibility with third-party renderers and physics mods (such
 * as Wavey Capes and Physics Mod) that query {@link AbstractClientPlayer#getSkin()}
 * directly on the entity rather than reading {@code AvatarRenderState.skin}.
 */
@Mixin(value = AbstractClientPlayer.class, priority = 990)
public abstract class AbstractClientPlayerMixin {
	@Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
	private void vermeil$getSkin(final CallbackInfoReturnable<PlayerSkin> cir) {
		final Minecraft mc = Minecraft.getInstance();
		final AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
		final boolean isLocal = self == mc.player
			|| (mc.player == null && mc.getUser() != null && self.getUUID().equals(mc.getUser().getProfileId()));
		if (!isLocal) {
			return;
		}
		final PlayerSkin patched = VermeilCape.patchSkin(cir.getReturnValue());
		if (patched != null) {
			cir.setReturnValue(patched);
		}
	}
}
