package com.vermeil.client;

/**
 * Runtime hook for the FOV-effects backport on Minecraft 1.8.9.
 * Reads directly from {@link VermeilSettingsStore}'s lock-free volatile snapshot
 * (zero duplicate disk reads on the render hot path).
 */
public final class VermeilFovEffects {
	private VermeilFovEffects() {
	}

	/**
	 * Scales a vanilla FOV multiplier by the user's chosen effect strength. Called
	 * from bytecode at every {@code FRETURN} site in {@code AbstractClientPlayer.getFovModifier()}.
	 */
	public static float applyScale(final float vanilla) {
		if (Float.isNaN(vanilla) || Float.isInfinite(vanilla)) {
			return vanilla;
		}
		float scale = VermeilSettingsStore.getFovEffectsScale();
		if (scale == 1.0F) {
			return vanilla;
		}
		return 1.0F + (vanilla - 1.0F) * scale;
	}
}
