package com.vermeil.client.gui.settings;

/**
 * Ordered sidebar categories for the Vermeil Obsidian Studio Settings Workbench,
 * separated cleanly into Vermeil-owned features and Minecraft game settings.
 */
public enum SettingCategory {
	// ── VERMEIL ──
	INTERFACE("Interface", Group.VERMEIL),
	QOL("QoL", Group.VERMEIL),
	HUD("HUD", Group.VERMEIL),

	// ── MINECRAFT ──
	VIDEO("Video", Group.MINECRAFT),
	AUDIO("Audio", Group.MINECRAFT),
	CONTROLS("Controls", Group.MINECRAFT),
	CHAT_ONLINE("Chat & Online", Group.MINECRAFT),
	ACCESSIBILITY("Accessibility", Group.MINECRAFT),
	PACKS("Packs", Group.MINECRAFT),
	LANGUAGE("Language", Group.MINECRAFT),
	MODS("Mods", Group.MINECRAFT);

	public enum Group {
		VERMEIL,
		MINECRAFT
	}

	private final String label;
	private final Group group;

	SettingCategory(final String label, final Group group) {
		this.label = label;
		this.group = group;
	}

	public String label() {
		return label;
	}

	public Group group() {
		return group;
	}

	public static SettingCategory fromOrdinalSafe(final int idx) {
		final SettingCategory[] vals = values();
		if (idx < 0 || idx >= vals.length) {
			return INTERFACE;
		}
		return vals[idx];
	}
}
