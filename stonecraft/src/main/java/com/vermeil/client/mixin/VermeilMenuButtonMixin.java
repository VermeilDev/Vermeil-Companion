package com.vermeil.client.mixin;

import com.vermeil.client.gui.VermeilLogoButton;
import com.vermeil.client.gui.VermeilScreens;
import com.vermeil.client.gui.VermeilSettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Anchors the lightweight Obsidian Studio Vermeil Settings pill in the top-left corner of vanilla
 * {@link TitleScreen} and {@link PauseScreen} when custom Vermeil Menus are disabled. Top-left
 * placement stays identical across all Minecraft versions and modpacks without colliding with
 * center vanilla buttons or bottom-left version/mod-count strings.
 */
@Mixin({PauseScreen.class, TitleScreen.class})
public abstract class VermeilMenuButtonMixin extends Screen {
	protected VermeilMenuButtonMixin(final Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void vermeil$addButton(final CallbackInfo ci) {
		final Screen self = (Screen) (Object) this;
		this.addRenderableWidget(
			new VermeilLogoButton(10, 10, () ->
				VermeilScreens.open(Minecraft.getInstance(), new VermeilSettingsScreen(self)))
		);
	}
}
