/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.Chip;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.MultiSelect;
import org.atriasoft.ewol.widget.TagRefusal;
import org.atriasoft.ewol.widget.TagsInput;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.MultiSelectPopup;
import org.atriasoft.ewol.widget.meta.MultiSelectRow;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The field of tags: typing, the separators, the paste, the normalising, the four refusals and their event, the chip
 * cursor, editing a tag, the suggestions with the keys and the mouse, only suggested, leaving the field, the lines of
 * chips; the setters emit nothing.
 */
class TagsInputTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	private static final class Probe {
		final List<List<String>> changes = new ArrayList<>();
		final List<TagRefusal> refusals = new ArrayList<>();
	}

	private static TagsInput field(final Probe probe) {
		final TagsInput input = TagsInput.create();
		input.onChange((final List<String> tags) -> probe.changes.add(tags));
		input.onRefuse((final TagRefusal refusal) -> probe.refusals.add(refusal));
		return input;
	}

	private static HeadlessUi show(final TagsInput input) {
		input.stretch();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("TagsInput").size(500, 400).content(Column.of(input)));
		input.requestFocus();
		ui.frame();
		return ui;
	}

	private static List<String> labels(final MultiSelectPopup popup) {
		final List<String> out = new ArrayList<>();
		for (final MultiSelectRow row : popup.getRows()) {
			out.add(row.label());
		}
		return out;
	}

	/** Put a text on the clipboard the way a user does: copy it from a field. */
	private static void copyText(final HeadlessUi ui, final TextField source, final String text) {
		source.setText(text);
		source.requestFocus();
		ui.frame();
		source.selectAll();
		ui.press("ctrl+c");
	}

	// ========================================================================
	// Typing
	// ========================================================================

	@Test
	void enterAddsTheTypedTextAsATag() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe);
		final HeadlessUi ui = show(input);
		ui.type("java");
		assertEquals("java", input.getText());
		assertTrue(probe.changes.isEmpty(), "typing is not a change");
		ui.press("enter");
		assertEquals(List.of("java"), input.getTags());
		assertEquals("", input.getText());
		assertEquals(1, probe.changes.size());
		assertEquals(List.of("java"), probe.changes.get(0));
	}

	@Test
	void aSeparatorAddsTheTextAndIsNotKept() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe);
		final HeadlessUi ui = show(input);
		ui.type("one,two;three");
		assertEquals(List.of("one", "two"), input.getTags());
		assertEquals("three", input.getText());
		assertEquals(2, probe.changes.size());
		ui.type(",");
		assertEquals(List.of("one", "two", "three"), input.getTags());
		// a separator alone adds nothing
		ui.type(",");
		assertEquals(3, input.getTags().size());
		assertEquals("", input.getText());
	}

	@Test
	void theSeparatorsAreSettable() {
		final TagsInput input = field(new Probe()).separators(" ");
		final HeadlessUi ui = show(input);
		ui.type("a,b c");
		assertEquals(List.of("a,b"), input.getTags());
		assertEquals("c", input.getText());
	}

	@Test
	void anEmptyEnterAddsNothingAndGoesToTheWindow() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe);
		final HeadlessUi ui = show(input);
		ui.press("enter");
		assertTrue(input.getTags().isEmpty());
		assertTrue(probe.changes.isEmpty());
		assertTrue(probe.refusals.isEmpty());
	}

	@Test
	void theTextIsNormalised() {
		final TagsInput input = field(new Probe());
		final HeadlessUi ui = show(input);
		ui.type("  big    data  ");
		ui.press("enter");
		assertEquals(List.of("big data"), input.getTags());
	}

	@Test
	void aNormalizerOfTheApplicationReplacesTheDefault() {
		final TagsInput input = field(new Probe()).normalizer(text -> text.trim().toLowerCase());
		final HeadlessUi ui = show(input);
		ui.type("JAVA");
		ui.press("enter");
		assertEquals(List.of("java"), input.getTags());
	}

	@Test
	void settersAndCodeCallsEmitNothing() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe);
		input.setTags(List.of("a", "b", "A", " ", "c"));
		assertEquals(List.of("a", "b", "c"), input.getTags());
		assertTrue(input.addTag("d"));
		assertFalse(input.addTag("D"), "a duplicate");
		assertTrue(input.removeTag("a"));
		assertFalse(input.removeTag("zzz"));
		input.tags("x", "y");
		assertEquals(List.of("x", "y"), input.getTags());
		assertTrue(probe.changes.isEmpty());
		assertTrue(probe.refusals.isEmpty());
	}

	@Test
	void anInvalidMaxIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> TagsInput.create().maxTags(-1));
		assertThrows(IllegalArgumentException.class, () -> TagsInput.create().maxLines(-1));
	}

	// ========================================================================
	// Paste
	// ========================================================================

	@Test
	void aPasteIsCutAtTheSeparatorsAndTheLineEnds() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe);
		final TextField source = TextField.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("TagsInput").size(500, 400)
				.content(Column.of(source, input)));
		copyText(ui, source, "red, green;blue");
		input.requestFocus();
		ui.frame();
		ui.press("ctrl+v");
		assertEquals(List.of("red", "green", "blue"), input.getTags());
		assertEquals(1, probe.changes.size(), "one change for the whole paste");
		assertEquals("", input.getText());
	}

	@Test
	void theRefusedPartsOfAPasteStayInTheText() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).tags("red");
		final TextField source = TextField.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("TagsInput").size(500, 400)
				.content(Column.of(source, input)));
		copyText(ui, source, "red,green,Red,blue");
		input.requestFocus();
		ui.frame();
		ui.press("ctrl+v");
		assertEquals(List.of("red", "green", "blue"), input.getTags());
		assertEquals("red,Red", input.getText());
		assertEquals(1, probe.refusals.size(), "one REFUSE for the whole paste");
		assertEquals(TagRefusal.Reason.DUPLICATE, probe.refusals.get(0).reason());
		assertEquals("red", probe.refusals.get(0).text(), "the first refusal's text");
		assertEquals(List.of("red", "Red"), probe.refusals.get(0).texts(), "every part refused is kept");
		assertEquals(1, probe.changes.size());
	}

	@Test
	void aPasteRefusedForSeveralReasonsGivesTheFirstReason() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).tags("red").maxTags(2);
		final TextField source = TextField.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("TagsInput").size(500, 400)
				.content(Column.of(source, input)));
		copyText(ui, source, "red,green,blue");
		input.requestFocus();
		ui.frame();
		ui.press("ctrl+v");
		assertEquals(List.of("red", "green"), input.getTags());
		assertEquals(1, probe.refusals.size());
		assertEquals(TagRefusal.Reason.DUPLICATE, probe.refusals.get(0).reason(), "red is the first part refused");
		assertEquals(List.of("red", "blue"), probe.refusals.get(0).texts(), "blue was refused for the maximum");
	}

	// ========================================================================
	// Refusals
	// ========================================================================

	@Test
	void aDuplicateIsRefusedWhateverTheCase() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).tags("java", "ui");
		final HeadlessUi ui = show(input);
		ui.type("JAVA");
		ui.press("enter");
		assertEquals(List.of("java", "ui"), input.getTags());
		assertEquals("JAVA", input.getText(), "the text stays");
		assertEquals(1, probe.refusals.size());
		final TagRefusal refusal = probe.refusals.get(0);
		assertEquals(TagRefusal.Reason.DUPLICATE, refusal.reason());
		assertEquals("JAVA", refusal.text());
		assertNotNull(refusal.message());
		assertEquals(0, input.getChipCursor(), "the cursor goes to the tag that is there");
		assertEquals(refusal.message(), input.getTooltip());
		assertEquals(refusal.message(), input.getRefusalMessage());
		assertTrue(probe.changes.isEmpty());
		// the refusal ends when the text changes
		ui.type("x");
		assertNull(input.getRefusalMessage());
	}

	@Test
	void theCaseCountsWhenAsked() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).caseSensitive(true).tags("java");
		final HeadlessUi ui = show(input);
		ui.type("Java");
		ui.press("enter");
		assertEquals(List.of("java", "Java"), input.getTags());
		assertTrue(probe.refusals.isEmpty());
	}

	@Test
	void theMaximumRefusesOneMore() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).maxTags(2);
		final HeadlessUi ui = show(input);
		ui.type("a,b,c");
		ui.press("enter");
		assertEquals(List.of("a", "b"), input.getTags());
		assertEquals("c", input.getText());
		assertEquals(1, probe.refusals.size());
		assertEquals(TagRefusal.Reason.MAX_REACHED, probe.refusals.get(0).reason());
		assertTrue(probe.refusals.get(0).message().contains("2"));
	}

	@Test
	void theValidatorGivesTheReason() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).validator(text -> text.length() < 3 ? "Too short" : null);
		final HeadlessUi ui = show(input);
		ui.type("ab");
		ui.press("enter");
		assertTrue(input.getTags().isEmpty());
		assertEquals(1, probe.refusals.size());
		assertEquals(TagRefusal.Reason.INVALID, probe.refusals.get(0).reason());
		assertEquals("Too short", probe.refusals.get(0).message());
		assertEquals("Too short", input.getTooltip());
		ui.type("c");
		ui.press("enter");
		assertEquals(List.of("abc"), input.getTags());
		assertNull(input.getRefusalMessage());
	}

	@Test
	void aTextOutsideTheSuggestionsIsRefusedWhenOnlySuggested() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).suggestions(List.of("java", "jvm")).onlySuggested(true);
		final HeadlessUi ui = show(input);
		ui.type("python");
		ui.press("enter");
		assertTrue(input.getTags().isEmpty());
		assertEquals(1, probe.refusals.size());
		assertEquals(TagRefusal.Reason.NOT_SUGGESTED, probe.refusals.get(0).reason());
	}

	// ========================================================================
	// The chip cursor and the edit
	// ========================================================================

	@Test
	void backspaceInAnEmptyTextRemovesTheLastTag() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).tags("a", "b");
		final HeadlessUi ui = show(input);
		ui.type("c");
		ui.press("backspace");
		assertEquals("", input.getText());
		assertEquals(List.of("a", "b"), input.getTags(), "the first Backspace takes the letter");
		assertTrue(probe.changes.isEmpty());
		ui.press("backspace");
		assertEquals(List.of("a"), input.getTags());
		assertEquals(1, probe.changes.size());
	}

	@Test
	void leftAndRightMoveTheCursorAndDeleteRemoves() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).tags("a", "b", "c");
		final HeadlessUi ui = show(input);
		assertEquals(-1, input.getChipCursor());
		ui.press("left");
		assertEquals(2, input.getChipCursor());
		ui.press("left");
		assertEquals(1, input.getChipCursor());
		assertTrue(ui.findAll(Chip.class).get(1).isChecked());
		ui.press("right");
		assertEquals(2, input.getChipCursor());
		ui.press("left");
		ui.press("delete");
		assertEquals(List.of("a", "c"), input.getTags());
		assertEquals(1, probe.changes.size());
		assertEquals(-1, input.getChipCursor());
		// Backspace on the cursor removes its tag too
		ui.press("left");
		ui.press("left");
		ui.press("backspace");
		assertEquals(List.of("c"), input.getTags());
		// right past the last tag goes back to the text
		ui.press("left");
		ui.press("right");
		assertEquals(-1, input.getChipCursor());
	}

	@Test
	void enterOnATagPutsItsTextBackInTheField() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).tags("one", "two");
		final HeadlessUi ui = show(input);
		ui.press("left");
		ui.press("left");
		ui.press("enter");
		assertEquals(List.of("two"), input.getTags());
		assertEquals("one", input.getText());
		assertEquals(1, probe.changes.size());
		assertEquals(-1, input.getChipCursor());
		ui.type("1");
		ui.press("enter");
		assertEquals(List.of("two", "one1"), input.getTags());
	}

	@Test
	void f2AndADoubleClickEditATag() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).tags("one", "two");
		final HeadlessUi ui = show(input);
		ui.press("left");
		ui.press("F2");
		assertEquals(List.of("one"), input.getTags());
		assertEquals("two", input.getText());
		ui.press("enter");
		assertEquals(List.of("one", "two"), input.getTags());
		probe.changes.clear();
		final Chip chip = ui.findAll(Chip.class).get(0);
		ui.doubleClick(new Vector2f(chip.getOrigin().x() + 10, chip.getOrigin().y() + chip.getSize().y() / 2));
		assertEquals(List.of("two"), input.getTags());
		assertEquals("one", input.getText());
		assertEquals(1, probe.changes.size());
	}

	@Test
	void theCrossOfAChipRemovesItsTag() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).tags("one", "two");
		final HeadlessUi ui = show(input);
		final Chip chip = ui.findAll(Chip.class).get(0);
		// the cross is at the right end of the chip: walk in from the edge until it takes the click
		final float right = chip.getOrigin().x() + chip.getSize().x();
		for (float x = right - 2; x > right - 40 && input.getTags().size() == 2; x -= 3) {
			ui.click(new Vector2f(x, chip.getOrigin().y() + chip.getSize().y() / 2));
		}
		assertEquals(List.of("two"), input.getTags());
		assertEquals(1, probe.changes.size());
	}

	// ========================================================================
	// Suggestions
	// ========================================================================

	private static TagsInput suggested(final Probe probe) {
		return field(probe).suggestions(List.of("Java", "JavaScript", "Jakarta", "Kotlin", "Été"));
	}

	@Test
	void theListFiltersWhileTypingAndNothingIsHighlighted() {
		final Probe probe = new Probe();
		final TagsInput input = suggested(probe).tags("Kotlin");
		final HeadlessUi ui = show(input);
		ui.type("jav");
		assertTrue(input.isPopupOpen());
		final MultiSelectPopup popup = ui.find(MultiSelectPopup.class);
		assertEquals(List.of("Java", "JavaScript"), labels(popup));
		assertEquals(-1, popup.getHighlightedOption());
		assertEquals(0, popup.getRows().get(0).matchStart());
		assertEquals(3, popup.getRows().get(0).matchLength());
		// Enter adds the typed text, not a suggestion
		ui.press("enter");
		assertEquals(List.of("Kotlin", "jav"), input.getTags());
		assertFalse(input.isPopupOpen());
		// accents are ignored, the tags already there are left out
		ui.type("ete");
		assertEquals(List.of("Été"), labels(ui.find(MultiSelectPopup.class)));
		ui.press("escape");
		assertFalse(input.isPopupOpen());
		assertEquals("ete", input.getText());
		ui.press("escape");
		assertEquals("", input.getText());
		ui.type("kot");
		assertFalse(input.isPopupOpen(), "Kotlin is a tag already: nothing to suggest");
	}

	@Test
	void downAndEnterTakeASuggestion() {
		final Probe probe = new Probe();
		final TagsInput input = suggested(probe);
		final HeadlessUi ui = show(input);
		ui.type("ja");
		ui.press("down");
		assertEquals(0, ui.find(MultiSelectPopup.class).getHighlightedOption());
		ui.press("down");
		ui.press("up");
		ui.press("enter");
		assertEquals(List.of("Java"), input.getTags());
		assertEquals("", input.getText());
		assertEquals(1, probe.changes.size());
		assertFalse(input.isPopupOpen());
		assertSame(input, ui.getFocusedWidget(), "the focus comes back to the field");
	}

	@Test
	void downInAnEmptyTextOpensAllTheSuggestions() {
		final TagsInput input = suggested(new Probe());
		final HeadlessUi ui = show(input);
		ui.press("down");
		assertTrue(input.isPopupOpen());
		assertEquals(5, ui.find(MultiSelectPopup.class).getRows().size());
	}

	@Test
	void theListHoldsAtMostMaxSuggestions() {
		final List<String> many = new ArrayList<>();
		for (int iii = 0; iii < 20; iii++) {
			many.add("item" + iii);
		}
		final TagsInput input = field(new Probe()).suggestions(many);
		final HeadlessUi ui = show(input);
		ui.type("item");
		assertEquals(8, ui.find(MultiSelectPopup.class).getRows().size());
	}

	@Test
	void aClickTakesASuggestion() {
		final Probe probe = new Probe();
		final TagsInput input = suggested(probe);
		final HeadlessUi ui = show(input);
		ui.type("ja");
		final MultiSelectPopup popup = ui.find(MultiSelectPopup.class);
		ui.click(WidgetInternals.rowClickPoint(popup, Integer.valueOf(1)));
		assertEquals(List.of("JavaScript"), input.getTags());
		assertEquals(1, probe.changes.size());
		assertFalse(input.isPopupOpen());
	}

	@Test
	void aChipWhoseTextIsCutEndsWithAnEllipsisAndHasTheWholeTextAsTooltip() {
		final String longText = "a-tag-so-long-that-no-line-of-the-field-can-hold-it-whole-".repeat(6);
		final TagsInput input = field(new Probe());
		final HeadlessUi ui = show(input);
		input.addTag("short");
		input.addTag(longText);
		ui.frame();
		ui.frame();
		final Chip shortChip = ui.findAll(Chip.class).get(0);
		final Chip longChip = ui.findAll(Chip.class).get(1);
		assertFalse(shortChip.isTextCut());
		assertFalse(shortChip.hasTooltip(), "a chip that shows its whole text has no tooltip");
		assertTrue(longChip.isTextCut(), "the text is wider than the line: it ends with an ellipsis");
		assertEquals(longText, longChip.getTooltip(), "the whole text is in the tooltip");
		assertTrue(longChip.getSize().x() <= input.getSize().x() + 0.5f);
	}

	@Test
	void anApplicationTooltipOnACutChipIsNeitherReplacedNorCleared() {
		final String longText = "a-tag-so-long-that-no-line-of-the-field-can-hold-it-whole-".repeat(6);
		final TagsInput input = field(new Probe());
		final HeadlessUi ui = show(input);
		input.addTag(longText);
		ui.frame();
		ui.frame();
		final Chip chip = ui.findAll(Chip.class).get(0);
		assertTrue(chip.isTextCut());
		assertEquals(longText, chip.getTooltip());
		// the application takes the tooltip over: the chip stops managing it
		chip.setTooltip("mine");
		ui.frame();
		ui.frame();
		assertEquals("mine", chip.getTooltip(), "the next frame does not put the whole text back");
		chip.text("short");
		ui.frame();
		ui.frame();
		assertFalse(chip.isTextCut());
		assertEquals("mine", chip.getTooltip(), "the chip that widens does not clear a tooltip it did not set");
	}

	@Test
	void theTooltipPutByACutChipGoesWhenItWidens() {
		final String longText = "a-tag-so-long-that-no-line-of-the-field-can-hold-it-whole-".repeat(6);
		final TagsInput input = field(new Probe());
		final HeadlessUi ui = show(input);
		input.addTag(longText);
		ui.frame();
		ui.frame();
		final Chip chip = ui.findAll(Chip.class).get(0);
		assertEquals(longText, chip.getTooltip());
		chip.text("short");
		ui.frame();
		ui.frame();
		assertFalse(chip.hasTooltip(), "its own tooltip goes with the cut");
	}

	@Test
	void theListNeverTakesTheFocusNotEvenForAClickOnARow() {
		final TagsInput input = suggested(new Probe());
		final HeadlessUi ui = show(input);
		ui.type("ja");
		final MultiSelectPopup popup = ui.find(MultiSelectPopup.class);
		assertSame(input, ui.getFocusedWidget(), "the field keeps the focus while the list opens");
		assertFalse(popup.isFocusable());
		ui.pointerMove(WidgetInternals.rowClickPoint(popup, Integer.valueOf(1)));
		assertSame(input, ui.getFocusedWidget(), "a hovered row does not take it");
		ui.click(WidgetInternals.rowClickPoint(popup, Integer.valueOf(1)));
		assertEquals(List.of("JavaScript"), input.getTags());
		assertSame(input, ui.getFocusedWidget(), "nor does a click on a row: the field types on");
		ui.type("x");
		assertEquals("x", input.getText());
	}

	@Test
	void theFunctionOfSuggestionsWins() {
		final TagsInput input = suggested(new Probe()).suggest(text -> List.of(text + "-one", text + "-two"));
		final HeadlessUi ui = show(input);
		ui.type("x");
		assertEquals(List.of("x-one", "x-two"), labels(ui.find(MultiSelectPopup.class)));
	}

	@Test
	void onlySuggestedHighlightsTheFirstAtOnce() {
		final Probe probe = new Probe();
		final TagsInput input = suggested(probe).onlySuggested(true);
		final HeadlessUi ui = show(input);
		ui.type("jak");
		assertEquals(0, ui.find(MultiSelectPopup.class).getHighlightedOption());
		ui.press("enter");
		assertEquals(List.of("Jakarta"), input.getTags());
		ui.type("zzz");
		ui.press("enter");
		assertEquals(List.of("Jakarta"), input.getTags());
		assertEquals(1, probe.refusals.size());
	}

	@Test
	void tabTakesTheHighlightedSuggestionElseMovesOn() {
		final Probe probe = new Probe();
		final TagsInput input = suggested(probe);
		final TextField other = TextField.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("TagsInput").size(500, 400)
				.content(Column.of(input, other)));
		input.requestFocus();
		ui.frame();
		ui.type("ko");
		ui.press("down");
		ui.press("tab");
		assertEquals(List.of("Kotlin"), input.getTags());
		assertSame(input, ui.getFocusedWidget(), "Tab took the suggestion, the focus stays");
		ui.type("zz");
		ui.press("down");
		assertFalse(input.isPopupOpen());
		ui.press("tab");
		assertSame(other, ui.getFocusedWidget());
	}

	// ========================================================================
	// Focus, lines
	// ========================================================================

	@Test
	void leavingTheFieldAddsTheText() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe);
		final TextField other = TextField.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("TagsInput").size(500, 400)
				.content(Column.of(input, other)));
		input.requestFocus();
		ui.frame();
		ui.type("blur");
		ui.press("tab");
		assertSame(other, ui.getFocusedWidget());
		assertEquals(List.of("blur"), input.getTags());
		assertEquals(1, probe.changes.size());
	}

	@Test
	void leavingTheFieldKeepsTheTextWhenAddOnBlurIsOff() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).addOnBlur(false);
		final TextField other = TextField.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("TagsInput").size(500, 400)
				.content(Column.of(input, other)));
		input.requestFocus();
		ui.frame();
		ui.type("blur");
		ui.press("tab");
		assertTrue(input.getTags().isEmpty());
		assertEquals("blur", input.getText());
	}

	@Test
	void maxLinesFoldsTheChipsInAMoreChip() {
		final TagsInput free = field(new Probe());
		final TagsInput folded = field(new Probe()).maxLines(1);
		final List<String> names = new ArrayList<>();
		for (int iii = 0; iii < 20; iii++) {
			names.add("tag-number-" + iii);
		}
		free.tags(names);
		folded.tags(names);
		free.stretch();
		folded.stretch();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("TagsInput").size(500, 1200)
				.content(Column.of(free, folded)));
		ui.frame();
		assertEquals(20, free.getShownChipCount(), "by default every chip shows");
		assertTrue(free.getChipLines() > 1);
		assertEquals(1, folded.getChipLines());
		assertTrue(folded.getShownChipCount() < 20);
		assertEquals(20, folded.getTags().size());
	}

	@Test
	void aDisabledFieldTakesNoKey() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).tags("a");
		input.setDisabled(true);
		final HeadlessUi ui = show(input);
		ui.type("x");
		assertEquals("", input.getText());
		assertEquals(List.of("a"), input.getTags());
	}

	@Test
	void theLoadOfAMultiSelectIsUntouchedByTheAutoHighlight() {
		final MultiSelect<String> select = MultiSelect.<String>create().option("a", "Alpha").option("b", "Beta");
		select.stretch();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("MultiSelect").size(500, 400)
				.content(Column.of(select)));
		select.requestFocus();
		ui.frame();
		ui.press("down");
		assertEquals(0, ui.find(MultiSelectPopup.class).getHighlightedOption());
	}

	// ========================================================================
	// The review fixes
	// ========================================================================

	private static HeadlessUi showInColumn(final Column column, final TagsInput input, final AtomicInteger enter) {
		input.stretch();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("TagsInput").size(500, 400).content(column));
		input.requestFocus();
		ui.frame();
		return ui;
	}

	/** The field in a dialog whose default button counts the Enter that reaches it (a form). */
	private static HeadlessUi showInDialog(final TagsInput input, final AtomicInteger enter) {
		input.stretch();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("TagsInput").size(500, 400));
		Dialog.create().content(input).primaryButton("OK", enter::incrementAndGet).show(ui.getWindow());
		input.requestFocus();
		ui.frame();
		return ui;
	}

	@Test
	void backspaceThenEnterAfterADuplicateAddsTheShorterText() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).tags("java", "ui");
		final HeadlessUi ui = show(input);
		ui.type("JAVA");
		ui.press("enter");
		assertEquals(0, input.getChipCursor());
		ui.press("backspace");
		assertEquals(-1, input.getChipCursor(), "a text edit takes the cursor off the tags");
		assertEquals("JAV", input.getText());
		ui.press("enter");
		assertEquals(List.of("java", "ui", "JAV"), input.getTags());
		assertEquals(1, probe.changes.size());
	}

	@Test
	void theKeysOfTheCursorActOnATagOnlyWhileTheTextIsEmpty() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).tags("java", "ui");
		final HeadlessUi ui = show(input);
		ui.press("left");
		assertEquals(1, input.getChipCursor());
		ui.type("x");
		assertEquals(-1, input.getChipCursor());
		ui.press("F2");
		ui.press("delete");
		assertEquals(List.of("java", "ui"), input.getTags());
		assertEquals("x", input.getText());
	}

	@Test
	void pasteWorksWithTheListOpen() {
		final Probe probe = new Probe();
		final TagsInput input = suggested(probe);
		final TextField source = TextField.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("TagsInput").size(500, 400)
				.content(Column.of(source, input)));
		copyText(ui, source, "red,blue");
		input.requestFocus();
		ui.frame();
		ui.press("down");
		assertTrue(input.isPopupOpen());
		ui.press("ctrl+v");
		assertEquals(List.of("red", "blue"), input.getTags());
		assertEquals(1, probe.changes.size(), "one change for the whole paste, and one paste");
	}

	@Test
	void hidingTheFieldClosesTheList() {
		final Probe probe = new Probe();
		final TagsInput input = suggested(probe);
		final HeadlessUi ui = show(input);
		ui.type("ja");
		assertTrue(input.isPopupOpen());
		input.setVisible(false);
		ui.frame();
		assertFalse(input.isPopupOpen());
		assertTrue(ui.findAll(MultiSelectPopup.class).isEmpty());
		ui.press("enter");
		assertTrue(input.getTags().isEmpty());
		assertTrue(probe.changes.isEmpty());
	}

	@Test
	void hidingTheParentOrRemovingTheFieldClosesTheList() {
		final TagsInput hidden = suggested(new Probe());
		final Column hiddenColumn = Column.of(hidden);
		final HeadlessUi ui = showInColumn(hiddenColumn, hidden, new AtomicInteger());
		ui.type("ja");
		assertTrue(hidden.isPopupOpen());
		hiddenColumn.setVisible(false);
		ui.frame();
		assertFalse(hidden.isPopupOpen());
		assertTrue(ui.findAll(MultiSelectPopup.class).isEmpty());

		final TagsInput removed = suggested(new Probe());
		final Column removedColumn = Column.of(removed);
		final HeadlessUi second = showInColumn(removedColumn, removed, new AtomicInteger());
		second.type("ja");
		assertTrue(removed.isPopupOpen());
		removedColumn.remove(removed);
		second.frame();
		assertFalse(removed.isPopupOpen());
		assertTrue(second.findAll(MultiSelectPopup.class).isEmpty());
		assertTrue(removed.getTags().isEmpty());
	}

	@Test
	void anEmptyEnterWithTheListOpenReachesTheWindow() {
		final AtomicInteger enter = new AtomicInteger();
		final TagsInput input = suggested(new Probe());
		final HeadlessUi ui = showInDialog(input, enter);
		ui.press("down");
		assertTrue(input.isPopupOpen());
		assertEquals(-1, ui.find(MultiSelectPopup.class).getHighlightedOption(), "nothing is highlighted");
		ui.press("enter");
		assertEquals(1, enter.get(), "Enter went on to the window");
		assertTrue(input.getTags().isEmpty());
	}

	@Test
	void anEmptyEnterWithoutListReachesTheWindow() {
		final AtomicInteger enter = new AtomicInteger();
		final TagsInput input = field(new Probe());
		final HeadlessUi ui = showInDialog(input, enter);
		ui.press("enter");
		assertEquals(1, enter.get());
		assertTrue(input.getTags().isEmpty());
	}

	@Test
	void aTextOfSpacesIsAnEmptyTextForEnter() {
		final AtomicInteger enter = new AtomicInteger();
		final Probe probe = new Probe();
		final TagsInput input = field(probe);
		final HeadlessUi ui = showInDialog(input, enter);
		ui.type("   ");
		ui.press("enter");
		assertEquals(1, enter.get(), "Enter went on to the window");
		assertTrue(input.getTags().isEmpty());
		assertTrue(probe.changes.isEmpty());
		assertTrue(probe.refusals.isEmpty());
	}

	@Test
	void aTypedTextIsNotGivenToTheWindow() {
		final AtomicInteger enter = new AtomicInteger();
		final TagsInput input = field(new Probe());
		final HeadlessUi ui = showInDialog(input, enter);
		ui.type("java");
		ui.press("enter");
		assertEquals(0, enter.get());
		assertEquals(List.of("java"), input.getTags());
	}

	@Test
	void editingATagWithTypedTextIsOneChange() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).tags("one", "two");
		final HeadlessUi ui = show(input);
		ui.type("x");
		final Chip chip = ui.findAll(Chip.class).get(0);
		ui.doubleClick(new Vector2f(chip.getOrigin().x() + 10, chip.getOrigin().y() + chip.getSize().y() / 2));
		assertEquals(List.of("two", "x"), input.getTags(), "the typed text was added, the tag left the list");
		assertEquals("one", input.getText());
		assertEquals(1, probe.changes.size(), "one change");
		assertEquals(List.of("two", "x"), probe.changes.get(0));
	}

	@Test
	void editingATagWithARefusedTypedTextDoesNothing() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).tags("one", "two");
		final HeadlessUi ui = show(input);
		ui.type("TWO");
		final Chip chip = ui.findAll(Chip.class).get(0);
		ui.doubleClick(new Vector2f(chip.getOrigin().x() + 10, chip.getOrigin().y() + chip.getSize().y() / 2));
		assertEquals(List.of("one", "two"), input.getTags());
		assertEquals("TWO", input.getText());
		assertTrue(probe.changes.isEmpty());
		assertEquals(1, probe.refusals.size());
	}

	@Test
	void hoveringARowDoesNotMakeItTheTargetOfEnter() {
		final Probe probe = new Probe();
		final TagsInput input = suggested(probe);
		final HeadlessUi ui = show(input);
		ui.type("ja");
		final MultiSelectPopup popup = ui.find(MultiSelectPopup.class);
		ui.pointerMove(WidgetInternals.rowClickPoint(popup, Integer.valueOf(1)));
		ui.frame();
		assertEquals(-1, popup.getHighlightedOption());
		ui.press("enter");
		assertEquals(List.of("ja"), input.getTags(), "Enter adds the typed text, not the hovered row");
	}

	@Test
	void aMultiSelectStillHighlightsTheHoveredRow() {
		final MultiSelect<String> select = MultiSelect.<String>create().option("a", "Alpha").option("b", "Beta");
		select.stretch();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("MultiSelect").size(500, 400)
				.content(Column.of(select)));
		select.requestFocus();
		ui.frame();
		ui.press("down");
		final MultiSelectPopup popup = ui.find(MultiSelectPopup.class);
		ui.pointerMove(WidgetInternals.rowClickPoint(popup, Integer.valueOf(1)));
		ui.frame();
		assertEquals(1, popup.getHighlightedOption());
	}

	@Test
	void theMoreChipTakesNoKeyOfTheCursor() {
		final Probe probe = new Probe();
		final List<String> names = new ArrayList<>();
		for (int iii = 0; iii < 20; iii++) {
			names.add("tag-number-" + iii);
		}
		final TagsInput input = field(probe).maxLines(1).tags(names);
		final HeadlessUi ui = show(input);
		ui.press("left");
		assertTrue(input.getChipCursor() >= input.getShownChipCount(), "the cursor is on the +N chip");
		ui.press("enter");
		ui.press("F2");
		ui.press("delete");
		assertEquals(20, input.getTags().size());
		assertEquals("", input.getText());
		assertTrue(probe.changes.isEmpty());
	}

	@Test
	void aDuplicateBehindTheMoreChipPutsTheCursorOnIt() {
		final Probe probe = new Probe();
		final List<String> names = new ArrayList<>();
		for (int iii = 0; iii < 20; iii++) {
			names.add("tag-number-" + iii);
		}
		final TagsInput input = field(probe).maxLines(1).tags(names);
		final HeadlessUi ui = show(input);
		assertTrue(input.getShownChipCount() < 19);
		ui.type("tag-number-19");
		ui.press("enter");
		assertEquals(1, probe.refusals.size());
		assertEquals(TagRefusal.Reason.DUPLICATE, probe.refusals.get(0).reason());
		assertTrue(input.getChipCursor() >= 0, "the cursor is on the +N stop, not off the tags");
	}

	@Test
	void aValidatorThatThrowsRefusesTheText() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).validator(text -> {
			throw new IllegalStateException("boom");
		});
		final HeadlessUi ui = show(input);
		ui.type("abc");
		ui.press("enter");
		assertTrue(input.getTags().isEmpty());
		assertEquals(1, probe.refusals.size());
		assertEquals(TagRefusal.Reason.INVALID, probe.refusals.get(0).reason());
		assertTrue(probe.refusals.get(0).message().contains("abc"));
		assertFalse(probe.refusals.get(0).message().contains("boom"), "a generic message");
		assertEquals("abc", input.getText());
		assertTrue(probe.changes.isEmpty());
	}

	@Test
	void aTooltipSetInOnRefuseSurvivesTheEndOfTheRefusal() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).tags("java");
		input.onRefuse((final TagRefusal refusal) -> input.setTooltip("mine"));
		final HeadlessUi ui = show(input);
		ui.type("java");
		ui.press("enter");
		assertEquals(1, probe.refusals.size());
		ui.type("x");
		assertEquals("mine", input.getTooltip());
	}

	@Test
	void theTooltipOfTheApplicationComesBackAfterTheRefusal() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).tags("java");
		input.setTooltip("Labels");
		final HeadlessUi ui = show(input);
		ui.type("java");
		ui.press("enter");
		assertEquals(probe.refusals.get(0).message(), input.getTooltip());
		ui.type("x");
		assertEquals("Labels", input.getTooltip());
	}

	@Test
	void theInvalidLookAndTheTooltipEndWithTheRefusal() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).tags("java");
		final HeadlessUi ui = show(input);
		ui.type("java");
		ui.press("enter");
		assertTrue((input.getStyleState() & StyleState.INVALID) != 0, "the invalid look while refused");
		ui.press("backspace");
		assertEquals(0, input.getStyleState() & StyleState.INVALID, "the invalid look ended");
		assertNull(input.getTooltip());
		assertNull(input.getRefusalMessage());
	}

	@Test
	void theMaximumAndTheNotSuggestedRefusalsAreTheTooltip() {
		final Probe probe = new Probe();
		final TagsInput maxed = field(probe).maxTags(1).tags("a");
		final HeadlessUi ui = show(maxed);
		ui.type("b");
		ui.press("enter");
		assertEquals(TagRefusal.Reason.MAX_REACHED, probe.refusals.get(0).reason());
		assertEquals(probe.refusals.get(0).message(), maxed.getTooltip());

		final Probe other = new Probe();
		final TagsInput only = field(other).suggestions(List.of("java")).onlySuggested(true);
		final HeadlessUi second = show(only);
		second.type("python");
		second.press("enter");
		assertEquals(TagRefusal.Reason.NOT_SUGGESTED, other.refusals.get(0).reason());
		assertEquals(other.refusals.get(0).message(), only.getTooltip());
	}

	@Test
	void tabWithTheListOpenAndNothingHighlightedMovesOnAndAddsTheText() {
		final Probe probe = new Probe();
		final TagsInput input = suggested(probe);
		final TextField other = TextField.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("TagsInput").size(500, 400)
				.content(Column.of(input, other)));
		input.requestFocus();
		ui.frame();
		ui.type("ko");
		assertTrue(input.isPopupOpen());
		ui.press("tab");
		assertFalse(input.isPopupOpen());
		assertSame(other, ui.getFocusedWidget());
		assertEquals(List.of("ko"), input.getTags());
	}

	@Test
	void aClickElsewhereWithTheListOpenClosesItAndAddsTheText() {
		final Probe probe = new Probe();
		final TagsInput input = suggested(probe);
		final TextField other = TextField.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("TagsInput").size(500, 400)
				.content(Column.of(other, input)));
		input.requestFocus();
		ui.frame();
		ui.type("ko");
		assertTrue(input.isPopupOpen());
		// a point of the window that neither the list nor the field covers
		ui.click(new Vector2f(480.0f, 5.0f));
		assertFalse(input.isPopupOpen());
		assertTrue(input.getTags().size() <= 1);
	}

	@Test
	void aPasteIntoADisabledFieldDoesNothing() {
		final Probe probe = new Probe();
		final TagsInput input = field(probe).tags("a");
		final TextField source = TextField.create();
		input.setDisabled(true);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("TagsInput").size(500, 400)
				.content(Column.of(source, input)));
		copyText(ui, source, "x,y");
		input.requestFocus();
		ui.frame();
		ui.press("ctrl+v");
		assertEquals(List.of("a"), input.getTags());
		assertEquals("", input.getText());
		assertTrue(probe.changes.isEmpty());
	}

	// ========================================================================
	// The keys of the field against the shortcuts of the window
	// ========================================================================

	private static HeadlessUi showWithShortcuts(final TagsInput input, final AtomicInteger letter,
			final AtomicInteger backspace, final AtomicInteger enter, final AtomicInteger paste) {
		input.stretch();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("TagsInput").size(500, 400)
				.content(Column.of(input, TextField.create()))
				.shortcut("x", letter::incrementAndGet)
				.shortcut("backspace", backspace::incrementAndGet)
				.shortcut("enter", enter::incrementAndGet)
				.shortcut("ctrl+v", paste::incrementAndGet));
		input.requestFocus();
		ui.frame();
		return ui;
	}

	@Test
	void typingARunsNoWindowShortcutWhileTheListIsClosed() {
		final AtomicInteger letter = new AtomicInteger();
		final AtomicInteger backspace = new AtomicInteger();
		final TagsInput input = field(new Probe());
		final HeadlessUi ui = showWithShortcuts(input, letter, backspace, new AtomicInteger(), new AtomicInteger());
		ui.type("xax");
		assertEquals("xax", input.getText());
		ui.press("backspace");
		assertEquals("xa", input.getText());
		ui.press("left");
		ui.press("right");
		assertEquals(0, letter.get(), "the letter is typed, the window's shortcut does not run");
		assertEquals(0, backspace.get(), "Backspace edits the field");
	}

	@Test
	void typingRunsNoWindowShortcutWhileTheListIsOpen() {
		final AtomicInteger letter = new AtomicInteger();
		final AtomicInteger backspace = new AtomicInteger();
		final TagsInput input = field(new Probe()).suggestions(List.of("xylophone", "xerox", "yacht"));
		final HeadlessUi ui = showWithShortcuts(input, letter, backspace, new AtomicInteger(), new AtomicInteger());
		ui.type("x");
		assertTrue(input.isPopupOpen());
		assertSame(input, ui.getFocusedWidget(), "the list never takes the focus");
		ui.type("ex");
		assertEquals("xex", input.getText());
		ui.press("backspace");
		assertEquals("xe", input.getText());
		assertEquals(0, letter.get());
		assertEquals(0, backspace.get());
	}

	@Test
	void backspaceIsTheFieldsEvenWithNothingToErase() {
		final AtomicInteger backspace = new AtomicInteger();
		final TagsInput input = field(new Probe());
		final HeadlessUi ui = showWithShortcuts(input, new AtomicInteger(), backspace, new AtomicInteger(),
				new AtomicInteger());
		// the field claims Backspace as a key of its text: the window's shortcut never runs while it has the focus
		ui.press("backspace");
		assertEquals(0, backspace.get());
		assertTrue(input.getTags().isEmpty());
	}

	@Test
	void enterWithAnEmptyOrBlankTextIsTheWindowsAndWithATextIsTheFields() {
		final AtomicInteger enter = new AtomicInteger();
		final TagsInput input = field(new Probe());
		final HeadlessUi ui = showWithShortcuts(input, new AtomicInteger(), new AtomicInteger(), enter,
				new AtomicInteger());
		ui.press("enter");
		assertEquals(1, enter.get(), "nothing to add: Enter is the window's");
		ui.type("ab");
		ui.press("enter");
		assertEquals(1, enter.get(), "a text to add: Enter is the field's");
		assertEquals(List.of("ab"), input.getTags());
		ui.type(" ");
		ui.press("enter");
		assertEquals(2, enter.get(), "a text of spaces: nothing to add, Enter is the window's");
		assertEquals(List.of("ab"), input.getTags());
	}

	@Test
	void enterOnAChipIsTheFieldsNotTheWindows() {
		final AtomicInteger enter = new AtomicInteger();
		final TagsInput input = field(new Probe()).tags("one");
		final HeadlessUi ui = showWithShortcuts(input, new AtomicInteger(), new AtomicInteger(), enter,
				new AtomicInteger());
		ui.press("left");
		assertEquals(0, input.getChipCursor());
		ui.press("enter");
		assertEquals(0, enter.get(), "Enter on a tag edits it");
		assertEquals("one", input.getText());
	}

	@Test
	void enterWithTheListOpenIsTheFieldsOnlyForAHighlightedSuggestion() {
		final AtomicInteger enter = new AtomicInteger();
		final TagsInput input = field(new Probe()).suggestions(List.of("Java", "Jakarta"));
		final HeadlessUi ui = showWithShortcuts(input, new AtomicInteger(), new AtomicInteger(), enter,
				new AtomicInteger());
		ui.press("down");
		assertTrue(input.isPopupOpen());
		final MultiSelectPopup popup = ui.find(MultiSelectPopup.class);
		assertEquals(-1, popup.getHighlightedOption());
		assertFalse(WidgetInternals.editsTextWith(input, new KeySpecial(), '\n', KeyKeyboard.CHARACTER),
				"nothing to take: Enter is not a key of the text");
		ui.press("down");
		ui.press("down");
		assertTrue(popup.getHighlightedOption() >= 0);
		assertTrue(WidgetInternals.editsTextWith(input, new KeySpecial(), '\n', KeyKeyboard.CHARACTER));
		ui.press("enter");
		assertEquals(0, enter.get(), "a highlighted suggestion is taken by Enter, not the window's");
		assertEquals(1, input.getTags().size());
	}

	@Test
	void theFieldAnswersForTheKeysOfTheTextWhileTheListIsOpen() {
		final TagsInput input = field(new Probe()).suggestions(List.of("xylophone", "xerox"));
		final HeadlessUi ui = showWithShortcuts(input, new AtomicInteger(), new AtomicInteger(), new AtomicInteger(),
				new AtomicInteger());
		ui.type("x");
		assertTrue(input.isPopupOpen());
		assertSame(input, ui.getFocusedWidget(), "the field keeps the focus: a held key repeats as it edits with it");
		final KeySpecial none = new KeySpecial();
		assertTrue(WidgetInternals.editsTextWith(input, none, 'a', KeyKeyboard.CHARACTER));
		assertTrue(WidgetInternals.editsTextWith(input, none, (char) 0x08, KeyKeyboard.CHARACTER));
		assertTrue(WidgetInternals.editsTextWith(input, none, (char) 0x7F, KeyKeyboard.CHARACTER));
		assertTrue(WidgetInternals.editsTextWith(input, none, ',', KeyKeyboard.CHARACTER));
		assertTrue(WidgetInternals.editsTextWith(input, none, null, KeyKeyboard.LEFT));
		assertFalse(WidgetInternals.editsTextWith(input, none, null, KeyKeyboard.UP));
		assertFalse(WidgetInternals.editsTextWith(input, none, '\t', KeyKeyboard.CHARACTER));
		// the list itself types nothing, and never takes the focus
		assertFalse(WidgetInternals.editsTextWith(ui.find(MultiSelectPopup.class), none, 'a', KeyKeyboard.CHARACTER));
	}

	@Test
	void theFieldClaimsItsKeysAndLeavesTheOtherShortcutsToTheWindow() {
		final TagsInput input = field(new Probe());
		final HeadlessUi ui = showWithShortcuts(input, new AtomicInteger(), new AtomicInteger(), new AtomicInteger(),
				new AtomicInteger());
		final KeySpecial none = new KeySpecial();
		assertTrue(WidgetInternals.editsTextWith(input, none, 'x', KeyKeyboard.CHARACTER));
		assertTrue(WidgetInternals.editsTextWith(input, none, null, KeyKeyboard.RIGHT));
		assertFalse(WidgetInternals.editsTextWith(input, none, '\n', KeyKeyboard.CHARACTER), "no text: Enter is the window's");
		assertFalse(WidgetInternals.editsTextWith(input, none, '\t', KeyKeyboard.CHARACTER));
		assertFalse(WidgetInternals.editsTextWith(input, none, null, KeyKeyboard.UP));
		ui.type("a");
		assertTrue(WidgetInternals.editsTextWith(input, none, '\n', KeyKeyboard.CHARACTER));
	}

	@Test
	void ctrlVPastesIntoTheFieldAndRunsNoWindowShortcut() {
		final AtomicInteger paste = new AtomicInteger();
		final TagsInput input = field(new Probe());
		final TextField source = TextField.create();
		input.stretch();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("TagsInput").size(500, 400)
				.content(Column.of(source, input)).shortcut("ctrl+v", paste::incrementAndGet));
		copyText(ui, source, "red,green");
		input.requestFocus();
		ui.frame();
		ui.press("ctrl+v");
		assertEquals(List.of("red", "green"), input.getTags());
		assertEquals(0, paste.get(), "Ctrl+V is the field's");
	}
}
