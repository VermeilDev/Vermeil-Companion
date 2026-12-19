package com.vermeil.client.gui.settings;

//? if >=26.3 {
import com.mojang.blaze3d.Blaze3D;
//?}
import com.mojang.blaze3d.platform.NativeImage;
//? if <=26.2 {
/*import net.minecraft.util.Util;
*///?}
import com.vermeil.VermeilMod;
import com.vermeil.client.gui.VermeilDraw;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.resources.IoSupplier;

/**
 * Manages resource pack discovery, priority reordering, icon caching, and repository commits
 * for the Settings Workbench's Packs tab.
 */
public final class PackManagerController {
	private static final Map<String, Identifier> PACK_ICON_CACHE = new HashMap<>();

	private final List<Pack> selectedPacks = new ArrayList<>();
	private final List<Pack> hiddenSelectedPacks = new ArrayList<>();
	private final List<Pack> availablePacks = new ArrayList<>();
	private boolean loaded;
	private boolean dirty;

	public boolean isLoaded() {
		return loaded;
	}

	public boolean isDirty() {
		return dirty;
	}

	public List<Pack> selectedPacks() {
		return selectedPacks;
	}

	public List<Pack> availablePacks() {
		return availablePacks;
	}

	public void ensureLoaded(final Minecraft mc) {
		if (!loaded) {
			load(mc, false);
		}
	}

	public void load(final Minecraft mc, final boolean reloadRepo) {
		if (mc == null) {
			return;
		}
		final PackRepository repo = mc.getResourcePackRepository();
		if (reloadRepo) {
			repo.reload();
		}
		selectedPacks.clear();
		hiddenSelectedPacks.clear();
		availablePacks.clear();
		final List<Pack> allSel = new ArrayList<>(repo.getSelectedPacks());
		for (int i = allSel.size() - 1; i >= 0; i--) {
			final Pack p = allSel.get(i);
			if (isInternalHiddenPack(p)) {
				hiddenSelectedPacks.add(p);
			} else {
				selectedPacks.add(p);
			}
		}
		for (Pack p : repo.getAvailablePacks()) {
			if (!allSel.contains(p) && !isInternalHiddenPack(p)) {
				availablePacks.add(p);
			}
		}
		loaded = true;
		dirty = false;
	}

	public void apply(final Minecraft mc) {
		if (mc == null || !dirty) {
			return;
		}
		final PackRepository repo = mc.getResourcePackRepository();
		final List<String> orderedIds = new ArrayList<>(selectedPacks.size() + hiddenSelectedPacks.size());
		for (int i = hiddenSelectedPacks.size() - 1; i >= 0; i--) {
			orderedIds.add(hiddenSelectedPacks.get(i).getId());
		}
		for (int i = selectedPacks.size() - 1; i >= 0; i--) {
			final String id = selectedPacks.get(i).getId();
			if (!orderedIds.contains(id)) {
				orderedIds.add(id);
			}
		}
		repo.setSelected(orderedIds);
		dirty = false;
		mc.options.updateResourcePacks(repo);
	}

	public boolean enablePack(final Pack pack) {
		if (pack == null || !availablePacks.remove(pack)) {
			return false;
		}
		int insertAt = 0;
		while (insertAt < selectedPacks.size() && selectedPacks.get(insertAt).isFixedPosition()) {
			insertAt++;
		}
		selectedPacks.add(insertAt, pack);
		dirty = true;
		return true;
	}

	public boolean removePack(final Pack pack) {
		if (pack == null || pack.isRequired()) {
			return false;
		}
		final int idx = selectedPacks.indexOf(pack);
		if (idx < 0) {
			return false;
		}
		selectedPacks.remove(idx);
		availablePacks.add(0, pack);
		dirty = true;
		return true;
	}

	public boolean moveUp(final Pack pack) {
		if (pack == null || pack.isFixedPosition()) {
			return false;
		}
		final int idx = selectedPacks.indexOf(pack);
		if (idx <= 0 || selectedPacks.get(idx - 1).isFixedPosition()) {
			return false;
		}
		Collections.swap(selectedPacks, idx, idx - 1);
		dirty = true;
		return true;
	}

	public boolean moveDown(final Pack pack) {
		if (pack == null || pack.isFixedPosition()) {
			return false;
		}
		final int idx = selectedPacks.indexOf(pack);
		if (idx < 0 || idx >= selectedPacks.size() - 1 || selectedPacks.get(idx + 1).isFixedPosition()) {
			return false;
		}
		Collections.swap(selectedPacks, idx, idx + 1);
		dirty = true;
		return true;
	}

	public void openPackFolder(final Minecraft mc) {
		if (mc == null) {
			return;
		}
		//? if >=26.3 {
		Blaze3D.openPath(mc.getResourcePackDirectory());
		//?}
		//? if <=26.2 {
		/*Util.getPlatform().openPath(mc.getResourcePackDirectory());
		*///?}
	}

	public Identifier getPackIcon(final Minecraft mc, final Pack pack) {
		if (mc == null || pack == null) {
			return null;
		}
		final String id = pack.getId();
		if (PACK_ICON_CACHE.containsKey(id)) {
			return PACK_ICON_CACHE.get(id);
		}
		Identifier loadedTex = null;
		//? if >=26.3 {
		try (Stream<PackResources> stream = pack.open()) {
			final List<PackResources> resources = stream.toList();
			for (PackResources res : resources) {
				try (res) {
					if (loadedTex != null) {
						continue;
					}
					final IoSupplier<InputStream> iconSup = res.getRootResource("pack.png");
					if (iconSup == null) {
						continue;
					}
					try (InputStream in = iconSup.get()) {
						final NativeImage img = NativeImage.read(in);
						final String safeKey = id.replaceAll("[^a-z0-9_.-]", "_").toLowerCase();
						final Identifier texId = Identifier.fromNamespaceAndPath(
							VermeilMod.MOD_ID,
							"dynamic/pack_" + Integer.toHexString(id.hashCode()) + "_" + safeKey
						);
						VermeilDraw.registerDynamicTexture(mc, texId, texId.toString(), img);
						loadedTex = texId;
					}
				} catch (Exception ignored) {
				}
			}
		} catch (Exception ignored) {
		}
		//?}
		//? if <=26.2 {
		/*try (PackResources res = pack.open()) {
			final IoSupplier<InputStream> iconSup = res.getRootResource("pack.png");
			if (iconSup != null) {
				try (InputStream in = iconSup.get()) {
					final NativeImage img = NativeImage.read(in);
					final String safeKey = id.replaceAll("[^a-z0-9_.-]", "_").toLowerCase();
					final Identifier texId = Identifier.fromNamespaceAndPath(
						VermeilMod.MOD_ID,
						"dynamic/pack_" + Integer.toHexString(id.hashCode()) + "_" + safeKey
					);
					VermeilDraw.registerDynamicTexture(mc, texId, texId.toString(), img);
					loadedTex = texId;
				}
			}
		} catch (Exception ignored) {
		}
		*///?}
		PACK_ICON_CACHE.put(id, loadedTex);
		return loadedTex;
	}

	private static boolean isInternalHiddenPack(final Pack pack) {
		if (pack == null) {
			return true;
		}
		try {
			final java.lang.reflect.Method m = pack.getClass().getMethod("fabric_isHidden");
			if (Boolean.TRUE.equals(m.invoke(pack))) {
				return true;
			}
		} catch (Throwable ignored) {
		}
		try {
			final java.lang.reflect.Method m = pack.getClass().getMethod("isHidden");
			if (Boolean.TRUE.equals(m.invoke(pack))) {
				return true;
			}
		} catch (Throwable ignored) {
		}
		final String id = pack.getId();
		if ("vanilla".equals(id) || "fabric".equals(id) || "high_contrast".equals(id) || "programmer_art".equals(id)) {
			return false;
		}
		return pack.isRequired() && pack.getTitle().getString().startsWith("Fabric Mod ");
	}
}
