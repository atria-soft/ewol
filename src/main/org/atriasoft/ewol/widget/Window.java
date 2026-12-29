/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.ewol.widget.debug.WidgetInspector;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.meta.PopoverManager;
import org.atriasoft.ewol.widget.meta.TooltipManager;
import org.atriasoft.ewol.widget.notification.DefaultNotificationManager;
import org.atriasoft.ewol.widget.notification.NotificationManager;
import org.atriasoft.gale.Gale;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.context.GaleContext;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The window of the application: a title, a size in logical pixels and one content; dialogs, menus, popovers and
 * toasts are drawn over the content.
 * <pre>{@code
 * Ewol.run(args, app -> app.show(Window.create("Contacts").size(800, 600)
 *         .content(Column.of(toolbar, list).gap(8).padding(12))
 *         .shortcut("ctrl+q", () -> Ewol.getContext().exit(0))));     // a shortcut of the whole window
 * }</pre>
 * <p>A form application adds {@link #tabFromNothing(boolean) tabFromNothing(true)}: Tab then goes to the first field
 * before anything has the focus. {@link #notifications()} holds the toasts.</p>
 */
public class Window extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(Window.class);

	private final List<Widget> popUpWidgetList = new ArrayList<>();
	/** The blurred window under the veil of the pop-up on top (a {@code backdrop-blur} in its style). */
	private final Backdrop backdrop = new Backdrop(BackdropRenderer.gpu());
	/** The {@link FocusScope}s that trap Tab now, the last activated last. */
	private final List<FocusScope> focusScopes = new ArrayList<>();
	/** The widget that had the focus when each pop-up was pushed: it gets it back when the last pop-up goes. */
	private final Map<Widget, WeakReference<Widget>> focusBeforePopUp = new IdentityHashMap<>();
	/** Tab with nothing focused (or the window itself) goes to the first tab stop: off, a game view keeps Tab. */
	private boolean propertyFocusFirstOnTab = false;
	
	/** The title of the window of the system: {@link #getTitle()}, {@link #setTitle(String)}. */
	private String propertyTitle = "No title";

	private Widget subWidget;

	private PopoverManager popoverManager = new PopoverManager();

	/** The tooltips: a layer above everything but the inspector. */
	private final TooltipManager tooltipManager = new TooltipManager(this);
	private final DragManager dragManager = new DragManager(this);

	private NotificationManager notificationManager = null;

	/** The floating panels shown, the one in front last: a layer above the content, under the pop-ups. */
	private final List<FloatingPanel> floatingPanels = new ArrayList<>();
	/** The widget that had the focus when each panel took it: it gets it back when the panel goes. */
	private final Map<FloatingPanel, WeakReference<Widget>> focusBeforePanel = new IdentityHashMap<>();

	private final WidgetInspector widgetInspector = new WidgetInspector();

	/**
	 * A listener of the presses anywhere in the window, and the widget it belongs to. The widget is held strongly (its
	 * listener holds it anyway, a weak reference never cleared): an entry goes once {@link #dropGoneWatches} sees the
	 * widget out of the window.
	 */
	private record PressWatch(Widget owner, Consumer<Vector2f> listener) {}

	/** The listeners of {@link #watchPresses}: told of each press before it is dispatched. */
	private final List<PressWatch> pressWatches = new ArrayList<>();

	/** The grabs of {@link #grabEscape} (a listener of no position): the last one runs on Escape. */
	private final List<PressWatch> escapeGrabs = new ArrayList<>();

	/** Whether the last press of Escape ran a grab: its release is taken too. */
	private boolean escapeTaken = false;

	/**
	 * Proxy widget that captures all input events and forwards them to the
	 * WidgetInspector when inspection mode is active.
	 */
	private final Widget inspectorProxy = new Widget() {
		@Override
		protected boolean onEventInput(final EventInput event) {
			return Window.this.widgetInspector.onEventInput(event, Window.this);
		}
	};

	/**
	 * A window, filled with {@link #content(Widget)} ({@code new Window().title("App").content(layout)}), or a
	 * subclass that builds its screen in its constructor.
	 */
	public Window() {
		this.propertyCanFocus = true;
	}

	@Override
	protected void drawWidgetTree(final int level) {
		super.drawWidgetTree(level);
		if (this.subWidget != null) {
			this.subWidget.drawWidgetTree(level + 1);
		}
		for (final FloatingPanel it : this.floatingPanels) {
			it.drawWidgetTree(level + 1);
		}
		for (final Widget it : this.popUpWidgetList) {
			if (it != null) {
				it.drawWidgetTree(level + 1);
			}
		}
	}
	
	public String getTitle() {
		return this.propertyTitle;
	}
	
	@Override
	public EwolObject findById(final String objectName) {
		EwolObject tmpObject = super.findById(objectName);
		if (tmpObject != null) {
			return tmpObject;
		}
		// check direct subwidget
		if (this.subWidget != null) {
			tmpObject = this.subWidget.findById(objectName);
			if (tmpObject != null) {
				return tmpObject;
			}
		}
		for (final FloatingPanel it : this.floatingPanels) {
			tmpObject = it.findById(objectName);
			if (tmpObject != null) {
				return tmpObject;
			}
		}
		// get all subwidget "pop-up"
		for (final Widget it : this.popUpWidgetList) {
			if (it != null) {
				tmpObject = it.findById(objectName);
				if (tmpObject != null) {
					return tmpObject;
				}
			}
		}
		// not find ...
		return null;
	}
	
	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		// When inspector is active, route ALL events to the inspector proxy
		if (this.widgetInspector.isEnabled()) {
			return this.inspectorProxy;
		}
		// out of the window: nothing (a position the pointer, or a test, takes from a widget scrolled out of the view)
		if (pos.x() < this.origin.x() || pos.y() < this.origin.y() || pos.x() > this.origin.x() + this.size.x()
				|| pos.y() > this.origin.y() + this.size.y()) {
			return null;
		}
		return getWidgetAtPosForInspection(pos);
	}

	/**
	 * Find the real widget at a position, bypassing the inspector overlay.
	 * Used by the inspector itself to identify which widget is under the cursor.
	 * @param pos absolute position in window coordinates
	 * @return the widget at the given position
	 */
	Widget getWidgetAtPosForInspection(final Vector2f pos) {
		// calculate relative position
		final Vector2f relativePos = relativePosition(pos);
		// check toast notifications first (they are rendered on top of everything)
		if (this.notificationManager != null) {
			final Widget toastWidget = this.notificationManager.getWidgetAtPos(pos);
			if (toastWidget != null) {
				return toastWidget;
			}
		}
		// check popovers (above popups, below toasts)
		if (this.popoverManager.hasActivePopovers()) {
			final Widget popoverWidget = this.popoverManager.getWidgetAtPos(pos);
			if (popoverWidget != null) {
				return popoverWidget;
			}
		}
		// event go directly on the pop-up
		if (this.popUpWidgetList.size() != 0) {
			return this.popUpWidgetList.get(this.popUpWidgetList.size() - 1).getWidgetAtPos(pos);
			// otherwise in the normal windows
		}
		// the floating panels are above the content: the one in front first
		for (int index = this.floatingPanels.size() - 1; index >= 0; index--) {
			final Widget panelWidget = this.floatingPanels.get(index).getWidgetAtPos(pos);
			if (panelWidget != null) {
				return panelWidget;
			}
		}
		if (this.subWidget != null) {
			return this.subWidget.getWidgetAtPos(pos);
		}
		// otherwise the event go to this widget ...
		return this;
	}
	
	@Override
	protected void onLayout() {
		super.onLayout();
		// The content and each pop-up have the whole window as slot: they fill it when they grow or stretch (a
		// layout stretches by default), else keep their natural size, centered (or by their own alignment).
		if (this.subWidget != null) {
			LayoutPass.measure(this.subWidget);
			final boolean fill = this.subWidget.fillsSlot();
			this.subWidget.layoutInSlot(Vector2f.ZERO, this.size, fill, fill, getChildAlign());
		}
		layoutLayers();
		if (Ewol.isDebug()) {
			// a widget with content laid out at 0x0 is a layout mistake: say it once, with where it was created
			final List<Widget> empty = new ArrayList<>();
			if (this.subWidget != null) {
				Widget.collectEmptyWidgets(this.subWidget, empty);
			}
			for (final Widget it : this.popUpWidgetList) {
				if (it != null) {
					Widget.collectEmptyWidgets(it, empty);
				}
			}
		}
	}

	/** Lay out what lies over the content: the floating panels, the pop-ups, then the overlays that follow a widget. */
	void layoutLayers() {
		// a panel keeps its bounds, clamped inside the window (a window that shrank pushes them back in)
		for (final FloatingPanel it : this.floatingPanels) {
			it.layoutState.moved();
			it.layoutIn(this);
		}
		layoutPopups();
		LayoutPass.skippingNothing(() -> {
			this.popoverManager.onWindowChangeSize(this.size);
			this.tooltipManager.onWindowChangeSize(this.size);
			if (this.notificationManager != null) {
				this.notificationManager.onWindowChangeSize(this.size);
			}
		});
		this.widgetInspector.onWindowChangeSize(this.size);
	}

	/** Lay out the pop-ups: one may take its place from a widget it does not hold (a drawer, a menu, a tour). */
	void layoutPopups() {
		for (final Widget it : this.popUpWidgetList) {
			if (it != null) {
				LayoutPass.measureLayer(it);
				// placed whatever changed: a menu follows the widget it was opened from
				it.layoutState.moved();
				final boolean fill = it.fillsSlot();
				it.layoutInSlot(Vector2f.ZERO, this.size, fill, fill, Alignment.CENTER);
			}
		}
	}

	/** Whether a widget is the content of the window (not a floating panel nor a pop-up). */
	boolean isContent(final Widget widget) {
		return this.subWidget == widget;
	}

	@Override
	protected void onRegenerateDisplay() {
		dropGoneWatches();
		// what is built again under the pop-up with a blurred veil makes its image again (see Backdrop)
		final Popup backdropTarget = Backdrop.targetOf(this.popUpWidgetList);
		final long regenerations = Widget.regenerations();
		if (this.subWidget != null) {
			this.subWidget.systemRegenerateDisplay();
		}
		boolean panelMoves = false;
		// a copy: a panel that ends its animation may be hidden from here
		for (final FloatingPanel it : new ArrayList<>(this.floatingPanels)) {
			panelMoves |= it.tick(this);
			it.systemRegenerateDisplay();
		}
		if (panelMoves) {
			getWidgetManager().markDrawingIsNeeded();
		}
		for (final Widget it : this.popUpWidgetList) {
			if (it == backdropTarget && Widget.regenerations() != regenerations) {
				this.backdrop.contentChanged();
			}
			if (it != null) {
				it.systemRegenerateDisplay();
			}
		}
		this.popoverManager.onRegenerateDisplay();
		this.tooltipManager.onRegenerateDisplay();
		this.dragManager.onRegenerateDisplay();
		if (this.notificationManager != null) {
			this.notificationManager.onRegenerateDisplay();
		}
		this.widgetInspector.onRegenerateDisplay();
		// an overlay that opens or closes moves: one more frame (nothing when none moves)
		if (OverlayMotion.tick(this)) {
			getWidgetManager().markDrawingIsNeeded();
		}
	}
	
	/** The layers of a window (the main widget, the floating panels, the pop-ups) lie over each other. */
	@Override
	protected boolean childrenStack() {
		return true;
	}

	/** The main widget, then the pop-ups, the one on top last. */
	@Override
	public List<Widget> getChildren() {
		final List<Widget> out = new ArrayList<>();
		if (this.subWidget != null) {
			out.add(this.subWidget);
		}
		out.addAll(this.floatingPanels);
		for (final Widget it : this.popUpWidgetList) {
			if (it != null) {
				out.add(it);
			}
		}
		return out;
	}

	// ========================================================================
	// Floating panels
	// ========================================================================

	/**
	 * The floating panels shown in the window.
	 * @return a copy of the list, the one in front last
	 */
	public List<FloatingPanel> getFloatingPanels() {
		return List.copyOf(this.floatingPanels);
	}

	/** Whether a panel is shown in this window. */
	boolean showsFloatingPanel(final FloatingPanel panel) {
		return this.floatingPanels.contains(panel);
	}

	/** The panel in front is the active one: each panel is told whether it is. */
	void refreshFloatingFronts() {
		for (int index = 0; index < this.floatingPanels.size(); index++) {
			this.floatingPanels.get(index).setFront(index == this.floatingPanels.size() - 1);
		}
	}

	/**
	 * Put a panel on the window, in front of the others (a panel already shown does not move). Internal: the public
	 * way is {@link FloatingPanel#show(Window)}.
	 * @param panel the panel
	 */
	void addFloatingPanel(final FloatingPanel panel) {
		if (panel == null || this.floatingPanels.contains(panel)) {
			return;
		}
		this.floatingPanels.add(panel);
		panel.setParent(this);
		refreshFloatingFronts();
		LayoutPass.whole(this);
		requestRedraw();
	}

	/**
	 * Take a panel off the window. The focus that was in it is released. Internal: the public way is
	 * {@link FloatingPanel#close()}.
	 * @param panel the panel
	 * @return true when it was shown here
	 */
	boolean removeFloatingPanel(final FloatingPanel panel) {
		if (panel == null || !this.floatingPanels.remove(panel)) {
			return false;
		}
		final WeakReference<Widget> beforeRef = this.focusBeforePanel.remove(panel);
		// a panel that remembered a focus inside this one: that focus goes with it, it gets what this one remembered
		for (final Map.Entry<FloatingPanel, WeakReference<Widget>> entry : this.focusBeforePanel.entrySet()) {
			final Widget remembered = entry.getValue().get();
			if (remembered != null && isInside(remembered, panel)) {
				entry.setValue(beforeRef != null ? beforeRef : new WeakReference<>(null));
			}
		}
		final WidgetManager manager = getWidgetManager();
		boolean focusInside = false;
		for (Widget it = manager.focusGet(); it != null; it = it.getParentWidget()) {
			if (it == panel) {
				focusInside = true;
				break;
			}
		}
		panel.removeParent();
		refreshFloatingFronts();
		if (focusInside) {
			manager.focusClear();
			focusAfterPanelClosed(beforeRef == null ? null : beforeRef.get());
		}
		requestRedraw();
		return true;
	}

	/**
	 * The focus was in a panel that left: it goes back to the widget that had it when the panel took it, if that widget
	 * is still shown and can take it (in the content or in another panel); else to the panel now in front; else to the
	 * content. A pop-up on top is modal: it keeps the focus it has.
	 * @param before the widget that had the focus before the panel, null for none
	 */
	private void focusAfterPanelClosed(final Widget before) {
		if (!this.popUpWidgetList.isEmpty()) {
			return;
		}
		final WidgetManager manager = getWidgetManager();
		if (before != null && before.propertyCanFocus && !before.isDisabled() && isShownInContentOrPanel(before)) {
			manager.focusKeepRestoring(before);
			return;
		}
		if (!this.floatingPanels.isEmpty()) {
			this.floatingPanels.get(this.floatingPanels.size() - 1).requestFocus(FocusCause.OTHER);
			return;
		}
		if (this.subWidget != null) {
			final List<Widget> stops = new ArrayList<>();
			this.subWidget.collectTabStops(stops);
			if (!stops.isEmpty()) {
				manager.focusKeepRestoring(stops.get(0));
			}
		}
	}

	/** Whether a widget is shown and alive in the main widget, or in a panel of the window. */
	private boolean isShownInContentOrPanel(final Widget widget) {
		if (isInMainTree(widget)) {
			return true;
		}
		for (final FloatingPanel panel : this.floatingPanels) {
			if (isShownIn(widget, panel)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * A panel takes the focus: remember the widget that has it now, to give it back when the panel leaves.
	 * @param panel the panel
	 * @param focused the widget that has the focus, null for none
	 */
	void rememberFocusBeforePanel(final FloatingPanel panel, final Widget focused) {
		if (focused == null || focused == this || isInside(focused, panel)) {
			return;
		}
		this.focusBeforePanel.put(panel, new WeakReference<>(focused));
	}

	/**
	 * Put a panel in front of the others.
	 * @param panel the panel
	 * @return true when the order changed
	 */
	boolean raiseFloatingPanel(final FloatingPanel panel) {
		final int index = this.floatingPanels.indexOf(panel);
		if (index < 0 || index == this.floatingPanels.size() - 1) {
			return false;
		}
		this.floatingPanels.remove(index);
		this.floatingPanels.add(panel);
		refreshFloatingFronts();
		panel.requestRedrawTree();
		requestRedraw();
		return true;
	}

	/**
	 * The part of the window Tab and Shift+Tab move the focus in ({@link WidgetManager#focusNext()}), for the widget
	 * that has the focus: the pop-up on top when there is one (a dialog is modal: Tab never leaves it), else the main
	 * widget. A widget outside of the tree of the window while a popover is shown is in a popover (its content is
	 * drawn on a layer of its own): the scope is that content.
	 * @param focused the widget that has the focus, null for none
	 * @return the root of the scope, null when the window is empty
	 */
	Widget getFocusScope(final Widget focused) {
		final Widget base = getTabBase(focused);
		if (base == null || this.focusScopes.isEmpty()) {
			return base;
		}
		// a FocusScope active in that part of the window narrows it (the innermost one wins)
		final Widget inner = FocusScope.innermost(this.focusScopes, base, focused);
		return inner != null ? inner : base;
	}

	/**
	 * The part of the window that owns Tab for the widget that has the focus, before any {@link FocusScope} narrows it:
	 * the pop-up on top, a popover content, else the main widget.
	 * @param focused the widget that has the focus, null for none
	 * @return the root of that part, null when the window is empty
	 */
	Widget getTabBase(final Widget focused) {
		Widget root = focused;
		while (root != null && root != this) {
			final Widget up = root.getParentWidget();
			if (up == null) {
				break;
			}
			root = up;
		}
		if (root != null && root != this && this.popoverManager.hasActivePopovers()) {
			return root;
		}
		if (!this.popUpWidgetList.isEmpty()) {
			return this.popUpWidgetList.get(this.popUpWidgetList.size() - 1);
		}
		if (!this.floatingPanels.isEmpty()) {
			// the panels are not modal: Tab goes through the content, then through each panel
			return this;
		}
		return this.subWidget;
	}

	/**
	 * A {@link FocusScope} became active: Tab stays in its container from now on.
	 * @param scope the scope
	 */
	void addFocusScope(final FocusScope scope) {
		this.focusScopes.remove(scope);
		this.focusScopes.add(scope);
	}

	/**
	 * A {@link FocusScope} is no longer active.
	 * @param scope the scope
	 */
	void removeFocusScope(final FocusScope scope) {
		this.focusScopes.remove(scope);
	}

	/**
	 * A widget leaves the tree or ends: the scopes active on it, or on a widget it holds, end at once (they no longer
	 * trap Tab); the focus goes back to the widget that had it before later, once the container is done, when that
	 * widget is still in a window.
	 * @param leaving the widget that leaves, its children still in it
	 */
	void focusScopesTreeLeft(final Widget leaving) {
		if (this.focusScopes.isEmpty()) {
			return;
		}
		for (final FocusScope scope : new ArrayList<>(this.focusScopes)) {
			for (Widget it = scope.getContainer(); it != null; it = it.getParentWidget()) {
				if (it == leaving) {
					scope.treeLeft();
					break;
				}
			}
		}
	}

	/**
	 * Whether Tab, while nothing has the focus or the window itself has it (the focus when nothing asked for it),
	 * gives it to the first tab stop (Shift+Tab: the last one).
	 * @return the property, off by default
	 */
	public boolean isTabFromNothing() {
		return this.propertyFocusFirstOnTab;
	}

	/**
	 * Make Tab, while nothing has the focus or the window itself has it, give it to the first tab stop. Off by
	 * default: the window, or the view of a game, gets Tab as any other key; a form application turns it on.
	 * @param focusFirst true to give the focus to the first stop
	 */
	public void setTabFromNothing(final boolean focusFirst) {
		this.propertyFocusFirstOnTab = focusFirst;
	}

	/**
	 * Whether a widget is one of the pop-ups of this window (a dialog, a menu), not a widget in one. A popover is in a
	 * layer of its own, above the pop-ups: not one ({@link #closePopup(Widget)} closes it all the same).
	 * @param widget the widget
	 * @return true for a pop-up
	 */
	public boolean isPopup(final Widget widget) {
		return widget != null && this.popUpWidgetList.contains(widget);
	}

	/**
	 * @return the number of pop-ups shown over the window (dialogs, menus, widgets of {@link #showPopup(Widget)})
	 */
	public int getPopupCount() {
		return this.popUpWidgetList.size();
	}

	/**
	 * Offer a key to the shortcuts of the whole window (the items of a menu bar: {@link Widget#onEventWindowShortCut}),
	 * once the widget that has the focus did not take it as a shortcut of its own. Not while a pop-up is open: a
	 * dialog keeps the keys, and an open menu runs its own items. Called by the context (through
	 * {@code WidgetInternals}).
	 * @param special The modifiers held.
	 * @param unicodeValue The character typed (0 or null for a key that types none).
	 * @param kbMove The key.
	 * @param isDown true for a press, false for a release.
	 * @return true if a widget of the window used the key
	 */
	boolean systemEventWindowShortCut(
			final KeySpecial special,
			final Character unicodeValue,
			final KeyKeyboard kbMove,
			final boolean isDown) {
		if (!this.popUpWidgetList.isEmpty()) {
			return false;
		}
		return offerWindowShortCut(this.subWidget, special, unicodeValue, kbMove, isDown);
	}

	/**
	 * The shortcuts of the window: not while a pop-up is open (a dialog, a menu, a list of choices), which holds the
	 * keyboard. A popover and a toast are no pop-up: they hold nothing. The release of a key is always offered, to
	 * clear the press that ran a shortcut before the pop-up opened.
	 */
	@Override
	protected boolean onEventShortCut(
			final KeySpecial special,
			final Character unicodeValue,
			final KeyKeyboard kbMove,
			final boolean isDown) {
		if (isDown && !this.popUpWidgetList.isEmpty()) {
			return false;
		}
		return super.onEventShortCut(special, unicodeValue, kbMove, isDown);
	}

	/**
	 * Whether a widget is under a pop-up that holds the keyboard: a pop-up is open, and the widget is not inside the
	 * one on top (it is in the main widget, or in a pop-up below). A widget of a popover or of a toast is not under.
	 * @param widget the widget, null for none
	 * @return true when its shortcuts must stay silent
	 */
	boolean isUnderPopup(final Widget widget) {
		if (this.popUpWidgetList.isEmpty()) {
			return false;
		}
		final Widget top = this.popUpWidgetList.get(this.popUpWidgetList.size() - 1);
		for (Widget it = widget; it != null; it = it.getParentWidget()) {
			if (it == top) {
				return false;
			}
			if (it == this || this.popUpWidgetList.contains(it)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Offer a key to the shortcuts of the containers of the widget that has the focus, once it did not use it: from
	 * the nearest container to the farthest, up to the root of the pop-up it is in, or to the main widget (not the
	 * window, which is served first). A container hidden or disabled is passed over.
	 * @param focused the widget that has the focus
	 * @param special The modifiers held.
	 * @param unicodeValue The character typed (0 or null for a key that types none).
	 * @param kbMove The key.
	 * @param isDown true for a press, false for a release.
	 * @return true if a container used the key
	 */
	boolean systemEventAncestorShortCut(
			final Widget focused,
			final KeySpecial special,
			final Character unicodeValue,
			final KeyKeyboard kbMove,
			final boolean isDown) {
		if (focused == null || this.popUpWidgetList.contains(focused) || isDown && isUnderPopup(focused)) {
			return false;
		}
		for (Widget up = focused.getParentWidget(); up != null && up != this; up = up.getParentWidget()) {
			if (up.isVisible() && !up.isSelfDisabled() && up.onEventShortCut(special, unicodeValue, kbMove, isDown)) {
				return true;
			}
			if (this.popUpWidgetList.contains(up)) {
				// the root of a pop-up: the containers of the main widget are not its containers
				break;
			}
		}
		return false;
	}

	/** Offer the key to a widget shown and enabled, then to what it holds (its first user ends the walk). */
	private static boolean offerWindowShortCut(
			final Widget widget,
			final KeySpecial special,
			final Character unicodeValue,
			final KeyKeyboard kbMove,
			final boolean isDown) {
		if (widget == null || !widget.isVisible() || widget.isSelfDisabled()) {
			return false;
		}
		if (widget.onEventWindowShortCut(special, unicodeValue, kbMove, isDown)) {
			return true;
		}
		for (final Widget child : new ArrayList<>(widget.treeChildren())) {
			if (offerWindowShortCut(child, special, unicodeValue, kbMove, isDown)) {
				return true;
			}
		}
		return false;
	}
	
	/**
	 * Close the pop-up on top: an {@link Overlay} closes {@link CloseResult#CANCELLED} (its {@code onClose} listeners
	 * run), a widget shown with {@link #showPopup(Widget)} is taken away. Nothing without a pop-up.
	 */
	public void closeTopPopup() {
		if (this.popUpWidgetList.isEmpty()) {
			return;
		}
		closePopup(this.popUpWidgetList.get(this.popUpWidgetList.size() - 1));
	}

	/**
	 * Close an overlay widget shown over this window: a pop-up wherever it is in the stack, or a {@link Popover}. An
	 * {@link Overlay} closes {@link CloseResult#CANCELLED} (its {@code onClose} listeners run), a widget shown with
	 * {@link #showPopup(Widget)} is taken away; the focus goes back where it was before the pop-up. A {@code Toast} is
	 * no widget: {@code toast.close()} closes it.
	 * @param widget the pop-up or the popover
	 * @return true when it was shown over this window, false else (nothing done)
	 */
	public boolean closePopup(final Widget widget) {
		if (widget instanceof final Popover popover) {
			if (!this.popoverManager.contains(popover)) {
				return false;
			}
			popover.close(CloseResult.CANCELLED);
			return true;
		}
		if (widget == null || !this.popUpWidgetList.contains(widget)) {
			return false;
		}
		if (widget instanceof final Overlay overlay) {
			// explicit: a bare close() of a dialog takes the result of the button whose action called this
			overlay.close(CloseResult.CANCELLED);
			return true;
		}
		return removePopup(widget);
	}

	/**
	 * Take a pop-up off the window, without closing it: an {@link Overlay} calls it when it closes (internal; the
	 * public way is {@link #closePopup(Widget)} or {@code overlay.close()}). The focus goes back where it was before
	 * the pop-up.
	 * @param widget the pop-up
	 * @return true when it was a pop-up of this window
	 */
	boolean removePopup(final Widget widget) {
		if (widget == null || !this.popUpWidgetList.remove(widget)) {
			return false;
		}
		widget.removeParent();
		requestRedraw();
		focusAfterRemoval(widget);
		// its sound, and its last frames while it goes
		OverlayMotion.closed(widget, widget, this, OverlayMotion.Layer.POPUP, widget::systemDraw);
		return true;
	}

	/**
	 * A pop-up that leaves must not keep the focus (the keys would go on to a widget nobody sees:
	 * Enter would press a button of a closed dialog again). When the focus was in it, it goes back to
	 * the widget that had it when the pop-up was shown (Tab goes on from there: the select of a dialog
	 * whose list closes), if it is still shown and enabled in the pop-up now on top, or in the main
	 * widget when no pop-up is left; else to the pop-up now on top (a dialog that opened this one);
	 * else nowhere.
	 * @param removed the pop-up that was removed
	 */
	private void focusAfterRemoval(final Widget removed) {
		if (removed == null) {
			return;
		}
		final WeakReference<Widget> beforeRef = this.focusBeforePopUp.remove(removed);
		// A pop-up above the removed one remembers a focus that was in it: that focus is gone with it, so it goes
		// back to what the removed pop-up itself remembered (the pop-up closed is not the one on top).
		for (final Map.Entry<Widget, WeakReference<Widget>> entry : this.focusBeforePopUp.entrySet()) {
			final Widget remembered = entry.getValue().get();
			if (remembered != null && isInside(remembered, removed)) {
				entry.setValue(beforeRef != null ? beforeRef : new WeakReference<>(null));
			}
		}
		final WidgetManager manager = getWidgetManager();
		final Widget current = manager.focusGet();
		// nothing, or the window itself (the focus when nobody asked for it): nobody is to be left
		final boolean nowhere = current == null || current == this;
		Widget focused = current;
		while (focused != null && focused != removed) {
			focused = focused.getParentWidget();
		}
		if (!nowhere && focused == null) {
			// the focus is out of the pop-up (in another one, in the main widget): it stays there
			return;
		}
		final Widget before = beforeRef == null ? null : beforeRef.get();
		final boolean canGoBack = before != null && before.propertyCanFocus && !before.isDisabled();
		if (!this.popUpWidgetList.isEmpty()) {
			if (!nowhere) {
				manager.focusClear();
				final Widget top = this.popUpWidgetList.get(this.popUpWidgetList.size() - 1);
				if (canGoBack && isShownIn(before, top)) {
					manager.focusKeepRestoring(before);
				} else {
					top.requestFocus();
				}
			}
			return;
		}
		if (current != this) {
			manager.focusClear();
		}
		if (canGoBack && isInMainTree(before)) {
			manager.focusKeepRestoring(before);
		}
	}

	/**
	 * A layer above the pop-ups (a popover) closed: when the focus was in it, it goes back to the widget that had it
	 * when the layer opened if that widget is still shown (in the pop-up now on top, or in the main widget when no
	 * pop-up is left), else nowhere: the keys must not go on to a widget nobody sees. A focus out of the layer stays.
	 * @param layer the widget that holds the frame that left (a popover): the frame reaches it by its display parent
	 * @param before the widget that had the focus when the layer opened, null for none
	 */
	void focusAfterLayerClosed(final Widget layer, final Widget before) {
		final WidgetManager manager = getWidgetManager();
		Widget up = manager.focusGet();
		while (up != null && up != layer) {
			up = up.displayParent();
		}
		if (up == null) {
			return;
		}
		manager.focusClear();
		final boolean canGoBack = before != null && before.propertyCanFocus && !before.isDisabled();
		if (!canGoBack) {
			return;
		}
		if (!this.popUpWidgetList.isEmpty()) {
			if (isShownIn(before, this.popUpWidgetList.get(this.popUpWidgetList.size() - 1))) {
				manager.focusKeepRestoring(before);
			}
			return;
		}
		if (isInMainTree(before)) {
			manager.focusKeepRestoring(before);
		}
	}

	/** Whether a widget is a container or inside it. */
	private static boolean isInside(final Widget widget, final Widget container) {
		Widget it = widget;
		while (it != null && it != container) {
			it = it.getParentWidget();
		}
		return it == container;
	}

	/** Whether a widget is a pop-up, or shown and alive in it. */
	private static boolean isShownIn(final Widget widget, final Widget popup) {
		Widget it = widget;
		while (it != null && it != popup) {
			if (it.propertyHide || it.isDisposed()) {
				return false;
			}
			it = it.getParentWidget();
		}
		return it == popup;
	}

	/** Whether a widget is this window, or shown and alive in its main widget (not in a pop-up that left). */
	private boolean isInMainTree(final Widget widget) {
		Widget it = widget;
		while (it != null && it != this) {
			if (it.propertyHide || it.isDisposed()) {
				return false;
			}
			final Widget up = it.getParentWidget();
			if (up == this) {
				return it == this.subWidget;
			}
			it = up;
		}
		return it == this;
	}
	
	/**
	 * Show a widget over the window, as a pop-up (it gets the focus; Escape and the clicks are its own), taken away
	 * with {@link #closeTopPopup()}: a widget that is not an {@link Overlay} (the pause menu of a game). An overlay
	 * (a dialog, a menu) is shown with its own {@code show(window)}, which this calls. A widget already shown does
	 * not move.
	 * @param widget the widget to show on top (not null: IllegalArgumentException)
	 */
	public void showPopup(final Widget widget) {
		if (widget == null) {
			throw new IllegalArgumentException("showPopup(widget): the widget is null");
		}
		if (widget instanceof final Overlay overlay) {
			overlay.show(this);
			return;
		}
		addPopup(widget, false);
	}

	/**
	 * Put a pop-up on the window: an {@link Overlay} calls it from its {@code show} (internal; the public way is
	 * {@link #showPopup(Widget)} or {@code overlay.show()}). It gets the focus; a widget already shown does not move.
	 * @param widget the pop-up (not null)
	 * @param keepsOwnerFocus true for a suggestion list ({@code MultiSelectPopup}), which leaves the focus to its field;
	 *                        false for a pop-up that is modal, which takes the keyboard even when it is not focusable
	 */
	void addPopup(final Widget widget, final boolean keepsOwnerFocus) {
		if (widget == null) {
			throw new IllegalArgumentException("addPopup(widget): the widget is null");
		}
		if (this.popUpWidgetList.contains(widget)) {
			return;
		}
		this.focusBeforePopUp.put(widget, new WeakReference<>(getWidgetManager().focusGet()));
		this.popUpWidgetList.add(widget);
		widget.setParent(this);
		// force the focus on the basic widget ==> this remove many time the virual keyboard area
		// (a suggestion list leaves it to its owner: asking would only take it from it)
		if (!keepsOwnerFocus) {
			widget.requestFocus();
		}
		// Regenerate the size calculation :
		LayoutPass.whole(this);
		// TODO : it is dangerous to access directly to the system ...
		EwolObject.getContext().resetIOEvent();
		OverlayMotion.opened(widget, widget, this, OverlayMotion.Layer.POPUP, widget::systemDraw);
	}

	@Override
	protected void requestDestroyFromChild(final EwolObject child) {
		LOGGER.trace("A child has been removed");
		if (child instanceof final Widget popup && this.popUpWidgetList.contains(popup)) {
			// an overlay that is destroyed while shown closes (CANCELLED): its onClose listeners hear it, on every path
			if (popup instanceof final Overlay overlay) {
				overlay.close(CloseResult.CANCELLED);
			}
			// a widget shown with showPopup, or an overlay that was closing already: the same way out (its sound)
			removePopup(popup);
		}
		if (child instanceof final FloatingPanel panel) {
			removeFloatingPanel(panel);
		}
		if (this.subWidget == child) {
			LOGGER.trace("    Find it ... 2");
			if (this.subWidget == null) {
				return;
			}
			this.subWidget.removeParent();
			this.subWidget = null;
			requestRedraw();
		}
	}
	
	public void setTitle(final String propertyTitle) {
		if (this.propertyTitle.contentEquals(propertyTitle)) {
			return;
		}
		this.propertyTitle = propertyTitle;
		final EwolContext context = EwolObject.getContext();
		if (context.getWindow() == this) {
			context.setTitle(propertyTitle);
		} else {
			LOGGER.debug("Set title is delayed");
		}
	}
	
	/**
	 * Set the content of the window (the one there was leaves).
	 * @param widget the content
	 * @throws IllegalArgumentException when the content is null: {@link #clearContent()} empties the window
	 */
	public void setContent(final Widget widget) {
		if (widget == null) {
			throw new IllegalArgumentException("Window.setContent(null): clearContent() empties the window");
		}
		if (this.subWidget != null) {
			this.subWidget.removeParent();
		}
		this.subWidget = widget;
		this.subWidget.setParent(this);
		// Regenerate the size calculation :
		LayoutPass.whole(this);
	}

	/**
	 * Take the content out of the window (it is not destroyed); an empty window stays empty.
	 */
	public void clearContent() {
		if (this.subWidget == null) {
			return;
		}
		this.subWidget.removeParent();
		this.subWidget = null;
		LayoutPass.whole(this);
	}

	/**
	 * @return the content of the window, null when it is empty
	 */
	public Widget getContent() {
		return this.subWidget;
	}
	
	/**
	 * Give back what the window keeps on the graphic card for the blurred backdrop of its pop-ups. INTERNAL: the context
	 * calls it when the window is replaced or destroyed.
	 */
	public void releaseBackdrop() {
		this.backdrop.release();
	}

	/** @return the blurred window under the veil of the pop-up on top (the tests of the package) */
	Backdrop getBackdrop() {
		return this.backdrop;
	}

	void sysDraw() {
		//LOGGER.trace("Draw on " + this.size);
		final GaleContext galeContext = Gale.getContext();
		final UiFrame ui = UiFrame.begin(galeContext == null ? null : galeContext.getFrame(),
				galeContext == null ? null : galeContext.getRenderDevice());
		try {
			ui.preparePipelines();
			drawFrame();
		} finally {
			ui.end();
		}
	}

	private void drawFrame() {
		UiFrame.viewport(0.0f, 0.0f, this.size.x(), this.size.y());
		// clear the matrix system :
		UiFrame.resetMatrices();
		final Vector2i tmpSize = new Vector2i((int) this.size.x(), (int) this.size.y());
		final DrawProperty displayProp = new DrawProperty(tmpSize, Vector2i.ZERO, tmpSize);
		systemDraw(displayProp);
	}
	
	@Override
	protected void systemDraw(final DrawProperty displayProp) {
		super.systemDraw(displayProp);
		final Color colorBg = getStyle().color("background", getStyleState(), Color.GRAY);
		// the window under a pop-up with a blurred veil, drawn off screen once when it opens (see Backdrop)
		this.backdrop.update(this, this.popUpWidgetList, new Vector2f(displayProp.windowsSize().x(), displayProp.windowsSize().y()),
				colorBg, popup -> {
					drawLayers(displayProp, popup);
					Widget.forgetPendingFocusRing();
				});
		// clear the screen with transparency ...
		UiFrame.clearWindow(colorBg);
		drawLayers(displayProp, null);
		OverlayMotion.drawGhosts(this, OverlayMotion.Layer.POPUP, displayProp);
		// third: display popovers (above popups)
		this.popoverManager.onDraw(displayProp);
		OverlayMotion.drawGhosts(this, OverlayMotion.Layer.POPOVER, displayProp);
		// fourth: display toast notifications (on top of everything)
		if (this.notificationManager != null) {
			this.notificationManager.onDraw(displayProp);
		}
		OverlayMotion.drawGhosts(this, OverlayMotion.Layer.TOAST, displayProp);
		// then the tooltip, over the toasts
		this.tooltipManager.onDraw(displayProp);
		// then the drag and drop: the mark of the target and the ghost under the pointer
		this.dragManager.onDraw(displayProp);
		// fifth: display widget inspector overlay (above everything)
		this.widgetInspector.onDraw(displayProp);
	}

	/**
	 * Draw the main widget, the floating panels and the pop-ups, each with its focus ring.
	 * @param displayProp what the window draws with
	 * @param stopAt the pop-up to stop at, not drawn (the window under it, for its blurred veil); null for every one
	 */
	private void drawLayers(final DrawProperty displayProp, final Widget stopAt) {
		//LOGGER.warn(" WINDOWS draw on " + this.currentDrawId);
		// a ring noted by a drawing outside a window (a widget drawn alone) is not this window's
		Widget.forgetPendingFocusRing();
		// first display the windows on the display
		if (this.subWidget != null) {
			this.subWidget.systemDraw(displayProp);
			//LOGGER.debug("Draw Window");
		}

		// the focus ring of the keyboard, over every widget of the layer (no sibling covers it); each overlay draws
		// the ring of its widgets over itself (OverlayMotion.draw)
		Widget.drawPendingFocusRing();
		// the floating panels, above the content, the one in front last; each draws the ring of its own widgets
		for (final FloatingPanel it : this.floatingPanels) {
			it.systemDraw(displayProp);
			Widget.drawPendingFocusRing();
		}
		// second display the pop-up
		for (final Widget it : this.popUpWidgetList) {
			if (it == stopAt) {
				return;
			}
			if (it != null) {
				OverlayMotion.draw(it, displayProp, it::systemDraw);
			}
		}
	}

	/**
	 * Escape closes the popover on top, before any other widget uses it: a popover is the topmost
	 * transient layer. The window is the first of the chain of a key, so it sees it first.
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.type() == KeyKeyboard.CHARACTER && event.status() == KeyStatus.down && !event.repeat()
				&& event.getChar() != null && event.getChar() == (char) 0x1B) {
			return this.popoverManager.closeTopmostByKey();
		}
		return super.onEventEntry(event);
	}

	// ========================================================================
	// Presses anywhere
	// ========================================================================

	/**
	 * Hear every press of a pointer button in the window, wherever it lands, before it is dispatched (an inline editor
	 * ends its edit when the press is outside it, even on a widget that takes no focus). The listener eats nothing: the
	 * press goes on to the widget under it. It is removed by the subscription, or once its widget left the window
	 * (destroyed or taken out); it is not called while its widget is hidden.
	 * @param owner the widget the listener belongs to
	 * @param listener called with the position of the press (absolute, in the window)
	 * @return the subscription that removes the listener
	 */
	Subscription watchPresses(final Widget owner, final Consumer<Vector2f> listener) {
		final PressWatch watch = new PressWatch(owner, listener);
		this.pressWatches.add(watch);
		return () -> this.pressWatches.remove(watch);
	}

	/**
	 * A press of a pointer button, before it is dispatched: the listeners of {@link #watchPresses} hear it.
	 * @param pos the position of the press, absolute in the window
	 */
	void pressed(final Vector2f pos) {
		if (this.pressWatches.isEmpty()) {
			return;
		}
		for (final PressWatch watch : List.copyOf(this.pressWatches)) {
			final Widget owner = watch.owner();
			if (!holds(owner)) {
				this.pressWatches.remove(watch);
				continue;
			}
			if (!owner.isInDisplayedWindow() || !this.pressWatches.contains(watch)) {
				continue;
			}
			try {
				watch.listener().accept(pos);
			} catch (final Throwable error) {
				LOGGER.error("Window: a listener of the presses failed", error);
			}
		}
	}

	/** @return the number of listeners of the presses kept now (for the tests) */
	int pressWatchCount() {
		return this.pressWatches.size();
	}

	// ========================================================================
	// Escape held by a gesture
	// ========================================================================

	/**
	 * Take Escape at the window while a gesture runs (a drag of a value that Escape cancels), whatever widget has the
	 * focus: the press of Escape runs the action of the last grab still held (once its widget left the window, a grab
	 * is dropped) and goes no further, its release with it. Asked before the shortcuts and the focused widget, after
	 * a drag and drop (which Escape cancels first).
	 * @param owner the widget the grab belongs to
	 * @param action what Escape runs (it usually ends the gesture and removes the grab)
	 * @return the subscription that removes the grab
	 */
	Subscription grabEscape(final Widget owner, final Runnable action) {
		final PressWatch grab = new PressWatch(owner, pos -> action.run());
		this.escapeGrabs.add(grab);
		return () -> this.escapeGrabs.remove(grab);
	}

	/**
	 * A key, before anything else of the window sees it: Escape runs the last grab of {@link #grabEscape}.
	 * @param pressed whether the key is pressed (a release of Escape is taken when a grab ran on its press)
	 * @return whether the key was taken
	 */
	boolean escapeKey(final boolean pressed) {
		if (!pressed) {
			final boolean taken = this.escapeTaken;
			this.escapeTaken = false;
			return taken;
		}
		for (int iii = this.escapeGrabs.size() - 1; iii >= 0; iii--) {
			final PressWatch grab = this.escapeGrabs.get(iii);
			if (!holds(grab.owner())) {
				this.escapeGrabs.remove(iii);
				continue;
			}
			this.escapeTaken = true;
			try {
				grab.listener().accept(null);
			} catch (final Throwable error) {
				LOGGER.error("Window: a grab of Escape failed", error);
			}
			return true;
		}
		if (getWidgetManager().focusGet() == null && !this.popUpWidgetList.isEmpty()) {
			// a modal pop-up with nothing to focus (a plain Popup around a text) has the keyboard: Escape reaches it
			final Widget top = this.popUpWidgetList.get(this.popUpWidgetList.size() - 1);
			final EntrySystem entry = new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), (char) 0x1B, false);
			if (top.systemEventEntry(entry)) {
				this.escapeTaken = true;
				return true;
			}
		}
		return false;
	}

	/** @return whether the repeat of Escape is taken: the press ran a grab, and the key is not released yet */
	boolean escapeHeld() {
		return this.escapeTaken;
	}

	/**
	 * Drop the watches of the presses and the grabs of Escape whose widget left the window (taken out, or an ancestor
	 * of it), without waiting for a press: a table removed while it was edited, a row removed during a scrub. Called at
	 * each frame.
	 */
	private void dropGoneWatches() {
		if (!this.pressWatches.isEmpty()) {
			this.pressWatches.removeIf(watch -> !holds(watch.owner()));
		}
		if (!this.escapeGrabs.isEmpty()) {
			this.escapeGrabs.removeIf(grab -> !holds(grab.owner()));
		}
	}

	/** @return the number of grabs of Escape kept now (for the tests) */
	int escapeGrabCount() {
		return this.escapeGrabs.size();
	}

	/** Whether a widget is in this window (hidden or not), through its parents or the overlay that shows it. */
	private boolean holds(final Widget widget) {
		Widget up = widget;
		int depth = 0;
		while (up != null && depth++ < 256) {
			if (up == this) {
				return true;
			}
			if (up.isDisposed()) {
				return false;
			}
			up = up.displayParent();
		}
		return false;
	}

	// ========================================================================
	// Popover Manager
	// ========================================================================

	/**
	 * Get the popover manager for this window.
	 * @return the popover manager (never null)
	 */
	public PopoverManager getPopoverManager() {
		return this.popoverManager;
	}

	/**
	 * Get the tooltip manager for this window.
	 * @return the tooltip manager (never null)
	 */
	public TooltipManager getTooltipManager() {
		return this.tooltipManager;
	}

	/**
	 * Get the drag and drop of this window: the drags of its {@link DragSource}s, and the files and texts other
	 * programs drop on it.
	 * @return the drag manager (never null)
	 */
	public DragManager getDragManager() {
		return this.dragManager;
	}

	// ========================================================================
	// Widget Inspector
	// ========================================================================

	/**
	 * Get the widget inspector for this window.
	 * @return the widget inspector (never null)
	 */
	public WidgetInspector getWidgetInspector() {
		return this.widgetInspector;
	}

	// ========================================================================
	// Notification Manager
	// ========================================================================

	/**
	 * Set the notification manager for this window.
	 * @param manager the notification manager
	 */
	public void setNotificationManager(final NotificationManager manager) {
		this.notificationManager = manager;
		if (this.notificationManager != null) {
			this.notificationManager.onWindowChangeSize(this.size);
		}
	}

	/**
	 * The toasts of this window: {@code notifications().info(title, text)}. A {@link DefaultNotificationManager} is
	 * made the first time, unless one was set ({@link #setNotificationManager(NotificationManager)}).
	 * @return the notification manager (never null)
	 */
	public NotificationManager notifications() {
		if (this.notificationManager == null) {
			setNotificationManager(new DefaultNotificationManager());
		}
		return this.notificationManager;
	}

	// ========================================================================
	// Fluent API
	// ========================================================================

	/**
	 * Fluent method to make Tab, while nothing has the focus (or the window itself), give it to the first tab stop
	 * ({@link #setTabFromNothing}).
	 * @param focusFirst true for a form application
	 * @return this window for chaining
	 */
	public Window tabFromNothing(final boolean focusFirst) {
		setTabFromNothing(focusFirst);
		return this;
	}

	/**
	 * A window with a title, to fill with {@link #content(Widget)} and show with {@code app.show(window)}:
	 * {@code Window.create("Users").size(800, 600).content(screen)}.
	 * @param title the title of the application while it is shown
	 * @return a new window
	 */
	public static Window create(final String title) {
		return new Window().title(title);
	}

	/**
	 * The size the window of the system takes when this window is shown ({@code EwolContext.show}), in logical pixels,
	 * multiplied by the UI scale at that moment ({@code size(480, 240)} at a scale of 1.5 opens 720 x 360 pixels; a
	 * later {@code Ewol.setUiScale} grows the content, not the window); the user may resize it afterwards. An
	 * application that offers several scales at run time sizes the window for the largest one (the content needs its
	 * size times the scale), or puts the content in a ScrollView, or calls {@code Ewol.getContext().setSize} after
	 * {@code setUiScale}. None by default: the size of the platform.
	 * @param width the width
	 * @param height the height
	 * @return this window for chaining
	 */
	public Window size(final float width, final float height) {
		setWidth(width);
		setHeight(height);
		return this;
	}

	/**
	 * Fluent method to set window title.
	 * @param title the window title
	 * @return this windows for chaining
	 */
	public Window title(final String title) {
		setTitle(title);
		return this;
	}

	/**
	 * Fluent method to set the content widget.
	 * @param widget the main widget
	 * @return this windows for chaining
	 */
	public Window content(final Widget widget) {
		setContent(widget);
		return this;
	}

	/**
	 * Fluent method to set notification manager.
	 * @param manager the notification manager
	 * @return this windows for chaining
	 */
	public Window notificationManager(final NotificationManager manager) {
		setNotificationManager(manager);
		return this;
	}

	@Override
	public void requestRedrawTree() {
		super.requestRedrawTree();
		if (this.subWidget != null) {
			this.subWidget.requestRedrawTree();
		}
		for (final FloatingPanel it : this.floatingPanels) {
			it.requestRedrawTree();
		}
		for (final Widget it : this.popUpWidgetList) {
			if (it != null) {
				it.requestRedrawTree();
			}
		}
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Window onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Window onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Window id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Window tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Window tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Window shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Window visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Window grow() {
		super.grow();
		return this;
	}

	@Override
	public Window grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Window stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Window stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Window align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Window minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Window minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Window minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Window maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Window maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Window maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Window width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Window height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Window widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Window heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Window clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Window clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Window focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Window tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Window style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Window disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Window cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
