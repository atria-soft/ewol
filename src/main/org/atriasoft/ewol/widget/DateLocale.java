package org.atriasoft.ewol.widget;

import java.time.DayOfWeek;
import java.time.chrono.IsoChronology;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.FormatStyle;
import java.time.temporal.WeekFields;
import java.util.Locale;
import java.util.Map;

/**
 * What the date widgets take from the language of ewol, and the application-wide first day of the week
 * ({@link #setFirstDayOfWeek}); the rest is INTERNAL. The language alone ({@code fr}) has no region,
 * and the week rules and the order of the day, the month and the year depend on it. The region is taken, in this order,
 * from the language itself when it has one ({@code en-GB} keeps it); else from the default locale of the JVM when it
 * speaks the same language (so {@code en} on a machine set to {@code en_GB} is {@code en_GB}: Monday first); else the
 * region most users of the language have ({@code fr} is {@code fr_FR}: Monday first, day then month; {@code en} is
 * {@code en_US}: Sunday first, month then day). The first day of English therefore depends on the machine, unless
 * {@link #setFirstDayOfWeek} or the {@code firstDayOfWeek} of a widget fixes it.
 */
public final class DateLocale {
	/** The first day of the week of the whole application (null: the week of the locale). */
	private static volatile DayOfWeek defaultFirstDay = null;
	/** Counts the changes of the application-wide setting: a calendar compares it to know it must write its cells again. */
	private static volatile int revision = 0;

	/** The region of the language when it has none. */
	private static final Map<String, String> REGIONS = Map.ofEntries(Map.entry("en", "US"), Map.entry("fr", "FR"),
			Map.entry("de", "DE"), Map.entry("es", "ES"), Map.entry("it", "IT"), Map.entry("pt", "PT"), Map.entry("nl", "NL"),
			Map.entry("sv", "SE"), Map.entry("pl", "PL"), Map.entry("ru", "RU"), Map.entry("ja", "JP"), Map.entry("zh", "CN"),
			Map.entry("ko", "KR"));

	private DateLocale() {}

	/**
	 * @param locale the locale of the language
	 * @return the same with a region
	 */
	static Locale withRegion(final Locale locale) {
		if (!locale.getCountry().isEmpty()) {
			return locale;
		}
		// the region of the system, when the system speaks this language
		final Locale system = Locale.getDefault();
		if (system.getLanguage().equals(locale.getLanguage()) && !system.getCountry().isEmpty()) {
			return Locale.of(locale.getLanguage(), system.getCountry());
		}
		final String region = REGIONS.get(locale.getLanguage());
		return region == null ? locale : Locale.of(locale.getLanguage(), region);
	}

	/**
	 * The first day of the week of every calendar that has none of its own (APPLICATION-WIDE): a calendar, a date
	 * field, a date picker and a date input all follow it at once, the ones that shown a month included. A widget's own
	 * {@code firstDayOfWeek} wins over it. Call it from the UI thread, like the other setters of ewol: it asks every
	 * calendar for a new layout and is not synchronised.
	 * @param day the first day of the week, null for the week of the language (the default)
	 */
	public static void setFirstDayOfWeek(final DayOfWeek day) {
		if (defaultFirstDay != day) {
			defaultFirstDay = day;
			revision++;
			Calendar.requestLayoutOfAll();
		}
	}

	/**
	 * @return the application-wide first day of the week, null when the week of the language applies
	 */
	public static DayOfWeek getFirstDayOfWeek() {
		return defaultFirstDay;
	}

	/**
	 * The first day of the week a calendar without a setting of its own shows: the application-wide one, else the one of
	 * the language.
	 * @param locale the locale of the language
	 * @return the day
	 */
	static DayOfWeek firstDayOfWeek(final Locale locale) {
		final DayOfWeek day = defaultFirstDay;
		return day != null ? day : WeekFields.of(withRegion(locale)).getFirstDayOfWeek();
	}

	/** @return a number that changes with the application-wide setting */
	static int revision() {
		return revision;
	}

	/**
	 * The order of the day, the month and the year in the short date of a language, with its separator.
	 * @param locale the locale of the language
	 * @return the pattern of the short date, for example {@code dd/MM/yyyy} or {@code MM/dd/yyyy}
	 */
	static String shortPattern(final Locale locale) {
		final String pattern = DateTimeFormatterBuilder.getLocalizedDateTimePattern(FormatStyle.SHORT, null,
				IsoChronology.INSTANCE, withRegion(locale));
		// the short date has a year of two digits in some languages, a field of a date is written in full
		final StringBuilder out = new StringBuilder();
		for (int iii = 0; iii < pattern.length(); iii++) {
			final char one = pattern.charAt(iii);
			if (one == 'y' || one == 'u') {
				if (out.length() == 0 || out.charAt(out.length() - 1) != 'y') {
					out.append("yyyy");
				}
			} else if (one == 'd' || one == 'M') {
				if (out.length() < 2 || out.charAt(out.length() - 1) != one) {
					out.append(one).append(one);
				}
			} else {
				out.append(one);
			}
		}
		return out.toString();
	}
}
