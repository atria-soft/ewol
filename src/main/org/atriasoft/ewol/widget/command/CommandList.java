/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.command;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingIcons;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.IconAtlas;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.ScrollableWidget;
import org.atriasoft.ewol.widget.menu.ShortcutFormatter;
import org.atriasoft.ewol.widget.meta.SelectListModel;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The rows of a {@link CommandPalette}: one per command, drawn by the list itself and only the rows on screen. A row is
 * the label ("Category: Title", the category muted), the letters the search matched in the accent color, an optional icon
 * before it and the key caps of the shortcut after it. The mouse highlights a row and a click chooses it; the keys are
 * the palette's (the focus stays in its search field).
 *
 * <p>Theme style {@code CommandList}: {@code text}, {@code category-text}, {@code match} (the matched letters),
 * {@code hover} (the highlighted row), {@code selected-text}, {@code badge} / {@code badge-text} (the key caps),
 * {@code empty-text}, {@code row-height}, {@code max-rows}, {@code min-width}, {@code padding-x}, {@code icon-gap},
 * {@code icon-size}, {@code badge-font-size}, {@code badge-padding}, {@code badge-padding-y}, {@code badge-gap},
 * {@code badge-min-width}, {@code badge-radius}, {@code border-radius}, {@code font-size} and the scrollbar's
 * {@code track} / {@code thumb}.</p>
 */
final class CommandList extends ScrollableWidget {
	/** A row: the text, where the title starts, the matched positions, the shortcut and the icon. */
	record Row(String label, int titleStart, int[] matched, String shortcut, String icon) {
	}

	/** The user chose a row (a click): its index. */
	static final WidgetEvent<Integer> CHOOSE = WidgetEvent.of(CommandList.class, "CHOOSE");

	private static final String WORKING_TEXT = "Ay";
	private static final String ELLIPSIS = "…";

	private final CompositingGC base = new CompositingGC();
	private final CompositingIcons icons = new CompositingIcons();
	private final CompositingText text = new CompositingText();
	private final CompositingText badgeText = new CompositingText();
	private final List<Row> rows = new ArrayList<>();
	private List<String> iconNames = List.of();
	private List<String> atlasNames = null;
	private int atlasPx = -1;
	private int atlasRequests = 0;
	private String emptyMessage = "";
	private int highlighted = -1;
	private float rowHeight = 32.0f;
	private int maxRows = 8;
	private Vector2f lastMouse = null;

	CommandList() {
		setLimitScrolling(new Vector2f(1.0f, 1.0f));
		setScrollingSize(this.rowHeight * 2);
	}

	// ========================================================================
	// Content
	// ========================================================================

	/**
	 * Set the icons of all the commands the list can show: the atlas is made from them once, whatever the hits are.
	 * @param names the icon names, sorted and with no duplicate
	 */
	void setIconNames(final List<String> names) {
		if (!names.equals(this.iconNames)) {
			this.iconNames = List.copyOf(names);
		}
	}

	/** @return the number of times the atlas was asked for, for the tests */
	int getAtlasRequests() {
		return this.atlasRequests;
	}

	void setRows(final List<Row> newRows, final String empty) {
		this.rows.clear();
		this.rows.addAll(newRows);
		this.emptyMessage = empty == null ? "" : empty;
		this.highlighted = this.rows.isEmpty() ? -1 : 0;
		this.scrollOrigin = Vector2f.ZERO;
		requestLayout();
		requestRedraw();
	}

	int getRowCount() {
		return this.rows.size();
	}

	Row getRow(final int index) {
		return this.rows.get(index);
	}

	int getHighlighted() {
		return this.highlighted;
	}

	/** @return the first and the last row that show now, for the tests */
	int[] getVisibleRows() {
		return new int[] { SelectListModel.firstVisible(this.scrollOrigin.y(), this.rowHeight),
				SelectListModel.lastVisible(this.scrollOrigin.y(), this.size.y(), this.rowHeight, this.rows.size()) };
	}

	/** @return the rows shown before the list scrolls, from the theme */
	int getMaxRows() {
		readStyle();
		return this.maxRows;
	}

	/**
	 * Move the highlight.
	 * @param delta rows to move (negative: up)
	 * @param wrap true to go round the ends (the arrows), false to stop at them (the pages)
	 */
	void moveHighlight(final int delta, final boolean wrap) {
		final int count = this.rows.size();
		if (count == 0) {
			return;
		}
		int target = this.highlighted + delta;
		if (wrap) {
			target = ((target % count) + count) % count;
		} else {
			target = Math.max(0, Math.min(count - 1, target));
		}
		setHighlighted(target);
	}

	/** @return the rows a page moves */
	int pageRows() {
		return Math.max(1, SelectListModel.shownRows(this.rows.size(), this.maxRows) - 1);
	}

	void setHighlighted(final int index) {
		if (index == this.highlighted || index >= this.rows.size()) {
			return;
		}
		this.highlighted = index;
		if (index >= 0) {
			this.scrollOrigin = new Vector2f(0.0f, SelectListModel.scrollToShow(index, this.scrollOrigin.y(), this.size.y(),
					this.rowHeight, contentHeight()));
		}
		requestRedraw();
	}

	private float contentHeight() {
		return this.rows.size() * this.rowHeight;
	}

	private void readStyle() {
		final Style style = getStyle();
		final int state = getStyleState();
		final float rowLogical = style.number("row-height", state, 34.0f);
		this.rowHeight = Math.max(1.0f, px(rowLogical));
		setScrollingSize(Math.max(1.0f, rowLogical) * 2);
		this.maxRows = Math.max(1, Math.round(style.number("max-rows", state, 8.0f)));
		final int fontSize = Math.max(0, Math.round(style.number("font-size", state, 0.0f)));
		this.text.setFontSize(fontSize);
		this.badgeText.setFontSize(Math.max(1, Math.round(style.number("badge-font-size", state, 11.0f))));
	}

	private void clampScroll() {
		this.scrollOrigin = new Vector2f(0.0f, SelectListModel.clampScroll(this.scrollOrigin.y(), this.size.y(), contentHeight()));
	}

	// ========================================================================
	// Layout
	// ========================================================================

	@Override
	protected void measure() {
		readStyle();
		final int shown = Math.max(1, SelectListModel.shownRows(this.rows.size(), this.maxRows));
		final float width = px(getStyle().number("min-width", getStyleState(), 320.0f));
		this.minSize = new Vector2f(width, shown * this.rowHeight);
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		readStyle();
		clampScroll();
		requestRedraw();
	}

	// ========================================================================
	// Events
	// ========================================================================

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f rel = relativePosition(event.pos());
		if (super.onEventInput(event)) {
			requestRedraw();
			return true;
		}
		if (event.status() == KeyStatus.leave) {
			return false;
		}
		final int row = SelectListModel.rowAt(this.size.y() - rel.y() + this.scrollOrigin.y(), this.rowHeight, this.rows.size());
		if (event.inputId() == 0) {
			if (row >= 0 && !event.pos().equals(this.lastMouse)) {
				setHighlighted(row);
			}
			this.lastMouse = event.pos();
			return false;
		}
		if (event.inputId() != 1) {
			return false;
		}
		if (event.status() == KeyStatus.down) {
			if (row >= 0) {
				setHighlighted(row);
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

	/** The row {@code row} (an {@code Integer} index) is scrolled into view; the point where a click chooses it. */
	@Override
	protected Vector2f rowClickPoint(final Object row) {
		if (!(row instanceof final Integer index) || index < 0 || index >= this.rows.size()) {
			return null;
		}
		this.scrollOrigin = new Vector2f(0.0f, SelectListModel.scrollToShow(index, this.scrollOrigin.y(), this.size.y(),
				this.rowHeight, contentHeight()));
		final float relativeY = this.size.y() + this.scrollOrigin.y() - (index + 0.5f) * this.rowHeight;
		return new Vector2f(this.origin.x() + this.size.x() * 0.5f, this.origin.y() + relativeY);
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
		this.icons.clear();
		this.text.clear();
		this.badgeText.clear();
		clampScroll();
		this.maxSize = new Vector2f(this.size.x(), Math.max(contentHeight(), this.rowHeight));
		final int iconPx = Math.round(px(style.number("icon-size", state, 16.0f)));
		// one atlas for all the icons of the commands, not one for each set of hits: IconAtlas keeps every atlas
		final boolean withIcons = !this.iconNames.isEmpty();
		if (withIcons && (this.atlasPx != iconPx || this.atlasNames != this.iconNames)) {
			this.atlasPx = iconPx;
			this.atlasNames = this.iconNames;
			this.atlasRequests++;
			this.icons.setAtlas(IconAtlas.get(iconPx, this.iconNames));
		}
		if (this.rows.isEmpty()) {
			drawEmpty(style, state);
		} else {
			drawRows(style, state, iconPx, withIcons);
		}
		super.onRegenerateDisplay();
		this.base.flush();
		this.icons.flush();
		this.text.flush();
		this.badgeText.flush();
	}

	private void drawEmpty(final Style style, final int state) {
		if (this.emptyMessage.isEmpty()) {
			return;
		}
		final Vector2f measured = this.text.calculateSize(this.emptyMessage);
		this.text.setColor(style.color("empty-text", state, style.color("text", state, Color.BLACK)));
		this.text.setPos(new Vector2f(Math.round((this.size.x() - measured.x()) * 0.5f),
				Math.round(this.size.y() - this.rowHeight + (this.rowHeight - measured.y()) * 0.5f)));
		this.text.print(this.emptyMessage);
	}

	private void drawRows(final Style style, final int state, final int iconPx, final boolean withIcons) {
		final float scroll = this.scrollOrigin.y();
		final int first = SelectListModel.firstVisible(scroll, this.rowHeight);
		final int last = SelectListModel.lastVisible(scroll, this.size.y(), this.rowHeight, this.rows.size());
		final Color textColor = style.color("text", state, Color.BLACK);
		final Color categoryColor = style.color("category-text", state, textColor);
		final Color matchColor = style.color("match", state, textColor);
		final Color hover = style.color("hover", state, Color.NONE);
		final Color hoverText = style.color("selected-text", state, textColor);
		final Color badge = style.color("badge", state, Color.NONE);
		final Color badgeColor = style.color("badge-text", state, textColor);
		final float radius = px(style.number("border-radius", state, 4.0f));
		final float padX = px(style.number("padding-x", state, 12.0f));
		final float gap = px(style.number("icon-gap", state, 8.0f));
		final float textHeight = this.text.calculateSize(WORKING_TEXT).y();
		final float badgeHeight = this.badgeText.calculateSize(WORKING_TEXT).y();
		final boolean scrollable = contentHeight() > this.size.y();
		final float right = this.size.x() - (scrollable ? px(SCROLLBAR_WIDTH) : 0.0f);
		for (int index = first; index <= last; index++) {
			final Row row = this.rows.get(index);
			final float bottom = Math.round(this.size.y() + scroll - (index + 1) * this.rowHeight);
			final boolean isHot = index == this.highlighted;
			if (isHot) {
				this.base.setColor(hover);
				this.base.setPos(new Vector2f(0.0f, bottom));
				this.base.rectangleRadius(new Vector2f(right, bottom + this.rowHeight), radius);
			}
			float left = padX;
			if (withIcons) {
				if (!row.icon().isEmpty()) {
					this.icons.print(row.icon(), new Vector2f(left, bottom + Math.round((this.rowHeight - iconPx) * 0.5f)),
							isHot ? hoverText : textColor);
				}
				left += iconPx + gap;
			}
			// the key caps, right aligned; the label gets what they leave
			float badgesLeft = right - padX;
			if (!row.shortcut().isEmpty()) {
				final List<String> tokens = ShortcutFormatter.parse(row.shortcut());
				final float capPad = px(style.number("badge-padding", state, 4.0f));
				final float capGap = px(style.number("badge-gap", state, 3.0f));
				final float capHeight = badgeHeight + 2 * px(style.number("badge-padding-y", state, 2.0f));
				final float capMin = px(style.number("badge-min-width", state, 18.0f));
				final float capRadius = px(style.number("badge-radius", state, 3.0f));
				for (int ttt = tokens.size() - 1; ttt >= 0; ttt--) {
					final String token = tokens.get(ttt);
					final float width = Math.max(capMin, this.badgeText.calculateSize(token).x() + 2 * capPad);
					final float capLeft = badgesLeft - width;
					final float capBottom = bottom + Math.round((this.rowHeight - capHeight) * 0.5f);
					this.base.setColor(badge);
					this.base.setPos(new Vector2f(capLeft, capBottom));
					this.base.rectangleRadius(new Vector2f(capLeft + width, capBottom + capHeight), capRadius);
					this.badgeText.setColor(badgeColor);
					this.badgeText.setPos(new Vector2f(capLeft + Math.round((width - this.badgeText.calculateSize(token).x()) * 0.5f),
							capBottom + Math.round((capHeight - badgeHeight) * 0.5f)));
					this.badgeText.print(token);
					badgesLeft = capLeft - capGap;
				}
				badgesLeft -= gap;
			}
			final float room = badgesLeft - left;
			final String shown = fit(row.label(), room);
			drawLabel(shown, row, left, bottom + Math.round((this.rowHeight - textHeight) * 0.5f),
					isHot ? hoverText : textColor, isHot ? hoverText : categoryColor, matchColor);
		}
	}

	/** Print a label in runs: the category muted, the matched letters in the accent color. */
	private void drawLabel(final String shown, final Row row, final float left, final float baseline, final Color textColor,
			final Color categoryColor, final Color matchColor) {
		float cursor = left;
		int start = 0;
		while (start < shown.length()) {
			final int kind = kindAt(row, start);
			int end = start + 1;
			while (end < shown.length() && kindAt(row, end) == kind) {
				end++;
			}
			final String run = shown.substring(start, end);
			this.text.setColor(kind == 2 ? matchColor : kind == 1 ? categoryColor : textColor);
			this.text.setPos(new Vector2f(Math.round(cursor), baseline));
			this.text.print(run);
			cursor += this.text.calculateSize(run).x();
			start = end;
		}
	}

	/** 0: the title, 1: the category, 2: a matched letter. */
	private static int kindAt(final Row row, final int index) {
		for (final int hit : row.matched()) {
			if (hit == index) {
				return 2;
			}
		}
		return index < row.titleStart() ? 1 : 0;
	}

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
		this.badgeText.draw();
		super.onDraw();
	}

	/**
	 * Add a listener of {@link #CHOOSE}, called for each click on a row, with its index.
	 * @param listener the listener
	 * @return this list for chaining
	 */
	CommandList onChoose(final IntConsumer listener) {
		subscribe(CHOOSE, listener == null ? null : (final Integer index) -> listener.accept(index));
		return this;
	}
}
