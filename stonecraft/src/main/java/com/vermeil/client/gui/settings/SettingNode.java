package com.vermeil.client.gui.settings;

import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.server.packs.repository.Pack;

/**
 * Declarative, strongly-typed UI node descriptors for {@code VermeilSettingsScreen}.
 *
 * <p>Every interactive control carries its own typed read/write lambdas and {@link OptionFlag}
 * directly at construction time, eliminating string-keyed switch dispatch tables.
 */
public abstract class SettingNode {
	@FunctionalInterface
	public interface BooleanConsumer {
		void accept(boolean value);
	}

	@FunctionalInterface
	public interface FloatConsumer {
		void accept(float fraction);
	}

	@FunctionalInterface
	public interface FloatSupplier {
		float getAsFloat();
	}

	public final SettingCategory category;
	public final String id;
	public final String title;
	public final String desc;
	public final String keywords;
	public final boolean fullWidth;
	public final OptionFlag flag;
	/** Optional collapsible group key; when non-null, node is hidden while that group is collapsed. */
	public final String collapseGroup;

	// Layout coordinates computed by VermeilSettingsScreen.relayoutItems()
	public int x;
	public int y;
	public int w;
	public int h;

	protected SettingNode(
		final SettingCategory category,
		final String id,
		final String title,
		final String desc,
		final String extraKeywords,
		final boolean fullWidth,
		final OptionFlag flag,
		final String collapseGroup
	) {
		this.category = category;
		this.id = id;
		this.title = title;
		this.desc = desc;
		this.keywords = (title + " " + desc + " " + extraKeywords + " " + category.label()).toLowerCase(Locale.ROOT);
		this.fullWidth = fullWidth;
		this.flag = flag;
		this.collapseGroup = collapseGroup;
	}

	/** Whether this node counts toward the sidebar category badge number. */
	public boolean countsInBadge() {
		return false;
	}

	/** Whether this node appears in global search results. */
	public boolean searchable() {
		return true;
	}

	public static final class SectionNode extends SettingNode {
		public SectionNode(final SettingCategory cat, final String label, final String collapseGroup) {
			super(cat, "sec_" + cat.ordinal() + "_" + label, label, "", "", true, OptionFlag.NONE, collapseGroup);
		}

		@Override
		public boolean searchable() {
			return false;
		}
	}

	public static final class DisclosureNode extends SettingNode {
		public final String groupKey;
		public final BooleanSupplier expandedGetter;
		public final Runnable onToggle;

		public DisclosureNode(
			final SettingCategory cat,
			final String id,
			final String groupKey,
			final String title,
			final String desc,
			final BooleanSupplier expandedGetter,
			final Runnable onToggle
		) {
			super(cat, id, title, desc, "vanilla fallback video advanced", true, OptionFlag.NONE, null);
			this.groupKey = groupKey;
			this.expandedGetter = expandedGetter;
			this.onToggle = onToggle;
		}

		@Override
		public boolean searchable() {
			return false;
		}
	}

	public static final class BannerNode extends SettingNode {
		public final boolean warning;

		public BannerNode(
			final SettingCategory cat,
			final String id,
			final String title,
			final String desc,
			final boolean warning,
			final String collapseGroup
		) {
			super(cat, id, title, desc, "", true, OptionFlag.NONE, collapseGroup);
			this.warning = warning;
		}

		@Override
		public boolean searchable() {
			return false;
		}
	}

	public static final class EngineHeroNode extends SettingNode {
		public final String modId;
		public final String versionBadge;
		public final List<String> layerNames;
		public final Runnable onOpen;

		public EngineHeroNode(
			final SettingCategory cat,
			final String id,
			final String modId,
			final String title,
			final String desc,
			final String versionBadge,
			final List<String> layerNames,
			final String extraKeywords,
			final Runnable onOpen
		) {
			super(cat, id, title, desc, extraKeywords + " " + String.join(" ", layerNames), true, OptionFlag.NONE, null);
			this.modId = modId;
			this.versionBadge = versionBadge;
			this.layerNames = layerNames;
			this.onOpen = onOpen;
		}

		@Override
		public boolean countsInBadge() {
			return true;
		}
	}

	public static final class ToggleNode extends SettingNode {
		public final BooleanSupplier getter;
		public final BooleanConsumer setter;

		public ToggleNode(
			final SettingCategory cat,
			final String id,
			final String title,
			final String desc,
			final String keywords,
			final boolean fullWidth,
			final OptionFlag flag,
			final String collapseGroup,
			final BooleanSupplier getter,
			final BooleanConsumer setter
		) {
			super(cat, id, title, desc, keywords, fullWidth, flag, collapseGroup);
			this.getter = getter;
			this.setter = setter;
		}

		@Override
		public boolean countsInBadge() {
			return collapseGroup == null;
		}
	}

	public static final class SliderNode extends SettingNode {
		public final FloatSupplier fractionGetter;
		public final FloatConsumer fractionSetter;
		public final Supplier<String> labelGetter;

		public SliderNode(
			final SettingCategory cat,
			final String id,
			final String title,
			final String desc,
			final String keywords,
			final boolean fullWidth,
			final OptionFlag flag,
			final String collapseGroup,
			final FloatSupplier fractionGetter,
			final FloatConsumer fractionSetter,
			final Supplier<String> labelGetter
		) {
			super(cat, id, title, desc, keywords, fullWidth, flag, collapseGroup);
			this.fractionGetter = fractionGetter;
			this.fractionSetter = fractionSetter;
			this.labelGetter = labelGetter;
		}

		@Override
		public boolean countsInBadge() {
			return collapseGroup == null;
		}
	}

	public static final class CycleNode extends SettingNode {
		public final Supplier<String> labelGetter;
		public final IntConsumer stepAction;

		public CycleNode(
			final SettingCategory cat,
			final String id,
			final String title,
			final String desc,
			final String keywords,
			final boolean fullWidth,
			final OptionFlag flag,
			final String collapseGroup,
			final Supplier<String> labelGetter,
			final IntConsumer stepAction
		) {
			super(cat, id, title, desc, keywords, fullWidth, flag, collapseGroup);
			this.labelGetter = labelGetter;
			this.stepAction = stepAction;
		}

		@Override
		public boolean countsInBadge() {
			return collapseGroup == null;
		}
	}

	public static final class ActionCardNode extends SettingNode {
		public final String modId;
		public final String tag;
		public final Runnable onClick;

		public ActionCardNode(
			final SettingCategory cat,
			final String id,
			final String modId,
			final String title,
			final String desc,
			final String tag,
			final String keywords,
			final boolean fullWidth,
			final Runnable onClick
		) {
			super(cat, id, title, desc, keywords + " " + (modId != null ? modId : "") + " " + (tag != null ? tag : ""), fullWidth, OptionFlag.NONE, null);
			this.modId = modId;
			this.tag = tag;
			this.onClick = onClick;
		}

		@Override
		public boolean countsInBadge() {
			return true;
		}
	}

	public static final class SceneGridNode extends SettingNode {
		public SceneGridNode(final SettingCategory cat) {
			super(cat, "title_scene", "3D Lobby Backdrop", "Choose your live 3D diorama or vanilla panorama", "scene background lobby cherry snowy lush cave", true, OptionFlag.NONE, null);
		}

		@Override
		public boolean countsInBadge() {
			return true;
		}
	}

	public static final class HudPreviewNode extends SettingNode {
		public HudPreviewNode(final SettingCategory cat) {
			super(cat, "hud_preview", "Live Preview", "Minimal Info Pill preview", "", true, OptionFlag.NONE, null);
		}

		@Override
		public boolean searchable() {
			return false;
		}
	}

	public static final class KeycapDeckNode extends SettingNode {
		public KeycapDeckNode(final SettingCategory cat) {
			super(cat, "keycap_deck", "Keycap Deck", "Click any keycap or mouse button to rebind", "", true, OptionFlag.NONE, null);
		}

		@Override
		public boolean searchable() {
			return false;
		}
	}

	public static final class KeybindFiltersNode extends SettingNode {
		public KeybindFiltersNode(final SettingCategory cat) {
			super(cat, "keybind_filters", "Filters", "", "", true, OptionFlag.NONE, null);
		}

		@Override
		public boolean searchable() {
			return false;
		}
	}

	public static final class KeybindRowNode extends SettingNode {
		public final KeyMapping keyMapping;

		public KeybindRowNode(final SettingCategory cat, final KeyMapping km, final String title, final String catLabel, final String keyText) {
			super(cat, "kb_" + km.getName(), title, catLabel, "keybind hotkey control " + catLabel + " " + keyText, true, OptionFlag.SAVE_OPTIONS, null);
			this.keyMapping = km;
		}

		@Override
		public boolean countsInBadge() {
			return true;
		}
	}

	public static final class PackToolbarNode extends SettingNode {
		public PackToolbarNode(final SettingCategory cat) {
			super(cat, "pack_toolbar", "Pack Toolbar", "", "", true, OptionFlag.NONE, null);
		}

		@Override
		public boolean searchable() {
			return false;
		}
	}

	public static final class PackRowNode extends SettingNode {
		public final Pack pack;
		public final boolean selected;

		public PackRowNode(final SettingCategory cat, final Pack pack, final boolean selected) {
			super(
				cat,
				"pack_" + (selected ? "sel_" : "avail_") + pack.getId(),
				pack.getTitle().getString(),
				pack.getDescription().getString(),
				"resource pack texture " + pack.getId(),
				true,
				OptionFlag.NONE,
				null
			);
			this.pack = pack;
			this.selected = selected;
		}

		@Override
		public boolean countsInBadge() {
			return true;
		}
	}

	public static final class LangRowNode extends SettingNode {
		public final String langCode;

		public LangRowNode(final SettingCategory cat, final String code, final String name, final String region) {
			super(
				cat,
				"lang_" + code,
				name,
				region + " (" + code + ")",
				"language locale translate " + code + " " + name + " " + region,
				false,
				OptionFlag.NONE,
				null
			);
			this.langCode = code;
		}

		@Override
		public boolean countsInBadge() {
			return true;
		}
	}
}
