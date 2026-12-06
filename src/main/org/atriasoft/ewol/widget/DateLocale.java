package org.atriasoft.ewol.widget;

import java.time.chrono.IsoChronology;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.FormatStyle;
import java.util.Locale;
import java.util.Map;

/**
 * What the date widgets take from the language of ewol (INTERNAL). The language alone ({@code fr}) has no region,
 * and the week rules and the order of the day, the month and the year depend on it: the region most users of the
 * language have is taken ({@code fr} is {@code fr_FR}: Monday first, day then month; {@code en} is {@code en_US}: Sunday
 * first, month then day). A language with a region ({@code en-GB}) keeps it.
 */
final class DateLocale {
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
		final String region = REGIONS.get(locale.getLanguage());
		return region == null ? locale : Locale.of(locale.getLanguage(), region);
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
