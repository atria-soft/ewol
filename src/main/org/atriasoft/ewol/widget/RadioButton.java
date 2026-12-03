package org.atriasoft.ewol.widget;

import org.atriasoft.esignal.Signal;
import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;

/**
 * RadioButton widget combining a {@link RadioMark} (circle indicator) and an arbitrary content widget.
 * Clicking on either the indicator or the content selects this radio button.
 *
 * <p>Unlike {@link CheckBox}, a RadioButton always selects itself on click (never deselects).
 * Deselection is managed by {@link RadioGroup}.</p>
 *
 * <p>Example usage:</p>
 * <pre>{@code
 * // Simple text radio button
 * RadioButton rb = RadioButton.create("Option 1");
 *
 * // Radio button with custom widget content
 * RadioButton rb2 = RadioButton.create(myCustomWidget);
 * }</pre>
 *
 * Signals emitted:
 * - signalDown: when radio button is pressed down
 * - signalUp: when radio button is released
 * - signalClick: when radio button is clicked
 * - signalValue: when radio button value changes (emits the new boolean value)
 */
public class RadioButton extends SingleContainer {

	protected static void eventIndicatorClick(final RadioButton self) {
		self.signalClick.emit();
	}

	protected static void eventIndicatorDown(final RadioButton self) {
		self.signalDown.emit();
	}

	protected static void eventIndicatorUp(final RadioButton self) {
		self.signalUp.emit();
	}

	protected static void eventIndicatorValue(final RadioButton self, final Boolean value) {
		self.signalValue.emit(value);
	}

	protected static void eventContentClick(final RadioButton self) {
		self.signalClick.emit();
		if (!self.indicator.isChecked()) {
			self.indicator.setChecked(true);
		}
	}

	public SignalEmpty signalDown = new SignalEmpty();
	public SignalEmpty signalUp = new SignalEmpty();
	public SignalEmpty signalClick = new SignalEmpty();
	public Signal<Boolean> signalValue = new Signal<>();

	/** The gap when the theme has no {@code RadioButton} style. */
	private static final float DEFAULT_GAP = 8.0f;
	private final LinearLayout layout;
	private final RadioMark indicator;
	private final Widget content;

	/**
	 * Constructor with no content (indicator only).
	 */
	public RadioButton() {
		this((Widget) null);
	}

	/**
	 * Constructor with text label content.
	 * @param labelText The label text to display
	 */
	public RadioButton(final String labelText) {
		this(createLabel(labelText));
	}

	/**
	 * Constructor with arbitrary widget content.
	 * @param contentWidget The widget to display next to the indicator (can be null)
	 */
	public RadioButton(final Widget contentWidget) {
		final LinearLayout subs = new LinearLayout(DisplayMode.HORIZONTAL);
		this.layout = subs;
		subs.setLockExpand(Vector2b.TRUE);
		subs.setGravity(Gravity.CENTER);
		setSubWidget(subs);

		this.indicator = new RadioMark();
		this.indicator.setExpand(Vector2b.FALSE_TRUE);
		this.indicator.setFill(Vector2b.FALSE);
		this.indicator.setGravity(Gravity.CENTER);
		subs.subWidgetAdd(this.indicator);
		this.indicator.signalClick.connectAuto(this, RadioButton::eventIndicatorClick);
		this.indicator.signalUp.connectAuto(this, RadioButton::eventIndicatorUp);
		this.indicator.signalDown.connectAuto(this, RadioButton::eventIndicatorDown);
		this.indicator.signalValue.connectAuto(this, RadioButton::eventIndicatorValue);

		if (contentWidget != null) {
			this.content = contentWidget;
			this.content.setExpand(Vector2b.TRUE);
			this.content.setFill(Vector2b.FALSE);
			this.content.setGravity(Gravity.LEFT);
			subs.subWidgetAdd(this.content);
			if (this.content instanceof Label) {
				((Label) this.content).signalPressed.connectAuto(this, RadioButton::eventContentClick);
			}
		} else {
			this.content = null;
		}
		applyGap();
	}

	/** The space between the indicator and its content: the {@code gap} of the style (a metric of the theme). */
	private void applyGap() {
		this.layout.setGap(getStyle().number("gap", StyleState.NORMAL, DEFAULT_GAP));
	}

	@Override
	public void calculateMinMaxSize() {
		// After a theme switch the window is laid out again: the new gap is taken here.
		applyGap();
		super.calculateMinMaxSize();
	}

	private static Label createLabel(final String text) {
		return new Label(text);
	}

	public boolean isChecked() {
		return this.indicator.isChecked();
	}

	public void setChecked(final boolean value) {
		this.indicator.setChecked(value);
	}

	/**
	 * Get the content widget (may be null).
	 * @return the content widget
	 */
	public Widget getContent() {
		return this.content;
	}

	/**
	 * Get the radio indicator widget.
	 * @return the indicator
	 */
	public RadioMark getIndicator() {
		return this.indicator;
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	public static RadioButton create() {
		return new RadioButton();
	}

	public static RadioButton create(final String label) {
		return new RadioButton(label);
	}

	public static RadioButton create(final Widget content) {
		return new RadioButton(content);
	}

	public RadioButton checked(final boolean selected) {
		setChecked(selected);
		return this;
	}

	public RadioButton onValueChange(final java.util.function.Consumer<Boolean> callback) {
		keepConnection(this.signalValue.connect(callback::accept));
		return this;
	}

	public RadioButton onClick(final Runnable callback) {
		keepConnection(this.signalClick.connect(callback));
		return this;
	}
}
