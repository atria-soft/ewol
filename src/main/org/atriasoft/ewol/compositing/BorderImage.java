/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

import org.atriasoft.etk.Insets;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.internal.Uris;

/**
 * The frame of a box drawn from an image cut in nine ({@link NineSlice}), as CSS {@code border-image}: the corners
 * keep their size, the edges are stretched, repeated or rounded along the sides, the middle is drawn when {@code fill}
 * is given. The frame takes the place of the plain border.
 * <p>
 * Theme keys: {@code border-image: url(frame.png) 24 fill / 24px round} (the shorthand: the image, the slices, then
 * after a {@code /} the widths, then one or two repeat modes) and its longhands {@code border-image-source},
 * {@code border-image-slice}, {@code border-image-width}, {@code border-image-repeat}, which win over it. The slices are
 * pixels of the image (no {@code %}); the widths are logical pixels of the screen (a number, or {@code Npx}: unlike
 * CSS a number alone is pixels, as every length of a theme), {@code auto} or none given: the slice. Each value is
 * partial: the fields it does not give are null, {@link #over(BorderImage)} merges two of them.
 *
 * @param source the image, null when not given
 * @param none true for {@code none} (no frame, a state that removes the image of the base)
 * @param slice the cut of the image, in its pixels (top, right, bottom, left), null when not given
 * @param fill whether the middle is drawn, null when not given
 * @param width the widths of the frame in logical pixels (NaN: auto, the slice), null when not given
 * @param repeatX the repeat mode of the top and bottom edges (and of the middle along x), null when not given
 * @param repeatY the repeat mode of the left and right edges (and of the middle along y), null when not given
 */
public record BorderImage(
		Uri source,
		boolean none,
		Insets slice,
		Boolean fill,
		Insets width,
		Repeat repeatX,
		Repeat repeatY) {
	/** How an edge or the middle covers its length. */
	public enum Repeat {
		/** One piece, stretched. */
		STRETCH,
		/** Tiles of the size of the piece, centered (the two ends cut). */
		REPEAT,
		/** A whole number of tiles, scaled to fit. */
		ROUND
	}

	/** The shorthand key. */
	public static final String KEY = "border-image";
	/** The key of the image alone. */
	public static final String SOURCE_KEY = "border-image-source";
	/** The key of the slices alone. */
	public static final String SLICE_KEY = "border-image-slice";
	/** The key of the widths alone. */
	public static final String WIDTH_KEY = "border-image-width";
	/** The key of the repeat modes alone. */
	public static final String REPEAT_KEY = "border-image-repeat";
	/** The keys, the shorthand first. */
	public static final List<String> KEYS = List.of(KEY, SOURCE_KEY, SLICE_KEY, WIDTH_KEY, REPEAT_KEY);
	/** A value that gives nothing. */
	public static final BorderImage EMPTY = new BorderImage(null, false, null, null, null, null, null);

	/** Equal when every field is, the image compared by its text ({@link Uris}). */
	@Override
	public boolean equals(final Object other) {
		return other instanceof final BorderImage that && Uris.same(this.source, that.source) && this.none == that.none
				&& Objects.equals(this.slice, that.slice) && Objects.equals(this.fill, that.fill)
				&& Objects.equals(this.width, that.width) && this.repeatX == that.repeatX && this.repeatY == that.repeatY;
	}

	@Override
	public int hashCode() {
		return Objects.hash(Uris.hash(this.source), this.none, this.slice, this.fill, this.width, this.repeatX, this.repeatY);
	}

	/**
	 * Whether a key is one of the border image.
	 * @param key the key
	 * @return true for {@link #KEYS}
	 */
	public static boolean isKey(final String key) {
		return KEYS.contains(key);
	}

	/**
	 * The value of a key of the border image.
	 * @param key one of {@link #KEYS}
	 * @param text its text (a number of a theme is given as its text)
	 * @param urls the resolver of the theme for {@code url(...)}
	 * @return the partial value
	 * @throws IllegalArgumentException with the reason when the text is not one
	 */
	public static BorderImage parse(final String key, final String text, final Function<String, Uri> urls) {
		final List<String> tokens = ImageValues.tokens(text.trim());
		if (tokens.isEmpty()) {
			throw new IllegalArgumentException("empty value");
		}
		return switch (key) {
			case KEY -> parseShorthand(tokens, urls);
			case SOURCE_KEY -> {
				if (tokens.size() != 1) {
					throw new IllegalArgumentException("one url(path) or none, got '" + text + "'");
				}
				yield isNone(tokens.get(0)) ? new BorderImage(null, true, null, null, null, null, null)
						: new BorderImage(ImageValues.url(tokens.get(0), urls), false, null, null, null, null, null);
			}
			case SLICE_KEY -> {
				final List<String> numbers = new ArrayList<>();
				Boolean fill = null;
				for (final String token : tokens) {
					if ("fill".equalsIgnoreCase(token)) {
						fill = Boolean.TRUE;
					} else {
						numbers.add(token);
					}
				}
				yield new BorderImage(null, false, slices(numbers), fill == null ? Boolean.FALSE : fill, null, null, null);
			}
			case WIDTH_KEY -> new BorderImage(null, false, null, null, widths(tokens), null, null);
			case REPEAT_KEY -> {
				final Repeat[] modes = repeats(tokens);
				yield new BorderImage(null, false, null, null, null, modes[0], modes[1]);
			}
			default -> throw new IllegalArgumentException("not a key of the border image: " + key);
		};
	}

	private static boolean isNone(final String token) {
		return "none".equalsIgnoreCase(token);
	}

	/** {@code url(x) slice{1,4} [fill] [/ width{1,4}] [repeat{1,2}]}, or {@code none}. */
	private static BorderImage parseShorthand(final List<String> tokens, final Function<String, Uri> urls) {
		if (tokens.size() == 1 && isNone(tokens.get(0))) {
			return new BorderImage(null, true, null, null, null, null, null);
		}
		Uri source = null;
		final List<String> sliceWords = new ArrayList<>();
		final List<String> widthWords = new ArrayList<>();
		final List<String> repeatWords = new ArrayList<>();
		boolean fill = false;
		boolean afterSlash = false;
		for (final String token : tokens) {
			final String lower = token.toLowerCase(Locale.ROOT);
			if (ImageValues.isUrl(token)) {
				if (source != null) {
					throw new IllegalArgumentException("two images in one border-image");
				}
				source = ImageValues.url(token, urls);
			} else if ("/".equals(token)) {
				if (afterSlash) {
					throw new IllegalArgumentException("border-image-outset (a second '/') is not supported");
				}
				afterSlash = true;
			} else if ("fill".equals(lower)) {
				fill = true;
			} else if (isRepeatWord(lower)) {
				repeatWords.add(lower);
			} else if (afterSlash) {
				widthWords.add(token);
			} else {
				sliceWords.add(token);
			}
		}
		if (source == null) {
			throw new IllegalArgumentException("no url(path) for the image");
		}
		if (sliceWords.isEmpty()) {
			throw new IllegalArgumentException("no slice: give the size of the corners in pixels of the image, as 'url(x) 24'");
		}
		if (afterSlash && widthWords.isEmpty()) {
			throw new IllegalArgumentException("nothing after '/': give the widths of the frame");
		}
		final Repeat[] modes = repeatWords.isEmpty() ? new Repeat[] { Repeat.STRETCH, Repeat.STRETCH } : repeats(repeatWords);
		return new BorderImage(source, false, slices(sliceWords), fill, widthWords.isEmpty() ? null : widths(widthWords),
				modes[0], modes[1]);
	}

	private static boolean isRepeatWord(final String lower) {
		return "stretch".equals(lower) || "repeat".equals(lower) || "round".equals(lower) || "space".equals(lower);
	}

	private static Insets slices(final List<String> words) {
		final List<Float> values = new ArrayList<>();
		for (final String word : words) {
			if (word.endsWith("%")) {
				throw new IllegalArgumentException("a slice is a number of pixels of the image, not a percentage: '" + word + "'");
			}
			values.add(ImageValues.pixels(word, "a slice"));
		}
		final float[] sides = ImageValues.fourSides(values);
		return new Insets(sides[0], sides[1], sides[2], sides[3]);
	}

	private static Insets widths(final List<String> words) {
		final List<Float> values = new ArrayList<>();
		for (final String word : words) {
			if ("auto".equalsIgnoreCase(word)) {
				values.add(Float.NaN);
			} else if (word.endsWith("%")) {
				throw new IllegalArgumentException("a width of a border image is in pixels (or auto), not a percentage: '" + word + "'");
			} else {
				values.add(ImageValues.pixels(word, "a width of a border image"));
			}
		}
		final float[] sides = ImageValues.fourSides(values);
		return new Insets(sides[0], sides[1], sides[2], sides[3]);
	}

	private static Repeat[] repeats(final List<String> words) {
		if (words.isEmpty() || words.size() > 2) {
			throw new IllegalArgumentException("one or two of stretch, repeat, round, got " + words);
		}
		final Repeat first = repeat(words.get(0));
		return new Repeat[] { first, words.size() == 2 ? repeat(words.get(1)) : first };
	}

	private static Repeat repeat(final String word) {
		return switch (word.toLowerCase(Locale.ROOT)) {
			case "stretch" -> Repeat.STRETCH;
			case "repeat" -> Repeat.REPEAT;
			case "round" -> Repeat.ROUND;
			case "space" -> throw new IllegalArgumentException("'space' is not supported: stretch, repeat or round");
			default -> throw new IllegalArgumentException("a repeat mode is stretch, repeat or round, got '" + word + "'");
		};
	}

	/**
	 * This value with the fields another one gives on top ({@code none} clears the image, an image clears none).
	 * @param top the value that wins, null for none
	 * @return the merged value
	 */
	public BorderImage over(final BorderImage top) {
		if (top == null) {
			return this;
		}
		final boolean outNone = top.none || top.source == null && this.none;
		return new BorderImage(top.source != null ? top.source : top.none ? null : this.source, outNone,
				top.slice != null ? top.slice : this.slice, top.fill != null ? top.fill : this.fill,
				top.width != null ? top.width : this.width, top.repeatX != null ? top.repeatX : this.repeatX,
				top.repeatY != null ? top.repeatY : this.repeatY);
	}

	/**
	 * The frame that layers of a style give, walked from the weakest to the strongest (the base, then the active
	 * states, see {@code Style.layers}), as the CSS cascade: in a layer the shorthand {@code border-image} replaces all
	 * that the weaker layers gave (the fields it does not write go back to their defaults), then the longhands of the
	 * same layer go on top. So {@code "hover": { "border-image": "none" }} removes a frame that the base gives with
	 * longhands, and {@code "hover": { "border-image-source": "url(b.png)" }} changes only the image.
	 * @param layers the maps of resolved values, the weakest first
	 * @return the merged value, {@link #EMPTY} when no layer gives one
	 */
	public static BorderImage cascade(final List<Map<String, Object>> layers) {
		BorderImage out = EMPTY;
		for (final Map<String, Object> layer : layers) {
			if (layer.get(KEY) instanceof final BorderImage shorthand) {
				out = shorthand;
			}
			for (int iii = 1; iii < KEYS.size(); iii++) {
				if (layer.get(KEYS.get(iii)) instanceof final BorderImage longhand) {
					out = out.over(longhand);
				}
			}
		}
		return out;
	}

	/**
	 * Whether it draws something: an image and a slice. Unlike CSS (whose default slice is 100%: the whole image in each
	 * corner, nothing on the sides), ewol has no default slice: a {@code border-image-source} without
	 * {@code border-image-slice} draws no frame and the box keeps its plain border.
	 */
	public boolean isDrawn() {
		return !this.none && this.source != null && this.slice != null;
	}

	/** The slices, zero when not given. */
	public Insets sliceOrZero() {
		return this.slice != null ? this.slice : Insets.ZERO;
	}

	/** Whether the middle is drawn. */
	public boolean fillsMiddle() {
		return this.fill != null && this.fill;
	}

	/**
	 * The widths of the frame in logical pixels: the ones given, a side {@code auto} or not given being its slice.
	 * @return top, right, bottom, left
	 */
	public Insets widthOrSlice() {
		final Insets cut = sliceOrZero();
		if (this.width == null) {
			return cut;
		}
		return new Insets(Float.isNaN(this.width.top()) ? cut.top() : this.width.top(),
				Float.isNaN(this.width.right()) ? cut.right() : this.width.right(),
				Float.isNaN(this.width.bottom()) ? cut.bottom() : this.width.bottom(),
				Float.isNaN(this.width.left()) ? cut.left() : this.width.left());
	}

	/** The repeat mode along x (top and bottom edges), stretch when not given. */
	public Repeat repeatXOrStretch() {
		return this.repeatX != null ? this.repeatX : Repeat.STRETCH;
	}

	/** The repeat mode along y (left and right edges), stretch when not given. */
	public Repeat repeatYOrStretch() {
		return this.repeatY != null ? this.repeatY : Repeat.STRETCH;
	}
}
