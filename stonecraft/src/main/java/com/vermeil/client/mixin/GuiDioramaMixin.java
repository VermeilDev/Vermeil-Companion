package com.vermeil.client.mixin;

import com.vermeil.client.gui.diorama.TitleDioramaRenderer;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks the start of {@code GuiRenderer.render()} to render Vermeil's full-screen,
 * depth-tested 3D voxel diorama + live 3D player right behind the 2D Title Screen UI.
 */
@Mixin(GuiRenderer.class)
public abstract class GuiDioramaMixin {
	@Shadow
	@Final
	private FeatureRenderDispatcher featureRenderDispatcher;

	@Inject(method = "render", at = @At("HEAD"))
	private void vermeil$renderTitleDiorama(final CallbackInfo ci) {
		TitleDioramaRenderer.renderIfArmed(this.featureRenderDispatcher);
	}
}
