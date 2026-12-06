/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.internal.Uris;

/**
 * An image over the background of a box (its color or gradient), as CSS {@code background-image}: placed, sized and
 * tiled over the box, clipped by its contour (round corners, a shape) since it is drawn on the triangles of its fill.
 * <p>
 * Theme keys: {@code background-image: url(stone.png)} (or {@code none}), {@code background-size: auto | cover |
 * contain | <w> [<h>]} (a length is {@code Npx}, a number of pixels or {@code N%} of the box; {@code auto} keeps the
 * ratio of the image), {@code background-repeat: repeat | no-repeat | repeat-x | repeat-y} (or two of repeat and
 * no-repeat, x then y), {@code background-position: <x> [<y>]} ({@code left}, {@code center}, {@code right},
 * {@code top}, {@code bottom}, a length or a percentage: CSS, from the top left). The box is the frame, border
 * included (CSS's border-box). Each value is partial: the fields it does not give are null, {@link #over} merges two.
 *
 * @param source the image, null when not given
 * @param none true for {@code none} (a state that removes the image of the base)
 * @param size the size of a tile, null when not given (auto)
 * @param repeatX whether the image is tiled along x, null when not given (true)
 * @param repeatY whether the image is tiled along y, null when not given (true)
 * @param positionX where the image starts along x, null when not given (0%)
 * @param positionY where the image starts along y from the top, null when not given (0%)
 */
public record BackgroundImage(
		Uri source,
		boolean none,
		Size size,
		Boolean repeatX,
		Boolean repeatY,
		Length positionX,
		Length positionY) {
	/**
	 * A length: pixels (logical) or a percentage.
	 * @param value the number
	 * @param percent true for a percentage
	 */
	public record Length(
			float value,
			boolean percent) {
		/**
		 * The length in pixels of the screen.
		 * @param reference the length of 100%
		 * @param scale the UI scale
		 * @return the pixels
		 */
		public float pixels(final float reference, final float scale) {
			return this.percent ? reference * this.value / 100.0f : this.value * scale;
		}
	}

	/** How the size of a tile is given. */
	public enum SizeKind {
		/** The size given (a side null: from the other one and the ratio of the image; both null: the image). */
		LENGTHS,
		/** The smallest size covering the box, the ratio kept. */
		COVER,
		/** The largest size inside the box, the ratio kept. */
		CONTAIN
	}

	/**
	 * The size of a tile.
	 * @param kind how it is given
	 * @param width the width for {@link SizeKind#LENGTHS}, null for auto
	 * @param height the height for {@link SizeKind#LENGTHS}, null for auto
	 */
	public record Size(
			SizeKind kind,
			Length width,
			Length height) {}

	/** The key of the image. */
	public static final String KEY = "background-image";
	/** The key of the size of a tile. */
	public static final String SIZE_KEY = "background-size";
	/** The key of the tiling. */
	public static final String REPEAT_KEY = "background-repeat";
	/** The key of the position. */
	public static final String POSITION_KEY = "background-position";
	/** The keys. */
	public static final List<String> KEYS = List.of(KEY, SIZE_KEY, REPEAT_KEY, POSITION_KEY);
	/** A value that gives nothing. */
	public static final BackgroundImage EMPTY = new BackgroundImage(null, false, null, null, null, null, null);

	/** Equal when every field is, the image compared by its text ({@link Uris}). */
	@Override
	public boolean equals(final Object other) {
		return other instanceof final BackgroundImage that && Uris.same(this.source, that.source) && this.none == that.none
				&& Objects.equals(this.size, that.size) && Objects.equals(this.repeatX, that.repeatX)
				&& Objects.equals(this.repeatY, that.repeatY) && Objects.equals(this.positionX, that.positionX)
				&& Objects.equals(this.positionY, that.positionY);
	}

	@Override
	public int hashCode() {
		return Objects.hash(Uris.hash(this.source), this.none, this.size, this.repeatX, this.repeatY, this.positionX,
				this.positionY);
	}

	/**
	 * Whether a key is one of the background image.
	 * @param key the key
	 * @return true for {@link #KEYS}
	 */
	public static boolean isKey(final String key) {
		return KEYS.contains(key);
	}

	/**
	 * The value of a key of the background image.
	 * @param key one of {@link #KEYS}
	 * @param text its text (a number of a theme is given as its text)
	 * @param urls the resolver of the theme for {@code url(...)}
	 * @return the partial value
	 * @throws IllegalArgumentException with the reason when the text is not one
	 */
	public static BackgroundImage parse(final String key, final String text, final Function<String, Uri> urls) {
		final List<String> tokens = ImageValues.tokens(text.trim());
		if (tokens.isEmpty()) {
			throw new IllegalArgumentException("empty value");
		}
		return switch (key) {
			case KEY -> {
				if (tokens.size() != 1) {
					throw new IllegalArgumentException("one url(path) or none, got '" + text + "'");
				}
				yield "none".equalsIgnoreCase(tokens.get(0)) ? new BackgroundImage(null, true, null, null, null, null, null)
						: new BackgroundImage(ImageValues.url(tokens.get(0), urls), false, null, null, null, null, null);
			}
			case SIZE_KEY -> new BackgroundImage(null, false, size(tokens), null, null, null, null);
			case REPEAT_KEY -> {
				final Boolean[] modes = repeats(tokens);
				yield new BackgroundImage(null, false, null, modes[0], modes[1], null, null);
			}
			case POSITION_KEY -> {
				final Length[] position = position(tokens);
				yield new BackgroundImage(null, false, null, null, null, position[0], position[1]);
			}
			default -> throw new IllegalArgumentException("not a key of the background image: " + key);
		};
	}

	private static Size size(final List<String> tokens) {
		final String first = tokens.get(0).toLowerCase(Locale.ROOT);
		if ("cover".equals(first) || "contain".equals(first)) {
			if (tokens.size() != 1) {
				throw new IllegalArgumentException("'" + first + "' stands alone");
			}
			return new Size("cover".equals(first) ? SizeKind.COVER : SizeKind.CONTAIN, null, null);
		}
		if (tokens.size() > 2) {
			throw new IllegalArgumentException("auto, cover, contain or one or two lengths, got " + tokens);
		}
		final Length width = sizeLength(tokens.get(0));
		final Length height = tokens.size() == 2 ? sizeLength(tokens.get(1)) : null;
		return new Size(SizeKind.LENGTHS, width, height);
	}

	private static Length sizeLength(final String token) {
		if ("auto".equalsIgnoreCase(token)) {
			return null;
		}
		return length(token, "a size of a background image");
	}

	private static Length length(final String token, final String what) {
		if (token.endsWith("%")) {
			try {
				return new Length(Float.parseFloat(token.substring(0, token.length() - 1)), true);
			} catch (final NumberFormatException ex) {
				throw new IllegalArgumentException(what + " must be a length or a percentage, got '" + token + "'", ex);
			}
		}
		return new Length(ImageValues.pixels(token, what), false);
	}

	private static Boolean[] repeats(final List<String> tokens) {
		if (tokens.size() == 1) {
			return switch (tokens.get(0).toLowerCase(Locale.ROOT)) {
				case "repeat" -> new Boolean[] { true, true };
				case "no-repeat" -> new Boolean[] { false, false };
				case "repeat-x" -> new Boolean[] { true, false };
				case "repeat-y" -> new Boolean[] { false, true };
				default -> throw new IllegalArgumentException(
						"repeat, no-repeat, repeat-x or repeat-y, got '" + tokens.get(0) + "'");
			};
		}
		if (tokens.size() == 2) {
			return new Boolean[] { repeatWord(tokens.get(0)), repeatWord(tokens.get(1)) };
		}
		throw new IllegalArgumentException("repeat, no-repeat, repeat-x, repeat-y, or two of repeat and no-repeat, got " + tokens);
	}

	private static boolean repeatWord(final String token) {
		return switch (token.toLowerCase(Locale.ROOT)) {
			case "repeat" -> true;
			case "no-repeat" -> false;
			default -> throw new IllegalArgumentException("each of the two values is repeat or no-repeat, got '" + token + "'");
		};
	}

	private static Length[] position(final List<String> tokens) {
		if (tokens.isEmpty() || tokens.size() > 2) {
			throw new IllegalArgumentException("one or two positions (x then y), got " + tokens);
		}
		String xWord = tokens.get(0).toLowerCase(Locale.ROOT);
		String yWord = tokens.size() == 2 ? tokens.get(1).toLowerCase(Locale.ROOT) : "center";
		if (isVerticalWord(xWord) || isHorizontalWord(yWord)) {
			// "top left": the keywords say their axis
			final String swap = xWord;
			xWord = yWord;
			yWord = swap;
		}
		if (isVerticalWord(xWord) || isHorizontalWord(yWord)) {
			throw new IllegalArgumentException("two positions on the same axis: " + tokens);
		}
		return new Length[] { positionLength(xWord), positionLength(yWord) };
	}

	private static boolean isHorizontalWord(final String word) {
		return "left".equals(word) || "right".equals(word);
	}

	private static boolean isVerticalWord(final String word) {
		return "top".equals(word) || "bottom".equals(word);
	}

	private static Length positionLength(final String word) {
		return switch (word) {
			case "left", "top" -> new Length(0, true);
			case "center" -> new Length(50, true);
			case "right", "bottom" -> new Length(100, true);
			default -> length(word, "a position of a background image");
		};
	}

	/**
	 * This value with the fields another one gives on top ({@code none} clears the image, an image clears none).
	 * @param top the value that wins, null for none
	 * @return the merged value
	 */
	public BackgroundImage over(final BackgroundImage top) {
		if (top == null) {
			return this;
		}
		final boolean outNone = top.none || top.source == null && this.none;
		return new BackgroundImage(top.source != null ? top.source : top.none ? null : this.source, outNone,
				top.size != null ? top.size : this.size, top.repeatX != null ? top.repeatX : this.repeatX,
				top.repeatY != null ? top.repeatY : this.repeatY, top.positionX != null ? top.positionX : this.positionX,
				top.positionY != null ? top.positionY : this.positionY);
	}

	/** Whether it draws something. */
	public boolean isDrawn() {
		return !this.none && this.source != null;
	}

	/** Whether the image is tiled along x (true when not given, as CSS). */
	public boolean tilesX() {
		return this.repeatX == null || this.repeatX;
	}

	/** Whether the image is tiled along y (true when not given, as CSS). */
	public boolean tilesY() {
		return this.repeatY == null || this.repeatY;
	}

	/**
	 * Where one tile of the image lies in a box: the texture coordinates of a point (x, y) are
	 * {@code u = (x - left) / width}, {@code v = (top - y) / height} (y goes up, v down the image).
	 * @param x0 the left of the box
	 * @param y0 the bottom of the box
	 * @param x1 the right of the box
	 * @param y1 the top of the box
	 * @param imageWidth the width of the image in its pixels
	 * @param imageHeight the height of the image in its pixels
	 * @param scale the UI scale (a pixel of the image is a logical pixel)
	 * @return left, top, width, height of the tile, in pixels of the screen
	 */
	public float[] tile(final float x0, final float y0, final float x1, final float y1, final int imageWidth,
			final int imageHeight, final float scale) {
		final float boxWidth = Math.max(0.0f, x1 - x0);
		final float boxHeight = Math.max(0.0f, y1 - y0);
		final float naturalWidth = Math.max(1, imageWidth);
		final float naturalHeight = Math.max(1, imageHeight);
		float width = naturalWidth * scale;
		float height = naturalHeight * scale;
		if (this.size != null) {
			switch (this.size.kind()) {
				case COVER, CONTAIN -> {
					final float ratioX = boxWidth / naturalWidth;
					final float ratioY = boxHeight / naturalHeight;
					final float factor = this.size.kind() == SizeKind.COVER ? Math.max(ratioX, ratioY) : Math.min(ratioX, ratioY);
					width = naturalWidth * factor;
					height = naturalHeight * factor;
				}
				case LENGTHS -> {
					final Length givenWidth = this.size.width();
					final Length givenHeight = this.size.height();
					if (givenWidth != null && givenHeight != null) {
						width = givenWidth.pixels(boxWidth, scale);
						height = givenHeight.pixels(boxHeight, scale);
					} else if (givenWidth != null) {
						width = givenWidth.pixels(boxWidth, scale);
						height = width * naturalHeight / naturalWidth;
					} else if (givenHeight != null) {
						height = givenHeight.pixels(boxHeight, scale);
						width = height * naturalWidth / naturalHeight;
					}
				}
			}
		}
		width = Math.max(width, 0.001f);
		height = Math.max(height, 0.001f);
		final float offsetX = this.positionX == null ? 0.0f : this.positionX.pixels(boxWidth - width, scale);
		final float offsetY = this.positionY == null ? 0.0f : this.positionY.pixels(boxHeight - height, scale);
		return new float[] { x0 + offsetX, y1 - offsetY, width, height };
	}
}
