/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

/**
 * The letters typed in a list to jump to a name: they make a word while they come less than a
 * second apart. The same letter typed again goes to the next name starting with it.
 */
public final class TypeAhead {
	/** The pause that starts a new word, in nanoseconds. */
	public static final long RESET_NANOS = 1_000_000_000L;

	/**
	 * What to look for.
	 * @param prefix the start of the name
	 * @param next   true to look after the current row (a new letter, or one typed again), false
	 *               to look from it (a longer word may still be the current name)
	 */
	public record Query(
			String prefix,
			boolean next) {}

	private final StringBuilder buffer = new StringBuilder();
	private long last = 0;
	private boolean started = false;

	/**
	 * A letter is typed.
	 * @param typed     the letter
	 * @param nowNanos  the time it is typed ({@link System#nanoTime()})
	 * @return what to look for
	 */
	public Query type(final char typed, final long nowNanos) {
		if (!this.started || nowNanos - this.last > RESET_NANOS) {
			this.buffer.setLength(0);
		}
		this.started = true;
		this.last = nowNanos;
		this.buffer.append(typed);
		if (this.buffer.length() > 1 && sameLetter()) {
			return new Query(String.valueOf(typed), true);
		}
		return new Query(this.buffer.toString(), this.buffer.length() == 1);
	}

	/** Forget the word (the folder changed). */
	public void reset() {
		this.buffer.setLength(0);
		this.started = false;
	}

	private boolean sameLetter() {
		final char first = Character.toLowerCase(this.buffer.charAt(0));
		for (int iii = 1; iii < this.buffer.length(); iii++) {
			if (Character.toLowerCase(this.buffer.charAt(iii)) != first) {
				return false;
			}
		}
		return true;
	}
}
