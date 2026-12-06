/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.internal;

import org.atriasoft.etk.Uri;

/**
 * The comparison of two {@link Uri}: etk's {@code Uri} has no {@code equals} nor {@code hashCode} (two objects of the
 * same text differ), so ewol compares their texts.
 */
public final class Uris {
	private Uris() {}

	/**
	 * Whether two URIs name the same thing (same text).
	 * @param first a URI, or null
	 * @param second a URI, or null
	 * @return true when both are null or their texts are equal
	 */
	public static boolean same(final Uri first, final Uri second) {
		if (first == second) {
			return true;
		}
		if (first == null || second == null) {
			return false;
		}
		return first.toString().equals(second.toString());
	}

	/**
	 * A hash code that agrees with {@link #same(Uri, Uri)}.
	 * @param uri a URI, or null
	 * @return the hash of its text, 0 for null
	 */
	public static int hash(final Uri uri) {
		return uri == null ? 0 : uri.toString().hashCode();
	}
}
