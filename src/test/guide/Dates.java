package guide;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Calendar;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.DateInput;
import org.atriasoft.ewol.widget.DatePicker;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RangeMode;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;

public final class Dates {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("No date yet").id("status");
		// a month grid: no weekend, nothing before the 5th, the week starts as the language says
		final Calendar planning = Calendar.create()
				.minDate(LocalDate.of(2026, 12, 5))
				.forbidden(day -> day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY)
				.weekNumbers(true).id("planning")
				.onChange(day -> status.setText("Planning " + day));       // user actions only
		planning.setDate(LocalDate.of(2026, 12, 8));                      // a setter never emits
		// a range: the first click starts it, the second ends it
		final Calendar stay = Calendar.create().rangeMode(RangeMode.RANGE).id("stay")
				.month(YearMonth.of(2026, 12))                            // the month shown, today's by default
				.onRangeChange(range -> status.setText("Stay " + range.start() + " to " + range.end()));
		// a field with the calendar in a popover: the date is written as the language writes it
		final DatePicker birthday = DatePicker.create().clearable(true).maxDate(LocalDate.of(2026, 12, 6)).id("birthday")
				.onChange(day -> status.setText("Birthday " + day));       // null when the user cleared it
		// a typed date: segments in the order of the language (dd/MM/yyyy, MM/dd/yyyy), digits advance
		final DateInput arrival = DateInput.create().id("arrival")
				.onChange(day -> status.setText("Arrival " + day));        // null while the date is not complete or valid
		return Window.create("Dates").size(760, 520).content(Column.of(
				Row.of(planning, stay).gap(16),
				Row.of(birthday, arrival).gap(16),
				status
		).gap(12).padding(14));
	}
}
