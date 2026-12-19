package com.vermeil.client.gui.settings;

import com.vermeil.client.gui.VermeilDraw;
import com.vermeil.client.gui.VermeilTheme;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;

/**
 * Interactive mechanical Keycap Deck, 3-button Mouse schematic, conflict detector,
 * and category filter strip for the Settings Workbench's Controls tab.
 */
public final class KeybindSectionRenderer {
	public record KeycapSlot(int x, int y, int w, int h, KeyMapping key, String action, boolean compact) {
	}

	private KeybindSectionRenderer() {
	}

	public static String filterBucket(final KeyMapping km) {
		if (km == null) {
			return "misc";
		}
		final KeyMapping.Category cat = km.getCategory();
		if (cat == KeyMapping.Category.MOVEMENT) return "movement";
		if (cat == KeyMapping.Category.GAMEPLAY) return "gameplay";
		if (cat == KeyMapping.Category.INVENTORY || cat == KeyMapping.Category.CREATIVE) return "inventory";
		if (cat == KeyMapping.Category.MULTIPLAYER) return "multiplayer";
		if (cat == KeyMapping.Category.MISC || cat == KeyMapping.Category.SPECTATOR || cat == KeyMapping.Category.DEBUG) return "misc";
		return "mods";
	}

	public static boolean isConflict(final Minecraft mc, final KeyMapping km) {
		if (km == null || km.isUnbound() || mc == null || mc.options == null) {
			return false;
		}
		final boolean isDebug = km.getCategory() == KeyMapping.Category.DEBUG;
		for (KeyMapping other : mc.options.keyMappings) {
			if (other == km || other.isUnbound()) {
				continue;
			}
			if (isDebug != (other.getCategory() == KeyMapping.Category.DEBUG)) {
				continue;
			}
			if (km.same(other)) {
				return true;
			}
		}
		return false;
	}

	public static boolean hasAnyModified(final Minecraft mc) {
		if (mc == null || mc.options == null) {
			return false;
		}
		for (KeyMapping km : mc.options.keyMappings) {
			if (!km.isDefault()) {
				return true;
			}
		}
		return false;
	}

	public static boolean hasModKeybinds(final Minecraft mc) {
		if (mc == null || mc.options == null) {
			return false;
		}
		for (KeyMapping km : mc.options.keyMappings) {
			if ("mods".equals(filterBucket(km))) {
				return true;
			}
		}
		return false;
	}

	public static int countConflicts(final Minecraft mc) {
		if (mc == null || mc.options == null) {
			return 0;
		}
		int n = 0;
		for (KeyMapping km : mc.options.keyMappings) {
			if (isConflict(mc, km)) {
				n++;
			}
		}
		return n;
	}

	public static List<String[]> filterPills(final Minecraft mc) {
		final List<String[]> pills = new ArrayList<>();
		pills.add(new String[] {"all", "All"});
		pills.add(new String[] {"movement", "Movement"});
		pills.add(new String[] {"gameplay", "Gameplay"});
		pills.add(new String[] {"inventory", "Inventory"});
		pills.add(new String[] {"multiplayer", "Multiplayer"});
		pills.add(new String[] {"misc", "Misc"});
		if (hasModKeybinds(mc)) {
			pills.add(new String[] {"mods", "Mods"});
		}
		final int conflicts = countConflicts(mc);
		pills.add(new String[] {"conflicts", conflicts > 0 ? ("Conflicts (" + conflicts + ")") : "Conflicts"});
		return pills;
	}

	public static int measureFilterPillsHeight(final Minecraft mc, final Font font, final int availW) {
		final List<String[]> pills = filterPills(mc);
		int px = 0;
		int rows = 1;
		for (String[] p : pills) {
			final int pw = font.width(p[1]) + 12;
			if (px > 0 && px + pw > availW) {
				rows++;
				px = 0;
			}
			px += pw + 4;
		}
		return rows * 20 + 2;
	}

	public static List<KeycapSlot> buildKeycapSlots(final Minecraft mc, final int x, final int y, final int w) {
		final List<KeycapSlot> slots = new ArrayList<>(14);
		if (mc == null || mc.options == null) {
			return slots;
		}
		final Options opt = mc.options;
		final int mouseAreaW = Math.min(84, Math.max(66, w / 4));
		final int kbX = x + 6;
		final int kbW = Math.max(120, w - mouseAreaW - 14);
		final int gap = 3;
		final int colW = (kbW - gap * 3) / 4;
		final int rowH = 21;

		final int r1y = y + 23;
		slots.add(new KeycapSlot(kbX, r1y, colW, rowH, opt.keyDrop, "Drop", false));
		slots.add(new KeycapSlot(kbX + (colW + gap), r1y, colW, rowH, opt.keyUp, "Fwd", false));
		slots.add(new KeycapSlot(kbX + (colW + gap) * 2, r1y, colW, rowH, opt.keyInventory, "Inv", false));
		slots.add(new KeycapSlot(kbX + (colW + gap) * 3, r1y, kbW - (colW + gap) * 3, rowH, opt.keySwapOffhand, "Swap", false));

		final int r2y = r1y + rowH + 3;
		slots.add(new KeycapSlot(kbX, r2y, colW, rowH, opt.keyLeft, "Left", false));
		slots.add(new KeycapSlot(kbX + (colW + gap), r2y, colW, rowH, opt.keyDown, "Back", false));
		slots.add(new KeycapSlot(kbX + (colW + gap) * 2, r2y, colW, rowH, opt.keyRight, "Right", false));
		slots.add(new KeycapSlot(kbX + (colW + gap) * 3, r2y, kbW - (colW + gap) * 3, rowH, opt.keySprint, "Sprint", false));

		final int r3y = r2y + rowH + 3;
		final int sneakW = Math.round((kbW - gap * 2) * 0.30F);
		final int jumpW = Math.round((kbW - gap * 2) * 0.45F);
		final int chatW = kbW - gap * 2 - sneakW - jumpW;
		slots.add(new KeycapSlot(kbX, r3y, sneakW, rowH, opt.keyShift, "Sneak", false));
		slots.add(new KeycapSlot(kbX + sneakW + gap, r3y, jumpW, rowH, opt.keyJump, "Jump", false));
		slots.add(new KeycapSlot(kbX + sneakW + gap + jumpW + gap, r3y, chatW, rowH, opt.keyChat, "Chat", false));

		final int mx0 = kbX + kbW + 6;
		final int my0 = r1y;
		final int wheelW = 10;
		final int sideBtnW = Math.max(18, (mouseAreaW - wheelW - 8) / 2);
		final int wheelX = mx0 + 3 + sideBtnW + 1;
		final int rmbX = wheelX + wheelW + 1;
		final int rmbW = Math.max(18, (mx0 + mouseAreaW - 3) - rmbX);
		slots.add(new KeycapSlot(mx0 + 3, my0 + 3, sideBtnW, 33, opt.keyAttack, "Atk", true));
		slots.add(new KeycapSlot(wheelX, my0 + 7, wheelW, 25, opt.keyPickItem, "M3", true));
		slots.add(new KeycapSlot(rmbX, my0 + 3, rmbW, 33, opt.keyUse, "Use", true));
		return slots;
	}

	public static void renderKeycapDeck(
		final Minecraft mc,
		final VermeilDraw d,
		final int x,
		final int y,
		final int w,
		final int h,
		final int mouseX,
		final int mouseY,
		final boolean areaHovered,
		final KeyMapping rebindingKey
	) {
		d.panel(x, y, x + w, y + h, VermeilTheme.surfaceSunken(), VermeilTheme.border());

		final int resetAllW = 78;
		final int resetAllX = x + w - resetAllW - 6;
		final String headTip = rebindingKey != null
			? "LISTENING · Press key or mouse (Esc clears)"
			: "KEYCAP DECK · Click any key or mouse button";
		d.text(d.ellipsize(headTip, resetAllX - x - 12), x + 7, y + 7,
			rebindingKey != null ? VermeilTheme.accent() : VermeilTheme.textFaint(), false);
		final boolean canReset = hasAnyModified(mc);
		d.tactileButton(
			resetAllX, y + 4, resetAllW, 16,
			"Reset All",
			false,
			areaHovered && inRect(mouseX, mouseY, resetAllX, y + 4, resetAllW, 16),
			canReset
		);

		final int mouseAreaW = Math.min(84, Math.max(66, w / 4));
		final int kbW = Math.max(120, w - mouseAreaW - 14);
		final int mx0 = x + 6 + kbW + 6;
		final int my0 = y + 23;
		final int mh = 69;
		d.fill(mx0, my0, mx0 + mouseAreaW, my0 + mh, VermeilTheme.surfaceBase());
		d.outline(mx0, my0, mx0 + mouseAreaW, my0 + mh, VermeilTheme.borderStrong());
		d.fill(mx0 + 3, my0 + 39, mx0 + mouseAreaW - 3, my0 + 40, VermeilTheme.border());
		final int palmMidX = mx0 + mouseAreaW / 2;
		d.fill(palmMidX - 6, my0 + 46, palmMidX + 6, my0 + 48, VermeilTheme.accent());
		final String mouseTag = "MOUSE";
		d.text(mouseTag, palmMidX - d.textWidth(mouseTag) / 2, my0 + 54, VermeilTheme.textFaint(), false);

		for (KeycapSlot slot : buildKeycapSlots(mc, x, y, w)) {
			final boolean hov = areaHovered && inRect(mouseX, mouseY, slot.x(), slot.y(), slot.w(), slot.h());
			drawMechanicalKeycap(mc, d, slot, hov, rebindingKey);
		}
	}

	private static void drawMechanicalKeycap(
		final Minecraft mc,
		final VermeilDraw d,
		final KeycapSlot slot,
		final boolean hovered,
		final KeyMapping rebindingKey
	) {
		final boolean listening = (rebindingKey != null && rebindingKey == slot.key());
		final boolean conflict = !listening && isConflict(mc, slot.key());
		final int yOff = hovered || listening ? 1 : 0;
		final int shelfH = hovered || listening ? 1 : 2;
		final int topY = slot.y() + yOff;
		final int botY = slot.y() + slot.h();
		final int bodyBot = botY - shelfH;

		final int bg = listening
			? VermeilTheme.accent()
			: (hovered ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel());
		final int shelf = listening ? VermeilTheme.accentShelf() : VermeilTheme.keyShelf();
		final int border = listening
			? VermeilTheme.accent()
			: (conflict ? 0xFFE07A5F : (hovered ? VermeilTheme.borderStrong() : VermeilTheme.border()));

		d.fill(slot.x(), bodyBot, slot.x() + slot.w(), botY, shelf);
		d.fill(slot.x(), topY, slot.x() + slot.w(), bodyBot, bg);
		d.outline(slot.x(), topY, slot.x() + slot.w(), bodyBot, border);
		if (!listening && bodyBot - topY > 4) {
			d.fill(slot.x() + 1, topY + 1, slot.x() + slot.w() - 1, topY + 2, 0x14FFFFFF);
		}

		if (slot.w() <= 14) {
			final int midX = slot.x() + slot.w() / 2;
			final int pipCol = listening ? VermeilTheme.accentContrast() : (conflict ? 0xFFE07A5F : VermeilTheme.textMuted());
			for (int gy = topY + 5; gy < bodyBot - 4; gy += 4) {
				d.fill(midX - 2, gy, midX + 2, gy + 1, pipCol);
			}
			return;
		}

		final String keyStr = listening ? "..." : shortKeyLabel(slot.key());
		final String clippedKey = d.ellipsize(keyStr, slot.w() - 6);
		final int keyCol = listening ? VermeilTheme.accentContrast() : (conflict ? 0xFFE07A5F : VermeilTheme.textBright());
		final int actCol = listening ? VermeilTheme.accentContrast() : VermeilTheme.textFaint();

		if (slot.compact()) {
			d.text(clippedKey, slot.x() + (slot.w() - d.textWidth(clippedKey)) / 2, topY + 6, keyCol, false);
			final String clippedAct = d.ellipsize(slot.action(), slot.w() - 4);
			d.text(clippedAct, slot.x() + (slot.w() - d.textWidth(clippedAct)) / 2, topY + 18, actCol, false);
		} else {
			final int kw = d.textWidth(clippedKey);
			final int aw = d.textWidth(slot.action());
			final int ty = topY + Math.max(2, (bodyBot - topY - d.lineHeight()) / 2 + 1);
			if (kw + aw + 10 <= slot.w()) {
				d.text(clippedKey, slot.x() + 4, ty, keyCol, false);
				d.text(slot.action(), slot.x() + slot.w() - aw - 4, ty, actCol, false);
			} else {
				d.text(clippedKey, slot.x() + Math.max(2, (slot.w() - kw) / 2), ty, keyCol, false);
			}
		}
	}

	public static void renderFilterPills(
		final Minecraft mc,
		final VermeilDraw d,
		final int x,
		final int y,
		final int w,
		final int mouseX,
		final int mouseY,
		final boolean areaHovered,
		final String activeFilter
	) {
		final List<String[]> pills = filterPills(mc);
		final int conflicts = countConflicts(mc);
		int px = x;
		int py = y + 1;
		for (String[] p : pills) {
			final String id = p[0];
			final String label = p[1];
			final int pw = d.textWidth(label) + 12;
			if (px > x && px + pw > x + w) {
				px = x;
				py += 20;
			}
			final boolean active = id.equals(activeFilter);
			final boolean hov = areaHovered && inRect(mouseX, mouseY, px, py, pw, 17);
			final boolean isConflictAlert = "conflicts".equals(id) && conflicts > 0;
			final int bg = active
				? (isConflictAlert ? 0xFFE07A5F : VermeilTheme.accent())
				: (hov ? VermeilTheme.surfaceRaised() : VermeilTheme.surfacePanel());
			final int border = active
				? bg
				: (isConflictAlert ? 0xFFE07A5F : (hov ? VermeilTheme.borderStrong() : VermeilTheme.border()));
			final int textCol = active
				? VermeilTheme.accentContrast()
				: (isConflictAlert ? 0xFFE07A5F : (hov ? VermeilTheme.textBright() : VermeilTheme.textMuted()));

			d.fill(px, py, px + pw, py + 17, bg);
			d.outline(px, py, px + pw, py + 17, border);
			d.text(label, px + 6, py + 5, textCol, false);
			px += pw + 4;
		}
	}

	public static String hitTestFilterPills(
		final Minecraft mc,
		final Font font,
		final int x,
		final int y,
		final int w,
		final double mx,
		final double my
	) {
		final List<String[]> pills = filterPills(mc);
		int px = x;
		int py = y + 1;
		for (String[] p : pills) {
			final int pw = font.width(p[1]) + 12;
			if (px > x && px + pw > x + w) {
				px = x;
				py += 20;
			}
			if (inRect(mx, my, px, py, pw, 17)) {
				return p[0];
			}
			px += pw + 4;
		}
		return null;
	}

	private static String shortKeyLabel(final KeyMapping km) {
		if (km == null || km.isUnbound()) {
			return "---";
		}
		final String raw = km.getTranslatedKeyMessage().getString();
		return switch (raw) {
			case "Left Shift" -> "LShift";
			case "Right Shift" -> "RShift";
			case "Left Control" -> "LCtrl";
			case "Right Control" -> "RCtrl";
			case "Left Alt" -> "LAlt";
			case "Right Alt" -> "RAlt";
			case "Left Button" -> "LMB";
			case "Right Button" -> "RMB";
			case "Middle Button" -> "MMB";
			case "Not Bound" -> "---";
			default -> raw;
		};
	}

	private static boolean inRect(final double mx, final double my, final int x, final int y, final int w, final int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}
}
