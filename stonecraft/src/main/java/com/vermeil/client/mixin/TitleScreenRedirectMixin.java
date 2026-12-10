package com.vermeil.client.mixin;

import com.vermeil.client.VermeilSettingsStore;
import com.vermeil.client.gui.VermeilMultiplayerScreen;
import com.vermeil.client.gui.VermeilPauseScreen;
import com.vermeil.client.gui.VermeilScreens;
import com.vermeil.client.gui.VermeilSettingsScreen;
import com.vermeil.client.gui.VermeilTitleScreen;
import com.vermeil.client.gui.VermeilWorldSelectScreen;
//? if >=26.2 {
import net.minecraft.client.gui.Gui;
//?}
//? if <26.2 {
/*import net.minecraft.client.Minecraft;
*///?}
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Redirects vanilla Minecraft navigation screens ({@link TitleScreen}, {@link PauseScreen},
 * {@link OptionsScreen}, {@link SelectWorldScreen}, and {@link JoinMultiplayerScreen}) to Vermeil's
 * custom Obsidian Studio screens whenever Vermeil Menus are enabled.
 */
//? if >=26.2 {
@Mixin(Gui.class)
//?}
//? if <26.2 {
/*@Mixin(Minecraft.class)
*///?}
public class TitleScreenRedirectMixin {
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen vermeil$redirectMenus(final Screen screen) {
		if (screen == null || VermeilScreens.consumeBypassRedirect() || !VermeilSettingsStore.isCustomTitleScreenEnabled()) {
			return screen;
		}
		if (screen instanceof TitleScreen) {
			return new VermeilTitleScreen();
		}
		if (screen instanceof PauseScreen pause && pause.showsPauseMenu()) {
			return new VermeilPauseScreen();
		}
		if (screen instanceof OptionsScreen opt) {
			//? if >=26.1 {
			return new VermeilSettingsScreen(opt.getLastScreen());
			//?}
			//? if <=1.21.11 {
			/*return new VermeilSettingsScreen(VermeilScreens.current(Minecraft.getInstance()));
			*///?}
		}
		if (screen instanceof SelectWorldScreen) {
			return new VermeilWorldSelectScreen(new VermeilTitleScreen());
		}
		if (screen instanceof JoinMultiplayerScreen) {
			return new VermeilMultiplayerScreen(new VermeilTitleScreen());
		}
		return screen;
	}
}
