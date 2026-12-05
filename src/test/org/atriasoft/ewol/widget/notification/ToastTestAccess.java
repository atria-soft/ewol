/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.notification;

import org.atriasoft.etk.Insets;
import org.atriasoft.ewol.widget.Box;

/**
 * Reach what the notification manager reads of a toast from a test (this class is in its package, in the tests only), as
 * {@code org.atriasoft.ewol.widget.TestAccess} does for the widgets of {@code widget}.
 */
public final class ToastTestAccess {
	private ToastTestAccess() {}

	/**
	 * @param toast the toast
	 * @return the box of its card, shadow room included
	 */
	public static Box rootBox(final Toast toast) {
		return toast.getRootBox();
	}

	/**
	 * @param toast the toast
	 * @return the room kept around its card for its shadow
	 */
	public static Insets shadowMargin(final Toast toast) {
		return toast.getShadowMargin();
	}
}
