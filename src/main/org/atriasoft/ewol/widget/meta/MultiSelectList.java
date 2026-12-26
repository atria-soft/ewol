/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta;

import java.util.ArrayList;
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
 * The list of a {@link MultiSelectPopup}: one row per option or per title of a group, drawn by the list itself
 * (no widget per row, only the rows on screen).
 *
 * <p>A chosen option has a check mark and the {@code selected-text} color; the highlighted row (the keys move
 * it, a click too) the {@code hover} look, a row only under the mouse the lighter {@code pointer-hover} look; the part of a label that the search matched has the {@code match}
 * color behind it. A disabled option and the title of a group are passed over by the keys and do nothing when
 * clicked. A click, Enter or Space on an option emits {@link #TOGGLE}: the list stays as it is until its owner gives
 * it the new rows.</p>
 *
 * <p>Theme style {@code MultiSelectList} (it extends {@code SelectList}): {@code text}, {@code hover},
 * {@code selected-text}, {@code check}, {@code match}, {@code group-text} (the titles and the "no result" text),
 * {@code disabled-text}, {@code row-height}, {@code max-rows}, {@code border-radius}, {@code font-size}, and the
 * {@code track} / {@code thumb} of its scrollbar.</p>
 */
public final class MultiSelectList extends ScrollableWidget {
	private static final int ICON_SIZE = 16;
	private static final String ELLIPSIS = "…";
	private static final String WORKING_TEXT = "Ay";

	/** The user chose an option (click, Enter, Space): its index in the options of the select. */
	public static final WidgetEvent<Integer> TOGGLE = WidgetEvent.of(MultiSelectList.class, "TOGGLE");

	private final List<MultiSelectRow> rows = new ArrayList<>();
	private final List<String> widthTexts = new ArrayList<>();
	private final CompositingGC base = new CompositingGC();
	private final CompositingIcons icons = new CompositingIcons();
	private final CompositingText text = new CompositingText();
	private String emptyText = "";
	private int highlighted = -1;
	private boolean autoHighlight = true;
	/** The row under the mouse, drawn as a highlight but not the target of Enter (a list that does not auto-highlight). */
	private int hovered = -1;
	private float rowHeight = 32.0f;
	// in pixels of the screen, from the style (logical pixels there)
	private float padX = 10.0f;
	private float iconGap = 8.0f;
	private float indent = 14.0f;
	private int maxRows = 8;
	private float widestText = -1.0f;
	private float widestTextScale = -1.0f;
	private boolean revealPending = false;
	private Vector2f lastMouse = null;

	public MultiSelectList() {
		setFocusable(true);
		setLimitScrolling(new Vector2f(1.0f, 1.0f));
		setScrollingSize(this.rowHeight * 2);
	}

	// ========================================================================
	// Content
	// ========================================================================

	/**
	 * Give the rows. The highlight stays on the same option when it is still there and can be chosen, else it goes
	 * to the first option that can be.
	 * @param rows the rows
	 * @param reveal true to scroll to the highlighted row when the list is laid out (the list was just opened)
	 */
	public void setRows(final List<MultiSelectRow> rows, final boolean reveal) {
		final int keep = getHighlightedOption();
		this.rows.clear();
		this.rows.addAll(rows);
		this.highlighted = -1;
		this.hovered = -1;
		if (keep >= 0 && this.autoHighlight) {
			this.highlighted = rowOfOption(keep);
			if (this.highlighted >= 0 && !this.rows.get(this.highlighted).selectable()) {
				this.highlighted = -1;
			}
		}
		if (this.highlighted < 0 && this.autoHighlight) {
			this.highlighted = firstChecked();
		}
		if (this.highlighted < 0 && this.autoHighlight) {
			this.highlighted = step(-1, 1);
		}
		if (reveal) {
			this.revealPending = true;
			this.scrollOrigin = Vector2f.ZERO;
		}
		this.widestText = -1.0f;
		requestRedraw();
		requestLayout();
	}

	/**
	 * Whether {@link #setRows} highlights a row by itself when none is kept (the default): the first checked row, else
	 * the first one that can be chosen. Off, nothing is highlighted until the user moves (a list of suggestions, where
	 * Enter adds the typed text).
	 * @param autoHighlight false to leave the rows not highlighted
	 */
	public void setAutoHighlight(final boolean autoHighlight) {
		this.autoHighlight = autoHighlight;
	}

	/**
	 * The texts the width of the list is taken from: the popup is as wide as the longest, whatever the search
	 * shows (it does not change width while the user types).
	 * @param texts the texts, for instance every label
	 */
	public void setWidthTexts(final List<String> texts) {
		this.widthTexts.clear();
		this.widthTexts.addAll(texts);
		this.widestText = -1.0f;
		requestLayout();
	}

	/**
	 * @param emptyText the text shown when there is no row (the translated "no result")
	 */
	public void setEmptyText(final String emptyText) {
		this.emptyText = emptyText == null ? "" : emptyText;
		requestRedraw();
	}

	/** @return the rows, as given */
	public List<MultiSelectRow> getRows() {
		return List.copyOf(this.rows);
	}

	/** @return the highlighted row, -1 for none */
	public int getHighlightedRow() {
		return this.highlighted;
	}

	/** @return the option of the highlighted row, -1 for none */
	public int getHighlightedOption() {
		return this.highlighted >= 0 && this.highlighted < this.rows.size() ? this.rows.get(this.highlighted).option() : -1;
	}

	/**
	 * Highlight the row of an option.
	 * @param option the index of the option in the options of the select
	 */
	public void highlightOption(final int option) {
		final int row = rowOfOption(option);
		if (row >= 0 && this.rows.get(row).selectable()) {
			highlight(row);
			ensureVisible(row);
		}
	}

	private int rowOfOption(final int option) {
		if (option < 0) {
			return -1;
		}
		for (int iii = 0; iii < this.rows.size(); iii++) {
			if (this.rows.get(iii).option() == option) {
				return iii;
			}
		}
		return -1;
	}

	private int firstChecked() {
		for (int iii = 0; iii < this.rows.size(); iii++) {
			final MultiSelectRow row = this.rows.get(iii);
			if (row.checked() && row.selectable()) {
				return iii;
			}
		}
		return -1;
	}

	/** The next row that can be chosen from a row, in a direction (-1 for none): stops at the ends. */
	private int step(final int from, final int direction) {
		for (int iii = from + direction; iii >= 0 && iii < this.rows.size(); iii += direction) {
			if (this.rows.get(iii).selectable()) {
				return iii;
			}
		}
		return -1;
	}

	/** @return the height of a row, from the theme, in pixels of the screen */
	public float getRowHeight() {
		readStyle();
		return this.rowHeight;
	}

	private void readStyle() {
		final Style style = getStyle();
		final int state = getStyleState();
		final float rowLogical = style.number("row-height", state, 32.0f);
		this.rowHeight = Math.max(1.0f, px(rowLogical));
		setScrollingSize(Math.max(1.0f, rowLogical) * 2);
		this.maxRows = Math.max(1, Math.round(style.number("max-rows", state, 8.0f)));
		this.padX = px(style.number("padding-x", state, 10.0f));
		this.iconGap = px(style.number("icon-gap", state, 8.0f));
		this.indent = px(style.number("indent", state, 14.0f));
		this.text.setFontSize(Math.max(0, Math.round(style.number("font-size", state, 0.0f))));
	}

	private static float iconSize() {
		return Math.round(px(ICON_SIZE));
	}

	private int rowCount() {
		return Math.max(1, this.rows.size());
	}

	private float contentHeight() {
		return rowCount() * this.rowHeight;
	}

	private float widestText() {
		if (this.widestText < 0.0f || this.widestTextScale != px(1.0f)) {
			this.widestTextScale = px(1.0f);
			float widest = 0.0f;
			for (final String label : this.widthTexts) {
				widest = Math.max(widest, this.text.calculateSize(label).x());
			}
			for (final MultiSelectRow row : this.rows) {
				widest = Math.max(widest, this.text.calculateSize(row.label()).x());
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
		this.scrollOrigin = new Vector2f(0.0f, SelectListModel.scrollToShow(index, this.scrollOrigin.y(), this.size.y(),
				this.rowHeight, contentHeight()));
	}

	// ========================================================================
	// Layout
	// ========================================================================

	@Override
	protected void measure() {
		readStyle();
		final int shown = SelectListModel.shownRows(rowCount(), this.maxRows);
		final float width = widestText() + 2 * this.padX + this.iconGap + iconSize() + this.indent
				+ (rowCount() > shown ? px(SCROLLBAR_WIDTH) : 0.0f);
		this.minSize = new Vector2f(width, shown * this.rowHeight);
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		readStyle();
		if (this.revealPending && this.size.y() > 0) {
			this.revealPending = false;
			this.scrollOrigin = new Vector2f(0.0f,
					SelectListModel.scrollToCenter(this.highlighted, this.size.y(), this.rowHeight, contentHeight()));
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

	/** The row of the option {@code row} (an {@code Integer}, its index in the options) is scrolled into view; the point where a click chooses it. */
	@Override
	protected Vector2f rowClickPoint(final Object row) {
		if (!(row instanceof final Integer option)) {
			return null;
		}
		final int index = rowOfOption(option);
		if (index < 0) {
			return null;
		}
		ensureVisible(index);
		final float relativeY = this.size.y() + this.scrollOrigin.y() - (index + 0.5f) * this.rowHeight;
		return new Vector2f(this.origin.x() + this.size.x() * 0.5f, this.origin.y() + relativeY);
	}

	private void highlight(final int row) {
		if (row != this.highlighted) {
			this.highlighted = row;
			requestRedraw();
		}
	}

	private void hover(final int row) {
		if (row != this.hovered) {
			this.hovered = row;
			requestRedraw();
		}
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f rel = relativePosition(event.pos());
		if (super.onEventInput(event)) {
			requestRedraw();
			return true;
		}
		if (event.status() == KeyStatus.leave) {
			hover(-1);
			return false;
		}
		final int row = SelectListModel.rowAt(this.size.y() - rel.y() + this.scrollOrigin.y(), this.rowHeight,
				this.rows.size());
		final boolean usable = row >= 0 && this.rows.get(row).selectable();
		if (event.inputId() == 0) {
			if (usable && !event.pos().equals(this.lastMouse)) {
				if (this.autoHighlight) {
					highlight(row);
				} else {
					// the mouse only shows the row: Enter acts on what the keys highlighted
					hover(row);
				}
			}
			this.lastMouse = event.pos();
			return false;
		}
		if (event.inputId() != 1) {
			return false;
		}
		if (event.status() == KeyStatus.down) {
			if (usable) {
				highlight(row);
			}
			return true;
		}
		if (event.status() == KeyStatus.pressSingle) {
			if (usable) {
				emit(TOGGLE, this.rows.get(row).option());
			}
			return true;
		}
		return event.status() == KeyStatus.up;
	}

	/**
	 * Take a key as the list does: the arrows, Home/End, Page up/down move the highlight, Enter and Space choose.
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
		int target = this.highlighted;
		switch (event.type()) {
			case UP:
				target = moveFrom(-1, 1);
				break;
			case DOWN:
				target = moveFrom(1, 1);
				break;
			case PAGE_UP:
				target = moveFrom(-1, page);
				break;
			case PAGE_DOWN:
				target = moveFrom(1, page);
				break;
			case START:
				target = step(-1, 1);
				break;
			case END:
				target = step(this.rows.size(), -1);
				break;
			case CHARACTER:
				return onCharacter(event);
			default:
				return false;
		}
		if (target >= 0 && target != this.highlighted) {
			highlight(target);
			ensureVisible(target);
		}
		return true;
	}

	/** Move the highlight by some options that can be chosen, stopping at the first and the last. */
	private int moveFrom(final int direction, final int count) {
		int row = this.highlighted;
		for (int iii = 0; iii < count; iii++) {
			final int next = step(row, direction);
			if (next < 0) {
				break;
			}
			row = next;
		}
		return row;
	}

	private boolean onCharacter(final EventEntry event) {
		if (event.getChar() == null) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		final boolean ctrl = special != null && special.getCtrl();
		final boolean alt = special != null && special.getAlt();
		final char value = event.getChar();
		if (ctrl || alt || !(value == '\n' || value == '\r' || value == ' ')) {
			return false;
		}
		if (this.highlighted >= 0 && this.highlighted < this.rows.size()) {
			final MultiSelectRow row = this.rows.get(this.highlighted);
			if (row.selectable()) {
				emit(TOGGLE, row.option());
				return true;
			}
		}
		// a list that highlights nothing by itself (suggestions): Enter with nothing highlighted is not ours, it goes on
		return value == ' ' || this.autoHighlight;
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
		final List<String> names = new ArrayList<>();
		names.add("check");
		for (final MultiSelectRow row : this.rows) {
			if (row.icon() != null && !names.contains(row.icon())) {
				names.add(row.icon());
			}
		}
		this.icons.setAtlas(IconAtlas.get((int) iconSize(), names));
		this.base.clear();
		this.icons.clear();
		this.text.clear();
		clampScroll();
		this.maxSize = new Vector2f(this.size.x(), contentHeight());
		if (this.rows.isEmpty()) {
			drawEmpty(style, state);
		} else {
			drawRows(style, state);
		}
		super.onRegenerateDisplay();
		this.base.flush();
		this.icons.flush();
		this.text.flush();
	}

	private void drawEmpty(final Style style, final int state) {
		final float textHeight = this.text.calculateSize(WORKING_TEXT).y();
		this.text.setColor(style.color("group-text", state, style.color("text", state, Color.BLACK)));
		this.text.setPos(new Vector2f(this.padX, this.size.y() - this.rowHeight
				+ Math.round((this.rowHeight - textHeight) * 0.5f)));
		this.text.print(fit(this.emptyText, this.size.x() - 2 * this.padX));
	}

	private void drawRows(final Style style, final int state) {
		final float scroll = this.scrollOrigin.y();
		final int first = SelectListModel.firstVisible(scroll, this.rowHeight);
		final int last = SelectListModel.lastVisible(scroll, this.size.y(), this.rowHeight, this.rows.size());
		final Color textColor = style.color("text", state, Color.BLACK);
		final Color hover = style.color("hover", state, Color.NONE);
		final Color pointer = style.color("pointer-hover", state, hover);
		final Color selectedText = style.color("selected-text", state, textColor);
		final Color check = style.color("check", state, selectedText);
		final Color match = style.color("match", state, Color.NONE);
		final Color groupText = style.color("group-text", state, textColor);
		final Color disabledText = style.color("disabled-text", state, groupText);
		final float radius = px(style.number("border-radius", state, 4.0f));
		final float padX = this.padX;
		final float icon = iconSize();
		final float textHeight = this.text.calculateSize(WORKING_TEXT).y();
		final boolean scrollable = contentHeight() > this.size.y();
		final float right = this.size.x() - (scrollable ? px(SCROLLBAR_WIDTH) : 0.0f);
		for (int index = first; index <= last; index++) {
			final MultiSelectRow row = this.rows.get(index);
			final float bottom = Math.round(this.size.y() + scroll - (index + 1) * this.rowHeight);
			final float textY = bottom + Math.round((this.rowHeight - textHeight) * 0.5f);
			if ((index == this.highlighted || index == this.hovered) && row.selectable()) {
				// the row of the keys is "hover", the row only under the mouse is "pointer-hover" (a lighter one)
				this.base.setColor(index == this.highlighted ? hover : pointer);
				this.base.setPos(new Vector2f(0.0f, bottom));
				this.base.rectangleRadius(new Vector2f(right, bottom + this.rowHeight), radius);
			}
			float left = padX + (row.indented() ? this.indent : 0.0f);
			final Color color;
			if (row.header()) {
				color = groupText;
			} else if (row.disabled()) {
				color = disabledText;
			} else if (row.checked()) {
				color = selectedText;
			} else {
				color = textColor;
			}
			if (row.icon() != null) {
				this.icons.print(row.icon(), new Vector2f(left, bottom + Math.round((this.rowHeight - icon) * 0.5f)), color);
				left += icon + this.iconGap;
			}
			final float room = right - left - padX - (row.checked() ? this.iconGap + icon : 0.0f);
			final String shown = fit(row.label(), room);
			if (matchShows(shown, row.matchStart(), row.matchLength())) {
				final float before = this.text.calculateSize(shown.substring(0, row.matchStart())).x();
				final float width = this.text.calculateSize(
						shown.substring(row.matchStart(), row.matchStart() + row.matchLength())).x();
				this.base.setColor(match);
				this.base.setPos(new Vector2f(left + before, textY));
				this.base.rectangleRadius(new Vector2f(left + before + width, textY + textHeight), radius * 0.5f);
			}
			this.text.setColor(color);
			this.text.setPos(new Vector2f(left, textY));
			this.text.print(shown);
			if (row.checked()) {
				this.icons.print("check", new Vector2f(right - padX - icon,
						bottom + Math.round((this.rowHeight - icon) * 0.5f)), row.disabled() ? disabledText : check);
			}
		}
	}

	/**
	 * @param shown the label as it is drawn (cut with an ellipsis when it did not fit)
	 * @param start where the match starts
	 * @param length the length of the match, 0 for none
	 * @return true when the whole match is in the text drawn (a match that ends with the label is, one cut by the
	 *         ellipsis is not)
	 */
	static boolean matchShows(final String shown, final int start, final int length) {
		if (length <= 0) {
			return false;
		}
		final int end = start + length;
		return shown.length() >= end && !(shown.endsWith(ELLIPSIS) && shown.length() - 1 < end);
	}

	/** Cut a text that does not fit, with an ellipsis. */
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
	 * Add a listener of {@link #TOGGLE}, called for each option the user chooses, with its index. It lives as long as
	 * the widget; {@code subscribe(TOGGLE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public MultiSelectList onToggle(final IntConsumer listener) {
		subscribe(TOGGLE, listener == null ? null : (final Integer index) -> listener.accept(index));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public MultiSelectList onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public MultiSelectList onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public MultiSelectList id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public MultiSelectList tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public MultiSelectList tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public MultiSelectList shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public MultiSelectList visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public MultiSelectList grow() {
		super.grow();
		return this;
	}

	@Override
	public MultiSelectList grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public MultiSelectList stretch() {
		super.stretch();
		return this;
	}

	@Override
	public MultiSelectList stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public MultiSelectList align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public MultiSelectList minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public MultiSelectList minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public MultiSelectList minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public MultiSelectList maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public MultiSelectList maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public MultiSelectList maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public MultiSelectList width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public MultiSelectList height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public MultiSelectList widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public MultiSelectList heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public MultiSelectList clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public MultiSelectList clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public MultiSelectList focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public MultiSelectList tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public MultiSelectList style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public MultiSelectList disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public MultiSelectList cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
