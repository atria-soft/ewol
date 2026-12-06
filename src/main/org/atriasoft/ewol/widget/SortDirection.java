/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

/** The order of a sorted column: the cycle of a click on its header is ascending, descending, none. */
public enum SortDirection {
	/** Not sorted by this column. */
	NONE,
	/** Smallest first. */
	ASCENDING,
	/** Largest first. */
	DESCENDING;

	/** @return the direction a click on the header gives next: ascending, then descending, then none */
	public SortDirection next() {
		return switch (this) {
			case NONE -> ASCENDING;
			case ASCENDING -> DESCENDING;
			case DESCENDING -> NONE;
		};
	}
}
