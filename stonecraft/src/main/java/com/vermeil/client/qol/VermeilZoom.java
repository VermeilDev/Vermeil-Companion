package com.vermeil.client.qol;

import com.mojang.blaze3d.platform.InputConstants;
import com.vermeil.client.VermeilSettingsStore;
import com.vermeil.client.gui.VermeilScreens;
import com.vermeil.client.gui.VermeilSettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

/**
 * Smooth hold-to-zoom camera controller (default C + mouse scroll) and
 * global Right Shift hotkey for toggling the non-blocking Vermeil Drawer in-game.
 */
public final class VermeilZoom {
	private static boolean zooming;
	private static float currentMultiplier = 1.0F;
	private static float scrollTargetFov = -1.0F;
	private static long lastFrameNanos = System.nanoTime();
	private static boolean rshiftWasDown;

	private VermeilZoom() {
	}

	/** Called each client tick from MinecraftClientMixin. */
	public static void tick(final Minecraft mc) {
		if (mc == null || mc.getWindow() == null) {
			return;
		}
		boolean rshiftDown = VermeilScreens.isKeyDown(mc, InputConstants.KEY_RSHIFT);
		if (rshiftDown && !rshiftWasDown) {
			final Screen current = VermeilScreens.current(mc);
			final boolean allowGlobalRShift = (current == null && mc.level != null)
				|| current instanceof TitleScreen
				|| current instanceof PauseScreen;
			if (allowGlobalRShift && VermeilScreens.tryConsumeRShift()) {
				VermeilScreens.open(mc, new VermeilSettingsScreen(current));
			}
		}
		rshiftWasDown = rshiftDown;

		boolean canZoom = VermeilSettingsStore.isZoomEnabled()
			&& mc.level != null
			&& VermeilScreens.current(mc) == null;
		boolean keyHeld = canZoom && isKeyDown(mc, InputConstants.KEY_C);
		if (keyHeld && !zooming) {
			scrollTargetFov = VermeilSettingsStore.getZoomFov();
		} else if (!keyHeld) {
			scrollTargetFov = -1.0F;
		}
		zooming = keyHeld;
	}

	private static boolean isKeyDown(final Minecraft mc, final int keyCode) {
		//? if >=26.3 {
		return InputConstants.isKeyDown(keyCode);
		//?}
		//? if <=26.2 {
		/*return InputConstants.isKeyDown(mc.getWindow(), keyCode);
		*///?}
	}

	public static boolean isZooming() {
		return zooming;
	}

	/** Handle mouse scroll wheel while zoom key is held; returns true if consumed. */
	public static boolean handleScroll(final double scrollY) {
		if (!zooming || scrollY == 0.0) {
			return false;
		}
		if (scrollTargetFov < 0.0F) {
			scrollTargetFov = VermeilSettingsStore.getZoomFov();
		}
		scrollTargetFov = Math.max(8.0F, Math.min(55.0F, scrollTargetFov - (float) scrollY * 3.0F));
		return true;
	}

	/** Apply smooth critically-damped zoom interpolation to the computed camera FOV. */
	public static float modifyFov(final float baseFov) {
		long now = System.nanoTime();
		float dt = Math.min(0.05F, Math.max(0.001F, (now - lastFrameNanos) / 1_000_000_000.0F));
		lastFrameNanos = now;

		float targetMult = 1.0F;
		if (zooming && baseFov > 1.0F) {
			float targetFov = scrollTargetFov > 0.0F ? scrollTargetFov : VermeilSettingsStore.getZoomFov();
			targetMult = Math.max(0.10F, Math.min(1.0F, targetFov / baseFov));
		}

		float blend = 1.0F - (float) Math.exp(-16.0 * dt);
		currentMultiplier += (targetMult - currentMultiplier) * blend;
		if (!zooming && Math.abs(1.0F - currentMultiplier) < 0.002F) {
			currentMultiplier = 1.0F;
		}
		return baseFov * currentMultiplier;
	}

	/** Scale mouse turn speed proportionally while zoomed for steady aiming. */
	public static double sensitivityScale() {
		return currentMultiplier < 0.99F ? Math.max(0.18, currentMultiplier) : 1.0;
	}
}
