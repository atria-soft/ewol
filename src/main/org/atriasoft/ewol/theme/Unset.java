/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.theme;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.DimensionBorderRadius;
import org.atriasoft.etk.DimensionInsets;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.Insets;

/**
 * The values a style property field of a widget holds while the application
 * did not set it: the widget then takes the theme's value. They are told by
 * identity, not by value: a field set to {@code Color.NONE} by the
 * application (a transparent button) is set, even though it equals
 * {@link #COLOR}. A subclass that writes the field directly (without the
 * setter) sets it too.
 * <p>
 * They equal the neutral value of their type ({@code Color.NONE}, zero
 * insets), so code that reads the field without knowing of themes sees what it
 * saw before.
 */
public final class Unset {
	/** A color left to the theme (equals {@code Color.NONE}). */
	public static final Color COLOR = new Color(0, 0, 0, 0);
	/** Insets left to the theme (equal {@code DimensionInsets.ZERO}). */
	public static final DimensionInsets INSETS = new DimensionInsets(new Insets(0, 0, 0, 0), Distance.PIXEL);
	/** A radius left to the theme (equals {@code DimensionBorderRadius.ZERO}). */
	public static final DimensionBorderRadius RADIUS = new DimensionBorderRadius(new BorderRadius(0, 0, 0, 0),
			Distance.PIXEL);

	/**
	 * Whether a field holds a value of the application.
	 * @param value the field
	 * @return false for null and the values of this class
	 */
	public static boolean isSet(final Object value) {
		return value != null && value != COLOR && value != INSETS && value != RADIUS;
	}

	private Unset() {}
}
