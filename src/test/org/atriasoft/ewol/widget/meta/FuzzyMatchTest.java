package org.atriasoft.ewol.widget.meta;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

/** The fuzzy scorer: the order of the kinds of match, the folding, the indices given for drawing. */
class FuzzyMatchTest {
	@Test
	void aPrefixBeatsAWordStartBeatsConsecutiveBeatsScattered() {
		final int prefix = FuzzyMatch.score("abc", "ab");
		final int wordStart = FuzzyMatch.score("x abc", "ab");
		final int consecutive = FuzzyMatch.score("xabc", "ab");
		final int scattered = FuzzyMatch.score("xaxxb", "ab");
		assertTrue(prefix > wordStart, prefix + " > " + wordStart);
		assertTrue(wordStart > consecutive, wordStart + " > " + consecutive);
		assertTrue(consecutive > scattered, consecutive + " > " + scattered);
		assertTrue(scattered > 0, "a scattered match is still a match");
	}

	@Test
	void theLettersOfWordsBeatAScatteredMatch() {
		assertTrue(FuzzyMatch.score("File: Open", "fo") > FuzzyMatch.score("Reformat", "fo"));
	}

	@Test
	void caseAndAccentsAreFolded() {
		assertTrue(FuzzyMatch.score("Éditer le thème", "ete") >= 0);
		assertTrue(FuzzyMatch.score("Éditer le thème", "EDIT") >= 0);
		assertEquals(FuzzyMatch.score("Edit", "edit"), FuzzyMatch.score("Édit", "EDIT"));
	}

	@Test
	void theLettersMustAllBeThereInOrder() {
		assertNull(FuzzyMatch.match("open", "po"));
		assertNull(FuzzyMatch.match("open", "openx"));
		assertEquals(-1, FuzzyMatch.score("open", "z"));
		assertNull(FuzzyMatch.match("", "a"));
	}

	@Test
	void anEmptyQueryMatchesEverything() {
		final FuzzyMatch.Result result = FuzzyMatch.match("anything", "");
		assertNotNull(result);
		assertEquals(0, result.score());
		assertEquals(0, result.indices().length);
		assertEquals(0, FuzzyMatch.score("anything", null));
	}

	@Test
	void theIndicesArePositionsInTheOriginalText() {
		assertArrayEquals(new int[] { 0, 1 }, FuzzyMatch.match("Open file", "op").indices());
		// the best alignment: the letters begin the words, not the first ones found
		assertArrayEquals(new int[] { 0, 6 }, FuzzyMatch.match("File: Open", "fo").indices());
		assertArrayEquals(new int[] { 1, 2, 3 }, FuzzyMatch.match("Éditer", "dit").indices());
	}

	@Test
	void spacesOfTheQueryAreIgnored() {
		assertArrayEquals(FuzzyMatch.match("File: Open", "fo").indices(), FuzzyMatch.match("File: Open", "f o").indices());
	}

	@Test
	void aCamelCaseHumpIsAWordStart() {
		assertArrayEquals(new int[] { 0, 6, 11 }, FuzzyMatch.match("toggleDebugView", "tdv").indices());
	}

	@Test
	void aScatteredMatchNeverScoresUnderZero() {
		// "a" inside a word, then "b" after a gap of 28: the gaps cost more than the letters gain
		final FuzzyMatch.Result result = FuzzyMatch.match("xaxxxxxxxxxxxxxxxxxxxxxxxxxxxb", "ab");
		assertNotNull(result);
		assertEquals(0, result.score());
	}

	/** The alignment as it was computed before the running maximum: every previous letter tried, O(rows x cols^2). */
	private static int[] naive(final String text, final String query) {
		final int rows = query.length();
		final int cols = text.length();
		final int[][] best = new int[rows][cols];
		final int[][] from = new int[rows][cols];
		final int none = Integer.MIN_VALUE / 2;
		for (int iii = 0; iii < rows; iii++) {
			for (int jjj = 0; jjj < cols; jjj++) {
				best[iii][jjj] = none;
				from[iii][jjj] = -1;
				if (text.charAt(jjj) != query.charAt(iii)) {
					continue;
				}
				final int gain = 10 + (jjj == 0 ? 24 : !Character.isLetterOrDigit(text.charAt(jjj - 1)) ? 16 : 0);
				if (iii == 0) {
					best[iii][jjj] = gain - Math.min(jjj, 5);
					continue;
				}
				for (int kkk = 0; kkk < jjj; kkk++) {
					if (best[iii - 1][kkk] == none) {
						continue;
					}
					final int value = best[iii - 1][kkk] + gain + (kkk == jjj - 1 ? 12 : -(jjj - kkk - 1));
					if (value > best[iii][jjj]) {
						best[iii][jjj] = value;
						from[iii][jjj] = kkk;
					}
				}
			}
		}
		int end = -1;
		int score = none;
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
		return indices;
	}

	@Test
	void theRunningMaximumGivesTheAlignmentOfTheFullSearch() {
		final Random random = new Random(42);
		final String alphabet = "abc d";
		for (int round = 0; round < 500; round++) {
			final StringBuilder text = new StringBuilder();
			final int length = 1 + random.nextInt(30);
			for (int iii = 0; iii < length; iii++) {
				text.append(alphabet.charAt(random.nextInt(alphabet.length())));
			}
			final StringBuilder query = new StringBuilder();
			final int queryLength = 1 + random.nextInt(4);
			for (int iii = 0; iii < queryLength; iii++) {
				query.append("abcd".charAt(random.nextInt(4)));
			}
			if (query.length() > text.length()) {
				continue;
			}
			final int[] expected = naive(text.toString(), query.toString());
			final FuzzyMatch.Result result = FuzzyMatch.match(text.toString(), query.toString());
			if (expected == null) {
				assertNull(result, text + " / " + query);
			} else {
				assertArrayEquals(expected, result.indices(), text + " / " + query);
			}
		}
	}
}
