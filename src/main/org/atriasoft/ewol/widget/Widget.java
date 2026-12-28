/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.time.Duration;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import org.atriasoft.ewol.internal.LayoutFacts;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.Gradient;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.ewol.resource.OwnedResources;
import org.atriasoft.ewol.theme.Contrast;
import org.atriasoft.ewol.theme.CursorNames;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeKeys;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.meta.TooltipManager;
import org.atriasoft.gale.context.ClipboardList;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.render.PixelRect;
import org.atriasoft.gale.resource.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Widget class is the main widget interface, it has so me generic properties:
 * :** known his parent
 * :** Can be display at a special position with a special scale
 * :** Can get focus
 * :** Receive Event (keyboard / mouse / ...)
 *
 */
public class Widget extends EwolObject {
	private static final Logger LOGGER = LoggerFactory.getLogger(Widget.class);
	/** The package of the widgets a theme names by their class (see {@link #getStyle()}). */
	private static final String EWOL_PACKAGE = "org.atriasoft.ewol.";
	/** How many widgets {@link #every} climbs to find the window before it takes the widget as not displayed. */
	private static final int MAX_DISPLAY_DEPTH = 256;
	/** The climb of {@link #every} hit {@link #MAX_DISPLAY_DEPTH}: logged once for the whole application. */
	private static boolean displayDepthLogged = false;
	/** Every held key repeats (a game view); off, only the keys that edit or move do (see getKeyboardRepeat). */
	private boolean allowRepeatKeyboardEvent = false;
	/** The cursor the application gave the widget (null: the theme's, see {@link #getCursorAt(Vector2f)}). */
	private Cursor propertyCursor = null;
	private final CompositingDrawing drawDebugBorder = null;
	private boolean hasFocus = false;
	/** The focus came from a click (kept when a menu or a dialog gives it back): see {@link #hidesFocusRingOnPointer()}. */
	private boolean focusFromPointer = false;
	/** Stack trace captured at widget creation for source inspection */
	private final StackTraceElement[] creationTrace;
	/** Maximum number of mouse events supported [0..3] */
	private int limitMouseEvent = 3;
	/** A shortcut of the widget ({@link #shortcut(String, Runnable)}) and what it runs. */
	private record Shortcut(EventShortCut keys, Runnable action, String name) {
	}

	private final List<Shortcut> localShortcut = new ArrayList<>();
	/**
	 * The resources this widget created or kept (color files...), released when it is collected; built at the first
	 * one.
	 */
	private OwnedResources ownedResources = null;
	/** The listeners of the events of this widget ({@link #subscribe}), by event; built at the first one. */
	private Map<WidgetEvent<?>, List<Listener>> listeners = null;
	/** The timers of {@link #every}: held by the widget alone (the loop knows them weakly); built at the first one. */
	private List<Subscription> timers = null;
	/** The name of the theme style chosen for this widget, null for the one of its class. */
	private String propertyStyle = null;
	/** The style of the theme this widget takes, resolved for {@link #cachedStyleGeneration}. */
	private Style cachedStyle = null;
	private long cachedStyleGeneration = -1;
	/** The implicit style name {@link #cachedStyle} was resolved with. */
	private String cachedImplicitStyleName = null;
	/** The theme generation this widget was last drawn with (see {@link #consumeRedraw()}). */
	private long drawnThemeGeneration = -1;
	/** The widget takes no input and is drawn in its disabled state (and so are its children). */
	private boolean propertyDisabled = false;
	/**
	 * The text of the tooltip, null for none: the only thing a widget keeps of it (the card is built when it is shown).
	 */
	private String propertyTooltip = null;
	/** The bold first line of the tooltip, null for none. */
	private String propertyTooltipTitle = null;
	/** The widget was taken out of its parent (and not put back): no tooltip for it or what it holds. */
	boolean detached = false;
	/** The {@link FocusScope} made on this widget (kept by it), null before {@link FocusScope#of}. */
	FocusScope focusScope = null;

	protected Vector2f maxSize = Vector2f.MAX_VALUE;
	protected Vector2f minSize = Vector2f.ZERO;
	private boolean needRegenerateDisplay = true;
	/** The focus ring of the keyboard, drawn after the layer of the widget (null until the ring first shows). */
	private CompositingGC focusRingLayer = null;
	/** Whether the ring layer was built with the ring shown. */
	private boolean focusRingBuilt = false;
	/** How far the ring of the layer reaches outside the widget, whole pixels (0: no ring). */
	private float focusRingReach = 0.0f;
	/** The widget whose ring was noted while its layer is drawn, drawn after it (one focus: one ring at most). */
	private static Widget pendingRing = null;
	/** The clip of the ring noted. */
	private static DrawProperty pendingRingClip = null;
	protected Vector2f offset = Vector2f.ZERO;
	protected Vector2f origin = Vector2f.ZERO;
	boolean propertyCanFocus = false;
	/**
	 * Tab and Shift+Tab stop on this widget (a field, a button, a list): see {@link #isTabStop()}. Off by
	 * default, so that a widget of an application that takes the focus (a game view) never loses Tab to a traversal.
	 */
	boolean propertyTabStop = false;
	/** Share of the free space along the axis of the parent (0: the natural size). */
	float propertyGrow = 0.0f;
	/** The widget takes the whole slot across the axis of the parent. */
	boolean propertyStretch = false;
	/** Where the widget sits in its slot, null for the alignment its parent gives its children. */
	private Alignment propertyAlign = null;
	boolean propertyHide = false;
	/** What the layout knows of this widget. */
	final LayoutPass.State layoutState = new LayoutPass.State();
	/** Least size, in logical pixels (0: the size of the content). */
	private float propertyMinWidth = 0.0f;
	private float propertyMinHeight = 0.0f;
	/** Largest size, in logical pixels ({@link Float#MAX_VALUE}: none). */
	private float propertyMaxWidth = Float.MAX_VALUE;
	private float propertyMaxHeight = Float.MAX_VALUE;
	/** Fixed size, in logical pixels (0: none). */
	private float propertyWidth = 0.0f;
	private float propertyHeight = 0.0f;
	/** Size in percent of the slot the parent hands out (0: none). */
	private float propertyWidthPercent = 0.0f;
	private float propertyHeightPercent = 0.0f;
	/** The 0x0 warning of the debug mode was given for this widget (once). */
	private boolean zeroSizeWarned = false;
	/** The pointer is over the widget ({@link #isHovered()}), set by the widget manager after each move. */
	private boolean pointerOver = false;

	protected Vector2f size = Vector2f.VALUE_16;
	float zoom = 1.0f;

	/**
	 * Constructor of the widget classes
	 * @return (no exception generated (not managed in embedded platform))
	 */
	public Widget() {
		UiLoop.checkThread(this, "built");
		this.creationTrace = Thread.currentThread().getStackTrace();
	}

	/**
	 * Take ownership of a resource created or kept for this widget (a color
	 * file...): it is released when the widget is collected by the garbage
	 * collector, the only end of a widget (one taken out of the tree can be put
	 * back).
	 * @param resource The resource (null accepted).
	 * @return {@code resource}.
	 */
	protected final <T extends Resource> T own(final T resource) {
		if (resource == null) {
			return null;
		}
		if (this.ownedResources == null) {
			this.ownedResources = new OwnedResources(this);
		}
		return this.ownedResources.own(resource);
	}

	/**
	 * Release now a resource owned by this widget, replaced by another one.
	 * @param resource The resource replaced (null accepted).
	 */
	protected final void releaseOwned(final Resource resource) {
		if (this.ownedResources != null) {
			this.ownedResources.releaseOwned(resource);
		}
	}

	// ========================================================================
	// Events: onX(...), subscribe(...), emit(...)
	// ========================================================================

	/**
	 * The keyboard focus came into the widget: it, or a widget under it, got the focus while none of them had it (a
	 * move of the focus between the widgets under it tells nothing).
	 */
	public static final WidgetEvent<Void> FOCUS = WidgetEvent.of(Widget.class, "FOCUS");
	/** The keyboard focus went out of the widget: neither it nor a widget under it has the focus any more. */
	public static final WidgetEvent<Void> BLUR = WidgetEvent.of(Widget.class, "BLUR");

	/**
	 * Add a listener of {@link #FOCUS}, called each time the keyboard focus comes into the widget (it, or a widget
	 * under it: a {@code NumberField} gets it when its entry does). It lives as long as the widget, with nothing to
	 * keep; {@code subscribe(FOCUS, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Widget onFocus(final Runnable listener) {
		subscribe(FOCUS, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #BLUR}, called each time the keyboard focus goes out of the widget (see
	 * {@link #onFocus(Runnable)}).
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Widget onBlur(final Runnable listener) {
		subscribe(BLUR, listener);
		return this;
	}

	/** The focus came into (true) or went out of (false) this widget; called by the focus manager of ewol. */
	void focusWithinChanged(final boolean within) {
		emit(within ? FOCUS : BLUR);
	}

	/** A listener of an event of this widget; {@code active} goes false when it is removed (even during an emit). */
	private static final class Listener {
		private final Consumer<Object> callback;
		private boolean active = true;

		Listener(final Consumer<Object> callback) {
			this.callback = callback;
		}
	}

	/**
	 * Listen to an event of this widget without value, until {@link Subscription#unsubscribe()}. The {@code onX(...)}
	 * methods of the widgets are the usual way ({@code button.onClick(...)}): this one is for a listener that has to
	 * stop before the widget goes. Like them, the listener lives as long as the widget, with nothing to keep, and is
	 * called on the UI thread, for what the user did only (a setter never emits).
	 * @param event an event of this widget ({@code Button.CLICK}...)
	 * @param listener the listener
	 * @return the subscription that removes the listener
	 * @throws IllegalArgumentException when the event is not one of this widget, or a value is null
	 * @throws IllegalStateException when the widget is destroyed (the listener would never run)
	 */
	public final Subscription subscribe(final WidgetEvent<Void> event, final Runnable listener) {
		checkListener(event, listener);
		return addListener(event, (final Object value) -> listener.run());
	}

	/**
	 * Listen to an event of this widget, until {@link Subscription#unsubscribe()}. The {@code onX(...)} methods of the
	 * widgets are the usual way ({@code slider.onChange(...)}): this one is for a listener that has to stop before the
	 * widget goes. Like them, the listener lives as long as the widget, with nothing to keep, and is called on the UI
	 * thread, for what the user did only (a setter never emits).
	 * @param event an event of this widget ({@code Slider.CHANGE}...)
	 * @param listener the listener, given the value of the event
	 * @param <V> the value of the event
	 * @return the subscription that removes the listener
	 * @throws IllegalArgumentException when the event is not one of this widget, or a value is null
	 * @throws IllegalStateException when the widget is destroyed (the listener would never run)
	 */
	@SuppressWarnings("unchecked")
	public final <V> Subscription subscribe(final WidgetEvent<V> event, final Consumer<? super V> listener) {
		checkListener(event, listener);
		return addListener(event, (final Object value) -> listener.accept((V) value));
	}

	private void checkListener(final WidgetEvent<?> event, final Object listener) {
		final String who = getClass().getSimpleName();
		if (event == null) {
			throw new IllegalArgumentException(who + ": the event is null");
		}
		if (listener == null) {
			throw new IllegalArgumentException(who + ": the listener of " + event + " is null");
		}
		if (!event.isEventOf(this)) {
			throw new IllegalArgumentException(event + " is an event of " + event.getOwner().getSimpleName() + ", not of "
					+ who + ": give one of the event constants of " + who + " or of a class above it");
		}
		if (isDisposed()) {
			throw new IllegalStateException(who + " is destroyed: a listener of " + event
					+ " added now would never run; build a new widget");
		}
	}

	private Subscription addListener(final WidgetEvent<?> event, final Consumer<Object> callback) {
		if (this.listeners == null) {
			this.listeners = new IdentityHashMap<>();
		}
		final Listener listener = new Listener(callback);
		this.listeners.computeIfAbsent(event, key -> new ArrayList<>()).add(listener);
		return () -> {
			listener.active = false;
			if (this.listeners != null) {
				final List<Listener> list = this.listeners.get(event);
				if (list != null) {
					list.remove(listener);
				}
			}
		};
	}

	/**
	 * Run an action on the UI thread every period, for this widget: a widget that refreshes itself (a clock, a view
	 * that animates: {@code widget.every(Duration.ofMillis(100), widget::requestRedraw)}). The widget holds the timer, as
	 * it holds its listeners, and the loop holds it only weakly: nothing keeps the widget alive for its timer, a widget
	 * nobody holds any more is collected with it, and {@code dispose()} stops it. The action runs only while the widget
	 * is in the window that is displayed (and itself and what holds it are visible): out of it (taken out of its parent,
	 * its window not shown, hidden) the timer waits, and runs again, once, at the first frame after the widget is back.
	 * A widget that its container does not display ({@link #displaysChild(Widget)}: a page of a pager that is not
	 * selected) is not displayed, and a widget in an overlay (a {@code Dialog}, a {@code Menu}, a {@code Popover}...) is
	 * while the overlay is shown. Same rules as
	 * {@link org.atriasoft.ewol.Ewol#every(Duration, Runnable)}: first run one period from now, {@code Duration.ZERO}
	 * runs at every frame, a late frame runs it once, an action that throws is logged once and its timer goes on, but for
	 * one that throws ten times in a row, which is stopped.
	 *
	 * <p>For what lives as long as the application (a clock in the title bar, a poll of a server) use
	 * {@code Ewol.every}: it holds its action and runs until {@code unsubscribe()}, whatever happens to the widgets.</p>
	 * @param period the time between two runs, zero for every frame
	 * @param action what to run on the UI thread (not null); it may use this widget freely
	 * @return the subscription that stops the timer before the widget goes
	 * @throws IllegalArgumentException for a null or negative period, or a null action
	 * @throws IllegalStateException when the widget is destroyed (the timer would never run)
	 */
	public final Subscription every(final Duration period, final Runnable action) {
		if (isDisposed()) {
			throw new IllegalStateException(getClass().getSimpleName() + " is destroyed: a timer started now would never "
					+ "run; build a new widget");
		}
		UiLoop.checkThread(this, "changed");
		final Subscription timer = UiLoop.everyWhileShown(period, action, this::isInDisplayedWindow);
		if (this.timers == null) {
			this.timers = new ArrayList<>();
		}
		this.timers.add(timer);
		return () -> {
			timer.unsubscribe();
			if (this.timers != null) {
				this.timers.remove(timer);
			}
		};
	}

	/**
	 * @return whether this widget is in the window that is displayed: neither it nor a widget that holds it is
	 *         destroyed, hidden or taken out of its parent, every widget on the way up shows the one below it
	 *         ({@link #displaysChild(Widget)}), and the top of the chain is the current window. The way up is
	 *         {@link #displayParent()}: the parent, or the overlay an overlay's frame is shown by
	 */
	final boolean isInDisplayedWindow() {
		Widget widget = this;
		int depth = 0;
		while (widget != null && depth++ < MAX_DISPLAY_DEPTH) {
			if (widget.propertyHide || widget.isDisposed() || widget.detached) {
				return false;
			}
			if (widget instanceof final Window window) {
				return window == EwolObject.getContext().getWindow();
			}
			final Widget up = widget.displayParent();
			if (up != null && !up.displaysChild(widget)) {
				return false;
			}
			widget = up;
		}
		if (widget != null && !displayDepthLogged) {
			displayDepthLogged = true;
			LOGGER.warn("{} is nested more than {} widgets deep: it is taken as not displayed, so the timers of Widget.every "
					+ "of the widgets under it wait (a loop in the tree?). Logged once.", getClass().getSimpleName(),
					MAX_DISPLAY_DEPTH);
		}
		return false;
	}

	/**
	 * The widget that holds this one for the question "is it in the displayed window": the parent by default. An
	 * overlay that draws a frame without making it its child (the popup box of a {@code Popover}, a {@code Menu}, a
	 * {@code SelectPopup}) gives the frame the overlay here, and the overlay gives the window it is shown over, or null
	 * when it is not shown. Used by {@link #every(Duration, Runnable)}; nothing else.
	 * @return the widget this one is displayed by, null for none
	 */
	protected Widget displayParent() {
		return getParentWidget();
	}

	/**
	 * Whether this widget displays a child at the moment: true by default. A container that shows one child at a
	 * time (the pages of a pager) answers false for the others, whose timers then wait.
	 * @param child a widget whose {@link #displayParent()} is this one
	 * @return true when the child is displayed
	 */
	protected boolean displaysChild(final Widget child) {
		return true;
	}

	/** Stop every timer of {@link #every}: the widget is destroyed. */
	private void stopTimers() {
		if (this.timers == null) {
			return;
		}
		for (final Subscription timer : new ArrayList<>(this.timers)) {
			timer.unsubscribe();
		}
		this.timers = null;
	}

	/**
	 * Call the listeners of an event without value, in the order they were added. For a change the user made (input
	 * handling), never for a setter: {@code onChange} reports what the user did, and a setter never emits.
	 * @param event an event of this widget
	 */
	protected final void emit(final WidgetEvent<Void> event) {
		emitValue(event, null);
	}

	/**
	 * Call the listeners of an event, in the order they were added. For a change the user made (input handling), never
	 * for a setter: {@code onChange} reports what the user did, and a setter never emits.
	 * @param event an event of this widget
	 * @param value the value given to the listeners
	 * @param <V> the value of the event
	 */
	protected final <V> void emit(final WidgetEvent<V> event, final V value) {
		emitValue(event, value);
	}

	private void emitValue(final WidgetEvent<?> event, final Object value) {
		if (this.listeners == null) {
			return;
		}
		final List<Listener> list = this.listeners.get(event);
		if (list == null || list.isEmpty()) {
			return;
		}
		for (final Listener listener : list.toArray(new Listener[0])) {
			if (listener.active) {
				listener.callback.accept(value);
			}
		}
	}

	/**
	 * @param event an event of this widget
	 * @return whether a listener waits for it (to skip the work of an emission nobody listens to)
	 */
	protected final boolean hasListener(final WidgetEvent<?> event) {
		if (this.listeners == null) {
			return false;
		}
		final List<Listener> list = this.listeners.get(event);
		return list != null && !list.isEmpty();
	}

	/** Remove every listener: the widget is destroyed. */
	private void clearListeners() {
		if (this.listeners == null) {
			return;
		}
		for (final List<Listener> list : this.listeners.values()) {
			for (final Listener listener : list) {
				listener.active = false;
			}
		}
		this.listeners = null;
	}

	/**
	 * Widget author: calculate the least and the largest size of the widget, its content alone: the sizes the
	 * application asks for ({@link #minWidth}, {@link #width}...) are applied by {@link #getMeasuredMinSize()} and
	 * {@link #getMeasuredMaxSize()}. Sizes are in pixels of the screen: a length in logical pixels goes through
	 * {@link #px(float)}.
	 */
	protected void measure() {
		this.minSize = Vector2f.ZERO;
		this.maxSize = Vector2f.MAX_VALUE;
		requestRedraw();
	}

	// ========================================================================
	// Units: logical pixels and the UI scale
	// ========================================================================

	/**
	 * A length in logical pixels (what an application, a theme or a widget gives) in pixels of the screen: times the
	 * UI scale ({@link Ewol#setUiScale(float)}). The layout and the drawing work in pixels of the screen.
	 * @param logical the length in logical pixels ({@link Float#MAX_VALUE} stays "no limit")
	 * @return the length in pixels of the screen
	 */
	protected static float px(final float logical) {
		if (logical >= Float.MAX_VALUE / 64.0f) {
			return Float.MAX_VALUE;
		}
		return logical * Ewol.getUiScale();
	}

	/**
	 * {@link #px(float)} on both axes.
	 * @param logical the size in logical pixels
	 * @return the size in pixels of the screen
	 */
	protected static Vector2f px(final Vector2f logical) {
		return new Vector2f(px(logical.x()), px(logical.y()));
	}

	/**
	 * {@link #px(float)} on each side.
	 * @param logical the insets in logical pixels
	 * @return the insets in pixels of the screen
	 */
	protected static Insets px(final Insets logical) {
		final float scale = Ewol.getUiScale();
		return new Insets(logical.top() * scale, logical.right() * scale, logical.bottom() * scale,
				logical.left() * scale);
	}

	/**
	 * {@link #px(float)} on each corner.
	 * @param logical the radius in logical pixels
	 * @return the radius in pixels of the screen
	 */
	protected static BorderRadius px(final BorderRadius logical) {
		final float scale = Ewol.getUiScale();
		return new BorderRadius(logical.topLeft() * scale, logical.topRight() * scale,
				logical.bottomRight() * scale, logical.bottomLeft() * scale);
	}

	// ========================================================================
	// Layout: the slot a parent hands out
	// ========================================================================

	/**
	 * The least size on one axis: the content's, raised to the minimum the application asks for and lowered to its
	 * maximum (the minimum wins over the maximum); a fixed size wins over all.
	 */
	private float constrainedMin(final float content, final float minimum, final float maximum, final float fixed) {
		if (fixed > 0.0f) {
			return px(fixed);
		}
		final float min = px(minimum);
		return Math.max(min, Math.min(content, px(maximum)));
	}

	/** The largest size on one axis: the content's, lowered to the maximum the application asks for. */
	private float constrainedMax(final float content, final float leastSize, final float maximum, final float fixed) {
		if (fixed > 0.0f) {
			return px(fixed);
		}
		return Math.max(leastSize, Math.min(content, px(maximum)));
	}

	/**
	 * Lay this widget out in a slot its parent hands out (INTERNAL: the containers call it). On an axis where
	 * {@code fillX} / {@code fillY} is set, the widget takes the whole slot, else its natural (least) size; a percent
	 * of the slot ({@link #widthPercent(float)}) wins over both; its least and largest sizes always hold. It is then
	 * placed in the slot by its alignment, or by {@code inherited} when it has none.
	 * @param slotOrigin the bottom left corner of the slot, in window coordinates
	 * @param slotSize the size of the slot
	 * @param fillX take the whole width of the slot
	 * @param fillY take the whole height of the slot
	 * @param inherited the alignment the parent gives its children
	 */
	protected void layoutInSlot(final Vector2f slotOrigin, final Vector2f slotSize, final boolean fillX,
			final boolean fillY, final Alignment inherited) {
		if (this.propertyHide && LayoutPass.isRunning()) {
			// placed when it shows
			return;
		}
		final Vector2f size = new Vector2f(wholePixels(extentIn(slotSize.x(), true, fillX)),
				wholePixels(extentIn(slotSize.y(), false, fillY)));
		final Vector2f origin = slotOrigin.add(getEffectiveAlign(inherited).offset(slotSize.less(size)));
		setOrigin(origin.clipInteger());
		setSize(size);
		LayoutPass.place(this);
	}

	// ========================================================================
	// The surface of a widget author: a container that holds children lays them out with these (a child is another
	// widget: its protected methods are not reachable from a subclass in another package)
	// ========================================================================

	/**
	 * Measure a child: its least and largest sizes ({@link #getMeasuredMinSize()}, {@link #getMeasuredMaxSize()}),
	 * from its own children up. A container measures its children in its own {@link #measure()}.
	 * @param child a child of this widget
	 */
	protected static void measureChild(final Widget child) {
		LayoutPass.measure(child);
	}

	/**
	 * Place a child: its origin (from the bottom left of the window, y up), its size, then its own layout
	 * ({@link #onLayout()}). A container places its children in its own {@link #onLayout()}, after measuring them.
	 * @param child a child of this widget
	 * @param origin its bottom left corner, in pixels of the screen
	 * @param size its size, in pixels of the screen
	 */
	protected static void placeChild(final Widget child, final Vector2f origin, final Vector2f size) {
		child.setOrigin(origin);
		child.setSize(size);
		LayoutPass.place(child);
	}

	/**
	 * Place a child in a slot by the layout model: it fills the slot along an axis where it is told to, else keeps
	 * its measured size there and sits in the slot by its {@code align} (or the one of the container).
	 * @param child a child of this widget
	 * @param slotOrigin the bottom left corner of the slot, in pixels of the screen
	 * @param slotSize the size of the slot
	 * @param fillX whether the child fills the slot across
	 * @param fillY whether the child fills the slot up
	 * @param inherited the alignment of the container, for a child that has none
	 */
	protected static void placeChildInSlot(final Widget child, final Vector2f slotOrigin, final Vector2f slotSize, final boolean fillX,
			final boolean fillY, final Alignment inherited) {
		child.layoutInSlot(slotOrigin, slotSize, fillX, fillY, inherited);
	}

	/**
	 * Draw a child (its own drawing, then its children's), within the limits given.
	 * @param child a child of this widget
	 * @param displayProp the limits of the drawing (the one this widget got, or narrower with {@code withLimit})
	 */
	protected static void drawChild(final Widget child, final DrawProperty displayProp) {
		child.systemDraw(displayProp);
	}

	/**
	 * Let a child build again what it draws, when it asked for it ({@link #requestRedraw()}), and its children.
	 * @param child a child of this widget
	 */
	protected static void regenerateChild(final Widget child) {
		child.systemRegenerateDisplay();
	}

	/**
	 * The widget that receives the mouse at a position, among a child and what it holds (what a container asks of each
	 * child in its own {@link #getWidgetAtPos(Vector2f)}).
	 * @param child a child of this widget
	 * @param pos absolute position in the window, in pixels of the screen
	 * @return the widget found, null if none (a child that is hidden or transparent to the mouse)
	 */
	protected static Widget hitChild(final Widget child, final Vector2f pos) {
		return child.getWidgetAtPos(pos);
	}

	/** What ewol itself calls on a widget from another package: {@link org.atriasoft.ewol.internal.WidgetInternals}. */
	private static final class Internals implements WidgetInternals.Access {
		@Override
		public void measure(final Widget widget) {
			LayoutPass.measure(widget);
		}

		@Override
		public void onLayout(final Widget widget) {
			LayoutPass.place(widget);
		}

		@Override
		public void lookChanged() {
			LayoutPass.lookChanged();
		}

		@Override
		public void layoutWhole(final Window window) {
			LayoutPass.whole(window);
		}

		@Override
		public void layoutChanged(final Window window) {
			LayoutPass.changed(window);
			LayoutPass.ahead(window);
		}

		@Override
		public void windowReplaced() {
			LayoutPass.windowReplaced();
		}

		@Override
		public void setSize(final Widget widget, final Vector2f size) {
			widget.setSize(size);
		}

		@Override
		public void setOrigin(final Widget widget, final Vector2f origin) {
			widget.setOrigin(origin);
		}

		@Override
		public void setOffset(final Widget widget, final Vector2f offset) {
			widget.setOffset(offset);
		}

		@Override
		public void layoutInSlot(final Widget widget, final Vector2f slotOrigin, final Vector2f slotSize, final boolean fillX,
				final boolean fillY, final Alignment inherited) {
			widget.layoutInSlot(slotOrigin, slotSize, fillX, fillY, inherited);
		}

		@Override
		public void systemDraw(final Widget widget, final DrawProperty displayProp) {
			widget.systemDraw(displayProp);
		}

		@Override
		public void systemRegenerateDisplay(final Widget widget) {
			widget.systemRegenerateDisplay();
		}

		@Override
		public boolean systemEventInput(final Widget widget, final InputSystem event) {
			if (event.event().status() == KeyStatus.move) {
				// the start of a chain: the last one of a move of the hover pointer is the widget under it
				widget.getWidgetManager().hoverMoveGiven(widget);
			}
			return widget.systemEventInput(event);
		}

		@Override
		public boolean systemEventEntry(final Widget widget, final EntrySystem event) {
			return widget.systemEventEntry(event);
		}

		@Override
		public boolean consumeRedraw(final Widget widget) {
			return widget.consumeRedraw();
		}

		@Override
		public boolean setFocus(final Widget widget) {
			return widget.setFocus();
		}

		@Override
		public boolean onEventShortCut(final Widget widget, final KeySpecial special, final Character unicodeValue, final KeyKeyboard kbMove,
				final boolean isDown) {
			return widget.onEventShortCut(special, unicodeValue, kbMove, isDown);
		}

		@Override
		public boolean editsTextWith(final Widget widget, final KeySpecial special, final Character unicodeValue,
				final KeyKeyboard kbMove) {
			return widget.editsTextWith(special, unicodeValue, kbMove);
		}

		@Override
		public boolean offerKey(final Widget focused, final Widget top, final EventEntry event) {
			final List<Widget> path = new ArrayList<>();
			Widget widget = focused;
			while (widget != null && widget != top) {
				path.add(widget);
				widget = widget.getParentWidget();
			}
			if (widget == null) {
				return false;
			}
			for (final Widget it : path) {
				if (!it.isDisabled() && it.onEventEntry(event)) {
					return true;
				}
			}
			return false;
		}

		@Override
		public boolean captureKey(final Widget widget, final EventEntry event) {
			// every key of the focused widget, before the shortcuts and the window use it
			widget.keyArrives(event);
			if (!widget.capturesKeys() || widget.isDisabled()) {
				return false;
			}
			final boolean taken = widget.onEventEntry(event);
			// every press is the widget's; a release it does not take (a key held before it captured) goes the usual
			// way: the release always reaches the window
			return event.status() == KeyStatus.down || taken;
		}

		@Override
		public Vector2f rowClickPoint(final Widget widget, final Object row) {
			return widget.rowClickPoint(row);
		}

		@Override
		public void sysDraw(final Window window) {
			window.sysDraw();
		}

		@Override
		public boolean systemEventWindowShortCut(final Window window, final KeySpecial special, final Character unicodeValue,
				final KeyKeyboard kbMove, final boolean isDown) {
			return window.systemEventWindowShortCut(special, unicodeValue, kbMove, isDown);
		}

		@Override
		public boolean isUnderPopup(final Window window, final Widget widget) {
			return window.isUnderPopup(widget);
		}

		@Override
		public boolean systemEventAncestorShortCut(final Window window, final Widget focused, final KeySpecial special,
				final Character unicodeValue, final KeyKeyboard kbMove, final boolean isDown) {
			return window.systemEventAncestorShortCut(focused, special, unicodeValue, kbMove, isDown);
		}

		@Override
		public void onEventClipboard(final Widget widget, final ClipboardList clipboard) {
			widget.onEventClipboard(clipboard);
		}

		@Override
		public Widget getWidgetAtPos(final Widget widget, final Vector2f pos) {
			return widget.getWidgetAtPos(pos);
		}

		@Override
		public Cursor cursorAt(final Widget widget, final Vector2f pos) {
			return widget.resolveCursor(pos);
		}

		@Override
		public Widget getTooltipOwner(final Widget widget) {
			return widget.getTooltipOwner();
		}

		@Override
		public Widget getWidgetAtPosForInspection(final Window window, final Vector2f pos) {
			return window.getWidgetAtPosForInspection(pos);
		}

		@Override
		public void focusAfterLayerClosed(final Window window, final Widget layer, final Widget before) {
			window.focusAfterLayerClosed(layer, before);
		}

		@Override
		public void addPopup(final Window window, final Widget popup, final boolean keepsOwnerFocus) {
			window.addPopup(popup, keepsOwnerFocus);
		}

		@Override
		public boolean removePopup(final Window window, final Widget popup) {
			return window.removePopup(popup);
		}

		@Override
		public List<Widget> treeChildren(final Widget widget) {
			return widget.treeChildren();
		}

		@Override
		public Widget parentOf(final Widget widget) {
			return widget.getParentObject() instanceof final Widget parent ? parent : null;
		}

		@Override
		public LayoutFacts layoutFacts(final Widget widget) {
			return widget.layoutFacts();
		}

		@Override
		public void drawPendingFocusRing() {
			Widget.drawPendingFocusRing();
		}

		@Override
		public boolean isInDisplayedWindow(final Widget widget) {
			return widget.isInDisplayedWindow();
		}

		@Override
		public Subscription watchPresses(final Window window, final Widget owner, final Consumer<Vector2f> listener) {
			return window.watchPresses(owner, listener);
		}

		@Override
		public void pressed(final Window window, final Vector2f pos) {
			window.pressed(pos);
		}

		@Override
		public Subscription grabEscape(final Window window, final Widget owner, final Runnable action) {
			return window.grabEscape(owner, action);
		}

		@Override
		public boolean escapeKey(final Window window, final boolean pressed) {
			return window.escapeKey(pressed);
		}

		@Override
		public boolean escapeHeld(final Window window) {
			return window.escapeHeld();
		}
	}

	static {
		WidgetInternals.register(new Internals());
	}

	/**
	 * A size in whole pixels, never under the size measured (a text 63.7 pixels wide gets 64, not 63: its last glyph
	 * is not cut).
	 * @param value the size measured
	 * @return the whole pixels that hold it
	 */
	protected static float wholePixels(final float value) {
		return (float) Math.ceil(value - 0.01f);
	}

	/**
	 * The size this widget takes on one axis in a slot of {@code slot} pixels (INTERNAL).
	 * @param slot the size of the slot on that axis
	 * @param horizontal the axis: true for the width
	 * @param fill take the whole slot (else the natural size)
	 * @return the size, within the least and the largest sizes
	 */
	float extentIn(final float slot, final boolean horizontal, final boolean fill) {
		final Vector2f min = getMeasuredMinSize();
		final Vector2f max = getMeasuredMaxSize();
		final float least = horizontal ? min.x() : min.y();
		final float largest = Math.max(least, horizontal ? max.x() : max.y());
		final float percent = horizontal ? getWidthPercent() : getHeightPercent();
		float value = least;
		if (percent > 0.0f) {
			value = slot * percent / 100.0f;
		} else if (fill) {
			value = slot;
		}
		return Math.min(largest, Math.max(least, value));
	}

	/**
	 * The alignment of this widget in its slot: its own, else the one its parent gives its children.
	 * @param inherited the alignment the parent gives its children
	 * @return the alignment used
	 */
	Alignment getEffectiveAlign(final Alignment inherited) {
		if (getAlign() != null) {
			return getAlign();
		}
		return inherited != null ? inherited : Alignment.CENTER;
	}

	/**
	 * The alignment of this widget's content in its own area (a label's text): its own, else the one its parent gives
	 * its children, else centered.
	 * @return the alignment of the content
	 */
	protected Alignment getContentAlign() {
		if (getAlign() != null) {
			return getAlign();
		}
		final Widget up = getParentWidget();
		return up != null ? up.getChildAlign() : Alignment.CENTER;
	}

	/**
	 * The alignment this container gives the children that have none: its own {@link #align}, else its default
	 * ({@link #getDefaultChildAlign()}).
	 * @return the alignment of the children
	 */
	protected Alignment getChildAlign() {
		return getAlign() != null ? getAlign() : getDefaultChildAlign();
	}

	/**
	 * The alignment of the children when the container has no {@link #align} of its own: centered here; a row puts
	 * its children on the left, a column at the top left.
	 * @return the default alignment of the children
	 */
	protected Alignment getDefaultChildAlign() {
		return Alignment.CENTER;
	}

	/**
	 * Whether the widget fills a slot without an axis (a single child, a layer, a grid cell): it grows or stretches.
	 * @return true when it takes the whole slot
	 */
	boolean fillsSlot() {
		return getGrow() > 0.0f || isStretch();
	}

	/**
	 * In debug ({@link Ewol#isDebug()}), the widgets under {@code root} that are shown, hold something (children, or a
	 * size of their own) and were laid out at 0x0: a sign of a layout that gives them no room. Each is logged once.
	 * @param root the top of the tree to check
	 * @param out the widgets found are added to it
	 */
	static void collectEmptyWidgets(final Widget root, final List<Widget> out) {
		if (root == null || root.propertyHide) {
			return;
		}
		boolean hasContent = root.minSize.x() > 0.0f || root.minSize.y() > 0.0f;
		for (final Widget child : root.treeChildren()) {
			// a layout whose children are all hidden is rightly empty
			if (child != null && !child.propertyHide) {
				hasContent = true;
				break;
			}
		}
		if (hasContent && root.size.x() <= 0.0f && root.size.y() <= 0.0f) {
			out.add(root);
			if (!root.zeroSizeWarned) {
				root.zeroSizeWarned = true;
				LOGGER.warn("{} {} is laid out at 0x0 while it has content: its parent gives it no room (grow(), "
						+ "stretch() or a size would). Created at {}", root.getClass().getSimpleName(),
						root.getId() == null || root.getId().isEmpty() ? "#" + root.getUid() : "'" + root.getId() + "'",
						root.getSourceLocation());
			}
			return;
		}
		for (final Widget child : root.treeChildren()) {
			collectEmptyWidgets(child, out);
		}
	}

	protected void drawWidgetTree(final int level) {
		final StringBuilder space = new StringBuilder();
		for (int iii = 0; iii < level; ++iii) {
			space.append("    ");
		}
		LOGGER.info("{}[{}] name='{}' type={} o={}  s={} hide={}", space, getUid(), getId(),
				getClass().getCanonicalName(), this.origin, this.size, this.propertyHide);
	}

	/**
	 * The largest size of the widget, in pixels of the screen: the one of its content ({@link #measure()})
	 * within the sizes the application asks for. Never under {@link #getMeasuredMinSize()}.
	 * @return the largest size; what a parent reads to share its room (the whole range when hidden)
	 */
	public Vector2f getMeasuredMaxSize() {
		if (this.propertyHide) {
			return Vector2f.MAX_VALUE;
		}
		final Vector2f least = getMeasuredMinSize();
		return new Vector2f(constrainedMax(this.maxSize.x(), least.x(), this.propertyMaxWidth, this.propertyWidth),
				constrainedMax(this.maxSize.y(), least.y(), this.propertyMaxHeight, this.propertyHeight));
	}

	/**
	 * The least size of the widget, in pixels of the screen: the one of its content ({@link #measure()})
	 * raised to the minimum the application asks for and lowered to its maximum; a fixed size wins.
	 * @return the least size (0x0 when hidden); what a parent reads to share its room
	 */
	public Vector2f getMeasuredMinSize() {
		if (this.propertyHide) {
			return Vector2f.ZERO;
		}
		return measuredMinSizeShown();
	}

	/**
	 * The least size the widget would have shown, even while hidden (INTERNAL: a stack of pages measures the pages it
	 * hides, so that it keeps one size whichever page shows).
	 * @return the least size, as {@link #getMeasuredMinSize()} gives it for a shown widget
	 */
	final Vector2f measuredMinSizeShown() {
		return new Vector2f(
				constrainedMin(this.minSize.x(), this.propertyMinWidth, this.propertyMaxWidth, this.propertyWidth),
				constrainedMin(this.minSize.y(), this.propertyMinHeight, this.propertyMaxHeight, this.propertyHeight));
	}

	/**
	 * The cursor the application gave the widget with {@link #setCursor(Cursor)}.
	 * @return the cursor, null when the widget has none of its own (the {@code mouse-cursor} key of its style, if it
	 *         sets one, applies: {@link #getCursorAt(Vector2f)})
	 */
	public Cursor getCursor() {
		return this.propertyCursor;
	}

	/**
	 * The cursor to show while the pointer is at a position of the widget, from its own state alone: a disabled widget
	 * shows the arrow (or the {@code mouse-cursor} its style gives to the disabled state); else the cursor of the
	 * application ({@link #setCursor(Cursor)}); else the {@code mouse-cursor} of its style, read in its states (a button
	 * is a pointer, a text field a text cursor in the themes of ewol). A widget whose cursor depends on the position
	 * (the edge of a box, the bar of a split) overrides this, and calls {@code super} for the other positions.
	 * @param pos the position of the pointer, in the coordinates of the window
	 * @return the cursor, null when the widget has no say: the nearest parent that gives one decides, else the arrow
	 */
	protected Cursor getCursorAt(final Vector2f pos) {
		final Style style = getStyle();
		if (isDisabled()) {
			final List<Map<String, Object>> layers = style.layers(StyleState.DISABLED);
			for (int iii = layers.size() - 1; iii > 0; iii--) {
				final Object word = layers.get(iii).get(CursorNames.KEY);
				if (word instanceof final String text) {
					final Cursor named = CursorNames.parse(text);
					if (named != null) {
						return named;
					}
				}
			}
			return Cursor.arrow;
		}
		if (this.propertyCursor != null) {
			return this.propertyCursor;
		}
		return CursorNames.parse(style.text(CursorNames.KEY, getStyleState(), ""));
	}

	/**
	 * The cursor for a position, from this widget up to the parents (INTERNAL: the input manager reads it).
	 * @param pos the position of the pointer
	 * @return the cursor of the first widget that gives one, the arrow when none does
	 */
	final Cursor resolveCursor(final Vector2f pos) {
		Widget widget = this;
		while (widget != null) {
			final Cursor cursor = widget.getCursorAt(pos);
			if (cursor != null) {
				return cursor;
			}
			widget = widget.getParentWidget();
		}
		return Cursor.arrow;
	}

	/** The pointer is still and the cursor of a widget changed: show the cursor of what is under it again. */
	private void refreshCursor() {
		final EwolContext context = EwolObject.getContext();
		if (context != null) {
			context.refreshCursor();
		}
	}

	/**
	 * Whether the pointer is grabbed for this widget ({@link #grabCursor()}), whether gale applied the grab yet or not.
	 * @return true while this widget holds the pointer
	 */
	public boolean getGrabStatus() {
		final EwolContext context = EwolObject.getContext();
		return context != null && context.inputEventIsGrabbedBy(this);
	}

	/**
	 * Whether the widget gets the auto-repeat of every held key (a {@code down} with {@code repeat}); off by default.
	 * Without it, it gets the repeats of the keys that edit its text ({@link #editsTextWith}) and of the arrows, Page Up,
	 * Page Down and Tab only: the other keys (Space, Enter, Escape on a button, a list or a menu) act once per real press.
	 * @return true when every key held repeats
	 */
	public boolean getKeyboardRepeat() {
		return this.allowRepeatKeyboardEvent;
	}

	/**
	 * get the number of mouse event supported
	 * @return return the number of event that the mouse supported [0..3]
	 */
	public int getMaxClickCount() {
		return this.limitMouseEvent;
	}

	/**
	 * Get the source location where this widget was instantiated.
	 * Filters out framework stack frames to find user code.
	 * @return the first user-code StackTraceElement, or null if not found
	 */
	public StackTraceElement getSourceLocation() {
		if (this.creationTrace == null) {
			return null;
		}
		for (final StackTraceElement frame : this.creationTrace) {
			final String className = frame.getClassName();
			if (className.startsWith("java.")
					|| className.startsWith("jdk.")
					|| className.startsWith("sun.")
					|| className.startsWith("org.atriasoft.gale.")
					|| className.startsWith("org.atriasoft.ewol.")
					|| className.startsWith("org.atriasoft.esignal.")
					|| className.startsWith("org.atriasoft.etk.")
					|| className.startsWith("com.fasterxml.")) {
				continue;
			}
			if (!frame.isNativeMethod() && frame.getFileName() != null) {
				return frame;
			}
		}
		return null;
	}

	/**
	 * get the offset property of the widget.
	 * @return The current offset value.
	 */
	Vector2f getOffset() {
		return this.offset;
	}

	/**
	 * Get the origin (absolute position in the windows).
	 * @return Coordinate of the origin requested.
	 */
	public Vector2f getOrigin() {
		return this.origin;
	}

	public boolean isFocusable() {
		return this.propertyCanFocus;
	}

	/**
	 * Whether the widget is shown (the flag of the widget itself: a hidden parent hides it too).
	 * @return true when shown
	 */
	public boolean isVisible() {
		return !this.propertyHide;
	}

	/**
	 * The size the parent gave the widget at its last layout, in pixels of the screen (0x0 when hidden). Read it in a
	 * draw or a layout; the parent sets it, a widget does not ({@link #setSize(Vector2f)}).
	 * @return the size in pixels of the screen
	 */
	public Vector2f getSize() {
		if (!this.propertyHide) {
			return this.size;
		}
		return Vector2f.ZERO;
	}

	/**
	 * The widget that receives the mouse events at a position: this one (null when hidden), or the child under it for
	 * a container. Called by the window for every mouse event; a widget that returns null is transparent to the mouse.
	 * @param pos absolute position in the window, in pixels of the screen
	 * @return the widget found, null if none
	 */
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (!this.propertyHide) {
			return this;
		}
		return null;
	}

	/**
	 * Get the current Widget Manager.
	 */
	public WidgetManager getWidgetManager() {
		return EwolObject.getContext().getWidgetManager();
	}

	/**
	 * Get the current Window.
	 */
	public Window getWindow() {
		return EwolObject.getContext().getWindow();
	}

	/**
	 * get the zoom property of the widget
	 * @return the current zoom value
	 */
	public float getZoom() {
		return this.zoom;
	}

	/**
	 * Grab the pointer for this widget, as a game that aims does: gale hides the pointer and hands each move as the
	 * offset {@code (-dx, +dy)} (the {@code x} grows to the left, the {@code y} upward), and ewol sends every move and
	 * every button to this widget, whatever its sign (an offset to the right is negative: it is no position of the
	 * window, and no widget is under it). Once gale has applied the grab nothing else of the window gets the pointer until
	 * the grab ends; until then the other widgets still hear it.
	 * <p>The grab is the application's to take and to give back ({@link #unGrabCursor()}); ewol also gives it back when
	 * the widget (or a container above it) is removed or disposed, when the window shown is replaced
	 * ({@code EwolContext.show}) and when the widget loses the keyboard focus (an application that wants the pointer
	 * back on its return grabs again from {@code onFocus}). The pointer stays grabbed while the window loses the
	 * focus: gale suspends the grab and gives it back with the window, its motions meanwhile are dropped.
	 * <p>Taking the grab asks gale for it at once, and gale applies it a frame later: the moves of the free pointer
	 * still queued before it are positions, not offsets, so the widget hears none of them. That is not enough: gale
	 * decides "free or grabbed" for each motion when the motion happens (on the event thread of the window), so one motion
	 * made after ewol posted the grab and before gale served it is still an absolute position, and reaches the widget
	 * as an offset. A widget that reads the moves it gets as deltas must guard against one stale absolute position
	 * right after it took the grab (a jump larger than any real move, ignored once), as the aim of a game or a
	 * 3D view does. It does nothing for a touch screen.
	 */
	public void grabCursor() {
		EwolObject.getContext().inputEventGrabPointer(this);
	}

	/**
	 * Hide the  keyboard (if needed)
	 */
	protected void hideKeyboard() {
		EwolObject.getContext().keyboardHide();
	}

	/**
	 * get the focus state of the widget
	 * @return focus state
	 */
	public boolean isFocused() {
		return this.hasFocus;
	}

	/**
	 * Whether this widget is a tab stop that can take the focus ({@link #setTabStop}, {@link #setFocusable}):
	 * Tab moves the focus from it, and to it when it is shown and enabled ({@link #collectTabStops}).
	 * @return true for a tab stop
	 */
	public boolean isTabStop() {
		return this.propertyTabStop && this.propertyCanFocus;
	}

	/**
	 * Add the tab stops of this widget and of the widgets in it, in the order of the tree, to {@code out}: what Tab
	 * goes through ({@link WidgetManager#focusNext()}). Nothing when it is hidden, disabled or destroyed: a widget in
	 * it is hidden or disabled too. A widget whose children make a single stop (a {@link RadioGroup}) overrides it.
	 * @param out the list the stops are added to
	 */
	protected void collectTabStops(final List<Widget> out) {
		if (this.propertyHide || this.propertyDisabled || isDisposed()) {
			return;
		}
		if (isTabStop()) {
			out.add(this);
		}
		for (final Widget child : treeChildren()) {
			if (child != null) {
				child.collectTabStops(out);
			}
		}
	}

	/**
	 * Fluent form of {@link #setId(String)}: the name that {@link #findById(String)} finds this widget by.
	 * @param id the id
	 * @return this widget
	 */
	public Widget id(final String id) {
		setId(id);
		return this;
	}

	/**
	 * Give the focus to this widget (the widget that had it loses it), for a call of the application:
	 * {@code requestFocus(FocusCause.OTHER)}: the focus ring shows, also when the call is made while a click is
	 * handled (in an {@code onClick} listener). Only the widget that was clicked takes the focus for the pointer, by
	 * itself ({@link FocusCause#POINTER}).
	 */
	public final void requestFocus() {
		requestFocus(FocusCause.OTHER);
	}

	/**
	 * Give the focus to this widget (the widget that had it loses it). A widget that hands its focus to a part of
	 * it (the entry of a {@code NumberField}) overrides this one.
	 * @param cause {@link FocusCause#KEYBOARD} for a Tab traversal or the arrows: the focus ring shows, a trigger of a
	 *        popover opens; {@link FocusCause#POINTER} for a click (no focus ring on a button, a box, a radio, a select
	 *        or a slider); {@link FocusCause#OTHER} for a call of the application (the focus ring shows)
	 */
	public void requestFocus(final FocusCause cause) {
		if (cause == null) {
			throw new IllegalArgumentException("requestFocus(cause): the cause is FocusCause.KEYBOARD or FocusCause.OTHER, not null");
		}
		if (cause == FocusCause.KEYBOARD) {
			getWidgetManager().focusKeepFromKeyboard(this);
		} else if (cause == FocusCause.POINTER) {
			getWidgetManager().focusKeepFromPointer(this);
		} else {
			getWidgetManager().focusKeepFromCode(this);
		}
	}

	/**
	 * The widget mark itself that it need to regenerate the nest time.
	 */
	public void requestRedraw() {
		UiLoop.checkThread(this, "changed");
		if (this.needRegenerateDisplay) {
			return;
		}
		this.needRegenerateDisplay = true;
		getWidgetManager().markDrawingIsNeeded();
	}

	/**
	 * get the need of the redrawing of the widget and reset it to false
	 * @return true if we need to redraw
	 * @return false if we have no need to redraw
	 */
	/**
	 * @return whether this widget asked to build again what it draws ({@link #requestRedraw()}), not done yet; the
	 *         request stays (unlike {@link #consumeRedraw()})
	 */
	public boolean isRedrawNeeded() {
		return this.needRegenerateDisplay;
	}

	protected boolean consumeRedraw() {
		final long themeGeneration = ThemeManager.generation();
		if (this.drawnThemeGeneration != themeGeneration) {
			// The theme changed since the last drawing: take the new style.
			this.drawnThemeGeneration = themeGeneration;
			this.needRegenerateDisplay = false;
			onThemeChange();
			return true;
		}
		final boolean tmpData = this.needRegenerateDisplay;
		this.needRegenerateDisplay = false;
		return tmpData;
	}

	// ========================================================================
	// Theme
	// ========================================================================

	/**
	 * Called once when the widget is drawn for the first time with a new theme,
	 * before it regenerates its display: drop what was built from the previous
	 * theme (a cached background, an image colored by the theme...). The style
	 * itself ({@link #getStyle()}) is already the new one.
	 */
	protected void onThemeChange() {}

	/**
	 * The name of the theme style chosen for this widget.
	 * @return the name, null when the widget takes the style of its class
	 */
	public String getStyleName() {
		return this.propertyStyle;
	}

	/**
	 * Choose the theme style of this widget: a variant of the theme
	 * ("Button.primary") or a style the application defined
	 * ({@code ThemeManager.defineStyle}). The values the application set on the
	 * widget itself still win over the style.
	 * @param styleName the name, null for the style of the widget's class
	 */
	public void setStyleName(final String styleName) {
		if (this.propertyStyle == null ? styleName == null : this.propertyStyle.equals(styleName)) {
			return;
		}
		this.propertyStyle = styleName;
		this.cachedStyle = null;
		this.layoutState.fontChanged();
		requestRedrawTree();
		requestLayout();
	}

	/**
	 * The style the widget takes when none is chosen, before the one of its
	 * class: a button that holds only an icon takes {@code "Button.icon"}.
	 * Used only if the theme defines it. It may change with the content of the
	 * widget: the style is taken again when it does (the widget asks for its
	 * new layout itself, as it does when its content changes).
	 * @return the name, null for the style of the class
	 */
	protected String getImplicitStyleName() {
		return null;
	}

	/**
	 * The style of the current theme this widget takes: the one named by
	 * {@link #getStyleName()}, else its implicit one
	 * ({@link #getImplicitStyleName()}) if the theme has it, else the first of
	 * its class and its superclasses that the theme defines, by simple name
	 * ("Button" for a {@code Button}; "Lamp" for an application class
	 * {@code Lamp} when the theme, or the application with
	 * {@code ThemeManager.defineStyle}, has a style "Lamp", else "Box" for a
	 * {@code Lamp} extending {@code Box}). A class of the application never
	 * takes a name ewol gives a widget of its own: a class named "Toast" does
	 * not take the style of ewol's toasts. Its own style replaces the style of
	 * its ewol class, it does not add to it: a style that keeps the look of a
	 * button says it extends "Button". Else the style "Widget".
	 * @return the style (cached until the theme changes)
	 */
	public Style getStyle() {
		final long generation = ThemeManager.generation();
		final String implicit = getImplicitStyleName();
		if (this.cachedStyle == null || this.cachedStyleGeneration != generation
				|| !Objects.equals(this.cachedImplicitStyleName, implicit)) {
			final Theme theme = ThemeManager.get();
			this.cachedStyle = theme.style(resolveStyleName(theme, implicit));
			this.cachedStyleGeneration = generation;
			this.cachedImplicitStyleName = implicit;
		}
		return this.cachedStyle;
	}

	private String resolveStyleName(final Theme theme, final String implicit) {
		if (this.propertyStyle != null) {
			return this.propertyStyle;
		}
		if (implicit != null && theme.hasStyle(implicit)) {
			return implicit;
		}
		for (Class<?> klass = getClass(); klass != null && Widget.class.isAssignableFrom(klass); klass = klass
				.getSuperclass()) {
			final String simpleName = klass.getSimpleName();
			if (simpleName.isEmpty()) {
				continue;
			}
			if (!klass.getName().startsWith(EWOL_PACKAGE)) {
				// a class of the application takes the style named after it, unless ewol names one of its own widgets
				// so (a class "Toast" does not take the style of ewol's toasts)
				if (theme.hasStyle(simpleName) && !Theme.builtin(Theme.LIGHT).hasStyle(simpleName)) {
					return simpleName;
				}
				continue;
			}
			if (theme.hasStyle(simpleName)) {
				tellStyleOfAncestor(simpleName);
				return simpleName;
			}
		}
		tellStyleOfAncestor("Widget");
		return "Widget";
	}

	/** The classes of the application told they take the style of an ewol class ({@link #tellStyleOfAncestor}). */
	private static final Set<Class<?>> STYLE_OF_ANCESTOR_TOLD = ConcurrentHashMap.newKeySet();

	/**
	 * A class of the application takes the style of its first ewol class: said once per class, at debug level (its
	 * style may be defined later: it is taken at once then). A warning only when the cause is certain: the class
	 * declared keys for a style of its name ({@code ThemeKeys.declare}) and that name is one ewol gives its own
	 * widgets, so a style of that name is never taken by the class.
	 * @param taken the style taken
	 */
	private void tellStyleOfAncestor(final String taken) {
		final Class<?> klass = getClass();
		final String simpleName = klass.getSimpleName();
		if (klass.getName().startsWith(EWOL_PACKAGE) || simpleName.isEmpty() || !STYLE_OF_ANCESTOR_TOLD.add(klass)) {
			return;
		}
		if (Theme.builtin(Theme.LIGHT).hasStyle(simpleName)) {
			if (ThemeKeys.hasReader(simpleName)) {
				LOGGER.warn("{} takes the style '{}', never the style '{}' it declares keys for: '{}' is the name of a "
						+ "widget of ewol (rename the class or its style, and give the name with setStyleName)",
						klass.getName(), taken, simpleName, simpleName);
			} else {
				LOGGER.debug("{} takes the style '{}': '{}' is the name of a widget of ewol, not taken by a class of the "
						+ "application (setStyleName chooses it)", klass.getName(), taken, simpleName);
			}
		} else {
			LOGGER.debug("{} takes the style '{}' (no style '{}' yet: ThemeManager.defineStyle(\"{}\", ...) or a style of "
					+ "that name in the theme file)", klass.getName(), taken, simpleName, simpleName);
		}
	}

	/** The source of drags the widget is ({@link DragSource#of}), null for none. */
	DragSource dragSource = null;
	/** The drop target the widget is ({@link DropTarget#of}), null for none. */
	DropTarget dropTarget = null;
	/** {@link StyleState#DROP_OK} or {@link StyleState#DROP_REFUSED} while a drag is over it, set by the window. */
	int dropState = StyleState.NORMAL;

	/** Show the drop state of a drag over the widget (the drag manager of the window). */
	void setDropState(final int state) {
		if (this.dropState != state) {
			this.dropState = state;
			requestRedraw();
		}
	}

	/**
	 * The states the style of the widget is looked up in (a mask of
	 * {@link StyleState} bits): {@link #getStyleState(boolean)} with
	 * {@link #isDisabled()}.
	 * @return the state mask
	 */
	public final int getStyleState() {
		return getStyleState(isDisabled());
	}

	/**
	 * The states the style of the widget is looked up in, whether it is
	 * disabled given (it depends on its parents: a walk over them computes it
	 * once). The base widget knows of disabled, hover ({@link #isHovered()},
	 * not when disabled) and focus; a widget that has other states (pressed,
	 * checked, invalid) overrides this, calls {@code super} and adds their bits
	 * with {@code |}: {@code return super.getStyleState(disabled) | (this.on ?
	 * StyleState.CHECKED : 0);}. The bits are {@code int} flags of
	 * {@link StyleState}, any number of them at once; the style looks a key up
	 * in the active states by priority (disabled, invalid, drop-refused,
	 * drop-ok, pressed, hover, checked, focused), then in its base. The base
	 * widget gives drop-ok or drop-refused too while a drag is over a
	 * {@link DropTarget}.
	 * @param disabled whether the widget or a parent is disabled
	 * @return the state mask
	 */
	protected int getStyleState(final boolean disabled) {
		int state = this.dropState;
		if (disabled) {
			state |= StyleState.DISABLED;
		} else if (isHovered()) {
			state |= StyleState.HOVER;
		}
		if (isFocusRingShown()) {
			state |= StyleState.FOCUSED;
		}
		return state;
	}

	/**
	 * Whether the mouse pointer is over the widget: over it or over a widget inside it, as the CSS {@code :hover}.
	 * ewol follows the pointer for every widget, a widget writes no input code for it: after each move, the widget
	 * under the pointer and each of its parents the pointer is inside ({@link #isHoverHit(Vector2f)}) are hovered,
	 * the others not. The pointer state reset (a popup opening, a click of {@code HeadlessUi}) and the pointer leaving
	 * the window end it. The style takes its {@code hover} state from it ({@link #getStyleState(boolean)}), unless the
	 * widget is disabled; {@link #onHoverChange(boolean)} tells a change.
	 * @return true while the pointer is over the widget
	 */
	public boolean isHovered() {
		return this.pointerOver;
	}

	/** @return whether the pointer is over the widget, as followed by ewol (what {@link #isHovered()} gives by default) */
	final boolean isPointerOver() {
		return this.pointerOver;
	}

	/**
	 * Set by the widget manager after a move of the pointer ({@link WidgetManager#hoverMotionEnd()}).
	 * @param over whether the pointer is over the widget now
	 */
	final void setPointerOver(final boolean over) {
		if (this.pointerOver == over) {
			return;
		}
		this.pointerOver = over;
		try {
			onHoverChange(over);
		} catch (final Throwable ex) {
			LOGGER.error("{}: hover change failed", getId(), ex);
		}
	}

	/**
	 * Whether a position of the pointer is over the widget, for {@link #isHovered()}: inside its rectangle. A box
	 * excludes its margin and follows the shape of its frame.
	 * @param pos the position, in the coordinates of the window
	 * @return true when the position is over the widget
	 */
	protected boolean isHoverHit(final Vector2f pos) {
		final Vector2f relPos = relativePosition(pos);
		return relPos.x() >= 0 && relPos.y() >= 0 && relPos.x() <= this.size.x() && relPos.y() <= this.size.y();
	}

	/**
	 * The pointer entered or left the widget ({@link #isHovered()} changed, once per move of the pointer): the widget
	 * is drawn again. A widget that reacts to it (a sound, an event) overrides this and calls {@code super}.
	 * @param hovered whether the pointer is over the widget now
	 */
	protected void onHoverChange(final boolean hovered) {
		requestRedraw();
	}

	/**
	 * Whether the widget shows that it has the focus: it has it, and it was not given by a click, unless the widget
	 * shows its focus whatever gave it ({@link #hidesFocusRingOnPointer()}). The {@code focused} state of the style
	 * is set from it.
	 * @return true when the focus ring (or the focus frame) shows
	 */
	protected boolean isFocusRingShown() {
		return this.hasFocus && !(this.focusFromPointer && hidesFocusRingOnPointer());
	}

	/**
	 * Draw the focus ring of the theme around a part of the widget (the cursor of a slider, the row of a list): the
	 * {@code outline-color}, {@code outline-width} and {@code outline-offset} of the style in the current state, as a
	 * box draws its outline around its frame. Nothing when the focus ring is not shown ({@link #isFocusRingShown()})
	 * or the style gives no outline.
	 * @param target the layer to draw it on
	 * @param start the bottom left corner of the part
	 * @param stop the top right corner of the part
	 * @param radius the corners of the part (the ring follows the round ones)
	 */
	protected void drawFocusRing(final CompositingGC target, final Vector2f start, final Vector2f stop, final BorderRadius radius) {
		if (!isFocusRingShown()) {
			return;
		}
		final Style style = getStyle();
		final int state = getStyleState();
		final float width = px(style.number("outline-width", state, 0.0f));
		final Color color = style.color("outline-color", state, Color.NONE);
		if (width <= 0.0f || color.a() <= 0.0f) {
			return;
		}
		final float offset = px(outlineOffset(style, state));
		final Vector2f ringStart = start.less(offset, offset);
		target.setPaintFillColor(Color.NONE);
		target.setPaintStrokeColor(color);
		target.addRectangle(ringStart, stop.add(offset, offset).less(ringStart), new Insets(width), AbstractBox.ringRadius(radius, offset));
	}

	/**
	 * How far the focus ring of the widget reaches outside its size, in pixels of the screen: its
	 * {@code outline-offset} while the ring shows, 0 otherwise (a box counts from its frame, its margin taken off).
	 * @return the part of the ring outside the widget, 0 or more
	 */
	protected float focusRingOverflow() {
		if (!isFocusRingShown()) {
			return 0.0f;
		}
		return Math.max(0.0f, px(outlineOffset()));
	}

	/**
	 * How far out of its frame the outline (the focus ring) of the style lies, in logical pixels: the
	 * {@code outline-offset} of the style in the current state. A widget whose theme names this distance with another
	 * key ({@link RadioMark}: {@code focus-offset}) overrides it.
	 * @return the offset of the outline
	 */
	final float outlineOffset() {
		return outlineOffset(getStyle(), getStyleState());
	}

	/**
	 * The same for a style and a state given (the ones {@link #drawFocusRing} draws with): a widget that names this
	 * distance another way overrides this one.
	 * @param style the style to read
	 * @param state the state to read it in
	 * @return the offset of the outline
	 */
	float outlineOffset(final Style style, final int state) {
		return style.number("outline-offset", state, 0.0f);
	}

	/**
	 * Build the focus ring of the keyboard on its layer: called after {@link #onRegenerateDisplay()} each time the
	 * widget is built again while its ring shows ({@link #isFocusRingShown()}). The layer is drawn over the whole layer
	 * of the window the widget is in, after every other widget of it: no sibling covers the ring, and no parent grows
	 * its clip for it (the ring takes no room, as the CSS outline). A focusable widget that shows its focus with the
	 * theme's outline draws it here, in its own coordinates, most often with
	 * {@link #drawFocusRing(CompositingGC, Vector2f, Vector2f, BorderRadius)}; the default draws nothing.
	 * @param target the layer of the ring, cleared
	 */
	protected void onRegenerateFocusRing(final CompositingGC target) {}

	/**
	 * The clip of the children of the widget: its own size, cut by the clip of its parent. It does not cut the focus
	 * ring of a child, which lies outside the child and is drawn after the layer ({@link DrawProperty#ringOrigin()});
	 * a widget that limits what shows inside it (a scrolling view) cuts the ring too, with
	 * {@link DrawProperty#withLimit(Vector2f, Vector2f)}.
	 * @param displayProp the clip of the parent
	 * @return the clip to draw this widget and its children in
	 */
	protected final DrawProperty clipOf(final DrawProperty displayProp) {
		return displayProp.withLimitKeepingRing(this.origin, this.size);
	}

	/** Build the ring layer again when the widget was built again (its state, its size, the theme may have changed). */
	private void regenerateFocusRing() {
		this.focusRingBuilt = isFocusRingShown();
		if (!this.focusRingBuilt) {
			if (this.focusRingLayer != null) {
				this.focusRingLayer.clear();
				this.focusRingLayer.flush();
			}
			this.focusRingReach = 0.0f;
			return;
		}
		if (this.focusRingLayer == null) {
			this.focusRingLayer = new CompositingGC();
		}
		this.focusRingLayer.clear();
		onRegenerateFocusRing(this.focusRingLayer);
		this.focusRingLayer.flush();
		this.focusRingReach = (float) Math.ceil(focusRingOverflow());
	}

	/**
	 * Note the ring of the widget, drawn after its layer ({@link #drawPendingFocusRing()}): in the clip its parents
	 * leave the ring, grown around the widget by how far the ring reaches.
	 * @param displayProp the clip the parent gave the widget
	 */
	private void notePendingFocusRing(final DrawProperty displayProp) {
		if (this.focusRingLayer == null || !isFocusRingShown()) {
			return;
		}
		final float reach = this.focusRingReach;
		final DrawProperty ring = new DrawProperty(displayProp.windowsSize(), displayProp.ringOrigin(), displayProp.ringSize())
				.withLimit(this.origin.less(reach, reach), this.size.add(2.0f * reach, 2.0f * reach));
		if (ring.size().x() <= 0 || ring.size().y() <= 0) {
			return;
		}
		Widget.pendingRing = this;
		Widget.pendingRingClip = ring;
	}

	/**
	 * Draw the focus ring noted while the layer was drawn, over it, then forget it: a window calls this after each of
	 * its layers (the widgets, each popup, popover, toast). Nothing when no ring was noted.
	 */
	static void drawPendingFocusRing() {
		final Widget widget = Widget.pendingRing;
		final DrawProperty clip = Widget.pendingRingClip;
		Widget.pendingRing = null;
		Widget.pendingRingClip = null;
		if (widget == null || widget.focusRingLayer == null) {
			return;
		}
		widget.drawInClip(clip, widget.focusRingLayer::draw);
	}

	/** Forget the focus ring noted, without drawing it. */
	static void forgetPendingFocusRing() {
		Widget.pendingRing = null;
		Widget.pendingRingClip = null;
	}

	/** How many widgets built again what they draw, since the start (UI thread): the window sees what changed under a pop-up. */
	private static long regenerations = 0;

	/** @return how many widgets built again what they draw since the start */
	static long regenerations() {
		return Widget.regenerations;
	}

	/** @return the clip the focus ring noted last is drawn in, null when none is pending (for the tests) */
	static DrawProperty pendingFocusRingClip() {
		return Widget.pendingRingClip;
	}

	/**
	 * Whether the widget has the focus because a click gave it (INTERNAL: a carousel whose arrow was clicked does not
	 * pause its auto-play for that focus).
	 * @return true when it has the focus and a click gave it
	 */
	final boolean isFocusFromPointer() {
		return this.hasFocus && this.focusFromPointer;
	}

	/**
	 * Whether a click that gives the focus to this widget shows no focus ring on it: a button, a box, a radio, a select
	 * and a slider say so, as the ring tells the keyboard user where the keys go. Not by default: a text field (the frame
	 * and the cursor tell where the typing goes) and a list (its selection) show the focus whatever gave it.
	 * @return true to show no ring after a click
	 */
	protected boolean hidesFocusRingOnPointer() {
		return false;
	}

	/**
	 * Mark the widget and everything it contains to be drawn again (its state
	 * changed, and its children take colors from it: the text of a button).
	 */
	public void requestRedrawTree() {
		requestRedraw();
	}

	/**
	 * The widget this one is in, null for a root (or a widget out of the tree).
	 * @return the parent widget
	 */
	protected Widget getParentWidget() {
		final EwolObject parentObject = getParentObject();
		if (parentObject == null) {
			return null;
		}
		return parentObject instanceof final Widget widget ? widget : null;
	}

	/**
	 * The widgets directly in this one that the application gave it, in the order of the tree (the order of the
	 * layout): the keyboard traversal ({@link WidgetManager#focusNext()}) walks them. A leaf has none;
	 * {@link SingleContainer}, {@link MultiContainer} and the other widgets that hold widgets give theirs, and a widget
	 * of an application that holds some must too, or Tab never reaches them. The widgets a {@link CompoundWidget} is
	 * built from (its parts: the row of the radios of a {@code RadioGroup}, the header of a {@code Section}) are not
	 * its children: it is no container, and nothing outside of it can change them (Tab and the other walks of the tree
	 * go through them all the same). The list cannot be changed.
	 * @return the children, never null
	 */
	public List<Widget> getChildren() {
		return List.of();
	}

	/**
	 * The widgets the tree walks of ewol go through (Tab, the shortcuts of a window, the layout warnings): the ones
	 * of {@link #getChildren()}, and for a {@link CompoundWidget} its part too, which {@code getChildren()} does not
	 * give to the application. Internal to ewol (the bridge {@code WidgetInternals.treeChildren} for its other packages).
	 * @return the widgets in this one, never null
	 */
	List<Widget> treeChildren() {
		return getChildren();
	}

	/**
	 * The color of the text (and of the icons) drawn in this widget: the one of
	 * the nearest widget, from this one up, that has one (a label in a primary
	 * button takes the button's), else the {@code text} of the palette.
	 * <p>
	 * A text color the application set ({@link #getAppTextColor()}) is taken as
	 * is. A text color of the theme is made for the theme's backgrounds: when the
	 * nearest background, from this widget up, is one the application set
	 * ({@link #getAppBackgroundColor()}), the theme's text is kept if it reaches
	 * {@link Contrast#AA} on it, else white or near-black is taken, whichever
	 * contrasts more ({@link Contrast#readableOn}).
	 * @return the color
	 */
	public Color getInheritedTextColor() {
		// Whether each widget of the chain is disabled, in one pass (the walk stays linear in the
		// depth): the one at depth d (0 for this one) is disabled when it or a parent is, so when d
		// is at most the depth of the farthest disabled one.
		int farthestDisabled = -1;
		int depth = 0;
		for (Widget widget = this; widget != null; widget = widget.getParentWidget(), depth++) {
			if (widget.propertyDisabled) {
				farthestDisabled = depth;
			}
		}
		Color text = null;
		depth = 0;
		for (Widget widget = this; widget != null && text == null; widget = widget.getParentWidget(), depth++) {
			final Color appText = widget.getAppTextColor();
			if (appText != null) {
				return appText;
			}
			text = widget.getThemeTextColor(widget.getStyleState(depth <= farthestDisabled));
		}
		if (text == null) {
			text = ThemeManager.color("text", Color.BLACK);
		}
		final Color appBackground = getAppBackgroundUnder(farthestDisabled);
		return appBackground == null ? text : Contrast.readableOn(text, appBackground);
	}

	/**
	 * The background the application set under the text of this widget: the nearest background, from this widget up,
	 * when it is one the application set (seen over the window's background when it is translucent).
	 * @param farthestDisabled the depth of the farthest disabled widget of the chain, -1 for none
	 * @return the color, null when the nearest background is the theme's (or none)
	 */
	private Color getAppBackgroundUnder(final int farthestDisabled) {
		int depth = 0;
		for (Widget widget = this; widget != null; widget = widget.getParentWidget(), depth++) {
			final Color appBackground = widget.getAppBackgroundColor();
			if (appBackground != null) {
				return Contrast.over(appBackground, ThemeManager.color("background", Color.WHITE));
			}
			if (widget.hasThemeBackground(widget.getStyleState(depth <= farthestDisabled))) {
				return null;
			}
		}
		return null;
	}

	/**
	 * The text color the application set on this widget, given to its text and
	 * to the text of its children.
	 * @return the color, null when the application set none
	 */
	protected Color getAppTextColor() {
		return null;
	}

	/**
	 * The text color the theme gives to this widget, its text and the text of
	 * its children: the {@code text-color} of its style in its state.
	 * @param state its style state ({@link #getStyleState(boolean)})
	 * @return the color, null to take the one of the parent
	 */
	protected Color getThemeTextColor(final int state) {
		return getStyle().color("text-color", state);
	}

	/**
	 * A key of the text the theme gives to this widget's text: the value of the nearest widget, from this one up, whose
	 * style sets it (CSS inherits the font and the effects of a text the same way: the {@code text-shadow} of a button's
	 * style reaches the label in it).
	 * @param key the key ({@code font-family}, {@code text-shadow}...)
	 * @param layout true for a key that changes the size of the text ({@code font-family}, {@code letter-spacing}): it
	 *        is read in the base of the styles, never in a state (a hover must not move the layout)
	 * @return the value, null when no style sets it
	 */
	protected Object getInheritedTextStyle(final String key, final boolean layout) {
		return getInheritedTextStyle(key, null, layout);
	}

	/**
	 * A key of the text that has two names ({@code -webkit-text-stroke} and {@code text-stroke}): as
	 * {@link #getInheritedTextStyle(String, boolean)}, both names looked for in each widget, layer by layer (its active
	 * states from the strongest, then its base) before its parent: the name a nearer layer sets wins.
	 * @param key the key
	 * @param alias its other name, null for none (in a same layer, the key wins over it)
	 * @param layout true for a key that changes the size of the text: read in the base of the styles only
	 * @return the value, null when no style sets them
	 */
	protected Object getInheritedTextStyle(final String key, final String alias, final boolean layout) {
		int farthestDisabled = -1;
		if (!layout) {
			int depth = 0;
			for (Widget widget = this; widget != null; widget = widget.getParentWidget(), depth++) {
				if (widget.propertyDisabled) {
					farthestDisabled = depth;
				}
			}
		}
		int depth = 0;
		for (Widget widget = this; widget != null; widget = widget.getParentWidget(), depth++) {
			final int state = layout ? StyleState.NORMAL : widget.getStyleState(depth <= farthestDisabled);
			if (alias == null) {
				final Object value = widget.getStyle().get(key, state);
				if (value != null) {
					return value;
				}
				continue;
			}
			final List<Map<String, Object>> layers = widget.getStyle().layers(state);
			for (int iii = layers.size() - 1; iii >= 0; iii--) {
				final Object value = layers.get(iii).get(key);
				if (value != null) {
					return value;
				}
				final Object other = layers.get(iii).get(alias);
				if (other != null) {
					return other;
				}
			}
		}
		return null;
	}

	/**
	 * Every value a key of the text may take for this widget, whatever the states: the values of each layer of the
	 * widgets from this one up, until one whose base sets the key (the ones above it are never reached). A text keeps
	 * room for the largest of them, so that a change of state does not change its atlas.
	 * @param keys the key and its other names
	 * @return the values, the nearest first (empty when no style sets the key)
	 */
	protected List<Object> getInheritedTextStyleValues(final String... keys) {
		final int allStates = StyleState.HOVER | StyleState.PRESSED | StyleState.FOCUSED | StyleState.DISABLED
				| StyleState.CHECKED | StyleState.INVALID | StyleState.DROP_OK | StyleState.DROP_REFUSED;
		final List<Object> out = new ArrayList<>();
		for (Widget widget = this; widget != null; widget = widget.getParentWidget()) {
			final List<Map<String, Object>> layers = widget.getStyle().layers(allStates);
			for (int iii = layers.size() - 1; iii >= 0; iii--) {
				for (final String key : keys) {
					final Object value = layers.get(iii).get(key);
					if (value != null) {
						out.add(value);
					}
				}
			}
			boolean inBase = false;
			for (final String key : keys) {
				inBase |= layers.get(0).get(key) != null;
			}
			if (inBase) {
				break;
			}
		}
		return out;
	}

	/**
	 * The gradient of the text of this widget: the {@code text-color} of the nearest widget that has one (as
	 * {@link #getInheritedTextColor()}), when it is a {@code linear-gradient(...)} or {@code radial-gradient(...)}.
	 * @return the gradient, null for a plain color (or a color the application set)
	 */
	protected Gradient getInheritedTextGradient() {
		int farthestDisabled = -1;
		int depth = 0;
		for (Widget widget = this; widget != null; widget = widget.getParentWidget(), depth++) {
			if (widget.propertyDisabled) {
				farthestDisabled = depth;
			}
		}
		depth = 0;
		for (Widget widget = this; widget != null; widget = widget.getParentWidget(), depth++) {
			if (widget.getAppTextColor() != null) {
				return null;
			}
			final Object value = widget.getStyle().get("text-color", widget.getStyleState(depth <= farthestDisabled));
			if (value instanceof final Gradient gradient) {
				// made for the theme's backgrounds: on one the application set, each stop is made readable as a color
				final Color appBackground = getAppBackgroundUnder(farthestDisabled);
				return appBackground == null ? gradient : gradient.map(color -> Contrast.readableOn(color, appBackground));
			}
			if (value != null) {
				return null;
			}
		}
		return null;
	}

	/**
	 * The background the application set on this widget, if it draws one
	 * (not transparent).
	 * @return the color, null when the background is the theme's or none
	 */
	protected Color getAppBackgroundColor() {
		return null;
	}

	/**
	 * Whether the widget draws a background of the theme: the
	 * {@code background} of its style, not transparent, in its state.
	 * @param state its style state ({@link #getStyleState(boolean)})
	 * @return true when it draws one
	 */
	protected boolean hasThemeBackground(final int state) {
		final Color background = getStyle().color("background", state);
		return background != null && background.a() > 0.0f;
	}

	/**
	 * What the layout dump ({@code LayoutDump}) needs to know of this widget (INTERNAL, through
	 * {@code WidgetInternals.layoutFacts}): the background it draws, no text. A widget with a text overrides it with
	 * {@link LayoutFacts#withText}.
	 * @return the facts
	 */
	LayoutFacts layoutFacts() {
		final int state = getStyleState();
		Color background = getAppBackgroundColor();
		if (background == null && hasThemeBackground(state)) {
			background = getStyle().color("background", state);
		}
		// an image under the content (a background, a frame cut in nine): the color under it is not the background color
		boolean imageBackground = false;
		for (final String key : new String[] { "background-image", "border-image", "border-image-source" }) {
			final Object image = getStyle().get(key, state);
			imageBackground |= image != null && !"none".equals(image);
		}
		return new LayoutFacts(null, -1.0f, null, 0.0f, false, background, imageBackground, childrenStack(),
				scrollsHorizontally(), scrollsVertically());
	}

	/**
	 * Whether this container needs the size of the children it hides (INTERNAL: a stack of pages keeps the size of its
	 * largest page): a change in a hidden child is then measured. Not by default, a hidden widget is not measured.
	 * @return true for a container that measures its hidden children
	 */
	boolean measuresHidden() {
		return false;
	}

	/**
	 * Whether the children of this widget are meant to overlap, or to lie outside it on purpose (a stack, the layers of
	 * a window, the pages of a carousel while they slide): the layout dump ({@code HeadlessUi.dump()}) then reports
	 * neither {@code OVERLAP} between them nor {@code OUT} for them. A container of an application that layers its
	 * children overrides it.
	 * @return true for a container that stacks its children, false by default
	 */
	protected boolean childrenStack() {
		return false;
	}

	/**
	 * Whether this widget scrolls its content horizontally, so that the content may go past it on that axis: the layout
	 * dump does not report {@code OUT} for it there. A scrolling container of an application overrides it.
	 * @return true for a container that scrolls horizontally, false by default
	 */
	protected boolean scrollsHorizontally() {
		return false;
	}

	/**
	 * Whether this widget scrolls its content vertically (see {@link #scrollsHorizontally()}).
	 * @return true for a container that scrolls vertically, false by default
	 */
	protected boolean scrollsVertically() {
		return false;
	}

	// ========================================================================
	// Tooltip
	// ========================================================================

	/**
	 * The tooltip of the widget: a small card shown under the pointer when it rests on the widget (see
	 * {@link TooltipManager}).
	 * @return the text, null when the widget has none (it may have a title alone, see {@link #hasTooltip()})
	 */
	public String getTooltip() {
		return this.propertyTooltip;
	}

	/**
	 * @return the bold first line of the tooltip, null when it has none
	 */
	public String getTooltipTitle() {
		return this.propertyTooltipTitle;
	}

	/**
	 * @return true when the widget has a tooltip (a text, a title, or both)
	 */
	public boolean hasTooltip() {
		return this.propertyTooltip != null || this.propertyTooltipTitle != null;
	}

	/**
	 * Set the tooltip of the widget. The widget only keeps the text: the card is built when it is shown.
	 * The text is plain (a '&lt;' is a '&lt;') and goes through the translation of the application.
	 * @param text the text, null or empty to remove the tooltip
	 */
	public void setTooltip(final String text) {
		setTooltip(null, text);
	}

	/**
	 * Set the tooltip of the widget as a bold title line, then the text under it. Both are plain texts.
	 * @param title the title, null or empty for none
	 * @param text the text, null or empty for none (a title alone is shown in bold); both empty remove the tooltip
	 */
	public void setTooltip(final String title, final String text) {
		final String newTitle = title == null || title.isEmpty() ? null : title;
		final String newText = text == null || text.isEmpty() ? null : text;
		if (Objects.equals(this.propertyTooltip, newText) && Objects.equals(this.propertyTooltipTitle, newTitle)) {
			return;
		}
		final boolean hadOne = hasTooltip();
		this.propertyTooltip = newText;
		this.propertyTooltipTitle = newTitle;
		if (hadOne) {
			// shown right now: it follows the new text, or goes
			tooltipOwnerChanged(false);
		}
	}

	/**
	 * Fluent method to set the tooltip.
	 * @param text the text, null or empty to remove it
	 * @return this widget for chaining
	 */
	public Widget tooltip(final String text) {
		setTooltip(text);
		return this;
	}

	/**
	 * Fluent method to set a tooltip with a bold title line.
	 * @param title the title (bold)
	 * @param text the text under it, null or empty for none
	 * @return this widget for chaining
	 */
	public Widget tooltip(final String title, final String text) {
		setTooltip(title, text);
		return this;
	}

	/**
	 * The widget that gives the tooltip when the pointer is on this one: the nearest, from this widget up
	 * (this one included), that has a tooltip.
	 * @return the widget, null when none has a tooltip
	 */
	Widget getTooltipOwner() {
		Widget widget = this;
		int depth = 0;
		while (widget != null && depth++ < 256) {
			if (widget.propertyTooltip != null || widget.propertyTooltipTitle != null) {
				return widget;
			}
			widget = widget.getParentWidget();
		}
		return null;
	}

	/**
	 * Whether a tooltip may be shown for this widget: it is alive, shown and not disabled, still in the tree
	 * (none of the widgets it is in was taken out of its parent), nor is a widget it is in hidden or disabled.
	 * @return true when it may
	 */
	public boolean canShowTooltip() {
		Widget widget = this;
		int depth = 0;
		while (widget != null && depth++ < 256) {
			if (widget.propertyHide || widget.propertyDisabled || widget.isDisposed() || widget.detached) {
				return false;
			}
			widget = widget.getParentWidget();
		}
		return true;
	}

	/**
	 * The pointer moves over, or leaves, a widget: a widget that gets the events of a window (a popup) and
	 * forwards them to the widget under the pointer tells it here, as {@link #systemEventInput} does for the
	 * events it gets itself. Only a cursor move (no button) counts.
	 * @param event the event
	 * @param target the widget under the pointer, null when there is none (the pointer is outside the content)
	 */
	protected final void notifyTooltipPointer(final InputSystem event, final Widget target) {
		if (event.event().inputId() != 0) {
			return;
		}
		final KeyStatus status = event.event().status();
		if (status != KeyStatus.move && status != KeyStatus.leave) {
			return;
		}
		final TooltipManager tooltips = getTooltipManager();
		if (tooltips == null) {
			return;
		}
		if (status == KeyStatus.move) {
			tooltips.onHover(target, event.event().pos());
		} else {
			tooltips.onPointerLeave();
		}
	}

	/**
	 * @return the tooltip manager of the current window, null when there is none
	 */
	private TooltipManager getTooltipManager() {
		final Window windows = getWindow();
		return windows == null ? null : windows.getTooltipManager();
	}

	/**
	 * This widget changed what decides its tooltip (its text): one shown for it follows or goes.
	 * @param removed true when the widget leaves the tree (destroyed, detached): the tooltip goes
	 */
	private void tooltipOwnerChanged(final boolean removed) {
		final TooltipManager tooltips = getTooltipManager();
		if (tooltips != null) {
			if (removed) {
				tooltips.onOwnerRemoved(this);
			} else {
				tooltips.onOwnerChanged(this);
			}
		}
	}

	/**
	 * The tree this widget is in changed (hidden, disabled, a part taken out): the tooltip shown is checked again, and
	 * a widget hovered that is no longer shown loses its hover.
	 */
	private void tooltipTreeChanged() {
		final TooltipManager tooltips = getTooltipManager();
		if (tooltips != null) {
			tooltips.onTreeChanged();
		}
		final WidgetManager manager = getWidgetManager();
		if (manager != null) {
			manager.hoverTreeChanged();
		}
	}

	/**
	 * Whether the widget is shown: neither it nor a widget around it is hidden, destroyed or taken out of its parent.
	 * @return true when shown
	 */
	final boolean isShownInTree() {
		Widget widget = this;
		int depth = 0;
		while (widget != null && depth++ < 256) {
			if (widget.propertyHide || widget.isDisposed() || widget.detached) {
				return false;
			}
			widget = widget.getParentWidget();
		}
		return true;
	}

	@Override
	protected void onDispose() {
		unGrabCursorWithin();
		// after super: the window has taken the widget out first, and gave the focus to the one that had it before
		super.onDispose();
		scopesLeave();
		releaseFocusWithin();
		tooltipTreeChanged();
		// what the widget emitted before its end reached its listeners: nothing is emitted afterwards
		clearListeners();
		stopTimers();
	}

	/**
	 * The {@link FocusScope}s active on this widget or on one it holds end, in the window this widget is in (not the
	 * one the application shows: the widget may be in another). Only their state changes here (data); the focus goes
	 * back later ({@code FocusScope.treeLeft}), once the container has finished taking the widget out.
	 */
	private void scopesLeave() {
		final Window window = findOwnWindow();
		if (window != null) {
			window.focusScopesTreeLeft(this);
		}
	}

	/**
	 * The window this widget is in, found by going up the parents (the window itself included).
	 * @return the window, null when the widget is in none (a detached subtree, a widget of a popover content)
	 */
	final Window findOwnWindow() {
		Widget it = this;
		int depth = 0;
		while (it != null && depth++ < 256) {
			if (it instanceof Window) {
				return (Window) it;
			}
			it = it.getParentWidget();
		}
		return null;
	}

	/** A widget that goes takes with it the pointer grab it holds, or that a widget it holds has: it is given back. */
	private void unGrabCursorWithin() {
		final EwolContext context = EwolObject.getContext();
		if (context == null) {
			return;
		}
		int depth = 0;
		for (Widget up = context.inputEventGetGrabbedWidget(); up != null && depth++ < 256; up = up.getParentWidget()) {
			if (up == this) {
				context.inputEventUnGrabPointer();
				return;
			}
		}
	}

	/**
	 * A widget that goes takes the focus with it when the focus is in it (itself or a widget it holds): nobody has
	 * the focus afterwards, so the keys no longer reach a widget out of every window. The widgets left hear BLUR
	 * before their listeners go. It runs after the parent took the widget out: a window that had it as a pop-up
	 * has already given the focus back (to the pop-up below, or to the widget that had it before), and only
	 * what is left in this widget is cleared.
	 */
	private void releaseFocusWithin() {
		final WidgetManager manager = getWidgetManager();
		final Widget focused = manager == null ? null : manager.focusGet();
		for (Widget up = focused; up != null; up = up.getParentWidget()) {
			if (up == this) {
				manager.focusClear();
				return;
			}
		}
	}

	@Override
	protected void removeParent() {
		// the pointer grabbed by this widget, or one it holds, goes back: nothing is left to hear it
		unGrabCursorWithin();
		// before the parent goes: the scopes ending with this widget find their way up. Only their state changes now;
		// the focus goes back after the container is done (a blur listener must not run inside its loop)
		scopesLeave();
		final Widget parent = getParentWidget();
		super.removeParent();
		this.detached = true;
		if (parent != null && !(parent instanceof Window)) {
			// the room it had goes to the others
			LayoutPass.ask(parent);
		}
		tooltipTreeChanged();
	}

	/**
	 * Set the parent of this widget. A widget is in one place only: added to another parent, it first leaves the
	 * one it had ({@link #detachChild(Widget)}), as a widget moved from one container to another.
	 * @param newParent The widget that holds this one now.
	 */
	@Override
	protected void setParent(final EwolObject newParent) {
		final Widget previous = getParentWidget();
		if (previous != null && previous != newParent) {
			previous.detachChild(this);
		}
		super.setParent(newParent);
		this.detached = false;
	}

	/**
	 * Take a child out of this widget without destroying anything: the child moves to another parent. The
	 * containers of ewol take it out of their children in {@link #requestDestroyFromChild(EwolObject)}, which this
	 * calls; a widget for which the leaving child must not mean more (its own end) overrides this.
	 * @param child The child that leaves.
	 */
	protected void detachChild(final Widget child) {
		requestDestroyFromChild(child);
		requestRedraw();
		requestLayout();
	}

	/**
	 * Whether the widget itself is disabled.
	 * @return the property
	 */
	public boolean isSelfDisabled() {
		return this.propertyDisabled;
	}

	/**
	 * Disable the widget: it takes no input and is drawn in its disabled state,
	 * so are the widgets in it.
	 * @param disabled true to disable
	 */
	public void setDisabled(final boolean disabled) {
		if (this.propertyDisabled == disabled) {
			return;
		}
		this.propertyDisabled = disabled;
		if (disabled && this.hasFocus) {
			releaseFocus();
		}
		requestRedrawTree();
		tooltipTreeChanged();
		refreshCursor();
	}

	/**
	 * Whether the widget is disabled, by itself or by a widget it is in.
	 * @return true if disabled
	 */
	public boolean isDisabled() {
		Widget widget = this;
		while (widget != null) {
			if (widget.propertyDisabled) {
				return true;
			}
			widget = widget.getParentWidget();
		}
		return false;
	}

	/**
	 * The parent has set the size and the origin of this widget (in pixels of the screen): a container places its
	 * children here (with {@code placeChild}), a widget updates what depends on its size. Called by the parent, not
	 * by the application.
	 */
	protected void onLayout() {
		LOGGER.trace("[{}] {{}} update size: {}", getUid(), getClass().getCanonicalName(), this.size);
		requestRedraw();
	}

	/**
	 * Common widget drawing function (called by the drawing thread [Android, X11, ...])
	 */
	protected void onDraw() {}

	/**
	 * Event on a past event  == > this event is asynchronous due to all system does not support direct getting data.
	 * @note : need to have focus ...
	 * @param clipboardID Mode of data requested
	 */
	protected void onEventClipboard(final ClipboardList clipboardID) {}

	/**
	 * Entry event.
	 *        represent the physical event :
	 *            - Keyboard (key event and move event)
	 *            - Accelerometer
	 *            - Joystick
	 * @param event Event properties
	 * @return true if the event has been used
	 * @return false if the event has not been used
	 */
	protected boolean onEventEntry(final EventEntry event) {
		return false;
	}

	/**
	 * Event on an input of this Widget (finger, mouse, stylet)
	 * @param event Event properties
	 * @return true the event is used
	 * @return false the event is not used
	 */
	protected boolean onEventInput(final EventInput event) {
		return false;
	}

	/**
	 * Event on a short-cut of this Widget (in case of return false, the event on the keyevent will arrive in the
	 * function @ref onEventKb).
	 * @param special All the special kay pressed at this time.
	 * @param unicodeValue Key pressed by the user not used if the kbMove!=ewol::EVENTKBMOVETYPENONE.
	 * @param kbMove Special key of the keyboard.
	 * @return true if the event has been used.
	 * @return false if the event has not been used.
	 * @note To prevent some error when you get an event get it if it is down and Up ...  ==> like this it could not generate some mistake in the error.
	 */
	protected boolean onEventShortCut(
			final KeySpecial special,
			final Character unicodeValue,
			final KeyKeyboard kbMove,
			final boolean isDown) {
		// a key that types no character comes with 0, or null
		// Remove the up event of the shortcut...
		if (!isDown) {
			for (int iii = this.localShortcut.size() - 1; iii >= 0; iii--) {
				final EventShortCut shortcut = this.localShortcut.get(iii).keys();
				if (shortcut.isActive && shortcut.isKey(unicodeValue, kbMove)) {
					// In this case we grap the event in case of an error can occured ...
					shortcut.isActive = false;
					LOGGER.trace("detect up of a shortcut");
					return true;
				}
			}
		}
		for (int iii = this.localShortcut.size() - 1; iii >= 0; iii--) {
			final Shortcut entry = this.localShortcut.get(iii);
			final EventShortCut shortcut = entry.keys();
			if (shortcut.matches(special, unicodeValue, kbMove)) {
				if (isDown) {
					shortcut.isActive = true;
					LOGGER.trace("Run the shortcut: {}", shortcut.message());
					entry.action().run();
				}
				return true;
			}
		}
		return false;
	}

	/**
	 * Whether this widget, while it has the focus, uses a key to edit a text: a character typed, Delete, Backspace,
	 * the arrows, Home and End, Enter when it submits. The shortcuts of the window ({@link Window#shortcut}) do not
	 * run on such a key, or typing in a field would delete a contact. The function keys are never asked: they stay
	 * shortcuts. A key held with Control, Alt or Meta is asked too: answer true only for the few the widget edits
	 * with (a {@code TextField} claims Ctrl+A, its select all), the others stay shortcuts of the window. A widget that
	 * edits a text overrides it (the entries of ewol do); it answers for the keys its {@code onEventEntry} or its own
	 * shortcuts would use. Nothing is edited by default.
	 * @param special The modifiers held.
	 * @param unicodeValue The character typed (0 or null for a key that types none).
	 * @param kbMove The key.
	 * @return true when the key is text for this widget
	 */
	protected boolean editsTextWith(
			final KeySpecial special,
			final Character unicodeValue,
			final KeyKeyboard kbMove) {
		return false;
	}

	/**
	 * Whether this widget, while it has the focus, takes every key for itself: each press goes to its
	 * {@link #onEventEntry} alone, and nothing else sees it (no shortcut of the window, of a menu or of a container, no
	 * Escape for a pop-up around it, no Tab between the fields, not even F12 for the inspector). A release is offered
	 * to it first: when its {@code onEventEntry} returns false (a key held before the capture began), the release goes
	 * the usual way, so the window lets that key go. A field that records a key ({@code KeyField} while it waits for
	 * one) answers true for that time only. False by default.
	 * @return true while every key belongs to this widget
	 */
	protected boolean capturesKeys() {
		return false;
	}

	/**
	 * Each key that reaches the window while this widget has the focus (a press, a repeat, a release), before anything
	 * uses it: the shortcuts, the window (Escape closing a popover), the widget itself. To follow the keys in a row
	 * (the text area's Escape then Tab), whoever takes them. Nothing by default.
	 * @param event the key
	 */
	void keyArrives(final EventEntry event) {}

	/**
	 * For a list of rows: scroll to show a row and give the point of the window a click on it lands on, where the
	 * window of a test ({@code HeadlessUi.select}) clicks.
	 * @param row what names the row (the item of a {@code ListView}, the node of a {@code TreeView}, the index of the
	 *        list of a {@code Select})
	 * @return the point in the window, null when this widget has no such row to show (the default)
	 */
	protected Vector2f rowClickPoint(final Object row) {
		return null;
	}

	/**
	 * A key offered to the shortcuts of the whole window: the widget that has the focus did not use it (neither as a
	 * shortcut of its own nor as a key), or nothing has the focus. A {@code MenuBar} runs here the item of its menus
	 * that shows the key. Only the presses of keys held with Control, Alt or Meta, and of F1 to F12, come here (the
	 * others belong to the widgets; a modifier pressed alone never comes), never repeated, never while a pop-up is
	 * open; the context takes the repeats and the release of a key used here. Return true for a key used: the walk
	 * stops. Offered by {@link Window} to its widgets shown and enabled, a widget before what it holds.
	 * @param special The modifiers held.
	 * @param unicodeValue The character typed (0 or null for a key that types none).
	 * @param kbMove The key.
	 * @param isDown true (only presses are offered).
	 * @return true if the key was used
	 */
	protected boolean onEventWindowShortCut(
			final KeySpecial special,
			final Character unicodeValue,
			final KeyKeyboard kbMove,
			final boolean isDown) {
		return false;
	}

	private void notifyFocusChange(final boolean focused) {
		Widget up = getParentWidget();
		while (up != null) {
			up.onDescendantFocusChange(this, focused);
			up = up.getParentWidget();
		}
	}

	/**
	 * A widget under this one got or lost the focus (called for each widget above it, the nearest
	 * first). For a container that reacts to the focus of its content (PopoverTrigger).
	 * @param widget the widget that got or lost the focus
	 * @param focused true when it got the focus
	 */
	protected void onDescendantFocusChange(final Widget widget, final boolean focused) {}

	/**
	 * Event of the focus has been grabed by the current widget
	 */
	protected void onGetFocus() {}

	/**
	 * Event of the focus has been lost by the current widget
	 */
	protected void onLostFocus() {}

	protected void onRegenerateDisplay() {}

	/**
	 * The least size the application asks for, in pixels of the screen: the fixed size where one is set, else the
	 * least size (0 when none). A widget that measures a text may use it; the layout applies it anyway.
	 * @return the least size asked
	 */
	protected Vector2f getAskedMinSize() {
		return new Vector2f(this.propertyWidth > 0.0f ? px(this.propertyWidth) : px(this.propertyMinWidth),
				this.propertyHeight > 0.0f ? px(this.propertyHeight) : px(this.propertyMinHeight));
	}

	/**
	 * The largest size the application asks for, in pixels of the screen: the fixed size where one is set, else the
	 * largest size ({@link Float#MAX_VALUE} when none). A text wraps at its width.
	 * @return the largest size asked
	 */
	protected Vector2f getAskedMaxSize() {
		return new Vector2f(this.propertyWidth > 0.0f ? px(this.propertyWidth) : px(this.propertyMaxWidth),
				this.propertyHeight > 0.0f ? px(this.propertyHeight) : px(this.propertyMaxHeight));
	}

	/**
	 * A length, a weight or a percent given by the application: never negative.
	 * @param value the value
	 * @return the value, 0 when it is negative
	 * @throws IllegalArgumentException when the value is not a number
	 */
	private static float nonNegative(final float value) {
		if (Float.isNaN(value)) {
			throw new IllegalArgumentException("a size, a weight or a percent cannot be NaN");
		}
		return Math.max(0.0f, value);
	}

	/**
	 * A step of zoom asked by the wheel with the control key (a scroll view): nothing by default.
	 * @param range the steps, positive to zoom in
	 */
	void changeZoom(final float range) {
		// nothing by default
	}

	/**
	 * A size or a layout property changed: the widget is drawn and laid out again.
	 */
	protected void onLayoutPropertyChange() {
		requestRedraw();
		requestLayout();
	}

	/**
	 * Convert the absolute position in the local Position (Relative)
	 * @param pos Absolute position that you request conversion.
	 * @return The relative position.
	 */
	public Vector2f relativePosition(final Vector2f pos) {
		return pos.less(this.origin);
	}

	/**
	 * Something changed that may change the size this widget wants, or the place of what it holds: it is measured and
	 * placed again, with what it holds, before the next drawing (once, however many times it asks). When it wants the
	 * size it had, nothing else moves; else its parent is measured in turn, up to the first one that keeps its size (a
	 * fixed size, a scroll view, a container larger than what it holds). A widget out of the window, or hidden, is
	 * laid out when it shows.
	 *
	 * <p>A widget author calls it from each setter that changes what {@code measure()} computes: nothing measures the
	 * widget again otherwise, as long as its parent keeps its size.
	 */
	public void requestLayout() {
		UiLoop.checkThread(this, "changed");
		LayoutPass.ask(this);
	}

	/**
	 * remove the focus on this widget
	 * @return return true if the widget have release his focus (if he has it)
	 */
	public boolean releaseFocus() {
		if (this.propertyCanFocus) {
			if (this.hasFocus) {
				this.hasFocus = false;
				// the grab of the pointer goes with the focus (the application grabs again when the focus comes back)
				unGrabCursor();
				// the focused state of the style (the ring) goes: every widget draws again, not only those that ask
				requestRedraw();
				onLostFocus();
				notifyFocusChange(false);
				final TooltipManager tooltips = getTooltipManager();
				if (tooltips != null) {
					tooltips.onFocusLost(this);
				}
			}
			return true;
		}
		return false;
	}

	/**
	 * Set the cursor shown while the pointer is over the widget (and over the children that give none of their own): it
	 * wins over the {@code mouse-cursor} of the style, and a disabled widget still shows the arrow. It is shown at once when
	 * the pointer is over the widget; it is not the cursor of the window: leaving the widget gives back the cursor of the
	 * one the pointer enters.
	 * @param newCursor the cursor, null to give it back to the style
	 */
	public void setCursor(final Cursor newCursor) {
		if (this.propertyCursor == newCursor) {
			return;
		}
		this.propertyCursor = newCursor;
		refreshCursor();
	}

	/**
	 * The focus is asked for again by the keyboard or the code, for the widget that has it: once a click gave it,
	 * the ring shows from now on (a click on it again does not hide the ring of the keyboard).
	 */
	void focusAskedAgain() {
		if (this.hasFocus && this.focusFromPointer) {
			final WidgetManager manager = getWidgetManager();
			if (!manager.isRestoringFocus() && !manager.isPointerFocusChange()) {
				this.focusFromPointer = false;
				requestRedraw();
			}
		}
	}

	/**
	 * set focus on this widget
	 * @return return true if the widget keep the focus
	 */
	boolean setFocus() {
		LOGGER.trace("set focus (start) *propertyCanFocus={} this.hasFocus={}", this.propertyCanFocus, this.hasFocus);
		if (this.propertyCanFocus) {
			if (!this.hasFocus) {
				this.hasFocus = true;
				final WidgetManager manager = getWidgetManager();
				if (!manager.isRestoringFocus()) {
					this.focusFromPointer = manager.isPointerFocusChange();
				}
				// the focused state of the style (the ring) comes: every widget draws again, not only those that ask
				requestRedraw();
				onGetFocus();
				notifyFocusChange(true);
				// a focus given on behalf of the keyboard shows the tooltip of the widget
				if (getWidgetManager().isKeyboardFocusChange()) {
					final TooltipManager tooltips = getTooltipManager();
					if (tooltips != null) {
						tooltips.onKeyboardFocus(this);
					}
				}
			}
			LOGGER.trace("set focus (stop) ret true");
			return true;
		}
		LOGGER.trace("set focus (stop) ret false");
		return false;
	}

	/**
	 * Let every held key repeat to this widget (a game view that wants each repeat), not only the keys that edit or
	 * move (see {@link #getKeyboardRepeat()}).
	 * @param state true: every key repeats
	 */
	protected void setKeyboardRepeat(final boolean state) {
		this.allowRepeatKeyboardEvent = state;
	}

	/**
	 * How many quick clicks in a row the widget tells apart: 1, each click is a {@code KeyStatus.pressSingle}; 2, a
	 * quick second one is a {@code pressDouble}; 3 (the default), a third one a {@code pressTriple}.
	 * @param numberState the number of clicks told apart [0..3]
	 */
	public void setMaxClickCount(final int numberState) {
		this.limitMouseEvent = numberState;
	}

	/**
	 * set the zoom property of the widget.
	 * @param newVal offset value.
	 */
	protected void setOffset(final Vector2f newVal) {
		LOGGER.trace("Set offset: {}", newVal);
		if (this.offset != newVal) {
			if (!newVal.equals(this.offset)) {
				this.layoutState.moved();
			}
			this.offset = newVal;
			requestRedraw();
		}
	}

	/**
	 * Set the origin of the widget: its absolute position in the window, in pixels of the screen. Called by the parent
	 * that places the widget (a container uses {@code placeChild}); a widget does not move itself.
	 * @param pos Position of the origin.
	 */
	protected void setOrigin(final Vector2f pos) {
		if (!pos.equals(this.origin)) {
			this.layoutState.moved();
		}
		this.origin = pos;
	}

	/**
	 * Move the widget and every widget in it by a delta, without a layout (INTERNAL: the per-frame fast path of a
	 * slide; the sizes stay, the next layout places them again).
	 * @param delta the move, in pixels
	 */
	final void shiftTree(final Vector2f delta) {
		setOrigin(this.origin.add(delta));
		for (final Widget child : treeChildren()) {
			if (child != null) {
				child.shiftTree(delta);
			}
		}
		requestRedraw();
	}

	public void setFocusable(final boolean canFocus) {
		if (this.propertyCanFocus == canFocus) {
			return;
		}
		this.propertyCanFocus = canFocus;
		if (this.propertyCanFocus) {
			return;
		}
		if (this.hasFocus) {
			releaseFocus();
		}
	}

	/**
	 * Make Tab and Shift+Tab stop on this widget, or not ({@link #isTabStop()}). The fields, buttons, check
	 * boxes, lists... of ewol are tab stops; a widget of an application that takes the focus is not, unless it asks.
	 * @param tabStop true to stop on it
	 */
	public void setTabStop(final boolean tabStop) {
		this.propertyTabStop = tabStop;
	}

	// ========================================================================
	// Layout properties (one model: grow, stretch, align; sizes in logical pixels)
	// ========================================================================

	/**
	 * The share of the free space this widget takes along the axis of its parent (a row: the width, a column: the
	 * height); in a container without an axis (a single child, a layer, a grid cell), a widget that grows fills its
	 * slot. 0 (the default of every widget but the lists, trees and scroll views) keeps the natural size.
	 * @return the weight
	 */
	public float getGrow() {
		return this.propertyGrow;
	}

	/**
	 * Set the share of the free space this widget takes along the axis of its parent ({@link #getGrow()}): two
	 * children with weights 1 and 2 take a third and two thirds of it. Nothing propagates to the parent: a container
	 * grows only when it is told to.
	 * @param weight the weight, 0 for none (negative counts as 0)
	 */
	public void setGrow(final float weight) {
		final float value = nonNegative(weight);
		if (this.propertyGrow == value) {
			return;
		}
		this.propertyGrow = value;
		onLayoutPropertyChange();
	}

	/**
	 * Whether this widget takes the whole slot across the axis of its parent (a row: the height, a column: the
	 * width); in a container without an axis it fills its slot. Off for the controls, on for the containers, the
	 * lists, the trees and the scroll views.
	 * @return true when it stretches
	 */
	public boolean isStretch() {
		return this.propertyStretch;
	}

	/**
	 * Make this widget take the whole slot across the axis of its parent, or keep its natural size there.
	 * @param stretch true to stretch
	 */
	public void setStretch(final boolean stretch) {
		if (this.propertyStretch == stretch) {
			return;
		}
		this.propertyStretch = stretch;
		onLayoutPropertyChange();
	}

	/**
	 * Where this widget sits in the slot its parent hands out, when the slot is larger; on a container, also where
	 * its group of children sits and the alignment of the children that have none.
	 * @return the alignment, null when the parent's is used
	 */
	public Alignment getAlign() {
		return this.propertyAlign;
	}

	/**
	 * Set where this widget sits in its slot ({@link #getAlign()}).
	 * @param align the alignment, null for the one the parent gives its children
	 */
	public void setAlign(final Alignment align) {
		if (this.propertyAlign == align) {
			return;
		}
		this.propertyAlign = align;
		onLayoutPropertyChange();
	}

	/** @return the least width asked for, in logical pixels (0: the content's) */
	public float getMinWidth() {
		return this.propertyMinWidth;
	}

	/** @param width the least width, in logical pixels (0: the content's) */
	public void setMinWidth(final float width) {
		final float value = nonNegative(width);
		if (this.propertyMinWidth == value) {
			return;
		}
		this.propertyMinWidth = value;
		onLayoutPropertyChange();
	}

	/** @return the least height asked for, in logical pixels (0: the content's) */
	public float getMinHeight() {
		return this.propertyMinHeight;
	}

	/** @param height the least height, in logical pixels (0: the content's) */
	public void setMinHeight(final float height) {
		final float value = nonNegative(height);
		if (this.propertyMinHeight == value) {
			return;
		}
		this.propertyMinHeight = value;
		onLayoutPropertyChange();
	}

	/** @return the largest width asked for, in logical pixels ({@link Float#MAX_VALUE}: none) */
	public float getMaxWidth() {
		return this.propertyMaxWidth;
	}

	/** @param width the largest width, in logical pixels ({@link Float#MAX_VALUE}: none) */
	public void setMaxWidth(final float width) {
		final float value = nonNegative(width);
		if (this.propertyMaxWidth == value) {
			return;
		}
		this.propertyMaxWidth = value;
		onLayoutPropertyChange();
	}

	/** @return the largest height asked for, in logical pixels ({@link Float#MAX_VALUE}: none) */
	public float getMaxHeight() {
		return this.propertyMaxHeight;
	}

	/** @param height the largest height, in logical pixels ({@link Float#MAX_VALUE}: none) */
	public void setMaxHeight(final float height) {
		final float value = nonNegative(height);
		if (this.propertyMaxHeight == value) {
			return;
		}
		this.propertyMaxHeight = value;
		onLayoutPropertyChange();
	}

	/**
	 * The fixed width asked for, in logical pixels: it wins over the content, the least and the largest widths. It is
	 * what is asked, not the width the widget was given by the layout.
	 * @return the width, 0 when none
	 */
	public float getWidth() {
		return this.propertyWidth;
	}

	/** @param width the fixed width, in logical pixels, 0 for none ({@link #getWidth()}) */
	public void setWidth(final float width) {
		final float value = nonNegative(width);
		if (this.propertyWidth == value) {
			return;
		}
		this.propertyWidth = value;
		onLayoutPropertyChange();
	}

	/**
	 * The fixed height asked for, in logical pixels ({@link #getWidth()}).
	 * @return the height, 0 when none
	 */
	public float getHeight() {
		return this.propertyHeight;
	}

	/** @param height the fixed height, in logical pixels, 0 for none */
	public void setHeight(final float height) {
		final float value = nonNegative(height);
		if (this.propertyHeight == value) {
			return;
		}
		this.propertyHeight = value;
		onLayoutPropertyChange();
	}

	/**
	 * The width in percent of the slot the parent hands out (a row: its width; a column, a single child: the width of
	 * the parent's inside), never of the window. The least and largest widths still hold.
	 * @return the percent, 0 when none
	 */
	public float getWidthPercent() {
		return this.propertyWidthPercent;
	}

	/** @param percent the width in percent of the parent's slot, 0 for none ({@link #getWidthPercent()}) */
	public void setWidthPercent(final float percent) {
		final float value = nonNegative(percent);
		if (this.propertyWidthPercent == value) {
			return;
		}
		this.propertyWidthPercent = value;
		onLayoutPropertyChange();
	}

	/**
	 * The height in percent of the slot the parent hands out ({@link #getWidthPercent()}).
	 * @return the percent, 0 when none
	 */
	public float getHeightPercent() {
		return this.propertyHeightPercent;
	}

	/** @param percent the height in percent of the parent's slot, 0 for none */
	public void setHeightPercent(final float percent) {
		final float value = nonNegative(percent);
		if (this.propertyHeightPercent == value) {
			return;
		}
		this.propertyHeightPercent = value;
		onLayoutPropertyChange();
	}

	/**
	 * Show or hide the widget.
	 * @param visible true to show it, false to hide it
	 */
	public void setVisible(final boolean visible) {
		if (this.propertyHide == !visible) {
			return;
		}
		this.propertyHide = !visible;
		requestRedraw();
		requestLayout();
		tooltipTreeChanged();
	}

	/**
	 * Set the size of the widget, in pixels of the screen. Called by the parent that places the widget (a container
	 * uses {@code placeChild}); a widget does not size itself, it says what it needs in {@code measure()}.
	 * @param value the size in pixels of the screen
	 */
	protected void setSize(final Vector2f value) {
		if (!value.equals(this.size)) {
			this.layoutState.moved();
		}
		this.size = value;
		if (this.size.x() > 15000) {
			return;
		}
	}

	/**
	 * set the zoom property of the widget
	 * @param newVal newZoom value
	 */
	public void setZoom(final float newVal) {
		if (this.zoom == newVal) {
			return;
		}
		this.zoom = FMath.avg(0.0000001f, newVal, 1000000.0f);
		requestRedraw();
	}

	/**
	 * Run an action when a key is pressed while this widget has the focus, or a widget inside it has it (the nearest
	 * container of the focused widget first; a pop-up is the last one asked). A window: while it is shown, before the
	 * widget that has the focus. A container or a window does not get a key the focused text field edits with (see
	 * {@link #editsTextWith}), and nothing under a pop-up gets a key while it is open (a dialog, a menu: the pop-up
	 * and what it holds do; a popover and a toast hold nothing). The key is used: it types nothing and goes no
	 * further. The keys are joined by
	 * {@code +}, in any case: {@code ctrl+s}, {@code Ctrl+Shift+Z}, {@code alt+F4}, {@code F2} (see
	 * {@link EventShortCut#parse(String, String)}). The last shortcut added for a key wins.
	 * @param keys the keys of the shortcut
	 * @param action what the key runs (not null)
	 * @return this widget for chaining
	 * @throws IllegalArgumentException for keys that are not a shortcut, or a null action
	 */
	public Widget shortcut(final String keys, final Runnable action) {
		final String name = getClass().getSimpleName() + ".shortcut(\"" + keys + "\")";
		if (action == null) {
			throw new IllegalArgumentException(name + ": the action is null");
		}
		final EventShortCut parsed = EventShortCut.parseOrThrow(name, keys);
		this.localShortcut.add(new Shortcut(parsed, action, shortcutName(keys)));
		return this;
	}

	/**
	 * Remove the shortcuts added by {@link #shortcut(String, Runnable)} for these keys (compared without regard to case
	 * or spaces around the parts: {@code "Ctrl+K"} removes {@code "ctrl+k"}).
	 * @param keys the keys of the shortcut, as given to {@code shortcut}
	 * @return true when at least one shortcut was removed
	 */
	public boolean removeShortcut(final String keys) {
		final String name = shortcutName(keys);
		return this.localShortcut.removeIf(entry -> entry.name().equals(name));
	}

	private static String shortcutName(final String keys) {
		return keys == null ? "" : keys.replace(" ", "").toLowerCase(Locale.ROOT);
	}

	/**
	 * display the  keyboard (if needed)
	 */
	protected void showKeyboard() {
		EwolObject.getContext().keyboardShow();
	}

	/**
	 * {SYSTEM} extern interface to request a draw ...  (called by the drawing thread [Android, X11, ...])
	 * This function generate a clipping with the view-port openGL system. Like this a widget draw can not draw over an
	 * other widget. Called by the parent of the widget (a container draws its children with {@code drawChild}); a
	 * widget draws in {@code onDraw()}.
	 * @note This function is  for the scrolled widget, and the more complicated openGL widget
	 * @param displayProp properties of the current display
	                                                              /-. displayProp.this.windowsSize
	      *------------------------------------------------------*
	      |                                                      |
	      |                                           this.size  |
	      |                                                 /    |
	      |                        *-----------------------*     |
	      |                        '                       '     |
	      |                        ' displayProp.this.size '     |
	      |              Viewport  '          /            '     |
	      |              o---------'---------o             '     |
	      |              |         '         |             '     |
	      |              |         '         |             '     |
	      |              |         '         |             '     |
	      |              |         '         |             '     |
	      |              |         *-----------------------*     |
	      |              |        /          |                   |
	      |              |this.offset        |                   |
	      |              |                   |                   |
	      |              o-------------------o                   |
	      |             /                                        |
	      |displayProp.this.origin                               |
	      |                                                      |
	      *------------------------------------------------------*
	     /
	   (0,0)
	 */
	protected void systemDraw(final DrawProperty displayProp) {
		systemDrawWidget(displayProp);
	}

	/**
	 * {SYSTEM} The translation of the camera of a widget drawn in a viewport of {@code width} x {@code height}:
	 * the projection spans -size/2..size/2, so the point (0,0) of the widget is at the bottom-left corner of the
	 * viewport when the camera is moved by exactly -size/2. Only the scroll offset is cut to whole pixels (to
	 * keep the text sharp): cutting -size/2 too moved the content by half a pixel in a viewport of odd size,
	 * and the last pixel column or row of a widget (the right border of a button) was clipped.
	 * @param width the width of the viewport in pixels
	 * @param height the height of the viewport in pixels
	 * @param offset the scroll offset of the widget
	 * @param downOffsetX the part of the widget cut on the left by its parents
	 * @param downOffsetY the part of the widget cut at the bottom by its parents
	 * @return the translation of the camera
	 */
	protected static Vector3f cameraTranslation(final float width, final float height, final Vector2f offset,
			final int downOffsetX, final int downOffsetY) {
		final Vector3f shift = new Vector3f(offset.x() + downOffsetX, offset.y() + downOffsetY, 0.0f).clipInteger();
		return new Vector3f(-width / 2 + shift.x(), -height / 2 + shift.y(), -1.0f);
	}

	protected void systemDrawWidget(final DrawProperty displayProp) {
		//LOGGER.info("[" + getId() + "] Draw : [" + propertyName + "] t=" + getObjectType() + " o=" + this.origin + "  s=" << this.size << " hide=" << propertyHide);
		if (this.propertyHide) {
			// widget is hidden ...
			return;
		}
		// check if the element is displayable in the windows :
		if (displayProp.windowsSize().x() < this.origin.x() || displayProp.windowsSize().y() < this.origin.y()) {
			// out of the windows  == > nothing to display ...
			return;
		}

		notePendingFocusRing(displayProp);
		final DrawProperty tmpSize = clipOf(displayProp);
		if (tmpSize.size().x() <= 0 || tmpSize.size().y() <= 0) {
			return;
		}
		drawInClip(tmpSize, () -> {
			if (this.drawDebugBorder != null) {
				this.drawDebugBorder.draw();
			}
			onDraw();
		});
	}

	/**
	 * Draw in the coordinates of the widget (0,0 on its origin, its scroll offset and zoom), in a clip of the window.
	 * @param clip the part of the window drawn in, not empty
	 * @param drawer what draws
	 */
	private void drawInClip(final DrawProperty clip, final Runnable drawer) {
		// (scaled around the center of an overlay that opens or closes)
		OverlayMotion.setViewPort(this, clip.origin(), clip.size());
		// the clip starts after the origin when the parents cut the widget (negative), before it for the clip of the
		// focus ring (positive): the GUI 0,0 stays on the widget's origin
		final int downOffsetX = (int) (this.origin.x() - clip.origin().x());
		final int downOffsetY = (int) (this.origin.y() - clip.origin().y());
		// translate the display to have a GUI 0,0 position on the left bottom corner
		final Matrix4f tmpTranslate = Matrix4f.createMatrixTranslate(
				cameraTranslation(clip.size().x(), clip.size().y(), this.offset, downOffsetX, downOffsetY));
		final Matrix4f tmpScale = Matrix4f.createMatrixScale(this.zoom, this.zoom, 1.0f);
		final Matrix4f tmpProjection = Matrix4f.createMatrixOrtho(-clip.size().x() / 2, clip.size().x() / 2,
				-clip.size().y() / 2, clip.size().y() / 2, -500, 500);
		UiFrame.push();
		// the rectangle of the widget (not only its clip), for the 3D views that place themselves in the target
		// (scaled and slid like the viewport while a pop-up opens or closes)
		final float[] moved = OverlayMotion.moved(this, this.origin.x(), this.origin.y(), this.size.x(), this.size.y());
		final PixelRect outerRect = UiFrame.widgetRect(moved[0], moved[1], moved[2], moved[3]);
		try {
			UiFrame.projection(tmpProjection);
			UiFrame.camera(tmpScale.multiply(tmpTranslate));
			drawer.run();
		} finally {
			UiFrame.restoreWidgetRect(outerRect);
			// a widget that throws (under the veil of a pop-up, whose capture catches it) leaves the matrix stack balanced
			UiFrame.pop();
		}
	}

	/**
	 * {SYSTEM} Entry event (only meta widget might overwrite this function).
	 * @param event Event properties
	 * @return true if the event has been used
	 * @return false if the event has not been used
	 */
	protected boolean systemEventEntry(final EntrySystem event) {
		if (getParentObject() instanceof final Widget up) {
			if (up.systemEventEntry(event)) {
				return true;
			}
		}
		// A disabled widget takes no input (the widgets around it still may).
		return !isDisabled() && onEventEntry(event.event());
	}

	/**
	 * {SYSTEM} system event input (only meta widget might overwrite this function).
	 * @param event Event properties
	 * @return true the event is used
	 * @return false the event is not used
	 */
	protected boolean systemEventInput(final InputSystem event) {
		// the pointer moves over, or leaves, this widget (the target of the event, not a widget it bubbles up through)
		if (event.dest() == this) {
			notifyTooltipPointer(event, this);
		}
		if (getParentObject() != null) {
			final Widget up = (Widget) getParentObject();
			if (up != null) {
				if (up.systemEventInput(event)) {
					return true;
				}
			}
		}
		return !isDisabled() && onEventInput(event.event());
	}

	/**
	 * Event generated when a redraw is needed
	 */
	protected void systemRegenerateDisplay() {
		if (this.propertyHide) {
			// not measured nor placed while it is hidden: what it draws is built when it shows (its request stays)
			return;
		}
		if (this.drawDebugBorder != null) {
			this.drawDebugBorder.clear();
			this.drawDebugBorder.setColor(Color.RED);
			this.drawDebugBorder.setPos(1, 1);
			this.drawDebugBorder.setThickness(1);
			this.drawDebugBorder.lineRel(this.size.x() - 2, 0);
			this.drawDebugBorder.setPos(this.size.x() - 1, 1);
			this.drawDebugBorder.lineRel(0, this.size.y() - 2);
			this.drawDebugBorder.setPos(this.size.x() - 1, this.size.y() - 1);
			this.drawDebugBorder.lineRel(-this.size.x() - 2, 0);
			this.drawDebugBorder.setPos(1, this.size.y() - 1);
			this.drawDebugBorder.lineRel(0, -this.size.y() - 2);
			this.drawDebugBorder.flush();
		}
		// built again: asked for, or a new theme (the hook consumes both)
		final boolean rebuilt = this.needRegenerateDisplay || this.drawnThemeGeneration != ThemeManager.generation();
		if (rebuilt) {
			Widget.regenerations++;
		}
		onRegenerateDisplay();
		if (rebuilt || this.focusRingBuilt != isFocusRingShown()) {
			regenerateFocusRing();
		}
	}

	/**
	 * Give the pointer back ({@link #grabCursor()}): gale shows it and its moves are positions of the window again. Does
	 * nothing when this widget does not hold the grab.
	 */
	public void unGrabCursor() {
		if (getGrabStatus()) {
			EwolObject.getContext().inputEventUnGrabPointer();
		}
	}

	/**
	 * Grab events for drag operations. While grabbed, leave/enter events
	 * are suppressed for this widget during active drag. The cursor still
	 * moves freely. The grab is automatically released on mouse button UP.
	 *
	 * Unlike {@link #grabCursor()} which locks the cursor for FPS-style
	 * relative movement, this only suppresses leave/enter events to allow
	 * smooth drag operations when the cursor exits the widget bounds.
	 */
	protected void grabEvents() {
		EwolObject.getContext().inputEventGrabEvents(this);
	}

	/**
	 * Release the event grab. Leave/enter events resume normal behavior.
	 */
	protected void unGrabEvents() {
		EwolObject.getContext().inputEventUnGrabEvents();
	}

	// ========================================================================
	// Fluent API methods
	// ========================================================================
	
	/**
	 * Fluent method to show or hide the widget.
	 * @param visible true to show, false to hide
	 * @return this widget for chaining
	 */
	public Widget visible(final boolean visible) {
		setVisible(visible);
		return this;
	}
	
	/**
	 * Fluent method: take the free space along the axis of the parent, weight 1 ({@link #setGrow(float)}).
	 * @return this widget for chaining
	 */
	public Widget grow() {
		setGrow(1.0f);
		return this;
	}

	/**
	 * Fluent method: take a share of the free space along the axis of the parent ({@link #setGrow(float)}).
	 * @param weight the weight, 0 for none
	 * @return this widget for chaining
	 */
	public Widget grow(final float weight) {
		setGrow(weight);
		return this;
	}

	/**
	 * Fluent method: take the whole slot across the axis of the parent ({@link #setStretch(boolean)}).
	 * @return this widget for chaining
	 */
	public Widget stretch() {
		setStretch(true);
		return this;
	}

	/**
	 * Fluent method: take the whole slot across the axis of the parent, or not ({@link #setStretch(boolean)}).
	 * @param stretch true to stretch
	 * @return this widget for chaining
	 */
	public Widget stretch(final boolean stretch) {
		setStretch(stretch);
		return this;
	}

	/**
	 * Fluent method: where the widget sits in its slot ({@link #setAlign(Alignment)}).
	 * @param align the alignment, null for the parent's
	 * @return this widget for chaining
	 */
	public Widget align(final Alignment align) {
		setAlign(align);
		return this;
	}

	/**
	 * Fluent method: the least size, in logical pixels.
	 * @param width the least width (0: the content's)
	 * @param height the least height (0: the content's)
	 * @return this widget for chaining
	 */
	public Widget minSize(final float width, final float height) {
		setMinWidth(width);
		setMinHeight(height);
		return this;
	}

	/**
	 * Fluent method: the least width, in logical pixels.
	 * @param width the least width (0: the content's)
	 * @return this widget for chaining
	 */
	public Widget minWidth(final float width) {
		setMinWidth(width);
		return this;
	}

	/**
	 * Fluent method: the least height, in logical pixels.
	 * @param height the least height (0: the content's)
	 * @return this widget for chaining
	 */
	public Widget minHeight(final float height) {
		setMinHeight(height);
		return this;
	}

	/**
	 * Fluent method: the largest size, in logical pixels.
	 * @param width the largest width
	 * @param height the largest height
	 * @return this widget for chaining
	 */
	public Widget maxSize(final float width, final float height) {
		setMaxWidth(width);
		setMaxHeight(height);
		return this;
	}

	/**
	 * Fluent method: the largest width, in logical pixels.
	 * @param width the largest width
	 * @return this widget for chaining
	 */
	public Widget maxWidth(final float width) {
		setMaxWidth(width);
		return this;
	}

	/**
	 * Fluent method: the largest height, in logical pixels.
	 * @param height the largest height
	 * @return this widget for chaining
	 */
	public Widget maxHeight(final float height) {
		setMaxHeight(height);
		return this;
	}

	/**
	 * Fluent method: a fixed width, in logical pixels ({@link #setWidth(float)}).
	 * @param width the width, 0 for none
	 * @return this widget for chaining
	 */
	public Widget width(final float width) {
		setWidth(width);
		return this;
	}

	/**
	 * Fluent method: a fixed height, in logical pixels ({@link #setHeight(float)}).
	 * @param height the height, 0 for none
	 * @return this widget for chaining
	 */
	public Widget height(final float height) {
		setHeight(height);
		return this;
	}

	/**
	 * Fluent method: the width in percent of the slot the parent hands out ({@link #setWidthPercent(float)}).
	 * @param percent the percent, 0 for none
	 * @return this widget for chaining
	 */
	public Widget widthPercent(final float percent) {
		setWidthPercent(percent);
		return this;
	}

	/**
	 * Fluent method: the height in percent of the slot the parent hands out ({@link #setHeightPercent(float)}).
	 * @param percent the percent, 0 for none
	 * @return this widget for chaining
	 */
	public Widget heightPercent(final float percent) {
		setHeightPercent(percent);
		return this;
	}

	/**
	 * Fluent method: no least size of the application (the content's).
	 * @return this widget for chaining
	 */
	public Widget clearMinSize() {
		setMinWidth(0.0f);
		setMinHeight(0.0f);
		return this;
	}

	/**
	 * Fluent method: no largest size of the application.
	 * @return this widget for chaining
	 */
	public Widget clearMaxSize() {
		setMaxWidth(Float.MAX_VALUE);
		setMaxHeight(Float.MAX_VALUE);
		return this;
	}

	/**
	 * Fluent method to enable focus.
	 * @param canFocus true to enable focus
	 * @return this widget for chaining
	 */
	public Widget focusable(final boolean canFocus) {
		setFocusable(canFocus);
		return this;
	}

	/**
	 * Fluent method to make Tab and Shift+Tab stop on this widget, or not ({@link #setTabStop}).
	 * @param tabStop true to stop on it
	 * @return this widget for chaining
	 */
	public Widget tabStop(final boolean tabStop) {
		setTabStop(tabStop);
		return this;
	}

	/**
	 * Fluent method to choose the theme style (a variant, a style of the application).
	 * @param styleName the style name, null for the style of the widget's class
	 * @return this widget for chaining
	 */
	public Widget style(final String styleName) {
		setStyleName(styleName);
		return this;
	}

	/**
	 * Fluent method to disable the widget (no input, drawn disabled).
	 * @param disabled true to disable
	 * @return this widget for chaining
	 */
	public Widget disabled(final boolean disabled) {
		setDisabled(disabled);
		return this;
	}

	/**
	 * Fluent method to set the cursor shown over the widget ({@link #setCursor(Cursor)}).
	 * @param cursor the cursor, null to give it back to the {@code mouse-cursor} of the style
	 * @return this widget for chaining
	 */
	public Widget cursor(final Cursor cursor) {
		setCursor(cursor);
		return this;
	}
}
