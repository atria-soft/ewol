package org.atriasoft.ewol.widget;

import java.time.LocalDate;

/**
 * A range of days chosen in a {@link Calendar} in {@link RangeMode#RANGE} mode: the first and the last day, both
 * included.
 * @param start the first day
 * @param end the last day, the same day or after the first one
 */
public record DateRange(LocalDate start, LocalDate end) {
	/**
	 * @param start the first day
	 * @param end the last day
	 * @throws IllegalArgumentException when a day is null or the end is before the start
	 */
	public DateRange {
		if (start == null || end == null) {
			throw new IllegalArgumentException("DateRange: a range has a first and a last day");
		}
		if (end.isBefore(start)) {
			throw new IllegalArgumentException("DateRange: the last day " + end + " is before the first day " + start);
		}
	}

	/**
	 * @param day a day
	 * @return true when the day is in the range, the first and the last included
	 */
	public boolean contains(final LocalDate day) {
		return !day.isBefore(this.start) && !day.isAfter(this.end);
	}
}
