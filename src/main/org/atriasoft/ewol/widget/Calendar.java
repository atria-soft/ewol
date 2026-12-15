package org.atriasoft.ewol.widget;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.time.temporal.WeekFields;
import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import org.atriasoft.etk.Color;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A month of days to choose a date from. The header has the buttons of the previous and the next month and the month
 * and the year, each a button that opens a list to choose from; under it, the weekdays and the days of the month.
 * <pre>{@code
 * Calendar.create().date(LocalDate.of(2026, 12, 6)).onChange(day -> show(day));
 * Calendar.create().minDate(today).forbidden(day -> day.getDayOfWeek() == DayOfWeek.SUNDAY).weekNumbers(true);
 * Calendar.create().rangeMode(RangeMode.RANGE).onRangeChange(range -> book(range.start(), range.end()));
 * }</pre>
 *
 * <p>The month names, the weekday names and the first day of the week follow the language of ewol
 * ({@code ETranslate.getLocale()}: Monday first in French, Sunday first in English); {@link #setFirstDayOfWeek}
 * overrides the day. The days of the previous and the next month that fill the first and the last week are shown
 * dimmed, and a click on one chooses it (the calendar then shows its month) when the day is allowed. Today has a ring;
 * the chosen day is filled with the accent color.</p>
 *
 * <p>A day is forbidden (grey, not chosen by a click or a key) when it is before {@link #setMinDate}, after
 * {@link #setMaxDate}, in {@link #setForbiddenDates} or when {@link #setForbidden} says so. The years of the list run
 * from the minimum to the maximum, or 100 years around today when there is none.</p>
 *
 * <p>Keys (the calendar is one tab stop): the arrows move the day by one day or one week, Page Up and Page Down by one
 * month (with Shift by one year), Home and End go to the start and the end of the week, Enter and Space choose the day.
 * The keys skip the forbidden days, and do nothing when no allowed day is left in that direction. In the lists of
 * months and years the arrows move, Enter and Space choose.</p>
 *
 * <p>{@link #CHANGE} ({@link #onChange}) tells the day the user chose; in {@link RangeMode#RANGE} mode
 * {@link #RANGE_CHANGE} ({@link #onRangeChange}) tells the range when the second day is chosen. The setters
 * ({@link #setDate}, {@link #showMonth}...) never emit.</p>
 *
 * <p>A range never holds a forbidden day: the preview under the pointer stops at the last allowed day before the first
 * forbidden one, and a second click beyond a forbidden day is refused (nothing happens, the first day stays chosen and
 * waits for another one).</p>
 *
 * <p>Theme: {@code Calendar} (the frame, {@code gap} between the header and the days), {@code Calendar.nav} and
 * {@code Calendar.title} (the header buttons), {@code Calendar.weekday} and {@code Calendar.week} (the names and the
 * numbers), {@code Calendar.day} with the variants {@code .other}, {@code .today}, {@code .range}, {@code .selected} and
 * {@code .forbidden} (the days; {@code cell-width}, {@code cell-height}), and {@code Calendar.choice} with the same
 * variants for the months and the years.</p>
 */
public final class Calendar extends AbstractBox {
	/** The user chose a day (a click, Enter, Space, the Today button; never a setter): the day. */
	public static final WidgetEvent<LocalDate> CHANGE = WidgetEvent.of(Calendar.class, "CHANGE");
	/** The user chose the last day of a range, in {@link RangeMode#RANGE} mode: the range. */
	public static final WidgetEvent<DateRange> RANGE_CHANGE = WidgetEvent.of(Calendar.class, "RANGE_CHANGE");

	private static final float DEFAULT_GAP = 4.0f;
	private static final int DAY_ROWS = 6;
	private static final int WEEK_DAYS = 7;
	private static final int YEAR_COLUMNS = 4;
	private static final int YEAR_ROWS = 5;
	private static final int YEARS_PER_PAGE = YEAR_COLUMNS * YEAR_ROWS;
	private static final int MONTH_COLUMNS = 4;
	private static final int MONTH_ROWS = 3;
	/** Years around today the list gives when the calendar has no limit. */
	private static final int DEFAULT_YEARS_AROUND = 100;
	private static final int SEARCH_DAYS = 400;

	/** What the body of the calendar shows. */
	private enum View {
		DAYS, MONTHS, YEARS
	}

	private final DateRules rules = new DateRules();
	private final Column root = Column.create();
	private final Button previousButton = Button.icon("chevron-left");
	private final Button nextButton = Button.icon("chevron-right");
	private final Button monthButton = Button.create("");
	private final Button yearButton = Button.create("");
	private final Button todayButton = Button.create("");
	private final PageStack pages = new PageStack();
	private final CalendarCell[] weekdayCells = new CalendarCell[WEEK_DAYS];
	private final CalendarCell[] weekCells = new CalendarCell[DAY_ROWS + 1];
	private final CalendarCell[] dayCells = new CalendarCell[DAY_ROWS * WEEK_DAYS];
	private final CalendarCell[] monthCells = new CalendarCell[MONTH_ROWS * MONTH_COLUMNS];
	private final CalendarCell[] yearCells = new CalendarCell[YEARS_PER_PAGE];

	private YearMonth shown = YearMonth.now();
	private LocalDate selected = null;
	private LocalDate rangeStart = null;
	private LocalDate rangeEnd = null;
	/** The day under the pointer, for the preview of a range. */
	private LocalDate hoverDay = null;
	/** The day the keys act on, null until the calendar needs one. */
	private LocalDate cursor = null;
	private LocalDate todayOverride = null;
	private DayOfWeek firstDayOverride = null;
	private boolean weekNumbers = false;
	private boolean todayShown = false;
	private RangeMode rangeMode = RangeMode.SINGLE;
	private View view = View.DAYS;
	/** The month (1 to 12) the keys act on in the list of months. */
	private int monthCursor = 1;
	/** The year the keys act on in the list of years. */
	private int yearCursor = 0;
	/** The first year of the page of the list of years. */
	private int yearPage = 0;
	/** The revision of the texts the names were written with. */
	private int textRevision = -1;
	/** The revision of the application-wide first day of the week the cells were written with. */
	private int weekRevision = -1;

	/** A calendar that shows the month of today, with no day chosen. */
	public Calendar() {
		this.propertyStretch = false;
		setPart(this.root);
		setFocusable(true);
		setTabStop(true);
		buildHeader();
		buildBody();
		buildFooter();
		this.root.setGap(DEFAULT_GAP);
		refresh();
	}

	// ========================================================================
	// Building
	// ========================================================================

	private void buildHeader() {
		this.previousButton.setStyleName("Calendar.nav");
		this.nextButton.setStyleName("Calendar.nav");
		this.monthButton.setStyleName("Calendar.title");
		this.yearButton.setStyleName("Calendar.title");
		for (final Button button : new Button[] { this.previousButton, this.nextButton, this.monthButton, this.yearButton }) {
			button.setFocusable(false);
			button.setTabStop(false);
		}
		this.previousButton.onClick(() -> userStep(-1));
		this.nextButton.onClick(() -> userStep(1));
		this.monthButton.onClick(() -> userView(View.MONTHS));
		this.yearButton.onClick(() -> userView(View.YEARS));
		final Row header = Row.create();
		header.setGap(DEFAULT_GAP);
		header.add(this.previousButton, Spacer.flex(), this.monthButton, this.yearButton, Spacer.flex(), this.nextButton);
		this.root.add(header);
	}

	private CalendarCell cell() {
		return new CalendarCell(this);
	}

	private void buildBody() {
		// the days: the weekday names, then six weeks of seven days, a column of week numbers on the left
		final Column days = Column.create();
		final Row names = Row.create();
		this.weekCells[0] = cell();
		names.add(this.weekCells[0]);
		for (int iii = 0; iii < WEEK_DAYS; iii++) {
			this.weekdayCells[iii] = cell();
			names.add(this.weekdayCells[iii]);
		}
		days.add(names);
		for (int row = 0; row < DAY_ROWS; row++) {
			final Row week = Row.create();
			this.weekCells[row + 1] = cell();
			week.add(this.weekCells[row + 1]);
			for (int col = 0; col < WEEK_DAYS; col++) {
				final int index = row * WEEK_DAYS + col;
				this.dayCells[index] = cell();
				week.add(this.dayCells[index]);
			}
			days.add(week);
		}
		this.pages.addPage(days);
		// the months: three rows of four, as wide as the days
		final Column months = Column.create();
		for (int row = 0; row < MONTH_ROWS; row++) {
			final Row line = Row.create();
			for (int col = 0; col < MONTH_COLUMNS; col++) {
				final int index = row * MONTH_COLUMNS + col;
				this.monthCells[index] = cell();
				line.add(this.monthCells[index]);
			}
			months.add(line);
		}
		this.pages.addPage(months);
		// the years: five rows of four, a page of twenty
		final Column years = Column.create();
		for (int row = 0; row < YEAR_ROWS; row++) {
			final Row line = Row.create();
			for (int col = 0; col < YEAR_COLUMNS; col++) {
				final int index = row * YEAR_COLUMNS + col;
				this.yearCells[index] = cell();
				line.add(this.yearCells[index]);
			}
			years.add(line);
		}
		this.pages.addPage(years);
		this.pages.show(0);
		this.root.add(this.pages);
	}

	private void buildFooter() {
		this.todayButton.setStyleName("Calendar.title");
		this.todayButton.setFocusable(false);
		this.todayButton.setTabStop(false);
		this.todayButton.onClick(this::userToday);
		this.todayButton.setVisible(false);
		this.root.add(this.todayButton);
	}

	// ========================================================================
	// The chosen day
	// ========================================================================

	/** @return the day chosen, null for none */
	public LocalDate getDate() {
		return this.selected;
	}

	/**
	 * Choose a day (or none) and show its month. Nothing is emitted.
	 * @param date the day, null for none
	 */
	public void setDate(final LocalDate date) {
		this.selected = date;
		if (date != null) {
			this.shown = YearMonth.from(date);
			this.cursor = date;
		}
		refresh();
	}

	/**
	 * Fluent {@link #setDate(LocalDate)}.
	 * @param date the day, null for none
	 * @return this widget
	 */
	public Calendar date(final LocalDate date) {
		setDate(date);
		return this;
	}

	/** @return the month shown */
	public YearMonth getShownMonth() {
		return this.shown;
	}

	/**
	 * Show a month (a minimum or a maximum limits it). Nothing is emitted.
	 * @param month the month
	 */
	public void showMonth(final YearMonth month) {
		this.shown = clamp(month);
		this.view = View.DAYS;
		syncCursor();
		refresh();
	}

	/**
	 * Fluent {@link #showMonth(YearMonth)}.
	 * @param month the month
	 * @return this widget
	 */
	public Calendar month(final YearMonth month) {
		showMonth(month);
		return this;
	}

	/**
	 * @return the day the keys act on (it shows the ring while the calendar has the focus)
	 */
	public LocalDate getCursorDate() {
		syncCursor();
		return this.cursor;
	}

	// ========================================================================
	// The range
	// ========================================================================

	/** @return what a click chooses */
	public RangeMode getRangeMode() {
		return this.rangeMode;
	}

	/**
	 * Choose what a click does: one day, or a range of two clicks. The range is emptied. Nothing is emitted.
	 * @param mode the mode
	 */
	public void setRangeMode(final RangeMode mode) {
		if (this.rangeMode != mode) {
			this.rangeMode = mode;
			this.rangeStart = null;
			this.rangeEnd = null;
			this.hoverDay = null;
			refresh();
		}
	}

	/**
	 * Fluent {@link #setRangeMode(RangeMode)}.
	 * @param mode the mode
	 * @return this widget
	 */
	public Calendar rangeMode(final RangeMode mode) {
		setRangeMode(mode);
		return this;
	}

	/** @return the first day of the range, null for none (the second day is perhaps not chosen yet) */
	public LocalDate getRangeStart() {
		return this.rangeStart;
	}

	/** @return the last day of the range, null while it is not chosen */
	public LocalDate getRangeEnd() {
		return this.rangeEnd;
	}

	/** @return the range, null while its two days are not chosen */
	public DateRange getRange() {
		return this.rangeStart != null && this.rangeEnd != null ? new DateRange(this.rangeStart, this.rangeEnd) : null;
	}

	/**
	 * Choose a range and show its first month. Nothing is emitted.
	 * @param range the range, null for none
	 */
	public void setRange(final DateRange range) {
		this.rangeStart = range == null ? null : range.start();
		this.rangeEnd = range == null ? null : range.end();
		this.hoverDay = null;
		if (range != null) {
			this.shown = YearMonth.from(range.start());
			this.cursor = range.start();
		}
		refresh();
	}

	/**
	 * Fluent {@link #setRange(DateRange)}.
	 * @param range the range, null for none
	 * @return this widget
	 */
	public Calendar range(final DateRange range) {
		setRange(range);
		return this;
	}

	/** Forget the chosen day and the range. Nothing is emitted. */
	public void clear() {
		this.selected = null;
		this.rangeStart = null;
		this.rangeEnd = null;
		this.hoverDay = null;
		refresh();
	}

	// ========================================================================
	// The limits
	// ========================================================================

	/** @return the first day that can be chosen, null for no limit */
	public LocalDate getMinDate() {
		return this.rules.getMin();
	}

	/**
	 * The first day that can be chosen.
	 * @param min the day, null for no limit
	 */
	public void setMinDate(final LocalDate min) {
		this.rules.setMin(min);
		this.shown = clamp(this.shown);
		refresh();
	}

	/**
	 * Fluent {@link #setMinDate(LocalDate)}.
	 * @param min the day, null for no limit
	 * @return this widget
	 */
	public Calendar minDate(final LocalDate min) {
		setMinDate(min);
		return this;
	}

	/** @return the last day that can be chosen, null for no limit */
	public LocalDate getMaxDate() {
		return this.rules.getMax();
	}

	/**
	 * The last day that can be chosen.
	 * @param max the day, null for no limit
	 */
	public void setMaxDate(final LocalDate max) {
		this.rules.setMax(max);
		this.shown = clamp(this.shown);
		refresh();
	}

	/**
	 * Fluent {@link #setMaxDate(LocalDate)}.
	 * @param max the day, null for no limit
	 * @return this widget
	 */
	public Calendar maxDate(final LocalDate max) {
		setMaxDate(max);
		return this;
	}

	/**
	 * Forbid the days a predicate says so (the weekends, the days off).
	 * @param forbidden true for a forbidden day, null for none
	 */
	public void setForbidden(final Predicate<LocalDate> forbidden) {
		this.rules.setForbidden(forbidden);
		refresh();
	}

	/**
	 * Fluent {@link #setForbidden(Predicate)}.
	 * @param forbidden true for a forbidden day, null for none
	 * @return this widget
	 */
	public Calendar forbidden(final Predicate<LocalDate> forbidden) {
		setForbidden(forbidden);
		return this;
	}

	/** @return the days forbidden one by one */
	public Set<LocalDate> getForbiddenDates() {
		return this.rules.getForbiddenDates();
	}

	/**
	 * Forbid days one by one.
	 * @param dates the days, null or empty for none
	 */
	public void setForbiddenDates(final Collection<LocalDate> dates) {
		this.rules.setForbiddenDates(dates);
		refresh();
	}

	/**
	 * Fluent {@link #setForbiddenDates(Collection)}.
	 * @param dates the days
	 * @return this widget
	 */
	public Calendar forbiddenDates(final Collection<LocalDate> dates) {
		setForbiddenDates(dates);
		return this;
	}

	/**
	 * @param day a day
	 * @return true when the calendar allows the day: inside the minimum and the maximum, not forbidden
	 */
	public boolean isAllowed(final LocalDate day) {
		return this.rules.isAllowed(day);
	}

	/** Take the limits of another widget (a field opens a calendar with its own). */
	void copyRules(final DateRules other) {
		this.rules.copyFrom(other);
		this.shown = clamp(this.shown);
		refresh();
	}

	// ========================================================================
	// The look
	// ========================================================================

	/**
	 * @return the first day of the week: the one set on this calendar, else the application-wide one
	 *         ({@link DateLocale#setFirstDayOfWeek}), else the one of the language
	 */
	public DayOfWeek getFirstDayOfWeek() {
		return this.firstDayOverride != null ? this.firstDayOverride : DateLocale.firstDayOfWeek(locale());
	}

	/**
	 * The first day of the week.
	 * @param day the day, null for the one of the language
	 */
	public void setFirstDayOfWeek(final DayOfWeek day) {
		this.firstDayOverride = day;
		refresh();
	}

	/**
	 * Fluent {@link #setFirstDayOfWeek(DayOfWeek)}.
	 * @param day the day, null for the one of the language
	 * @return this widget
	 */
	public Calendar firstDayOfWeek(final DayOfWeek day) {
		setFirstDayOfWeek(day);
		return this;
	}

	/** @return true when a column shows the number of each week */
	public boolean isWeekNumbers() {
		return this.weekNumbers;
	}

	/**
	 * Show the number of each week in a column (by the rules of the language, with the first day of the week).
	 * @param show true to show them
	 */
	public void setWeekNumbers(final boolean show) {
		this.weekNumbers = show;
		refresh();
	}

	/**
	 * Fluent {@link #setWeekNumbers(boolean)}.
	 * @param show true to show them
	 * @return this widget
	 */
	public Calendar weekNumbers(final boolean show) {
		setWeekNumbers(show);
		return this;
	}

	/** @return true when a Today button shows under the days */
	public boolean isTodayButton() {
		return this.todayShown;
	}

	/**
	 * Show a button under the days that chooses today.
	 * @param show true to show it
	 */
	public void setTodayButton(final boolean show) {
		this.todayShown = show;
		refresh();
	}

	/**
	 * Fluent {@link #setTodayButton(boolean)}.
	 * @param show true to show it
	 * @return this widget
	 */
	public Calendar todayButton(final boolean show) {
		setTodayButton(show);
		return this;
	}

	/**
	 * What the calendar takes for today (a test, a screenshot).
	 * @param today the day, null for the date of the system
	 */
	public void setToday(final LocalDate today) {
		this.todayOverride = today;
		refresh();
	}

	/**
	 * Fluent {@link #setToday(LocalDate)}.
	 * @param today the day, null for the date of the system
	 * @return this widget
	 */
	public Calendar today(final LocalDate today) {
		setToday(today);
		return this;
	}

	/** @return the day the calendar takes for today */
	public LocalDate getToday() {
		return this.todayOverride != null ? this.todayOverride : LocalDate.now();
	}

	/**
	 * The widget of a day shown by the calendar (for a test that clicks it).
	 * @param day the day
	 * @return the widget, null when the day is not on the page (the page is not the one of the days, or another month)
	 */
	public Widget getDayWidget(final LocalDate day) {
		if (this.view != View.DAYS) {
			return null;
		}
		for (final CalendarCell one : this.dayCells) {
			if (day.equals(one.getDate())) {
				return one;
			}
		}
		return null;
	}

	/**
	 * The widget of a month of the list of months (for a test that clicks it).
	 * @param month the month, 1 to 12
	 * @return the widget, null when the list of months is not shown
	 */
	public Widget getMonthWidget(final int month) {
		return this.view == View.MONTHS && month >= 1 && month <= this.monthCells.length ? this.monthCells[month - 1] : null;
	}

	/**
	 * The widget of a year of the list of years (for a test that clicks it).
	 * @param year the year
	 * @return the widget, null when the list of years is not shown or its page has not the year
	 */
	public Widget getYearWidget(final int year) {
		if (this.view != View.YEARS || year < this.yearPage || year >= this.yearPage + YEARS_PER_PAGE) {
			return null;
		}
		return this.yearCells[year - this.yearPage];
	}

	// ========================================================================
	// Showing
	// ========================================================================

	private Locale locale() {
		return ETranslate.getLocale();
	}

	private static String capitalized(final String text) {
		return text.isEmpty() ? text : text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
	}

	private String monthName(final Month month, final TextStyle style) {
		return capitalized(month.getDisplayName(style, locale()));
	}

	private String weekdayName(final DayOfWeek day) {
		final String name = day.getDisplayName(TextStyle.SHORT, locale());
		return capitalized(name.endsWith(".") ? name.substring(0, name.length() - 1) : name);
	}

	/** The limits of the list of years. */
	private int yearLow() {
		if (this.rules.getMin() != null) {
			return this.rules.getMin().getYear();
		}
		return Math.min(getToday().getYear() - DEFAULT_YEARS_AROUND, this.shown.getYear());
	}

	private int yearHigh() {
		if (this.rules.getMax() != null) {
			return this.rules.getMax().getYear();
		}
		return Math.max(getToday().getYear() + DEFAULT_YEARS_AROUND, this.shown.getYear());
	}

	/** @return the first year of the list of years: the year of the minimum, else 100 years before today */
	public int getFirstYear() {
		return yearLow();
	}

	/** @return the last year of the list of years: the year of the maximum, else 100 years after today */
	public int getLastYear() {
		return yearHigh();
	}

	private YearMonth clamp(final YearMonth month) {
		YearMonth out = month;
		if (this.rules.getMin() != null && out.isBefore(YearMonth.from(this.rules.getMin()))) {
			out = YearMonth.from(this.rules.getMin());
		}
		if (this.rules.getMax() != null && out.isAfter(YearMonth.from(this.rules.getMax()))) {
			out = YearMonth.from(this.rules.getMax());
		}
		return out;
	}

	/** The day the keys act on, kept inside the month shown. */
	private void syncCursor() {
		if (this.cursor == null) {
			LocalDate start = this.selected != null ? this.selected : this.rangeStart;
			if (start == null || !YearMonth.from(start).equals(this.shown)) {
				final LocalDate today = getToday();
				start = YearMonth.from(today).equals(this.shown) ? today : this.shown.atDay(1);
			}
			this.cursor = start;
		}
		if (!YearMonth.from(this.cursor).equals(this.shown)) {
			this.cursor = this.shown.atDay(Math.min(this.cursor.getDayOfMonth(), this.shown.lengthOfMonth()));
		}
	}

	private boolean inRange(final LocalDate day) {
		if (this.rangeMode != RangeMode.RANGE || this.rangeStart == null) {
			return false;
		}
		final LocalDate other = this.rangeEnd != null ? this.rangeEnd : computePreview();
		if (other == null) {
			return false;
		}
		final LocalDate first = other.isBefore(this.rangeStart) ? other : this.rangeStart;
		final LocalDate last = other.isBefore(this.rangeStart) ? this.rangeStart : other;
		return !day.isBefore(first) && !day.isAfter(last);
	}

	/**
	 * The day a walk from the start of the range reaches toward a day without crossing a forbidden one.
	 * @param target the day the walk goes to
	 * @return the target, or the last allowed day before the first forbidden one on the way; null without a start
	 */
	private LocalDate reach(final LocalDate target) {
		if (this.rangeStart == null || target == null) {
			return null;
		}
		final int step = target.isBefore(this.rangeStart) ? -1 : 1;
		LocalDate last = this.rangeStart;
		while (!last.equals(target)) {
			final LocalDate next = last.plusDays(step);
			if (!this.rules.isAllowed(next)) {
				break;
			}
			last = next;
		}
		return last;
	}

	/** @return the preview of a range being chosen: it stops before the first forbidden day */
	private LocalDate computePreview() {
		if (this.rangeMode != RangeMode.RANGE || this.rangeStart == null || this.rangeEnd != null) {
			return null;
		}
		return reach(this.hoverDay);
	}

	private boolean isEdge(final LocalDate day) {
		if (this.rangeMode == RangeMode.RANGE) {
			return day.equals(this.rangeStart) || day.equals(this.rangeEnd);
		}
		return day.equals(this.selected);
	}

	private String dayStyle(final LocalDate day) {
		if (isEdge(day)) {
			return "Calendar.day.selected";
		}
		if (!this.rules.isAllowed(day)) {
			return "Calendar.day.forbidden";
		}
		if (inRange(day)) {
			return "Calendar.day.range";
		}
		if (day.equals(getToday())) {
			return "Calendar.day.today";
		}
		return YearMonth.from(day).equals(this.shown) ? "Calendar.day" : "Calendar.day.other";
	}

	/** Write all the cells and the header again. */
	private void refresh() {
		this.textRevision = ETranslate.getRevision();
		this.weekRevision = DateLocale.revision();
		final DayOfWeek first = getFirstDayOfWeek();
		syncCursor();
		final boolean days = this.view == View.DAYS;
		// the header
		this.monthButton.setText(monthName(this.shown.getMonth(), TextStyle.FULL_STANDALONE));
		this.yearButton.setText(String.valueOf(this.shown.getYear()));
		this.monthButton.setTooltip(ETranslate.tr("ewol.calendar.month"));
		this.yearButton.setTooltip(ETranslate.tr("ewol.calendar.year"));
		this.previousButton.setTooltip(ETranslate.tr(switch (this.view) {
			case DAYS -> "ewol.calendar.previous.month";
			case MONTHS -> "ewol.calendar.previous.year";
			case YEARS -> "ewol.calendar.previous.years";
		}));
		this.nextButton.setTooltip(ETranslate.tr(switch (this.view) {
			case DAYS -> "ewol.calendar.next.month";
			case MONTHS -> "ewol.calendar.next.year";
			case YEARS -> "ewol.calendar.next.years";
		}));
		this.previousButton.setDisabled(!canStep(-1));
		this.nextButton.setDisabled(!canStep(1));
		this.todayButton.setText(ETranslate.tr("ewol.calendar.today"));
		this.todayButton.setVisible(this.todayShown);
		this.todayButton.setDisabled(!this.rules.isAllowed(getToday()));
		// the weekday names
		for (int iii = 0; iii < WEEK_DAYS; iii++) {
			this.weekdayCells[iii].show(weekdayName(first.plus(iii)), "Calendar.weekday", null, -1, false, false);
		}
		// the days
		final LocalDate start = this.shown.atDay(1).with(TemporalAdjusters.previousOrSame(first));
		final WeekFields weeks = WeekFields.of(first, WeekFields.of(DateLocale.withRegion(locale())).getMinimalDaysInFirstWeek());
		this.weekCells[0].show("", "Calendar.week.header", null, -1, false, false);
		this.weekCells[0].setVisible(this.weekNumbers);
		for (int row = 0; row < DAY_ROWS; row++) {
			final LocalDate lastOfWeek = start.plusDays(row * WEEK_DAYS + WEEK_DAYS - 1L);
			this.weekCells[row + 1].show(String.valueOf(lastOfWeek.get(weeks.weekOfWeekBasedYear())), "Calendar.week", null, -1,
					false, false);
			this.weekCells[row + 1].setVisible(this.weekNumbers);
		}
		for (int iii = 0; iii < this.dayCells.length; iii++) {
			final LocalDate day = start.plusDays(iii);
			// a forbidden day takes the click too (nothing under it gets it) and ignores it
			this.dayCells[iii].show(String.valueOf(day.getDayOfMonth()), dayStyle(day), day, -1, true,
					days && day.equals(this.cursor));
		}
		refreshMonths();
		refreshYears();
		this.pages.show(this.view.ordinal());
		requestRedrawTree();
	}

	private void refreshMonths() {
		final LocalDate today = getToday();
		for (int iii = 0; iii < this.monthCells.length; iii++) {
			final YearMonth month = YearMonth.of(this.shown.getYear(), iii + 1);
			final boolean allowed = this.rules.isInside(month);
			String style = "Calendar.choice";
			if (this.selected != null && YearMonth.from(this.selected).equals(month)) {
				style = "Calendar.choice.selected";
			} else if (!allowed) {
				style = "Calendar.choice.forbidden";
			} else if (YearMonth.from(today).equals(month)) {
				style = "Calendar.choice.today";
			}
			this.monthCells[iii].show(monthName(month.getMonth(), TextStyle.SHORT_STANDALONE), style, null, iii + 1, allowed,
					this.view == View.MONTHS && this.monthCursor == iii + 1);
		}
	}

	private void refreshYears() {
		final int low = yearLow();
		final int high = yearHigh();
		final int today = getToday().getYear();
		for (int iii = 0; iii < this.yearCells.length; iii++) {
			final int year = this.yearPage + iii;
			final boolean exists = year >= low && year <= high;
			String style = "Calendar.choice";
			if (!exists) {
				style = "Calendar.choice.forbidden";
			} else if (this.selected != null && this.selected.getYear() == year) {
				style = "Calendar.choice.selected";
			} else if (year == today) {
				style = "Calendar.choice.today";
			}
			this.yearCells[iii].show(exists ? String.valueOf(year) : "", style, null, year, exists,
					this.view == View.YEARS && this.yearCursor == year);
		}
	}

	/** Whether the previous (-1) or the next (1) button has a place to go to. */
	private boolean canStep(final int direction) {
		switch (this.view) {
			case MONTHS:
				return direction < 0 ? this.shown.getYear() > yearLow() : this.shown.getYear() < yearHigh();
			case YEARS:
				return direction < 0 ? this.yearPage > yearLow() : this.yearPage + YEARS_PER_PAGE <= yearHigh();
			case DAYS:
			default:
				return this.rules.isInside(this.shown.plusMonths(direction));
		}
	}

	// ========================================================================
	// What the user does
	// ========================================================================

	/** The header buttons never take the focus, the calendar does: the keys go on working after a click. */
	private void takeFocus() {
		if (!isFocused()) {
			requestFocus(FocusCause.POINTER);
		}
	}

	private void userStep(final int direction) {
		takeFocus();
		switch (this.view) {
			case MONTHS:
				this.shown = clamp(this.shown.plusYears(direction));
				break;
			case YEARS:
				this.yearPage += direction * YEARS_PER_PAGE;
				// the cursor of the keys follows the page, by the same step, inside the years of the list
				this.yearCursor = Math.max(yearLow(), Math.min(yearHigh(), this.yearCursor + direction * YEARS_PER_PAGE));
				break;
			case DAYS:
			default:
				this.shown = clamp(this.shown.plusMonths(direction));
				break;
		}
		syncCursor();
		refresh();
	}

	private void userView(final View target) {
		takeFocus();
		final View next = this.view == target ? View.DAYS : target;
		enterView(next);
	}

	private void enterView(final View next) {
		this.view = next;
		if (next == View.MONTHS) {
			this.monthCursor = this.shown.getMonthValue();
		} else if (next == View.YEARS) {
			this.yearCursor = this.shown.getYear();
			this.yearPage = pageOf(this.yearCursor);
		}
		refresh();
	}

	/** The first year of the page that holds a year: the pages start at the lowest year of the list. */
	private int pageOf(final int year) {
		final int low = yearLow();
		return low + Math.floorDiv(year - low, YEARS_PER_PAGE) * YEARS_PER_PAGE;
	}

	private void userToday() {
		takeFocus();
		final LocalDate today = getToday();
		if (this.rules.isAllowed(today)) {
			this.view = View.DAYS;
			choose(today);
		}
	}

	/** A click on a cell. */
	void cellPressed(final CalendarCell pressed) {
		if (isDisabled()) {
			return;
		}
		takeFocus();
		switch (this.view) {
			case MONTHS:
				chooseMonth(pressed.getIndex());
				break;
			case YEARS:
				chooseYear(pressed.getIndex());
				break;
			case DAYS:
			default:
				if (pressed.getDate() != null) {
					choose(pressed.getDate());
				}
				break;
		}
	}

	/** The pointer entered or left a cell: the preview of a range. */
	void cellHover(final CalendarCell hovered, final boolean over) {
		if (this.rangeMode != RangeMode.RANGE || this.view != View.DAYS || hovered.getDate() == null) {
			return;
		}
		final LocalDate day = hovered.getDate();
		if (over && !day.equals(this.hoverDay)) {
			this.hoverDay = day;
			refreshAfterHover();
		} else if (!over && day.equals(this.hoverDay)) {
			this.hoverDay = null;
			refreshAfterHover();
		}
	}

	private void refreshAfterHover() {
		if (this.rangeStart != null && this.rangeEnd == null) {
			refresh();
		}
	}

	private void chooseMonth(final int month) {
		if (month < 1 || month > 12 || !this.rules.isInside(YearMonth.of(this.shown.getYear(), month))) {
			return;
		}
		this.shown = clamp(YearMonth.of(this.shown.getYear(), month));
		this.view = View.DAYS;
		syncCursor();
		refresh();
	}

	private void chooseYear(final int year) {
		if (year < yearLow() || year > yearHigh()) {
			return;
		}
		this.shown = clamp(YearMonth.of(year, this.shown.getMonth()));
		this.view = View.DAYS;
		syncCursor();
		refresh();
	}

	/** The user chooses a day: nothing happens for a day that is forbidden. */
	private void choose(final LocalDate day) {
		if (!this.rules.isAllowed(day)) {
			return;
		}
		this.cursor = day;
		this.shown = YearMonth.from(day);
		if (this.rangeMode == RangeMode.RANGE) {
			chooseInRange(day);
			return;
		}
		this.selected = day;
		refresh();
		emit(CHANGE, day);
	}

	private void chooseInRange(final LocalDate day) {
		if (this.rangeStart == null || this.rangeEnd != null) {
			// the first day of a new range
			this.rangeStart = day;
			this.rangeEnd = null;
			this.hoverDay = day;
			refresh();
			return;
		}
		if (!day.equals(reach(day))) {
			// a forbidden day lies between: the range is refused, the start stays and waits for another day
			return;
		}
		if (day.isBefore(this.rangeStart)) {
			this.rangeEnd = this.rangeStart;
			this.rangeStart = day;
		} else {
			this.rangeEnd = day;
		}
		this.hoverDay = null;
		refresh();
		emit(RANGE_CHANGE, new DateRange(this.rangeStart, this.rangeEnd));
	}

	// ========================================================================
	// The keys
	// ========================================================================

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (isDisabled() || event.status() != KeyStatus.down) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return false;
		}
		final boolean shift = special != null && special.getShift();
		if (event.isEnter() || event.type() == KeyKeyboard.CHARACTER && event.getChar() != null && event.getChar() == ' ') {
			return keyChoose();
		}
		if (this.view != View.DAYS && event.type() == KeyKeyboard.CHARACTER && event.getChar() != null
				&& event.getChar() == (char) 0x1B) {
			// Escape leaves the list of months or years for the days (a popover around it closes on the next one)
			this.view = View.DAYS;
			refresh();
			return true;
		}
		switch (this.view) {
			case MONTHS:
				return keyInList(event.type(), this.monthCursor, MONTH_COLUMNS, 12, 1, 12);
			case YEARS:
				return keyInList(event.type(), this.yearCursor, YEAR_COLUMNS, YEARS_PER_PAGE, yearLow(), yearHigh());
			case DAYS:
			default:
				return keyInDays(event.type(), shift);
		}
	}

	private boolean keyChoose() {
		switch (this.view) {
			case MONTHS:
				chooseMonth(this.monthCursor);
				return true;
			case YEARS:
				chooseYear(this.yearCursor);
				return true;
			case DAYS:
			default:
				syncCursor();
				choose(this.cursor);
				return true;
		}
	}

	private boolean keyInDays(final KeyKeyboard key, final boolean shift) {
		syncCursor();
		LocalDate target;
		switch (key) {
			case LEFT:
				target = this.rules.search(this.cursor.minusDays(1), -1, SEARCH_DAYS);
				break;
			case RIGHT:
				target = this.rules.search(this.cursor.plusDays(1), 1, SEARCH_DAYS);
				break;
			case UP:
				target = this.rules.search(this.cursor.minusDays(WEEK_DAYS), -WEEK_DAYS, SEARCH_DAYS);
				break;
			case DOWN:
				target = this.rules.search(this.cursor.plusDays(WEEK_DAYS), WEEK_DAYS, SEARCH_DAYS);
				break;
			case PAGE_UP:
				target = jump(shift ? this.cursor.minusYears(1) : this.cursor.minusMonths(1), -1);
				break;
			case PAGE_DOWN:
				target = jump(shift ? this.cursor.plusYears(1) : this.cursor.plusMonths(1), 1);
				break;
			case START:
				target = this.rules.search(startOfWeek(this.cursor), 1, WEEK_DAYS);
				break;
			case END:
				target = this.rules.search(startOfWeek(this.cursor).plusDays(WEEK_DAYS - 1L), -1, WEEK_DAYS);
				break;
			default:
				return false;
		}
		if (target != null) {
			this.cursor = target;
			this.shown = YearMonth.from(target);
			refresh();
		}
		return true;
	}

	private LocalDate startOfWeek(final LocalDate day) {
		return day.with(TemporalAdjusters.previousOrSame(getFirstDayOfWeek()));
	}

	/** The allowed day closest to a target, looking first the way the key goes, then back. */
	private LocalDate jump(final LocalDate wanted, final int direction) {
		LocalDate target = wanted;
		if (this.rules.getMin() != null && target.isBefore(this.rules.getMin())) {
			target = this.rules.getMin();
		}
		if (this.rules.getMax() != null && target.isAfter(this.rules.getMax())) {
			target = this.rules.getMax();
		}
		LocalDate found = this.rules.search(target, direction, SEARCH_DAYS);
		if (found == null) {
			found = this.rules.search(target, -direction, SEARCH_DAYS);
		}
		return found;
	}

	/** The arrows in the list of months or of years. */
	private boolean keyInList(final KeyKeyboard key, final int current, final int columns, final int count, final int low,
			final int high) {
		int next = current;
		switch (key) {
			case LEFT:
				next = current - 1;
				break;
			case RIGHT:
				next = current + 1;
				break;
			case UP:
				next = current - columns;
				break;
			case DOWN:
				next = current + columns;
				break;
			case PAGE_UP:
				next = current - count;
				break;
			case PAGE_DOWN:
				next = current + count;
				break;
			default:
				return false;
		}
		next = Math.max(low, Math.min(high, next));
		if (this.view == View.MONTHS) {
			this.monthCursor = next;
		} else {
			this.yearCursor = next;
			this.yearPage = pageOf(next);
		}
		refresh();
		return true;
	}

	/** The ring of a click is not shown: the day chosen already shows. */
	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	@Override
	protected void onGetFocus() {
		refresh();
	}

	@Override
	protected void onLostFocus() {
		refresh();
	}

	/** The application-wide first day changed: lay every widget out again, the calendars write their cells again. */
	static void requestLayoutOfAll() {
		final EwolContext context = EwolObject.getContext();
		if (context != null) {
			context.requestLayout();
		}
	}

	@Override
	protected void measure() {
		if (this.textRevision != ETranslate.getRevision() || this.weekRevision != DateLocale.revision()) {
			refresh();
		}
		this.root.setGap(getStyle().number("gap", StyleState.NORMAL, DEFAULT_GAP));
		super.measure();
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * A calendar that shows the month of today.
	 * @return a new Calendar
	 */
	public static Calendar create() {
		return new Calendar();
	}

	/**
	 * A calendar with a day chosen.
	 * @param date the day
	 * @return a new Calendar
	 */
	public static Calendar create(final LocalDate date) {
		return new Calendar().date(date);
	}

	/**
	 * Listen to the day the user chooses.
	 * @param listener called with the day
	 * @return this widget
	 */
	public Calendar onChange(final Consumer<LocalDate> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	/**
	 * Listen to the range the user chooses ({@link RangeMode#RANGE}).
	 * @param listener called with the range
	 * @return this widget
	 */
	public Calendar onRangeChange(final Consumer<DateRange> listener) {
		subscribe(RANGE_CHANGE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public Calendar borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public Calendar borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public Calendar background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public Calendar transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public Calendar border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Calendar cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public Calendar padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Calendar padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public Calendar padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public Calendar margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Calendar margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public Calendar margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public Calendar onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Calendar onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Calendar id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Calendar tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Calendar tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Calendar shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Calendar visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Calendar grow() {
		super.grow();
		return this;
	}

	@Override
	public Calendar grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Calendar stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Calendar stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Calendar align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Calendar minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Calendar minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Calendar minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Calendar maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Calendar maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Calendar maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Calendar width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Calendar height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Calendar widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Calendar heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Calendar clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Calendar clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Calendar focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Calendar tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Calendar style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Calendar disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Calendar cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
