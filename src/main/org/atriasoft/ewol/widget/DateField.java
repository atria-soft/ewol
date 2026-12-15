package org.atriasoft.ewol.widget;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.Objects;
import java.util.function.Predicate;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.meta.PopoverPosition;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * What {@link DatePicker} and {@link DateInput} share: a field that holds a date (or none), a calendar button that opens
 * a {@link Calendar} in a popover, an optional button that clears the date, and the rules of the dates it accepts
 * (minimum, maximum, a predicate, a set).
 *
 * <p>The field is one tab stop and takes the keys; the buttons take no focus. The calendar opens in a popover under the
 * field; choosing a day closes it, Escape closes it and the focus goes back to the field. A date that is not allowed
 * (before the minimum, after the maximum, refused by the predicate or in the set) cannot be chosen in the calendar, and
 * the field shows the {@code invalid} state of the theme for one that is typed or set.</p>
 *
 * <p>The {@code onChange} event of each field tells the date the user chose or typed, or null when the user cleared it.
 * The setters ({@link #setDate} ...) never emit.</p>
 *
 * <p>Theme: the frame is the style of the field ({@code DatePicker}, {@code DateInput}: the keys of a text field, and
 * {@code field-width} for its least width); the buttons are {@code DateField.button}.</p>
 */
public abstract class DateField extends AbstractBox {
	private static final float DEFAULT_WIDTH = 160.0f;

	private final DateRules rules = new DateRules();
	private final Row row = Row.create();
	private final Button clearButton = Button.icon("close");
	private final Button calendarButton = Button.icon("calendar");
	private LocalDate date = null;
	private boolean clearable = false;
	private boolean invalidMarked = false;
	/** The tooltip of the application, and whether the field is the one setting it now (the reason it is invalid). */
	private String appTooltipTitle = null;
	private String appTooltip = null;
	private boolean ownTooltip = false;
	private LocalDate todayOverride = null;
	private DayOfWeek firstDayOverride = null;
	private boolean weekNumbers = false;
	private Popover popover = null;
	private int textRevision = -1;
	private boolean onPart = false;

	/**
	 * A field.
	 * @param field the widget that shows and edits the date
	 * @param style the name of the style of the frame
	 */
	protected DateField(final Widget field, final String style) {
		this.propertyStretch = false;
		this.row.setAlign(Alignment.CENTER);
		this.row.add(field);
		field.grow();
		this.row.add(this.clearButton, this.calendarButton);
		setPart(this.row);
		setStyleName(style);
		setFocusable(true);
		setTabStop(true);
		setupButton(this.clearButton);
		setupButton(this.calendarButton);
		this.clearButton.onClick(this::clearByUser);
		this.calendarButton.onClick(this::toggleByUser);
		this.clearButton.setVisible(false);
	}

	private void setupButton(final Button button) {
		button.setStyleName("DateField.button");
		button.setFocusable(false);
		button.setTabStop(false);
		button.align(Alignment.CENTER);
	}

	// ========================================================================
	// What the subclasses give
	// ========================================================================

	/** Show the date (and what the field keeps of it) in the field: the date was set. */
	protected abstract void showDate();

	/** Write the texts of the field again (the language changed). */
	protected abstract void showTexts();

	/**
	 * A key of the user the field does not use itself (no Ctrl, Alt or Meta).
	 * @param event the key
	 * @return whether the field used it
	 */
	protected abstract boolean fieldKey(final EventEntry event);

	/**
	 * The user pressed the field, out of the buttons.
	 * @param pos the position in the window
	 */
	protected abstract void fieldPressed(final Vector2f pos);

	/**
	 * Tell the listeners the date the user chose.
	 * @param value the date, null when the user cleared it
	 */
	protected abstract void fireChange(final LocalDate value);

	/** @return whether the field holds something the user typed, a date or not (the clear button shows then) */
	protected boolean hasContent() {
		return this.date != null;
	}

	/** @return whether what the user typed is not a date the field accepts (the invalid state shows then) */
	protected boolean isTypedInvalid() {
		return false;
	}

	/** @return the text that tells why the field is invalid, null for a field that is not */
	protected String getInvalidReason() {
		if (this.date != null && !this.rules.isAllowed(this.date)) {
			return ETranslate.tr("ewol.calendar.forbidden");
		}
		return null;
	}

	// ========================================================================
	// The date
	// ========================================================================

	/** @return the date, null for none (or when what is typed is no date) */
	public LocalDate getDate() {
		return this.date;
	}

	/**
	 * Give the date. Nothing is emitted, and the date is not checked against the rules (the field then shows the
	 * invalid state when it is not allowed).
	 * @param date the date, null for none
	 */
	public void setDate(final LocalDate date) {
		this.date = date;
		showDate();
		refresh();
	}

	/**
	 * Fluent {@link #setDate(LocalDate)}.
	 * @param date the date, null for none
	 * @return this widget
	 */
	public DateField date(final LocalDate date) {
		setDate(date);
		return this;
	}

	/**
	 * The user gives the date (typed, chosen, cleared): the listeners hear it when it changes. The field keeps showing
	 * what the user typed.
	 * @param value the date, null for none
	 */
	protected final void changeByUser(final LocalDate value) {
		if (Objects.equals(this.date, value)) {
			refresh();
			return;
		}
		this.date = value;
		refresh();
		fireChange(value);
	}

	// ========================================================================
	// The rules
	// ========================================================================

	/** @return the earliest date, null for none */
	public LocalDate getMinDate() {
		return this.rules.getMin();
	}

	/**
	 * @param min the earliest date, null for none
	 */
	public void setMinDate(final LocalDate min) {
		this.rules.setMin(min);
		refresh();
	}

	/**
	 * Fluent {@link #setMinDate(LocalDate)}.
	 * @param min the earliest date, null for none
	 * @return this widget
	 */
	public DateField minDate(final LocalDate min) {
		setMinDate(min);
		return this;
	}

	/** @return the latest date, null for none */
	public LocalDate getMaxDate() {
		return this.rules.getMax();
	}

	/**
	 * @param max the latest date, null for none
	 */
	public void setMaxDate(final LocalDate max) {
		this.rules.setMax(max);
		refresh();
	}

	/**
	 * Fluent {@link #setMaxDate(LocalDate)}.
	 * @param max the latest date, null for none
	 * @return this widget
	 */
	public DateField maxDate(final LocalDate max) {
		setMaxDate(max);
		return this;
	}

	/**
	 * Refuse the dates a predicate says true for.
	 * @param forbidden the predicate, null for none
	 */
	public void setForbidden(final Predicate<LocalDate> forbidden) {
		this.rules.setForbidden(forbidden);
		refresh();
	}

	/**
	 * Fluent {@link #setForbidden(Predicate)}.
	 * @param forbidden the predicate, null for none
	 * @return this widget
	 */
	public DateField forbidden(final Predicate<LocalDate> forbidden) {
		setForbidden(forbidden);
		return this;
	}

	/**
	 * Refuse a set of dates.
	 * @param dates the dates, null for none
	 */
	public void setForbiddenDates(final Collection<LocalDate> dates) {
		this.rules.setForbiddenDates(dates);
		refresh();
	}

	/**
	 * Fluent {@link #setForbiddenDates(Collection)}.
	 * @param dates the dates, null for none
	 * @return this widget
	 */
	public DateField forbiddenDates(final Collection<LocalDate> dates) {
		setForbiddenDates(dates);
		return this;
	}

	/**
	 * @param day a date
	 * @return whether the rules accept it
	 */
	public boolean isAllowed(final LocalDate day) {
		return this.rules.isAllowed(day);
	}

	/**
	 * @return the first day of the week of the calendar it opens: the one set, else the application-wide one
	 *         ({@link DateLocale#setFirstDayOfWeek}), else the one of the language
	 */
	public DayOfWeek getFirstDayOfWeek() {
		return this.firstDayOverride != null ? this.firstDayOverride : DateLocale.firstDayOfWeek(ETranslate.getLocale());
	}

	/**
	 * Show the calendar from this day of the week (the application-wide one, else the language's, otherwise).
	 * @param day the first day, null for the language's
	 */
	public void setFirstDayOfWeek(final DayOfWeek day) {
		this.firstDayOverride = day;
	}

	/**
	 * Fluent {@link #setFirstDayOfWeek(DayOfWeek)}.
	 * @param day the first day, null for the language's
	 * @return this widget
	 */
	public DateField firstDayOfWeek(final DayOfWeek day) {
		setFirstDayOfWeek(day);
		return this;
	}

	/**
	 * @param show whether the calendar shows the week numbers
	 */
	public void setWeekNumbers(final boolean show) {
		this.weekNumbers = show;
	}

	/**
	 * Fluent {@link #setWeekNumbers(boolean)}.
	 * @param show whether the calendar shows the week numbers
	 * @return this widget
	 */
	public DateField weekNumbers(final boolean show) {
		setWeekNumbers(show);
		return this;
	}

	/**
	 * What the field takes for today (a test, a screenshot).
	 * @param today the day, null for the date of the system
	 */
	public void setToday(final LocalDate today) {
		this.todayOverride = today;
	}

	/**
	 * Fluent {@link #setToday(LocalDate)}.
	 * @param today the day, null for the date of the system
	 * @return this widget
	 */
	public DateField today(final LocalDate today) {
		setToday(today);
		return this;
	}

	/** @return the day the field takes for today */
	public LocalDate getToday() {
		return this.todayOverride != null ? this.todayOverride : LocalDate.now();
	}

	/** @return the rules, for a subclass */
	final DateRules getRules() {
		return this.rules;
	}

	// ========================================================================
	// Clearable and invalid
	// ========================================================================

	/** @return whether the field has a button that clears the date */
	public boolean isClearable() {
		return this.clearable;
	}

	/**
	 * @param clearable whether the field has a button that clears the date
	 */
	public void setClearable(final boolean clearable) {
		this.clearable = clearable;
		refresh();
	}

	/**
	 * Fluent {@link #setClearable(boolean)}.
	 * @param clearable whether the field has a button that clears the date
	 * @return this widget
	 */
	public DateField clearable(final boolean clearable) {
		setClearable(clearable);
		return this;
	}

	/**
	 * Mark the date as no valid one (the application's own rule), or valid again: the frame takes the danger color.
	 * @param invalid true for the invalid state
	 */
	public void setInvalid(final boolean invalid) {
		this.invalidMarked = invalid;
		refresh();
	}

	/**
	 * Fluent {@link #setInvalid(boolean)}.
	 * @param invalid true for the invalid state
	 * @return this widget
	 */
	public DateField invalid(final boolean invalid) {
		setInvalid(invalid);
		return this;
	}

	/**
	 * @return whether the field is in the invalid state: marked by the application, typed with a date that does not
	 *         exist or is not allowed, or given a date that is not allowed
	 */
	public boolean isInvalid() {
		return this.invalidMarked || isTypedInvalid() || this.date != null && !this.rules.isAllowed(this.date);
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (isInvalid()) {
			state |= StyleState.INVALID;
		}
		return state;
	}

	/** The buttons and the tooltip follow what the field holds. */
	protected final void refresh() {
		this.clearButton.setVisible(this.clearable && hasContent());
		this.calendarButton.setTooltip(ETranslate.tr("ewol.calendar.open"));
		this.clearButton.setTooltip(ETranslate.tr("ewol.calendar.clear"));
		showTooltip();
		requestRedrawTree();
	}

	/** The reason the field is invalid while it is, else the tooltip the application gave (kept apart). */
	private void showTooltip() {
		this.ownTooltip = true;
		try {
			if (isInvalid()) {
				super.setTooltip(null, getInvalidReason());
			} else {
				super.setTooltip(this.appTooltipTitle, this.appTooltip);
			}
		} finally {
			this.ownTooltip = false;
		}
	}

	/** The tooltip of the application: the field shows the reason it is invalid over it, and gives it back after. */
	@Override
	public void setTooltip(final String title, final String text) {
		if (this.ownTooltip) {
			super.setTooltip(title, text);
			return;
		}
		this.appTooltipTitle = title;
		this.appTooltip = text;
		showTooltip();
	}

	// ========================================================================
	// The calendar
	// ========================================================================

	/** @return whether the calendar is open */
	public boolean isOpen() {
		return this.popover != null && this.popover.isShowing();
	}

	/** Open the calendar in a popover under the field (nothing when it is open or the field is not in a window). */
	public void open() {
		if (isOpen() || isDisabled()) {
			return;
		}
		final Window window = getWindow();
		if (window == null) {
			return;
		}
		final Calendar calendar = Calendar.create();
		calendar.copyRules(this.rules);
		if (this.todayOverride != null) {
			calendar.setToday(this.todayOverride);
		}
		if (this.firstDayOverride != null) {
			calendar.setFirstDayOfWeek(this.firstDayOverride);
		}
		calendar.setWeekNumbers(this.weekNumbers);
		calendar.setDate(this.date);
		if (this.date == null) {
			calendar.showMonth(YearMonth.from(getToday()));
		}
		calendar.onChange(this::chosenInCalendar);
		this.popover = Popover.create().content(calendar).anchor(getOrigin(), getSize()).position(PopoverPosition.AUTO)
				.closeOnOutsideClick(true).closeOnAnchorClick(true).onClose(result -> {
					this.popover = null;
				}).show(window);
		calendar.requestFocus();
	}

	/** Close the calendar (nothing when it is not open). */
	public void close() {
		if (this.popover != null) {
			this.popover.close();
		}
	}

	private void chosenInCalendar(final LocalDate day) {
		// the field shows the date before the listeners hear it
		final boolean changed = !Objects.equals(this.date, day);
		this.date = day;
		showDate();
		refresh();
		if (changed) {
			fireChange(day);
		}
		close();
	}

	private void toggleByUser() {
		if (!isFocused()) {
			requestFocus(FocusCause.POINTER);
		}
		if (isOpen()) {
			close();
		} else {
			open();
		}
	}

	/**
	 * Open the calendar for a key or a press on the field. A press on the field or the button while it is open closes
	 * it (the popover takes that press: it never reaches the field, so it can not open the calendar again).
	 */
	protected final void openByUser() {
		open();
	}

	private void clearByUser() {
		if (!isFocused()) {
			requestFocus(FocusCause.POINTER);
		}
		clearContent();
	}

	/** The user clears the field: the date is none, what was typed goes. */
	protected final void clearContent() {
		final LocalDate before = this.date;
		this.date = null;
		showDate();
		refresh();
		if (before != null) {
			fireChange(null);
		}
	}

	// ========================================================================
	// Events
	// ========================================================================

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (isDisabled() || event.status() != KeyStatus.down) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		if (event.type() == KeyKeyboard.DOWN && special != null && special.getAlt()) {
			openByUser();
			return true;
		}
		if (special != null && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return false;
		}
		return fieldKey(event);
	}

	/** The press is on a button or a segment: the widgets around see an event first, so the field leaves it to them. */
	@Override
	protected boolean systemEventInput(final InputSystem event) {
		this.onPart = isPart(event.dest());
		try {
			return super.systemEventInput(event);
		} finally {
			this.onPart = false;
		}
	}

	private boolean isPart(final Widget target) {
		for (Widget up = target; up != null && up != this; up = up.getParentWidget()) {
			if (up instanceof Button || up instanceof DateSegment) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (this.onPart || isDisabled() || event.inputId() != 1 || event.status() != KeyStatus.pressSingle) {
			return false;
		}
		requestFocus(FocusCause.POINTER);
		fieldPressed(event.pos());
		return true;
	}

	/** The buttons and the segments take their own presses, the rest of the frame is the field's. */
	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		final Widget found = super.getWidgetAtPos(pos);
		// a button or a segment (or what it holds: the icon of a button) keeps its own click
		if (isPart(found)) {
			return found;
		}
		if (isDisabled() || !isVisible()) {
			return found;
		}
		final Vector2f origin = getOrigin();
		final Vector2f size = getSize();
		final boolean inside = pos.x() >= origin.x() && pos.x() <= origin.x() + size.x() && pos.y() >= origin.y()
				&& pos.y() <= origin.y() + size.y();
		return inside ? this : found;
	}

	/** The field took or lost the focus: a subclass shows it (the segment the keys act on, for one). */
	protected void focusChanged() {
		// nothing by default
	}

	@Override
	protected void onGetFocus() {
		super.onGetFocus();
		focusChanged();
		requestRedrawTree();
	}

	@Override
	protected void onLostFocus() {
		super.onLostFocus();
		focusChanged();
		requestRedrawTree();
	}

	@Override
	protected void measure() {
		if (this.textRevision != ETranslate.getRevision()) {
			this.textRevision = ETranslate.getRevision();
			showTexts();
			refresh();
		}
		setLeastInside(getStyle().number("field-width", StyleState.NORMAL, DEFAULT_WIDTH), 0);
		super.measure();
	}
}
