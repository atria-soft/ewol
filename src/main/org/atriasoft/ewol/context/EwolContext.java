/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.context;

import java.time.Clock;
import java.util.concurrent.atomic.AtomicBoolean;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.object.ObjectManager;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.DragManager;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.WidgetManager;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.Gale;
import org.atriasoft.gale.GaleApplication;
import org.atriasoft.gale.context.ClipboardList;
import org.atriasoft.gale.context.CommandLine;
import org.atriasoft.gale.context.DragStatus;
import org.atriasoft.gale.context.DropData;
import org.atriasoft.gale.context.GaleContext;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.atriasoft.gale.resource.ResourceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.atriasoft.ewol.internal.WidgetInternals;

// Here we herited from the gale application to be agnostic of the OW where we work ...
public class EwolContext extends GaleApplication {
	private static final Logger LOGGER = LoggerFactory.getLogger(EwolContext.class);
	
	/**
	 * From everywhere in the program, we can get the context inteface.
	 * @return current reference on the instance.
	 */
	public static EwolContext getContext() {
		final GaleContext galeContext = Gale.getContext();
		if (galeContext == null) {
			// before Ewol.run(...) (or a test context): no context yet
			return null;
		}
		final GaleApplication appl = galeContext.getApplication();
		if (appl instanceof final EwolContext elem) {
			return elem;
		}
		return null;
	}
	
	private EwolApplication application; // !< Application handle
	
	private final InputManager input;
	
	private final ObjectManager objectManager; // !< Object Manager main instance
	
	private final WidgetManager widgetManager = new WidgetManager(); // !< global widget manager
	
	private Window windowsCurrent = null; // !< current displayed windows
	/** The key whose press ran a shortcut of the window (a menu item), until its release; null for none. */
	private KeyKeyboard windowShortCutType = null;
	private Character windowShortCutValue = null;
	
	/**
	 * @param application The application run in this context.
	 * @throws IllegalArgumentException if {@code application} is null.
	 */
	public EwolContext(final EwolApplication application) {
		if (application == null) {
			throw new IllegalArgumentException("Cannot start an ewol context without application");
		}
		this.application = application;
		this.objectManager = new ObjectManager(this);
		this.input = new InputManager(this);
		// Weak on the context: the static signal does not keep a context alive; onDestroy disconnects it.
		this.themeSubscription = ThemeManager.onChange(this,
				(final EwolContext self, final Theme theme) -> self.onThemeChanged(theme));
		// new texts (a language, a path): the labels translate their _T{key} markers again at the next layout (their
		// size changes)
		this.languageSubscription = ETranslate.onTextsChange(this,
				(final EwolContext self, final String language) -> self.onTextsChanged(language));
	}

	/** The theme listener, alive as long as the context (removed by {@link #onDestroy}). */
	private final Subscription themeSubscription;
	/** The texts listener, alive as long as the context (removed by {@link #onDestroy}). */
	private final Subscription languageSubscription;
	/** A theme change not laid out yet: set on any thread, cleared by {@link #forceRedrawAll()}. */
	private final AtomicBoolean themeChanged = new AtomicBoolean(false);
	/** A layout of the whole window was asked and not done yet: set on any thread, cleared by {@link #forceRedrawAll()}. */
	private final AtomicBoolean wholeLayoutAsked = new AtomicBoolean(false);

	/**
	 * The theme changed ({@link ThemeManager#onChange}), maybe on any
	 * thread: nothing of the widget tree is touched here. A new layout is posted
	 * to gale ({@code requestLayout}), which runs it serialized with the
	 * drawing (under its event lock): {@link #forceRedrawAll()} marks the
	 * window to be drawn again and lays it out with the new sizes (padding,
	 * borders). Each widget takes its new style when it is drawn (see
	 * {@code Widget.consumeRedraw()}).
	 * @param theme the new theme
	 */
	protected void onThemeChanged(final Theme theme) {
		requestFullRelayout();
	}

	/**
	 * The texts changed ({@link ETranslate#onTextsChange}: a language, a path of translations): as for a theme, the
	 * whole window is laid out and drawn again, and each label translates its {@code _T{key}} markers anew when it is
	 * measured.
	 * @param language the language of the texts
	 */
	protected void onTextsChanged(final String language) {
		requestFullRelayout();
	}

	/**
	 * Post a layout of the whole window to gale, from any thread: nothing of the widget tree is touched here,
	 * {@link #forceRedrawAll()} does it under gale's event lock.
	 */
	private void requestFullRelayout() {
		this.themeChanged.set(true);
		this.wholeLayoutAsked.set(true);
		final GaleContext context = Gale.getContext();
		if (context != null) {
			context.requestUpdateSize();
		}
	}

	/**
	 * Redraw all the windows
	 */
	public void forceRedrawAll() {
		LOGGER.trace("force redraw on windows: {}", this.windowsCurrent);
		if (this.windowsCurrent == null) {
			return;
		}
		this.wholeLayoutAsked.set(false);
		if (this.themeChanged.getAndSet(false)) {
			WidgetInternals.lookChanged();
			this.windowsCurrent.requestRedrawTree();
		}
		final Vector2f size = getSize();
		WidgetInternals.setSize(this.windowsCurrent, size.clipInteger());
		WidgetInternals.layoutWhole(this.windowsCurrent);
		/// Gale.getContext().aaaaaaaaaaaaaa();
	}
	
	public void forceRedrawAllAsync() {
		LOGGER.trace("force redraw ALL (ASYNC):");
		this.wholeLayoutAsked.set(true);
		GaleContext.getContext().requestUpdateSize();
	}
	
	public EwolApplication getApplication() {
		return this.application;
	}
	
	public CommandLine getCmd() {
		return Gale.getContext().getCmd();
	}
	
	public ObjectManager getObjectManager() {
		return this.objectManager;
	}
	
	public ResourceManager getResourcesManager() {
		return Gale.getContext().getResourcesManager();
	}
	
	public WidgetManager getWidgetManager() {
		return this.widgetManager;
	}

	/**
	 * @return the widget that has the focus (the keys go to it), null when none
	 */
	public Widget getFocusedWidget() {
		return this.widgetManager.focusGet();
	}

	/**
	 * get the current windows that is displayed
	 * @return the current handle on the windows (can be null)
	 */
	public Window getWindow() {
		return this.windowsCurrent;
	}
	
	/**
	 * The last position of the mouse, for the widgets that do not receive its events (a popover
	 * above the widgets, that has to close when the mouse leaves it).
	 * @return the position in window coordinates, null before the mouse moved
	 */
	public Vector2f getMousePosition() {
		return this.input.getMousePosition();
	}
	
	/**
	 * This fonction lock the pointer properties to move in relative instead
	 *        of absolute
	 * @param widget The widget that lock the pointer events
	 */
	public void inputEventGrabPointer(final Widget widget) {
		this.input.grabPointer(widget);
	}
	
	/**
	 * @param widget a widget
	 * @return true when the pointer is grabbed for this widget
	 */
	public boolean inputEventIsGrabbedBy(final Widget widget) {
		return this.input.isGrabbedBy(widget);
	}

	/**
	 * @return true from the request of gale's pointer grab to the request of its release (gale applies it a frame
	 *         later; {@code HeadlessUi} reads it to stand for gale)
	 */
	public boolean inputEventIsGaleGrabAsked() {
		return this.input.isGaleGrabAsked();
	}

	/**
	 * @return the widget the pointer is grabbed for, null when none
	 */
	public Widget inputEventGetGrabbedWidget() {
		return this.input.getGrabbedWidget();
	}

	/**
	 * This is to transfer the event from one widget to another one
	 * @param source      the widget where the event came from
	 * @param destination the widget where the event mitgh be generated now
	 */
	public void transferInput(final Widget source, final Widget destination) {
		this.input.transferEvent(source, destination);
	}
	
	/**
	 * This fonction un-lock the pointer properties to move in relative
	 *        instead of absolute
	 */
	public void inputEventUnGrabPointer() {
		this.input.unGrabPointer();
	}

	/**
	 * Grab events for drag operations. While grabbed, leave/enter events
	 * are suppressed for the grabbing widget during active drag.
	 * @param widget The widget requesting the event grab
	 */
	public void inputEventGrabEvents(final Widget widget) {
		this.input.grabEvents(widget);
	}

	/**
	 * Release the event grab.
	 */
	public void inputEventUnGrabEvents() {
		this.input.unGrabEvents();
	}
	
	@Override
	public void onClipboardEvent(final ClipboardList clipboardId) {
		final Widget tmpWidget = this.widgetManager.focusGet();
		if (tmpWidget != null) {
			WidgetInternals.onEventClipboard(tmpWidget, clipboardId);
		}
	}
	
	@Override
	public void onCreate(final GaleContext context) {
		LOGGER.trace(" == > Ewol system create (BEGIN)");
		// the translations of ewol are known by ETranslate; the language is the application's, the property's or the machine's
		ETranslate.autoDetectLanguage();
		// parse for help:
		for (int iii = 0; iii < context.getCmd().size(); ++iii) {
			if (context.getCmd().get(iii).equals("-h") || context.getCmd().get(iii).equals("--help")) {
				LOGGER.info("ewol - help : ");
				LOGGER.info("    xxxxxxxxxxxxx [options]");
				LOGGER.info("        -h/--help:    Display this help");
				LOGGER.info("    example:");
				LOGGER.info("        xxxxxxxxxxxxx --help");
				// this is a global help system does not remove it
				continue;
			}
			//context.getCmd().remove(iii);
			//--iii;
		}
		
		// LOGGER.info("EWOL v:" + ewol::getVersion());
		// force a recalculation
		/*
		 * requestLayout(){ Context context = gale::getContext();
		 * context.requestLayout(); } #if
		 * defined(EWOLANDROIDORIENTATIONLANDSCAPE)
		 * forceOrientation(ewol::screenLandscape); #elif
		 * defined(EWOLANDROIDORIENTATIONPORTRAIT)
		 * forceOrientation(ewol::screenPortrait); #else
		 * forceOrientation(ewol::screenAuto); #endif
		 */
		// the loop runs on this thread from now on: the UI thread (Ewol.runLater, the check of debug)
		UiLoop.bindUiThread(Thread.currentThread());
		final EwolApplication appl = this.application;
		if (appl == null) {
			LOGGER.error(" == > Create without application");
			return;
		}
		appl.onCreate(this);
		LOGGER.trace(" == > Ewol system create (END)");
	}
	
	@Override
	public void onDestroy(final GaleContext context) {
		LOGGER.trace(" == > Ewol system destroy (BEGIN)");
		// The theme signal is static: a destroyed context must not receive it any more.
		this.themeSubscription.unsubscribe();
		this.languageSubscription.unsubscribe();
		// no UI thread any more; the tasks and timers left would run for an interface that is gone
		UiLoop.unbindUiThread();
		// Remove current windows
		if (this.windowsCurrent != null) {
			this.windowsCurrent.releaseBackdrop();
			WidgetInternals.windowReplaced();
		}
		this.windowsCurrent = null;
		// clean all widget and sub widget with their resources:
		this.objectManager.cleanInternalRemoved();
		final EwolApplication appl = this.application;
		if (appl != null) {
			// call application to uninit
			appl.onDestroy(this);
			this.application = null;
		}
		// internal clean elements
		this.objectManager.cleanInternalRemoved();
		LOGGER.info("List of all widget of this context must be equal at 0 ==> otherwise some remove is missing");
		this.objectManager.displayListObject();
		// now All must be removed !!!
		this.objectManager.unInit();
		LOGGER.info(" == > Ewol system destroy (END)");
	}
	
	@Override
	public void onDraw(final GaleContext context) {
		//LOGGER.trace("EWOL DRAW");
		// clean internal data...
		this.objectManager.cleanInternalRemoved();
		// real draw...
		final Window window = this.windowsCurrent;
		if (window == null) {
			return;
		}
		WidgetInternals.sysDraw(window);
	}

	/**
	 * Whether a key may be a shortcut of the whole window (a menu item): held with Control, Alt or Meta (AltGr types a
	 * symbol: no shortcut), or F1 to F12. Another key stays with the widget that has the focus (a letter, Delete, the
	 * arrows of a text field); an open menu runs its items on every key of theirs.
	 */
	private static boolean isWindowShortCutKey(final KeySpecial special, final KeyKeyboard type) {
		switch (type) {
			case SHIFT_LEFT, SHIFT_RIGHT, CTRL_LEFT, CTRL_RIGHT, ALT_LEFT, ALT_RIGHT, META_LEFT, META_RIGHT, CAP_LOCK,
					NUM_LOCK:
				// a modifier pressed alone comes with its own flag set (Control with ctrl): never a shortcut
				return false;
			default:
				break;
		}
		if (isFunctionKey(type)) {
			return true;
		}
		return special != null && !special.getAltGr() && (special.getCtrl() || special.getAlt() || special.getMeta());
	}

	/**
	 * Whether the widget that has the focus uses a key to edit a text (a character, Delete, the arrows of a field, the
	 * Ctrl+A of a field): the shortcuts of the window then leave the press of it alone. The function keys are shortcuts
	 * whatever has the focus; a key held with Control, Alt or Meta is one unless the widget claims it (a field claims
	 * Ctrl+A alone). The only place of this rule.
	 */
	private static boolean isTextKey(final Widget focused, final KeySpecial special, final Character value,
			final KeyKeyboard type) {
		return focused != null && !isFunctionKey(type) && WidgetInternals.editsTextWith(focused, special, value, type);
	}

	/**
	 * Whether the auto-repeat of a held key reaches the widget that has the focus (gale: one down, the repeats, one up;
	 * a repeat is never a release). Editing and moving repeat, acting does not: a widget that asked for every repeat
	 * ({@link Widget#getKeyboardRepeat()}: a game view), a key the widget edits a text with (Backspace, a letter, the
	 * arrows of a field), or a key that moves (the arrows, Page Up, Page Down, Tab). Any other key acts once per real
	 * press: Space or Enter on a button, the toggle of a check box, Escape.
	 */
	private static boolean takesRepeat(final Widget focused, final KeySpecial special, final Character value,
			final KeyKeyboard type) {
		return focused.getKeyboardRepeat() || isTextKey(focused, special, value, type) || isMoveKey(value, type);
	}

	/** The keys that move: the arrows, Page Up, Page Down, and Tab (it moves the focus). */
	private static boolean isMoveKey(final Character value, final KeyKeyboard type) {
		return switch (type) {
			case LEFT, RIGHT, UP, DOWN, PAGE_UP, PAGE_DOWN -> true;
			case CHARACTER -> value != null && value == '\t';
			default -> false;
		};
	}

	/** F1 to F12. */
	private static boolean isFunctionKey(final KeyKeyboard type) {
		return type.ordinal() >= KeyKeyboard.F1.ordinal() && type.ordinal() <= KeyKeyboard.F12.ordinal();
	}

	/** Whether a key is the one whose press ran a shortcut of the window (the same key, whatever the case). */
	private boolean isWindowShortCutHeld(final KeyKeyboard type, final Character value) {
		if (type != this.windowShortCutType) {
			return false;
		}
		if (type != KeyKeyboard.CHARACTER) {
			return true;
		}
		return value != null && this.windowShortCutValue != null
				&& Character.toLowerCase(value) == Character.toLowerCase(this.windowShortCutValue);
	}

	/**
	 * Offer the press of a key nobody used to the shortcuts of the whole window (the items of a menu bar): the widget
	 * that has the focus had the first say, with its own shortcuts and its keys. A held key runs an item once: its
	 * repeats and its release are then taken by the context.
	 * @return true if a widget of the window used it
	 */
	private boolean offerWindowShortCut(
			final KeySpecial special,
			final Character value,
			final KeyKeyboard type,
			final boolean isDown,
			final boolean repeat) {
		if (!isDown || repeat || !isWindowShortCutKey(special, type)
				|| !WidgetInternals.systemEventWindowShortCut(this.windowsCurrent, special, value, type, true)) {
			return false;
		}
		this.windowShortCutType = type;
		this.windowShortCutValue = value;
		return true;
	}

	@Override
	public void onKeyboard(
			final KeySpecial special,
			final KeyKeyboard type,
			final Character value,
			final KeyStatus state) {
		LOGGER.trace("event {{{}}} {} '{}' {}", special, type, value, state);
		// store the keyboard special key status for mouse event...
		this.input.setLastKeyboardSpecial(special);
		if (this.windowsCurrent == null) {
			// No windows ...
			return;
		}
		// Escape cancels a drag and drop (the ghost goes back), before anything else
		if (this.windowsCurrent.getDragManager().isDragging() && type == KeyKeyboard.CHARACTER && value != null
				&& value == 0x1B) {
			if (state == KeyStatus.down) {
				this.windowsCurrent.getDragManager().cancel();
				dragEnded(this.windowsCurrent.getDragManager().getPointer());
			}
			return;
		}
		// Escape held by a gesture (a scrub of a property grid cancelled by Escape), whatever has the focus
		if (type == KeyKeyboard.CHARACTER && value != null && value == 0x1B) {
			// the press runs the grab; the repeats of a press the grab took are taken too, until the release
			final boolean taken = state == KeyStatus.downRepeat ? WidgetInternals.escapeHeld(this.windowsCurrent)
					: WidgetInternals.escapeKey(this.windowsCurrent, state == KeyStatus.down);
			if (taken) {
				return;
			}
		}
		// a widget that records a key (a KeyField waiting for one) takes every key first: no shortcut, no inspector
		final Widget capturing = this.widgetManager.focusGet();
		if (capturing != null) {
			final boolean pressed = state == KeyStatus.down || state == KeyStatus.downRepeat;
			if (WidgetInternals.captureKey(capturing, new EventEntry(special, type, pressed ? KeyStatus.down : KeyStatus.up,
					value, state == KeyStatus.downRepeat))) {
				return;
			}
		}
		// F12: toggle Widget Inspector (intercept before any other key handling)
		if (type == KeyKeyboard.F12 && state == KeyStatus.down) {
			this.windowsCurrent.getWidgetInspector().toggle();
			return;
		}
		final boolean repeat = (state == KeyStatus.downRepeat);
		final boolean isDown = (state == KeyStatus.downRepeat) || (state == KeyStatus.down);
		if (this.windowShortCutType != null && isWindowShortCutHeld(type, value)) {
			if (!isDown || repeat) {
				// the key whose press ran a shortcut of the window: its repeats and its release are taken too,
				// whatever the modifiers are now (Control let go first) and a pop-up the shortcut opened or not (Ctrl+O)
				if (!isDown) {
					this.windowShortCutType = null;
					this.windowShortCutValue = null;
				}
				return;
			}
			// pressed again: its release was lost (the window lost the focus), the press is a new one
			this.windowShortCutType = null;
			this.windowShortCutValue = null;
		}
		if (isDown) {
			// a key closes the tooltip (and the key goes on)
			this.windowsCurrent.getTooltipManager().dismiss();
		}
		// get the current focused Widget :
		final Widget tmpWidget = this.widgetManager.focusGet();
		// the shortcuts of the window come first, except on the press of a key the focused widget uses to edit a text
		// (the release always goes to the window: a key it holds, a camera key of a lab, is let go whatever has the focus)
		if (!(isDown && isTextKey(tmpWidget, special, value, type))
				&& WidgetInternals.onEventShortCut(this.windowsCurrent, special, value, type, isDown)) {
			// Keep a shortcut ...
			return;
		}
		if (tmpWidget == null) {
			if (offerWindowShortCut(special, value, type, isDown, repeat)) {
				return;
			}
			// no Widget: only Tab may give one the focus (Window.tabFromNothing)
			if (isDown && type == KeyKeyboard.CHARACTER) {
				this.widgetManager.focusTraversalKey(new EventEntry(special, type, KeyStatus.down, value, repeat));
			}
			return;
		}
		// a held key: its repeats reach the widget only for editing and moving (takesRepeat)
		if (!repeat || takesRepeat(tmpWidget, special, value, type)) {
			// the shortcut of the widget, then of its containers (a text key of a field is no shortcut of them); a pop-up
			// holds the keys: what is under it gets none
			final boolean shortcutUsed = !(isDown && WidgetInternals.isUnderPopup(this.windowsCurrent, tmpWidget))
					&& (WidgetInternals.onEventShortCut(tmpWidget, special, value, type, isDown)
							|| !(isDown && isTextKey(tmpWidget, special, value, type))
									&& WidgetInternals.systemEventAncestorShortCut(this.windowsCurrent, tmpWidget, special,
											value, type, isDown));
			if (!shortcutUsed) {
				// generate the direct event ...
				if (type == KeyKeyboard.CHARACTER) {
					final EntrySystem tmpEntryEvent;
					if (isDown) {
						tmpEntryEvent = new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, special, value, repeat);
					} else {
						tmpEntryEvent = new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.up, special, value);
					}
					if (!WidgetInternals.systemEventEntry(tmpWidget, tmpEntryEvent)
							&& !offerWindowShortCut(special, value, type, isDown, repeat)) {
						// Tab and Shift+Tab that nobody used move the focus between the fields of a form
						this.widgetManager.focusTraversalKey(tmpEntryEvent.event());
					}
				} else { // THREADKEYBORADMOVE
					final EntrySystem tmpEntryEvent;
					if (isDown) {
						tmpEntryEvent = new EntrySystem(type, KeyStatus.down, special, null, repeat);
					} else {
						tmpEntryEvent = new EntrySystem(type, KeyStatus.up, special, null);
					}
					if (!WidgetInternals.systemEventEntry(tmpWidget, tmpEntryEvent)) {
						offerWindowShortCut(special, value, type, isDown, repeat);
					}
				}
			} else {
				LOGGER.debug("remove Repeat key ...");
			}
		}
	}
	
	@Override
	public void onKillDemand(final GaleContext context) {
		LOGGER.info(" == > User demand a destroy (BEGIN)");
		final EwolApplication appl = this.application;
		if (appl == null) {
			exit(0);
			return;
		}
		appl.onKillDemand(this);
		LOGGER.info(" == > User demand a destroy (END)");
	}
	
	@Override
	public void onPause(final GaleContext context) {
		LOGGER.info(" == > Ewol system pause (BEGIN)");
		final EwolApplication appl = this.application;
		if (appl == null) {
			return;
		}
		appl.onPause(this);
		LOGGER.info(" == > Ewol system pause (END)");
	}
	
	/**
	 * The periodic call of gale, on its own thread: nothing here. The timers of ewol run on the UI thread, at each
	 * frame ({@link #onRegenerateDisplay}).
	 */
	@Override
	public void onPeriod(final Clock clock, final long time) {
		// the widgets are not touched outside the UI thread
	}
	
	/**
	 * Files or a text dragged from another program: routed to the drop target under the pointer (kinds {@code files} and {@code text}), and the window system told whether it takes them.
	 */
	@Override
	public void onExternalDrag(final DragStatus status, final Vector2f pos, final DropData data) {
		if (this.windowsCurrent == null) {
			return;
		}
		final boolean accepted = this.windowsCurrent.getDragManager().onExternal(status, pos, data);
		if (status == DragStatus.ENTER || status == DragStatus.OVER) {
			final GaleContext gale = GaleContext.getContext();
			if (gale != null) {
				gale.acceptExternalDrop(accepted);
			}
		}
	}

	/** A drag and drop ended: what is under the pointer is hovered again, and shows its cursor. */
	private void dragEnded(final Vector2f pos) {
		if (pos != null) {
			this.input.motion(KeyType.mouse, 0, pos);
		}
		this.input.refreshCursor();
	}

	@Override
	public void onPointer(
			final KeySpecial special,
			final KeyType type,
			final int pointerID,
			final Vector2f pos,
			final KeyStatus state) {
		this.input.setLastKeyboardSpecial(special);
		if (type == KeyType.mouse && this.windowsCurrent != null) {
			final DragManager drag = this.windowsCurrent.getDragManager();
			final boolean wasDragging = drag.isDragging();
			final boolean taken = drag.onPointer(special, pointerID, pos, state);
			if (!wasDragging && drag.isDragging()) {
				// the press became a drag: the widget pressed gets no click, nothing is hovered
				this.input.abortMousePresses();
				this.windowsCurrent.getTooltipManager().dismiss();
			} else if (wasDragging && !drag.isDragging()) {
				dragEnded(pos);
			}
			if (taken) {
				// a drag and drop holds the pointer: the widgets get nothing until it ends
				return;
			}
		}
		switch (state) {
			case move:
				this.input.motion(type, pointerID, pos);
				break;
			case down:
			case downRepeat:
				// a press, or the wheel (pointers 4 and 5), closes the tooltip
				if (this.windowsCurrent != null) {
					this.windowsCurrent.getTooltipManager().dismiss();
				}
				this.input.state(type, pointerID, true, pos);
				break;
			case up:
				this.input.state(type, pointerID, false, pos);
				break;
			case leave:
				// Window-level leave: release event grab for safety
				this.input.unGrabEvents();
				if (this.windowsCurrent != null) {
					this.windowsCurrent.getTooltipManager().onPointerLeftWindow();
				}
				this.input.motion(type, pointerID, pos);
				if (type == KeyType.mouse && pointerID == 0) {
					// the pointer is out of the window: nothing is under it
					getWidgetManager().hoverClear();
				}
				break;
			case enter:
				this.input.motion(type, pointerID, pos);
				break;
			default:
				LOGGER.debug("Unknown state: {}", state);
				break;
		}
		if (type == KeyType.mouse && state != KeyStatus.leave) {
			// the cursor follows what the pointer is on (or what it holds)
			this.input.refreshCursor();
		}
	}

	/**
	 * Show again the cursor of the widget under the pointer (or the one the pointer holds): a widget calls it when its own
	 * cursor changes while the pointer is still.
	 */
	public void refreshCursor() {
		this.input.refreshCursor();
	}

	@Override
	public void onRegenerateDisplay(final GaleContext context) {
		// the tasks of Ewol.runLater, the frame listeners and the timers, before the layout and the drawing
		UiLoop.frame(Clock.systemUTC(), System.nanoTime());
		// check if the user selected a windows
		final Window window = this.windowsCurrent;
		if (window == null) {
			LOGGER.error("No windows ...");
			return;
		}
		layoutChanged();
		// Redraw all needed elements
		WidgetInternals.systemRegenerateDisplay(window);
		if (this.widgetManager.isDrawingNeeded()) {
			markDrawingIsNeeded();
		}
	}
	
	@Override
	public void onResize(final Vector2f size) {
		super.onResize(size);
		forceRedrawAll();
	}
	
	public void onResize(final Vector2i size) {
		LOGGER.trace("Resize: {}", size);
		forceRedrawAll();
	}
	
	@Override
	public void onResume(final GaleContext context) {
		LOGGER.info(" == > Ewol system resume (BEGIN)");
		final EwolApplication appl = this.application;
		if (appl == null) {
			return;
		}
		appl.onResume(this);
		LOGGER.info(" == > Ewol system resume (END)");
	}
	
	@Override
	public void onStart(final GaleContext context) {
		LOGGER.info(" == > Ewol system start (BEGIN)");
		final EwolApplication appl = this.application;
		if (appl == null) {
			// TODO : Request exit of the application .... with error ...
			return;
		}
		appl.onStart(this);
		LOGGER.info(" == > Ewol system start (END)");
	}
	
	@Override
	public void onStop(final GaleContext context) {
		LOGGER.info(" == > Ewol system stop (BEGIN)");
		final EwolApplication appl = this.application;
		if (appl == null) {
			return;
		}
		appl.onStop(this);
		LOGGER.info(" == > Ewol system stop (END)");
	}
	
	/**
	 * Lay out what the widgets asked for since the last frame ({@code Widget.requestLayout()}): once a frame, after the
	 * timers and before the widgets build what they draw.
	 */
	private void layoutChanged() {
		if (this.windowsCurrent != null) {
			WidgetInternals.layoutChanged(this.windowsCurrent);
		}
	}

	/**
	 * The layout of a frame out of the loop of gale (INTERNAL: {@code HeadlessUi}): of the whole window when it was asked
	 * for or when its size changed, as the loop does from its queue, else of what changed.
	 */
	public void layoutFrame() {
		final Window window = this.windowsCurrent;
		if (this.wholeLayoutAsked.get() || window != null && !window.getSize().equals(getSize().clipInteger())) {
			forceRedrawAll();
		}
		layoutChanged();
	}

	/**
	 * Ask the system for a layout of the whole window at the next frame. A widget that changed asks for its own
	 * ({@code Widget.requestLayout()}): what did not change is then left alone.
	 */
	public void requestLayout() {
		this.wholeLayoutAsked.set(true);
		final GaleContext context = Gale.getContext();
		context.requestUpdateSize();
	}
	
	/**
	 * reset event management for the IO like Input ou Mouse or keyborad
	 */
	public void resetIOEvent() {
		this.input.newLayerSet();
	}
	
	/**
	 * Show a window: it fills the screen of the application, in place of the one shown before (a screen of a game
	 * switches this way). Its title becomes the title of the application, and a size set on it
	 * ({@code Window.create("App").size(800, 600)}, logical pixels) the size of the window of the system.
	 * @param window the window to show (not null)
	 * @throws IllegalArgumentException for a null window
	 */
	public void show(final Window window) {
		if (window == null) {
			throw new IllegalArgumentException("EwolContext.show(null): give the window to show, "
					+ "Window.create(\"Title\").content(...)");
		}
		if (window.getWidth() > 0 && window.getHeight() > 0) {
			final float scale = Ewol.getUiScale();
			setSize(new Vector2f(window.getWidth() * scale, window.getHeight() * scale));
		}
		replaceWindow(window);
	}

	/**
	 * Put a window in place of the current one (null: none, for the tests). INTERNAL: {@link #show(Window)}.
	 * @param window the window, null for none
	 */
	private void replaceWindow(final Window window) {
		LOGGER.info("set New windows");
		// the pointer grabbed for a widget of the window put away is given back (the new window takes it again if it
		// wants it, from its focus): its clicks must not go to a view nobody sees
		if (this.windowsCurrent != window) {
			this.input.unGrabPointer();
		}
		// remove current focus :
		this.widgetManager.focusSetDefault(null);
		this.widgetManager.focusRelease();
		// the window put away gives back its blurred backdrops
		if (this.windowsCurrent != null && this.windowsCurrent != window) {
			this.windowsCurrent.releaseBackdrop();
			WidgetInternals.windowReplaced();
		}
		// set the new pointer as windows system
		this.windowsCurrent = window;
		// a key held over the previous window is not the new one's
		this.windowShortCutType = null;
		this.windowShortCutValue = null;
		// set the new default focus:
		this.widgetManager.focusSetDefault(window);
		// display the title of the Window:
		if (this.windowsCurrent != null) {
			setTitle(this.windowsCurrent.getTitle());
		}
		// request all the widget redrawing
		forceRedrawAll();
	}
}
