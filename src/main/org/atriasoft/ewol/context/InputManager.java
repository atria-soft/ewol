/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.context;

import java.lang.ref.WeakReference;

import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.WidgetManager;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.Gale;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.context.GaleContext;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * internal structure
 */
class InputLimit {
	public int dpiOffset;
	public long separateTime; // in nanosecond System.nanoTime()
}

class InputManager {
	private static final Logger LOGGER = LoggerFactory.getLogger(InputManager.class);
	private static final long MILLI_TO_DURATION = 1000000;
	private static final long SECONDS_TO_DURATION = 1000000000;
	private static final int MAX_MANAGE_INPUT = 15;
	private final EwolContext context;
	private int dpi;
	private final InputLimit eventInputLimit = new InputLimit();
	private final InputProperty[] eventInputSaved = new InputProperty[InputManager.MAX_MANAGE_INPUT];
	private final InputLimit eventMouseLimit = new InputLimit();
	private final InputProperty[] eventMouseSaved = new InputProperty[InputManager.MAX_MANAGE_INPUT];

	// special grab pointer mode :
	private WeakReference<Widget> grabWidget = null; //!< widget that grab the current pointer.
	/** True from the request of gale's grab to the request of its release: gale is asked once per grab, never twice. */
	private boolean galeGrabAsked = false;
	// Event grab for drag operations — suppresses leave/enter events during drag.
	// Different from grabWidget which is for FPS-style cursor lock.
	private WeakReference<Widget> eventGrabWidget = null;
	private KeySpecial specialKey;
	// the last position of the mouse (null before its first move): a widget that does not receive the
	// mouse events (a popover over the widgets) polls it
	private volatile Vector2f lastMousePosition = null;

	public InputManager(final EwolContext context) {
		this.context = context;

		setDpi(200);
		LOGGER.info("Init (start)");
		for (int iii = 0; iii < InputManager.MAX_MANAGE_INPUT; iii++) {
			// remove the property of this input ...
			this.eventInputSaved[iii] = new InputProperty();
			this.eventMouseSaved[iii] = new InputProperty();
		}

		LOGGER.info("Init (end)");
	}

	/** The widget a press went to: null when nobody took it (no window, a widget now gone). */
	private static Widget widgetOf(final InputProperty property) {
		return property.currentWidgetEvent == null ? null : property.currentWidgetEvent.get();
	}

	public void abortElement(final InputProperty[] eventTable, final int idInput, final KeyType type) {
		if (eventTable == null) {
			return;
		}
		if (eventTable[idInput].isUsed) {
			localEventInput(type, widgetOf(eventTable[idInput]), eventTable[idInput].destinationInputId,
					KeyStatus.abort, eventTable[idInput].posEvent);
		}
	}

	private void calculateLimit() {
		this.eventInputLimit.separateTime = 300 * InputManager.MILLI_TO_DURATION;
		this.eventInputLimit.dpiOffset = this.dpi * 100;
		this.eventMouseLimit.separateTime = 300 * InputManager.MILLI_TO_DURATION;
		this.eventMouseLimit.dpiOffset = (int) (this.dpi * 0.1f);
	}

	public void cleanElement(final InputProperty[] eventMouseSaved2, final int idInput) {
		if (eventMouseSaved2 == null) {
			return;
		}
		//LOGGER.info("CleanElement[" + idInput + "] = @" + (long)eventTable);
		eventMouseSaved2[idInput].clear();
	}

	/**
	 * Lock the pointer for a widget: it gets every move (as gale gives them while the pointer is grabbed: a position
	 * {@code (-dx, +dy)}, whatever its sign) and every button, and gale hides the pointer. Gale is asked at once (its
	 * grab is applied by its loop a little later, see {@link #grabbed()}). A widget takes the grab from the one that
	 * holds it.
	 * @param widget The widget that lock the pointer events
	 */
	public void grabPointer(final Widget widget) {
		if (widget == null) {
			return;
		}
		this.grabWidget = new WeakReference<>(widget);
		if (!this.galeGrabAsked) {
			final GaleContext gale = Gale.getContext();
			if (gale != null) {
				this.galeGrabAsked = true;
				gale.grabPointerEvents(true, widget.getOrigin().add(widget.getSize().multiply(0.5f)));
			}
		}
	}

	/** @return true when ewol released the pointer and gale still serves it as grabbed (the release is queued) */
	private boolean isGaleGrabReleasing() {
		if (this.galeGrabAsked) {
			return false;
		}
		final GaleContext gale = Gale.getContext();
		return gale != null && gale.isGrabPointerEvents();
	}

	/** @return true from the request of gale's grab to the request of its release */
	public boolean isGaleGrabAsked() {
		return this.galeGrabAsked;
	}

	/**
	 * @param widget a widget
	 * @return true when the pointer is locked for this widget (asked, whether gale applied it yet or not)
	 */
	public boolean isGrabbedBy(final Widget widget) {
		return widget != null && grabRequested() == widget;
	}

	/** @return the widget the pointer is locked for (as asked, applied by gale or not), null when none */
	public Widget getGrabbedWidget() {
		return grabRequested();
	}

	/**
	 * The widget the pointer is locked for, as asked: null when none, or when it is gone (collected or destroyed).
	 * It changes nothing: {@link #releaseGoneGrab()} gives the lock of gale back in that case.
	 */
	private Widget grabRequested() {
		if (this.grabWidget == null) {
			return null;
		}
		final Widget widget = this.grabWidget.get();
		if (widget == null || widget.isDisposed()) {
			return null;
		}
		return widget;
	}

	/**
	 * Give the lock back, to gale too, when the widget that asked for it is gone (collected or destroyed). Called by
	 * the paths of the events, on the UI thread; the getters ({@link #isGrabbedBy}, {@link #getGrabbedWidget}) only read.
	 */
	private void releaseGoneGrab() {
		if (this.grabWidget != null && grabRequested() == null) {
			unGrabPointer();
		}
	}

	/**
	 * The widget the pointer events go to because the pointer is locked, null when it is not. The lock counts once gale
	 * applied it: gale takes the request from its queue, the moves of the free pointer that were queued before are
	 * still to come, as positions of the window, and must not reach the widget as the {@code (-dx, +dy)} of a locked
	 * pointer (the view would turn by a radian). The moves and the requests are served in turn by the same loop: those
	 * served before gale grabbed are positions (the widget hears none of them, see {@link #motion}), those served
	 * after are moves.
	 * <p>This does not close the gap: gale decides "free or grabbed" for each motion when the motion happens (on the
	 * event thread of the window), so one motion made after ewol posted the grab and before gale served it is still an absolute
	 * position, yet it is served once the grab applies and reaches the widget as an offset. A widget that reads the
	 * moves as deltas guards against that one stale position (see {@code Widget.grabCursor}). It also releases the
	 * lock of a widget that is gone ({@link #releaseGoneGrab()}), so it runs on the UI thread.
	 */
	private Widget grabbed() {
		releaseGoneGrab();
		final Widget widget = grabRequested();
		if (widget == null) {
			return null;
		}
		final GaleContext gale = Gale.getContext();
		return gale != null && gale.isGrabPointerEvents() ? widget : null;
	}

	/**
	 * Grab events for drag operations. While a widget has grabbed events,
	 * leave/enter events are suppressed for non-hover pointers (drag in progress).
	 * The cursor still moves freely (unlike grabPointer which locks the cursor).
	 * The grab is automatically released on mouse button UP.
	 * @param widget The widget that requests event grab during drag
	 */
	public void grabEvents(final Widget widget) {
		if (widget == null) {
			return;
		}
		LOGGER.debug("Event grab acquired by: {}", widget.getClass().getSimpleName());
		this.eventGrabWidget = new WeakReference<>(widget);
	}

	/**
	 * Release the event grab. Leave/enter events resume normal behavior.
	 */
	public void unGrabEvents() {
		if (this.eventGrabWidget != null) {
			final Widget widget = this.eventGrabWidget.get();
			LOGGER.debug("Event grab released from: {}",
					widget != null ? widget.getClass().getSimpleName() : "null");
		}
		this.eventGrabWidget = null;
	}

	/**
	 * generate the event on the destinated widget.
	 * @param type Type of the event that might be sended.
	 * @param destWidget Pointer on the requested widget that element might be sended
	 * @param idInput Id of the event (PC : [0..9] and touch : [1..9])
	 * @param typeEvent type of the eventg generated
	 * @param pos position of the event
	 * @return true if event has been greped
	 */
	public boolean localEventInput(
			final KeyType type,
			final Widget destWidget,
			final int idInput,
			final KeyStatus status,
			final Vector2f pos) {
		if (destWidget != null) {
			if (type == KeyType.mouse || type == KeyType.finger) {
				// create the system Event :
				// TODO : set the real ID ...
				final InputSystem tmpEventSystem = new InputSystem(type, status, idInput, pos, destWidget, 0,
						this.specialKey);
				// generate the event: a focus the widgets ask for meanwhile is the pointer's (no ring on a button)
				final WidgetManager manager = this.context.getWidgetManager();
				manager.beginPointerEvent();
				try {
					return WidgetInternals.systemEventInput(destWidget, tmpEventSystem);
				} finally {
					manager.endPointerEvent();
				}
			}
			return false;
		}
		return false;
	}

	/**
	 * convert the system event id in the correct EWOL id depending of the system management mode
	 *        This function find the next input id unused on the specifiic widget
	 *             == > on PC, the ID does not change (GUI is not the same)
	 * @param type Type of the kay event.
	 * @param destWidget Pointer of the widget destination
	 * @param realInputId system Id
	 * @return the ewol input id
	 */
	public int localGetDestinationId(final KeyType type, final Widget destWidget, final int realInputId) {
		if (type == KeyType.finger) {
			int lastMinimum = 0;
			for (int iii = 0; iii < InputManager.MAX_MANAGE_INPUT; iii++) {
				if (this.eventInputSaved[iii].isUsed) {
					final Widget tmpWidget = widgetOf(this.eventInputSaved[iii]);
					if (tmpWidget == destWidget) {
						if (iii != realInputId) {
							lastMinimum = FMath.max(lastMinimum, this.eventInputSaved[iii].destinationInputId);
						}
					}
				}
			}
			return lastMinimum + 1;
		}
		return realInputId;
	}

	/**
	 * @return the last position of the mouse, null before it moved
	 */
	public Vector2f getMousePosition() {
		return this.lastMousePosition;
	}

	/**
	 * Show the cursor of the widget the pointer acts on: the widget a button is held on (a drag keeps its cursor wherever
	 * the pointer goes), else the one that grabbed the events, else the one under the pointer; the deepest widget that
	 * gives a cursor, from it up to its parents, else the arrow. Called after each pointer event, and when a widget changes
	 * its cursor. Nothing happens while the pointer is grabbed (the window hides it).
	 */
	public void refreshCursor() {
		final Vector2f pos = this.lastMousePosition;
		if (pos == null || grabRequested() != null) {
			// a grabbed pointer is hidden by the window: its shape shows again at the release, and the next event refreshes it
			return;
		}
		final Window dragWindow = this.context.getWindow();
		if (dragWindow != null && dragWindow.getDragManager().isDragging()) {
			// a drag and drop shows its own cursor (the closed hand, or the not-allowed sign)
			return;
		}
		Widget target = null;
		for (int iii = 1; iii < InputManager.MAX_MANAGE_INPUT && target == null; iii++) {
			final InputProperty pressed = this.eventMouseSaved[iii];
			if (pressed.isDown && pressed.currentWidgetEvent != null) {
				target = widgetOf(pressed);
			}
		}
		if (target == null && this.eventGrabWidget != null) {
			target = this.eventGrabWidget.get();
		}
		if (target == null) {
			final Window window = this.context.getWindow();
			if (window != null) {
				target = WidgetInternals.getWidgetAtPos(window, pos);
			}
		}
		final Cursor shape = target == null ? Cursor.arrow : WidgetInternals.cursorAt(target, pos);
		if (shape != this.context.getCursor()) {
			this.context.setCursor(shape);
		}
	}

	// note if id<0  == > the it was finger event ...
	public void motion(final KeyType type, final int pointerID, final Vector2f pos) {
		if (type == KeyType.mouse && pointerID == 0 && isGaleGrabReleasing()) {
			// ewol gave the pointer back and gale did not serve it yet: it still sends (-dx, +dy) offsets, that are no
			// position to hit-test (a widget near the origin would see one frame of enter and leave)
			return;
		}
		if (type == KeyType.mouse) {
			// a drag moves with the pressed button's id: the cursor follows it too
			this.lastMousePosition = pos;
		}
		//LOGGER.debug("motion event : " + type + " " + pointerID + " " + pos);
		if (InputManager.MAX_MANAGE_INPUT <= pointerID) {
			// reject pointer  == > out of IDs...
			return;
		}
		InputProperty[] eventTable = null;
		if (type == KeyType.mouse) {
			eventTable = this.eventMouseSaved;
		} else if (type == KeyType.finger) {
			eventTable = this.eventInputSaved;
		} else {
			LOGGER.error("Unknown type of event");
			return;
		}
		if (pointerID > InputManager.MAX_MANAGE_INPUT || pointerID < 0) {
			// not manage input
			return;
		}
		final Window tmpWindows = this.context.getWindow();
		// special case for the mouse event 0 that represent the hover event of the system :
		if (type == KeyType.mouse && pointerID == 0) {
			// this event is all time on the good widget ... and manage the enter and leave ...
			// NOTE : the "layer widget" force us to get the widget at the specific position all the time :
			// the widget that holds the pointer gets all the events ...
			Widget tmpWidget = grabbed();
			if (tmpWidget == null && tmpWindows != null) {
				tmpWidget = WidgetInternals.getWidgetAtPos(tmpWindows, pos);
				if (tmpWidget != null && tmpWidget == grabRequested()) {
					// the pointer is asked for this widget and gale has not applied it yet: this is a position of the
					// free pointer, queued before, that the widget would read as the offset of a grabbed one
					return;
				}
			}
			if (eventTable[pointerID].currentWidgetEvent != null
					&& tmpWidget != widgetOf(eventTable[pointerID])
					|| (eventTable[pointerID].isInside && (eventTable[pointerID].origin.x() > pos.x()
							|| eventTable[pointerID].origin.y() > pos.y()
							|| (eventTable[pointerID].origin.x() + eventTable[pointerID].size.x()) < pos.x()
							|| (eventTable[pointerID].origin.y() + eventTable[pointerID].size.y()) < pos.y()))) {
				eventTable[pointerID].isInside = false;
				//LOGGER.debug("GUI : Input ID=" + pointerID + " == >" + eventTable[pointerID].destinationInputId + " [LEAVE] " + pos);
				eventTable[pointerID].posEvent = pos;
				localEventInput(type, widgetOf(eventTable[pointerID]),
						eventTable[pointerID].destinationInputId, KeyStatus.leave, pos);
			}
			if (!eventTable[pointerID].isInside) {
				// set the element inside ...
				eventTable[pointerID].isInside = true;
				// get destination widget :
				eventTable[pointerID].currentWidgetEvent = new WeakReference<>(tmpWidget);
				if (tmpWidget == null) {
					eventTable[pointerID].isInside = false;
				} else {
					eventTable[pointerID].origin = tmpWidget.getOrigin();
					eventTable[pointerID].size = tmpWidget.getSize();
				}
				eventTable[pointerID].destinationInputId = 0;
				//LOGGER.debug("GUI : Input ID=" + pointerID + " == >" + eventTable[pointerID].destinationInputId + " [ENTER] " + pos);
				eventTable[pointerID].posEvent = pos;
				localEventInput(type, tmpWidget, eventTable[pointerID].destinationInputId, KeyStatus.enter, pos);
			}
			//LOGGER.debug("GUI : Input ID=" + pointerID + " == >" + eventTable[pointerID].destinationInputId + " [MOVE]  " + pos);
			eventTable[pointerID].posEvent = pos;
			// the widgets hovered follow the widget the move reaches (an overlay passes it on to its own widgets)
			final WidgetManager manager = this.context.getWidgetManager();
			manager.hoverMotionStart(pos);
			try {
				localEventInput(type, tmpWidget, eventTable[pointerID].destinationInputId, KeyStatus.move, pos);
			} finally {
				manager.hoverMotionEnd();
			}
		} else if (eventTable[pointerID].isUsed) {
			// Reset multi-click counter if the pointer moved significantly from the initial down position.
			// This prevents multi-click accumulation when dragging between widgets.
			final InputLimit localLimit = (type == KeyType.mouse) ? this.eventMouseLimit : this.eventInputLimit;
			if (eventTable[pointerID].nbClickEvent > 0
					&& (FMath.abs(eventTable[pointerID].downStart.x() - pos.x()) >= localLimit.dpiOffset
						|| FMath.abs(eventTable[pointerID].downStart.y() - pos.y()) >= localLimit.dpiOffset)) {
				eventTable[pointerID].nbClickEvent = 0;
			}

			// Check if event grab is active for this widget (suppress leave/enter during drag)
			final Widget eventGrab = this.eventGrabWidget != null ? this.eventGrabWidget.get() : null;
			final Widget currentWidget = widgetOf(eventTable[pointerID]);
			final boolean isGrabbed = (eventGrab != null && eventGrab == currentWidget);

			if (!isGrabbed) {
				// Normal behavior: fire leave/enter based on bounds
				if (eventTable[pointerID].isInside) {
					if (eventTable[pointerID].origin.x() > pos.x() || eventTable[pointerID].origin.y() > pos.y()
							|| (eventTable[pointerID].origin.x() + eventTable[pointerID].size.x()) < pos.x()
							|| (eventTable[pointerID].origin.y() + eventTable[pointerID].size.y()) < pos.y()) {
						eventTable[pointerID].isInside = false;
						//LOGGER.debug("GUI : Input ID=" + pointerID + " == >" + eventTable[pointerID].destinationInputId + " [LEAVE] " + pos);
						eventTable[pointerID].posEvent = pos;
						localEventInput(type, currentWidget,
								eventTable[pointerID].destinationInputId, KeyStatus.leave, pos);
					}
				} else if ((eventTable[pointerID].origin.x() <= pos.x()
						&& (eventTable[pointerID].origin.x() + eventTable[pointerID].size.x()) >= pos.x())
						&& (eventTable[pointerID].origin.y() <= pos.y()
								&& (eventTable[pointerID].origin.y() + eventTable[pointerID].size.y()) >= pos.y())) {
					eventTable[pointerID].isInside = true;
					//LOGGER.debug("GUI : Input ID=" + pointerID + " == >" + eventTable[pointerID].destinationInputId + " [ENTER] " + pos);
					eventTable[pointerID].posEvent = pos;
					localEventInput(type, currentWidget,
							eventTable[pointerID].destinationInputId, KeyStatus.enter, pos);
				}
			}
			// Move events are always sent regardless of grab state
			//LOGGER.debug("GUI : Input ID=" + pointerID + " == >" + eventTable[pointerID].destinationInputId + " [MOVE]  " + pos);
			eventTable[pointerID].posEvent = pos;
			localEventInput(type, currentWidget,
					eventTable[pointerID].destinationInputId, KeyStatus.move, pos);
			if (type == KeyType.mouse) {
				// a button held: hover still follows the pointer (as CSS :hover), the move went to the widget pressed
				Widget under = grabbed();
				if (under == null && tmpWindows != null) {
					under = WidgetInternals.getWidgetAtPos(tmpWindows, pos);
				}
				this.context.getWidgetManager().hoverPressedMove(currentWidget, under, pos);
			}
		}
	}

	/**
	 * The mouse presses end without a click: a drag and drop takes the pointer (the widget pressed gets
	 * {@link KeyStatus#abort}), and nothing is hovered until the drag ends.
	 */
	public void abortMousePresses() {
		unGrabEvents();
		for (int iii = 0; iii < InputManager.MAX_MANAGE_INPUT; iii++) {
			abortElement(this.eventMouseSaved, iii, KeyType.mouse);
			cleanElement(this.eventMouseSaved, iii);
		}
		this.context.getWidgetManager().hoverClear();
	}

	/**
	 * a new layer on the windows is set  == > might remove all the property of the current element ...
	 */
	public void newLayerSet() {
		unGrabEvents();
		for (int iii = 0; iii < InputManager.MAX_MANAGE_INPUT; iii++) {
			// remove the property of this input ...
			abortElement(this.eventInputSaved, iii, KeyType.finger);
			cleanElement(this.eventInputSaved, iii);
			abortElement(this.eventMouseSaved, iii, KeyType.mouse);
			cleanElement(this.eventMouseSaved, iii);
		}
		// the hover pointer is forgotten too: what it was over is not hovered until it moves again
		this.context.getWidgetManager().hoverClear();
	}

	public void setDpi(final int newDPI) {
		this.dpi = newDPI;
		// recalculate the DPI system ...
		calculateLimit();
	}

	public void setLastKeyboardSpecial(final KeySpecial specialKey) {
		this.specialKey = specialKey;
	}

	public void state(final KeyType type, final int pointerID, final boolean isDown, final Vector2f pos) {
		if (pointerID >= InputManager.MAX_MANAGE_INPUT) {
			// reject pointer  == > out of IDs...
			return;
		}
		//LOGGER.debug("event pointerId=" + pointerID);
		if (type == KeyType.mouse && pos != null) {
			this.lastMousePosition = pos;
		}
		// convert position in open-GL coordonates ...
		InputProperty[] eventTable = null;
		InputLimit localLimit;
		if (type == KeyType.mouse) {
			eventTable = this.eventMouseSaved;
			localLimit = this.eventMouseLimit;
		} else if (type == KeyType.finger) {
			eventTable = this.eventInputSaved;
			localLimit = this.eventInputLimit;
		} else {
			LOGGER.error("Unknown type of event");
			return;
		}
		if (pointerID > InputManager.MAX_MANAGE_INPUT || pointerID <= 0) {
			// not manage input
			return;
		}
		// get the current time ...
		final long currentTime = System.nanoTime();
		final Window tmpWindows = this.context.getWindow();

		eventTable[pointerID].isDown = isDown;
		if (isDown && tmpWindows != null && pos != null && grabRequested() == null && pointerID != 4 && pointerID != 5) {
			// the window hears the press wherever it lands, before the widget under it does (no event eaten); a grabbed
			// pointer has no position in the window; a step of the wheel (inputs 4 and 5) is no press of a button
			WidgetInternals.pressed(tmpWindows, pos);
		}
		if (isDown) {
			if (eventTable[pointerID].isUsed) {
				// we have an event previously ... check delay between click and offset position
				if (currentTime - eventTable[pointerID].lastTimeEvent > localLimit.separateTime) {
					cleanElement(eventTable, pointerID);
				} else if (FMath.abs(eventTable[pointerID].downStart.x() - pos.x()) >= localLimit.dpiOffset
						|| FMath.abs(eventTable[pointerID].downStart.y() - pos.y()) >= localLimit.dpiOffset) {
					cleanElement(eventTable, pointerID);
				}
			}
			if (eventTable[pointerID].isUsed) {
				// save start time
				eventTable[pointerID].lastTimeEvent = currentTime;
				// generate DOWN Event
				//LOGGER.debug("GUI : Input ID=" + pointerID + " == >" + eventTable[pointerID].destinationInputId + " [DOWN]   " + pos);
				eventTable[pointerID].posEvent = pos;
				localEventInput(type, widgetOf(eventTable[pointerID]),
						eventTable[pointerID].destinationInputId, KeyStatus.down, pos);
			} else {
				// Mark it used :
				eventTable[pointerID].isUsed = true;
				// Save current position :
				eventTable[pointerID].downStart = pos;
				// save start time
				eventTable[pointerID].lastTimeEvent = currentTime;
				// set the element inside ...
				eventTable[pointerID].isInside = true;
				Widget tmpWidget = grabbed();
				LOGGER.trace("InputManager: DOWN event grabWidget={}", tmpWidget != null ? tmpWidget.getClass().getSimpleName() : "null");
				// get destination widget :
				if (tmpWindows != null) {
					if (tmpWidget != null && type == KeyType.mouse) {
						LOGGER.trace("InputManager: using grabWidget for mouse");
						eventTable[pointerID].currentWidgetEvent = new WeakReference<>(tmpWidget);
					} else {
						tmpWidget = WidgetInternals.getWidgetAtPos(tmpWindows, pos);
						LOGGER.trace("InputManager: getWidgetAtPos returned: {}", tmpWidget != null ? tmpWidget.getClass().getSimpleName() : "null");
						eventTable[pointerID].currentWidgetEvent = new WeakReference<>(tmpWidget);
						/*
						if (tmpWidget != null) {
							LOGGER.debug("Get widget at pos=" + pos + " type: " + tmpWidget.getObjectType());
						} else {
							LOGGER.debug("Get widget at pos=" + pos + " NO WIDGET");
						}
						*/
					}
				} else {
					eventTable[pointerID].currentWidgetEvent = null;
				}
				// no window (or no widget kept): the press goes to nobody
				tmpWidget = widgetOf(eventTable[pointerID]);
				if (tmpWidget != null) {
					eventTable[pointerID].origin = tmpWidget.getOrigin();
					eventTable[pointerID].size = tmpWidget.getSize();
					eventTable[pointerID].destinationInputId = localGetDestinationId(type, tmpWidget, pointerID);
				} else {
					eventTable[pointerID].destinationInputId = -1;
				}
				// generate DOWN Event
				//LOGGER.debug("GUI : Input ID=" + pointerID + " == >" + eventTable[pointerID].destinationInputId + " [DOWN]   " + pos);
				eventTable[pointerID].posEvent = pos;
				localEventInput(type, tmpWidget, eventTable[pointerID].destinationInputId, KeyStatus.down, pos);
			}
		} else {
			//LOGGER.debug("GUI : Input ID=" + pointerID + " == >" + eventTable[pointerID].destinationInputId + " [UP]     " + pos);
			// the widget of the press, null when it is gone or when nobody took the press (no window)
			final Widget tmpWidget = widgetOf(eventTable[pointerID]);
			if (!eventTable[pointerID].isUsed) {
				// bad case ... ???
				LOGGER.debug("Up event without previous down ... ");
				// Mark it un-used :
				eventTable[pointerID].isUsed = false;
				// revove the widget ...
				eventTable[pointerID].currentWidgetEvent = null;
			} else if (tmpWidget == null) {
				// The widget has been removed:
				//LOGGER.debug("    Object Removed ...");
				// Mark it un-used :
				eventTable[pointerID].isUsed = false;
				// revove the widget ...
				eventTable[pointerID].currentWidgetEvent = null;
			} else {
				// generate UP Event
				//LOGGER.debug("GUI : Input ID=" + pointerID + " == >" + eventTable[pointerID].destinationInputId + " [UP]     " + pos);
				eventTable[pointerID].posEvent = pos;
				// send up event after the single event to prevent multiple widget getting elements
				localEventInput(type, tmpWidget, pointerID, KeyStatus.up, pos);
				// generate event (single)
				if (FMath.abs(eventTable[pointerID].downStart.x() - pos.x()) < localLimit.dpiOffset
						&& FMath.abs(eventTable[pointerID].downStart.y() - pos.y()) < localLimit.dpiOffset) {
					// Save current position :
					eventTable[pointerID].downStart = pos;
					// save start time
					eventTable[pointerID].lastTimeEvent = currentTime;
					int nbClickMax = 0;
					nbClickMax = tmpWidget.getMaxClickCount();
					if (nbClickMax > 5) {
						nbClickMax = 5;
					}
					// in grab mode the single to quinte event are not generated ....
					if ((grabbed() == null || type != KeyType.mouse)
							&& eventTable[pointerID].nbClickEvent < nbClickMax) {
						// generate event SINGLE :
						eventTable[pointerID].nbClickEvent++;
						//LOGGER.debug("GUI : Input ID=" + pointerID + " == >" + eventTable[pointerID].destinationInputId + " [" + eventTable[pointerID].nbClickEvent + "] " + pos);
						eventTable[pointerID].posEvent = pos;
						localEventInput(type, tmpWidget, eventTable[pointerID].destinationInputId,
								KeyStatus.pressCount(eventTable[pointerID].nbClickEvent), pos);
						if (eventTable[pointerID].nbClickEvent >= nbClickMax) {
							eventTable[pointerID].nbClickEvent = 0;
						}
					} else {
						eventTable[pointerID].nbClickEvent = 0;
					}
				}
				// send up event after the single event to prevent multiple widget getting elements
				localEventInput(type, tmpWidget, pointerID, KeyStatus.upAfter, pos);
				// Auto-release event grab on mouse button UP
				if (type == KeyType.mouse && this.eventGrabWidget != null) {
					final Widget grabbed = this.eventGrabWidget.get();
					if (grabbed == null || grabbed == tmpWidget) {
						unGrabEvents();
					}
				}
				// specific for tuch event
				if (type == KeyType.finger) {
					cleanElement(eventTable, pointerID);
				}
			}
		}
	}

	/**
	 * This is to transfer the event from one widget to another one
	 * @param source the widget where the event came from
	 * @param destination the widget where the event mitgh be generated now
	 */
	public void transferEvent(final Widget source, final Widget destination) {
		if (source == null || destination == null) {
			// prevent errors ...
			return;
		}
		for (int iii = 0; iii < InputManager.MAX_MANAGE_INPUT; iii++) {
			Widget tmpWidget = widgetOf(this.eventInputSaved[iii]);
			if (tmpWidget == source) {
				// inform the widget that it does not receive the event now
				//LOGGER.debug("GUI : Input ID=" + iii + " == >" + this.eventInputSaved[iii].destinationInputId + " [EVENTINPUTTYPEABORT] " + this.eventInputSaved[iii].posEvent);
				localEventInput(KeyType.finger, tmpWidget, this.eventInputSaved[iii].destinationInputId,
						KeyStatus.abort, this.eventInputSaved[iii].posEvent);
				// set the new widget ...
				this.eventInputSaved[iii].currentWidgetEvent = new WeakReference<>(destination);
				// inform the widget that he receive the event property now...
				//LOGGER.debug("GUI : Input ID=" + iii + " == >" + this.eventInputSaved[iii].destinationInputId + " [TRANSFER] " + this.eventInputSaved[iii].posEvent);
				localEventInput(KeyType.finger, destination, this.eventInputSaved[iii].destinationInputId,
						KeyStatus.transfer, this.eventInputSaved[iii].posEvent);
			}
			tmpWidget = widgetOf(this.eventMouseSaved[iii]);
			if (tmpWidget == source) {
				// inform the widget that it does not receive the event now
				//LOGGER.debug("GUI : Input ID=" + iii + " == >" + this.eventMouseSaved[iii].destinationInputId + " [EVENTINPUTTYPEABORT] " + this.eventMouseSaved[iii].posEvent);
				localEventInput(KeyType.mouse, tmpWidget, this.eventMouseSaved[iii].destinationInputId, KeyStatus.abort,
						this.eventMouseSaved[iii].posEvent);
				// set the new widget ...
				this.eventMouseSaved[iii].currentWidgetEvent = new WeakReference<>(destination);
				// inform the widget that he receive the event property now...
				//LOGGER.debug("GUI : Input ID=" + iii + " == >" + this.eventMouseSaved[iii].destinationInputId + " [TRANSFER] " + this.eventMouseSaved[iii].posEvent);
				localEventInput(KeyType.mouse, destination, this.eventMouseSaved[iii].destinationInputId,
						KeyStatus.transfer, this.eventMouseSaved[iii].posEvent);
			}
		}
	}

	/**
	 * Give the pointer back, to gale too: the moves are positions again, and the pointer shows. The lock is released the
	 * same way whoever asked: the widget, or ewol when it leaves the tree, loses its focus or the window changes.
	 */
	public void unGrabPointer() {
		this.grabWidget = null;
		if (this.galeGrabAsked) {
			this.galeGrabAsked = false;
			final GaleContext gale = Gale.getContext();
			if (gale != null) {
				gale.grabPointerEvents(false, Vector2f.ZERO);
			}
		}
		refreshCursor();
	}

}

/**
 * internal structure
 */
class InputProperty {
	public WeakReference<Widget> currentWidgetEvent;
	public int destinationInputId = 0;
	public Vector2f downStart = Vector2f.ZERO;
	public boolean isDown = false;
	public boolean isInside = false;
	public boolean isUsed = false;
	public long lastTimeEvent = 0; // in ns
	public int nbClickEvent = 0; // 0 .. 1 .. 2 .. 3
	public Vector2f origin = Vector2f.ZERO;
	public Vector2f posEvent = Vector2f.ZERO;
	public Vector2f size = Vector2f.MAX_VALUE;

	public void clear() {
		this.isUsed = false;
		this.destinationInputId = 0;
		this.lastTimeEvent = System.nanoTime();
		this.currentWidgetEvent = null;
		this.origin = Vector2f.ZERO;
		this.size = Vector2f.MAX_VALUE;
		this.downStart = Vector2f.ZERO;
		this.isDown = false;
		this.isInside = false;
		this.nbClickEvent = 0;
		this.posEvent = Vector2f.ZERO;

	}
}
