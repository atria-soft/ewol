package test.atriasoft.ewol;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.atriasoft.esignal.Connection;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EventTime;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.widget.Label;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

/**
 * {@code Ewol.runLater} and {@code Ewol.every}: what runs at a frame, in which order, on which thread, and the check of
 * debug that refuses a widget used outside the UI thread. A frame is driven by hand ({@code UiLoop.frame}), as the
 * context does at the start of each frame.
 */
class RunLaterEveryTest {
	private static final long SECOND = 1_000_000_000L;
	private static final Clock CLOCK = Clock.systemUTC();

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		// no task, no timer, no frame behind it, and not stopped (a context destroyed by another test class stops the loop)
		UiLoop.unbindUiThread();
		UiLoop.bindUiThread(null);
	}

	@AfterEach
	void tearDown() {
		// nothing left for the next test
		UiLoop.bindUiThread(null);
		UiLoop.frame(CLOCK, System.nanoTime());
	}

	private static void frame(final long time) {
		UiLoop.frame(CLOCK, time);
	}

	@Test
	void aTaskRunsAtTheNextFrameInTheOrderPosted() {
		final List<String> ran = new ArrayList<>();
		Ewol.runLater(() -> ran.add("a"));
		Ewol.runLater(() -> ran.add("b"));
		assertEquals(List.of(), ran, "nothing runs before the frame");
		frame(System.nanoTime());
		assertEquals(List.of("a", "b"), ran);
		frame(System.nanoTime());
		assertEquals(List.of("a", "b"), ran, "a task runs once");
	}

	@Test
	void aTaskPostedOnAnotherThreadRunsOnTheThreadOfTheFrame() throws InterruptedException {
		final AtomicReference<Thread> ranOn = new AtomicReference<>();
		final Thread loader = new Thread(() -> Ewol.runLater(() -> ranOn.set(Thread.currentThread())), "loader");
		loader.start();
		loader.join();
		frame(System.nanoTime());
		assertSame(Thread.currentThread(), ranOn.get());
	}

	@Test
	void aTaskPostedByATaskRunsAtTheFrameAfter() {
		final List<String> ran = new ArrayList<>();
		Ewol.runLater(() -> {
			ran.add("first");
			Ewol.runLater(() -> ran.add("second"));
		});
		frame(System.nanoTime());
		assertEquals(List.of("first"), ran);
		frame(System.nanoTime());
		assertEquals(List.of("first", "second"), ran);
	}

	@Test
	void aTaskThatThrowsLetsTheNextOnesRun() {
		final List<String> ran = new ArrayList<>();
		Ewol.runLater(() -> {
			throw new IllegalStateException("broken task (expected by the test)");
		});
		Ewol.runLater(() -> ran.add("next"));
		assertDoesNotThrow(() -> frame(System.nanoTime()));
		assertEquals(List.of("next"), ran);
	}

	@Test
	void aTimerRunsAfterEachPeriodOnceAndNotBefore() {
		final AtomicInteger runs = new AtomicInteger();
		final Subscription timer = Ewol.every(Duration.ofSeconds(1), runs::incrementAndGet);
		final long start = System.nanoTime();
		frame(start + SECOND / 2);
		assertEquals(0, runs.get(), "not before one period");
		frame(start + SECOND + SECOND / 5);
		assertEquals(1, runs.get());
		frame(start + SECOND + SECOND / 2);
		assertEquals(1, runs.get(), "once per period");
		frame(start + 2 * SECOND + SECOND / 5);
		assertEquals(2, runs.get());
		timer.unsubscribe();
	}

	@Test
	void aLateFrameRunsTheActionOnceNotOncePerPeriodMissed() {
		final AtomicInteger runs = new AtomicInteger();
		final Subscription timer = Ewol.every(Duration.ofMillis(100), runs::incrementAndGet);
		final long start = System.nanoTime();
		frame(start + 10 * SECOND);
		assertEquals(1, runs.get());
		frame(start + 10 * SECOND + SECOND / 20);
		assertEquals(1, runs.get(), "the next run is a period after the late one");
		frame(start + 10 * SECOND + SECOND / 5);
		assertEquals(2, runs.get());
		timer.unsubscribe();
	}

	@Test
	void aZeroPeriodRunsAtEveryFrame() {
		final AtomicInteger runs = new AtomicInteger();
		final Subscription timer = Ewol.every(Duration.ZERO, runs::incrementAndGet);
		final long start = System.nanoTime();
		frame(start + 1);
		frame(start + 2);
		frame(start + 3);
		assertEquals(3, runs.get());
		timer.unsubscribe();
	}

	@Test
	void anUnsubscribedTimerRunsNoMoreEvenFromItsOwnAction() {
		final AtomicInteger runs = new AtomicInteger();
		final AtomicReference<Subscription> self = new AtomicReference<>();
		self.set(Ewol.every(Duration.ZERO, () -> {
			runs.incrementAndGet();
			self.get().unsubscribe();
		}));
		final long start = System.nanoTime();
		frame(start + 1);
		frame(start + 2);
		assertEquals(1, runs.get());
		assertDoesNotThrow(() -> self.get().unsubscribe(), "a second unsubscribe does nothing");
	}

	@Test
	void aTimerWhoseActionThrowsGoesOnAndItsErrorIsLoggedOnce() {
		final ch.qos.logback.classic.Logger logger = (ch.qos.logback.classic.Logger) LoggerFactory.getLogger(UiLoop.class);
		final ListAppender<ILoggingEvent> logged = new ListAppender<>();
		logged.start();
		logger.addAppender(logged);
		final AtomicInteger runs = new AtomicInteger();
		final AtomicInteger next = new AtomicInteger();
		final Subscription timer = Ewol.every(Duration.ZERO, () -> {
			if (runs.incrementAndGet() <= 3) {
				throw new IllegalStateException("broken timer (expected by the test)");
			}
			if (runs.get() == 5) {
				throw new IllegalArgumentException("another error (expected by the test)");
			}
		});
		final Subscription other = Ewol.every(Duration.ZERO, next::incrementAndGet);
		try {
			final long start = System.nanoTime();
			for (int iii = 1; iii <= 6; iii++) {
				final long now = start + iii;
				assertDoesNotThrow(() -> frame(now));
			}
			assertEquals(6, runs.get(), "the timer runs at each frame, whatever it threw");
			assertEquals(6, next.get(), "and the next timer too");
			final List<ILoggingEvent> errors = logged.list.stream().filter(it -> it.getLevel() == Level.ERROR).toList();
			assertEquals(2, errors.size(), "each error once: " + errors);
			assertEquals(IllegalStateException.class.getName(), errors.get(0).getThrowableProxy().getClassName(),
					"with its stack trace");
			assertEquals(IllegalArgumentException.class.getName(), errors.get(1).getThrowableProxy().getClassName());
		} finally {
			logger.detachAppender(logged);
			timer.unsubscribe();
			other.unsubscribe();
		}
	}

	/** A timer that is to run once and stops itself last never reaches the line that stops it. */
	@Test
	void aTimerThatThrowsTenTimesInARowIsStoppedAndTheLogSaysSo() {
		final ch.qos.logback.classic.Logger logger = (ch.qos.logback.classic.Logger) LoggerFactory.getLogger(UiLoop.class);
		final ListAppender<ILoggingEvent> logged = new ListAppender<>();
		logged.start();
		logger.addAppender(logged);
		final AtomicInteger once = new AtomicInteger();
		final AtomicReference<Subscription> self = new AtomicReference<>();
		self.set(Ewol.every(Duration.ZERO, () -> {
			if (once.incrementAndGet() > 0) {
				throw new IllegalStateException("broken work (expected by the test)");
			}
			self.get().unsubscribe();
		}));
		final AtomicInteger nowAndThen = new AtomicInteger();
		final Subscription unsteady = Ewol.every(Duration.ZERO, () -> {
			if (nowAndThen.incrementAndGet() % 10 != 0) {
				throw new IllegalArgumentException("a value not there yet (expected by the test)");
			}
		});
		try {
			final long start = System.nanoTime();
			for (int iii = 1; iii <= 40; iii++) {
				frame(start + iii);
			}
			assertEquals(10, once.get(), "stopped at the tenth error in a row");
			assertEquals(40, nowAndThen.get(), "nine errors, then a good turn: it goes on");
			final List<String> errors = logged.list.stream().filter(it -> it.getLevel() == Level.ERROR)
					.map(ILoggingEvent::getFormattedMessage).toList();
			assertEquals(3, errors.size(), "each error once, then the stop: " + errors);
			assertTrue(errors.get(2).contains("10 times in a row") && errors.get(2).contains("stopped"), errors.toString());
			assertDoesNotThrow(() -> self.get().unsubscribe(), "it is stopped already");
		} finally {
			logger.detachAppender(logged);
			self.get().unsubscribe();
			unsteady.unsubscribe();
		}
	}

	@Test
	void aBadArgumentThrowsAndNamesTheFix() {
		final IllegalArgumentException negative = assertThrows(IllegalArgumentException.class,
				() -> Ewol.every(Duration.ofSeconds(-1), () -> {}));
		assertTrue(negative.getMessage().contains("Duration.ZERO"), negative.getMessage());
		assertThrows(IllegalArgumentException.class, () -> Ewol.every(null, () -> {}));
		assertThrows(IllegalArgumentException.class, () -> Ewol.every(Duration.ofSeconds(1), null));
		assertThrows(IllegalArgumentException.class, () -> Ewol.runLater(null));
	}

	@Test
	void inDebugAWidgetBuiltOrChangedOnAnotherThreadThrowsAndNamesRunLater() {
		assertTrue(Ewol.isDebug(), "the tests run with the assertions on");
		final Label label = Label.create("before");
		// the loop runs on another thread
		UiLoop.bindUiThread(new Thread(() -> {}, "ui"));
		final IllegalStateException changed = assertThrows(IllegalStateException.class, () -> label.setText("after"));
		assertTrue(changed.getMessage().contains("Ewol.runLater"), changed.getMessage());
		assertTrue(changed.getMessage().contains("'ui'"), changed.getMessage());
		final IllegalStateException built = assertThrows(IllegalStateException.class, () -> Label.create("new"));
		assertTrue(built.getMessage().contains("Label was built"), built.getMessage());
		// on the UI thread, all is well
		UiLoop.bindUiThread(Thread.currentThread());
		assertDoesNotThrow(() -> label.setText("after"));
		assertDoesNotThrow(() -> Label.create("new"));
	}

	@Test
	void withoutLoopNoThreadIsChecked() throws InterruptedException {
		final Label label = Label.create("before");
		final AtomicReference<Throwable> failure = new AtomicReference<>();
		final Thread other = new Thread(() -> {
			try {
				label.setText("after");
			} catch (final Throwable ex) {
				failure.set(ex);
			}
		}, "other");
		other.start();
		other.join();
		assertEquals(null, failure.get(), "no loop runs: no UI thread to check against");
	}

	@Test
	void anAssertionInATaskOrATimerIsLoggedAndTheNextOnesRun() {
		final List<String> ran = new ArrayList<>();
		Ewol.runLater(() -> {
			throw new AssertionError("broken task (expected by the test)");
		});
		Ewol.runLater(() -> ran.add("next"));
		final AtomicInteger runs = new AtomicInteger();
		final Subscription timer = Ewol.every(Duration.ZERO, () -> {
			runs.incrementAndGet();
			throw new AssertionError("broken timer (expected by the test)");
		});
		final long start = System.nanoTime();
		assertDoesNotThrow(() -> frame(start + 1));
		frame(start + 2);
		timer.unsubscribe();
		assertEquals(List.of("next"), ran);
		assertEquals(2, runs.get(), "the timer goes on after its error");
	}

	@Test
	void aFatalErrorOfTheMachineIsNotSwallowed() {
		Ewol.runLater(() -> {
			throw new OutOfMemoryError("expected by the test");
		});
		assertThrows(OutOfMemoryError.class, () -> frame(System.nanoTime()));
	}

	private static List<Duration> deltas(final long... times) {
		final List<Duration> deltas = new ArrayList<>();
		final Connection connection = UiLoop.FRAME.connect((final EventTime event) -> deltas.add(event.timeDelta()));
		try {
			for (final long time : times) {
				frame(time);
			}
		} finally {
			connection.close();
		}
		return deltas;
	}

	@Test
	void theFirstFrameHasNoDeltaAndALongPauseTellsAtMostAQuarterOfASecond() {
		final long start = System.nanoTime();
		final List<Duration> deltas = deltas(start, start + 16_000_000L, start + 16_000_000L + 30 * SECOND);
		assertEquals(Duration.ZERO, deltas.get(0), "the time since the class was loaded is not a frame");
		assertEquals(Duration.ofMillis(16), deltas.get(1));
		assertEquals(Duration.ofMillis(250), deltas.get(2), "a pause is capped");
	}

	@Test
	void aSlowMachineIsNotSlowedDownAt6FramesPerSecond() {
		final long start = System.nanoTime();
		final List<Duration> deltas = deltas(start, start + 167_000_000L, start + 334_000_000L);
		assertEquals(Duration.ofMillis(167), deltas.get(1), "a frame of 167 ms tells its real time");
		assertEquals(Duration.ofMillis(167), deltas.get(2));
	}

	@Test
	void theFirstFrameOfANewLoopHasNoDeltaEitherAndTheTimeMayBeNegative() {
		deltas(-5 * SECOND);
		UiLoop.unbindUiThread();
		UiLoop.bindUiThread(Thread.currentThread());
		final List<Duration> deltas = deltas(-4 * SECOND);
		assertEquals(Duration.ZERO, deltas.get(0));
	}

	@Test
	void whatIsPostedAfterTheEndOfTheLoopIsDroppedAndTheNextLoopStartsClean() {
		UiLoop.bindUiThread(Thread.currentThread());
		UiLoop.unbindUiThread();
		final AtomicInteger runs = new AtomicInteger();
		Ewol.runLater(runs::incrementAndGet);
		final Subscription timer = Ewol.every(Duration.ZERO, runs::incrementAndGet);
		UiLoop.bindUiThread(Thread.currentThread());
		final long start = System.nanoTime();
		frame(start + 1);
		frame(start + 2);
		assertEquals(0, runs.get(), "nothing posted after the end ran in the next loop");
		timer.unsubscribe();
		Ewol.runLater(runs::incrementAndGet);
		frame(start + 3);
		assertEquals(1, runs.get(), "a task posted in a running loop runs");
	}
}
