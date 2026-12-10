package com.vermeil.client.gui;

import java.util.Random;

/**
 * Lightweight 2D ambient particle layer for the Vermeil Title Screen:
 * supports falling pink sakura petals (Cherry Grove), gentle snowfall (Snowy Village),
 * and rising glowing voxel embers (Lush Cave / Captured / Vanilla).
 */
public final class MenuEmbers {
	public enum Mood {
		EMBERS,
		PETALS,
		SNOW
	}

	private static final int COUNT = 44;

	private final float[] x = new float[COUNT];
	private final float[] y = new float[COUNT];
	private final float[] vx = new float[COUNT];
	private final float[] vy = new float[COUNT];
	private final float[] size = new float[COUNT];
	private final float[] phase = new float[COUNT];
	private final boolean[] warm = new boolean[COUNT];

	private long lastNanos;
	private boolean initialized;

	public MenuEmbers() {
		final Random rng = new Random(0x5645524DL);
		for (int i = 0; i < COUNT; i++) {
			x[i] = rng.nextFloat();
			y[i] = rng.nextFloat();
			vx[i] = (rng.nextFloat() - 0.5F) * 0.014F;
			vy[i] = -(0.018F + rng.nextFloat() * 0.032F);
			size[i] = 1.5F + rng.nextFloat() * 2.1F;
			phase[i] = rng.nextFloat() * (float) (Math.PI * 2.0);
			warm[i] = rng.nextFloat() < 0.34F;
		}
		lastNanos = System.nanoTime();
		initialized = true;
	}

	public void render(final VermeilDraw d, final int width, final int height, final Mood mood) {
		if (!initialized || width <= 0 || height <= 0) {
			return;
		}
		final long now = System.nanoTime();
		final float dt = Math.min(0.05F, Math.max(0.0F, (now - lastNanos) / 1_000_000_000.0F));
		lastNanos = now;

		final int accentRgb = VermeilTheme.accent() & 0x00FFFFFF;
		final int goldRgb = 0xFACC15;
		final boolean falling = (mood == Mood.PETALS || mood == Mood.SNOW);
		final float windX = (mood == Mood.PETALS) ? 0.022F : 0.0F;
		final float speedY = (mood == Mood.PETALS) ? -1.35F : (mood == Mood.SNOW ? -1.55F : 1.0F);

		for (int i = 0; i < COUNT; i++) {
			phase[i] += dt * 1.8F;
			x[i] += (vx[i] + windX + (float) Math.sin(phase[i]) * 0.008F) * dt;
			y[i] += vy[i] * speedY * dt;

			if (!falling && y[i] < -0.04F) {
				y[i] = 1.04F;
				x[i] = (x[i] + 0.37F) % 1.0F;
			} else if (falling && y[i] > 1.04F) {
				y[i] = -0.04F;
				x[i] = (x[i] + 0.37F) % 1.0F;
			} else if (y[i] < -0.04F || y[i] > 1.04F) {
				y[i] = falling ? 0.0F : 1.0F;
			}
			if (x[i] < -0.02F) {
				x[i] += 1.04F;
			} else if (x[i] > 1.02F) {
				x[i] -= 1.04F;
			}

			final float edgeFade = Math.min(1.0F, Math.min(y[i] * 4.5F, (1.0F - y[i]) * 5.0F));
			if (edgeFade <= 0.01F) {
				continue;
			}
			final float flicker = 0.68F + 0.32F * (float) Math.sin(phase[i] * 1.7F);
			final int alpha = Math.max(10, Math.min(200, Math.round(edgeFade * flicker * 155.0F)));
			final int rgb = switch (mood) {
				case PETALS -> warm[i] ? 0xFFD6E8 : 0xF9A8D4;
				case SNOW -> warm[i] ? 0xF4F8FF : 0xCBE0FF;
				case EMBERS -> warm[i] ? goldRgb : accentRgb;
			};

			final int px = Math.round(x[i] * width);
			final int py = Math.round(y[i] * height);
			final int sz = Math.max(1, Math.round(mood == Mood.PETALS ? size[i] + 0.8F : size[i]));

			if (mood == Mood.PETALS) {
				// Delicate horizontal sakura petal silhouette
				final int pw = sz + 1;
				final int ph = Math.max(1, sz - 1);
				d.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, ((alpha / 4) << 24) | rgb);
				d.fill(px, py, px + pw, py + ph, (alpha << 24) | rgb);
			} else {
				d.fill(px - 1, py - 1, px + sz + 1, py + sz + 1, ((alpha / 4) << 24) | rgb);
				d.fill(px, py, px + sz, py + sz, (alpha << 24) | rgb);
			}
		}
	}
}
