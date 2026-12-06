package org.atriasoft.ewol.widget;

import java.time.Duration;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.gale.context.Cursor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A time that runs: a countdown from a duration, or a stopwatch. It shows the time ({@link TimerFormat}) and, if asked,
 * a Start/Pause button and a Reset button.
 * <pre>{@code
 * Timer.countdown(Duration.ofMinutes(5)).buttons(true).onEnd(() -> alarm.ring());
 * Timer.stopwatch().format(TimerFormat.TENTHS).buttons(true);
 * }</pre>
 *
 * <p>{@link #start()}, {@link #pause()}, {@link #resume()} and {@link #reset()} are the code's (or the buttons'):
 * they emit nothing. What time does emits: {@link #END} ({@link #onEnd}) once when a countdown reaches zero, and
 * {@link #TICK} ({@link #onTick}) at each step of the timer while it runs, with the time that is shown (the time left of
 * a countdown, the time passed of a stopwatch).</p>
 *
 * <p>The time is read from a clock of nanoseconds ({@link #clock(LongSupplier)}, {@code System.nanoTime} by default), so
 * it is exact whatever the rate of the frames, and a test gives a fake clock and calls {@link #tick()} without any
 * sleep. While it runs the timer is driven by the loop of the interface ({@link Widget#every}): only while it is shown
 * (a hidden timer keeps its time, and ends at the first frame after it is shown again). A countdown shows the time
 * left rounded up (00:00 only once it has ended), a stopwatch the time passed rounded down.</p>
 *
 * <p>A listener that throws is logged and does not stop the timer (the other event is still emitted, the timer goes on).
 * The time label keeps the width of the widest time of the timer (every digit counted as an 8) and the toggle button
 * the width of its widest text (Start, Pause, Resume), so the changing digits and texts do not move what is next to
 * them. {@link #setDuration} on an ended countdown brings it back to idle, silently.</p>
 *
 * <p>Theme: the style {@code Timer} gives the {@code gap} between the time and the buttons; the time is a label of the
 * style {@code Timer.time} ({@code font-size}, {@code text-color}), {@code Timer.ended} once a countdown has ended.
 * The texts of the buttons are the keys {@code ewol.timer.*}.</p>
 */
public final class Timer extends CompoundWidget {
	/** A countdown reached zero (once, never a setter). */
	public static final WidgetEvent<Void> END = WidgetEvent.of(Timer.class, "END");
	/** A step of the timer while it runs: the time shown. */
	public static final WidgetEvent<Duration> TICK = WidgetEvent.of(Timer.class, "TICK");

	private static final Logger LOGGER = LoggerFactory.getLogger(Timer.class);
	private static final float DEFAULT_GAP = 8.0f;
	private static final String STYLE_TIME = "Timer.time";
	private static final String STYLE_ENDED = "Timer.ended";

	private final boolean countdown;
	private Duration duration;
	private TimerFormat format = TimerFormat.MINUTES_SECONDS;
	private LongSupplier clock = System::nanoTime;
	private TimerState state = TimerState.IDLE;
	/** The time passed before the last start, in nanoseconds. */
	private long accumulated = 0L;
	/** The clock when it last started running. */
	private long startedAt = 0L;
	private Subscription timer;
	private String shownText = "";

	private final LinearLayout layout;
	private final Label time;
	private final Button toggle;
	private final Button reset;

	private Timer(final boolean countdown, final Duration duration) {
		this.countdown = countdown;
		this.duration = duration;
		this.layout = new LinearLayout(DisplayMode.HORIZONTAL);
		this.layout.setAlign(Alignment.CENTER);
		setPart(this.layout);
		setFocusable(false);
		setTabStop(false);
		this.time = new Label("");
		this.time.setStyleName(STYLE_TIME);
		this.layout.add(this.time);
		this.toggle = Button.create("_T{ewol.timer.start}", this::toggleByUser);
		this.toggle.setVisible(false);
		this.layout.add(this.toggle);
		this.reset = Button.create("_T{ewol.timer.reset}", this::reset);
		this.reset.setVisible(false);
		this.layout.add(this.reset);
		applyGap();
		refresh();
	}

	/**
	 * A countdown.
	 * @param duration the time to count down from (not negative)
	 * @return a new timer, idle, showing the whole duration
	 * @throws IllegalArgumentException for a null or negative duration
	 */
	public static Timer countdown(final Duration duration) {
		if (duration == null || duration.isNegative()) {
			throw new IllegalArgumentException("Timer.countdown: the duration must not be null or negative");
		}
		return new Timer(true, duration);
	}

	/**
	 * A stopwatch.
	 * @return a new timer, idle, showing zero
	 */
	public static Timer stopwatch() {
		return new Timer(false, Duration.ZERO);
	}

	// ========================================================================
	// The time
	// ========================================================================

	/** @return whether this is a countdown (else a stopwatch) */
	public boolean isCountdown() {
		return this.countdown;
	}

	/** @return where the timer is */
	public TimerState getState() {
		return this.state;
	}

	/** @return whether time passes: started, not paused, not ended */
	public boolean isRunning() {
		return this.state == TimerState.RUNNING;
	}

	/** @return the duration of a countdown (zero for a stopwatch) */
	public Duration getDuration() {
		return this.duration;
	}

	/** @return the format of the time */
	public TimerFormat getFormat() {
		return this.format;
	}

	/** @return the text of the time, as it is shown */
	public String getText() {
		return this.shownText;
	}

	private long elapsedNanos() {
		long elapsed = this.accumulated;
		if (this.state == TimerState.RUNNING) {
			elapsed += this.clock.getAsLong() - this.startedAt;
		}
		if (this.countdown) {
			elapsed = Math.min(elapsed, this.duration.toNanos());
		}
		return Math.max(0L, elapsed);
	}

	/** @return the time passed since the start, without the pauses (a countdown stops at its duration) */
	public Duration getElapsed() {
		return Duration.ofNanos(elapsedNanos());
	}

	/** @return the time left of a countdown, zero once it ended; the time passed of a stopwatch has no left: zero */
	public Duration getRemaining() {
		return this.countdown ? Duration.ofNanos(this.duration.toNanos() - elapsedNanos()) : Duration.ZERO;
	}

	/** The time the timer shows: what is left of a countdown, what has passed of a stopwatch, rounded as it reads best. */
	private Duration shownTime() {
		final long unit = this.format.unitMillis() * 1_000_000L;
		final long raw = this.countdown ? this.duration.toNanos() - elapsedNanos() : elapsedNanos();
		// a countdown shows the second it is in the course of (00:00 only at the end); a stopwatch the one it finished
		final long rounded = this.countdown ? (raw + unit - 1L) / unit * unit : raw / unit * unit;
		return Duration.ofNanos(rounded);
	}

	// ========================================================================
	// Commands (the code's: no event)
	// ========================================================================

	/**
	 * Start from the beginning (the whole duration of a countdown, zero of a stopwatch); a paused timer goes on, a running
	 * one is left alone.
	 */
	public void start() {
		if (this.state == TimerState.RUNNING) {
			return;
		}
		if (this.state == TimerState.ENDED) {
			this.accumulated = 0L;
		}
		this.startedAt = this.clock.getAsLong();
		this.state = TimerState.RUNNING;
		startLoop();
		refresh();
	}

	/** Stop the time, keeping what has passed. Nothing when the timer does not run. */
	public void pause() {
		if (this.state != TimerState.RUNNING) {
			return;
		}
		this.accumulated = elapsedNanos();
		this.state = TimerState.PAUSED;
		stopLoop();
		refresh();
	}

	/** Go on after a {@link #pause()}. Nothing when the timer is not paused. */
	public void resume() {
		if (this.state == TimerState.PAUSED) {
			start();
		}
	}

	/** Back to the beginning, stopped: the whole duration (a countdown) or zero (a stopwatch). */
	public void reset() {
		stopLoop();
		this.accumulated = 0L;
		this.state = TimerState.IDLE;
		refresh();
	}

	private void toggleByUser() {
		if (this.state == TimerState.RUNNING) {
			pause();
		} else {
			start();
		}
	}

	/**
	 * One step of the timer: read the clock, show the time, emit {@link #TICK}, and {@link #END} when a countdown has
	 * reached zero. The loop of the interface calls it while the timer runs; a test calls it after moving its clock.
	 * Nothing happens when the timer does not run. A listener that throws is logged and does not stop the timer: the
	 * other listeners and the following steps still run.
	 */
	public void tick() {
		if (this.state != TimerState.RUNNING) {
			return;
		}
		final boolean over = this.countdown && elapsedNanos() >= this.duration.toNanos();
		if (over) {
			this.accumulated = this.duration.toNanos();
			this.state = TimerState.ENDED;
			stopLoop();
		}
		refresh();
		// a listener that throws is logged and does not stop the timer (the loop would drop it, and the timer would stay
		// RUNNING with no loop): the other listener, and the next steps, still run
		try {
			emit(TICK, shownTime());
		} catch (final Throwable ex) {
			LOGGER.error("Timer: a listener of TICK threw", ex);
		}
		if (over) {
			try {
				emit(END);
			} catch (final Throwable ex) {
				LOGGER.error("Timer: a listener of END threw", ex);
			}
		}
	}

	// ========================================================================
	// Settings (no event)
	// ========================================================================

	/**
	 * The format of the time.
	 * @param format the format (null for minutes and seconds)
	 */
	public void setFormat(final TimerFormat format) {
		this.format = format == null ? TimerFormat.MINUTES_SECONDS : format;
		if (this.state == TimerState.RUNNING) {
			// the loop's period follows the unit of the format
			stopLoop();
			startLoop();
		}
		refresh();
	}

	/**
	 * The duration of a countdown; what has passed is kept (a duration under it ends the countdown at the next step). A
	 * countdown that has ended goes back to idle with nothing passed, showing the new duration (silently: no event).
	 * @param duration the duration (not negative)
	 * @throws IllegalArgumentException for a stopwatch, or a null or negative duration
	 */
	public void setDuration(final Duration duration) {
		if (!this.countdown) {
			throw new IllegalArgumentException("Timer.setDuration: a stopwatch has no duration");
		}
		if (duration == null || duration.isNegative()) {
			throw new IllegalArgumentException("Timer.setDuration: the duration must not be null or negative");
		}
		this.duration = duration;
		if (this.state == TimerState.ENDED) {
			this.accumulated = 0L;
			this.state = TimerState.IDLE;
		}
		refresh();
	}

	/**
	 * The clock the time is read from, in nanoseconds ({@code System::nanoTime} by default). Set it before the start.
	 * @param nanos the clock (null for the default)
	 */
	public void setClock(final LongSupplier nanos) {
		this.clock = nanos == null ? System::nanoTime : nanos;
	}

	/**
	 * Show or hide the Start/Pause and the Reset buttons.
	 * @param shown true to show them
	 */
	public void setButtons(final boolean shown) {
		this.toggle.setVisible(shown);
		this.reset.setVisible(shown);
		requestLayout();
	}

	/** @return whether the buttons are shown */
	public boolean isButtons() {
		return this.toggle.isVisible();
	}

	/** Fluent form of {@link #setFormat(TimerFormat)}. */
	public Timer format(final TimerFormat format) {
		setFormat(format);
		return this;
	}

	/** Fluent form of {@link #setDuration(Duration)}. */
	public Timer duration(final Duration duration) {
		setDuration(duration);
		return this;
	}

	/** Fluent form of {@link #setClock(LongSupplier)}. */
	public Timer clock(final LongSupplier nanos) {
		setClock(nanos);
		return this;
	}

	/** Fluent form of {@link #setButtons(boolean)}. */
	public Timer buttons(final boolean shown) {
		setButtons(shown);
		return this;
	}

	/**
	 * Add a listener of {@link #END}, called once when a countdown reaches zero. It lives as long as the widget.
	 * @param listener the listener (not null)
	 * @return this timer for chaining
	 */
	public Timer onEnd(final Runnable listener) {
		subscribe(END, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #TICK}, called at each step of the timer while it runs, with the time shown. It lives as
	 * long as the widget.
	 * @param listener the listener (not null)
	 * @return this timer for chaining
	 */
	public Timer onTick(final Consumer<Duration> listener) {
		subscribe(TICK, listener);
		return this;
	}

	// ========================================================================
	// The loop and the display
	// ========================================================================

	private void startLoop() {
		if (this.timer == null && !isDisposed()) {
			// every frame for the tenths, ten times a second for the seconds
			final Duration period = this.format == TimerFormat.TENTHS ? Duration.ZERO : Duration.ofMillis(100);
			this.timer = every(period, this::tick);
		}
	}

	private void stopLoop() {
		final Subscription running = this.timer;
		this.timer = null;
		if (running != null) {
			running.unsubscribe();
		}
	}

	@Override
	protected void onDispose() {
		stopLoop();
		super.onDispose();
	}

	private void applyGap() {
		this.layout.setGap(getStyle().number("gap", StyleState.NORMAL, DEFAULT_GAP));
	}

	@Override
	protected void measure() {
		applyGap();
		// the button keeps the width of its widest text, in the current language: it does not move what is next to it
		if (this.toggle.getContent() instanceof final Label label) {
			label.setReservedTexts(ETranslate.get("_T{ewol.timer.start}"), ETranslate.get("_T{ewol.timer.pause}"),
					ETranslate.get("_T{ewol.timer.resume}"));
		}
		super.measure();
	}

	/**
	 * The text the time label keeps room for: every digit is an 8 (a wide one), as many as the longest time of the timer
	 * (the format, the duration of a countdown, the time shown): the digits changing do not move the buttons.
	 */
	private String widestTime(final String shown) {
		String longest = this.format.format(Duration.ZERO);
		if (this.countdown) {
			final String full = this.format.format(this.duration);
			longest = full.length() > longest.length() ? full : longest;
		}
		longest = shown.length() > longest.length() ? shown : longest;
		return longest.replaceAll("[0-9]", "8");
	}

	/** The text of the time and of the Start/Pause button, the style of the time. */
	private void refresh() {
		final String text = this.format.format(shownTime());
		if (!text.equals(this.shownText)) {
			this.shownText = text;
			this.time.setText(text);
		}
		if (this.time.setReservedTexts(widestTime(text))) {
			requestLayout();
		}
		this.time.setStyleName(this.state == TimerState.ENDED ? STYLE_ENDED : STYLE_TIME);
		final String key = switch (this.state) {
			case RUNNING -> "_T{ewol.timer.pause}";
			case PAUSED -> "_T{ewol.timer.resume}";
			default -> "_T{ewol.timer.start}";
		};
		this.toggle.setText(key);
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Timer onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Timer onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Timer id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Timer tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Timer tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Timer shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Timer visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Timer grow() {
		super.grow();
		return this;
	}

	@Override
	public Timer grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Timer stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Timer stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Timer align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Timer minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Timer minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Timer minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Timer maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Timer maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Timer maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Timer width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Timer height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Timer widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Timer heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Timer clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Timer clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Timer focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Timer tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Timer style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Timer disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Timer cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
