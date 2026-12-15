package org.atriasoft.ewol.widget;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.function.Consumer;

import org.atriasoft.esignal.Connection;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.EventTime;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.model.SpinPosition;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * NumberField widget allowing the user to select a numeric value using +/- buttons, the keyboard, the
 * mouse wheel or direct entry.
 * <pre>{@code
 * NumberField.create().range(0, 130).value(30)
 *         .onChange(age -> person.setAge(age.intValue()));    // a double
 * }</pre>
 *
 * <p>The value, the range and the step are numbers ({@code double}); {@link #decimals(int)} says how many
 * decimals are shown and typed: {@code NumberField.create().range(0, 1).decimals(2).value(0.5)} shows "0.50" and
 * steps by 0.01 (one unit of the last decimal, unless {@link #increment(double)} says otherwise). The value is
 * rounded to the decimals (half up) and kept in the range; the value asked for is kept, so the setters work in any
 * order: {@code value(25).range(0, 100)} gives 25, and {@code range(0, 10).value(25)} gives 10 until a wider range
 * comes.</p>
 *
 * <p>What the user types is applied at once when it is a number inside the range, but the range is only
 * enforced on commit (Enter, loss of the focus, a step): a text out of the range or not a number is shown
 * in the {@link StyleState#INVALID} state of the entry until then.</p>
 *
 * <p>Event: {@link #CHANGE} ({@link #onChange}), when the user changes the value (typed and committed, a step, a
 * key, the wheel). The setters never emit, even when a new range or new decimals move the value.</p>
 *
 * @ingroup ewolWidgetGroup
 */
public final class NumberField extends CompoundWidget {
	private static final Logger LOGGER = LoggerFactory.getLogger(NumberField.class);
	/** The size of the minus and plus glyphs of the step buttons, in pixels. */
	private static final float STEP_ICON_SIZE = 14.0f;
	/** The step buttons take the height of the row, not the width. */
	/** The most decimals a scaled long can hold. */
	private static final int MAX_MANTIS = 18;
	/** The steps of Page Up and Page Down. */
	private static final int PAGE_STEPS = 10;
	/** Seconds a step button is held before it repeats. */
	private static final float HOLD_DELAY = 0.4f;
	/** Seconds between the first repeats of a held step button. */
	private static final float HOLD_INTERVAL_START = 0.15f;
	/** Seconds between the last repeats (the fastest) of a held step button. */
	private static final float HOLD_INTERVAL_MIN = 0.03f;
	/** What the interval of the repeat is multiplied by after each repeat. */
	private static final float HOLD_ACCELERATION = 0.85f;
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

		NumberEntry(final NumberField owner) {
			this.owner = owner;
		}

		@Override
		protected void onLostFocus() {
			super.onLostFocus();
			this.owner.onEntryLostFocus();
		}

		/** The keys of a text field, and Up, Down, Page Up and Page Down: the steps of the number (see {@code onKey}). */
		@Override
		protected boolean editsTextWith(final KeySpecial special, final Character unicodeValue,
				final KeyKeyboard kbMove) {
			// held with Control, Alt or Meta, a step key stays a shortcut of the window: the field claims Ctrl+A only
			final boolean chord = special != null && !special.getAltGr()
					&& (special.getCtrl() || special.getAlt() || special.getMeta());
			return !chord && (kbMove == KeyKeyboard.UP || kbMove == KeyKeyboard.DOWN || kbMove == KeyKeyboard.PAGE_UP
					|| kbMove == KeyKeyboard.PAGE_DOWN) || super.editsTextWith(special, unicodeValue, kbMove);
		}

		/** A number field is as wide as the widest number of its range (a few digits), not twenty characters. */
		@Override
		protected float getNaturalTextWidth() {
			final long min = this.owner.propertyMin;
			final long max = this.owner.propertyMax;
			if (min == Long.MIN_VALUE || max == Long.MAX_VALUE) {
				return px(this.owner.unboundedTextWidth);
			}
			final int mantis = this.owner.propertyMantis;
			return Math.max(measureText(format(min, mantis)), measureText(format(max, mantis))) + px(TEXT_ROOM);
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

	/** The user changed the value (typed and committed, a step, a key, the wheel; never a setter): the new value. */
	public static final WidgetEvent<Double> CHANGE = WidgetEvent.of(NumberField.class, "CHANGE");

	private SpinPosition propertySpinMode = SpinPosition.RIGHT_RIGHT;
	private float unboundedTextWidth = UNBOUNDED_TEXT_WIDTH;

	/** The value asked for (by the code or the user), before the rounding and the range. */
	private double requestedValue = 0.0;
	private double requestedMin = Double.NEGATIVE_INFINITY;
	private double requestedMax = Double.POSITIVE_INFINITY;
	/** The step, null for one unit of the last decimal. */
	private Double requestedIncrement = null;

	// The same, scaled by the decimals (150 is 1.50 with 2 decimals): what the entry, the steps and the range use
	private long propertyValue = 0;
	private long propertyMin = Long.MIN_VALUE;
	private long propertyMax = Long.MAX_VALUE;
	private long propertyIncrement = 1;
	private int propertyMantis = 0;

	/** The entry: the tests reach it through their TestAccess (a NumberField is final). */
	TextField widgetEntry = null;
	Button widgetButtonDown = null;
	Button widgetButtonUp = null;
	private NumberEntry numberEntry = null;

	/** What is shown in the entry was typed by the user (and may not be the value yet). */
	private boolean draft = false;
	/** The style of the entry given by a table that edits a cell with this field (null: the usual one). */
	private String entryStyleOverride = null;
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
	 * The row of the entry and its step buttons: a part of the field, which groups them by the alignment of the field.
	 */
	private final class StepRow extends LinearLayout {
		StepRow() {
			super(DisplayMode.HORIZONTAL);
		}

		@Override
		protected Alignment getChildAlign() {
			return NumberField.this.getChildAlign();
		}
	}

	/** The entry and its step buttons, in the order of {@link #getSpinMode()}. */
	private final StepRow row = new StepRow();

	/**
	 * Default constructor.
	 */
	public NumberField() {
		// a control: its natural size (the row of its parts fills it)
		this.propertyStretch = false;
		setPart(this.row);
		connectGui();
	}

	/** The entry and its buttons are centered on each other; the field itself sits where its parent puts it. */
	@Override
	protected Alignment getDefaultChildAlign() {
		return Alignment.CENTER;
	}

	/**
	 * Apply a new value as the user does (a commit), clamping it to the range: the entry shows it, {@link #CHANGE}
	 * is emitted when it changes.
	 * @param value the new value, scaled
	 */
	private void checkValue(final long value) {
		this.draft = false;
		applyValue(clamp(value));
		showValue();
	}

	private long clamp(final long value) {
		return Math.max(this.propertyMin, Math.min(this.propertyMax, value));
	}

	/**
	 * Store a value the user gave and tell it when it changes (the entry is not touched).
	 * @param value the value, scaled and already clamped
	 */
	private void applyValue(final long value) {
		final boolean changed = this.propertyValue != value;
		this.propertyValue = value;
		this.requestedValue = unscale(value);
		updateButtons();
		if (changed) {
			emit(CHANGE, getValue());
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
		requestRedraw();
	}

	/**
	 * Show that the number is no valid value (or that it is again): the frame and the ring of the whole input take the
	 * danger color of the theme (the {@code invalid} state). The input does it itself for a typed text that is not a
	 * number or out of the range, and clears it when the text is right or the value set; the application marks a number
	 * its own rules refuse ({@code Form.error}).
	 * @param invalid true for the invalid state
	 */
	public void setInvalid(final boolean invalid) {
		if (this.numberEntry != null && this.numberEntry.isInvalid() != invalid) {
			this.numberEntry.setInvalid(invalid);
			// the ring of the whole input follows
			requestRedraw();
		}
	}

	/**
	 * @return whether the text of the entry is a number out of the range, or not a number
	 */
	public boolean isInvalid() {
		return this.numberEntry != null && this.numberEntry.isInvalid();
	}

	/**
	 * Fluent {@link #setInvalid(boolean)}.
	 * @param invalid true for the invalid state
	 * @return this input
	 */
	public NumberField invalid(final boolean invalid) {
		setInvalid(invalid);
		return this;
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
				this.numberEntry.requestFocus();
			}
			// a disabled button gets no release
			button.cancelPress();
		}
		button.setDisabled(!enabled);
	}

	/**
	 * Connect the entry and the buttons to their callbacks (once: they live as long as the field).
	 */
	private void connectGui() {
		updateGui();
		this.widgetEntry.onChange(this::onCallbackModify);
		this.widgetEntry.onSubmit(this::onCallbackEnter);
		this.widgetButtonUp.onClick(this::onCallbackUp);
		this.widgetButtonUp.onPress(this::onHoldUpStart);
		this.widgetButtonUp.onRelease(this::onHoldEnd);
		this.widgetButtonDown.onClick(this::onCallbackDown);
		this.widgetButtonDown.onPress(this::onHoldDownStart);
		this.widgetButtonDown.onRelease(this::onHoldEnd);
		refresh();
	}

	// ========================================================================
	// Scaled values
	// ========================================================================

	/**
	 * The scaled value of a number with the decimals of the field: rounded half up, saturated, infinities at the ends.
	 */
	private long scale(final double value) {
		if (value == Double.POSITIVE_INFINITY) {
			return Long.MAX_VALUE;
		}
		if (value == Double.NEGATIVE_INFINITY) {
			return Long.MIN_VALUE;
		}
		final BigInteger scaled = BigDecimal.valueOf(value).setScale(scaleOf(this.propertyMantis), RoundingMode.HALF_UP)
				.unscaledValue();
		if (scaled.bitLength() > 63) {
			return scaled.signum() > 0 ? Long.MAX_VALUE : Long.MIN_VALUE;
		}
		return scaled.longValue();
	}

	/** The number of a scaled value (the double nearest to it). */
	private double unscale(final long value) {
		return BigDecimal.valueOf(value, scaleOf(this.propertyMantis)).doubleValue();
	}

	/**
	 * Apply what the code asked for (the value, the range, the step, the decimals): the value is rounded and kept in
	 * the range, the entry shows it; nothing is emitted.
	 */
	private void refresh() {
		this.propertyMin = scale(this.requestedMin);
		this.propertyMax = scale(this.requestedMax);
		this.propertyIncrement = this.requestedIncrement == null ? 1 : Math.max(1, scale(this.requestedIncrement));
		this.propertyValue = clamp(scale(this.requestedValue));
		showValue();
		updateButtons();
		requestRedraw();
	}

	private static void checkNumber(final String call, final double value) {
		if (Double.isNaN(value)) {
			throw new IllegalArgumentException("NumberField." + call + "(NaN): give a number");
		}
	}

	/**
	 * A finite number must fit in the field with its decimals (the field counts in units of the last decimal, at most
	 * about 9.2e18 of them).
	 */
	private static void checkFits(final String call, final String what, final double value, final int decimals) {
		if (Double.isInfinite(value)) {
			return;
		}
		final BigInteger scaled = BigDecimal.valueOf(value).setScale(scaleOf(decimals), RoundingMode.HALF_UP)
				.unscaledValue();
		if (scaled.bitLength() > 63) {
			throw new IllegalArgumentException("NumberField." + call + ": " + what + " " + value + " does not fit with "
					+ decimals + " decimals (9.2e18 units of the last decimal at most): give fewer decimals or a"
					+ " smaller number");
		}
	}

	// ========================================================================
	// Properties
	// ========================================================================

	/**
	 * @return the step of the buttons and the keys (one unit of the last decimal unless set)
	 */
	public double getIncrement() {
		return unscale(this.propertyIncrement);
	}

	/**
	 * @return the number of decimals shown and typed
	 */
	public int getDecimals() {
		return this.propertyMantis;
	}

	/**
	 * @return the maximum ({@link Double#POSITIVE_INFINITY} for none)
	 */
	public double getMax() {
		return this.requestedMax;
	}

	/**
	 * @return the minimum ({@link Double#NEGATIVE_INFINITY} for none)
	 */
	public double getMin() {
		return this.requestedMin;
	}

	/**
	 * @return the value, rounded to the decimals and in the range
	 */
	public double getValue() {
		return unscale(this.propertyValue);
	}

	/**
	 * Set the value, from the code ({@link #CHANGE} is not emitted): it is rounded to the decimals and kept in the
	 * range, and the value asked for is kept (a wider range given later lets it through). The entry shows it, a text
	 * the user was typing is dropped.
	 * @param value the value
	 * @throws IllegalArgumentException for NaN, an infinity, or a number that does not fit with the decimals
	 */
	public void setValue(final double value) {
		checkNumber("setValue", value);
		if (Double.isInfinite(value)) {
			throw new IllegalArgumentException("NumberField.setValue(" + value
					+ "): give a finite number (the range keeps the value in it)");
		}
		checkFits("setValue(" + value + ")", "the value", value, this.propertyMantis);
		this.requestedValue = value;
		this.draft = false;
		refresh();
	}

	/**
	 * Set the minimum, from the code: the value is kept in the new range, without {@link #CHANGE}. While the minimum
	 * is above the maximum (one of them set, the other one not yet), the value stays at the minimum; give both at once
	 * with {@link #range(double, double)}.
	 * @param min the minimum ({@link Double#NEGATIVE_INFINITY} for none)
	 * @throws IllegalArgumentException for NaN, or a number that does not fit with the decimals
	 */
	public void setMin(final double min) {
		checkNumber("setMin", min);
		checkFits("setMin(" + min + ")", "the minimum", min, this.propertyMantis);
		this.requestedMin = min;
		refresh();
		// the natural width follows the widest number of the range
		requestLayout();
	}

	/**
	 * Set the maximum, from the code: the value is kept in the new range, without {@link #CHANGE} (see
	 * {@link #setMin(double)}).
	 * @param max the maximum ({@link Double#POSITIVE_INFINITY} for none)
	 * @throws IllegalArgumentException for NaN, or a number that does not fit with the decimals
	 */
	public void setMax(final double max) {
		checkNumber("setMax", max);
		checkFits("setMax(" + max + ")", "the maximum", max, this.propertyMantis);
		this.requestedMax = max;
		refresh();
		requestLayout();
	}

	/**
	 * Set the range, from the code: the value is kept in it, without {@link #CHANGE}.
	 * @param min the minimum ({@link Double#NEGATIVE_INFINITY} for none)
	 * @param max the maximum ({@link Double#POSITIVE_INFINITY} for none)
	 * @throws IllegalArgumentException for NaN, a minimum above the maximum, or a number that does not fit with the
	 *         decimals
	 */
	public void setRange(final double min, final double max) {
		checkNumber("setRange", min);
		checkNumber("setRange", max);
		if (min > max) {
			throw new IllegalArgumentException("NumberField.setRange(" + min + ", " + max
					+ "): the minimum is above the maximum");
		}
		checkFits("setRange(" + min + ", " + max + ")", "the minimum", min, this.propertyMantis);
		checkFits("setRange(" + min + ", " + max + ")", "the maximum", max, this.propertyMantis);
		this.requestedMin = min;
		this.requestedMax = max;
		refresh();
		requestLayout();
	}

	/**
	 * Set the step of the buttons, the arrows and the wheel (Page Up and Page Down take ten). It is rounded to the
	 * decimals; less than one unit of the last decimal steps by one unit.
	 * @param increment the step, above 0
	 * @throws IllegalArgumentException for a step that is not a number above 0, or does not fit with the decimals
	 */
	public void setIncrement(final double increment) {
		if (!(increment > 0.0) || Double.isInfinite(increment)) {
			throw new IllegalArgumentException("NumberField.setIncrement(" + increment + "): give a step above 0");
		}
		checkFits("setIncrement(" + increment + ")", "the step", increment, this.propertyMantis);
		this.requestedIncrement = increment;
		refresh();
	}

	/**
	 * Set the width of the text of a field that has no range (a minimum or a maximum of infinity), which is 80 logical
	 * pixels by default: a field that has a range is as wide as its widest number. A grid that puts three fields in a row
	 * asks for less.
	 * @param width the width of the text in logical pixels, at least 8
	 */
	public void setUnboundedTextWidth(final float width) {
		this.unboundedTextWidth = Math.max(8.0f, width);
		requestLayout();
	}

	/**
	 * @return the width of the text of a field without a range, in logical pixels
	 */
	public float getUnboundedTextWidth() {
		return this.unboundedTextWidth;
	}

	/**
	 * Set the number of decimals shown and typed: the value, the range and the step are rounded to them again (from
	 * what was asked for), without {@link #CHANGE}.
	 * @param decimals 0 to 18
	 * @throws IllegalArgumentException outside 0 to 18, or when the value, the range or the step does not fit with
	 *         them
	 */
	public void setDecimals(final int decimals) {
		if (decimals < 0 || decimals > MAX_MANTIS) {
			throw new IllegalArgumentException("NumberField.setDecimals(" + decimals + "): give 0 to " + MAX_MANTIS
					+ " decimals");
		}
		if (this.propertyMantis == decimals) {
			return;
		}
		final String call = "setDecimals(" + decimals + ")";
		checkFits(call, "the value", this.requestedValue, decimals);
		checkFits(call, "the minimum", this.requestedMin, decimals);
		checkFits(call, "the maximum", this.requestedMax, decimals);
		if (this.requestedIncrement != null) {
			checkFits(call, "the step", this.requestedIncrement, decimals);
		}
		this.propertyMantis = decimals;
		this.draft = false;
		refresh();
		// the natural width follows the widest number of the range
		requestLayout();
	}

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
	 * Give the entry another style than the usual ones (a {@link Table} puts the frame of its editors there).
	 * @param styleName the style of the entry, null for the usual one
	 */
	void setEntryStyleName(final String styleName) {
		this.entryStyleOverride = styleName;
		updateGui();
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
	 * Move the value by a number of increments, as the buttons and the keys do (the typed text, when it is a number,
	 * is the start): the result is clamped to the range and shown, and {@link #CHANGE} is emitted when it changed.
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
	 * Validate what the user typed, as Enter does: out of the range it is moved into it, not a number it is dropped
	 * for the last value ({@link #CHANGE} is emitted when the value changes). Nothing changes when the text is the
	 * value.
	 */
	public void commit() {
		commitChecked();
	}

	/**
	 * Tell whether the user is typing: the text was changed by typing and not validated yet (by Enter, by a step or
	 * by leaving the field). An inspector does not overwrite a field in that state.
	 * @return true while a typed text waits for its validation
	 */
	public boolean isEditing() {
		return this.draft;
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

	private void onCallbackDown() {
		LOGGER.debug("NumberField decrement button clicked");
		if (isClickAfterHold()) {
			return;
		}
		step(-1);
	}

	private void onCallbackUp() {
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
	private void onCallbackEnter(final String value) {
		if (!commitChecked() && this.widgetEntry != null) {
			this.widgetEntry.consumeEnter();
		}
	}

	private void onCallbackModify(final String value) {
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
	protected boolean systemEventEntry(final EntrySystem event) {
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
	protected boolean systemEventInput(final InputSystem event) {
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
	void startHold(final int direction) {
		stopHold();
		final Button button = direction > 0 ? this.widgetButtonUp : this.widgetButtonDown;
		if (button != null && button.isDisabled()) {
			// pressed while disabled (the loss of the focus of the entry moved the value to the limit): no
			// release will come, there is nothing to hold, and the keyboard goes back to the entry
			button.cancelPress();
			if (this.numberEntry != null) {
				this.numberEntry.requestFocus();
			}
			return;
		}
		this.holdDirection = direction;
		this.holdWait = HOLD_DELAY;
		this.holdInterval = HOLD_INTERVAL_START;
		this.holdRepeated = false;
		this.holdPeriodic = UiLoop.FRAME.connect(this::onHoldPeriodic);
	}

	void stopHold() {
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
	boolean isHolding() {
		return this.holdDirection != 0;
	}

	private void onHoldPeriodic(final EventTime event) {
		final Button held = this.holdDirection > 0 ? this.widgetButtonUp : this.widgetButtonDown;
		if (isDisposed() || getParentWidget() == null || held == null || !held.isPressed()) {
			// destroyed or out of the tree, released outside the button, focus taken away, button disabled
			stopHold();
			return;
		}
		holdTick(event.getTimeDeltaCallSecond());
	}

	@Override
	protected void onDispose() {
		// the periodic call must not outlive the widget
		stopHold();
		super.onDispose();
	}

	/**
	 * Let time pass for the auto-repeat.
	 * @param seconds the time since the last call
	 */
	void holdTick(final float seconds) {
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

	private void updateGui() {
		this.row.clear();
		requestRedraw();
		requestLayout();
		if (this.widgetEntry == null) {
			this.numberEntry = new NumberEntry(this);
			this.widgetEntry = this.numberEntry;
			// the entry takes the width the field is given; the buttons are as high as it
			this.widgetEntry.setGrow(1.0f);
			this.widgetEntry.setStretch(true);
		}
		// with no step button the entry is a whole text field: its own margin and corners (no square side for a button)
		final String entryStyle = this.entryStyleOverride != null ? this.entryStyleOverride
				: this.propertySpinMode == SpinPosition.NONE_NONE ? "NumberField.entry.alone" : "NumberField.entry";
		if (!entryStyle.equals(this.widgetEntry.getStyleName())) {
			this.widgetEntry.setStyleName(entryStyle);
		}
		if (this.widgetButtonDown == null) {
			this.widgetButtonDown = new Button();
			this.widgetButtonDown.setStyleName("NumberField.down");
			// as high as the entry
			this.widgetButtonDown.setStretch(true);
			this.widgetButtonDown.setContent(stepIcon("minus"));
			// the arrows of the entry step it: Tab goes from one input to the next, not to its buttons
			this.widgetButtonDown.setTabStop(false);
		}
		if (this.widgetButtonUp == null) {
			this.widgetButtonUp = new Button();
			this.widgetButtonUp.setStyleName("NumberField.up");
			this.widgetButtonUp.setStretch(true);
			this.widgetButtonUp.setContent(stepIcon("plus"));
			this.widgetButtonUp.setTabStop(false);
		}
		switch (this.propertySpinMode) {
			case NONE_NONE:
				this.row.add(this.widgetEntry);
				break;
			case NONE_RIGHT:
				this.row.add(this.widgetEntry);
				this.row.add(this.widgetButtonUp);
				break;
			case LEFT_NONE:
				this.row.add(this.widgetButtonDown);
				this.row.add(this.widgetEntry);
				break;
			case LEFT_RIGHT:
				this.row.add(this.widgetButtonDown);
				this.row.add(this.widgetEntry);
				this.row.add(this.widgetButtonUp);
				break;
			case LEFT_LEFT:
				this.row.add(this.widgetButtonDown);
				this.row.add(this.widgetButtonUp);
				this.row.add(this.widgetEntry);
				break;
			case RIGHT_RIGHT:
				this.row.add(this.widgetEntry);
				this.row.add(this.widgetButtonDown);
				this.row.add(this.widgetButtonUp);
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
	public void requestFocus(final FocusCause cause) {
		if (this.widgetEntry != null) {
			this.widgetEntry.requestFocus(cause);
			return;
		}
		super.requestFocus(cause);
	}

	/**
	 * The frame of the whole input, in the input: from the frame of its first part to the one of
	 * its last (their margins, the room of the ring, around it).
	 * @return the start and the stop of the frame, null without a part
	 */
	Vector2f[] getFrameBounds() {
		Vector2f start = null;
		Vector2f stop = null;
		for (final Widget part : this.row.getChildren()) {
			if (!(part instanceof final AbstractBox box)) {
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

	/** The ring of the focus is drawn around a group this input belongs to ({@link InputGroup}): none of its own. */
	private boolean ringByGroup = false;

	/**
	 * A group that draws one focus ring around its parts takes the ring of this input away.
	 * @param byGroup true when the group draws the ring
	 */
	void setRingByGroup(final boolean byGroup) {
		if (this.ringByGroup != byGroup) {
			this.ringByGroup = byGroup;
			requestRedraw();
		}
	}

	/**
	 * Join the input to the parts of a group on its sides: the corners and the margin of its first and last box go (the
	 * buttons of the steps count: they are inside the frame of the input).
	 * @param left true when a part of the group lies on the left
	 * @param right true when a part of the group lies on the right
	 */
	void joinInGroup(final boolean left, final boolean right) {
		AbstractBox first = null;
		AbstractBox last = null;
		for (final Widget part : this.row.getChildren()) {
			if (part instanceof final AbstractBox box) {
				if (first == null) {
					first = box;
				}
				last = box;
			}
		}
		if (first == null) {
			return;
		}
		if (first == last) {
			InputGroup.join(first, left, right);
		} else {
			InputGroup.join(first, left, false);
			InputGroup.join(last, false, right);
		}
	}

	@Override
	protected void onRegenerateDisplay() {
		super.onRegenerateDisplay();
		final boolean focused = isEntryFocused() && !this.ringByGroup;
		if (!consumeRedraw() && focused == this.drawnFocused) {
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
		final Vector2f ringStart = bounds[0].less(offset, offset);
		this.focusRing.addRectangle(ringStart, bounds[1].add(offset, offset).less(ringStart), new Insets(width),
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
	 * Fluent method to set the value (see {@link #setValue(double)}).
	 * @param value the value
	 * @return this field for chaining
	 */
	public NumberField value(final double value) {
		setValue(value);
		return this;
	}

	/**
	 * Fluent method to set the minimum (see {@link #setMin(double)}).
	 * @param min the minimum
	 * @return this field for chaining
	 */
	public NumberField min(final double min) {
		setMin(min);
		return this;
	}

	/**
	 * Fluent method to set the maximum (see {@link #setMax(double)}).
	 * @param max the maximum
	 * @return this field for chaining
	 */
	public NumberField max(final double max) {
		setMax(max);
		return this;
	}

	/**
	 * Fluent method to set the range (see {@link #setRange(double, double)}).
	 * @param min the minimum
	 * @param max the maximum
	 * @return this field for chaining
	 */
	public NumberField range(final double min, final double max) {
		setRange(min, max);
		return this;
	}

	/**
	 * Fluent method to set the step (see {@link #setIncrement(double)}).
	 * @param increment the step, above 0
	 * @return this field for chaining
	 */
	public NumberField increment(final double increment) {
		setIncrement(increment);
		return this;
	}

	/**
	 * Fluent method to set the number of decimals (see {@link #setDecimals(int)}).
	 * @param decimals 0 to 18
	 * @return this field for chaining
	 */
	public NumberField decimals(final int decimals) {
		setDecimals(decimals);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called for each change the user makes, with the new value. It lives as long as
	 * the widget, with nothing to keep; {@code subscribe(CHANGE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public NumberField onChange(final Consumer<Double> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public NumberField onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public NumberField onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public NumberField id(final String id) {
		super.id(id);
		return this;
	}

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
	public NumberField shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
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

	@Override
	public NumberField cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
