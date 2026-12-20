package com.vermeil.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.vermeil.VermeilMod;
import java.lang.reflect.Constructor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Version- and loader-safe helpers for opening screens, bypassing custom screen redirects when
 * explicitly launching a vanilla wizard/fallback, and opening optional Mods UI.
 */
public final class VermeilScreens {
	private static final String[] MODS_SCREEN_CANDIDATES = {
		"com.terraformersmc.modmenu.gui.ModsScreen",
		"net.neoforged.neoforge.client.gui.ModListScreen",
		"net.neoforged.neoforge.client.gui.screen.ModListScreen"
	};

	private static boolean modsLookupDone;
	private static Constructor<?> modsScreenCtor;
	private static boolean bypassRedirectOnce;
	private static boolean rshiftLatch;
	private static boolean tabLatch;

	private VermeilScreens() {
	}

	public static boolean consumeBypassRedirect() {
		if (bypassRedirectOnce) {
			bypassRedirectOnce = false;
			return true;
		}
		return false;
	}

	public static void open(final Minecraft mc, final Screen screen) {
		if (mc == null) {
			return;
		}
		//? if >=26.2 {
		mc.gui.setScreen(screen);
		//?}
		//? if <26.2 {
		/*mc.setScreen(screen);
		*///?}
	}

	/** Opens a vanilla screen explicitly without redirecting it through TitleScreenRedirectMixin. */
	public static void openVanilla(final Minecraft mc, final Screen screen) {
		if (mc == null) {
			return;
		}
		bypassRedirectOnce = true;
		try {
			open(mc, screen);
		} finally {
			bypassRedirectOnce = false;
		}
	}

	/**
	 * Activates or deactivates SDL3 OS text input on Minecraft 26.3+ so custom search fields
	 * receive {@code charTyped} events immediately without requiring a vanilla {@code EditBox}.
	 */
	public static void setTextInputActive(
		final Minecraft mc,
		final Object owner,
		final boolean active,
		final int x,
		final int y,
		final int x2,
		final int y2
	) {
		if (mc == null) {
			return;
		}
		//? if >=26.3 {
		if (active) {
			mc.textInputManager().setTextInputArea(x, y, x2, y2);
			mc.textInputManager().startTextInput(owner);
		} else {
			mc.textInputManager().stopTextInput(owner);
		}
		//?}
	}

	/** Releases RShift / Tab edge-trigger latches once the physical key is released (prevents OS hold-repeat spam). */
	public static void syncHotkeyLatches(final Minecraft mc) {
		if (mc == null || mc.getWindow() == null) {
			return;
		}
		if (rshiftLatch && !isKeyDown(mc, InputConstants.KEY_RSHIFT)) {
			rshiftLatch = false;
		}
		if (tabLatch && !isKeyDown(mc, InputConstants.KEY_TAB)) {
			tabLatch = false;
		}
	}

	public static boolean tryConsumeRShift() {
		if (rshiftLatch) {
			return false;
		}
		rshiftLatch = true;
		return true;
	}

	public static boolean tryConsumeTab() {
		if (tabLatch) {
			return false;
		}
		tabLatch = true;
		return true;
	}

	public static void releaseHotkey(final int key) {
		if (key == InputConstants.KEY_RSHIFT) {
			rshiftLatch = false;
		} else if (key == InputConstants.KEY_TAB) {
			tabLatch = false;
		}
	}

	public static boolean isKeyDown(final Minecraft mc, final int keyCode) {
		//? if >=26.3 {
		return InputConstants.isKeyDown(keyCode);
		//?}
		//? if <=26.2 {
		/*return mc != null && mc.getWindow() != null && InputConstants.isKeyDown(mc.getWindow(), keyCode);
		*///?}
	}

	public static Screen current(final Minecraft mc) {
		if (mc == null) {
			return null;
		}
		//? if >=26.2 {
		return mc.gui.screen();
		//?}
		//? if <26.2 {
		/*return mc.screen;
		*///?}
	}

	public static void openRealms(final Minecraft mc, final Screen parent) {
		if (mc == null) {
			return;
		}
		open(mc, new com.mojang.realmsclient.RealmsMainScreen(parent));
	}

	/** Whether Minecraft's native Friends overlay exists on this version and is enabled for this account. */
	public static boolean canOpenFriends(final Minecraft mc) {
		if (mc == null) {
			return false;
		}
		//? if >=26.3 {
		return mc.getPlayerSocialManager() != null && mc.getPlayerSocialManager().isFriendListEnabled();
		//?} else {
		/*return false;
		*///?}
	}

	/** Number of pending incoming friend requests (0 on versions without the Friends system). */
	public static int incomingFriendRequests(final Minecraft mc) {
		if (!canOpenFriends(mc)) {
			return 0;
		}
		//? if >=26.3 {
		return mc.getPlayerSocialManager().getIncomingRequests().size();
		//?} else {
		/*return 0;
		*///?}
	}

	public static void openFriends(final Minecraft mc, final Screen parent) {
		if (!canOpenFriends(mc)) {
			return;
		}
		//? if >=26.4 {
		/*open(mc, new net.minecraft.client.gui.screens.friends.FriendsOverlayScreen(mc, parent));
		*///?}
		//? if =26.3 {
		open(mc, new net.minecraft.client.gui.screens.friends.FriendsOverlayScreen(parent));
		//?}
	}

	public static boolean hasModsScreen() {
		ensureModsScreenLookup();
		return modsScreenCtor != null;
	}

	public static boolean openModsScreen(final Minecraft mc, final Screen parent) {
		ensureModsScreenLookup();
		if (modsScreenCtor == null) {
			return false;
		}
		try {
			Object screen = modsScreenCtor.newInstance(parent);
			if (screen instanceof Screen s) {
				open(mc, s);
				return true;
			}
		} catch (Exception e) {
			VermeilMod.LOGGER.warn("Could not open Mods screen", e);
		}
		return false;
	}

	private static void ensureModsScreenLookup() {
		if (modsLookupDone) {
			return;
		}
		modsLookupDone = true;
		for (String className : MODS_SCREEN_CANDIDATES) {
			try {
				Class<?> cls = Class.forName(className);
				modsScreenCtor = cls.getConstructor(Screen.class);
				return;
			} catch (Throwable ignored) {
				// Try next candidate
			}
		}
		modsScreenCtor = null;
	}
}
