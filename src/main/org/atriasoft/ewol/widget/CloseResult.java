/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

/**
 * How an {@link Overlay} closed, given to its {@code onClose} listeners. It is never null and carries no value: a
 * value goes through a typed {@code onConfirm} ({@link Dialog#onConfirm(Runnable)},
 * {@code ColorPickerDialog.onConfirm(Consumer<Color>)}...).
 */
public enum CloseResult {
	/**
	 * An action of the overlay ran: a dialog button other than the cancel one, Enter on the primary button, a menu
	 * item, a value chosen in a picker or a select list.
	 */
	CONFIRMED,
	/**
	 * Closed without that: Escape, the close button, a click outside, the cancel button, the end of a toast's delay,
	 * {@link Overlay#close()}.
	 */
	CANCELLED
}
