/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta;

import java.util.List;
import java.util.function.IntConsumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingIcons;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.IconAtlas;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.ScrollableWidget;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The list of a {@link SelectPopup}: one row per item, drawn by the list itself (no widget per
 * row) and only the rows on screen, so a list of thousands of items costs the rows shown. The
 * rows are rebuilt when something changes (a scroll, the highlight, a new item), never per frame.
 *
 * <p>The row of the current value has a check mark and the {@code selected} look; the highlighted
 * row (the mouse moves it, so do the keys) the {@code hover} look. Keyboard: Up/Down, Home/End and
 * Page up/down move the highlight, Enter or Space choose it, Escape cancels, letters jump to the
 * next item that starts with them (type-ahead).</p>
 *
 * <p>Theme style {@code SelectList}: {@code text}, {@code hover}, {@code selected} (the row of the
 * current value), {@code selected-text}, {@code check} (the check mark), {@code row-height} (32),
 * {@code max-rows} (the rows shown before it scrolls), {@code border-radius} (of the rows),
 * {@code font-size} (0 for the system's), and the {@code track} / {@code thumb} of its scrollbar.</p>
 */
public final class SelectList extends ScrollableWidget {
	private static final int ICON_SIZE = 16;
	private static final List<String> ICONS = List.of("check");
	private static final float PAD_X = 10.0f;
	private static final float ICON_GAP = 8.0f;
	private static final String ELLIPSIS = "…";
	private static final String WORKING_TEXT = "Ay";

	/** The user chose a row (click, Enter): its index. */
	public static final WidgetEvent<Integer> CHOOSE = WidgetEvent.of(SelectList.class, "CHOOSE");
	/** The user pressed Escape. */
	public static final WidgetEvent<Void> CANCEL = WidgetEvent.of(SelectList.class, "CANCEL");

	private final SelectListModel model = new SelectListModel();
	private final CompositingGC base = new CompositingGC();
	private final CompositingIcons icons = new CompositingIcons();
	private final CompositingText text = new CompositingText();
	private float rowHeight = 32.0f;
	private int maxRows = 8;
	private float widestText = -1.0f;
	/** The scale the widest text was measured at (a font is made again at each scale). */
	private float widestTextScale = -1.0f;
	/** Scroll to the current value as soon as the list has its size. */
	private boolean revealPending = false;
	/** Where the mouse was last: a scroll under a still mouse is not a move. */
	private Vector2f lastMouse = null;

	public SelectList() {
		setFocusable(true);
		setLimitScrolling(new Vector2f(1.0f, 1.0f));
		setScrollingSize(this.rowHeight * 2);
	}

	// ========================================================================
	// Content
	// ========================================================================

	/**
	 * @return the model: items, current value, highlight, keyboard moves
	 */
	public SelectListModel getModel() {
		return this.model;
	}

	/**
	 * Set the items and the current value; the list scrolls to the current value (and highlights
	 * it) when it is laid out.
	 * @param items   the items
	 * @param current the row with the check mark, -1 for none
	 */
	public void setContent(final List<String> items, final int current) {
		this.model.setItems(items);
		this.model.setCurrent(current);
		this.model.setHighlighted(this.model.getCurrent());
		this.widestText = -1.0f;
		this.revealPending = true;
		this.scrollOrigin = Vector2f.ZERO;
		requestRedraw();
		requestLayout();
	}

	/**
	 * @return the height of a row, from the theme, in pixels of the screen (like {@link #getSize()})
	 */
	public float getRowHeight() {
		readStyle();
		return this.rowHeight;
	}

	/**
	 * @return the number of rows the list shows before it scrolls, from the theme
	 */
	public int getMaxRows() {
		readStyle();
		return this.maxRows;
	}

	/**
	 * @return the first and the last row that show now (the last is -1 when none), for tests and layout
	 */
	public int[] getVisibleRows() {
		return new int[] { SelectListModel.firstVisible(this.scrollOrigin.y(), this.rowHeight),
				SelectListModel.lastVisible(this.scrollOrigin.y(), this.size.y(), this.rowHeight, this.model.size()) };
	}

	/**
	 * @return how far the list is scrolled, in pixels
	 */
	public float getScroll() {
		return this.scrollOrigin.y();
	}

	private void readStyle() {
		final Style style = getStyle();
		final int state = getStyleState();
		final float rowLogical = style.number("row-height", state, 32.0f);
		this.rowHeight = Math.max(1.0f, px(rowLogical));
		// a turn of the wheel scrolls two rows (in logical pixels: the scrolling scales them)
		setScrollingSize(Math.max(1.0f, rowLogical) * 2);
		this.maxRows = Math.max(1, Math.round(style.number("max-rows", state, 8.0f)));
		this.text.setFontSize(Math.max(0, Math.round(style.number("font-size", state, 0.0f))));
	}

	/** The check mark's size in pixels of the screen (whole pixels: it is an atlas of that size). */
	private static float iconSize() {
		return Math.round(px(ICON_SIZE));
	}

	private float contentHeight() {
		return this.model.size() * this.rowHeight;
	}

	private float widestText() {
		if (this.widestText < 0.0f || this.widestTextScale != px(1.0f)) {
			this.widestTextScale = px(1.0f);
			float widest = 0.0f;
			for (int iii = 0; iii < this.model.size(); iii++) {
				widest = Math.max(widest, this.text.calculateSize(this.model.get(iii)).x());
			}
			this.widestText = widest;
		}
		return this.widestText;
	}

	private void clampScroll() {
		this.scrollOrigin = new Vector2f(0.0f,
				SelectListModel.clampScroll(this.scrollOrigin.y(), this.size.y(), contentHeight()));
	}

	private void ensureVisible(final int index) {
		this.scrollOrigin = new Vector2f(0.0f, SelectListModel.scrollToShow(index, this.scrollOrigin.y(),
				this.size.y(), this.rowHeight, contentHeight()));
	}

	// ========================================================================
	// Layout
	// ========================================================================

	@Override
	protected void measure() {
		readStyle();
		final int rows = SelectListModel.shownRows(this.model.size(), this.maxRows);
		final float width = widestText() + 2 * px(PAD_X) + px(ICON_GAP) + iconSize()
				+ (this.model.size() > rows ? px(SCROLLBAR_WIDTH) : 0.0f);
		this.minSize = new Vector2f(width, rows * this.rowHeight);
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		readStyle();
		if (this.revealPending && this.size.y() > 0) {
			this.revealPending = false;
			this.scrollOrigin = new Vector2f(0.0f, SelectListModel.scrollToCenter(this.model.getCurrent(),
					this.size.y(), this.rowHeight, contentHeight()));
		}
		clampScroll();
		requestRedraw();
	}

	@Override
	protected void onThemeChange() {
		this.widestText = -1.0f;
	}

	// ========================================================================
	// Events
	// ========================================================================

	/** The row {@code row} (an {@code Integer} index) is scrolled into view, and the point where a click chooses it. */
	@Override
	protected Vector2f rowClickPoint(final Object row) {
		if (!(row instanceof final Integer index) || index < 0 || index >= this.model.size()) {
			return null;
		}
		ensureVisible(index);
		final float relativeY = this.size.y() + this.scrollOrigin.y() - (index + 0.5f) * this.rowHeight;
		return new Vector2f(this.origin.x() + this.size.x() * 0.5f, this.origin.y() + relativeY);
	}

	private void highlight(final int row) {
		if (this.model.setHighlighted(row)) {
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
			return false;
		}
		final int row = SelectListModel.rowAt(this.size.y() - rel.y() + this.scrollOrigin.y(), this.rowHeight,
				this.model.size());
		if (event.inputId() == 0) {
			if (row >= 0 && !event.pos().equals(this.lastMouse)) {
				highlight(row);
			}
			this.lastMouse = event.pos();
			return false;
		}
		if (event.inputId() != 1) {
			return false;
		}
		if (event.status() == KeyStatus.down) {
			// (the popup holds the focus: no requestFocus here)
			if (row >= 0) {
				highlight(row);
			}
			return true;
		}
		if (event.status() == KeyStatus.pressSingle) {
			if (row >= 0) {
				emit(CHOOSE, row);
			}
			return true;
		}
		return event.status() == KeyStatus.up;
	}

	/**
	 * Take a key as the list does: the keyboard moves, Enter, Space, Escape, type-ahead.
	 * @param event the key
	 * @return true when the list used it
	 */
	boolean onKey(final EventEntry event) {
		return onEventEntry(event);
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		final int page = Math.max(1, Math.round(this.size.y() / this.rowHeight) - 1);
		final boolean moved;
		switch (event.type()) {
			case UP:
				moved = this.model.moveHighlight(-1);
				break;
			case DOWN:
				moved = this.model.moveHighlight(1);
				break;
			case PAGE_UP:
				moved = this.model.moveHighlight(-page);
				break;
			case PAGE_DOWN:
				moved = this.model.moveHighlight(page);
				break;
			case START:
				moved = this.model.highlightFirst();
				break;
			case END:
				moved = this.model.highlightLast();
				break;
			case CHARACTER:
				return onCharacter(event);
			default:
				return false;
		}
		if (moved) {
			ensureVisible(this.model.getHighlighted());
			requestRedraw();
		}
		return true;
	}

	private boolean onCharacter(final EventEntry event) {
		if (event.getChar() == null) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		final boolean ctrl = special != null && special.getCtrl();
		final boolean alt = special != null && special.getAlt();
		final char value = event.getChar();
		if (value == 0x1B) {
			emit(CANCEL);
			return true;
		}
		if (value == '\n' || value == '\r') {
			choose();
			return true;
		}
		if (ctrl || alt || Character.isISOControl(value) || !Character.isDefined(value)) {
			return false;
		}
		if (value == ' ' && this.model.getHighlighted() >= 0) {
			choose();
			return true;
		}
		if (this.model.type(value, System.nanoTime()) >= 0) {
			ensureVisible(this.model.getHighlighted());
			requestRedraw();
		}
		return true;
	}

	/** Choose the highlighted row, as Enter does (nothing when no row is highlighted). */
	void chooseHighlighted() {
		choose();
	}

	private void choose() {
		if (this.model.getHighlighted() >= 0) {
			emit(CHOOSE, this.model.getHighlighted());
		}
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
		this.icons.setAtlas(IconAtlas.get((int) iconSize(), ICONS));
		this.base.clear();
		this.icons.clear();
		this.text.clear();
		clampScroll();
		this.maxSize = new Vector2f(this.size.x(), contentHeight());
		if (this.model.size() > 0) {
			drawRows(style, state);
		}
		// scrollbar
		super.onRegenerateDisplay();
		this.base.flush();
		this.icons.flush();
		this.text.flush();
	}

	private void drawRows(final Style style, final int state) {
		final float scroll = this.scrollOrigin.y();
		final int first = SelectListModel.firstVisible(scroll, this.rowHeight);
		final int last = SelectListModel.lastVisible(scroll, this.size.y(), this.rowHeight, this.model.size());
		final Color textColor = style.color("text", state, Color.BLACK);
		final Color hover = style.color("hover", state, Color.NONE);
		final Color selected = style.color("selected", state, Color.NONE);
		final Color selectedText = style.color("selected-text", state, textColor);
		final Color check = style.color("check", state, selectedText);
		final float radius = px(style.number("border-radius", state, 4.0f));
		final float padX = px(PAD_X);
		final float icon = iconSize();
		final float textHeight = this.text.calculateSize(WORKING_TEXT).y();
		final boolean scrollable = contentHeight() > this.size.y();
		final float right = this.size.x() - (scrollable ? px(SCROLLBAR_WIDTH) : 0.0f);
		final float textRoom = right - 2 * padX - px(ICON_GAP) - icon;
		for (int index = first; index <= last; index++) {
			final float bottom = Math.round(this.size.y() + scroll - (index + 1) * this.rowHeight);
			final boolean isCurrent = index == this.model.getCurrent();
			if (isCurrent || index == this.model.getHighlighted()) {
				this.base.setColor(isCurrent ? selected : hover);
				this.base.setPos(new Vector2f(0.0f, bottom));
				this.base.rectangleRadius(new Vector2f(right, bottom + this.rowHeight), radius);
			}
			this.text.setColor(isCurrent ? selectedText : textColor);
			this.text.setPos(new Vector2f(padX, bottom + Math.round((this.rowHeight - textHeight) * 0.5f)));
			this.text.print(fit(this.model.get(index), textRoom));
			if (isCurrent) {
				this.icons.print("check", new Vector2f(right - padX - icon,
						bottom + Math.round((this.rowHeight - icon) * 0.5f)), check);
			}
		}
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
		this.icons.draw();
		this.text.draw();
		super.onDraw();
	}

	/**
	 * Add a listener of {@link #CHOOSE}, called for each choice of the user, with the index of the row. It lives as
	 * long as the widget, with nothing to keep; {@code subscribe(CHOOSE, listener)} returns a subscription that removes
	 * it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public SelectList onChoose(final IntConsumer listener) {
		subscribe(CHOOSE, listener == null ? null : (final Integer index) -> listener.accept(index));
		return this;
	}

	/**
	 * Add a listener of {@link #CANCEL}, called for each Escape. It lives as long as the widget, with nothing
	 * to keep; {@code subscribe(CANCEL, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public SelectList onCancel(final Runnable listener) {
		subscribe(CANCEL, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public SelectList onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public SelectList onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public SelectList id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public SelectList tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public SelectList tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public SelectList shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public SelectList visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public SelectList grow() {
		super.grow();
		return this;
	}

	@Override
	public SelectList grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public SelectList stretch() {
		super.stretch();
		return this;
	}

	@Override
	public SelectList stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public SelectList align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public SelectList minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public SelectList minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public SelectList minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public SelectList maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public SelectList maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public SelectList maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public SelectList width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public SelectList height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public SelectList widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public SelectList heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public SelectList clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public SelectList clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public SelectList focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public SelectList tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public SelectList style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public SelectList disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public SelectList cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
