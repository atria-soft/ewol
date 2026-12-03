package org.atriasoft.ewol.widget;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.esignal.Signal;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Unset;

/**
 * ProgressBar widget displaying a progress value between 0 and 1.
 *
 * Signals emitted:
 * - signalValue: when the progress value changes
 */
public class ProgressBar extends Widget {
	private static final int DOT_RADIUS = 6;
	private static final int PADDING = 5;

	private final CompositingGC vectorialDraw = new CompositingGC();

	public Signal<Float> signalValue = new Signal<>();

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
		final Vector2f tmpMin = this.propertyMinSize.getPixel();
		this.minSize = new Vector2f(
				Math.max(tmpMin.x(), 40.0f),
				Math.max(tmpMin.y(), ProgressBar.DOT_RADIUS * 2.0f));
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

		final int barWidth = (int) (this.size.x() - PADDING * 2);
		final int barHeight = (int) (this.size.y() - PADDING * 2);
		final int filledWidth = (int) (barWidth * this.propertyValue);
		final float radius = Math.min(getStyle().number("border-radius", StyleState.NORMAL, 0.0f), barHeight * 0.5f);
		final Vector2f corner = new Vector2f(radius, radius);
		final Color border = getBorderColor();

		// The track, its frame, then the filled portion over it
		this.vectorialDraw.setPaintFillColor(getTrackColor());
		this.vectorialDraw.setPaintStrokeColor(border);
		this.vectorialDraw.setPaintStrokeWidth(border.a() > 0.0f ? 1.0f : 0.0f);
		this.vectorialDraw.addRectangle(new Vector2f(PADDING, PADDING), new Vector2f(barWidth, barHeight), corner);
		if (filledWidth > 0) {
			this.vectorialDraw.setPaintFillColor(getFillColor());
			this.vectorialDraw.setPaintStrokeWidth(0.0f);
			this.vectorialDraw.addRectangle(new Vector2f(PADDING, PADDING),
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
		this.signalValue.emit(this.propertyValue);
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
	public ProgressBar expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public ProgressBar expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public ProgressBar expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public ProgressBar fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public ProgressBar fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public ProgressBar fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public ProgressBar expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public ProgressBar expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public ProgressBar expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public ProgressBar gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public ProgressBar visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public ProgressBar minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public ProgressBar minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public ProgressBar minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public ProgressBar minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public ProgressBar maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public ProgressBar maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public ProgressBar maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public ProgressBar maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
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
