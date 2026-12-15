/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.internal.TranslatedText;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.meta.SelectListModel;
import org.atriasoft.ewol.widget.meta.TypeAhead;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A list of items of any type, one row each, in a frame: the user selects one (a click, the arrows, the letters
 * typed) and activates it (a double click, Enter).
 *
 * <pre>{@code
 * ListView<User> users = ListView.create(repository.all()).itemText(User::name)
 *         .onSelect(user -> details.show(user))
 *         .onActivate(user -> edit(user));
 * users.add(newUser);
 * users.remove(users.getSelectedItem());
 * }</pre>
 *
 * <p>The items are those of a {@link Select}: {@code add}, {@code remove}, {@code removeAt}, {@code clear},
 * {@code items(...)}, each shown as {@code itemText} ({@code String.valueOf} by default), never null. The selection
 * is one item: {@code getSelectedItem()}/{@code setSelectedItem(T)}/{@code selectedItem(T)}, or its index; the
 * setters never emit, and work before the items ({@code selectedItem(x)} selects x when it is added). The list draws
 * its rows itself (no widget per row) and only those on screen: thousands of items cost the rows shown.</p>
 *
 * <p>The list grows and stretches by default (it takes the room its parent gives, as a scroll view); its least size
 * is 160 pixels by three rows. Keyboard: Up/Down, Page up/down, Home/End move the selection, the letters jump to the
 * next item whose text starts with them, Enter activates the item selected (not taken when nobody listens to
 * {@link #ACTIVATE}: the default button of a dialog stays reachable).</p>
 *
 * <p>Theme style {@code ListView}: the frame ({@code background}, {@code border-color}, {@code border-width},
 * {@code border-radius}, {@code padding} between the frame and the rows), the rows ({@code text}, {@code hover},
 * {@code selected} (its {@code focused} state when the list has the focus), {@code selected-text},
 * {@code row-height}, {@code row-radius}, {@code font-size}, 0 for the system's), {@code placeholder-color}, and the
 * {@code track} / {@code thumb} of its scrollbar.</p>
 *
 * @param <T> the type of the items
 */
public final class ListView<T> extends ScrollableWidget {
	/** The room between the left of a row and its text, in logical pixels. */
	private static final float TEXT_X = 8.0f;
	private static final float MIN_WIDTH = 160.0f;
	private static final int MIN_ROWS = 3;
	private static final String ELLIPSIS = "…";
	private static final String WORKING_TEXT = "Ay";

	/** The user selected an item (a click, a key): the item, typed by {@link #onSelect(Consumer)}. */
	public static final WidgetEvent<Object> SELECT = WidgetEvent.of(ListView.class, "SELECT");
	/** The user activated an item (a double click, Enter): the item, typed by {@link #onActivate(Consumer)}. */
	public static final WidgetEvent<Object> ACTIVATE = WidgetEvent.of(ListView.class, "ACTIVATE");
	/**
	 * The user moved an item by drag and drop or by Control+Up/Down: in the list ({@link #setReorderable(boolean)}),
	 * or from another list of the same kind ({@link #setDragKind(String)}). Sent by the list the item went to.
	 */
	public static final WidgetEvent<Move> MOVE = WidgetEvent.of(ListView.class, "MOVE");

	/**
	 * An item the user moved.
	 * @param item the item
	 * @param from the list it came from (this list for a reorder)
	 * @param fromIndex where it was in that list
	 * @param toIndex where it is now in this list
	 * @param copy true when it was copied (Control held on the drop between two lists): it is still in {@code from}
	 */
	public record Move(
			Object item,
			ListView<?> from,
			int fromIndex,
			int toIndex,
			boolean copy) {}

	private final List<T> items = new ArrayList<>();
	private Function<? super T, String> itemText = String::valueOf;
	/** The index selected; past the items, it waits for its item (as {@link Select}). */
	private int selectedIndex = -1;
	/** An item selected before it is in the list, selected when it arrives (null: none waits). */
	private T wantedItem = null;
	private String placeholder = "";

	private final CompositingGC base = new CompositingGC();
	private final CompositingText text = new CompositingText();
	private final TypeAhead typeAhead = new TypeAhead();
	/** From the theme, in pixels of the screen. */
	private float rowHeight = 30.0f;
	/** The frame and the padding, from the theme, in pixels of the screen: the rows lie inside. */
	private float inset = 5.0f;
	/** The frame alone, in pixels of the screen: the scrollbar lies inside. */
	private float borderWidth = 1.0f;
	private int hoverRow = -1;
	/** The user reorders the items by drag and drop and by Control+Up/Down. */
	private boolean reorderable = false;
	/** The kind of the items dragged out: the lists of one kind exchange them (null: none). */
	private String dragKind = null;
	/** The row a drag started from. */
	private int dragIndex = -1;
	/** The source and the target of drags the list installed itself (not those of the application). */
	private DragSource ownSource = null;
	private DropTarget ownTarget = null;
	/** Where a drop over the list inserts (0 to the count), -1 for none. */
	private int dropSlot = -1;
	/** Scroll to the selection once the list is drawn (the code selected an item). */
	private boolean revealPending = false;

	/**
	 * An empty list: {@code ListView.<User>create()} gives its type.
	 */
	public ListView() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		setLimitScrolling(new Vector2f(1.0f, 1.0f));
	}

	// ========================================================================
	// Items
	// ========================================================================

	private static void checkItem(final Object item, final String call) {
		if (item == null) {
			throw new IllegalArgumentException("ListView." + call + "(null): an item is never null (to select none: "
					+ "setSelectedItem(null))");
		}
	}

	/**
	 * The text an item shows, its {@code _T{key}} markers translated.
	 * @param item the item
	 * @return its text
	 * @throws IllegalStateException when the text function gives null
	 */
	private String textOf(final T item) {
		final String value = this.itemText.apply(item);
		if (value == null) {
			throw new IllegalStateException("ListView.itemText gave null for the item " + item
					+ ": return \"\" for an item without text");
		}
		return TranslatedText.of(value);
	}

	/**
	 * @return a copy of the items
	 */
	public List<T> getItems() {
		return new ArrayList<>(this.items);
	}

	/**
	 * Set the items. The selection keeps its item, not its index: the item selected stays selected at its own
	 * index when that item is still equal there, else at its first place in the new list, and nothing is selected when it
	 * is not there. An index asked for by the code before
	 * its items ({@code selectedIndex(1).items(...)}) or an item asked for before it was in the list
	 * ({@link #setSelectedItem}) waits for them (the rules of {@link Select#setItems}). No event: a setter never emits.
	 * @param items the items (an empty list for none)
	 * @throws IllegalArgumentException for a null list or a null item
	 */
	public void setItems(final List<? extends T> items) {
		if (items == null) {
			throw new IllegalArgumentException("ListView.setItems(null): give an empty list for no item");
		}
		for (final T item : items) {
			checkItem(item, "setItems");
		}
		// the selection follows its item; an index that still waits for its items (past the old ones) is kept
		final T chosen = getSelectedItem();
		final int previousIndex = this.selectedIndex;
		final boolean waiting = this.wantedItem == null && this.selectedIndex >= this.items.size();
		this.items.clear();
		this.items.addAll(items);
		if (this.wantedItem == null && !waiting) {
			// with equal items ([A, B, A]) the selection stays on its own index when its item is still there
			if (chosen == null) {
				this.selectedIndex = -1;
			} else if (previousIndex >= 0 && previousIndex < this.items.size()
					&& chosen.equals(this.items.get(previousIndex))) {
				this.selectedIndex = previousIndex;
			} else {
				this.selectedIndex = this.items.indexOf(chosen);
			}
		}
		itemsChanged();
	}

	/**
	 * The text each item shows ({@code String.valueOf(item)} by default): {@code itemText(User::name)}.
	 * @param itemText the text of an item (not null; it gives "" for an item without text, never null)
	 * @throws IllegalArgumentException for a null function
	 */
	public void setItemText(final Function<? super T, String> itemText) {
		if (itemText == null) {
			throw new IllegalArgumentException("ListView.setItemText(null): give the text of an item, item -> ..."
					+ " (String::valueOf is the default)");
		}
		this.itemText = itemText;
		requestRedraw();
	}

	/**
	 * @return the function that gives the text of an item
	 */
	public Function<? super T, String> getItemText() {
		return this.itemText;
	}

	/** Select the item asked for before it was in the list, if it is there now, and redraw. */
	private void itemsChanged() {
		if (this.wantedItem != null) {
			final int index = this.items.indexOf(this.wantedItem);
			if (index >= 0) {
				this.selectedIndex = index;
				this.wantedItem = null;
				this.revealPending = true;
			}
		}
		requestRedraw();
	}

	/**
	 * Remove the first item equal to one. The selection follows its item (see {@link #removeAt(int)}).
	 * @param item the item to remove (null: nothing, so {@code remove(getSelectedItem())} with nothing selected is
	 *             safe)
	 * @return true when it was there
	 */
	public boolean remove(final T item) {
		final int index = item == null ? -1 : this.items.indexOf(item);
		if (index < 0) {
			return false;
		}
		removeAt(index);
		return true;
	}

	/**
	 * Remove an item. The selection follows its item: removing an item above it moves the index up, removing the
	 * item selected selects none (without event). An index past the items (waiting for its item) stays as it is.
	 * @param index the index of the item
	 * @throws IndexOutOfBoundsException when there is no such item
	 */
	public void removeAt(final int index) {
		if (index < 0 || index >= this.items.size()) {
			throw new IndexOutOfBoundsException("ListView.removeAt(" + index + "): there are " + this.items.size()
					+ " items (indexes 0 to " + (this.items.size() - 1) + ")");
		}
		final boolean waiting = this.selectedIndex >= this.items.size();
		this.items.remove(index);
		if (this.wantedItem == null && !waiting) {
			if (index < this.selectedIndex) {
				this.selectedIndex--;
			} else if (index == this.selectedIndex) {
				this.selectedIndex = -1;
			}
		}
		requestRedraw();
	}

	/**
	 * Remove all the items, and the selection.
	 */
	public void clear() {
		this.items.clear();
		this.selectedIndex = -1;
		this.wantedItem = null;
		this.scrollOrigin = Vector2f.ZERO;
		requestRedraw();
	}

	/**
	 * @return the number of items
	 */
	public int getItemCount() {
		return this.items.size();
	}

	/**
	 * @param index the index of an item
	 * @return the item
	 * @throws IndexOutOfBoundsException when there is no such item
	 */
	public T getItem(final int index) {
		return this.items.get(index);
	}

	// ========================================================================
	// Selection
	// ========================================================================

	/**
	 * @return the index of the item selected, -1 when none is (or when the index asked for has no item yet)
	 */
	public int getSelectedIndex() {
		if (this.wantedItem != null || this.selectedIndex >= this.items.size()) {
			return -1;
		}
		return this.selectedIndex;
	}

	/**
	 * Select an item by its index, from the code ({@link #SELECT} is not emitted); the list scrolls to show it. An
	 * index past the items is kept and selected when its item arrives.
	 * @param index the index of the item, -1 for none
	 * @throws IllegalArgumentException for an index below -1
	 */
	public void setSelectedIndex(final int index) {
		if (index < -1) {
			throw new IllegalArgumentException("ListView.setSelectedIndex(" + index
					+ "): give the index of an item (0 for the first one), or -1 to select none");
		}
		this.wantedItem = null;
		if (this.selectedIndex == index) {
			return;
		}
		this.selectedIndex = index;
		this.revealPending = true;
		requestRedraw();
	}

	/**
	 * @return the item selected, null when none is
	 */
	public T getSelectedItem() {
		final int selected = getSelectedIndex();
		return selected >= 0 ? this.items.get(selected) : null;
	}

	/**
	 * Select the first item equal to one, from the code ({@link #SELECT} is not emitted); the list scrolls to show
	 * it. An item that is not in the list yet is kept and selected when it arrives; until then none is selected.
	 * @param item the item, null to select none
	 */
	public void setSelectedItem(final T item) {
		if (item == null) {
			setSelectedIndex(-1);
			return;
		}
		final int index = this.items.indexOf(item);
		if (index >= 0) {
			setSelectedIndex(index);
			return;
		}
		this.wantedItem = item;
		this.selectedIndex = -1;
		requestRedraw();
	}

	/** The user selected a row: select it, show it, and tell it when it changed. */
	private void selectByUser(final int index) {
		if (index < 0 || index >= this.items.size()) {
			return;
		}
		ensureVisible(index);
		requestRedraw();
		if (index == getSelectedIndex()) {
			return;
		}
		this.wantedItem = null;
		this.selectedIndex = index;
		emit(SELECT, (Object) this.items.get(index));
	}

	/**
	 * @return the text shown while the list is empty ("" for none)
	 */
	public String getPlaceholder() {
		return this.placeholder;
	}

	/**
	 * The text shown, dimmed, while the list is empty ("No user yet").
	 * @param placeholder the text, null or "" for none
	 */
	public void setPlaceholder(final String placeholder) {
		this.placeholder = placeholder == null ? "" : placeholder;
		requestRedraw();
	}

	// ========================================================================
	// Drag and drop
	// ========================================================================

	/**
	 * @return whether the user reorders the items (drag and drop, Control+Up/Down)
	 */
	public boolean isReorderable() {
		return this.reorderable;
	}

	/**
	 * Let the user reorder the items: drag a row, a line shows where it goes; Control+Up and Control+Down move the
	 * item selected. Each move sends {@link #MOVE}. Off by default.
	 * @param reorderable true to let the user reorder
	 */
	public void setReorderable(final boolean reorderable) {
		this.reorderable = reorderable;
		updateDrag();
	}

	/**
	 * Fluent form of {@link #setReorderable(boolean)}.
	 * @param reorderable true to let the user reorder
	 * @return this list for chaining
	 */
	public ListView<T> reorderable(final boolean reorderable) {
		setReorderable(reorderable);
		return this;
	}

	/**
	 * @return the kind of the items the user drags between lists, null for none
	 */
	public String getDragKind() {
		return this.dragKind;
	}

	/**
	 * Let the user drag items between the lists of one kind ({@code "app/task"}): a drop moves the item, Control held
	 * copies it. The list the item goes to sends {@link #MOVE}. A {@link DropTarget} of this kind elsewhere takes the
	 * items too (the payload's value is the item, its text the text of the row). One kind means one type of item: lists
	 * of different item types must not share a kind (a foreign item would fail where the list reads it). A
	 * {@link DragSource} or {@link DropTarget} the application set on the list itself is kept: the list installs its own
	 * only where there is none.
	 * @param kind the kind (null: no drag between lists)
	 */
	public void setDragKind(final String kind) {
		this.dragKind = kind == null || kind.isEmpty() ? null : kind;
		updateDrag();
	}

	/**
	 * Fluent form of {@link #setDragKind(String)}.
	 * @param kind the kind
	 * @return this list for chaining
	 */
	public ListView<T> dragKind(final String kind) {
		setDragKind(kind);
		return this;
	}

	/** The kind of the payloads of this list: its own when it shares none. */
	private String payloadKind() {
		return this.dragKind != null ? this.dragKind : "ewol/list-item@" + Integer.toHexString(System.identityHashCode(this));
	}

	/**
	 * Install the list's own source and target of drags, never over those the application set itself with
	 * {@link DragSource} and {@link DropTarget}: the application's win (the list then does not reorder by drag).
	 */
	private void updateDrag() {
		if (!this.reorderable && this.dragKind == null) {
			if (this.ownSource != null && this.dragSource == this.ownSource) {
				DragSource.remove(this);
			}
			if (this.ownTarget != null && this.dropTarget == this.ownTarget) {
				DropTarget.remove(this);
			}
			this.ownSource = null;
			this.ownTarget = null;
			return;
		}
		if (this.dragSource == null) {
			this.ownSource = DragSource.at(this, this::payloadAt);
		}
		final boolean ownStale = this.ownTarget != null && this.dropTarget == this.ownTarget
				&& !this.ownTarget.getKinds().contains(payloadKind());
		if (this.dropTarget == null || ownStale) {
			this.ownTarget = DropTarget.of(this, payloadKind());
			installPlace(this.ownTarget);
		}
	}

	private void installPlace(final DropTarget target) {
		target.place(new DropTarget.Place() {
			@Override
			public boolean accepts(final DragPayload payload, final Vector2f pos, final Widget source) {
				return acceptsDrop(source, pos);
			}

			@Override
			public DropTarget.Mark mark() {
				return dropMark();
			}

			@Override
			public void drop(final DropTarget.Drop drop) {
				takeDrop(drop);
			}

			@Override
			public void clear() {
				ListView.this.dropSlot = -1;
			}
		});
	}

	/** The payload of the row pressed (null out of the rows, and on the scrollbar). */
	private DragPayload payloadAt(final Vector2f pos) {
		final Vector2f relative = relativePosition(pos);
		if (relative.x() > rowsRight()) {
			return null;
		}
		final int row = rowAt(relative.y());
		if (row < 0 || row >= this.items.size()) {
			return null;
		}
		this.dragIndex = row;
		final T item = this.items.get(row);
		return DragPayload.of(payloadKind(), item, textOf(item));
	}

	private boolean acceptsDrop(final Widget source, final Vector2f pos) {
		if (source == this ? !this.reorderable : !(source instanceof ListView<?>) || this.dragKind == null) {
			this.dropSlot = -1;
			return false;
		}
		final float relativeY = relativePosition(pos).y();
		final int slot = Math.round((viewTop() - relativeY + this.scrollOrigin.y()) / this.rowHeight);
		this.dropSlot = Math.max(0, Math.min(this.items.size(), slot));
		return true;
	}

	/** The line between the rows where the drop goes, in the window. */
	private DropTarget.Mark dropMark() {
		if (this.dropSlot < 0) {
			return null;
		}
		final float lineY = viewTop() + this.scrollOrigin.y() - this.dropSlot * this.rowHeight;
		return new DropTarget.Mark(new Vector2f(this.origin.x() + this.inset, this.origin.y() + lineY),
				new Vector2f(rowsRight() - this.inset, 0.0f), true);
	}

	@SuppressWarnings("unchecked")
	private void takeDrop(final DropTarget.Drop drop) {
		final int slot = this.dropSlot;
		if (slot < 0 || !(drop.source() instanceof ListView<?>)) {
			return;
		}
		final ListView<?> from = (ListView<?>) drop.source();
		final int fromIndex = from.dragIndex;
		if (fromIndex < 0 || fromIndex >= from.items.size() || from.items.get(fromIndex) != drop.payload().value()) {
			return;
		}
		final T item = (T) drop.payload().value();
		if (from == this) {
			final int to = slot > fromIndex ? slot - 1 : slot;
			if (to != fromIndex) {
				moveItem(fromIndex, to);
			}
			return;
		}
		final boolean copy = drop.copy();
		if (!copy) {
			from.removeAt(fromIndex);
		}
		this.items.add(slot, item);
		this.wantedItem = null;
		this.selectedIndex = slot;
		ensureVisible(slot);
		requestRedraw();
		emit(MOVE, new Move(item, from, fromIndex, slot, copy));
	}

	/** Move an item in the list (the user did), select it, and say it. */
	private void moveItem(final int fromIndex, final int toIndex) {
		final T item = this.items.remove(fromIndex);
		this.items.add(toIndex, item);
		this.wantedItem = null;
		this.selectedIndex = toIndex;
		ensureVisible(toIndex);
		requestRedraw();
		emit(MOVE, new Move(item, this, fromIndex, toIndex, false));
	}

	@Override
	boolean autoScroll(final float dy) {
		final float before = this.scrollOrigin.y();
		this.scrollOrigin = new Vector2f(this.scrollOrigin.x(), before + dy);
		clampScroll();
		if (this.scrollOrigin.y() == before) {
			return false;
		}
		requestRedraw();
		return true;
	}

	// ========================================================================
	// Geometry (y up: 0 is the bottom of the widget)
	// ========================================================================

	private void readStyle() {
		final Style style = getStyle();
		final int state = getStyleState();
		final float rowLogical = Math.max(1.0f, style.number("row-height", state, 30.0f));
		this.rowHeight = Math.max(1.0f, px(rowLogical));
		// a turn of the wheel scrolls two rows (in logical pixels: the scrolling scales them)
		setScrollingSize(rowLogical * 2);
		this.borderWidth = px(Math.max(0.0f, style.number("border-width", state, 1.0f)));
		this.inset = this.borderWidth + px(Math.max(0.0f, style.number("padding", state, 4.0f)));
		this.text.setFontSize(Math.max(0, Math.round(style.number("font-size", state, 0.0f))));
	}

	private float viewHeight() {
		return Math.max(0.0f, this.size.y() - 2 * this.inset);
	}

	private float viewTop() {
		return this.size.y() - this.inset;
	}

	private float contentHeight() {
		return this.items.size() * this.rowHeight;
	}

	private boolean scrollable() {
		return contentHeight() > viewHeight();
	}

	/** The right of the rows: inside the frame, left of the scrollbar when there is one. */
	private float rowsRight() {
		final float right = this.size.x() - this.inset;
		return scrollable() ? Math.min(right, this.size.x() - this.borderWidth - px(SCROLLBAR_WIDTH) - px(2.0f)) : right;
	}

	@Override
	protected float scrollbarInset() {
		return this.borderWidth;
	}

	private void clampScroll() {
		this.scrollOrigin = new Vector2f(0.0f,
				SelectListModel.clampScroll(this.scrollOrigin.y(), viewHeight(), contentHeight()));
	}

	private void ensureVisible(final int index) {
		this.scrollOrigin = new Vector2f(0.0f, SelectListModel.scrollToShow(index, this.scrollOrigin.y(), viewHeight(),
				this.rowHeight, contentHeight()));
	}

	/**
	 * @param relativeY a height in the widget (0 at its bottom)
	 * @return the row there, -1 for none (out of the rows, or under the last one)
	 */
	private int rowAt(final float relativeY) {
		if (relativeY < this.inset || relativeY > viewTop()) {
			return -1;
		}
		return SelectListModel.rowAt(viewTop() - relativeY + this.scrollOrigin.y(), this.rowHeight, this.items.size());
	}

	/** The item {@code row} is scrolled into view, and the point of the window where a click selects it. */
	@Override
	protected Vector2f rowClickPoint(final Object row) {
		final int index = this.items.indexOf(row);
		if (index < 0) {
			return null;
		}
		ensureVisible(index);
		final float relativeY = viewTop() + this.scrollOrigin.y() - (index + 0.5f) * this.rowHeight;
		return new Vector2f(this.origin.x() + this.size.x() * 0.5f, this.origin.y() + relativeY);
	}

	private int rowsPerPage() {
		return Math.max(1, (int) (viewHeight() / this.rowHeight) - 1);
	}

	// ========================================================================
	// Layout
	// ========================================================================

	@Override
	protected void measure() {
		readStyle();
		this.minSize = new Vector2f(px(MIN_WIDTH), MIN_ROWS * this.rowHeight + 2 * this.inset);
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		readStyle();
		clampScroll();
		requestRedraw();
	}

	@Override
	protected void onGetFocus() {
		requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		requestRedraw();
	}

	// ========================================================================
	// Events
	// ========================================================================

	private void setHover(final int row) {
		if (this.hoverRow != row) {
			this.hoverRow = row;
			requestRedraw();
		}
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f rel = relativePosition(event.pos());
		if (super.onEventInput(event)) {
			// the scrollbar or the wheel moved the rows
			requestRedraw();
			return true;
		}
		if (event.status() == KeyStatus.leave) {
			setHover(-1);
			return false;
		}
		final int row = rowAt(rel.y());
		if (event.inputId() == 0) {
			setHover(row);
			return false;
		}
		if (event.inputId() != 1) {
			return false;
		}
		if (event.status() == KeyStatus.down) {
			// a click gives the list the focus: the keys go to it, and the selection is drawn stronger
			requestFocus(FocusCause.POINTER);
			selectByUser(row);
			return true;
		}
		if (event.status() == KeyStatus.pressDouble) {
			if (row >= 0) {
				// the item of the row clicked, taken before a listener of the selection changes the list
				final T item = this.items.get(row);
				selectByUser(row);
				emit(ACTIVATE, (Object) item);
			}
			return true;
		}
		return event.status() == KeyStatus.pressSingle || event.status() == KeyStatus.up;
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		final int count = this.items.size();
		final int current = getSelectedIndex();
		if (this.reorderable && event.specialKey().getCtrl() && current >= 0 && current < count
				&& (event.type() == KeyKeyboard.UP || event.type() == KeyKeyboard.DOWN)) {
			// Control+Up/Down moves the item selected
			final int to = event.type() == KeyKeyboard.UP ? current - 1 : current + 1;
			if (to >= 0 && to < count) {
				moveItem(current, to);
			}
			return true;
		}
		switch (event.type()) {
			case UP:
				selectByUser(current < 0 ? count - 1 : Math.max(0, current - 1));
				return count > 0;
			case DOWN:
				selectByUser(current < 0 ? 0 : Math.min(count - 1, current + 1));
				return count > 0;
			case PAGE_UP:
				selectByUser(Math.max(0, current - rowsPerPage()));
				return count > 0;
			case PAGE_DOWN:
				selectByUser(Math.min(count - 1, current < 0 ? 0 : current + rowsPerPage()));
				return count > 0;
			case START:
				selectByUser(0);
				return count > 0;
			case END:
				selectByUser(count - 1);
				return count > 0;
			case CHARACTER:
				return onCharacter(event, current);
			default:
				return false;
		}
	}

	private boolean onCharacter(final EventEntry event, final int current) {
		final Character typed = event.getChar();
		if (typed == null) {
			return false;
		}
		final char value = typed;
		if (value == '\n' || value == '\r') {
			// not taken when it does nothing: the dialog around the list presses its default button
			if (current < 0 || !hasListener(ACTIVATE)) {
				return false;
			}
			if (!event.repeat()) {
				emit(ACTIVATE, (Object) this.items.get(current));
			}
			return true;
		}
		final KeySpecial special = event.specialKey();
		final boolean ctrl = special != null && special.getCtrl();
		final boolean alt = special != null && special.getAlt();
		if (ctrl || alt || value == ' ' || Character.isISOControl(value) || !Character.isDefined(value)
				|| this.items.isEmpty()) {
			return false;
		}
		final TypeAhead.Query query = this.typeAhead.type(value, System.nanoTime());
		final List<String> texts = new ArrayList<>(this.items.size());
		for (final T item : this.items) {
			texts.add(textOf(item));
		}
		final int found = SelectListModel.find(texts, query.prefix(), query.next() ? current + 1 : Math.max(0, current));
		if (found >= 0) {
			selectByUser(found);
		}
		return true;
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		final Style style = getStyle();
		final int state = getStyleState();
		readStyle();
		this.base.clear();
		this.text.clear();
		if (this.revealPending && this.size.y() > 0) {
			this.revealPending = false;
			ensureVisible(getSelectedIndex());
		}
		clampScroll();
		// the scrollbar sees the frame and the padding as content: its range is the one of the rows
		this.maxSize = new Vector2f(this.size.x(), contentHeight() + 2 * this.inset);
		final float radius = px(Math.max(0.0f, style.number("border-radius", state, 6.0f)));
		// the frame and its background (as a Box draws them), the rows inside
		this.base.setPaintFillColor(style.color("background", state, Color.WHITE));
		this.base.setPaintStrokeColor(style.color("border-color", state, Color.GRAY));
		this.base.addRectangle(Vector2f.ZERO, this.size.clipInteger(), new Insets(this.borderWidth), new BorderRadius(radius));
		if (this.items.isEmpty()) {
			drawPlaceholder(style, state);
		} else {
			drawRows(style, state);
		}
		// scrollbar
		super.onRegenerateDisplay();
		this.base.flush();
		this.text.flush();
	}

	private void drawRows(final Style style, final int state) {
		final float scroll = this.scrollOrigin.y();
		final float top = viewTop();
		final float bottom = this.inset;
		final float left = this.inset;
		final float right = rowsRight();
		final Color textColor = style.color("text", state, Color.BLACK);
		final Color hover = style.color("hover", state, Color.NONE);
		final Color selected = style.color("selected", state, Color.NONE);
		final Color selectedText = style.color("selected-text", state, textColor);
		final float radius = px(style.number("row-radius", state, 4.0f));
		final float textX = left + px(TEXT_X);
		final float textRoom = right - textX - px(TEXT_X);
		final float textHeight = this.text.calculateSize(WORKING_TEXT).y();
		// a row cut by the top or the bottom of the frame shows its part inside it
		this.text.setClipping(new Vector2f(left, bottom), new Vector2f(right, top));
		final int first = SelectListModel.firstVisible(scroll, this.rowHeight);
		final int last = SelectListModel.lastVisible(scroll, viewHeight(), this.rowHeight, this.items.size());
		final int selectedRow = getSelectedIndex();
		for (int index = first; index <= last; index++) {
			final float rowBottom = Math.round(top + scroll - (index + 1) * this.rowHeight);
			final boolean isSelected = index == selectedRow;
			if (isSelected || index == this.hoverRow) {
				final float from = Math.max(bottom, rowBottom);
				final float to = Math.min(top, rowBottom + this.rowHeight);
				if (to - from > 0.0f) {
					this.base.setColor(isSelected ? selected : hover);
					this.base.setPos(new Vector2f(left, from));
					this.base.rectangleRadius(new Vector2f(right, to), Math.min(radius, (to - from) * 0.5f));
				}
			}
			this.text.setColor(isSelected ? selectedText : textColor);
			this.text.setPos(new Vector2f(textX, rowBottom + Math.round((this.rowHeight - textHeight) * 0.5f)));
			this.text.print(fit(textOf(this.items.get(index)), textRoom));
		}
	}

	private void drawPlaceholder(final Style style, final int state) {
		if (this.placeholder.isEmpty()) {
			return;
		}
		final float room = this.size.x() - 2 * this.inset - 2 * px(TEXT_X);
		final String shown = fit(this.placeholder, room);
		final Vector2f measure = this.text.calculateSize(shown);
		this.text.setColor(style.color("placeholder-color", state, Color.GRAY));
		this.text.setPos(new Vector2f(Math.round((this.size.x() - measure.x()) * 0.5f),
				Math.round((this.size.y() - measure.y()) * 0.5f)));
		this.text.print(shown);
	}

	/**
	 * Cut a text that does not fit, with an ellipsis.
	 * @param value the text
	 * @param width the room, in pixels
	 * @return the text, cut when it is too wide
	 */
	private String fit(final String value, final float width) {
		if (this.text.calculateSize(value).x() <= width) {
			return value;
		}
		final float ellipsis = this.text.calculateSize(ELLIPSIS).x();
		int low = 0;
		int high = value.length();
		while (low < high) {
			final int middle = (low + high + 1) / 2;
			if (this.text.calculateSize(value.substring(0, middle)).x() + ellipsis <= width) {
				low = middle;
			} else {
				high = middle - 1;
			}
		}
		return value.substring(0, low).stripTrailing() + ELLIPSIS;
	}

	@Override
	protected void onDraw() {
		this.base.draw();
		this.text.draw();
		super.onDraw();
	}

	// ========================================================================
	// Factories and fluent API
	// ========================================================================

	/**
	 * An empty list of items of a type: {@code ListView.<User>create()}.
	 * @param <T> the type of the items
	 * @return a new list
	 */
	public static <T> ListView<T> create() {
		return new ListView<>();
	}

	/**
	 * A list of these items: {@code ListView.create("Alice", "Bob")}, {@code ListView.create(Quality.values())}.
	 * @param items the items (none null)
	 * @param <T> the type of the items
	 * @return a new list
	 */
	@SafeVarargs
	public static <T> ListView<T> create(final T... items) {
		final ListView<T> list = new ListView<>();
		list.setItems(items == null ? null : Arrays.asList(items));
		return list;
	}

	/**
	 * A list of the items of a list.
	 * @param items the items (none null)
	 * @param <T> the type of the items
	 * @return a new list
	 */
	public static <T> ListView<T> create(final List<? extends T> items) {
		final ListView<T> list = new ListView<>();
		list.setItems(items);
		return list;
	}

	/**
	 * Fluent {@link #setItems(List)}.
	 * @param items the items
	 * @return this list for chaining
	 */
	public ListView<T> items(final List<? extends T> items) {
		setItems(items);
		return this;
	}

	/**
	 * Fluent {@link #setItems(List)}: {@code items("Alice", "Bob")}.
	 * @param items the items
	 * @return this list for chaining
	 */
	@SuppressWarnings("unchecked")
	public ListView<T> items(final T... items) {
		setItems(items == null ? null : Arrays.asList(items));
		return this;
	}

	/**
	 * Add an item at the end.
	 * @param item the item (not null)
	 * @return this list for chaining
	 * @throws IllegalArgumentException for a null item
	 */
	public ListView<T> add(final T item) {
		checkItem(item, "add");
		this.items.add(item);
		itemsChanged();
		return this;
	}

	/**
	 * Fluent {@link #setItemText(Function)}.
	 * @param itemText the text of an item
	 * @return this list for chaining
	 */
	public ListView<T> itemText(final Function<? super T, String> itemText) {
		setItemText(itemText);
		return this;
	}

	/**
	 * Fluent {@link #setSelectedItem(Object)}.
	 * @param item the item, null for none
	 * @return this list for chaining
	 */
	public ListView<T> selectedItem(final T item) {
		setSelectedItem(item);
		return this;
	}

	/**
	 * Fluent {@link #setSelectedIndex(int)}.
	 * @param index the index, -1 for none
	 * @return this list for chaining
	 */
	public ListView<T> selectedIndex(final int index) {
		setSelectedIndex(index);
		return this;
	}

	/**
	 * Fluent {@link #setPlaceholder(String)}.
	 * @param placeholder the text shown while the list is empty
	 * @return this list for chaining
	 */
	public ListView<T> placeholder(final String placeholder) {
		setPlaceholder(placeholder);
		return this;
	}

	/**
	 * Add a listener of {@link #SELECT}, called for each item the user selects (a click, a key), with the item. It
	 * lives as long as the widget, with nothing to keep; {@code subscribe(SELECT, listener)} returns a subscription
	 * that removes it.
	 * @param listener called with the item selected (not null)
	 * @return this list for chaining
	 */
	@SuppressWarnings("unchecked")
	public ListView<T> onSelect(final Consumer<? super T> listener) {
		subscribe(SELECT, listener == null ? null : (final Object item) -> listener.accept((T) item));
		return this;
	}

	/**
	 * Add a listener of {@link #ACTIVATE}, called for each item the user activates (a double click, Enter), with the
	 * item.
	 * @param listener called with the item activated (not null)
	 * @return this list for chaining
	 */
	@SuppressWarnings("unchecked")
	public ListView<T> onActivate(final Consumer<? super T> listener) {
		subscribe(ACTIVATE, listener == null ? null : (final Object item) -> listener.accept((T) item));
		return this;
	}

	/**
	 * Add a listener of {@link #MOVE}, called for each item the user moves into this list (a reorder, or a drop from
	 * another list).
	 * @param listener called with the move (not null)
	 * @return this list for chaining
	 */
	public ListView<T> onMove(final Consumer<Move> listener) {
		subscribe(MOVE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public ListView<T> onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public ListView<T> onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public ListView<T> id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public ListView<T> tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public ListView<T> tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public ListView<T> shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public ListView<T> visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public ListView<T> grow() {
		super.grow();
		return this;
	}

	@Override
	public ListView<T> grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public ListView<T> stretch() {
		super.stretch();
		return this;
	}

	@Override
	public ListView<T> stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public ListView<T> align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public ListView<T> minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public ListView<T> minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public ListView<T> minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public ListView<T> maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public ListView<T> maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public ListView<T> maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public ListView<T> width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public ListView<T> height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public ListView<T> widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public ListView<T> heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public ListView<T> clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public ListView<T> clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public ListView<T> focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public ListView<T> tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public ListView<T> style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public ListView<T> disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public ListView<T> cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
