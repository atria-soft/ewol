package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.esignal.Signal;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Unset;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Slider widget allowing the user to select a value within a range.
 *
 * Signals emitted:
 * - signalValue: when the slider value changes (emits the new Float value)
 */
public class Slider extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(Slider.class);

	// Default dimensions
	private static final float DEFAULT_MIN_WIDTH = 150.0f;
	private static final float DEFAULT_TRACK_HEIGHT = 8.0f;
	private static final float DEFAULT_CURSOR_WIDTH = 20.0f;
	private static final float DEFAULT_CURSOR_HEIGHT = 20.0f;

	private static final float DEFAULT_MARKER_RADIUS = 3.0f;
	/** How far the focus ring goes around the cursor (the minimum height has room for it). */
	private static final float FOCUS_RING = 2.0f;

	private float propertyValue = 0.0f;
	/** The value last asked for, before it was clamped to the range: a new range applies it again. */
	private float requestedValue = 0.0f;

	public Signal<Float> signalValue = new Signal<>();

	// Element boundaries for hit detection
	private Vector2f overPositionStart = Vector2f.ZERO;
	private Vector2f overPositionStop = Vector2f.ZERO;
	private Vector2f overPositionSize = Vector2f.ZERO;

	private float propertyMinimum = 0.0f;
	private float propertyMaximum = 10.0f;
	private float propertyStep = 0.1f;

	// Customizable colors, Unset: the theme's ("Slider" style, same key names)
	private Color propertyTrackColor = Unset.COLOR;
	private Color propertyFillColor = Unset.COLOR;
	private Color propertyCursorColor = Unset.COLOR;
	private Color propertyCursorBorderColor = Unset.COLOR;
	private Color propertyMarkerColor = Unset.COLOR;

	// Customizable dimensions
	private final float propertyTrackHeight = DEFAULT_TRACK_HEIGHT;
	private final float propertyCursorWidth = DEFAULT_CURSOR_WIDTH;
	private final float propertyCursorHeight = DEFAULT_CURSOR_HEIGHT;
	private float propertyMarkerRadius = DEFAULT_MARKER_RADIUS;

	// Markers (points on the track)
	private List<Float> markers = new ArrayList<>();

	// Static track background (only regenerated on resize/style change)
	private final CompositingGC trackBackground = new CompositingGC();
	// Dynamic cursor and fill overlay (regenerated on each value change)
	private final CompositingGC cursorOverlay = new CompositingGC();

	// Cached size and colors to detect when track background needs regeneration
	private float cachedSizeX = -1;
	private float cachedSizeY = -1;
	private Color cachedTrackColor = null;
	private Color cachedMarkerColor = null;

	private boolean isDragging = false;

	private void invalidateTrackCache() {
		this.cachedSizeX = -1;
		this.cachedSizeY = -1;
	}

	private Color resolveColor(final Color explicit, final String key, final Color fallback) {
		if (Unset.isSet(explicit)) {
			return explicit;
		}
		return getStyle().color(key, getStyleState(), fallback);
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.isDragging) {
			state |= StyleState.PRESSED;
		}
		return state;
	}

	@Override
	protected void onGetFocus() {
		markToRedraw();
	}

	// ========================================================================
	// Keyboard and wheel
	// ========================================================================

	/**
	 * The change of an arrow key: the step, or a hundredth of the range when there is none.
	 */
	private float keyStep() {
		return this.propertyStep != 0.0f ? this.propertyStep : (this.propertyMaximum - this.propertyMinimum) / 100.0f;
	}

	/**
	 * Left/Down decrease, Right/Up increase by a step, PageDown/PageUp by a tenth of the range (at
	 * least a step), Home/End go to the minimum/maximum. A held key repeats.
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		final float page = Math.max(keyStep(), (this.propertyMaximum - this.propertyMinimum) / 10.0f);
		switch (event.type()) {
			case LEFT:
			case DOWN:
				setUserValue(this.propertyValue - keyStep());
				return true;
			case RIGHT:
			case UP:
				setUserValue(this.propertyValue + keyStep());
				return true;
			case PAGE_DOWN:
				setUserValue(this.propertyValue - page);
				return true;
			case PAGE_UP:
				setUserValue(this.propertyValue + page);
				return true;
			case START:
				setUserValue(this.propertyMinimum);
				return true;
			case END:
				setUserValue(this.propertyMaximum);
				return true;
			default:
				return false;
		}
	}

	/**
	 * The wheel over the slider, handled before the widgets around it (a ScrollView asks first): one
	 * step per notch, Shift for ten steps, only while the slider has the focus; otherwise the wheel is
	 * not taken and the ScrollView scrolls. Gale sends 5 for a notch up (the value goes up) and 4 for a
	 * notch down, as {@code NumberField} and the scrolled widgets read it.
	 */
	@Override
	public boolean systemEventInput(final InputSystem event) {
		final EventInput input = event.event();
		if (input.type() == KeyType.mouse && (input.inputId() == 4 || input.inputId() == 5)
				&& (input.status() == KeyStatus.down || input.status() == KeyStatus.up) && !isDisabled()
				&& isFocused()) {
			if (input.status() == KeyStatus.down) {
				float stepValue = this.propertyStep != 0.0f ? this.propertyStep : 1.0f;
				if (input.specialKey() != null && input.specialKey().getShift()) {
					stepValue *= 10.0f;
				}
				setUserValue(this.propertyValue + (input.inputId() == 5 ? stepValue : -stepValue));
			}
			return true;
		}
		return super.systemEventInput(event);
	}

	/**
	 * Default constructor.
	 */
	public Slider() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		setKeyboardRepeat(true);
		markToRedraw();
		setMouseLimit(1);
	}

	@Override
	public void calculateMinMaxSize() {
		super.calculateMinMaxSize();
		// Minimum size: width to fit cursor + some track, height to fit cursor
		final float minWidth = DEFAULT_MIN_WIDTH;
		final float minHeight = this.propertyCursorHeight + 4.0f;
		this.minSize = Vector2f.max(this.minSize, new Vector2f(minWidth, minHeight));
		checkMinSize();
		LOGGER.trace("min size = {}", this.minSize);
	}

	private boolean isInsideWidget(final Vector2f relPos) {
		return relPos.x() >= 0 && relPos.y() >= 0
				&& relPos.x() <= this.size.x() && relPos.y() <= this.size.y();
	}

	/**
	 * Calculate the value from a relative position.
	 * @param relPos The relative position of the cursor
	 * @return The calculated value
	 */
	private float calculateValueFromPosition(final Vector2f relPos) {
		final float sliderWidth = this.overPositionStop.x() - this.overPositionStart.x();
		if (sliderWidth <= 0) {
			return this.propertyMinimum;
		}
		final float percent = FMath.clamp((relPos.x() - this.overPositionStart.x()) / sliderWidth, 0.0f, 1.0f);
		float value = (this.propertyMaximum - this.propertyMinimum) * percent + this.propertyMinimum;
		if (this.propertyStep != 0.0f) {
			value += this.propertyStep * 0.5f;
		}
		return value;
	}

	@JsonProperty("maximum")
	@JacksonXmlProperty(isAttribute = true, localName = "maximum")
	public Float getMax() {
		return this.propertyMaximum;
	}

	public void setMax(final Float propertyMaximum) {
		if (Objects.equals(this.propertyMaximum, propertyMaximum)) {
			return;
		}
		this.propertyMaximum = propertyMaximum;
		updateValue(this.requestedValue);
	}

	@JsonProperty("minimum")
	@JacksonXmlProperty(isAttribute = true, localName = "minimum")
	public Float getMin() {
		return this.propertyMinimum;
	}

	public void setMin(final Float propertyMinimum) {
		if (Objects.equals(this.propertyMinimum, propertyMinimum)) {
			return;
		}
		this.propertyMinimum = propertyMinimum;
		updateValue(this.requestedValue);
	}

	@JsonProperty("step")
	@JacksonXmlProperty(isAttribute = true, localName = "step")
	public Float getStep() {
		return this.propertyStep;
	}

	public void setStep(final Float propertyStep) {
		if (Objects.equals(this.propertyStep, propertyStep)) {
			return;
		}
		this.propertyStep = propertyStep;
		updateValue(this.requestedValue);
	}

	@JsonProperty("value")
	@JacksonXmlProperty(isAttribute = true, localName = "value")
	public Float getValue() {
		return this.propertyValue;
	}

	/**
	 * Set the value from the code: the value asked for is kept, so a range or a step set afterwards applies it again
	 * ({@code value(50).range(0, 100)} gives 50, not the 10 of the default range).
	 * @param propertyValue The value (null: 0)
	 */
	public void setValue(final Float propertyValue) {
		this.requestedValue = propertyValue != null ? propertyValue : 0.0f;
		applyValue(this.requestedValue);
	}

	/**
	 * A value the user gave (keys, wheel, pointer): clamped to the range, then kept as it is: a range set later does
	 * not go back to a value asked for before.
	 */
	private void setUserValue(final float value) {
		applyValue(value);
		this.requestedValue = this.propertyValue;
	}

	private void applyValue(final float value) {
		final float oldValue = this.propertyValue;
		updateValue(value);
		if (oldValue != this.propertyValue) {
			this.signalValue.emit(this.propertyValue);
		}
	}

	// ========================================================================
	// Color properties
	// ========================================================================

	@JsonProperty("track-color")
	@JacksonXmlProperty(isAttribute = true, localName = "track-color")
	public Color getTrackColor() {
		return resolveColor(this.propertyTrackColor, "track-color", Color.GRAY);
	}

	public void setTrackColor(final Color color) {
		final Color next = color == null ? Unset.COLOR : color;
		if (this.propertyTrackColor == next) {
			return;
		}
		this.propertyTrackColor = next;
		invalidateTrackCache();
		markToRedraw();
	}

	@JsonProperty("fill-color")
	@JacksonXmlProperty(isAttribute = true, localName = "fill-color")
	public Color getFillColor() {
		return resolveColor(this.propertyFillColor, "fill-color", Color.BLUE);
	}

	public void setFillColor(final Color color) {
		final Color next = color == null ? Unset.COLOR : color;
		if (this.propertyFillColor == next) {
			return;
		}
		this.propertyFillColor = next;
		markToRedraw();
	}

	@JsonProperty("cursor-color")
	@JacksonXmlProperty(isAttribute = true, localName = "cursor-color")
	public Color getCursorColor() {
		return resolveColor(this.propertyCursorColor, "cursor-color", Color.WHITE);
	}

	public void setCursorColor(final Color color) {
		final Color next = color == null ? Unset.COLOR : color;
		if (this.propertyCursorColor == next) {
			return;
		}
		this.propertyCursorColor = next;
		markToRedraw();
	}

	@JsonProperty("cursor-border-color")
	@JacksonXmlProperty(isAttribute = true, localName = "cursor-border-color")
	public Color getCursorBorderColor() {
		return resolveColor(this.propertyCursorBorderColor, "cursor-border-color", Color.BLUE);
	}

	public void setCursorBorderColor(final Color color) {
		final Color next = color == null ? Unset.COLOR : color;
		if (this.propertyCursorBorderColor == next) {
			return;
		}
		this.propertyCursorBorderColor = next;
		markToRedraw();
	}

	@JsonProperty("marker-color")
	@JacksonXmlProperty(isAttribute = true, localName = "marker-color")
	public Color getMarkerColor() {
		return resolveColor(this.propertyMarkerColor, "marker-color", Color.GRAY);
	}

	public void setMarkerColor(final Color color) {
		final Color next = color == null ? Unset.COLOR : color;
		if (this.propertyMarkerColor == next) {
			return;
		}
		this.propertyMarkerColor = next;
		invalidateTrackCache();
		markToRedraw();
	}

	@JsonProperty("marker-radius")
	@JacksonXmlProperty(isAttribute = true, localName = "marker-radius")
	public float getMarkerRadius() {
		return this.propertyMarkerRadius;
	}

	public void setMarkerRadius(final float radius) {
		if (this.propertyMarkerRadius == radius) {
			return;
		}
		this.propertyMarkerRadius = radius;
		invalidateTrackCache();
		markToRedraw();
	}

	/**
	 * Get the list of marker values.
	 * @return the list of marker values
	 */
	public List<Float> getMarkers() {
		return new ArrayList<>(this.markers);
	}

	/**
	 * Set the list of marker values.
	 * @param markers the list of marker values
	 */
	public void setMarkers(final List<Float> markers) {
		this.markers = markers != null ? new ArrayList<>(markers) : new ArrayList<>();
		invalidateTrackCache();
		markToRedraw();
	}

	/**
	 * Add a marker at the specified value.
	 * @param value the value where to place the marker
	 */
	public void addMarker(final float value) {
		this.markers.add(value);
		invalidateTrackCache();
		markToRedraw();
	}

	/**
	 * Clear all markers.
	 */
	public void clearMarkers() {
		this.markers.clear();
		invalidateTrackCache();
		markToRedraw();
	}

	/**
	 * Draw markers on the track.
	 * @param trackStartX the X position where the track starts
	 * @param trackY the Y position of the track
	 * @param trackWidth the width of the track
	 */
	private void drawMarkers(final float trackStartX, final float trackY, final float trackWidth) {
		if (this.markers.isEmpty() || this.propertyMaximum == this.propertyMinimum) {
			return;
		}
		this.trackBackground.setPaintFillColor(getMarkerColor());
		final float trackCenterY = trackY + this.propertyTrackHeight * 0.5f;
		final float range = this.propertyMaximum - this.propertyMinimum;
		for (final Float markerValue : this.markers) {
			if (markerValue == null) {
				continue;
			}
			final float markerRatio = (markerValue - this.propertyMinimum) / range;
			if (markerRatio >= 0.0f && markerRatio <= 1.0f) {
				final float markerX = trackStartX + trackWidth * markerRatio;
				final Vector2f markerStart = new Vector2f(markerX - this.propertyMarkerRadius,
						trackCenterY - this.propertyMarkerRadius);
				final Vector2f markerStop = new Vector2f(markerX + this.propertyMarkerRadius,
						trackCenterY + this.propertyMarkerRadius);
				this.trackBackground.addRectangle(markerStart, markerStop, new Insets(0),
						new BorderRadius(this.propertyMarkerRadius));
			}
		}
	}

	/**
	 * Update the value, clamping it to min/max and applying step (no signal). The value asked for through the code is
	 * kept apart ({@link #setValue(Float)}): a range or a step set afterwards applies it again.
	 * @param requested The new value to set
	 */
	protected void updateValue(final float requested) {
		float newValue = FMath.clamp(requested, this.propertyMinimum, this.propertyMaximum);
		if (this.propertyStep != 0.0f) {
			final float steps = Math.round((newValue - this.propertyMinimum) / this.propertyStep);
			newValue = this.propertyMinimum + steps * this.propertyStep;
			newValue = FMath.clamp(newValue, this.propertyMinimum, this.propertyMaximum);
		}
		if (this.propertyValue == newValue) {
			return;
		}
		this.propertyValue = newValue;
		markToRedraw();
	}

	@Override
	public void onDraw() {
		this.trackBackground.draw();
		this.cursorOverlay.draw();
	}

	@Override
	public boolean onEventInput(final EventInput event) {
		final Vector2f relPos = relativePosition(event.pos());
		LOGGER.trace("Event on Input: {} relPos = {}", event, relPos);
		final boolean over = isInsideWidget(relPos);

		if (event.inputId() != 1) {
			return false;
		}

		switch (event.status()) {
			case down:
				if (over) {
					keepFocus();
					this.isDragging = true;
					markToRedraw();
					grabEvents();
					setUserValue(calculateValueFromPosition(relPos));
					return true;
				}
				break;

			case move:
				if (this.isDragging) {
					keepFocus();
					setUserValue(calculateValueFromPosition(relPos));
					return true;
				}
				break;

			case up:
				if (this.isDragging) {
					keepFocus();
					this.isDragging = false;
					markToRedraw();
					unGrabEvents();
					setUserValue(calculateValueFromPosition(relPos));
					return true;
				}
				break;

			case leave:
				// With event grab, leave should not fire during drag.
				// Safety fallback: if leave fires anyway (e.g. window exit),
				// stop the drag.
				if (this.isDragging) {
					this.isDragging = false;
					unGrabEvents();
				}
				break;

			default:
				break;
		}
		return false;
	}

	@Override
	protected void onLostFocus() {
		if (this.isDragging) {
			this.isDragging = false;
			unGrabEvents();
		}
		markToRedraw();
	}

	@Override
	public void onRegenerateDisplay() {
		if (!needRedraw()) {
			return;
		}

		// Calculate available size
		Vector2f sizeInsideRender = this.minSize;
		Vector2f delta = this.propertyGravity.gravityGenerateDelta(this.size.less(this.minSize));
		if (this.propertyFill.x()) {
			sizeInsideRender = sizeInsideRender.withX(this.size.x());
			delta = delta.withX(0.0f);
		}
		if (this.propertyFill.y()) {
			sizeInsideRender = sizeInsideRender.withY(this.size.y());
			delta = delta.withY(0.0f);
		}

		// Calculate track position (centered vertically, with padding for cursor)
		final float trackPaddingX = this.propertyCursorWidth * 0.5f;
		final float trackY = delta.y() + (sizeInsideRender.y() - this.propertyTrackHeight) * 0.5f;
		final float trackStartX = delta.x() + trackPaddingX;
		final float trackWidth = sizeInsideRender.x() - this.propertyCursorWidth;

		this.overPositionStart = new Vector2f(trackStartX, trackY);
		this.overPositionSize = new Vector2f(trackWidth, this.propertyTrackHeight);
		this.overPositionStop = this.overPositionStart.add(this.overPositionSize);

		// Only regenerate the track background if the size or its colors changed (theme, state)
		final Color trackColor = getTrackColor();
		final Color markerColor = getMarkerColor();
		if (this.size.x() != this.cachedSizeX || this.size.y() != this.cachedSizeY
				|| !trackColor.equals(this.cachedTrackColor) || !markerColor.equals(this.cachedMarkerColor)) {
			regenerateTrackBackground(trackStartX, trackY, trackWidth);
			this.cachedSizeX = this.size.x();
			this.cachedSizeY = this.size.y();
			this.cachedTrackColor = trackColor;
			this.cachedMarkerColor = markerColor;
		}

		// Always regenerate the cursor overlay (lightweight: fill + cursor)
		regenerateCursorOverlay(delta, sizeInsideRender, trackStartX, trackY, trackWidth);
	}

	private void regenerateTrackBackground(final float trackStartX, final float trackY, final float trackWidth) {
		this.trackBackground.clear();

		final float trackRadius = this.propertyTrackHeight * 0.5f;

		// Draw track background (unfilled portion)
		this.trackBackground.setPaintFillColor(getTrackColor());
		this.trackBackground.addRectangle(this.overPositionStart, this.overPositionStop, new Insets(0),
				new BorderRadius(trackRadius));

		// Draw markers
		drawMarkers(trackStartX, trackY, trackWidth);

		this.trackBackground.flush();
	}

	private void regenerateCursorOverlay(final Vector2f delta, final Vector2f sizeInsideRender,
			final float trackStartX, final float trackY, final float trackWidth) {
		this.cursorOverlay.clear();

		final float trackRadius = this.propertyTrackHeight * 0.5f;

		// Calculate the position ratio (0.0 to 1.0)
		float ratio = 0.0f;
		if (this.propertyMaximum != this.propertyMinimum) {
			ratio = (this.propertyValue - this.propertyMinimum) / (this.propertyMaximum - this.propertyMinimum);
		}

		// Draw filled portion of track
		if (ratio > 0.0f) {
			final float filledWidth = trackWidth * ratio;
			final Vector2f fillStop = new Vector2f(trackStartX + filledWidth, trackY + this.propertyTrackHeight);
			this.cursorOverlay.setPaintFillColor(getFillColor());
			this.cursorOverlay.addRectangle(this.overPositionStart, fillStop, new Insets(0),
					new BorderRadius(trackRadius, 0, 0, trackRadius));
		}

		// Draw cursor
		final float cursorX = trackStartX + trackWidth * ratio - this.propertyCursorWidth * 0.5f;
		final float cursorY = delta.y() + (sizeInsideRender.y() - this.propertyCursorHeight) * 0.5f;
		final Vector2f cursorStart = new Vector2f(cursorX, cursorY);
		final Vector2f cursorStop = cursorStart.add(this.propertyCursorWidth, this.propertyCursorHeight);
		final float cursorRadius = this.propertyCursorHeight * 0.5f;

		// The focus ring behind the cursor: the "focus-ring-color" of the focused state of the style
		if (isFocused()) {
			final Color ring = getStyle().color("focus-ring-color", getStyleState(), Color.NONE);
			if (ring.a() > 0.0f) {
				this.cursorOverlay.setPaintFillColor(ring);
				this.cursorOverlay.addRectangle(cursorStart.less(FOCUS_RING, FOCUS_RING),
						cursorStop.add(FOCUS_RING, FOCUS_RING), new Insets(0),
						new BorderRadius(cursorRadius + FOCUS_RING));
			}
		}

		// Cursor border
		this.cursorOverlay.setPaintFillColor(getCursorBorderColor());
		this.cursorOverlay.addRectangle(cursorStart, cursorStop, new Insets(0), new BorderRadius(cursorRadius));

		final float borderWidth = this.propertyCursorHeight * 0.15f;
		final Vector2f innerStart = cursorStart.add(borderWidth, borderWidth);
		final Vector2f innerStop = cursorStop.less(borderWidth, borderWidth);
		this.cursorOverlay.setPaintFillColor(getCursorColor());
		this.cursorOverlay.addRectangle(innerStart, innerStop, new Insets(0),
				new BorderRadius(cursorRadius - borderWidth));

		this.cursorOverlay.flush();
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new Slider with default settings.
	 * @return a new Slider
	 */
	public static Slider create() {
		return new Slider();
	}

	/**
	 * Fluent method to set minimum value.
	 * @param min the minimum value
	 * @return this slider for chaining
	 */
	public Slider min(final float min) {
		setMin(min);
		return this;
	}

	/**
	 * Fluent method to set maximum value.
	 * @param max the maximum value
	 * @return this slider for chaining
	 */
	public Slider max(final float max) {
		setMax(max);
		return this;
	}

	/**
	 * Fluent method to set value.
	 * @param value the value
	 * @return this slider for chaining
	 */
	public Slider value(final float value) {
		setValue(value);
		return this;
	}

	/**
	 * Fluent method to set step.
	 * @param step the step value
	 * @return this slider for chaining
	 */
	public Slider step(final float step) {
		setStep(step);
		return this;
	}

	/**
	 * Fluent method to set range (min and max).
	 * @param min the minimum value
	 * @param max the maximum value
	 * @return this slider for chaining
	 */
	public Slider range(final float min, final float max) {
		setMin(min);
		setMax(max);
		return this;
	}

	/**
	 * Fluent method to connect a value change callback.
	 * @param callback the callback to invoke on value change
	 * @return this slider for chaining
	 */
	public Slider onValueChange(final java.util.function.Consumer<Float> callback) {
		keepConnection(this.signalValue.connect(callback::accept));
		return this;
	}

	/**
	 * Fluent method to set track background color.
	 * @param color the track color
	 * @return this slider for chaining
	 */
	public Slider trackColor(final Color color) {
		setTrackColor(color);
		return this;
	}

	/**
	 * Fluent method to set filled portion color.
	 * @param color the fill color
	 * @return this slider for chaining
	 */
	public Slider fillColor(final Color color) {
		setFillColor(color);
		return this;
	}

	/**
	 * Fluent method to set cursor color.
	 * @param color the cursor color
	 * @return this slider for chaining
	 */
	public Slider cursorColor(final Color color) {
		setCursorColor(color);
		return this;
	}

	/**
	 * Fluent method to set cursor border color.
	 * @param color the cursor border color
	 * @return this slider for chaining
	 */
	public Slider cursorBorderColor(final Color color) {
		setCursorBorderColor(color);
		return this;
	}

	/**
	 * Fluent method to set marker color.
	 * @param color the marker color
	 * @return this slider for chaining
	 */
	public Slider markerColor(final Color color) {
		setMarkerColor(color);
		return this;
	}

	/**
	 * Fluent method to set marker radius.
	 * @param radius the marker radius
	 * @return this slider for chaining
	 */
	public Slider markerRadius(final float radius) {
		setMarkerRadius(radius);
		return this;
	}

	/**
	 * Fluent method to set markers from a list of values.
	 * @param values the marker values
	 * @return this slider for chaining
	 */
	public Slider markers(final List<Float> values) {
		setMarkers(values);
		return this;
	}

	/**
	 * Fluent method to set markers from varargs.
	 * @param values the marker values
	 * @return this slider for chaining
	 */
	public Slider markers(final float... values) {
		this.markers.clear();
		if (values != null) {
			for (final float value : values) {
				this.markers.add(value);
			}
		}
		invalidateTrackCache();
		markToRedraw();
		return this;
	}

	/**
	 * Fluent method to add a single marker.
	 * @param value the marker value
	 * @return this slider for chaining
	 */
	public Slider marker(final float value) {
		addMarker(value);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Slider tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Slider tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Slider expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public Slider expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public Slider expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public Slider fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public Slider fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public Slider fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public Slider expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public Slider expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public Slider expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public Slider gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public Slider visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Slider minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public Slider minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public Slider minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public Slider minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public Slider maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public Slider maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public Slider maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public Slider maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
		return this;
	}

	@Override
	public Slider focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Slider tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Slider style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Slider disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
