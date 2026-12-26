/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.EnumSet;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A small tool window inside the application window: a title bar to drag it by, optional minimise, maximise and close
 * buttons, edges and corners to resize it, and a content. It floats above the content of the window and under its
 * pop-ups, and is not modal: Tab goes through the content, then through each panel, and Escape does not close it
 * (Ctrl+F4 does, when the focus is in it).
 *
 * <p>Several panels can coexist: a click anywhere in a panel puts it in front of the others and the focus follows. A
 * panel is shown with {@link #show(Window)} and taken off with {@link #close()}; the window keeps the shown ones
 * ({@link Window#getFloatingPanels()}).</p>
 *
 * <p>The place is {@link #getBounds() the bounds}, in logical pixels from the top left corner of the window (the y axis
 * goes down, as a CSS box). A panel is kept inside the window: moved or resized by the user, and pushed back when the
 * window shrinks. Minimised, it is only its title bar; maximised, it fills the window. The bounds stay those of the
 * normal state: restoring brings the panel back to them. The minimise and the maximise move with an animation when the
 * theme animates ({@link ThemeManager#isAnimations()}).</p>
 *
 * <p>The events are for the user's actions only ({@link #onMove}, {@link #onResize}, {@link #onClose},
 * {@link #onMinimise}, {@link #onMaximise}): {@link #setBounds}, {@link #setMinimised} and {@link #setMaximised}
 * are silent.</p>
 *
 * <pre>{@code
 * final FloatingPanel panel = FloatingPanel.create("Tools").content(toolbox).bounds(40, 60, 240, 180);
 * panel.show(window);
 * }</pre>
 *
 * <p>Style: {@code FloatingPanel} (the frame, {@code animation-duration}), {@code FloatingPanel.header} and
 * {@code FloatingPanel.header-inactive} (the title bar of the panel in front and of the others),
 * {@code FloatingPanel.title}, {@code FloatingPanel.title-inactive}, {@code FloatingPanel.button},
 * {@code FloatingPanel.body}.</p>
 */
public final class FloatingPanel extends AbstractBox {
	/** The place of a panel, in logical pixels from the top left corner of the window. */
	public record Bounds(float x, float y, float width, float height) {}

	/** The user moved the panel: its new bounds. */
	public static final WidgetEvent<Bounds> MOVE = WidgetEvent.of(FloatingPanel.class, "MOVE");
	/** The user resized the panel: its new bounds. */
	public static final WidgetEvent<Bounds> RESIZE = WidgetEvent.of(FloatingPanel.class, "RESIZE");
	/** The user closed the panel (its button, Ctrl+F4): it is hidden. */
	public static final WidgetEvent<Void> CLOSE = WidgetEvent.of(FloatingPanel.class, "CLOSE");
	/** The user minimised the panel (true) or brought it back (false). */
	public static final WidgetEvent<Boolean> MINIMISE = WidgetEvent.of(FloatingPanel.class, "MINIMISE");
	/** The user maximised the panel (true) or restored it (false). */
	public static final WidgetEvent<Boolean> MAXIMISE = WidgetEvent.of(FloatingPanel.class, "MAXIMISE");

	/** The id of the minimise button, the maximise button and the close button of the title bar (for a test or a script). */
	public static final String MINIMISE_ID = "floating-panel-minimise";
	public static final String MAXIMISE_ID = "floating-panel-maximise";
	public static final String CLOSE_ID = "floating-panel-close";
	/** The id of the title bar. */
	public static final String HEADER_ID = "floating-panel-header";

	private static final float DEFAULT_ANIMATION_MS = 160.0f;

	// ------------------------------------------------------------------------
	// The parts
	// ------------------------------------------------------------------------

	private final Resizable resizable;
	private final Header header;
	private final Label titleLabel;
	private final Button minimiseButton;
	private final Button maximiseButton;
	private final Button closeButton;
	private final Icon maximiseIcon;
	private final Box body;

	// ------------------------------------------------------------------------
	// The state
	// ------------------------------------------------------------------------

	/** The bounds of the normal state, logical px, top left. A width or a height of 0 is the natural size. */
	private float boundsX = 32.0f;
	private float boundsY = 32.0f;
	private float boundsWidth = 0.0f;
	private float boundsHeight = 0.0f;
	private boolean propertyMinimised = false;
	private boolean propertyMaximised = false;
	private boolean propertyMinimisable = true;
	private boolean propertyMaximisable = true;
	private boolean propertyClosable = true;
	private boolean propertyResizable = true;
	private String propertyTitle = "";
	private boolean front = true;

	/** The rectangle drawn now, logical px, top left: the target, or a step of the animation toward it. */
	private float shownX = 0.0f;
	private float shownY = 0.0f;
	private float shownWidth = 0.0f;
	private float shownHeight = 0.0f;
	private boolean laidOut = false;
	private boolean animating = false;
	private long animationStart = 0L;
	private float fromX;
	private float fromY;
	private float fromWidth;
	private float fromHeight;

	/** The right and bottom edges of the bounds when a drag of the edges began (a drag of the left or top edge keeps them). */
	private boolean anchored = false;
	private float anchorRight;
	private float anchorBottom;

	// ========================================================================
	// The title bar: the grip that moves the panel
	// ========================================================================

	/** The title bar: the pointer drags the panel by it. */
	private final class Header extends Box {
		private boolean dragging = false;
		private Vector2f startPointer = Vector2f.ZERO;
		private float startX;
		private float startY;

		Header() {
			setStyleName("FloatingPanel.header");
			setId(HEADER_ID);
		}

		/** Whether a position is on one of the buttons of the bar, which handle their own clicks. */
		private boolean onButton(final Vector2f pos) {
			final Widget hit = getWidgetAtPos(pos);
			for (Widget up = hit; up != null && up != this; up = up.getParentWidget()) {
				if (up == FloatingPanel.this.minimiseButton || up == FloatingPanel.this.maximiseButton
						|| up == FloatingPanel.this.closeButton) {
					return true;
				}
			}
			return false;
		}

		@Override
		protected Cursor getCursorAt(final Vector2f pos) {
			if (FloatingPanel.this.propertyMaximised) {
				return Cursor.arrow;
			}
			if (this.dragging) {
				return Cursor.grabbing;
			}
			return super.getCursorAt(pos);
		}

		@Override
		protected boolean onEventInput(final EventInput event) {
			if (event.inputId() != 1) {
				return false;
			}
			if (this.dragging) {
				if (event.status() == KeyStatus.move) {
					final float scale = px(1.0f);
					final float dx = (event.pos().x() - this.startPointer.x()) / scale;
					// the y axis of the pointer goes up, the one of the bounds goes down
					final float dy = (event.pos().y() - this.startPointer.y()) / scale;
					FloatingPanel.this.moveByUser(this.startX + dx, this.startY - dy);
					return true;
				}
				if (event.status() == KeyStatus.up || event.status() == KeyStatus.upAfter
						|| event.status() == KeyStatus.abort) {
					this.dragging = false;
					unGrabEvents();
					requestRedraw();
					return true;
				}
				return false;
			}
			if (event.status() == KeyStatus.down && !FloatingPanel.this.propertyMaximised && !onButton(event.pos())) {
				this.dragging = true;
				this.startPointer = event.pos();
				this.startX = FloatingPanel.this.boundsX;
				this.startY = FloatingPanel.this.boundsY;
				grabEvents();
				requestRedraw();
				return true;
			}
			return false;
		}
	}

	// ========================================================================
	// Construction
	// ========================================================================

	/** A panel with no title and no content, 32 px from the top left corner of the window when shown. */
	public FloatingPanel() {
		setFocusable(true);
		setTabStop(false);

		this.titleLabel = Label.create("");
		this.titleLabel.setStyleName("FloatingPanel.title");
		this.titleLabel.setGrow(1.0f);
		this.titleLabel.setAlign(Alignment.LEFT);

		this.minimiseButton = headerButton("minus", MINIMISE_ID, this::minimiseByUser);
		this.maximiseIcon = Icon.create("window-maximize");
		this.maximiseButton = new Button();
		prepareButton(this.maximiseButton, this.maximiseIcon, MAXIMISE_ID, this::maximiseByUser);
		this.closeButton = headerButton("close", CLOSE_ID, this::closeByUser);

		this.header = new Header();
		this.header.setStretch(true);
		final Row bar = Row.create().gap(2.0f);
		bar.setStretch(true);
		bar.add(this.titleLabel, this.minimiseButton, this.maximiseButton, this.closeButton);
		this.header.setContent(bar);

		this.body = new Box();
		this.body.setStyleName("FloatingPanel.body");
		this.body.setGrow(1.0f);
		this.body.setStretch(true);

		final Column column = Column.create();
		column.add(this.header, this.body);
		this.resizable = Resizable.of(column);
		this.resizable.setGripVisible(false);
		this.resizable.onResize(this::resizedByUser);
		setPart(this.resizable);
		this.propertyStretch = false;
		shortcut("ctrl+f4", this::closeByUser);
		refreshButtons();
	}

	/** A button of the title bar: a flat icon, off the tab order (the keys are Ctrl+F4 and the buttons by the pointer). */
	private Button headerButton(final String icon, final String id, final Runnable action) {
		final Button button = new Button();
		prepareButton(button, Icon.create(icon), id, action);
		return button;
	}

	private static void prepareButton(final Button button, final Icon icon, final String id, final Runnable action) {
		icon.setIconSize(16);
		button.setStyleName("FloatingPanel.button");
		button.setContent(icon);
		button.setTabStop(false);
		button.setId(id);
		button.onClick(action);
	}

	/**
	 * A new panel.
	 * @return the panel
	 */
	public static FloatingPanel create() {
		return new FloatingPanel();
	}

	/**
	 * A new panel with a title.
	 * @param title the title (translated when it is a key or a {@code _T{key}} marker)
	 * @return the panel
	 */
	public static FloatingPanel create(final String title) {
		return new FloatingPanel().title(title);
	}

	// ========================================================================
	// Title and content
	// ========================================================================

	/**
	 * The title.
	 * @return the title as set
	 */
	public String getTitle() {
		return this.propertyTitle;
	}

	/**
	 * Set the title of the bar.
	 * @param title the title
	 */
	public void setTitle(final String title) {
		this.propertyTitle = title == null ? "" : title;
		this.titleLabel.setText(this.propertyTitle);
		requestLayout();
	}

	/**
	 * Set the title of the bar.
	 * @param title the title
	 * @return this widget for chaining
	 */
	public FloatingPanel title(final String title) {
		setTitle(title);
		return this;
	}

	/**
	 * The content of the panel.
	 * @return the widget under the title bar, null for none
	 */
	public Widget getContent() {
		return this.body.getContent();
	}

	/**
	 * Set the content of the panel, under the title bar.
	 * @param content the widget
	 */
	public void setContent(final Widget content) {
		this.body.setContent(content);
	}

	/**
	 * Set the content of the panel, under the title bar.
	 * @param content the widget
	 * @return this widget for chaining
	 */
	public FloatingPanel content(final Widget content) {
		setContent(content);
		return this;
	}

	// ========================================================================
	// Bounds and states
	// ========================================================================

	/**
	 * The place of the panel in its normal state: the same while it is minimised or maximised.
	 * @return the bounds, logical pixels from the top left corner of the window; a width or a height of 0 is the
	 *         natural size of the content until the panel is laid out
	 */
	public Bounds getBounds() {
		return new Bounds(this.boundsX, this.boundsY, this.boundsWidth, this.boundsHeight);
	}

	/**
	 * Place the panel, from the code: no event is emitted. The panel is kept inside the window when it is laid out.
	 * @param bounds the place
	 */
	public void setBounds(final Bounds bounds) {
		setBounds(bounds.x(), bounds.y(), bounds.width(), bounds.height());
	}

	/**
	 * Place the panel, from the code: no event is emitted. The panel is kept inside the window when it is laid out.
	 * @param x the left edge, logical pixels from the left of the window
	 * @param y the top edge, logical pixels from the top of the window
	 * @param width the width, 0 for the natural width of the content
	 * @param height the height, 0 for the natural height of the content
	 */
	public void setBounds(final float x, final float y, final float width, final float height) {
		this.boundsX = x;
		this.boundsY = y;
		this.boundsWidth = Math.max(0.0f, width);
		this.boundsHeight = Math.max(0.0f, height);
		this.animating = false;
		relayout(false);
	}

	/**
	 * Place the panel, from the code (see {@link #setBounds(float, float, float, float)}).
	 * @param x the left edge
	 * @param y the top edge
	 * @param width the width, 0 for the natural width
	 * @param height the height, 0 for the natural height
	 * @return this widget for chaining
	 */
	public FloatingPanel bounds(final float x, final float y, final float width, final float height) {
		setBounds(x, y, width, height);
		return this;
	}

	/**
	 * Whether the panel is collapsed to its title bar.
	 * @return true when minimised
	 */
	public boolean isMinimised() {
		return this.propertyMinimised;
	}

	/**
	 * Collapse the panel to its title bar, or bring it back, from the code: no event is emitted, and no animation.
	 * @param minimised true to collapse
	 */
	public void setMinimised(final boolean minimised) {
		applyMinimised(minimised, false);
	}

	/**
	 * Collapse the panel, or bring it back (see {@link #setMinimised(boolean)}).
	 * @param minimised true to collapse
	 * @return this widget for chaining
	 */
	public FloatingPanel minimised(final boolean minimised) {
		setMinimised(minimised);
		return this;
	}

	/**
	 * Whether the panel fills the window.
	 * @return true when maximised
	 */
	public boolean isMaximised() {
		return this.propertyMaximised;
	}

	/**
	 * Make the panel fill the window, or bring it back to its bounds, from the code: no event is emitted, and no
	 * animation.
	 * @param maximised true to fill the window
	 */
	public void setMaximised(final boolean maximised) {
		applyMaximised(maximised, false);
	}

	/**
	 * Make the panel fill the window, or bring it back (see {@link #setMaximised(boolean)}).
	 * @param maximised true to fill the window
	 * @return this widget for chaining
	 */
	public FloatingPanel maximised(final boolean maximised) {
		setMaximised(maximised);
		return this;
	}

	/** @return whether the title bar has a minimise button (true by default) */
	public boolean isMinimisable() {
		return this.propertyMinimisable;
	}

	/** @param minimisable whether the title bar has a minimise button */
	public void setMinimisable(final boolean minimisable) {
		this.propertyMinimisable = minimisable;
		refreshButtons();
	}

	/**
	 * Show or hide the minimise button.
	 * @param minimisable whether the title bar has a minimise button
	 * @return this widget for chaining
	 */
	public FloatingPanel minimisable(final boolean minimisable) {
		setMinimisable(minimisable);
		return this;
	}

	/** @return whether the title bar has a maximise button (true by default) */
	public boolean isMaximisable() {
		return this.propertyMaximisable;
	}

	/** @param maximisable whether the title bar has a maximise button */
	public void setMaximisable(final boolean maximisable) {
		this.propertyMaximisable = maximisable;
		refreshButtons();
	}

	/**
	 * Show or hide the maximise button.
	 * @param maximisable whether the title bar has a maximise button
	 * @return this widget for chaining
	 */
	public FloatingPanel maximisable(final boolean maximisable) {
		setMaximisable(maximisable);
		return this;
	}

	/** @return whether the title bar has a close button, and Ctrl+F4 closes (true by default) */
	public boolean isClosable() {
		return this.propertyClosable;
	}

	/** @param closable whether the title bar has a close button, and Ctrl+F4 closes */
	public void setClosable(final boolean closable) {
		this.propertyClosable = closable;
		refreshButtons();
	}

	/**
	 * Show or hide the close button.
	 * @param closable whether the title bar has a close button, and Ctrl+F4 closes
	 * @return this widget for chaining
	 */
	public FloatingPanel closable(final boolean closable) {
		setClosable(closable);
		return this;
	}

	/** @return whether the user can resize the panel by its edges and corners (true by default) */
	public boolean isResizable() {
		return this.propertyResizable;
	}

	/** @param resizable whether the user can resize the panel by its edges and corners */
	public void setResizable(final boolean resizable) {
		this.propertyResizable = resizable;
		relayout(false);
	}

	/**
	 * Allow or forbid the resize by the edges.
	 * @param resizable whether the user can resize the panel
	 * @return this widget for chaining
	 */
	public FloatingPanel resizable(final boolean resizable) {
		setResizable(resizable);
		return this;
	}

	// ========================================================================
	// Showing
	// ========================================================================

	/**
	 * The window the panel is shown in.
	 * @return the window, null when the panel is not shown
	 */
	private Window shownIn() {
		return getParentWidget() instanceof final Window window && window.showsFloatingPanel(this) ? window : null;
	}

	/** @return whether the panel is shown in a window */
	public boolean isShowing() {
		return shownIn() != null;
	}

	/** Show the panel in the window of the application, in front of the other panels. */
	public void show() {
		show(Overlay.currentWindow(this));
	}

	/**
	 * Show the panel in a window, in front of the other panels. A panel already shown does not move.
	 * @param window the window
	 */
	public void show(final Window window) {
		if (window == null) {
			throw new IllegalArgumentException("show(window): the window is null");
		}
		if (shownIn() == window) {
			return;
		}
		close();
		this.laidOut = false;
		window.addFloatingPanel(this);
		window.raiseFloatingPanel(this);
		window.rememberFocusBeforePanel(this, getWidgetManager().focusGet());
		requestFocus(FocusCause.OTHER);
	}

	/** Take the panel off the window: its bounds and states are kept. Nothing is emitted. */
	public void close() {
		final Window window = shownIn();
		if (window == null) {
			return;
		}
		this.animating = false;
		window.removeFloatingPanel(this);
	}

	/** Put the panel in front of the other panels; the focus goes into it when it is not there yet. */
	public void toFront() {
		final Window window = shownIn();
		if (window == null) {
			return;
		}
		window.raiseFloatingPanel(this);
		if (!hasFocusInside()) {
			window.rememberFocusBeforePanel(this, getWidgetManager().focusGet());
			requestFocus(FocusCause.POINTER);
		}
	}

	/** Whether the focus is on the panel or on a widget in it. */
	private boolean hasFocusInside() {
		for (Widget it = getWidgetManager().focusGet(); it != null; it = it.getParentWidget()) {
			if (it == this) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Whether the panel is the one in front.
	 * @return true when it is shown and nothing is above it
	 */
	public boolean isFront() {
		return this.front && isShowing();
	}

	/** The window says whether the panel is the one in front: the title bar of the others is quieter. */
	void setFront(final boolean isFront) {
		this.front = isFront;
		this.header.setStyleName(isFront ? "FloatingPanel.header" : "FloatingPanel.header-inactive");
		this.titleLabel.setStyleName(isFront ? "FloatingPanel.title" : "FloatingPanel.title-inactive");
	}

	// ========================================================================
	// Events
	// ========================================================================

	/**
	 * Add a listener of {@link #MOVE}: the new bounds, at each step of a drag of the title bar.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public FloatingPanel onMove(final Consumer<Bounds> listener) {
		subscribe(MOVE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #RESIZE}: the new bounds, at each step of a drag of an edge or of the keys.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public FloatingPanel onResize(final Consumer<Bounds> listener) {
		subscribe(RESIZE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #CLOSE}: the user closed the panel (the panel is hidden already).
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public FloatingPanel onClose(final Runnable listener) {
		subscribe(CLOSE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #MINIMISE}: true when the user collapsed the panel, false when it brought it back.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public FloatingPanel onMinimise(final Consumer<Boolean> listener) {
		subscribe(MINIMISE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #MAXIMISE}: true when the user maximised the panel, false when it restored it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public FloatingPanel onMaximise(final Consumer<Boolean> listener) {
		subscribe(MAXIMISE, listener);
		return this;
	}

	// ========================================================================
	// The user's actions
	// ========================================================================

	private void closeByUser() {
		if (!this.propertyClosable || shownIn() == null) {
			return;
		}
		close();
		emit(CLOSE);
	}

	private void minimiseByUser() {
		if (!this.propertyMinimisable) {
			return;
		}
		if (this.propertyMaximised) {
			applyMaximised(false, true);
			emit(MAXIMISE, Boolean.FALSE);
		}
		final boolean now = !this.propertyMinimised;
		applyMinimised(now, true);
		emit(MINIMISE, now);
	}

	private void maximiseByUser() {
		if (!this.propertyMaximisable) {
			return;
		}
		if (this.propertyMinimised) {
			applyMinimised(false, false);
			emit(MINIMISE, Boolean.FALSE);
		}
		final boolean now = !this.propertyMaximised;
		applyMaximised(now, true);
		emit(MAXIMISE, now);
	}

	private void moveByUser(final float wantedX, final float wantedY) {
		if (this.propertyMaximised) {
			return;
		}
		final Window window = shownIn();
		float newX = wantedX;
		float newY = wantedY;
		if (window != null) {
			final float scale = px(1.0f);
			final float width = window.getSize().x() / scale;
			final float height = window.getSize().y() / scale;
			newX = clamp(newX, 0.0f, Math.max(0.0f, width - this.shownWidth));
			newY = clamp(newY, 0.0f, Math.max(0.0f, height - this.shownHeight));
		}
		if (newX == this.boundsX && newY == this.boundsY) {
			return;
		}
		this.boundsX = newX;
		this.boundsY = newY;
		relayout(false);
		emit(MOVE, getBounds());
	}

	/** The resizable gave a size (the pointer on an edge, or the keys): it is kept inside the window, then emitted. */
	private void resizedByUser(final Resizable.Resize resize) {
		final Window window = shownIn();
		if (window == null || this.propertyMaximised) {
			return;
		}
		final float scale = px(1.0f);
		final Insets inner = getBorderInsideAggregation();
		final float frameWidth = (inner.left() + inner.right()) / scale;
		final float frameHeight = (inner.top() + inner.bottom()) / scale;
		final boolean pointer = this.resizable.isResizing();
		if (!pointer) {
			this.anchored = false;
		} else if (!this.anchored) {
			this.anchored = true;
			this.anchorRight = this.boundsX + this.boundsWidth;
			this.anchorBottom = this.boundsY + this.boundsHeight;
		}
		float width = resize.width() + frameWidth;
		float height = this.propertyMinimised ? this.shownHeight : resize.height() + frameHeight;
		float newX = this.boundsX;
		float newY = this.boundsY;
		final float windowWidth = window.getSize().x() / scale;
		final float windowHeight = window.getSize().y() / scale;
		if (pointer && resize.edges().contains(Resizable.Edge.LEFT)) {
			// the right edge stays where it was: the left one follows the pointer, up to the window
			width = Math.min(width, this.anchorRight);
			newX = this.anchorRight - width;
		} else {
			width = Math.min(width, Math.max(0.0f, windowWidth - newX));
		}
		if (!this.propertyMinimised) {
			if (pointer && resize.edges().contains(Resizable.Edge.TOP)) {
				height = Math.min(height, this.anchorBottom);
				newY = this.anchorBottom - height;
			} else {
				height = Math.min(height, Math.max(0.0f, windowHeight - newY));
			}
		}
		this.boundsX = newX;
		this.boundsY = newY;
		this.boundsWidth = width;
		if (!this.propertyMinimised) {
			this.boundsHeight = height;
		}
		this.animating = false;
		relayout(false);
		emit(RESIZE, getBounds());
	}

	// ========================================================================
	// States
	// ========================================================================

	private void applyMinimised(final boolean minimised, final boolean animate) {
		if (this.propertyMinimised == minimised) {
			return;
		}
		this.propertyMinimised = minimised;
		if (minimised && this.propertyMaximised) {
			this.propertyMaximised = false;
			refreshButtons();
		}
		if (minimised && hasFocusInside() && getWidgetManager().focusGet() != this) {
			// the focus was in the body that goes away: it goes to the panel
			requestFocus(FocusCause.OTHER);
		}
		if (!minimised) {
			this.body.setVisible(true);
		}
		refreshButtons();
		relayout(animate);
	}

	private void applyMaximised(final boolean maximised, final boolean animate) {
		if (this.propertyMaximised == maximised) {
			return;
		}
		this.propertyMaximised = maximised;
		if (maximised && this.propertyMinimised) {
			this.propertyMinimised = false;
			this.body.setVisible(true);
		}
		refreshButtons();
		relayout(animate);
	}

	/** The buttons of the bar follow the options and the states. */
	private void refreshButtons() {
		this.minimiseButton.setVisible(this.propertyMinimisable);
		this.maximiseButton.setVisible(this.propertyMaximisable);
		this.closeButton.setVisible(this.propertyClosable);
		this.maximiseIcon.setIcon(this.propertyMaximised ? "window-restore" : "window-maximize");
		// _T markers: the tooltip is translated when it is shown, in the language of that moment
		this.minimiseButton.setTooltip(
				this.propertyMinimised ? "_T{ewol.floatingpanel.restore}" : "_T{ewol.floatingpanel.minimise}");
		this.maximiseButton.setTooltip(
				this.propertyMaximised ? "_T{ewol.floatingpanel.restore}" : "_T{ewol.floatingpanel.maximise}");
		this.closeButton.setTooltip("_T{ewol.floatingpanel.close}");
	}

	// ========================================================================
	// Layout
	// ========================================================================

	private static float clamp(final float value, final float low, final float high) {
		return Math.max(low, Math.min(high, value));
	}

	/**
	 * Lay the panel out again after a change of the bounds or of a state, at once: with the animation when asked for
	 * and when the theme animates.
	 */
	private void relayout(final boolean animate) {
		final Window window = shownIn();
		if (window == null) {
			return;
		}
		if (animate && this.laidOut && ThemeManager.isAnimations()) {
			this.fromX = this.shownX;
			this.fromY = this.shownY;
			this.fromWidth = this.shownWidth;
			this.fromHeight = this.shownHeight;
			this.animationStart = System.nanoTime();
			this.animating = true;
		} else {
			this.animating = false;
		}
		layoutIn(window);
		window.requestRedraw();
	}

	/** The duration of the minimise and maximise animation, in milliseconds. */
	private float animationMillis() {
		return Math.max(1.0f, getStyle().number("animation-duration", StyleState.NORMAL, DEFAULT_ANIMATION_MS));
	}

	/**
	 * Place the panel in a window: its target rectangle (or a step of the animation toward it), kept inside the
	 * window. Called by the layout of the window.
	 * @param window the window the panel is shown in
	 */
	void layoutIn(final Window window) {
		LayoutPass.measureLayer(this);
		final float scale = px(1.0f);
		final float windowWidth = window.getSize().x() / scale;
		final float windowHeight = window.getSize().y() / scale;
		final Insets inner = getBorderInsideAggregation();
		final float frameWidth = (inner.left() + inner.right()) / scale;
		final float frameHeight = (inner.top() + inner.bottom()) / scale;
		final Widget column = this.resizable.getContent();
		final Vector2f columnMin = column == null ? Vector2f.ZERO : column.getMeasuredMinSize();
		final float leastWidth = columnMin.x() / scale + frameWidth;
		final float barHeight = this.header.getMeasuredMinSize().y() / scale + frameHeight;
		final float leastHeight = Math.max(barHeight, columnMin.y() / scale + frameHeight);
		final boolean known = windowWidth >= 1.0f && windowHeight >= 1.0f;
		float targetX;
		float targetY;
		float targetWidth;
		float targetHeight;
		if (this.propertyMaximised && known) {
			targetX = 0.0f;
			targetY = 0.0f;
			targetWidth = windowWidth;
			targetHeight = windowHeight;
		} else {
			// the natural size of the content until a size was given
			if (this.boundsWidth <= 0.0f) {
				this.boundsWidth = leastWidth;
			}
			if (this.boundsHeight <= 0.0f) {
				this.boundsHeight = leastHeight;
			}
			this.boundsWidth = Math.max(this.boundsWidth, leastWidth);
			if (!this.propertyMinimised || this.animating) {
				// the body of a collapsed panel is not counted: its height is kept for the way back
				this.boundsHeight = Math.max(this.boundsHeight, leastHeight);
			}
			if (known) {
				this.boundsWidth = Math.min(this.boundsWidth, windowWidth);
				this.boundsHeight = Math.min(this.boundsHeight, windowHeight);
				this.boundsX = clamp(this.boundsX, 0.0f, windowWidth - this.boundsWidth);
				this.boundsY = clamp(this.boundsY, 0.0f, windowHeight - (this.propertyMinimised ? barHeight : this.boundsHeight));
			}
			targetX = this.boundsX;
			targetY = this.boundsY;
			targetWidth = this.boundsWidth;
			targetHeight = this.propertyMinimised ? barHeight : this.boundsHeight;
		}
		if (this.animating) {
			final float done = (System.nanoTime() - this.animationStart) / 1.0e6f / animationMillis();
			if (done >= 1.0f) {
				this.animating = false;
			} else {
				// ease out: fast at first, slow at the end
				final float eased = 1.0f - (1.0f - done) * (1.0f - done);
				targetX = this.fromX + (targetX - this.fromX) * eased;
				targetY = this.fromY + (targetY - this.fromY) * eased;
				targetWidth = this.fromWidth + (targetWidth - this.fromWidth) * eased;
				targetHeight = this.fromHeight + (targetHeight - this.fromHeight) * eased;
			}
		}
		if (!this.animating) {
			// the body of a collapsed panel is out of the tab order and of the pointer, once it has folded
			this.body.setVisible(!this.propertyMinimised);
		}
		this.shownX = targetX;
		this.shownY = targetY;
		this.shownWidth = targetWidth;
		this.shownHeight = targetHeight;
		this.laidOut = true;
		final EnumSet<Resizable.Edge> edges = EnumSet.noneOf(Resizable.Edge.class);
		if (this.propertyResizable && !this.propertyMaximised && !this.animating) {
			edges.add(Resizable.Edge.LEFT);
			edges.add(Resizable.Edge.RIGHT);
			if (!this.propertyMinimised) {
				edges.add(Resizable.Edge.TOP);
				edges.add(Resizable.Edge.BOTTOM);
			}
		}
		if (!edges.equals(this.resizable.getEdges())) {
			this.resizable.setEdges(edges);
		}
		place(window, scale, inner);
	}

	/** Write the rectangle shown: the widget (the margin, the room of the shadow, around it) and the resizable. */
	private void place(final Window window, final float scale, final Insets inner) {
		final Insets margin = getMarginPx();
		final float windowTop = window.origin.y() + window.size.y();
		final Vector2f newOrigin = new Vector2f(window.origin.x() + this.shownX * scale - margin.left(),
				windowTop - (this.shownY + this.shownHeight) * scale - margin.bottom());
		final Vector2f newSize = new Vector2f(this.shownWidth * scale + margin.left() + margin.right(),
				this.shownHeight * scale + margin.top() + margin.bottom());
		this.resizable.setWidth(Math.max(1.0f, this.shownWidth - (inner.left() + inner.right()) / scale));
		this.resizable.setHeight(Math.max(1.0f, this.shownHeight - (inner.top() + inner.bottom()) / scale));
		placeChild(this, newOrigin, newSize);
	}

	/**
	 * A step of the animation of the minimise or maximise.
	 * @param window the window the panel is shown in
	 * @return true while the panel moves: one more frame is needed
	 */
	boolean tick(final Window window) {
		if (this.anchored && !this.resizable.isResizing()) {
			// the drag ended: the next one anchors again
			this.anchored = false;
		}
		if (!this.animating) {
			return false;
		}
		layoutIn(window);
		requestRedraw();
		return this.animating;
	}

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide || !this.laidOut) {
			return null;
		}
		// the margin is the room of the shadow: the pointer goes through it
		final Insets margin = getMarginPx();
		final Vector2f rel = relativePosition(pos);
		if (rel.x() < margin.left() || rel.y() < margin.bottom() || rel.x() > this.size.x() - margin.right()
				|| rel.y() > this.size.y() - margin.top()) {
			return null;
		}
		final Widget hit = super.getWidgetAtPos(pos);
		return hit == null ? this : hit;
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	@Override
	protected boolean systemEventInput(final InputSystem event) {
		final EventInput input = event.event();
		if (input.inputId() == 1 && input.status() == KeyStatus.down && !isDisabled()) {
			// a press anywhere in the panel puts it in front, and the focus goes into it (a widget of the panel that
			// takes the focus itself does it after this, as it handles the press)
			toFront();
		}
		return super.systemEventInput(event);
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public FloatingPanel borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public FloatingPanel borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public FloatingPanel background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public FloatingPanel transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public FloatingPanel border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public FloatingPanel cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public FloatingPanel padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public FloatingPanel padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public FloatingPanel padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public FloatingPanel margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public FloatingPanel margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public FloatingPanel margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public FloatingPanel onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public FloatingPanel onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public FloatingPanel id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public FloatingPanel tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public FloatingPanel tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public FloatingPanel shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public FloatingPanel visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public FloatingPanel grow() {
		super.grow();
		return this;
	}

	@Override
	public FloatingPanel grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public FloatingPanel stretch() {
		super.stretch();
		return this;
	}

	@Override
	public FloatingPanel stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public FloatingPanel align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public FloatingPanel minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public FloatingPanel minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public FloatingPanel minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public FloatingPanel maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public FloatingPanel maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public FloatingPanel maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public FloatingPanel width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public FloatingPanel height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public FloatingPanel widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public FloatingPanel heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public FloatingPanel clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public FloatingPanel clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public FloatingPanel focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public FloatingPanel tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public FloatingPanel style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public FloatingPanel disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public FloatingPanel cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
