/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.theme;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.compositing.Gradient;

/**
 * The animated look of a widget between two states: when the state changes, each key of {@link #KEYS} moves from the
 * value shown to the value of the new state, along the {@link Transition} of the new state. A widget calls
 * {@link #update} when it is drawn, reads {@link #value(String)} while {@link #isRunning()}, and asks for one more
 * frame while it runs; idle, it asks for nothing (no frame, no CPU). The last frame shows the values of the new state
 * exactly. Only the drawn values move: the layout keys (padding, border width, radius) never animate.
 */
public final class StateTransition {
	/** The keys that animate: the fill, the frame, the shadow, the glow, the outline and the text color. */
	public static final List<String> KEYS = List.of("background", "border-color", "shadow-color", "shadow-blur",
			"shadow-offset", "glow-color", "glow-blur", "glow-spread", "outline-color", "outline-width",
			"outline-offset", "text-color");

	private Style style = null;
	private int state = -1;
	private final Map<String, Object> from = new HashMap<>();
	private final Map<String, Object> to = new HashMap<>();
	private final Map<String, Transition.Item> items = new HashMap<>();
	private long start = 0;
	private long now = 0;
	private boolean running = false;

	/**
	 * Follow the state of the widget, at each drawing. The first call, a new style (a theme switched), animations off
	 * ({@link ThemeManager#setAnimations(boolean)}) or a transition that animates nothing show the new state at once.
	 * @param style the style of the widget
	 * @param state its state (a mask of {@link StyleState} bits)
	 * @param transition the transition of the new state ({@link Transition#of(Style, int)}, or the widget's own)
	 * @param time the time of the frame ({@link ThemeManager#animationTime()}), nanoseconds
	 * @return whether it still runs after this frame (ask for one more)
	 */
	public boolean update(final Style style, final int state, final Transition transition, final long time) {
		this.now = time;
		if (style != this.style || this.state == -1) {
			this.style = style;
			this.state = state;
			this.running = false;
			return false;
		}
		if (state != this.state) {
			final boolean animate = ThemeManager.isAnimations() && transition != null && !transition.isEmpty();
			final Map<String, Object> shown = new HashMap<>();
			if (animate) {
				for (final String key : KEYS) {
					shown.put(key, this.running ? value(key) : style.get(key, this.state));
				}
			}
			this.state = state;
			this.running = false;
			if (!animate) {
				return false;
			}
			this.from.clear();
			this.to.clear();
			this.items.clear();
			for (final String key : KEYS) {
				final Object target = style.get(key, state);
				final Object before = shown.get(key);
				final Transition.Item item = transition.find(key);
				if (item == null || item.duration() + item.delay() <= 0.0f || same(before, target)) {
					continue;
				}
				this.from.put(key, before);
				this.to.put(key, target);
				this.items.put(key, item);
			}
			this.start = time;
			this.running = !this.items.isEmpty();
			return this.running;
		}
		if (this.running) {
			this.running = false;
			for (final Map.Entry<String, Transition.Item> entry : this.items.entrySet()) {
				if (progress(entry.getValue()) < 1.0f) {
					this.running = true;
					break;
				}
			}
		}
		return this.running;
	}

	private static boolean same(final Object first, final Object second) {
		return first == null ? second == null : first.equals(second);
	}

	/** The progress of a key at the time of the frame, its easing applied: 0 to 1. */
	private float progress(final Transition.Item item) {
		final float elapsed = (this.now - this.start) / 1_000_000.0f - item.delay();
		if (elapsed <= 0.0f) {
			return 0.0f;
		}
		if (item.duration() <= 0.0f || elapsed >= item.duration()) {
			return 1.0f;
		}
		return item.easing().apply(elapsed / item.duration());
	}

	/** @return whether a transition runs: read the values with {@link #value(String)} */
	public boolean isRunning() {
		return this.running;
	}

	/** @return the state the widget is drawn in (the target of the transition), -1 before the first drawing */
	public int getState() {
		return this.state;
	}

	/**
	 * Whether a key moves in the running transition.
	 * @param key the key
	 * @return true when it moves now
	 */
	public boolean animates(final String key) {
		return this.running && this.items.containsKey(key);
	}

	/**
	 * The value of a key at the time of the last frame: between the shown one and the target while it runs, the
	 * style's in the state otherwise.
	 * @param key a key of {@link #KEYS} (another is read from the style)
	 * @return the value, null when none
	 */
	public Object value(final String key) {
		final Transition.Item item = this.items.get(key);
		if (!this.running || item == null) {
			return this.style == null ? null : this.style.get(key, this.state);
		}
		return mix(this.from.get(key), this.to.get(key), progress(item));
	}

	/**
	 * A value between two of a style: colors mixed with their alpha (a missing color is the other one transparent),
	 * gradients stop by stop (a color against a gradient is that color at each stop; two gradients that do not mix
	 * jump at half way), numbers and lists of numbers moved (a missing number is 0; a single number {@code n} stands
	 * for {@code [0, n]} against a pair, as a {@code shadow-offset}); anything else jumps at half way.
	 * @param from the value at 0
	 * @param to the value at 1
	 * @param ratio 0 to 1
	 * @return {@code from} at 0, {@code to} at 1 exactly, a value between otherwise
	 */
	public static Object mix(final Object from, final Object to, final float ratio) {
		if (ratio <= 0.0f) {
			return from;
		}
		if (ratio >= 1.0f || from == to) {
			return to;
		}
		if (from instanceof final Color first && to instanceof final Color second) {
			return Theme.mix(first, second, ratio);
		}
		if (from instanceof final Color first && to == null) {
			return Theme.mix(first, first.withA(0.0f), ratio);
		}
		if (from == null && to instanceof final Color second) {
			return Theme.mix(second.withA(0.0f), second, ratio);
		}
		if (from instanceof Gradient || to instanceof Gradient) {
			final Gradient first = asGradient(from, to);
			final Gradient second = asGradient(to, from);
			if (first != null && second != null) {
				final Gradient out = Gradient.interpolate(first, second, ratio);
				if (out != null) {
					return out;
				}
			}
			return ratio < 0.5f ? from : to;
		}
		final float[] first = numbers(from);
		final float[] second = numbers(to);
		if (first != null && second != null) {
			if (first.length == 1 && second.length == 1) {
				return first[0] + (second[0] - first[0]) * ratio;
			}
			final float[] start = pair(first);
			final float[] end = pair(second);
			if (start != null && end != null) {
				return List.of(start[0] + (end[0] - start[0]) * ratio, start[1] + (end[1] - start[1]) * ratio);
			}
		}
		return ratio < 0.5f ? from : to;
	}

	/** A value as a gradient, a color (or nothing) spread on the stops of the other. */
	private static Gradient asGradient(final Object value, final Object other) {
		if (value instanceof final Gradient gradient) {
			return gradient;
		}
		if (other instanceof final Gradient gradient) {
			final Color color = value instanceof final Color plain ? plain : null;
			return gradient.map(stop -> color != null ? color : stop.withA(0.0f));
		}
		return null;
	}

	/** The numbers of a value: a number, a list of numbers, nothing (0); null for another value. */
	private static float[] numbers(final Object value) {
		if (value == null) {
			return new float[] { 0.0f };
		}
		if (value instanceof final Float number) {
			return new float[] { number };
		}
		if (value instanceof final List<?> list && !list.isEmpty() && list.size() <= 2) {
			final float[] out = new float[list.size()];
			for (int iii = 0; iii < out.length; iii++) {
				if (!(list.get(iii) instanceof final Float number)) {
					return null;
				}
				out[iii] = number;
			}
			return out;
		}
		return null;
	}

	private static float[] pair(final float[] values) {
		return values.length == 2 ? values : values.length == 1 ? new float[] { 0.0f, values[0] } : null;
	}

	/**
	 * The keys that move in the running transition.
	 * @return the keys (a copy), empty when idle
	 */
	public List<String> animatedKeys() {
		return this.running ? new ArrayList<>(this.items.keySet()) : List.of();
	}
}
