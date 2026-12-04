package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Widget;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The events of the widgets: a listener given to an {@code onX(...)} lives as long as its widget with nothing to keep,
 * {@code subscribe(...)} returns the {@link Subscription} that removes it, a destroyed widget lets its listeners go, and
 * every misuse throws with a message that names the fix. A global event ({@code ThemeManager.onChange}) holds its owner
 * weakly.
 */
class WidgetEventTest {

	/** A widget of the test: one event with a value, one without, emitted on demand (as its input handling would). */
	static final class Dial extends Widget {
		static final WidgetEvent<Integer> CHANGE = WidgetEvent.of(Dial.class, "CHANGE");
		static final WidgetEvent<Void> CLICK = WidgetEvent.of(Dial.class, "CLICK");

		Dial onChange(final Consumer<Integer> listener) {
			subscribe(CHANGE, listener);
			return this;
		}

		Dial onClick(final Runnable listener) {
			subscribe(CLICK, listener);
			return this;
		}

		void turn(final int value) {
			emit(CHANGE, value);
		}

		void click() {
			emit(CLICK);
		}
	}

	/** Another widget class, whose event a Dial does not emit. */
	static final class Other extends Widget {
		static final WidgetEvent<Void> CLICK = WidgetEvent.of(Other.class, "CLICK");
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@AfterEach
	void lightTheme() {
		ThemeManager.set(Theme.LIGHT);
	}

	private static void collectGarbageUntilCleared(final WeakReference<?> reference) {
		for (int iii = 0; iii < 50 && reference.get() != null; iii++) {
			System.gc();
			final List<byte[]> pressure = new ArrayList<>();
			for (int jjj = 0; jjj < 64; jjj++) {
				pressure.add(new byte[64 * 1024]);
			}
			assertEquals(64, pressure.size());
		}
	}

	@Test
	void aListenerLivesAsLongAsItsWidgetWithNothingKept() {
		final List<Integer> seen = new ArrayList<>();
		final Dial dial = new Dial().onChange(seen::add);
		collectGarbageUntilCleared(new WeakReference<>(new Object()));
		dial.turn(3);
		dial.turn(4);
		assertEquals(List.of(3, 4), seen, "no Connection to keep: the widget holds its listeners");
	}

	@Test
	void theListenersRunInTheOrderTheyWereAdded() {
		final List<String> seen = new ArrayList<>();
		final Dial dial = new Dial().onClick(() -> seen.add("first")).onClick(() -> seen.add("second"));
		dial.click();
		assertEquals(List.of("first", "second"), seen, "each onX adds a listener, none replaces another");
	}

	@Test
	void aSubscriptionRemovesItsListenerOnly() {
		final List<Integer> seen = new ArrayList<>();
		final Dial dial = new Dial().onChange(value -> seen.add(value * 10));
		final Subscription subscription = dial.subscribe(Dial.CHANGE, seen::add);
		dial.turn(1);
		subscription.unsubscribe();
		subscription.unsubscribe();
		dial.turn(2);
		assertEquals(List.of(10, 1, 20), seen);
	}

	@Test
	void aListenerRemovedDuringAnEmissionIsNotCalledByIt() {
		final List<String> seen = new ArrayList<>();
		final Dial dial = new Dial();
		final Subscription[] second = new Subscription[1];
		dial.subscribe(Dial.CLICK, () -> {
			seen.add("first");
			second[0].unsubscribe();
		});
		second[0] = dial.subscribe(Dial.CLICK, () -> seen.add("second"));
		dial.click();
		dial.click();
		assertEquals(List.of("first", "first"), seen);
	}

	/** A dial whose listener captures it, referenced weakly only once this frame is gone. */
	private static WeakReference<Dial> dialListeningToItself() {
		final Dial dial = new Dial();
		dial.onClick(() -> dial.turn(1));
		return new WeakReference<>(dial);
	}

	@Test
	void aWidgetIsNotKeptAliveByAListenerThatCapturesIt() {
		final WeakReference<Dial> reference = dialListeningToItself();
		collectGarbageUntilCleared(reference);
		assertNull(reference.get(), "a listener that captures its widget makes a cycle inside the widget only");
	}

	/** Give the dial a listener that holds an object, referenced weakly only once this frame is gone. */
	private static WeakReference<Object> listenWithPayload(final Dial dial) {
		final Object payload = new Object();
		dial.onClick(() -> payload.hashCode());
		return new WeakReference<>(payload);
	}

	@Test
	void aDestroyedWidgetLetsItsListenersGoAndRefusesNewOnes() {
		final Dial dial = new Dial();
		final WeakReference<Object> reference = listenWithPayload(dial);
		dial.dispose();
		collectGarbageUntilCleared(reference);
		assertNull(reference.get(), "a destroyed widget holds no listener");
		final IllegalStateException error = assertThrows(IllegalStateException.class, () -> dial.onClick(() -> {}));
		assertTrue(error.getMessage().contains("Dial is destroyed"), error.getMessage());
		assertTrue(error.getMessage().contains("build a new widget"), error.getMessage());
	}

	@Test
	void anEventOfAnotherWidgetClassIsRefused() {
		final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
				() -> new Dial().subscribe(Other.CLICK, () -> {}));
		assertTrue(error.getMessage().contains("Other.CLICK is an event of Other, not of Dial"), error.getMessage());
	}

	@Test
	void aNullListenerIsRefused() {
		final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
				() -> new Dial().onClick(null));
		assertTrue(error.getMessage().contains("the listener of Dial.CLICK is null"), error.getMessage());
		assertThrows(IllegalArgumentException.class, () -> new Dial().subscribe((WidgetEvent<Void>) null, () -> {}));
	}

	@Test
	void aThemeListenerLivesAsLongAsItsOwner() {
		final List<String> seen = new ArrayList<>();
		Object owner = new Object();
		ThemeManager.onChange(owner, (final Object self, final Theme theme) -> seen.add(theme.getName()));
		ThemeManager.set(Theme.DARK);
		assertEquals(List.of("dark"), seen, "alive while its owner is, with no subscription kept");
		final WeakReference<Object> reference = new WeakReference<>(owner);
		owner = null;
		collectGarbageUntilCleared(reference);
		assertNull(reference.get(), "the owner is held weakly");
		ThemeManager.set(Theme.LIGHT);
		assertEquals(List.of("dark"), seen, "gone with its owner");
	}

	@Test
	void aThemeSubscriptionStopsTheListenerBeforeItsOwnerGoes() {
		final List<String> seen = new ArrayList<>();
		final Subscription subscription = ThemeManager.onChange(seen,
				(final List<String> names, final Theme theme) -> names.add(theme.getName()));
		ThemeManager.set(Theme.DARK);
		subscription.unsubscribe();
		ThemeManager.set(Theme.LIGHT);
		assertEquals(List.of("dark"), seen);
		final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
				() -> ThemeManager.onChange(null, (final Object self, final Theme theme) -> {}));
		assertTrue(error.getMessage().contains("the owner is null"), error.getMessage());
	}
}
