/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;

/**
 * Call a protected hook of a widget from a test, as the framework does (this class is in the package of
 * {@link Widget}, in the tests only, so the hooks declared there are reachable on any widget). For the tests that
 * reach the inside of a widget; a test of a behaviour drives the widget with real input
 * ({@code test.atriasoft.ewol.UserInput}).
 */
public final class TestAccess {
	private TestAccess() {}

	/**
	 * Give a pointer event to the widget itself (not through its parents).
	 * @param widget the widget
	 * @param event the event
	 * @return true when the widget used it
	 */
	public static boolean onEventInput(final Widget widget, final EventInput event) {
		return widget.onEventInput(event);
	}

	/**
	 * Give a key to the widget itself (not through its parents).
	 * @param widget the widget
	 * @param event the key
	 * @return true when the widget used it
	 */
	public static boolean onEventEntry(final Widget widget, final EventEntry event) {
		return widget.onEventEntry(event);
	}

	/**
	 * Tell the widget it got the focus (its hook only: the focus does not move).
	 * @param widget the widget
	 */
	public static void onGetFocus(final Widget widget) {
		widget.onGetFocus();
	}
}
