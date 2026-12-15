/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Box;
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
 * SelectPopup is a popup widget displaying a scrollable list of items for selection.
 *
 * <p>Used by the Select widget to display the dropdown list. The list is one widget that draws
 * only its visible rows ({@link SelectList}): it shows at most {@code max-rows} rows of its theme
 * style, scrolls to the current value when it opens, and is driven by the keyboard (the popup has
 * the focus). Escape or a click outside closes it without a choice.</p>
 * <p>The popup positions itself below or above the anchor widget depending on available space,
 * and is at least as wide as the anchor.</p>
 */
public final class SelectPopup extends Widget implements Overlay {
	private static final Logger LOGGER = LoggerFactory.getLogger(SelectPopup.class);

	// Look: the theme's "SelectPopup.frame" (the box) and "SelectList" (the rows) styles
	private static final float POPUP_MIN_WIDTH = 120.0f;
	/** The room between the popup and the select it opens from. */
	private static final float POPUP_GAP = 2.0f;

	/** The user chose an item of the list: its index. */
	public static final WidgetEvent<Integer> CHOOSE = WidgetEvent.of(SelectPopup.class, "CHOOSE");

	/** The list closed: CONFIRMED when an item was chosen, CANCELLED otherwise (Escape, a click outside). */
	public static final WidgetEvent<CloseResult> CLOSE = WidgetEvent.of(SelectPopup.class, "CLOSE");

	// Items
	private final List<String> items = new ArrayList<>();
	private int selectedIndex = -1;

	// Anchor position (position of the Select widget)
	private Vector2f anchorOrigin = Vector2f.ZERO;
	private Vector2f anchorSize = Vector2f.ZERO;

	// UI components - internal popup box
	private Box popupBox;
	/** The rows: the tests reach it through their MetaTestAccess (a SelectPopup is final). */
	SelectList list;

	// Computed popup position and size
	private Vector2f popupOrigin = Vector2f.ZERO;
	private Vector2f popupSize = Vector2f.ZERO;

	/** The popup is closing or closed: it answers nothing more (a second click, a key repeated) until shown again. */
	private boolean closed = false;

	/** What Tab and Shift+Tab tell (1 or -1), null when the list keeps them. */
	private IntConsumer tabListener = null;

	/**
	 * Default constructor.
	 */
	public SelectPopup() {
		setFocusable(true);
		setMaxClickCount(1);
		// This widget fills the whole window
		setStretch(true);

		// Create popup box with border
		// the frame is not a child of the popup (see below): it is displayed by it, which is in the window it is shown over
		this.popupBox = new Box() {
			@Override
			protected Widget displayParent() {
				return SelectPopup.this;
			}
		};
		// the box is sized by onLayout to the height of the rows; the list (a list grows and stretches) fills it
		this.popupBox.setStyleName("SelectPopup.frame");
		// it opens and closes from the center of its frame
		OverlayMotion.setFrame(this, this.popupBox);
		// Don't set parent - we manage events ourselves to avoid bubbling issues

		this.list = new SelectList();
		this.list.onChoose(this::onItemChosen);
		this.list.onCancel(this::close);
		this.popupBox.setContent(this.list);
	}

	/**
	 * Constructor with items.
	 */
	public SelectPopup(final List<String> items, final int selectedIndex) {
		this();
		this.selectedIndex = selectedIndex;
		setItems(items);
	}

	/** The row {@code row} (an {@code Integer} index) of the list is scrolled into view; the point where a click chooses it. */
	@Override
	protected Vector2f rowClickPoint(final Object row) {
		return this.list.rowClickPoint(row);
	}

	/**
	 * Set the anchor position (where the Select widget is).
	 * @param origin bottom-left corner of the anchor
	 * @param size size of the anchor
	 */
	public void setAnchorPosition(final Vector2f origin, final Vector2f size) {
		this.anchorOrigin = origin;
		this.anchorSize = size;
	}

	/**
	 * Set the items list.
	 */
	public void setItems(final List<String> items) {
		this.items.clear();
		if (items != null) {
			this.items.addAll(items);
		}
		updateItemsDisplay();
	}

	/**
	 * Give the items and the current value to the list.
	 */
	private void updateItemsDisplay() {
		this.list.setContent(this.items, this.selectedIndex);
		requestRedraw();
	}

	/**
	 * Handle the choice of a row (a click, Enter or Space).
	 */
	private void onItemChosen(final Integer index) {
		if (this.closed || index == null || index < 0 || index >= this.items.size()) {
			return;
		}
		LOGGER.debug("Item chosen: {} ({})", index, this.items.get(index));
		emit(CHOOSE, index);
		close(CloseResult.CONFIRMED);
	}

	@Override
	public SelectPopup show() {
		return show(Overlay.currentWindow(this));
	}

	@Override
	public SelectPopup show(final Window window) {
		Overlay.checkWindow(window);
		Overlay.checkNotDestroyed(this);
		final Window shown = getShownWindow();
		if (shown == window) {
			return this;
		}
		if (shown != null) {
			throw new IllegalStateException("The list is shown over another window: close() it first");
		}
		this.closed = false;
		WidgetInternals.addPopup(window, this);
		return this;
	}

	/** @return the window the list is shown over, null when it is not shown */
	private Window getShownWindow() {
		final Widget up = getParentWidget();
		return up instanceof final Window window && window.isPopup(this) ? window : null;
	}

	@Override
	public boolean isShowing() {
		return getShownWindow() != null;
	}

	/**
	 * Close the popup without a choice (what Escape does).
	 */
	@Override
	public void close() {
		close(CloseResult.CANCELLED);
	}

	@Override
	public void close(final CloseResult result) {
		Overlay.checkResult(result);
		final Window window = getShownWindow();
		if (window == null || this.closed) {
			return;
		}
		this.closed = true;
		WidgetInternals.removePopup(window, this);
		emit(CLOSE, result);
	}

	/**
	 * Check if a position is inside the popup box.
	 */
	private boolean isInsidePopup(final Vector2f pos) {
		return isInsideFrame(pos);
	}

	/**
	 * @return the bottom-left corner of the frame of the list, in the window (its box without the
	 *         margin that keeps room for its shadow)
	 */
	public Vector2f getFrameOrigin() {
		final Insets margin = this.popupBox.getMarginPx();
		return this.popupOrigin.add(margin.left(), margin.bottom());
	}

	/**
	 * @return the size of the frame of the list (its box without the margin of its shadow)
	 */
	public Vector2f getFrameSize() {
		final Insets margin = this.popupBox.getMarginPx();
		return Vector2f.max(Vector2f.ZERO, this.popupSize.less(margin.toVector2f()));
	}

	/**
	 * Whether a position is on the frame of the list: a click in the shadow around it, or on the
	 * select under the margin, is outside.
	 * @param pos the position in the window
	 * @return true on the frame (its upper bounds excluded)
	 */
	public boolean isInsideFrame(final Vector2f pos) {
		final Vector2f start = getFrameOrigin();
		final Vector2f stop = start.add(getFrameSize());
		return pos.x() >= start.x() && pos.x() < stop.x() && pos.y() >= start.y() && pos.y() < stop.y();
	}

	@Override
	protected void measure() {
		// This widget fills the whole window
		this.minSize = Vector2f.ZERO;
		this.maxSize = new Vector2f(Float.MAX_VALUE, Float.MAX_VALUE);

		// Calculate popup box size
		WidgetInternals.measure(this.popupBox);
	}

	@Override
	protected void onLayout() {
		requestRedraw();

		// The frame is drawn inside the margin of the box (the room of its shadow): the frame, not the
		// margin, is placed against the anchor, and is at least as wide as the anchor.
		final Insets margin = this.popupBox.getMarginPx();
		final float marginWidth = margin.left() + margin.right();
		final float frameWidth = Math.max(px(POPUP_MIN_WIDTH), this.anchorSize.x());
		final float minWidth = frameWidth + marginWidth;
		// the least size of a box is the whole box (its margin included), in logical pixels
		this.popupBox.minSize(minWidth / Ewol.getUiScale(), 0);

		// Calculate popup box min size
		WidgetInternals.measure(this.popupBox);
		final Vector2f popupMinSize = this.popupBox.getMeasuredMinSize();

		// Popup width: at least the anchor width, or the widest item (but in the window)
		float popupWidth = Math.min(Math.max(minWidth, popupMinSize.x()), Math.max(minWidth, this.size.x()));

		// Popup height: the rows shown (the list scrolls past its max-rows), with the frame around them
		final float framing = this.popupBox.getBorderAggregation().toVector2f().y();
		float popupHeight = Math.max(popupMinSize.y(), this.list.getMeasuredMinSize().y() + framing);

		// Determine if popup should appear below or above the anchor
		// In ewol, Y=0 is at the bottom, Y increases upward
		final float spaceBelow = this.anchorOrigin.y();
		final float spaceAbove = this.size.y() - (this.anchorOrigin.y() + this.anchorSize.y());
		final float anchorX = this.anchorOrigin.x() - margin.left();

		if (spaceBelow >= popupHeight || spaceBelow >= spaceAbove) {
			// Position below the anchor
			this.popupOrigin = new Vector2f(anchorX, this.anchorOrigin.y() - px(POPUP_GAP) - popupHeight + margin.top());
			if (this.popupOrigin.y() < 0) {
				popupHeight = this.anchorOrigin.y();
				this.popupOrigin = new Vector2f(anchorX, 0);
			}
		} else {
			// Position above the anchor
			this.popupOrigin = new Vector2f(anchorX,
					this.anchorOrigin.y() + this.anchorSize.y() + px(POPUP_GAP) - margin.bottom());
			if (this.popupOrigin.y() + popupHeight > this.size.y()) {
				popupHeight = this.size.y() - this.popupOrigin.y();
			}
		}

		// Clamp X position: the frame (not its shadow margin) stays inside the window
		this.popupOrigin = this.popupOrigin.withX(Math.max(-margin.left(),
				Math.min(this.popupOrigin.x(), this.size.x() - popupWidth + margin.right())));

		this.popupSize = new Vector2f(popupWidth, popupHeight);

		// Set popup box position and size
		WidgetInternals.setOrigin(this.popupBox, this.popupOrigin);
		WidgetInternals.setSize(this.popupBox, this.popupSize);
		WidgetInternals.onLayout(this.popupBox);
	}

	@Override
	protected void onRegenerateDisplay() {
		// The box and the list are not children of the popup (no parent, so no requestRedrawTree
		// reaches the popup): a highlight that moves marks only the list. Ask them every time, each
		// regenerates only when it was marked.
		consumeRedraw();
		WidgetInternals.systemRegenerateDisplay(this.popupBox);
	}

	@Override
	protected void systemDraw(final DrawProperty displayProp) {
		if (!isVisible()) {
			return;
		}
		// Only draw the popup box (not the whole overlay)
		final DrawProperty prop = displayProp.withLimit(this.popupOrigin, this.popupSize);
		WidgetInternals.systemDraw(this.popupBox, prop);
	}

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (!isVisible()) {
			return null;
		}
		// Always return this - we handle event dispatching ourselves
		return this;
	}

	@Override
	protected boolean systemEventInput(final InputSystem event) {
		final Vector2f pos = event.event().pos();
		final boolean inside = isInsidePopup(pos);

		if (onEventInput(event.event())) {
			return true;
		}
		// If inside popup, find the target widget and forward the event
		final Widget target = inside ? hitChild(this.popupBox, pos) : null;
		final boolean forward = target != null && target != this && target != this.popupBox;
		// the widget the pointer is on (not the popup that got the event) gives the tooltip
		notifyTooltipPointer(event, forward ? target : null);
		if (forward) {
			// Forward event - no parent set on popupBox so no bubbling back
			return WidgetInternals.systemEventInput(target, event);
		}
		return false;
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final boolean inside = isInsidePopup(event.pos());
		// Close popup when clicking outside
		if (!inside && event.inputId() == 1 && event.status() == KeyStatus.pressSingle) {
			LOGGER.debug("Click outside popup - closing");
			close();
			return true;
		}
		return false;
	}

	/**
	 * The popup has the focus: the keys go to the list (arrows, Home/End, Page up/down, Enter,
	 * Space, Escape, letters). Alt+Up and Alt+Down close it, as they open the select.
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (this.closed) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		if (special != null && special.getAlt() && event.status() == KeyStatus.down
				&& (event.type() == KeyKeyboard.UP || event.type() == KeyKeyboard.DOWN)) {
			close();
			return true;
		}
		if (this.tabListener != null && event.status() == KeyStatus.down && event.type() == KeyKeyboard.CHARACTER
				&& event.getChar() != null && event.getChar() == '\t' && (special == null || !special.getCtrl() && !special.getAlt())) {
			this.tabListener.accept(special != null && special.getShift() ? -1 : 1);
			this.list.chooseHighlighted();
			close(CloseResult.CANCELLED);
			return true;
		}
		return this.list.onKey(event);
	}

	// ========================================================================
	// Factory methods
	// ========================================================================

	/**
	 * Create a new SelectPopup.
	 * @return a new SelectPopup
	 */
	public static SelectPopup create() {
		return new SelectPopup();
	}

	/**
	 * Create a new SelectPopup with items.
	 * @param items the items to display
	 * @param selectedIndex the currently selected index
	 * @return a new SelectPopup
	 */
	public static SelectPopup create(final List<String> items, final int selectedIndex) {
		return new SelectPopup(items, selectedIndex);
	}

	/**
	 * Fluent method to set items.
	 * @param items the items
	 * @return this popup for chaining
	 */
	public SelectPopup items(final List<String> items) {
		setItems(items);
		return this;
	}

	/**
	 * Fluent method to set selected index.
	 * @param index the selected index
	 * @return this popup for chaining
	 */
	public SelectPopup selectedIndex(final int index) {
		this.selectedIndex = index;
		updateItemsDisplay();
		return this;
	}

	/**
	 * Fluent method to set anchor position.
	 * @param origin bottom-left corner of the anchor
	 * @param size size of the anchor
	 * @return this popup for chaining
	 */
	public SelectPopup anchorPosition(final Vector2f origin, final Vector2f size) {
		setAnchorPosition(origin, size);
		return this;
	}

	/**
	 * Add a listener of {@link #CHOOSE}, called for each choice of the user, with the index of the item. It lives as
	 * long as the widget, with nothing to keep; {@code subscribe(CHOOSE, listener)} returns a subscription that removes
	 * it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public SelectPopup onChoose(final IntConsumer listener) {
		subscribe(CHOOSE, listener == null ? null : (final Integer index) -> listener.accept(index));
		return this;
	}

	/**
	 * Add a listener of {@link #CLOSE}, called for each closing of the list with how it closed (CONFIRMED: an item was
	 * chosen). It lives as long as the widget, with nothing to keep; {@code subscribe(CLOSE, listener)} returns a
	 * subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	@Override
	public SelectPopup onClose(final Consumer<CloseResult> listener) {
		subscribe(CLOSE, listener);
		return this;
	}

	/**
	 * Let Tab and Shift+Tab leave the list: with a listener, the key chooses the highlighted item as Enter does (the list
	 * closes, {@link #CHOOSE} comes first) and the listener is told the direction. Without one (the default) the list
	 * keeps the key, as a select does. A table that edits a cell with a select uses it to go on to the next cell.
	 * @param listener called with 1 for Tab and -1 for Shift+Tab, before the choice; null for none
	 * @return this widget for chaining
	 */
	public SelectPopup onTab(final IntConsumer listener) {
		this.tabListener = listener;
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public SelectPopup onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public SelectPopup onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public SelectPopup id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public SelectPopup tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public SelectPopup tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public SelectPopup shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public SelectPopup visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public SelectPopup grow() {
		super.grow();
		return this;
	}

	@Override
	public SelectPopup grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public SelectPopup stretch() {
		super.stretch();
		return this;
	}

	@Override
	public SelectPopup stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public SelectPopup align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public SelectPopup minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public SelectPopup minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public SelectPopup minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public SelectPopup maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public SelectPopup maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public SelectPopup maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public SelectPopup width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public SelectPopup height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public SelectPopup widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public SelectPopup heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public SelectPopup clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public SelectPopup clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public SelectPopup focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public SelectPopup tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public SelectPopup style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public SelectPopup disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public SelectPopup cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
