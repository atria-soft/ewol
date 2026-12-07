package sample.atriasoft.ewol.gallery;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import org.atriasoft.ewol.widget.Calendar;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.DateInput;
import org.atriasoft.ewol.widget.DatePicker;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RangeMode;
import org.atriasoft.ewol.widget.RelativeTimeLabel;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Timer;
import org.atriasoft.ewol.widget.TimerFormat;
import org.atriasoft.ewol.widget.Widget;

/** The gallery entries about dates and time. */
public final class GalleryDates {
	private GalleryDates() {
	}

	static List<GalleryEntry> entries() {
		final GalleryFamily family = GalleryFamily.DATES;
		final Class<?> source = GalleryDates.class;
		return List.of(
				new GalleryEntry("calendar", family, source, GalleryDates::calendar),
				new GalleryEntry("calendarrange", family, source, GalleryDates::calendarRange),
				new GalleryEntry("datepicker", family, source, GalleryDates::datePicker),
				new GalleryEntry("dateinput", family, source, GalleryDates::dateInput),
				new GalleryEntry("relativetimelabel", family, source, GalleryDates::relativeTimeLabel),
				new GalleryEntry("timer", family, source, GalleryDates::timer));
	}

	static Widget calendar() {
		// gallery:begin calendar
		final Label status = Label.muted("No date yet");
		final Calendar planning = Calendar.create()
				.minDate(LocalDate.now())
				.forbidden(day -> day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY)
				.weekNumbers(true)
				.onChange(day -> status.setText("Planning " + day));
		planning.setDate(LocalDate.now().plusDays(3));
		return Column.of(planning, status).gap(8);
		// gallery:end
	}

	static Widget calendarRange() {
		// gallery:begin calendarrange
		final Label status = Label.muted("Click a first and a last day");
		final Calendar stay = Calendar.create().rangeMode(RangeMode.RANGE)
				.month(YearMonth.now())
				.onRangeChange(range -> status.setText("Stay " + range.start() + " to " + range.end()));
		return Column.of(stay, status).gap(8);
		// gallery:end
	}

	static Widget datePicker() {
		// gallery:begin datepicker
		final Label status = Label.muted("No birthday yet");
		final DatePicker birthday = DatePicker.create().clearable(true).maxDate(LocalDate.now())
				.onChange(day -> status.setText("Birthday " + day));
		return Row.of(birthday, status).gap(12);
		// gallery:end
	}

	static Widget dateInput() {
		// gallery:begin dateinput
		final Label status = Label.muted("Type a date");
		final DateInput arrival = DateInput.create()
				.onChange(day -> status.setText("Arrival " + day));
		return Row.of(arrival, status).gap(12);
		// gallery:end
	}

	static Widget relativeTimeLabel() {
		// gallery:begin relativetimelabel
		final Instant now = Instant.now();
		return Column.of(
				new RelativeTimeLabel(now.minus(Duration.ofMinutes(5))),
				new RelativeTimeLabel(now.minus(Duration.ofHours(3))),
				new RelativeTimeLabel(now.minus(Duration.ofDays(2)))).gap(4);
		// gallery:end
	}

	static Widget timer() {
		// gallery:begin timer
		final Label end = Label.muted("Running");
		final Timer countdown = Timer.countdown(Duration.ofSeconds(90)).buttons(true)
				.onEnd(() -> end.setText("Time is up"));
		final Timer stopwatch = Timer.stopwatch().format(TimerFormat.TENTHS);
		return Column.of(Row.of(countdown, end).gap(12), stopwatch).gap(8);
		// gallery:end
	}
}
