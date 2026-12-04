package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.ref.WeakReference;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * {@code widget.every}: the timer of a widget runs only while the widget is in the window that is displayed, the widget
 * holds it (the loop does not), and a widget nobody holds is collected. Frames are driven by hand.
 */
class WidgetEveryTest {
	private static final long MILLI = 1_000_000L;
	private static final Clock CLOCK = Clock.systemUTC();
	private Window window;
	private Window previous;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		UiLoop.unbindUiThread();
		UiLoop.bindUiThread(null);
		this.previous = Ewol.getContext().getWindows();
		this.window = EwolTestContext.window();
		EwolTestContext.setCurrentWindow(this.window);
	}

	@AfterEach
	void tearDown() {
		EwolTestContext.setCurrentWindow(this.previous);
		UiLoop.unbindUiThread();
		UiLoop.bindUiThread(null);
	}

	private static void frame(final long time) {
		UiLoop.frame(CLOCK, time);
	}

	@Test
	void theTimerRunsEachPeriodWhileTheWidgetIsInTheDisplayedWindow() {
		final Label label = Label.create("clock");
		this.window.content(label);
		final AtomicInteger runs = new AtomicInteger();
		label.every(Duration.ofMillis(100), runs::incrementAndGet);
		final long start = System.nanoTime();
		frame(start + 50 * MILLI);
		assertEquals(0, runs.get(), "not before one period");
		frame(start + 150 * MILLI);
		assertEquals(1, runs.get());
		frame(start + 160 * MILLI);
		assertEquals(1, runs.get(), "once per period");
		frame(start + 300 * MILLI);
		assertEquals(2, runs.get());
	}

	@Test
	void theTimerDoesNotRunOutOfAWindowAndRunsAgainOnceWhenTheWidgetIsShown() {
		final Label label = Label.create("clock");
		final AtomicInteger runs = new AtomicInteger();
		label.every(Duration.ZERO, runs::incrementAndGet);
		final long start = System.nanoTime();
		frame(start + 1);
		frame(start + 2);
		assertEquals(0, runs.get(), "the widget is in no window");
		this.window.content(label);
		frame(start + 3);
		assertEquals(1, runs.get(), "back in the window: it runs at the first frame");
		frame(start + 4);
		assertEquals(2, runs.get());
	}

	@Test
	void theTimerWaitsWhileItsWindowIsNotTheDisplayedOne() {
		final Label label = Label.create("clock");
		this.window.content(label);
		final AtomicInteger runs = new AtomicInteger();
		label.every(Duration.ZERO, runs::incrementAndGet);
		final long start = System.nanoTime();
		frame(start + 1);
		assertEquals(1, runs.get());
		final Window other = EwolTestContext.window();
		EwolTestContext.setCurrentWindow(other);
		frame(start + 2);
		frame(start + 3);
		assertEquals(1, runs.get(), "another window is displayed");
		EwolTestContext.setCurrentWindow(this.window);
		frame(start + 4);
		assertEquals(2, runs.get(), "the window is displayed again");
	}

	@Test
	void theTimerWaitsWhileTheWidgetIsHidden() {
		final Label label = Label.create("clock");
		this.window.content(label);
		final AtomicInteger runs = new AtomicInteger();
		label.every(Duration.ZERO, runs::incrementAndGet);
		final long start = System.nanoTime();
		label.setVisible(false);
		frame(start + 1);
		assertEquals(0, runs.get(), "hidden");
		label.setVisible(true);
		frame(start + 2);
		assertEquals(1, runs.get(), "shown again");
	}

	@Test
	void theTimerStopsWhenTheWidgetIsTakenOutOfTheWindow() {
		final Label label = Label.create("clock");
		this.window.content(label);
		final AtomicInteger runs = new AtomicInteger();
		label.every(Duration.ZERO, runs::incrementAndGet);
		final long start = System.nanoTime();
		frame(start + 1);
		this.window.content(Label.create("another"));
		frame(start + 2);
		assertEquals(1, runs.get(), "the label left the window");
	}

	@Test
	void destroyStopsTheTimersWithoutUnsubscribe() {
		final Label label = Label.create("clock");
		this.window.content(label);
		final AtomicInteger runs = new AtomicInteger();
		label.every(Duration.ZERO, runs::incrementAndGet);
		label.every(Duration.ZERO, runs::incrementAndGet);
		final long start = System.nanoTime();
		frame(start + 1);
		assertEquals(2, runs.get());
		label.destroy();
		frame(start + 2);
		frame(start + 3);
		assertEquals(2, runs.get());
		assertThrows(IllegalStateException.class, () -> label.every(Duration.ZERO, () -> {}),
				"a timer for a destroyed widget would never run");
	}

	@Test
	void unsubscribeStopsTheTimerAndASecondCallDoesNothing() {
		final Label label = Label.create("clock");
		this.window.content(label);
		final AtomicInteger runs = new AtomicInteger();
		final Subscription timer = label.every(Duration.ZERO, runs::incrementAndGet);
		final long start = System.nanoTime();
		frame(start + 1);
		timer.unsubscribe();
		timer.unsubscribe();
		frame(start + 2);
		assertEquals(1, runs.get());
	}

	@Test
	void anActionThatThrowsIsLoggedAndStopsItsTimer() {
		final Label label = Label.create("clock");
		this.window.content(label);
		final AtomicInteger runs = new AtomicInteger();
		label.every(Duration.ZERO, () -> {
			runs.incrementAndGet();
			throw new IllegalStateException("broken timer (expected by the test)");
		});
		final long start = System.nanoTime();
		frame(start + 1);
		frame(start + 2);
		assertEquals(1, runs.get());
	}

	@Test
	void aBadArgumentThrowsAndNamesTheCall() {
		final Label label = Label.create("clock");
		final IllegalArgumentException negative = assertThrows(IllegalArgumentException.class,
				() -> label.every(Duration.ofSeconds(-1), () -> {}));
		assertEquals(true, negative.getMessage().startsWith("Widget.every("), negative.getMessage());
		assertThrows(IllegalArgumentException.class, () -> label.every(null, () -> {}));
		assertThrows(IllegalArgumentException.class, () -> label.every(Duration.ZERO, null));
	}

	@Test
	void aWidgetNobodyHoldsIsCollectedWithItsTimerThatCapturesIt() throws InterruptedException {
		final AtomicInteger runs = new AtomicInteger();
		final WeakReference<Label> reference = refreshingLabel(runs);
		for (int i = 0; i < 100 && reference.get() != null; i++) {
			System.gc();
			Thread.sleep(20);
		}
		assertNull(reference.get(), "the loop holds the timer weakly: nothing keeps the widget");
		// the next frames walk over the entry of the collected widget without trouble
		final long start = System.nanoTime();
		frame(start + 1);
		frame(start + 2);
	}

	/** A label in the window whose timer captures it, then dropped: only the window (weakly) knows it. */
	private WeakReference<Label> refreshingLabel(final AtomicInteger runs) {
		final Label label = Label.create("clock");
		label.every(Duration.ZERO, () -> {
			runs.incrementAndGet();
			label.setText("tick");
		});
		return new WeakReference<>(label);
	}
}
