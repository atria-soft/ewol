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
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.theme.Unset;
import org.atriasoft.gale.context.Cursor;

/**
 * A progress, set by the application (it has no event): a value between a {@code min} and a {@code max} (0 to 1 by
 * default, so {@link #setProgress(float)} is a fraction), or a wait of unknown length ({@link #setIndeterminate(boolean)}).
 * <pre>{@code
 * final ProgressBar progress = ProgressBar.create().stretch();
 * Ewol.runLater(() -> progress.setProgress(done / (float) total));    // from the thread that does the work
 *
 * final ProgressBar upload = ProgressBar.create().range(0, 200).size(ProgressSize.LARGE).label(ProgressLabel.INSIDE);
 * final ProgressBar waiting = ProgressBar.create().indeterminate(true);
 * }</pre>
 *
 * <p>The value label ({@link ProgressLabel}) is a percentage of the range by default, or what a formatter returns
 * ({@link #labelFormat(DoubleFunction)}); inside the bar it sits in the filled part (the bar is large), beside it, it
 * has room of its own. The indeterminate bar slides a stripe back and forth while the animations are on
 * ({@link ThemeManager#setAnimations(boolean)}); with them off it is a still pattern of dashes, never a value. Its
 * timer runs only while the bar is shown. The size ({@link ProgressSize}) is a style of the theme.</p>
 *
 * <p>Theme ({@code ProgressBar}, {@code ProgressBar.small}, {@code ProgressBar.large} styles): {@code bar-height},
 * {@code track-color}, {@code fill-color}, {@code border-color}, {@code border-radius}, {@code stripe-width} (a part of
 * the bar), {@code stripe-period} (ms one crossing of the bar takes: there and back is twice that), {@code dash-length}
 * (the dashes of the still pattern), {@code font-size}, {@code label-color}, {@code label-fill-color} (the text over the
 * fill), {@code label-gap} (before a label beside the bar) and {@code label-padding} (around a label inside it). The bar
 * is as high as its text when it holds it; a bar thinner than its text (a height forced by the layout) writes it with
 * {@code label-color}.</p>
 *
 * <p>The size is kept apart from the style ({@link #setStyleName}): {@code style("Upload").size(ProgressSize.LARGE)}
 * takes {@code Upload.large} if the theme defines it, else {@code ProgressBar.large}.</p>
 */
public class ProgressBar extends Widget {
	private static final int DOT_RADIUS = 6;
	private static final int PADDING = 5;
	/** The thickness of the bar when the theme gives none: the one of the track of a Slider. */
	private static final float DEFAULT_BAR_HEIGHT = 8.0f;
	private static final float DEFAULT_STRIPE_WIDTH = 0.3f;
	private static final float DEFAULT_STRIPE_PERIOD = 1400.0f;
	private static final float DEFAULT_FONT_SIZE = 11.0f;
	private static final float DEFAULT_LABEL_GAP = 6.0f;
	private static final float DEFAULT_LABEL_PADDING = 4.0f;
	private static final float DEFAULT_DASH_LENGTH = 8.0f;
	private static final String STYLE = "ProgressBar";

	private final CompositingGC vectorialDraw = new CompositingGC();
	private final CompositingText textDraw = new CompositingText();

	// Unset: the theme's ("ProgressBar" style: track-color, fill-color, border-color).
	private Color propertyColorOff = Unset.COLOR;
	private Color propertyColorOn = Unset.COLOR;
	private Color propertyColorBorder = Unset.COLOR;
	private float propertyMin = 0.0f;
	private float propertyMax = 1.0f;
	private float propertyValue = 0.0f;
	private boolean indeterminate = false;
	private ProgressLabel propertyLabel = ProgressLabel.NONE;
	private DoubleFunction<String> labelFormat = null;
	private ProgressSize propertySize = ProgressSize.MEDIUM;
	/** The style the application chose, apart from the size: null for the one of the class. */
	private String chosenStyle = null;
	/** The timer of the stripe, null while there is none (not indeterminate, animations off, or not shown). */
	private Subscription timer;

	/**
	 * Default constructor.
	 */
	public ProgressBar() {
		setFocusable(false);
		// the animations switched on (or off) later: a layout starts (or stops) the timer, see measure()
		ThemeManager.onAnimationsChange(this, (bar, on) -> bar.requestLayout());
	}

	@Override
	protected void onDispose() {
		stopTimer();
		super.onDispose();
	}

	@Override
	protected void measure() {
		syncTimer();
		if (this.propertySize != ProgressSize.MEDIUM) {
			// the theme may have changed: the style of the size is chosen again
			applySizeStyle();
		}
		final Vector2f tmpMin = getAskedMinSize();
		final float wanted = px(getStyle().number("bar-height", StyleState.NORMAL, DEFAULT_BAR_HEIGHT));
		float minWidth = px(40.0f);
		// the least height gives the bar its thickness and 2 px around it: 12 for the default bar of 8
		float minHeight = Math.max(px(ProgressBar.DOT_RADIUS * 2.0f), wanted + px(4.0f));
		if (hasLabel()) {
			applyFont();
			final float textWidth = widestText();
			final float textHeight = this.textDraw.calculateSize(getLabelText()).y();
			if (this.propertyLabel == ProgressLabel.BESIDE) {
				minWidth += textWidth + labelGap();
				// the text beside the bar is as high as the widget, the bar keeps its thickness
				minHeight = Math.max(minHeight, textHeight + px(2.0f));
			} else {
				// the text inside the bar: the bar is as thick as the text, with the padding around it
				minHeight = Math.max(minHeight, textHeight + px(PADDING) * 2.0f);
			}
		}
		this.minSize = new Vector2f(Math.max(tmpMin.x(), minWidth), Math.max(tmpMin.y(), minHeight));
		requestRedraw();
	}

	/** Start the timer when the bar is indeterminate and the animations are on; stop it otherwise. */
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

	/** One frame of the stripe: it is drawn where the clock of the animations says it is. */
	private void tick() {
		try {
			if (!this.indeterminate || !ThemeManager.isAnimations()) {
				stopTimer();
				requestRedraw();
				return;
			}
			requestRedraw();
		} catch (final Throwable ex) {
			// the loop stops the timer of an action that throws: forget it, the next layout starts a new one
			this.timer = null;
			requestLayout();
			throw ex;
		}
	}

	/** @return whether the bar has a timer: the stripe slides while it is shown, and never when the animations are off */
	public boolean isAnimating() {
		return this.timer != null;
	}

	/**
	 * Where the stripe is on its way across the bar, by the clock of the animations.
	 * @return 0 (at the start) to 1 (at the end); 0 while the bar is not animated (a still pattern)
	 */
	public float getStripePosition() {
		if (!this.indeterminate || !ThemeManager.isAnimations()) {
			return 0.0f;
		}
		final float period = Math.max(1.0f, getStyle().number("stripe-period", StyleState.NORMAL, DEFAULT_STRIPE_PERIOD));
		final double elapsed = ThemeManager.animationTime() / 1_000_000.0;
		// one crossing takes a period: there and back is two of them
		final float phase = (float) ((elapsed % (period * 2.0)) / (period * 2.0));
		// there and back, eased at both ends
		final float pingpong = phase < 0.5f ? phase * 2.0f : (1.0f - phase) * 2.0f;
		return pingpong * pingpong * (3.0f - 2.0f * pingpong);
	}

	private boolean hasLabel() {
		return this.propertyLabel != ProgressLabel.NONE && !this.indeterminate;
	}

	private float labelGap() {
		return px(getStyle().number("label-gap", StyleState.NORMAL, DEFAULT_LABEL_GAP));
	}

	/** The font of the value: the family of the text around, the size of the style. */
	private void applyFont() {
		final Object family = getInheritedTextStyle(Theme.FONT_FAMILY_KEY, true);
		final int size = Math.round(getStyle().number("font-size", StyleState.NORMAL, DEFAULT_FONT_SIZE));
		this.textDraw.setFont(family instanceof final FontFamily fonts ? fonts.pick() : "", size);
	}

	/** The width of the widest text the label can show (the current one, the one of the least and of the largest value). */
	private float widestText() {
		float width = this.textDraw.calculateSize(getLabelText()).x();
		width = Math.max(width, this.textDraw.calculateSize(labelText(this.propertyMin)).x());
		width = Math.max(width, this.textDraw.calculateSize(labelText(this.propertyMax)).x());
		return width;
	}

	/**
	 * The text of the value label, as it is shown: the formatter's, or the percentage of the range.
	 * @return the text
	 */
	public String getLabelText() {
		return labelText(this.propertyValue);
	}

	private String labelText(final float value) {
		if (this.labelFormat != null) {
			final String text = this.labelFormat.apply(value);
			return text == null ? "" : text;
		}
		final float span = this.propertyMax - this.propertyMin;
		final float fraction = span > 0.0f ? (value - this.propertyMin) / span : 0.0f;
		return Math.round(fraction * 100.0f) + "%";
	}

	public Color getTrackColor() {
		return resolve(this.propertyColorOff, "track-color");
	}

	private Color resolve(final Color explicit, final String key) {
		if (Unset.isSet(explicit)) {
			return explicit;
		}
		return getStyle().color(key, getStyleState(), Color.NONE);
	}

	public Color getFillColor() {
		return resolve(this.propertyColorOn, "fill-color");
	}

	public Color getBorderColor() {
		return resolve(this.propertyColorBorder, "border-color");
	}

	/**
	 * The value, between the min and the max (0 to 1 unless a range was given).
	 * @return the value
	 */
	public float getProgress() {
		return this.propertyValue;
	}

	/** @return the least value (0 by default) */
	public float getMin() {
		return this.propertyMin;
	}

	/** @return the greatest value (1 by default) */
	public float getMax() {
		return this.propertyMax;
	}

	/**
	 * How far the value is in its range.
	 * @return 0 (the min) to 1 (the max)
	 */
	public float getFraction() {
		final float span = this.propertyMax - this.propertyMin;
		return span > 0.0f ? FMath.clamp((this.propertyValue - this.propertyMin) / span, 0.0f, 1.0f) : 0.0f;
	}

	/** @return whether the bar shows a wait of unknown length instead of the value */
	public boolean isIndeterminate() {
		return this.indeterminate;
	}

	/** @return where the value label is (none by default) */
	public ProgressLabel getLabel() {
		return this.propertyLabel;
	}

	/** @return the size of the bar */
	public ProgressSize getProgressSize() {
		return this.propertySize;
	}

	@Override
	protected void onDraw() {
		this.vectorialDraw.draw();
		if (hasLabel()) {
			this.textDraw.draw(true);
		}
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		this.vectorialDraw.clear();
		this.textDraw.clear();
		this.textDraw.reset();

		final float padding = px(PADDING);
		final boolean label = hasLabel();
		String text = "";
		float textWidth = 0.0f;
		float textHeight = 0.0f;
		float reserved = 0.0f;
		if (label) {
			applyFont();
			text = getLabelText();
			final Vector2f textSize = this.textDraw.calculateSize(text);
			textWidth = textSize.x();
			textHeight = textSize.y();
			if (this.propertyLabel == ProgressLabel.BESIDE) {
				reserved = widestText() + labelGap();
			}
		}
		final int barWidth = Math.max(0, (int) (this.size.x() - padding * 2 - reserved));
		// the bar is as thick as the theme says (8, as the track of a Slider), or fills the height the layout gave it
		// less the padding when that is more; centered in the height
		final float wanted = px(getStyle().number("bar-height", StyleState.NORMAL, DEFAULT_BAR_HEIGHT));
		final int barHeight = (int) Math.min(this.size.y(), Math.max(this.size.y() - padding * 2, wanted));
		final int filledWidth = (int) (barWidth * getFraction());
		final float radius = Math.min(px(getStyle().number("border-radius", StyleState.NORMAL, 0.0f)), barHeight * 0.5f);
		final Vector2f corner = new Vector2f(radius, radius);
		final Color border = getBorderColor();

		// The track and its frame, then the filled portion over it, then the frame again over the fill: the frame is a
		// band inside the bar, which the fill would cover
		final Vector2f barOrigin = new Vector2f(padding, Math.round((this.size.y() - barHeight) * 0.5f));
		final Vector2f barSize = new Vector2f(barWidth, barHeight);
		final float stroke = border.a() > 0.0f ? px(1.0f) : 0.0f;
		this.vectorialDraw.setPaintFillColor(getTrackColor());
		this.vectorialDraw.setPaintStrokeColor(border);
		this.vectorialDraw.setPaintStrokeWidth(stroke);
		this.vectorialDraw.addRectangle(barOrigin, barSize, corner);
		if (this.indeterminate) {
			drawWait(barOrigin, barWidth, barHeight, radius);
		} else if (filledWidth > 0) {
			this.vectorialDraw.setPaintFillColor(getFillColor());
			this.vectorialDraw.setPaintStrokeWidth(0.0f);
			this.vectorialDraw.addRectangle(barOrigin, new Vector2f(Math.max(filledWidth, radius * 2.0f), barHeight), corner);
		}
		if (stroke > 0.0f && (this.indeterminate || filledWidth > 0)) {
			this.vectorialDraw.setPaintFillColor(Color.NONE);
			this.vectorialDraw.setPaintStrokeColor(border);
			this.vectorialDraw.setPaintStrokeWidth(stroke);
			this.vectorialDraw.addRectangle(barOrigin, barSize, corner);
		}
		this.vectorialDraw.flush();
		if (label) {
			drawLabel(text, textWidth, textHeight, barOrigin, barWidth, barHeight, Math.max(filledWidth, radius * 2.0f));
		}
	}

	/** The stripe that slides, or the dashes of the still pattern: a wait, never a value. */
	private void drawWait(final Vector2f barOrigin, final int barWidth, final int barHeight, final float radius) {
		this.vectorialDraw.setPaintFillColor(getFillColor());
		this.vectorialDraw.setPaintStrokeWidth(0.0f);
		if (ThemeManager.isAnimations()) {
			final float part = FMath.clamp(getStyle().number("stripe-width", StyleState.NORMAL, DEFAULT_STRIPE_WIDTH), 0.05f, 1.0f);
			final float stripe = Math.max(barHeight, barWidth * part);
			final float left = barOrigin.x() + (barWidth - stripe) * getStripePosition();
			this.vectorialDraw.addRectangle(new Vector2f(left, barOrigin.y()), new Vector2f(stripe, barHeight),
					new Vector2f(radius, radius));
			return;
		}
		// without motion: dashes along the bar, as a barber pole holds still
		final float dash = Math.max(barHeight * 2.0f, px(getStyle().number("dash-length", StyleState.NORMAL, DEFAULT_DASH_LENGTH)));
		final float gap = dash * 0.5f;
		float left = barOrigin.x();
		final float end = barOrigin.x() + barWidth;
		while (left < end) {
			final float width = Math.min(dash, end - left);
			if (width >= radius * 2.0f) {
				this.vectorialDraw.addRectangle(new Vector2f(left, barOrigin.y()), new Vector2f(width, barHeight),
						new Vector2f(Math.min(radius, width * 0.5f), Math.min(radius, width * 0.5f)));
			}
			left += dash + gap;
		}
	}

	/** The value: inside the bar, in the fill when it is wide enough (else after it), or beside the bar. */
	private void drawLabel(final String text, final float textWidth, final float textHeight, final Vector2f barOrigin,
			final int barWidth, final int barHeight, final float filled) {
		final int styleState = getStyleState();
		final float textY = barOrigin.y() + (barHeight - textHeight) * 0.5f;
		float textX;
		Color color;
		if (this.propertyLabel == ProgressLabel.BESIDE) {
			textX = barOrigin.x() + barWidth + labelGap();
			color = getStyle().color("label-color", styleState, Color.BLACK);
		} else {
			final float inset = px(getStyle().number("label-padding", StyleState.NORMAL, DEFAULT_LABEL_PADDING));
			// a bar thinner than its text (a height forced by the layout) does not hold it: the text is then over the track
			// and the page, in the color of the text outside the bar, which is the one that stays readable there
			final boolean holdsText = barHeight >= textHeight;
			if (holdsText && getFraction() > 0.0f && filled >= textWidth + inset * 2.0f) {
				textX = barOrigin.x() + filled - textWidth - inset;
				color = getStyle().color("label-fill-color", styleState, Color.WHITE);
			} else {
				textX = barOrigin.x() + Math.max(filled, 0.0f) + inset;
				if (textX + textWidth > barOrigin.x() + barWidth) {
					textX = barOrigin.x() + barWidth - textWidth - inset;
				}
				color = getStyle().color("label-color", styleState, Color.BLACK);
			}
		}
		this.textDraw.setColor(color);
		this.textDraw.setPos(new Vector2f(textX, textY));
		this.textDraw.print(text);
		this.textDraw.flush();
	}

	public void setTrackColor(final Color propertyColorOff) {
		final Color next = propertyColorOff == null ? Unset.COLOR : propertyColorOff;
		if (next == this.propertyColorOff) {
			return;
		}
		this.propertyColorOff = next;
		requestRedraw();
	}

	public void setFillColor(final Color propertyColorOn) {
		final Color next = propertyColorOn == null ? Unset.COLOR : propertyColorOn;
		if (next == this.propertyColorOn) {
			return;
		}
		this.propertyColorOn = next;
		requestRedraw();
	}

	public void setBorderColor(final Color propertyColorBorder) {
		final Color next = propertyColorBorder == null ? Unset.COLOR : propertyColorBorder;
		if (next == this.propertyColorBorder) {
			return;
		}
		this.propertyColorBorder = next;
		requestRedraw();
	}

	/**
	 * Set the value: it is cut to the range (0 to 1 unless a range was given).
	 * @param propertyValue the value
	 */
	public void setProgress(final float propertyValue) {
		final float clampedValue = FMath.clamp(propertyValue, this.propertyMin, this.propertyMax);
		if (clampedValue == this.propertyValue) {
			return;
		}
		this.propertyValue = clampedValue;
		// a value label may be wider or narrower
		requestRedraw();
		if (hasLabel() && this.propertyLabel == ProgressLabel.BESIDE) {
			requestLayout();
		}
	}

	/**
	 * Set the range of the value; the value is cut to it.
	 * @param min the least value
	 * @param max the greatest value, above the min
	 * @throws IllegalArgumentException when the max is not above the min
	 */
	public void setRange(final float min, final float max) {
		if (!(max > min)) {
			throw new IllegalArgumentException("ProgressBar range: max (" + max + ") must be above min (" + min + ")");
		}
		this.propertyMin = min;
		this.propertyMax = max;
		this.propertyValue = FMath.clamp(this.propertyValue, min, max);
		requestRedraw();
		requestLayout();
	}

	/**
	 * Set the least value.
	 * @param min the least value, under the max
	 * @throws IllegalArgumentException when it is not under the max
	 */
	public void setMin(final float min) {
		setRange(min, this.propertyMax);
	}

	/**
	 * Set the greatest value.
	 * @param max the greatest value, above the min
	 * @throws IllegalArgumentException when it is not above the min
	 */
	public void setMax(final float max) {
		setRange(this.propertyMin, max);
	}

	/**
	 * A wait of unknown length instead of the value: a stripe that slides (a still pattern of dashes while the
	 * animations are off); the value label is not shown.
	 * @param indeterminate true for a wait
	 */
	public void setIndeterminate(final boolean indeterminate) {
		if (indeterminate == this.indeterminate) {
			return;
		}
		this.indeterminate = indeterminate;
		// a layout starts or stops the timer
		requestLayout();
		requestRedraw();
	}

	/**
	 * Where the value is shown, as a percentage of the range unless a formatter is given.
	 * @param label the place (null for none)
	 */
	public void setLabel(final ProgressLabel label) {
		final ProgressLabel next = label == null ? ProgressLabel.NONE : label;
		if (next == this.propertyLabel) {
			return;
		}
		this.propertyLabel = next;
		requestLayout();
		requestRedraw();
	}

	/**
	 * The text of the value label.
	 * @param format what to show for a value (of the range), null for the percentage of the range
	 */
	public void setLabelFormat(final DoubleFunction<String> format) {
		this.labelFormat = format;
		requestLayout();
		requestRedraw();
	}

	/**
	 * The size of the bar: the style {@code ProgressBar.small} or {@code ProgressBar.large} of the theme.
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
	 * Choose the theme style of the bar; the size ({@link #setProgressSize}) is kept apart from it: with a style
	 * {@code "Upload"} and the large size the bar takes {@code "Upload.large"} if the theme defines it, else
	 * {@code "ProgressBar.large"}.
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

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new ProgressBar.
	 * @return a new ProgressBar
	 */
	public static ProgressBar create() {
		return new ProgressBar();
	}

	/**
	 * Fluent method to set progress value [0-1].
	 * @param value the progress value
	 * @return this progress bar for chaining
	 */
	public ProgressBar progress(final float value) {
		setProgress(value);
		return this;
	}

	/**
	 * Fluent method to set the range of the value (0 to 1 by default); the value is cut to it.
	 * @param min the least value
	 * @param max the greatest value, above the min
	 * @return this progress bar for chaining
	 */
	public ProgressBar range(final float min, final float max) {
		setRange(min, max);
		return this;
	}

	/**
	 * Fluent method for a wait of unknown length.
	 * @param indeterminate true for a stripe that slides (or a still pattern with the animations off)
	 * @return this progress bar for chaining
	 */
	public ProgressBar indeterminate(final boolean indeterminate) {
		setIndeterminate(indeterminate);
		return this;
	}

	/**
	 * Fluent method to show the value, as a percentage of the range.
	 * @param label inside the bar, beside it, or none
	 * @return this progress bar for chaining
	 */
	public ProgressBar label(final ProgressLabel label) {
		setLabel(label);
		return this;
	}

	/**
	 * Fluent method to show the value, with a text of the application's.
	 * @param label inside the bar, or beside it
	 * @param format what to show for a value of the range ({@code v -> v + " MB"})
	 * @return this progress bar for chaining
	 */
	public ProgressBar label(final ProgressLabel label, final DoubleFunction<String> format) {
		setLabelFormat(format);
		setLabel(label);
		return this;
	}

	/**
	 * Fluent method to set the size of the bar.
	 * @param size small, medium or large
	 * @return this progress bar for chaining
	 */
	public ProgressBar size(final ProgressSize size) {
		setProgressSize(size);
		return this;
	}

	/**
	 * Fluent method to set filled color.
	 * @param color the filled portion color
	 * @return this progress bar for chaining
	 */
	public ProgressBar fillColor(final Color color) {
		setFillColor(color);
		return this;
	}

	/**
	 * Fluent method to set unfilled color.
	 * @param color the unfilled portion color
	 * @return this progress bar for chaining
	 */
	public ProgressBar trackColor(final Color color) {
		setTrackColor(color);
		return this;
	}

	/**
	 * Fluent method to set the color of the frame (a band of 1 px inside the bar, over the fill).
	 * @param color the color of the frame, null to take the theme's again
	 * @return this progress bar for chaining
	 */
	public ProgressBar borderColor(final Color color) {
		setBorderColor(color);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public ProgressBar onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public ProgressBar onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public ProgressBar id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public ProgressBar tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public ProgressBar tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public ProgressBar shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public ProgressBar visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public ProgressBar grow() {
		super.grow();
		return this;
	}

	@Override
	public ProgressBar grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public ProgressBar stretch() {
		super.stretch();
		return this;
	}

	@Override
	public ProgressBar stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public ProgressBar align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public ProgressBar minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public ProgressBar minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public ProgressBar minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public ProgressBar maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public ProgressBar maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public ProgressBar maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public ProgressBar width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public ProgressBar height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public ProgressBar widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public ProgressBar heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public ProgressBar clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public ProgressBar clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public ProgressBar focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public ProgressBar tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public ProgressBar style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public ProgressBar disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public ProgressBar cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
