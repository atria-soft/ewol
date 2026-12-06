package org.atriasoft.ewol.widget.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Overlay;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * A menu: a context menu, or the menu of a {@link MenuBar}. It is an {@link Overlay}: a chosen item closes it
 * {@link CloseResult#CONFIRMED} (after its action), Escape and a click outside {@link CloseResult#CANCELLED}. A closed
 * menu can be shown again.
 *
 * <p>Follows the SelectPopup pattern: fills the entire window, but only
 * renders the popup box at the anchor position.</p>
 *
 * <p>Usage:</p>
 * <pre>
 * Menu.create()
 *     .shortcutItem("Cut", "ctrl+x", () -> cut())
 *     .shortcutItem("Copy", "ctrl+c", () -> copy())
 *     .separator()
 *     .shortcutItem("Select All", "ctrl+a", () -> selectAll())
 *     .anchorAt(mousePosition)
 *     .show();
 * </pre>
 */
public final class Menu extends Widget implements Overlay {
	private static final Logger LOGGER = LoggerFactory.getLogger(Menu.class);

	private static final float POPUP_MAX_HEIGHT = 400.0f;
	private static final float POPUP_MIN_WIDTH = 150.0f;
	/** The room between a dropdown and the widget it opens from. */
	private static final float DROPDOWN_GAP = 2.0f;

	// Signal
	/** The menu closed: CONFIRMED when an item was chosen, CANCELLED otherwise (Escape, a click outside). */
	public static final WidgetEvent<CloseResult> CLOSE = WidgetEvent.of(Menu.class, "CLOSE");

	// Anchor
	private Vector2f anchorOrigin = Vector2f.ZERO;
	private Vector2f anchorSize = Vector2f.ZERO;

	// Internal UI
	private final Box popupBox;
	private final LinearLayout itemsContainer;

	// Items (kept for event routing)
	private final List<Widget> menuWidgets = new ArrayList<>();

	// Computed popup position
	private Vector2f popupOrigin = Vector2f.ZERO;
	private Vector2f popupSize = Vector2f.ZERO;

	// Optional parent menu bar for walk-through hover
	private MenuBar menuBar = null;

	// The item the keyboard (or the mouse) is on, an index in menuWidgets, -1 for none: it is drawn
	// as a hovered item
	private int highlight = -1;
	/** The menu is closing (or closed): a late key or click does not close it again. */
	private boolean closing = false;

	public Menu() {
		setFocusable(true);
		setKeyboardRepeat(true);
		setMaxClickCount(1);
		// the layer of the menu is the whole window
		setStretch(true);

		// the frame is not a child of the menu: it is displayed by it, which is in the window it is shown over
		this.popupBox = new Box() {
			@Override
			protected Widget displayParent() {
				return Menu.this;
			}
		};
		// frame look: the theme's "Menu.frame" style
		this.popupBox.setStyleName("Menu.frame");
		// it opens and closes from the center of its frame
		OverlayMotion.setFrame(this, this.popupBox);

		this.itemsContainer = Column.create();

		this.popupBox.setContent(this.itemsContainer);
	}

	// ========================================================================
	// Factory and fluent API
	// ========================================================================

	public static Menu create() {
		return new Menu();
	}

	/**
	 * Add a menu item with text and action.
	 * @param text the label
	 * @param action callback on click
	 * @return this popup for chaining
	 */
	public Menu item(final String text, final Runnable action) {
		return item(text, null, null, action);
	}

	/**
	 * Add a menu item with text, icon, and action.
	 * @param text the label
	 * @param iconName icon name (nullable)
	 * @param action callback on click
	 * @return this popup for chaining
	 */
	public Menu item(final String text, final String iconName, final Runnable action) {
		return item(text, iconName, null, action);
	}

	/**
	 * Add a menu item with text, shortcut, and action, and no icon: {@code shortcutItem("Save", "ctrl+s", save)}.
	 * (A different name from {@code item}: {@code item(text, "ctrl+s", action)} would read as an icon.)
	 * @param text the label
	 * @param shortcut shortcut string (e.g., "ctrl+s"), shown at the right of the item and working from anywhere in
	 *        the window
	 * @param action callback on click
	 * @return this popup for chaining
	 * @throws IllegalArgumentException when the shortcut names no key (the message lists the keys there are)
	 */
	public Menu shortcutItem(final String text, final String shortcut, final Runnable action) {
		return item(text, null, shortcut, action);
	}

	/**
	 * Add a menu item with text, icon, shortcut, and action.
	 * @param text the label
	 * @param iconName icon name (nullable)
	 * @param shortcut shortcut string (nullable, e.g., "ctrl+s")
	 * @param action callback on click
	 * @return this popup for chaining
	 * @throws IllegalArgumentException when the shortcut names no key (the message lists the keys there are)
	 */
	public Menu item(final String text, final String iconName, final String shortcut, final Runnable action) {
		final MenuItem menuItem = MenuItem.create(text);
		if (iconName != null) {
			menuItem.icon(iconName);
		}
		if (shortcut != null) {
			menuItem.shortcut(shortcut);
		}
		menuItem.onClick(() -> {
			if (action != null) {
				action.run();
			}
			close(CloseResult.CONFIRMED);
		});
		return addWidget(menuItem);
	}

	/**
	 * Add a pre-built MenuItem.
	 * @param menuItem the item
	 * @return this popup for chaining
	 */
	public Menu item(final MenuItem menuItem) {
		menuItem.onClick(() -> close(CloseResult.CONFIRMED));
		return addWidget(menuItem);
	}

	/**
	 * Add a separator line.
	 * @return this popup for chaining
	 */
	public Menu separator() {
		return addWidget(MenuSeparator.create());
	}

	/**
	 * Add a disabled (grayed-out) menu item.
	 * @param text the label
	 * @return this popup for chaining
	 */
	public Menu disabledItem(final String text) {
		return disabledItem(text, null);
	}

	/**
	 * Add a disabled (grayed-out) menu item with icon.
	 * @param text the label
	 * @param iconName icon name (nullable)
	 * @return this popup for chaining
	 */
	public Menu disabledItem(final String text, final String iconName) {
		final MenuItem menuItem = MenuItem.create(text).disabled(true);
		if (iconName != null) {
			menuItem.icon(iconName);
		}
		return addWidget(menuItem);
	}

	private Menu addWidget(final Widget widget) {
		// every item is as wide as the menu
		widget.setStretch(true);
		this.menuWidgets.add(widget);
		this.itemsContainer.add(widget);
		return this;
	}

	// ========================================================================
	// Positioning
	// ========================================================================

	/**
	 * Set the parent menu bar for walk-through hover support.
	 * When set, hover events outside the popup are forwarded to the menu bar
	 * so the user can glide between menus without clicking.
	 * @param menuBar the parent menu bar
	 */
	void setMenuBar(final MenuBar menuBar) {
		this.menuBar = menuBar;
	}

	/**
	 * Anchor the popup at a specific position (e.g., mouse position for context menu).
	 * @param position the anchor point
	 * @return this popup for chaining
	 */
	public Menu anchorAt(final Vector2f position) {
		this.anchorOrigin = position;
		this.anchorSize = Vector2f.ZERO;
		return this;
	}

	/**
	 * Anchor the popup below a widget (e.g., for menu bar dropdown).
	 * @param widget the widget to anchor below
	 * @return this popup for chaining
	 */
	public Menu anchorBelow(final Widget widget) {
		this.anchorOrigin = widget.getOrigin();
		this.anchorSize = widget.getSize();
		return this;
	}

	// ========================================================================
	// Show / Close
	// ========================================================================

	@Override
	public Menu show() {
		return show(Overlay.currentWindow(this));
	}

	/**
	 * Show the menu over a window (it takes the keys: Up, Down, Enter, Escape).
	 * @param window the window (not null)
	 * @return this menu
	 */
	@Override
	public Menu show(final Window window) {
		Overlay.checkWindow(window);
		Overlay.checkNotDestroyed(this);
		final Window shown = getShownWindow();
		if (shown == window) {
			return this;
		}
		if (shown != null) {
			throw new IllegalStateException("The menu is shown over another window: close() it first");
		}
		this.closing = false;
		// Check if any MenuItem has an icon — if so, reserve icon space on all items for alignment
		boolean hasAnyIcon = false;
		for (final Widget widget : this.menuWidgets) {
			if (widget instanceof MenuItem && ((MenuItem) widget).hasIcon()) {
				hasAnyIcon = true;
				break;
			}
		}
		if (hasAnyIcon) {
			for (final Widget widget : this.menuWidgets) {
				if (widget instanceof MenuItem) {
					((MenuItem) widget).setReserveIconSpace(true);
				}
			}
		}
		WidgetInternals.addPopup(window, this);
		return this;
	}

	/** @return the window the menu is shown over, null when it is not shown */
	private Window getShownWindow() {
		final Widget up = getParentWidget();
		return up instanceof final Window window && window.isPopup(this) ? window : null;
	}

	@Override
	public boolean isShowing() {
		return getShownWindow() != null;
	}

	@Override
	public void close() {
		close(CloseResult.CANCELLED);
	}

	@Override
	public void close(final CloseResult result) {
		Overlay.checkResult(result);
		final Window window = getShownWindow();
		if (window == null || this.closing) {
			return;
		}
		this.closing = true;
		setHighlight(-1);
		WidgetInternals.removePopup(window, this);
		emit(CLOSE, result);
	}

	// ========================================================================
	// Layout (SelectPopup pattern)
	// ========================================================================

	@Override
	protected void measure() {
		this.minSize = Vector2f.ZERO;
		this.maxSize = new Vector2f(Float.MAX_VALUE, Float.MAX_VALUE);
		WidgetInternals.measure(this.popupBox);
	}

	@Override
	protected void onLayout() {
		requestRedraw();

		WidgetInternals.measure(this.popupBox);
		final Vector2f popupMinSize = this.popupBox.getMeasuredMinSize();

		float popupWidth = Math.max(px(POPUP_MIN_WIDTH), popupMinSize.x());
		float popupHeight = Math.min(popupMinSize.y(), px(POPUP_MAX_HEIGHT));
		// The frame is drawn inside the margin of the box (the room of its shadow): the frame, not the
		// margin, is placed against the anchor.
		final Insets margin = this.popupBox.getMarginPx();
		final float anchorX = this.anchorOrigin.x() - margin.left();

		// Determine position relative to anchor
		// In ewol, Y=0 is bottom, Y increases upward
		final float spaceBelow = this.anchorOrigin.y();
		final float spaceAbove = this.size.y() - (this.anchorOrigin.y() + this.anchorSize.y());

		if (this.anchorSize.equals(Vector2f.ZERO)) {
			// Context menu mode: position at anchor point
			// Try below-right of the anchor point
			this.popupOrigin = new Vector2f(anchorX, this.anchorOrigin.y() - popupHeight + margin.top());
			if (this.popupOrigin.y() < 0) {
				// Not enough space below, position above
				this.popupOrigin = new Vector2f(anchorX, this.anchorOrigin.y() - margin.bottom());
				if (this.popupOrigin.y() + popupHeight > this.size.y()) {
					popupHeight = this.size.y() - this.popupOrigin.y();
				}
			}
		} else {
			// Dropdown mode: position below the anchor widget, a small gap away from it
			if (spaceBelow >= popupHeight || spaceBelow >= spaceAbove) {
				this.popupOrigin = new Vector2f(anchorX,
						this.anchorOrigin.y() - px(DROPDOWN_GAP) - popupHeight + margin.top());
				if (this.popupOrigin.y() < 0) {
					popupHeight = this.anchorOrigin.y();
					this.popupOrigin = new Vector2f(anchorX, 0);
				}
			} else {
				this.popupOrigin = new Vector2f(anchorX,
						this.anchorOrigin.y() + this.anchorSize.y() + px(DROPDOWN_GAP) - margin.bottom());
				if (this.popupOrigin.y() + popupHeight > this.size.y()) {
					popupHeight = this.size.y() - this.popupOrigin.y();
				}
			}
		}

		// Clamp X: the frame (not its shadow margin) stays inside the window
		this.popupOrigin = this.popupOrigin.withX(Math.max(-margin.left(),
				Math.min(this.popupOrigin.x(), this.size.x() - popupWidth + margin.right())));

		this.popupSize = new Vector2f(popupWidth, popupHeight);

		WidgetInternals.setOrigin(this.popupBox, this.popupOrigin);
		WidgetInternals.setSize(this.popupBox, this.popupSize);
		WidgetInternals.onLayout(this.popupBox);
	}

	// ========================================================================
	// Rendering
	// ========================================================================

	@Override
	protected void onRegenerateDisplay() {
		// Always propagate to children — a MenuItem may need redraw (hover state)
		// even when the popup itself is not marked for redraw.
		WidgetInternals.systemRegenerateDisplay(this.popupBox);
	}

	@Override
	protected void systemDraw(final DrawProperty displayProp) {
		if (!isVisible()) {
			return;
		}
		final DrawProperty prop = displayProp.withLimit(this.popupOrigin, this.popupSize);
		WidgetInternals.systemDraw(this.popupBox, prop);
	}

	// ========================================================================
	// Event routing (SelectPopup pattern)
	// ========================================================================

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (!isVisible()) {
			return null;
		}
		return this;
	}

	@Override
	protected boolean systemEventInput(final InputSystem event) {
		final Vector2f pos = event.event().pos();
		final boolean inside = isInsidePopup(pos);

		if (onEventInput(event.event())) {
			return true;
		}

		// Handle hover: manage hover state centrally to ensure proper enter/leave across items
		if (event.event().inputId() == 0) {
			if (inside) {
				final Widget under = hitChild(this.popupBox, pos);
				// the widget the pointer is on (not the popup that got the event) gives the tooltip
				notifyTooltipPointer(event, under == this || under == this.popupBox ? null : under);
			} else {
				notifyTooltipPointer(event, null);
			}
			updateHover(inside ? pos : null);
			// When outside popup, forward hover to parent MenuBar for walk-through
			if (!inside && this.menuBar != null) {
				this.menuBar.handleHoverAt(pos);
			}
			return inside;
		}

		if (inside) {
			final Widget target = hitChild(this.popupBox, pos);
			if (target != null && target != this && target != this.popupBox) {
				return WidgetInternals.systemEventInput(target, event);
			}
		}
		return false;
	}

	/**
	 * Update hover state on all MenuItems. The item under the given position
	 * gets hovered, all others get un-hovered.
	 * @param pos the mouse position, or null to clear all hover
	 */
	private void updateHover(final Vector2f pos) {
		this.highlight = -1;
		for (int index = 0; index < this.menuWidgets.size(); index++) {
			final Widget widget = this.menuWidgets.get(index);
			if (widget instanceof MenuItem) {
				final MenuItem menuItem = (MenuItem) widget;
				if (pos != null) {
					final Vector2f itemOrigin = menuItem.getOrigin();
					final Vector2f itemSize = menuItem.getSize();
					// upper bounds excluded: a mouse on the line between two rows hovers one row
					final boolean over = pos.x() >= itemOrigin.x()
							&& pos.x() < itemOrigin.x() + itemSize.x()
							&& pos.y() >= itemOrigin.y()
							&& pos.y() < itemOrigin.y() + itemSize.y();
						menuItem.setHovered(over);
					if (over && !menuItem.isDisabled()) {
						this.highlight = index;
					}
				} else {
					menuItem.setHovered(false);
				}
			}
		}
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final boolean inside = isInsidePopup(event.pos());
		// Close on click outside
		if (!inside && event.inputId() == 1 && event.status() == KeyStatus.pressSingle) {
			LOGGER.debug("Click outside menu popup - closing");
			close();
			return true;
		}
		// Close on right-click outside (for context menus)
		if (!inside && event.inputId() == 3 && event.status() == KeyStatus.pressSingle) {
			close();
			return true;
		}
		return false;
	}

	/**
	 * Up/Down move the highlight (separators and disabled items are skipped, it wraps around),
	 * Home/End go to the first/last item, Enter or Space activates the highlighted item, Escape
	 * closes the menu. In a menu bar, Left/Right switch to the previous/next menu. A held key
	 * repeats the moves, not Enter, Space and Escape.
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		switch (event.type()) {
			case UP:
				moveHighlight(-1);
				return true;
			case DOWN:
				moveHighlight(1);
				return true;
			case START:
				this.highlight = -1;
				moveHighlight(1);
				return true;
			case END:
				this.highlight = -1;
				moveHighlight(-1);
				return true;
			case LEFT:
			case RIGHT:
				if (this.menuBar == null) {
					return false;
				}
				if (!event.repeat()) {
					this.menuBar.moveMenu(event.type() == KeyKeyboard.LEFT ? -1 : 1);
				}
				return true;
			case CHARACTER:
				break;
			default:
				return false;
		}
		final Character typed = event.unicodeData();
		if (typed == null) {
			return false;
		}
		if (typed == 0x1B) {
			// Close on Escape key (Unicode 0x1B)
			if (!event.repeat()) {
				LOGGER.debug("Escape pressed - closing menu popup");
				close();
			}
			return true;
		}
		if (typed == '\n' || typed == '\r' || typed == ' ') {
			if (!event.repeat()) {
				activateHighlighted();
			}
			return true;
		}
		return false;
	}

	/**
	 * Move the highlight to the next (or previous) item that can be used: not a separator, not
	 * disabled. From nothing, forward goes to the first item and backward to the last. Nothing
	 * moves when no item can be used.
	 * @param step 1 or -1
	 */
	private void moveHighlight(final int step) {
		final int count = this.menuWidgets.size();
		int index = this.highlight;
		for (int tried = 0; tried < count; tried++) {
			if (index < 0) {
				index = step > 0 ? 0 : count - 1;
			} else {
				index = (index + step + count) % count;
			}
			final Widget widget = this.menuWidgets.get(index);
			if (widget instanceof final MenuItem item && !item.isDisabled()) {
				setHighlight(index);
				return;
			}
		}
	}

	private void setHighlight(final int index) {
		this.highlight = index;
		for (int iii = 0; iii < this.menuWidgets.size(); iii++) {
			if (this.menuWidgets.get(iii) instanceof final MenuItem item) {
				item.setHovered(iii == index);
			}
		}
	}

	/**
	 * Highlight the first item that can be used (a menu opened from the keyboard).
	 */
	void highlightFirst() {
		this.highlight = -1;
		moveHighlight(1);
	}

	/**
	 * @return the items of the menu in their order, the disabled ones too (not the separators)
	 */
	public List<MenuItem> getItems() {
		final List<MenuItem> out = new ArrayList<>();
		for (final Widget widget : this.menuWidgets) {
			if (widget instanceof final MenuItem item) {
				out.add(item);
			}
		}
		return out;
	}

	/**
	 * @return the highlighted item, null when none
	 */
	public MenuItem getHighlightedItem() {
		if (this.highlight >= 0 && this.highlight < this.menuWidgets.size()
				&& this.menuWidgets.get(this.highlight) instanceof final MenuItem item) {
			return item;
		}
		return null;
	}

	private void activateHighlighted() {
		final MenuItem item = getHighlightedItem();
		if (item != null && !item.isDisabled()) {
			item.activate();
		}
	}

	/** The shortcuts shown by its items (enabled or not), as written. */
	List<String> shortcutTexts() {
		final List<String> out = new ArrayList<>();
		for (final Widget widget : this.menuWidgets) {
			if (widget instanceof final MenuItem item && item.getShortcut() != null) {
				out.add(item.getShortcut());
			}
		}
		return out;
	}

	/**
	 * Run the first item that shows this key as its shortcut and may run (enabled, not disabled), as a click does.
	 * @return the shortcut of the item that ran, null if none did
	 */
	EventShortCut activateShortCut(final KeySpecial special, final Character unicodeValue, final KeyKeyboard kbMove) {
		for (final Widget widget : new ArrayList<>(this.menuWidgets)) {
			if (widget instanceof final MenuItem item && item.isActivable()) {
				final EventShortCut shortcut = EventShortCut.parse(null, item.getShortcut());
				if (shortcut != null && shortcut.matches(special, unicodeValue, kbMove)) {
					item.activate();
					return shortcut;
				}
			}
		}
		return null;
	}

	/**
	 * An open menu has the focus: the shortcut of one of its items still runs it (the window offers no shortcut while
	 * a pop-up is open).
	 */
	@Override
	protected boolean onEventShortCut(
			final KeySpecial special,
			final Character unicodeValue,
			final KeyKeyboard kbMove,
			final boolean isDown) {
		if (isDown && activateShortCut(special, unicodeValue, kbMove) != null) {
			return true;
		}
		return super.onEventShortCut(special, unicodeValue, kbMove, isDown);
	}

	private boolean isInsidePopup(final Vector2f pos) {
		return isInsideFrame(pos);
	}

	/**
	 * @return the bottom-left corner of the frame of the menu, in the window (its box without the
	 *         margin that keeps room for its shadow)
	 */
	public Vector2f getFrameOrigin() {
		final Insets margin = this.popupBox.getMarginPx();
		return this.popupOrigin.add(margin.left(), margin.bottom());
	}

	/**
	 * @return the size of the frame of the menu (its box without the margin of its shadow)
	 */
	public Vector2f getFrameSize() {
		final Insets margin = this.popupBox.getMarginPx();
		return Vector2f.max(Vector2f.ZERO, this.popupSize.less(margin.toVector2f()));
	}

	/**
	 * Whether a position is on the frame of the menu: a click in the shadow around it is outside.
	 * @param pos the position in the window
	 * @return true on the frame (its upper bounds excluded)
	 */
	public boolean isInsideFrame(final Vector2f pos) {
		final Vector2f start = getFrameOrigin();
		final Vector2f stop = start.add(getFrameSize());
		return pos.x() >= start.x() && pos.x() < stop.x() && pos.y() >= start.y() && pos.y() < stop.y();
	}

	/**
	 * Add a listener of {@link #CLOSE}, called for each closing of the menu with how it closed (CONFIRMED: an item was
	 * chosen). It lives as long as the widget, with nothing to keep; {@code subscribe(CLOSE, listener)} returns a
	 * subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	@Override
	public Menu onClose(final Consumer<CloseResult> listener) {
		subscribe(CLOSE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Menu onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Menu onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Menu id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Menu tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Menu tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Menu shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Menu visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Menu grow() {
		super.grow();
		return this;
	}

	@Override
	public Menu grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Menu stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Menu stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Menu align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Menu minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Menu minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Menu minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Menu maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Menu maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Menu maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Menu width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Menu height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Menu widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Menu heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Menu clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Menu clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Menu focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Menu tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Menu style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Menu disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Menu cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
