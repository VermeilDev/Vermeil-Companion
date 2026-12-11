package com.vermeil.client.cape;

import com.mojang.blaze3d.platform.NativeImage;
//? if >=26.4 {
/*import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import net.minecraft.client.renderer.texture.TextureResources;
*///?}
//? if <=26.3 {
import java.util.List;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TickableTexture;
//?}

/**
 * A cape texture that cycles through pre-decoded frames.
 */
//? if >=26.4 {
/*public class VermeilCapeTexture implements AutoCloseable {
	private final TextureResources resources;
	private final List<NativeImage> frames;
	private final long frameTimeMs;
	private final long startMs = System.currentTimeMillis();
	private int currentFrame;

	public VermeilCapeTexture(final NativeImage active, final List<NativeImage> frames, final long frameTimeMs) {
		try (active) {
			this.resources = TextureResources.from2dImage(() -> "Vermeil custom cape", active);
		}
		this.frames = frames;
		this.frameTimeMs = Math.max(1L, frameTimeMs);
	}

	public TextureResources resources() {
		return resources;
	}

	public void tick() {
		if (frames.size() <= 1) {
			return;
		}
		final long elapsed = System.currentTimeMillis() - startMs;
		final int index = (int) ((elapsed / frameTimeMs) % frames.size());
		if (index != currentFrame) {
			currentFrame = index;
			frames.get(index).writeToGpuTexture(
				RenderSystem.getDevice().createCommandEncoder(),
				resources.texture()
			);
		}
	}

	@Override
	public void close() {
		for (NativeImage frame : frames) {
			frame.close();
		}
	}
}
*///?}
//? if <=26.3 {
public class VermeilCapeTexture extends DynamicTexture implements TickableTexture {
	private final List<NativeImage> frames;
	private final long frameTimeMs;
	private final long startMs = System.currentTimeMillis();
	private int currentFrame;

	public VermeilCapeTexture(final NativeImage active, final List<NativeImage> frames, final long frameTimeMs) {
		super(() -> "Vermeil custom cape", active);
		this.frames = frames;
		this.frameTimeMs = Math.max(1L, frameTimeMs);
	}

	@Override
	public void tick() {
		if (frames.size() <= 1) {
			return;
		}
		long elapsed = System.currentTimeMillis() - startMs;
		int index = (int) ((elapsed / frameTimeMs) % frames.size());
		if (index != currentFrame) {
			currentFrame = index;
			NativeImage pixels = getPixels();
			if (pixels != null) {
				pixels.copyFrom(frames.get(index));
				upload();
			}
		}
	}

	@Override
	public void close() {
		super.close();
		for (NativeImage frame : frames) {
			frame.close();
		}
	}
}
//?}
