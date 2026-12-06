/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import org.atriasoft.etk.Uri;

/** The words of the image values of a theme ({@link BorderImage}, {@link BackgroundImage}): tokens, url, lengths. */
final class ImageValues {
	private ImageValues() {}

	/**
	 * The words of a value: split on spaces outside parentheses, a {@code /} outside them is a word of its own.
	 * @param text the value
	 * @return the words, none empty
	 */
	static List<String> tokens(final String text) {
		final List<String> out = new ArrayList<>();
		final StringBuilder current = new StringBuilder();
		int depth = 0;
		char quote = 0;
		for (int iii = 0; iii < text.length(); iii++) {
			final char ccc = text.charAt(iii);
			if (quote != 0) {
				current.append(ccc);
				if (ccc == quote) {
					quote = 0;
				}
				continue;
			}
			if (ccc == '"' || ccc == '\'') {
				quote = ccc;
				current.append(ccc);
			} else if (ccc == '(') {
				depth++;
				current.append(ccc);
			} else if (ccc == ')') {
				depth = Math.max(0, depth - 1);
				current.append(ccc);
			} else if (depth == 0 && (Character.isWhitespace(ccc) || ccc == '/')) {
				if (current.length() > 0) {
					out.add(current.toString());
					current.setLength(0);
				}
				if (ccc == '/') {
					out.add("/");
				}
			} else {
				current.append(ccc);
			}
		}
		if (current.length() > 0) {
			out.add(current.toString());
		}
		return out;
	}

	/** Whether a word is {@code url(...)}. */
	static boolean isUrl(final String token) {
		return token.toLowerCase(Locale.ROOT).startsWith("url(") && token.endsWith(")");
	}

	/**
	 * The image a {@code url(...)} word names.
	 * @param token the word
	 * @param urls the resolver of the theme (its text between the parentheses, quotes removed, to a URI)
	 * @return the URI
	 * @throws IllegalArgumentException if the word is not an url or is empty
	 */
	static Uri url(final String token, final Function<String, Uri> urls) {
		if (!isUrl(token)) {
			throw new IllegalArgumentException("an image is url(path), got '" + token + "'");
		}
		String path = token.substring(4, token.length() - 1).trim();
		if (path.length() >= 2 && (path.startsWith("\"") && path.endsWith("\"") || path.startsWith("'") && path.endsWith("'"))) {
			path = path.substring(1, path.length() - 1).trim();
		}
		if (path.isEmpty()) {
			throw new IllegalArgumentException("url() names no image");
		}
		return urls.apply(path);
	}

	/**
	 * A number, with an optional {@code px} unit.
	 * @param token the word
	 * @param what what it is, for the message
	 * @return the number
	 * @throws IllegalArgumentException if it is not one
	 */
	static float pixels(final String token, final String what) {
		final String text = token.toLowerCase(Locale.ROOT).endsWith("px") ? token.substring(0, token.length() - 2) : token;
		try {
			final float out = Float.parseFloat(text);
			if (out < 0 || Float.isNaN(out) || Float.isInfinite(out)) {
				throw new IllegalArgumentException(what + " must be a positive number, got '" + token + "'");
			}
			return out;
		} catch (final NumberFormatException ex) {
			throw new IllegalArgumentException(what + " must be a number of pixels, got '" + token + "'", ex);
		}
	}

	/**
	 * One to four values in the CSS order (top, right, bottom, left; two values: vertical then horizontal; three: top,
	 * horizontal, bottom).
	 * @param values the values given
	 * @return top, right, bottom, left
	 */
	static float[] fourSides(final List<Float> values) {
		final float[] out = new float[4];
		switch (values.size()) {
			case 1 -> {
				out[0] = values.get(0);
				out[1] = values.get(0);
				out[2] = values.get(0);
				out[3] = values.get(0);
			}
			case 2 -> {
				out[0] = values.get(0);
				out[1] = values.get(1);
				out[2] = values.get(0);
				out[3] = values.get(1);
			}
			case 3 -> {
				out[0] = values.get(0);
				out[1] = values.get(1);
				out[2] = values.get(2);
				out[3] = values.get(1);
			}
			case 4 -> {
				out[0] = values.get(0);
				out[1] = values.get(1);
				out[2] = values.get(2);
				out[3] = values.get(3);
			}
			default -> throw new IllegalArgumentException("one to four values, got " + values.size());
		}
		return out;
	}
}
