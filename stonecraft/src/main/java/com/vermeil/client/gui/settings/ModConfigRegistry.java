package com.vermeil.client.gui.settings;

import com.mojang.blaze3d.platform.NativeImage;
import com.vermeil.VermeilMod;
import com.vermeil.client.gui.VermeilDraw;
import com.vermeil.client.gui.VermeilScreens;
import java.io.InputStream;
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
//? if neoforge {
/*import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforgespi.language.IModInfo;
*///?}
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

/**
 * Unified cross-loader mod configuration discovery and icon loader:
 * <ul>
 *   <li><b>Fabric</b>: discovers configurable mods via ModMenu, first-class Render Engine / Iris bridges,
 *       and tags mods whose settings live inside Sodium's {@code ConfigEntryPoint} layers.</li>
 *   <li><b>NeoForge</b>: discovers configurable mods via native {@code IConfigScreenFactory} and loads
 *       each mod's real {@code logoFile} icon directly from its {@code IModFile}.</li>
 * </ul>
 */
public final class ModConfigRegistry {
	public record ModConfigEntry(
		String id,
		String name,
		String version,
		String description,
		boolean hostedInVideoEngine
	) {
	}

	private static boolean initialized;
	private static Method modMenuHasConfig;
	private static Method modMenuGetConfig;
	private static final Map<String, Identifier> CACHED_ICONS = new HashMap<>();

	private ModConfigRegistry() {
	}

	private static void ensureInit() {
		if (initialized) {
			return;
		}
		initialized = true;
		//? if fabric {
		try {
			final Class<?> mm = Class.forName("com.terraformersmc.modmenu.ModMenu");
			modMenuHasConfig = mm.getMethod("hasConfigScreen", String.class);
			modMenuGetConfig = mm.getMethod("getConfigScreen", String.class, Screen.class);
		} catch (Throwable ignored) {
		}
		//?}
	}

	public static boolean openModConfig(final Minecraft mc, final String modId, final Screen parent) {
		ensureInit();
		if (mc == null || modId == null) {
			return false;
		}
		if (("sodium".equals(modId) || "embeddium".equals(modId) || "reeses-sodium-options".equals(modId))
			&& VideoEngineDetector.openVideoEngine(mc, parent)) {
			return true;
		}
		if ("iris".equals(modId) && VideoEngineDetector.openIrisShaders(mc, parent)) {
			return true;
		}

		//? if fabric {
		if (modMenuGetConfig != null) {
			try {
				final Object screen = modMenuGetConfig.invoke(null, modId, parent);
				if (screen instanceof Screen s) {
					VermeilScreens.openVanilla(mc, s);
					return true;
				}
			} catch (Throwable t) {
				VermeilMod.LOGGER.warn("Could not open ModMenu config screen for mod '{}'", modId, t);
			}
		}
		//?}

		//? if neoforge {
		/*try {
			final Optional<? extends ModContainer> containerOpt = ModList.get().getModContainerById(modId);
			if (containerOpt.isPresent()) {
				final ModContainer container = containerOpt.get();
				final Optional<IConfigScreenFactory> factory = IConfigScreenFactory.getForMod(container.getModInfo());
				if (factory.isPresent()) {
					final Screen screen = factory.get().createScreen(container, parent);
					if (screen != null) {
						VermeilScreens.openVanilla(mc, screen);
						return true;
					}
				}
			}
		} catch (Throwable t) {
			VermeilMod.LOGGER.warn("Could not open NeoForge config screen for mod '{}'", modId, t);
		}
		*///?}

		// Fallback: if this mod's settings are hosted inside Sodium/Embeddium, open the active engine focused on it
		if (VideoEngineDetector.isIntegratedLayerMod(modId)) {
			return VideoEngineDetector.openVideoEngineForMod(mc, parent, modId);
		}
		return false;
	}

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
			boolean hasDirectConfig = false;
			if ("sodium".equals(id) && VideoEngineDetector.hasVideoEngine()) {
				hasDirectConfig = true;
			} else if ("iris".equals(id) && VideoEngineDetector.hasIrisShaders()) {
				hasDirectConfig = true;
			} else if (modMenuHasConfig != null) {
				try {
					hasDirectConfig = Boolean.TRUE.equals(modMenuHasConfig.invoke(null, id));
				} catch (Throwable ignored) {
				}
			}
			final boolean inVideoEngine = VideoEngineDetector.isIntegratedLayerMod(id);
			if (!hasDirectConfig && !inVideoEngine) {
				continue;
			}
			final String name = meta.getName() != null && !meta.getName().isBlank() ? meta.getName() : id;
			final String ver = meta.getVersion() != null ? meta.getVersion().getFriendlyString() : "";
			final String desc = firstSentence(meta.getDescription());
			list.add(new ModConfigEntry(id, name, ver, desc, inVideoEngine && !hasDirectConfig));
		}
		//?}

		//? if neoforge {
		/*for (IModInfo info : ModList.get().getMods()) {
			final String id = info.getModId();
			if (id == null || id.equals("minecraft") || id.equals("neoforge")
				|| id.equals("java") || id.equals("vermeil")) {
				continue;
			}
			boolean hasDirectConfig = false;
			if (("sodium".equals(id) || "embeddium".equals(id)) && VideoEngineDetector.hasVideoEngine()) {
				hasDirectConfig = true;
			} else if ("iris".equals(id) && VideoEngineDetector.hasIrisShaders()) {
				hasDirectConfig = true;
			} else {
				try {
					hasDirectConfig = IConfigScreenFactory.getForMod(info).isPresent();
				} catch (Throwable ignored) {
				}
			}
			final boolean inVideoEngine = VideoEngineDetector.isIntegratedLayerMod(id);
			if (!hasDirectConfig && !inVideoEngine) {
				continue;
			}
			final String name = info.getDisplayName() != null && !info.getDisplayName().isBlank() ? info.getDisplayName() : id;
			final String ver = info.getVersion() != null ? info.getVersion().toString() : "";
			final String desc = firstSentence(info.getDescription());
			list.add(new ModConfigEntry(id, name, ver, desc, inVideoEngine && !hasDirectConfig));
		}
		*///?}

		list.sort(Comparator
			.comparingInt((ModConfigEntry e) -> {
				if ("sodium".equals(e.id()) || "embeddium".equals(e.id())) return 0;
				if ("iris".equals(e.id())) return 1;
				return e.hostedInVideoEngine() ? 2 : 3;
			})
			.thenComparing(e -> e.name().toLowerCase(Locale.ROOT)));
		return list;
	}

	/** Loads and caches a mod's real PNG icon on both Fabric and NeoForge. */
	public static Identifier getModIcon(final Minecraft mc, final String modId) {
		if (mc == null || modId == null) {
			return null;
		}
		if (CACHED_ICONS.containsKey(modId)) {
			return CACHED_ICONS.get(modId);
		}
		Identifier loaded = null;

		//? if fabric {
		final Optional<ModContainer> opt = FabricLoader.getInstance().getModContainer(modId);
		if (opt.isPresent()) {
			final Path iconPath = resolveFabricIconPath(opt.get());
			if (iconPath != null && Files.isRegularFile(iconPath)) {
				try (InputStream in = Files.newInputStream(iconPath)) {
					loaded = registerIconTexture(mc, modId, NativeImage.read(in));
				} catch (Exception e) {
					VermeilMod.LOGGER.debug("Failed to load Fabric mod icon for '{}'", modId, e);
				}
			}
		}
		//?}

		//? if neoforge {
		/*final Optional<? extends ModContainer> opt = ModList.get().getModContainerById(modId);
		if (opt.isPresent()) {
			final IModInfo info = opt.get().getModInfo();
			final Optional<String> logo = info.getLogoFile();
			if (logo.isPresent() && !logo.get().isBlank()
				&& info.getOwningFile() != null && info.getOwningFile().getFile() != null) {
				try (InputStream in = info.getOwningFile().getFile().getContents().openFile(logo.get())) {
					if (in != null) {
						loaded = registerIconTexture(mc, modId, NativeImage.read(in));
					}
				} catch (Exception e) {
					VermeilMod.LOGGER.debug("Failed to load NeoForge mod icon for '{}'", modId, e);
				}
			}
		}
		*///?}

		CACHED_ICONS.put(modId, loaded);
		return loaded;
	}

	private static Identifier registerIconTexture(final Minecraft mc, final String modId, final NativeImage img) {
		final String safe = sanitizeId(modId);
		final Identifier texId = Identifier.fromNamespaceAndPath("vermeil", "mod_icon/" + safe);
		VermeilDraw.registerDynamicTexture(mc, texId, "vermeil_mod_icon_" + safe, img);
		return texId;
	}

	//? if fabric {
	private static Path resolveFabricIconPath(final ModContainer mod) {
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
