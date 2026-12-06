package org.atriasoft.ewol.widget.code;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The text of a {@link CodeBlock} cut in lines, and the colours of the lines that are asked for. It knows nothing of
 * fonts: a column is a character of a monospace font, a tab going to the next multiple of the tab width.
 *
 * <p>The work follows what is looked at: the tokens of a line are made when the line is first drawn (and kept), and
 * the state a line starts in (inside a block comment or a multi-line string) is found by reading the lines before it
 * once, by their end state only. A text of 10 000 lines shown at its top costs the lines drawn.</p>
 */
final class CodeText {
	/** A line ready to draw: its text with the tabs expanded, and its tokens in columns of that text. */
	record Line(String display, int[] columnOf, List<CodeToken> tokens) {
		/** @return the column of a character of the raw line */
		int column(final int index) {
			return this.columnOf == null ? index : this.columnOf[Math.min(index, this.columnOf.length - 1)];
		}
	}

	private String text = "";
	private String[] lines = { "" };
	/** The offset in the text of the start of each line, and one more: the length of the text. */
	private int[] starts = { 0, 0 };
	private CodeLanguage language = CodeLanguage.PLAIN;
	private int tabWidth = 4;
	/** The state each line starts in, known for the lines before {@link #statesKnown}. */
	private int[] states = { 0 };
	private int statesKnown = 1;
	private Line[] cache = new Line[1];
	/** The width of each line once its tabs are expanded, null until a block asks. */
	private int[] widths = null;
	private int widest = 0;
	/** The lines tokenized, and the lines read only for their state, since the text was set (the tests). */
	int tokenizedLines = 0;
	int statesComputed = 0;
	/** Counts the texts, languages and tab widths set: what depends on the lines is made again when it changes. */
	int revision = 0;

	/** Normalize the end of the lines ({@code \r\n} and {@code \r} become {@code \n}). */
	static String normalize(final String text) {
		if (text == null || text.isEmpty()) {
			return "";
		}
		if (text.indexOf('\r') < 0) {
			return text;
		}
		return text.replace("\r\n", "\n").replace('\r', '\n');
	}

	/**
	 * Set the text (its lines ends normalized): a last end of line closes the last line, it does not start one.
	 * @param value the text
	 */
	void setText(final String value) {
		this.text = normalize(value);
		final List<String> found = new ArrayList<>();
		final int length = this.text.length();
		int[] begin = new int[16];
		int count = 0;
		int from = 0;
		while (from <= length) {
			int end = this.text.indexOf('\n', from);
			if (end < 0) {
				end = length;
			}
			if (count == begin.length) {
				begin = Arrays.copyOf(begin, count * 2);
			}
			begin[count++] = from;
			found.add(this.text.substring(from, end));
			from = end + 1;
		}
		if (found.size() > 1 && found.get(found.size() - 1).isEmpty() && this.text.endsWith("\n")) {
			found.remove(found.size() - 1);
			count--;
		}
		this.lines = found.toArray(new String[0]);
		this.starts = Arrays.copyOf(begin, count + 1);
		this.starts[count] = length;
		resetColours();
	}

	/** Forget what was made from the text: after a new text, language or tab width. */
	private void resetColours() {
		this.revision++;
		this.states = new int[this.lines.length + 1];
		this.statesKnown = 1;
		this.cache = new Line[this.lines.length];
		this.widths = null;
		this.widest = 0;
		this.tokenizedLines = 0;
		this.statesComputed = 0;
	}

	void setLanguage(final CodeLanguage value) {
		this.language = value;
		resetColours();
	}

	void setTabWidth(final int value) {
		this.tabWidth = value;
		resetColours();
	}

	String text() {
		return this.text;
	}

	CodeLanguage language() {
		return this.language;
	}

	int tabWidth() {
		return this.tabWidth;
	}

	int lineCount() {
		return this.lines.length;
	}

	/** @return a line of the text, without its end of line */
	String raw(final int line) {
		return this.lines[line];
	}

	/** @return the offset in the text of the first character of a line */
	int lineStart(final int line) {
		return this.starts[line];
	}

	/** @return the offset in the text after the last character of a line (before its end of line) */
	int lineEnd(final int line) {
		return this.starts[line] + this.lines[line].length();
	}

	/** @return the length of the text */
	int length() {
		return this.text.length();
	}

	/**
	 * The line an offset of the text is on.
	 * @param offset an offset, 0 to the length of the text
	 * @return the line
	 */
	int lineOf(final int offset) {
		int low = 0;
		int high = this.lines.length - 1;
		while (low < high) {
			final int mid = (low + high + 1) >>> 1;
			if (this.starts[mid] <= offset) {
				low = mid;
			} else {
				high = mid - 1;
			}
		}
		return low;
	}

	// ========================================================================
	// Columns
	// ========================================================================

	/** @return the width of a raw line once its tabs are expanded, in columns */
	int displayWidth(final String raw) {
		int column = 0;
		for (int iii = 0; iii < raw.length(); iii++) {
			column += raw.charAt(iii) == '\t' ? this.tabWidth - column % this.tabWidth : 1;
		}
		return column;
	}

	/** @return the width of a line in columns */
	int width(final int line) {
		if (this.widths == null) {
			computeWidths();
		}
		return this.widths[line];
	}

	/** @return the width of the widest line, in columns */
	int widest() {
		if (this.widths == null) {
			computeWidths();
		}
		return this.widest;
	}

	private void computeWidths() {
		this.widths = new int[this.lines.length];
		this.widest = 0;
		for (int iii = 0; iii < this.lines.length; iii++) {
			this.widths[iii] = displayWidth(this.lines[iii]);
			this.widest = Math.max(this.widest, this.widths[iii]);
		}
	}

	/**
	 * The index of a raw line under a column: the character that covers it, or the end of the line.
	 * @param line the line
	 * @param column the column, 0 or more
	 * @return an index of the raw line, 0 to its length; the nearer edge of the character under a column
	 */
	int indexAtColumn(final int line, final int column) {
		final String raw = this.lines[line];
		int current = 0;
		for (int iii = 0; iii < raw.length(); iii++) {
			final int width = raw.charAt(iii) == '\t' ? this.tabWidth - current % this.tabWidth : 1;
			if (column < current + (width + 1) / 2) {
				return iii;
			}
			current += width;
		}
		return raw.length();
	}

	/** @return the column of an index of a raw line */
	int columnOfIndex(final int line, final int index) {
		final String raw = this.lines[line];
		int current = 0;
		final int end = Math.min(index, raw.length());
		for (int iii = 0; iii < end; iii++) {
			current += raw.charAt(iii) == '\t' ? this.tabWidth - current % this.tabWidth : 1;
		}
		return current;
	}

	// ========================================================================
	// Colours
	// ========================================================================

	/**
	 * A line ready to draw, made once (its tokens need the state the lines before it end in, read now if not yet).
	 * @param index the line
	 * @return the line
	 */
	Line line(final int index) {
		final Line known = this.cache[index];
		if (known != null) {
			return known;
		}
		final String raw = this.lines[index];
		final List<CodeToken> tokens = new ArrayList<>();
		if (!this.language.isPlain()) {
			this.language.tokenize(raw, startState(index), tokens);
		}
		this.tokenizedLines++;
		final Line made;
		if (raw.indexOf('\t') < 0) {
			made = new Line(raw, null, tokens);
		} else {
			final int[] columns = new int[raw.length() + 1];
			final StringBuilder shown = new StringBuilder(raw.length() + 8);
			int column = 0;
			for (int iii = 0; iii < raw.length(); iii++) {
				columns[iii] = column;
				if (raw.charAt(iii) == '\t') {
					final int next = column + this.tabWidth - column % this.tabWidth;
					while (column < next) {
						shown.append(' ');
						column++;
					}
				} else {
					shown.append(raw.charAt(iii));
					column++;
				}
			}
			columns[raw.length()] = column;
			final List<CodeToken> moved = new ArrayList<>(tokens.size());
			for (final CodeToken token : tokens) {
				moved.add(new CodeToken(columns[token.start()], columns[token.end()], token.kind()));
			}
			made = new Line(shown.toString(), columns, moved);
		}
		this.cache[index] = made;
		return made;
	}

	/** @return the state a line starts in, reading the lines before it when not yet known */
	int startState(final int index) {
		if (this.language.isPlain()) {
			return 0;
		}
		while (this.statesKnown <= index) {
			final int line = this.statesKnown - 1;
			this.states[this.statesKnown] = this.language.endState(this.lines[line], this.states[line]);
			this.statesComputed++;
			this.statesKnown++;
		}
		return this.states[index];
	}

	/** @return how many lines have their tokens made (the lines drawn so far) */
	int cachedLines() {
		int count = 0;
		for (final Line line : this.cache) {
			if (line != null) {
				count++;
			}
		}
		return count;
	}
}
