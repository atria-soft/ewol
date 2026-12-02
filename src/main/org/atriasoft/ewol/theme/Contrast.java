/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.theme;

import org.atriasoft.etk.Color;

/**
 * Contrast of a text color on a background, as WCAG 2 measures it, and the
 * choice of a readable text color on a background the theme did not make
 * (one the application set on a widget).
 */
public final class Contrast {
	/** The ratio WCAG level AA asks for normal text. */
	public static final float AA = 4.5f;
	/** The dark color taken when the text must be dark. */
	public static final Color NEAR_BLACK = new Color(0x12, 0x14, 0x17, 0xFF);

	/**
	 * The relative luminance of a color (its alpha is ignored).
	 * @param color the color
	 * @return 0 (black) to 1 (white)
	 */
	public static float luminance(final Color color) {
		return 0.2126f * linear(color.r()) + 0.7152f * linear(color.g()) + 0.0722f * linear(color.b());
	}

	private static float linear(final float channel) {
		final float value = Math.max(0.0f, Math.min(1.0f, channel));
		if (value <= 0.04045f) {
			return value / 12.92f;
		}
		return (float) Math.pow((value + 0.055f) / 1.055f, 2.4f);
	}

	/**
	 * The contrast ratio of two colors (their alpha is ignored).
	 * @param first a color
	 * @param second the other one
	 * @return 1 (same luminance) to 21 (black on white)
	 */
	public static float ratio(final Color first, final Color second) {
		final float l1 = luminance(first);
		final float l2 = luminance(second);
		return (Math.max(l1, l2) + 0.05f) / (Math.min(l1, l2) + 0.05f);
	}

	/**
	 * A color over another: what a translucent color looks like on what is under it.
	 * @param color the color on top
	 * @param under the opaque color under it
	 * @return the opaque result
	 */
	public static Color over(final Color color, final Color under) {
		if (color.a() >= 1.0f) {
			return color;
		}
		final float alpha = Math.max(0.0f, color.a());
		return new Color(color.r() * alpha + under.r() * (1.0f - alpha), color.g() * alpha + under.g() * (1.0f - alpha),
				color.b() * alpha + under.b() * (1.0f - alpha), 1.0f);
	}

	/**
	 * A text color readable on a background: the preferred one if it reaches
	 * {@link #AA} there, else white or {@link #NEAR_BLACK}, whichever contrasts
	 * more.
	 * @param preferred the text color wanted (the theme's)
	 * @param background the opaque background
	 * @return the color
	 */
	public static Color readableOn(final Color preferred, final Color background) {
		if (ratio(over(preferred, background), background) >= AA) {
			return preferred;
		}
		return ratio(Color.WHITE, background) >= ratio(NEAR_BLACK, background) ? Color.WHITE : NEAR_BLACK;
	}

	private Contrast() {}
}
