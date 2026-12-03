/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.colorpicker;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;

/**
 * The colors chosen with a color picker during this session, the latest first, kept in memory for all pickers.
 * A color already in the list moves to the front (two colors that give the same hex code are the same one).
 */
public final class RecentColors {
	/** How many colors are kept. */
	public static final int MAX = 10;

	private static final List<Color> COLORS = new ArrayList<>();

	private RecentColors() {
	}

	/**
	 * Put a color at the front of the list.
	 * @param color the color chosen
	 */
	public static synchronized void push(final Color color) {
		if (color == null) {
			return;
		}
		final Color rounded = HsvColor.quantize(color);
		COLORS.removeIf((final Color known) -> HsvColor.same8(known, rounded));
		COLORS.add(0, rounded);
		while (COLORS.size() > MAX) {
			COLORS.remove(COLORS.size() - 1);
		}
	}

	/**
	 * @return a copy of the list, the latest color first
	 */
	public static synchronized List<Color> get() {
		return new ArrayList<>(COLORS);
	}

	/**
	 * Forget every color.
	 */
	public static synchronized void clear() {
		COLORS.clear();
	}
}
