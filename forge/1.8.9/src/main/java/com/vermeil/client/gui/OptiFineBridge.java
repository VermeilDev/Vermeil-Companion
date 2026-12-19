package com.vermeil.client.gui;

import com.vermeil.VermeilMod;
import com.vermeil.client.VermeilSettingsHook;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiVideoSettings;
import net.minecraft.client.settings.GameSettings;

/**
 * Zero-hard-dependency runtime bridge for OptiFine on Minecraft 1.8.9 (Forge).
 * Detects OptiFine and its integrated Shaders GUI via reflection so Vermeil's Video tab
 * defers cleanly to OptiFine instead of conflicting with its performance & shader layers.
 */
public final class OptiFineBridge {
	private static boolean initialized;
	private static boolean optiFinePresent;
	private static String optiFineVersion = "";
	private static Constructor<?> shadersGuiCtor;

	private OptiFineBridge() {
	}

	private static void ensureInit() {
		if (initialized) {
			return;
		}
		initialized = true;

		final String[] configClasses = {"Config", "optifine.Config", "net.optifine.Config"};
		for (String name : configClasses) {
			try {
				Class<?> cls = Class.forName(name);
				optiFinePresent = true;
				try {
					Method getVer = cls.getMethod("getVersion");
					Object res = getVer.invoke(null);
					if (res instanceof String && !((String) res).isEmpty()) {
						optiFineVersion = (String) res;
					}
				} catch (Throwable ignored) {
				}
				break;
			} catch (Throwable ignored) {
			}
		}

		final String[] shaderScreens = {
			"shadersmod.client.GuiShaders",
			"net.optifine.shaders.gui.GuiShaders"
		};
		for (String name : shaderScreens) {
			try {
				Class<?> cls = Class.forName(name);
				shadersGuiCtor = cls.getConstructor(GuiScreen.class, GameSettings.class);
				break;
			} catch (Throwable ignored) {
			}
		}
	}

	public static boolean hasOptiFine() {
		ensureInit();
		return optiFinePresent;
	}

	public static String getVersion() {
		ensureInit();
		return optiFineVersion.isEmpty() ? "OptiFine HD" : optiFineVersion;
	}

	public static boolean hasShaders() {
		ensureInit();
		return shadersGuiCtor != null;
	}

	public static boolean openOptiFineVideo(final Minecraft mc, final GuiScreen parent) {
		ensureInit();
		if (mc == null || mc.gameSettings == null) {
			return false;
		}
		// OptiFine patches GuiVideoSettings in-place with Details, Quality, Performance, Animations & Shaders
		VermeilSettingsHook.openVanilla(mc, new GuiVideoSettings(parent, mc.gameSettings));
		return true;
	}

	public static boolean openOptiFineShaders(final Minecraft mc, final GuiScreen parent) {
		ensureInit();
		if (mc == null || mc.gameSettings == null || shadersGuiCtor == null) {
			return false;
		}
		try {
			Object screen = shadersGuiCtor.newInstance(parent, mc.gameSettings);
			if (screen instanceof GuiScreen) {
				VermeilSettingsHook.openVanilla(mc, (GuiScreen) screen);
				return true;
			}
		} catch (Throwable t) {
			VermeilMod.LOGGER.warn("Could not open OptiFine Shaders screen", t);
		}
		return false;
	}
}
