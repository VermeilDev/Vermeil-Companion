package com.vermeil.client.gui.settings;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.OptionInstance;

/**
 * Direct declarative binders from Mojang's {@link OptionInstance} to Vermeil {@link SettingNode}s.
 *
 * <p>Always routes mutations through {@link OptionInstance#set(Object)} so Mojang's built-in
 * {@code onValueUpdate} callbacks (e.g., {@code GraphicsPreset} auto-sync and engine notifications)
 * execute faithfully without desynchronizing stored state.
 */
public final class VanillaOptionAdapter {
	private VanillaOptionAdapter() {
	}

	public static SettingNode.ToggleNode bool(
		final SettingCategory cat,
		final String id,
		final OptionInstance<Boolean> opt,
		final String title,
		final String desc,
		final String keywords,
		final OptionFlag flag,
		final String collapseGroup
	) {
		return new SettingNode.ToggleNode(
			cat, id, title, desc, keywords, false, flag, collapseGroup,
			() -> Boolean.TRUE.equals(opt.get()),
			opt::set
		);
	}

	public static SettingNode.SliderNode intSlider(
		final SettingCategory cat,
		final String id,
		final OptionInstance<Integer> opt,
		final int min,
		final int max,
		final int step,
		final Function<Integer, String> formatter,
		final String title,
		final String desc,
		final String keywords,
		final OptionFlag flag,
		final String collapseGroup
	) {
		final int safeSpan = Math.max(1, max - min);
		final int safeStep = Math.max(1, step);
		return new SettingNode.SliderNode(
			cat, id, title, desc, keywords, false, flag, collapseGroup,
			() -> clamp01((opt.get() - min) / (float) safeSpan),
			frac -> {
				final float c = clamp01(frac);
				int raw = min + Math.round(c * safeSpan);
				if (safeStep > 1) {
					raw = min + Math.round((raw - min) / (float) safeStep) * safeStep;
				}
				final int clamped = Math.max(min, Math.min(max, raw));
				if (!Objects.equals(opt.get(), clamped)) {
					opt.set(clamped);
				}
			},
			() -> formatter.apply(opt.get())
		);
	}

	public static SettingNode.SliderNode doubleSlider(
		final SettingCategory cat,
		final String id,
		final OptionInstance<Double> opt,
		final double min,
		final double max,
		final double step,
		final Function<Double, String> formatter,
		final String title,
		final String desc,
		final String keywords,
		final OptionFlag flag,
		final String collapseGroup
	) {
		final double safeSpan = Math.max(0.0001, max - min);
		return new SettingNode.SliderNode(
			cat, id, title, desc, keywords, false, flag, collapseGroup,
			() -> clamp01((float) ((opt.get() - min) / safeSpan)),
			frac -> {
				final double c = clamp01(frac);
				double val = min + c * safeSpan;
				if (step > 0.0) {
					val = min + Math.round((val - min) / step) * step;
				}
				val = Math.max(min, Math.min(max, val));
				if (Math.abs(opt.get() - val) > 0.00001) {
					opt.set(val);
				}
			},
			() -> formatter.apply(opt.get())
		);
	}

	public static <T> SettingNode.CycleNode cycle(
		final SettingCategory cat,
		final String id,
		final OptionInstance<T> opt,
		final T[] cycleValues,
		final Function<T, String> formatter,
		final String title,
		final String desc,
		final String keywords,
		final OptionFlag flag,
		final String collapseGroup
	) {
		return new SettingNode.CycleNode(
			cat, id, title, desc, keywords, false, flag, collapseGroup,
			() -> formatter.apply(opt.get()),
			delta -> {
				if (cycleValues == null || cycleValues.length == 0) {
					return;
				}
				final T cur = opt.get();
				int idx = -1;
				for (int i = 0; i < cycleValues.length; i++) {
					if (Objects.equals(cycleValues[i], cur)) {
						idx = i;
						break;
					}
				}
				final int nextIdx;
				if (idx < 0) {
					// e.g., GraphicsPreset.CUSTOM -> stepping forward picks FAST, backward picks FABULOUS
					nextIdx = delta >= 0 ? 0 : (cycleValues.length - 1);
				} else {
					nextIdx = Math.floorMod(idx + delta, cycleValues.length);
				}
				opt.set(cycleValues[nextIdx]);
			}
		);
	}

	public static SettingNode.CycleNode dynamicStringCycle(
		final SettingCategory cat,
		final String id,
		final OptionInstance<String> opt,
		final Supplier<List<String>> valuesSupplier,
		final Function<String, String> formatter,
		final String title,
		final String desc,
		final String keywords,
		final OptionFlag flag,
		final String collapseGroup
	) {
		return new SettingNode.CycleNode(
			cat, id, title, desc, keywords, false, flag, collapseGroup,
			() -> formatter.apply(opt.get()),
			delta -> {
				final List<String> values = valuesSupplier.get();
				if (values == null || values.isEmpty()) {
					return;
				}
				final String cur = opt.get();
				final int idx = values.indexOf(cur);
				final int nextIdx = idx < 0
					? (delta >= 0 ? 0 : values.size() - 1)
					: Math.floorMod(idx + delta, values.size());
				opt.set(values.get(nextIdx));
			}
		);
	}

	public static float clamp01(final float f) {
		return Math.max(0.0F, Math.min(1.0F, f));
	}
}
