package com.vermeil.client.mixin;

import com.vermeil.client.VermeilSettingsStore;
import com.vermeil.client.audio.VermeilLobbyMusic;
import com.vermeil.client.cape.VermeilCape;
import com.vermeil.client.gui.VermeilScreens;
import com.vermeil.client.gui.diorama.TitleDioramaRenderer;
import com.vermeil.client.qol.VermeilZoom;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drives the custom-cape watcher, live settings sync, animated Title Screen textures,
 * in-world diorama memory release, hotkey edge latches, and QoL zoom state from the client tick.
 */
@Mixin(Minecraft.class)
public class MinecraftClientMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void vermeil$tickClient(final CallbackInfo ci) {
		final Minecraft mc = (Minecraft) (Object) this;
		VermeilScreens.syncHotkeyLatches(mc);
		if (mc.level != null) {
			TitleDioramaRenderer.releaseWhenInWorld();
		} else {
			TitleDioramaRenderer.tickAnimatedTextures(mc);
		}
		VermeilCape.tickReload(mc);
		VermeilSettingsStore.tickSync();
		VermeilLobbyMusic.tick(mc);
		VermeilZoom.tick(mc);
	}
}
