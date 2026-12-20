package com.vermeil.client.audio;

import com.vermeil.VermeilMod;
import com.vermeil.client.VermeilSettingsStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * Lightweight menu-only lobby soundtrack controller for Vermeil Companion.
 *
 * <p>Streams bundled CC0 1.0 Ogg Vorbis tracks through Minecraft's native {@code SoundSource.MUSIC}
 * channel (automatically respecting Master &amp; Music volume sliders), pairs each Title Screen
 * scene with its own signature soundtrack, performs smooth equal-power fade-in / fade-out /
 * crossfade transitions via {@link AbstractTickableSoundInstance}, suppresses overlapping vanilla
 * menu music while active, and drives the Title Screen's floating rotating vinyl player.
 */
public final class VermeilLobbyMusic {
	public record Track(String id, String title, String bpmLabel, Identifier soundId) {
	}

	/**
	 * Tickable music stream with smooth equal-power sine fade-in and cosine fade-out.
	 * Uses {@link #canStartSilent()} so OpenAL never drops a fading-in track at low initial gain.
	 */
	private static final class FadingMusicInstance extends AbstractTickableSoundInstance {
		private final int fadeInTicks;
		private int fadeInElapsed = 0;
		private boolean fadingOut = false;
		private int fadeOutTicks = 1;
		private int fadeOutElapsed = 0;
		private float fadeOutStartVol = 1.0F;

		FadingMusicInstance(final SoundEvent event, final int fadeInTicks) {
			super(event, SoundSource.MUSIC, SoundInstance.createUnseededRandom());
			this.fadeInTicks = Math.max(1, fadeInTicks);
			this.looping = false;
			this.delay = 0;
			this.attenuation = Attenuation.NONE;
			this.relative = true;
			this.pitch = 1.0F;
			this.volume = 0.005F;
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}

		void beginFadeOut(final int durationTicks) {
			if (this.isStopped()) {
				return;
			}
			if (!this.fadingOut) {
				this.fadingOut = true;
				this.fadeOutStartVol = Math.max(0.001F, this.volume);
				this.fadeOutElapsed = 0;
				this.fadeOutTicks = Math.max(1, durationTicks);
			} else if (durationTicks < (this.fadeOutTicks - this.fadeOutElapsed)) {
				// Shorten an existing fade-out cleanly without any volume jump
				this.fadeOutStartVol = Math.max(0.001F, this.volume);
				this.fadeOutElapsed = 0;
				this.fadeOutTicks = Math.max(1, durationTicks);
			}
		}

		void stopImmediately() {
			this.volume = 0.0F;
			this.stop();
		}

		@Override
		public void tick() {
			if (this.fadingOut) {
				this.fadeOutElapsed++;
				final float p = Math.min(1.0F, this.fadeOutElapsed / (float) this.fadeOutTicks);
				// Equal-power cosine fade-out: natural perceptual decay to silence
				this.volume = this.fadeOutStartVol * (float) Math.cos(p * (Math.PI * 0.5));
				if (p >= 1.0F || this.volume <= 0.002F) {
					this.volume = 0.0F;
					this.stop();
				}
				return;
			}

			if (this.fadeInElapsed < this.fadeInTicks) {
				this.fadeInElapsed++;
				final float p = Math.min(1.0F, this.fadeInElapsed / (float) this.fadeInTicks);
				// Equal-power sine fade-in: pairs with cosine fade-out so crossfades keep steady energy
				this.volume = 0.005F + 0.995F * (float) Math.sin(p * (Math.PI * 0.5));
			} else {
				this.volume = 1.0F;
			}
		}
	}

	public static final Identifier VINYL_TEXTURE =
		Identifier.fromNamespaceAndPath(VermeilMod.MOD_ID, "textures/gui/vinyl_disc.png");

	public static final Track[] TRACKS = new Track[] {
		new Track("twilight_shrine", "Twilight Shrine", "84 BPM",
			Identifier.fromNamespaceAndPath(VermeilMod.MOD_ID, "music.twilight_shrine")),
		new Track("obsidian_pulse", "Obsidian Pulse", "96 BPM",
			Identifier.fromNamespaceAndPath(VermeilMod.MOD_ID, "music.obsidian_pulse")),
		new Track("starlight_embers", "Starlight Embers", "76 BPM",
			Identifier.fromNamespaceAndPath(VermeilMod.MOD_ID, "music.starlight_embers")),
		new Track("aurora_horizon", "Aurora Horizon", "108 BPM",
			Identifier.fromNamespaceAndPath(VermeilMod.MOD_ID, "music.aurora_horizon"))
	};

	private static final int BETWEEN_TRACK_DELAY_TICKS = 30;
	private static final int START_GRACE_TICKS = 10;
	private static final int RETRY_BACKOFF_TICKS = 100;
	private static final int FADE_IN_TICKS = 24;        // 1.20s smooth fade-in
	private static final int RESUME_FADE_IN_TICKS = 16; // 0.80s smooth unpause fade-in
	private static final int CROSSFADE_OUT_TICKS = 18;  // 0.90s equal-power crossfade out
	private static final int PAUSE_FADE_OUT_TICKS = 10; // 0.50s crisp pause fade-out
	private static final int WORLD_FADE_OUT_TICKS = 20; // 1.00s gentle fade-out when entering world
	private static final float VINYL_RAD_PER_SEC = 1.85F; // ~17.7 RPM calm turntable spin

	private static FadingMusicInstance activeSound;
	private static FadingMusicInstance fadingOutSound;
	private static boolean activeObserved = false;
	private static int startGraceTicks = 0;
	private static int trackEventSeq = 0;
	private static int currentIndex = 0;
	private static String lastSceneId = null;
	private static boolean userPaused = false;
	private static int nextTrackDelayTicks = 0;
	private static float vinylAngleRad = 0.0F;
	private static long lastFrameNanos = 0L;

	private VermeilLobbyMusic() {
	}

	/** Signature soundtrack index paired with each Title Screen scene. */
	private static int trackIndexForScene(final String sceneId) {
		if (sceneId == null) {
			return 0;
		}
		return switch (sceneId) {
			case "cherry-grove" -> 0;   // Twilight Shrine
			case "panorama" -> 1;       // Obsidian Pulse
			case "lush-cave" -> 2;      // Starlight Embers
			case "snowy-village" -> 3;  // Aurora Horizon
			default -> 0;
		};
	}

	private static void ensureSceneInitialized() {
		if (lastSceneId != null) {
			return;
		}
		final String scene = VermeilSettingsStore.getTitleScene();
		lastSceneId = scene != null ? scene : "cherry-grove";
		currentIndex = trackIndexForScene(lastSceneId);
	}

	/** Whether Vermeil Lobby Music currently owns menu music playback (suppressing vanilla menu tracks). */
	public static boolean shouldControlMenuMusic(final Minecraft mc) {
		return mc != null && mc.level == null && VermeilSettingsStore.isLobbyMusicEnabled();
	}

	public static Track currentTrack() {
		ensureSceneInitialized();
		return TRACKS[currentIndex];
	}

	public static int currentTrackNumber() {
		ensureSceneInitialized();
		return currentIndex + 1;
	}

	public static int trackCount() {
		return TRACKS.length;
	}

	/** Monotonic sequence incremented whenever playback begins or changes track (triggers brief Title Screen peek). */
	public static int trackEventSeq() {
		return trackEventSeq;
	}

	public static boolean isPaused() {
		return userPaused;
	}

	public static boolean isVolumeMuted(final Minecraft mc) {
		if (mc == null || mc.options == null) {
			return false;
		}
		return mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0.001F
			|| mc.options.getSoundSourceVolume(SoundSource.MUSIC) <= 0.001F;
	}

	public static boolean isActivelyPlaying(final Minecraft mc) {
		if (!shouldControlMenuMusic(mc) || userPaused || isVolumeMuted(mc)) {
			return false;
		}
		return activeSound != null && !activeSound.isStopped() && mc.getSoundManager().isActive(activeSound);
	}

	/** Smoothly advances the vinyl disc angle when playing and holds steady when paused. */
	public static float updateAndGetVinylAngle(final Minecraft mc) {
		final long now = System.nanoTime();
		if (lastFrameNanos != 0L && isActivelyPlaying(mc)) {
			final float dt = Math.min(0.1F, (now - lastFrameNanos) / 1_000_000_000.0F);
			vinylAngleRad = (vinylAngleRad + dt * VINYL_RAD_PER_SEC) % ((float) (Math.PI * 2.0));
		}
		lastFrameNanos = now;
		return vinylAngleRad;
	}

	public static void tick(final Minecraft mc) {
		ensureSceneInitialized();
		cleanupFadingOut(mc);

		if (!shouldControlMenuMusic(mc)) {
			fadeOutCurrent(mc, WORLD_FADE_OUT_TICKS);
			// If singleplayer is paused while a fade-out is still running, stop cleanly so it never lingers
			if (mc != null && mc.isPaused() && fadingOutSound != null) {
				hardStopFadingOut(mc);
			}
			nextTrackDelayTicks = 0;
			return;
		}

		// Wait until boot splash / resource reload finishes; reset handle so F3+T resumes current track cleanly
		if (hasOverlay(mc)) {
			activeSound = null;
			fadingOutSound = null;
			activeObserved = false;
			startGraceTicks = 0;
			nextTrackDelayTicks = 0;
			return;
		}

		// Detect Title Screen scene switches (Tab key, Scene pill, Settings grid, or live settings file)
		final String curScene = VermeilSettingsStore.getTitleScene();
		if (curScene != null && !curScene.equals(lastSceneId)) {
			lastSceneId = curScene;
			final int sceneTrackIdx = trackIndexForScene(curScene);
			if (sceneTrackIdx != currentIndex) {
				currentIndex = sceneTrackIdx;
				VermeilSettingsStore.setLobbyMusicTrack(TRACKS[currentIndex].id());
				nextTrackDelayTicks = 0;
				if (!userPaused && !isVolumeMuted(mc)) {
					startCurrent(mc, FADE_IN_TICKS, CROSSFADE_OUT_TICKS);
				} else {
					fadeOutCurrent(mc, PAUSE_FADE_OUT_TICKS);
				}
				return;
			}
		}

		if (userPaused || isVolumeMuted(mc)) {
			fadeOutCurrent(mc, PAUSE_FADE_OUT_TICKS);
			return;
		}

		if (activeSound != null) {
			if (!activeSound.isStopped() && mc.getSoundManager().isActive(activeSound)) {
				activeObserved = true;
				return;
			}
			if (!activeObserved) {
				if (startGraceTicks > 0) {
					startGraceTicks--;
					return;
				}
				// Sound engine unavailable / audio device absent — back off without skipping or writing settings
				activeSound = null;
				nextTrackDelayTicks = RETRY_BACKOFF_TICKS;
				return;
			}
			// Track completed naturally — brief breath, then fade in the next track
			activeSound = null;
			activeObserved = false;
			currentIndex = (currentIndex + 1) % TRACKS.length;
			VermeilSettingsStore.setLobbyMusicTrack(TRACKS[currentIndex].id());
			nextTrackDelayTicks = BETWEEN_TRACK_DELAY_TICKS;
			return;
		}

		if (nextTrackDelayTicks > 0) {
			nextTrackDelayTicks--;
			return;
		}

		startCurrent(mc, FADE_IN_TICKS, CROSSFADE_OUT_TICKS);
	}

	public static void togglePlayPause(final Minecraft mc) {
		ensureSceneInitialized();
		if (!VermeilSettingsStore.isLobbyMusicEnabled()) {
			VermeilSettingsStore.setLobbyMusicEnabled(true);
			userPaused = false;
			nextTrackDelayTicks = 0;
			if (mc != null && mc.level == null && !hasOverlay(mc) && !isVolumeMuted(mc)) {
				startCurrent(mc, RESUME_FADE_IN_TICKS, PAUSE_FADE_OUT_TICKS);
			}
			return;
		}
		userPaused = !userPaused;
		if (userPaused) {
			fadeOutCurrent(mc, PAUSE_FADE_OUT_TICKS);
		} else {
			nextTrackDelayTicks = 0;
			if (mc != null && mc.level == null && !hasOverlay(mc) && !isVolumeMuted(mc)) {
				startCurrent(mc, RESUME_FADE_IN_TICKS, PAUSE_FADE_OUT_TICKS);
			}
		}
	}

	public static void stepTrack(final Minecraft mc, final int delta) {
		ensureSceneInitialized();
		currentIndex = Math.floorMod(currentIndex + delta, TRACKS.length);
		VermeilSettingsStore.setLobbyMusicTrack(TRACKS[currentIndex].id());
		userPaused = false;
		nextTrackDelayTicks = 0;
		if (mc != null && mc.level == null && !hasOverlay(mc) && VermeilSettingsStore.isLobbyMusicEnabled() && !isVolumeMuted(mc)) {
			startCurrent(mc, FADE_IN_TICKS, CROSSFADE_OUT_TICKS);
		}
	}

	public static void onSettingToggled(final Minecraft mc, final boolean enabled) {
		VermeilSettingsStore.setLobbyMusicEnabled(enabled);
		if (!enabled) {
			fadeOutCurrent(mc, PAUSE_FADE_OUT_TICKS);
			nextTrackDelayTicks = 0;
		} else {
			ensureSceneInitialized();
			userPaused = false;
			nextTrackDelayTicks = 0;
			if (mc != null && mc.level == null && !hasOverlay(mc) && !isVolumeMuted(mc)) {
				mc.getMusicManager().stopPlaying();
				startCurrent(mc, FADE_IN_TICKS, PAUSE_FADE_OUT_TICKS);
			}
		}
	}

	private static boolean hasOverlay(final Minecraft mc) {
		if (mc == null) {
			return false;
		}
		//? if >=26.1 {
		return mc.gui != null && mc.gui.overlay() != null;
		//?} else {
		/*return mc.getOverlay() != null;
		*///?}
	}

	private static void startCurrent(final Minecraft mc, final int fadeInTicks, final int fadeOutPreviousTicks) {
		if (mc == null || mc.getSoundManager() == null) {
			return;
		}
		fadeOutCurrent(mc, fadeOutPreviousTicks);
		mc.getMusicManager().stopPlaying();
		final Track track = TRACKS[currentIndex];
		final SoundEvent event = SoundEvent.createVariableRangeEvent(track.soundId());
		final FadingMusicInstance instance = new FadingMusicInstance(event, fadeInTicks);
		activeSound = instance;
		activeObserved = false;
		startGraceTicks = START_GRACE_TICKS;
		trackEventSeq++;
		mc.getSoundManager().play(instance);
	}

	/** Smoothly fades out the currently active track (keeping at most one fading-out overlap). */
	private static void fadeOutCurrent(final Minecraft mc, final int durationTicks) {
		if (activeSound == null) {
			return;
		}
		if (fadingOutSound != null) {
			hardStopFadingOut(mc);
		}
		activeSound.beginFadeOut(durationTicks);
		fadingOutSound = activeSound;
		activeSound = null;
		activeObserved = false;
		startGraceTicks = 0;
	}

	private static void cleanupFadingOut(final Minecraft mc) {
		if (fadingOutSound == null) {
			return;
		}
		if (fadingOutSound.isStopped() || mc == null || mc.getSoundManager() == null || !mc.getSoundManager().isActive(fadingOutSound)) {
			fadingOutSound = null;
		}
	}

	private static void hardStopFadingOut(final Minecraft mc) {
		if (fadingOutSound != null) {
			fadingOutSound.stopImmediately();
			if (mc != null && mc.getSoundManager() != null) {
				mc.getSoundManager().stop(fadingOutSound);
			}
			fadingOutSound = null;
		}
	}
}
