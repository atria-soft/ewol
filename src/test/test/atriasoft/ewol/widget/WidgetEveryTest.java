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
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Stack;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuItem;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.meta.MetaTestAccess;
import org.atriasoft.ewol.widget.meta.SelectPopup;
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
		this.previous = Ewol.getContext().getWindow();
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
		label.dispose();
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
	void anActionThatThrowsIsLoggedAndItsTimerGoesOn() {
		final Label label = Label.create("clock");
		this.window.content(label);
		final AtomicInteger runs = new AtomicInteger();
		final Subscription timer = label.every(Duration.ZERO, () -> {
			runs.incrementAndGet();
			throw new IllegalStateException("broken timer (expected by the test)");
		});
		final long start = System.nanoTime();
		frame(start + 1);
		frame(start + 2);
		assertEquals(2, runs.get());
		timer.unsubscribe();
		frame(start + 3);
		assertEquals(2, runs.get(), "it stops as any other");
	}

	@Test
	void aTimerThatThrowsTenTimesInARowIsStopped() {
		final Label label = Label.create("clock");
		this.window.content(label);
		final AtomicInteger runs = new AtomicInteger();
		label.every(Duration.ZERO, () -> {
			runs.incrementAndGet();
			throw new IllegalStateException("broken timer (expected by the test)");
		});
		final long start = System.nanoTime();
		for (int iii = 1; iii <= 30; iii++) {
			frame(start + iii);
		}
		assertEquals(10, runs.get());
	}

	/** A widget whose test "is it displayed" throws, as a custom widget with a broken {@code displayParent()} would. */
	private static final class BrokenWidget extends Widget {
		private boolean broken = true;

		@Override
		protected Widget displayParent() {
			if (this.broken) {
				throw new IllegalStateException("broken displayParent (expected by the test)");
			}
			return super.displayParent();
		}
	}

	@Test
	void aFailureOfTheDisplayedTestHoldsTheActionUntilTheTestAnswers() {
		final BrokenWidget widget = new BrokenWidget();
		final AtomicInteger runs = new AtomicInteger();
		widget.every(Duration.ZERO, runs::incrementAndGet);
		final long start = System.nanoTime();
		frame(start + 1);
		frame(start + 2);
		assertEquals(0, runs.get(), "nobody knows whether the widget is displayed: the action does not run");
		widget.broken = false;
		this.window.content(widget);
		frame(start + 3);
		frame(start + 4);
		assertEquals(2, runs.get(), "displayed: it runs");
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
	void theTimerOfAWidgetInAPopoverRunsWhileThePopoverIsShown() {
		final Label label = Label.create("clock");
		final Popover popover = Popover.create().content(label);
		final AtomicInteger runs = new AtomicInteger();
		label.every(Duration.ZERO, runs::incrementAndGet);
		final long start = System.nanoTime();
		frame(start + 1);
		assertEquals(0, runs.get(), "the popover is not shown");
		popover.show(this.window);
		frame(start + 2);
		assertEquals(1, runs.get(), "shown: the timer of its content runs");
		frame(start + 3);
		assertEquals(2, runs.get());
		popover.close();
		frame(start + 4);
		frame(start + 5);
		assertEquals(2, runs.get(), "closed: it waits");
		popover.show(this.window);
		frame(start + 6);
		assertEquals(3, runs.get(), "shown again: it runs again");
	}

	@Test
	void theTimerOfAPopoverItselfFollowsItsShowing() {
		final Popover popover = Popover.create().content(Label.create("x"));
		final AtomicInteger runs = new AtomicInteger();
		popover.every(Duration.ZERO, runs::incrementAndGet);
		final long start = System.nanoTime();
		frame(start + 1);
		assertEquals(0, runs.get());
		popover.show(this.window);
		frame(start + 2);
		assertEquals(1, runs.get());
		popover.close();
		frame(start + 3);
		assertEquals(1, runs.get());
	}

	@Test
	void aPopoverOverAnotherWindowThanTheDisplayedOneWaits() {
		final Label label = Label.create("clock");
		final Window other = EwolTestContext.window();
		final Popover popover = Popover.create().content(label);
		final AtomicInteger runs = new AtomicInteger();
		label.every(Duration.ZERO, runs::incrementAndGet);
		popover.show(other);
		final long start = System.nanoTime();
		frame(start + 1);
		assertEquals(0, runs.get(), "its window is not the displayed one");
		EwolTestContext.setCurrentWindow(other);
		frame(start + 2);
		assertEquals(1, runs.get());
	}

	@Test
	void theTimerOfAWidgetInADialogRunsWhileTheDialogIsShown() {
		final Label label = Label.create("clock");
		final Dialog dialog = Dialog.create().content(label);
		final AtomicInteger runs = new AtomicInteger();
		label.every(Duration.ZERO, runs::incrementAndGet);
		final long start = System.nanoTime();
		frame(start + 1);
		assertEquals(0, runs.get(), "the dialog is not shown");
		dialog.show(this.window);
		frame(start + 2);
		assertEquals(1, runs.get());
		dialog.close();
		frame(start + 3);
		assertEquals(1, runs.get(), "closed");
		dialog.show(this.window);
		frame(start + 4);
		assertEquals(2, runs.get(), "shown again");
	}

	@Test
	void theTimerOfAnItemOfAMenuRunsWhileTheMenuIsShown() {
		final MenuItem item = MenuItem.create("Save");
		final Menu menu = Menu.create().item(item);
		final AtomicInteger runs = new AtomicInteger();
		item.every(Duration.ZERO, runs::incrementAndGet);
		final long start = System.nanoTime();
		frame(start + 1);
		assertEquals(0, runs.get());
		menu.show(this.window);
		frame(start + 2);
		assertEquals(1, runs.get());
		menu.close();
		frame(start + 3);
		assertEquals(1, runs.get());
	}

	@Test
	void theTimerOfTheListOfASelectPopupRunsWhileThePopupIsShown() {
		final SelectPopup popup = new SelectPopup();
		final AtomicInteger runs = new AtomicInteger();
		MetaTestAccess.selectList(popup).every(Duration.ZERO, runs::incrementAndGet);
		final long start = System.nanoTime();
		frame(start + 1);
		assertEquals(0, runs.get());
		popup.show(this.window);
		frame(start + 2);
		assertEquals(1, runs.get());
		popup.close();
		frame(start + 3);
		assertEquals(1, runs.get());
	}

	/** A container that displays one of its children at a time ({@code Widget.displaysChild}), as a pager does. */
	private static final class OnePageAtATime extends Stack {
		private Widget shown;

		OnePageAtATime show(final Widget page) {
			this.shown = page;
			return this;
		}

		@Override
		protected boolean displaysChild(final Widget child) {
			return child == this.shown;
		}
	}

	@Test
	void theTimerOfAChildThatItsContainerDoesNotDisplayWaits() {
		final Label first = Label.create("first");
		final Label second = Label.create("second");
		final OnePageAtATime pages = new OnePageAtATime();
		pages.add(first, second);
		pages.show(first);
		this.window.content(pages);
		final AtomicInteger firstRuns = new AtomicInteger();
		final AtomicInteger secondRuns = new AtomicInteger();
		first.every(Duration.ZERO, firstRuns::incrementAndGet);
		second.every(Duration.ZERO, secondRuns::incrementAndGet);
		final long start = System.nanoTime();
		frame(start + 1);
		frame(start + 2);
		assertEquals(2, firstRuns.get(), "the first page is displayed");
		assertEquals(0, secondRuns.get(), "the second page is not displayed");
		pages.show(second);
		frame(start + 3);
		assertEquals(2, firstRuns.get(), "the first page is not displayed now");
		assertEquals(1, secondRuns.get(), "the second page runs once it is displayed");
	}

	@Test
	void aTreeNestedPastTheLimitIsTakenAsNotDisplayed() {
		final Label label = Label.create("deep");
		Box box = new Box();
		box.setContent(label);
		for (int i = 0; i < 300; i++) {
			final Box outer = new Box();
			outer.setContent(box);
			box = outer;
		}
		this.window.content(box);
		final AtomicInteger runs = new AtomicInteger();
		label.every(Duration.ZERO, runs::incrementAndGet);
		final long start = System.nanoTime();
		frame(start + 1);
		frame(start + 2);
		assertEquals(0, runs.get(), "past 256 levels the widget is not displayed (and it is logged once)");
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
