package sample.atriasoft.ewol;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

import org.atriasoft.ewol.widget.Calendar;
import org.atriasoft.ewol.widget.DateInput;
import org.atriasoft.ewol.widget.DateLocale;
import org.atriasoft.ewol.widget.DatePicker;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RangeMode;
import org.atriasoft.ewol.widget.Switch;
import org.atriasoft.ewol.widget.Widget;

/** The calendar (with forbidden days, with a range), the field that opens it and the field typed in segments. */
final class ShowcaseDatesPage extends ShowcasePage {
	@Override
	void fill(final List<Widget> sections) {
		final Label events = Label.muted(tr("showcase.dates.events.none"));

		// A calendar: no weekend, nothing before the 5th of the month, the week numbers
		final LocalDate today = LocalDate.now();
		final Calendar planning = Calendar.create().weekNumbers(true).minDate(today.withDayOfMonth(5))
				.maxDate(today.plusMonths(6))
				.forbidden(day -> day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY)
				.onChange(day -> events.setText(tr("showcase.dates.events.day", day)));
		// A range: the first click starts it, the second ends it, the days between show under the pointer
		final Calendar stay = Calendar.create().rangeMode(RangeMode.RANGE)
				.onRangeChange(range -> events.setText(tr("showcase.dates.events.range", range.start(), range.end())));
		// The week of the whole application: every calendar follows the switch at once
		final Switch monday = Switch.create(tr("showcase.dates.mondayFirst"))
				.checked(DateLocale.getFirstDayOfWeek() == DayOfWeek.MONDAY)
				.onChange(on -> DateLocale.setFirstDayOfWeek(on ? DayOfWeek.MONDAY : null));
		sections.add(section(tr("showcase.dates.calendar"),
				monday,
				row(stack(Label.muted(tr("showcase.dates.planning")), planning),
						stack(Label.muted(tr("showcase.dates.stay")), stay)),
				events));

		// The fields
		final DatePicker birthday = DatePicker.create().clearable(true).maxDate(today)
				.onChange(day -> events.setText(tr("showcase.dates.events.birthday", day)));
		final DateInput arrival = DateInput.create()
				.onChange(day -> events.setText(tr("showcase.dates.events.arrival", day)));
		final DateInput bad = DateInput.create().invalid(true);
		bad.setDate(today);
		final DatePicker off = DatePicker.create();
		off.setDate(today);
		off.disabled(true);
		sections.add(section(tr("showcase.dates.fields"),
				named(tr("showcase.dates.picker"), birthday),
				named(tr("showcase.dates.input"), arrival),
				named(tr("showcase.dates.invalid"), bad),
				named(tr("showcase.dates.disabled"), off),
				Label.muted(tr("showcase.dates.fields.note"))));
	}

	/** A label and its field on a row: the field keeps its own width. */
	private static Widget named(final String label, final Widget widget) {
		final Label text = new Label(label);
		text.minWidth(150);
		return row(text, widget);
	}
}
