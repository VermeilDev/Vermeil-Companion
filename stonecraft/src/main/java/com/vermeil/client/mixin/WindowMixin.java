package com.vermeil.client.mixin;

import com.mojang.blaze3d.platform.Window;
import java.nio.IntBuffer;
//? if <=1.21.11 {
/*import org.lwjgl.glfw.GLFW;
*///?}
//? if >=26.1 {
import org.lwjgl.sdl.SDLVideo;
//?}
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
//? if >=26.1 {
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//?}
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Opens Minecraft natively maximized on frame 0 when Vermeil Launcher passes
 * {@code -Dvermeil.startMaximized=true}, eliminating the post-launch resize flash and
 * splash-screen framebuffer distortion caused by maximizing the window externally after creation.
 *
 * <p>On Minecraft 26.1+ (SDL3), adds {@link SDLVideo#SDL_WINDOW_MAXIMIZED} at creation time and
 * skips the initial constructor {@code applyWindowed()} shrink while preserving the configured
 * restore resolution. On 1.21.11 (GLFW), sets {@link GLFW#GLFW_MAXIMIZED} prior to
 * {@code glfwCreateWindow}.
 */
@Mixin(Window.class)
public abstract class WindowMixin {
	@Unique
	private static final String VERMEIL_START_MAXIMIZED_PROP = "vermeil.startMaximized";

	@Shadow
	@Final
	private long handle;

	@Shadow
	private boolean fullscreen;

	@Shadow
	private int width;

	@Shadow
	private int height;

	//? if <=1.21.11 {
	/*@Shadow
	private int framebufferWidth;

	@Shadow
	private int framebufferHeight;
	*///?}

	//? if >=26.1 {
	@Shadow
	private boolean fullscreenRequested;

	@Shadow
	protected abstract void refreshFramebufferSize();

	@Unique
	private boolean vermeil$startupMaximizePending;

	@ModifyArg(
		method = "createWindow",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/renderpearl/api/device/GpuBackend;createWindow(Ljava/lang/String;IIJ)J"
		),
		index = 3
	)
	private long vermeil$addMaximizedFlag(final long flags) {
		if (!this.fullscreenRequested && Boolean.getBoolean(VERMEIL_START_MAXIMIZED_PROP)) {
			this.vermeil$startupMaximizePending = true;
			return flags | SDLVideo.SDL_WINDOW_MAXIMIZED;
		}
		return flags;
	}

	@Inject(method = "applyWindowed", at = @At("HEAD"), cancellable = true)
	private void vermeil$keepInitialMaximized(final CallbackInfoReturnable<Boolean> cir) {
		if (this.vermeil$startupMaximizePending) {
			this.vermeil$startupMaximizePending = false;
			// Preserve the native maximized state created above instead of shrinking back to
			// windowedWidth x windowedHeight during Window.<init>; normal F11 restores still run.
			cir.setReturnValue(true);
		}
	}

	@Inject(
		method = "<init>(Lcom/mojang/blaze3d/platform/WindowEventHandler;Lcom/mojang/blaze3d/platform/DisplayData;Ljava/lang/String;ZLjava/lang/String;Lcom/mojang/blaze3d/platform/MonitorManager;Lcom/mojang/renderpearl/api/device/GpuBackend;I)V",
		at = @At("RETURN")
	)
	private void vermeil$syncInitialMaximizedBounds26(final CallbackInfo ci) {
		if (this.fullscreen || !Boolean.getBoolean(VERMEIL_START_MAXIMIZED_PROP)) {
			return;
		}
		SDLVideo.SDL_SyncWindow(this.handle);
		try (MemoryStack stack = MemoryStack.stackPush()) {
			final IntBuffer wBuf = stack.mallocInt(1);
			final IntBuffer hBuf = stack.mallocInt(1);
			if (SDLVideo.SDL_GetWindowSize(this.handle, wBuf, hBuf)) {
				final int w = wBuf.get(0);
				final int h = hBuf.get(0);
				if (w > 0 && h > 0) {
					this.width = w;
					this.height = h;
				}
			}
		}
		this.refreshFramebufferSize();
	}
	//?}

	//? if <=1.21.11 {
	/*@Inject(
		method = "<init>",
		at = @At(
			value = "INVOKE",
			target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J"
		)
	)
	private void vermeil$hintGlfwMaximized(final CallbackInfo ci) {
		if (!this.fullscreen && Boolean.getBoolean(VERMEIL_START_MAXIMIZED_PROP)) {
			GLFW.glfwWindowHint(GLFW.GLFW_MAXIMIZED, GLFW.GLFW_TRUE);
		}
	}

	@Inject(method = "<init>", at = @At("RETURN"))
	private void vermeil$syncInitialMaximizedBounds121(final CallbackInfo ci) {
		if (this.fullscreen || !Boolean.getBoolean(VERMEIL_START_MAXIMIZED_PROP)) {
			return;
		}
		try (MemoryStack stack = MemoryStack.stackPush()) {
			final IntBuffer wBuf = stack.mallocInt(1);
			final IntBuffer hBuf = stack.mallocInt(1);
			GLFW.glfwGetWindowSize(this.handle, wBuf, hBuf);
			if (wBuf.get(0) > 0 && hBuf.get(0) > 0) {
				this.width = wBuf.get(0);
				this.height = hBuf.get(0);
			}
			final IntBuffer fwBuf = stack.mallocInt(1);
			final IntBuffer fhBuf = stack.mallocInt(1);
			GLFW.glfwGetFramebufferSize(this.handle, fwBuf, fhBuf);
			if (fwBuf.get(0) > 0 && fhBuf.get(0) > 0) {
				this.framebufferWidth = fwBuf.get(0);
				this.framebufferHeight = fhBuf.get(0);
			}
		}
	}
	*///?}
}
