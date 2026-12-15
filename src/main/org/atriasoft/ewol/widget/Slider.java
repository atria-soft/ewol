package org.atriasoft.ewol.widget;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Unset;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A value in a range, chosen by dragging a cursor.
 * <pre>{@code
 * Slider.create().range(0, 100).value(50)
 *         .onChange(volume -> player.setVolume(volume));     // a double
 * }</pre>
 *
 * <p>Events, for the user only: {@link #CHANGE} ({@link #onChange}), when the user moves the slider (a drag, a click,
 * the keys, the wheel); {@link #CHANGE_END} ({@link #onChangeEnd}) when the pointer is released after a drag or a click
 * that changed the value, and after each step of a key or of the wheel. The setters never emit.</p>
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

	private double propertyValue = 0.0;
	/** The value last asked for, before it was clamped to the range: a new range applies it again. */
	private double requestedValue = 0.0;

	/** The user moved the slider (pointer, keys, wheel; never a setter): the new value. */
	public static final WidgetEvent<Double> CHANGE = WidgetEvent.of(Slider.class, "CHANGE");
	/** The user ended a change: released the pointer after a drag or a click that changed the value, or stepped a key. */
	public static final WidgetEvent<Double> CHANGE_END = WidgetEvent.of(Slider.class, "CHANGE_END");

	// Element boundaries for hit detection
	private Vector2f overPositionStart = Vector2f.ZERO;
	private Vector2f overPositionStop = Vector2f.ZERO;
	private Vector2f overPositionSize = Vector2f.ZERO;

	private double propertyMinimum = 0.0;
	private double propertyMaximum = 10.0;
	private double propertyStep = 0.1;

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
	private List<Double> markers = new ArrayList<>();

	// Static track background (only regenerated on resize/style change)
	private final CompositingGC trackBackground = new CompositingGC();
	// Dynamic cursor and fill overlay (regenerated on each value change)
	private final CompositingGC cursorOverlay = new CompositingGC();
	/** The cursor as drawn last, for its focus ring. */
	private Vector2f ringCursorStart = Vector2f.ZERO;
	private Vector2f ringCursorStop = Vector2f.ZERO;
	private float ringCursorRadius = 0.0f;

	// Cached size and colors to detect when track background needs regeneration
	private float cachedSizeX = -1;
	private float cachedSizeY = -1;
	private Color cachedTrackColor = null;
	private Color cachedMarkerColor = null;

	private boolean isDragging = false;
	/** The user changed the value since the drag or the step began: {@link #CHANGE_END} is due at its end. */
	private boolean changedByUser = false;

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
	protected boolean hidesFocusRingOnPointer() {
		return true;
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
		requestRedraw();
	}

	// ========================================================================
	// Keyboard and wheel
	// ========================================================================

	/**
	 * The change of an arrow key: the step, or a hundredth of the range when there is none.
	 */
	private double keyStep() {
		return this.propertyStep != 0.0 ? this.propertyStep : (this.propertyMaximum - this.propertyMinimum) / 100.0;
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
		final double page = Math.max(keyStep(), (this.propertyMaximum - this.propertyMinimum) / 10.0);
		switch (event.type()) {
			case LEFT:
			case DOWN:
				stepByUser(this.propertyValue - keyStep());
				return true;
			case RIGHT:
			case UP:
				stepByUser(this.propertyValue + keyStep());
				return true;
			case PAGE_DOWN:
				stepByUser(this.propertyValue - page);
				return true;
			case PAGE_UP:
				stepByUser(this.propertyValue + page);
				return true;
			case START:
				stepByUser(this.propertyMinimum);
				return true;
			case END:
				stepByUser(this.propertyMaximum);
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
	protected boolean systemEventInput(final InputSystem event) {
		final EventInput input = event.event();
		if (input.type() == KeyType.mouse && (input.inputId() == 4 || input.inputId() == 5)
				&& (input.status() == KeyStatus.down || input.status() == KeyStatus.up) && !isDisabled()
				&& isFocused()) {
			if (input.status() == KeyStatus.down) {
				double stepValue = this.propertyStep != 0.0 ? this.propertyStep : 1.0;
				if (input.specialKey() != null && input.specialKey().getShift()) {
					stepValue *= 10.0;
				}
				stepByUser(this.propertyValue + (input.inputId() == 5 ? stepValue : -stepValue));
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
		requestRedraw();
		setMaxClickCount(1);
	}

	@Override
	protected void measure() {
		super.measure();
		// Minimum size: width to fit cursor + some track, height to fit cursor
		final float minWidth = px(DEFAULT_MIN_WIDTH);
		final float minHeight = px(this.propertyCursorHeight) + px(4.0f);
		this.minSize = Vector2f.max(this.minSize, new Vector2f(minWidth, minHeight));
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
	private double calculateValueFromPosition(final Vector2f relPos) {
		final float sliderWidth = this.overPositionStop.x() - this.overPositionStart.x();
		if (sliderWidth <= 0) {
			return this.propertyMinimum;
		}
		final float percent = FMath.clamp((relPos.x() - this.overPositionStart.x()) / sliderWidth, 0.0f, 1.0f);
		double value = (this.propertyMaximum - this.propertyMinimum) * percent + this.propertyMinimum;
		if (this.propertyStep != 0.0) {
			value += this.propertyStep * 0.5;
		}
		return value;
	}

	private static void checkNumber(final String call, final double value) {
		if (Double.isNaN(value) || Double.isInfinite(value)) {
			throw new IllegalArgumentException("Slider." + call + "(" + value + "): give a finite number");
		}
	}

	/**
	 * @return the maximum (10 by default)
	 */
	public double getMax() {
		return this.propertyMaximum;
	}

	/**
	 * Set the maximum, from the code: the value asked for is applied again in the new range, without {@link #CHANGE}.
	 * While the minimum is above the maximum (one of them set, the other one not yet), the value stays at the minimum;
	 * give both at once with {@link #range(double, double)}.
	 * @param max the maximum
	 * @throws IllegalArgumentException for a value that is not a finite number
	 */
	public void setMax(final double max) {
		checkNumber("setMax", max);
		this.propertyMaximum = max;
		updateValue(this.requestedValue);
	}

	/**
	 * @return the minimum (0 by default)
	 */
	public double getMin() {
		return this.propertyMinimum;
	}

	/**
	 * Set the minimum, from the code: the value asked for is applied again in the new range, without {@link #CHANGE}
	 * (see {@link #setMax(double)}).
	 * @param min the minimum
	 * @throws IllegalArgumentException for a value that is not a finite number
	 */
	public void setMin(final double min) {
		checkNumber("setMin", min);
		this.propertyMinimum = min;
		updateValue(this.requestedValue);
	}

	/**
	 * Set the range, from the code: the value asked for is applied again in it, without {@link #CHANGE}.
	 * @param min the minimum
	 * @param max the maximum
	 * @throws IllegalArgumentException for a value that is not a finite number, or a minimum above the maximum
	 */
	public void setRange(final double min, final double max) {
		checkNumber("setRange", min);
		checkNumber("setRange", max);
		if (min > max) {
			throw new IllegalArgumentException("Slider.setRange(" + min + ", " + max + "): the minimum is above the maximum");
		}
		this.propertyMinimum = min;
		this.propertyMaximum = max;
		updateValue(this.requestedValue);
	}

	/**
	 * @return the step (0.1 by default; 0: any value)
	 */
	public double getStep() {
		return this.propertyStep;
	}

	/**
	 * Set the step the value snaps to, counted from the minimum, from the code (no {@link #CHANGE}).
	 * @param step the step, 0 for any value
	 * @throws IllegalArgumentException for a negative step, or one that is not a finite number
	 */
	public void setStep(final double step) {
		checkNumber("setStep", step);
		if (step < 0.0) {
			throw new IllegalArgumentException("Slider.setStep(" + step + "): give a step of 0 (any value) or more");
		}
		this.propertyStep = step;
		updateValue(this.requestedValue);
	}

	/**
	 * @return the value, in the range and on a step
	 */
	public double getValue() {
		return this.propertyValue;
	}

	/**
	 * Set the value from the code ({@link #CHANGE} is not emitted): the value asked for is kept, so a range or a step
	 * set afterwards applies it again ({@code value(50).range(0, 100)} gives 50, not the 10 of the default range).
	 * @param value the value
	 * @throws IllegalArgumentException for a value that is not a finite number
	 */
	public void setValue(final double value) {
		checkNumber("setValue", value);
		this.requestedValue = value;
		updateValue(value);
	}

	/**
	 * A value the user gave (keys, wheel, pointer): clamped to the range, then kept as it is: a range set later does
	 * not go back to a value asked for before. {@link #CHANGE} is emitted when the value changed.
	 */
	private void setUserValue(final double value) {
		final double oldValue = this.propertyValue;
		updateValue(value);
		this.requestedValue = this.propertyValue;
		if (oldValue != this.propertyValue) {
			this.changedByUser = true;
			emit(CHANGE, this.propertyValue);
		}
	}

	/**
	 * A step of a key or of the wheel: a change of its own, ended at once. During a drag it is part of the drag (the
	 * pointer is still down): only the value is set, and the release ends the whole change, once.
	 */
	private void stepByUser(final double value) {
		if (this.isDragging) {
			setUserValue(value);
			return;
		}
		this.changedByUser = false;
		setUserValue(value);
		endChange();
	}

	/** Emit {@link #CHANGE_END} when the user changed the value since the change began. */
	private void endChange() {
		if (this.changedByUser) {
			this.changedByUser = false;
			emit(CHANGE_END, this.propertyValue);
		}
	}

	/** End a drag: the events are given back and {@link #CHANGE_END} is emitted when the value changed. */
	private void endDrag() {
		this.isDragging = false;
		unGrabEvents();
		requestRedraw();
		endChange();
	}

	// ========================================================================
	// Color properties
	// ========================================================================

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
		requestRedraw();
	}

	public Color getFillColor() {
		return resolveColor(this.propertyFillColor, "fill-color", Color.BLUE);
	}

	public void setFillColor(final Color color) {
		final Color next = color == null ? Unset.COLOR : color;
		if (this.propertyFillColor == next) {
			return;
		}
		this.propertyFillColor = next;
		requestRedraw();
	}

	public Color getCursorColor() {
		return resolveColor(this.propertyCursorColor, "cursor-color", Color.WHITE);
	}

	public void setCursorColor(final Color color) {
		final Color next = color == null ? Unset.COLOR : color;
		if (this.propertyCursorColor == next) {
			return;
		}
		this.propertyCursorColor = next;
		requestRedraw();
	}

	public Color getCursorBorderColor() {
		return resolveColor(this.propertyCursorBorderColor, "cursor-border-color", Color.BLUE);
	}

	public void setCursorBorderColor(final Color color) {
		final Color next = color == null ? Unset.COLOR : color;
		if (this.propertyCursorBorderColor == next) {
			return;
		}
		this.propertyCursorBorderColor = next;
		requestRedraw();
	}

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
		requestRedraw();
	}

	public float getMarkerRadius() {
		return this.propertyMarkerRadius;
	}

	public void setMarkerRadius(final float radius) {
		if (this.propertyMarkerRadius == radius) {
			return;
		}
		this.propertyMarkerRadius = radius;
		invalidateTrackCache();
		requestRedraw();
	}

	/**
	 * Get the list of marker values.
	 * @return the list of marker values
	 */
	public List<Double> getMarkers() {
		return new ArrayList<>(this.markers);
	}

	/**
	 * Set the list of marker values.
	 * @param markers the list of marker values
	 */
	public void setMarkers(final List<Double> markers) {
		this.markers = markers != null ? new ArrayList<>(markers) : new ArrayList<>();
		invalidateTrackCache();
		requestRedraw();
	}

	/**
	 * Add a marker at the specified value.
	 * @param value the value where to place the marker
	 */
	public void addMarker(final double value) {
		this.markers.add(value);
		invalidateTrackCache();
		requestRedraw();
	}

	/**
	 * Clear all markers.
	 */
	public void clearMarkers() {
		this.markers.clear();
		invalidateTrackCache();
		requestRedraw();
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
		final float trackCenterY = trackY + px(this.propertyTrackHeight) * 0.5f;
		final double range = this.propertyMaximum - this.propertyMinimum;
		for (final Double markerValue : this.markers) {
			if (markerValue == null) {
				continue;
			}
			final float markerRatio = (float) ((markerValue - this.propertyMinimum) / range);
			if (markerRatio >= 0.0f && markerRatio <= 1.0f) {
				final float markerX = trackStartX + trackWidth * markerRatio;
				final Vector2f markerStart = new Vector2f(markerX - px(this.propertyMarkerRadius),
						trackCenterY - px(this.propertyMarkerRadius));
				final Vector2f markerStop = new Vector2f(markerX + px(this.propertyMarkerRadius),
						trackCenterY + px(this.propertyMarkerRadius));
				this.trackBackground.addRectangle(markerStart, markerStop.less(markerStart), new Insets(0),
						new BorderRadius(px(this.propertyMarkerRadius)));
			}
		}
	}

	/**
	 * Update the value, clamping it to min/max and applying step (no event). The value asked for through the code is
	 * kept apart ({@link #setValue(double)}): a range or a step set afterwards applies it again. While the minimum is
	 * above the maximum, the value is the minimum.
	 * @param requested The new value to set
	 */
	protected void updateValue(final double requested) {
		double newValue = Math.max(this.propertyMinimum, Math.min(this.propertyMaximum, requested));
		if (this.propertyStep != 0.0) {
			final long steps = Math.round((newValue - this.propertyMinimum) / this.propertyStep);
			// in decimal, so that 3 steps of 0.1 from 0 give 0.3 (not 0.30000000000000004)
			newValue = BigDecimal.valueOf(this.propertyMinimum)
					.add(BigDecimal.valueOf(this.propertyStep).multiply(BigDecimal.valueOf(steps))).doubleValue();
			newValue = Math.max(this.propertyMinimum, Math.min(this.propertyMaximum, newValue));
		}
		if (this.propertyValue == newValue) {
			return;
		}
		this.propertyValue = newValue;
		requestRedraw();
	}

	@Override
	protected void onDraw() {
		this.trackBackground.draw();
		this.cursorOverlay.draw();
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f relPos = relativePosition(event.pos());
		LOGGER.trace("Event on Input: {} relPos = {}", event, relPos);
		final boolean over = isInsideWidget(relPos);

		if (event.inputId() != 1) {
			return false;
		}

		switch (event.status()) {
			case down:
				if (over) {
					requestFocus(FocusCause.POINTER);
					this.isDragging = true;
					this.changedByUser = false;
					requestRedraw();
					grabEvents();
					setUserValue(calculateValueFromPosition(relPos));
					return true;
				}
				break;

			case move:
				if (this.isDragging) {
					requestFocus(FocusCause.POINTER);
					setUserValue(calculateValueFromPosition(relPos));
					return true;
				}
				break;

			case up:
				if (this.isDragging) {
					requestFocus(FocusCause.POINTER);
					setUserValue(calculateValueFromPosition(relPos));
					endDrag();
					return true;
				}
				break;

			case leave:
				// With event grab, leave should not fire during drag.
				// Safety fallback: if leave fires anyway (e.g. window exit),
				// stop the drag.
				if (this.isDragging) {
					endDrag();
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
			endDrag();
		}
		requestRedraw();
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}

		// Calculate available size
		// the track spans the whole size the layout gave (longer when the slider grows or stretches)
		final Vector2f sizeInsideRender = this.size;
		final Vector2f delta = Vector2f.ZERO;

		// Calculate track position (centered vertically, with padding for cursor)
		final float trackPaddingX = px(this.propertyCursorWidth) * 0.5f;
		final float trackY = delta.y() + (sizeInsideRender.y() - px(this.propertyTrackHeight)) * 0.5f;
		final float trackStartX = delta.x() + trackPaddingX;
		final float trackWidth = sizeInsideRender.x() - px(this.propertyCursorWidth);

		this.overPositionStart = new Vector2f(trackStartX, trackY);
		this.overPositionSize = new Vector2f(trackWidth, px(this.propertyTrackHeight));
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

		final float trackRadius = px(this.propertyTrackHeight) * 0.5f;

		// Draw track background (unfilled portion)
		this.trackBackground.setPaintFillColor(getTrackColor());
		this.trackBackground.addRectangle(this.overPositionStart, this.overPositionStop.less(this.overPositionStart), new Insets(0),
				new BorderRadius(trackRadius));

		// Draw markers
		drawMarkers(trackStartX, trackY, trackWidth);

		this.trackBackground.flush();
	}

	/** The focus ring of the theme around the cursor (the outline keys of the focused state, as a box). */
	@Override
	protected void onRegenerateFocusRing(final CompositingGC target) {
		drawFocusRing(target, this.ringCursorStart, this.ringCursorStop, new BorderRadius(this.ringCursorRadius));
	}

	private void regenerateCursorOverlay(final Vector2f delta, final Vector2f sizeInsideRender,
			final float trackStartX, final float trackY, final float trackWidth) {
		this.cursorOverlay.clear();

		final float trackRadius = px(this.propertyTrackHeight) * 0.5f;

		// Calculate the position ratio (0.0 to 1.0)
		float ratio = 0.0f;
		if (this.propertyMaximum != this.propertyMinimum) {
			ratio = (float) ((this.propertyValue - this.propertyMinimum) / (this.propertyMaximum - this.propertyMinimum));
		}

		// Draw filled portion of track
		if (ratio > 0.0f) {
			final float filledWidth = trackWidth * ratio;
			final Vector2f fillStop = new Vector2f(trackStartX + filledWidth, trackY + px(this.propertyTrackHeight));
			this.cursorOverlay.setPaintFillColor(getFillColor());
			this.cursorOverlay.addRectangle(this.overPositionStart, fillStop.less(this.overPositionStart), new Insets(0),
					new BorderRadius(trackRadius, 0, 0, trackRadius));
		}

		// Draw cursor
		final float cursorX = trackStartX + trackWidth * ratio - px(this.propertyCursorWidth) * 0.5f;
		final float cursorY = delta.y() + (sizeInsideRender.y() - px(this.propertyCursorHeight)) * 0.5f;
		final Vector2f cursorStart = new Vector2f(cursorX, cursorY);
		final Vector2f cursorStop = cursorStart.add(px(this.propertyCursorWidth), px(this.propertyCursorHeight));
		final float cursorRadius = px(this.propertyCursorHeight) * 0.5f;

		// The focus: a halo behind the cursor ("focus-ring-color", none in the stock themes); the focus ring of the
		// theme around it is drawn on the ring layer (onRegenerateFocusRing)
		this.ringCursorStart = cursorStart;
		this.ringCursorStop = cursorStop;
		this.ringCursorRadius = cursorRadius;
		if (isFocusRingShown()) {
			final Color halo = getStyle().color("focus-ring-color", getStyleState(), Color.NONE);
			if (halo.a() > 0.0f) {
				this.cursorOverlay.setPaintFillColor(halo);
				final Vector2f haloStart = cursorStart.less(px(FOCUS_RING), px(FOCUS_RING));
				this.cursorOverlay.addRectangle(haloStart, cursorStop.add(px(FOCUS_RING), px(FOCUS_RING)).less(haloStart), new Insets(0),
						new BorderRadius(cursorRadius + px(FOCUS_RING)));
			}
		}

		// Cursor border
		this.cursorOverlay.setPaintFillColor(getCursorBorderColor());
		this.cursorOverlay.addRectangle(cursorStart, cursorStop.less(cursorStart), new Insets(0), new BorderRadius(cursorRadius));

		final float borderWidth = px(this.propertyCursorHeight) * 0.15f;
		final Vector2f innerStart = cursorStart.add(borderWidth, borderWidth);
		final Vector2f innerStop = cursorStop.less(borderWidth, borderWidth);
		this.cursorOverlay.setPaintFillColor(getCursorColor());
		this.cursorOverlay.addRectangle(innerStart, innerStop.less(innerStart), new Insets(0),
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
	public Slider min(final double min) {
		setMin(min);
		return this;
	}

	/**
	 * Fluent method to set maximum value.
	 * @param max the maximum value
	 * @return this slider for chaining
	 */
	public Slider max(final double max) {
		setMax(max);
		return this;
	}

	/**
	 * Fluent method to set value.
	 * @param value the value
	 * @return this slider for chaining
	 */
	public Slider value(final double value) {
		setValue(value);
		return this;
	}

	/**
	 * Fluent method to set step.
	 * @param step the step value
	 * @return this slider for chaining
	 */
	public Slider step(final double step) {
		setStep(step);
		return this;
	}

	/**
	 * Fluent method to set range (min and max).
	 * @param min the minimum value
	 * @param max the maximum value
	 * @return this slider for chaining
	 */
	public Slider range(final double min, final double max) {
		setRange(min, max);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called for each change the user makes, with the new value. It lives as long as
	 * the widget, with nothing to keep; {@code subscribe(CHANGE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Slider onChange(final Consumer<Double> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE_END}, called when the user ends a change (the pointer released after a drag or a
	 * click, a key or a wheel step), with the value. It lives as long as the widget.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Slider onChangeEnd(final Consumer<Double> listener) {
		subscribe(CHANGE_END, listener);
		return this;
	}

	/** @return whether the pointer holds the cursor (a drag is running) */
	public boolean isDragging() {
		return this.isDragging;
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
	public Slider markers(final List<Double> values) {
		setMarkers(values);
		return this;
	}

	/**
	 * Fluent method to set markers from varargs.
	 * @param values the marker values
	 * @return this slider for chaining
	 */
	public Slider markers(final double... values) {
		this.markers.clear();
		if (values != null) {
			for (final double value : values) {
				this.markers.add(value);
			}
		}
		invalidateTrackCache();
		requestRedraw();
		return this;
	}

	/**
	 * Fluent method to add a single marker.
	 * @param value the marker value
	 * @return this slider for chaining
	 */
	public Slider marker(final double value) {
		addMarker(value);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Slider onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Slider onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Slider id(final String id) {
		super.id(id);
		return this;
	}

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
	public Slider shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Slider visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Slider grow() {
		super.grow();
		return this;
	}

	@Override
	public Slider grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Slider stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Slider stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Slider align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Slider minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Slider minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Slider minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Slider maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Slider maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Slider maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Slider width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Slider height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Slider widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Slider heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Slider clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Slider clearMaxSize() {
		super.clearMaxSize();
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

	@Override
	public Slider cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
