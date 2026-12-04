package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.concurrent.atomic.AtomicReference;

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
		final Thread deliverer = new Thread(() -> UserInput.click(button), "deliverer");
		deliverer.start();
		deliverer.join();
		assertEquals(deliverer, ranOn.get());
	}
}
