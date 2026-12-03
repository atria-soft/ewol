/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.atriasoft.ewol.widget.meta.filechooser.TypeAhead;

/**
 * What a {@link SelectList} knows without drawing: its items, the current value (the one with the
 * check mark), the highlighted row (the one of the keyboard and of the mouse), the keyboard moves,
 * the type-ahead, and the arithmetic of the rows that are visible for a scroll.
 *
 * <p>The scroll is the distance, in pixels, between the top of the first row and the top of the
 * view (0 at the top, growing while the list goes up).</p>
 */
public final class SelectListModel {
	private final List<String> items = new ArrayList<>();
	private final TypeAhead typeAhead = new TypeAhead();
	private int current = -1;
	private int highlighted = -1;

	// ========================================================================
	// Items
	// ========================================================================

	/**
	 * Replace the items. The current value and the highlight go back to a valid row (or none).
	 * @param items the items, null for none
	 */
	public void setItems(final List<String> items) {
		this.items.clear();
		if (items != null) {
			this.items.addAll(items);
		}
		this.current = clamp(this.current);
		this.highlighted = clamp(this.highlighted);
		this.typeAhead.reset();
	}

	public int size() {
		return this.items.size();
	}

	public String get(final int index) {
		return this.items.get(index);
	}

	public List<String> getItems() {
		return List.copyOf(this.items);
	}

	private int clamp(final int index) {
		return Math.max(-1, Math.min(index, this.items.size() - 1));
	}

	// ========================================================================
	// Current value and highlight
	// ========================================================================

	/**
	 * @return the row of the current value (the check mark), -1 for none
	 */
	public int getCurrent() {
		return this.current;
	}

	public void setCurrent(final int index) {
		this.current = clamp(index);
	}

	/**
	 * @return the highlighted row, -1 for none
	 */
	public int getHighlighted() {
		return this.highlighted;
	}

	/**
	 * Highlight a row.
	 * @param index the row, -1 for none; out of the list, it is brought back into it
	 * @return true when the highlight changed
	 */
	public boolean setHighlighted(final int index) {
		final int value = clamp(index);
		if (value == this.highlighted) {
			return false;
		}
		this.highlighted = value;
		return true;
	}

	// ========================================================================
	// Keyboard
	// ========================================================================

	/**
	 * Move the highlight by some rows, stopping at the first and the last (no wrap). With no
	 * highlight, down goes to the first row and up to the last.
	 * @param delta rows to go down (negative to go up)
	 * @return true when the highlight changed
	 */
	public boolean moveHighlight(final int delta) {
		if (this.items.isEmpty()) {
			return false;
		}
		if (this.highlighted < 0) {
			return setHighlighted(delta >= 0 ? 0 : this.items.size() - 1);
		}
		return setHighlighted(Math.max(0, this.highlighted + delta));
	}

	/**
	 * @return true when the highlight changed
	 */
	public boolean highlightFirst() {
		return !this.items.isEmpty() && setHighlighted(0);
	}

	/**
	 * @return true when the highlight changed
	 */
	public boolean highlightLast() {
		return !this.items.isEmpty() && setHighlighted(this.items.size() - 1);
	}

	/**
	 * Type-ahead: jump to the next row whose text starts with the letters typed (they make a word
	 * while they come less than a second apart; the same letter again goes to the next row of that
	 * letter).
	 * @param typed    the letter
	 * @param nowNanos the time ({@link System#nanoTime()})
	 * @return the row reached, -1 when none starts so (the highlight stays)
	 */
	public int type(final char typed, final long nowNanos) {
		final TypeAhead.Query query = this.typeAhead.type(typed, nowNanos);
		final int from = query.next() ? this.highlighted + 1 : Math.max(0, this.highlighted);
		final int found = find(query.prefix(), from);
		if (found >= 0) {
			this.highlighted = found;
		}
		return found;
	}

	/**
	 * The first row, from a row on and round the end, whose text starts with a prefix.
	 * @param prefix the start of the text (no case)
	 * @param from   the row to start from
	 * @return the row, -1 when none
	 */
	public int find(final String prefix, final int from) {
		return find(this.items, prefix, from);
	}

	/**
	 * The first item, from a row on and round the end, whose text starts with a prefix.
	 * @param items  the items
	 * @param prefix the start of the text (no case)
	 * @param from   the row to start from
	 * @return the row, -1 when none
	 */
	public static int find(final List<String> items, final String prefix, final int from) {
		final int count = items.size();
		if (count == 0 || prefix == null || prefix.isEmpty()) {
			return -1;
		}
		final String lower = prefix.toLowerCase(Locale.ROOT);
		final int start = Math.floorMod(from, count);
		for (int iii = 0; iii < count; iii++) {
			final int index = (start + iii) % count;
			if (items.get(index).toLowerCase(Locale.ROOT).startsWith(lower)) {
				return index;
			}
		}
		return -1;
	}

	// ========================================================================
	// Rows visible
	// ========================================================================

	/**
	 * @param count   the number of items
	 * @param maxRows the rows the list shows before it scrolls
	 * @return the rows the list shows
	 */
	public static int shownRows(final int count, final int maxRows) {
		return Math.max(0, Math.min(count, maxRows));
	}

	/**
	 * @param scroll    the scroll
	 * @param rowHeight the height of a row
	 * @return the first row that shows, even in part
	 */
	public static int firstVisible(final float scroll, final float rowHeight) {
		return Math.max(0, (int) Math.floor(scroll / rowHeight));
	}

	/**
	 * @param scroll     the scroll
	 * @param viewHeight the height of the view
	 * @param rowHeight  the height of a row
	 * @param count      the number of items
	 * @return the last row that shows, even in part; -1 when there is none
	 */
	public static int lastVisible(final float scroll, final float viewHeight, final float rowHeight, final int count) {
		if (viewHeight <= 0) {
			return -1;
		}
		// (the bottom edge itself belongs to the row below)
		final int last = (int) Math.ceil((scroll + viewHeight) / rowHeight) - 1;
		return Math.min(count - 1, last);
	}

	/**
	 * @param fromTop   the distance from the top of the first row (the scroll added to the distance
	 *                  from the top of the view)
	 * @param rowHeight the height of a row
	 * @param count     the number of items
	 * @return the row there, -1 for none
	 */
	public static int rowAt(final float fromTop, final float rowHeight, final int count) {
		if (fromTop < 0) {
			return -1;
		}
		final int index = (int) (fromTop / rowHeight);
		return index < count ? index : -1;
	}

	/**
	 * @param scroll     the scroll now
	 * @param viewHeight the height of the view
	 * @param contentHeight the height of all the rows
	 * @return the scroll, brought back between the top and the bottom of the list
	 */
	public static float clampScroll(final float scroll, final float viewHeight, final float contentHeight) {
		return Math.max(0.0f, Math.min(scroll, contentHeight - viewHeight));
	}

	/**
	 * The scroll that shows a row the least moved.
	 * @param index         the row
	 * @param scroll        the scroll now
	 * @param viewHeight    the height of the view
	 * @param rowHeight     the height of a row
	 * @param contentHeight the height of all the rows
	 * @return the scroll
	 */
	public static float scrollToShow(final int index, final float scroll, final float viewHeight, final float rowHeight,
			final float contentHeight) {
		if (index < 0) {
			return scroll;
		}
		final float top = index * rowHeight;
		final float bottom = top + rowHeight;
		float value = scroll;
		if (top < value) {
			value = top;
		} else if (bottom > value + viewHeight) {
			value = bottom - viewHeight;
		}
		return clampScroll(value, viewHeight, contentHeight);
	}

	/**
	 * The scroll that puts a row in the middle of the view (as far as the list allows it).
	 * @param index         the row
	 * @param viewHeight    the height of the view
	 * @param rowHeight     the height of a row
	 * @param contentHeight the height of all the rows
	 * @return the scroll
	 */
	public static float scrollToCenter(final int index, final float viewHeight, final float rowHeight,
			final float contentHeight) {
		if (index < 0) {
			return 0.0f;
		}
		return clampScroll(index * rowHeight + (rowHeight - viewHeight) * 0.5f, viewHeight, contentHeight);
	}
}
