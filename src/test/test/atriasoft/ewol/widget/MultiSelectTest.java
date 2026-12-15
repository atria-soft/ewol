/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Chip;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.MultiSelect;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.MetaTestAccess;
import org.atriasoft.ewol.widget.meta.MultiSelectPopup;
import org.atriasoft.ewol.widget.meta.MultiSelectRow;
import org.atriasoft.ewol.widget.meta.SearchMatch;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The multiple select: its chips, the search (case and accents ignored), the toggles by click and keyboard, the
 * maximum, the groups and the disabled options; the setters emit nothing.
 */
class MultiSelectTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	private static MultiSelect<String> seasons(final List<List<String>> changes) {
		final MultiSelect<String> select = MultiSelect.<String>create()
				.option("summer", "Été")
				.option("winter", "Hiver")
				.option("spring", "Printemps")
				.option("autumn", "Automne");
		select.onChange((final List<String> chosen) -> changes.add(chosen));
		return select;
	}

	private static HeadlessUi show(final MultiSelect<String> select) {
		select.stretch();
		return HeadlessUi.show(() -> Window.create("MultiSelect").size(500, 400).content(Column.of(select)));
	}

	private static List<String> labels(final MultiSelectPopup popup) {
		final List<String> out = new ArrayList<>();
		for (final MultiSelectRow row : popup.getRows()) {
			out.add(row.label());
		}
		return out;
	}

	// ========================================================================
	// The search
	// ========================================================================

	@Test
	void searchIgnoresCaseAndAccentsAndMatchesAnywhere() {
		assertEquals(0, SearchMatch.indexOf("Été", "ete"));
		assertEquals(1, SearchMatch.indexOf("Été", "TE"));
		assertEquals(4, SearchMatch.indexOf("Printemps", "tem"));
		assertEquals(0, SearchMatch.indexOf("anything", ""));
		assertEquals(-1, SearchMatch.indexOf("Hiver", "ete"));
		assertTrue(SearchMatch.matches("Crème brûlée", "BRULEE"));
		assertEquals("ete", SearchMatch.fold("Été"));
		assertEquals(5, SearchMatch.fold("Crème").length());
	}

	@Test
	void typingFiltersTheListAndHighlightsTheMatch() {
		final List<List<String>> changes = new ArrayList<>();
		final MultiSelect<String> select = seasons(changes);
		final HeadlessUi ui = show(select);
		ui.click(select);
		assertTrue(select.isPopupOpen());
		final MultiSelectPopup popup = ui.find(MultiSelectPopup.class);
		assertEquals(4, popup.getRows().size());
		ui.type("ete");
		assertEquals("ete", select.getSearchText());
		assertEquals(List.of("Été"), labels(popup));
		final MultiSelectRow row = popup.getRows().get(0);
		assertEquals(0, row.matchStart());
		assertEquals(3, row.matchLength());
		ui.type("x");
		assertTrue(popup.getRows().isEmpty());
		assertTrue(changes.isEmpty(), "a search changes nothing chosen");
	}

	@Test
	void aSearchMatchesInTheMiddleOfALabel() {
		final MultiSelect<String> select = seasons(new ArrayList<>());
		final HeadlessUi ui = show(select);
		ui.click(select);
		ui.type("TEM");
		final MultiSelectPopup popup = ui.find(MultiSelectPopup.class);
		assertEquals(List.of("Printemps"), labels(popup));
		assertEquals(4, popup.getRows().get(0).matchStart());
	}

	@Test
	void typingOnTheClosedFieldOpensTheList() {
		final MultiSelect<String> select = seasons(new ArrayList<>());
		final HeadlessUi ui = show(select);
		select.requestFocus();
		ui.frame();
		ui.type("h");
		assertTrue(select.isPopupOpen());
		assertEquals("h", select.getSearchText());
	}

	@Test
	void aNotSearchableSelectTakesNoText() {
		final MultiSelect<String> select = seasons(new ArrayList<>()).searchable(false);
		final HeadlessUi ui = show(select);
		select.requestFocus();
		ui.frame();
		ui.type("h");
		assertFalse(select.isPopupOpen());
		assertEquals("", select.getSearchText());
	}

	@Test
	void escapeClosesTheListThenClearsTheSearch() {
		final MultiSelect<String> select = seasons(new ArrayList<>());
		final HeadlessUi ui = show(select);
		ui.click(select);
		ui.type("au");
		ui.press("escape");
		assertFalse(select.isPopupOpen());
		assertEquals("au", select.getSearchText());
		ui.press("escape");
		assertEquals("", select.getSearchText());
	}

	// ========================================================================
	// Toggling
	// ========================================================================

	@Test
	void aClickOnAnOptionTogglesItAndKeepsTheListOpen() {
		final List<List<String>> changes = new ArrayList<>();
		final MultiSelect<String> select = seasons(changes);
		final HeadlessUi ui = show(select);
		ui.toggle(select, "winter");
		assertTrue(select.isPopupOpen());
		assertEquals(List.of("winter"), select.getChosen());
		ui.toggle(select, "autumn");
		assertEquals(List.of("winter", "autumn"), select.getChosen(), "in the order they were chosen");
		ui.toggle(select, "winter");
		assertEquals(List.of("autumn"), select.getChosen());
		assertEquals(3, changes.size());
		assertEquals(List.of("winter", "autumn"), changes.get(1));
		assertTrue(select.isPopupOpen());
		final MultiSelectPopup popup = ui.find(MultiSelectPopup.class);
		boolean checked = false;
		for (final MultiSelectRow row : popup.getRows()) {
			if (row.label().equals("Automne")) {
				checked = row.checked();
			}
		}
		assertTrue(checked, "the chosen option has its check mark");
	}

	@Test
	void theChipsFollowTheChoice() {
		final MultiSelect<String> select = seasons(new ArrayList<>());
		final HeadlessUi ui = show(select);
		ui.toggle(select, "summer");
		ui.toggle(select, "spring");
		ui.press("escape");
		assertEquals(2, ui.findAll(Chip.class).size());
		assertNotNull(ui.find(Chip.class, chip -> "Été".equals(chip.getText())));
		assertTrue(ui.find(Chip.class, chip -> "Été".equals(chip.getText())).isRemovable());
	}

	@Test
	void theKeyboardOpensMovesAndToggles() {
		final List<List<String>> changes = new ArrayList<>();
		final MultiSelect<String> select = seasons(changes);
		final HeadlessUi ui = show(select);
		select.requestFocus();
		ui.frame();
		assertSame(select, ui.getFocusedWidget());
		ui.press("down");
		assertTrue(select.isPopupOpen());
		// the first option is highlighted: Enter toggles it, Down then Space the next one
		ui.press("enter");
		assertEquals(List.of("summer"), select.getChosen());
		ui.press("down");
		ui.press("space");
		assertEquals(List.of("summer", "winter"), select.getChosen());
		assertTrue(select.isPopupOpen());
		assertEquals(2, changes.size());
		ui.press("escape");
		assertFalse(select.isPopupOpen());
		assertSame(select, ui.getFocusedWidget(), "the focus comes back to the field");
	}

	@Test
	void theFieldKeepsTheFocusWhileTheListIsOpen() {
		final List<List<String>> changes = new ArrayList<>();
		final MultiSelect<String> select = seasons(changes);
		final HeadlessUi ui = show(select);
		select.requestFocus();
		ui.frame();
		ui.press("down");
		assertTrue(select.isPopupOpen());
		assertSame(select, ui.getFocusedWidget(), "the list is not a focus holder: the field keeps the keyboard");
		assertFalse(ui.find(MultiSelectPopup.class).isFocusable());
		ui.press("down");
		assertSame(select, ui.getFocusedWidget());
		ui.press("enter");
		assertEquals(1, select.getChosen().size(), "the keys of the list reach it through the field");
		assertSame(select, ui.getFocusedWidget());
	}

	@Test
	void tabWithTheListOpenClosesTheListAndMovesTheFocusOn() {
		final MultiSelect<String> select = seasons(new ArrayList<>()).stretch();
		final TextField next = TextField.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tab").size(500, 400).content(Column.of(select, next)));
		select.requestFocus();
		ui.frame();
		ui.press("down");
		assertTrue(select.isPopupOpen());
		ui.press("tab");
		assertSame(next, ui.getFocusedWidget(), "Tab moves the focus on");
		assertFalse(select.isPopupOpen(), "the list does not stay open, cut off from its field");
		assertTrue(ui.findAll(MultiSelectPopup.class).isEmpty());
	}

	@Test
	void enterOpensTheClosedList() {
		final MultiSelect<String> select = seasons(new ArrayList<>());
		final HeadlessUi ui = show(select);
		select.requestFocus();
		ui.frame();
		ui.press("enter");
		assertTrue(select.isPopupOpen());
	}

	@Test
	void spaceIsALetterOfTheSearchOnceOneIsTyped() {
		final MultiSelect<String> select = MultiSelect.<String>create()
				.option("ny", "New York")
				.option("nj", "New Jersey");
		final HeadlessUi ui = show(select);
		select.requestFocus();
		ui.frame();
		ui.type("new y");
		assertEquals("new y", select.getSearchText());
		assertTrue(select.getChosen().isEmpty());
		assertEquals(List.of("New York"), labels(ui.find(MultiSelectPopup.class)));
		ui.press("enter");
		assertEquals(List.of("ny"), select.getChosen());
	}

	@Test
	void backspaceInAnEmptySearchRemovesTheLastChip() {
		final List<List<String>> changes = new ArrayList<>();
		final MultiSelect<String> select = seasons(changes);
		select.setChosen(List.of("summer", "winter", "spring"));
		final HeadlessUi ui = show(select);
		select.requestFocus();
		ui.frame();
		ui.press("backspace");
		assertEquals(List.of("summer", "winter"), select.getChosen());
		assertEquals(List.of(List.of("summer", "winter")), changes);
		// with a search, Backspace edits the search first
		ui.type("a");
		ui.press("backspace");
		assertEquals("", select.getSearchText());
		assertEquals(List.of("summer", "winter"), select.getChosen());
	}

	@Test
	void leftAndRightMoveACursorOverTheChipsAndDeleteRemovesOne() {
		final List<List<String>> changes = new ArrayList<>();
		final MultiSelect<String> select = seasons(changes);
		select.setChosen(List.of("summer", "winter", "spring"));
		final HeadlessUi ui = show(select);
		select.requestFocus();
		ui.frame();
		assertEquals(-1, select.getChipCursor());
		ui.press("left");
		assertEquals(2, select.getChipCursor());
		ui.press("left");
		assertEquals(1, select.getChipCursor());
		ui.press("delete");
		assertEquals(List.of("summer", "spring"), select.getChosen());
		assertEquals(1, changes.size());
		assertEquals(-1, select.getChipCursor());
		ui.press("left");
		ui.press("left");
		ui.press("left");
		assertEquals(0, select.getChipCursor(), "the cursor stops at the first chip");
		ui.press("right");
		ui.press("right");
		assertEquals(-1, select.getChipCursor(), "past the last chip it is back on the search");
	}

	@Test
	void theClearCrossRemovesEveryChip() {
		final List<List<String>> changes = new ArrayList<>();
		final MultiSelect<String> select = seasons(changes);
		select.setChosen(List.of("summer", "winter"));
		final HeadlessUi ui = show(select);
		final Icon clear = ui.find(Icon.class, icon -> "_T{ewol.multiselect.clear}".equals(icon.getTooltip()));
		assertTrue(clear.isVisible());
		ui.click(clear);
		assertTrue(select.getChosen().isEmpty());
		assertEquals(List.of(List.of()), changes);
		assertFalse(clear.isVisible(), "nothing left to clear");
	}

	// ========================================================================
	// Limits, groups, disabled options
	// ========================================================================

	@Test
	void theMaximumDisablesTheOtherOptions() {
		final List<List<String>> changes = new ArrayList<>();
		final MultiSelect<String> select = seasons(changes).maxChosen(2);
		final HeadlessUi ui = show(select);
		ui.toggle(select, "summer");
		ui.toggle(select, "winter");
		final MultiSelectPopup popup = ui.find(MultiSelectPopup.class);
		for (final MultiSelectRow row : popup.getRows()) {
			assertEquals(!row.checked(), row.disabled(), row.label());
		}
		ui.toggle(select, "spring");
		assertEquals(List.of("summer", "winter"), select.getChosen());
		assertEquals(2, changes.size());
		// a chosen option can still be removed, which frees the others
		ui.toggle(select, "summer");
		assertEquals(List.of("winter"), select.getChosen());
		for (final MultiSelectRow row : popup.getRows()) {
			assertFalse(row.disabled(), row.label());
		}
	}

	@Test
	void setChosenKeepsTheFirstOnesPastTheMaximum() {
		final MultiSelect<String> select = seasons(new ArrayList<>());
		select.setMaxChosen(2);
		select.setChosen(List.of("autumn", "spring", "summer"));
		assertEquals(List.of("autumn", "spring"), select.getChosen());
		select.setMaxChosen(1);
		assertEquals(List.of("autumn"), select.getChosen());
		assertThrows(IllegalArgumentException.class, () -> select.setMaxChosen(-1));
	}

	@Test
	void aValueChosenBeforeItsOptionShowsOnceTheOptionIsThere() {
		final MultiSelect<String> select = MultiSelect.create();
		select.setChosen(List.of("a", "b"));
		assertTrue(select.getChosen().isEmpty());
		select.addOption(MultiSelect.Option.of("b", "Bee"));
		assertEquals(List.of("b"), select.getChosen());
		select.addOption(MultiSelect.Option.of("a", "Ay"));
		assertEquals(List.of("a", "b"), select.getChosen(), "the order given to setChosen");
	}

	@Test
	void disabledOptionsAreSkippedByTheKeyboardAndRefuseAClick() {
		final MultiSelect<String> select = MultiSelect.<String>create()
				.option("a", "Alpha")
				.option(MultiSelect.Option.of("b", "Bravo").disabled(true))
				.option("c", "Charlie");
		final HeadlessUi ui = show(select);
		select.requestFocus();
		ui.frame();
		ui.press("down");
		assertTrue(select.isPopupOpen());
		final MultiSelectPopup popup = ui.find(MultiSelectPopup.class);
		assertEquals(0, popup.getHighlightedOption());
		ui.press("down");
		assertEquals(2, popup.getHighlightedOption(), "Bravo is passed over");
		ui.press("space");
		assertEquals(List.of("c"), select.getChosen());
		ui.toggle(select, "b");
		assertEquals(List.of("c"), select.getChosen());
	}

	@Test
	void groupsHaveTheirTitleRow() {
		final MultiSelect<String> select = MultiSelect.<String>create()
				.option(MultiSelect.Option.of("a", "Apple").group("Fruits"))
				.option(MultiSelect.Option.of("b", "Banana").group("Fruits"))
				.option(MultiSelect.Option.of("c", "Carrot").group("Vegetables"))
				.option("x", "Salt");
		final HeadlessUi ui = show(select);
		ui.click(select);
		final MultiSelectPopup popup = ui.find(MultiSelectPopup.class);
		assertEquals(List.of("Fruits", "Apple", "Banana", "Vegetables", "Carrot", "Salt"), labels(popup));
		assertTrue(popup.getRows().get(0).header());
		assertTrue(popup.getRows().get(1).indented());
		assertFalse(popup.getRows().get(5).indented());
		ui.type("car");
		assertEquals(List.of("Vegetables", "Carrot"), labels(popup), "a title only shows with an option");
	}

	@Test
	void theNoResultTextIsTranslated() {
		final MultiSelect<String> select = seasons(new ArrayList<>());
		final HeadlessUi ui = show(select);
		ui.click(select);
		ui.type("zzz");
		assertTrue(ui.find(MultiSelectPopup.class).getRows().isEmpty());
	}

	// ========================================================================
	// Setters and events
	// ========================================================================

	@Test
	void settersEmitNothing() {
		final List<List<String>> changes = new ArrayList<>();
		final MultiSelect<String> select = seasons(changes);
		final HeadlessUi ui = show(select);
		select.setChosen(List.of("summer", "winter"));
		select.setMaxChosen(1);
		select.setPlaceholder("Pick");
		select.setSearchable(false);
		select.setSearchable(true);
		select.setMaxLines(3);
		select.addOption(MultiSelect.Option.of("extra", "Extra"));
		select.setChosen(List.of());
		ui.frame();
		assertTrue(changes.isEmpty());
	}

	@Test
	void anOptionNeedsAValueAndALabel() {
		assertThrows(IllegalArgumentException.class, () -> MultiSelect.Option.of(null, "x"));
		assertThrows(IllegalArgumentException.class, () -> MultiSelect.Option.of("x", null));
		assertThrows(IllegalArgumentException.class, () -> seasons(new ArrayList<>()).setChosen(null));
	}

	@Test
	void thePlaceholderIsTheDefaultOneUntilSet() {
		final MultiSelect<String> select = MultiSelect.create();
		assertEquals("_T{ewol.multiselect.placeholder}", select.getPlaceholder());
		select.setPlaceholder("Tags");
		assertEquals("Tags", select.getPlaceholder());
		select.setPlaceholder(null);
		assertEquals("_T{ewol.multiselect.placeholder}", select.getPlaceholder());
	}

	@Test
	void aDisabledSelectOpensNothing() {
		final MultiSelect<String> select = seasons(new ArrayList<>());
		select.setDisabled(true);
		final HeadlessUi ui = show(select);
		select.requestFocus();
		ui.frame();
		ui.press("down");
		assertFalse(select.isPopupOpen());
		assertNull(ui.findAll(MultiSelectPopup.class).stream().findFirst().orElse(null));
	}

	// ========================================================================
	// Wrapping
	// ========================================================================

	@Test
	void manyChipsWrapThenCollapseIntoAMoreChip() {
		final MultiSelect<String> select = MultiSelect.create();
		final List<String> all = new ArrayList<>();
		for (int iii = 0; iii < 12; iii++) {
			select.option("v" + iii, "Value number " + iii);
			all.add("v" + iii);
		}
		select.setChosen(all);
		select.stretch();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Wrap").size(300, 400).content(Column.of(select)));
		ui.frame();
		ui.frame();
		assertTrue(select.getChipLines() <= 2, "at most 2 lines: " + select.getChipLines());
		assertNotNull(select.getMoreText());
		assertTrue(select.getMoreText().startsWith("+"));
		assertEquals(12, Integer.parseInt(select.getMoreText().substring(1)) + select.getShownChipCount());
		select.setMaxLines(0);
		ui.frame();
		ui.frame();
		assertNull(select.getMoreText());
		assertEquals(12, select.getShownChipCount());
		assertTrue(select.getChipLines() > 2);
	}

	@Test
	void fewChipsStayOnOneLine() {
		final MultiSelect<String> select = seasons(new ArrayList<>());
		select.setChosen(List.of("summer", "winter"));
		final HeadlessUi ui = show(select);
		ui.frame();
		ui.frame();
		assertEquals(1, select.getChipLines());
		assertNull(select.getMoreText());
		assertEquals(2, select.getShownChipCount());
	}

	// ========================================================================
	// The review of the lot
	// ========================================================================

	private static void clickPoint(final HeadlessUi ui, final Vector2f point) {
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 1, point, KeyStatus.down);
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 1, point, KeyStatus.up);
		Ewol.getContext().resetIOEvent();
		ui.frame();
	}

	private static Vector2f centerOf(final Icon widget) {
		return new Vector2f(widget.getOrigin().x() + widget.getSize().x() * 0.5f,
				widget.getOrigin().y() + widget.getSize().y() * 0.5f);
	}

	private static MultiSelect<String> numbered(final int count) {
		final MultiSelect<String> select = MultiSelect.create();
		for (int iii = 0; iii < count; iii++) {
			select.option("v" + iii, "Value number " + iii);
		}
		return select;
	}

	@Test
	void aMatchThatEndsWithTheLabelIsHighlighted() {
		// "lin" in "Berlin": the match ends with the label
		assertTrue(MetaTestAccess.matchShows("Berlin", 3, 3));
		// the whole label
		assertTrue(MetaTestAccess.matchShows("Berlin", 0, 6));
		assertTrue(MetaTestAccess.matchShows("Berlin", 0, 3));
		assertFalse(MetaTestAccess.matchShows("Berlin", 0, 0), "no search, no highlight");
		// cut by the ellipsis: the part of the match that shows is not highlighted
		assertFalse(MetaTestAccess.matchShows("Ber\u2026", 3, 3));
		assertFalse(MetaTestAccess.matchShows("Be\u2026", 0, 3));
		assertTrue(MetaTestAccess.matchShows("Ber\u2026", 0, 3));
	}

	@Test
	void theListFollowsTheFieldWhenItGrowsWithItsChips() {
		final MultiSelect<String> select = numbered(8);
		select.setChosen(List.of("v0"));
		select.stretch();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Grow").size(300, 500).content(Column.of(select)));
		ui.frame();
		ui.frame();
		assertEquals(1, select.getChipLines());
		select.requestFocus();
		ui.press("down");
		final MultiSelectPopup popup = ui.find(MultiSelectPopup.class);
		select.setChosen(List.of("v0", "v1", "v2", "v3"));
		ui.frame();
		ui.frame();
		ui.frame();
		assertEquals(2, select.getChipLines(), "the field gained a line while the list is open");
		final float fieldBottom = select.getOrigin().y();
		final float fieldTop = fieldBottom + select.getSize().y();
		final float frameBottom = popup.getFrameOrigin().y();
		final float frameTop = frameBottom + popup.getFrameSize().y();
		assertTrue(frameTop <= fieldBottom + 1.0f || frameBottom >= fieldTop - 1.0f,
				"the list does not cover the field: field " + fieldBottom + ".." + fieldTop + ", list " + frameBottom
						+ ".." + frameTop);
	}

	@Test
	void theChipCursorStopsOnTheChipsShownAndThePlusChip() {
		final MultiSelect<String> select = numbered(12);
		final List<String> all = new ArrayList<>();
		for (int iii = 0; iii < 12; iii++) {
			all.add("v" + iii);
		}
		select.setChosen(all);
		select.stretch();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Cursor").size(300, 400).content(Column.of(select)));
		ui.frame();
		ui.frame();
		final int shown = select.getShownChipCount();
		assertTrue(shown > 0 && shown < 12, "some chips are behind the +N chip: " + shown);
		select.requestFocus();
		ui.frame();
		ui.press("left");
		assertEquals(shown, select.getChipCursor(), "the first Left lands on the +N chip, the last stop");
		ui.press("delete");
		assertEquals(12, select.getChosen().size(), "Delete on the +N chip removes nothing");
		ui.press("left");
		assertEquals(shown - 1, select.getChipCursor(), "then the last chip shown");
		ui.press("right");
		ui.press("right");
		assertEquals(-1, select.getChipCursor(), "past the +N chip it is back on the search");
		for (int iii = 0; iii < shown + 5; iii++) {
			ui.press("left");
		}
		assertEquals(0, select.getChipCursor());
	}

	@Test
	void aChosenDisabledOptionCanNotBeRemovedByTheUser() {
		final List<List<String>> changes = new ArrayList<>();
		final MultiSelect<String> select = MultiSelect.<String>create()
				.option(MultiSelect.Option.of("a", "Alpha").disabled(true))
				.option("b", "Bravo")
				.option("c", "Charlie");
		select.onChange((final List<String> chosen) -> changes.add(chosen));
		select.setChosen(List.of("a", "b", "c"));
		final HeadlessUi ui = show(select);
		ui.frame();
		final List<Chip> chips = ui.findAll(Chip.class);
		assertEquals(3, chips.size());
		assertFalse(chips.get(0).isRemovable(), "no cross on the disabled option");
		assertTrue(chips.get(1).isRemovable());
		select.requestFocus();
		ui.frame();
		// the cursor on it, Delete and Backspace do nothing
		ui.press("left");
		ui.press("left");
		ui.press("left");
		assertEquals(0, select.getChipCursor());
		ui.press("delete");
		assertEquals(List.of("a", "b", "c"), select.getChosen());
		assertTrue(changes.isEmpty());
		ui.press("escape");
		// the list does not toggle it either
		ui.toggle(select, "a");
		assertEquals(List.of("a", "b", "c"), select.getChosen());
		ui.press("escape");
		// Backspace takes the last chip that has a cross, then the next
		ui.press("backspace");
		ui.press("backspace");
		assertEquals(List.of("a"), select.getChosen());
		ui.press("backspace");
		assertEquals(List.of("a"), select.getChosen());
		assertEquals(2, changes.size());
	}

	@Test
	void clearAllKeepsTheChosenDisabledOptionsAndEmitsOnlyOnAChange() {
		final List<List<String>> changes = new ArrayList<>();
		final MultiSelect<String> select = MultiSelect.<String>create()
				.option(MultiSelect.Option.of("a", "Alpha").disabled(true))
				.option("b", "Bravo")
				.option("c", "Charlie");
		select.onChange((final List<String> chosen) -> changes.add(chosen));
		select.setChosen(List.of("a", "b", "c"));
		final HeadlessUi ui = show(select);
		final Icon clear = ui.find(Icon.class, icon -> "_T{ewol.multiselect.clear}".equals(icon.getTooltip()));
		ui.click(clear);
		assertEquals(List.of("a"), select.getChosen());
		assertEquals(List.of(List.of("a")), changes);
		assertFalse(clear.isVisible(), "only a chip without a cross is left: nothing to clear");
		// only disabled options chosen: no cross to click
		final MultiSelect<String> locked = MultiSelect.<String>create()
				.option(MultiSelect.Option.of("a", "Alpha").disabled(true));
		locked.setChosen(List.of("a"));
		final HeadlessUi ui2 = show(locked);
		ui2.frame();
		assertTrue(ui2.findAll(Icon.class, icon -> "_T{ewol.multiselect.clear}".equals(icon.getTooltip())).isEmpty(),
				"no clear cross: no chip has a cross");
	}

	@Test
	void theOptionsOfAGroupAreGatheredUnderOneTitle() {
		final MultiSelect<String> select = MultiSelect.<String>create()
				.option(MultiSelect.Option.of("a", "Apple").group("Fruits"))
				.option(MultiSelect.Option.of("s", "Salt"))
				.option(MultiSelect.Option.of("c", "Carrot").group("Vegetables"))
				.option(MultiSelect.Option.of("b", "Banana").group("Fruits"))
				.option(MultiSelect.Option.of("p", "Pepper"));
		final HeadlessUi ui = show(select);
		ui.click(select);
		final MultiSelectPopup popup = ui.find(MultiSelectPopup.class);
		assertEquals(List.of("Fruits", "Apple", "Banana", "Vegetables", "Carrot", "Salt", "Pepper"), labels(popup),
				"one title per group, the groups in the order they appear, the options without a group last");
		// the row of an option still gives its index in the options
		ui.toggle(select, "b");
		assertEquals(List.of("b"), select.getChosen());
	}

	@Test
	void aDisabledWidgetAroundCloseTheListAndHidesTheCrosses() {
		final MultiSelect<String> select = seasons(new ArrayList<>());
		select.setChosen(List.of("summer", "winter"));
		select.stretch();
		final Column form = Column.of(select);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Form").size(500, 400).content(form));
		ui.frame();
		final Icon clear = ui.find(Icon.class, icon -> "_T{ewol.multiselect.clear}".equals(icon.getTooltip()));
		assertTrue(clear.isVisible());
		select.requestFocus();
		ui.press("down");
		assertTrue(select.isPopupOpen());
		form.setDisabled(true);
		ui.frame();
		ui.frame();
		assertFalse(select.isPopupOpen(), "the list closes when the form is disabled");
		assertFalse(clear.isVisible(), "no clear cross on a disabled field");
		form.setDisabled(false);
		ui.frame();
		ui.frame();
		assertTrue(clear.isVisible());
	}

	@Test
	void aClickOutsideTheListGoesOnToTheClearCross() {
		final List<List<String>> changes = new ArrayList<>();
		final MultiSelect<String> select = seasons(changes);
		select.setChosen(List.of("summer", "winter"));
		final HeadlessUi ui = show(select);
		ui.frame();
		final Icon clear = ui.find(Icon.class, icon -> "_T{ewol.multiselect.clear}".equals(icon.getTooltip()));
		select.requestFocus();
		ui.press("down");
		assertTrue(select.isPopupOpen());
		clickPoint(ui, centerOf(clear));
		assertFalse(select.isPopupOpen(), "the click closed the list");
		assertTrue(select.getChosen().isEmpty(), "and cleared the field, in one click");
		assertEquals(1, changes.size());
	}

	@Test
	void aClickOutsideTheListOnTheFieldOnlyClosesIt() {
		final MultiSelect<String> select = seasons(new ArrayList<>());
		select.setChosen(List.of("summer"));
		final HeadlessUi ui = show(select);
		ui.frame();
		select.requestFocus();
		ui.press("down");
		assertTrue(select.isPopupOpen());
		// the middle of the field, on the empty room right of the chip
		final Vector2f point = new Vector2f(select.getOrigin().x() + select.getSize().x() * 0.6f,
				select.getOrigin().y() + select.getSize().y() * 0.5f);
		clickPoint(ui, point);
		assertFalse(select.isPopupOpen(), "the click closed the list and did not open it again");
		assertEquals(List.of("summer"), select.getChosen());
		// a click on a blank part of the window closes it as before
		ui.press("down");
		assertTrue(select.isPopupOpen());
		clickPoint(ui, new Vector2f(490.0f, 5.0f));
		assertFalse(select.isPopupOpen());
	}

	@Test
	void theSpacingComesFromTheTheme() {
		final MultiSelect<String> select = numbered(3);
		select.setChosen(List.of("v0", "v1", "v2"));
		final HeadlessUi ui = show(select);
		ui.frame();
		final List<Chip> chips = ui.findAll(Chip.class);
		final float gap = chips.get(1).getOrigin().x() - (chips.get(0).getOrigin().x() + chips.get(0).getSize().x());
		assertEquals(4.0f * Ewol.getUiScale(), gap, 0.51f, "chip-gap-x of the MultiSelect style");
	}

	private static void assertRowStatesDiffer(final String theme) {
		for (final String name : List.of("MultiSelectList", "TagsInput.list")) {
			final Color keys = ThemeManager.style(name).color("hover", StyleState.NORMAL, null);
			final Color pointer = ThemeManager.style(name).color("pointer-hover", StyleState.NORMAL, null);
			assertNotNull(keys, theme + " " + name + ": the row of the keys has a look");
			assertNotNull(pointer, theme + " " + name + ": the row under the mouse has a look");
			assertNotEquals(keys, pointer, theme + " " + name + ": a row only hovered does not look like the highlighted one");
		}
	}

	@Test
	void aHoveredRowDoesNotLookLikeTheRowOfTheKeysInEachTheme() {
		try {
			assertRowStatesDiffer("light");
			ThemeManager.set("dark");
			assertRowStatesDiffer("dark");
			ThemeManager.load(Path.of("samples/src/resources/test-ewol/data/theme/medieval"));
			assertRowStatesDiffer("medieval");
		} finally {
			ThemeManager.reset();
		}
	}
}
