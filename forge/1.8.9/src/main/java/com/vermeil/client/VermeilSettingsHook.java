package com.vermeil.client;

import com.vermeil.client.gui.VermeilLogoButton;
import com.vermeil.client.gui.VermeilMultiplayerScreen;
import com.vermeil.client.gui.VermeilPauseScreen;
import com.vermeil.client.gui.VermeilSettingsScreen;
import com.vermeil.client.gui.VermeilTitleScreen;
import com.vermeil.client.gui.VermeilWorldSelectScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

/**
 * Wires ALL Vermeil Obsidian Studio menus (Title, Pause, Settings, Singleplayer, Multiplayer)
 * via Forge's {@link GuiOpenEvent}, keeps the vanilla {@link VermeilLogoButton} fallback when
 * custom menus are disabled, and drives edge-triggered {@code RShift}/{@code Tab} hotkeys.
 */
public final class VermeilSettingsHook {
	public static final VermeilSettingsHook INSTANCE = new VermeilSettingsHook();

	private static final int BUTTON_ID = 0x7E000001;
	private static final int SAVE_QUIT_ID = 1;
	private static final int MAIN_QUIT_ID = 4;
	private static final int GAP = 4;
	private static final int SIZE = 20;

	private static boolean bypassRedirectOnce;
	private static boolean rshiftLatch;
	private static boolean tabLatch;

	private VermeilSettingsHook() {
	}

	/** Opens a vanilla screen explicitly without redirecting it through {@link #onGuiOpen}. */
	public static void openVanilla(final Minecraft mc, final GuiScreen screen) {
		if (mc == null) {
			return;
		}
		bypassRedirectOnce = true;
		try {
			mc.displayGuiScreen(screen);
		} finally {
			bypassRedirectOnce = false;
		}
	}

	public static boolean tryConsumeRShift() {
		if (rshiftLatch) return false;
		rshiftLatch = true;
		return true;
	}

	public static boolean tryConsumeTab() {
		if (tabLatch) return false;
		tabLatch = true;
		return true;
	}

	@SubscribeEvent
	public void onClientTick(final TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END) {
			return;
		}
		if (tabLatch && !Keyboard.isKeyDown(Keyboard.KEY_TAB)) {
			tabLatch = false;
		}
		boolean down = Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);
		if (!down) {
			rshiftLatch = false;
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		if (mc != null && mc.currentScreen == null && mc.theWorld != null && tryConsumeRShift()) {
			mc.displayGuiScreen(new VermeilSettingsScreen(null));
		}
	}

	@SubscribeEvent
	public void onGuiOpen(final GuiOpenEvent event) {
		if (event.gui == null) {
			return;
		}
		if (bypassRedirectOnce) {
			bypassRedirectOnce = false;
			return;
		}
		if (!VermeilSettingsStore.isCustomTitleScreenEnabled()) {
			return;
		}
		if (event.gui instanceof GuiMainMenu && !(event.gui instanceof VermeilTitleScreen)) {
			event.gui = new VermeilTitleScreen();
		} else if (event.gui instanceof GuiIngameMenu) {
			event.gui = new VermeilPauseScreen();
		} else if (event.gui instanceof GuiOptions) {
			Minecraft mc = Minecraft.getMinecraft();
			event.gui = new VermeilSettingsScreen(mc != null ? mc.currentScreen : null);
		} else if (event.gui instanceof GuiSelectWorld) {
			event.gui = new VermeilWorldSelectScreen(new VermeilTitleScreen());
		} else if (event.gui instanceof GuiMultiplayer) {
			event.gui = new VermeilMultiplayerScreen(new VermeilTitleScreen());
		}
	}

	@SubscribeEvent
	public void onInitGuiPost(final GuiScreenEvent.InitGuiEvent.Post event) {
		int anchorId;
		if (event.gui instanceof GuiIngameMenu) {
			anchorId = SAVE_QUIT_ID;
		} else if (event.gui instanceof GuiMainMenu) {
			anchorId = MAIN_QUIT_ID;
		} else {
			return;
		}

		GuiButton anchor = null;
		for (GuiButton b : event.buttonList) {
			if (b.id == anchorId) {
				anchor = b;
				break;
			}
		}
		if (anchor == null) return;
		int x = anchor.xPosition + anchor.width + GAP;
		int y = freeY(event.buttonList, x, anchor.yPosition, event.gui.height);
		event.buttonList.add(new VermeilLogoButton(BUTTON_ID, x, y));
	}

	private static int freeY(final java.util.List<GuiButton> buttons, final int x, final int preferredY, final int screenHeight) {
		int y = preferredY;
		while (y + SIZE <= screenHeight) {
			boolean clear = true;
			for (GuiButton b : buttons) {
				if (x < b.xPosition + b.width && x + SIZE > b.xPosition
					&& y < b.yPosition + b.height && y + SIZE > b.yPosition) {
					clear = false;
					y = b.yPosition + b.height + 2;
					break;
				}
			}
			if (clear) return y;
		}
		return preferredY;
	}

	@SubscribeEvent
	public void onActionPerformed(final GuiScreenEvent.ActionPerformedEvent.Pre event) {
		boolean ourScreen = event.gui instanceof GuiIngameMenu || event.gui instanceof GuiMainMenu;
		if (ourScreen && event.button.id == BUTTON_ID) {
			Minecraft.getMinecraft().displayGuiScreen(new VermeilSettingsScreen(event.gui));
		}
	}
}
