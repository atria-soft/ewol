/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Timer;
import org.atriasoft.ewol.widget.TimerFormat;
import org.atriasoft.ewol.widget.TimerState;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.UserInput;

/** The timer: a countdown and a stopwatch on a fake clock (no sleep), the formats, the end fired once, the buttons. */
class TimerTest {
	private static final long SECOND = 1_000_000_000L;

	private final AtomicLong clock = new AtomicLong(0);

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	private Timer countdown(final long seconds) {
		return Timer.countdown(Duration.ofSeconds(seconds)).clock(this.clock::get);
	}

	/** The fake clock moves, then the timer takes one step (as the loop would). */
	private void pass(final Timer timer, final long millis) {
		this.clock.addAndGet(millis * 1_000_000L);
		timer.tick();
	}

	private static List<Button> buttons(final Widget root) {
		final List<Button> out = new ArrayList<>();
		for (final Widget child : TestAccess.treeChildren(root)) {
			if (child instanceof final Button button) {
				out.add(button);
			}
			out.addAll(buttons(child));
		}
		return out;
	}

	// ---- the formats ----

	@Test
	void theFormatsWriteTheTime() {
		assertEquals("00:00", TimerFormat.MINUTES_SECONDS.format(Duration.ZERO));
		assertEquals("05:07", TimerFormat.MINUTES_SECONDS.format(Duration.ofSeconds(307)));
		assertEquals("75:03", TimerFormat.MINUTES_SECONDS.format(Duration.ofSeconds(75 * 60 + 3)), "the minutes go past 59");
		assertEquals("01:02:03", TimerFormat.HOURS_MINUTES_SECONDS.format(Duration.ofSeconds(3723)));
		assertEquals("00:59:59", TimerFormat.HOURS_MINUTES_SECONDS.format(Duration.ofMillis(3_599_999)));
		assertEquals("01:01.3", TimerFormat.TENTHS.format(Duration.ofMillis(61_370)));
		assertEquals("00:00.9", TimerFormat.TENTHS.format(Duration.ofMillis(999)));
		assertEquals("00:00", TimerFormat.MINUTES_SECONDS.format(Duration.ofSeconds(-5)), "a negative time is zero");
	}

	// ---- a countdown ----

	@Test
	void aCountdownShowsTheWholeDurationBeforeTheStart() {
		final Timer timer = countdown(90);
		assertEquals(TimerState.IDLE, timer.getState());
		assertEquals("01:30", timer.getText());
		assertTrue(timer.isCountdown());
		assertEquals(Duration.ofSeconds(90), timer.getRemaining());
		timer.tick();
		assertEquals("01:30", timer.getText(), "a step of an idle timer changes nothing");
	}

	@Test
	void aCountdownShowsTheSecondItIsIn() {
		final Timer timer = countdown(5);
		timer.start();
		assertEquals("00:05", timer.getText());
		pass(timer, 1200);
		assertEquals("00:04", timer.getText(), "3.8 s left: still in the 4th second");
		pass(timer, 2700);
		assertEquals("00:02", timer.getText(), "1.1 s left: in the 2nd second");
		pass(timer, 200);
		assertEquals("00:01", timer.getText(), "0.9 s left: 00:00 only at the end");
		assertEquals(TimerState.RUNNING, timer.getState());
	}

	@Test
	void theEndIsFiredOnceWhenTheCountdownReachesZero() {
		final AtomicInteger ends = new AtomicInteger();
		final Timer timer = countdown(5).onEnd(ends::incrementAndGet);
		timer.start();
		pass(timer, 4999);
		assertEquals(0, ends.get());
		pass(timer, 1);
		assertEquals(1, ends.get());
		assertEquals(TimerState.ENDED, timer.getState());
		assertFalse(timer.isRunning());
		assertEquals("00:00", timer.getText());
		pass(timer, 10_000);
		pass(timer, 10_000);
		assertEquals(1, ends.get(), "never twice");
		assertEquals(Duration.ZERO, timer.getRemaining());
	}

	@Test
	void aLateStepStillEndsOnceAtZero() {
		final AtomicInteger ends = new AtomicInteger();
		final Timer timer = countdown(2).onEnd(ends::incrementAndGet);
		timer.start();
		pass(timer, 60_000);
		assertEquals(1, ends.get());
		assertEquals(Duration.ofSeconds(2), timer.getElapsed(), "the time stops at the duration");
		assertEquals("00:00", timer.getText());
	}

	@Test
	void theTickGivesTheTimeShownWhileItRuns() {
		final List<Duration> ticks = new ArrayList<>();
		final Timer timer = countdown(10).onTick(ticks::add);
		timer.tick();
		assertTrue(ticks.isEmpty(), "an idle timer does not tick");
		timer.start();
		pass(timer, 500);
		pass(timer, 1000);
		assertEquals(List.of(Duration.ofSeconds(10), Duration.ofSeconds(9)), ticks);
	}

	@Test
	void pauseStopsTheTimeAndResumeGoesOn() {
		final AtomicInteger ends = new AtomicInteger();
		final Timer timer = countdown(10).onEnd(ends::incrementAndGet);
		timer.start();
		pass(timer, 3000);
		timer.pause();
		assertEquals(TimerState.PAUSED, timer.getState());
		this.clock.addAndGet(60 * SECOND);
		timer.tick();
		assertEquals("00:07", timer.getText(), "the pause is not counted");
		assertEquals(Duration.ofSeconds(3), timer.getElapsed());
		timer.resume();
		assertEquals(TimerState.RUNNING, timer.getState());
		pass(timer, 2000);
		assertEquals("00:05", timer.getText());
		pass(timer, 5000);
		assertEquals(1, ends.get());
	}

	@Test
	void resumeOnlyAfterAPauseAndPauseOnlyWhileRunning() {
		final Timer timer = countdown(10);
		timer.resume();
		assertEquals(TimerState.IDLE, timer.getState());
		timer.pause();
		assertEquals(TimerState.IDLE, timer.getState());
		timer.start();
		pass(timer, 1000);
		timer.start();
		pass(timer, 1000);
		assertEquals(Duration.ofSeconds(2), timer.getElapsed(), "a start while it runs does not begin again");
	}

	@Test
	void resetGoesBackToTheWholeDurationAndTheEndCanFireAgain() {
		final AtomicInteger ends = new AtomicInteger();
		final Timer timer = countdown(3).onEnd(ends::incrementAndGet);
		timer.start();
		pass(timer, 2000);
		timer.reset();
		assertEquals(TimerState.IDLE, timer.getState());
		assertEquals("00:03", timer.getText());
		assertEquals(Duration.ZERO, timer.getElapsed());
		pass(timer, 5000);
		assertEquals("00:03", timer.getText(), "a reset timer does not run");
		assertEquals(0, ends.get());
		timer.start();
		pass(timer, 3000);
		assertEquals(1, ends.get());
		timer.start();
		assertEquals(TimerState.RUNNING, timer.getState(), "start after the end begins again");
		assertEquals("00:03", timer.getText());
		pass(timer, 3000);
		assertEquals(2, ends.get(), "a new countdown ends again");
		timer.reset();
		assertEquals("00:03", timer.getText());
	}

	@Test
	void aZeroCountdownEndsAtTheFirstStep() {
		final AtomicInteger ends = new AtomicInteger();
		final Timer timer = countdown(0).onEnd(ends::incrementAndGet);
		timer.start();
		timer.tick();
		assertEquals(1, ends.get());
		assertEquals(TimerState.ENDED, timer.getState());
	}

	@Test
	void theDurationCanChangeAndMustBeValid() {
		final Timer timer = countdown(10);
		timer.setDuration(Duration.ofSeconds(60));
		assertEquals("01:00", timer.getText());
		assertEquals(Duration.ofSeconds(60), timer.getDuration());
		assertThrows(IllegalArgumentException.class, () -> timer.setDuration(Duration.ofSeconds(-1)));
		assertThrows(IllegalArgumentException.class, () -> Timer.countdown(null));
		assertThrows(IllegalArgumentException.class, () -> Timer.countdown(Duration.ofSeconds(-1)));
		assertThrows(IllegalArgumentException.class, () -> Timer.stopwatch().setDuration(Duration.ofSeconds(1)));
	}

	// ---- a stopwatch ----

	@Test
	void aStopwatchCountsUpAndNeverEnds() {
		final AtomicInteger ends = new AtomicInteger();
		final Timer timer = Timer.stopwatch().clock(this.clock::get).onEnd(ends::incrementAndGet);
		assertFalse(timer.isCountdown());
		assertEquals("00:00", timer.getText());
		timer.start();
		pass(timer, 1900);
		assertEquals("00:01", timer.getText(), "the second it finished");
		pass(timer, 3_600_000);
		assertEquals("60:01", timer.getText());
		assertEquals(0, ends.get());
		assertTrue(timer.isRunning());
		timer.setFormat(TimerFormat.HOURS_MINUTES_SECONDS);
		assertEquals("01:00:01", timer.getText());
		timer.pause();
		timer.resume();
		timer.reset();
		assertEquals("00:00:00", timer.getText());
	}

	@Test
	void theTenthsAreShownByTheStopwatch() {
		final Timer timer = Timer.stopwatch().clock(this.clock::get).format(TimerFormat.TENTHS);
		assertEquals("00:00.0", timer.getText());
		timer.start();
		pass(timer, 61_370);
		assertEquals("01:01.3", timer.getText());
		assertEquals(TimerFormat.TENTHS, timer.getFormat());
	}

	@Test
	void aCountdownInTenthsShowsTheTenthItIsIn() {
		final Timer timer = countdown(2).format(TimerFormat.TENTHS);
		assertEquals("00:02.0", timer.getText());
		timer.start();
		pass(timer, 50);
		assertEquals("00:02.0", timer.getText(), "1.95 s left");
		pass(timer, 100);
		assertEquals("00:01.9", timer.getText(), "1.85 s left");
	}

	// ---- in a window ----

	@Test
	void theLoopDrivesARunningTimerWhileItIsShown() {
		final Timer timer = Timer.stopwatch().clock(this.clock::get).format(TimerFormat.TENTHS);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Timer").size(300, 200)
				.content(Column.of(timer, Button.create("Other"))));
		timer.start();
		ui.frame();
		this.clock.addAndGet(2 * SECOND);
		ui.frame();
		ui.frame();
		assertEquals("00:02.0", timer.getText(), "a frame of the loop took the step: no call of tick()");
		timer.pause();
		this.clock.addAndGet(5 * SECOND);
		ui.frame();
		ui.frame();
		assertEquals("00:02.0", timer.getText());
		ui.checkLayout();
	}

	@Test
	void aCountdownEndedByTheLoopFiresOnce() {
		final AtomicInteger ends = new AtomicInteger();
		final Timer timer = countdown(1).format(TimerFormat.TENTHS).onEnd(ends::incrementAndGet);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Timer").size(300, 200)
				.content(Column.of(timer, Button.create("Other"))));
		timer.start();
		ui.frame();
		this.clock.addAndGet(3 * SECOND);
		ui.frame();
		ui.frame();
		ui.frame();
		assertEquals(1, ends.get());
		assertEquals(TimerState.ENDED, timer.getState());
	}

	@Test
	void theButtonsStartPauseAndReset() {
		final Timer timer = countdown(10).buttons(true);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Timer").size(400, 200)
				.content(Column.of(timer, Button.create("Other"))));
		assertTrue(timer.isButtons());
		final List<Button> parts = buttons(timer);
		assertEquals(2, parts.size());
		final Button toggle = parts.get(0);
		final Button reset = parts.get(1);
		assertEquals("_T{ewol.timer.start}", toggle.getText());
		UserInput.click(toggle);
		assertEquals(TimerState.RUNNING, timer.getState());
		assertEquals("_T{ewol.timer.pause}", toggle.getText());
		this.clock.addAndGet(3 * SECOND);
		timer.tick();
		UserInput.click(toggle);
		assertEquals(TimerState.PAUSED, timer.getState());
		assertEquals("_T{ewol.timer.resume}", toggle.getText());
		assertEquals("00:07", timer.getText());
		UserInput.click(toggle);
		assertEquals(TimerState.RUNNING, timer.getState());
		UserInput.click(reset);
		assertEquals(TimerState.IDLE, timer.getState());
		assertEquals("00:10", timer.getText());
		assertEquals("_T{ewol.timer.start}", toggle.getText());
		ui.checkLayout();
	}

	@Test
	void aListenerThatThrowsDoesNotStopTheTimer() {
		final AtomicInteger ticks = new AtomicInteger();
		final AtomicInteger ends = new AtomicInteger();
		final Timer timer = countdown(3).onTick(time -> {
			ticks.incrementAndGet();
			throw new IllegalStateException("a listener that fails");
		}).onEnd(() -> {
			ends.incrementAndGet();
			throw new IllegalStateException("another one");
		});
		timer.start();
		pass(timer, 1000);
		assertEquals(TimerState.RUNNING, timer.getState());
		pass(timer, 1000);
		assertEquals(2, ticks.get(), "the next steps still run");
		pass(timer, 1000);
		assertEquals(1, ends.get(), "the end is fired although the tick threw");
		assertEquals(TimerState.ENDED, timer.getState());
		timer.reset();
		timer.start();
		assertEquals(TimerState.RUNNING, timer.getState(), "and the timer starts again");
	}

	@Test
	void aLoopThatSurvivesAThrowingListenerKeepsTheTimerGoing() {
		final AtomicInteger ticks = new AtomicInteger();
		final Timer timer = countdown(10).format(TimerFormat.TENTHS).onTick(time -> {
			ticks.incrementAndGet();
			throw new IllegalStateException("a listener that fails");
		});
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Timer").size(300, 200)
				.content(Column.of(timer, Button.create("Other"))));
		timer.start();
		for (int iii = 0; iii < 3; iii++) {
			this.clock.addAndGet(SECOND);
			ui.frame();
		}
		assertTrue(timer.isRunning());
		assertEquals("00:07.0", timer.getText());
		assertTrue(ticks.get() >= 2, "the loop went on after the first throw: " + ticks.get());
	}

	@Test
	void aNewDurationBringsAnEndedCountdownBackToIdle() {
		final AtomicInteger ends = new AtomicInteger();
		final Timer timer = countdown(2).onEnd(ends::incrementAndGet);
		timer.start();
		pass(timer, 2500);
		assertEquals(TimerState.ENDED, timer.getState());
		assertEquals(1, ends.get());
		timer.setDuration(Duration.ofSeconds(30));
		assertEquals(TimerState.IDLE, timer.getState());
		assertEquals("00:30", timer.getText());
		assertEquals(Duration.ofSeconds(30), timer.getRemaining());
		assertEquals(Duration.ZERO, timer.getElapsed());
		assertEquals(1, ends.get(), "silently: no event");
		timer.start();
		pass(timer, 1000);
		assertEquals("00:29", timer.getText());
	}

	@Test
	void theButtonsDoNotMoveWhenTheDigitsOrTheTextChange() {
		final Timer timer = countdown(600).buttons(true);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Timer").size(500, 200)
				.content(Column.of(timer, Button.create("Other"))));
		final List<Button> parts = buttons(timer);
		final Button toggle = parts.get(0);
		final Button reset = parts.get(1);
		ui.frame();
		final float resetX = reset.getOrigin().x();
		final float toggleWidth = toggle.getSize().x();
		// 10:00 -> 09:11 -> 00:01: the digits are not all as wide
		timer.start();
		for (final long seconds : new long[] { 49, 500, 49 }) {
			this.clock.addAndGet(seconds * SECOND);
			timer.tick();
			ui.frame();
			assertEquals(resetX, reset.getOrigin().x(), 0.01f, "the reset button stays at " + timer.getText());
			assertEquals(toggleWidth, toggle.getSize().x(), 0.01f, "the toggle keeps its width at " + timer.getText());
		}
		timer.pause();
		ui.frame();
		assertEquals(toggleWidth, toggle.getSize().x(), 0.01f, "Resume is not wider than the button");
		assertEquals(resetX, reset.getOrigin().x(), 0.01f);
	}

	@Test
	void theButtonsAreHiddenByDefault() {
		final Timer timer = countdown(10);
		assertFalse(timer.isButtons());
		assertEquals(2, buttons(timer).size());
		assertTrue(buttons(timer).stream().noneMatch(Widget::isVisible));
		timer.setButtons(true);
		assertTrue(timer.isButtons());
		assertTrue(buttons(timer).stream().allMatch(Widget::isVisible));
	}
}
