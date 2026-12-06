/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.theme;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.atriasoft.gale.context.Cursor;

/**
 * The words of the {@code mouse-cursor} key of a style, those of the CSS {@code cursor} property, and the cursor of gale
 * each one gives ({@code "pointer"}, {@code "col-resize"}, {@code "not-allowed"}...).
 */
public final class CursorNames {
	/** The style key: the cursor shown over a widget, read in its states (a base value, a {@code hover} one...). */
	public static final String KEY = "mouse-cursor";

	private static final Map<String, Cursor> BY_NAME = new LinkedHashMap<>();

	static {
		BY_NAME.put("default", Cursor.arrow);
		BY_NAME.put("pointer", Cursor.pointer);
		BY_NAME.put("text", Cursor.text);
		BY_NAME.put("wait", Cursor.wait);
		BY_NAME.put("crosshair", Cursor.crossHair);
		BY_NAME.put("help", Cursor.help);
		BY_NAME.put("move", Cursor.move);
		BY_NAME.put("grab", Cursor.grab);
		BY_NAME.put("grabbing", Cursor.grabbing);
		BY_NAME.put("not-allowed", Cursor.notAllowed);
		BY_NAME.put("col-resize", Cursor.resizeColumn);
		BY_NAME.put("row-resize", Cursor.resizeRow);
		BY_NAME.put("nwse-resize", Cursor.resizeNwSe);
		BY_NAME.put("nesw-resize", Cursor.resizeNeSw);
		BY_NAME.put("n-resize", Cursor.resizeUp);
		BY_NAME.put("s-resize", Cursor.resizeDown);
		BY_NAME.put("e-resize", Cursor.resizeRight);
		BY_NAME.put("w-resize", Cursor.resizeLeft);
		BY_NAME.put("ne-resize", Cursor.cornerTopRight);
		BY_NAME.put("nw-resize", Cursor.cornerTopLeft);
		BY_NAME.put("se-resize", Cursor.cornerButtomRight);
		BY_NAME.put("sw-resize", Cursor.cornerButtomLeft);
		BY_NAME.put("none", Cursor.none);
	}

	private CursorNames() {}

	/**
	 * The cursor of a word.
	 * @param name the word, in any case
	 * @return the cursor, null when the word is empty or not one of {@link #names()}
	 */
	public static Cursor parse(final String name) {
		if (name == null) {
			return null;
		}
		return BY_NAME.get(name.trim().toLowerCase(Locale.ROOT));
	}

	/**
	 * The words a style takes.
	 * @return the words, in the order of the documentation
	 */
	public static List<String> names() {
		return List.copyOf(BY_NAME.keySet());
	}
}
