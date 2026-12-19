package com.vermeil.client.gui.settings;

/**
 * Lifecycle side-effect flags attached to a setting binding so deferred reloads,
 * option flushes, and restart notices are handled centrally rather than scattered across UI handlers.
 */
public enum OptionFlag {
	/** Vermeil-store or instant-apply option requiring no vanilla options.txt flush. */
	NONE,
	/** Persists to Minecraft's {@code options.txt}. */
	SAVE_OPTIONS,
	/** Persists to {@code options.txt} and triggers {@code levelRenderer.allChanged()} on flush. */
	RELOAD_RENDERER,
	/** Persists to {@code options.txt} and triggers deferred {@code minecraft.delayTextureReload()} on close. */
	RELOAD_TEXTURES,
	/** Persists to {@code options.txt} and reloads {@code SoundManager}. */
	RELOAD_SOUND,
	/** Persists to {@code options.txt} and triggers {@code minecraft.resizeDisplay()}. */
	RESIZE_DISPLAY,
	/** Persists to {@code options.txt} and flags that a game restart is required to take effect. */
	RESTART_HINT
}
