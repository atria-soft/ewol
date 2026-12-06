package org.atriasoft.ewol.widget;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;

/**
 * The scrolled inside of a {@link TextArea}: it draws the lines that show (the selection, the text, the cursor, the
 * placeholder) and gives the clicks to its text area. It is a {@link ScrollableWidget}: the wheel and the scrollbar
 * (drawn and dragged) are the ones of the lists and the scroll views. It lies inside the border of the text area, over
 * its padding: the scrollbar touches the border, the text is clipped at the frame and keeps the padding as its margin
 * (the scrollbar lies in the right padding, which is the scrollbar's width at least).
 */
final class TextAreaView extends ScrollableWidget {
	/** The width of the cursor, in logical pixels. */
	private static final float CARET_WIDTH = 1.5f;
	/** The room between the text and the scrollbar, in logical pixels. */
	private static final float BAR_GAP = 2.0f;

	private final TextArea owner;
	private final CompositingGC back = new CompositingGC();
	private final CompositingText text = new CompositingText();
	private final CompositingGC caret = new CompositingGC();
	/** The widths of the first characters, NaN until measured; the others in {@link #otherWidths}. */
	private final float[] latinWidths = new float[256];
	private final Map<Character, Float> otherWidths = new HashMap<>();
	/** What the widths were measured with: the font size and the height of the font. */
	private float fontSignature = Float.NaN;
	private int fontSize = -1;
	/** The cursor is to scroll into view at the next drawing. */
	boolean revealCaret = false;
	/** The number of lines the last drawing printed (the test of a big text). */
	int drawnLines = 0;
	/** The placeholder the last drawing printed, translated, null when it printed none (the tests). */
	String drawnPlaceholder = null;

	TextAreaView(final TextArea owner) {
		this.owner = owner;
		// the content never scrolls past its end
		setLimitScrolling(new Vector2f(1.0f, 1.0f));
		this.text.setKerningMode(false);
		Arrays.fill(this.latinWidths, Float.NaN);
	}

	/**
	 * The style of the text area, whatever its name ({@code area.style("MyArea")}): its font size, its selection,
	 * cursor and placeholder colors, and the "track" and "thumb" of the scrollbar.
	 */
	@Override
	public Style getStyle() {
		return this.owner.getStyle();
	}

	// ========================================================================
	// The font
	// ========================================================================

	/**
	 * The width of a character in the font of the text (kerning off: the width of a text is the sum of its
	 * characters, the cursor lands where the text is drawn).
	 * @param value the character
	 * @return its advance, in pixels of the screen
	 */
	float charWidth(final char value) {
		if (value < this.latinWidths.length) {
			float width = this.latinWidths[value];
			if (Float.isNaN(width)) {
				width = this.text.calculateSizeChar(value).x();
				this.latinWidths[value] = width;
			}
			return width;
		}
		final Float known = this.otherWidths.get(value);
		if (known != null) {
			return known;
		}
		final float width = this.text.calculateSizeChar(value).x();
		this.otherWidths.put(value, width);
		return width;
	}

	/** @return the height of a line, in pixels of the screen */
	float lineHeight() {
		return Math.max(1.0f, this.text.getHeight());
	}

	/**
	 * Follow the font of the theme: a new size or a new font measures the characters again and wraps the text again.
	 * @return true when the font changed
	 */
	boolean followFont() {
		final Style style = getStyle();
		final int size = Math.max(0, Math.round(style.number("font-size", this.owner.getStyleState(), 0.0f)));
		if (size != this.fontSize) {
			this.fontSize = size;
			this.text.setFontSize(size);
		}
		final float signature = this.text.getHeight() * 1000.0f + this.text.calculateSizeChar('M').x();
		if (signature == this.fontSignature) {
			return false;
		}
		this.fontSignature = signature;
		Arrays.fill(this.latinWidths, Float.NaN);
		this.otherWidths.clear();
		return true;
	}

	// ========================================================================
	// Geometry (y up: 0 is the bottom of the view)
	// ========================================================================

	private Insets padding() {
		return this.owner.getPaddingPx();
	}

	/** @return the left of the text, unscrolled */
	float textLeft() {
		return padding().left();
	}

	/** @return the right of the text: the right padding, or the scrollbar and a gap when wider */
	float textRight() {
		return this.size.x() - Math.max(padding().right(), px(SCROLLBAR_WIDTH) + px(BAR_GAP));
	}

	/** @return the top of the text */
	float textTop() {
		return this.size.y() - padding().top();
	}

	/** @return the bottom of the text: the bottom padding, or the horizontal scrollbar when the text does not wrap */
	float textBottom() {
		final float bottom = padding().bottom();
		return this.owner.isWrap() ? bottom : Math.max(bottom, px(SCROLLBAR_WIDTH) + px(BAR_GAP));
	}

	/** @return the height the horizontal scrollbar adds under the bottom padding (a text that does not wrap) */
	float bottomExtra() {
		return Math.max(0.0f, textBottom() - padding().bottom());
	}

	/** @return the width the lines wrap at */
	float wrapWidth() {
		return Math.max(1.0f, textRight() - textLeft());
	}

	/** @return the height of the text that shows */
	float visibleHeight() {
		return Math.max(0.0f, textTop() - textBottom());
	}

	/** @return the number of whole lines that show, 1 at least */
	int visibleLines() {
		return Math.max(1, (int) (visibleHeight() / lineHeight()));
	}

	private float contentWidth() {
		return this.owner.model().widest() + px(CARET_WIDTH);
	}

	private float maxScrollY() {
		return Math.max(0.0f, this.owner.model().lineCount() * lineHeight() - visibleHeight());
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

	/** @return the top line that shows (a part of it at least) */
	int firstVisibleLine() {
		return Math.max(0, (int) (this.scrollOrigin.y() / lineHeight()));
	}

	/** @return the vertical scroll, in pixels of the screen (0: the first line at the top) */
	float scrollY() {
		return this.scrollOrigin.y();
	}

	/** @return the horizontal scroll, in pixels of the screen */
	float scrollX() {
		return this.scrollOrigin.x();
	}

	/**
	 * Scroll by a number of lines (Page Up, Page Down).
	 * @param lines the lines, down when positive
	 */
	void scrollLines(final int lines) {
		this.scrollOrigin = this.scrollOrigin.withY(this.scrollOrigin.y() + lines * lineHeight());
		clampScroll();
		requestRedraw();
	}

	/**
	 * The line under a height of the view (above the first line: a negative one, under the last: past the count).
	 * @param relativeY a height in the view, 0 at its bottom
	 * @return the line, not clamped
	 */
	int lineAtY(final float relativeY) {
		return (int) Math.floor((textTop() + this.scrollOrigin.y() - relativeY) / lineHeight());
	}

	private void revealCaretNow() {
		final TextAreaText model = this.owner.model();
		final int caretPos = this.owner.getCaretPosition();
		final int line = model.lineOf(caretPos, this.owner.caretUpstream());
		final float lineHeight = lineHeight();
		float scrollY = this.scrollOrigin.y();
		final float top = line * lineHeight;
		if (top < scrollY) {
			scrollY = top;
		} else if (top + lineHeight > scrollY + visibleHeight()) {
			scrollY = top + lineHeight - visibleHeight();
		}
		float scrollX = this.scrollOrigin.x();
		if (!this.owner.isWrap()) {
			final float x = model.xOf(line, caretPos);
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

	// ========================================================================
	// Layout and input
	// ========================================================================

	@Override
	protected void measure() {
		// the text area gives the size (its rows and its natural width): the view takes what it is given
		// (maxSize is the size of the content in a ScrollableWidget, not the largest size of the widget)
		this.minSize = Vector2f.ZERO;
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		this.owner.followGeometry();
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
		if (event.type() == KeyType.mouse && event.status() == KeyStatus.down) {
			// a press anywhere in the area: an Escape pressed before no longer lets Tab out
			this.owner.forgetEscape();
		}
		// the scrollbar and the wheel first; a press of the left button is the bar's only on the bar drawn
		// (ScrollableWidget takes a strip twice as wide, over the end of the lines)
		final boolean pressOffTheBar = event.type() == KeyType.mouse && event.inputId() == 1
				&& event.status() == KeyStatus.down && !onDrawnBar(relativePosition(event.pos()));
		if (!pressOffTheBar && super.onEventInput(event)) {
			clampScroll();
			return true;
		}
		if (event.type() != KeyType.mouse) {
			return false;
		}
		return this.owner.onViewInput(event, relativePosition(event.pos()));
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

	/** @return what the scrollbar scrolls: the lines and the padding around them */
	private Vector2f scrollRange() {
		final float height = this.owner.model().lineCount() * lineHeight() + (this.size.y() - visibleHeight());
		final float width = this.owner.isWrap() ? this.size.x() : contentWidth() + (this.size.x() - (textRight() - textLeft()));
		return new Vector2f(width, height);
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		this.owner.followGeometry();
		if (this.revealCaret && this.size.y() > 0) {
			this.revealCaret = false;
			revealCaretNow();
		}
		clampScroll();
		this.maxSize = scrollRange();
		this.back.clear();
		this.text.clear();
		this.caret.clear();
		this.drawnLines = 0;
		this.drawnPlaceholder = null;
		final Style style = getStyle();
		final int state = this.owner.getStyleState();
		final float left = textLeft();
		final float right = textRight();
		final float top = textTop();
		final float bottom = textBottom();
		this.text.setClipping(new Vector2f(left, bottom), new Vector2f(right, top));
		final TextAreaText model = this.owner.model();
		if (model.length() == 0) {
			drawPlaceholder(style, state);
		} else {
			drawLines(style, state);
		}
		drawCaret(style, state);
		// the scrollbar
		super.onRegenerateDisplay();
		this.back.flush();
		this.text.flush();
		this.caret.flush();
	}

	/**
	 * The selection on a line: its part of the text, and the line end it takes (a newline, the rest of a wrapped
	 * line), one space wide. The end of a wrapped line is the first character of the next one: a selection starting
	 * there takes nothing of this line.
	 * @return the distances from the start of the line where the painted selection begins and ends, null for none
	 */
	float[] selectionOnLine(final int line, final int selStart, final int selEnd) {
		final TextAreaText model = this.owner.model();
		final int start = model.lineStart(line);
		final int end = start + model.lineText(line).length();
		final int from = Math.max(selStart, start);
		final int to = Math.min(selEnd, end);
		final boolean wrapped = end < model.paragraphEnd(start);
		final boolean takesEnd = (wrapped ? selStart < end : selStart <= end) && selEnd > end;
		if (from >= to && !takesEnd) {
			return null;
		}
		final float xFrom = model.xOf(line, Math.max(from, start));
		float xTo = model.xOf(line, Math.min(to, end));
		if (takesEnd) {
			xTo += charWidth(' ');
		}
		return new float[] { xFrom, xTo };
	}

	private void drawLines(final Style style, final int state) {
		final TextAreaText model = this.owner.model();
		final Color textColor = this.owner.getInheritedTextColor();
		final Color selection = style.color("selection-color", state, Color.OLIVE);
		final Color selectionText = style.color("selection-text-color", state, textColor);
		final float lineHeight = lineHeight();
		final float left = textLeft();
		final float right = textRight();
		final float top = textTop();
		final float bottom = textBottom();
		final float scrollY = this.scrollOrigin.y();
		final float x0 = left - this.scrollOrigin.x();
		final int selStart = this.owner.getSelectionStart();
		final int selEnd = this.owner.getSelectionEnd();
		final int first = firstVisibleLine();
		final int last = Math.min(model.lineCount() - 1, (int) ((scrollY + visibleHeight()) / lineHeight));
		for (int line = first; line <= last; line++) {
			final float lineBottom = Math.round(top + scrollY - (line + 1) * lineHeight);
			final String value = model.lineText(line);
			final int start = model.lineStart(line);
			final int end = start + value.length();
			final int from = Math.max(selStart, start);
			final int to = Math.min(selEnd, end);
			final float[] span = selectionOnLine(line, selStart, selEnd);
			if (span != null) {
				final float xFrom = x0 + span[0];
				final float xTo = x0 + span[1];
				final float clipFrom = Math.max(left, xFrom);
				final float clipTo = Math.min(right, xTo);
				final float yFrom = Math.max(bottom, lineBottom);
				final float yTo = Math.min(top, lineBottom + lineHeight);
				if (clipTo > clipFrom && yTo > yFrom) {
					this.back.setColor(selection);
					this.back.setPos(new Vector2f(clipFrom, yFrom));
					this.back.rectangleWidth(new Vector2f(clipTo - clipFrom, yTo - yFrom));
				}
			}
			if (value.isEmpty()) {
				continue;
			}
			this.drawnLines++;
			if (from < to) {
				// three parts: before, in and after the selection
				this.text.setColor(textColor);
				printPart(line, value, 0, from - start, x0, lineBottom);
				this.text.setColor(selectionText);
				printPart(line, value, from - start, to - start, x0, lineBottom);
				this.text.setColor(textColor);
				printPart(line, value, to - start, value.length(), x0, lineBottom);
			} else {
				this.text.setColor(textColor);
				printPart(line, value, 0, value.length(), x0, lineBottom);
			}
		}
	}

	/**
	 * Print a part of a line. Each run of text starts where the model puts it ({@link TextAreaText#xOf}): the font
	 * draws no tab, the text after a tab starts at its tab stop ({@link TextAreaText#advance}), and the parts of a
	 * selection start where the cursor lands. The font advances by the widths the model measures
	 * ({@link #charWidth}, kerning off), so a run printed from there ends where the model says.
	 * @param line the line
	 * @param value its text
	 * @param from the start of the part, in the line
	 * @param to the end of the part, in the line
	 * @param x0 where the line starts on the screen
	 * @param lineBottom the bottom of the line on the screen
	 */
	private void printPart(final int line, final String value, final int from, final int to, final float x0, final float lineBottom) {
		int runStart = from;
		for (int iii = from; iii <= to; iii++) {
			if (iii < to && value.charAt(iii) != '\t') {
				continue;
			}
			if (iii > runStart) {
				// the run starts where the model puts it: after a tab at its stop, after a part where the cursor lands
				final TextAreaText model = this.owner.model();
				this.text.setPos(new Vector2f(x0 + model.xOf(line, model.lineStart(line) + runStart), lineBottom));
				this.text.print(value.substring(runStart, iii));
			}
			runStart = iii + 1;
		}
	}

	private void drawPlaceholder(final Style style, final int state) {
		final String placeholder = this.owner.getPlaceholder();
		if (placeholder == null || placeholder.isEmpty()) {
			return;
		}
		final String shown = ETranslate.get(placeholder);
		this.drawnPlaceholder = shown;
		final float lineHeight = lineHeight();
		final float top = textTop();
		final float left = textLeft();
		this.text.setColor(style.color("placeholder-color", state, Color.GRAY));
		int line = 0;
		for (final String paragraph : shown.split("\n", -1)) {
			final int[] starts = TextAreaText.wrapStarts(paragraph, wrapWidth(), this::charWidth);
			for (int iii = 0; iii < starts.length; iii++) {
				final int end = iii + 1 < starts.length ? starts[iii + 1] : paragraph.length();
				this.text.setPos(new Vector2f(left, Math.round(top - (line + 1) * lineHeight)));
				this.text.print(paragraph.substring(starts[iii], end));
				line++;
			}
		}
	}

	private void drawCaret(final Style style, final int state) {
		if (!this.owner.isFocused() || this.owner.getSelectionStart() != this.owner.getSelectionEnd()) {
			return;
		}
		final TextAreaText model = this.owner.model();
		final int caretPos = this.owner.getCaretPosition();
		final int line = model.lineOf(caretPos, this.owner.caretUpstream());
		final float lineHeight = lineHeight();
		final float lineBottom = Math.round(textTop() + this.scrollOrigin.y() - (line + 1) * lineHeight);
		final float x = Math.round(textLeft() - this.scrollOrigin.x() + model.xOf(line, caretPos));
		if (lineBottom < textBottom() - 0.5f || lineBottom + lineHeight > textTop() + 0.5f || x < textLeft() - 0.5f
				|| x > textRight() + px(CARET_WIDTH)) {
			return;
		}
		this.caret.setColor(style.color("cursor-color", state, this.owner.getInheritedTextColor()));
		this.caret.setPos(new Vector2f(x, lineBottom));
		this.caret.rectangleWidth(new Vector2f(Math.max(1.0f, px(CARET_WIDTH)), lineHeight));
	}

	@Override
	protected void onDraw() {
		this.back.draw();
		this.text.draw();
		this.caret.draw();
		super.onDraw();
	}
}
