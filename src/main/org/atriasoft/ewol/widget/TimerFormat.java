package org.atriasoft.ewol.widget;

import java.time.Duration;

/** How a {@link Timer} writes its time. */
public enum TimerFormat {
	/** Minutes and seconds, {@code 05:07}; the minutes go past 59 ({@code 75:03}). */
	MINUTES_SECONDS(1000L),
	/** Hours, minutes and seconds, {@code 01:15:03}. */
	HOURS_MINUTES_SECONDS(1000L),
	/** Minutes, seconds and tenths of a second, {@code 05:07.3}. */
	TENTHS(100L);

	private final long unitMillis;

	TimerFormat(final long unitMillis) {
		this.unitMillis = unitMillis;
	}

	/** @return the smallest unit the format shows, in milliseconds (a second, or a tenth of a second) */
	public long unitMillis() {
		return this.unitMillis;
	}

	/**
	 * Write a time, cutting what is under the unit of the format.
	 * @param time the time (a negative one is taken as zero)
	 * @return the text
	 */
	public String format(final Duration time) {
		final long millis = Math.max(0L, time.toMillis());
		final long units = millis / this.unitMillis;
		final long tenths = this == TENTHS ? units % 10L : 0L;
		final long seconds = (this == TENTHS ? units / 10L : units);
		final long secondsPart = seconds % 60L;
		final long minutesTotal = seconds / 60L;
		final StringBuilder out = new StringBuilder();
		if (this == HOURS_MINUTES_SECONDS) {
			out.append(two(minutesTotal / 60L)).append(':').append(two(minutesTotal % 60L));
		} else {
			out.append(two(minutesTotal));
		}
		out.append(':').append(two(secondsPart));
		if (this == TENTHS) {
			out.append('.').append(tenths);
		}
		return out.toString();
	}

	private static String two(final long value) {
		return value < 10L ? "0" + value : Long.toString(value);
	}
}
