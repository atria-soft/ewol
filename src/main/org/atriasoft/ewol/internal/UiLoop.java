/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.internal;

import java.time.Clock;
import java.lang.ref.WeakReference;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import org.atriasoft.esignal.Signal;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EventTime;
import org.atriasoft.ewol.event.Subscription;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The loop of the interface as ewol sees it: the UI thread, the tasks of {@link Ewol#runLater(Runnable)}, the timers
 * of {@link Ewol#every(Duration, Runnable)} and the frame listeners of ewol's own widgets (tooltips, toasts, the
 * repeat of a held button...). One frame ({@link #frame(Clock, long)}) runs, on the UI thread: the tasks posted
 * before it, in their order, then the frame listeners, then the timers that are due. The context of ewol calls it at
 * the start of each frame, before the layout and the drawing: what a task changes shows in that frame.
 *
 * <p>Internal to ewol: applications use {@code Ewol.runLater} and {@code Ewol.every}; a widget of ewol that needs
 * the time of each frame listens to {@link #FRAME}.</p>
 */
public final class UiLoop {
	private static final Logger LOGGER = LoggerFactory.getLogger(UiLoop.class);

	/**
	 * Each frame, on the UI thread, with the time since the previous one. For the widgets of ewol (keep the
	 * {@code Connection}: the signal holds its listeners weakly); an application uses {@code Ewol.every}.
	 */
	public static final Signal<EventTime> FRAME = new Signal<>();

	/**
	 * The longest time between two frames that the frame listeners are told: a frame that comes after a pause (a window
	 * dragged, a breakpoint, a suspended machine) tells them this, not the whole pause (a toast would be gone, an
	 * animation would jump). It absorbs a freeze, it does not slow a slow machine down: above 4 frames per second a frame
	 * tells its real time (at 100 ms, whatever counts in frame time ran 1.7 times too long at 6 frames per second).
	 */
	private static final Duration MAX_FRAME_DELTA = Duration.ofMillis(250);

	/**
	 * A timer: due at {@code due} (System.nanoTime), then every {@code period}. The timers of {@link Ewol#every} are
	 * held by {@link #TIMERS} (they live as long as the application); the timers of a widget are held by the widget
	 * alone, {@link #WIDGET_TIMERS} only knows them weakly, and they run only while {@code shown} says so.
	 */
	private static final class Timer implements Subscription {
		private final long period;
		private final Runnable action;
		/** Whether the timer may run now (the widget is shown), null for a timer of the application. */
		private final BooleanSupplier shown;
		/** UI thread only (and its creation). */
		private long due;
		private volatile boolean active = true;
		/** The errors of the action already logged, null for none (UI thread only). */
		private Set<String> told = null;
		/** How many times in a row the action threw (UI thread only). */
		private int errors = 0;

		Timer(final long period, final Runnable action, final BooleanSupplier shown, final long now) {
			this.period = period;
			this.action = action;
			this.shown = shown;
			this.due = now + period;
		}

		/** Whether an error of the action is not logged yet: the same one, thrown from the same line, is told once. */
		private boolean isNew(final Throwable error) {
			if (this.told == null) {
				this.told = new HashSet<>();
			}
			final StackTraceElement[] stack = error.getStackTrace();
			return this.told.size() < MAX_ERRORS_TOLD
					&& this.told.add(error.getClass().getName() + (stack.length > 0 ? " at " + stack[0] : ""));
		}

		/** How the timer was started, for the log. */
		private String kind() {
			return this.shown == null ? "an Ewol.every timer" : "a Widget.every timer";
		}

		@Override
		public void unsubscribe() {
			this.active = false;
			TIMERS.remove(this);
			WIDGET_TIMERS.removeIf(reference -> {
				final Timer timer = reference.get();
				return timer == null || timer == this;
			});
		}
	}

	/** The errors of a timer that are logged, each once: past them it is silent. */
	private static final int MAX_ERRORS_TOLD = 8;
	/**
	 * A timer whose action throws so many times in a row is stopped: one that ends itself after its work would never
	 * end, and do again at each frame what it does before it throws.
	 */
	private static final int MAX_ERRORS_IN_A_ROW = 10;

	private static final Object LOCK = new Object();
	/** The tasks posted since the last frame (guarded by LOCK). */
	private static List<Runnable> pending = new ArrayList<>();
	/** Added and removed from any thread, walked on the UI thread (a walk sees a copy). */
	private static final List<Timer> TIMERS = new CopyOnWriteArrayList<>();
	/**
	 * The timers of the widgets, held weakly: the widget keeps its timers, so a widget nobody holds any more is
	 * collected with them (an entry whose timer is gone is dropped at the next frame).
	 */
	private static final List<WeakReference<Timer>> WIDGET_TIMERS = new CopyOnWriteArrayList<>();
	/** The thread of the loop, null while no loop runs (before Ewol.run, in a test without loop). */
	private static volatile Thread uiThread = null;
	/**
	 * The loop ended ({@link #unbindUiThread()}) and none runs since: what is posted now would wait for ever, so it is
	 * dropped. False before the first loop (a task posted by {@code main} waits for it) and in a test without loop.
	 */
	private static volatile boolean stopped = false;
	private static final long WAKE_UP_TIME = System.nanoTime();
	private static final Clock WAKE_UP_CLOCK = Clock.systemUTC();
	/** The time of the previous frame (UI thread only), meaningful once {@link #hasPreviousFrame}. */
	private static long previousFrame = 0;
	/** A frame ran already (System.nanoTime may be negative: no sentinel value). */
	private static boolean hasPreviousFrame = false;

	private UiLoop() {}

	/**
	 * Run a task once on the UI thread, at the next frame ({@link Ewol#runLater(Runnable)}).
	 * @param task the task (not null)
	 * @throws IllegalArgumentException for a null task
	 */
	public static void post(final Runnable task) {
		if (task == null) {
			throw new IllegalArgumentException("Ewol.runLater(null): give the task to run on the UI thread");
		}
		synchronized (LOCK) {
			if (stopped) {
				LOGGER.debug("Ewol.runLater after the end of the loop: the task is dropped");
				return;
			}
			pending.add(task);
		}
	}

	/**
	 * Run an action on the UI thread every period ({@link Ewol#every(Duration, Runnable)}).
	 * @param period the period, zero for every frame
	 * @param action the action (not null)
	 * @return what stops it
	 * @throws IllegalArgumentException for a null or negative period, or a null action
	 */
	public static Subscription every(final Duration period, final Runnable action) {
		return start(period, action, null);
	}

	/**
	 * Run an action on the UI thread every period, for as long as a widget wants it ({@code Widget.every}): the loop
	 * holds the timer weakly, the widget holds it, and the action runs only while {@code shown} says true (the widget
	 * is in the window that is displayed): what the widget refreshes costs nothing while nobody sees it, and a widget
	 * nobody holds is collected with its timer.
	 * @param period the period, zero for every frame
	 * @param action the action (not null)
	 * @param shown whether the action may run now (not null)
	 * @return the timer: the caller keeps it (the loop does not), {@code unsubscribe()} stops it
	 * @throws IllegalArgumentException for a null or negative period, or a null action or condition
	 */
	public static Subscription everyWhileShown(final Duration period, final Runnable action,
			final BooleanSupplier shown) {
		if (shown == null) {
			throw new IllegalArgumentException("Widget.every(" + period + ", ...): no condition to run under");
		}
		return start(period, action, shown);
	}

	private static Subscription start(final Duration period, final Runnable action, final BooleanSupplier shown) {
		final long nanos = checkTimer(shown == null ? "Ewol.every" : "Widget.every", period, action);
		final Timer timer = new Timer(nanos, action, shown, System.nanoTime());
		if (stopped) {
			LOGGER.debug("A timer started after the end of the loop: it never runs");
			timer.active = false;
		} else if (shown == null) {
			TIMERS.add(timer);
		} else {
			WIDGET_TIMERS.add(new WeakReference<>(timer));
		}
		return timer;
	}

	private static long checkTimer(final String who, final Duration period, final Runnable action) {
		if (period == null || period.isNegative()) {
			throw new IllegalArgumentException(who + "(" + period
					+ ", ...): give a period of zero or more (Duration.ofSeconds(1); Duration.ZERO runs at every frame)");
		}
		if (action == null) {
			throw new IllegalArgumentException(who + "(" + period + ", null): give the action to run");
		}
		try {
			return period.toNanos();
		} catch (final ArithmeticException ex) {
			throw new IllegalArgumentException(who + "(" + period + ", ...): the period is too long (give fewer "
					+ "than 292 years)", ex);
		}
	}

	/**
	 * One frame, on the UI thread: the tasks posted before it (a task posted by a task waits for the next frame), the
	 * frame listeners, then the timers that are due. A task that throws is logged, the others run; a timer whose
	 * action throws goes on, and the error is logged once with its stack trace (not once per frame), until it has thrown
	 * {@value #MAX_ERRORS_IN_A_ROW} times in a row: it is then stopped.
	 * @param clock the clock of the frame
	 * @param now the time of the frame ({@link System#nanoTime()})
	 */
	public static void frame(final Clock clock, final long now) {
		final List<Runnable> tasks;
		synchronized (LOCK) {
			if (pending.isEmpty()) {
				tasks = List.of();
			} else {
				tasks = pending;
				pending = new ArrayList<>();
			}
		}
		for (final Runnable task : tasks) {
			try {
				task.run();
			} catch (final Throwable ex) {
				rethrowIfFatal(ex);
				LOGGER.error("A task of Ewol.runLater threw; the next tasks run", ex);
			}
		}
		// no time passed before the first frame (the time since the class was loaded is a load, not a frame), and a
		// frame after a long pause tells at most MAX_FRAME_DELTA
		final long previous = hasPreviousFrame ? previousFrame : now;
		previousFrame = now;
		hasPreviousFrame = true;
		if (FRAME.size() > 0) {
			Duration delta = Duration.ofNanos(Math.max(0, now - previous));
			if (delta.compareTo(MAX_FRAME_DELTA) > 0) {
				delta = MAX_FRAME_DELTA;
			}
			FRAME.emit(new EventTime(clock, WAKE_UP_CLOCK, now, WAKE_UP_TIME, delta, delta));
		}
		for (final Timer timer : TIMERS) {
			runIfDue(timer, now);
		}
		if (!WIDGET_TIMERS.isEmpty()) {
			// the timers of the widgets nobody holds any more are gone
			WIDGET_TIMERS.removeIf(reference -> reference.get() == null);
			for (final WeakReference<Timer> reference : WIDGET_TIMERS) {
				final Timer timer = reference.get();
				if (timer != null) {
					runIfDue(timer, now);
				}
			}
		}
	}

	private static void runIfDue(final Timer timer, final long now) {
		if (!timer.active || now - timer.due < 0) {
			return;
		}
		// a widget out of the window waits: it runs once at the first frame after it is shown again
		if (timer.shown != null) {
			final boolean shown;
			try {
				shown = timer.shown.getAsBoolean();
			} catch (final Throwable ex) {
				rethrowIfFatal(ex);
				if (timer.isNew(ex)) {
					LOGGER.error("The test \"is the widget displayed\" of a Widget.every timer threw: its action waits "
							+ "(logged once)", ex);
				}
				return;
			}
			if (!shown) {
				return;
			}
		}
		try {
			// a late frame runs the action once; the next run is a period after the one that was due
			timer.due += timer.period;
			if (timer.due - now <= 0 && timer.period > 0) {
				timer.due = now + timer.period;
			}
			timer.action.run();
			timer.errors = 0;
		} catch (final Throwable ex) {
			rethrowIfFatal(ex);
			timer.errors++;
			if (!timer.active) {
				LOGGER.error("The action of {} threw after it stopped its timer", timer.kind(), ex);
			} else if (timer.errors >= MAX_ERRORS_IN_A_ROW) {
				timer.unsubscribe();
				LOGGER.error("The action of {} threw {} times in a row: the timer is stopped", timer.kind(), timer.errors, ex);
			} else if (timer.isNew(ex)) {
				// one bad turn (a value not there yet) must not end for good what refreshes a screen
				LOGGER.error("The action of {} threw: the timer goes on (logged once), and stops after {} times in a row",
						timer.kind(), MAX_ERRORS_IN_A_ROW, ex);
			}
		}
	}

	/** An error of the machine (out of memory, stack overflow) is not for the loop to swallow; an assertion is. */
	private static void rethrowIfFatal(final Throwable error) {
		if (error instanceof final VirtualMachineError fatal) {
			throw fatal;
		}
	}

	/**
	 * Whether the caller runs on the UI thread (true too before the loop starts: the widgets are built).
	 * @return false on another thread than the one of the loop
	 */
	public static boolean isUiThread() {
		final Thread ui = uiThread;
		return ui == null || ui == Thread.currentThread();
	}

	/**
	 * The loop of the interface starts on this thread (the context calls it from {@code onCreate}, the first call of
	 * the loop): from now on, in debug, a widget built or changed on another thread throws.
	 * @param thread the thread of the loop, null when the loop ends (no check any more)
	 */
	public static void bindUiThread(final Thread thread) {
		stopped = false;
		uiThread = thread;
	}

	/**
	 * The loop ended: no UI thread any more, and the tasks and timers left are dropped (they would run in the next
	 * loop, for an interface that is gone), and so is what is posted from now on, until a loop binds again: a thread
	 * that loads something and hands it over with {@code Ewol.runLater} after the end piles nothing up.
	 */
	public static void unbindUiThread() {
		uiThread = null;
		synchronized (LOCK) {
			stopped = true;
			pending = new ArrayList<>();
		}
		TIMERS.clear();
		WIDGET_TIMERS.clear();
		hasPreviousFrame = false;
	}

	/**
	 * @return the thread of the loop, null while no loop runs
	 */
	public static Thread getUiThread() {
		return uiThread;
	}

	/**
	 * In debug, check that a widget is used on the UI thread: building one, or changing one (a setter, a child added
	 * or removed: whatever asks for a redraw or a layout), from another thread throws. Nothing is checked in
	 * production, nor while no loop runs (before {@code Ewol.run}, a unit test without loop).
	 * @param widget the widget used
	 * @param what what was done to it ("built", "changed")
	 * @throws IllegalStateException on another thread, in debug
	 */
	public static void checkThread(final Object widget, final String what) {
		if (!Ewol.isDebug()) {
			return;
		}
		final Thread ui = uiThread;
		if (ui == null) {
			return;
		}
		final Thread current = Thread.currentThread();
		if (current != ui) {
			throw new IllegalStateException("A " + widget.getClass().getSimpleName() + " was " + what
					+ " on the thread '" + current.getName() + "': widgets live on the UI thread ('" + ui.getName()
					+ "'); hand the call over with Ewol.runLater(() -> ...), and do the slow work (loading, computing) "
					+ "before it, on your thread");
		}
	}
}
