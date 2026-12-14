/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta;

/**
 * A fuzzy search, as a command palette does: the letters of the query are found in the text in order, not
 * necessarily next to each other ({@code "fo"} finds {@code "File: Open"}), without regard to case or accents
 * ({@link SearchMatch#fold}). A match has a score and the positions of the letters, so that the caller can sort the
 * candidates and draw the matched letters in another look.
 *
 * <p>The best alignment of the letters wins. A letter scores more at the very start of the text, more at the start
 * of a word (after a space, a punctuation mark, or a lower to upper case change), more when it follows the previous
 * letter; a gap between two letters, and the text before the first one, cost a little. So the order of the scores is:
 * the query is a prefix, then the letters begin words, then they are consecutive inside a word, then they are
 * scattered.</p>
 */
public final class FuzzyMatch {
	/** A match: its score (the higher the better) and the position in the text of each letter of the query. */
	public record Result(int score, int[] indices) {
	}

	private static final int BASE = 10;
	private static final int FIRST_LETTER = 24;
	private static final int WORD_START = 16;
	private static final int CONSECUTIVE = 12;
	private static final int PREFIX = 20;
	private static final int GAP = 1;
	private static final int LEADING_GAP_MAX = 5;
	/** The longest text aligned (a text is a title; what is after is not searched). */
	private static final int TEXT_MAX = 256;
	private static final int NONE = Integer.MIN_VALUE / 2;

	private FuzzyMatch() {
	}

	/**
	 * Match a query against a text.
	 * @param text the text searched
	 * @param query what the user typed
	 * @return the match, null when the letters of the query are not all in the text, in order; an empty query matches
	 *         every text with a score of 0 and no index
	 */
	public static Result match(final String text, final String query) {
		if (query == null || query.isEmpty()) {
			return new Result(0, new int[0]);
		}
		if (text == null || text.isEmpty()) {
			return null;
		}
		final String shown = text.length() > TEXT_MAX ? text.substring(0, TEXT_MAX) : text;
		final String haystack = SearchMatch.fold(shown);
		final String needle = SearchMatch.fold(query).replace(" ", "");
		final int rows = needle.length();
		final int cols = haystack.length();
		if (rows == 0) {
			return new Result(0, new int[0]);
		}
		if (rows > cols) {
			return null;
		}
		final int[][] best = new int[rows][cols];
		final int[][] from = new int[rows][cols];
		for (int iii = 0; iii < rows; iii++) {
			// the best previous letter at least two before: best + kkk * GAP is the part of the link that depends on kkk
			int gapBest = NONE;
			int gapFrom = -1;
			for (int jjj = 0; jjj < cols; jjj++) {
				best[iii][jjj] = NONE;
				from[iii][jjj] = -1;
				if (iii > 0 && jjj >= 2 && best[iii - 1][jjj - 2] != NONE) {
					final int candidate = best[iii - 1][jjj - 2] + (jjj - 2) * GAP;
					if (candidate > gapBest) {
						gapBest = candidate;
						gapFrom = jjj - 2;
					}
				}
				if (haystack.charAt(jjj) != needle.charAt(iii)) {
					continue;
				}
				final int gain = BASE + startBonus(shown, jjj);
				if (iii == 0) {
					best[iii][jjj] = gain - Math.min(jjj, LEADING_GAP_MAX) * GAP;
					continue;
				}
				if (gapFrom >= 0) {
					best[iii][jjj] = gapBest + gain - (jjj - 1) * GAP;
					from[iii][jjj] = gapFrom;
				}
				if (jjj >= 1 && best[iii - 1][jjj - 1] != NONE) {
					final int value = best[iii - 1][jjj - 1] + gain + CONSECUTIVE;
					if (value > best[iii][jjj]) {
						best[iii][jjj] = value;
						from[iii][jjj] = jjj - 1;
					}
				}
			}
		}
		int end = -1;
		int score = NONE;
		for (int jjj = 0; jjj < cols; jjj++) {
			if (best[rows - 1][jjj] > score) {
				score = best[rows - 1][jjj];
				end = jjj;
			}
		}
		if (end < 0) {
			return null;
		}
		final int[] indices = new int[rows];
		int where = end;
		for (int iii = rows - 1; iii >= 0; iii--) {
			indices[iii] = where;
			where = from[iii][where];
		}
		boolean prefix = true;
		for (int iii = 0; iii < rows; iii++) {
			prefix &= indices[iii] == iii;
		}
		// the gaps can take the score under 0: a match never scores less than 0 (callers weigh the score)
		return new Result(Math.max(0, prefix ? score + PREFIX : score), indices);
	}

	/**
	 * @param text the text searched
	 * @param query what the user typed
	 * @return the score of the match, -1 when there is none (a match scores 0 or more, 0 for an empty query)
	 */
	public static int score(final String text, final String query) {
		final Result result = match(text, query);
		return result == null ? -1 : Math.max(0, result.score());
	}

	private static int startBonus(final String text, final int index) {
		if (index == 0) {
			return FIRST_LETTER;
		}
		final char before = text.charAt(index - 1);
		final char here = text.charAt(index);
		if (!Character.isLetterOrDigit(before) || Character.isLowerCase(before) && Character.isUpperCase(here)) {
			return WORD_START;
		}
		return 0;
	}
}
