package org.atriasoft.ewol.widget.map;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.theme.ThemeManager;

/** Reads a color of the theme as an opaque RGB int, so that the classes of the map package can use {@code java.awt.Color} by its simple name. */
final class ThemeRgb {
	private ThemeRgb() {
	}

	/**
	 * Read a color of the palette of the theme in use (call it on the thread of the interface).
	 * @param name the name of the color
	 * @param fallback the color when the theme does not define it
	 * @return the color as 0xRRGGBB
	 */
	static int rgb(final String name, final Color fallback) {
		final Color color = ThemeManager.color(name, fallback);
		return (to255(color.r()) << 16) | (to255(color.g()) << 8) | to255(color.b());
	}

	/** @return white, as the fallback of a light color */
	static Color white() {
		return Color.WHITE;
	}

	/** @return a light grey, as the fallback of a variant surface */
	static Color whiteSmoke() {
		return Color.WHITE_SMOKE;
	}

	/** @return black */
	static Color black() {
		return Color.BLACK;
	}

	private static int to255(final float value) {
		return Math.round(Math.max(0.0f, Math.min(1.0f, value)) * 255.0f);
	}
}
