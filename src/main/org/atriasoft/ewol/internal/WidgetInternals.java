/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.internal;

import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.ClipboardList;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;

/**
 * Internal, not an API: what ewol itself calls on a widget from another of its packages (the context that runs the
 * frames and the input, the overlay and tooltip managers, the tests of ewol). These methods are protected in
 * {@link Widget}: an application never calls them, a widget author overrides them, and a container lays out its
 * children with the protected static helpers of {@link Widget} ({@code measureChild}, {@code placeChild},
 * {@code drawChild}, {@code regenerateChild}). Anything here may change without notice nor migration.
 */
public final class WidgetInternals {
	/** The implementation, given by {@link Widget} when its class is loaded. */
	public interface Access {
		void measure(Widget widget);

		void onLayout(Widget widget);

		void lookChanged();

		void layoutWhole(Window window);

		void layoutChanged(Window window);

		void windowReplaced();

		void setSize(Widget widget, Vector2f size);

		void setOrigin(Widget widget, Vector2f origin);

		void setOffset(Widget widget, Vector2f offset);

		void layoutInSlot(Widget widget, Vector2f slotOrigin, Vector2f slotSize, boolean fillX, boolean fillY, Alignment inherited);

		void systemDraw(Widget widget, DrawProperty displayProp);

		void systemRegenerateDisplay(Widget widget);

		boolean systemEventInput(Widget widget, InputSystem event);

		boolean systemEventEntry(Widget widget, EntrySystem event);

		boolean consumeRedraw(Widget widget);

		boolean setFocus(Widget widget);

		boolean onEventShortCut(Widget widget, KeySpecial special, Character unicodeValue, KeyKeyboard kbMove, boolean isDown);

		boolean editsTextWith(Widget widget, KeySpecial special, Character unicodeValue, KeyKeyboard kbMove);

		boolean captureKey(Widget widget, EventEntry event);

		boolean offerKey(Widget focused, Widget top, EventEntry event);

		Vector2f rowClickPoint(Widget widget, Object row);

		void sysDraw(Window window);

		boolean systemEventWindowShortCut(Window window, KeySpecial special, Character unicodeValue, KeyKeyboard kbMove, boolean isDown);

		boolean isUnderPopup(Window window, Widget widget);

		boolean systemEventAncestorShortCut(Window window, Widget focused, KeySpecial special, Character unicodeValue, KeyKeyboard kbMove, boolean isDown);

		void onEventClipboard(Widget widget, ClipboardList clipboard);

		void addPopup(Window window, Widget popup, boolean keepsOwnerFocus);

		void focusAfterLayerClosed(Window window, Widget layer, Widget before);

		Widget getWidgetAtPos(Widget widget, Vector2f pos);

		Cursor cursorAt(Widget widget, Vector2f pos);

		Widget getTooltipOwner(Widget widget);

		Widget getWidgetAtPosForInspection(Window window, Vector2f pos);

		boolean removePopup(Window window, Widget popup);

		List<Widget> treeChildren(Widget widget);

		Widget parentOf(Widget widget);

		LayoutFacts layoutFacts(Widget widget);

		void drawPendingFocusRing();

		boolean isInDisplayedWindow(Widget widget);

		Subscription watchPresses(Window window, Widget owner, Consumer<Vector2f> listener);

		void pressed(Window window, Vector2f pos);

		Subscription grabEscape(Window window, Widget owner, Runnable action);

		boolean escapeKey(Window window, boolean pressed);

		boolean escapeHeld(Window window);
	}

	private static Access access = null;

	private WidgetInternals() {}

	/**
	 * Called once, by {@link Widget} when its class is loaded; any other caller is refused (a call before the class of
	 * {@link Widget} is loaded would otherwise take its place and make the loading of every widget fail).
	 * @param implementation the implementation
	 * @throws IllegalStateException when the caller is not {@link Widget}, or on a second call
	 */
	public static void register(final Access implementation) {
		final Class<?> caller = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass();
		if (caller != Widget.class) {
			throw new IllegalStateException("WidgetInternals.register is called by Widget alone (called by " + caller.getName()
					+ "): org.atriasoft.ewol.internal is not an API");
		}
		if (WidgetInternals.access != null) {
			throw new IllegalStateException("WidgetInternals: registered twice");
		}
		WidgetInternals.access = implementation;
	}

	private static Access get() {
		if (WidgetInternals.access == null) {
			// every call gives a widget: its class is loaded, so registered; this is the case of a class loaded alone
			try {
				Class.forName(Widget.class.getName(), true, Widget.class.getClassLoader());
			} catch (final ClassNotFoundException ex) {
				throw new IllegalStateException(ex);
			}
		}
		return WidgetInternals.access;
	}

	public static void measure(final Widget widget) {
		get().measure(widget);
	}

	public static void onLayout(final Widget widget) {
		get().onLayout(widget);
	}

	/** The theme, the UI scale or the language changed: the next layout of the window is made of other fonts. */
	public static void lookChanged() {
		WidgetInternals.access.lookChanged();
	}

	/**
	 * Lay a whole window out (its size is set before).
	 * @param window the window
	 */
	public static void layoutWhole(final Window window) {
		WidgetInternals.access.layoutWhole(window);
	}

	/**
	 * Lay out what asked for it in the window shown ({@link Widget#requestLayout()}) since the last layout.
	 * @param window the window shown
	 */
	public static void layoutChanged(final Window window) {
		WidgetInternals.access.layoutChanged(window);
	}

	/** Another window is shown, or none: the layout keeps nothing of the one put away. */
	public static void windowReplaced() {
		get().windowReplaced();
	}

	public static void setSize(final Widget widget, final Vector2f size) {
		get().setSize(widget, size);
	}

	public static void setOrigin(final Widget widget, final Vector2f origin) {
		get().setOrigin(widget, origin);
	}

	public static void setOffset(final Widget widget, final Vector2f offset) {
		get().setOffset(widget, offset);
	}

	public static void layoutInSlot(final Widget widget, final Vector2f slotOrigin, final Vector2f slotSize, final boolean fillX, final boolean fillY,
			final Alignment inherited) {
		get().layoutInSlot(widget, slotOrigin, slotSize, fillX, fillY, inherited);
	}

	public static void systemDraw(final Widget widget, final DrawProperty displayProp) {
		get().systemDraw(widget, displayProp);
	}

	public static void systemRegenerateDisplay(final Widget widget) {
		get().systemRegenerateDisplay(widget);
	}

	public static boolean systemEventInput(final Widget widget, final InputSystem event) {
		return get().systemEventInput(widget, event);
	}

	public static boolean systemEventEntry(final Widget widget, final EntrySystem event) {
		return get().systemEventEntry(widget, event);
	}

	public static boolean consumeRedraw(final Widget widget) {
		return get().consumeRedraw(widget);
	}

	public static boolean setFocus(final Widget widget) {
		return get().setFocus(widget);
	}

	public static boolean onEventShortCut(final Widget widget, final KeySpecial special, final Character unicodeValue, final KeyKeyboard kbMove,
			final boolean isDown) {
		return get().onEventShortCut(widget, special, unicodeValue, kbMove, isDown);
	}

	public static boolean editsTextWith(final Widget widget, final KeySpecial special, final Character unicodeValue,
			final KeyKeyboard kbMove) {
		return get().editsTextWith(widget, special, unicodeValue, kbMove);
	}

	/**
	 * Give a key to the focused widget alone when it captures the keys ({@code Widget.capturesKeys}): no shortcut,
	 * no container, no pop-up and no focus traversal sees it.
	 * @param widget the focused widget
	 * @param event the key, down (a repeat too) or up
	 * @return true when the widget captures the keys and took it; false: the key goes the usual way
	 */
	public static boolean captureKey(final Widget widget, final EventEntry event) {
		return get().captureKey(widget, event);
	}

	/**
	 * Offer a key to the widgets from the focused one up to a container (the container itself excluded), the closest
	 * first: an overlay that closes with a key lets its content use it first.
	 * @param focused the widget that has the focus
	 * @param top the container the key is for when none of them takes it
	 * @param event the key
	 * @return true when a widget between them took the key; false when none did, or the focus is not inside the container
	 */
	public static boolean offerKey(final Widget focused, final Widget top, final EventEntry event) {
		return get().offerKey(focused, top, event);
	}

	/**
	 * Scroll a list to show a row and give the point a click on it lands on (a test drives a list with it).
	 * @param widget a list: {@code ListView}, {@code TreeView} or the list of a {@code Select}
	 * @param row the item of the row ({@code Integer} index for the list of a {@code Select})
	 * @return the point in the window, null when the widget shows no such row
	 */
	public static Vector2f rowClickPoint(final Widget widget, final Object row) {
		return get().rowClickPoint(widget, row);
	}

	public static void onEventClipboard(final Widget widget, final ClipboardList clipboard) {
		get().onEventClipboard(widget, clipboard);
	}

	/**
	 * Put a pop-up on a window (the {@code show} of an overlay).
	 * @param window the window
	 * @param popup the pop-up
	 */
	public static void addPopup(final Window window, final Widget popup) {
		get().addPopup(window, popup, false);
	}

	/**
	 * Put a suggestion list on a window: the focus stays on the field that owns it (the list is no focus target).
	 * @param window the window
	 * @param list the list
	 */
	public static void addPopupKeepingFocus(final Window window, final Widget list) {
		get().addPopup(window, list, true);
	}

	/**
	 * A layer above the pop-ups closed (the {@code close} of a popover): the focus that was in it goes back to the
	 * widget that had it when the layer opened if it is still shown, else nowhere.
	 * @param window the window the layer was over
	 * @param layer the widget that held the frame of the layer
	 * @param before the widget that had the focus when the layer opened, null for none
	 */
	public static void focusAfterLayerClosed(final Window window, final Widget layer, final Widget before) {
		get().focusAfterLayerClosed(window, layer, before);
	}

	/**
	 * Take a pop-up off a window without closing it (the {@code close} of an overlay).
	 * @param window the window
	 * @param popup the pop-up
	 * @return true when it was a pop-up of the window
	 */
	public static boolean removePopup(final Window window, final Widget popup) {
		return get().removePopup(window, popup);
	}

	/**
	 * The widget that receives the mouse at a position (the input manager asks the window, a layer asks its frame).
	 * @param widget the widget to ask
	 * @param pos absolute position in the window, in pixels of the screen
	 * @return the widget found, null if none
	 */
	public static Widget getWidgetAtPos(final Widget widget, final Vector2f pos) {
		return get().getWidgetAtPos(widget, pos);
	}

	/**
	 * The cursor to show when the pointer is at a position and acts on a widget: the one of the widget, else of the nearest
	 * parent that gives one, else the arrow.
	 * @param widget the widget under the pointer (or the one it holds)
	 * @param pos the position of the pointer
	 * @return the cursor, never null
	 */
	public static Cursor cursorAt(final Widget widget, final Vector2f pos) {
		return get().cursorAt(widget, pos);
	}

	/**
	 * The widget that decides the tooltip shown for a widget: itself or the nearest one above it that has a tooltip.
	 * @param widget the widget the pointer or the focus is on
	 * @return the owner of the tooltip, null for none
	 */
	public static Widget getTooltipOwner(final Widget widget) {
		return get().getTooltipOwner(widget);
	}

	/**
	 * The widget under a position, bypassing the inspector overlay of the window (the inspector itself).
	 * @param window the window
	 * @param pos absolute position in the window
	 * @return the widget found
	 */
	public static Widget getWidgetAtPosForInspection(final Window window, final Vector2f pos) {
		return get().getWidgetAtPosForInspection(window, pos);
	}

	/**
	 * Offer a key to the shortcuts of a whole window (the items of its menu bar), once the focused widget left it.
	 * @param window the window shown
	 * @param special the modifiers held
	 * @param unicodeValue the character typed (0 or null for a key that types none)
	 * @param kbMove the key
	 * @param isDown true for a press
	 * @return true when a widget of the window used the key
	 */
	public static boolean systemEventWindowShortCut(final Window window, final KeySpecial special, final Character unicodeValue,
			final KeyKeyboard kbMove, final boolean isDown) {
		return get().systemEventWindowShortCut(window, special, unicodeValue, kbMove, isDown);
	}

	/**
	 * Whether a widget is under a pop-up that holds the keyboard (a dialog is open and the widget is not inside it).
	 * @param window the window shown
	 * @param widget the widget
	 * @return true when its shortcuts must stay silent
	 */
	public static boolean isUnderPopup(final Window window, final Widget widget) {
		return get().isUnderPopup(window, widget);
	}

	/**
	 * Offer a key to the shortcuts of the containers of the focused widget, from the nearest, once it refused it.
	 * @param window the window shown
	 * @param focused the widget that has the focus
	 * @param special the modifiers held
	 * @param unicodeValue the character typed (0 or null for a key that types none)
	 * @param kbMove the key
	 * @param isDown true for a press
	 * @return true when a container used the key
	 */
	public static boolean systemEventAncestorShortCut(final Window window, final Widget focused, final KeySpecial special,
			final Character unicodeValue, final KeyKeyboard kbMove, final boolean isDown) {
		return get().systemEventAncestorShortCut(window, focused, special, unicodeValue, kbMove, isDown);
	}

	/**
	 * Draw a window and its layers (the frame of the context).
	 * @param window the window shown
	 */
	public static void sysDraw(final Window window) {
		get().sysDraw(window);
	}

	/**
	 * The widgets the tree walks of ewol go through: the ones of {@link Widget#getChildren()}, and the parts of a compound
	 * widget too (the headless test driver searches them).
	 * @param widget the widget
	 * @return the widgets in it, never null
	 */
	public static List<Widget> treeChildren(final Widget widget) {
		return get().treeChildren(widget);
	}

	/**
	 * @param widget the widget
	 * @return the widget it is in (its container), null for a root or a widget out of the tree
	 */
	public static Widget parentOf(final Widget widget) {
		return get().parentOf(widget);
	}

	/**
	 * What a widget tells the layout dump about itself: its text, its colors, whether its children may overlap.
	 * @param widget the widget
	 * @return the facts
	 */
	public static LayoutFacts layoutFacts(final Widget widget) {
		return get().layoutFacts(widget);
	}

	/**
	 * Draw the focus ring of the keyboard noted while a layer was drawn, over that layer (the overlays call it after
	 * drawing one, inside its fade and scale).
	 */
	public static void drawPendingFocusRing() {
		get().drawPendingFocusRing();
	}

	/**
	 * Whether a widget is in the window that is displayed: neither it nor a widget that holds it is destroyed, hidden or
	 * taken out of its parent, every widget on the way up shows the one below it, and the top is the current window.
	 * @param widget the widget
	 * @return true when it is displayed
	 */
	public static boolean isInDisplayedWindow(final Widget widget) {
		return get().isInDisplayedWindow(widget);
	}

	/**
	 * Hear every press of a pointer button in a window, before it is dispatched, eating none (an inline editor of
	 * another package ends its edit on a press outside it): see {@code Window.watchPresses}.
	 * @param window the window
	 * @param owner the widget the listener belongs to: the listener goes once it left the window
	 * @param listener called with the position of the press, absolute in the window
	 * @return the subscription that removes the listener
	 */
	public static Subscription watchPresses(final Window window, final Widget owner, final Consumer<Vector2f> listener) {
		return get().watchPresses(window, owner, listener);
	}

	/**
	 * A press of a pointer button, before the input manager dispatches it: the listeners of {@link #watchPresses} hear it.
	 * @param window the window shown
	 * @param pos the position of the press, absolute in the window
	 */
	public static void pressed(final Window window, final Vector2f pos) {
		get().pressed(window, pos);
	}

	/**
	 * Take Escape at a window while a gesture runs, whatever widget has the focus: see {@code Window.grabEscape}.
	 * @param window the window
	 * @param owner the widget the grab belongs to: the grab goes once it left the window
	 * @param action what Escape runs
	 * @return the subscription that removes the grab
	 */
	public static Subscription grabEscape(final Window window, final Widget owner, final Runnable action) {
		return get().grabEscape(window, owner, action);
	}

	/**
	 * A key Escape, before anything else of the window sees it: the last grab of {@link #grabEscape} runs.
	 * @param window the window shown
	 * @param pressed whether Escape is pressed (else released)
	 * @return whether the key was taken
	 */
	public static boolean escapeKey(final Window window, final boolean pressed) {
		return get().escapeKey(window, pressed);
	}

	/**
	 * The repeat of a key Escape that a grab took on its press: taken too, until the release.
	 * @param window the window shown
	 * @return whether the repeat is taken
	 */
	public static boolean escapeHeld(final Window window) {
		return get().escapeHeld(window);
	}
}
