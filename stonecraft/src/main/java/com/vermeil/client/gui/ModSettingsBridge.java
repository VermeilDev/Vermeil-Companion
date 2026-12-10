package com.vermeil.client.gui;

import com.mojang.blaze3d.platform.NativeImage;
import com.vermeil.VermeilMod;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
//? if fabric {
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModMetadata;
//?}
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;

/**
 * Zero-hard-dependency runtime bridge discovering installed mod config screens and real mod icons:
 * <ul>
 *   <li>Direct first-class support for <b>Sodium</b> / <b>Reese's Sodium Options</b> and <b>Iris Shaders</b>
 *       (even when ModMenu is not installed).</li>
 *   <li>Automatic discovery of every configurable mod via <b>ModMenu</b> ({@code ModMenu.hasConfigScreen} /
 *       {@code ModMenu.getConfigScreen}) with each mod's actual {@code icon.png} loaded cleanly for the UI.</li>
 * </ul>
 */
public final class ModSettingsBridge {
	public record ModConfigEntry(
		String id,
		String name,
		String version,
		String description,
		Path iconPath
	) {
	}

	private static boolean initialized;
	private static Method modMenuHasConfig;
	private static Method modMenuGetConfig;
	private static Constructor<?> rsoScreenCtor;
	private static Method sodiumCreateScreen;
	private static Constructor<?> irisShaderScreenCtor;

	private static final Map<String, Identifier> CACHED_ICONS = new HashMap<>();

	private ModSettingsBridge() {
	}

	private static void ensureInit() {
		if (initialized) {
			return;
		}
		initialized = true;

		try {
			final Class<?> mm = Class.forName("com.terraformersmc.modmenu.ModMenu");
			modMenuHasConfig = mm.getMethod("hasConfigScreen", String.class);
			modMenuGetConfig = mm.getMethod("getConfigScreen", String.class, Screen.class);
		} catch (Throwable ignored) {
		}

		try {
			final Class<?> rso = Class.forName("me.flashyreese.mods.reeses_sodium_options.client.gui.SodiumVideoOptionsScreen");
			rsoScreenCtor = rso.getConstructor(Screen.class);
		} catch (Throwable ignored) {
		}

		try {
			final Class<?> sod = Class.forName("net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen");
			sodiumCreateScreen = sod.getMethod("createScreen", Screen.class);
		} catch (Throwable ignored) {
		}

		try {
			final Class<?> iris = Class.forName("net.irisshaders.iris.gui.screen.ShaderPackScreen");
			irisShaderScreenCtor = iris.getConstructor(Screen.class);
		} catch (Throwable ignored) {
		}
	}

	public static boolean hasSodiumVideo() {
		ensureInit();
		return rsoScreenCtor != null || sodiumCreateScreen != null;
	}

	public static boolean hasIrisShaders() {
		ensureInit();
		return irisShaderScreenCtor != null;
	}

	public static boolean openSodiumVideo(final Minecraft mc, final Screen parent) {
		ensureInit();
		if (mc == null) {
			return false;
		}
		try {
			if (rsoScreenCtor != null) {
				final Object screen = rsoScreenCtor.newInstance(parent);
				if (screen instanceof Screen s) {
					VermeilScreens.openVanilla(mc, s);
					return true;
				}
			}
			if (sodiumCreateScreen != null) {
				final Object screen = sodiumCreateScreen.invoke(null, parent);
				if (screen instanceof Screen s) {
					VermeilScreens.openVanilla(mc, s);
					return true;
				}
			}
		} catch (Throwable t) {
			VermeilMod.LOGGER.warn("Could not open Sodium Video Settings screen", t);
		}
		return false;
	}

	public static boolean openIrisShaders(final Minecraft mc, final Screen parent) {
		ensureInit();
		if (mc == null || irisShaderScreenCtor == null) {
			return false;
		}
		try {
			final Object screen = irisShaderScreenCtor.newInstance(parent);
			if (screen instanceof Screen s) {
				VermeilScreens.openVanilla(mc, s);
				return true;
			}
		} catch (Throwable t) {
			VermeilMod.LOGGER.warn("Could not open Iris ShaderPackScreen", t);
		}
		return false;
	}

	public static boolean openModConfig(final Minecraft mc, final String modId, final Screen parent) {
		ensureInit();
		if (mc == null || modId == null) {
			return false;
		}
		if ("sodium".equals(modId) && openSodiumVideo(mc, parent)) {
			return true;
		}
		if ("iris".equals(modId) && openIrisShaders(mc, parent)) {
			return true;
		}
		if (modMenuGetConfig != null) {
			try {
				final Object screen = modMenuGetConfig.invoke(null, modId, parent);
				if (screen instanceof Screen s) {
					VermeilScreens.openVanilla(mc, s);
					return true;
				}
			} catch (Throwable t) {
				VermeilMod.LOGGER.warn("Could not open config screen for mod '{}'", modId, t);
			}
		}
		return false;
	}

	/** Discovers every installed mod that exposes a config screen (sorted alphabetically, Sodium &amp; Iris pinned first). */
	public static List<ModConfigEntry> discoverConfigurableMods() {
		ensureInit();
		final List<ModConfigEntry> list = new ArrayList<>();
		//? if fabric {
		for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
			final ModMetadata meta = mod.getMetadata();
			final String id = meta.getId();
			if (id == null || id.equals("minecraft") || id.equals("java")
				|| id.equals("fabricloader") || id.equals("vermeil")
				|| id.startsWith("fabric-")) {
				continue;
			}
			boolean hasConfig = false;
			if ("sodium".equals(id) && hasSodiumVideo()) {
				hasConfig = true;
			} else if ("iris".equals(id) && hasIrisShaders()) {
				hasConfig = true;
			} else if (modMenuHasConfig != null) {
				try {
					final Object res = modMenuHasConfig.invoke(null, id);
					hasConfig = Boolean.TRUE.equals(res);
				} catch (Throwable ignored) {
				}
			}
			if (!hasConfig) {
				continue;
			}

			final Path iconPath = resolveIconPath(mod);
			final String name = meta.getName() != null && !meta.getName().isBlank() ? meta.getName() : id;
			final String ver = meta.getVersion() != null ? meta.getVersion().getFriendlyString() : "";
			final String desc = firstSentence(meta.getDescription());
			list.add(new ModConfigEntry(id, name, ver, desc, iconPath));
		}
		//?}

		list.sort(Comparator
			.comparingInt((ModConfigEntry e) -> "sodium".equals(e.id()) ? 0 : ("iris".equals(e.id()) ? 1 : 2))
			.thenComparing(e -> e.name().toLowerCase(Locale.ROOT)));
		return list;
	}

	/** Resolves and caches a mod's real PNG icon texture (supports any resolution: 32, 64, 128, 256, 512px). */
	public static Identifier getModIcon(final Minecraft mc, final String modId) {
		if (mc == null || modId == null) {
			return null;
		}
		if (CACHED_ICONS.containsKey(modId)) {
			return CACHED_ICONS.get(modId);
		}
		//? if fabric {
		final Optional<ModContainer> opt = FabricLoader.getInstance().getModContainer(modId);
		if (opt.isEmpty()) {
			CACHED_ICONS.put(modId, null);
			return null;
		}
		final Path iconPath = resolveIconPath(opt.get());
		if (iconPath == null || !Files.isRegularFile(iconPath)) {
			CACHED_ICONS.put(modId, null);
			return null;
		}
		try (InputStream in = Files.newInputStream(iconPath)) {
			final NativeImage img = NativeImage.read(in);
			final String safe = sanitizeId(modId);
			final Identifier texId = Identifier.fromNamespaceAndPath("vermeil", "mod_icon/" + safe);
			final DynamicTexture dyn = new DynamicTexture(() -> "vermeil_mod_icon_" + safe, img);
			final TextureManager tm = mc.getTextureManager();
			tm.register(texId, dyn);
			CACHED_ICONS.put(modId, texId);
			return texId;
		} catch (Exception e) {
			VermeilMod.LOGGER.debug("Failed to load mod icon for '{}'", modId, e);
			CACHED_ICONS.put(modId, null);
			return null;
		}
		//?}
		//? if neoforge {
		/*return null;
		*///?}
	}

	//? if fabric {
	private static Path resolveIconPath(final ModContainer mod) {
		try {
			final Optional<String> iconRel = mod.getMetadata().getIconPath(64);
			if (iconRel.isPresent()) {
				final Optional<Path> found = mod.findPath(iconRel.get());
				if (found.isPresent() && Files.isRegularFile(found.get())) {
					return found.get();
				}
			}
		} catch (Exception ignored) {
		}
		return null;
	}
	//?}

	private static String sanitizeId(final String raw) {
		final StringBuilder sb = new StringBuilder(raw.length());
		for (int i = 0; i < raw.length(); i++) {
			final char c = Character.toLowerCase(raw.charAt(i));
			if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-') {
				sb.append(c);
			} else {
				sb.append('_');
			}
		}
		return sb.isEmpty() ? "mod" : sb.toString();
	}

	private static String firstSentence(final String raw) {
		if (raw == null || raw.isBlank()) {
			return "Configure mod settings";
		}
		final String clean = raw.replace('\r', ' ').replace('\n', ' ').trim();
		final int dot = clean.indexOf(". ");
		if (dot > 12 && dot < 72) {
			return clean.substring(0, dot + 1);
		}
		return clean;
	}
}
