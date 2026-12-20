package com.vermeil.client.mixin;

import com.vermeil.client.audio.VermeilLobbyMusic;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.MusicManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Prevents vanilla menu music from overlapping with Vermeil's lobby soundtrack while on menus.
 * Automatically yields control back to vanilla MusicManager when entering a world or when
 * Lobby Music is turned off in Settings.
 */
@Mixin(MusicManager.class)
public class MusicManagerMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void vermeil$suppressVanillaMenuMusic(final CallbackInfo ci) {
		final Minecraft mc = Minecraft.getInstance();
		if (VermeilLobbyMusic.shouldControlMenuMusic(mc)) {
			((MusicManager) (Object) this).stopPlaying();
			ci.cancel();
		}
	}
}
