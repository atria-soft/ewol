package org.atriasoft.ewol.widget.code;

/**
 * A piece of a line of source code that is not plain text.
 * @param start the index of its first character in the line
 * @param end the index after its last character
 * @param kind what it is
 */
public record CodeToken(int start, int end, TokenKind kind) {
	/** @return the text of the token in its line */
	public String text(final String line) {
		return line.substring(this.start, this.end);
	}
}
