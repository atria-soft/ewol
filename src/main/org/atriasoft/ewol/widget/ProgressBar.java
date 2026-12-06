package org.atriasoft.ewol.widget;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Unset;
import org.atriasoft.gale.context.Cursor;

/**
 * A progress from 0 to 1, set by the application (it has no event).
 * <pre>{@code
 * final ProgressBar progress = ProgressBar.create().stretch();
 * Ewol.runLater(() -> progress.setProgress(done / (float) total));    // from the thread that does the work
 * }</pre>
 */
public class ProgressBar extends Widget {
	private static final int DOT_RADIUS = 6;
	private static final int PADDING = 5;
	/** The thickness of the bar when the theme gives none: the one of the track of a Slider. */
	private static final float DEFAULT_BAR_HEIGHT = 8.0f;

	private final CompositingGC vectorialDraw = new CompositingGC();


	// Unset: the theme's ("ProgressBar" style: track-color, fill-color, border-color).
	private Color propertyColorOff = Unset.COLOR;
	private Color propertyColorOn = Unset.COLOR;
	private Color propertyColorBorder = Unset.COLOR;
	private float propertyValue = 0.0f;

	/**
	 * Default constructor.
	 */
	public ProgressBar() {
		setFocusable(false);
	}

	@Override
	protected void measure() {
		final Vector2f tmpMin = getAskedMinSize();
		this.minSize = new Vector2f(
				Math.max(tmpMin.x(), px(40.0f)),
				Math.max(tmpMin.y(), px(ProgressBar.DOT_RADIUS * 2.0f)));
		requestRedraw();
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

	public float getProgress() {
		return this.propertyValue;
	}

	@Override
	protected void onDraw() {
		this.vectorialDraw.draw();
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		this.vectorialDraw.clear();

		final float padding = px(PADDING);
		final int barWidth = (int) (this.size.x() - padding * 2);
		// the bar is as thick as the theme says (8, as the track of a Slider), or fills the height the layout gave it
		// less the padding when that is more; centered in the height
		final float wanted = px(getStyle().number("bar-height", StyleState.NORMAL, DEFAULT_BAR_HEIGHT));
		final int barHeight = (int) Math.min(this.size.y(), Math.max(this.size.y() - padding * 2, wanted));
		final int filledWidth = (int) (barWidth * this.propertyValue);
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
		if (filledWidth > 0) {
			this.vectorialDraw.setPaintFillColor(getFillColor());
			this.vectorialDraw.setPaintStrokeWidth(0.0f);
			this.vectorialDraw.addRectangle(barOrigin, new Vector2f(Math.max(filledWidth, radius * 2.0f), barHeight), corner);
			if (stroke > 0.0f) {
				this.vectorialDraw.setPaintFillColor(Color.NONE);
				this.vectorialDraw.setPaintStrokeWidth(stroke);
				this.vectorialDraw.addRectangle(barOrigin, barSize, corner);
			}
		}
		this.vectorialDraw.flush();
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

	public void setProgress(final float propertyValue) {
		final float clampedValue = FMath.clamp(propertyValue, 0.0f, 1.0f);
		if (clampedValue == this.propertyValue) {
			return;
		}
		this.propertyValue = clampedValue;
		requestRedraw();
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
