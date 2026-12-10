package com.vermeil.client.gui;

import com.vermeil.client.gui.diorama.TitleDioramaRenderer;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;

/**
 * Single source of truth for selectable Vermeil Title Screen scenes:
 * live 3D voxel dioramas (Cherry Shrine, Snowy Village, Lush Cave — overridable via
 * vanilla Structure Block {@code .nbt} files in {@code companion/scenes/}) plus Vanilla panorama.
 */
public final class SceneBackdrop {
	private static final List<String[]> SCENES = Arrays.asList(
		new String[] {"cherry-grove", "Cherry Shrine"},
		new String[] {"snowy-village", "Snowy Village"},
		new String[] {"lush-cave", "Lush Cave"},
		new String[] {"panorama", "Vanilla"}
	);

	private SceneBackdrop() {
	}

	public static List<String[]> sceneList() {
		return SCENES;
	}

	public static boolean isSceneAvailable(final String id) {
		return "cherry-grove".equals(id) || "snowy-village".equals(id) || "lush-cave".equals(id) || "panorama".equals(id);
	}

	public static boolean isDioramaActive(final String id) {
		return TitleDioramaRenderer.isDioramaScene(id);
	}

	public static boolean isCapturing() {
		return false;
	}

	public static void tickCapture(final Minecraft mc) {
		// Unused — scenes are built-in or loaded from vanilla .nbt structure files.
	}
}
