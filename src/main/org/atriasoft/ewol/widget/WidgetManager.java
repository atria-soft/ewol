package org.atriasoft.ewol.widget;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */

public class WidgetManager {
	private static final Logger LOGGER = LoggerFactory.getLogger(WidgetManager.class);

	// ---------------------------------------------
	// --  Factory area
	// ---------------------------------------------
	/** Current focus selected (an empty reference before the first focus, never null). */
	private WeakReference<Widget> focusWidgetCurrent = new WeakReference<>(null);
	// ---------------------------------------------
	// --  Focus area
	// ---------------------------------------------
	private WeakReference<Widget> focusWidgetDefault; //!< default focus when no current focus is set
	/** The widgets told {@link Widget#FOCUS} and not {@link Widget#BLUR} since (the focused one and its holders). */
	private final List<WeakReference<Widget>> focusWithin = new ArrayList<>();

	private Runnable funcRedrawNeeded = null;

	// ---------------------------------------------
	// --  Something change area (TODO maybe set it in the windows)
	// ---------------------------------------------
	private boolean haveRedraw = true; //!< something request a redraw

	public WidgetManager() {
	}

	/**
	 * Get the current Focused widget.
	 * @return The pointer on the current focused element.
	 */
	public Widget focusGet() {
		return this.focusWidgetCurrent == null ? null : this.focusWidgetCurrent.get();
	}

	/**
	 * Request a focus on a specify widget.
	 * @param newWidget Widget that might get the focus.
	 */
	public void focusKeep(final Widget newWidget) {
		try {
			focusKeepNow(newWidget);
		} finally {
			focusMoved();
		}
	}

	/**
	 * Tell the widgets the focus came into or went out of ({@link Widget#FOCUS}, {@link Widget#BLUR}), from the
	 * widgets last told FOCUS to the focused widget and those that hold it now: those left get BLUR, then those
	 * entered get FOCUS (each the nearest first). A move inside a widget tells it nothing. One change at a time,
	 * recorded before its emit: a listener that moves the focus again runs this again, and every widget hears
	 * FOCUS and BLUR in turn, ending with where the focus is (a widget taken out of the tree with the focus hears
	 * BLUR at the next move away, not a second FOCUS; a widget destroyed with the focus in it hears its BLUR when
	 * the focus leaves it, before its listeners go).
	 */
	private void focusMoved() {
		while (true) {
			final List<Widget> entered = new ArrayList<>();
			// a destroyed widget ends the chain: it hears nothing more, and counting it would add it again and again
			for (Widget up = focusGet(); up != null && !up.isDisposed(); up = up.getParentWidget()) {
				entered.add(up);
			}
			Widget left = null;
			for (final Iterator<WeakReference<Widget>> it = this.focusWithin.iterator(); it.hasNext();) {
				final Widget widget = it.next().get();
				if (widget == null) {
					it.remove();
				} else if (left == null && !entered.contains(widget)) {
					left = widget;
					it.remove();
				}
			}
			if (left != null) {
				left.focusWithinChanged(false);
				continue;
			}
			Widget reached = null;
			for (final Widget widget : entered) {
				if (!isFocusWithin(widget)) {
					reached = widget;
					break;
				}
			}
			if (reached == null) {
				return;
			}
			this.focusWithin.add(new WeakReference<>(reached));
			reached.focusWithinChanged(true);
		}
	}

	private boolean isFocusWithin(final Widget widget) {
		for (final WeakReference<Widget> ref : this.focusWithin) {
			if (ref.get() == widget) {
				return true;
			}
		}
		return false;
	}

	// ---------------------------------------------
	// --  Hover area
	// ---------------------------------------------
	/** The widgets hovered now ({@link Widget#isHovered()}): the one under the pointer and the parents it is inside. */
	private final List<WeakReference<Widget>> hovered = new ArrayList<>();
	/** True while a move of the hover pointer is given to the widgets ({@link #hoverMotionStart(Vector2f)}). */
	private boolean hoverMotion = false;
	/** The position of the last move given, null while the pointer is out of the window ({@link #hoverClear()}). */
	private Vector2f hoverPosition = null;
	/** The last widget given the move: the deepest when an overlay passes it on to a widget of its own. */
	private WeakReference<Widget> hoverTarget = new WeakReference<>(null);

	/**
	 * The hover pointer (the mouse, no button down) moves: the widgets that get its {@code move} until
	 * {@link #hoverMotionEnd()} are noted ({@link #hoverMoveGiven(Widget)}), and the last one, the deepest, is the
	 * widget under the pointer.
	 * @param pos the position of the pointer, in the coordinates of the window
	 */
	public void hoverMotionStart(final Vector2f pos) {
		this.hoverMotion = true;
		this.hoverPosition = pos;
		this.hoverTarget = new WeakReference<>(null);
	}

	/**
	 * A {@code move} of the hover pointer is given to a widget (the start of its chain of parents), called for every
	 * chain: the one the input manager starts, and the ones an overlay starts for its own widgets.
	 * @param widget the widget given the move
	 */
	void hoverMoveGiven(final Widget widget) {
		if (this.hoverMotion) {
			this.hoverTarget = new WeakReference<>(widget);
		}
	}

	/**
	 * The move of the hover pointer is given: the widget under it and each parent the pointer is inside
	 * ({@link Widget#isHoverHit(Vector2f)}) are hovered, the others not; each that changes hears it
	 * ({@link Widget#onHoverChange(boolean)}), those left first. Hover changes once per move: the leave and the enter
	 * the move sent between two widgets inside the same parent do not make it flicker.
	 */
	public void hoverMotionEnd() {
		this.hoverMotion = false;
		final Widget target = this.hoverTarget.get();
		this.hoverTarget = new WeakReference<>(null);
		setHovered(hoveredFrom(target, this.hoverPosition));
	}

	/**
	 * The mouse moves with a button held: hover follows the pointer as CSS {@code :hover} does while pressed (a drag
	 * off a button leaves it). The move itself goes to the widget pressed; the one under the pointer is given here.
	 * @param pressed the widget that got the press (it stays hovered while the pointer is over it, even inside an
	 *        overlay that keeps the events of its own widgets), null if none
	 * @param under the widget under the pointer ({@code getWidgetAtPos} of the window), null outside the window
	 * @param pos the position of the pointer, in the coordinates of the window
	 */
	public void hoverPressedMove(final Widget pressed, final Widget under, final Vector2f pos) {
		this.hoverPosition = pos;
		Widget target = under;
		if (pressed != null && under != null && pressed.isHoverHit(pos)) {
			for (Widget up = pressed; up != null; up = up.getParentWidget()) {
				if (up == under) {
					target = pressed;
					break;
				}
			}
		}
		setHovered(hoveredFrom(target, pos));
	}

	/**
	 * The widget hovered as the tree changed (hidden, taken out, destroyed): a widget no longer shown loses its hover
	 * at once, not at the next move of the pointer.
	 */
	public void hoverTreeChanged() {
		final List<Widget> over = new ArrayList<>();
		boolean changed = false;
		for (final WeakReference<Widget> ref : this.hovered) {
			final Widget widget = ref.get();
			if (widget != null && widget.isShownInTree()) {
				over.add(widget);
			} else {
				changed = true;
			}
		}
		if (changed) {
			setHovered(over);
		}
	}

	/**
	 * The layout changed under a pointer that did not move: hover is computed again at the position of its last move,
	 * with the widget now under it (found by the hit-test of the window, from its root, overlays first), as after a move.
	 * Nothing happens while the pointer is out of the window (no known position, after {@link #hoverClear()}).
	 * @param window the window the layout changed in
	 */
	void hoverRefreshUnderPointer(final Window window) {
		final Vector2f pos = this.hoverPosition;
		if (pos == null || window == null) {
			return;
		}
		setHovered(hoveredFrom(window.getWidgetAtPosForInspection(pos), pos));
	}

	/** The widget under the pointer and each parent the pointer is inside, the deepest first. */
	private static List<Widget> hoveredFrom(final Widget target, final Vector2f pos) {
		final List<Widget> over = new ArrayList<>();
		for (Widget up = target; up != null && !up.isDisposed(); up = up.getParentWidget()) {
			if (up.isHoverHit(pos)) {
				over.add(up);
			}
		}
		return over;
	}

	/**
	 * Nothing is hovered anymore: the pointer state is reset (a popup opened, a click of {@code HeadlessUi}), the
	 * pointer left the window. A widget that was hovered hears it, as when the pointer leaves it.
	 */
	public void hoverClear() {
		this.hoverMotion = false;
		this.hoverPosition = null;
		this.hoverTarget = new WeakReference<>(null);
		setHovered(List.of());
	}

	private void setHovered(final List<Widget> over) {
		final List<Widget> left = new ArrayList<>();
		for (final Iterator<WeakReference<Widget>> it = this.hovered.iterator(); it.hasNext();) {
			final Widget widget = it.next().get();
			if (widget == null) {
				it.remove();
			} else if (!over.contains(widget)) {
				it.remove();
				left.add(widget);
			}
		}
		final List<Widget> entered = new ArrayList<>();
		for (final Widget widget : over) {
			if (!widget.isPointerOver() && !isHoveredNow(widget)) {
				this.hovered.add(new WeakReference<>(widget));
				entered.add(widget);
			}
		}
		// a widget told may change hover again (its listener opens a popup: hover is cleared): each is checked
		// against the list as it is now, so no widget keeps a hover the list no longer gives it
		for (final Widget widget : left) {
			if (widget.isPointerOver() && !isHoveredNow(widget)) {
				widget.setPointerOver(false);
			}
		}
		for (int iii = entered.size() - 1; iii >= 0; iii--) {
			final Widget widget = entered.get(iii);
			if (!widget.isPointerOver() && isHoveredNow(widget)) {
				widget.setPointerOver(true);
			}
		}
	}

	/** Whether the widget is in the list of the hovered widgets as it is now. */
	private boolean isHoveredNow(final Widget widget) {
		for (final WeakReference<Widget> ref : this.hovered) {
			if (ref.get() == widget) {
				return true;
			}
		}
		return false;
	}

	private void focusKeepNow(final Widget newWidget) {
		if (newWidget == null) {
			// nothing to do ...
			return;
		}
		LOGGER.debug("focusKeep={}", newWidget.getUid());
		if (newWidget.isDisabled()) {
			// a disabled widget takes no input: it keeps what has the focus
			LOGGER.debug("Widget is disabled, id={}", newWidget.getUid());
			return;
		}
		//elog::displayBacktrace();
		Widget focusWidgetCurrent = this.focusWidgetCurrent.get();
		if (newWidget == focusWidgetCurrent) {
			if (!newWidget.isFocused()) {
				// it let the focus go by itself (disabled while it had it, then enabled): it takes it back
				newWidget.setFocus();
				return;
			}
			// nothing to move: the ring shows if the keyboard or the code asks, after a click
			newWidget.focusAskedAgain();
			return;
		}
		if (focusWidgetCurrent != null) {
			LOGGER.debug("Rm focus on WidgetID={}", focusWidgetCurrent.getUid());
			focusWidgetCurrent.releaseFocus();
			focusWidgetCurrent = null;
			// it lost the focus: a widget that cannot take it must not leave it the one that has it
			this.focusWidgetCurrent = new WeakReference<>(null);
		}
		if (!newWidget.propertyCanFocus) {
			LOGGER.debug("Widget can not have focus, id={}", newWidget.getUid());
			return;
		}
		if (newWidget.isDisabled()) {
			// the loss of the focus above disabled it (a number input at its limit)
			LOGGER.debug("Widget was disabled by the loss of the focus, id={}", newWidget.getUid());
			return;
		}
		this.focusWidgetCurrent = new WeakReference<>(newWidget);
		if (newWidget != null) {
			LOGGER.debug("Set focus on WidgetID={}", newWidget.getUid());
			newWidget.setFocus();
		}
	}

	private boolean keyboardFocusChange = false;
	/** The depth of the pointer events being handled: a focus asked for meanwhile is the pointer's. */
	private int pointerEventDepth = 0;
	private boolean pointerFocusChange = false;
	private boolean restoringFocus = false;
	/** A focus the application asks for ({@link Widget#requestFocus()}) is being given: never the pointer's, whatever event is handled. */
	private boolean codeFocusChange = false;

	/**
	 * Request the focus for a widget on behalf of the application ({@link Widget#requestFocus()}): the focus ring
	 * shows, even when the call is made while a click is handled (in an {@code onClick} listener). The widget that
	 * was clicked asks for the pointer's focus itself ({@link #focusKeepFromPointer}).
	 * @param newWidget Widget that might get the focus.
	 */
	public void focusKeepFromCode(final Widget newWidget) {
		final boolean before = this.codeFocusChange;
		this.codeFocusChange = true;
		try {
			focusKeep(newWidget);
		} finally {
			this.codeFocusChange = before;
		}
	}

	/**
	 * Request the focus for a widget on behalf of the pointer (a click), as opposed to the keyboard or code: the
	 * widget shows no focus ring ({@link FocusCause#POINTER}).
	 * @param newWidget Widget that might get the focus.
	 */
	public void focusKeepFromPointer(final Widget newWidget) {
		final boolean before = this.pointerFocusChange;
		this.pointerFocusChange = true;
		try {
			focusKeep(newWidget);
		} finally {
			this.pointerFocusChange = before;
		}
	}

	/**
	 * Give the focus back to a widget that had it before an overlay took it (a menu, a dialog closed): it keeps how
	 * it got it, so a button clicked then given back after a menu shows no ring, one reached by Tab does.
	 * @param newWidget the widget that had the focus
	 */
	public void focusKeepRestoring(final Widget newWidget) {
		final boolean before = this.restoringFocus;
		this.restoringFocus = true;
		try {
			focusKeep(newWidget);
		} finally {
			this.restoringFocus = before;
		}
	}

	/** A pointer event (a press, a release, a move) is given to a widget: what it asks for is the pointer's. */
	public void beginPointerEvent() {
		this.pointerEventDepth++;
	}

	/** The pointer event is handled. */
	public void endPointerEvent() {
		this.pointerEventDepth = Math.max(0, this.pointerEventDepth - 1);
	}

	/**
	 * @return true while the focus is given on behalf of the pointer: {@link #focusKeepFromPointer}, or a click being
	 *         handled that nobody asked a focus for in the name of the application ({@link #focusKeepFromCode}) or the
	 *         keyboard
	 */
	public boolean isPointerFocusChange() {
		if (this.keyboardFocusChange) {
			return false;
		}
		return this.pointerFocusChange || this.pointerEventDepth > 0 && !this.codeFocusChange;
	}

	/**
	 * @return true while the focus goes back to a widget that had it ({@link #focusKeepRestoring})
	 */
	public boolean isRestoringFocus() {
		return this.restoringFocus;
	}

	/**
	 * Request the focus for a widget on behalf of the keyboard (a Tab traversal, the arrows of a
	 * toolbar), as opposed to code or a click that gives it ({@link #focusKeep}). A widget that shows
	 * something when it gets the focus (a PopoverTrigger) asks {@link #isKeyboardFocusChange()}.
	 * @param newWidget Widget that might get the focus.
	 */
	public void focusKeepFromKeyboard(final Widget newWidget) {
		this.keyboardFocusChange = true;
		try {
			focusKeep(newWidget);
		} finally {
			this.keyboardFocusChange = false;
		}
	}

	/**
	 * @return true while a focus change asked by the keyboard ({@link #focusKeepFromKeyboard}) is done
	 */
	public boolean isKeyboardFocusChange() {
		return this.keyboardFocusChange;
	}

	/**
	 * Give the focus to the next tab stop of the scope of the window ({@link Window#getFocusScope}: the pop-up on
	 * top, else the main widget), in the order of the tree, after the last one the first: Tab. From a widget outside
	 * of the scope, or the pop-up itself, the first one. The widget gets it on behalf of the keyboard
	 * ({@link #focusKeepFromKeyboard}): its focus ring shows, a trigger of a popover opens, a scroll view around it
	 * scrolls it into view. A stop that the field left disables (its commit) is passed over: the next one takes it.
	 * @return true when a widget has the focus from it (the one that had it, when it is the only tab stop)
	 */
	public boolean focusNext() {
		return focusMove(true);
	}

	/**
	 * Give the focus to the previous tab stop of the scope of the window, before the first one the last: Shift+Tab
	 * ({@link #focusNext()}).
	 * @return true when a widget has the focus from it
	 */
	public boolean focusPrevious() {
		return focusMove(false);
	}

	private boolean focusMove(final boolean forward) {
		final Window windows = Ewol.getContext().getWindow();
		if (windows == null) {
			return false;
		}
		final Widget current = focusGet();
		final Widget scope = windows.getFocusScope(current);
		if (scope == null || scope.isDisabled()) {
			return false;
		}
		final List<Widget> stops = new ArrayList<>();
		scope.collectTabStops(stops);
		if (stops.isEmpty()) {
			return false;
		}
		final int size = stops.size();
		final int index = stops.indexOf(current);
		// From outside of the list, the first one forward is at 0 and backward at size - 1.
		final int from = index >= 0 ? index : forward ? -1 : size;
		for (int step = 1; step <= size; step++) {
			final Widget target = stops.get(Math.floorMod(from + (forward ? step : -step), size));
			// the commit of the field that loses the focus may have disabled, hidden or removed it
			if (!isShownIn(target, scope)) {
				continue;
			}
			focusKeepFromKeyboard(target);
			if (focusGet() == target) {
				scrollIntoView(target);
				return true;
			}
		}
		// Tab never leaves the focus nowhere: back to the one that had it, else the default focus, else the window
		if (focusGet() == null && current != null) {
			focusKeep(current);
		}
		if (focusGet() == null) {
			focusRelease();
		}
		if (focusGet() == null) {
			focusKeep(windows);
		}
		return false;
	}

	/** Whether a widget is still in the scope, alive and shown (a disabled one is refused by {@link #focusKeep}). */
	private static boolean isShownIn(final Widget widget, final Widget scope) {
		for (Widget it = widget; it != null; it = it.getParentWidget()) {
			if (it.propertyHide || it.isDisposed()) {
				return false;
			}
			if (it == scope) {
				return true;
			}
		}
		return false;
	}

	/** Each scroll view around a widget that got the focus from the keyboard shows it, the closest one first. */
	private static void scrollIntoView(final Widget widget) {
		for (Widget up = widget.getParentWidget(); up != null; up = up.getParentWidget()) {
			if (up instanceof final ScrollView scroll) {
				scroll.scrollToShow(widget);
			}
		}
	}

	/**
	 * Tab and Shift+Tab that nobody used move the focus ({@link #focusNext()}, {@link #focusPrevious()}). The window's
	 * shortcuts, then the widget that has the focus and the widgets around it, had the key first: a widget that wants
	 * Tab (an entry that completes) takes it there. The focus moves only from a tab stop (a field, a button, a list)
	 * or from a pop-up of the window itself (a dialog just opened): a game view, or the window, that has the focus
	 * keeps Tab, nothing moves. From nothing, or from the window itself, only with {@link Window#tabFromNothing},
	 * which a form application turns on: Tab then goes to the first stop. Control, Alt or Meta held: left to the
	 * application (Ctrl+Tab). A held key repeats it.
	 * @param event the key nobody used
	 * @return true when the key moved the focus
	 */
	public boolean focusTraversalKey(final EventEntry event) {
		if (event.type() != KeyKeyboard.CHARACTER || event.status() != KeyStatus.down || event.getChar() == null
				|| event.getChar() != '\t') {
			return false;
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getAlt() || special.getAltGr() || special.getMeta())) {
			return false;
		}
		final Window windows = Ewol.getContext().getWindow();
		if (windows == null) {
			return false;
		}
		final Widget current = focusGet();
		final boolean fromForm = current != null && (current.isTabStop() || windows.isPopup(current));
		final boolean fromNothing = (current == null || current == windows) && windows.isTabFromNothing();
		if (!fromForm && !fromNothing) {
			return false;
		}
		final boolean backward = special != null && special.getShift();
		return backward ? focusPrevious() : focusNext();
	}

	/**
	 * Drop the focus: no widget has it, the keys go nowhere until one asks for it. Used when the
	 * widget that had it is removed.
	 */
	public void focusClear() {
		final Widget current = this.focusWidgetCurrent.get();
		if (current != null) {
			current.releaseFocus();
		}
		this.focusWidgetCurrent = new WeakReference<>(null);
		focusMoved();
	}

	/**
	 * Release the current focus (back on default if possible).
	 */
	public void focusRelease() {
		try {
			focusReleaseNow();
		} finally {
			focusMoved();
		}
	}

	private void focusReleaseNow() {
		final Widget focusWidgetDefault = this.focusWidgetDefault.get();
		Widget focusWidgetCurrent = this.focusWidgetCurrent.get();
		if (focusWidgetDefault == focusWidgetCurrent) {
			// nothink to do ...
			return;
		}
		if (focusWidgetCurrent != null) {
			LOGGER.debug("Rm focus on WidgetID={}", focusWidgetCurrent.getUid());
			focusWidgetCurrent.releaseFocus();
		}
		this.focusWidgetCurrent = this.focusWidgetDefault;
		focusWidgetCurrent = this.focusWidgetCurrent.get();
		if (focusWidgetCurrent != null) {
			LOGGER.debug("Set focus on WidgetID={}", focusWidgetCurrent.getUid());
			focusWidgetCurrent.setFocus();
		}
	}

	/**
	 * Set the default focus when none selected.
	 * @param newWidget Widget that might get the focus (when nothing else).
	 */
	public void focusSetDefault(final Widget newWidget) {
		try {
			focusSetDefaultNow(newWidget);
		} finally {
			focusMoved();
		}
	}

	private void focusSetDefaultNow(final Widget newWidget) {
		if ((newWidget != null) && (!newWidget.propertyCanFocus)) {
			LOGGER.trace("Widget can not have focus, id={}", newWidget.getUid());
			return;
		}
		Widget focusWidgetDefault = null;
		if (this.focusWidgetDefault != null) {
			focusWidgetDefault = this.focusWidgetDefault.get();
		}
		Widget focusWidgetCurrent = null;
		if (this.focusWidgetCurrent != null) {
			focusWidgetCurrent = this.focusWidgetCurrent.get();
		}
		if (focusWidgetDefault == focusWidgetCurrent) {
			if (focusWidgetCurrent != null) {
				LOGGER.debug("Rm focus on WidgetID={}", focusWidgetCurrent.getUid());
				focusWidgetCurrent.releaseFocus();
			}
			this.focusWidgetCurrent = new WeakReference<>(newWidget);
			if (newWidget != null) {
				LOGGER.debug("Set focus on WidgetID={}", newWidget.getUid());
				newWidget.setFocus();
			}
		}
		this.focusWidgetDefault = new WeakReference<>(newWidget);
	}

	/**
	 * Check if a redraw has been requested (set the local value back at false)
	 * @return true if something to be redraw
	 */
	public boolean isDrawingNeeded() {
		final boolean tmp = this.haveRedraw;
		this.haveRedraw = false;
		return tmp;
	}

	/**
	 * Get the list of all Widget that can be created.
	 * @return Separate with ',' string list.
	 */
	public String list() {
		//return this.creatorList.keySet().toString();
		return "";
	}

	/**
	 * Mark the display to redraw
	 */
	public void markDrawingIsNeeded() {
		if (this.haveRedraw) {
			return;
		}
		this.haveRedraw = true;
		if (this.funcRedrawNeeded != null) {
			this.funcRedrawNeeded.run();
		}
	}

	/**
	 * Set a callback when we need redraw the display (need by MacOs)
	 * @param func function to call
	 */
	public void setCallbackOnRedrawNeeded(final Runnable func) {
		this.funcRedrawNeeded = func;
	}

}
