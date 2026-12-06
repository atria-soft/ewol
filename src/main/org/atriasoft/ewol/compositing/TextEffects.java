/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

import org.atriasoft.etk.Color;

/**
 * The effects drawn around a text, as CSS writes them: {@code text-shadow} (several, comma-separated) and
 * {@code -webkit-text-stroke}. Sizes are in logical pixels, y going down as in CSS. Drawn by
 * {@link CompositingText#setTextEffects(TextEffects)}: a text without effects keeps its single pass.
 * <p>The stroke is painted behind the fill, all of its width outside the glyph (as SVG's {@code paint-order: stroke}):
 * a stroke of 2px is 2px wide around the letters, which keep their shape (CSS centers it on the outline, half of it
 * over the letter).</p>
 */
public final class TextEffects {
	/**
	 * A shadow of the text.
	 * @param offsetX to the right, in logical pixels
	 * @param offsetY down (as CSS), in logical pixels
	 * @param blur the blur radius (CSS: the gaussian's deviation is half of it), 0 for a sharp copy
	 * @param color the color, null for the one of the text (CSS {@code currentColor})
	 */
	public record Shadow(float offsetX, float offsetY, float blur, Color color) {}

	/**
	 * An outline of the text.
	 * @param width its width outside the letters, in logical pixels
	 * @param color the color, null for the one of the text
	 */
	public record Stroke(float width, Color color) {
		/** No outline ({@code none}, {@code 0}): a state removes the one of the base with it. */
		public static final Stroke NONE = new Stroke(0.0f, null);
	}

	/** No effect: the text is drawn in one pass. */
	public static final TextEffects NONE = new TextEffects(List.of(), Stroke.NONE);
	/** The largest room an effect gets around a glyph in the atlas, in pixels of the screen. */
	private static final int MAX_PAD = 48;

	private final List<Shadow> shadows;
	private final Stroke stroke;

	/**
	 * @param shadows the shadows, the first one on top (as CSS)
	 * @param stroke the outline, {@link Stroke#NONE} for none
	 */
	public TextEffects(final List<Shadow> shadows, final Stroke stroke) {
		this.shadows = Collections.unmodifiableList(new ArrayList<>(shadows));
		this.stroke = stroke == null ? Stroke.NONE : stroke;
	}

	/** @return the shadows, the first one on top */
	public List<Shadow> getShadows() {
		return this.shadows;
	}

	/** @return the outline, {@link Stroke#NONE} for none */
	public Stroke getStroke() {
		return this.stroke;
	}

	/** @return whether there is an outline */
	public boolean hasStroke() {
		return this.stroke.width() > 0.0f;
	}

	/** @return true when nothing is drawn but the text */
	public boolean isEmpty() {
		return this.shadows.isEmpty() && !hasStroke();
	}

	/**
	 * The passes drawn before the text itself: one per shadow, one for the outline.
	 * @return the count, 0 without effect
	 */
	public int getEffectPassCount() {
		return this.shadows.size() + (hasStroke() ? 1 : 0);
	}

	/**
	 * How far the ink of the effects goes past the letters on each side, in logical pixels: a widget keeps this room
	 * around its text so that its box does not cut them.
	 * @return {left, top, right, bottom}, 0 or more
	 */
	public float[] getInkOverflow() {
		final float strokeWidth = hasStroke() ? this.stroke.width() : 0.0f;
		final float[] out = { strokeWidth, strokeWidth, strokeWidth, strokeWidth };
		for (final Shadow shadow : this.shadows) {
			// the shadow is the one of the outlined text, blurred: a gaussian of deviation blur/2 reaches 3 deviations
			final float reach = strokeWidth + 1.5f * shadow.blur();
			out[0] = Math.max(out[0], reach - shadow.offsetX());
			out[1] = Math.max(out[1], reach - shadow.offsetY());
			out[2] = Math.max(out[2], reach + shadow.offsetX());
			out[3] = Math.max(out[3], reach + shadow.offsetY());
		}
		for (int iii = 0; iii < out.length; iii++) {
			out[iii] = (float) Math.ceil(Math.max(0.0f, out[iii]));
		}
		return out;
	}

	/**
	 * The empty room an effect needs around each glyph of the font's atlas (the blur and the outline read it), in
	 * pixels of the screen: a multiple of 4, so that close effects share the same atlas.
	 * @param scale the UI scale
	 * @return the room, 0 without effect
	 */
	public int getAtlasPad(final float scale) {
		if (isEmpty()) {
			return 0;
		}
		final int pad = (int) Math.ceil(getReach() * scale) + 1;
		return Math.min(MAX_PAD, (pad + 3) / 4 * 4);
	}

	/**
	 * How far the outline and the blur read around a glyph, in logical pixels: the outline and 3 deviations of the
	 * largest blur (a gaussian of deviation blur/2).
	 * @return the reach, 0 without effect
	 */
	public float getReach() {
		float blur = 0.0f;
		for (final Shadow shadow : this.shadows) {
			blur = Math.max(blur, shadow.blur());
		}
		return (hasStroke() ? this.stroke.width() : 0.0f) + 1.5f * blur;
	}

	/**
	 * The largest reach ({@link #getReach()}) drawn whole, in pixels of the screen: past it, the atlas has no more room
	 * and the outline and the blur are cut down to it.
	 * @return the reach
	 */
	public static int getMaxReach() {
		return MAX_PAD - 1;
	}

	/**
	 * The effects that need as much room as the largest of a set: the widest outline and the largest blur (a text keeps
	 * room for every effect of the states of its style, a change of state then needs no other atlas).
	 * @param all the effects
	 * @return effects with the widest outline and the largest blur of all (their colors are not used), {@link #NONE}
	 *         for none
	 */
	public static TextEffects room(final List<TextEffects> all) {
		float strokeWidth = 0.0f;
		float blur = 0.0f;
		boolean shadow = false;
		for (final TextEffects effects : all) {
			strokeWidth = Math.max(strokeWidth, effects.hasStroke() ? effects.getStroke().width() : 0.0f);
			for (final Shadow one : effects.getShadows()) {
				blur = Math.max(blur, one.blur());
				shadow = true;
			}
		}
		if (!shadow && strokeWidth <= 0.0f) {
			return NONE;
		}
		return new TextEffects(shadow ? List.of(new Shadow(0.0f, 0.0f, blur, null)) : List.of(),
				strokeWidth > 0.0f ? new Stroke(strokeWidth, null) : Stroke.NONE);
	}

	/**
	 * Read a {@code text-shadow}: {@code none}, or shadows separated by commas, each two or three lengths (x, y down,
	 * blur) and a color before or after them ({@code 2px 2px 3px #000}, {@code -1px -1px 0 @highlight}). A length is a
	 * number, in px.
	 * @param text the value
	 * @param colors reads a color (a theme reads its palette here), throws IllegalArgumentException for a bad one
	 * @return the shadows, empty for none
	 * @throws IllegalArgumentException with the reason
	 */
	public static List<Shadow> parseShadows(final String text, final Function<String, Color> colors) {
		final String value = text.trim();
		if (value.isEmpty()) {
			throw new IllegalArgumentException("a text-shadow is 'none' or 'x y [blur] [color], ...'");
		}
		if ("none".equalsIgnoreCase(value)) {
			return List.of();
		}
		final List<Shadow> out = new ArrayList<>();
		for (final String one : split(value, ',')) {
			final List<Float> lengths = new ArrayList<>();
			Color color = null;
			boolean colorAfterLengths = false;
			for (final String word : split(one, ' ')) {
				final Float length = length(word);
				if (length != null) {
					if (colorAfterLengths) {
						throw new IllegalArgumentException("the color of a shadow comes before or after its lengths, got '"
								+ one.trim() + "'");
					}
					lengths.add(length);
				} else if (color == null) {
					color = Objects.requireNonNull(colors.apply(word));
					colorAfterLengths = !lengths.isEmpty();
				} else {
					throw new IllegalArgumentException("'" + word + "' is neither a length nor a second color in '"
							+ one.trim() + "'");
				}
			}
			if (lengths.size() < 2 || lengths.size() > 3) {
				throw new IllegalArgumentException("a shadow is 'x y [blur] [color]' (2 or 3 lengths), got '" + one.trim()
						+ "'");
			}
			final float blur = lengths.size() == 3 ? lengths.get(2) : 0.0f;
			if (blur < 0.0f) {
				throw new IllegalArgumentException("the blur of a shadow cannot be negative, got '" + one.trim() + "'");
			}
			out.add(new Shadow(lengths.get(0), lengths.get(1), blur, color));
		}
		return Collections.unmodifiableList(out);
	}

	/**
	 * Read a {@code -webkit-text-stroke}: {@code none}, or a width and a color ({@code 2px #000}; without color, the
	 * one of the text).
	 * @param text the value
	 * @param colors reads a color, throws IllegalArgumentException for a bad one
	 * @return the outline, {@link Stroke#NONE} for none or a width of 0
	 * @throws IllegalArgumentException with the reason
	 */
	public static Stroke parseStroke(final String text, final Function<String, Color> colors) {
		final String value = text.trim();
		if ("none".equalsIgnoreCase(value)) {
			return Stroke.NONE;
		}
		Float width = null;
		Color color = null;
		for (final String word : split(value, ' ')) {
			final Float length = length(word);
			if (length != null && width == null) {
				width = length;
			} else if (length == null && color == null) {
				color = Objects.requireNonNull(colors.apply(word));
			} else {
				throw new IllegalArgumentException("a text stroke is 'width [color]', got '" + value + "'");
			}
		}
		if (width == null || width < 0.0f) {
			throw new IllegalArgumentException("a text stroke is 'width [color]' with a width of 0 or more, got '" + value
					+ "'");
		}
		return width == 0.0f ? Stroke.NONE : new Stroke(width, color);
	}

	/**
	 * A length of CSS in px: {@code 2}, {@code 2px}, {@code -1.5px}.
	 * @param word the word
	 * @return the length, null when the word is not one (a color)
	 * @throws IllegalArgumentException for a length in another unit
	 */
	public static Float length(final String word) {
		final String value = word.trim().toLowerCase(Locale.ROOT);
		if (value.isEmpty() || !(Character.isDigit(value.charAt(0)) || value.charAt(0) == '-' || value.charAt(0) == '+'
				|| value.charAt(0) == '.')) {
			return null;
		}
		final String number = value.endsWith("px") ? value.substring(0, value.length() - 2) : value;
		try {
			return Float.parseFloat(number);
		} catch (final NumberFormatException ex) {
			throw new IllegalArgumentException("'" + word + "' is not a length in px");
		}
	}

	/** The parts of a text between separators that are out of parentheses (blanks are trimmed, empty parts dropped). */
	private static List<String> split(final String text, final char separator) {
		final List<String> out = new ArrayList<>();
		int depth = 0;
		int start = 0;
		for (int iii = 0; iii <= text.length(); iii++) {
			final char cc = iii < text.length() ? text.charAt(iii) : separator;
			if (cc == '(') {
				depth++;
			} else if (cc == ')') {
				depth--;
			}
			final boolean cut = depth == 0 && (cc == separator || separator == ' ' && Character.isWhitespace(cc));
			if (cut || iii == text.length()) {
				final String part = text.substring(start, iii).trim();
				if (!part.isEmpty()) {
					out.add(part);
				} else if (separator == ',') {
					throw new IllegalArgumentException("an empty item in '" + text.trim() + "'");
				}
				start = iii + 1;
			}
		}
		return out;
	}

	@Override
	public boolean equals(final Object other) {
		return other instanceof final TextEffects effects && effects.shadows.equals(this.shadows)
				&& effects.stroke.equals(this.stroke);
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.shadows, this.stroke);
	}

	@Override
	public String toString() {
		return "TextEffects[shadows=" + this.shadows + ", stroke=" + this.stroke + "]";
	}
}
