package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.concurrent.atomic.AtomicReference;

import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.widget.Button;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.UserInput;

/** A listener runs at once, on the thread that delivers the input: no queue, no other thread. */
class EventThreadTest {
	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void aListenerHasRunOnTheThreadOfTheInputBeforeTheClickReturns() {
		final AtomicReference<Thread> ranOn = new AtomicReference<>();
		final Button button = Button.create("b", () -> ranOn.set(Thread.currentThread()));
		UserInput.click(button);
		assertNotNull(ranOn.get(), "the listener has run when the click returns");
		assertSame(Thread.currentThread(), ranOn.get());
	}

	@Test
	void anotherThreadThatDeliversTheInputRunsTheListener() throws InterruptedException {
		final AtomicReference<Thread> ranOn = new AtomicReference<>();
		final Button button = Button.create("b", () -> ranOn.set(Thread.currentThread()));
		// the thread that delivers the input is the thread of the loop (gale's): it is the UI thread while it does
		final Thread tester = Thread.currentThread();
		final Thread deliverer = new Thread(() -> {
			UiLoop.bindUiThread(Thread.currentThread());
			UserInput.click(button);
		}, "deliverer");
		try {
			deliverer.start();
			deliverer.join();
		} finally {
			// HeadlessUi.start() made the thread of the test the UI thread: back to it
			UiLoop.bindUiThread(tester);
		}
		assertEquals(deliverer, ranOn.get());
	}
}
