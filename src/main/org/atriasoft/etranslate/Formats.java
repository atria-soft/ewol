package org.atriasoft.etranslate;

import java.math.RoundingMode;
import java.text.ListFormat;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Numbers, sizes, durations, times and lists written the way the language of the user writes them: "1,5 Mo" and
 * "il y a 3 minutes" in French, "1.5 MB" and "3 minutes ago" in English.
 *
 * <pre>{@code
 * Formats.bytes(1_500_000)                       // "1.5 MB"       "1,5 Mo"
 * Formats.bytes(1_572_864, Formats.ByteUnits.BINARY)  // "1.5 MiB"
 * Formats.relative(lastSeen)                     // "3 minutes ago"  "in 2 days"  "yesterday"
 * Formats.duration(Duration.ofMinutes(65))       // "1 h 05 min"
 * Formats.duration(Duration.ofSeconds(7509), Formats.DurationStyle.CLOCK)   // "2:05:09"
 * Formats.number(1234567.891, 2)                 // "1,234,567.89"   "1 234 567,89"
 * Formats.list(List.of("a", "b", "c"))           // "a, b, and c"    "a, b et c"
 * }</pre>
 *
 * <p>Two things follow the language: the <b>conventions</b> (the decimal mark, the grouping, the digits, the way a list
 * is joined) come from {@code java.text}, for the locale of the language the texts are in
 * ({@link ETranslate#getLocale()}) or the {@link Locale} given; the <b>words</b> (the units of a size, "ago",
 * "yesterday", "minutes") are the keys {@code ewol.format.*} of the translations, in the language that is loaded
 * ({@link ETranslate#setLanguage(String)}), so an application adds a language with its own file, and a text read in
 * English never gets French digits by accident. A {@link Locale} given in another language than the one loaded changes
 * the conventions only, never the words.</p>
 *
 * <p>Plurals follow {@link ETranslate#trn}: one and many, with 0 and 1 singular in French and Portuguese.</p>
 *
 * <p>Nothing here throws on an odd value (zero, negative, huge, NaN): a negative size or time is written with its
 * sign. A null argument is a {@code NullPointerException}. Every method is thread safe.</p>
 */
public final class Formats {
	/** The base of a size in bytes. */
	public enum ByteUnits {
		/** Powers of 1000: kB, MB, GB (French: ko, Mo, Go). */
		SI,
		/** Powers of 1024: KiB, MiB, GiB (French: Kio, Mio, Gio). */
		BINARY
	}

	/** How a duration is written. */
	public enum DurationStyle {
		/** The two main units, abbreviated: "3 d", "1 h 05 min", "5 min 09 s", "850 ms". */
		SHORT,
		/** The two main units, spelled: "3 days", "1 hour, 5 minutes", "5 minutes, 9 seconds". */
		LONG,
		/** The hours, minutes and seconds of a clock: "2:05:09", "5:09" (the hours are not cut at 24). */
		CLOCK
	}

	/** How the items of a list are joined. */
	public enum ListKind {
		/** All of them: "a, b, and c" in English (with the serial comma), "a, b et c" in French. */
		AND,
		/** One of them: "a, b, or c" in English, "a, b ou c" in French. */
		OR
	}

	/** A space that does not break the line, between a number and its unit. */
	private static final char NBSP = ' ';
	private static final int UNIT_COUNT = 7;
	private static final double SECONDS_PER_MONTH = 2_629_746.0;
	private static final double SECONDS_PER_YEAR = 31_556_952.0;
	private static final long SECONDS_PER_MINUTE = 60L;
	private static final long SECONDS_PER_HOUR = 3600L;
	private static final long SECONDS_PER_DAY = 86_400L;

	private Formats() {
	}

	// ========================================================================
	// Numbers
	// ========================================================================

	/**
	 * A number with at most two decimals, grouped as the language does.
	 * @param value the number
	 * @return the text ("1,234.5", "1 234,5")
	 */
	public static String number(final double value) {
		return number(value, 2, ETranslate.getLocale());
	}

	/**
	 * A number, grouped as the language does, with at most {@code maxDecimals} decimals (none of the trailing zeros).
	 * @param value the number
	 * @param maxDecimals the most decimals, 0 or more
	 * @return the text
	 */
	public static String number(final double value, final int maxDecimals) {
		return number(value, maxDecimals, ETranslate.getLocale());
	}

	/**
	 * A number, grouped as a locale does, with at most {@code maxDecimals} decimals. A value that rounds to zero
	 * is written 0 (never "-0").
	 * @param value the number
	 * @param maxDecimals the most decimals, 0 or more
	 * @param locale the conventions
	 * @return the text
	 */
	public static String number(final double value, final int maxDecimals, final Locale locale) {
		Objects.requireNonNull(locale, "locale");
		final NumberFormat format = NumberFormat.getNumberInstance(locale);
		format.setMaximumFractionDigits(Math.max(0, maxDecimals));
		format.setMinimumFractionDigits(0);
		format.setRoundingMode(RoundingMode.HALF_UP);
		return withCommonSpaces(format.format(noNegativeZero(value, Math.max(0, maxDecimals), 1.0)));
	}

	/**
	 * The narrow no-break space (U+202F) that French puts between the groups and before a percent sign is missing from
	 * many fonts, which draw it as a wide hole: it is replaced by the no-break space (U+00A0) every font has.
	 */
	private static String withCommonSpaces(final String text) {
		return text.replace(' ', NBSP);
	}

	/**
	 * A whole number, grouped as the language does.
	 * @param value the number
	 * @return the text
	 */
	public static String integer(final long value) {
		return integer(value, ETranslate.getLocale());
	}

	/**
	 * A whole number, grouped as a locale does.
	 * @param value the number
	 * @param locale the conventions
	 * @return the text
	 */
	public static String integer(final long value, final Locale locale) {
		Objects.requireNonNull(locale, "locale");
		return withCommonSpaces(NumberFormat.getIntegerInstance(locale).format(value));
	}

	/**
	 * A ratio as a percentage with no decimal: 0.256 is "26%" in English, "26 %" in French.
	 * @param ratio 1.0 is 100 %
	 * @return the text
	 */
	public static String percent(final double ratio) {
		return percent(ratio, 0, ETranslate.getLocale());
	}

	/**
	 * A ratio as a percentage with at most {@code maxDecimals} decimals.
	 * @param ratio 1.0 is 100 %
	 * @param maxDecimals the most decimals, 0 or more
	 * @return the text
	 */
	public static String percent(final double ratio, final int maxDecimals) {
		return percent(ratio, maxDecimals, ETranslate.getLocale());
	}

	/**
	 * A ratio as a percentage with at most {@code maxDecimals} decimals, written as a locale does.
	 * @param ratio 1.0 is 100 %
	 * @param maxDecimals the most decimals, 0 or more
	 * @param locale the conventions
	 * @return the text
	 */
	public static String percent(final double ratio, final int maxDecimals, final Locale locale) {
		Objects.requireNonNull(locale, "locale");
		final NumberFormat format = NumberFormat.getPercentInstance(locale);
		format.setMaximumFractionDigits(Math.max(0, maxDecimals));
		format.setMinimumFractionDigits(0);
		format.setRoundingMode(RoundingMode.HALF_UP);
		return withCommonSpaces(format.format(noNegativeZero(ratio, Math.max(0, maxDecimals), 100.0)));
	}

	/** A value that rounds to zero at the decimals asked is a plain zero, so the text has no minus sign. */
	private static double noNegativeZero(final double value, final int decimals, final double factor) {
		if (value == 0.0) {
			return 0.0;
		}
		if (Double.isNaN(value) || Double.isInfinite(value)) {
			return value;
		}
		final double scaled = Math.abs(value) * factor * Math.pow(10.0, Math.min(decimals, 15));
		return scaled < 0.5 ? 0.0 : value;
	}

	// ========================================================================
	// Sizes
	// ========================================================================

	/**
	 * A size in bytes in the SI units ("999 B", "1.5 kB", "12 MB"), one decimal below 10 and none from 10.
	 * @param bytes the size, negative allowed
	 * @return the text ("1,5 ko" in French)
	 */
	public static String bytes(final long bytes) {
		return bytes(bytes, ByteUnits.SI, ETranslate.getLocale());
	}

	/**
	 * A size in bytes, one decimal below 10 and none from 10.
	 * @param bytes the size, negative allowed
	 * @param units the base: 1000 (kB) or 1024 (KiB)
	 * @return the text
	 */
	public static String bytes(final long bytes, final ByteUnits units) {
		return bytes(bytes, units, ETranslate.getLocale());
	}

	/**
	 * A size in bytes, with the number written as a locale does. A value that rounds up to the base moves to the next
	 * unit ("1000 kB" is "1 MB"). The units go up to the exabyte.
	 * @param bytes the size, negative allowed
	 * @param units the base: 1000 (kB) or 1024 (KiB)
	 * @param locale the conventions of the number
	 * @return the text
	 */
	public static String bytes(final long bytes, final ByteUnits units, final Locale locale) {
		Objects.requireNonNull(units, "units");
		Objects.requireNonNull(locale, "locale");
		final int base = units == ByteUnits.SI ? 1000 : 1024;
		double value = Math.abs((double) bytes);
		int unit = 0;
		while (unit < UNIT_COUNT - 1 && value >= base) {
			value /= base;
			unit++;
		}
		int decimals = unit == 0 || value >= 10.0 ? 0 : 1;
		double rounded = round(value, decimals);
		if (rounded >= base && unit < UNIT_COUNT - 1) {
			value = rounded / base;
			unit++;
			decimals = value >= 10.0 ? 0 : 1;
			rounded = round(value, decimals);
		}
		final NumberFormat format = NumberFormat.getNumberInstance(locale);
		format.setMaximumFractionDigits(decimals);
		format.setMinimumFractionDigits(0);
		format.setGroupingUsed(false);
		format.setRoundingMode(RoundingMode.HALF_UP);
		final String key =(units == ByteUnits.SI ? "ewol.format.bytes.si." : "ewol.format.bytes.bin.") + unit;
		return format.format(bytes < 0 && rounded != 0.0 ? -rounded : rounded) + NBSP + ETranslate.tr(key);
	}

	private static double round(final double value, final int decimals) {
		final double scale = decimals == 0 ? 1.0 : 10.0;
		return Math.floor(value * scale + 0.5) / scale;
	}

	// ========================================================================
	// Durations
	// ========================================================================

	/**
	 * A duration in its short form: "3 d", "1 h 05 min", "5 min 09 s", "42 s", "850 ms".
	 * @param duration the duration, negative allowed
	 * @return the text
	 */
	public static String duration(final Duration duration) {
		return duration(duration, DurationStyle.SHORT, ETranslate.getLocale());
	}

	/**
	 * A duration in a style.
	 * @param duration the duration, negative allowed
	 * @param style the style
	 * @return the text
	 */
	public static String duration(final Duration duration, final DurationStyle style) {
		return duration(duration, style, ETranslate.getLocale());
	}

	/**
	 * A duration in a style. The short and long styles give the two main units (a unit that is zero is left out), cut
	 * and not rounded, so "59.9 s" is "59 s"; the clock style gives the hours, minutes and seconds.
	 * @param duration the duration, negative allowed
	 * @param style the style
	 * @param locale the conventions of the numbers and of the list of units
	 * @return the text
	 */
	public static String duration(final Duration duration, final DurationStyle style, final Locale locale) {
		Objects.requireNonNull(duration, "duration");
		Objects.requireNonNull(style, "style");
		Objects.requireNonNull(locale, "locale");
		final boolean negative = duration.isNegative();
		Duration magnitude;
		try {
			magnitude = negative ? duration.negated() : duration;
		} catch (final ArithmeticException ex) {
			magnitude = Duration.ofSeconds(Long.MAX_VALUE);
		}
		final long total = magnitude.getSeconds();
		final long[] parts = { total / SECONDS_PER_DAY, total % SECONDS_PER_DAY / SECONDS_PER_HOUR,
				total % SECONDS_PER_HOUR / SECONDS_PER_MINUTE, total % SECONDS_PER_MINUTE };
		final String text = switch (style) {
			case CLOCK -> clock(total, locale);
			case SHORT -> durationShort(parts, magnitude.getNano() / 1_000_000L, total, locale);
			case LONG -> durationLong(parts, magnitude.getNano() / 1_000_000L, total, locale);
		};
		final boolean zero = total == 0L && magnitude.getNano() / 1_000_000L == 0L;
		return withCommonSpaces(negative && !zero ? "-" + text : text);
	}

	private static String clock(final long total, final Locale locale) {
		final NumberFormat two = NumberFormat.getIntegerInstance(locale);
		two.setGroupingUsed(false);
		two.setMinimumIntegerDigits(2);
		final NumberFormat plain = NumberFormat.getIntegerInstance(locale);
		plain.setGroupingUsed(false);
		final long hours = total / SECONDS_PER_HOUR;
		final long minutes = total % SECONDS_PER_HOUR / SECONDS_PER_MINUTE;
		final long seconds = total % SECONDS_PER_MINUTE;
		if (hours > 0) {
			return plain.format(hours) + ':' + two.format(minutes) + ':' + two.format(seconds);
		}
		return plain.format(minutes) + ':' + two.format(seconds);
	}

	/** The index of the first unit that is not zero (days, hours, minutes, seconds), 3 when all are zero. */
	private static int lead(final long[] parts) {
		for (int iii = 0; iii < parts.length - 1; iii++) {
			if (parts[iii] != 0L) {
				return iii;
			}
		}
		return parts.length - 1;
	}

	private static String durationShort(final long[] parts, final long millis, final long total, final Locale locale) {
		final NumberFormat plain = NumberFormat.getIntegerInstance(locale);
		final NumberFormat two = NumberFormat.getIntegerInstance(locale);
		two.setGroupingUsed(false);
		two.setMinimumIntegerDigits(2);
		if (total == 0L) {
			return plain.format(millis) + NBSP + ETranslate.tr("ewol.format.duration.short.ms");
		}
		final String[] keys = { "d", "h", "min", "s" };
		final int first = lead(parts);
		final StringBuilder out = new StringBuilder();
		out.append(plain.format(parts[first])).append(NBSP).append(ETranslate.tr("ewol.format.duration.short." + keys[first]));
		final int next = first + 1;
		if (next < parts.length && parts[next] != 0L) {
			// the minutes and the seconds that follow a larger unit are on two digits, as on a clock
			final String number = next >= 2 ? two.format(parts[next]) : plain.format(parts[next]);
			out.append(' ').append(number).append(NBSP).append(ETranslate.tr("ewol.format.duration.short." + keys[next]));
		}
		return out.toString();
	}

	private static String durationLong(final long[] parts, final long millis, final long total, final Locale locale) {
		final NumberFormat plain = NumberFormat.getIntegerInstance(locale);
		if (total == 0L) {
			return ETranslate.trn("ewol.format.duration.long.ms", millis, plain.format(millis));
		}
		final String[] keys = { "d", "h", "min", "s" };
		final int first = lead(parts);
		final List<String> items = new ArrayList<>(2);
		items.add(ETranslate.trn("ewol.format.duration.long." + keys[first], parts[first], plain.format(parts[first])));
		final int next = first + 1;
		if (next < parts.length && parts[next] != 0L) {
			items.add(ETranslate.trn("ewol.format.duration.long." + keys[next], parts[next], plain.format(parts[next])));
		}
		return ListFormat.getInstance(locale, ListFormat.Type.UNIT, ListFormat.Style.FULL).format(items);
	}

	// ========================================================================
	// Relative time
	// ========================================================================

	/**
	 * When a moment is, from now: "just now", "3 minutes ago", "in 2 days", "yesterday".
	 * @param when the moment
	 * @return the text
	 */
	public static String relative(final Instant when) {
		return relative(when, Instant.now(), ETranslate.getLocale());
	}

	/**
	 * When a moment is, from the instant of a clock (a test gives a fixed one).
	 * @param when the moment
	 * @param clock gives the instant it is now
	 * @return the text
	 */
	public static String relative(final Instant when, final Clock clock) {
		Objects.requireNonNull(clock, "clock");
		return relative(when, clock.instant(), ETranslate.getLocale(), clock.getZone());
	}

	/**
	 * When a moment is, from another (the days are those of the system time zone).
	 * @param when the moment
	 * @param now the moment it is told from
	 * @return the text
	 */
	public static String relative(final Instant when, final Instant now) {
		return relative(when, now, ETranslate.getLocale(), ZoneId.systemDefault());
	}

	/**
	 * When a moment is, from another, with the days of the system time zone.
	 * @param when the moment
	 * @param now the moment it is told from
	 * @param locale the conventions of the number
	 * @return the text
	 * @see #relative(Instant, Instant, Locale, ZoneId)
	 */
	public static String relative(final Instant when, final Instant now, final Locale locale) {
		return relative(when, now, locale, ZoneId.systemDefault());
	}

	/**
	 * When a moment is, from another: "just now" under 45 seconds, then the minutes (to 45), the hours (to 22), the
	 * days, the weeks (under 30 days), the months, the years. The days are calendar days of the time zone: the day
	 * before or after is "yesterday" and "tomorrow" (36 hours ago is yesterday when it was yesterday's morning, and 22
	 * hours ago is not when it was this day's morning), then "2 days"... A moment 22 hours or more away on the same
	 * calendar day stays in hours. The count is rounded to the nearest, and written with the digits of the locale.
	 * @param when the moment
	 * @param now the moment it is told from
	 * @param locale the conventions of the number
	 * @param zone the time zone that cuts the days
	 * @return the text
	 */
	public static String relative(final Instant when, final Instant now, final Locale locale, final ZoneId zone) {
		Objects.requireNonNull(when, "when");
		Objects.requireNonNull(now, "now");
		Objects.requireNonNull(locale, "locale");
		Objects.requireNonNull(zone, "zone");
		final double delta = (double) (when.getEpochSecond() - now.getEpochSecond()) + (when.getNano() - now.getNano()) / 1e9;
		final boolean future = delta > 0.0;
		final double seconds = Math.abs(delta);
		if (seconds < 45.0) {
			return ETranslate.tr("ewol.format.relative.now");
		}
		final String direction = future ? "future" : "past";
		final String unit;
		final long count;
		if (seconds < 45 * SECONDS_PER_MINUTE) {
			unit = "minute";
			count = Math.max(1L, Math.round(seconds / SECONDS_PER_MINUTE));
		} else if (seconds < 22 * SECONDS_PER_HOUR) {
			unit = "hour";
			count = Math.max(1L, Math.round(seconds / SECONDS_PER_HOUR));
		} else {
			final long days = calendarDays(when, now, zone, seconds);
			if (days == 0L) {
				// 22 hours or more, on the same calendar day (the day is 24 h long, or 25 h): still hours
				unit = "hour";
				count = Math.max(1L, Math.round(seconds / SECONDS_PER_HOUR));
			} else if (days == 1L) {
				return ETranslate.tr(future ? "ewol.format.relative.tomorrow" : "ewol.format.relative.yesterday");
			} else if (days < 7L) {
				unit = "day";
				count = days;
			} else if (days < 30L) {
				unit = "week";
				count = Math.round(days / 7.0);
			} else if (Math.round(seconds / SECONDS_PER_MONTH) < 12L) {
				unit = "month";
				count = Math.max(1L, Math.round(seconds / SECONDS_PER_MONTH));
			} else {
				unit = "year";
				count = Math.max(1L, Math.round(seconds / SECONDS_PER_YEAR));
			}
		}
		return withCommonSpaces(ETranslate.trn("ewol.format.relative." + direction + "." + unit, count,
				NumberFormat.getIntegerInstance(locale).format(count)));
	}

	/**
	 * The number of calendar days between two moments in a time zone (never negative); the elapsed days, rounded, when a
	 * moment is out of the range of dates (Instant.MAX).
	 */
	private static long calendarDays(final Instant when, final Instant now, final ZoneId zone, final double seconds) {
		try {
			return Math.abs(ChronoUnit.DAYS.between(when.atZone(zone).toLocalDate(), now.atZone(zone).toLocalDate()));
		} catch (final DateTimeException | ArithmeticException ex) {
			return Math.max(1L, Math.round(seconds / SECONDS_PER_DAY));
		}
	}

	// ========================================================================
	// Lists
	// ========================================================================

	/**
	 * A list written as a sentence: "a", "a and b", "a, b, and c" (the serial comma of English; "a, b et c" in French).
	 * @param items the items (an item that is null is written "null")
	 * @return the text, empty for an empty list
	 */
	public static String list(final List<String> items) {
		return list(items, ListKind.AND, ETranslate.getLocale());
	}

	/**
	 * A list written as a sentence, joined by "and" or by "or".
	 * @param items the items
	 * @param kind all of them or one of them
	 * @return the text
	 */
	public static String list(final List<String> items, final ListKind kind) {
		return list(items, kind, ETranslate.getLocale());
	}

	/**
	 * A list written as a sentence by a locale's rules (the separator and the word before the last item).
	 * @param items the items
	 * @param kind all of them or one of them
	 * @param locale the conventions
	 * @return the text
	 */
	public static String list(final List<String> items, final ListKind kind, final Locale locale) {
		Objects.requireNonNull(items, "items");
		Objects.requireNonNull(kind, "kind");
		Objects.requireNonNull(locale, "locale");
		if (items.isEmpty()) {
			return "";
		}
		final List<String> texts = new ArrayList<>(items.size());
		for (final String item : items) {
			texts.add(String.valueOf(item));
		}
		final ListFormat.Type type = kind == ListKind.AND ? ListFormat.Type.STANDARD : ListFormat.Type.OR;
		return ListFormat.getInstance(locale, type, ListFormat.Style.FULL).format(texts);
	}
}
