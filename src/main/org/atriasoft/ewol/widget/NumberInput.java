package org.atriasoft.ewol.widget;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.esignal.Connection;
import org.atriasoft.esignal.Signal;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.DimensionBorderRadius;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.model.SpinPosition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * NumberInput widget allowing the user to select a numeric value using +/- buttons or direct entry.
 *
 * Signals emitted:
 * - signalValue: when the value changes (emits Long value)
 * - signalValueDouble: when the value changes (emits Double value with mantis applied)
 */
public class NumberInput extends Sizer {
	private static final Logger LOGGER = LoggerFactory.getLogger(NumberInput.class);

	public Signal<Long> signalValue = new Signal<>();

	public Signal<Double> signalValueDouble = new Signal<>();

	protected long propertyValue = 0;
	protected long propertyMin = Long.MIN_VALUE;
	protected long propertyMax = Long.MAX_VALUE;
	protected long propertyIncrement = 1;
	protected int propertyMantis = 0;

	protected Connection connectionEntry = new Connection();
	protected Connection connectionButtonUp = new Connection();
	protected Connection connectionButtonDown = new Connection();

	/**
	 * Default constructor.
	 */
	public NumberInput() {
		setPropertyGravity(Gravity.CENTER);
		connectGui();
	}

	/**
	 * Validate and apply a new value, clamping it to min/max bounds.
	 * @param value The new value to set
	 */
	public void checkValue(long value) {
		value = FMath.clamp(value, this.propertyMin, this.propertyMax);
		final boolean changed = this.propertyValue != value;
		this.propertyValue = value;
		// Always update the entry display
		if (this.widgetEntry != null) {
			this.widgetEntry.setPropertyValue(Long.toString(value));
		}
		if (changed) {
			this.signalValue.emit(this.propertyValue);
			emitDoubleValue();
		}
	}

	/**
	 * Emit the double value signal with mantis applied.
	 */
	private void emitDoubleValue() {
		if (this.propertyMantis > 0) {
			final double divisor = Math.pow(10, this.propertyMantis);
			this.signalValueDouble.emit(this.propertyValue / divisor);
		} else {
			this.signalValueDouble.emit((double) this.propertyValue);
		}
	}

	/**
	 * Connect GUI elements (buttons and entry) to their callbacks.
	 */
	public void connectGui() {
		LOGGER.debug("connectGui [START]");
		updateGui();
		if (this.widgetEntry != null && !this.connectionEntry.isConnected()) {
			this.connectionEntry = this.widgetEntry.signalModify.connect(this, NumberInput::onCallbackModify);
		}
		if (this.widgetButtonUp != null && !this.connectionButtonUp.isConnected()) {
			this.connectionButtonUp = this.widgetButtonUp.signalClick.connect(this, NumberInput::onCallbackUp);
		}
		if (this.widgetButtonDown != null && !this.connectionButtonDown.isConnected()) {
			this.connectionButtonDown = this.widgetButtonDown.signalClick.connect(this, NumberInput::onCallbackDown);
		}
		checkValue(this.propertyValue);
		LOGGER.debug("connectGui [STOP]");
	}

	@JsonProperty("increment")
	@JacksonXmlProperty(isAttribute = true, localName = "increment")
	public long getPropertyIncrement() {
		return this.propertyIncrement;
	}

	@JsonProperty("mantis")
	@JacksonXmlProperty(isAttribute = true, localName = "mantis")
	public int getPropertyMantis() {
		return this.propertyMantis;
	}

	@JsonProperty("max")
	@JacksonXmlProperty(isAttribute = true, localName = "max")
	public long getPropertyMax() {
		return this.propertyMax;
	}

	@JsonProperty("min")
	@JacksonXmlProperty(isAttribute = true, localName = "min")
	public long getPropertyMin() {
		return this.propertyMin;
	}

	@JsonProperty("value")
	@JacksonXmlProperty(isAttribute = true, localName = "value")
	public long getPropertyValue() {
		return this.propertyValue;
	}

	/**
	 * Get the value as a double with mantis applied.
	 * @return The value as double
	 */
	public double getValueAsDouble() {
		if (this.propertyMantis > 0) {
			final double divisor = Math.pow(10, this.propertyMantis);
			return this.propertyValue / divisor;
		}
		return this.propertyValue;
	}

	protected void onCallbackDown() {
		LOGGER.debug("NumberInput decrement button clicked");
		final long data = this.propertyValue - this.propertyIncrement;
		checkValue(data);
	}

	protected void onCallbackModify(final String value) {
		if (value == null || value.isEmpty()) {
			return;
		}
		try {
			final long parsedValue = Long.parseLong(value);
			checkValue(parsedValue);
		} catch (final NumberFormatException ex) {
			LOGGER.warn("Invalid number format: '{}' - {}", value, ex.getMessage());
		}
	}

	protected void onCallbackUp() {
		LOGGER.debug("NumberInput increment button clicked");
		final long data = this.propertyValue + this.propertyIncrement;
		checkValue(data);
	}

	protected void onChangePropertyIncrement() {
		// Increment change doesn't require immediate action
	}

	protected void onChangePropertyMantis() {
		emitDoubleValue();
		markToRedraw();
	}

	protected void onChangePropertyMax() {
		checkValue(this.propertyValue);
	}

	protected void onChangePropertyMin() {
		checkValue(this.propertyValue);
	}

	protected void onChangePropertyValue() {
		markToRedraw();
		if (this.widgetEntry == null) {
			LOGGER.warn("Cannot access entry widget");
			return;
		}
		checkValue(this.propertyValue);
	}

	public void setPropertyIncrement(final long propertyIncrement) {
		if (this.propertyIncrement == propertyIncrement) {
			return;
		}
		this.propertyIncrement = propertyIncrement;
		onChangePropertyIncrement();
	}

	public void setPropertyMantis(final int propertyMantis) {
		if (this.propertyMantis == propertyMantis) {
			return;
		}
		this.propertyMantis = propertyMantis;
		onChangePropertyMantis();
	}

	public void setPropertyMax(final long propertyMax) {
		if (this.propertyMax == propertyMax) {
			return;
		}
		this.propertyMax = propertyMax;
		onChangePropertyMax();
	}

	public void setPropertyMin(final long propertyMin) {
		if (this.propertyMin == propertyMin) {
			return;
		}
		this.propertyMin = propertyMin;
		onChangePropertyMin();
	}

	public void setPropertyValue(final long propertyValue) {
		if (this.propertyValue == propertyValue) {
			return;
		}
		this.propertyValue = propertyValue;
		onChangePropertyValue();
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new NumberInput.
	 * @return a new NumberInput
	 */
	public static NumberInput create() {
		return new NumberInput();
	}

	/**
	 * Fluent method to set value.
	 * @param value the current value
	 * @return this spin for chaining
	 */
	public NumberInput value(final long value) {
		setPropertyValue(value);
		return this;
	}

	/**
	 * Fluent method to set minimum value.
	 * @param min the minimum value
	 * @return this spin for chaining
	 */
	public NumberInput min(final long min) {
		setPropertyMin(min);
		return this;
	}

	/**
	 * Fluent method to set maximum value.
	 * @param max the maximum value
	 * @return this spin for chaining
	 */
	public NumberInput max(final long max) {
		setPropertyMax(max);
		return this;
	}

	/**
	 * Fluent method to set range.
	 * @param min the minimum value
	 * @param max the maximum value
	 * @return this spin for chaining
	 */
	public NumberInput range(final long min, final long max) {
		setPropertyMin(min);
		setPropertyMax(max);
		return this;
	}

	/**
	 * Fluent method to set increment.
	 * @param increment the increment value
	 * @return this spin for chaining
	 */
	public NumberInput increment(final long increment) {
		setPropertyIncrement(increment);
		return this;
	}

	/**
	 * Fluent method to set mantis (decimal precision).
	 * @param mantis number of decimal places
	 * @return this spin for chaining
	 */
	public NumberInput mantis(final int mantis) {
		setPropertyMantis(mantis);
		return this;
	}

	/**
	 * Fluent method to connect a value change callback.
	 * @param callback the callback to invoke when value changes
	 * @return this spin for chaining
	 */
	public NumberInput onValueChange(final java.util.function.Consumer<Long> callback) {
		this.signalValue.connect(callback::accept);
		return this;
	}

	/**
	 * Fluent method to connect a double value change callback.
	 * @param callback the callback to invoke when value changes
	 * @return this spin for chaining
	 */
	public NumberInput onDoubleValueChange(final java.util.function.Consumer<Double> callback) {
		this.signalValueDouble.connect(callback::accept);
		return this;
	}

	/** The size of the minus and plus glyphs of the step buttons, in pixels. */
	private static final float STEP_ICON_SIZE = 14.0f;
	/** The step buttons take the height of the row, not the width. */
	private static final Vector2b STEP_EXPAND = new Vector2b(false, true);

	private SpinPosition propertySpinMode = SpinPosition.RIGHT_RIGHT;

	protected Entry widgetEntry = null;
	protected Button widgetButtonDown = null;
	protected Button widgetButtonUp = null;

	/** The focus ring of the whole input: the entry's own one would be cut where its steps join it. */
	private final CompositingGC focusRing = new CompositingGC();
	/** Whether the ring was drawn for a focused entry (the entry marks itself, not the input). */
	private boolean drawnFocused = false;

	@JsonProperty("spin-mode")
	@JacksonXmlProperty(isAttribute = true, localName = "spin-mode")
	public SpinPosition getPropertySpinMode() {
		return this.propertySpinMode;
	}

	public void setPropertySpinMode(final SpinPosition propertySpinMode) {
		if (this.propertySpinMode == propertySpinMode) {
			return;
		}
		this.propertySpinMode = propertySpinMode;
		updateGui();
	}

	/**
	 * The icon of a step button: a glyph drawn in the text color of the button, sharper and
	 * better centered than a "-" or "+" of the font.
	 * @param name the icon of the theme ("minus" or "plus")
	 * @return the icon
	 */
	private static Icon stepIcon(final String name) {
		final Icon icon = Icon.create(name);
		icon.setPropertyIconSize(new Dimension2f(new Vector2f(STEP_ICON_SIZE, STEP_ICON_SIZE), Distance.PIXEL));
		// it takes the whole button (centered in it): the frame of the button then fills the height of the
		// entry next to it, not the height of the glyph
		icon.setPropertyExpand(Vector2b.TRUE);
		icon.setPropertyFill(Vector2b.TRUE);
		return icon;
	}

	protected void updateGui() {
		subWidgetRemoveAll();
		markToRedraw();
		requestUpdateSize();
		if (this.widgetEntry == null) {
			this.widgetEntry = new Entry();
			this.widgetEntry.setPropertyExpand(Vector2b.TRUE_FALSE);
			this.widgetEntry.setPropertyFill(Vector2b.TRUE);
			this.widgetEntry.setPropertyStyle("NumberInput.entry");
		}
		if (this.widgetButtonDown == null) {
			this.widgetButtonDown = new Button();
			this.widgetButtonDown.setPropertyStyle("NumberInput.down");
			this.widgetButtonDown.setPropertyExpand(Vector2b.FALSE);
			this.widgetButtonDown.setPropertyFill(Vector2b.TRUE);
			// as high as the entry (without making the whole input expand)
			this.widgetButtonDown.setPropertyExpandIfFree(STEP_EXPAND);
			this.widgetButtonDown.setSubWidget(stepIcon("minus"));
		}
		if (this.widgetButtonUp == null) {
			this.widgetButtonUp = new Button();
			this.widgetButtonUp.setPropertyStyle("NumberInput.up");
			this.widgetButtonUp.setPropertyExpand(Vector2b.FALSE);
			this.widgetButtonUp.setPropertyFill(Vector2b.TRUE);
			this.widgetButtonUp.setPropertyExpandIfFree(STEP_EXPAND);
			this.widgetButtonUp.setSubWidget(stepIcon("plus"));
		}
		switch (this.propertySpinMode) {
			case NONE_NONE:
				subWidgetAdd(this.widgetEntry);
				break;
			case NONE_RIGHT:
				subWidgetAdd(this.widgetEntry);
				subWidgetAdd(this.widgetButtonUp);
				break;
			case LEFT_NONE:
				subWidgetAdd(this.widgetButtonDown);
				subWidgetAdd(this.widgetEntry);
				break;
			case LEFT_RIGHT:
				subWidgetAdd(this.widgetButtonDown);
				subWidgetAdd(this.widgetEntry);
				subWidgetAdd(this.widgetButtonUp);
				break;
			case LEFT_LEFT:
				subWidgetAdd(this.widgetButtonDown);
				subWidgetAdd(this.widgetButtonUp);
				subWidgetAdd(this.widgetEntry);
				break;
			case RIGHT_RIGHT:
				subWidgetAdd(this.widgetEntry);
				subWidgetAdd(this.widgetButtonDown);
				subWidgetAdd(this.widgetButtonUp);
				break;
			default:
				break;
		}
	}

	/**
	 * @return whether the entry of the input has the focus (the whole input then shows its ring)
	 */
	public boolean isEntryFocused() {
		return this.widgetEntry != null && this.widgetEntry.isFocused();
	}

	/**
	 * The frame of the whole input, in the input: from the frame of its first part to the one of
	 * its last (their margins, the room of the ring, around it).
	 * @return the start and the stop of the frame, null without a part
	 */
	public Vector2f[] getFrameBounds() {
		Vector2f start = null;
		Vector2f stop = null;
		for (final Widget part : this.subWidget) {
			if (!(part instanceof final Box box)) {
				continue;
			}
			final Insets margin = box.getPropertyMargin().getPixel();
			final Vector2f partStart = box.getOrigin().less(this.origin).add(margin.left(), margin.bottom());
			final Vector2f partStop = box.getOrigin().less(this.origin).add(box.getSize()).less(margin.right(),
					margin.top());
			start = start == null ? partStart : Vector2f.min(start, partStart);
			stop = stop == null ? partStop : Vector2f.max(stop, partStop);
		}
		return start == null ? null : new Vector2f[] { start, stop };
	}

	@Override
	public void onRegenerateDisplay() {
		super.onRegenerateDisplay();
		final boolean focused = isEntryFocused();
		if (!needRedraw() && focused == this.drawnFocused) {
			return;
		}
		this.drawnFocused = focused;
		this.focusRing.clear();
		if (focused) {
			drawFocusRing();
		}
		this.focusRing.flush();
	}

	/**
	 * The ring of the style of the input in the focused state ({@code outline-width},
	 * {@code outline-color}, {@code outline-offset} out of the frame, {@code border-radius} of the
	 * frame), around the entry and its steps together.
	 */
	private void drawFocusRing() {
		final Style style = getStyle();
		final int state = StyleState.FOCUSED;
		final float width = style.number("outline-width", state, 0.0f);
		final Color color = style.color("outline-color", state);
		final Vector2f[] bounds = getFrameBounds();
		if (width <= 0.0f || color == null || color.a() <= 0.0f || bounds == null) {
			return;
		}
		final float offset = style.number("outline-offset", state, 0.0f);
		final DimensionBorderRadius radius = style.radius("border-radius", state, null);
		final BorderRadius frameRadius = radius == null ? new BorderRadius(0.0f) : radius.getPixel();
		this.focusRing.setPaintFillColor(Color.NONE);
		this.focusRing.setPaintStrokeColor(color);
		this.focusRing.addRectangle(bounds[0].less(offset, offset), bounds[1].add(offset, offset), new Insets(width),
				Box.ringRadius(frameRadius, offset));
	}

	@Override
	protected void onDraw() {
		this.focusRing.draw(true);
	}
}
