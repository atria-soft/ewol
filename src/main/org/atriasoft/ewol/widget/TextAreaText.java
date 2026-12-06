package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The text of a {@link TextArea} and its lines: the paragraphs (the text cut at its {@code \n}) and, in each, where the
 * lines the wrap makes start. An edit wraps again the paragraphs it touched alone; a new width (or a new font) wraps
 * them all. The positions are the ones of the whole text (a {@code \n} counts one); a line is a line on the screen
 * (a visual line), counted from 0 at the top.
 */
final class TextAreaText implements CharSequence {
	/** The width of a character in the font of the text, in pixels of the screen. */
	interface Widths {
		/**
		 * @param value a character
		 * @return its advance
		 */
		float of(char value);
	}

	/** The spaces between two tab stops: a tab goes to the next one (TextArea.insertsTabs). */
	static final int TAB_SIZE = 4;

	/**
	 * The advance of a character at a distance from the start of its line: its width, a tab the room to the next tab
	 * stop (every {@link #TAB_SIZE} spaces from the start of the line).
	 * @param widths the widths of the characters
	 * @param value the character
	 * @param x where it starts, from the start of the line
	 * @return its advance
	 */
	static float advance(final Widths widths, final char value, final float x) {
		if (value != '\t') {
			return widths.of(value);
		}
		final float stop = TAB_SIZE * widths.of(' ');
		if (stop <= 0.0f) {
			return 0.0f;
		}
		// a stop the text reaches exactly is passed: a tab always moves
		return (float) (Math.floor(x / stop + 1e-4) + 1.0) * stop - x;
	}

	/** A paragraph: its text, where its lines start (0 first), its width when it is not wrapped. */
	private static final class Paragraph {
		final String text;
		/** The starts of its lines, in the paragraph; null while it is to wrap. */
		int[] starts = null;
		/** The width of the whole paragraph on one line. */
		float width = 0.0f;

		Paragraph(final String text) {
			this.text = text;
		}
	}

	private static final int[] ONE_LINE = { 0 };

	private final List<Paragraph> paragraphs = new ArrayList<>();
	private final Widths widths;
	/** The width the lines wrap at, 0 or less for no wrap. */
	private float wrapWidth = 0.0f;
	/** Some paragraph waits to be wrapped. */
	private boolean toWrap = true;
	/** The offsets and the first lines of the paragraphs are to compute again. */
	private boolean indexDirty = true;
	private int[] paragraphOffset = new int[0];
	private int[] paragraphFirstLine = new int[0];
	private int lineCount = 1;
	private int length = 0;
	private float widest = 0.0f;
	/** The paragraphs measured and wrapped so far (the tests: a key wraps its paragraph only). */
	int paragraphsWrapped = 0;
	/** The whole text, built when asked, dropped by an edit. */
	private String joined = "";

	TextAreaText(final Widths widths) {
		this.widths = widths;
		this.paragraphs.add(new Paragraph(""));
	}

	/**
	 * Replace the whole text.
	 * @param text the text, with {@code \n} line ends
	 */
	void setText(final String text) {
		this.paragraphs.clear();
		for (final String part : text.split("\n", -1)) {
			this.paragraphs.add(new Paragraph(part));
		}
		this.joined = text;
		this.toWrap = true;
		this.indexDirty = true;
	}

	/** @return the whole text */
	String getText() {
		if (this.joined == null) {
			final StringBuilder out = new StringBuilder(length());
			for (int iii = 0; iii < this.paragraphs.size(); iii++) {
				if (iii > 0) {
					out.append('\n');
				}
				out.append(this.paragraphs.get(iii).text);
			}
			this.joined = out.toString();
		}
		return this.joined;
	}

	/** @return the number of characters, the line ends counted */
	@Override
	public int length() {
		index();
		return this.length;
	}

	@Override
	public CharSequence subSequence(final int start, final int end) {
		return substring(start, end);
	}

	@Override
	public String toString() {
		return getText();
	}

	/**
	 * A part of the text.
	 * @param start the first position
	 * @param end the position after the last one
	 * @return the text between
	 */
	String substring(final int start, final int end) {
		if (start >= end) {
			return "";
		}
		final int first = paragraphOf(start);
		final int last = paragraphOf(end);
		if (first == last) {
			final int base = this.paragraphOffset[first];
			return this.paragraphs.get(first).text.substring(start - base, end - base);
		}
		return getText().substring(start, end);
	}

	/**
	 * The character at a position ({@code \n} at the end of a paragraph).
	 * @param pos a position before the length
	 * @return the character
	 */
	@Override
	public char charAt(final int pos) {
		final int paragraph = paragraphOf(pos);
		final String text = this.paragraphs.get(paragraph).text;
		final int column = pos - this.paragraphOffset[paragraph];
		return column < text.length() ? text.charAt(column) : '\n';
	}

	/**
	 * Replace a part of the text: the paragraphs it touches are wrapped again, the others are kept.
	 * @param start the first position replaced
	 * @param end the position after the last one replaced
	 * @param insert the new text, with {@code \n} line ends
	 */
	void replace(final int start, final int end, final String insert) {
		final int first = paragraphOf(start);
		final int last = paragraphOf(end);
		final String head = this.paragraphs.get(first).text.substring(0, start - this.paragraphOffset[first]);
		final String tail = this.paragraphs.get(last).text.substring(end - this.paragraphOffset[last]);
		final String[] parts = (head + insert + tail).split("\n", -1);
		final List<Paragraph> replaced = this.paragraphs.subList(first, last + 1);
		replaced.clear();
		final List<Paragraph> added = new ArrayList<>(parts.length);
		for (final String part : parts) {
			added.add(new Paragraph(part));
		}
		this.paragraphs.addAll(first, added);
		this.joined = null;
		this.toWrap = true;
		this.indexDirty = true;
	}

	/**
	 * The width the lines wrap at: a new one wraps every paragraph again.
	 * @param width the width, 0 or less for no wrap (a paragraph is one line)
	 */
	void setWrapWidth(final float width) {
		final float value = Math.max(0.0f, width);
		if (value == this.wrapWidth) {
			return;
		}
		this.wrapWidth = value;
		invalidateWrap();
	}

	/** Wrap every paragraph again (the font changed: the widths of the characters too). */
	void invalidateWrap() {
		for (final Paragraph paragraph : this.paragraphs) {
			paragraph.starts = null;
		}
		this.toWrap = true;
		this.indexDirty = true;
	}

	/** @return the number of lines on the screen, 1 at least */
	int lineCount() {
		index();
		return this.lineCount;
	}

	/** @return the width of the widest paragraph on one line (the room a text not wrapped needs) */
	float widest() {
		index();
		return this.widest;
	}

	/**
	 * The line of a position.
	 * @param pos a position, 0 to the length
	 * @param upstream at the place where a wrapped line goes on, the end of the line above rather than the start of
	 *        the line below
	 * @return the line
	 */
	int lineOf(final int pos, final boolean upstream) {
		final int paragraph = paragraphOf(pos);
		final int column = pos - this.paragraphOffset[paragraph];
		final int[] starts = this.paragraphs.get(paragraph).starts;
		int line = Arrays.binarySearch(starts, column);
		if (line < 0) {
			line = -line - 2;
		} else if (upstream && line > 0) {
			line--;
		}
		return this.paragraphFirstLine[paragraph] + line;
	}

	/**
	 * @param line a line
	 * @return the position of its first character
	 */
	int lineStart(final int line) {
		final int paragraph = paragraphOfLine(line);
		return this.paragraphOffset[paragraph] + this.paragraphs.get(paragraph).starts[line - this.paragraphFirstLine[paragraph]];
	}

	/**
	 * @param line a line
	 * @return the position after its last character: the start of the line below when the paragraph goes on, its
	 *         {@code \n} else
	 */
	int lineEnd(final int line) {
		final int paragraph = paragraphOfLine(line);
		final Paragraph value = this.paragraphs.get(paragraph);
		final int index = line - this.paragraphFirstLine[paragraph];
		final int end = index + 1 < value.starts.length ? value.starts[index + 1] : value.text.length();
		return this.paragraphOffset[paragraph] + end;
	}

	/**
	 * @param line a line
	 * @return true when the paragraph goes on in the line below (the line was wrapped)
	 */
	boolean isWrapped(final int line) {
		final int paragraph = paragraphOfLine(line);
		return line - this.paragraphFirstLine[paragraph] + 1 < this.paragraphs.get(paragraph).starts.length;
	}

	/**
	 * @param line a line
	 * @return its text
	 */
	String lineText(final int line) {
		final int paragraph = paragraphOfLine(line);
		final int base = this.paragraphOffset[paragraph];
		return this.paragraphs.get(paragraph).text.substring(lineStart(line) - base, lineEnd(line) - base);
	}

	/**
	 * @param pos a position
	 * @return the position of the start of its paragraph
	 */
	int paragraphStart(final int pos) {
		return this.paragraphOffset[paragraphOf(pos)];
	}

	/**
	 * @param pos a position
	 * @return the position of the end of its paragraph (its {@code \n}, or the end of the text)
	 */
	int paragraphEnd(final int pos) {
		final int paragraph = paragraphOf(pos);
		return this.paragraphOffset[paragraph] + this.paragraphs.get(paragraph).text.length();
	}

	/**
	 * The distance from the start of a line to a position in it.
	 * @param line the line
	 * @param pos a position in it
	 * @return the width of the text between
	 */
	float xOf(final int line, final int pos) {
		final String text = lineText(line);
		final int count = Math.max(0, Math.min(text.length(), pos - lineStart(line)));
		float out = 0.0f;
		for (int iii = 0; iii < count; iii++) {
			out += advance(this.widths, text.charAt(iii), out);
		}
		return out;
	}

	/**
	 * The position nearest to a distance from the start of a line (a click, Up and Down).
	 * @param line the line
	 * @param x the distance from the start of the line
	 * @return the position, between the start and the end of the line
	 */
	int offsetAt(final int line, final float x) {
		final String text = lineText(line);
		final int start = lineStart(line);
		float at = 0.0f;
		int iii = 0;
		while (iii < text.length()) {
			// a character of two chars (an emoji) is one: never a position between its halves
			final int count = unitLength(text, iii);
			final float width = unitWidth(text, iii, count, this.widths, at);
			if (x < at + width * 0.5f) {
				return start + iii;
			}
			at += width;
			iii += count;
		}
		return start + text.length();
	}

	/** @return 2 for the high half of a surrogate pair at {@code pos}, else 1 */
	private static int unitLength(final String text, final int pos) {
		return Character.isHighSurrogate(text.charAt(pos)) && pos + 1 < text.length()
				&& Character.isLowSurrogate(text.charAt(pos + 1)) ? 2 : 1;
	}

	private static float unitWidth(final String text, final int pos, final int count, final Widths widths, final float x) {
		float out = 0.0f;
		for (int iii = pos; iii < pos + count; iii++) {
			out += advance(widths, text.charAt(iii), x + out);
		}
		return out;
	}

	private int paragraphOf(final int pos) {
		index();
		int found = Arrays.binarySearch(this.paragraphOffset, Math.max(0, Math.min(pos, this.length)));
		if (found < 0) {
			found = -found - 2;
		}
		return Math.max(0, found);
	}

	private int paragraphOfLine(final int line) {
		index();
		int found = Arrays.binarySearch(this.paragraphFirstLine, Math.max(0, Math.min(line, this.lineCount - 1)));
		if (found < 0) {
			found = -found - 2;
		}
		// a paragraph has one line at least: the first lines grow strictly
		return Math.max(0, found);
	}

	private void index() {
		if (this.toWrap) {
			this.toWrap = false;
			for (final Paragraph paragraph : this.paragraphs) {
				if (paragraph.starts == null) {
					wrap(paragraph);
				}
			}
			this.indexDirty = true;
		}
		if (!this.indexDirty) {
			return;
		}
		this.indexDirty = false;
		final int count = this.paragraphs.size();
		if (this.paragraphOffset.length != count) {
			this.paragraphOffset = new int[count];
			this.paragraphFirstLine = new int[count];
		}
		int offset = 0;
		int line = 0;
		float widestValue = 0.0f;
		for (int iii = 0; iii < count; iii++) {
			final Paragraph paragraph = this.paragraphs.get(iii);
			this.paragraphOffset[iii] = offset;
			this.paragraphFirstLine[iii] = line;
			offset += paragraph.text.length() + 1;
			line += paragraph.starts.length;
			widestValue = Math.max(widestValue, paragraph.width);
		}
		this.length = offset - 1;
		this.lineCount = line;
		this.widest = widestValue;
	}

	private void wrap(final Paragraph paragraph) {
		final String text = paragraph.text;
		float total = 0.0f;
		for (int iii = 0; iii < text.length(); iii++) {
			total += advance(this.widths, text.charAt(iii), total);
		}
		paragraph.width = total;
		this.paragraphsWrapped++;
		if (this.wrapWidth <= 0.0f || total <= this.wrapWidth) {
			paragraph.starts = ONE_LINE;
			return;
		}
		paragraph.starts = wrapStarts(text, this.wrapWidth, this.widths);
	}

	/**
	 * Where the lines of a paragraph start when it wraps at a width: at the start of a word (the spaces stay at the
	 * end of the line before, past the edge if they must), a word longer than the line cut where it reaches the edge.
	 * @param text the paragraph, without {@code \n}
	 * @param width the width of a line
	 * @param widths the widths of the characters
	 * @return the starts of its lines, 0 first
	 */
	static int[] wrapStarts(final String text, final float width, final Widths widths) {
		int[] starts = new int[4];
		int count = 1;
		int lineStart = 0;
		// the start of the word after the last space of the line, -1 for none
		int lastBreak = -1;
		float x = 0.0f;
		int unit = 0;
		for (int iii = 0; iii < text.length(); iii += unit) {
			final char value = text.charAt(iii);
			// a surrogate pair (an emoji) is one character: a line never starts between its halves
			unit = unitLength(text, iii);
			final float advance = unitWidth(text, iii, unit, widths, x);
			if (Character.isWhitespace(value)) {
				x += advance;
				lastBreak = iii + 1;
				continue;
			}
			if (x + advance > width && iii > lineStart) {
				lineStart = lastBreak > lineStart ? lastBreak : iii;
				if (count == starts.length) {
					starts = Arrays.copyOf(starts, count * 2);
				}
				starts[count++] = lineStart;
				lastBreak = -1;
				x = 0.0f;
				for (int jjj = lineStart; jjj < iii; jjj++) {
					x += advance(widths, text.charAt(jjj), x);
				}
			}
			x += advance;
		}
		return Arrays.copyOf(starts, count);
	}
}
