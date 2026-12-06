package org.atriasoft.ewol.widget;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The days a date widget allows (INTERNAL): inside a minimum and a maximum, not in a set of forbidden days, not
 * forbidden by a predicate. Shared by the {@link Calendar} and the fields that open one.
 */
final class DateRules {
	private LocalDate min = null;
	private LocalDate max = null;
	private Predicate<LocalDate> forbidden = null;
	private final Set<LocalDate> forbiddenDates = new HashSet<>();

	LocalDate getMin() {
		return this.min;
	}

	LocalDate getMax() {
		return this.max;
	}

	void setMin(final LocalDate min) {
		this.min = min;
	}

	void setMax(final LocalDate max) {
		this.max = max;
	}

	Predicate<LocalDate> getForbidden() {
		return this.forbidden;
	}

	void setForbidden(final Predicate<LocalDate> forbidden) {
		this.forbidden = forbidden;
	}

	Set<LocalDate> getForbiddenDates() {
		return Set.copyOf(this.forbiddenDates);
	}

	void setForbiddenDates(final Collection<LocalDate> dates) {
		this.forbiddenDates.clear();
		if (dates != null) {
			this.forbiddenDates.addAll(dates);
		}
	}

	/**
	 * @param day a day
	 * @return true when the day is inside the minimum and the maximum, not forbidden by the set nor the predicate
	 */
	boolean isAllowed(final LocalDate day) {
		return day != null && isInside(day) && !this.forbiddenDates.contains(day)
				&& (this.forbidden == null || !this.forbidden.test(day));
	}

	/**
	 * @param day a day
	 * @return true when the day is inside the minimum and the maximum (the other rules are not asked)
	 */
	boolean isInside(final LocalDate day) {
		return (this.min == null || !day.isBefore(this.min)) && (this.max == null || !day.isAfter(this.max));
	}

	/**
	 * @param month a month
	 * @return true when the month has at least one day inside the minimum and the maximum
	 */
	boolean isInside(final YearMonth month) {
		return (this.min == null || !month.atEndOfMonth().isBefore(this.min))
				&& (this.max == null || !month.atDay(1).isAfter(this.max));
	}

	/** Take the rules of another one (a field gives its rules to the calendar it opens). */
	void copyFrom(final DateRules other) {
		this.min = other.min;
		this.max = other.max;
		this.forbidden = other.forbidden;
		setForbiddenDates(other.forbiddenDates);
	}

	/**
	 * The closest allowed day from a day, in a direction: the day itself when allowed, else the next ones one step at a
	 * time, until the minimum or the maximum or the limit.
	 * @param from the day to start from
	 * @param step the step in days, positive or negative
	 * @param limit the number of days to try at most
	 * @return the allowed day, null when none
	 */
	LocalDate search(final LocalDate from, final int step, final int limit) {
		LocalDate day = from;
		for (int iii = 0; iii < limit; iii++) {
			if (!isInside(day)) {
				return null;
			}
			if (isAllowed(day)) {
				return day;
			}
			day = day.plusDays(step);
		}
		return null;
	}
}
