/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta;

import java.text.Normalizer;

/**
 * The search of a {@code MultiSelect}: a text found anywhere in a label, without regard to case or accents
 * ({@code "ete"} finds {@code "Été"}).
 *
 * <p>The texts are folded character by character (the lower case of the first character of the decomposition), so
 * a folded text is as long as the text and a position found in one is the position in the other: the matched part
 * of the label can be highlighted without a second search.</p>
 */
public final class SearchMatch {
	private SearchMatch() {
	}

	/**
	 * @param value a text
	 * @return the text without case and accents, as long as the text
	 */
	public static String fold(final String value) {
		if (value == null || value.isEmpty()) {
			return "";
		}
		final char[] out = new char[value.length()];
		for (int iii = 0; iii < out.length; iii++) {
			out[iii] = foldChar(value.charAt(iii));
		}
		return new String(out);
	}

	private static char foldChar(final char value) {
		if (value < 0x80) {
			return Character.toLowerCase(value);
		}
		final String decomposed = Normalizer.normalize(String.valueOf(value), Normalizer.Form.NFD);
		return Character.toLowerCase(decomposed.charAt(0));
	}

	/**
	 * Where a text is found in a label.
	 * @param label the label
	 * @param query the text searched, what the user typed
	 * @return the position of the first match in the label, 0 for an empty query, -1 when it is not found; the match
	 *         is {@code query.length()} characters long
	 */
	public static int indexOf(final String label, final String query) {
		if (query == null || query.isEmpty()) {
			return 0;
		}
		if (label == null) {
			return -1;
		}
		return fold(label).indexOf(fold(query));
	}

	/**
	 * @param label the label
	 * @param query the text searched
	 * @return true when the label holds the text (an empty query is in every label)
	 */
	public static boolean matches(final String label, final String query) {
		return indexOf(label, query) >= 0;
	}
}
