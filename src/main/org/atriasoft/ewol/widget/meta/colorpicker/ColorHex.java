/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.colorpicker;

import org.atriasoft.etk.Color;

/**
 * The hex code of a color: {@code #RGB}, {@code #RGBA}, {@code #RRGGBB} and {@code #RRGGBBAA}, the
 * {@code #} being optional when reading.
 */
public final class ColorHex {
	private ColorHex() {
	}

	/**
	 * Read a hex code.
	 * @param text the text, with or without {@code #}, upper or lower case, around spaces or not
	 * @return the color, null if the text is not a color (empty, a wrong length, a character that is not a hex digit)
	 */
	public static Color parse(final String text) {
		if (text == null) {
			return null;
		}
		String digits = text.trim();
		if (digits.startsWith("#")) {
			digits = digits.substring(1);
		}
		final int length = digits.length();
		if (length != 3 && length != 4 && length != 6 && length != 8) {
			return null;
		}
		final int[] values = new int[length];
		for (int iii = 0; iii < length; iii++) {
			final char one = digits.charAt(iii);
			// Character.digit also accepts other scripts' digits: ASCII only
			values[iii] = one < 128 ? Character.digit(one, 16) : -1;
			if (values[iii] < 0) {
				return null;
			}
		}
		if (length <= 4) {
			// #RGB(A): each digit stands for the two same digits
			final int alpha = length == 4 ? values[3] * 17 : 255;
			return HsvColor.rgb8(values[0] * 17, values[1] * 17, values[2] * 17, alpha);
		}
		final int alpha = length == 8 ? values[6] * 16 + values[7] : 255;
		return HsvColor.rgb8(values[0] * 16 + values[1], values[2] * 16 + values[3], values[4] * 16 + values[5], alpha);
	}

	/**
	 * Whether a hex code says the alpha ({@code #RGBA}, {@code #RRGGBBAA}) or leaves it to the color it
	 * replaces ({@code #RGB}, {@code #RRGGBB}).
	 * @param text the text
	 * @return true for 4 or 8 digits
	 */
	public static boolean hasAlpha(final String text) {
		if (text == null) {
			return false;
		}
		final String digits = text.trim().startsWith("#") ? text.trim().substring(1) : text.trim();
		return digits.length() == 4 || digits.length() == 8;
	}

	/**
	 * Write a color.
	 * @param color the color
	 * @return {@code #RRGGBB} if it is opaque, else {@code #RRGGBBAA}, in capitals
	 */
	public static String format(final Color color) {
		if (HsvColor.to8(color.a()) == 255) {
			return formatOpaque(color);
		}
		return formatWithAlpha(color);
	}

	/**
	 * @param color the color
	 * @return {@code #RRGGBB}, the alpha left out
	 */
	public static String formatOpaque(final Color color) {
		return String.format("#%02X%02X%02X", HsvColor.to8(color.r()), HsvColor.to8(color.g()), HsvColor.to8(color.b()));
	}

	/**
	 * @param color the color
	 * @return {@code #RRGGBBAA}
	 */
	public static String formatWithAlpha(final Color color) {
		return String.format("#%02X%02X%02X%02X", HsvColor.to8(color.r()), HsvColor.to8(color.g()),
				HsvColor.to8(color.b()), HsvColor.to8(color.a()));
	}
}
