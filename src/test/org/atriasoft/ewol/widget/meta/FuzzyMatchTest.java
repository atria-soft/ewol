package org.atriasoft.ewol.widget.meta;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
}
