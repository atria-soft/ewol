/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

/** The side of the line of a {@link Timeline} where the texts of the items go (the labels go to the other one). */
public enum TimelineSide {
	/** Right of a vertical line, under a horizontal one. */
	AFTER,
	/** Left of a vertical line, over a horizontal one. */
	BEFORE,
	/** One item on a side, the next on the other, starting with {@link #AFTER}. */
	ALTERNATE
}
