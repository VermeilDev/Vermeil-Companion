package com.vermeil.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.vermeil.VermeilMod;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
//? if fabric {
import net.fabricmc.loader.api.FabricLoader;
//?}
//? if neoforge {
/*import net.neoforged.fml.loading.FMLPaths;
*///?}
import net.minecraft.util.Util;

/**
 * Cached, thread-safe read/write store for {@code <vermeil.dataDir>/vermeil-settings.json}.
 *
 * <p>All reads hit an in-memory snapshot so render and tick loops perform zero disk I/O.
 * Changes write asynchronously on {@code Util.ioPool()} while preserving unknown keys,
 * and {@link #tickSync()} checks the file mtime once per second to pick up live theme or
 * cape updates from Vermeil Launcher.
 */
public final class VermeilSettingsStore {
	private static final String DATA_DIR_PROPERTY = "vermeil.dataDir";
	private static final String SETTINGS_FILE = "vermeil-settings.json";
	private static final int POLL_INTERVAL_TICKS = 20;

	private static final Object LOCK = new Object();
	private static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().create();
	private static JsonObject cache;
	private static volatile Snapshot snap;
	private static long lastLoadedMtime = -1L;
	private static long lastSavedMtime = -1L;
	private static String launcherConfigTheme;
	private static long lastLauncherConfigMtime = -1L;
	private static int pollTicks;
	private static volatile boolean polling;

	/** Lock-free immutable snapshot read on hot render/tick paths (zero locks, zero JSON lookups per frame). */
	private record Snapshot(
		String themeId,
		int accentColor,
		int accentShelfColor,
		boolean capeEnabled,
		float fovEffectsScale,
		boolean customTitleScreen,
		boolean darkSplash,
		boolean lobbyMusic,
		String lobbyMusicTrack,
		String titleScene,
		boolean menuEmbers,
		boolean titlePlayer,
		boolean directVideoEngine,
		boolean zoomEnabled,
		int zoomFov,
		boolean fullbright,
		boolean lowFire,
		float damageTiltScale,
		boolean hudEnabled,
		boolean hudShowFps,
		boolean hudShowCoords,
		boolean hudShowFacing,
		boolean hudShowBiome,
		boolean hudShowTime
	) {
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
		final JsonObject root = ensureLoaded();
		final JsonObject themeObj = section(root, "theme");
		String companionId = null;
		if (themeObj != null && themeObj.has("id")) {
			try {
				final String s = themeObj.get("id").getAsString();
				if (s != null && !s.isBlank()) {
					companionId = s;
				}
			} catch (RuntimeException ignored) {
			}
		}
		final boolean preferLauncher = launcherConfigTheme != null && !launcherConfigTheme.isBlank()
			&& (companionId == null || lastLauncherConfigMtime >= lastLoadedMtime);
		final String themeId = preferLauncher
			? launcherConfigTheme
			: (companionId != null ? companionId : "neon-aurora");
		final com.vermeil.client.gui.VermeilTheme.Palette pal =
			com.vermeil.client.gui.VermeilTheme.paletteFor(themeId);

		int accent = pal.accent();
		if (!preferLauncher && themeObj != null && themeObj.has("accent")) {
			try {
				final int parsed = parseHexColor(themeObj.get("accent").getAsString(), -1);
				if (parsed != -1) {
					accent = parsed;
				}
			} catch (RuntimeException ignored) {
			}
		}
		int accentShelf = pal.accentShelf();
		if (!preferLauncher && themeObj != null && themeObj.has("accentShelf")) {
			try {
				final int parsed = parseHexColor(themeObj.get("accentShelf").getAsString(), -1);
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
			readBoolLocked(root, "titleScreen", "darkSplash", true),
			readBoolLocked(root, "titleScreen", "lobbyMusic", true),
			readStringLocked(root, "titleScreen", "lobbyMusicTrack", "twilight_shrine"),
			rawScene,
			readBoolLocked(root, "titleScreen", "embers", true),
			readBoolLocked(root, "titleScreen", "showPlayer", true),
			readBoolLocked(root, "interface", "directVideoEngine", false),
			readBoolLocked(root, "qol", "zoomEnabled", true),
			(int) clamp(readFloatLocked(root, "qol", "zoomFov", 22.0F), 10.0F, 50.0F),
			readBoolLocked(root, "qol", "fullbright", false),
			readBoolLocked(root, "qol", "lowFire", false),
			clamp(readFloatLocked(root, "qol", "damageTiltScale", 1.0F), 0.0F, 1.0F),
			readBoolLocked(root, "hud", "enabled", false),
			readBoolLocked(root, "hud", "showFps", true),
			readBoolLocked(root, "hud", "showCoords", true),
			readBoolLocked(root, "hud", "showFacing", true),
			readBoolLocked(root, "hud", "showBiome", false),
			readBoolLocked(root, "hud", "showTime", false)
		);
	}

	private VermeilSettingsStore() {
	}

	public static Path dataDir() {
		String override = System.getProperty(DATA_DIR_PROPERTY);
		if (override != null && !override.isBlank()) {
			return Path.of(override);
		}
		//? if fabric {
		return FabricLoader.getInstance().getGameDir().resolve("vermeil");
		//?}
		//? if neoforge {
		/*return FMLPaths.GAMEDIR.get().resolve("vermeil");
		*///?}
	}

	public static Path scenesDir() {
		return dataDir().resolve("scenes");
	}

	public static Path customSceneFile() {
		return scenesDir().resolve("custom.png");
	}

	/** Periodic async mtime check called from client tick to pick up live launcher updates. */
	public static void tickSync() {
		if (++pollTicks < POLL_INTERVAL_TICKS || polling) {
			return;
		}
		pollTicks = 0;
		polling = true;
		CompletableFuture.runAsync(() -> {
			try {
				Path f = file();
				if (Files.isRegularFile(f)) {
					long mtime = Files.getLastModifiedTime(f).toMillis();
					if (mtime != lastLoadedMtime && mtime != lastSavedMtime) {
						JsonObject fresh = readFromDisk(f);
						synchronized (LOCK) {
							cache = fresh;
							lastLoadedMtime = mtime;
							snap = buildSnapshotLocked();
						}
					}
				}
				// Also watch parent launcher's config.json so theme switches sync live immediately!
				Path cfg = launcherConfigFile();
				if (cfg != null && Files.isRegularFile(cfg)) {
					long cfgMtime = Files.getLastModifiedTime(cfg).toMillis();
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
				// Best-effort sync
			} finally {
				polling = false;
			}
		}, Util.ioPool());
	}

	// ───────────────────────── Theme ─────────────────────────

	public static String getThemeId() {
		return snapshot().themeId();
	}

	public static int getAccentColor() {
		return snapshot().accentColor();
	}

	public static int getAccentShelfColor() {
		return snapshot().accentShelfColor();
	}

	// ───────────────────────── Cape ─────────────────────────

	public static boolean isCapeEnabled() {
		return snapshot().capeEnabled();
	}

	public static void setCapeEnabled(final boolean enabled) {
		setBool("cape", "enabled", enabled);
	}

	// ───────────────────────── FOV Effects ─────────────────────────

	public static float getFovEffectsScale() {
		return snapshot().fovEffectsScale();
	}

	public static void setFovEffectsScale(final float scale) {
		synchronized (LOCK) {
			JsonObject root = ensureLoaded();
			root.addProperty("fovEffectsScale", clamp(scale, 0.0F, 1.0F));
			snap = buildSnapshotLocked();
			saveAsync(root.deepCopy());
		}
	}

	// ───────────────────────── Title Screen ─────────────────────────

	public static boolean isCustomTitleScreenEnabled() {
		return snapshot().customTitleScreen();
	}

	public static void setCustomTitleScreenEnabled(final boolean enabled) {
		setBool("titleScreen", "enabled", enabled);
	}

	public static boolean isDarkSplashEnabled() {
		return snapshot().darkSplash();
	}

	public static void setDarkSplashEnabled(final boolean enabled) {
		setBool("titleScreen", "darkSplash", enabled);
	}

	public static boolean isLobbyMusicEnabled() {
		return snapshot().lobbyMusic();
	}

	public static void setLobbyMusicEnabled(final boolean enabled) {
		setBool("titleScreen", "lobbyMusic", enabled);
	}

	public static String getLobbyMusicTrack() {
		return snapshot().lobbyMusicTrack();
	}

	public static void setLobbyMusicTrack(final String trackId) {
		setString("titleScreen", "lobbyMusicTrack", trackId);
	}

	/** Live 3D diorama id ("cherry-grove", "snowy-village", "lush-cave") or "panorama". */
	public static String getTitleScene() {
		return snapshot().titleScene();
	}

	public static void setTitleScene(final String scene) {
		setString("titleScreen", "scene", scene);
	}

	public static boolean isMenuEmbersEnabled() {
		return snapshot().menuEmbers();
	}

	public static void setMenuEmbersEnabled(final boolean enabled) {
		setBool("titleScreen", "embers", enabled);
	}

	public static boolean isTitlePlayerEnabled() {
		return snapshot().titlePlayer();
	}

	public static void setTitlePlayerEnabled(final boolean enabled) {
		setBool("titleScreen", "showPlayer", enabled);
	}

	public static boolean isDirectVideoEngineEnabled() {
		return snapshot().directVideoEngine();
	}

	public static void setDirectVideoEngineEnabled(final boolean enabled) {
		setBool("interface", "directVideoEngine", enabled);
	}

	// ───────────────────────── QoL ─────────────────────────

	public static boolean isZoomEnabled() {
		return snapshot().zoomEnabled();
	}

	public static void setZoomEnabled(final boolean enabled) {
		setBool("qol", "zoomEnabled", enabled);
	}

	public static int getZoomFov() {
		return snapshot().zoomFov();
	}

	public static void setZoomFov(final int fov) {
		setFloat("qol", "zoomFov", clamp(fov, 10.0F, 50.0F));
	}

	public static boolean isFullbrightEnabled() {
		return snapshot().fullbright();
	}

	public static void setFullbrightEnabled(final boolean enabled) {
		setBool("qol", "fullbright", enabled);
	}

	public static boolean isLowFireEnabled() {
		return snapshot().lowFire();
	}

	public static void setLowFireEnabled(final boolean enabled) {
		setBool("qol", "lowFire", enabled);
	}

	public static float getDamageTiltScale() {
		return snapshot().damageTiltScale();
	}

	public static void setDamageTiltScale(final float scale) {
		setFloat("qol", "damageTiltScale", clamp(scale, 0.0F, 1.0F));
	}

	// ───────────────────────── Minimal HUD ─────────────────────────

	public static boolean isHudEnabled() {
		return snapshot().hudEnabled();
	}

	public static void setHudEnabled(final boolean enabled) {
		setBool("hud", "enabled", enabled);
	}

	public static boolean isHudShowFps() {
		return snapshot().hudShowFps();
	}

	public static void setHudShowFps(final boolean enabled) {
		setBool("hud", "showFps", enabled);
	}

	public static boolean isHudShowCoords() {
		return snapshot().hudShowCoords();
	}

	public static void setHudShowCoords(final boolean enabled) {
		setBool("hud", "showCoords", enabled);
	}

	public static boolean isHudShowFacing() {
		return snapshot().hudShowFacing();
	}

	public static void setHudShowFacing(final boolean enabled) {
		setBool("hud", "showFacing", enabled);
	}

	public static boolean isHudShowBiome() {
		return snapshot().hudShowBiome();
	}

	public static void setHudShowBiome(final boolean enabled) {
		setBool("hud", "showBiome", enabled);
	}

	public static boolean isHudShowTime() {
		return snapshot().hudShowTime();
	}

	public static void setHudShowTime(final boolean enabled) {
		setBool("hud", "showTime", enabled);
	}

	// ───────────────────────── Internal JSON Helpers ─────────────────────────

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
			saveAsync(root.deepCopy());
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
			saveAsync(root.deepCopy());
		}
	}

	private static String readStringLocked(final JsonObject root, final String section, final String key, final String fallback) {
		JsonObject obj = section(root, section);
		if (obj != null && obj.has(key)) {
			try {
				String s = obj.get(key).getAsString();
				if (s != null && !s.isBlank()) {
					return s;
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
			saveAsync(root.deepCopy());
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
			Path f = file();
			cache = readFromDisk(f);
			try {
				if (Files.isRegularFile(f)) {
					lastLoadedMtime = Files.getLastModifiedTime(f).toMillis();
				}
			} catch (Exception ignored) {
			}
			Path cfg = launcherConfigFile();
			if (cfg != null && Files.isRegularFile(cfg)) {
				try {
					launcherConfigTheme = readLauncherConfigTheme(cfg);
					lastLauncherConfigMtime = Files.getLastModifiedTime(cfg).toMillis();
				} catch (Exception ignored) {
				}
			}
		}
		return cache;
	}

	private static Path launcherConfigFile() {
		Path parent = dataDir().getParent();
		return parent != null ? parent.resolve("config.json") : null;
	}

	private static String readLauncherConfigTheme(final Path cfg) {
		try (Reader reader = Files.newBufferedReader(cfg, StandardCharsets.UTF_8)) {
			JsonElement parsed = JsonParser.parseReader(reader);
			if (parsed != null && parsed.isJsonObject()) {
				JsonElement themeEl = parsed.getAsJsonObject().get("theme");
				if (themeEl != null && themeEl.isJsonPrimitive()) {
					String id = themeEl.getAsString();
					if (id != null && !id.isBlank()) {
						return id.trim().toLowerCase();
					}
				}
			}
		} catch (Exception ignored) {
		}
		return null;
	}

	private static JsonObject readFromDisk(final Path f) {
		if (Files.isRegularFile(f)) {
			try (Reader reader = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
				JsonElement parsed = JsonParser.parseReader(reader);
				if (parsed != null && parsed.isJsonObject()) {
					return parsed.getAsJsonObject();
				}
			} catch (Exception e) {
				VermeilMod.LOGGER.warn("Failed to read {}; using defaults.", f, e);
			}
		}
		return new JsonObject();
	}

	private static void saveAsync(final JsonObject snapshot) {
		CompletableFuture.runAsync(() -> {
			Path f = file();
			try {
				if (f.getParent() != null) {
					Files.createDirectories(f.getParent());
				}
				try (Writer writer = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
					PRETTY_GSON.toJson(snapshot, writer);
				}
				lastSavedMtime = Files.getLastModifiedTime(f).toMillis();
				lastLoadedMtime = lastSavedMtime;
			} catch (Exception e) {
				VermeilMod.LOGGER.error("Failed to write {}; in-game change not saved.", f, e);
			}
		}, Util.ioPool());
	}

	private static Path file() {
		return dataDir().resolve(SETTINGS_FILE);
	}

	private static float clamp(final float v, final float lo, final float hi) {
		return Math.max(lo, Math.min(hi, v));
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
