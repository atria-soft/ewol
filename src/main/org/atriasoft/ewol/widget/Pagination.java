package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The pages of a list or a table: previous and next, the numbers of the pages with ellipses where the line would be too
 * long ({@code 1 ... 4 5 6 ... 20}), and optionally the first and the last page and a choice of the size of a page.
 *
 * <pre>{@code
 * final Pagination pages = Pagination.create()
 *         .pageCount(20)
 *         .siblingCount(1)
 *         .onPageChange(page -> showPage(page));
 * pages.setPage(5);                   // from the code: no PAGE_CHANGE
 * }</pre>
 *
 * <p>The pages are numbered from 1, as the user reads them: {@code setPage(1)} is the first page and
 * {@code setPage(getPageCount())} the last one. {@link #siblingCount(int)} is the number of pages shown on each side
 * of the current one (1 by default); the first and the last page always show, and a gap of a single page shows that
 * page rather than an ellipsis. {@link #pageItems(int, int, int)} gives the line.</p>
 *
 * <p>{@link #compact(boolean)} shows "Page 3 of 20" between the buttons of the previous and the next page, for a
 * narrow place. {@link #showFirstLast(boolean)} adds the buttons of the first and the last page.
 * {@link #pageSizes(List)} adds a choice of the number of items of a page; {@link #setPageSize(int)} chooses one from
 * the code.</p>
 *
 * <p>Keyboard: the buttons are tab stops. When one has the focus, Left and Right go to the previous and the next page
 * and Home and End to the first and the last one; Enter and Space press a button.</p>
 *
 * <p>Events (the user's action only, a setter never emits): {@link #PAGE_CHANGE} ({@link #onPageChange}), the page
 * shown, and {@link #PAGE_SIZE} ({@link #onPageSize}), the size chosen. Its look: the styles {@code Pagination} (the
 * line), {@code Pagination.page} (a button: its "checked" state is the current page), {@code Pagination.ellipsis}
 * and {@code Pagination.summary} (the texts).</p>
 */
public final class Pagination extends CompoundWidget {
	/** The user went to another page (a click, a key; never a setter): its number, from 1. */
	public static final WidgetEvent<Integer> PAGE_CHANGE = WidgetEvent.of(Pagination.class, "PAGE_CHANGE");
	/** The user chose another size of page (never a setter): the number of items. */
	public static final WidgetEvent<Integer> PAGE_SIZE = WidgetEvent.of(Pagination.class, "PAGE_SIZE");
	/** The style of a button of the line (a button style: its "checked" state is the current page). */
	public static final String PAGE_STYLE = "Pagination.page";
	/** The style of an ellipsis. */
	public static final String ELLIPSIS_STYLE = "Pagination.ellipsis";
	/** The style of the text of the compact form. */
	public static final String SUMMARY_STYLE = "Pagination.summary";
	/** The value of {@link #pageItems(int, int, int)} where an ellipsis goes. */
	public static final int ELLIPSIS = 0;
	private static final float DEFAULT_GAP = 4.0f;

	/** The buttons that take the focus, and the key of each one: "first", "previous", "page:7", "next", "last". */
	private final List<Button> controls = new ArrayList<>();
	private final List<String> keys = new ArrayList<>();
	private final Row line = Row.create();
	private final Box holder = new Box(Row.create());
	private final Select<String> sizeSelect = Select.create(List.<String>of());
	private final List<Integer> pageSizeList = new ArrayList<>();
	private int page = 1;
	private int pageCount = 1;
	private int siblings = 1;
	private int pageSize = 0;
	private boolean showFirstLast = false;
	private boolean compact = false;

	/**
	 * A pagination of one page: give it its pages with {@link #setPageCount(int)}.
	 */
	public Pagination() {
		this.sizeSelect.setVisible(false);
		this.sizeSelect.onIndexChange(index -> sizeChosen(index));
		this.line.add(this.holder, this.sizeSelect);
		setPart(this.line);
		rebuild(null);
	}

	/**
	 * Create a pagination of one page.
	 * @return a new Pagination
	 */
	public static Pagination create() {
		return new Pagination();
	}

	// ========================================================================
	// The pages of the line
	// ========================================================================

	/**
	 * The line of a pagination: the page numbers to show, with {@link #ELLIPSIS} where an ellipsis goes. The first and
	 * the last page always show, then {@code siblings} pages on each side of the current one; a gap of one page shows
	 * that page, a longer gap is an ellipsis. The line keeps the same length while the current page moves, up to
	 * {@code 2 * siblings + 5} entries.
	 * @param page the current page, from 1
	 * @param pageCount the number of pages
	 * @param siblings the pages shown on each side of the current one
	 * @return the page numbers and the ellipses, from the first page to the last
	 */
	public static List<Integer> pageItems(final int page, final int pageCount, final int siblings) {
		final List<Integer> items = new ArrayList<>();
		if (pageCount <= 0) {
			return items;
		}
		final int side = Math.max(0, siblings);
		final int current = Math.max(1, Math.min(page, pageCount));
		items.add(1);
		if (pageCount == 1) {
			return items;
		}
		final int start = Math.max(Math.min(current - side, pageCount - side * 2 - 2), 3);
		final int end = Math.min(Math.max(current + side, side * 2 + 3), pageCount - 2);
		if (start > 3) {
			items.add(ELLIPSIS);
		} else if (2 < pageCount - 1) {
			items.add(2);
		}
		for (int iii = start; iii <= end; iii++) {
			items.add(iii);
		}
		if (end < pageCount - 2) {
			items.add(ELLIPSIS);
		} else if (pageCount - 1 > 1) {
			items.add(pageCount - 1);
		}
		items.add(pageCount);
		return items;
	}

	// ========================================================================
	// State
	// ========================================================================

	/** @return the current page, from 1 */
	public int getPage() {
		return this.page;
	}

	/**
	 * Show a page, from the code: no event. A page out of the range is brought back to it.
	 * @param newPage the page, from 1 to {@link #getPageCount()}
	 */
	public void setPage(final int newPage) {
		final int clamped = Math.max(1, Math.min(newPage, Math.max(1, this.pageCount)));
		if (clamped == this.page) {
			return;
		}
		this.page = clamped;
		rebuild(null);
	}

	/** @return the number of pages */
	public int getPageCount() {
		return this.pageCount;
	}

	/**
	 * Give the number of pages, from the code: no event. The current page stays, or goes to the last page when it
	 * is past it.
	 * @param count the number of pages (0 for none)
	 */
	public void setPageCount(final int count) {
		final int newCount = Math.max(0, count);
		if (newCount == this.pageCount) {
			return;
		}
		this.pageCount = newCount;
		this.page = Math.max(1, Math.min(this.page, Math.max(1, newCount)));
		rebuild(null);
	}

	/** @return the number of pages shown on each side of the current one */
	public int getSiblingCount() {
		return this.siblings;
	}

	/**
	 * Give the number of pages shown on each side of the current one.
	 * @param count the number of pages, 0 or more (1 by default)
	 */
	public void setSiblingCount(final int count) {
		final int newCount = Math.max(0, count);
		if (newCount == this.siblings) {
			return;
		}
		this.siblings = newCount;
		rebuild(null);
	}

	/** @return true when the buttons of the first and the last page show */
	public boolean isShowFirstLast() {
		return this.showFirstLast;
	}

	/**
	 * Show the buttons of the first and of the last page.
	 * @param show true to show them
	 */
	public void setShowFirstLast(final boolean show) {
		if (show == this.showFirstLast) {
			return;
		}
		this.showFirstLast = show;
		rebuild(null);
	}

	/** @return true for the compact form, "Page 3 of 20" */
	public boolean isCompact() {
		return this.compact;
	}

	/**
	 * Show "Page 3 of 20" between the buttons of the previous and of the next page, in place of the page numbers.
	 * @param compact true for the compact form
	 */
	public void setCompact(final boolean compact) {
		if (compact == this.compact) {
			return;
		}
		this.compact = compact;
		rebuild(null);
	}

	/**
	 * Offer a choice of the size of a page (the number of items), next to the pages. An empty list takes it away.
	 * @param sizes the sizes, as 10, 25, 50
	 */
	public void setPageSizes(final List<Integer> sizes) {
		this.pageSizeList.clear();
		if (sizes != null) {
			this.pageSizeList.addAll(sizes);
		}
		if (this.pageSizeList.isEmpty()) {
			// no choice offered: no size either
			this.pageSize = 0;
		} else if (!this.pageSizeList.contains(this.pageSize)) {
			this.pageSize = this.pageSizeList.get(0);
		}
		showSizes();
	}

	/** The choice of the size of a page, written again from the sizes and the language now active. */
	private void showSizes() {
		final List<String> labels = new ArrayList<>();
		for (final Integer size : this.pageSizeList) {
			labels.add(ETranslate.tr("ewol.pagination.size-item", size));
		}
		this.sizeSelect.setItems(labels);
		this.sizeSelect.setVisible(!labels.isEmpty());
		this.sizeSelect.setSelectedIndex(this.pageSizeList.isEmpty() ? -1 : this.pageSizeList.indexOf(this.pageSize));
		requestLayout();
	}

	/** A new theme (the gap) or a new language (the texts of the line and of the sizes): the line is built again. */
	@Override
	protected void onThemeOrTextsChange() {
		showSizes();
		rebuild(null);
	}

	/** @return the size of a page chosen, 0 when no choice is offered */
	public int getPageSize() {
		return this.pageSize;
	}

	/**
	 * Choose a size of page, from the code: no event. The size must be one of {@link #setPageSizes(List)}.
	 * @param size the number of items
	 */
	public void setPageSize(final int size) {
		final int index = this.pageSizeList.indexOf(size);
		if (index < 0) {
			throw new IllegalArgumentException("Pagination.setPageSize(" + size + "): the sizes offered are " + this.pageSizeList);
		}
		this.pageSize = size;
		this.sizeSelect.setSelectedIndex(index);
	}

	/**
	 * Give the number of pages.
	 * @param count the number of pages
	 * @return this pagination for chaining
	 */
	public Pagination pageCount(final int count) {
		setPageCount(count);
		return this;
	}

	/**
	 * Show a page, from the code: no event.
	 * @param newPage the page, from 1
	 * @return this pagination for chaining
	 */
	public Pagination page(final int newPage) {
		setPage(newPage);
		return this;
	}

	/**
	 * Give the number of pages shown on each side of the current one.
	 * @param count the number of pages
	 * @return this pagination for chaining
	 */
	public Pagination siblingCount(final int count) {
		setSiblingCount(count);
		return this;
	}

	/**
	 * Show the buttons of the first and of the last page.
	 * @param show true to show them
	 * @return this pagination for chaining
	 */
	public Pagination showFirstLast(final boolean show) {
		setShowFirstLast(show);
		return this;
	}

	/**
	 * Show "Page 3 of 20" in place of the page numbers.
	 * @param compact true for the compact form
	 * @return this pagination for chaining
	 */
	public Pagination compact(final boolean compact) {
		setCompact(compact);
		return this;
	}

	/**
	 * Offer a choice of the size of a page.
	 * @param sizes the sizes, as 10, 25, 50
	 * @return this pagination for chaining
	 */
	public Pagination pageSizes(final List<Integer> sizes) {
		setPageSizes(sizes);
		return this;
	}

	// ========================================================================
	// The line
	// ========================================================================

	private Button control(final Widget content, final String key, final String tooltip, final boolean enabled, final Runnable action) {
		final Button button = new Button();
		button.setStyleName(PAGE_STYLE);
		button.setContent(content);
		if (tooltip != null) {
			button.setTooltip(tooltip);
		}
		button.setDisabled(!enabled);
		button.onClick(action);
		this.controls.add(button);
		this.keys.add(key);
		return button;
	}

	private Button navigation(final String iconName, final String key, final String tooltip, final boolean enabled, final int target) {
		return control(Icon.create(iconName).secondaryTint(Color.NONE), key, tooltip, enabled, () -> goTo(target, key));
	}

	private String focusedKey() {
		if (isDisposed()) {
			return null;
		}
		final int index = this.controls.indexOf(getWidgetManager().focusGet());
		return index < 0 ? null : this.keys.get(index);
	}

	/**
	 * Build the line again from the state. A control that had the focus gets it back: the one of the key asked, else
	 * the one it had, else the current page.
	 * @param wanted the key of the control to focus, null to keep the one that had the focus
	 */
	private void rebuild(final String wanted) {
		final String had = focusedKey();
		this.controls.clear();
		this.keys.clear();
		final Row row = Row.create().gap(getStyle().number("gap", StyleState.NORMAL, DEFAULT_GAP));
		final boolean hasPages = this.pageCount > 0;
		final boolean canBack = hasPages && this.page > 1;
		final boolean canForward = hasPages && this.page < this.pageCount;
		if (this.showFirstLast && !this.compact) {
			row.add(navigation("chevron-double-left", "first", "_T{ewol.pagination.first}", canBack, 1));
		}
		row.add(navigation("chevron-left", "previous", "_T{ewol.pagination.previous}", canBack, this.page - 1));
		if (this.compact) {
			// no page, no "Page 1 of 0": the summary shows only when there is something to count
			if (hasPages) {
				final Label summary = Label.create(ETranslate.tr("ewol.pagination.summary", this.page, this.pageCount));
				summary.setStyleName(SUMMARY_STYLE);
				row.add(summary);
			}
		} else {
			for (final int item : pageItems(this.page, this.pageCount, this.siblings)) {
				if (item == ELLIPSIS) {
					final Label ellipsis = Label.create("…");
					ellipsis.setStyleName(ELLIPSIS_STYLE);
					row.add(ellipsis);
					continue;
				}
				final Button button = control(Label.create(String.valueOf(item)), "page:" + item,
						ETranslate.tr("ewol.pagination.page", item), true, () -> goTo(item, "page:" + item));
				button.setChecked(item == this.page);
				row.add(button);
			}
		}
		row.add(navigation("chevron-right", "next", "_T{ewol.pagination.next}", canForward, this.page + 1));
		if (this.showFirstLast && !this.compact) {
			row.add(navigation("chevron-double-right", "last", "_T{ewol.pagination.last}", canForward, this.pageCount));
		}
		this.holder.setContent(row);
		requestLayout();
		final String key = wanted != null ? wanted : had;
		if (key != null) {
			restoreFocus(key);
		}
	}

	private void restoreFocus(final String key) {
		int index = this.keys.indexOf(key);
		if (index < 0 || this.controls.get(index).isDisabled()) {
			index = this.keys.indexOf("page:" + this.page);
		}
		if (index < 0 || this.controls.get(index).isDisabled()) {
			index = 0;
			while (index < this.controls.size() && this.controls.get(index).isDisabled()) {
				index++;
			}
		}
		if (index < this.controls.size()) {
			this.controls.get(index).requestFocus(FocusCause.KEYBOARD);
		}
	}

	// ========================================================================
	// The user
	// ========================================================================

	/** The user goes to a page: the event is emitted when it is another one. */
	private void goTo(final int target, final String key) {
		final int clamped = Math.max(1, Math.min(target, Math.max(1, this.pageCount)));
		if (clamped == this.page || this.pageCount <= 0) {
			return;
		}
		this.page = clamped;
		rebuild(key);
		emit(PAGE_CHANGE, clamped);
	}

	private void sizeChosen(final int index) {
		if (index < 0 || index >= this.pageSizeList.size() || this.pageSizeList.get(index) == this.pageSize) {
			return;
		}
		this.pageSize = this.pageSizeList.get(index);
		emit(PAGE_SIZE, this.pageSize);
	}

	/**
	 * Left and Right go to the previous and the next page, Home and End to the first and the last, when a button of the
	 * line has the focus; Space presses the button (Enter does it by itself).
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return super.onEventEntry(event);
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return super.onEventEntry(event);
		}
		final int index = this.controls.indexOf(getWidgetManager().focusGet());
		if (index < 0) {
			return super.onEventEntry(event);
		}
		if (event.type() == KeyKeyboard.CHARACTER && event.getChar() != null && event.getChar() == ' ') {
			if (!event.repeat() && !this.controls.get(index).isDisabled()) {
				this.controls.get(index).activate();
			}
			return true;
		}
		final int target = switch (event.type()) {
			case LEFT -> this.page - 1;
			case RIGHT -> this.page + 1;
			case START -> 1;
			case END -> this.pageCount;
			default -> Integer.MIN_VALUE;
		};
		if (target == Integer.MIN_VALUE) {
			return super.onEventEntry(event);
		}
		goTo(target, this.compact ? this.keys.get(index) : "page:" + Math.max(1, Math.min(target, this.pageCount)));
		return true;
	}

	// ========================================================================
	// Events
	// ========================================================================

	/**
	 * Add a listener of {@link #PAGE_CHANGE}, called when the user goes to another page, with its number (from 1).
	 * @param listener the listener (not null)
	 * @return this pagination for chaining
	 */
	public Pagination onPageChange(final IntConsumer listener) {
		subscribe(PAGE_CHANGE, listener == null ? null : (final Integer value) -> listener.accept(value));
		return this;
	}

	/**
	 * Add a listener of {@link #PAGE_SIZE}, called when the user chooses another size of page, with its size.
	 * @param listener the listener (not null)
	 * @return this pagination for chaining
	 */
	public Pagination onPageSize(final IntConsumer listener) {
		subscribe(PAGE_SIZE, listener == null ? null : (final Integer value) -> listener.accept(value));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Pagination onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Pagination onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Pagination id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Pagination tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Pagination tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Pagination shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Pagination visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Pagination grow() {
		super.grow();
		return this;
	}

	@Override
	public Pagination grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Pagination stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Pagination stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Pagination align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Pagination minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Pagination minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Pagination minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Pagination maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Pagination maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Pagination maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Pagination width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Pagination height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Pagination widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Pagination heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Pagination clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Pagination clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Pagination focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Pagination tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Pagination style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Pagination disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Pagination cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
