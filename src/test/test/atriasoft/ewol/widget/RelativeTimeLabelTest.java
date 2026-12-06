package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.RelativeTimeLabel;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The live relative-time label: the text follows the clock, the moment and the language. */
class RelativeTimeLabelTest {
	private static final Instant NOW = Instant.parse("2026-12-06T12:00:00Z");

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	private static Clock at(final Instant instant) {
		return Clock.fixed(instant, ZoneOffset.UTC);
	}

	@Test
	void theTextFollowsTheClock() {
		ETranslate.setLanguage("EN");
		final RelativeTimeLabel label = new RelativeTimeLabel(NOW.minusSeconds(10)).clock(at(NOW));
		assertEquals("just now", label.getText());
		label.clock(at(NOW.plus(Duration.ofMinutes(5))));
		assertEquals("5 minutes ago", label.getText());
		label.setInstant(NOW.plus(Duration.ofDays(3)));
		assertEquals("in 3 days", label.getText(), "2.99 days to the nearest");
		assertEquals(NOW.plus(Duration.ofDays(3)), label.getInstant());
	}

	@Test
	void theTextFollowsTheLanguage() {
		ETranslate.setLanguage("EN");
		final RelativeTimeLabel label = new RelativeTimeLabel(NOW.minusSeconds(180)).clock(at(NOW));
		assertEquals("3 minutes ago", label.getText());
		ETranslate.setLanguage("FR");
		label.refresh();
		assertEquals("il y a 3 minutes", label.getText());
	}

	@Test
	void theLoopTellsItAgainWhileShown() {
		ETranslate.setLanguage("EN");
		final RelativeTimeLabel label = new RelativeTimeLabel(NOW.minusSeconds(100)).clock(at(NOW));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Relative").size(300, 100).content(label));
		assertEquals("2 minutes ago", label.getText());
		label.clock(at(NOW.plusSeconds(3600)));
		ui.waitUntil(() -> label.getText().contains("hour"), Duration.ofSeconds(5));
		assertEquals("1 hour ago", label.getText());
		ETranslate.setLanguage("FR");
		ui.frame();
		ui.frame();
		assertEquals("il y a 1 heure", label.getText(), "a language change is told at the next layout");
	}

	@Test
	void aNullMomentOrClockIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> new RelativeTimeLabel(null));
		final RelativeTimeLabel label = new RelativeTimeLabel(NOW);
		assertThrows(IllegalArgumentException.class, () -> label.setInstant(null));
		assertThrows(IllegalArgumentException.class, () -> label.clock(null));
	}
}
