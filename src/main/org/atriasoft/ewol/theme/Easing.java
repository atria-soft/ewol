/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.theme;

import java.util.Locale;

/**
 * How an animated transition moves from its start to its end, as the {@code transition-timing-function} of CSS:
 * {@code linear}, {@code ease}, {@code ease-in}, {@code ease-out}, {@code ease-in-out} or
 * {@code cubic-bezier(x1, y1, x2, y2)} (the curve from (0, 0) to (1, 1) through those two control points, x the time,
 * y the progress). Immutable.
 */
public final class Easing {
	/** The same speed all along. */
	public static final Easing LINEAR = new Easing("linear", 0.0f, 0.0f, 1.0f, 1.0f);
	/** The default of CSS: fast at first, slow at the end. */
	public static final Easing EASE = new Easing("ease", 0.25f, 0.1f, 0.25f, 1.0f);
	/** Slow at first. */
	public static final Easing EASE_IN = new Easing("ease-in", 0.42f, 0.0f, 1.0f, 1.0f);
	/** Slow at the end: what a widget answering the pointer usually takes. */
	public static final Easing EASE_OUT = new Easing("ease-out", 0.0f, 0.0f, 0.58f, 1.0f);
	/** Slow at both ends. */
	public static final Easing EASE_IN_OUT = new Easing("ease-in-out", 0.42f, 0.0f, 0.58f, 1.0f);

	private final String name;
	private final float x1;
	private final float y1;
	private final float x2;
	private final float y2;

	private Easing(final String name, final float x1, final float y1, final float x2, final float y2) {
		this.name = name;
		this.x1 = x1;
		this.y1 = y1;
		this.x2 = x2;
		this.y2 = y2;
	}

	/**
	 * A cubic Bézier curve, as CSS {@code cubic-bezier(x1, y1, x2, y2)}.
	 * @param x1 the time of the first control point, 0 to 1
	 * @param y1 the progress of the first control point (may leave 0..1: the curve overshoots)
	 * @param x2 the time of the second control point, 0 to 1
	 * @param y2 the progress of the second control point
	 * @return the easing
	 * @throws IllegalArgumentException when a time is out of 0..1 (the curve would go back in time)
	 */
	public static Easing cubicBezier(final float x1, final float y1, final float x2, final float y2) {
		if (!(x1 >= 0.0f && x1 <= 1.0f && x2 >= 0.0f && x2 <= 1.0f) || !Float.isFinite(y1) || !Float.isFinite(y2)) {
			throw new IllegalArgumentException("cubic-bezier(x1, y1, x2, y2) takes x1 and x2 between 0 and 1, got "
					+ x1 + " and " + x2);
		}
		return new Easing("cubic-bezier(" + x1 + ", " + y1 + ", " + x2 + ", " + y2 + ")", x1, y1, x2, y2);
	}

	/**
	 * Whether a word of a transition is an easing ({@link #parse(String)} would read it).
	 * @param word the word
	 * @return true for a name or a {@code cubic-bezier(...)}
	 */
	public static boolean isEasing(final String word) {
		final String text = word.trim().toLowerCase(Locale.ROOT);
		return text.startsWith("cubic-bezier(") || switch (text) {
			case "linear", "ease", "ease-in", "ease-out", "ease-in-out" -> true;
			default -> false;
		};
	}

	/**
	 * Read an easing of CSS.
	 * @param text {@code linear}, {@code ease}, {@code ease-in}, {@code ease-out}, {@code ease-in-out} or
	 *        {@code cubic-bezier(x1, y1, x2, y2)}
	 * @return the easing
	 * @throws IllegalArgumentException when it is none of them (the message names the ones known)
	 */
	public static Easing parse(final String text) {
		final String value = text.trim().toLowerCase(Locale.ROOT);
		switch (value) {
			case "linear":
				return LINEAR;
			case "ease":
				return EASE;
			case "ease-in":
				return EASE_IN;
			case "ease-out":
				return EASE_OUT;
			case "ease-in-out":
				return EASE_IN_OUT;
			default:
				break;
		}
		if (value.startsWith("cubic-bezier(") && value.endsWith(")")) {
			final String[] parts = value.substring("cubic-bezier(".length(), value.length() - 1).split(",");
			if (parts.length != 4) {
				throw new IllegalArgumentException("cubic-bezier takes four numbers, cubic-bezier(0.4, 0, 0.2, 1), got '"
						+ text + "'");
			}
			final float[] numbers = new float[4];
			for (int iii = 0; iii < 4; iii++) {
				try {
					numbers[iii] = Float.parseFloat(parts[iii].trim());
				} catch (final NumberFormatException ex) {
					throw new IllegalArgumentException("cubic-bezier takes four numbers, got '" + text + "'", ex);
				}
			}
			return cubicBezier(numbers[0], numbers[1], numbers[2], numbers[3]);
		}
		throw new IllegalArgumentException("unknown easing '" + text
				+ "': linear, ease, ease-in, ease-out, ease-in-out or cubic-bezier(x1, y1, x2, y2)");
	}

	/**
	 * The progress at a time of the transition.
	 * @param time from 0 (the start) to 1 (the end), clamped
	 * @return the progress: 0 at the start, 1 at the end exactly
	 */
	public float apply(final float time) {
		if (time <= 0.0f) {
			return 0.0f;
		}
		if (time >= 1.0f) {
			return 1.0f;
		}
		if (this == LINEAR) {
			return time;
		}
		// the parameter of the curve whose x is the time: Newton, then halving when it does not converge
		double param = time;
		for (int iii = 0; iii < 8; iii++) {
			final double error = curve(param, this.x1, this.x2) - time;
			if (Math.abs(error) < 1e-6) {
				return (float) curve(param, this.y1, this.y2);
			}
			final double slope = slope(param, this.x1, this.x2);
			if (Math.abs(slope) < 1e-6) {
				break;
			}
			param -= error / slope;
		}
		double low = 0.0;
		double high = 1.0;
		param = time;
		for (int iii = 0; iii < 40; iii++) {
			final double value = curve(param, this.x1, this.x2);
			if (Math.abs(value - time) < 1e-6) {
				break;
			}
			if (value < time) {
				low = param;
			} else {
				high = param;
			}
			param = (low + high) / 2.0;
		}
		return (float) curve(param, this.y1, this.y2);
	}

	/** One coordinate of the curve from 0 to 1 through two control values. */
	private static double curve(final double param, final double first, final double second) {
		final double rest = 1.0 - param;
		return 3.0 * rest * rest * param * first + 3.0 * rest * param * param * second + param * param * param;
	}

	private static double slope(final double param, final double first, final double second) {
		final double rest = 1.0 - param;
		return 3.0 * rest * rest * first + 6.0 * rest * param * (second - first) + 3.0 * param * param * (1.0 - second);
	}

	@Override
	public String toString() {
		return this.name;
	}
}
