package org.atriasoft.ewol.widget;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.function.Consumer;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.esignal.Connection;
import org.atriasoft.esignal.Signal;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.EventTime;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.model.SpinPosition;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * NumberField widget allowing the user to select a numeric value using +/- buttons, the keyboard, the
 * mouse wheel or direct entry.
 *
 * <p>The value is a <b>scaled long</b>: with {@code mantis(2)} the stored value {@code 150} is the number
 * 1.50, shown "1.50" and typed with its decimal point. {@code min}, {@code max} and {@code increment} are
 * scaled the same way. {@link #getValue()} gives the scaled long, {@link #getValueAsDouble()} the
 * number.</p>
 *
 * <p>What the user types is applied at once when it is a number inside the range, but the range is only
 * enforced on commit (Enter, loss of the focus, a step): a text out of the range or not a number is shown
 * in the {@link StyleState#INVALID} state of the entry until then.</p>
 *
 * Signals emitted (by a change of the user, or of the range that moves the value; not by
 * {@link #setValue(long)}):
 * - signalValue: when the value changes (emits Long value, scaled)
 * - signalValueDouble: when the value changes (emits Double value with mantis applied)
 *
 * @ingroup ewolWidgetGroup
 */
public class NumberField extends LinearLayout {
	private static final Logger LOGGER = LoggerFactory.getLogger(NumberField.class);
	/** The size of the minus and plus glyphs of the step buttons, in pixels. */
	private static final float STEP_ICON_SIZE = 14.0f;
	/** The step buttons take the height of the row, not the width. */
	/** The most decimals a scaled long can hold. */
	private static final int MAX_MANTIS = 18;
	/** The steps of Page Up and Page Down. */
	private static final int PAGE_STEPS = 10;
	/** Seconds a step button is held before it repeats. */
	protected static final float HOLD_DELAY = 0.4f;
	/** Seconds between the first repeats of a held step button. */
	protected static final float HOLD_INTERVAL_START = 0.15f;
	/** Seconds between the last repeats (the fastest) of a held step button. */
	protected static final float HOLD_INTERVAL_MIN = 0.03f;
	/** What the interval of the repeat is multiplied by after each repeat. */
	protected static final float HOLD_ACCELERATION = 0.85f;
	/** The repeats done at most in one frame (a long frame must not freeze the application). */
	private static final int HOLD_MAX_PER_TICK = 8;
	/** Nanoseconds after a held button is released during which its click is ignored. */
	private static final long CLICK_AFTER_HOLD_NANOS = 300_000_000L;

	/**
	 * The entry of a number input: it shows the invalid state and tells its input when it loses the focus.
	 */
	/** The width of the text of a field without a range, in logical pixels. */
	private static final float UNBOUNDED_TEXT_WIDTH = 80.0f;
	/** The room left after the widest number, in logical pixels (the cursor). */
	private static final float TEXT_ROOM = 6.0f;

	private static final class NumberEntry extends TextField {
		private final NumberField owner;
		private boolean invalid = false;

		NumberEntry(final NumberField owner) {
			this.owner = owner;
		}

		@Override
		protected int getStyleState(final boolean disabled) {
			int state = super.getStyleState(disabled);
			if (this.invalid) {
				state |= StyleState.INVALID;
			}
			return state;
		}

		@Override
		protected void onLostFocus() {
			super.onLostFocus();
			this.owner.onEntryLostFocus();
		}

		/** A number field is as wide as the widest number of its range (a few digits), not twenty characters. */
		@Override
		protected float getNaturalTextWidth() {
			final long min = this.owner.propertyMin;
			final long max = this.owner.propertyMax;
			if (min == Long.MIN_VALUE || max == Long.MAX_VALUE) {
				return px(UNBOUNDED_TEXT_WIDTH);
			}
			final int mantis = this.owner.propertyMantis;
			return Math.max(measureText(format(min, mantis)), measureText(format(max, mantis))) + px(TEXT_ROOM);
		}

		void setInvalid(final boolean invalid) {
			if (this.invalid == invalid) {
				return;
			}
			this.invalid = invalid;
			markToRedraw();
		}
	}

	/**
	 * The text of a scaled value: "1.50" for 150 with 2 decimals, "150" with none.
	 * @param value the scaled value
	 * @param mantis the number of decimals
	 * @return the text, always with {@code mantis} decimals
	 */
	public static String format(final long value, final int mantis) {
		return BigDecimal.valueOf(value, scaleOf(mantis)).toPlainString();
	}

	/**
	 * The scaled value of a text typed by the user: a sign, digits, and a decimal point or comma. What
	 * goes past the decimals is rounded (half up).
	 * @param text the text
	 * @param mantis the number of decimals
	 * @return the scaled value, null when the text is not a number or does not fit a long
	 */
	public static Long parse(final String text, final int mantis) {
		if (text == null) {
			return null;
		}
		final String trimmed = text.trim().replace(',', '.');
		if (!trimmed.matches("[+-]?(\\d+\\.?\\d*|\\.\\d+)")) {
			return null;
		}
		try {
			final BigInteger scaled = new BigDecimal(trimmed).setScale(scaleOf(mantis), RoundingMode.HALF_UP)
					.unscaledValue();
			if (scaled.bitLength() > 63) {
				return null;
			}
			return scaled.longValue();
		} catch (final NumberFormatException ex) {
			return null;
		}
	}

	/**
	 * Whether a text has more decimals, as written, than the mantis allows ("2.5" with no decimal,
	 * "1,000" too: a thousands separator is not read). It is applied rounded when committed.
	 * @param text the text
	 * @param mantis the number of decimals
	 * @return true when the text goes past the decimals
	 */
	public static boolean hasExcessDecimals(final String text, final int mantis) {
		if (text == null) {
			return false;
		}
		final String trimmed = text.trim().replace(',', '.');
		final int point = trimmed.indexOf('.');
		return point >= 0 && trimmed.length() - point - 1 > scaleOf(mantis);
	}

	private static int scaleOf(final int mantis) {
		return Math.max(0, Math.min(MAX_MANTIS, mantis));
	}

	/**
	 * A sum that stops at the limits of a long instead of wrapping around.
	 * @param value the value
	 * @param delta what is added
	 * @return the sum, saturated
	 */
	public static long saturatedAdd(final long value, final long delta) {
		try {
			return Math.addExact(value, delta);
		} catch (final ArithmeticException ex) {
			return delta > 0 ? Long.MAX_VALUE : Long.MIN_VALUE;
		}
	}

	private static long saturatedMultiply(final long value, final long factor) {
		try {
			return Math.multiplyExact(value, factor);
		} catch (final ArithmeticException ex) {
			return (value < 0) == (factor < 0) ? Long.MAX_VALUE : Long.MIN_VALUE;
		}
	}

	public Signal<Long> signalValue = new Signal<>();

	public Signal<Double> signalValueDouble = new Signal<>();

	private SpinPosition propertySpinMode = SpinPosition.RIGHT_RIGHT;

	protected long propertyValue = 0;
	protected long propertyMin = Long.MIN_VALUE;
	protected long propertyMax = Long.MAX_VALUE;
	protected long propertyIncrement = 1;
	protected int propertyMantis = 0;

	protected TextField widgetEntry = null;
	protected Button widgetButtonDown = null;
	protected Button widgetButtonUp = null;
	private NumberEntry numberEntry = null;

	private Connection connectionEntry = new Connection();
	private Connection connectionEnter = new Connection();
	private Connection connectionButtonUp = new Connection();
	private Connection connectionButtonDown = new Connection();
	private final Connection[] connectionsHold = new Connection[] { new Connection(), new Connection(),
			new Connection(), new Connection() };

	/** What is shown in the entry was typed by the user (and may not be the value yet). */
	private boolean draft = false;
	/** The entry is being written by the input itself: its modifications are not the user's. */
	private boolean writingText = false;

	/** The direction of the held step button: -1 down, 1 up, 0 none. */
	private int holdDirection = 0;
	private float holdWait = 0.0f;
	private float holdInterval = HOLD_INTERVAL_START;
	/** The held button already repeated: its click, when it is released, is not a step. */
	private boolean holdRepeated = false;
	private long ignoreClickUntil = 0L;
	private Connection holdPeriodic = null;

	/** The focus ring of the whole input: the entry's own one would be cut where its steps join it. */
	private final CompositingGC focusRing = new CompositingGC();
	/** Whether the ring was drawn for a focused entry (the entry marks itself, not the input). */
	private boolean drawnFocused = false;

	/**
	 * Default constructor.
	 */
	public NumberField() {
		// a control: its natural size (a layout stretches by default, not a field)
		this.propertyStretch = false;
		connectGui();
	}

	/** The entry and its buttons are centered on each other; the field itself sits where its parent puts it. */
	@Override
	protected Alignment getDefaultChildAlign() {
		return Alignment.CENTER;
	}

	/**
	 * Apply a new value as the user would (a commit), clamping it to the range: the entry shows it, the
	 * signals are emitted when it changes.
	 * @param value The new value to set
	 */
	public void checkValue(final long value) {
		this.draft = false;
		applyValue(clamp(value));
		showValue();
	}

	private long clamp(final long value) {
		return Math.max(this.propertyMin, Math.min(this.propertyMax, value));
	}

	/**
	 * Store a value and tell it when it changes (the entry is not touched).
	 * @param value the value, already clamped
	 */
	private void applyValue(final long value) {
		final boolean changed = this.propertyValue != value;
		this.propertyValue = value;
		updateButtons();
		if (changed) {
			this.signalValue.emit(this.propertyValue);
			emitDoubleValue();
		}
	}

	/**
	 * Write the value in the entry: the typed text is replaced, the entry is valid again.
	 */
	private void showValue() {
		this.draft = false;
		if (this.numberEntry == null) {
			return;
		}
		this.writingText = true;
		try {
			this.numberEntry.setText(format(this.propertyValue, this.propertyMantis));
		} finally {
			this.writingText = false;
		}
		setInvalid(false);
		markToRedraw();
	}

	private void setInvalid(final boolean invalid) {
		if (this.numberEntry != null && this.numberEntry.invalid != invalid) {
			this.numberEntry.setInvalid(invalid);
			// the ring of the whole input follows
			markToRedraw();
		}
	}

	/**
	 * @return whether the text of the entry is a number out of the range, or not a number
	 */
	public boolean isInvalid() {
		return this.numberEntry != null && this.numberEntry.invalid;
	}

	/**
	 * Disable the step button that cannot go further: minus at the minimum, plus at the maximum.
	 */
	private void updateButtons() {
		setStepEnabled(this.widgetButtonDown, this.propertyValue > this.propertyMin);
		setStepEnabled(this.widgetButtonUp, this.propertyValue < this.propertyMax);
	}

	private void setStepEnabled(final Button button, final boolean enabled) {
		if (button == null || button.isSelfDisabled() == !enabled) {
			return;
		}
		if (!enabled) {
			if (button == this.widgetButtonDown && this.holdDirection < 0
					|| button == this.widgetButtonUp && this.holdDirection > 0) {
				stopHold();
			}
			if (button.isFocused() && this.numberEntry != null) {
				// the keyboard stays in the input when the button it just used cannot be used any more
				this.numberEntry.keepFocus();
			}
			// a disabled button gets no release
			button.cancelPress();
		}
		button.setDisabled(!enabled);
	}

	/**
	 * Emit the double value signal with mantis applied.
	 */
	private void emitDoubleValue() {
		this.signalValueDouble.emit(getValueAsDouble());
	}

	/**
	 * Connect GUI elements (buttons and entry) to their callbacks.
	 */
	public void connectGui() {
		LOGGER.debug("connectGui [START]");
		updateGui();
		if (this.widgetEntry != null && !this.connectionEntry.isConnected()) {
			this.connectionEntry = this.widgetEntry.signalModify.connect(this, NumberField::onCallbackModify);
		}
		if (this.widgetEntry != null && !this.connectionEnter.isConnected()) {
			this.connectionEnter = this.widgetEntry.signalEnter.connect(this, NumberField::onCallbackEnter);
		}
		if (this.widgetButtonUp != null && !this.connectionButtonUp.isConnected()) {
			this.connectionButtonUp = this.widgetButtonUp.signalClick.connect(this, NumberField::onCallbackUp);
			this.connectionsHold[0] = this.widgetButtonUp.signalDown.connect(this, NumberField::onHoldUpStart);
			this.connectionsHold[1] = this.widgetButtonUp.signalUp.connect(this, NumberField::onHoldEnd);
		}
		if (this.widgetButtonDown != null && !this.connectionButtonDown.isConnected()) {
			this.connectionButtonDown = this.widgetButtonDown.signalClick.connect(this, NumberField::onCallbackDown);
			this.connectionsHold[2] = this.widgetButtonDown.signalDown.connect(this, NumberField::onHoldDownStart);
			this.connectionsHold[3] = this.widgetButtonDown.signalUp.connect(this, NumberField::onHoldEnd);
		}
		checkValue(this.propertyValue);
		LOGGER.debug("connectGui [STOP]");
	}

	@JsonProperty("increment")
	@JacksonXmlProperty(isAttribute = true, localName = "increment")
	public long getIncrement() {
		return this.propertyIncrement;
	}

	@JsonProperty("mantis")
	@JacksonXmlProperty(isAttribute = true, localName = "mantis")
	public int getDecimals() {
		return this.propertyMantis;
	}

	@JsonProperty("max")
	@JacksonXmlProperty(isAttribute = true, localName = "max")
	public long getMax() {
		return this.propertyMax;
	}

	@JsonProperty("min")
	@JacksonXmlProperty(isAttribute = true, localName = "min")
	public long getMin() {
		return this.propertyMin;
	}

	@JsonProperty("value")
	@JacksonXmlProperty(isAttribute = true, localName = "value")
	public long getValue() {
		return this.propertyValue;
	}

	@JsonProperty("spin-mode")
	@JacksonXmlProperty(isAttribute = true, localName = "spin-mode")
	public SpinPosition getSpinMode() {
		return this.propertySpinMode;
	}

	public void setSpinMode(final SpinPosition propertySpinMode) {
		if (this.propertySpinMode == propertySpinMode) {
			return;
		}
		this.propertySpinMode = propertySpinMode;
		updateGui();
	}

	/**
	 * Get the value as a double with mantis applied.
	 * @return The value as double
	 */
	public double getValueAsDouble() {
		final int scale = scaleOf(this.propertyMantis);
		if (scale > 0) {
			return this.propertyValue / Math.pow(10, scale);
		}
		return this.propertyValue;
	}

	/**
	 * What the entry shows is the number of the value, or a text the user typed that is not applied yet.
	 * @return the text of the entry
	 */
	public String getText() {
		return this.numberEntry == null ? "" : this.numberEntry.getText();
	}

	// ========================================================================
	// Steps
	// ========================================================================

	/**
	 * The step of the buttons and the keys.
	 * @return the increment, at least 1
	 */
	private long stepSize() {
		final long step = this.propertyIncrement == Long.MIN_VALUE ? Long.MAX_VALUE
				: Math.abs(this.propertyIncrement);
		return step == 0 ? 1 : step;
	}

	/**
	 * Move the value by a number of increments (the typed text, when it is a number, is the start): the
	 * result is clamped to the range, saturated at the limits of a long, and shown.
	 * @param steps the increments, negative to go down
	 * @return whether the value changed
	 */
	public boolean step(final int steps) {
		long start = this.propertyValue;
		if (this.draft) {
			final Long typed = parse(getText(), this.propertyMantis);
			if (typed != null) {
				start = typed;
			}
		}
		final long previous = this.propertyValue;
		final long target = clamp(saturatedAdd(start, saturatedMultiply(steps, stepSize())));
		this.draft = false;
		applyValue(target);
		showValue();
		return target != previous;
	}

	/**
	 * Go to a value (the end of the range): clamped, shown.
	 * @param value the value
	 * @return whether the value changed
	 */
	private boolean goTo(final long value) {
		final long previous = this.propertyValue;
		checkValue(value);
		return this.propertyValue != previous;
	}

	/**
	 * Validate what the user typed: out of the range it is moved into it, not a number it is dropped for
	 * the last value. Nothing changes when the text is the value.
	 */
	public void commit() {
		commitChecked();
	}

	/**
	 * {@link #commit()}, telling whether the typed text was taken as it was.
	 * @return false when the text had to be corrected (not a number, out of the range, decimals rounded)
	 */
	private boolean commitChecked() {
		if (!this.draft) {
			return true;
		}
		final String text = getText();
		final Long typed = parse(text, this.propertyMantis);
		if (typed == null) {
			showValue();
			return false;
		}
		final boolean clean = typed >= this.propertyMin && typed <= this.propertyMax
				&& !hasExcessDecimals(text, this.propertyMantis);
		checkValue(typed);
		return clean;
	}

	protected void onCallbackDown() {
		LOGGER.debug("NumberField decrement button clicked");
		if (isClickAfterHold()) {
			return;
		}
		step(-1);
	}

	protected void onCallbackUp() {
		LOGGER.debug("NumberField increment button clicked");
		if (isClickAfterHold()) {
			return;
		}
		step(1);
	}

	private boolean isClickAfterHold() {
		return this.holdRepeated || System.nanoTime() < this.ignoreClickUntil;
	}

	/**
	 * Enter commits the typed value. A value that went through as typed lets the Enter go on to the default
	 * button of a dialog (the listeners of the value have been told before); a corrected one stays here,
	 * so that the user sees the corrected value first.
	 */
	protected void onCallbackEnter(final String value) {
		if (!commitChecked() && this.widgetEntry != null) {
			this.widgetEntry.consumeEnter();
		}
	}

	protected void onCallbackModify(final String value) {
		if (this.writingText) {
			return;
		}
		this.draft = true;
		final Long typed = parse(value, this.propertyMantis);
		if (typed == null || typed < this.propertyMin || typed > this.propertyMax
				|| hasExcessDecimals(value, this.propertyMantis)) {
			// not applied: the range is enforced (and the decimals rounded) when the user is done
			setInvalid(true);
			return;
		}
		setInvalid(false);
		applyValue(typed);
	}

	private void onEntryLostFocus() {
		commit();
	}

	// ========================================================================
	// Keyboard and wheel
	// ========================================================================

	/**
	 * The keys of the input, handled before the widgets around it (the entry is the one that has the
	 * focus): Up and Down one step, Page Up and Page Down ten steps, Home and End the minimum and the
	 * maximum when the range has one.
	 */
	@Override
	public boolean systemEventEntry(final EntrySystem event) {
		if (!isDisabled() && onKey(event.event())) {
			return true;
		}
		return super.systemEventEntry(event);
	}

	boolean onKey(final EventEntry event) {
		if (event.status() != KeyStatus.down || event.type() == null) {
			return false;
		}
		switch (event.type()) {
			case UP:
				step(1);
				return true;
			case DOWN:
				step(-1);
				return true;
			case PAGE_UP:
				step(PAGE_STEPS);
				return true;
			case PAGE_DOWN:
				step(-PAGE_STEPS);
				return true;
			case START:
				if (this.propertyMin == Long.MIN_VALUE) {
					return false;
				}
				goTo(this.propertyMin);
				return true;
			case END:
				if (this.propertyMax == Long.MAX_VALUE) {
					return false;
				}
				goTo(this.propertyMax);
				return true;
			default:
				return false;
		}
	}

	/**
	 * The wheel over the input, handled before the widgets around it (a ScrollView): one step per notch,
	 * only while the input has the focus; otherwise the wheel is not taken and the ScrollView scrolls.
	 */
	@Override
	public boolean systemEventInput(final InputSystem event) {
		final EventInput input = event.event();
		if (input.type() == KeyType.mouse && (input.inputId() == 4 || input.inputId() == 5)
				&& (input.status() == KeyStatus.down || input.status() == KeyStatus.up) && !isDisabled()
				&& hasFocusWithin()) {
			if (input.status() == KeyStatus.down) {
				// the notch up (5) goes up, as the slider does
				step(input.inputId() == 5 ? 1 : -1);
			}
			return true;
		}
		return super.systemEventInput(event);
	}

	private boolean hasFocusWithin() {
		return isEntryFocused() || this.widgetButtonDown != null && this.widgetButtonDown.isFocused()
				|| this.widgetButtonUp != null && this.widgetButtonUp.isFocused();
	}

	// ========================================================================
	// Press and hold on the step buttons
	// ========================================================================

	private void onHoldUpStart() {
		startHold(1);
	}

	private void onHoldDownStart() {
		startHold(-1);
	}

	private void onHoldEnd() {
		if (this.holdRepeated) {
			// the click that follows the release of a held button is not a step
			this.ignoreClickUntil = System.nanoTime() + CLICK_AFTER_HOLD_NANOS;
		}
		stopHold();
	}

	/**
	 * Start the auto-repeat of a pressed step button: after {@link #HOLD_DELAY} seconds the steps repeat,
	 * faster and faster, until the button is released.
	 * @param direction 1 for plus, -1 for minus
	 */
	protected void startHold(final int direction) {
		stopHold();
		final Button button = direction > 0 ? this.widgetButtonUp : this.widgetButtonDown;
		if (button != null && button.isDisabled()) {
			// pressed while disabled (the loss of the focus of the entry moved the value to the limit): no
			// release will come, there is nothing to hold, and the keyboard goes back to the entry
			button.cancelPress();
			if (this.numberEntry != null) {
				this.numberEntry.keepFocus();
			}
			return;
		}
		this.holdDirection = direction;
		this.holdWait = HOLD_DELAY;
		this.holdInterval = HOLD_INTERVAL_START;
		this.holdRepeated = false;
		if (EwolObject.getObjectManager() != null) {
			this.holdPeriodic = EwolObject.getObjectManager().periodicCall.connect(this::onHoldPeriodic);
		}
	}

	protected void stopHold() {
		this.holdDirection = 0;
		this.holdRepeated = false;
		if (this.holdPeriodic != null) {
			this.holdPeriodic.close();
			this.holdPeriodic = null;
		}
	}

	/**
	 * @return whether a step button is held and repeating (or about to)
	 */
	protected boolean isHolding() {
		return this.holdDirection != 0;
	}

	private void onHoldPeriodic(final EventTime event) {
		final Button held = this.holdDirection > 0 ? this.widgetButtonUp : this.widgetButtonDown;
		if (this.destroy || getParentWidget() == null || held == null || !held.isPressed()) {
			// destroyed or out of the tree, released outside the button, focus taken away, button disabled
			stopHold();
			return;
		}
		holdTick(event.getTimeDeltaCallSecond());
	}

	@Override
	protected void autoDestroy() {
		// the periodic call must not outlive the widget
		stopHold();
		super.autoDestroy();
	}

	/**
	 * Let time pass for the auto-repeat.
	 * @param seconds the time since the last call
	 */
	protected void holdTick(final float seconds) {
		if (this.holdDirection == 0) {
			return;
		}
		this.holdWait -= seconds;
		int done = 0;
		while (this.holdWait <= 0.0f && this.holdDirection != 0 && done < HOLD_MAX_PER_TICK) {
			this.holdRepeated = true;
			if (!step(this.holdDirection)) {
				// the limit is reached
				stopHold();
				return;
			}
			done++;
			this.holdWait += this.holdInterval;
			this.holdInterval = Math.max(HOLD_INTERVAL_MIN, this.holdInterval * HOLD_ACCELERATION);
		}
		if (done == HOLD_MAX_PER_TICK) {
			this.holdWait = Math.max(this.holdWait, 0.0f);
		}
	}

	// ========================================================================
	// Properties
	// ========================================================================

	protected void onChangePropertyIncrement() {
		// Increment change doesn't require immediate action
	}

	protected void onChangePropertyMantis() {
		showValue();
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
		// the value was set by the application: clamped and shown, without a signal
		this.propertyValue = clamp(this.propertyValue);
		showValue();
		updateButtons();
	}

	public void setIncrement(final long propertyIncrement) {
		if (this.propertyIncrement == propertyIncrement) {
			return;
		}
		this.propertyIncrement = propertyIncrement;
		onChangePropertyIncrement();
	}

	public void setDecimals(final int propertyMantis) {
		if (this.propertyMantis == propertyMantis) {
			return;
		}
		this.propertyMantis = propertyMantis;
		onChangePropertyMantis();
		// the natural width follows the widest number of the range
		requestUpdateSize();
	}

	public void setMax(final long propertyMax) {
		if (this.propertyMax == propertyMax) {
			return;
		}
		this.propertyMax = propertyMax;
		onChangePropertyMax();
		// the natural width follows the widest number of the range
		requestUpdateSize();
	}

	public void setMin(final long propertyMin) {
		if (this.propertyMin == propertyMin) {
			return;
		}
		this.propertyMin = propertyMin;
		onChangePropertyMin();
		// the natural width follows the widest number of the range
		requestUpdateSize();
	}

	public void setValue(final long propertyValue) {
		if (this.propertyValue == propertyValue && !this.draft) {
			return;
		}
		this.propertyValue = propertyValue;
		onChangePropertyValue();
	}

	// ========================================================================
	// Layout
	// ========================================================================

	/**
	 * The icon of a step button: a glyph drawn in the text color of the button, sharper and
	 * better centered than a "-" or "+" of the font.
	 * @param name the icon of the theme ("minus" or "plus")
	 * @return the icon
	 */
	private static Icon stepIcon(final String name) {
		final Icon icon = Icon.create(name);
		icon.setIconSize(STEP_ICON_SIZE);
		// it takes the whole button (centered in it): the frame of the button then fills the height of the
		// entry next to it, not the height of the glyph
		icon.setStretch(true);
		return icon;
	}

	protected void updateGui() {
		subWidgetRemoveAll();
		markToRedraw();
		requestUpdateSize();
		if (this.widgetEntry == null) {
			this.numberEntry = new NumberEntry(this);
			this.widgetEntry = this.numberEntry;
			// the entry takes the width the field is given; the buttons are as high as it
			this.widgetEntry.setGrow(1.0f);
			this.widgetEntry.setStretch(true);
			this.widgetEntry.setStyleName("NumberField.entry");
		}
		if (this.widgetButtonDown == null) {
			this.widgetButtonDown = new Button();
			this.widgetButtonDown.setStyleName("NumberField.down");
			// as high as the entry
			this.widgetButtonDown.setStretch(true);
			this.widgetButtonDown.setSubWidget(stepIcon("minus"));
			// the arrows of the entry step it: Tab goes from one input to the next, not to its buttons
			this.widgetButtonDown.setTabStop(false);
		}
		if (this.widgetButtonUp == null) {
			this.widgetButtonUp = new Button();
			this.widgetButtonUp.setStyleName("NumberField.up");
			this.widgetButtonUp.setStretch(true);
			this.widgetButtonUp.setSubWidget(stepIcon("plus"));
			this.widgetButtonUp.setTabStop(false);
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
	 * The focus goes to the entry where the number is typed (the input itself takes no key): a dialog may open with
	 * the keys on it.
	 */
	@Override
	public void keepFocus() {
		if (this.widgetEntry != null) {
			this.widgetEntry.keepFocus();
			return;
		}
		super.keepFocus();
	}

	/** The focus goes to the entry where the number is typed, on behalf of the keyboard (see {@link #keepFocus()}). */
	@Override
	public void keepFocusFromKeyboard() {
		if (this.widgetEntry != null) {
			this.widgetEntry.keepFocusFromKeyboard();
			return;
		}
		super.keepFocusFromKeyboard();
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
			final Insets margin = box.getMarginPx();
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
	 * frame), around the entry and its steps together. A text that is not valid takes the
	 * {@code invalid} state of the style too.
	 */
	private void drawFocusRing() {
		final Style style = getStyle();
		final int state = StyleState.FOCUSED | (isInvalid() ? StyleState.INVALID : 0);
		final float width = px(style.number("outline-width", state, 0.0f));
		final Color color = style.color("outline-color", state);
		final Vector2f[] bounds = getFrameBounds();
		if (width <= 0.0f || color == null || color.a() <= 0.0f || bounds == null) {
			return;
		}
		final float offset = px(style.number("outline-offset", state, 0.0f));
		final BorderRadius radius = style.radius("border-radius", state, null);
		final BorderRadius frameRadius = radius == null ? new BorderRadius(0.0f) : px(radius);
		this.focusRing.setPaintFillColor(Color.NONE);
		this.focusRing.setPaintStrokeColor(color);
		this.focusRing.addRectangle(bounds[0].less(offset, offset), bounds[1].add(offset, offset), new Insets(width),
				Box.ringRadius(frameRadius, offset));
	}

	@Override
	protected void onDraw() {
		this.focusRing.draw(true);
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new NumberField.
	 * @return a new NumberField
	 */
	public static NumberField create() {
		return new NumberField();
	}

	/**
	 * Fluent method to set value.
	 * @param value the current value
	 * @return this spin for chaining
	 */
	public NumberField value(final long value) {
		setValue(value);
		return this;
	}

	/**
	 * Fluent method to set minimum value.
	 * @param min the minimum value
	 * @return this spin for chaining
	 */
	public NumberField min(final long min) {
		setMin(min);
		return this;
	}

	/**
	 * Fluent method to set maximum value.
	 * @param max the maximum value
	 * @return this spin for chaining
	 */
	public NumberField max(final long max) {
		setMax(max);
		return this;
	}

	/**
	 * Fluent method to set range.
	 * @param min the minimum value
	 * @param max the maximum value
	 * @return this spin for chaining
	 */
	public NumberField range(final long min, final long max) {
		setMin(min);
		setMax(max);
		return this;
	}

	/**
	 * Fluent method to set increment.
	 * @param increment the increment value
	 * @return this spin for chaining
	 */
	public NumberField increment(final long increment) {
		setIncrement(increment);
		return this;
	}

	/**
	 * Fluent method to set mantis (decimal precision).
	 * @param mantis number of decimal places
	 * @return this spin for chaining
	 */
	public NumberField decimals(final int mantis) {
		setDecimals(mantis);
		return this;
	}

	/**
	 * Fluent method to connect a value change callback.
	 * @param callback the callback to invoke when value changes
	 * @return this spin for chaining
	 */
	public NumberField onValueChange(final Consumer<Long> callback) {
		keepConnection(this.signalValue.connect(callback::accept));
		return this;
	}

	/**
	 * Fluent method to connect a double value change callback.
	 * @param callback the callback to invoke when value changes
	 * @return this spin for chaining
	 */
	public NumberField onDoubleValueChange(final Consumer<Double> callback) {
		keepConnection(this.signalValueDouble.connect(callback::accept));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from LinearLayout
	@Override
	public NumberField gap(final float gap) {
		super.gap(gap);
		return this;
	}

	@Override
	public NumberField padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public NumberField add(final Widget widget) {
		super.add(widget);
		return this;
	}

	@Override
	public NumberField add(final Widget... widgets) {
		super.add(widgets);
		return this;
	}

	// from Widget
	@Override
	public NumberField tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public NumberField tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public NumberField visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public NumberField grow() {
		super.grow();
		return this;
	}

	@Override
	public NumberField grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public NumberField stretch() {
		super.stretch();
		return this;
	}

	@Override
	public NumberField stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public NumberField align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public NumberField minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public NumberField minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public NumberField minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public NumberField maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public NumberField maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public NumberField maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public NumberField width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public NumberField height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public NumberField widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public NumberField heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public NumberField clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public NumberField clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public NumberField focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public NumberField tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public NumberField style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public NumberField disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
