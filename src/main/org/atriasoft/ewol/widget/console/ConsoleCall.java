/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.console;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One run of a command of the {@link Console}: the words of the line (split on spaces, a "quoted text" or a 'quoted
 * text' is one word) and the console to answer in.
 * <pre>{@code
 * console.command("echo", "Print its arguments", call -> call.print(String.join(" ", call.args())));
 * }</pre>
 */
public final class ConsoleCall {
	private final Console console;
	private final String line;
	private final List<String> words;

	ConsoleCall(final Console console, final String line, final List<String> words) {
		this.console = console;
		this.line = line;
		this.words = Collections.unmodifiableList(new ArrayList<>(words));
	}

	/** @return the console the command runs in: answer there */
	public Console console() {
		return this.console;
	}

	/** @return the whole line as typed */
	public String line() {
		return this.line;
	}

	/** @return the name of the command (the first word) */
	public String name() {
		return this.words.isEmpty() ? "" : this.words.get(0);
	}

	/** @return all the words, the name first */
	public List<String> words() {
		return this.words;
	}

	/** @return the words after the name */
	public List<String> args() {
		return this.words.isEmpty() ? this.words : this.words.subList(1, this.words.size());
	}

	/**
	 * One argument.
	 * @param index the index among the arguments, from 0
	 * @return the argument, an empty text when there is none
	 */
	public String arg(final int index) {
		final List<String> args = args();
		return index >= 0 && index < args.size() ? args.get(index) : "";
	}

	/**
	 * Answer with an {@link ConsoleLevel#INFO} line.
	 * @param text the text
	 */
	public void print(final String text) {
		this.console.info(text);
	}

	/**
	 * Answer with an {@link ConsoleLevel#ERROR} line.
	 * @param text the text
	 */
	public void error(final String text) {
		this.console.error(text);
	}

	/** What a line is cut into: its words, where the last one starts, and whether the last one is still empty. */
	record Parsed(List<String> words, int lastStart, boolean trailingSpace) {
	}

	/**
	 * Cut a line into words. A quote opens only at the start of a word ({@code it's} is one word), an explicit {@code ""}
	 * is an empty word, and a quote never closed is taken literally (the word is the quote and what follows it). A line
	 * that ends with a space has an empty last word, the one being typed: {@link Parsed#trailingSpace()} says so.
	 * @param text the line
	 * @return the words and where the last one starts in the line
	 */
	static Parsed parse(final String text) {
		return parse(text, false);
	}

	/**
	 * Cut a line into words for the completion: the same, but a quote never closed is the one being typed (the word is
	 * what follows the quote, the last word starts at the quote).
	 * @param text the line
	 * @param completing true to complete a word, false to run the line
	 * @return the words and where the last one starts in the line
	 */
	static Parsed parse(final String text, final boolean completing) {
		final List<String> words = new ArrayList<>();
		final StringBuilder word = new StringBuilder();
		char quote = 0;
		boolean inWord = false;
		int start = 0;
		int lastStart = text.length();
		for (int iii = 0; iii < text.length(); iii++) {
			final char one = text.charAt(iii);
			if (quote != 0) {
				if (one == quote) {
					quote = 0;
				} else {
					word.append(one);
				}
				continue;
			}
			if (Character.isWhitespace(one)) {
				if (inWord) {
					words.add(word.toString());
					word.setLength(0);
					inWord = false;
				}
				continue;
			}
			if (!inWord) {
				inWord = true;
				start = iii;
				if (one == '"' || one == '\'') {
					quote = one;
					continue;
				}
			}
			word.append(one);
		}
		if (inWord) {
			if (quote != 0 && !completing) {
				word.setLength(0);
				word.append(text, start, text.length());
			}
			words.add(word.toString());
			lastStart = start;
			return new Parsed(words, lastStart, false);
		}
		words.add("");
		return new Parsed(words, lastStart, true);
	}
}
