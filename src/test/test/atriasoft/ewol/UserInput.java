/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.WidgetManager;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * The user's input in a test: the mouse and the keys given to a widget as the context gives them (through
 * {@code systemEventInput} and {@code systemEventEntry}), so that the widget runs its own input handling. A widget that
 * is not laid out is 16 x 16 at the origin: its center is (8, 8). The widget is drawn once before a mouse event, as a
 * frame does between two events (a box knows where it is clickable once drawn).
 */
public final class UserInput {
	private UserInput() {}

	/**
	 * The first widget of a type under a widget, in the order of the tree (the mark of a check box, the box of a
	 * section...): what the user clicks when it sees one.
	 * @param root the widget to search in (its own children, and theirs)
	 * @param type the class wanted
	 * @param <W> the type wanted
	 * @return the widget, null when there is none
	 */
	public static <W extends Widget> W find(final Widget root, final Class<W> type) {
		for (final Widget child : TestAccess.treeChildren(root)) {
			if (child == null) {
				continue;
			}
			if (type.isInstance(child)) {
				return type.cast(child);
			}
			final W found = find(child, type);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/**
	 * @param widget a widget
	 * @return the center of the widget, in the coordinates of the window
	 */
	public static Vector2f center(final Widget widget) {
		final Vector2f origin = widget.getOrigin();
		final Vector2f size = widget.getSize();
		return new Vector2f(origin.x() + size.x() * 0.5f, origin.y() + size.y() * 0.5f);
	}

	/**
	 * Give a mouse event to a widget.
	 * @param widget the widget under the mouse
	 * @param status the status of the event (pressSingle for a click, down, up, move, leave)
	 * @param button the button (1 the left one, 0 a move without button, 4 and 5 the wheel)
	 * @param pos where, in the coordinates of the window
	 * @return whether the widget used it
	 */
	public static boolean mouse(final Widget widget, final KeyStatus status, final int button, final Vector2f pos) {
		WidgetInternals.systemRegenerateDisplay(widget);
		final InputSystem event = new InputSystem(KeyType.mouse, status, button, pos, widget, 0, new KeySpecial());
		final WidgetManager manager = widget.getWidgetManager();
		if (button == 0 && status == KeyStatus.move) {
			// the context follows hover around a move of the pointer: the widget and its parents under it are hovered
			manager.hoverMotionStart(pos);
			try {
				return WidgetInternals.systemEventInput(widget, event);
			} finally {
				manager.hoverMotionEnd();
			}
		}
		final boolean used = WidgetInternals.systemEventInput(widget, event);
		if (button == 0 && (status == KeyStatus.leave || status == KeyStatus.abort)) {
			// the pointer is over nothing anymore
			manager.hoverClear();
		}
		return used;
	}

	/**
	 * A click of the left button at the center of a widget.
	 * @param widget the widget
	 */
	public static void click(final Widget widget) {
		mouse(widget, KeyStatus.pressSingle, 1, center(widget));
	}

	/**
	 * The left button pressed at the center of a widget (not released).
	 * @param widget the widget
	 */
	public static void press(final Widget widget) {
		mouse(widget, KeyStatus.down, 1, center(widget));
	}

	/**
	 * The left button released at the center of a widget.
	 * @param widget the widget
	 */
	public static void release(final Widget widget) {
		mouse(widget, KeyStatus.up, 1, center(widget));
	}

	/**
	 * The mouse moved over the center of a widget, without button.
	 * @param widget the widget
	 */
	public static void hover(final Widget widget) {
		mouse(widget, KeyStatus.move, 0, center(widget));
	}

	/**
	 * A key pressed then released, given to a widget (as to the widget that has the focus).
	 * @param widget the widget
	 * @param type the key (UP, DOWN, START, END...)
	 */
	public static void key(final Widget widget, final KeyKeyboard type) {
		WidgetInternals.systemEventEntry(widget, new EntrySystem(type, KeyStatus.down, new KeySpecial(), null));
		WidgetInternals.systemEventEntry(widget, new EntrySystem(type, KeyStatus.up, new KeySpecial(), null));
	}

	/**
	 * A character typed, given to a widget (as to the widget that has the focus).
	 * @param widget the widget
	 * @param value the character ('\r' for Enter, ' ' for Space)
	 */
	public static void type(final Widget widget, final char value) {
		WidgetInternals.systemEventEntry(widget, new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), value));
		WidgetInternals.systemEventEntry(widget, new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.up, new KeySpecial(), value));
	}
}
