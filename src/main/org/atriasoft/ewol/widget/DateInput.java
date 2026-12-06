package org.atriasoft.ewol.widget;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.function.Consumer;
import java.util.function.Predicate;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;

/**
 * A date typed in segments: the day, the month and the year, in the order of the language ({@code dd/MM/yyyy} in
 * French, {@code MM/dd/yyyy} in English), with a calendar button as {@link DatePicker} has.
 * <pre>{@code
 * DateInput.create().onChange(day -> show(day));
 * DateInput.create().minDate(LocalDate.now()).clearable(true);
 * }</pre>
 *
 * <p>Keys (the field is one tab stop, one segment is active): the digits fill the active segment and move to the next one
 * when it is full or when no other digit can follow (a 4 for a day, a 2 for a month); the first digit that follows a
 * move replaces what the segment held. Left and Right, and the separator of the language, a slash, a dot, a dash or
 * Space, move between the segments; Home and End go to the first and the last one. Up and Down step the active segment by one and wrap (the
 * day after the last day of the month, the month after December); on an empty segment they give today's. Backspace clears
 * the active segment (the previous one when it is empty already), Delete clears it. Alt+Down opens the calendar. A click
 * on a segment activates it.</p>
 *
 * <p>The empty segments show a placeholder in the language ({@code jj/mm/aaaa}, {@code mm/dd/yyyy}). When the three
 * segments are filled the date is checked: one that does not exist ({@code 31/02/2026}) or that the rules refuse shows the
 * {@code invalid} state, with the reason as tooltip, and {@link #getDate()} is null. {@link #CHANGE}
 * ({@link #onChange}) tells each change of the date the user makes by typing, stepping or choosing in the calendar: the
 * date, or null when what is typed is no valid date any more. The setters never emit.</p>
 *
 * <p>Theme: {@code DateInput} (the frame; {@code field-width}), {@code DateInput.segment} with the variants
 * {@code .empty} (a placeholder) and {@code .active} (the segment the keys act on; {@code min-width}),
 * and {@code DateField.button}; the separators are {@code Label.muted}.</p>
 */
public final class DateInput extends DateField {
	/** The date the user typed, stepped or chose changed: the date, null when what is typed is no valid date. */
	public static final WidgetEvent<LocalDate> CHANGE = WidgetEvent.of(DateInput.class, "CHANGE");

	private static final int SEGMENTS = 3;
	private static final int YEAR_DIGITS = 4;
	private static final int MAX_YEAR = 9999;
	private static final String SEPARATORS = "/.-, ";
	private static final char BACKSPACE = 0x08;
	private static final char DELETE = 0x7F;

	/** The parts of a date. */
	private enum Part {
		DAY("ewol.calendar.placeholder.day", 2), MONTH("ewol.calendar.placeholder.month", 2),
		YEAR("ewol.calendar.placeholder.year", YEAR_DIGITS);

		private final String placeholder;
		private final int digits;

		Part(final String placeholder, final int digits) {
			this.placeholder = placeholder;
			this.digits = digits;
		}
	}

	private final Row segmentRow;
	private final DateSegment[] segments = new DateSegment[SEGMENTS];
	private final Label[] separators = new Label[SEGMENTS - 1];
	/** The part each position of the field shows. */
	private final Part[] order = { Part.DAY, Part.MONTH, Part.YEAR };
	/** What each part holds, indexed by {@code Part.ordinal()}: the digits typed, empty for none. */
	private final String[] texts = { "", "", "" };
	private String separator = "/";
	/** The position the keys act on. */
	private int active = 0;
	/** The digits typed in the active segment since it became active. */
	private int typed = 0;
	private boolean typedInvalid = false;
	private String invalidReason = null;

	/** A field with no date. */
	public DateInput() {
		this(Row.create());
	}

	private DateInput(final Row row) {
		super(row, "DateInput");
		this.segmentRow = row;
		this.segmentRow.setAlign(Alignment.LEFT);
		for (int iii = 0; iii < SEGMENTS; iii++) {
			this.segments[iii] = new DateSegment(this, iii);
			this.segmentRow.add(this.segments[iii]);
			if (iii < SEGMENTS - 1) {
				this.separators[iii] = new Label(this.separator);
				this.separators[iii].setStyleName("Label.muted");
				this.segmentRow.add(this.separators[iii]);
			}
		}
		applyOrder();
		refreshSegments();
	}

	// ========================================================================
	// What is shown
	// ========================================================================

	/** The order and the separator of the language. */
	private void applyOrder() {
		final String pattern = DateLocale.shortPattern(ETranslate.getLocale());
		int found = 0;
		final Part[] parts = new Part[SEGMENTS];
		String between = null;
		for (int iii = 0; iii < pattern.length() && found < SEGMENTS; iii++) {
			final char one = pattern.charAt(iii);
			final Part part = one == 'd' ? Part.DAY : one == 'M' ? Part.MONTH : one == 'y' ? Part.YEAR : null;
			if (part != null) {
				if (found == 0 || parts[found - 1] != part) {
					parts[found++] = part;
				}
			} else if (between == null && found > 0) {
				between = String.valueOf(one);
			}
		}
		if (found == SEGMENTS && parts[0] != parts[1] && parts[1] != parts[2] && parts[0] != parts[2]) {
			System.arraycopy(parts, 0, this.order, 0, SEGMENTS);
			this.separator = between == null ? "/" : between;
		} else {
			this.order[0] = Part.DAY;
			this.order[1] = Part.MONTH;
			this.order[2] = Part.YEAR;
			this.separator = "/";
		}
		for (final Label label : this.separators) {
			label.setText(this.separator);
		}
	}

	private void refreshSegments() {
		final boolean focused = isFocused();
		for (int iii = 0; iii < SEGMENTS; iii++) {
			final Part part = this.order[iii];
			final String text = this.texts[part.ordinal()];
			final boolean empty = text.isEmpty();
			final String style;
			if (focused && iii == this.active) {
				style = "DateInput.segment.active";
			} else if (empty) {
				style = "DateInput.segment.empty";
			} else {
				style = "DateInput.segment";
			}
			this.segments[iii].show(empty ? ETranslate.tr(part.placeholder) : text, style, part == Part.YEAR);
		}
		refresh();
	}

	@Override
	protected void showDate() {
		final LocalDate day = getDate();
		this.texts[Part.DAY.ordinal()] = day == null ? "" : pad(day.getDayOfMonth(), Part.DAY);
		this.texts[Part.MONTH.ordinal()] = day == null ? "" : pad(day.getMonthValue(), Part.MONTH);
		this.texts[Part.YEAR.ordinal()] = day == null ? "" : pad(day.getYear(), Part.YEAR);
		this.typed = 0;
		this.typedInvalid = false;
		this.invalidReason = null;
		refreshSegments();
	}

	@Override
	protected void showTexts() {
		applyOrder();
		refreshSegments();
	}

	@Override
	protected void focusChanged() {
		commitActive();
		evaluate();
	}

	@Override
	protected boolean hasContent() {
		for (final String text : this.texts) {
			if (!text.isEmpty()) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected boolean isTypedInvalid() {
		return this.typedInvalid;
	}

	@Override
	protected String getInvalidReason() {
		return this.typedInvalid ? this.invalidReason : super.getInvalidReason();
	}

	private static String pad(final int value, final Part part) {
		final StringBuilder out = new StringBuilder(Integer.toString(value));
		while (out.length() < part.digits) {
			out.insert(0, '0');
		}
		return out.toString();
	}

	/** @return the text of a part, empty for none (for a test) */
	public String getSegmentText(final int position) {
		return this.texts[this.order[position].ordinal()];
	}

	/** @return the text the segment of a position shows, a placeholder for an empty one (for a test) */
	public String getShownText(final int position) {
		final Part part = this.order[position];
		final String text = this.texts[part.ordinal()];
		return text.isEmpty() ? ETranslate.tr(part.placeholder) : text;
	}

	/** @return the segment the keys act on, 0 to 2, in the order of the language */
	public int getActiveSegment() {
		return this.active;
	}

	/**
	 * The segment of a position, to click it (for a test).
	 * @param position 0 to 2, in the order of the language
	 * @return the segment
	 */
	public Widget getSegmentWidget(final int position) {
		return this.segments[position];
	}

	/** @return the separator between the segments */
	public String getSeparator() {
		return this.separator;
	}

	/** @return the pattern of the field, for example {@code dd/MM/yyyy} */
	public String getPattern() {
		final StringBuilder out = new StringBuilder();
		for (int iii = 0; iii < SEGMENTS; iii++) {
			if (iii > 0) {
				out.append(this.separator);
			}
			out.append(switch (this.order[iii]) {
				case DAY -> "dd";
				case MONTH -> "MM";
				case YEAR -> "yyyy";
			});
		}
		return out.toString();
	}

	// ========================================================================
	// Editing
	// ========================================================================

	private void evaluate() {
		final String day = this.texts[Part.DAY.ordinal()];
		final String month = this.texts[Part.MONTH.ordinal()];
		final String year = this.texts[Part.YEAR.ordinal()];
		LocalDate candidate = null;
		boolean bad = false;
		String reason = null;
		if (!day.isEmpty() && !month.isEmpty() && year.length() == YEAR_DIGITS) {
			try {
				final int yearValue = Integer.parseInt(year);
				if (yearValue < 1) {
					throw new DateTimeException("year");
				}
				candidate = LocalDate.of(yearValue, Integer.parseInt(month), Integer.parseInt(day));
			} catch (final DateTimeException ex) {
				bad = true;
				reason = ETranslate.tr("ewol.calendar.invalid");
			}
			if (candidate != null && !isAllowed(candidate)) {
				candidate = null;
				bad = true;
				reason = ETranslate.tr("ewol.calendar.forbidden");
			}
		}
		if (!bad && !year.isEmpty() && year.length() < YEAR_DIGITS && !typingYear()) {
			// a year left with fewer than four digits is not padded (202 is not 0202): the field says it is incomplete
			bad = true;
			reason = ETranslate.tr("ewol.calendar.incomplete");
		}
		this.typedInvalid = bad;
		this.invalidReason = reason;
		refreshSegments();
		changeByUser(candidate);
	}

	/** @return whether the year is the segment the user is typing in */
	private boolean typingYear() {
		return isFocused() && this.order[this.active] == Part.YEAR;
	}

	/** Write the digits of the active segment in full ({@code 3} is {@code 03}), when it is not: not the year. */
	private void commitActive() {
		final Part part = this.order[this.active];
		final String text = this.texts[part.ordinal()];
		this.typed = 0;
		if (part != Part.YEAR && !text.isEmpty() && text.length() < part.digits) {
			this.texts[part.ordinal()] = pad(Integer.parseInt(text), part);
		}
	}

	private void moveTo(final int position) {
		final int target = Math.max(0, Math.min(SEGMENTS - 1, position));
		commitActive();
		this.active = target;
		this.typed = 0;
		evaluate();
	}

	private static boolean fits(final Part part, final String text) {
		if (text.length() < 2 || part == Part.YEAR) {
			return true;
		}
		final int value = Integer.parseInt(text);
		return value >= 1 && value <= (part == Part.DAY ? 31 : 12);
	}

	/** @return whether no digit can follow what the part holds */
	private static boolean isComplete(final Part part, final String text) {
		if (text.length() >= part.digits) {
			return true;
		}
		final int value = Integer.parseInt(text);
		return value * 10 > (part == Part.DAY ? 31 : 12) && part != Part.YEAR;
	}

	private void typeDigit(final char digit) {
		final Part part = this.order[this.active];
		final String before = this.typed == 0 ? "" : this.texts[part.ordinal()];
		String next = before + digit;
		if (!fits(part, next)) {
			next = String.valueOf(digit);
		}
		this.texts[part.ordinal()] = next;
		this.typed = next.length();
		if (isComplete(part, next)) {
			if (this.active < SEGMENTS - 1) {
				moveTo(this.active + 1);
			} else {
				this.typed = 0;
				evaluate();
			}
		} else {
			evaluate();
		}
	}

	private void clearActive() {
		this.texts[this.order[this.active].ordinal()] = "";
		this.typed = 0;
		evaluate();
	}

	private void backspace() {
		if (this.texts[this.order[this.active].ordinal()].isEmpty()) {
			if (this.active > 0) {
				this.active--;
				clearActive();
			}
			return;
		}
		clearActive();
	}

	/** @return the number of days the day segment may hold, as far as the month and the year are known */
	private int maxDay() {
		final String month = this.texts[Part.MONTH.ordinal()];
		if (month.isEmpty()) {
			return 31;
		}
		final String year = this.texts[Part.YEAR.ordinal()];
		final int yearValue = year.length() == YEAR_DIGITS ? Integer.parseInt(year) : 2024;
		final int monthValue = Integer.parseInt(month);
		if (monthValue < 1 || monthValue > 12) {
			// "0" or "00" (or an impossible month): unknown yet
			return 31;
		}
		return YearMonth.of(Math.max(1, yearValue), monthValue).lengthOfMonth();
	}

	private void step(final int delta) {
		commitActive();
		final Part part = this.order[this.active];
		final String text = this.texts[part.ordinal()];
		final LocalDate today = getToday();
		final int min = 1;
		final int max = switch (part) {
			case DAY -> maxDay();
			case MONTH -> 12;
			case YEAR -> MAX_YEAR;
		};
		int value;
		if (text.isEmpty()) {
			value = switch (part) {
				case DAY -> today.getDayOfMonth();
				case MONTH -> today.getMonthValue();
				case YEAR -> today.getYear();
			};
			value = Math.max(min, Math.min(max, value));
		} else {
			value = Integer.parseInt(text) + delta;
			if (value > max) {
				value = min;
			} else if (value < min) {
				value = max;
			}
		}
		this.texts[part.ordinal()] = pad(value, part);
		this.typed = 0;
		evaluate();
	}

	void segmentPressed(final int position) {
		if (!isFocused()) {
			requestFocus(FocusCause.POINTER);
		}
		moveTo(position);
	}

	@Override
	protected boolean fieldKey(final EventEntry event) {
		if (event.type() == KeyKeyboard.CHARACTER) {
			final Character typedChar = event.getChar();
			if (typedChar == null) {
				return false;
			}
			final char one = typedChar;
			if (one >= '0' && one <= '9') {
				typeDigit(one);
				return true;
			}
			if (one == BACKSPACE) {
				backspace();
				return true;
			}
			if (one == DELETE) {
				clearActive();
				return true;
			}
			if (SEPARATORS.indexOf(one) >= 0 || this.separator.indexOf(one) >= 0) {
				moveTo(this.active + 1);
				return true;
			}
			return false;
		}
		switch (event.type()) {
			case LEFT:
				moveTo(this.active - 1);
				return true;
			case RIGHT:
				moveTo(this.active + 1);
				return true;
			case START:
				moveTo(0);
				return true;
			case END:
				moveTo(SEGMENTS - 1);
				return true;
			case UP:
				step(1);
				return true;
			case DOWN:
				step(-1);
				return true;
			default:
				return false;
		}
	}

	@Override
	protected void fieldPressed(final Vector2f pos) {
		// the focus is taken; a segment takes its own press
	}

	@Override
	protected void fireChange(final LocalDate value) {
		emit(CHANGE, value);
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * A field with no date.
	 * @return a new DateInput
	 */
	public static DateInput create() {
		return new DateInput();
	}

	/**
	 * A field with a date.
	 * @param date the date
	 * @return a new DateInput
	 */
	public static DateInput create(final LocalDate date) {
		final DateInput input = new DateInput();
		input.setDate(date);
		return input;
	}

	/**
	 * Listen to the date the user types, steps or chooses (null when what is typed is no valid date).
	 * @param listener called with the date
	 * @return this widget
	 */
	public DateInput onChange(final Consumer<LocalDate> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from DateField
	@Override
	public DateInput date(final LocalDate date) {
		super.date(date);
		return this;
	}

	@Override
	public DateInput minDate(final LocalDate min) {
		super.minDate(min);
		return this;
	}

	@Override
	public DateInput maxDate(final LocalDate max) {
		super.maxDate(max);
		return this;
	}

	@Override
	public DateInput forbidden(final Predicate<LocalDate> forbidden) {
		super.forbidden(forbidden);
		return this;
	}

	@Override
	public DateInput forbiddenDates(final Collection<LocalDate> dates) {
		super.forbiddenDates(dates);
		return this;
	}

	@Override
	public DateInput firstDayOfWeek(final DayOfWeek day) {
		super.firstDayOfWeek(day);
		return this;
	}

	@Override
	public DateInput weekNumbers(final boolean show) {
		super.weekNumbers(show);
		return this;
	}

	@Override
	public DateInput today(final LocalDate today) {
		super.today(today);
		return this;
	}

	@Override
	public DateInput clearable(final boolean clearable) {
		super.clearable(clearable);
		return this;
	}

	@Override
	public DateInput invalid(final boolean invalid) {
		super.invalid(invalid);
		return this;
	}

	// from AbstractBox
	@Override
	public DateInput borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public DateInput borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public DateInput background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public DateInput transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public DateInput border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public DateInput cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public DateInput padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public DateInput padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public DateInput padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public DateInput margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public DateInput margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public DateInput margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public DateInput onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public DateInput onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public DateInput id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public DateInput tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public DateInput tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public DateInput shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public DateInput visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public DateInput grow() {
		super.grow();
		return this;
	}

	@Override
	public DateInput grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public DateInput stretch() {
		super.stretch();
		return this;
	}

	@Override
	public DateInput stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public DateInput align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public DateInput minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public DateInput minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public DateInput minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public DateInput maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public DateInput maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public DateInput maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public DateInput width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public DateInput height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public DateInput widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public DateInput heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public DateInput clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public DateInput clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public DateInput focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public DateInput tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public DateInput style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public DateInput disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public DateInput cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
