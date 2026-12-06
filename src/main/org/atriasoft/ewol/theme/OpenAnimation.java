/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.theme;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * How an overlay (a popup, a dialog, a popover, a menu, a toast) appears and goes: the {@code open-animation} and
 * {@code close-animation} keys of its style, {@code "fade scale(0.95) 150ms ease-out"}: {@code fade} (from
 * transparent), {@code scale(n)} (from n times its size, around its center), a duration and an easing (see
 * {@link Easing}); {@code none} for no animation. A style that sets {@code open-animation} alone closes along the same
 * animation played backward. The same words, with {@code slide}, make the {@code slide-animation} of a
 * {@code Carousel}: {@code "slide 300ms ease-in-out"}, the pages sliding side by side. Immutable.
 */
public final class OpenAnimation {
	/** The key of how an overlay appears. */
	public static final String OPEN_KEY = "open-animation";
	/** The key of how an overlay goes (the open one played backward when it is not set). */
	public static final String CLOSE_KEY = "close-animation";
	/** The key of how a carousel goes from a page to the next ({@code slide}, a duration, an easing). */
	public static final String SLIDE_KEY = "slide-animation";
	/** No animation. */
	public static final OpenAnimation NONE = new OpenAnimation(false, 1.0f, 0.0f, Easing.LINEAR);

	private final boolean fade;
	private final float scale;
	private final boolean slide;
	private final float duration;
	private final Easing easing;

	/**
	 * An animation.
	 * @param fade whether the overlay fades in from transparent
	 * @param scale the size it starts from (1 for no change, 0.95 for a little smaller)
	 * @param duration how long, in milliseconds
	 * @param easing how it moves
	 */
	public OpenAnimation(final boolean fade, final float scale, final float duration, final Easing easing) {
		this(fade, scale, false, duration, easing);
	}

	/**
	 * An animation.
	 * @param fade whether the overlay fades in from transparent
	 * @param scale the size it starts from (1 for no change, 0.95 for a little smaller)
	 * @param slide whether the page slides in from the side (a carousel)
	 * @param duration how long, in milliseconds
	 * @param easing how it moves
	 */
	public OpenAnimation(final boolean fade, final float scale, final boolean slide, final float duration,
			final Easing easing) {
		this.fade = fade;
		this.scale = scale;
		this.slide = slide;
		this.duration = Math.max(0.0f, duration);
		this.easing = easing == null ? Easing.EASE : easing;
	}

	/**
	 * Whether a key is one of the animations of this kind.
	 * @param key the key of the style
	 * @return true for {@code open-animation}, {@code close-animation} and {@code slide-animation}
	 */
	public static boolean isKey(final String key) {
		return OPEN_KEY.equals(key) || CLOSE_KEY.equals(key) || SLIDE_KEY.equals(key);
	}

	/**
	 * Read the animation of a key: {@code fade} and {@code scale(n)} for {@value #OPEN_KEY} and {@value #CLOSE_KEY},
	 * {@code slide} alone for {@value #SLIDE_KEY}; a duration and an easing; or {@code none}.
	 * @param key the key the value is for
	 * @param text the value
	 * @return the animation
	 * @throws IllegalArgumentException for a bad value or a word the key does not take, the message says why
	 */
	public static OpenAnimation parse(final String key, final String text) {
		final OpenAnimation animation = parse(text);
		if (animation == NONE) {
			return animation;
		}
		if (SLIDE_KEY.equals(key)) {
			if (!animation.slide || animation.fade || animation.scale != 1.0f) {
				throw new IllegalArgumentException("'" + text + "': " + SLIDE_KEY
						+ " is slide, a duration and an easing ('slide 300ms ease-in-out'), or 'none'");
			}
		} else if (animation.slide) {
			throw new IllegalArgumentException("'" + text + "': slide is for " + SLIDE_KEY + " (a carousel), " + key
					+ " takes fade and scale(n)");
		}
		return animation;
	}

	/**
	 * Read an animation, whatever key it is for: {@code fade}, {@code scale(n)}, {@code slide}, a duration
	 * ({@code 150ms}, {@code 0.15s}) and an easing, in any order; {@code none}.
	 * @param text the value
	 * @return the animation
	 * @throws IllegalArgumentException for a bad value, the message says why
	 */
	public static OpenAnimation parse(final String text) {
		final String value = text.trim().toLowerCase(Locale.ROOT);
		if (value.isEmpty() || value.equals("none")) {
			return NONE;
		}
		boolean fade = false;
		boolean slide = false;
		float scale = 1.0f;
		Float duration = null;
		Easing easing = null;
		for (final String word : words(value)) {
			if (word.equals("fade")) {
				fade = true;
			} else if (word.equals("slide")) {
				slide = true;
			} else if (word.startsWith("scale(") && word.endsWith(")")) {
				try {
					scale = Float.parseFloat(word.substring("scale(".length(), word.length() - 1).trim());
				} catch (final NumberFormatException ex) {
					throw new IllegalArgumentException("scale takes a number, scale(0.95), got '" + word + "'", ex);
				}
				if (!(scale > 0.0f) || scale > 4.0f) {
					throw new IllegalArgumentException("scale takes a number above 0 (0.95: a little smaller), got '"
							+ word + "'");
				}
			} else if (Easing.isEasing(word)) {
				easing = Easing.parse(word);
			} else if (Character.isDigit(word.charAt(0)) || word.charAt(0) == '.') {
				if (duration != null) {
					throw new IllegalArgumentException("two durations in '" + text + "'");
				}
				duration = Transition.parseTime(word);
			} else {
				throw new IllegalArgumentException("unknown word '" + word + "' in '" + text
						+ "': an animation is 'fade scale(0.95) 150ms ease-out' or 'none'");
			}
		}
		if (duration == null) {
			throw new IllegalArgumentException("no duration in '" + text + "': 'fade 150ms', 'fade scale(0.95) 0.2s'");
		}
		if (!fade && scale == 1.0f && !slide) {
			throw new IllegalArgumentException("nothing animated in '" + text
					+ "': give fade, scale(n) or both (slide for a carousel)");
		}
		return new OpenAnimation(fade, scale, slide, duration, easing);
	}

	private static List<String> words(final String text) {
		final List<String> out = new ArrayList<>();
		final StringBuilder word = new StringBuilder();
		int depth = 0;
		for (int iii = 0; iii < text.length(); iii++) {
			final char cc = text.charAt(iii);
			if (cc == '(') {
				depth++;
			} else if (cc == ')') {
				depth--;
			}
			if (Character.isWhitespace(cc) && depth == 0) {
				if (!word.isEmpty()) {
					out.add(word.toString());
					word.setLength(0);
				}
			} else {
				word.append(cc);
			}
		}
		if (!word.isEmpty()) {
			out.add(word.toString());
		}
		return out;
	}

	/** @return whether it fades */
	public boolean isFade() {
		return this.fade;
	}

	/** @return the size it starts from (1: no change) */
	public float getScale() {
		return this.scale;
	}

	/** @return whether the page slides in from the side (a carousel) */
	public boolean isSlide() {
		return this.slide;
	}

	/** @return how long, in milliseconds */
	public float getDuration() {
		return this.duration;
	}

	/** @return how it moves */
	public Easing getEasing() {
		return this.easing;
	}

	/** @return whether it animates nothing */
	public boolean isNone() {
		return this.duration <= 0.0f || (!this.fade && this.scale == 1.0f && !this.slide);
	}

	/**
	 * How far the overlay is shown at a time of the animation.
	 * @param elapsed the milliseconds since it started
	 * @param closing true when it goes (from shown to gone)
	 * @return 0 (gone) to 1 (shown), exactly 1 at the end of an opening and 0 at the end of a closing
	 */
	public float shown(final float elapsed, final boolean closing) {
		final float time = isNone() ? 1.0f : Math.max(0.0f, Math.min(1.0f, elapsed / this.duration));
		return closing ? this.easing.apply(1.0f - time) : this.easing.apply(time);
	}

	/**
	 * @param shown how far shown ({@link #shown(float, boolean)})
	 * @return the opacity to draw it with
	 */
	public float opacityAt(final float shown) {
		return this.fade ? Math.max(0.0f, Math.min(1.0f, shown)) : 1.0f;
	}

	/**
	 * @param shown how far shown ({@link #shown(float, boolean)})
	 * @return the scale to draw it with
	 */
	public float scaleAt(final float shown) {
		return this.scale + (1.0f - this.scale) * shown;
	}

	@Override
	public String toString() {
		if (isNone()) {
			return "none";
		}
		return (this.fade ? "fade " : "") + (this.scale != 1.0f ? "scale(" + this.scale + ") " : "")
				+ (this.slide ? "slide " : "") + this.duration + "ms " + this.easing;
	}
}
