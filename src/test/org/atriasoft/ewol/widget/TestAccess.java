/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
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

	/**
	 * The parent of a widget (a container, a widget holding parts, the window).
	 * @param widget the widget
	 * @return its parent, null when it has none
	 */
	public static Widget parentOf(final Widget widget) {
		return widget.getParentWidget();
	}

	/**
	 * Give a cell list the heights of its rows, as its drawing measures them (a test that does not draw).
	 * @param list the list
	 * @param heights the height of each row, in pixels
	 */
	public static void setRowHeights(final AbstractCellList list, final List<Integer> heights) {
		list.listSizeY.clear();
		list.listSizeY.addAll(heights);
	}

	/**
	 * Whether a widget fills the slot its parent gives (it grows or stretches).
	 * @param widget the widget
	 * @return true when it fills the slot
	 */
	public static boolean fillsSlot(final Widget widget) {
		return widget.fillsSlot();
	}

	/**
	 * The widgets with content laid out at 0x0 under a root (the warning of debug).
	 * @param root the root
	 * @param out where they go
	 */
	public static void collectEmptyWidgets(final Widget root, final List<Widget> out) {
		Widget.collectEmptyWidgets(root, out);
	}

	/**
	 * The translation of the camera of a widget's viewport ({@code Widget.cameraTranslation}).
	 * @param width the width of the viewport in pixels
	 * @param height the height of the viewport in pixels
	 * @param offset the scroll offset of the widget
	 * @param downOffsetX the part cut on the left by the parents
	 * @param downOffsetY the part cut at the bottom by the parents
	 * @return the translation
	 */
	public static Vector3f cameraTranslation(final float width, final float height, final Vector2f offset, final int downOffsetX,
			final int downOffsetY) {
		return Widget.cameraTranslation(width, height, offset, downOffsetX, downOffsetY);
	}
}
