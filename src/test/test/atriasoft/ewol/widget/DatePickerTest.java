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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Calendar;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.DatePicker;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The picker: the date as the language writes it, the calendar in a popover, the keys, the clear button. */
class DatePickerTest {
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

	private static HeadlessUi show(final DatePicker picker) {
		return HeadlessUi.show(() -> Window.create("DatePicker").size(500, 500).content(Column.of(picker)));
	}

	private static Button calendarButton(final HeadlessUi ui) {
		final List<Button> buttons = ui.findAll(Button.class);
		return buttons.get(buttons.size() - 1);
	}

	@Test
	void theDateIsWrittenInTheLanguage() {
		ETranslate.setLanguage("FR");
		final DatePicker picker = DatePicker.create(LocalDate.of(2026, 12, 6));
		final HeadlessUi ui = show(picker);
		assertTrue(ui.findAll(Label.class, label -> label.getText().startsWith("6 d")).size() == 1,
				"French: 6 déc. 2026");
		ETranslate.setLanguage("EN");
		ui.frame();
		assertTrue(ui.findAll(Label.class, label -> label.getText().startsWith("Dec 6")).size() == 1,
				"English: Dec 6, 2026");
		picker.setDate(null);
		ui.frame();
		assertTrue(ui.findAll(Label.class, label -> label.getText().equals("Choose a date")).size() == 1,
				"an empty picker invites to choose");
	}

	@Test
	void openChooseClose() {
		final List<LocalDate> changes = new ArrayList<>();
		final DatePicker picker = DatePicker.create().today(TODAY).onChange(changes::add);
		final HeadlessUi ui = show(picker);
		assertFalse(picker.isOpen());
		ui.click(calendarButton(ui));
		assertTrue(picker.isOpen(), "the button opens the calendar");
		final Calendar calendar = ui.find(Calendar.class);
		assertEquals(java.time.YearMonth.of(2026, 12), calendar.getShownMonth(), "it shows the month of today");
		ui.click(calendar.getDayWidget(LocalDate.of(2026, 12, 20)));
		assertFalse(picker.isOpen(), "choosing a day closes it");
		assertEquals(List.of(LocalDate.of(2026, 12, 20)), changes);
		assertEquals(LocalDate.of(2026, 12, 20), picker.getDate());
		// open again: it shows the date
		ui.click(picker);
		assertTrue(picker.isOpen(), "a click on the field opens it too");
		assertEquals(LocalDate.of(2026, 12, 20), ui.find(Calendar.class).getDate());
		ui.press("escape");
		assertFalse(picker.isOpen(), "Escape closes it");
		assertEquals(picker, ui.getFocusedWidget(), "and the focus goes back to the field");
		assertEquals(1, changes.size(), "closing chooses nothing");
	}

	@Test
	void aPressOnTheButtonOrTheFieldWhileOpenClosesIt() {
		final DatePicker picker = DatePicker.create().today(TODAY);
		final HeadlessUi ui = show(picker);
		final Button button = calendarButton(ui);
		ui.click(button);
		assertTrue(picker.isOpen());
		ui.click(button);
		assertFalse(picker.isOpen(), "the button toggles");
		ui.click(button);
		assertTrue(picker.isOpen(), "and opens again");
		ui.click(picker);
		assertFalse(picker.isOpen(), "a press on the field closes it too");
		assertEquals(0, ui.getWindow().getPopoverManager().getActivePopovers().size());
	}

	@Test
	void theDriverRefusesAClickOutsideTheCalendarAndItsAnchor() {
		final DatePicker picker = DatePicker.create().today(TODAY);
		final Button other = Button.create("Other");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("DatePicker").size(500, 500)
				.content(Column.of(picker, other)));
		picker.open();
		ui.frame();
		assertThrows(AssertionError.class, () -> ui.click(other), "the popover takes it: the click closes it");
		ui.click(ui.find(Calendar.class).getDayWidget(LocalDate.of(2026, 12, 6)));
		assertFalse(picker.isOpen());
	}

	@Test
	void escapeInTheListsGoesBackToTheDaysThenCloses() {
		ETranslate.setLanguage("EN");
		final DatePicker picker = DatePicker.create().today(TODAY);
		final HeadlessUi ui = show(picker);
		picker.open();
		ui.frame();
		final Calendar calendar = ui.find(Calendar.class);
		ui.click(ui.find(Button.class, button -> "2026".equals(button.getText())));
		assertNotNull(calendar.getYearWidget(2026), "the list of years is shown");
		ui.press("escape");
		assertTrue(picker.isOpen(), "Escape leaves the list first");
		assertNull(calendar.getYearWidget(2026));
		assertNotNull(calendar.getDayWidget(LocalDate.of(2026, 12, 6)), "back on the days");
		ui.click(ui.find(Button.class, button -> "December".equals(button.getText())));
		assertNotNull(calendar.getMonthWidget(3));
		ui.press("escape");
		assertTrue(picker.isOpen());
		assertNull(calendar.getMonthWidget(3));
		ui.press("escape");
		assertFalse(picker.isOpen(), "Escape on the days closes the popover");
	}

	@Test
	void theApplicationTooltipComesBackWhenTheDateIsValid() {
		final DatePicker picker = DatePicker.create().minDate(LocalDate.of(2026, 12, 3));
		picker.tooltip("Pick your day");
		show(picker);
		assertEquals("Pick your day", picker.getTooltip());
		picker.setDate(LocalDate.of(2026, 12, 1));
		assertTrue(picker.isInvalid());
		assertNotEquals("Pick your day", picker.getTooltip(), "the reason shows over it");
		picker.setDate(LocalDate.of(2026, 12, 5));
		assertFalse(picker.isInvalid());
		assertEquals("Pick your day", picker.getTooltip(), "the application's tooltip is back");
		picker.tooltip("Other");
		picker.setDate(LocalDate.of(2026, 12, 1));
		picker.tooltip("Changed while invalid");
		assertNotEquals("Changed while invalid", picker.getTooltip(), "the reason still shows");
		picker.setDate(null);
		assertEquals("Changed while invalid", picker.getTooltip());
	}

	@Test
	void theListenersHearTheDateAlreadyShown() {
		ETranslate.setLanguage("EN");
		final List<String> seen = new ArrayList<>();
		final List<HeadlessUi> uis = new ArrayList<>();
		final DatePicker picker = DatePicker.create().today(TODAY).onChange(day -> seen.add(uis
				.get(0).findAll(Label.class, label -> label.getText().contains(", 2026")).get(0).getText()));
		final HeadlessUi ui = show(picker);
		uis.add(ui);
		picker.open();
		ui.frame();
		ui.click(ui.find(Calendar.class).getDayWidget(LocalDate.of(2026, 12, 20)));
		assertEquals(List.of("Dec 20, 2026"), seen);
	}

	@Test
	void closeAndOpenFromTheCode() {
		final DatePicker picker = DatePicker.create().today(TODAY);
		final HeadlessUi ui = show(picker);
		picker.open();
		assertTrue(picker.isOpen());
		picker.open();
		assertEquals(1, ui.getWindow().getPopoverManager().getActivePopovers().size(), "open twice is open once");
		picker.close();
		assertFalse(picker.isOpen());
		picker.close();
		assertFalse(picker.isOpen());
	}

	@Test
	void theKeysOpenTheCalendar() {
		final DatePicker picker = DatePicker.create().today(TODAY);
		final HeadlessUi ui = show(picker);
		picker.requestFocus();
		ui.frame();
		ui.press("enter");
		assertTrue(picker.isOpen());
		ui.press("escape");
		assertFalse(picker.isOpen());
		ui.press("down");
		assertTrue(picker.isOpen());
		ui.press("escape");
		ui.type(" ");
		assertTrue(picker.isOpen());
	}

	@Test
	void theCalendarKeepsTheRulesOfThePicker() {
		final DatePicker picker = DatePicker.create().today(TODAY).minDate(LocalDate.of(2026, 12, 3))
				.maxDate(LocalDate.of(2026, 12, 28)).forbidden(day -> day.getDayOfWeek() == DayOfWeek.SATURDAY)
				.firstDayOfWeek(DayOfWeek.MONDAY).weekNumbers(true);
		final HeadlessUi ui = show(picker);
		picker.open();
		ui.frame();
		final Calendar calendar = ui.find(Calendar.class);
		assertFalse(calendar.isAllowed(LocalDate.of(2026, 12, 2)));
		assertFalse(calendar.isAllowed(LocalDate.of(2026, 12, 12)));
		assertEquals(DayOfWeek.MONDAY, calendar.getFirstDayOfWeek());
		assertTrue(calendar.isWeekNumbers());
	}

	@Test
	void clearableGivesNoneWhenCleared() {
		final List<LocalDate> changes = new ArrayList<>();
		final DatePicker picker = DatePicker.create(LocalDate.of(2026, 12, 6)).clearable(true).onChange(changes::add);
		final HeadlessUi ui = show(picker);
		final List<Button> buttons = ui.findAll(Button.class);
		assertEquals(2, buttons.size(), "the clear button shows for a date");
		ui.click(buttons.get(0));
		assertNull(picker.getDate());
		assertEquals(1, changes.size());
		assertNull(changes.get(0), "none is told as null");
		assertEquals(1, ui.findAll(Button.class).size(), "nothing left to clear");
		picker.setDate(LocalDate.of(2026, 1, 1));
		picker.requestFocus();
		ui.frame();
		ui.press("backspace");
		assertNull(picker.getDate(), "Backspace clears too");
		assertEquals(2, changes.size());
	}

	@Test
	void aDateOutOfTheRulesIsInvalidAndSettersEmitNothing() {
		final List<LocalDate> changes = new ArrayList<>();
		final DatePicker picker = DatePicker.create().minDate(LocalDate.of(2026, 12, 3)).onChange(changes::add);
		show(picker);
		picker.setDate(LocalDate.of(2026, 12, 1));
		assertTrue(picker.isInvalid(), "before the minimum");
		picker.setDate(LocalDate.of(2026, 12, 5));
		assertFalse(picker.isInvalid());
		picker.setInvalid(true);
		assertTrue(picker.isInvalid(), "the application marks it");
		assertTrue(changes.isEmpty());
	}
}
