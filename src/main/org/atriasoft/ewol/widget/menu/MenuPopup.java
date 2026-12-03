package org.atriasoft.ewol.widget.menu;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.esignal.Connection;
import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Menu popup overlay widget.
 *
 * <p>Follows the SelectPopup pattern: fills the entire window, but only
 * renders the popup box at the anchor position. Clicking outside closes
 * the menu.</p>
 *
 * <p>Usage:</p>
 * <pre>
 * MenuPopup.create()
 *     .item("Cut", "cut", "ctrl+x", () -> cut())
 *     .item("Copy", "copy", "ctrl+c", () -> copy())
 *     .separator()
 *     .item("Select All", null, "ctrl+a", () -> selectAll())
 *     .anchorAt(mousePosition)
 *     .show(getWindows());
 * </pre>
 */
public class MenuPopup extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(MenuPopup.class);

	private static final float POPUP_MAX_HEIGHT = 400.0f;
	private static final float POPUP_MIN_WIDTH = 150.0f;
	/** The room between a dropdown and the widget it opens from. */
	private static final float DROPDOWN_GAP = 2.0f;

	// Signal
	public final SignalEmpty signalClosed = new SignalEmpty();

	// Anchor
	private Vector2f anchorOrigin = Vector2f.ZERO;
	private Vector2f anchorSize = Vector2f.ZERO;

	// Internal UI
	private final Box popupBox;
	private final LinearLayout itemsContainer;

	// Items (kept for event routing)
	private final List<Widget> menuWidgets = new ArrayList<>();

	// Signal connections
	private final List<Connection> connections = new ArrayList<>();

	// Computed popup position
	private Vector2f popupOrigin = Vector2f.ZERO;
	private Vector2f popupSize = Vector2f.ZERO;

	// Optional parent menu bar for walk-through hover
	private MenuBar menuBar = null;

	// The item the keyboard (or the mouse) is on, an index in menuWidgets, -1 for none: it is drawn
	// as a hovered item
	private int highlight = -1;

	public MenuPopup() {
		this.propertyCanFocus = true;
		setKeyboardRepeat(true);
		setMouseLimit(1);
		setExpand(Vector2b.TRUE);
		setFill(Vector2b.TRUE);

		this.popupBox = new Box();
		this.popupBox.setExpand(Vector2b.FALSE);
		this.popupBox.setFill(Vector2b.FALSE);
		// frame look: the theme's "MenuPopup.frame" style
		this.popupBox.setStyleName("MenuPopup.frame");

		this.itemsContainer = Column.create();
		this.itemsContainer.setExpand(Vector2b.TRUE);
		this.itemsContainer.setFill(Vector2b.TRUE);

		this.popupBox.setSubWidget(this.itemsContainer);
	}

	// ========================================================================
	// Factory and fluent API
	// ========================================================================

	public static MenuPopup create() {
		return new MenuPopup();
	}

	/**
	 * Add a menu item with text and action.
	 * @param text the label
	 * @param action callback on click
	 * @return this popup for chaining
	 */
	public MenuPopup item(final String text, final Runnable action) {
		return item(text, null, null, action);
	}

	/**
	 * Add a menu item with text, icon, and action.
	 * @param text the label
	 * @param iconName icon name (nullable)
	 * @param action callback on click
	 * @return this popup for chaining
	 */
	public MenuPopup item(final String text, final String iconName, final Runnable action) {
		return item(text, iconName, null, action);
	}

	/**
	 * Add a menu item with text, icon, shortcut, and action.
	 * @param text the label
	 * @param iconName icon name (nullable)
	 * @param shortcut shortcut string (nullable, e.g., "ctrl+s")
	 * @param action callback on click
	 * @return this popup for chaining
	 */
	public MenuPopup item(final String text, final String iconName, final String shortcut, final Runnable action) {
		final MenuItem menuItem = MenuItem.create(text);
		if (iconName != null) {
			menuItem.icon(iconName);
		}
		if (shortcut != null) {
			menuItem.shortcut(shortcut);
		}
		this.connections.add(menuItem.signalClick.connect(() -> {
			if (action != null) {
				action.run();
			}
			close();
		}));
		return addWidget(menuItem);
	}

	/**
	 * Add a pre-built MenuItem.
	 * @param menuItem the item
	 * @return this popup for chaining
	 */
	public MenuPopup item(final MenuItem menuItem) {
		this.connections.add(menuItem.signalClick.connect(this::close));
		return addWidget(menuItem);
	}

	/**
	 * Add a separator line.
	 * @return this popup for chaining
	 */
	public MenuPopup separator() {
		return addWidget(MenuSeparator.create());
	}

	/**
	 * Add a disabled (grayed-out) menu item.
	 * @param text the label
	 * @return this popup for chaining
	 */
	public MenuPopup disabledItem(final String text) {
		return disabledItem(text, null);
	}

	/**
	 * Add a disabled (grayed-out) menu item with icon.
	 * @param text the label
	 * @param iconName icon name (nullable)
	 * @return this popup for chaining
	 */
	public MenuPopup disabledItem(final String text, final String iconName) {
		final MenuItem menuItem = MenuItem.create(text).enabled(false);
		if (iconName != null) {
			menuItem.icon(iconName);
		}
		return addWidget(menuItem);
	}

	private MenuPopup addWidget(final Widget widget) {
		widget.setExpand(Vector2b.TRUE_FALSE);
		widget.setFill(Vector2b.TRUE);
		this.menuWidgets.add(widget);
		this.itemsContainer.subWidgetAdd(widget);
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
	public MenuPopup anchorAt(final Vector2f position) {
		this.anchorOrigin = position;
		this.anchorSize = Vector2f.ZERO;
		return this;
	}

	/**
	 * Anchor the popup below a widget (e.g., for menu bar dropdown).
	 * @param widget the widget to anchor below
	 * @return this popup for chaining
	 */
	public MenuPopup anchorBelow(final Widget widget) {
		this.anchorOrigin = widget.getOrigin();
		this.anchorSize = widget.getSize();
		return this;
	}

	// ========================================================================
	// Show / Close
	// ========================================================================

	/**
	 * Show the menu popup by pushing it onto the window's popup stack.
	 * @param windows the windows to push onto
	 */
	public void show(final Window windows) {
		if (windows == null) {
			LOGGER.error("Cannot show MenuPopup: windows is null");
			return;
		}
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
		windows.popUpWidgetPush(this);
	}

	/**
	 * Close the menu popup.
	 */
	public void close() {
		this.signalClosed.emit();
		autoDestroy();
	}

	// ========================================================================
	// Layout (SelectPopup pattern)
	// ========================================================================

	@Override
	public void calculateMinMaxSize() {
		this.minSize = Vector2f.ZERO;
		this.maxSize = new Vector2f(Float.MAX_VALUE, Float.MAX_VALUE);
		this.popupBox.calculateMinMaxSize();
	}

	@Override
	public void onChangeSize() {
		markToRedraw();

		this.popupBox.calculateMinMaxSize();
		final Vector2f popupMinSize = this.popupBox.getCalculateMinSize();

		float popupWidth = Math.max(POPUP_MIN_WIDTH, popupMinSize.x());
		float popupHeight = Math.min(popupMinSize.y(), POPUP_MAX_HEIGHT);
		// The frame is drawn inside the margin of the box (the room of its shadow): the frame, not the
		// margin, is placed against the anchor.
		final Insets margin = this.popupBox.getMargin().getPixel();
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
						this.anchorOrigin.y() - DROPDOWN_GAP - popupHeight + margin.top());
				if (this.popupOrigin.y() < 0) {
					popupHeight = this.anchorOrigin.y();
					this.popupOrigin = new Vector2f(anchorX, 0);
				}
			} else {
				this.popupOrigin = new Vector2f(anchorX,
						this.anchorOrigin.y() + this.anchorSize.y() + DROPDOWN_GAP - margin.bottom());
				if (this.popupOrigin.y() + popupHeight > this.size.y()) {
					popupHeight = this.size.y() - this.popupOrigin.y();
				}
			}
		}

		// Clamp X: the frame (not its shadow margin) stays inside the window
		this.popupOrigin = this.popupOrigin.withX(Math.max(-margin.left(),
				Math.min(this.popupOrigin.x(), this.size.x() - popupWidth + margin.right())));

		this.popupSize = new Vector2f(popupWidth, popupHeight);

		this.popupBox.setOrigin(this.popupOrigin);
		this.popupBox.setSize(this.popupSize);
		this.popupBox.onChangeSize();
	}

	// ========================================================================
	// Rendering
	// ========================================================================

	@Override
	public void onRegenerateDisplay() {
		// Always propagate to children — a MenuItem may need redraw (hover state)
		// even when the popup itself is not marked for redraw.
		this.popupBox.systemRegenerateDisplay();
	}

	@Override
	public void systemDraw(final DrawProperty displayProp) {
		if (this.propertyHide) {
			return;
		}
		final DrawProperty prop = displayProp.withLimit(this.popupOrigin, this.popupSize);
		this.popupBox.systemDraw(prop);
	}

	// ========================================================================
	// Event routing (SelectPopup pattern)
	// ========================================================================

	@Override
	public Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		return this;
	}

	@Override
	public boolean systemEventInput(final InputSystem event) {
		final Vector2f pos = event.event().pos();
		final boolean inside = isInsidePopup(pos);

		if (onEventInput(event.event())) {
			return true;
		}

		// Handle hover: manage hover state centrally to ensure proper enter/leave across items
		if (event.event().inputId() == 0) {
			if (inside) {
				final Widget under = this.popupBox.getWidgetAtPos(pos);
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
			final Widget target = this.popupBox.getWidgetAtPos(pos);
			if (target != null && target != this && target != this.popupBox) {
				return target.systemEventInput(event);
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
					if (over && menuItem.isItemEnabled()) {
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
			if (widget instanceof final MenuItem item && item.isItemEnabled()) {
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
		if (item != null && item.isItemEnabled()) {
			item.signalClick.emit();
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
					item.signalClick.emit();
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
	public boolean onEventShortCut(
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
		final Insets margin = this.popupBox.getMargin().getPixel();
		return this.popupOrigin.add(margin.left(), margin.bottom());
	}

	/**
	 * @return the size of the frame of the menu (its box without the margin of its shadow)
	 */
	public Vector2f getFrameSize() {
		final Insets margin = this.popupBox.getMargin().getPixel();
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

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public MenuPopup tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public MenuPopup tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public MenuPopup expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public MenuPopup expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public MenuPopup expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public MenuPopup fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public MenuPopup fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public MenuPopup fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public MenuPopup expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public MenuPopup expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public MenuPopup expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public MenuPopup gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public MenuPopup visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public MenuPopup minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public MenuPopup minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public MenuPopup minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public MenuPopup minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public MenuPopup maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public MenuPopup maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public MenuPopup maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public MenuPopup maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
		return this;
	}

	@Override
	public MenuPopup focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public MenuPopup tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public MenuPopup style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public MenuPopup disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
