package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.widget.meta.SelectListModel;
import org.junit.jupiter.api.Test;

/**
 * What the list of a select knows without drawing: the highlight and its keyboard moves, the
 * type-ahead, and the rows that are visible for a scroll.
 */
class SelectListModelTest {
	private static final long SECOND = 1_000_000_000L;
	private static final float ROW = 32.0f;

	private static SelectListModel fruits() {
		final SelectListModel model = new SelectListModel();
		model.setItems(List.of("Apple", "Apricot", "Banana", "Blueberry", "Cherry"));
		return model;
	}

	@Test
	void theHighlightMovesAndStopsAtTheEnds() {
		final SelectListModel model = fruits();
		model.setHighlighted(0);
		assertFalse(model.moveHighlight(-1), "no wrap above the first row");
		assertEquals(0, model.getHighlighted());
		assertTrue(model.moveHighlight(1));
		assertEquals(1, model.getHighlighted());
		assertTrue(model.moveHighlight(10));
		assertEquals(4, model.getHighlighted(), "a page past the end stops on the last row");
		assertFalse(model.moveHighlight(1));
	}

	@Test
	void withNoHighlightDownGoesToTheFirstRowAndUpToTheLast() {
		final SelectListModel down = fruits();
		down.moveHighlight(1);
		assertEquals(0, down.getHighlighted());
		final SelectListModel up = fruits();
		up.moveHighlight(-1);
		assertEquals(4, up.getHighlighted());
	}

	@Test
	void homeAndEndGoToTheFirstAndTheLastRow() {
		final SelectListModel model = fruits();
		model.setHighlighted(2);
		assertTrue(model.highlightLast());
		assertEquals(4, model.getHighlighted());
		assertTrue(model.highlightFirst());
		assertEquals(0, model.getHighlighted());
		assertFalse(model.highlightFirst());
	}

	@Test
	void anEmptyListMovesNowhere() {
		final SelectListModel model = new SelectListModel();
		assertFalse(model.moveHighlight(1));
		assertFalse(model.highlightFirst());
		assertFalse(model.highlightLast());
		assertEquals(-1, model.type('a', 0));
		assertEquals(-1, model.getHighlighted());
	}

	@Test
	void newItemsBringTheCurrentValueAndTheHighlightBackIntoTheList() {
		final SelectListModel model = fruits();
		model.setCurrent(4);
		model.setHighlighted(4);
		model.setItems(List.of("One", "Two"));
		assertEquals(1, model.getCurrent());
		assertEquals(1, model.getHighlighted());
		model.setItems(List.of());
		assertEquals(-1, model.getCurrent());
		assertEquals(-1, model.getHighlighted());
	}

	@Test
	void aLetterJumpsToTheNextItemThatStartsWithIt() {
		final SelectListModel model = fruits();
		assertEquals(2, model.type('b', 0));
		assertEquals(2, model.getHighlighted());
		// The same letter again, later, goes to the next item of that letter, then round.
		assertEquals(3, model.type('B', 2 * SECOND));
		assertEquals(2, model.type('b', 4 * SECOND));
	}

	@Test
	void lettersTypedInQuickSuccessionMakeAWord() {
		final SelectListModel model = fruits();
		assertEquals(0, model.type('a', 0));
		// "ap" still matches Apple, "apr" goes to Apricot.
		assertEquals(0, model.type('p', SECOND / 4));
		assertEquals(1, model.type('r', SECOND / 2));
		assertEquals(1, model.getHighlighted());
	}

	@Test
	void theWordStartsOverAfterAPause() {
		final SelectListModel model = fruits();
		assertEquals(2, model.type('b', 0));
		// More than a second later "c" is a new word, not "bc".
		assertEquals(4, model.type('c', 3 * SECOND));
	}

	@Test
	void aLetterThatStartsNothingKeepsTheHighlight() {
		final SelectListModel model = fruits();
		model.setHighlighted(3);
		assertEquals(-1, model.type('z', 0));
		assertEquals(3, model.getHighlighted());
	}

	@Test
	void theRowsVisibleAreThoseThatTouchTheView() {
		// 100 rows of 32 px in a 256 px view (8 rows).
		assertEquals(0, SelectListModel.firstVisible(0, ROW));
		assertEquals(7, SelectListModel.lastVisible(0, 256, ROW, 100));
		// Scrolled by half a row: the first is cut at the top, one more shows at the bottom.
		assertEquals(0, SelectListModel.firstVisible(16, ROW));
		assertEquals(8, SelectListModel.lastVisible(16, 256, ROW, 100));
		assertEquals(10, SelectListModel.firstVisible(320, ROW));
		assertEquals(17, SelectListModel.lastVisible(320, 256, ROW, 100));
		// At most the items there are.
		assertEquals(2, SelectListModel.lastVisible(0, 256, ROW, 3));
		assertEquals(-1, SelectListModel.lastVisible(0, 256, ROW, 0));
		assertEquals(-1, SelectListModel.lastVisible(0, 0, ROW, 3));
	}

	@Test
	void aListDrawsAtMostTheRowsOfItsViewWhateverItsLength() {
		final List<String> items = new ArrayList<>();
		for (int iii = 0; iii < 100_000; iii++) {
			items.add("Item " + iii);
		}
		for (final float scroll : new float[] { 0, 16, 1000.5f, 1_600_000, 3_199_744 }) {
			final int first = SelectListModel.firstVisible(scroll, ROW);
			final int last = SelectListModel.lastVisible(scroll, 256, ROW, items.size());
			assertTrue(last - first + 1 <= 9, "rows drawn at scroll " + scroll + ": " + (last - first + 1));
		}
	}

	@Test
	void aClickIsOnTheRowUnderIt() {
		assertEquals(0, SelectListModel.rowAt(0, ROW, 10));
		assertEquals(0, SelectListModel.rowAt(31.9f, ROW, 10));
		assertEquals(1, SelectListModel.rowAt(32, ROW, 10));
		assertEquals(9, SelectListModel.rowAt(300, ROW, 10));
		assertEquals(-1, SelectListModel.rowAt(320, ROW, 10), "under the last row");
		assertEquals(-1, SelectListModel.rowAt(-1, ROW, 10), "above the first row");
	}

	@Test
	void theListIsShownAtMostMaxRowsHigh() {
		assertEquals(3, SelectListModel.shownRows(3, 8));
		assertEquals(8, SelectListModel.shownRows(50, 8));
		assertEquals(0, SelectListModel.shownRows(0, 8));
	}

	@Test
	void aRowOutOfViewIsBroughtInTheLeastWay() {
		final float content = 100 * ROW;
		// Already shown: no move.
		assertEquals(0.0f, SelectListModel.scrollToShow(3, 0, 256, ROW, content), 0.001f);
		// Below the view: its bottom edge reaches the bottom of the view.
		assertEquals(32.0f, SelectListModel.scrollToShow(8, 0, 256, ROW, content), 0.001f);
		// Above the view: its top reaches the top.
		assertEquals(320.0f, SelectListModel.scrollToShow(10, 640, 256, ROW, content), 0.001f);
		// No row: nothing.
		assertEquals(64.0f, SelectListModel.scrollToShow(-1, 64, 256, ROW, content), 0.001f);
	}

	@Test
	void theCurrentValueIsCenteredAsFarAsTheListAllowsIt() {
		final float content = 100 * ROW;
		// Row 50: its middle (50 * 32 + 16) in the middle of the 256 px view.
		assertEquals(50 * ROW + 16 - 128, SelectListModel.scrollToCenter(50, 256, ROW, content), 0.001f);
		// The first rows stay at the top, the last at the bottom.
		assertEquals(0.0f, SelectListModel.scrollToCenter(1, 256, ROW, content), 0.001f);
		assertEquals(content - 256, SelectListModel.scrollToCenter(99, 256, ROW, content), 0.001f);
		// A list shorter than its view does not scroll.
		assertEquals(0.0f, SelectListModel.scrollToCenter(2, 256, ROW, 3 * ROW), 0.001f);
	}
}
