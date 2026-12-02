/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * How the chooser writes a size and a date: short, for people.
 */
public final class FileFormat {
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
	private static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale.ENGLISH);
	private static final String[] UNITS = { "KB", "MB", "GB", "TB" };

	private FileFormat() {}

	/**
	 * A size: "1 byte", "640 bytes", "2.3 MB", "52 MB" (units of 1024, one decimal under ten).
	 * @param bytes the size
	 * @return the text
	 */
	public static String size(final long bytes) {
		if (bytes < 1024L) {
			return bytes == 1L ? "1 byte" : bytes + " bytes";
		}
		double value = bytes / 1024.0;
		int unit = 0;
		while (value >= 1000.0 && unit < UNITS.length - 1) {
			value /= 1024.0;
			unit++;
		}
		if (value < 10.0) {
			return String.format(Locale.ROOT, "%.1f %s", value, UNITS[unit]);
		}
		return String.format(Locale.ROOT, "%d %s", Math.round(value), UNITS[unit]);
	}

	/**
	 * A date in a list: "Today 09:41", "Yesterday 18:20", "28 Nov" this year, "14 Mar 2025" else.
	 * @param millis the date, in milliseconds since the epoch
	 * @param now    the time it is now (in the zone to write the date in)
	 * @return the text
	 */
	public static String date(final long millis, final ZonedDateTime now) {
		final ZonedDateTime when = Instant.ofEpochMilli(millis).atZone(now.getZone());
		final LocalDate day = when.toLocalDate();
		final LocalDate today = now.toLocalDate();
		if (day.equals(today)) {
			return "Today " + TIME.format(when);
		}
		if (day.equals(today.minusDays(1))) {
			return "Yesterday " + TIME.format(when);
		}
		if (day.getYear() == today.getYear() && !day.isAfter(today)) {
			return DAY.format(when);
		}
		return DATE.format(when);
	}

	/**
	 * A date written in full (the preview): "2 December 2026, 09:41".
	 * @param millis the date, in milliseconds since the epoch
	 * @param now    the time it is now (gives the zone)
	 * @return the text
	 */
	public static String longDate(final long millis, final ZonedDateTime now) {
		return LONG.format(Instant.ofEpochMilli(millis).atZone(now.getZone()));
	}

	/**
	 * Shorten a text in its middle so that it keeps its end (the extension): "a-very-lo…name.png".
	 * @param text      the text
	 * @param maxLength the most characters kept
	 * @return the text, shortened when it is longer
	 */
	public static String middleEllipsis(final String text, final int maxLength) {
		if (text.length() <= maxLength || maxLength < 5) {
			return text;
		}
		final int tail = (maxLength - 1) / 3;
		final int head = maxLength - 1 - tail;
		return text.substring(0, head) + "…" + text.substring(text.length() - tail);
	}
}
