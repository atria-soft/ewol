/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta;

/**
 * Reach the inside of a widget of {@code org.atriasoft.ewol.widget.meta} from a test (this class is in its package, in
 * the tests only), as {@code org.atriasoft.ewol.widget.TestAccess} does for the widgets of {@code widget}.
 */
public final class MetaTestAccess {
	private MetaTestAccess() {}

	/**
	 * The list of the rows of a select popup.
	 * @param popup the popup
	 * @return its list
	 */
	public static SelectList selectList(final SelectPopup popup) {
		return popup.list;
	}

	/**
	 * Whether the highlight of the match of a label shows.
	 * @param shown the label as drawn
	 * @param start the start of the match
	 * @param length the length of the match
	 * @return true when the highlight is drawn
	 */
	public static boolean matchShows(final String shown, final int start, final int length) {
		return MultiSelectList.matchShows(shown, start, length);
	}
}
