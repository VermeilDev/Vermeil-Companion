package com.vermeil.client.gui;

import com.vermeil.client.gui.settings.ModConfigRegistry;
import com.vermeil.client.gui.settings.VideoEngineDetector;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

/**
 * Facade delegating external render-engine detection and cross-loader mod configuration discovery
 * to {@link VideoEngineDetector} and {@link ModConfigRegistry}.
 */
public final class ModSettingsBridge {
	private ModSettingsBridge() {
	}

	public static boolean hasSodiumVideo() {
		return VideoEngineDetector.hasVideoEngine();
	}

	public static boolean hasIrisShaders() {
		return VideoEngineDetector.hasIrisShaders();
	}

	public static boolean openSodiumVideo(final Minecraft mc, final Screen parent) {
		return VideoEngineDetector.openVideoEngine(mc, parent);
	}

	public static boolean openIrisShaders(final Minecraft mc, final Screen parent) {
		return VideoEngineDetector.openIrisShaders(mc, parent);
	}

	public static boolean openModConfig(final Minecraft mc, final String modId, final Screen parent) {
		return ModConfigRegistry.openModConfig(mc, modId, parent);
	}

	public static List<ModConfigRegistry.ModConfigEntry> discoverConfigurableMods() {
		return ModConfigRegistry.discoverConfigurableMods();
	}

	public static Identifier getModIcon(final Minecraft mc, final String modId) {
		return ModConfigRegistry.getModIcon(mc, modId);
	}
}
