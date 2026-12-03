/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta;

import java.util.List;

import org.atriasoft.esignal.Signal;
import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingIcons;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.IconAtlas;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.ScrollableWidget;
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
public class SelectList extends ScrollableWidget {
	private static final int ICON_SIZE = 16;
	private static final List<String> ICONS = List.of("check");
	private static final float PAD_X = 10.0f;
	private static final float ICON_GAP = 8.0f;
	private static final String ELLIPSIS = "…";
	private static final String WORKING_TEXT = "Ay";

	/** A row is chosen (click, Enter or Space): its index. */
	public final Signal<Integer> signalChoose = new Signal<>();
	/** The user gives up (Escape). */
	public final SignalEmpty signalCancel = new SignalEmpty();

	private final SelectListModel model = new SelectListModel();
	private final CompositingGC base = new CompositingGC();
	private final CompositingIcons icons = new CompositingIcons();
	private final CompositingText text = new CompositingText();
	private float rowHeight = 32.0f;
	private int maxRows = 8;
	private float widestText = -1.0f;
	/** Scroll to the current value as soon as the list has its size. */
	private boolean revealPending = false;
	/** Where the mouse was last: a scroll under a still mouse is not a move. */
	private Vector2f lastMouse = null;

	public SelectList() {
		this.propertyCanFocus = true;
		setLimitScrolling(new Vector2f(1.0f, 1.0f));
		setScrollingSize(this.rowHeight * 2);
		setKeyboardRepeat(true);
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
		markToRedraw();
	}

	/**
	 * @return the height of a row, from the theme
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
		this.rowHeight = Math.max(1.0f, style.number("row-height", state, 32.0f));
		this.maxRows = Math.max(1, Math.round(style.number("max-rows", state, 8.0f)));
		this.text.setFontSize(Math.max(0, Math.round(style.number("font-size", state, 0.0f))));
	}

	private float contentHeight() {
		return this.model.size() * this.rowHeight;
	}

	private float widestText() {
		if (this.widestText < 0.0f) {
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
	public void calculateMinMaxSize() {
		readStyle();
		final int rows = SelectListModel.shownRows(this.model.size(), this.maxRows);
		final float width = widestText() + 2 * PAD_X + ICON_GAP + ICON_SIZE
				+ (this.model.size() > rows ? SCROLLBAR_WIDTH : 0.0f);
		this.minSize = new Vector2f(width, rows * this.rowHeight);
	}

	@Override
	public void onChangeSize() {
		super.onChangeSize();
		readStyle();
		if (this.revealPending && this.size.y() > 0) {
			this.revealPending = false;
			this.scrollOrigin = new Vector2f(0.0f, SelectListModel.scrollToCenter(this.model.getCurrent(),
					this.size.y(), this.rowHeight, contentHeight()));
		}
		clampScroll();
		markToRedraw();
	}

	@Override
	protected void onThemeChange() {
		this.widestText = -1.0f;
	}

	// ========================================================================
	// Events
	// ========================================================================

	private void highlight(final int row) {
		if (this.model.setHighlighted(row)) {
			markToRedraw();
		}
	}

	@Override
	public boolean onEventInput(final EventInput event) {
		final Vector2f rel = relativePosition(event.pos());
		if (super.onEventInput(event)) {
			// the scrollbar or the wheel moved the rows
			markToRedraw();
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
			// (the popup holds the focus: no keepFocus here)
			if (row >= 0) {
				highlight(row);
			}
			return true;
		}
		if (event.status() == KeyStatus.pressSingle) {
			if (row >= 0) {
				this.signalChoose.emit(row);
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
	public boolean onKey(final EventEntry event) {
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
			markToRedraw();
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
			this.signalCancel.emit();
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
			markToRedraw();
		}
		return true;
	}

	private void choose() {
		if (this.model.getHighlighted() >= 0) {
			this.signalChoose.emit(this.model.getHighlighted());
		}
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	public void onRegenerateDisplay() {
		if (!needRedraw()) {
			return;
		}
		final Style style = getStyle();
		final int state = getStyleState();
		readStyle();
		this.icons.setAtlas(IconAtlas.get(ICON_SIZE, ICONS));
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
		final float radius = style.number("border-radius", state, 4.0f);
		final float textHeight = this.text.calculateSize(WORKING_TEXT).y();
		final boolean scrollable = contentHeight() > this.size.y();
		final float right = this.size.x() - (scrollable ? SCROLLBAR_WIDTH : 0.0f);
		final float textRoom = right - 2 * PAD_X - ICON_GAP - ICON_SIZE;
		for (int index = first; index <= last; index++) {
			final float bottom = Math.round(this.size.y() + scroll - (index + 1) * this.rowHeight);
			final boolean isCurrent = index == this.model.getCurrent();
			if (isCurrent || index == this.model.getHighlighted()) {
				this.base.setColor(isCurrent ? selected : hover);
				this.base.setPos(new Vector2f(0.0f, bottom));
				this.base.rectangleRadius(new Vector2f(right, bottom + this.rowHeight), radius);
			}
			this.text.setColor(isCurrent ? selectedText : textColor);
			this.text.setPos(new Vector2f(PAD_X, bottom + Math.round((this.rowHeight - textHeight) * 0.5f)));
			this.text.print(fit(this.model.get(index), textRoom));
			if (isCurrent) {
				this.icons.print("check", new Vector2f(right - PAD_X - ICON_SIZE,
						bottom + Math.round((this.rowHeight - ICON_SIZE) * 0.5f)), check);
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

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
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
	public SelectList expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public SelectList expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public SelectList expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public SelectList fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public SelectList fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public SelectList fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public SelectList expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public SelectList expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public SelectList expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public SelectList gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public SelectList visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public SelectList minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public SelectList minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public SelectList minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public SelectList minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public SelectList maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public SelectList maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public SelectList maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public SelectList maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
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
	// END fluent overrides
}
