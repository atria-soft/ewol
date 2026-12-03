/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.atriasoft.etranslate.ETranslate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * How the chooser writes a size and a date: short, for people, in the language of {@link ETranslate}.
 */
public final class FileFormat {
	private static final Logger LOGGER = LoggerFactory.getLogger(FileFormat.class);
	private static final String[] UNIT_KEYS = { "ewol.size.kb", "ewol.size.mb", "ewol.size.gb", "ewol.size.tb" };
	/** The patterns used when a translation has none, or a bad one: the English ones. */
	private static final String[][] FALLBACKS = { { "ewol.format.time", "HH:mm" }, { "ewol.format.day", "d MMM" },
			{ "ewol.format.date", "d MMM yyyy" }, { "ewol.format.dateLong", "d MMMM yyyy, HH:mm" } };
	/** The revision of the texts the formatters were made for. */
	private static int formattersRevision = -1;
	private static DateTimeFormatter timeFormat;
	private static DateTimeFormatter dayFormat;
	private static DateTimeFormatter dateFormat;
	private static DateTimeFormatter longFormat;

	private FileFormat() {}

	/** Build the formatters of the texts now in use, once per change of the texts. */
	private static synchronized void prepare() {
		final int revision = ETranslate.getRevision();
		if (revision == formattersRevision) {
			return;
		}
		final Locale locale = ETranslate.getLocale();
		timeFormat = formatter(FALLBACKS[0], locale);
		dayFormat = formatter(FALLBACKS[1], locale);
		dateFormat = formatter(FALLBACKS[2], locale);
		longFormat = formatter(FALLBACKS[3], locale);
		formattersRevision = revision;
	}

	/**
	 * A formatter from the pattern of the translation; a missing or invalid pattern (a bad translation must never
	 * break the drawing of a list) gives the English one.
	 */
	private static DateTimeFormatter formatter(final String[] fallback, final Locale locale) {
		if (ETranslate.has(fallback[0])) {
			try {
				final DateTimeFormatter out = DateTimeFormatter.ofPattern(ETranslate.tr(fallback[0]), locale);
				// a pattern that parses may still not format a date, or format nothing (an empty pattern)
				if (!out.format(ZonedDateTime.now()).isBlank()) {
					return out;
				}
				LOGGER.warn("The pattern of '{}' is empty, English one used", fallback[0]);
			} catch (final IllegalArgumentException | DateTimeException ex) {
				LOGGER.warn("The pattern of '{}' is not valid, English one used: {}", fallback[0], ex.getMessage());
			}
		}
		return DateTimeFormatter.ofPattern(fallback[1], locale);
	}

	/**
	 * A size: "1 byte", "640 bytes", "2.3 MB", "52 MB" (units of 1024, one decimal under ten); the words, the
	 * decimal separator and the units are the language's ("2,3 Mo").
	 * @param bytes the size
	 * @return the text
	 */
	public static String size(final long bytes) {
		if (bytes < 1024L) {
			return bytes == 1L ? ETranslate.tr("ewol.size.byte") : ETranslate.tr("ewol.size.bytes", bytes);
		}
		double value = bytes / 1024.0;
		int unit = 0;
		while (value >= 1000.0 && unit < UNIT_KEYS.length - 1) {
			value /= 1024.0;
			unit++;
		}
		if (value < 10.0) {
			return ETranslate.tr(UNIT_KEYS[unit], String.format(ETranslate.getLocale(), "%.1f", value));
		}
		return ETranslate.tr(UNIT_KEYS[unit], Long.toString(Math.round(value)));
	}

	/**
	 * A date in a list: "Today 09:41", "Yesterday 18:20", "28 Nov" this year, "14 Mar 2025" else (in French:
	 * "Aujourd'hui 09:41", "28 nov.").
	 * @param millis the date, in milliseconds since the epoch
	 * @param now    the time it is now (in the zone to write the date in)
	 * @return the text
	 */
	public static String date(final long millis, final ZonedDateTime now) {
		prepare();
		final ZonedDateTime when = Instant.ofEpochMilli(millis).atZone(now.getZone());
		final LocalDate day = when.toLocalDate();
		final LocalDate today = now.toLocalDate();
		if (day.equals(today)) {
			return ETranslate.tr("ewol.format.today", timeFormat.format(when));
		}
		if (day.equals(today.minusDays(1))) {
			return ETranslate.tr("ewol.format.yesterday", timeFormat.format(when));
		}
		if (day.getYear() == today.getYear() && !day.isAfter(today)) {
			return dayFormat.format(when);
		}
		return dateFormat.format(when);
	}

	/**
	 * A date written in full (the preview): "2 December 2026, 09:41".
	 * @param millis the date, in milliseconds since the epoch
	 * @param now    the time it is now (gives the zone)
	 * @return the text
	 */
	public static String longDate(final long millis, final ZonedDateTime now) {
		prepare();
		return longFormat.format(Instant.ofEpochMilli(millis).atZone(now.getZone()));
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
