package org.atriasoft.ewol.widget;

import java.util.function.Consumer;
import java.util.function.DoubleFunction;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.FontFamily;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A dial for an angle: a ring with a handle on it, and the value in the middle. The user drags the handle round the ring,
 * or clicks the ring to put the handle there; the keyboard steps it.
 * <pre>{@code
 * AngleSlider.create().step(15).value(90).onChange(degrees -> light.setDirection(degrees));
 * AngleSlider.create().range(0, 270).startAngle(225).valueFormat(v -> Math.round(v) + " deg");   // a gauge
 * }</pre>
 *
 * <p>The value is in degrees, from the {@code min} to the {@code max} (0 to 360 by default, a span of 360 at most).
 * It sits on the ring at the {@code startAngle} for the min (degrees clockwise from the top, 0 by default: the top) and
 * grows in the {@link AngleDirection} (clockwise by default). A span of 360 wraps: the arrow keys go from the max back
 * to the min, and the pointer goes round the dial without a stop; a smaller span is a gauge, with a gap of the ring
 * that no value uses, and the value stops at its ends (the pointer in the gap goes to the nearest end). With a
 * {@code step} (0 for none) the value snaps to {@code min + n * step}: a value is wrapped (or cut) into the range first,
 * then put on that grid, so it never leaves it. A {@code max} off the grid ({@code 0..360} by 7, {@code 0..100} by 30)
 * is a value of its own, the ends are always reachable: on a gauge, a point nearer to the max than to the last point of
 * the grid snaps to the max; on a whole dial the max is the min again, and the grid does not go round it (357, then the
 * min). The arrow keys go one step, the same distance up and down: up from the last grid point stops at the max, down
 * from the min goes to the last grid point (a whole dial), and a gauge stays at its ends.</p>
 *
 * <p>Keyboard (the dial is a tab stop): Left and Down take a step off the value, Right and Up add one (1 degree when there
 * is no step), PageDown and PageUp take a larger one (a twelfth of the span, in whole steps), Home goes to the min and End
 * to the max. A disabled dial answers nothing.</p>
 *
 * <p>Events, for the user only: {@link #CHANGE} ({@link #onChange}) at each change of the value, a drag included;
 * {@link #CHANGE_END} ({@link #onChangeEnd}) when the pointer is released after a drag or a click that changed it, and
 * after each step of a key. {@link #setValue(double)} and the other setters never emit.</p>
 *
 * <p>Theme ({@code AngleSlider} style, a box: its {@code border-radius} 999 makes the focus ring round):
 * {@code size} (the diameter), {@code ring-width}, {@code handle-size}, {@code font-size}, {@code track-color},
 * {@code arc-color}, {@code handle-color}, {@code handle-border-color}, {@code handle-border-width} (2),
 * {@code label-color}.</p>
 */
public final class AngleSlider extends AbstractBox {
	/** The user changed the value (a drag, a click, a key): the new value, in degrees. */
	public static final WidgetEvent<Double> CHANGE = WidgetEvent.of(AngleSlider.class, "CHANGE");
	/** The user ended a change: released the pointer after a drag or a click that changed the value, or stepped a key. */
	public static final WidgetEvent<Double> CHANGE_END = WidgetEvent.of(AngleSlider.class, "CHANGE_END");

	private static final float DEFAULT_SIZE = 96.0f;
	private static final float DEFAULT_RING_WIDTH = 6.0f;
	private static final float DEFAULT_HANDLE_SIZE = 18.0f;
	private static final float DEFAULT_HANDLE_BORDER = 2.0f;
	private static final float DEFAULT_FONT_SIZE = 16.0f;
	private static final double EPSILON = 1e-9;

	private final CompositingGC dial = new CompositingGC();
	private final CompositingText textDraw = new CompositingText();
	private double min = 0.0;
	private double max = 360.0;
	private double value = 0.0;
	private double step = 0.0;
	private double startAngle = 0.0;
	private AngleDirection direction = AngleDirection.CLOCKWISE;
	private boolean showValue = true;
	private DoubleFunction<String> valueFormat = null;
	private boolean dragging = false;
	private boolean changedByUser = false;

	/** A dial of 0 to 360 degrees, at 0 at the top, clockwise. */
	public AngleSlider() {
		setMaxClickCount(1);
		setFocusable(true);
		setTabStop(true);
	}

	/**
	 * Create a dial of 0 to 360 degrees.
	 * @return a new dial
	 */
	public static AngleSlider create() {
		return new AngleSlider();
	}

	// ========================================================================
	// The angle: pure maths, no drawing
	// ========================================================================

	/**
	 * The angle of a point round the center of a dial, as a compass gives it.
	 * @param dx the offset to the right of the center
	 * @param dy the offset above the center (the y of ewol grows up)
	 * @return degrees clockwise from the top, 0 (included) to 360 (excluded); 0 for the center itself
	 */
	public static double compassAngle(final double dx, final double dy) {
		final double degrees = Math.toDegrees(Math.atan2(dx, dy));
		return degrees < 0.0 ? degrees + 360.0 : degrees;
	}

	private static double mod(final double value, final double span) {
		final double rest = value % span;
		return rest < 0.0 ? rest + span : rest;
	}

	/** @return whether the range covers the whole dial, so that the value wraps */
	public boolean isWrapping() {
		return this.max - this.min >= 360.0 - EPSILON;
	}

	/**
	 * A value of the dial: wrapped into the range first (a whole dial; the max itself stays) or cut to it (a gauge), then
	 * put on the grid {@code min + n * step}. The ends are always values: on a whole dial the point where the grid meets
	 * the max again is the min; on a gauge the max is a value even when it is off the grid, and the point of the gauge
	 * nearer to it than to the last point of the grid goes to it.
	 */
	private double snap(final double raw) {
		final double span = this.max - this.min;
		if (isWrapping()) {
			if (Math.abs(raw - this.max) < EPSILON) {
				return this.max;
			}
			final double offset = mod(raw - this.min, span);
			if (this.step <= 0.0) {
				return this.min + offset;
			}
			final double onGrid = Math.round(offset / this.step) * this.step;
			// the end of the dial is the min again: the grid does not go round it
			if (onGrid >= span - EPSILON || Math.abs(offset - span) < Math.abs(offset - onGrid)) {
				return this.min;
			}
			return this.min + onGrid;
		}
		final double clamped = Math.max(this.min, Math.min(this.max, raw));
		if (this.step <= 0.0) {
			return clamped;
		}
		final double lastOnGrid = this.min + Math.floor(span / this.step + EPSILON) * this.step;
		final double onGrid = Math.min(lastOnGrid, this.min + Math.round((clamped - this.min) / this.step) * this.step);
		return Math.abs(this.max - clamped) < Math.abs(onGrid - clamped) ? this.max : onGrid;
	}

	/** The last point of the grid under the max (the max itself when it is on the grid, a step under it otherwise). */
	private double lastGridPoint() {
		final double span = this.max - this.min;
		return this.min + (Math.ceil(span / this.step - EPSILON) - 1.0) * this.step;
	}

	/**
	 * The value a key moves to: a step (or a page) up or down from the value, the same distance both ways. The value
	 * stops at the ends: a whole dial stops at the max when it goes up past it, and at the min when it goes down past it,
	 * and wraps from there; a gauge stays at its ends. A max off the grid is a stop of its own, a step from the last grid
	 * point whatever the way.
	 */
	private double stepped(final boolean up, final double amount) {
		final double count = this.step > 0.0 ? Math.max(1.0, Math.round(amount / this.step)) : 0.0;
		double target;
		if (this.step > 0.0) {
			final double position = (this.value - this.min) / this.step;
			target = this.min + (up ? Math.floor(position + EPSILON) + count : Math.ceil(position - EPSILON) - count) * this.step;
		} else {
			target = this.value + (up ? amount : -amount);
		}
		final boolean wraps = isWrapping();
		if (up) {
			if (target <= this.max + EPSILON) {
				return snap(Math.min(target, this.max));
			}
			if (this.value < this.max - EPSILON) {
				return this.max;
			}
			// at the max already: a gauge stays, a whole dial goes on from the min
			return wraps ? snap(this.step > 0.0 ? this.min + count * this.step : this.min + amount) : this.max;
		}
		if (target >= this.min - EPSILON) {
			return snap(Math.max(target, this.min));
		}
		if (this.value > this.min + EPSILON) {
			return this.min;
		}
		if (!wraps) {
			return this.min;
		}
		return snap(this.step > 0.0 ? lastGridPoint() - (count - 1.0) * this.step : this.max - amount);
	}

	/**
	 * The value a point of the dial stands for, snapped and in the range.
	 * @param dx the offset to the right of the center of the dial
	 * @param dy the offset above the center
	 * @return the value, in degrees
	 */
	public double valueAt(final double dx, final double dy) {
		final double compass = compassAngle(dx, dy);
		final double turned = this.direction == AngleDirection.CLOCKWISE ? compass - this.startAngle : this.startAngle - compass;
		final double offset = mod(turned, 360.0);
		final double span = this.max - this.min;
		if (offset <= span || isWrapping()) {
			return snap(this.min + offset);
		}
		// in the gap of a gauge: the nearest end
		return (offset - span) < (360.0 - offset) ? this.max : this.min;
	}

	/**
	 * Where a value is on the ring.
	 * @param degrees a value
	 * @return the angle on the dial, in degrees clockwise from the top (before any wrap into 0 to 360)
	 */
	public double compassAngleOf(final double degrees) {
		final double offset = degrees - this.min;
		return this.startAngle + (this.direction == AngleDirection.CLOCKWISE ? offset : -offset);
	}

	// ========================================================================
	// Properties (the setters never emit)
	// ========================================================================

	/** @return the value, in degrees */
	public double getValue() {
		return this.value;
	}

	/** @return the least value */
	public double getMin() {
		return this.min;
	}

	/** @return the greatest value */
	public double getMax() {
		return this.max;
	}

	/** @return the snap step (0 for none) */
	public double getStep() {
		return this.step;
	}

	/** @return where the min sits on the ring, degrees clockwise from the top */
	public double getStartAngle() {
		return this.startAngle;
	}

	/** @return the way the value grows round the dial */
	public AngleDirection getDirection() {
		return this.direction;
	}

	/** @return whether the value is written in the middle */
	public boolean isShowValue() {
		return this.showValue;
	}

	/** @return whether the pointer holds the handle */
	public boolean isDragging() {
		return this.dragging;
	}

	/**
	 * The text of the value in the middle, as it is shown.
	 * @return the formatter's text, or the value in degrees ("90°", "22.5°")
	 */
	public String getValueText() {
		if (this.valueFormat != null) {
			final String text = this.valueFormat.apply(this.value);
			return text == null ? "" : text;
		}
		final double rounded = Math.round(this.value * 10.0) / 10.0;
		return (rounded == Math.rint(rounded) ? Long.toString((long) rounded) : Double.toString(rounded)) + "°";
	}

	/**
	 * Set the value, from the code (no event): it snaps to the step and is wrapped or cut to the range.
	 * @param degrees the value
	 */
	public void setValue(final double degrees) {
		final double next = snap(degrees);
		if (next == this.value) {
			return;
		}
		this.value = next;
		requestRedraw();
	}

	/**
	 * Set the range, from the code (no event): at most 360 degrees; the value is brought into it.
	 * @param min the least value
	 * @param max the greatest value, above the min and at most 360 above it
	 * @throws IllegalArgumentException when the max is not above the min, or the span is more than 360
	 */
	public void setRange(final double min, final double max) {
		if (!(max > min) || max - min > 360.0 + EPSILON) {
			throw new IllegalArgumentException("AngleSlider range: " + min + " to " + max + " must be a span of 0 to 360 degrees");
		}
		this.min = min;
		this.max = max;
		this.value = snap(this.value);
		requestRedraw();
	}

	/**
	 * Set the snap step, from the code (no event).
	 * @param step the step in degrees, 0 for none
	 * @throws IllegalArgumentException when it is negative
	 */
	public void setStep(final double step) {
		if (step < 0.0) {
			throw new IllegalArgumentException("AngleSlider step: " + step + " is negative");
		}
		this.step = step;
		this.value = snap(this.value);
		requestRedraw();
	}

	/**
	 * Set where the min sits on the ring, from the code (no event).
	 * @param degrees degrees clockwise from the top (0 is the top, 90 the right, 180 the bottom)
	 */
	public void setStartAngle(final double degrees) {
		this.startAngle = mod(degrees, 360.0);
		requestRedraw();
	}

	/**
	 * Set the way the value grows round the dial, from the code (no event).
	 * @param direction clockwise or counter-clockwise (null for clockwise)
	 */
	public void setDirection(final AngleDirection direction) {
		this.direction = direction == null ? AngleDirection.CLOCKWISE : direction;
		requestRedraw();
	}

	/**
	 * Write the value in the middle of the dial, or not.
	 * @param show true to show it (the default)
	 */
	public void setShowValue(final boolean show) {
		this.showValue = show;
		requestRedraw();
	}

	/**
	 * The text of the value in the middle.
	 * @param format what to show for a value in degrees, null for the value and a degree sign
	 */
	public void setValueFormat(final DoubleFunction<String> format) {
		this.valueFormat = format;
		requestRedraw();
	}

	/**
	 * Fluent method to set the value (no event).
	 * @param degrees the value
	 * @return this dial for chaining
	 */
	public AngleSlider value(final double degrees) {
		setValue(degrees);
		return this;
	}

	/**
	 * Fluent method to set the range (no event).
	 * @param min the least value
	 * @param max the greatest value, at most 360 above the min
	 * @return this dial for chaining
	 */
	public AngleSlider range(final double min, final double max) {
		setRange(min, max);
		return this;
	}

	/**
	 * Fluent method to set the snap step (no event).
	 * @param step the step in degrees, 0 for none
	 * @return this dial for chaining
	 */
	public AngleSlider step(final double step) {
		setStep(step);
		return this;
	}

	/**
	 * Fluent method to set where the min sits on the ring (no event).
	 * @param degrees degrees clockwise from the top
	 * @return this dial for chaining
	 */
	public AngleSlider startAngle(final double degrees) {
		setStartAngle(degrees);
		return this;
	}

	/**
	 * Fluent method to set the way the value grows round the dial (no event).
	 * @param direction clockwise or counter-clockwise
	 * @return this dial for chaining
	 */
	public AngleSlider direction(final AngleDirection direction) {
		setDirection(direction);
		return this;
	}

	/**
	 * Fluent method to write the value in the middle, or not.
	 * @param show true to show it
	 * @return this dial for chaining
	 */
	public AngleSlider showValue(final boolean show) {
		setShowValue(show);
		return this;
	}

	/**
	 * Fluent method to set the text of the value in the middle.
	 * @param format what to show for a value in degrees
	 * @return this dial for chaining
	 */
	public AngleSlider valueFormat(final DoubleFunction<String> format) {
		setValueFormat(format);
		return this;
	}

	// ========================================================================
	// Geometry
	// ========================================================================

	private float handleRadius() {
		return px(getStyle().number("handle-size", StyleState.NORMAL, DEFAULT_HANDLE_SIZE)) * 0.5f;
	}

	private float ringWidth() {
		return px(getStyle().number("ring-width", StyleState.NORMAL, DEFAULT_RING_WIDTH));
	}

	/** The radius of the middle of the ring: the handle stays inside the widget. */
	private float ringRadius() {
		final float width = this.insidePositionStop.x() - this.insidePositionStart.x();
		final float height = this.insidePositionStop.y() - this.insidePositionStart.y();
		return Math.max(1.0f, Math.min(width, height) * 0.5f - handleRadius());
	}

	private Vector2f center() {
		return new Vector2f((this.insidePositionStart.x() + this.insidePositionStop.x()) * 0.5f,
				(this.insidePositionStart.y() + this.insidePositionStop.y()) * 0.5f);
	}

	@Override
	protected void measure() {
		final float side = px(getStyle().number("size", StyleState.NORMAL, DEFAULT_SIZE));
		measure(new Vector2f(side, side));
	}

	/** Whether a point (relative to the widget) is on the ring or the handle, not in the middle of the dial. */
	private boolean isOnRing(final Vector2f point) {
		final Vector2f middle = center();
		final double distance = Math.hypot(point.x() - middle.x(), point.y() - middle.y());
		final double inner = ringRadius() - Math.max(handleRadius(), ringWidth());
		final double outer = Math.min(this.insidePositionStop.x() - this.insidePositionStart.x(),
				this.insidePositionStop.y() - this.insidePositionStart.y()) * 0.5 + px(2.0f);
		return distance >= inner && distance <= outer;
	}

	private double valueAtPoint(final Vector2f point) {
		final Vector2f middle = center();
		return valueAt(point.x() - middle.x(), point.y() - middle.y());
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.dragging) {
			state |= StyleState.PRESSED;
		}
		return state;
	}

	@Override
	protected void onDraw() {
		super.onDraw();
		this.dial.draw(true);
		if (this.showValue) {
			this.textDraw.draw(true);
		}
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		regenerateDisplay();
	}

	/** An arc of the ring from an angle of the dial, along the direction of the value. */
	private void arc(final float radius, final double fromCompass, final double sweep) {
		if (sweep >= 360.0 - 0.01) {
			this.dial.circle(radius);
			return;
		}
		if (sweep < 0.25) {
			return;
		}
		// the drawing counts counter-clockwise from the right: 90 degrees minus the compass
		final double from = 90.0 - fromCompass;
		final double begin = this.direction == AngleDirection.CLOCKWISE ? from - sweep : from;
		final float start = (float) Math.toRadians(begin);
		this.dial.circle(radius, start, start + (float) Math.toRadians(sweep));
	}

	@Override
	protected void regenerateDisplay() {
		super.regenerateDisplay();
		this.dial.clear();
		this.textDraw.clear();
		this.textDraw.reset();
		final Style style = getStyle();
		final int state = getStyleState();
		final Vector2f middle = center();
		final float ring = ringWidth();
		final float handle = handleRadius();
		final float radius = ringRadius();
		final float outer = radius + ring * 0.5f;
		this.dial.setThickness(ring);
		this.dial.setColorBg(Color.NONE);
		this.dial.setPos(middle);
		// the whole ring (or the range of a gauge), then the arc from the min to the value
		this.dial.setColor(style.color("track-color", state, Color.NONE));
		arc(outer, this.startAngle, this.max - this.min);
		this.dial.setColor(style.color("arc-color", state, Color.NONE));
		arc(outer, this.startAngle, this.value - this.min);
		// the handle on the ring, at the angle of the value
		final double theta = Math.toRadians(compassAngleOf(this.value));
		final float handleX = middle.x() + radius * (float) Math.sin(theta);
		final float handleY = middle.y() + radius * (float) Math.cos(theta);
		this.dial.setPaintFillColor(style.color("handle-color", state, Color.WHITE));
		this.dial.setPaintStrokeColor(style.color("handle-border-color", state, Color.NONE));
		this.dial.setPaintStrokeWidth(px(style.number("handle-border-width", StyleState.NORMAL, DEFAULT_HANDLE_BORDER)));
		this.dial.addRectangle(new Vector2f(handleX - handle, handleY - handle), new Vector2f(handle * 2.0f, handle * 2.0f),
				new Vector2f(handle, handle));
		this.dial.flush();
		if (this.showValue) {
			final Object family = getInheritedTextStyle(Theme.FONT_FAMILY_KEY, true);
			final int fontSize = Math.round(style.number("font-size", StyleState.NORMAL, DEFAULT_FONT_SIZE));
			this.textDraw.setFont(family instanceof final FontFamily fonts ? fonts.pick() : "", fontSize);
			final String text = getValueText();
			final Vector2f textSize = this.textDraw.calculateSize(text);
			this.textDraw.setColor(style.color("label-color", state, Color.BLACK));
			this.textDraw.setPos(new Vector2f(middle.x() - textSize.x() * 0.5f, middle.y() - textSize.y() * 0.5f));
			this.textDraw.print(text);
			this.textDraw.flush();
		}
	}

	// ========================================================================
	// What the user does
	// ========================================================================

	private boolean isEditable() {
		return !isDisabled();
	}

	/** The user moves the value: it is set and emitted when it changed. */
	private void changeByUser(final double next) {
		if (next == this.value) {
			return;
		}
		this.value = next;
		this.changedByUser = true;
		requestRedraw();
		emit(CHANGE, next);
	}

	private void endDrag() {
		this.dragging = false;
		unGrabEvents();
		requestRedraw();
		if (this.changedByUser) {
			this.changedByUser = false;
			emit(CHANGE_END, this.value);
		}
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (event.inputId() != 1 || !isEditable()) {
			return false;
		}
		final Vector2f point = relativePosition(event.pos());
		switch (event.status()) {
			case down:
				if (isOnRing(point)) {
					requestFocus(FocusCause.POINTER);
					this.dragging = true;
					this.changedByUser = false;
					requestRedraw();
					grabEvents();
					changeByUser(valueAtPoint(point));
					return true;
				}
				return false;
			case move:
				if (this.dragging) {
					changeByUser(valueAtPoint(point));
					return true;
				}
				return false;
			case up:
				if (this.dragging) {
					changeByUser(valueAtPoint(point));
					endDrag();
					return true;
				}
				return false;
			case leave:
				// with the events grabbed it does not fire during a drag: a safety if it does (the window was left)
				if (this.dragging) {
					endDrag();
				}
				return false;
			case pressSingle:
				// a click that came without its down (an input that only clicks): it jumps there all the same
				if (isOnRing(point)) {
					requestFocus(FocusCause.POINTER);
					this.changedByUser = false;
					changeByUser(valueAtPoint(point));
					if (this.changedByUser) {
						this.changedByUser = false;
						emit(CHANGE_END, this.value);
					}
					return true;
				}
				return false;
			default:
				return false;
		}
	}

	/** The step of an arrow key: the snap step, or one degree. */
	private double keyStep() {
		return this.step > 0.0 ? this.step : 1.0;
	}

	/** The step of Page Up and Page Down: a twelfth of the span, in whole steps. */
	private double pageStep() {
		final double raw = (this.max - this.min) / 12.0;
		if (this.step > 0.0) {
			return Math.max(1.0, Math.round(raw / this.step)) * this.step;
		}
		return raw;
	}

	private void stepByUser(final double target) {
		this.changedByUser = false;
		changeByUser(target);
		if (this.changedByUser) {
			this.changedByUser = false;
			emit(CHANGE_END, this.value);
		}
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down || !isEditable()) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return false;
		}
		final KeyKeyboard type = event.type();
		if (type == KeyKeyboard.LEFT || type == KeyKeyboard.DOWN) {
			stepByUser(stepped(false, keyStep()));
		} else if (type == KeyKeyboard.RIGHT || type == KeyKeyboard.UP) {
			stepByUser(stepped(true, keyStep()));
		} else if (type == KeyKeyboard.PAGE_DOWN) {
			stepByUser(stepped(false, pageStep()));
		} else if (type == KeyKeyboard.PAGE_UP) {
			stepByUser(stepped(true, pageStep()));
		} else if (type == KeyKeyboard.START) {
			stepByUser(this.min);
		} else if (type == KeyKeyboard.END) {
			stepByUser(this.max);
		} else {
			return false;
		}
		return true;
	}

	@Override
	protected void onGetFocus() {
		requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		if (this.dragging) {
			endDrag();
		}
		requestRedraw();
	}

	/**
	 * Add a listener of {@link #CHANGE}, called at each change the user makes, with the new value in degrees. It lives as
	 * long as the widget; {@code subscribe(CHANGE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this dial for chaining
	 */
	public AngleSlider onChange(final Consumer<Double> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE_END}, called when the user ends a change (the pointer released, a key stepped),
	 * with the value in degrees.
	 * @param listener the listener (not null)
	 * @return this dial for chaining
	 */
	public AngleSlider onChangeEnd(final Consumer<Double> listener) {
		subscribe(CHANGE_END, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public AngleSlider borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public AngleSlider borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public AngleSlider background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public AngleSlider transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public AngleSlider border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public AngleSlider cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public AngleSlider padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public AngleSlider padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public AngleSlider padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public AngleSlider margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public AngleSlider margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public AngleSlider margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public AngleSlider onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public AngleSlider onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public AngleSlider id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public AngleSlider tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public AngleSlider tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public AngleSlider shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public AngleSlider visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public AngleSlider grow() {
		super.grow();
		return this;
	}

	@Override
	public AngleSlider grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public AngleSlider stretch() {
		super.stretch();
		return this;
	}

	@Override
	public AngleSlider stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public AngleSlider align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public AngleSlider minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public AngleSlider minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public AngleSlider minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public AngleSlider maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public AngleSlider maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public AngleSlider maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public AngleSlider width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public AngleSlider height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public AngleSlider widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public AngleSlider heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public AngleSlider clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public AngleSlider clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public AngleSlider focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public AngleSlider tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public AngleSlider style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public AngleSlider disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public AngleSlider cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
