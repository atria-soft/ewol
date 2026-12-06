package org.atriasoft.ewol.widget;

import java.time.Duration;
import java.util.function.DoubleFunction;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.FontFamily;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.gale.context.Cursor;

/**
 * A progress in a ring: an arc that grows clockwise from the top as the value goes from the min to the max, with the
 * value in the middle if asked; or, indeterminate, an arc that turns while the animations are on and a still arc
 * ending at the top when they are off. The application sets the value (it has no event).
 * <pre>{@code
 * final ProgressCircle ring = ProgressCircle.create().size(ProgressSize.LARGE).showValue(true);
 * ring.setProgress(0.4f);
 * final ProgressCircle wait = ProgressCircle.create().indeterminate(true);
 * }</pre>
 *
 * <p>It is the sized, determinate cousin of {@link Spinner}: the ring, the arc and the turn use the same keys of the
 * theme ({@code arc-color}, {@code track-color}, {@code stroke-width}, {@code arc-length}, {@code period}), under the
 * {@code ProgressCircle} style, with the sizes {@code ProgressCircle.small} and {@code ProgressCircle.large}
 * ({@link ProgressSize}). A spinner has a text beside it and no value; use a circle for a job whose progress is known
 * or to size the busy sign. The timer runs only while the circle is shown and indeterminate, and never when the
 * animations are off.</p>
 *
 * <p>Theme ({@code ProgressCircle} style): {@code size}, {@code stroke-width}, {@code arc-length} (degrees),
 * {@code period} (ms), {@code arc-color}, {@code track-color}, {@code font-size} (10), {@code label-color}. The size is
 * kept apart from the style ({@link #setStyleName}): {@code style("Upload").size(ProgressSize.LARGE)} takes
 * {@code Upload.large} if the theme defines it, else {@code ProgressCircle.large}.</p>
 */
public final class ProgressCircle extends Widget {
	private static final String STYLE = "ProgressCircle";
	private static final float DEFAULT_SIZE = 40.0f;
	private static final float DEFAULT_STROKE = 4.0f;
	private static final float DEFAULT_ARC_LENGTH = 100.0f;
	private static final float DEFAULT_PERIOD = 1000.0f;
	private static final float DEFAULT_FONT_SIZE = 10.0f;
	/** The top of the ring, in degrees counter-clockwise from the right: where the arc ends (the value) or the still arc ends. */
	private static final float TOP = 90.0f;

	private final CompositingGC drawing = new CompositingGC();
	private final CompositingText textDraw = new CompositingText();
	private float propertyMin = 0.0f;
	private float propertyMax = 1.0f;
	private float propertyValue = 0.0f;
	private boolean indeterminate = false;
	private boolean showValue = false;
	private DoubleFunction<String> labelFormat = null;
	private ProgressSize propertySize = ProgressSize.MEDIUM;
	/** The style the application chose, apart from the size: null for the one of the class. */
	private String chosenStyle = null;
	private Subscription timer;

	/** A circle at 0 of a range of 0 to 1. */
	public ProgressCircle() {
		setFocusable(false);
		setTabStop(false);
		ThemeManager.onAnimationsChange(this, (circle, on) -> circle.requestLayout());
	}

	/**
	 * Create a progress circle.
	 * @return a new circle
	 */
	public static ProgressCircle create() {
		return new ProgressCircle();
	}

	@Override
	protected void onDispose() {
		stopTimer();
		super.onDispose();
	}

	/** @return the value, between the min and the max (0 to 1 by default) */
	public float getProgress() {
		return this.propertyValue;
	}

	/** @return the least value */
	public float getMin() {
		return this.propertyMin;
	}

	/** @return the greatest value */
	public float getMax() {
		return this.propertyMax;
	}

	/** @return how far the value is in its range, 0 (the min) to 1 (the max) */
	public float getFraction() {
		final float span = this.propertyMax - this.propertyMin;
		return span > 0.0f ? FMath.clamp((this.propertyValue - this.propertyMin) / span, 0.0f, 1.0f) : 0.0f;
	}

	/** @return whether the circle shows a wait instead of the value */
	public boolean isIndeterminate() {
		return this.indeterminate;
	}

	/** @return whether the value is written in the middle */
	public boolean isShowValue() {
		return this.showValue;
	}

	/** @return the size of the ring */
	public ProgressSize getProgressSize() {
		return this.propertySize;
	}

	/** @return whether the circle has a timer: the arc turns while it is shown, and never when the animations are off */
	public boolean isAnimating() {
		return this.timer != null;
	}

	/**
	 * How long the arc is.
	 * @return in degrees: 360 times the fraction of a value; the {@code arc-length} of the theme for a wait
	 */
	public float getSweep() {
		if (this.indeterminate) {
			return Math.max(1.0f, Math.min(359.0f, getStyle().number("arc-length", StyleState.NORMAL, DEFAULT_ARC_LENGTH)));
		}
		return 360.0f * getFraction();
	}

	/**
	 * Where the arc starts, as the drawing does: degrees counter-clockwise from the right. A value ends at the top and
	 * grows clockwise from there; a wait turns by the clock of the animations, or stays where it ends at the top.
	 * @return the start of the arc, in degrees
	 */
	public float getAngle() {
		final float sweep = getSweep();
		if (!this.indeterminate || !ThemeManager.isAnimations()) {
			return TOP - sweep;
		}
		final float period = Math.max(1.0f, getStyle().number("period", StyleState.NORMAL, DEFAULT_PERIOD));
		final double elapsed = ThemeManager.animationTime() / 1_000_000.0;
		final double phase = (elapsed % period) / period;
		// clockwise on the screen: the angles of the drawing grow counter-clockwise
		return (float) (TOP - 360.0 * phase) - sweep;
	}

	/**
	 * The text of the value, as it is shown: the formatter's, or the percentage of the range.
	 * @return the text
	 */
	public String getLabelText() {
		if (this.labelFormat != null) {
			final String text = this.labelFormat.apply(this.propertyValue);
			return text == null ? "" : text;
		}
		return Math.round(getFraction() * 100.0f) + "%";
	}

	/**
	 * Set the value: it is cut to the range (0 to 1 unless a range was given).
	 * @param value the value
	 */
	public void setProgress(final float value) {
		final float clamped = FMath.clamp(value, this.propertyMin, this.propertyMax);
		if (clamped == this.propertyValue) {
			return;
		}
		this.propertyValue = clamped;
		requestRedraw();
	}

	/**
	 * Set the range of the value; the value is cut to it.
	 * @param min the least value
	 * @param max the greatest value, above the min
	 * @throws IllegalArgumentException when the max is not above the min
	 */
	public void setRange(final float min, final float max) {
		if (!(max > min)) {
			throw new IllegalArgumentException("ProgressCircle range: max (" + max + ") must be above min (" + min + ")");
		}
		this.propertyMin = min;
		this.propertyMax = max;
		this.propertyValue = FMath.clamp(this.propertyValue, min, max);
		requestRedraw();
	}

	/**
	 * A wait of unknown length: an arc that turns (a still arc while the animations are off).
	 * @param indeterminate true for a wait
	 */
	public void setIndeterminate(final boolean indeterminate) {
		if (indeterminate == this.indeterminate) {
			return;
		}
		this.indeterminate = indeterminate;
		requestLayout();
		requestRedraw();
	}

	/**
	 * Write the value in the middle of the ring (not while indeterminate).
	 * @param show true to show it
	 */
	public void setShowValue(final boolean show) {
		if (show == this.showValue) {
			return;
		}
		this.showValue = show;
		requestRedraw();
	}

	/**
	 * The text of the value in the middle.
	 * @param format what to show for a value of the range, null for the percentage of the range
	 */
	public void setLabelFormat(final DoubleFunction<String> format) {
		this.labelFormat = format;
		requestRedraw();
	}

	/**
	 * The size of the ring: the style {@code ProgressCircle.small} or {@code ProgressCircle.large} of the theme.
	 * @param size the size (null for the medium one)
	 */
	public void setProgressSize(final ProgressSize size) {
		final ProgressSize next = size == null ? ProgressSize.MEDIUM : size;
		if (next == this.propertySize) {
			return;
		}
		this.propertySize = next;
		applySizeStyle();
		requestLayout();
		requestRedraw();
	}

	/**
	 * Choose the theme style of the circle; the size ({@link #setProgressSize}) is kept apart from it: with a style
	 * {@code "Upload"} and the large size the circle takes {@code "Upload.large"} if the theme defines it, else
	 * {@code "ProgressCircle.large"}.
	 * @param styleName the style, null for the one of the class
	 */
	@Override
	public void setStyleName(final String styleName) {
		this.chosenStyle = styleName;
		applySizeStyle();
	}

	/** The style of the widget: the one chosen, and the size over it. */
	private void applySizeStyle() {
		super.setStyleName(this.propertySize.resolve(this.chosenStyle, STYLE, ThemeManager.get()));
	}

	/**
	 * Fluent method to set the value.
	 * @param value the value, in the range
	 * @return this circle for chaining
	 */
	public ProgressCircle progress(final float value) {
		setProgress(value);
		return this;
	}

	/**
	 * Fluent method to set the range of the value.
	 * @param min the least value
	 * @param max the greatest value, above the min
	 * @return this circle for chaining
	 */
	public ProgressCircle range(final float min, final float max) {
		setRange(min, max);
		return this;
	}

	/**
	 * Fluent method for a wait of unknown length.
	 * @param indeterminate true for an arc that turns
	 * @return this circle for chaining
	 */
	public ProgressCircle indeterminate(final boolean indeterminate) {
		setIndeterminate(indeterminate);
		return this;
	}

	/**
	 * Fluent method to write the value in the middle.
	 * @param show true to show it
	 * @return this circle for chaining
	 */
	public ProgressCircle showValue(final boolean show) {
		setShowValue(show);
		return this;
	}

	/**
	 * Fluent method to write the value in the middle, with a text of the application's.
	 * @param format what to show for a value of the range ({@code v -> Math.round(v) + "°"})
	 * @return this circle for chaining
	 */
	public ProgressCircle showValue(final DoubleFunction<String> format) {
		setLabelFormat(format);
		setShowValue(true);
		return this;
	}

	/**
	 * Fluent method to set the size of the ring.
	 * @param size small, medium or large
	 * @return this circle for chaining
	 */
	public ProgressCircle size(final ProgressSize size) {
		setProgressSize(size);
		return this;
	}

	@Override
	protected void measure() {
		syncTimer();
		if (this.propertySize != ProgressSize.MEDIUM) {
			// the theme may have changed: the style of the size is chosen again
			applySizeStyle();
		}
		final float side = px(getStyle().number("size", StyleState.NORMAL, DEFAULT_SIZE));
		final Vector2f asked = getAskedMinSize();
		this.minSize = new Vector2f(Math.max(asked.x(), side), Math.max(asked.y(), side));
		requestRedraw();
	}

	private void syncTimer() {
		final boolean wanted = this.indeterminate && ThemeManager.isAnimations() && !isDisposed();
		if (wanted && this.timer == null) {
			this.timer = every(Duration.ZERO, this::tick);
		} else if (!wanted) {
			stopTimer();
		}
	}

	private void stopTimer() {
		final Subscription running = this.timer;
		this.timer = null;
		if (running != null) {
			running.unsubscribe();
		}
	}

	private void tick() {
		try {
			if (!this.indeterminate || !ThemeManager.isAnimations()) {
				stopTimer();
			}
			requestRedraw();
		} catch (final Throwable ex) {
			// the loop stops the timer of an action that throws: forget it, the next layout starts a new one
			this.timer = null;
			requestLayout();
			throw ex;
		}
	}

	@Override
	protected void onDraw() {
		this.drawing.draw();
		if (this.showValue && !this.indeterminate) {
			this.textDraw.draw(true);
		}
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		this.drawing.clear();
		this.textDraw.clear();
		this.textDraw.reset();
		final Style style = getStyle();
		final int state = getStyleState();
		final float side = Math.min(this.size.x(), this.size.y());
		final float radius = side * 0.5f;
		final float stroke = Math.min(radius, px(style.number("stroke-width", StyleState.NORMAL, DEFAULT_STROKE)));
		final Vector2f center = new Vector2f(this.size.x() * 0.5f, this.size.y() * 0.5f);
		this.drawing.setThickness(stroke);
		this.drawing.setColorBg(Color.NONE);
		this.drawing.setPos(center);
		this.drawing.setColor(style.color("track-color", state, Color.NONE));
		this.drawing.circle(radius);
		final float sweep = getSweep();
		if (sweep >= 0.5f) {
			final float start = (float) Math.toRadians(getAngle());
			this.drawing.setColor(style.color("arc-color", state, Color.NONE));
			this.drawing.circle(radius, start, start + (float) Math.toRadians(sweep));
		}
		this.drawing.flush();
		if (this.showValue && !this.indeterminate) {
			final Object family = getInheritedTextStyle(Theme.FONT_FAMILY_KEY, true);
			final int fontSize = Math.round(style.number("font-size", StyleState.NORMAL, DEFAULT_FONT_SIZE));
			this.textDraw.setFont(family instanceof final FontFamily fonts ? fonts.pick() : "", fontSize);
			final String text = getLabelText();
			final Vector2f textSize = this.textDraw.calculateSize(text);
			this.textDraw.setColor(style.color("label-color", state, Color.BLACK));
			this.textDraw.setPos(new Vector2f(center.x() - textSize.x() * 0.5f, center.y() - textSize.y() * 0.5f));
			this.textDraw.print(text);
			this.textDraw.flush();
		}
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public ProgressCircle onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public ProgressCircle onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public ProgressCircle id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public ProgressCircle tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public ProgressCircle tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public ProgressCircle shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public ProgressCircle visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public ProgressCircle grow() {
		super.grow();
		return this;
	}

	@Override
	public ProgressCircle grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public ProgressCircle stretch() {
		super.stretch();
		return this;
	}

	@Override
	public ProgressCircle stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public ProgressCircle align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public ProgressCircle minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public ProgressCircle minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public ProgressCircle minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public ProgressCircle maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public ProgressCircle maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public ProgressCircle maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public ProgressCircle width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public ProgressCircle height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public ProgressCircle widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public ProgressCircle heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public ProgressCircle clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public ProgressCircle clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public ProgressCircle focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public ProgressCircle tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public ProgressCircle style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public ProgressCircle disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public ProgressCircle cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
