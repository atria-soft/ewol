package test.atriasoft.ewol;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.etranslate.Formats;
import org.atriasoft.etranslate.Formats.ByteUnits;
import org.atriasoft.etranslate.Formats.DurationStyle;
import org.atriasoft.etranslate.Formats.ListKind;
import org.atriasoft.ewol.Ewol;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The formats of {@link Formats}: sizes, numbers, durations, relative times and lists, in English and in French. */
class FormatsTest {
	private static final Instant NOW = Instant.parse("2026-12-06T12:00:00Z");

	@BeforeAll
	static void setUpClass() {
		Ewol.init();
	}

	@AfterEach
	void restore() {
		ETranslate.setLanguage(null);
	}

	/** The spaces that do not break (and the narrow ones the French grouping uses) as plain spaces. */
	private static String plain(final String text) {
		return text.replace(' ', ' ').replace(' ', ' ');
	}

	// the days are cut in UTC, so the tests do not depend on the time zone of the machine
	private static String ago(final long seconds) {
		return Formats.relative(NOW.minusSeconds(seconds), NOW, ETranslate.getLocale(), ZoneOffset.UTC);
	}

	private static String in(final long seconds) {
		return Formats.relative(NOW.plusSeconds(seconds), NOW, ETranslate.getLocale(), ZoneOffset.UTC);
	}

	@Test
	void frenchGroupsUseTheNoBreakSpaceOfEveryFont() {
		ETranslate.setLanguage("FR");
		final String number = Formats.number(1234567.891, 2);
		assertEquals("1 234 567,89", plain(number));
		assertFalse(number.contains(" "), "U+202F is missing from many fonts");
		assertTrue(number.contains(" "));
		assertFalse(Formats.percent(0.256, 1).contains(" "));
		assertFalse(Formats.integer(9_876_543).contains(" "));
	}

	// ---- sizes ----

	@Test
	void bytesAreWrittenInTheSiUnits() {
		ETranslate.setLanguage("EN");
		assertEquals("0 B", plain(Formats.bytes(0)));
		assertEquals("999 B", plain(Formats.bytes(999)));
		assertEquals("1 kB", plain(Formats.bytes(1000)));
		assertEquals("1.5 kB", plain(Formats.bytes(1500)));
		assertEquals("1.5 MB", plain(Formats.bytes(1_500_000)));
		assertEquals("12 MB", plain(Formats.bytes(12_345_678)), "no decimal from 10");
		assertEquals("2.3 GB", plain(Formats.bytes(2_250_000_000L)), "the half rounds up");
		assertEquals("1 MB", plain(Formats.bytes(999_999)), "999.999 kB is 1 MB, not 1000 kB");
	}

	@Test
	void bytesAreWrittenInTheBinaryUnits() {
		ETranslate.setLanguage("EN");
		assertEquals("1023 B", plain(Formats.bytes(1023, ByteUnits.BINARY)));
		assertEquals("1 KiB", plain(Formats.bytes(1024, ByteUnits.BINARY)));
		assertEquals("1.5 MiB", plain(Formats.bytes(1_572_864, ByteUnits.BINARY)));
		assertEquals("1 MiB", plain(Formats.bytes(1_048_575, ByteUnits.BINARY)), "1023.999 KiB is 1 MiB");
	}

	@Test
	void bytesKeepTheSignAndSurviveTheExtremes() {
		ETranslate.setLanguage("EN");
		assertEquals("-1.5 kB", plain(Formats.bytes(-1500)));
		assertEquals("9.2 EB", plain(Formats.bytes(Long.MAX_VALUE)));
		assertEquals("-9.2 EB", plain(Formats.bytes(Long.MIN_VALUE)));
		assertTrue(Formats.bytes(1500).contains(" "), "the number and the unit do not part at a line end");
	}

	@Test
	void bytesAreFrenchInFrench() {
		ETranslate.setLanguage("FR");
		assertEquals("0 o", plain(Formats.bytes(0)));
		assertEquals("512 o", plain(Formats.bytes(512)));
		assertEquals("1,5 ko", plain(Formats.bytes(1500)));
		assertEquals("1,5 Mo", plain(Formats.bytes(1_500_000)));
		assertEquals("3 Go", plain(Formats.bytes(3_000_000_000L)));
		assertEquals("1,5 Kio", plain(Formats.bytes(1536, ByteUnits.BINARY)));
		assertEquals("-2,5 Mio", plain(Formats.bytes(-2_621_440, ByteUnits.BINARY)));
	}

	@Test
	void aLocaleChangesTheNumberNotTheWords() {
		ETranslate.setLanguage("EN");
		assertEquals("1,5 kB", plain(Formats.bytes(1500, ByteUnits.SI, Locale.GERMANY)));
		assertEquals("1.5 kB", plain(Formats.bytes(1500, ByteUnits.SI, Locale.US)));
	}

	// ---- numbers ----

	@Test
	void numbersAreGroupedAsTheLanguageDoes() {
		ETranslate.setLanguage("EN");
		assertEquals("1,234,567.89", Formats.number(1234567.891, 2));
		assertEquals("1,234.5", Formats.number(1234.5));
		assertEquals("2", Formats.number(1.5, 0), "the half rounds up");
		assertEquals("1,234,567", Formats.integer(1234567));
		assertEquals("-42", Formats.integer(-42));
		ETranslate.setLanguage("FR");
		assertEquals("1 234 567,89", plain(Formats.number(1234567.891, 2)));
		assertEquals("1 234 567", plain(Formats.integer(1234567)));
		assertEquals("1.234.567,5", Formats.number(1234567.5, 1, Locale.GERMANY), "a locale given wins");
	}

	@Test
	void numbersHaveNoMinusZeroAndNoSurprise() {
		ETranslate.setLanguage("EN");
		assertEquals("0", Formats.number(-0.001, 2));
		assertEquals("0", Formats.number(-0.0));
		assertEquals("0", Formats.number(0));
		assertEquals("1,000,000,000,000,000", Formats.number(1e15));
		assertDoesNotThrow(() -> Formats.number(Double.NaN));
		assertDoesNotThrow(() -> Formats.number(Double.POSITIVE_INFINITY));
		assertDoesNotThrow(() -> Formats.number(1.5, -3), "a negative count of decimals is none");
	}

	@Test
	void percentsFollowTheLanguage() {
		ETranslate.setLanguage("EN");
		assertEquals("26%", plain(Formats.percent(0.256)));
		assertEquals("25.6%", plain(Formats.percent(0.256, 1)));
		assertEquals("0%", plain(Formats.percent(-0.001)));
		assertEquals("100%", plain(Formats.percent(1.0)));
		assertEquals("-50%", plain(Formats.percent(-0.5)));
		assertEquals("1,250%", plain(Formats.percent(12.5)));
		ETranslate.setLanguage("FR");
		assertEquals("26 %", plain(Formats.percent(0.256)));
		assertEquals("25,6 %", plain(Formats.percent(0.256, 1)));
	}

	// ---- durations ----

	@Test
	void shortDurationsGiveTheTwoMainUnits() {
		ETranslate.setLanguage("EN");
		assertEquals("0 ms", plain(Formats.duration(Duration.ZERO)));
		assertEquals("850 ms", plain(Formats.duration(Duration.ofMillis(850))));
		assertEquals("42 s", plain(Formats.duration(Duration.ofSeconds(42))));
		assertEquals("59 s", plain(Formats.duration(Duration.ofMillis(59_900))), "cut, not rounded");
		assertEquals("1 min 05 s", plain(Formats.duration(Duration.ofSeconds(65))));
		assertEquals("5 min", plain(Formats.duration(Duration.ofSeconds(300))), "a zero second is left out");
		assertEquals("5 min 09 s", plain(Formats.duration(Duration.ofSeconds(309))));
		assertEquals("1 h 05 min", plain(Formats.duration(Duration.ofMinutes(65))));
		assertEquals("1 h", plain(Formats.duration(Duration.ofHours(1))));
		assertEquals("1 h 05 min", plain(Formats.duration(Duration.ofSeconds(3909))), "the seconds are the third unit");
		assertEquals("3 d", plain(Formats.duration(Duration.ofDays(3))));
		assertEquals("1 d 1 h", plain(Formats.duration(Duration.ofHours(25))));
		assertEquals("-1 h 05 min", plain(Formats.duration(Duration.ofMinutes(-65))));
		assertEquals("0 ms", plain(Formats.duration(Duration.ofNanos(-1))), "nothing to sign");
	}

	@Test
	void clockDurationsAreAClock() {
		ETranslate.setLanguage("EN");
		assertEquals("0:00", Formats.duration(Duration.ZERO, DurationStyle.CLOCK));
		assertEquals("5:09", Formats.duration(Duration.ofSeconds(309), DurationStyle.CLOCK));
		assertEquals("2:05:09", Formats.duration(Duration.ofSeconds(7509), DurationStyle.CLOCK));
		assertEquals("90:00:00", Formats.duration(Duration.ofHours(90), DurationStyle.CLOCK), "the hours are not cut at 24");
		assertEquals("-0:05", Formats.duration(Duration.ofSeconds(-5), DurationStyle.CLOCK));
	}

	@Test
	void longDurationsSpellTheUnits() {
		ETranslate.setLanguage("EN");
		assertEquals("0 milliseconds", Formats.duration(Duration.ZERO, DurationStyle.LONG));
		assertEquals("1 millisecond", Formats.duration(Duration.ofMillis(1), DurationStyle.LONG));
		assertEquals("1 second", Formats.duration(Duration.ofSeconds(1), DurationStyle.LONG));
		assertEquals("3 days", Formats.duration(Duration.ofDays(3), DurationStyle.LONG));
		assertEquals("1 hour, 5 minutes", Formats.duration(Duration.ofMinutes(65), DurationStyle.LONG));
		assertEquals("5 minutes, 9 seconds", Formats.duration(Duration.ofSeconds(309), DurationStyle.LONG));
		assertEquals("-2 hours", Formats.duration(Duration.ofHours(-2), DurationStyle.LONG));
	}

	@Test
	void durationsAreFrenchInFrench() {
		ETranslate.setLanguage("FR");
		assertEquals("3 j", plain(Formats.duration(Duration.ofDays(3))));
		assertEquals("1 h 05 min", plain(Formats.duration(Duration.ofMinutes(65))));
		assertEquals("5 min 09 s", plain(Formats.duration(Duration.ofSeconds(309))));
		assertEquals("2:05:09", Formats.duration(Duration.ofSeconds(7509), DurationStyle.CLOCK));
		assertEquals("0 milliseconde", Formats.duration(Duration.ZERO, DurationStyle.LONG), "zero is singular in French");
		assertEquals("2 jours", Formats.duration(Duration.ofDays(2), DurationStyle.LONG));
		assertEquals("1 heure et 5 minutes", Formats.duration(Duration.ofMinutes(65), DurationStyle.LONG));
	}

	@Test
	void hugeDurationsDoNotThrow() {
		ETranslate.setLanguage("EN");
		for (final DurationStyle style : DurationStyle.values()) {
			assertDoesNotThrow(() -> Formats.duration(Duration.ofSeconds(Long.MAX_VALUE), style));
			assertDoesNotThrow(() -> Formats.duration(Duration.ofSeconds(Long.MIN_VALUE), style));
			assertTrue(Formats.duration(Duration.ofSeconds(Long.MIN_VALUE), style).startsWith("-"));
		}
	}

	// ---- relative times ----

	@Test
	void relativeTimesInEnglish() {
		ETranslate.setLanguage("EN");
		assertEquals("just now", ago(0));
		assertEquals("just now", ago(44));
		assertEquals("just now", in(44));
		assertEquals("1 minute ago", ago(45));
		assertEquals("3 minutes ago", ago(180));
		assertEquals("44 minutes ago", ago(44 * 60));
		assertEquals("1 hour ago", ago(45 * 60));
		assertEquals("2 hours ago", ago(2 * 3600));
		assertEquals("21 hours ago", ago(21 * 3600));
		assertEquals("yesterday", ago(22 * 3600));
		assertEquals("yesterday", ago(86_400));
		assertEquals("2 days ago", ago(2 * 86_400));
		assertEquals("6 days ago", ago(6 * 86_400));
		assertEquals("1 week ago", ago(7 * 86_400));
		assertEquals("2 weeks ago", ago(14 * 86_400));
		assertEquals("4 weeks ago", ago(29 * 86_400));
		assertEquals("1 month ago", ago(30 * 86_400));
		assertEquals("3 months ago", ago(90 * 86_400));
		assertEquals("11 months ago", ago(330 * 86_400));
		assertEquals("1 year ago", ago(355 * 86_400));
		assertEquals("2 years ago", ago(730 * 86_400));
	}

	@Test
	void relativeTimesInTheFutureAndInFrench() {
		ETranslate.setLanguage("EN");
		assertEquals("in 5 minutes", in(300));
		assertEquals("in 1 hour", in(3600));
		assertEquals("tomorrow", in(86_400));
		assertEquals("in 3 days", in(3 * 86_400));
		assertEquals("in 2 years", in(730 * 86_400));
		ETranslate.setLanguage("FR");
		assertEquals("à l'instant", ago(10));
		assertEquals("il y a 1 minute", ago(60));
		assertEquals("il y a 3 minutes", ago(180));
		assertEquals("il y a 2 heures", ago(7200));
		assertEquals("hier", ago(86_400));
		assertEquals("demain", in(86_400));
		assertEquals("dans 2 jours", in(2 * 86_400));
		assertEquals("il y a 2 semaines", ago(14 * 86_400));
		assertEquals("il y a 3 mois", ago(90 * 86_400));
		assertEquals("dans 1 an", in(365 * 86_400));
		assertEquals("il y a 2 ans", ago(730 * 86_400));
	}

	@Test
	void yesterdayAndTomorrowAreCalendarDays() {
		ETranslate.setLanguage("EN");
		final Instant morning = Instant.parse("2026-12-06T10:00:00Z");
		final Instant lateEvening = Instant.parse("2026-12-06T23:00:00Z");
		final Instant lateNight = Instant.parse("2026-12-06T23:30:00Z");
		// 22 h ago, the day before at noon: yesterday
		assertEquals("yesterday", Formats.relative(morning.minusSeconds(22 * 3600), morning, Locale.ENGLISH, ZoneOffset.UTC));
		// 36 h ago from the late evening is the day before at 11:00: yesterday (36 h rounded to days would say 2 days)
		assertEquals("yesterday", Formats.relative(lateEvening.minusSeconds(36 * 3600), lateEvening, Locale.ENGLISH, ZoneOffset.UTC));
		// 36 h ago from the morning is the day before yesterday
		assertEquals("2 days ago", Formats.relative(morning.minusSeconds(36 * 3600), morning, Locale.ENGLISH, ZoneOffset.UTC));
		// 22 h ago on the same calendar day is still hours (not "yesterday")
		assertEquals("22 hours ago", Formats.relative(lateNight.minusSeconds(22 * 3600), lateNight, Locale.ENGLISH, ZoneOffset.UTC));
		assertEquals("in 22 hours", Formats.relative(Instant.parse("2026-12-06T23:30:00Z"),
				Instant.parse("2026-12-06T01:30:00Z"), Locale.ENGLISH, ZoneOffset.UTC));
		assertEquals("tomorrow", Formats.relative(lateEvening.plusSeconds(24 * 3600), lateEvening, Locale.ENGLISH, ZoneOffset.UTC));
	}

	@Test
	void theClockGivesTheZoneOfTheDays() {
		ETranslate.setLanguage("EN");
		// 22 h apart: on two days in UTC (6th and 7th), on the same day (the 6th) in New York
		final Instant now = Instant.parse("2026-12-07T04:30:00Z");
		final Instant when = Instant.parse("2026-12-06T06:30:00Z");
		assertEquals("yesterday", Formats.relative(when, Clock.fixed(now, ZoneOffset.UTC)));
		assertEquals("22 hours ago", Formats.relative(when, Clock.fixed(now, ZoneId.of("America/New_York"))));
	}

	@Test
	void durationsAndRelativeTimesUseTheNoBreakSpaceOfEveryFont() {
		ETranslate.setLanguage("FR");
		final String days = Formats.duration(Duration.ofDays(1500));
		assertEquals("1 500 j", plain(days));
		assertFalse(days.contains(" "), "U+202F is missing from many fonts");
		assertTrue(days.contains(" "));
		final String longDays = Formats.duration(Duration.ofDays(1500), DurationStyle.LONG);
		assertEquals("1 500 jours", plain(longDays));
		assertFalse(longDays.contains(" "));
		final String years = Formats.relative(NOW.minusSeconds(1500L * 31_556_952L), NOW, Locale.FRENCH, ZoneOffset.UTC);
		assertEquals("il y a 1 500 ans", plain(years));
		assertFalse(years.contains(" "));
	}

	@Test
	void relativeTimesUseAFixedClockAndSurviveTheExtremes() {
		ETranslate.setLanguage("EN");
		final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
		assertEquals("2 hours ago", Formats.relative(NOW.minusSeconds(7200), clock));
		assertEquals("just now", Formats.relative(NOW, clock));
		assertTrue(Formats.relative(Instant.MAX, NOW).endsWith("years") || Formats.relative(Instant.MAX, NOW).contains("years"));
		assertTrue(Formats.relative(Instant.MIN, NOW).endsWith("ago"));
		assertTrue(Formats.relative(Instant.MIN, Instant.MAX).endsWith("ago"));
		assertThrows(NullPointerException.class, () -> Formats.relative(null, NOW));
		assertThrows(NullPointerException.class, () -> Formats.relative(NOW, (Instant) null));
		assertThrows(NullPointerException.class, () -> Formats.relative(NOW, (Clock) null));
	}

	// ---- lists ----

	@Test
	void listsAreSentences() {
		ETranslate.setLanguage("EN");
		assertEquals("", Formats.list(List.of()));
		assertEquals("a", Formats.list(List.of("a")));
		assertEquals("a and b", Formats.list(List.of("a", "b")));
		assertEquals("a, b, and c", Formats.list(List.of("a", "b", "c")));
		assertEquals("a, b, or c", Formats.list(List.of("a", "b", "c"), ListKind.OR));
		assertEquals("a, null, and c", Formats.list(Arrays.asList("a", null, "c")));
		ETranslate.setLanguage("FR");
		assertEquals("a et b", Formats.list(List.of("a", "b")));
		assertEquals("a, b et c", Formats.list(List.of("a", "b", "c")));
		assertEquals("a, b ou c", Formats.list(List.of("a", "b", "c"), ListKind.OR));
	}

	@Test
	void everyKeyTheFormatsReadIsInBothLanguages() {
		for (final String language : new String[] { "EN", "FR" }) {
			ETranslate.setLanguage(language);
			for (int unit = 0; unit < 7; unit++) {
				assertTrue(ETranslate.has("ewol.format.bytes.si." + unit), language + " si " + unit);
				assertTrue(ETranslate.has("ewol.format.bytes.bin." + unit), language + " bin " + unit);
			}
			for (final String unit : new String[] { "d", "h", "min", "s", "ms" }) {
				assertTrue(ETranslate.has("ewol.format.duration.short." + unit), language + " short " + unit);
				assertTrue(ETranslate.has("ewol.format.duration.long." + unit + ".one"), language + " long " + unit);
				assertTrue(ETranslate.has("ewol.format.duration.long." + unit + ".other"), language + " long " + unit);
			}
			for (final String direction : new String[] { "past", "future" }) {
				for (final String unit : new String[] { "minute", "hour", "day", "week", "month", "year" }) {
					final String base = "ewol.format.relative." + direction + "." + unit;
					assertTrue(ETranslate.has(base + ".one") && ETranslate.has(base + ".other"), language + " " + base);
				}
			}
			assertFalse(Formats.relative(NOW.minusSeconds(100), NOW).contains("ewol.format"), language);
		}
	}
}
