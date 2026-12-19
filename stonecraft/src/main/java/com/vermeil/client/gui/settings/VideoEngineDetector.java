package com.vermeil.client.gui.settings;

import com.vermeil.VermeilMod;
import com.vermeil.client.gui.VermeilScreens;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
//? if fabric {
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.fabricmc.loader.api.metadata.ModMetadata;
//?}
//? if neoforge {
/*import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModInfo;
*///?}
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Runtime detector for third-party Minecraft render-engine replacements (Sodium 0.6/0.7/0.8/0.9+,
 * Reese's Sodium Options, Embeddium, Iris Shaders), discovering ONLY mods that actually register
 * configuration pages inside Sodium and jumping directly to the requested mod's tab on open.
 */
public final class VideoEngineDetector {
	public record EngineInfo(
		String modId,
		String displayName,
		String version,
		List<IntegratedLayer> integratedLayers
	) {
	}

	public record IntegratedLayer(
		String modId,
		String sodiumConfigId,
		String displayName,
		String version,
		String description
	) {
	}

	private static boolean initialized;
	private static Constructor<?> rsoScreenCtor;
	private static Method rsoGetTabFrame;
	private static Method rsoTabFrameGetTabs;
	private static Method rsoTabFrameSetTab;
	private static Method rsoTabGetModOptions;

	private static Method sodium07CreateScreen;
	private static Method sodium07CreateScreenWithPage;
	private static Method sodium06CreateScreen;
	private static Constructor<?> embeddiumScreenCtor;
	private static Constructor<?> irisShaderScreenCtor;

	// Live Sodium ConfigManager lookup (for accurate page-registered mod list & OptionPage focus)
	private static Field sodiumConfigField;
	private static Method sodiumGetModOptions;
	private static Method sodiumModConfigId;
	private static Method sodiumModName;
	private static Method sodiumModVersion;
	private static Method sodiumModPages;
	private static Class<?> sodiumOptionPageClass;

	private static EngineInfo cachedEngine;

	private VideoEngineDetector() {
	}

	private static void ensureInit() {
		if (initialized) {
			return;
		}
		initialized = true;

		// Reese's Sodium Options
		try {
			final Class<?> rso = Class.forName("me.flashyreese.mods.reeses_sodium_options.client.gui.SodiumVideoOptionsScreen");
			rsoScreenCtor = rso.getConstructor(Screen.class);
			try {
				rsoGetTabFrame = rso.getMethod("rso$getTabFrame");
				final Class<?> tf = Class.forName("me.flashyreese.mods.reeses_sodium_options.client.gui.frame.tab.TabFrame");
				rsoTabFrameGetTabs = tf.getMethod("getTabs");
				rsoTabFrameSetTab = tf.getMethod("setTab", Optional.class);
				final Class<?> tabCls = Class.forName("me.flashyreese.mods.reeses_sodium_options.client.gui.frame.tab.Tab");
				rsoTabGetModOptions = tabCls.getMethod("getModOptions");
			} catch (Throwable ignored) {
			}
		} catch (Throwable ignored) {
		}

		// Sodium 0.7 / 0.8 / 0.9+ (CaffeineMC)
		try {
			final Class<?> sod = Class.forName("net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen");
			sodium07CreateScreen = sod.getMethod("createScreen", Screen.class);
			try {
				sodiumOptionPageClass = Class.forName("net.caffeinemc.mods.sodium.client.config.structure.OptionPage");
				sodium07CreateScreenWithPage = sod.getMethod("createScreen", Screen.class, sodiumOptionPageClass);
			} catch (Throwable ignored) {
			}
		} catch (Throwable ignored) {
		}

		// Sodium ConfigManager (for exact registered tabs & page lookup)
		try {
			final Class<?> mgr = Class.forName("net.caffeinemc.mods.sodium.client.config.ConfigManager");
			sodiumConfigField = mgr.getField("CONFIG");
			final Class<?> cfg = Class.forName("net.caffeinemc.mods.sodium.client.config.structure.Config");
			sodiumGetModOptions = cfg.getMethod("getModOptions");
			final Class<?> mo = Class.forName("net.caffeinemc.mods.sodium.client.config.structure.ModOptions");
			sodiumModConfigId = mo.getMethod("configId");
			sodiumModName = mo.getMethod("name");
			sodiumModVersion = mo.getMethod("version");
			sodiumModPages = mo.getMethod("pages");
		} catch (Throwable ignored) {
		}

		// Sodium 0.6 (CaffeineMC)
		try {
			final Class<?> sod06 = Class.forName("net.caffeinemc.mods.sodium.client.gui.SodiumOptionsGUI");
			sodium06CreateScreen = sod06.getMethod("createScreen", Screen.class);
		} catch (Throwable ignored) {
		}

		// Embeddium (NeoForge Sodium fork)
		try {
			final Class<?> emb = Class.forName("org.embeddedt.embeddium.gui.EmbeddiumVideoOptionsScreen");
			embeddiumScreenCtor = emb.getConstructor(Screen.class);
		} catch (Throwable ignored) {
		}

		// Iris / Oculus Shaders
		try {
			final Class<?> iris = Class.forName("net.irisshaders.iris.gui.screen.ShaderPackScreen");
			irisShaderScreenCtor = iris.getConstructor(Screen.class);
		} catch (Throwable ignored) {
		}

		cachedEngine = buildEngineInfo();
	}

	private static EngineInfo buildEngineInfo() {
		if (!hasVideoEngineInternal()) {
			return null;
		}
		final String modId;
		final String defaultName;
		if (rsoScreenCtor != null && !isModLoaded("embeddium")) {
			modId = isModLoaded("sodium") ? "sodium" : "reeses-sodium-options";
			defaultName = "Sodium Video Settings";
		} else if (sodium07CreateScreen != null || sodium06CreateScreen != null) {
			modId = "sodium";
			defaultName = "Sodium Video Settings";
		} else {
			modId = "embeddium";
			defaultName = "Embeddium Video Settings";
		}
		final String version = getModVersion(modId);
		final List<IntegratedLayer> layers = discoverIntegratedLayers(modId);
		return new EngineInfo(modId, defaultName, version, Collections.unmodifiableList(layers));
	}

	private static boolean hasVideoEngineInternal() {
		return rsoScreenCtor != null || sodium07CreateScreen != null
			|| sodium06CreateScreen != null || embeddiumScreenCtor != null;
	}

	public static boolean hasVideoEngine() {
		ensureInit();
		return cachedEngine != null;
	}

	public static EngineInfo getActiveEngine() {
		ensureInit();
		return cachedEngine;
	}

	public static boolean hasIrisShaders() {
		ensureInit();
		return irisShaderScreenCtor != null;
	}

	public static boolean isIntegratedLayerMod(final String modId) {
		ensureInit();
		if (cachedEngine == null || modId == null) {
			return false;
		}
		final String norm = normalizeModId(modId);
		for (IntegratedLayer layer : cachedEngine.integratedLayers()) {
			if (norm.equals(normalizeModId(layer.modId())) || norm.equals(normalizeModId(layer.sodiumConfigId()))) {
				return true;
			}
		}
		return false;
	}

	public static boolean openVideoEngine(final Minecraft mc, final Screen parent) {
		return openVideoEngineForMod(mc, parent, null);
	}

	/**
	 * Opens the active Render Engine UI (Reese's Sodium Options, Sodium, or Embeddium),
	 * focusing directly on {@code targetConfigId}'s tab when provided.
	 */
	public static boolean openVideoEngineForMod(final Minecraft mc, final Screen parent, final String targetConfigId) {
		ensureInit();
		if (mc == null) {
			return false;
		}
		try {
			// 1. Reese's Sodium Options — open screen, then switch TabFrame straight to target mod's first tab
			if (rsoScreenCtor != null) {
				final Object screen = rsoScreenCtor.newInstance(parent);
				if (screen instanceof Screen s) {
					VermeilScreens.openVanilla(mc, s);
					if (targetConfigId != null && !targetConfigId.isBlank()) {
						selectRsoTab(s, targetConfigId);
					}
					return true;
				}
			}

			// 2. Stock Sodium 0.7/0.8/0.9+ — use 2-arg createScreen(parent, OptionPage) to focus target tab
			if (sodium07CreateScreen != null) {
				Object screen = null;
				if (targetConfigId != null && !targetConfigId.isBlank() && sodium07CreateScreenWithPage != null) {
					final Object targetPage = findFirstSodiumOptionPage(targetConfigId);
					if (targetPage != null) {
						screen = sodium07CreateScreenWithPage.invoke(null, parent, targetPage);
					}
				}
				if (screen == null) {
					screen = sodium07CreateScreen.invoke(null, parent);
				}
				if (screen instanceof Screen s) {
					VermeilScreens.openVanilla(mc, s);
					return true;
				}
			}

			// 3. Sodium 0.6
			if (sodium06CreateScreen != null) {
				final Object screen = sodium06CreateScreen.invoke(null, parent);
				if (screen instanceof Screen s) {
					VermeilScreens.openVanilla(mc, s);
					return true;
				}
			}

			// 4. Embeddium
			if (embeddiumScreenCtor != null) {
				final Object screen = embeddiumScreenCtor.newInstance(parent);
				if (screen instanceof Screen s) {
					VermeilScreens.openVanilla(mc, s);
					return true;
				}
			}
		} catch (Throwable t) {
			VermeilMod.LOGGER.warn("Could not open external Render Engine Video Settings screen", t);
		}
		return false;
	}

	private static void selectRsoTab(final Screen rsoScreen, final String targetConfigId) {
		if (rsoGetTabFrame == null || rsoTabFrameGetTabs == null || rsoTabFrameSetTab == null
			|| rsoTabGetModOptions == null || sodiumModConfigId == null) {
			return;
		}
		try {
			final Object tabFrame = rsoGetTabFrame.invoke(rsoScreen);
			if (tabFrame == null) {
				return;
			}
			final List<?> tabs = (List<?>) rsoTabFrameGetTabs.invoke(tabFrame);
			if (tabs == null) {
				return;
			}
			final String targetNorm = normalizeModId(targetConfigId);
			for (Object tab : tabs) {
				final Object modOpts = rsoTabGetModOptions.invoke(tab);
				if (modOpts == null) {
					continue;
				}
				final Object idObj = sodiumModConfigId.invoke(modOpts);
				if (idObj instanceof String cfgId && normalizeModId(cfgId).equals(targetNorm)) {
					rsoTabFrameSetTab.invoke(tabFrame, Optional.of(tab));
					return;
				}
			}
		} catch (Throwable t) {
			VermeilMod.LOGGER.debug("Could not focus RSO tab for '{}'", targetConfigId, t);
		}
	}

	private static Object findFirstSodiumOptionPage(final String targetConfigId) {
		if (sodiumConfigField == null || sodiumGetModOptions == null || sodiumOptionPageClass == null) {
			return null;
		}
		try {
			final Object cfg = sodiumConfigField.get(null);
			if (cfg == null) {
				return null;
			}
			final List<?> modList = (List<?>) sodiumGetModOptions.invoke(cfg);
			if (modList == null) {
				return null;
			}
			final String targetNorm = normalizeModId(targetConfigId);
			for (Object mod : modList) {
				final Object idObj = sodiumModConfigId.invoke(mod);
				if (idObj instanceof String cfgId && normalizeModId(cfgId).equals(targetNorm)) {
					final List<?> pages = (List<?>) sodiumModPages.invoke(mod);
					if (pages != null) {
						for (Object p : pages) {
							if (sodiumOptionPageClass.isInstance(p)) {
								return p;
							}
						}
					}
					return null;
				}
			}
		} catch (Throwable ignored) {
		}
		return null;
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

	private static List<IntegratedLayer> discoverIntegratedLayers(final String engineModId) {
		final Map<String, IntegratedLayer> found = new LinkedHashMap<>();

		// 1. Exact source of truth: Sodium's live ConfigManager.CONFIG.getModOptions()
		//    Only includes mods that actually registered at least 1 real settings page inside Sodium!
		if (sodiumConfigField != null && sodiumGetModOptions != null) {
			try {
				final Object cfg = sodiumConfigField.get(null);
				if (cfg != null) {
					final List<?> modList = (List<?>) sodiumGetModOptions.invoke(cfg);
					if (modList != null) {
						for (Object mod : modList) {
							final String cfgId = safeStr(sodiumModConfigId.invoke(mod));
							if (cfgId.isBlank() || cfgId.equalsIgnoreCase(engineModId)
								|| cfgId.equalsIgnoreCase("sodium") || cfgId.equalsIgnoreCase("vermeil")) {
								continue;
							}
							final List<?> pages = (List<?>) sodiumModPages.invoke(mod);
							if (pages == null || pages.isEmpty()) {
								continue;
							}
							final String sodName = safeStr(sodiumModName.invoke(mod));
							final String sodVer = safeStr(sodiumModVersion.invoke(mod));
							final String resolvedModId = resolveLoaderModId(cfgId);
							final String displayName = !sodName.isBlank() ? sodName : getModDisplayName(resolvedModId, cfgId);
							final String ver = !sodVer.isBlank() ? sodVer : getModVersion(resolvedModId);
							final String desc = getModDescription(resolvedModId);
							found.putIfAbsent(normalizeModId(cfgId), new IntegratedLayer(resolvedModId, cfgId, displayName, ver, desc));
						}
					}
				}
			} catch (Throwable ignored) {
			}
		}

		// 2. Fallback (only when live ConfigManager is absent, e.g. older Sodium 0.6):
		//    Read official "sodium:config_api_user" entrypoints + Iris shaders (zero speculative guessing!)
		if (found.isEmpty()) {
			//? if fabric {
			try {
				final List<EntrypointContainer<Object>> containers =
					FabricLoader.getInstance().getEntrypointContainers("sodium:config_api_user", Object.class);
				for (EntrypointContainer<Object> c : containers) {
					final ModMetadata meta = c.getProvider().getMetadata();
					final String id = meta.getId();
					if (id != null && !id.equals(engineModId) && !id.equals("sodium") && !id.equals("vermeil")) {
						final String name = meta.getName() != null && !meta.getName().isBlank() ? meta.getName() : id;
						final String ver = meta.getVersion() != null ? meta.getVersion().getFriendlyString() : "";
						final String desc = firstSentence(meta.getDescription());
						found.putIfAbsent(normalizeModId(id), new IntegratedLayer(id, id, name, ver, desc));
					}
				}
			} catch (Throwable ignored) {
			}
			//?}
			if (hasIrisShaders() && isModLoaded("iris") && !found.containsKey("iris")) {
				found.put("iris", new IntegratedLayer(
					"iris", "iris", getModDisplayName("iris", "Iris"), getModVersion("iris"),
					"Load, toggle & configure shader packs live"
				));
			}
		}

		final List<IntegratedLayer> sorted = new ArrayList<>(found.values());
		sorted.sort((a, b) -> {
			final boolean aIris = "iris".equals(a.modId()) || "oculus".equals(a.modId());
			final boolean bIris = "iris".equals(b.modId()) || "oculus".equals(b.modId());
			if (aIris != bIris) return aIris ? -1 : 1;
			return a.displayName().compareToIgnoreCase(b.displayName());
		});
		return sorted;
	}

	private static String resolveLoaderModId(final String configId) {
		if (isModLoaded(configId)) {
			return configId;
		}
		final String norm = normalizeModId(configId);
		//? if fabric {
		for (ModContainer m : FabricLoader.getInstance().getAllMods()) {
			final String id = m.getMetadata().getId();
			if (normalizeModId(id).equals(norm)) {
				return id;
			}
		}
		//?}
		//? if neoforge {
		/*for (IModInfo info : ModList.get().getMods()) {
			final String id = info.getModId();
			if (normalizeModId(id).equals(norm)) {
				return id;
			}
		}
		*///?}
		return configId;
	}

	private static String normalizeModId(final String raw) {
		if (raw == null) {
			return "";
		}
		return raw.toLowerCase(Locale.ROOT).replace('-', '_');
	}

	private static String safeStr(final Object obj) {
		return obj instanceof String s ? s : "";
	}

	private static String firstSentence(final String raw) {
		if (raw == null || raw.isBlank()) {
			return "Configured inside Sodium Video Settings";
		}
		final String clean = raw.replace('\r', ' ').replace('\n', ' ').trim();
		final int dot = clean.indexOf(". ");
		if (dot > 12 && dot < 72) {
			return clean.substring(0, dot + 1);
		}
		return clean;
	}

	private static boolean isModLoaded(final String modId) {
		//? if fabric {
		return FabricLoader.getInstance().isModLoaded(modId);
		//?}
		//? if neoforge {
		/*return ModList.get().isLoaded(modId);
		*///?}
	}

	private static String getModDisplayName(final String modId, final String fallback) {
		//? if fabric {
		return FabricLoader.getInstance().getModContainer(modId)
			.map(m -> m.getMetadata().getName() != null && !m.getMetadata().getName().isBlank() ? m.getMetadata().getName() : fallback)
			.orElse(fallback);
		//?}
		//? if neoforge {
		/*return ModList.get().getModContainerById(modId)
			.map(c -> c.getModInfo().getDisplayName() != null && !c.getModInfo().getDisplayName().isBlank() ? c.getModInfo().getDisplayName() : fallback)
			.orElse(fallback);
		*///?}
	}

	private static String getModVersion(final String modId) {
		//? if fabric {
		return FabricLoader.getInstance().getModContainer(modId)
			.map(m -> m.getMetadata().getVersion() != null ? m.getMetadata().getVersion().getFriendlyString() : "")
			.orElse("");
		//?}
		//? if neoforge {
		/*return ModList.get().getModContainerById(modId)
			.map(c -> c.getModInfo().getVersion() != null ? c.getModInfo().getVersion().toString() : "")
			.orElse("");
		*///?}
	}

	private static String getModDescription(final String modId) {
		//? if fabric {
		return FabricLoader.getInstance().getModContainer(modId)
			.map(m -> firstSentence(m.getMetadata().getDescription()))
			.orElse("Configured inside Sodium Video Settings");
		//?}
		//? if neoforge {
		/*return ModList.get().getModContainerById(modId)
			.map(c -> firstSentence(c.getModInfo().getDescription()))
			.orElse("Configured inside Sodium Video Settings");
		*///?}
	}
}
