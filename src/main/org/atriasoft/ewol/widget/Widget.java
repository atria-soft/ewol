/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.atriasoft.esignal.Connection;
import org.atriasoft.esignal.Signal;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.ewol.internal.WidgetDeserializer;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.ewol.resource.OwnedResources;
import org.atriasoft.ewol.theme.Contrast;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.meta.TooltipManager;
import org.atriasoft.gale.backend3d.OpenGL;
import org.atriasoft.gale.context.ClipboardList;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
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
@JsonDeserialize(using = WidgetDeserializer.class)
public class Widget extends EwolObject {
	private static final Logger LOGGER = LoggerFactory.getLogger(Widget.class);
	/** The package of the widgets a theme names by their class (see {@link #getStyle()}). */
	private static final String EWOL_PACKAGE = "org.atriasoft.ewol.";
	/** Keyboard repeat events enabled */
	private boolean allowRepeatKeyboardEvent = true;
	private Cursor cursorDisplay = Cursor.arrow;
	private final CompositingDrawing drawDebugBorder = null;
	private boolean grabCursor = false;
	private boolean hasFocus = false;
	/** Stack trace captured at widget creation for source inspection */
	private final StackTraceElement[] creationTrace;
	/** Maximum number of mouse events supported [0..3] */
	private int limitMouseEvent = 3;
	private final List<EventShortCut> localShortcut = new ArrayList<>();
	/** The resources this widget created or kept (color files...), released when it is collected; built at the first one. */
	private OwnedResources ownedResources = null;
	/** The connections of the listeners given to this widget ({@link #keepConnection}); built at the first one. */
	private List<Connection> keptConnections = null;
	/** The name of the theme style chosen for this widget, null for the one of its class. */
	private String propertyStyle = null;
	/** The style of the theme this widget takes, resolved for {@link #cachedStyleGeneration}. */
	private Style cachedStyle = null;
	private long cachedStyleGeneration = -1;
	/** The implicit style name {@link #cachedStyle} was resolved with. */
	private String cachedImplicitStyleName = null;
	/** The theme generation this widget was last drawn with (see {@link #needRedraw()}). */
	private long drawnThemeGeneration = -1;
	/** The widget takes no input and is drawn in its disabled state (and so are its children). */
	protected boolean propertyDisabled = false;
	/** The text of the tooltip, null for none: the only thing a widget keeps of it (the card is built when it is shown). */
	private String propertyTooltip = null;
	/** The bold first line of the tooltip, null for none. */
	private String propertyTooltipTitle = null;
	/** The widget was taken out of its parent (and not put back): no tooltip for it or what it holds. */
	private boolean detached = false;
	
	protected Vector2f maxSize = Vector2f.MAX_VALUE;
	protected Vector2f minSize = Vector2f.ZERO;
	protected boolean needRegenerateDisplay = true;
	protected Vector2f offset = Vector2f.ZERO;
	protected Vector2f origin = Vector2f.ZERO;
	protected boolean propertyCanFocus = false;
	/**
	 * Tab and Shift+Tab stop on this widget (a field, a button, a list): see {@link #isTabStop()}. Off by
	 * default, so that a widget of an application that takes the focus (a game view) never loses Tab to a traversal.
	 */
	protected boolean propertyTabStop = false;
	protected Vector2b propertyExpand = Vector2b.FALSE;
	protected Vector2b propertyExpandIfFree = Vector2b.FALSE;
	protected Vector2b propertyFill = Vector2b.FALSE;
	protected Gravity propertyGravity = Gravity.CENTER;
	protected boolean propertyHide = false;
	protected Dimension2f propertyMaxSize = new Dimension2f(Vector2f.MAX_VALUE, Distance.PIXEL);
	protected Dimension2f propertyMinSize = new Dimension2f(Vector2f.ZERO, Distance.PIXEL);
	
	public Signal<String> signalShortcut = new Signal<>();
	
	protected Vector2f size = Vector2f.VALUE_16;
	protected float zoom = 1.0f;

	/**
	 * Constructor of the widget classes
	 * @return (no exception generated (not managed in embedded platform))
	 */
	public Widget() {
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

	/**
	 * Keep a connection as long as this widget lives. A signal holds the connection of a listener only
	 * weakly: a listener whose connection nobody keeps stops at the next garbage collection. Every fluent
	 * {@code onX(...)} of a widget keeps the connection of its listener here, on the widget whose signal it
	 * listens to: the listener then lives as long as the widget, and goes with it (a listener that captures
	 * the widget makes a cycle inside the widget only, which the garbage collector takes). The connections
	 * are closed when the widget is destroyed: a destroyed widget holds no listener.
	 * @param connection The connection returned by {@code connect(...)} (null accepted).
	 * @return {@code connection}.
	 */
	protected final Connection keepConnection(final Connection connection) {
		if (connection == null) {
			return null;
		}
		if (this.keptConnections == null) {
			this.keptConnections = new ArrayList<>();
		}
		this.keptConnections.add(connection);
		return connection;
	}

	/** Close the connections kept by {@link #keepConnection(Connection)}: the listeners stop. */
	private void closeKeptConnections() {
		if (this.keptConnections == null) {
			return;
		}
		final List<Connection> connections = this.keptConnections;
		this.keptConnections = null;
		for (final Connection connection : connections) {
			connection.close();
		}
	}

	/**
	 * calculate the minimum and maximum size (need to estimate expend properties of the widget)
	 * @note : INTERNAL EWOL SYSTEM
	 */
	public void calculateMinMaxSize() {
		calculateMinMaxSizeWidget();
	}

	protected void calculateMinMaxSizeWidget() {
		this.minSize = this.propertyMinSize.getPixel();
		//LOGGER.error("[" + getId() + "] convert in min size : " + propertyMinSize + " out=" + this.minSize);
		this.maxSize = this.propertyMaxSize.getPixel();
		markToRedraw();
	}

	public void calculateSize() {}

	/**
	 * get the expend capabilities (xy)
	 * @return 2D boolean represents the capacity to expend
	 * @note : INTERNAL EWOL SYSTEM
	 */
	public Vector2b canExpand() {
		if (!this.propertyHide) {
			return this.propertyExpand;
		}
		return Vector2b.FALSE;
	}

	/**
	 * get the expend if free capabilities (xy)
	 * @return 2D boolean represents the capacity to expend (if some free space is available)
	 * @note : INTERNAL EWOL SYSTEM
	 */
	public Vector2b canExpandIfFree() {
		if (!this.propertyHide) {
			return this.propertyExpandIfFree;
		}
		return Vector2b.FALSE;
	}

	/**
	 * get the filling capabilities xy
	 * @return Vector2b repensent the capacity to xy filling
	 * @note : INTERNAL EWOL SYSTEM
	 */
	public Vector2b canFill() {
		return this.propertyFill;
	}

	/**
	 * Change Zoom property.
	 * @param range Range of the zoom change.
	 */
	void changeZoom(final float range) {

	}

	/**
	 * Check if the current max size is compatible with the user maximum size
	 *        If it is not the user maximum size will overWrite the maximum size set.
	 * @note : INTERNAL EWOL SYSTEM
	 */
	public void checkMaxSize() {
		final Vector2f pixelSize = this.propertyMaxSize.getPixel();
		this.maxSize = Vector2f.min(this.maxSize, pixelSize);
	}

	/**
	 * Check if the current min size is compatible with the user minimum size
	 *        If it is not the user minimum size will overWrite the minimum size set.
	 * @note : INTERNAL EWOL SYSTEM
	 */
	public void checkMinSize() {
		final Vector2f pixelSize = this.propertyMinSize.getPixel();
		this.minSize = Vector2f.max(this.minSize, pixelSize);
	}

	public void drawWidgetTree(final int level) {
		final StringBuilder space = new StringBuilder();
		for (int iii = 0; iii < level; ++iii) {
			space.append("    ");
		}
		LOGGER.info("{}[{}] name='{}' type={} o={}  s={} hide={}", space, getId(), this.name,
				getClass().getCanonicalName(), this.origin, this.size, this.propertyHide);
	}

	/**
	 * get the widget maximum size calculated
	 * @return Requested size
	 * @note : INTERNAL EWOL SYSTEM
	 */
	public Vector2f getCalculateMaxSize() {
		if (!this.propertyHide) {
			return this.maxSize;
		}
		return Vector2f.MAX_VALUE;
	}

	/**
	 * get the widget minimum size calculated
	 * @return Requested size
	 * @note : INTERNAL EWOL SYSTEM
	 */
	public Vector2f getCalculateMinSize() {
		if (!this.propertyHide) {
			return this.minSize;
		}
		return Vector2f.ZERO;
	}

	/**
	 * get the current cursor.
	 * @return the type of the cursor.
	 */
	public Cursor getCursor() {
		return this.cursorDisplay;
	}

	/**
	 * get the grabbing status of the cursor.
	 * @return true if the cursor is currently grabbed
	 */
	public boolean getGrabStatus() {
		return this.grabCursor;
	}

	/**
	 * get the keyboard repeating event supporting.
	 * @return true : the event can be repeated.
	 * @return false : the event must not be repeated.
	 */
	public boolean getKeyboardRepeat() {
		return this.allowRepeatKeyboardEvent;
	}

	/**
	 * get the number of mouse event supported
	 * @return return the number of event that the mouse supported [0..3]
	 */
	public int getMouseLimit() {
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
					|| className.startsWith("org.lwjgl.")
					|| className.startsWith("org.atriasoft.gale.")
					|| className.startsWith("org.atriasoft.ewol.")
					|| className.startsWith("org.atriasoft.esignal.")
					|| className.startsWith("org.atriasoft.etk.")
					|| className.startsWith("org.atriasoft.exml.")
					|| className.startsWith("org.atriasoft.ejson.")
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
	 * Get the full creation stack trace (for detailed inspection).
	 * @return the raw stack trace captured at widget construction
	 */
	public StackTraceElement[] getCreationTrace() {
		return this.creationTrace;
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

	@JsonProperty("focus")
	@JacksonXmlProperty(isAttribute = true, localName = "focus")
	public boolean getPropertyCanFocus() {
		return this.propertyCanFocus;
	}

	/**
	 * Whether Tab and Shift+Tab stop on this widget ({@link #isTabStop()}).
	 * @return the property
	 */
	@JsonProperty("tab-stop")
	@JacksonXmlProperty(isAttribute = true, localName = "tab-stop")
	public boolean getPropertyTabStop() {
		return this.propertyTabStop;
	}

	@JsonProperty("expand")
	@JacksonXmlProperty(isAttribute = true, localName = "expand")
	public Vector2b getPropertyExpand() {
		return this.propertyExpand;
	}

	@JsonProperty("expand-free")
	@JacksonXmlProperty(isAttribute = true, localName = "expand-free")
	public Vector2b getPropertyExpandIfFree() {
		return this.propertyExpandIfFree;
	}

	@JsonProperty("fill")
	@JacksonXmlProperty(isAttribute = true, localName = "fill")
	public Vector2b getPropertyFill() {
		return this.propertyFill;
	}

	@JsonProperty("gravity")
	@JacksonXmlProperty(isAttribute = true, localName = "gravity")
	public Gravity getPropertyGravity() {
		return this.propertyGravity;
	}

	@JsonProperty("hide")
	@JacksonXmlProperty(isAttribute = true, localName = "hide")
	public boolean getPropertyHide() {
		return this.propertyHide;
	}

	@JsonProperty("max-size")
	@JacksonXmlProperty(isAttribute = true, localName = "max-size")
	public Dimension2f getPropertyMaxSize() {
		return this.propertyMaxSize;
	}

	@JsonProperty("min-size")
	@JacksonXmlProperty(isAttribute = true, localName = "min-size")
	public Dimension2f getPropertyMinSize() {
		return this.propertyMinSize;
	}

	/**
	 * get the widget size
	 * @return Requested size
	 * @note : INTERNAL EWOL SYSTEM
	 */
	public Vector2f getSize() {
		if (!this.propertyHide) {
			return this.size;
		}
		return Vector2f.ZERO;
	}

	/**
			 * get the widget at the specific windows absolute position
			 * @param pos gAbsolute position of the requested widget knowledge
			 * @return null No widget found
			 * @return pointer on the widget found
			 * @note : INTERNAL EWOL SYSTEM
			 */
	public Widget getWidgetAtPos(final Vector2f pos) {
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
	 * Get the current Windows.
	 */
	public Windows getWindows() {
		return EwolObject.getContext().getWindows();
	}

	/**
	 * get the zoom property of the widget
	 * @return the current zoom value
	 */
	public float getZoom() {
		return this.zoom;
	}

	/**
			 * Grab the cursor : This get all the movement of the mouse in PC mode, and generate an offset instead of a position.
			 * @note : the generation of the offset is due to the fact the cursor position is forced at the center of the widget.
			 * @note This done nothing in "Finger" or "Stylet" mode.
			 */
	public void grabCursor() {
		if (!this.grabCursor) {
			EwolObject.getContext().inputEventGrabPointer(this);
			this.grabCursor = true;
		}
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
	 * Whether this widget is a tab stop that can take the focus ({@link #setPropertyTabStop}, {@link #setPropertyCanFocus}):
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
		if (this.propertyHide || this.propertyDisabled || isDestroyed()) {
			return;
		}
		if (isTabStop()) {
			out.add(this);
		}
		for (final Widget child : getChildWidgets()) {
			if (child != null) {
				child.collectTabStops(out);
			}
		}
	}

	/**
	 * keep the focus on this widget  == > this remove the previous focus on all other widget
	 */
	public void keepFocus() {
		getWidgetManager().focusKeep(this);
	}

	/**
	 * Keep the focus on this widget on behalf of the keyboard (a Tab traversal, arrows): a trigger of a
	 * popover then opens it, which it does not for {@link #keepFocus()}.
	 */
	public void keepFocusFromKeyboard() {
		getWidgetManager().focusKeepFromKeyboard(this);
	}

	/**
	 * The widget mark itself that it need to regenerate the nest time.
	 */
	public void markToRedraw() {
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
	protected boolean needRedraw() {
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
	@JsonProperty("style")
	@JacksonXmlProperty(isAttribute = true, localName = "style")
	public String getPropertyStyle() {
		return this.propertyStyle;
	}

	/**
	 * Choose the theme style of this widget: a variant of the theme
	 * ("Button.primary") or a style the application defined
	 * ({@code ThemeManager.defineStyle}). The values the application set on the
	 * widget itself still win over the style.
	 * @param styleName the name, null for the style of the widget's class
	 */
	public void setPropertyStyle(final String styleName) {
		if (this.propertyStyle == null ? styleName == null : this.propertyStyle.equals(styleName)) {
			return;
		}
		this.propertyStyle = styleName;
		this.cachedStyle = null;
		markToRedrawTree();
		requestUpdateSize();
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
	 * {@link #getPropertyStyle()}, else its implicit one
	 * ({@link #getImplicitStyleName()}) if the theme has it, else the first of
	 * its class and its superclasses that the theme defines, by simple name and
	 * among the classes of ewol only ("Button" for a {@code Button}, "Box" for
	 * an application class extending {@code Box}: an application class named
	 * "Toast" does not take the style of ewol's toasts), else an empty style.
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
			// The theme names the widgets of ewol; an application chooses a style of its own by name.
			if (!klass.getName().startsWith(EWOL_PACKAGE)) {
				continue;
			}
			final String simpleName = klass.getSimpleName();
			if (!simpleName.isEmpty() && theme.hasStyle(simpleName)) {
				return simpleName;
			}
		}
		return "Widget";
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
	 * once). The base widget knows of focus and disabled; a widget that has
	 * other states (hover, pressed, checked) overrides this to add them.
	 * @param disabled whether the widget or a parent is disabled
	 * @return the state mask
	 */
	protected int getStyleState(final boolean disabled) {
		int state = StyleState.NORMAL;
		if (disabled) {
			state |= StyleState.DISABLED;
		}
		if (this.hasFocus) {
			state |= StyleState.FOCUSED;
		}
		return state;
	}

	/**
	 * Mark the widget and everything it contains to be drawn again (its state
	 * changed, and its children take colors from it: the text of a button).
	 */
	public void markToRedrawTree() {
		markToRedraw();
	}

	/**
	 * The widget this one is in, null for a root (or a widget out of the tree).
	 * @return the parent widget
	 */
	protected Widget getParentWidget() {
		if (this.parent == null) {
			return null;
		}
		return this.parent.get() instanceof final Widget widget ? widget : null;
	}

	/**
	 * The widgets directly in this one, in the order of the tree (the order of the layout): the keyboard traversal
	 * ({@link WidgetManager#focusNext()}) walks them. A leaf has none; {@link Container}, {@link ContainerN} and the
	 * other widgets that hold widgets give theirs, and a widget of an application that holds some must too, or Tab
	 * never reaches them.
	 * @return the children, never null
	 */
	@JsonIgnore
	public List<Widget> getChildWidgets() {
		return List.of();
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
		depth = 0;
		for (Widget widget = this; widget != null; widget = widget.getParentWidget(), depth++) {
			final Color appBackground = widget.getAppBackgroundColor();
			if (appBackground != null) {
				// A translucent one is seen over the window's background.
				return Contrast.readableOn(text,
						Contrast.over(appBackground, ThemeManager.color("background", Color.WHITE)));
			}
			if (widget.hasThemeBackground(widget.getStyleState(depth <= farthestDisabled))) {
				return text;
			}
		}
		return text;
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

	// ========================================================================
	// Tooltip
	// ========================================================================

	/**
	 * The tooltip of the widget: a small card shown under the pointer when it rests on the widget (see
	 * {@link TooltipManager}).
	 * @return the text, null when the widget has none (it may have a title alone, see {@link #hasTooltip()})
	 */
	@JsonProperty("tooltip")
	@JacksonXmlProperty(isAttribute = true, localName = "tooltip")
	public String getPropertyTooltip() {
		return this.propertyTooltip;
	}

	/**
	 * @return the bold first line of the tooltip, null when it has none
	 */
	@JsonProperty("tooltip-title")
	@JacksonXmlProperty(isAttribute = true, localName = "tooltip-title")
	public String getPropertyTooltipTitle() {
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
	public void setPropertyTooltip(final String text) {
		setPropertyTooltip(null, text);
	}

	/**
	 * Set the tooltip of the widget as a bold title line, then the text under it. Both are plain texts.
	 * @param title the title, null or empty for none
	 * @param text the text, null or empty for none (a title alone is shown in bold); both empty remove the tooltip
	 */
	public void setPropertyTooltip(final String title, final String text) {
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
	@SuppressWarnings("unchecked")
	public <T extends Widget> T tooltip(final String text) {
		setPropertyTooltip(text);
		return (T) this;
	}

	/**
	 * Fluent method to set a tooltip with a bold title line.
	 * @param title the title (bold)
	 * @param text the text under it, null or empty for none
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T tooltip(final String title, final String text) {
		setPropertyTooltip(title, text);
		return (T) this;
	}

	/**
	 * The widget that gives the tooltip when the pointer is on this one: the nearest, from this widget up
	 * (this one included), that has a tooltip.
	 * @return the widget, null when none has a tooltip
	 */
	public Widget getTooltipOwner() {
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
			if (widget.propertyHide || widget.propertyDisabled || widget.destroy || widget.detached) {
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
	public final void notifyTooltipPointer(final InputSystem event, final Widget target) {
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
		final Windows windows = getWindows();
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

	/** The tree this widget is in changed (hidden, disabled, a part taken out): the tooltip shown is checked again. */
	private void tooltipTreeChanged() {
		final TooltipManager tooltips = getTooltipManager();
		if (tooltips != null) {
			tooltips.onTreeChanged();
		}
	}

	@Override
	protected void autoDestroy() {
		super.autoDestroy();
		tooltipTreeChanged();
		// what the widget emitted before its end reached its listeners: nothing is emitted afterwards
		closeKeptConnections();
	}

	@Override
	public void removeParent() {
		super.removeParent();
		this.detached = true;
		tooltipTreeChanged();
	}

	/**
	 * Set the parent of this widget. A widget is in one place only: added to another parent, it first leaves the
	 * one it had ({@link #detachChild(Widget)}), as a widget moved from one container to another.
	 * @param newParent The widget that holds this one now.
	 */
	@Override
	public void setParent(final EwolObject newParent) {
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
		markToRedraw();
		requestUpdateSize();
	}

	/**
	 * Whether the widget itself is disabled.
	 * @return the property
	 */
	@JsonProperty("disabled")
	@JacksonXmlProperty(isAttribute = true, localName = "disabled")
	public boolean getPropertyDisabled() {
		return this.propertyDisabled;
	}

	/**
	 * Disable the widget: it takes no input and is drawn in its disabled state,
	 * so are the widgets in it.
	 * @param disabled true to disable
	 */
	public void setPropertyDisabled(final boolean disabled) {
		if (this.propertyDisabled == disabled) {
			return;
		}
		this.propertyDisabled = disabled;
		if (disabled && this.hasFocus) {
			rmFocus();
		}
		markToRedrawTree();
		tooltipTreeChanged();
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
	 * Parent have set the size and the origin. The container need to update the child widget property
	 * @note INTERNAL EWOL SYSTEM
	 */
	public void onChangeSize() {
		LOGGER.trace("[{}] {{}} update size: {}", getId(), getClass().getCanonicalName(), this.size);
		markToRedraw();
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
	public void onEventClipboard(final ClipboardList clipboardID) {}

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
	 * Event on a short-cut of this Widget (in case of return false, the event on the keyevent will arrive in the function @ref onEventKb).
	 * @param special All the special kay pressed at this time.
	 * @param unicodeValue Key pressed by the user not used if the kbMove!=ewol::EVENTKBMOVETYPENONE.
	 * @param kbMove Special key of the keyboard.
	 * @return true if the event has been used.
	 * @return false if the event has not been used.
	 * @note To prevent some error when you get an event get it if it is down and Up ...  ==> like this it could not generate some mistake in the error.
	 */
	public boolean onEventShortCut(
			final KeySpecial special,
			Character unicodeValue,
			final KeyKeyboard kbMove,
			final boolean isDown) {
		unicodeValue = Character.toLowerCase(unicodeValue);
		//LOGGER.trace("check shortcut...." + special + " " + unicodeValue + " " + kbMove + " " + (isDown ? "DOWN" : "UP") + " nb shortcut:" + this.localShortcut.size());
		// Remove the up event of the shortcut...
		if (!isDown) {
			for (int iii = this.localShortcut.size() - 1; iii >= 0; iii--) {
				if (!this.localShortcut.get(iii).isActive) {
					continue;
				}
				if ((this.localShortcut.get(iii).keyboardMoveValue() == KeyKeyboard.UNKNOWN
						&& this.localShortcut.get(iii).unicodeValue() == unicodeValue)
						|| (this.localShortcut.get(iii).keyboardMoveValue() == kbMove
								&& this.localShortcut.get(iii).unicodeValue() == 0)) {
					// In this case we grap the event in case of an error can occured ...
					this.localShortcut.get(iii).isActive = false;
					LOGGER.trace("detect up of a shortcut");
					return true;
				}
			}
		}
		//LOGGER.info("Try to indexOf generic shortcut ...");
		for (int iii = this.localShortcut.size() - 1; iii >= 0; iii--) {
			if (this.localShortcut.get(iii).specialKey().getShift() == special.getShift()
					&& this.localShortcut.get(iii).specialKey().getCtrl() == special.getCtrl()
					&& this.localShortcut.get(iii).specialKey().getAlt() == special.getAlt()
					&& this.localShortcut.get(iii).specialKey().getMeta() == special.getMeta()
					&& ((this.localShortcut.get(iii).keyboardMoveValue() == KeyKeyboard.UNKNOWN
							&& this.localShortcut.get(iii).unicodeValue() == unicodeValue)
							|| (this.localShortcut.get(iii).keyboardMoveValue() == kbMove
									&& this.localShortcut.get(iii).unicodeValue() == 0))) {
				if (isDown) {
					this.localShortcut.get(iii).isActive = true;
					LOGGER.trace("Generate shortCut: {}", this.localShortcut.get(iii).message());
					this.signalShortcut.emit(this.localShortcut.get(iii).message());
				}
				return true;
			}
		}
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

	protected void onUpdateMinMaxSize() {
		final Vector2f pixelMin = this.propertyMinSize.getPixel();
		final Vector2f pixelMax = this.propertyMaxSize.getPixel();
		// check minimum  maximum compatibility :
		if (pixelMin.x() > pixelMax.x() || pixelMin.y() > pixelMax.y()) {
			LOGGER.error("Can not set a 'min size' > 'max size' reset to maximum ...");
			this.propertyMaxSize = new Dimension2f(Vector2f.MAX_VALUE, Distance.PIXEL);
		}
		requestUpdateSize();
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
	 * Need to be call When the size of the current widget have change  ==> this force the system to recalculate all the widget positions.
	 */
	public void requestUpdateSize() {
		EwolObject.getContext().requestUpdateSize();
	}

	/**
	 * remove the focus on this widget
	 * @return return true if the widget have release his focus (if he has it)
	 */
	public boolean rmFocus() {
		if (this.propertyCanFocus) {
			if (this.hasFocus) {
				this.hasFocus = false;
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
	 * set the cursor display type.
	 * @param newCursor selected new cursor.
	 */
	public void setCursor(final Cursor newCursor) {
		LOGGER.debug("Change Cursor in {}", newCursor);
		this.cursorDisplay = newCursor;
		EwolObject.getContext().setCursor(this.cursorDisplay);
	}

	/**
	 * set focus on this widget
	 * @return return true if the widget keep the focus
	 */
	public boolean setFocus() {
		LOGGER.trace("set focus (start) *propertyCanFocus={} this.hasFocus={}", this.propertyCanFocus, this.hasFocus);
		if (this.propertyCanFocus) {
			if (!this.hasFocus) {
				this.hasFocus = true;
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
	 * set the keyboard repeating event supporting.
	 * @param state The repeating status (true: enable, false disable).
	 */
	protected void setKeyboardRepeat(final boolean state) {
		this.allowRepeatKeyboardEvent = state;
	}

	/**
	 * get the number of mouse event supported
	 * @param numberState The number of event that the mouse supported [0..3]
	 */
	public void setMouseLimit(final int numberState) {
		this.limitMouseEvent = numberState;
	}

	/**
	 * User set No maximum size.
	 */
	public void setNoMaxSize() {
		setPropertyMaxSize(new Dimension2f(Vector2f.MAX_VALUE, Distance.PIXEL));
	}

	/**
	 * User set No minimum size.
	 */
	public void setNoMinSize() {
		setPropertyMinSize(new Dimension2f(Vector2f.ZERO, Distance.PIXEL));
	}

	/**
	 * set the zoom property of the widget.
	 * @param newVal offset value.
	 */
	public void setOffset(final Vector2f newVal) {
		LOGGER.trace("Set offset: {}", newVal);
		if (this.offset != newVal) {
			this.offset = newVal;
			markToRedraw();
		}
	}

	/**
	 * Set origin at the widget (must be an parent widget that set this parameter).
	 * This represent the absolute origin in the program windows.
	 * @param pos Position of the origin.
	 * @note : INTERNAL EWOL SYSTEM
	 */
	public void setOrigin(final Vector2f pos) {
		this.origin = pos;
	}

	public void setPropertyCanFocus(final boolean canFocus) {
		if (this.propertyCanFocus == canFocus) {
			return;
		}
		this.propertyCanFocus = canFocus;
		if (this.propertyCanFocus) {
			return;
		}
		if (this.hasFocus) {
			rmFocus();
		}
	}

	/**
	 * Make Tab and Shift+Tab stop on this widget, or not ({@link #isTabStop()}). The fields, buttons, check
	 * boxes, lists... of ewol are tab stops; a widget of an application that takes the focus is not, unless it asks.
	 * @param tabStop true to stop on it
	 */
	public void setPropertyTabStop(final boolean tabStop) {
		this.propertyTabStop = tabStop;
	}

	public void setPropertyExpand(final Vector2b value) {
		if (this.propertyExpand.equals(value)) {
			return;
		}
		this.propertyExpand = value;
		markToRedraw();
		requestUpdateSize();
	}

	public void setPropertyExpandIfFree(final Vector2b value) {
		if (this.propertyExpandIfFree.equals(value)) {
			return;
		}
		this.propertyExpandIfFree = value;
		markToRedraw();
		requestUpdateSize();
	}

	public void setPropertyFill(final Vector2b value) {
		if (this.propertyFill.equals(value)) {
			return;
		}
		this.propertyFill = value;
		markToRedraw();
		requestUpdateSize();
	}

	public void setPropertyGravity(final Gravity gravity) {
		if (this.propertyGravity.equals(gravity)) {
			return;
		}
		this.propertyGravity = gravity;
		markToRedraw();
		requestUpdateSize();
	}

	public void setPropertyHide(final boolean value) {
		if (this.propertyHide == value) {
			return;
		}
		this.propertyHide = value;
		markToRedraw();
		requestUpdateSize();
		tooltipTreeChanged();
	}

	public void setPropertyMaxSize(final Dimension2f value) {
		if (this.propertyMaxSize.equals(value)) {
			return;
		}
		this.propertyMaxSize = value;
		onUpdateMinMaxSize();
	}

	public void setPropertyMinSize(final Dimension2f value) {
		if (this.propertyMinSize.equals(value)) {
			return;
		}
		this.propertyMinSize = value;
		onUpdateMinMaxSize();
	}

	/**
	 * set the widget size
	 * @return Requested size
	 * @note : INTERNAL EWOL SYSTEM Do not modify the size yourself: calculation is complex and need knowledge of around widget
	 */
	public void setSize(final Vector2f value) {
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
		markToRedraw();
	}

	/**
	 * add a specific shortcut with his description
	 * @param descriptiveString Description string of the shortcut
	 */
	protected void shortCutAdd(final String descriptiveString) {
		shortCutAdd(descriptiveString, "");
	}

	/**
	 * add a specific shortcut with his description
	 * @param descriptiveString Description string of the shortcut
	 * @param message massage to generate (or shortcut name)
	 */
	protected void shortCutAdd(final String descriptiveString, final String sendMessage) {
		if (descriptiveString.length() == 0) {
			LOGGER.error("try to add shortcut with no descriptive string");
			return;
		}
		String message; //!< data link with the event
		final KeySpecial specialKey = new KeySpecial(); //!< special board key
		Character unicodeValue = null; //!< 0 if not used
		KeyKeyboard keyboardMoveValue = KeyKeyboard.UNKNOWN; //!< ewol::EVENTKBMOVETYPENONE if not used
		if (sendMessage.length() == 0) {
			message = descriptiveString;
		} else {
			message = sendMessage;
		}
		// parsing of the string:
		//"ctrl+shift+alt+metatmpElement.+s"
		if (descriptiveString.contains("ctrl")) {
			specialKey.setCtrlLeft(true);
		}
		if (descriptiveString.contains("shift")) {
			specialKey.setShiftLeft(true);
		}
		if (descriptiveString.contains("alt")) {
			specialKey.setAltLeft(true);
		}
		if (descriptiveString.contains("meta")) {
			specialKey.setMetaLeft(true);
		}
		if (descriptiveString.contains("F12")) {
			keyboardMoveValue = KeyKeyboard.F12;
		} else if (descriptiveString.contains("F11")) {
			keyboardMoveValue = KeyKeyboard.F11;
		} else if (descriptiveString.contains("F10")) {
			keyboardMoveValue = KeyKeyboard.F10;
		} else if (descriptiveString.contains("F9")) {
			keyboardMoveValue = KeyKeyboard.F9;
		} else if (descriptiveString.contains("F8")) {
			keyboardMoveValue = KeyKeyboard.F8;
		} else if (descriptiveString.contains("F7")) {
			keyboardMoveValue = KeyKeyboard.F7;
		} else if (descriptiveString.contains("F6")) {
			keyboardMoveValue = KeyKeyboard.F6;
		} else if (descriptiveString.contains("F5")) {
			keyboardMoveValue = KeyKeyboard.F5;
		} else if (descriptiveString.contains("F4")) {
			keyboardMoveValue = KeyKeyboard.F4;
		} else if (descriptiveString.contains("F3")) {
			keyboardMoveValue = KeyKeyboard.F3;
		} else if (descriptiveString.contains("F2")) {
			keyboardMoveValue = KeyKeyboard.F2;
		} else if (descriptiveString.contains("F1")) {
			keyboardMoveValue = KeyKeyboard.F1;
		} else if (descriptiveString.contains("LEFT")) {
			keyboardMoveValue = KeyKeyboard.LEFT;
		} else if (descriptiveString.contains("RIGHT")) {
			keyboardMoveValue = KeyKeyboard.RIGHT;
		} else if (descriptiveString.contains("UP")) {
			keyboardMoveValue = KeyKeyboard.UP;
		} else if (descriptiveString.contains("DOWN")) {
			keyboardMoveValue = KeyKeyboard.DOWN;
		} else if (descriptiveString.contains("PAGEUP")) {
			keyboardMoveValue = KeyKeyboard.PAGE_UP;
		} else if (descriptiveString.contains("PAGEDOWN")) {
			keyboardMoveValue = KeyKeyboard.PAGE_DOWN;
		} else if (descriptiveString.contains("START")) {
			keyboardMoveValue = KeyKeyboard.START;
		} else if (descriptiveString.contains("END")) {
			keyboardMoveValue = KeyKeyboard.END;
		} else if (descriptiveString.contains("PRINT")) {
			keyboardMoveValue = KeyKeyboard.PRINT;
		} else if (descriptiveString.contains("ARRETDEFIL")) {
			keyboardMoveValue = KeyKeyboard.STOP_DEFIL;
		} else if (descriptiveString.contains("WAIT")) {
			keyboardMoveValue = KeyKeyboard.WAIT;
		} else if (descriptiveString.contains("INSERT")) {
			keyboardMoveValue = KeyKeyboard.INSERT;
		} else if (descriptiveString.contains("CAPLOCK")) {
			keyboardMoveValue = KeyKeyboard.CAP_LOCK;
		} else if (descriptiveString.contains("CONTEXTMENU")) {
			keyboardMoveValue = KeyKeyboard.CONTEXT_MENU;
		} else if (descriptiveString.contains("NUMLOCK")) {
			keyboardMoveValue = KeyKeyboard.NUM_LOCK;
		} else {
			unicodeValue = descriptiveString.charAt(descriptiveString.length() - 1);
		}
		// add it on the List ...
		this.localShortcut.add(new EventShortCut(message, specialKey, unicodeValue, keyboardMoveValue, true));
	}

	/**
	 * remove all current shortCut
	 */
	protected void shortCutClean() {
		this.localShortcut.clear();
	}

	/**
			 * remove a specific shortCut with his event name
			 * @param message generated event name
			 */
	protected void shortCutRemove(final String message) {
		this.localShortcut.removeIf(eventShortCut -> eventShortCut.message().contentEquals(message));
	}

	/**
	 * display the  keyboard (if needed)
	 */
	protected void showKeyboard() {
		EwolObject.getContext().keyboardShow();
	}

	/**
	 * {SYSTEM} extern interface to request a draw ...  (called by the drawing thread [Android, X11, ...])
	 * This function generate a clipping with the view-port openGL system. Like this a widget draw can not draw over an other widget
	 * @note This function is  for the scrolled widget, and the more complicated openGL widget
	 * @param displayProp properties of the current display
	 * @note : INTERNAL EWOL SYSTEM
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
	public void systemDraw(final DrawProperty displayProp) {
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
	public static Vector3f cameraTranslation(final float width, final float height, final Vector2f offset,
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

		final DrawProperty tmpSize = displayProp.withLimit(this.origin, this.size);
		if (tmpSize.size().x() <= 0 || tmpSize.size().y() <= 0) {
			return;
		}
		OpenGL.setViewPort(tmpSize.origin(), tmpSize.size());
		// special case, when origin < display origin, we need to cut the display
		final int downOffsetX = Math.min((int) (this.origin.x() - tmpSize.origin().x()), 0);
		final int downOffsetY = Math.min((int) (this.origin.y() - tmpSize.origin().y()), 0);
		// translate the display to have a GUI 0,0 position on the left bottom corner
		final Matrix4f tmpTranslate = Matrix4f.createMatrixTranslate(
				cameraTranslation(tmpSize.size().x(), tmpSize.size().y(), this.offset, downOffsetX, downOffsetY));
		final Matrix4f tmpScale = Matrix4f.createMatrixScale(this.zoom, this.zoom, 1.0f);
		final Matrix4f tmpProjection = Matrix4f.createMatrixOrtho(-tmpSize.size().x() / 2, tmpSize.size().x() / 2,
				-tmpSize.size().y() / 2, tmpSize.size().y() / 2, -500, 500);
		
		OpenGL.push();
		OpenGL.setMatrix(tmpProjection);
		OpenGL.setCameraMatrix(tmpScale.multiply(tmpTranslate));
		if (this.drawDebugBorder != null) {
			this.drawDebugBorder.draw();
		}
		onDraw();
		OpenGL.pop();
	}

	/**
	 * {SYSTEM} Entry event (only meta widget might overwrite this function).
	 * @param event Event properties
	 * @return true if the event has been used
	 * @return false if the event has not been used
	 */
	public boolean systemEventEntry(final EntrySystem event) {
		if (this.parent != null && this.parent.get() != null && this.parent.get() instanceof final Widget up) {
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
	public boolean systemEventInput(final InputSystem event) {
		// the pointer moves over, or leaves, this widget (the target of the event, not a widget it bubbles up through)
		if (event.dest() == this) {
			notifyTooltipPointer(event, this);
		}
		if (this.parent != null) {
			final Widget up = (Widget) this.parent.get();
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
	public void systemRegenerateDisplay() {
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
		onRegenerateDisplay();
	}

	/**
	 * Un-Grab the cursor (default mode cursor offset)
	 */
	public void unGrabCursor() {
		if (this.grabCursor) {
			EwolObject.getContext().inputEventUnGrabPointer();
			this.grabCursor = false;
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
	public void grabEvents() {
		EwolObject.getContext().inputEventGrabEvents(this);
	}

	/**
	 * Release the event grab. Leave/enter events resume normal behavior.
	 */
	public void unGrabEvents() {
		EwolObject.getContext().inputEventUnGrabEvents();
	}

	// ========================================================================
	// Fluent API methods
	// ========================================================================
	
	/**
	 * Fluent method to set expand property.
	 * @param x expand horizontally
	 * @param y expand vertically
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T expand(final boolean x, final boolean y) {
		setPropertyExpand(new Vector2b(x, y));
		return (T) this;
	}
	
	/**
	 * Fluent method to set horizontal expand only.
	 * @param expand true to expand horizontally
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T expandX(final boolean expand) {
		setPropertyExpand(new Vector2b(expand, this.propertyExpand.y()));
		return (T) this;
	}
	
	/**
	 * Fluent method to set vertical expand only.
	 * @param expand true to expand vertically
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T expandY(final boolean expand) {
		setPropertyExpand(new Vector2b(this.propertyExpand.x(), expand));
		return (T) this;
	}
	
	/**
	 * Fluent method to set fill property.
	 * @param x fill horizontally
	 * @param y fill vertically
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T fill(final boolean x, final boolean y) {
		setPropertyFill(new Vector2b(x, y));
		return (T) this;
	}
	
	/**
	 * Fluent method to set horizontal fill only.
	 * @param fill true to fill horizontally
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T fillX(final boolean fill) {
		setPropertyFill(new Vector2b(fill, this.propertyFill.y()));
		return (T) this;
	}
	
	/**
	 * Fluent method to set vertical fill only.
	 * @param fill true to fill vertically
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T fillY(final boolean fill) {
		setPropertyFill(new Vector2b(this.propertyFill.x(), fill));
		return (T) this;
	}
	
	/**
	 * Fluent method to set expand-if-free property. In a {@link Sizer}, along its axis, the widget takes the free
	 * space when no other child expands along that axis (the children that expand if free share it), and keeps its
	 * size when one does; across the axis it fills the sizer, as {@code expand} does.
	 * @param x expand horizontally if free space
	 * @param y expand vertically if free space
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T expandIfFree(final boolean x, final boolean y) {
		setPropertyExpandIfFree(new Vector2b(x, y));
		return (T) this;
	}
	
	/**
	 * Fluent method to set horizontal expand-if-free only.
	 * @param expand true to expand horizontally if free space
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T expandIfFreeX(final boolean expand) {
		setPropertyExpandIfFree(new Vector2b(expand, this.propertyExpandIfFree.y()));
		return (T) this;
	}
	
	/**
	 * Fluent method to set vertical expand-if-free only.
	 * @param expand true to expand vertically if free space
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T expandIfFreeY(final boolean expand) {
		setPropertyExpandIfFree(new Vector2b(this.propertyExpandIfFree.x(), expand));
		return (T) this;
	}
	
	/**
	 * Fluent method to set gravity.
	 * @param gravity the gravity
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T gravity(final Gravity gravity) {
		setPropertyGravity(gravity);
		return (T) this;
	}
	
	/**
	 * Fluent method to hide the widget.
	 * @param hidden true to hide
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T hide(final boolean hidden) {
		setPropertyHide(hidden);
		return (T) this;
	}
	
	/**
	 * Fluent method to set minimum size.
	 * @param size the minimum size
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T minSize(final Dimension2f size) {
		setPropertyMinSize(size);
		return (T) this;
	}
	
	/**
	 * Fluent method to set minimum size in pixels.
	 * @param x minimum width in pixels
	 * @param y minimum height in pixels
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T minSizePixel(final float x, final float y) {
		setPropertyMinSize(new Dimension2f(new Vector2f(x, y), Distance.PIXEL));
		return (T) this;
	}
	
	/**
	 * Fluent method to set minimum width in pixels only.
	 * @param x minimum width in pixels
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T minSizePixelX(final float x) {
		final Vector2f current = this.propertyMinSize.getPixel();
		setPropertyMinSize(new Dimension2f(new Vector2f(x, current.y()), Distance.PIXEL));
		return (T) this;
	}
	
	/**
	 * Fluent method to set minimum height in pixels only.
	 * @param y minimum height in pixels
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T minSizePixelY(final float y) {
		final Vector2f current = this.propertyMinSize.getPixel();
		setPropertyMinSize(new Dimension2f(new Vector2f(current.x(), y), Distance.PIXEL));
		return (T) this;
	}
	
	/**
	 * Fluent method to set maximum size.
	 * @param size the maximum size
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T maxSize(final Dimension2f size) {
		setPropertyMaxSize(size);
		return (T) this;
	}
	
	/**
	 * Fluent method to set maximum size in pixels.
	 * @param x maximum width in pixels
	 * @param y maximum height in pixels
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T maxSizePixel(final float x, final float y) {
		setPropertyMaxSize(new Dimension2f(new Vector2f(x, y), Distance.PIXEL));
		return (T) this;
	}
	
	/**
	 * Fluent method to set maximum width in pixels only.
	 * @param x maximum width in pixels
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T maxSizePixelX(final float x) {
		final Vector2f current = this.propertyMaxSize.getPixel();
		setPropertyMaxSize(new Dimension2f(new Vector2f(x, current.y()), Distance.PIXEL));
		return (T) this;
	}
	
	/**
	 * Fluent method to set maximum height in pixels only.
	 * @param y maximum height in pixels
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T maxSizePixelY(final float y) {
		final Vector2f current = this.propertyMaxSize.getPixel();
		setPropertyMaxSize(new Dimension2f(new Vector2f(current.x(), y), Distance.PIXEL));
		return (T) this;
	}
	
	/**
	 * Fluent method to enable focus.
	 * @param canFocus true to enable focus
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T canFocus(final boolean canFocus) {
		setPropertyCanFocus(canFocus);
		return (T) this;
	}

	/**
	 * Fluent method to make Tab and Shift+Tab stop on this widget, or not ({@link #setPropertyTabStop}).
	 * @param tabStop true to stop on it
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T tabStop(final boolean tabStop) {
		setPropertyTabStop(tabStop);
		return (T) this;
	}

	/**
	 * Fluent method to choose the theme style (a variant, a style of the application).
	 * @param styleName the style name, null for the style of the widget's class
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T style(final String styleName) {
		setPropertyStyle(styleName);
		return (T) this;
	}

	/**
	 * Fluent method to disable the widget (no input, drawn disabled).
	 * @param disabled true to disable
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Widget> T disabled(final boolean disabled) {
		setPropertyDisabled(disabled);
		return (T) this;
	}
}
