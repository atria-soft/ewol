package org.atriasoft.ewol.widget.code;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.FontFamily;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.resource.font.FontMode;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.widget.FocusCause;
import org.atriasoft.ewol.widget.ScrollableWidget;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;

/**
 * The scrolled inside of a {@link CodeBlock}: the lines that show (the highlighted lines, the selection, the coloured
 * text, the line numbers) and the selection by the pointer and the keys. It is a {@link ScrollableWidget}: the wheel
 * and the scrollbars are the ones of the lists. Only the rows that show are drawn (and coloured: the colours of a
 * line are made when it is first drawn), so a text of 10 000 lines costs what the window shows.
 *
 * <p>A column is one character of the monospace font ({@link CodeText}); a long line scrolls sideways, or wraps by
 * the width of the view ({@link CodeBlock#wrap(boolean)}) in rows of the same number of columns.</p>
 */
final class CodeView extends ScrollableWidget {
	/** The width of the cursor, in logical pixels. */
	private static final float CARET_WIDTH = 1.5f;
	/** The room between the text and the scrollbar, in logical pixels. */
	private static final float BAR_GAP = 2.0f;
	/** The default inner margin of the text, in logical pixels (the {@code code-padding} of the style). */
	private static final float DEFAULT_PADDING = 8.0f;

	private final CodeBlock owner;
	private final CompositingGC back = new CompositingGC();
	private final CompositingText text = new CompositingText();
	private final CompositingText numbers = new CompositingText();
	private final CompositingGC caretGc = new CompositingGC();

	private String fontFamily = null;
	private int fontSize = -1;
	private float cell = 8.0f;
	/** The kinds of token drawn in bold (the theme's {@code token-*-bold}), by ordinal. */
	private final boolean[] bold = new boolean[TokenKind.values().length];
	/** The bold face of the font has the width of the regular one. */
	private boolean boldFits = false;
	private float lineHeightPx = 16.0f;

	/** Where the selection starts and where it ends (the end moves with the cursor): offsets in the text. */
	private int anchor = 0;
	private int caret = 0;
	/** The column Up and Down keep, negative for none. */
	private int goalColumn = -1;
	private boolean dragging = false;
	/** The cursor is to scroll into view at the next drawing. */
	private boolean revealCaret = false;

	/** The first row of each line when the lines wrap, null when they do not (a row is a line). */
	private int[] rowStarts = null;
	private int rowsRevision = -1;
	private int rowsColumns = -1;

	/** The rows the last drawing printed (the test of a big text). */
	int drawnRows = 0;

	CodeView(final CodeBlock owner) {
		this.owner = owner;
		// the content never scrolls past its end
		setLimitScrolling(new Vector2f(1.0f, 1.0f));
		this.text.setKerningMode(false);
		this.numbers.setKerningMode(false);
	}

	/** The style of the code block, whatever its name: its font, its colors, and the "track" and "thumb" of the bars. */
	@Override
	public Style getStyle() {
		return this.owner.getStyle();
	}

	// ========================================================================
	// The font
	// ========================================================================

	/** @return the width of a character of the font, in pixels of the screen */
	float cell() {
		return this.cell;
	}

	/** @return the font family of the text, as followFont last picked it */
	String fontName() {
		return this.fontFamily == null ? "" : this.fontFamily;
	}

	/** @return the size of the font, as followFont last read it */
	int fontPixels() {
		return Math.max(0, this.fontSize);
	}

	/** @return the height of a row, in pixels of the screen */
	float lineHeight() {
		return this.lineHeightPx;
	}

	/**
	 * Follow the font of the theme (the family, the size and the scale): measures the characters again when it changed.
	 * @return true when the font changed
	 */
	boolean followFont() {
		final Style style = getStyle();
		final int size = Math.max(0, Math.round(style.number("font-size", this.owner.getStyleState(), 0.0f)));
		final Object family = getInheritedTextStyle(Theme.FONT_FAMILY_KEY, true);
		final String name = family instanceof final FontFamily fonts ? fonts.pick() : "";
		boolean fontChanged = false;
		if (size != this.fontSize || !name.equals(this.fontFamily)) {
			this.fontSize = size;
			this.fontFamily = name;
			this.text.setFont(name, size);
			this.numbers.setFont(name, size);
			fontChanged = true;
		}
		final float width = Math.max(1.0f, this.text.calculateSizeChar('M').x());
		final float height = Math.max(1.0f, this.text.getHeight());
		if (fontChanged || width != this.cell) {
			// the probe costs a dozen measures and mode switches: only when the font, or what it measures, is another
			this.boldFits = boldKeepsTheWidth();
		}
		if (width == this.cell && height == this.lineHeightPx) {
			return false;
		}
		this.cell = width;
		this.lineHeightPx = height;
		this.rowsRevision = -1;
		return true;
	}

	// ========================================================================
	// Geometry (y up: 0 is the bottom of the view)
	// ========================================================================

	/** @return the inner margin of the text, from the {@code code-padding} of the style */
	float codePadding() {
		return px(Math.max(0.0f, getStyle().number("code-padding", this.owner.getStyleState(), DEFAULT_PADDING)));
	}

	/** @return the width along the right edge the vertical scrollbar may use: nothing else is put there */
	float scrollbarReserve() {
		return px(SCROLLBAR_WIDTH) + scrollbarInset();
	}

	/** @return the width of the gutter, 0 without line numbers */
	float gutterWidth() {
		if (!this.owner.hasLineNumbers()) {
			return 0.0f;
		}
		final int digits = Math.max(2, String.valueOf(this.owner.code().lineCount()).length());
		return digits * this.cell + 2.0f * codePadding();
	}

	/** @return the left of the text, unscrolled */
	float textLeft() {
		return gutterWidth() + codePadding();
	}

	/** @return the right of the text: the right margin, or the scrollbar and a gap when wider */
	float textRight() {
		return this.size.x() - Math.max(codePadding(), px(SCROLLBAR_WIDTH) + px(BAR_GAP));
	}

	/** @return the top of the text */
	float textTop() {
		return this.size.y() - codePadding();
	}

	/** @return the bottom of the text: the bottom margin, or the horizontal scrollbar when the text does not wrap */
	float textBottom() {
		final float bottom = codePadding();
		return this.owner.isWrap() ? bottom : Math.max(bottom, px(SCROLLBAR_WIDTH) + px(BAR_GAP));
	}

	/** @return the height the horizontal scrollbar adds under the bottom margin (a text that does not wrap) */
	float bottomExtra() {
		return Math.max(0.0f, textBottom() - codePadding());
	}

	/** @return the height of the text that shows */
	float visibleHeight() {
		return Math.max(0.0f, textTop() - textBottom());
	}

	/** @return the number of whole rows that show, 1 at least */
	int visibleRows() {
		return Math.max(1, (int) (visibleHeight() / this.lineHeightPx + 0.01f));
	}

	/** @return the number of columns a wrapped row holds, 1 at least */
	int wrapColumns() {
		return Math.max(1, (int) ((textRight() - textLeft()) / this.cell));
	}

	private float contentWidth() {
		return this.owner.code().widest() * this.cell + px(CARET_WIDTH);
	}

	/** Make the first rows of the lines again when the text, the tab width or the width of the view changed. */
	private void followRows() {
		if (!this.owner.isWrap()) {
			this.rowStarts = null;
			return;
		}
		final CodeText code = this.owner.code();
		final int columns = wrapColumns();
		if (this.rowStarts != null && this.rowsRevision == code.revision && this.rowsColumns == columns
				&& this.rowStarts.length == code.lineCount() + 1) {
			return;
		}
		final int[] starts = new int[code.lineCount() + 1];
		int row = 0;
		for (int line = 0; line < code.lineCount(); line++) {
			starts[line] = row;
			row += Math.max(1, (code.width(line) + columns - 1) / columns);
		}
		starts[code.lineCount()] = row;
		this.rowStarts = starts;
		this.rowsRevision = code.revision;
		this.rowsColumns = columns;
	}

	/** @return the number of rows of the text */
	int totalRows() {
		followRows();
		return this.rowStarts == null ? this.owner.code().lineCount() : this.rowStarts[this.owner.code().lineCount()];
	}

	/** @return the first row of a line */
	int rowOfLine(final int line) {
		followRows();
		return this.rowStarts == null ? line : this.rowStarts[line];
	}

	/** @return the line a row belongs to */
	int lineOfRow(final int row) {
		followRows();
		if (this.rowStarts == null) {
			return row;
		}
		int low = 0;
		int high = this.owner.code().lineCount() - 1;
		while (low < high) {
			final int mid = (low + high + 1) >>> 1;
			if (this.rowStarts[mid] <= row) {
				low = mid;
			} else {
				high = mid - 1;
			}
		}
		return low;
	}

	private float maxScrollY() {
		return Math.max(0.0f, totalRows() * this.lineHeightPx - visibleHeight());
	}

	private float maxScrollX() {
		if (this.owner.isWrap()) {
			return 0.0f;
		}
		return Math.max(0.0f, contentWidth() - (textRight() - textLeft()));
	}

	private void clampScroll() {
		this.scrollOrigin = new Vector2f(Math.max(0.0f, Math.min(this.scrollOrigin.x(), maxScrollX())),
				Math.max(0.0f, Math.min(this.scrollOrigin.y(), maxScrollY())));
	}

	/** @return the top row that shows (a part of it at least) */
	int firstVisibleRow() {
		return Math.max(0, (int) (this.scrollOrigin.y() / this.lineHeightPx));
	}

	/** @return the vertical scroll, in pixels of the screen (0: the first row at the top) */
	float scrollY() {
		return this.scrollOrigin.y();
	}

	/** @return the horizontal scroll, in pixels of the screen */
	float scrollX() {
		return this.scrollOrigin.x();
	}

	/**
	 * Scroll to put a line at the top of the view.
	 * @param line the line, 0 for the first
	 */
	void scrollToLine(final int line) {
		final int clamped = Math.max(0, Math.min(line, this.owner.code().lineCount() - 1));
		this.scrollOrigin = this.scrollOrigin.withY(rowOfLine(clamped) * this.lineHeightPx);
		clampScroll();
		requestRedraw();
	}

	/**
	 * Scroll by a number of rows (Page Up, Page Down).
	 * @param rows the rows, down when positive
	 */
	void scrollRows(final int rows) {
		this.scrollOrigin = this.scrollOrigin.withY(this.scrollOrigin.y() + rows * this.lineHeightPx);
		clampScroll();
		requestRedraw();
	}

	/** Go back to the top and the left: a new text. */
	void showTop() {
		this.scrollOrigin = Vector2f.ZERO;
		requestRedraw();
	}

	// ========================================================================
	// Selection
	// ========================================================================

	int selectionStart() {
		return Math.min(this.anchor, this.caret);
	}

	int selectionEnd() {
		return Math.max(this.anchor, this.caret);
	}

	boolean hasSelection() {
		return this.anchor != this.caret;
	}

	/**
	 * Select a part of the text (or place the cursor, {@code start == end}), and scroll it into view.
	 * @param start the offset the selection starts at
	 * @param end the offset it ends at (the cursor)
	 */
	void select(final int start, final int end) {
		final int length = this.owner.code().length();
		this.anchor = Math.max(0, Math.min(start, length));
		this.caret = Math.max(0, Math.min(end, length));
		this.goalColumn = -1;
		this.revealCaret = true;
		requestRedraw();
	}

	/** Forget the selection and go to the top: a new text. */
	void resetSelection() {
		this.anchor = 0;
		this.caret = 0;
		this.goalColumn = -1;
		this.dragging = false;
	}

	/** The text was changed under the selection: it keeps to the text. */
	void clampSelection() {
		final int length = this.owner.code().length();
		this.anchor = Math.min(this.anchor, length);
		this.caret = Math.min(this.caret, length);
	}

	private void moveCaret(final int offset, final boolean extend) {
		this.caret = Math.max(0, Math.min(offset, this.owner.code().length()));
		if (!extend) {
			this.anchor = this.caret;
		}
		this.revealCaret = true;
		requestRedraw();
	}

	/**
	 * A key that moves the cursor: the arrows, Home, End, Page Up and Page Down, with Shift to select and Ctrl for the
	 * word or the whole text.
	 * @param key the key
	 * @param control Ctrl is held
	 * @param shift Shift is held
	 * @return true when the key is one of these
	 */
	boolean navigate(final KeyKeyboard key, final boolean control, final boolean shift) {
		final CodeText code = this.owner.code();
		final int line = code.lineOf(this.caret);
		final boolean selected = hasSelection();
		switch (key) {
			case LEFT -> {
				this.goalColumn = -1;
				if (!shift && selected && !control) {
					moveCaret(selectionStart(), false);
				} else {
					moveCaret(control ? previousWord() : this.caret - 1, shift);
				}
			}
			case RIGHT -> {
				this.goalColumn = -1;
				if (!shift && selected && !control) {
					moveCaret(selectionEnd(), false);
				} else {
					moveCaret(control ? nextWord() : this.caret + 1, shift);
				}
			}
			case UP -> moveLines(-1, shift);
			case DOWN -> moveLines(1, shift);
			case PAGE_UP -> {
				final int rows = visibleRows();
				scrollRows(-rows);
				moveLines(-rows, shift);
			}
			case PAGE_DOWN -> {
				final int rows = visibleRows();
				scrollRows(rows);
				moveLines(rows, shift);
			}
			case START -> {
				this.goalColumn = -1;
				moveCaret(control ? 0 : code.lineStart(line), shift);
			}
			case END -> {
				this.goalColumn = -1;
				moveCaret(control ? code.length() : code.lineEnd(line), shift);
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	private void moveLines(final int lines, final boolean shift) {
		final CodeText code = this.owner.code();
		final int line = code.lineOf(this.caret);
		if (this.goalColumn < 0) {
			this.goalColumn = code.columnOfIndex(line, this.caret - code.lineStart(line));
		}
		final int goal = this.goalColumn;
		final int target = line + lines;
		if (target < 0) {
			moveCaret(0, shift);
		} else if (target >= code.lineCount()) {
			moveCaret(code.length(), shift);
		} else {
			moveCaret(code.lineStart(target) + code.indexAtColumn(target, goal), shift);
		}
		this.goalColumn = goal;
	}

	private static boolean isWordChar(final char value) {
		return Character.isLetterOrDigit(value) || value == '_';
	}

	private int previousWord() {
		final String text = this.owner.code().text();
		int pos = this.caret;
		while (pos > 0 && !isWordChar(text.charAt(pos - 1))) {
			pos--;
		}
		while (pos > 0 && isWordChar(text.charAt(pos - 1))) {
			pos--;
		}
		return pos;
	}

	private int nextWord() {
		final String text = this.owner.code().text();
		int pos = this.caret;
		while (pos < text.length() && !isWordChar(text.charAt(pos))) {
			pos++;
		}
		while (pos < text.length() && isWordChar(text.charAt(pos))) {
			pos++;
		}
		return pos;
	}

	// ========================================================================
	// Layout and input
	// ========================================================================

	@Override
	protected void measure() {
		// the code block gives the size (its rows and its natural width): the view takes what it is given
		this.minSize = Vector2f.ZERO;
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		followFont();
		requestRedraw();
	}

	@Override
	protected float scrollbarInset() {
		// clear of the round corners of the frame
		return px(1.0f);
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		this.maxSize = scrollRange();
		// the scrollbar and the wheel first; a press of the left button is the bar's only on the bar drawn
		final boolean pressOffTheBar = event.type() == KeyType.mouse && event.inputId() == 1
				&& event.status() == KeyStatus.down && !onDrawnBar(relativePosition(event.pos()));
		if (!pressOffTheBar && super.onEventInput(event)) {
			clampScroll();
			return true;
		}
		if (event.type() != KeyType.mouse) {
			return false;
		}
		return onPointer(event, relativePosition(event.pos()));
	}

	/**
	 * @param pos a point of the view, from its bottom left corner
	 * @return whether it is on a scrollbar drawn: the vertical one along the right edge, the horizontal one along the
	 *         bottom (a text that does not wrap)
	 */
	boolean onDrawnBar(final Vector2f pos) {
		final float inset = scrollbarInset();
		final float bar = px(SCROLLBAR_WIDTH);
		final boolean vertical = this.size.y() < this.maxSize.y() || this.scrollOrigin.y() != 0;
		final boolean horizontal = this.size.x() < this.maxSize.x() || this.scrollOrigin.x() != 0;
		return vertical && pos.x() >= this.size.x() - inset - bar || horizontal && pos.y() <= inset + bar;
	}

	/** @return what the scrollbar scrolls: the rows and the margins around them */
	private Vector2f scrollRange() {
		final float height = totalRows() * this.lineHeightPx + (this.size.y() - visibleHeight());
		final float width = this.owner.isWrap() ? this.size.x() : contentWidth() + (this.size.x() - (textRight() - textLeft()));
		return new Vector2f(width, height);
	}

	/** A click or a drag in the view (the scrollbar and the wheel took theirs): the selection follows the pointer. */
	private boolean onPointer(final EventInput event, final Vector2f relative) {
		if (event.inputId() != 1) {
			return false;
		}
		final KeyStatus status = event.status();
		final CodeText code = this.owner.code();
		if (status == KeyStatus.down) {
			this.owner.requestFocus(FocusCause.POINTER);
			final boolean shift = event.specialKey() != null && event.specialKey().getShift();
			this.goalColumn = -1;
			moveCaret(offsetAt(relative), shift);
			this.dragging = true;
			return true;
		}
		if (status == KeyStatus.move) {
			if (!this.dragging) {
				return false;
			}
			if (relative.y() > textTop()) {
				scrollRows(-1);
			} else if (relative.y() < textBottom()) {
				scrollRows(1);
			}
			moveCaret(offsetAt(relative), true);
			return true;
		}
		if (status == KeyStatus.up || status == KeyStatus.upAfter) {
			this.dragging = false;
			return true;
		}
		if (status == KeyStatus.pressDouble) {
			final int line = code.lineOf(this.caret);
			final String raw = code.raw(line);
			final int start = this.caret - code.lineStart(line);
			int from = Math.min(start, raw.length());
			int to = from;
			while (from > 0 && isWordChar(raw.charAt(from - 1))) {
				from--;
			}
			while (to < raw.length() && isWordChar(raw.charAt(to))) {
				to++;
			}
			if (from < to) {
				select(code.lineStart(line) + from, code.lineStart(line) + to);
			}
			return true;
		}
		if (status == KeyStatus.pressTriple) {
			final int line = code.lineOf(this.caret);
			select(code.lineStart(line), code.lineEnd(line));
			return true;
		}
		return status == KeyStatus.pressSingle;
	}

	/** @return the offset of the text under a point of the view (past the ends of the text: its ends) */
	int offsetAt(final Vector2f relative) {
		final CodeText code = this.owner.code();
		final int row = (int) Math.floor((textTop() + this.scrollOrigin.y() - relative.y()) / this.lineHeightPx);
		if (row < 0) {
			return 0;
		}
		if (row >= totalRows()) {
			return code.length();
		}
		final int line = lineOfRow(row);
		final int sub = row - rowOfLine(line);
		final float x = relative.x() - textLeft() + this.scrollOrigin.x();
		final boolean wrap = this.owner.isWrap();
		final int inRow = wrap ? Math.min(wrapColumns(), Math.max(0, (int) Math.round(x / this.cell))) : Math.max(0, (int) Math.round(x / this.cell));
		final int column = inRow + sub * (wrap ? wrapColumns() : 0);
		return code.lineStart(line) + code.indexAtColumn(line, column);
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	private void revealCaretNow() {
		final CodeText code = this.owner.code();
		final int line = code.lineOf(this.caret);
		final int column = code.columnOfIndex(line, this.caret - code.lineStart(line));
		final boolean wrap = this.owner.isWrap();
		final int columns = wrapColumns();
		final int sub = wrap ? Math.min(column / columns, Math.max(0, rowsOfLine(line) - 1)) : 0;
		final float top = (rowOfLine(line) + sub) * this.lineHeightPx;
		float scrollY = this.scrollOrigin.y();
		if (top < scrollY) {
			scrollY = top;
		} else if (top + this.lineHeightPx > scrollY + visibleHeight()) {
			scrollY = top + this.lineHeightPx - visibleHeight();
		}
		float scrollX = this.scrollOrigin.x();
		if (!wrap) {
			final float x = column * this.cell;
			final float room = textRight() - textLeft();
			final float margin = Math.min(room * 0.25f, px(30.0f));
			if (x < scrollX) {
				scrollX = Math.max(0.0f, x - margin);
			} else if (x + px(CARET_WIDTH) > scrollX + room) {
				scrollX = x + px(CARET_WIDTH) - room + margin;
			}
		}
		this.scrollOrigin = new Vector2f(scrollX, scrollY);
	}

	private int rowsOfLine(final int line) {
		return rowOfLine(line + 1 <= this.owner.code().lineCount() ? line + 1 : line) - rowOfLine(line);
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		followFont();
		followRows();
		if (this.revealCaret && this.size.y() > 0) {
			this.revealCaret = false;
			revealCaretNow();
		}
		clampScroll();
		this.maxSize = scrollRange();
		this.back.clear();
		this.text.clear();
		this.numbers.clear();
		this.caretGc.clear();
		this.drawnRows = 0;
		final CodeText code = this.owner.code();
		final float left = textLeft();
		final float right = textRight();
		final float top = textTop();
		final float bottom = textBottom();
		this.text.setClipping(new Vector2f(left, bottom), new Vector2f(right, top));
		this.numbers.setClipping(new Vector2f(0.0f, bottom), new Vector2f(left, top));
		drawRows();
		drawCaret();
		// the scrollbar
		super.onRegenerateDisplay();
		this.back.flush();
		this.text.flush();
		this.numbers.flush();
		this.caretGc.flush();
	}

	private void drawRows() {
		final CodeText code = this.owner.code();
		final Style style = getStyle();
		final int state = this.owner.getStyleState();
		final Color plain = this.owner.getInheritedTextColor();
		final TokenKind[] kinds = TokenKind.values();
		final Color[] colours = new Color[kinds.length];
		for (int iii = 0; iii < kinds.length; iii++) {
			colours[iii] = kinds[iii].styleKey() == null ? plain : style.color(kinds[iii].styleKey(), state, plain);
		}
		for (int iii = 0; iii < kinds.length; iii++) {
			this.bold[iii] = kinds[iii].boldKey() != null && style.bool(kinds[iii].boldKey(), state, false);
		}
		final Color selection = style.color("selection-color", state, Color.OLIVE);
		final Color highlight = style.color("highlight-color", state, Color.NONE);
		final Color gutterBack = style.color("gutter-color", state, Color.NONE);
		final Color gutterLine = style.color("gutter-line-color", state, Color.NONE);
		final Color numberColour = style.color("line-number-color", state, plain);
		final Color numberActive = style.color("line-number-active-color", state, plain);
		final float lineHeight = this.lineHeightPx;
		final float left = textLeft();
		final float right = textRight();
		final float top = textTop();
		final float bottom = textBottom();
		final float gutter = gutterWidth();
		final boolean wrap = this.owner.isWrap();
		final int columns = wrap ? wrapColumns() : Integer.MAX_VALUE;
		final float scrollY = this.scrollOrigin.y();
		final float scrollX = this.scrollOrigin.x();
		final int selStart = selectionStart();
		final int selEnd = selectionEnd();
		if (gutter > 0.0f) {
			this.back.setColor(gutterBack);
			this.back.setPos(new Vector2f(0.0f, 0.0f));
			this.back.rectangleWidth(new Vector2f(gutter, this.size.y()));
			this.back.setColor(gutterLine);
			this.back.setPos(new Vector2f(gutter - Math.max(1.0f, px(1.0f)), 0.0f));
			this.back.rectangleWidth(new Vector2f(Math.max(1.0f, px(1.0f)), this.size.y()));
		}
		final int total = totalRows();
		final int first = firstVisibleRow();
		final int last = Math.min(total - 1, (int) ((scrollY + visibleHeight()) / lineHeight));
		int line = first <= last ? lineOfRow(first) : 0;
		for (int row = first; row <= last; row++) {
			while (line + 1 < code.lineCount() && rowOfLine(line + 1) <= row) {
				line++;
			}
			final int sub = row - rowOfLine(line);
			final float rowBottom = Math.round(top + scrollY - (row + 1) * lineHeight);
			final CodeText.Line made = code.line(line);
			this.drawnRows++;
			final float yFrom = Math.max(bottom, rowBottom);
			final float yTo = Math.min(top, rowBottom + lineHeight);
			final boolean marked = this.owner.isHighlighted(line);
			if (marked) {
				this.back.setColor(highlight);
				this.back.setPos(new Vector2f(0.0f, yFrom));
				this.back.rectangleWidth(new Vector2f(this.size.x(), yTo - yFrom));
			}
			final int rowFrom = wrap ? sub * columns : 0;
			final int rowTo = wrap ? rowFrom + columns : Integer.MAX_VALUE;
			final float x0 = left - scrollX - rowFrom * this.cell;
			// the selection
			final int[] span = selectionOnLine(line, selStart, selEnd);
			if (span != null && yTo > yFrom) {
				final int from = Math.max(span[0], rowFrom);
				final int to = Math.min(span[1], wrap ? rowTo : Integer.MAX_VALUE);
				if (to > from) {
					final float xFrom = Math.max(left, x0 + from * this.cell);
					final float xTo = Math.min(right, x0 + to * this.cell);
					if (xTo > xFrom) {
						this.back.setColor(selection);
						this.back.setPos(new Vector2f(xFrom, yFrom));
						this.back.rectangleWidth(new Vector2f(xTo - xFrom, yTo - yFrom));
					}
				}
			}
			// the line number (the first row of a line)
			if (gutter > 0.0f && sub == 0) {
				final String number = String.valueOf(line + 1);
				this.numbers.setColor(marked ? numberActive : numberColour);
				this.numbers.setPos(new Vector2f(gutter - codePadding() - number.length() * this.cell, rowBottom));
				this.numbers.print(number);
			}
			// the text of the row
			drawRow(made, rowFrom, rowTo, scrollX, x0, rowBottom, plain, colours);
		}
	}

	/**
	 * The selection on a line: the columns it covers, one more when it takes the end of the line (a newline).
	 * @return the first and the last column (excluded), null for none
	 */
	private int[] selectionOnLine(final int line, final int selStart, final int selEnd) {
		if (selStart == selEnd) {
			return null;
		}
		final CodeText code = this.owner.code();
		final int start = code.lineStart(line);
		final int end = code.lineEnd(line);
		if (selEnd <= start || selStart > end) {
			return null;
		}
		final int from = Math.max(selStart, start);
		final int to = Math.min(selEnd, end);
		final boolean takesEnd = selEnd > end && line < code.lineCount() - 1;
		if (from >= to && !takesEnd) {
			return null;
		}
		final int columnFrom = code.columnOfIndex(line, from - start);
		final int columnTo = code.columnOfIndex(line, to - start) + (takesEnd ? 1 : 0);
		return new int[] { columnFrom, columnTo };
	}

	private void drawRow(final CodeText.Line made, final int rowFrom, final int rowTo, final float scrollX, final float x0,
			final float rowBottom, final Color plain, final Color[] colours) {
		final String display = made.display();
		int from = rowFrom;
		int to = Math.min(rowTo, display.length());
		if (!this.owner.isWrap()) {
			// only the columns that show: a very long line costs what the window shows of it
			from = Math.max(from, (int) Math.floor(scrollX / this.cell) - 1);
			to = Math.min(to, (int) Math.ceil((scrollX + (textRight() - textLeft())) / this.cell) + 1);
		}
		if (from >= to) {
			return;
		}
		int pos = from;
		for (final CodeToken token : made.tokens()) {
			if (token.end() <= pos) {
				continue;
			}
			if (token.start() >= to) {
				break;
			}
			if (token.start() > pos) {
				printRun(display, pos, token.start(), x0, rowBottom, plain, false);
			}
			final int start = Math.max(token.start(), pos);
			final int end = Math.min(token.end(), to);
			printRun(display, start, end, x0, rowBottom, colours[token.kind().ordinal()],
						this.bold[token.kind().ordinal()]);
			pos = end;
		}
		if (pos < to) {
			printRun(display, pos, to, x0, rowBottom, plain, false);
		}
	}

	/**
	 * Print a run of one colour. A bold run takes the bold face of the font when it has the width of the regular one
	 * (the columns keep their place), else it is printed twice, the second time one pixel to the right.
	 */
	private void printRun(final String display, final int from, final int to, final float x0, final float rowBottom,
			final Color colour, final boolean bold) {
		if (to <= from) {
			return;
		}
		final String run = display.substring(from, to);
		if (run.isBlank()) {
			return;
		}
		final float x = x0 + from * this.cell;
		this.text.setColor(colour);
		if (!bold) {
			this.text.setPos(new Vector2f(x, rowBottom));
			this.text.print(run);
			return;
		}
		if (this.boldFits) {
			this.text.setFontMode(FontMode.BOLD);
			this.text.setPos(new Vector2f(x, rowBottom));
			this.text.print(run);
			this.text.setFontMode(FontMode.REGULAR);
			return;
		}
		this.text.setPos(new Vector2f(x, rowBottom));
		this.text.print(run);
		this.text.setPos(new Vector2f(x + Math.max(1.0f, px(1.0f)), rowBottom));
		this.text.print(run);
	}

	/**
	 * Whether the bold face of the font keeps the width of the regular one, on a few letters of different widths in
	 * a proportional font: a monospace font with its bold face does.
	 */
	private boolean boldKeepsTheWidth() {
		final String probes = "Mi.l W";
		for (int iii = 0; iii < probes.length(); iii++) {
			this.text.setFontMode(FontMode.REGULAR);
			final float regular = this.text.calculateSizeChar(probes.charAt(iii)).x();
			this.text.setFontMode(FontMode.BOLD);
			final float bolder = this.text.calculateSizeChar(probes.charAt(iii)).x();
			if (Math.abs(regular - bolder) > 0.01f) {
				this.text.setFontMode(FontMode.REGULAR);
				return false;
			}
		}
		this.text.setFontMode(FontMode.REGULAR);
		return true;
	}

	/** @return true when the theme draws this kind of token in bold (known after a first draw) */
	boolean isBold(final TokenKind kind) {
		return this.bold[kind.ordinal()];
	}

	/** @return true when the bold runs use the bold face of the font, false when they are printed twice */
	boolean boldUsesTheFace() {
		return this.boldFits;
	}

	private void drawCaret() {
		if (!this.owner.isFocused() || hasSelection() || this.owner.code().lineCount() == 0) {
			return;
		}
		final CodeText code = this.owner.code();
		final int line = code.lineOf(this.caret);
		final int column = code.columnOfIndex(line, this.caret - code.lineStart(line));
		final boolean wrap = this.owner.isWrap();
		final int columns = wrapColumns();
		final int sub = wrap ? Math.min(column / columns, Math.max(0, rowsOfLine(line) - 1)) : 0;
		final int row = rowOfLine(line) + sub;
		final float rowBottom = Math.round(textTop() + this.scrollOrigin.y() - (row + 1) * this.lineHeightPx);
		final float x = Math.round(textLeft() - this.scrollOrigin.x() + (column - sub * (wrap ? columns : 0)) * this.cell);
		if (rowBottom < textBottom() - 0.5f || rowBottom + this.lineHeightPx > textTop() + 0.5f || x < textLeft() - 0.5f
				|| x > textRight() + px(CARET_WIDTH)) {
			return;
		}
		this.caretGc.setColor(getStyle().color("cursor-color", this.owner.getStyleState(), this.owner.getInheritedTextColor()));
		this.caretGc.setPos(new Vector2f(x, rowBottom));
		this.caretGc.rectangleWidth(new Vector2f(Math.max(1.0f, px(CARET_WIDTH)), this.lineHeightPx));
	}

	@Override
	protected void onDraw() {
		this.back.draw();
		this.text.draw();
		this.numbers.draw();
		this.caretGc.draw();
		super.onDraw();
	}
}
