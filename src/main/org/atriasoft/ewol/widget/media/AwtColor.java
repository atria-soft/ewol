package org.atriasoft.ewol.widget.media;

import java.awt.Color;

/** The colors of the theme (etk) for Java2D, which has a {@code Color} class of its own. */
final class AwtColor {
	private AwtColor() {
	}

	/**
	 * A Java2D color.
	 * @param red the red, from 0 to 1
	 * @param green the green, from 0 to 1
	 * @param blue the blue, from 0 to 1
	 * @param alpha the opacity, from 0 to 1
	 * @return the color
	 */
	static Color of(final float red, final float green, final float blue, final float alpha) {
		return new Color(Math.max(0.0f, Math.min(1.0f, red)), Math.max(0.0f, Math.min(1.0f, green)),
				Math.max(0.0f, Math.min(1.0f, blue)), Math.max(0.0f, Math.min(1.0f, alpha)));
	}
}
