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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Calendar;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.DateInput;
import org.atriasoft.ewol.widget.DateLocale;
import org.atriasoft.ewol.widget.DatePicker;
import org.atriasoft.ewol.widget.DateRange;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RangeMode;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The calendar: first day of the week per language, limits, keys across months, events for the user only, ranges. */
class CalendarTest {
	private static final LocalDate TODAY = LocalDate.of(2026, 12, 6);

	private static Locale savedLocale;

	@BeforeAll
	static void setUpClass() {
		// the first day of English follows the region of the system (DateLocale): pin it, whatever the machine
		savedLocale = Locale.getDefault();
		Locale.setDefault(Locale.US);
		HeadlessUi.start();
	}

	@AfterAll
	static void tearDownClass() {
		Locale.setDefault(savedLocale);
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	private static HeadlessUi show(final Calendar calendar) {
		return HeadlessUi.show(() -> Window.create("Calendar").size(500, 500).content(Column.of(calendar)));
	}

	private static Calendar calendar() {
		return Calendar.create().today(TODAY).month(YearMonth.of(2026, 12));
	}

	private static List<String> texts(final HeadlessUi ui, final String prefix) {
		final List<String> out = new ArrayList<>();
		for (final Label label : ui.findAll(Label.class)) {
			out.add(label.getText());
		}
		return out;
	}

	@Test
	void theFirstDayOfTheWeekFollowsTheLanguage() {
		ETranslate.setLanguage("FR");
		assertEquals(DayOfWeek.MONDAY, calendar().getFirstDayOfWeek());
		ETranslate.setLanguage("EN");
		assertEquals(DayOfWeek.SUNDAY, calendar().getFirstDayOfWeek());
		ETranslate.setLanguage("EN");
		assertEquals(DayOfWeek.SATURDAY, calendar().firstDayOfWeek(DayOfWeek.SATURDAY).getFirstDayOfWeek(),
				"an override wins over the language");
	}

	@Test
	void theApplicationWideFirstDayWinsOverTheLanguageAndLosesToTheWidgetsOwn() {
		ETranslate.setLanguage("EN");
		DateLocale.setFirstDayOfWeek(DayOfWeek.MONDAY);
		try {
			assertEquals(DayOfWeek.MONDAY, calendar().getFirstDayOfWeek(), "the application wins over the language");
			assertEquals(DayOfWeek.MONDAY, DateInput.create().getFirstDayOfWeek());
			assertEquals(DayOfWeek.MONDAY, DatePicker.create().getFirstDayOfWeek());
			assertEquals(DayOfWeek.SATURDAY, calendar().firstDayOfWeek(DayOfWeek.SATURDAY).getFirstDayOfWeek(),
					"the widget's own wins over the application");
			assertEquals(DayOfWeek.SATURDAY, DateInput.create().firstDayOfWeek(DayOfWeek.SATURDAY).getFirstDayOfWeek());
		} finally {
			DateLocale.setFirstDayOfWeek(null);
		}
		assertEquals(DayOfWeek.SUNDAY, calendar().getFirstDayOfWeek(), "null gives the week of the language back");
	}

	@Test
	void aCalendarOnScreenFollowsAChangeOfTheApplicationWideFirstDay() {
		ETranslate.setLanguage("EN");
		final Calendar calendar = calendar();
		final HeadlessUi ui = show(calendar);
		try {
			assertEquals("Sun", texts(ui, "").get(2));
			DateLocale.setFirstDayOfWeek(DayOfWeek.MONDAY);
			ui.frame();
			assertEquals("Mon", texts(ui, "").get(2), "the shown calendar follows at once");
		} finally {
			DateLocale.setFirstDayOfWeek(null);
		}
	}

	@Test
	void theNamesAreInTheLanguageAndFollowAChangeOfLanguage() {
		ETranslate.setLanguage("FR");
		final Calendar calendar = calendar();
		final HeadlessUi ui = show(calendar);
		final List<String> fr = texts(ui, "");
		assertEquals("Décembre", findButtonText(ui, "Décembre"));
		assertEquals("Lun", fr.get(2), "Monday first in French, after the month and the year: " + fr);
		ETranslate.setLanguage("EN");
		ui.frame();
		final List<String> en = texts(ui, "");
		assertEquals("Sun", en.get(2), "Sunday first in English: " + en);
		assertEquals("December", findButtonText(ui, "December"));
	}

	private static String findButtonText(final HeadlessUi ui, final String text) {
		return ui.find(Button.class, button -> text.equals(button.getText())).getText();
	}

	@Test
	void theDaysOfTheOtherMonthsAreShownAndChosen() {
		final List<LocalDate> changes = new ArrayList<>();
		final Calendar calendar = calendar().onChange(changes::add);
		final HeadlessUi ui = show(calendar);
		// Dec 2026 starts on a Tuesday: with Sunday first, Nov 29 and 30 come first
		assertNotNull(calendar.getDayWidget(LocalDate.of(2026, 11, 29)));
		assertNotNull(calendar.getDayWidget(LocalDate.of(2027, 1, 2)));
		ui.click(calendar.getDayWidget(LocalDate.of(2027, 1, 2)));
		assertEquals(List.of(LocalDate.of(2027, 1, 2)), changes);
		assertEquals(YearMonth.of(2027, 1), calendar.getShownMonth(), "the calendar goes to the month of the day");
		assertEquals(LocalDate.of(2027, 1, 2), calendar.getDate());
	}

	@Test
	void chosenByTheUserFiresButSettersDoNot() {
		final List<LocalDate> changes = new ArrayList<>();
		final Calendar calendar = calendar().onChange(changes::add);
		final HeadlessUi ui = show(calendar);
		calendar.setDate(LocalDate.of(2026, 12, 10));
		calendar.showMonth(YearMonth.of(2026, 11));
		calendar.setDate(null);
		calendar.setMinDate(LocalDate.of(2026, 1, 1));
		assertTrue(changes.isEmpty(), "the setters emit nothing");
		calendar.showMonth(YearMonth.of(2026, 12));
		ui.click(calendar.getDayWidget(LocalDate.of(2026, 12, 15)));
		assertEquals(List.of(LocalDate.of(2026, 12, 15)), changes);
		assertEquals(LocalDate.of(2026, 12, 15), calendar.getDate());
		ui.checkLayout();
	}

	@Test
	void forbiddenDaysAreNotChosen() {
		final List<LocalDate> changes = new ArrayList<>();
		final Calendar calendar = calendar().minDate(LocalDate.of(2026, 12, 3)).maxDate(LocalDate.of(2026, 12, 28))
				.forbidden(day -> day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY)
				.forbiddenDates(List.of(LocalDate.of(2026, 12, 25))).onChange(changes::add);
		final HeadlessUi ui = show(calendar);
		assertFalse(calendar.isAllowed(LocalDate.of(2026, 12, 2)), "before the minimum");
		assertFalse(calendar.isAllowed(LocalDate.of(2026, 12, 29)), "after the maximum");
		assertFalse(calendar.isAllowed(LocalDate.of(2026, 12, 12)), "a Saturday: the predicate");
		assertFalse(calendar.isAllowed(LocalDate.of(2026, 12, 25)), "a day of the set");
		assertTrue(calendar.isAllowed(LocalDate.of(2026, 12, 14)));
		ui.click(calendar.getDayWidget(LocalDate.of(2026, 12, 12)));
		ui.click(calendar.getDayWidget(LocalDate.of(2026, 12, 25)));
		ui.click(calendar.getDayWidget(LocalDate.of(2026, 12, 2)));
		assertTrue(changes.isEmpty(), "a forbidden day is not chosen: " + changes);
		assertNull(calendar.getDate());
		ui.click(calendar.getDayWidget(LocalDate.of(2026, 12, 14)));
		assertEquals(List.of(LocalDate.of(2026, 12, 14)), changes);
	}

	@Test
	void theKeysMoveByDayAndWeekAcrossMonths() {
		final Calendar calendar = calendar().date(LocalDate.of(2026, 12, 31));
		final HeadlessUi ui = show(calendar);
		calendar.requestFocus();
		ui.frame();
		ui.press("right");
		assertEquals(LocalDate.of(2027, 1, 1), calendar.getCursorDate());
		assertEquals(YearMonth.of(2027, 1), calendar.getShownMonth());
		ui.press("down");
		assertEquals(LocalDate.of(2027, 1, 8), calendar.getCursorDate());
		ui.press("up");
		ui.press("up");
		assertEquals(LocalDate.of(2026, 12, 25), calendar.getCursorDate());
		assertEquals(YearMonth.of(2026, 12), calendar.getShownMonth());
		ui.press("left");
		assertEquals(LocalDate.of(2026, 12, 24), calendar.getCursorDate());
		assertEquals(LocalDate.of(2026, 12, 31), calendar.getDate(), "the keys move, they do not choose");
	}

	@Test
	void pageKeysMoveByMonthAndYearAndHomeEndByWeek() {
		ETranslate.setLanguage("EN");
		final Calendar calendar = calendar().date(LocalDate.of(2026, 12, 31));
		final HeadlessUi ui = show(calendar);
		calendar.requestFocus();
		ui.frame();
		ui.press("pageup");
		assertEquals(LocalDate.of(2026, 11, 30), calendar.getCursorDate(), "Dec 31 a month back is Nov 30");
		ui.press("pagedown");
		assertEquals(LocalDate.of(2026, 12, 30), calendar.getCursorDate());
		ui.press("shift+pagedown");
		assertEquals(LocalDate.of(2027, 12, 30), calendar.getCursorDate());
		ui.press("shift+pageup");
		ui.press("shift+pageup");
		assertEquals(LocalDate.of(2025, 12, 30), calendar.getCursorDate());
		// Sunday first: Dec 30 2025 is a Tuesday
		ui.press("home");
		assertEquals(LocalDate.of(2025, 12, 28), calendar.getCursorDate());
		ui.press("end");
		assertEquals(LocalDate.of(2026, 1, 3), calendar.getCursorDate());
	}

	@Test
	void enterAndSpaceChooseTheDayOfTheCursor() {
		final List<LocalDate> changes = new ArrayList<>();
		final Calendar calendar = calendar().date(LocalDate.of(2026, 12, 10)).onChange(changes::add);
		final HeadlessUi ui = show(calendar);
		calendar.requestFocus();
		ui.frame();
		ui.press("right");
		ui.press("enter");
		assertEquals(List.of(LocalDate.of(2026, 12, 11)), changes);
		ui.press("right");
		ui.type(" ");
		assertEquals(List.of(LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 12)), changes);
		assertEquals(LocalDate.of(2026, 12, 12), calendar.getDate());
	}

	@Test
	void theKeysSkipForbiddenDaysAndStopAtTheLimits() {
		final Calendar calendar = calendar().date(LocalDate.of(2026, 12, 4))
				.forbidden(day -> day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY)
				.maxDate(LocalDate.of(2026, 12, 8));
		final HeadlessUi ui = show(calendar);
		calendar.requestFocus();
		ui.frame();
		// Friday Dec 4: the weekend is skipped
		ui.press("right");
		assertEquals(LocalDate.of(2026, 12, 7), calendar.getCursorDate());
		ui.press("right");
		assertEquals(LocalDate.of(2026, 12, 8), calendar.getCursorDate());
		ui.press("right");
		assertEquals(LocalDate.of(2026, 12, 8), calendar.getCursorDate(), "the maximum blocks");
		ui.press("pagedown");
		assertEquals(LocalDate.of(2026, 12, 8), calendar.getCursorDate(), "nothing allowed a month later");
		ui.press("left");
		ui.press("left");
		assertEquals(LocalDate.of(2026, 12, 4), calendar.getCursorDate());
		// Enter on the cursor chooses it
		ui.press("enter");
		assertEquals(LocalDate.of(2026, 12, 4), calendar.getDate());
	}

	@Test
	void theMonthAndTheYearAreChosenFromLists() {
		ETranslate.setLanguage("EN");
		final List<LocalDate> changes = new ArrayList<>();
		final Calendar calendar = calendar().onChange(changes::add);
		final HeadlessUi ui = show(calendar);
		assertEquals(TODAY.getYear() - 100, calendar.getFirstYear(), "no limit: 100 years around today");
		assertEquals(TODAY.getYear() + 100, calendar.getLastYear());
		ui.click(ui.find(Button.class, button -> "December".equals(button.getText())));
		assertTrue(ui.findAll(Label.class, label -> "Mar".equals(label.getText())).size() == 1, "the months are listed");
		ui.click(calendar.getMonthWidget(3));
		assertEquals(YearMonth.of(2026, 3), calendar.getShownMonth());
		assertNotNull(calendar.getDayWidget(LocalDate.of(2026, 3, 15)), "back on the days");
		ui.click(ui.find(Button.class, button -> "2026".equals(button.getText())));
		ui.click(calendar.getYearWidget(2030));
		assertEquals(YearMonth.of(2030, 3), calendar.getShownMonth());
		assertTrue(changes.isEmpty(), "choosing a month or a year is not choosing a day");
	}

	@Test
	void theListOfYearsFollowsTheLimits() {
		final Calendar calendar = calendar().minDate(LocalDate.of(2024, 5, 1)).maxDate(LocalDate.of(2027, 2, 1));
		assertEquals(2024, calendar.getFirstYear());
		assertEquals(2027, calendar.getLastYear());
		calendar.showMonth(YearMonth.of(2030, 1));
		assertEquals(YearMonth.of(2027, 2), calendar.getShownMonth(), "the month stays inside the limits");
	}

	@Test
	void thePreviousAndNextButtonsStopAtTheLimits() {
		final Calendar calendar = calendar().minDate(LocalDate.of(2026, 11, 20)).maxDate(LocalDate.of(2027, 1, 5));
		final HeadlessUi ui = show(calendar);
		final List<Button> buttons = ui.findAll(Button.class);
		final Button previous = buttons.get(0);
		final Button next = buttons.get(3);
		ui.click(previous);
		assertEquals(YearMonth.of(2026, 11), calendar.getShownMonth());
		assertTrue(previous.isDisabled(), "no month before the minimum (a click on it does nothing)");
		ui.click(next);
		ui.click(next);
		assertEquals(YearMonth.of(2027, 1), calendar.getShownMonth());
		assertTrue(next.isDisabled(), "no month after the maximum");
	}

	@Test
	void weekNumbersFollowTheWeekRulesOfTheLanguage() {
		ETranslate.setLanguage("FR");
		final Calendar calendar = calendar().weekNumbers(true);
		final HeadlessUi ui = show(calendar);
		final List<String> all = texts(ui, "");
		// Dec 2026, Monday first (ISO): the weeks 49 to 53 and the first of 2027
		assertTrue(all.containsAll(List.of("49", "50", "51", "52", "53")), all.toString());
		ui.checkLayout();
	}

	@Test
	void aRangeIsTwoClicksWithAPreview() {
		final List<DateRange> ranges = new ArrayList<>();
		final List<LocalDate> days = new ArrayList<>();
		final Calendar calendar = calendar().rangeMode(RangeMode.RANGE).onRangeChange(ranges::add).onChange(days::add);
		final HeadlessUi ui = show(calendar);
		ui.click(calendar.getDayWidget(LocalDate.of(2026, 12, 10)));
		assertEquals(LocalDate.of(2026, 12, 10), calendar.getRangeStart());
		assertNull(calendar.getRangeEnd());
		assertTrue(ranges.isEmpty(), "the first click starts the range");
		ui.hover(calendar.getDayWidget(LocalDate.of(2026, 12, 14)));
		assertNull(calendar.getRange(), "a preview is not a range");
		ui.click(calendar.getDayWidget(LocalDate.of(2026, 12, 14)));
		assertEquals(List.of(new DateRange(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 14))), ranges);
		assertTrue(days.isEmpty(), "a range reports ranges");
		// a third click starts again; a second click before the first day swaps them
		ui.click(calendar.getDayWidget(LocalDate.of(2026, 12, 20)));
		assertNull(calendar.getRangeEnd());
		ui.click(calendar.getDayWidget(LocalDate.of(2026, 12, 16)));
		assertEquals(new DateRange(LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 20)), calendar.getRange());
		assertEquals(2, ranges.size());
		assertTrue(calendar.getRange().contains(LocalDate.of(2026, 12, 18)));
		calendar.setRange(null);
		assertEquals(2, ranges.size(), "setters emit nothing");
	}

	@Test
	void aRangeAcrossAForbiddenDayIsRefused() {
		final List<DateRange> ranges = new ArrayList<>();
		final LocalDate forbidden = LocalDate.of(2026, 12, 12);
		final Calendar calendar = calendar().rangeMode(RangeMode.RANGE).forbidden(day -> day.equals(forbidden))
				.onRangeChange(ranges::add);
		final HeadlessUi ui = show(calendar);
		ui.click(calendar.getDayWidget(LocalDate.of(2026, 12, 10)));
		ui.hover(calendar.getDayWidget(LocalDate.of(2026, 12, 14)));
		assertEquals("Calendar.day.range", calendar.getDayWidget(LocalDate.of(2026, 12, 11)).getStyleName());
		assertEquals("Calendar.day", calendar.getDayWidget(LocalDate.of(2026, 12, 13)).getStyleName(),
				"the preview stops before the forbidden day");
		assertEquals("Calendar.day", calendar.getDayWidget(LocalDate.of(2026, 12, 14)).getStyleName());
		ui.click(calendar.getDayWidget(LocalDate.of(2026, 12, 14)));
		assertTrue(ranges.isEmpty(), "a second click beyond the forbidden day does nothing");
		assertEquals(LocalDate.of(2026, 12, 10), calendar.getRangeStart(), "the start stays pending");
		assertNull(calendar.getRangeEnd());
		// the same going back
		ui.click(calendar.getDayWidget(LocalDate.of(2026, 12, 11)));
		assertEquals(List.of(new DateRange(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 11))), ranges,
				"a day on the near side ends the range");
		// a new range from the other side
		ui.click(calendar.getDayWidget(LocalDate.of(2026, 12, 15)));
		ui.click(calendar.getDayWidget(LocalDate.of(2026, 12, 9)));
		assertEquals(1, ranges.size(), "refused backwards too");
		assertEquals(LocalDate.of(2026, 12, 15), calendar.getRangeStart());
	}

	@Test
	void escapeInTheListsGoesBackToTheDays() {
		ETranslate.setLanguage("EN");
		final Calendar calendar = calendar();
		final HeadlessUi ui = show(calendar);
		ui.click(ui.find(Button.class, button -> "December".equals(button.getText())));
		assertNotNull(calendar.getMonthWidget(3));
		ui.press("escape");
		assertNull(calendar.getMonthWidget(3), "the months are gone");
		assertNotNull(calendar.getDayWidget(TODAY), "back on the days");
		ui.click(ui.find(Button.class, button -> "2026".equals(button.getText())));
		assertNotNull(calendar.getYearWidget(2026));
		ui.press("escape");
		assertNull(calendar.getYearWidget(2026));
		assertNotNull(calendar.getDayWidget(TODAY));
	}

	@Test
	void thePagesOfYearsMoveTheCursorByTheSameStep() {
		final List<LocalDate> changes = new ArrayList<>();
		final Calendar calendar = calendar().minDate(LocalDate.of(1999, 1, 1)).maxDate(LocalDate.of(2030, 12, 31))
				.onChange(changes::add);
		calendar.showMonth(YearMonth.of(2018, 12));
		final HeadlessUi ui = show(calendar);
		ui.click(ui.find(Button.class, button -> "2018".equals(button.getText())));
		final List<Button> buttons = ui.findAll(Button.class);
		final Button next = buttons.get(3);
		ui.click(next);
		// the page 2019-2038 holds the years up to 2030: the cursor 2018 + 20 is clamped to the last year
		ui.press("enter");
		assertEquals(YearMonth.of(2030, 12), calendar.getShownMonth(), "Enter chooses the cursor, clamped to the limit");
		assertTrue(changes.isEmpty());
		// from 2030 back: the previous page, the cursor 20 years before
		ui.click(ui.find(Button.class, button -> "2030".equals(button.getText())));
		ui.click(buttons.get(0));
		ui.press("enter");
		assertEquals(YearMonth.of(2010, 12), calendar.getShownMonth(), "the cursor moved by one page");
	}

	@Test
	void theTodayButtonChoosesToday() {
		final List<LocalDate> changes = new ArrayList<>();
		final Calendar calendar = calendar().todayButton(true).onChange(changes::add);
		final HeadlessUi ui = show(calendar);
		calendar.showMonth(YearMonth.of(2025, 2));
		ui.frame();
		ui.click(ui.find(Button.class, button -> "Today".equals(button.getText())));
		assertEquals(List.of(TODAY), changes);
		assertEquals(YearMonth.of(2026, 12), calendar.getShownMonth());
	}
}
