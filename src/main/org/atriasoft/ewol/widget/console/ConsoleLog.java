/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.console;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.FontFamily;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.widget.ScrollableWidget;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;

/**
 * The lines of a {@link Console}: monospace, one row per line, only the rows that show are drawn. It sticks to the bottom
 * while the user did not scroll up; the lines that came meanwhile are counted in a mark.
 */
final class ConsoleLog extends ScrollableWidget {
	/** The room between the lines and the edges, in logical pixels (the {@code log-padding} of the style). */
	private static final float DEFAULT_PADDING = 6.0f;
	private static final float BAR_GAP = 2.0f;
	/** The number of columns and rows the log asks for at least. */
	private static final int MIN_COLUMNS = 24;
	private static final int MIN_ROWS = 4;
	/** The columns a continuation row of a wrapped line is indented by. */
	private static final int CONTINUATION_INDENT = 2;

	private final Console owner;
	private final List<ConsoleLine> lines = new ArrayList<>();
	private final CompositingGC back = new CompositingGC();
	private final CompositingText text = new CompositingText();
	private final CompositingGC markBack = new CompositingGC();
	private final CompositingText markText = new CompositingText();

	/** Read by the threads that log (the bound of the queue): volatile. */
	private volatile int maxLines = Console.DEFAULT_MAX_LINES;
	private boolean stick = true;
	private int unread = 0;
	private int anchor = -1;
	private int caret = -1;
	private boolean dragging = false;
	/** Long lines wrap on the width (continuation rows indented) unless false: they are clipped. */
	private boolean wrap = true;
	/**
	 * The first row of each line, and the total after the last valid one. Only the first {@link #rowsFilled} lines (and
	 * the entry after them) are valid: an append extends the table, a trim shifts it, a change of width, prompt or wrap
	 * starts it again.
	 */
	private int[] rowStart = new int[16];
	private int rowsFilled = 0;
	private int rowsCols = -1;
	private int rowsPrompt = -1;
	/** The wrap of the lines that need more than a row, at {@link #rowsCols}; a line is a record: keyed by identity. */
	private final Map<ConsoleLine, int[]> wrapCache = new IdentityHashMap<>();
	private float[] markRect = null;

	private String fontFamily = null;
	private int fontSize = -1;
	private float cell = 8.0f;
	private float lineHeightPx = 16.0f;

	/** The rows the last drawing printed (the tests). */
	int drawnRows = 0;

	ConsoleLog(final Console owner) {
		this.owner = owner;
		setLimitScrolling(new Vector2f(1.0f, 1.0f));
		this.text.setKerningMode(false);
		this.markText.setKerningMode(false);
	}

	/** The style of the console, whatever its name: the colours of the levels, the font, the bar. */
	@Override
	public Style getStyle() {
		return this.owner.getStyle();
	}

	// ========================================================================
	// The lines
	// ========================================================================

	int size() {
		return this.lines.size();
	}

	List<ConsoleLine> lines() {
		return this.lines;
	}

	int maxLines() {
		return this.maxLines;
	}

	void setMaxLines(final int max) {
		this.maxLines = Math.max(1, max);
		trim();
		requestRedraw();
	}

	void add(final ConsoleLevel level, final String line) {
		append(level, line);
		endBatch();
	}

	/** Add a line without trimming: {@link #endBatch()} follows (once for a batch, not once for each line). */
	void append(final ConsoleLevel level, final String line) {
		this.lines.add(new ConsoleLine(level, line));
		if (!this.stick) {
			this.unread++;
		}
	}

	/** The end of a batch of {@link #append}: trim to the bound once. */
	void endBatch() {
		trim();
		requestRedraw();
	}

	private void trim() {
		final int over = this.lines.size() - this.maxLines;
		if (over <= 0) {
			return;
		}
		ensureRows();
		final int goneRows = this.rowStart[over];
		for (int iii = 0; iii < over; iii++) {
			this.wrapCache.remove(this.lines.get(iii));
		}
		this.lines.subList(0, over).clear();
		// the rows of the lines that stay do not change: shift the table
		final int kept = this.rowsFilled - over;
		for (int iii = 0; iii <= kept; iii++) {
			this.rowStart[iii] = this.rowStart[iii + over] - goneRows;
		}
		this.rowsFilled = Math.max(0, kept);
		if (!this.stick) {
			// what is on screen stays where it is
			this.scrollOrigin = this.scrollOrigin.withY(Math.max(0.0f, this.scrollOrigin.y() - goneRows * this.lineHeightPx));
		}
		if (this.anchor >= 0) {
			this.anchor -= over;
			this.caret -= over;
			if (this.anchor < 0 && this.caret < 0) {
				clearSelection();
			} else {
				this.anchor = Math.max(0, this.anchor);
				this.caret = Math.max(0, this.caret);
			}
		}
	}

	void clear() {
		this.lines.clear();
		this.wrapCache.clear();
		this.rowsFilled = 0;
		this.stick = true;
		this.unread = 0;
		this.scrollOrigin = Vector2f.ZERO;
		clearSelection();
		requestRedraw();
	}

	// ========================================================================
	// Following the bottom
	// ========================================================================

	boolean isSticking() {
		return this.stick;
	}

	int unread() {
		return this.unread;
	}

	void scrollToBottom() {
		this.stick = true;
		this.unread = 0;
		requestRedraw();
	}

	/**
	 * Scroll by whole pages.
	 * @param pages the number of pages, negative to go up
	 */
	void scrollPages(final int pages) {
		final float page = Math.max(this.lineHeightPx, visibleHeight() - this.lineHeightPx);
		scrollTo(this.scrollOrigin.y() + pages * page);
	}

	void scrollTo(final float y) {
		final float max = maxScroll();
		this.scrollOrigin = this.scrollOrigin.withY(Math.max(0.0f, Math.min(y, max)));
		followScroll();
		requestRedraw();
	}

	/** The user moved the view: it sticks again when it is at the bottom. */
	private void followScroll() {
		this.stick = this.scrollOrigin.y() >= maxScroll() - 1.0f;
		if (this.stick) {
			this.unread = 0;
		}
	}

	private float maxScroll() {
		return Math.max(0.0f, totalRows() * this.lineHeightPx - visibleHeight());
	}

	// ========================================================================
	// Selection
	// ========================================================================

	boolean hasSelection() {
		return this.anchor >= 0 && this.caret >= 0;
	}

	void clearSelection() {
		this.anchor = -1;
		this.caret = -1;
		this.dragging = false;
		requestRedraw();
	}

	/** @return the text of the selected lines, one per line, an empty text for none */
	String selectedText() {
		if (!hasSelection()) {
			return "";
		}
		final int first = Math.max(0, Math.min(this.anchor, this.caret));
		final int last = Math.min(this.lines.size() - 1, Math.max(this.anchor, this.caret));
		final StringBuilder out = new StringBuilder();
		for (int iii = first; iii <= last; iii++) {
			if (iii > first) {
				out.append('\n');
			}
			final ConsoleLine line = this.lines.get(iii);
			out.append(line.level() == ConsoleLevel.INPUT ? this.owner.promptText() : "").append(line.text());
		}
		return out.toString();
	}

	/** Select every line. */
	void selectAll() {
		if (this.lines.isEmpty()) {
			return;
		}
		this.anchor = 0;
		this.caret = this.lines.size() - 1;
		requestRedraw();
	}

	// ========================================================================
	// The font and the geometry (y up: 0 is the bottom of the view)
	// ========================================================================

	float lineHeight() {
		return this.lineHeightPx;
	}

	private float padding() {
		return px(Math.max(0.0f, getStyle().number("log-padding", this.owner.getStyleState(), DEFAULT_PADDING)));
	}

	private float textTop() {
		return this.size.y() - padding();
	}

	private float textBottom() {
		return padding();
	}

	private float textLeft() {
		return padding();
	}

	private float textRight() {
		return this.size.x() - Math.max(padding(), px(SCROLLBAR_WIDTH) + px(BAR_GAP));
	}

	private float visibleHeight() {
		return Math.max(0.0f, textTop() - textBottom());
	}

	/** Follow the font of the theme (the family, the size, the scale): measure the characters again. */
	private void followFont() {
		final Style style = getStyle();
		final int size = Math.max(0, Math.round(style.number("font-size", this.owner.getStyleState(), 0.0f)));
		final Object family = getInheritedTextStyle(Theme.FONT_FAMILY_KEY, true);
		final String name = family instanceof final FontFamily fonts ? fonts.pick() : "";
		if (size != this.fontSize || !name.equals(this.fontFamily)) {
			this.fontSize = size;
			this.fontFamily = name;
			this.text.setFont(name, size);
			this.markText.setFont(name, size);
		}
		this.cell = Math.max(1.0f, this.text.calculateSizeChar('M').x());
		this.lineHeightPx = Math.max(1.0f, this.text.getHeight());
	}

	@Override
	protected void measure() {
		followFont();
		this.minSize = new Vector2f(MIN_COLUMNS * this.cell + 2.0f * padding(), MIN_ROWS * this.lineHeightPx + 2.0f * padding());
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		followFont();
		requestRedraw();
	}

	@Override
	protected float scrollbarInset() {
		return px(1.0f);
	}

	// ========================================================================
	// Events
	// ========================================================================

	private Vector2f range() {
		return new Vector2f(this.size.x(), totalRows() * this.lineHeightPx + (this.size.y() - visibleHeight()));
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		this.maxSize = range();
		final Vector2f relative = relativePosition(event.pos());
		final boolean onBar = this.size.y() < this.maxSize.y() && relative.x() >= this.size.x() - px(SCROLLBAR_WIDTH) - scrollbarInset();
		final boolean press = event.type() == KeyType.mouse && event.inputId() == 1 && event.status() == KeyStatus.down;
		if (press && !onBar && this.markRect != null && inside(relative, this.markRect)) {
			scrollToBottom();
			return true;
		}
		if (!(press && !onBar) && super.onEventInput(event)) {
			final float max = maxScroll();
			this.scrollOrigin = this.scrollOrigin.withY(Math.max(0.0f, Math.min(this.scrollOrigin.y(), max)));
			followScroll();
			requestRedraw();
			return true;
		}
		if (event.type() != KeyType.mouse || event.inputId() != 1) {
			return false;
		}
		final KeyStatus status = event.status();
		if (status == KeyStatus.down) {
			this.anchor = rowAt(relative.y());
			this.caret = this.anchor;
			this.dragging = this.anchor >= 0;
			requestRedraw();
			return true;
		}
		if (status == KeyStatus.move && this.dragging) {
			if (relative.y() > textTop()) {
				scrollTo(this.scrollOrigin.y() - this.lineHeightPx);
			} else if (relative.y() < textBottom()) {
				scrollTo(this.scrollOrigin.y() + this.lineHeightPx);
			}
			this.caret = Math.max(0, rowAt(relative.y()));
			requestRedraw();
			return true;
		}
		if (status == KeyStatus.up || status == KeyStatus.upAfter) {
			this.dragging = false;
			return true;
		}
		return status == KeyStatus.pressSingle;
	}

	private static boolean inside(final Vector2f pos, final float[] rect) {
		return pos.x() >= rect[0] && pos.x() <= rect[0] + rect[2] && pos.y() >= rect[1] && pos.y() <= rect[1] + rect[3];
	}

	/** @return the index of the line under a height of the view, clamped to the lines, -1 when there is none */
	private int rowAt(final float y) {
		if (this.lines.isEmpty()) {
			return -1;
		}
		final int row = (int) Math.floor((textTop() + this.scrollOrigin.y() - y) / this.lineHeightPx);
		return lineOfRow(Math.max(0, Math.min(totalRows() - 1, row)));
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		followFont();
		if (this.stick) {
			this.scrollOrigin = this.scrollOrigin.withY(maxScroll());
		} else {
			this.scrollOrigin = this.scrollOrigin.withY(Math.max(0.0f, Math.min(this.scrollOrigin.y(), maxScroll())));
		}
		this.maxSize = range();
		this.back.clear();
		this.text.clear();
		this.markBack.clear();
		this.markText.clear();
		this.markRect = null;
		this.drawnRows = 0;
		final float left = textLeft();
		final float right = textRight();
		final float top = textTop();
		final float bottom = textBottom();
		this.text.setClipping(new Vector2f(left, bottom), new Vector2f(right, top));
		if (this.size.y() > 0.0f && !this.lines.isEmpty()) {
			drawRows(left, right, top, bottom);
		}
		drawMark();
		super.onRegenerateDisplay();
		this.back.flush();
		this.text.flush();
		this.markBack.flush();
		this.markText.flush();
	}

	private void drawRows(final float left, final float right, final float top, final float bottom) {
		final Style style = getStyle();
		final int state = this.owner.getStyleState();
		final Color plain = this.owner.getInheritedTextColor();
		final Color selection = style.color("selection-color", state, Color.OLIVE);
		final Color promptColor = style.color("prompt-color", state, plain);
		final String prompt = this.owner.promptText();
		final float scrollY = this.scrollOrigin.y();
		final int first = Math.max(0, (int) (scrollY / this.lineHeightPx));
		final int last = Math.min(totalRows() - 1, (int) ((scrollY + visibleHeight()) / this.lineHeightPx));
		final int selFirst = hasSelection() ? Math.min(this.anchor, this.caret) : -1;
		final int selLast = hasSelection() ? Math.max(this.anchor, this.caret) : -1;
		final int cols = columns();
		for (int index = lineOfRow(first); index <= lineOfRow(last); index++) {
			final ConsoleLine line = this.lines.get(index);
			final boolean input = line.level() == ConsoleLevel.INPUT;
			final int prefix = input ? prompt.length() : 0;
			final String content = line.text();
			final int[] parts = wrapOf(line);
			final int rows = parts == null ? 1 : parts.length / 2;
			for (int part = 0; part < rows; part++) {
				final int row = this.rowStart[index] + part;
				if (row < first || row > last) {
					continue;
				}
				final float rowBottom = Math.round(top + scrollY - (row + 1) * this.lineHeightPx);
				final float yFrom = Math.max(bottom, rowBottom);
				final float yTo = Math.min(top, rowBottom + this.lineHeightPx);
				this.drawnRows++;
				if (index >= selFirst && index <= selLast && yTo > yFrom) {
					this.back.setColor(selection);
					this.back.setPos(new Vector2f(left, yFrom));
					this.back.rectangleWidth(new Vector2f(right - left, yTo - yFrom));
				}
				float x = left;
				if (part == 0) {
					if (input) {
						this.text.setColor(promptColor);
						this.text.setPos(new Vector2f(x, rowBottom));
						this.text.print(prompt);
						x += prefix * this.cell;
					}
				} else {
					x += CONTINUATION_INDENT * this.cell;
				}
				final int from = parts == null ? 0 : parts[2 * part];
				final int to = parts == null ? content.length() : parts[2 * part + 1];
				this.text.setColor(style.color(line.level().colorKey(), state, plain));
				this.text.setPos(new Vector2f(x, rowBottom));
				// only the columns that show: a very long clipped line costs what the window shows of it
				final int shown = Math.max(1, (int) ((right - x) / this.cell) + 2);
				this.text.print(content.substring(from, Math.min(to, from + shown)));
			}
		}
	}

	// ========================================================================
	// The rows: a line wraps on the width unless the console says no
	// ========================================================================

	/** @return the number of characters that fit in the width of the view, at least 1 */
	private int columns() {
		return Math.max(1, (int) Math.floor((textRight() - textLeft()) / this.cell));
	}

	/** Wrap the long lines on the width (the default), or clip them. */
	void setWrap(final boolean wrap) {
		if (this.wrap != wrap) {
			this.wrap = wrap;
			this.rowsFilled = 0;
			this.wrapCache.clear();
			requestRedraw();
		}
	}

	boolean isWrap() {
		return this.wrap;
	}

	/** @return the rows of all the lines at the width of the view (the tests) */
	int rowCount() {
		return totalRows();
	}

	/** @return the middle of a row of the view, in the coordinates of the window (the tests; row 0 is the top row shown) */
	Vector2f pointOfShownRow(final int shown) {
		return new Vector2f(getOrigin().x() + textLeft() + 4.0f, getOrigin().y() + textTop() - (shown + 0.5f) * this.lineHeightPx);
	}

	/**
	 * The rows of a line at the width of the view, as {@link #wrapRows} gives them, or null when the line holds one row
	 * (wrap off, or short). Cached for each line until the width, the prompt or the wrap change (needs
	 * {@link #ensureRows()} first for the columns).
	 */
	private int[] wrapOf(final ConsoleLine line) {
		if (!this.wrap) {
			return null;
		}
		final int cols = this.rowsCols;
		if (cols <= 0) {
			// no width yet (a hidden tab): one row, nothing cached
			return null;
		}
		final int prefix = line.level() == ConsoleLevel.INPUT ? this.rowsPrompt : 0;
		final int first = Math.max(1, cols - prefix);
		if (line.text().length() <= first) {
			return null;
		}
		int[] parts = this.wrapCache.get(line);
		if (parts == null) {
			parts = wrapRows(line.text(), first, Math.max(1, cols - CONTINUATION_INDENT));
			this.wrapCache.put(line, parts);
		}
		return parts;
	}

	/** The rows of a line at the width of the view. */
	private int rowsOf(final ConsoleLine line) {
		final int[] parts = wrapOf(line);
		return parts == null ? 1 : parts.length / 2;
	}

	/** @return a copy of the table of the first rows of the lines, with the total at the end (the tests) */
	int[] rowTable() {
		ensureRows();
		return Arrays.copyOf(this.rowStart, this.lines.size() + 1);
	}

	/** @return the table of a full rebuild, with the same rules, for the lines now there (the tests) */
	int[] rowTableRebuilt() {
		ensureRows();
		final int[] table = new int[this.lines.size() + 1];
		final int prefix = this.owner.promptText().length();
		final int cols = this.rowsCols;
		int total = 0;
		for (int iii = 0; iii < this.lines.size(); iii++) {
			table[iii] = total;
			final ConsoleLine line = this.lines.get(iii);
			final int first = Math.max(1, cols - (line.level() == ConsoleLevel.INPUT ? prefix : 0));
			total += !this.wrap || cols <= 0 || line.text().length() <= first ? 1
					: wrapRows(line.text(), first, Math.max(1, cols - CONTINUATION_INDENT)).length / 2;
		}
		table[this.lines.size()] = total;
		return table;
	}

	/**
	 * Cut a text into rows on the spaces: a row ends before the last space that lets it fit, the spaces of the cut are
	 * dropped, and a word longer than a row is cut where the row is full.
	 * @param text the text of a line
	 * @param first the characters that fit in the first row, at least 1
	 * @param next the characters that fit in the next rows (they are indented), at least 1
	 * @return the rows, as pairs: the start of row {@code r} at {@code 2r}, its end (excluded) at {@code 2r + 1}
	 */
	static int[] wrapRows(final String text, final int first, final int next) {
		int[] out = new int[8];
		int count = 0;
		int from = 0;
		int width = first;
		while (true) {
			if (count + 2 > out.length) {
				out = Arrays.copyOf(out, out.length * 2);
			}
			if (text.length() - from <= width) {
				out[count++] = from;
				out[count++] = text.length();
				break;
			}
			// the character at cut does not fit; a space there lets the row end just before it
			final int cut = from + width;
			int end = cut;
			int nextFrom = cut;
			final int space = text.lastIndexOf(' ', cut);
			if (space > from) {
				int trimmed = space;
				while (trimmed > from && text.charAt(trimmed - 1) == ' ') {
					trimmed--;
				}
				if (trimmed > from) {
					end = trimmed;
					nextFrom = space + 1;
				}
			}
			while (nextFrom < text.length() && text.charAt(nextFrom) == ' ') {
				nextFrom++;
			}
			out[count++] = from;
			out[count++] = end;
			if (nextFrom >= text.length()) {
				break;
			}
			from = nextFrom;
			width = next;
		}
		return Arrays.copyOf(out, count);
	}

	/** Compute where the rows of each line start, when the lines or the width changed. */
	private void ensureRows() {
		// 0 columns while the view has no width: the rows are not built nor cached
		final int cols = textRight() - textLeft() < this.cell ? 0 : columns();
		final int prompt = this.owner.promptText().length();
		if (cols != this.rowsCols || prompt != this.rowsPrompt) {
			this.rowsCols = cols;
			this.rowsPrompt = prompt;
			this.rowsFilled = 0;
			this.wrapCache.clear();
		}
		final int count = this.lines.size();
		if (this.rowsFilled > count) {
			this.rowsFilled = 0;
		}
		if (this.rowStart.length < count + 1) {
			this.rowStart = Arrays.copyOf(this.rowStart, Math.max(count + 1, this.rowStart.length * 2));
		}
		if (this.rowsFilled == 0) {
			this.rowStart[0] = 0;
		}
		for (int iii = this.rowsFilled; iii < count; iii++) {
			this.rowStart[iii + 1] = this.rowStart[iii] + rowsOf(this.lines.get(iii));
		}
		this.rowsFilled = count;
	}

	/** @return the number of rows of all the lines */
	private int totalRows() {
		ensureRows();
		return this.rowStart[this.lines.size()];
	}

	/** @return the index of the line that holds a row (clamped), -1 when there is no line */
	private int lineOfRow(final int row) {
		ensureRows();
		if (this.lines.isEmpty()) {
			return -1;
		}
		int low = 0;
		int high = this.lines.size() - 1;
		while (low < high) {
			final int mid = (low + high + 1) >>> 1;
			if (this.rowStart[mid] <= row) {
				low = mid;
			} else {
				high = mid - 1;
			}
		}
		return low;
	}

	/** The mark that says lines came while the user reads the past: a pill over the bottom right. */
	private void drawMark() {
		if (this.stick || this.unread <= 0 || this.size.y() <= 0.0f) {
			return;
		}
		final Style style = getStyle();
		final int state = this.owner.getStyleState();
		final String label = ETranslate.trn("ewol.console.new", this.unread);
		final float pad = px(Math.max(0.0f, style.number("new-padding-x", state, 8.0f)));
		final float padY = px(Math.max(0.0f, style.number("new-padding-y", state, 3.0f)));
		final float width = this.markText.calculateSize(label).x() + 2.0f * pad;
		final float height = this.lineHeightPx + 2.0f * padY;
		final float x = this.size.x() - width - px(SCROLLBAR_WIDTH) - px(BAR_GAP) - padding();
		final float y = padding();
		this.markRect = new float[] { x, y, width, height };
		this.markBack.setColor(style.color("new-color", state, Color.GRAY));
		this.markBack.setPos(new Vector2f(x, y));
		this.markBack.rectangleWidth(new Vector2f(width, height));
		this.markText.setColor(style.color("new-text-color", state, Color.WHITE));
		this.markText.setPos(new Vector2f(x + pad, y + padY));
		this.markText.print(label);
	}

	@Override
	protected void onDraw() {
		this.back.draw();
		this.text.draw();
		this.markBack.draw();
		this.markText.draw();
		super.onDraw();
	}
}
