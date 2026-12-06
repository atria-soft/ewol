package org.atriasoft.ewol.widget;

import java.time.Duration;

import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.gale.context.Cursor;

/**
 * A busy indicator: an arc that turns on a faint ring, for a wait whose end nobody knows (a connection, a load).
 * Optionally with a text beside it.
 * <pre>{@code
 * Row.of(Spinner.create("Loading…"), cancelButton).gap(8);
 * }</pre>
 *
 * <p>It says busy, not how far: a {@link ProgressBar} or a {@link ProgressCircle} says how far a known job has gone
 * (the application sets the value); both also have an indeterminate mode, a stripe or an arc that turns, when a spinner
 * is too small a sign. {@link ProgressCircle} is the sized, ring-shaped cousin of this widget and uses the same keys of
 * the theme for the arc.</p>
 *
 * <p>It turns only while it is shown: the timer ({@link Widget#every}) runs only while the spinner is in the displayed
 * window, so a hidden, disposed or detached spinner, or one in a window that is closed, costs nothing. With the
 * animations off ({@link ThemeManager#setAnimations(boolean)}, the reduced motion of a player) there is no timer at
 * all: the ring stays with a still arc on it, readable as a busy sign. It never takes the focus. The text is a plain
 * text or a {@code _T{key}}; an empty text leaves the ring alone.</p>
 *
 * <p>Theme ({@code Spinner} style): {@code size}, {@code stroke-width}, {@code arc-length} (degrees), {@code period}
 * (the time of a turn, in milliseconds), {@code arc-color}, {@code track-color} and the {@code gap} before the text.</p>
 */
public final class Spinner extends CompoundWidget {
	/** The gap when the theme has no {@code Spinner} style. */
	private static final float DEFAULT_GAP = 8.0f;
	/** The time of a turn when the theme gives none, in milliseconds. */
	private static final float DEFAULT_PERIOD = 900.0f;
	/** Where the still arc starts, in degrees: it ends at the top of the ring. */
	private static final float STILL_ANGLE_END = 90.0f;

	private final LinearLayout layout;
	private final SpinnerMark mark;
	private final Label label;
	/** The timer of the turn, null while there is none (the animations are off). */
	private Subscription timer;

	/** A spinner without text. */
	public Spinner() {
		this("");
	}

	/**
	 * A spinner with its text.
	 * @param text the text beside the ring: a plain text or a {@code _T{key}}
	 */
	public Spinner(final String text) {
		final LinearLayout subs = new LinearLayout(DisplayMode.HORIZONTAL);
		this.layout = subs;
		subs.setAlign(Alignment.CENTER);
		setPart(subs);
		setFocusable(false);
		setTabStop(false);

		this.mark = new SpinnerMark(this);
		this.mark.setAlign(Alignment.CENTER);
		subs.add(this.mark);

		this.label = new Label(text == null ? "" : text);
		this.label.setVisible(text != null && !text.isEmpty());
		this.label.setAlign(Alignment.LEFT);
		subs.add(this.label);
		this.mark.setAngle(stillAngle());
		applyGap();
		// the animations switched on (or off) later: a layout starts (or stops) the timer, see measure()
		ThemeManager.onAnimationsChange(this, (spinner, on) -> spinner.requestLayout());
	}

	@Override
	protected void onDispose() {
		stopTimer();
		super.onDispose();
	}

	/** The still arc: it ends at the top of the ring, whatever its length. */
	private float stillAngle() {
		return STILL_ANGLE_END - SpinnerMark.arcLength(getStyle());
	}

	private void applyGap() {
		this.layout.setGap(getStyle().number("gap", StyleState.NORMAL, DEFAULT_GAP));
	}

	@Override
	protected void measure() {
		// After a theme switch the window is laid out again: the new gap, and the timer the animations ask for
		applyGap();
		syncTimer();
		super.measure();
	}

	/** Start the timer when the animations are on and none runs; stop it when they are off. */
	private void syncTimer() {
		final boolean wanted = ThemeManager.isAnimations() && !isDisposed();
		if (wanted && this.timer == null) {
			this.timer = every(Duration.ZERO, this::tick);
		} else if (!wanted) {
			stopTimer();
			this.mark.setAngle(stillAngle());
		}
	}

	private void stopTimer() {
		final Subscription running = this.timer;
		this.timer = null;
		if (running != null) {
			running.unsubscribe();
		}
	}

	/** One frame of the turn: the arc goes to where the clock of the animations says it is. */
	private void tick() {
		try {
			if (!ThemeManager.isAnimations()) {
				stopTimer();
				this.mark.setAngle(stillAngle());
				return;
			}
			final float period = Math.max(1.0f, getStyle().number("period", StyleState.NORMAL, DEFAULT_PERIOD));
			final double elapsed = ThemeManager.animationTime() / 1_000_000.0;
			final double phase = (elapsed % period) / period;
			// clockwise on the screen: the angles of the drawing grow counter-clockwise
			this.mark.setAngle((float) (STILL_ANGLE_END - 360.0 * phase));
		} catch (final Throwable ex) {
			// the loop stops the timer of an action that throws: forget it, the next layout starts a new one
			this.timer = null;
			requestLayout();
			throw ex;
		}
	}

	/** @return whether the spinner has a timer: it turns while it is shown, and never when the animations are off */
	public boolean isTurning() {
		return this.timer != null;
	}

	/** @return where the arc starts at the last frame, in degrees (a still value while the animations are off) */
	public float getAngle() {
		return this.mark.getAngle();
	}

	/** @return the text beside the ring, as given (a {@code _T{key}} stays one) */
	public String getText() {
		return this.label.getText();
	}

	/**
	 * Set the text beside the ring.
	 * @param text a plain text or a {@code _T{key}}; empty for none
	 */
	public void setText(final String text) {
		final String value = text == null ? "" : text;
		this.label.setText(value);
		this.label.setVisible(!value.isEmpty());
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a spinner with its text.
	 * @param text the text beside the ring: a plain text or a {@code _T{key}}
	 * @return a new Spinner
	 */
	public static Spinner create(final String text) {
		return new Spinner(text);
	}

	/**
	 * Create a spinner without text.
	 * @return a new Spinner
	 */
	public static Spinner create() {
		return new Spinner();
	}

	/**
	 * Fluent {@link #setText(String)}.
	 * @param text a plain text or a {@code _T{key}}
	 * @return this spinner
	 */
	public Spinner text(final String text) {
		setText(text);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Spinner onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Spinner onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Spinner id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Spinner tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Spinner tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Spinner shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Spinner visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Spinner grow() {
		super.grow();
		return this;
	}

	@Override
	public Spinner grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Spinner stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Spinner stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Spinner align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Spinner minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Spinner minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Spinner minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Spinner maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Spinner maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Spinner maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Spinner width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Spinner height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Spinner widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Spinner heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Spinner clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Spinner clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Spinner focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Spinner tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Spinner style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Spinner disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Spinner cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
