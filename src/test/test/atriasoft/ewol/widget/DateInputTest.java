/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Calendar;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.DateInput;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The typed date: the order of the language, the digits, the steps, the invalid dates, the calendar. */
class DateInputTest {
	private static final LocalDate TODAY = LocalDate.of(2026, 12, 6);

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	private static HeadlessUi show(final DateInput input) {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("DateInput").size(500, 500).content(Column.of(input)));
		input.requestFocus();
		return ui.frame();
	}

	private static List<String> shown(final DateInput input) {
		return Arrays.asList(input.getShownText(0), input.getShownText(1), input.getShownText(2));
	}

	@Test
	void theOrderAndThePlaceholdersFollowTheLanguage() {
		ETranslate.setLanguage("FR");
		final DateInput fr = DateInput.create();
		final HeadlessUi ui = show(fr);
		assertEquals("dd/MM/yyyy", fr.getPattern());
		assertEquals(List.of("jj", "mm", "aaaa"), shown(fr));
		ETranslate.setLanguage("EN");
		ui.frame();
		assertEquals("MM/dd/yyyy", fr.getPattern(), "the same field follows a change of language");
		assertEquals(List.of("mm", "dd", "yyyy"), shown(fr));
		assertEquals("/", fr.getSeparator());
	}

	@Test
	void theDigitsFillTheSegmentsAndAdvance() {
		ETranslate.setLanguage("FR");
		final List<LocalDate> changes = new ArrayList<>();
		final DateInput input = DateInput.create().onChange(changes::add);
		final HeadlessUi ui = show(input);
		ui.type("6");
		assertEquals(1, input.getActiveSegment(), "a 6 can not be followed by a digit of a day: next segment");
		assertEquals("06", input.getSegmentText(0));
		ui.type("1");
		assertEquals(1, input.getActiveSegment(), "a 1 may be followed: the month waits");
		ui.type("2");
		assertEquals(2, input.getActiveSegment(), "12 is full");
		assertEquals(List.of("06", "12", "aaaa"), shown(input));
		ui.type("202");
		assertTrue(changes.isEmpty(), "no date before the year is full");
		assertNull(input.getDate());
		ui.type("6");
		assertEquals(List.of(LocalDate.of(2026, 12, 6)), changes);
		assertEquals(LocalDate.of(2026, 12, 6), input.getDate());
		assertFalse(input.isInvalid());
	}

	@Test
	void theLanguageOrderIsUsedToType() {
		ETranslate.setLanguage("EN");
		final DateInput input = DateInput.create();
		show(input).type("12062026");
		assertEquals(LocalDate.of(2026, 12, 6), input.getDate(), "month, day, year in English");
	}

	@Test
	void aDateThatDoesNotExistIsInvalid() {
		ETranslate.setLanguage("FR");
		final List<LocalDate> changes = new ArrayList<>();
		final DateInput input = DateInput.create().onChange(changes::add);
		final HeadlessUi ui = show(input);
		ui.type("31022026");
		assertTrue(input.isInvalid(), "31/02 does not exist");
		assertNull(input.getDate());
		assertTrue(changes.isEmpty());
		// the user corrects the day: valid again, and heard
		ui.press("home");
		ui.type("28");
		assertFalse(input.isInvalid());
		assertEquals(LocalDate.of(2026, 2, 28), input.getDate());
		// the "2" typed first was a date already (02/02/2026): it was heard, then the 28
		assertEquals(List.of(LocalDate.of(2026, 2, 2), LocalDate.of(2026, 2, 28)), changes);
	}

	@Test
	void aForbiddenDateIsInvalidAndNotGiven() {
		ETranslate.setLanguage("FR");
		final List<LocalDate> changes = new ArrayList<>();
		final DateInput input = DateInput.create().minDate(LocalDate.of(2026, 12, 10)).onChange(changes::add);
		final HeadlessUi ui = show(input);
		ui.type("05122026");
		assertTrue(input.isInvalid(), "before the minimum");
		assertNull(input.getDate());
		assertTrue(changes.isEmpty());
		ui.press("home");
		ui.type("12");
		assertFalse(input.isInvalid());
		assertEquals(List.of(LocalDate.of(2026, 12, 12)), changes);
	}

	@Test
	void upAndDownStepAndWrap() {
		ETranslate.setLanguage("FR");
		final List<LocalDate> changes = new ArrayList<>();
		final DateInput input = DateInput.create(LocalDate.of(2026, 1, 31)).today(TODAY).onChange(changes::add);
		final HeadlessUi ui = show(input);
		ui.press("up");
		assertEquals(LocalDate.of(2026, 1, 1), input.getDate(), "the day wraps after the 31st");
		ui.press("down");
		assertEquals(LocalDate.of(2026, 1, 31), input.getDate());
		ui.press("right");
		ui.press("down");
		assertEquals(LocalDate.of(2026, 12, 31), input.getDate(), "the month wraps before January");
		ui.press("up");
		assertEquals(LocalDate.of(2026, 1, 31), input.getDate());
		assertEquals(4, changes.size(), "each step the user made is heard: " + changes);
		// an empty segment takes today's on a step
		final DateInput empty = DateInput.create().today(TODAY);
		final HeadlessUi other = show(empty);
		other.press("up");
		assertEquals("06", empty.getSegmentText(0));
		other.press("right");
		other.press("down");
		assertEquals("12", empty.getSegmentText(1));
	}

	@Test
	void theKeysMoveBetweenTheSegments() {
		ETranslate.setLanguage("FR");
		final DateInput input = DateInput.create();
		final HeadlessUi ui = show(input);
		assertEquals(0, input.getActiveSegment());
		ui.press("right");
		assertEquals(1, input.getActiveSegment());
		ui.type("/");
		assertEquals(2, input.getActiveSegment(), "the separator moves on");
		ui.press("right");
		assertEquals(2, input.getActiveSegment(), "no segment after the last");
		ui.press("left");
		assertEquals(1, input.getActiveSegment());
		ui.press("home");
		assertEquals(0, input.getActiveSegment());
		ui.press("end");
		assertEquals(2, input.getActiveSegment());
		ui.click(input.getSegmentWidget(1));
		assertEquals(1, input.getActiveSegment(), "a click activates a segment");
	}

	@Test
	void backspaceClearsTheSegment() {
		ETranslate.setLanguage("FR");
		final List<LocalDate> changes = new ArrayList<>();
		final DateInput input = DateInput.create(LocalDate.of(2026, 12, 6)).onChange(changes::add);
		final HeadlessUi ui = show(input);
		ui.press("right");
		ui.press("backspace");
		assertEquals("", input.getSegmentText(1));
		assertEquals(List.of("06", "mm", "2026"), shown(input));
		assertNull(input.getDate());
		assertEquals(1, changes.size());
		assertNull(changes.get(0), "a date that is not complete any more is none");
		ui.press("backspace");
		assertEquals(0, input.getActiveSegment(), "an empty segment goes back and clears the previous one");
		assertEquals("", input.getSegmentText(0));
		ui.press("delete");
		assertEquals("", input.getSegmentText(0));
	}

	@Test
	void theSettersEmitNothing() {
		final List<LocalDate> changes = new ArrayList<>();
		final DateInput input = DateInput.create().onChange(changes::add);
		show(input);
		input.setDate(LocalDate.of(2026, 3, 4));
		input.setMinDate(LocalDate.of(2026, 1, 1));
		input.setDate(null);
		input.setInvalid(true);
		assertTrue(input.isInvalid(), "the application marks a date invalid");
		assertTrue(changes.isEmpty());
		assertEquals(List.of("dd", "mm", "yyyy").size(), shown(input).size());
	}

	@Test
	void aMonthOfZeroDoesNotBreakTheDayStep() {
		ETranslate.setLanguage("FR");
		final DateInput input = DateInput.create().today(TODAY);
		final HeadlessUi ui = show(input);
		ui.press("right");
		ui.type("0");
		ui.press("left");
		ui.press("up");
		assertFalse(input.getSegmentText(0).isEmpty(), "the day stepped with a month that is not known yet");
		ui.press("right");
		ui.type("0");
		ui.press("left");
		ui.press("down");
		assertFalse(input.getSegmentText(0).isEmpty());
		assertNull(input.getDate());
	}

	@Test
	void aPartYearIsNotPaddedAndIsIncompleteWhenTheFocusIsLost() {
		ETranslate.setLanguage("FR");
		final List<LocalDate> changes = new ArrayList<>();
		final DateInput input = DateInput.create().onChange(changes::add);
		final TextField other = TextField.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("DateInput").size(500, 500)
				.content(Column.of(input, other)));
		input.requestFocus();
		ui.frame();
		ui.type("0602");
		ui.type("202");
		assertEquals("202", input.getSegmentText(2));
		assertFalse(input.isInvalid(), "the year is being typed");
		ui.click(other);
		assertEquals("202", input.getSegmentText(2), "the year is left as typed, not 0202");
		assertTrue(input.isInvalid(), "a year of three digits is incomplete");
		assertNull(input.getDate());
		assertEquals("L'année demande quatre chiffres", input.getTooltip());
		assertTrue(changes.isEmpty());
		// back in the field: the year is the segment being typed again, the user types it in full
		input.requestFocus();
		ui.frame();
		assertFalse(input.isInvalid());
		ui.type("2026");
		assertEquals(LocalDate.of(2026, 2, 6), input.getDate());
	}

	@Test
	void theCalendarOpensChoosesAndCloses() {
		ETranslate.setLanguage("FR");
		final List<LocalDate> changes = new ArrayList<>();
		final DateInput input = DateInput.create().today(TODAY).onChange(changes::add);
		final HeadlessUi ui = show(input);
		final List<Button> buttons = ui.findAll(Button.class);
		ui.click(buttons.get(buttons.size() - 1));
		assertTrue(input.isOpen());
		final Calendar calendar = ui.find(Calendar.class);
		ui.click(calendar.getDayWidget(LocalDate.of(2026, 12, 15)));
		assertFalse(input.isOpen(), "choosing closes");
		assertEquals(List.of(LocalDate.of(2026, 12, 15)), changes);
		assertEquals(List.of("15", "12", "2026"), shown(input));
		assertEquals(input, ui.getFocusedWidget(), "the focus is back on the field");
	}
}
