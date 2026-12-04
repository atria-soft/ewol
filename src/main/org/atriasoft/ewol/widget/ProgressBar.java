package org.atriasoft.ewol.widget;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Unset;

/**
 * ProgressBar widget displaying a progress value between 0 and 1 (no event: the code sets the progress).
 */
public class ProgressBar extends Widget {
	private static final int DOT_RADIUS = 6;
	private static final int PADDING = 5;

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
	public void calculateMinMaxSize() {
		final Vector2f tmpMin = getAskedMinSize();
		this.minSize = new Vector2f(
				Math.max(tmpMin.x(), px(40.0f)),
				Math.max(tmpMin.y(), px(ProgressBar.DOT_RADIUS * 2.0f)));
		markToRedraw();
	}

	@JsonProperty("color-off")
	@JacksonXmlProperty(isAttribute = true, localName = "color-off")
	public Color getTrackColor() {
		return resolve(this.propertyColorOff, "track-color");
	}

	private Color resolve(final Color explicit, final String key) {
		if (Unset.isSet(explicit)) {
			return explicit;
		}
		return getStyle().color(key, getStyleState(), Color.NONE);
	}

	@JsonProperty("color-on")
	@JacksonXmlProperty(isAttribute = true, localName = "color-on")
	public Color getFillColor() {
		return resolve(this.propertyColorOn, "fill-color");
	}

	@JsonProperty("color-border")
	@JacksonXmlProperty(isAttribute = true, localName = "color-border")
	public Color getBorderColor() {
		return resolve(this.propertyColorBorder, "border-color");
	}

	@JsonProperty("value")
	@JacksonXmlProperty(isAttribute = true, localName = "value")
	public float getProgress() {
		return this.propertyValue;
	}

	@Override
	protected void onDraw() {
		this.vectorialDraw.draw();
	}

	@Override
	public void onRegenerateDisplay() {
		if (!needRedraw()) {
			return;
		}
		this.vectorialDraw.clear();

		final float padding = px(PADDING);
		final int barWidth = (int) (this.size.x() - padding * 2);
		final int barHeight = (int) (this.size.y() - padding * 2);
		final int filledWidth = (int) (barWidth * this.propertyValue);
		final float radius = Math.min(px(getStyle().number("border-radius", StyleState.NORMAL, 0.0f)), barHeight * 0.5f);
		final Vector2f corner = new Vector2f(radius, radius);
		final Color border = getBorderColor();

		// The track, its frame, then the filled portion over it
		this.vectorialDraw.setPaintFillColor(getTrackColor());
		this.vectorialDraw.setPaintStrokeColor(border);
		this.vectorialDraw.setPaintStrokeWidth(border.a() > 0.0f ? px(1.0f) : 0.0f);
		this.vectorialDraw.addRectangle(new Vector2f(padding, padding), new Vector2f(barWidth, barHeight), corner);
		if (filledWidth > 0) {
			this.vectorialDraw.setPaintFillColor(getFillColor());
			this.vectorialDraw.setPaintStrokeWidth(0.0f);
			this.vectorialDraw.addRectangle(new Vector2f(padding, padding),
					new Vector2f(Math.max(filledWidth, radius * 2.0f), barHeight), corner);
		}
		this.vectorialDraw.flush();
	}

	public void setTrackColor(final Color propertyColorOff) {
		final Color next = propertyColorOff == null ? Unset.COLOR : propertyColorOff;
		if (next == this.propertyColorOff) {
			return;
		}
		this.propertyColorOff = next;
		markToRedraw();
	}

	public void setFillColor(final Color propertyColorOn) {
		final Color next = propertyColorOn == null ? Unset.COLOR : propertyColorOn;
		if (next == this.propertyColorOn) {
			return;
		}
		this.propertyColorOn = next;
		markToRedraw();
	}

	public void setBorderColor(final Color propertyColorBorder) {
		final Color next = propertyColorBorder == null ? Unset.COLOR : propertyColorBorder;
		if (next == this.propertyColorBorder) {
			return;
		}
		this.propertyColorBorder = next;
		markToRedraw();
	}

	public void setProgress(final float propertyValue) {
		final float clampedValue = FMath.clamp(propertyValue, 0.0f, 1.0f);
		if (clampedValue == this.propertyValue) {
			return;
		}
		this.propertyValue = clampedValue;
		markToRedraw();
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
	// END fluent overrides
}
