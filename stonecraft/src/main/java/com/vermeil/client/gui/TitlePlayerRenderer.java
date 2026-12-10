package com.vermeil.client.gui;

import com.mojang.authlib.GameProfile;
import com.vermeil.client.cape.VermeilCape;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
//? if >=26.2 {
import net.minecraft.world.entity.EntityTypes;
//?}
//? if <26.2 {
/*import net.minecraft.world.entity.EntityType;
*///?}
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Renders the logged-in player's 3D model (live skin + live animated Vermeil Cape)
 * directly on the Title Screen via {@link AvatarRenderState} — requiring zero fake
 * {@code ClientLevel} or entity allocations, and staying 100% compatible with Sodium/Iris.
 */
public final class TitlePlayerRenderer {
	private static final int FULL_BRIGHT = 15728880;

	private final AvatarRenderState state = new AvatarRenderState();
	private Supplier<PlayerSkin> skinLookup;
	private float dragYaw = -22.0F;
	private float curHeadYaw;
	private float curHeadPitch;
	private long startNanos = System.nanoTime();

	public void addDragYaw(final float deltaDeg) {
		dragYaw = (dragYaw + deltaDeg) % 360.0F;
	}

	public void resetYaw() {
		dragYaw = -22.0F;
	}

	public void render(
		final VermeilDraw d,
		final Minecraft mc,
		final int x0,
		final int y0,
		final int x1,
		final int y1,
		final int scale,
		final int mouseX,
		final int mouseY
	) {
		if (mc == null || x1 <= x0 || y1 <= y0) {
			return;
		}
		if (skinLookup == null) {
			GameProfile profile = mc.getGameProfile();
			skinLookup = mc.getSkinManager().createLookup(profile, false);
		}

		PlayerSkin baseSkin = skinLookup.get();
		if (baseSkin == null) {
			return;
		}
		PlayerSkin finalSkin = VermeilCape.patchSkin(baseSkin);
		if (finalSkin == null) {
			finalSkin = baseSkin;
		}

		float timeSec = (System.nanoTime() - startNanos) / 1_000_000_000.0F;
		float centerX = (x0 + x1) * 0.5F;
		float headY = y0 + (y1 - y0) * 0.28F;

		float normX = Math.max(-1.0F, Math.min(1.0F, (mouseX - centerX) / Math.max(80.0F, (x1 - x0) * 0.9F)));
		float normY = Math.max(-1.0F, Math.min(1.0F, (mouseY - headY) / Math.max(80.0F, (y1 - y0) * 0.65F)));

		// With rotateZ(PI) + LivingEntityRenderer scale(-1,-1,1), viewer-right (+normX) is -yRot
		float targetHeadYaw = -normX * 26.0F;
		float targetHeadPitch = normY * 18.0F;
		curHeadYaw += (targetHeadYaw - curHeadYaw) * 0.14F;
		curHeadPitch += (targetHeadPitch - curHeadPitch) * 0.14F;

		//? if >=26.2 {
		state.entityType = EntityTypes.PLAYER;
		//?}
		//? if <26.2 {
		/*state.entityType = EntityType.PLAYER;
		*///?}
		state.skin = finalSkin;
		state.scale = 1.0F;
		state.ageScale = 1.0F;
		state.lightCoords = FULL_BRIGHT;
		state.showHat = true;
		state.showJacket = true;
		state.showLeftPants = true;
		state.showRightPants = true;
		state.showLeftSleeve = true;
		state.showRightSleeve = true;
		state.showCape = VermeilCape.isActive() || (!VermeilCape.isCapeDisabled() && finalSkin.cape() != null);
		state.capeFlap = 5.0F + (float) Math.sin(timeSec * 1.6F) * 2.4F;
		state.capeLean = 12.0F + (float) Math.sin(timeSec * 1.1F) * 3.0F;
		state.capeLean2 = (float) Math.cos(timeSec * 0.9F) * 2.0F;

		state.bodyRot = 180.0F;
		state.yRot = curHeadYaw;
		state.xRot = curHeadPitch;

		// Flip upright (Z 180 deg), apply slight downward camera pitch, and drag-rotatable body yaw
		Quaternionf pose = new Quaternionf()
			.rotateZ((float) Math.PI)
			.rotateX((float) Math.toRadians(6.0))
			.rotateY((float) Math.toRadians(dragYaw));
		Quaternionf cameraAngle = new Quaternionf().rotateX((float) Math.toRadians(-6.0));
		Vector3f translation = new Vector3f(0.0F, 0.92F, 0.0F);

		//? if >=26.1 {
		d.raw().entity(state, (float) scale, translation, pose, cameraAngle, x0, y0, x1, y1);
		//?}
		//? if <=1.21.11 {
		/*d.raw().submitEntityRenderState(state, (float) scale, translation, pose, cameraAngle, x0, y0, x1, y1);
		*///?}
	}
}
