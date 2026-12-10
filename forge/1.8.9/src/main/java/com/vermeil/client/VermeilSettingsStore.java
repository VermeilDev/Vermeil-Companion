package com.vermeil.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.vermeil.VermeilMod;
import com.vermeil.client.gui.VermeilTheme;
import java.io.File;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import net.minecraft.client.Minecraft;

/**
 * Cached, thread-safe read/write store for {@code <vermeil.dataDir>/vermeil-settings.json}
 * on Minecraft 1.8.9. Matches the modern Stonecraft schema 1-to-1 with a lock-free volatile
 * snapshot on hot render/tick paths and live parent {@code config.json} theme syncing.
 */
public final class VermeilSettingsStore {
	private static final String DATA_DIR_PROPERTY = "vermeil.dataDir";
	private static final String SETTINGS_FILE = "vermeil-settings.json";
	private static final int POLL_INTERVAL_TICKS = 20;

	private static final Object LOCK = new Object();
	private static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final ExecutorService IO_POOL = Executors.newSingleThreadExecutor(new ThreadFactory() {
		@Override
		public Thread newThread(final Runnable r) {
			Thread t = new Thread(r, "Vermeil-Settings-IO");
			t.setDaemon(true);
			return t;
		}
	});

	private static JsonObject cache;
	private static volatile Snapshot snap;
	private static long lastLoadedMtime = -1L;
	private static long lastSavedMtime = -1L;
	private static String launcherConfigTheme;
	private static long lastLauncherConfigMtime = -1L;
	private static int pollTicks;
	private static volatile boolean polling;

	private static final class Snapshot {
		final String themeId;
		final int accentColor;
		final int accentShelfColor;
		final boolean capeEnabled;
		final float fovEffectsScale;
		final boolean customTitleScreen;
		final String titleScene;
		final boolean menuEmbers;
		final boolean titlePlayer;
		final boolean zoomEnabled;
		final int zoomFov;
		final boolean fullbright;
		final boolean lowFire;
		final boolean hudEnabled;
		final boolean hudShowFps;
		final boolean hudShowCoords;
		final boolean hudShowFacing;
		final boolean hudShowBiome;
		final boolean hudShowTime;

		Snapshot(
			final String themeId, final int accentColor, final int accentShelfColor,
			final boolean capeEnabled, final float fovEffectsScale,
			final boolean customTitleScreen, final String titleScene, final boolean menuEmbers, final boolean titlePlayer,
			final boolean zoomEnabled, final int zoomFov, final boolean fullbright, final boolean lowFire,
			final boolean hudEnabled, final boolean hudShowFps, final boolean hudShowCoords,
			final boolean hudShowFacing, final boolean hudShowBiome, final boolean hudShowTime
		) {
			this.themeId = themeId;
			this.accentColor = accentColor;
			this.accentShelfColor = accentShelfColor;
			this.capeEnabled = capeEnabled;
			this.fovEffectsScale = fovEffectsScale;
			this.customTitleScreen = customTitleScreen;
			this.titleScene = titleScene;
			this.menuEmbers = menuEmbers;
			this.titlePlayer = titlePlayer;
			this.zoomEnabled = zoomEnabled;
			this.zoomFov = zoomFov;
			this.fullbright = fullbright;
			this.lowFire = lowFire;
			this.hudEnabled = hudEnabled;
			this.hudShowFps = hudShowFps;
			this.hudShowCoords = hudShowCoords;
			this.hudShowFacing = hudShowFacing;
			this.hudShowBiome = hudShowBiome;
			this.hudShowTime = hudShowTime;
		}
	}

	private VermeilSettingsStore() {
	}

	private static Snapshot snapshot() {
		Snapshot s = snap;
		if (s == null) {
			synchronized (LOCK) {
				if (snap == null) {
					ensureLoaded();
					snap = buildSnapshotLocked();
				}
				s = snap;
			}
		}
		return s;
	}

	private static Snapshot buildSnapshotLocked() {
		JsonObject root = ensureLoaded();
		JsonObject themeObj = section(root, "theme");
		String companionId = null;
		if (themeObj != null && themeObj.has("id")) {
			try {
				String s = themeObj.get("id").getAsString();
				if (s != null && !s.trim().isEmpty()) {
					companionId = s.trim().toLowerCase();
				}
			} catch (RuntimeException ignored) {
			}
		}
		boolean preferLauncher = launcherConfigTheme != null && !launcherConfigTheme.isEmpty()
			&& (companionId == null || lastLauncherConfigMtime >= lastLoadedMtime);
		String themeId = preferLauncher ? launcherConfigTheme : (companionId != null ? companionId : "neon-aurora");
		VermeilTheme.Palette pal = VermeilTheme.paletteFor(themeId);

		int accent = pal.accent;
		if (!preferLauncher && themeObj != null && themeObj.has("accent")) {
			try {
				int parsed = parseHexColor(themeObj.get("accent").getAsString(), -1);
				if (parsed != -1) {
					accent = parsed;
				}
			} catch (RuntimeException ignored) {
			}
		}
		int accentShelf = pal.accentShelf;
		if (!preferLauncher && themeObj != null && themeObj.has("accentShelf")) {
			try {
				int parsed = parseHexColor(themeObj.get("accentShelf").getAsString(), -1);
				if (parsed != -1) {
					accentShelf = parsed;
				}
			} catch (RuntimeException ignored) {
			}
		}

		float fovScale = 1.0F;
		if (root.has("fovEffectsScale")) {
			try {
				fovScale = clamp(root.get("fovEffectsScale").getAsFloat(), 0.0F, 1.0F);
			} catch (RuntimeException ignored) {
			}
		}

		String rawScene = readStringLocked(root, "titleScreen", "scene", "cherry-grove");
		if ("cherry-shrine".equals(rawScene) || "captured".equals(rawScene) || "custom".equals(rawScene)) {
			rawScene = "cherry-grove";
		}

		return new Snapshot(
			themeId,
			accent,
			accentShelf,
			readBoolLocked(root, "cape", "enabled", true),
			fovScale,
			readBoolLocked(root, "titleScreen", "enabled", true),
			rawScene,
			readBoolLocked(root, "titleScreen", "embers", true),
			readBoolLocked(root, "titleScreen", "showPlayer", true),
			readBoolLocked(root, "qol", "zoomEnabled", true),
			(int) clamp(readFloatLocked(root, "qol", "zoomFov", 22.0F), 10.0F, 50.0F),
			readBoolLocked(root, "qol", "fullbright", false),
			readBoolLocked(root, "qol", "lowFire", false),
			readBoolLocked(root, "hud", "enabled", false),
			readBoolLocked(root, "hud", "showFps", true),
			readBoolLocked(root, "hud", "showCoords", true),
			readBoolLocked(root, "hud", "showFacing", true),
			readBoolLocked(root, "hud", "showBiome", false),
			readBoolLocked(root, "hud", "showTime", false)
		);
	}

	public static File dataDir() {
		String override = System.getProperty(DATA_DIR_PROPERTY);
		if (override != null && !override.trim().isEmpty()) {
			return new File(override);
		}
		return new File(Minecraft.getMinecraft().mcDataDir, "vermeil");
	}

	/** Periodic async mtime check called from client tick to pick up live launcher updates. */
	public static void tickSync() {
		if (++pollTicks < POLL_INTERVAL_TICKS || polling) {
			return;
		}
		pollTicks = 0;
		polling = true;
		IO_POOL.execute(new Runnable() {
			@Override
			public void run() {
				try {
					File f = file();
					if (f.isFile()) {
						long mtime = f.lastModified();
						if (mtime != lastLoadedMtime && mtime != lastSavedMtime) {
							JsonObject fresh = readFromDisk(f);
							synchronized (LOCK) {
								cache = fresh;
								lastLoadedMtime = mtime;
								snap = buildSnapshotLocked();
							}
						}
					}
					File cfg = launcherConfigFile();
					if (cfg != null && cfg.isFile()) {
						long cfgMtime = cfg.lastModified();
						if (cfgMtime != lastLauncherConfigMtime) {
							String themeId = readLauncherConfigTheme(cfg);
							synchronized (LOCK) {
								launcherConfigTheme = themeId;
								lastLauncherConfigMtime = cfgMtime;
								snap = buildSnapshotLocked();
							}
						}
					}
				} catch (Exception ignored) {
				} finally {
					polling = false;
				}
			}
		});
	}

	public static String getThemeId() { return snapshot().themeId; }
	public static int getAccentColor() { return snapshot().accentColor; }
	public static int getAccentShelfColor() { return snapshot().accentShelfColor; }

	public static boolean isCapeEnabled() { return snapshot().capeEnabled; }
	public static void setCapeEnabled(final boolean enabled) { setBool("cape", "enabled", enabled); }

	public static float getFovEffectsScale() { return snapshot().fovEffectsScale; }
	public static void setFovEffectsScale(final float scale) {
		synchronized (LOCK) {
			JsonObject root = ensureLoaded();
			root.addProperty("fovEffectsScale", clamp(scale, 0.0F, 1.0F));
			snap = buildSnapshotLocked();
			saveAsync(copyJson(root));
		}
	}

	public static boolean isCustomTitleScreenEnabled() { return snapshot().customTitleScreen; }
	public static void setCustomTitleScreenEnabled(final boolean enabled) { setBool("titleScreen", "enabled", enabled); }

	public static String getTitleScene() { return snapshot().titleScene; }
	public static void setTitleScene(final String scene) { setString("titleScreen", "scene", scene); }

	public static boolean isMenuEmbersEnabled() { return snapshot().menuEmbers; }
	public static void setMenuEmbersEnabled(final boolean enabled) { setBool("titleScreen", "embers", enabled); }

	public static boolean isTitlePlayerEnabled() { return snapshot().titlePlayer; }
	public static void setTitlePlayerEnabled(final boolean enabled) { setBool("titleScreen", "showPlayer", enabled); }

	public static boolean isZoomEnabled() { return snapshot().zoomEnabled; }
	public static void setZoomEnabled(final boolean enabled) { setBool("qol", "zoomEnabled", enabled); }

	public static int getZoomFov() { return snapshot().zoomFov; }
	public static void setZoomFov(final int fov) { setFloat("qol", "zoomFov", clamp(fov, 10.0F, 50.0F)); }

	public static boolean isFullbrightEnabled() { return snapshot().fullbright; }
	public static void setFullbrightEnabled(final boolean enabled) { setBool("qol", "fullbright", enabled); }

	public static boolean isLowFireEnabled() { return snapshot().lowFire; }
	public static void setLowFireEnabled(final boolean enabled) { setBool("qol", "lowFire", enabled); }

	public static boolean isHudEnabled() { return snapshot().hudEnabled; }
	public static void setHudEnabled(final boolean enabled) { setBool("hud", "enabled", enabled); }

	public static boolean isHudShowFps() { return snapshot().hudShowFps; }
	public static void setHudShowFps(final boolean enabled) { setBool("hud", "showFps", enabled); }

	public static boolean isHudShowCoords() { return snapshot().hudShowCoords; }
	public static void setHudShowCoords(final boolean enabled) { setBool("hud", "showCoords", enabled); }

	public static boolean isHudShowFacing() { return snapshot().hudShowFacing; }
	public static void setHudShowFacing(final boolean enabled) { setBool("hud", "showFacing", enabled); }

	public static boolean isHudShowBiome() { return snapshot().hudShowBiome; }
	public static void setHudShowBiome(final boolean enabled) { setBool("hud", "showBiome", enabled); }

	public static boolean isHudShowTime() { return snapshot().hudShowTime; }
	public static void setHudShowTime(final boolean enabled) { setBool("hud", "showTime", enabled); }

	private static boolean readBoolLocked(final JsonObject root, final String section, final String key, final boolean fallback) {
		JsonObject obj = section(root, section);
		if (obj != null && obj.has(key)) {
			try {
				return obj.get(key).getAsBoolean();
			} catch (RuntimeException ignored) {
			}
		}
		return fallback;
	}

	private static void setBool(final String section, final String key, final boolean value) {
		synchronized (LOCK) {
			JsonObject root = ensureLoaded();
			JsonObject obj = ensureSection(root, section);
			obj.addProperty(key, value);
			snap = buildSnapshotLocked();
			saveAsync(copyJson(root));
		}
	}

	private static float readFloatLocked(final JsonObject root, final String section, final String key, final float fallback) {
		JsonObject obj = section(root, section);
		if (obj != null && obj.has(key)) {
			try {
				return obj.get(key).getAsFloat();
			} catch (RuntimeException ignored) {
			}
		}
		return fallback;
	}

	private static void setFloat(final String section, final String key, final float value) {
		synchronized (LOCK) {
			JsonObject root = ensureLoaded();
			JsonObject obj = ensureSection(root, section);
			obj.addProperty(key, value);
			snap = buildSnapshotLocked();
			saveAsync(copyJson(root));
		}
	}

	private static String readStringLocked(final JsonObject root, final String section, final String key, final String fallback) {
		JsonObject obj = section(root, section);
		if (obj != null && obj.has(key)) {
			try {
				String s = obj.get(key).getAsString();
				if (s != null && !s.trim().isEmpty()) {
					return s.trim();
				}
			} catch (RuntimeException ignored) {
			}
		}
		return fallback;
	}

	private static void setString(final String section, final String key, final String value) {
		synchronized (LOCK) {
			JsonObject root = ensureLoaded();
			JsonObject obj = ensureSection(root, section);
			obj.addProperty(key, value);
			snap = buildSnapshotLocked();
			saveAsync(copyJson(root));
		}
	}

	private static JsonObject section(final JsonObject root, final String name) {
		JsonElement el = root.get(name);
		return el != null && el.isJsonObject() ? el.getAsJsonObject() : null;
	}

	private static JsonObject ensureSection(final JsonObject root, final String name) {
		JsonObject obj = section(root, name);
		if (obj == null) {
			obj = new JsonObject();
			root.add(name, obj);
		}
		return obj;
	}

	private static JsonObject ensureLoaded() {
		if (cache == null) {
			File f = file();
			cache = readFromDisk(f);
			if (f.isFile()) {
				lastLoadedMtime = f.lastModified();
			}
			File cfg = launcherConfigFile();
			if (cfg != null && cfg.isFile()) {
				launcherConfigTheme = readLauncherConfigTheme(cfg);
				lastLauncherConfigMtime = cfg.lastModified();
			}
		}
		return cache;
	}

	private static File launcherConfigFile() {
		File parent = dataDir().getParentFile();
		return parent != null ? new File(parent, "config.json") : null;
	}

	private static String readLauncherConfigTheme(final File cfg) {
		try (Reader reader = Files.newBufferedReader(cfg.toPath(), StandardCharsets.UTF_8)) {
			JsonElement parsed = new JsonParser().parse(reader);
			if (parsed != null && parsed.isJsonObject()) {
				JsonElement themeEl = parsed.getAsJsonObject().get("theme");
				if (themeEl != null && themeEl.isJsonPrimitive()) {
					String id = themeEl.getAsString();
					if (id != null && !id.trim().isEmpty()) {
						return id.trim().toLowerCase();
					}
				}
			}
		} catch (Exception ignored) {
		}
		return null;
	}

	private static JsonObject readFromDisk(final File f) {
		if (f.isFile()) {
			try (Reader reader = Files.newBufferedReader(f.toPath(), StandardCharsets.UTF_8)) {
				JsonElement parsed = new JsonParser().parse(reader);
				if (parsed != null && parsed.isJsonObject()) {
					return parsed.getAsJsonObject();
				}
			} catch (Exception e) {
				VermeilMod.LOGGER.warn("Failed to read {}; using defaults.", f, e);
			}
		}
		return new JsonObject();
	}

	/** Gson 2.2.4 bundled with MC 1.8.9 predates JsonObject.deepCopy(); serialize to String cleanly. */
	private static String copyJson(final JsonObject root) {
		return PRETTY_GSON.toJson(root);
	}

	private static void saveAsync(final String serialized) {
		IO_POOL.execute(new Runnable() {
			@Override
			public void run() {
				File f = file();
				File parent = f.getParentFile();
				if (parent != null) {
					parent.mkdirs();
				}
				try (Writer writer = Files.newBufferedWriter(f.toPath(), StandardCharsets.UTF_8)) {
					writer.write(serialized);
					lastSavedMtime = f.lastModified();
					lastLoadedMtime = lastSavedMtime;
				} catch (Exception e) {
					VermeilMod.LOGGER.error("Failed to write {}; in-game change not saved.", f, e);
				}
			}
		});
	}

	private static File file() {
		return new File(dataDir(), SETTINGS_FILE);
	}

	private static float clamp(final float v, final float lo, final float hi) {
		return v < lo ? lo : (v > hi ? hi : v);
	}

	private static int parseHexColor(final String hex, final int fallback) {
		if (hex == null) {
			return fallback;
		}
		String clean = hex.startsWith("#") ? hex.substring(1) : hex;
		if (clean.length() != 6) {
			return fallback;
		}
		try {
			return 0xFF000000 | Integer.parseInt(clean, 16);
		} catch (NumberFormatException ignored) {
			return fallback;
		}
	}
}
