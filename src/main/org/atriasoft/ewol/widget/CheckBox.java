package org.atriasoft.ewol.widget;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.esignal.Signal;
import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;

/**
 * CheckBox widget combining a CheckMark (checkbox indicator) and a Label.
 * Clicking on either the tick or the label toggles the checkbox state.
 *
 * Signals emitted:
 * - signalDown: when checkbox is pressed down
 * - signalUp: when checkbox is released
 * - signalClick: when checkbox is clicked
 * - signalValue: when checkbox value changes (emits the new boolean value)
 */
public class CheckBox extends SingleContainer {

	protected static void eventLabelClick(final CheckBox self) {
		self.signalClick.emit();
	}

	protected static void eventTickClick(final CheckBox self) {
		self.signalClick.emit();
	}

	protected static void eventTickDown(final CheckBox self) {
		self.signalDown.emit();
	}

	protected static void eventTickUp(final CheckBox self) {
		self.signalUp.emit();
	}

	protected static void eventTickValue(final CheckBox self, final Boolean value) {
		self.signalValue.emit(value);
	}

	public SignalEmpty signalDown = new SignalEmpty();

	public SignalEmpty signalUp = new SignalEmpty();

	public SignalEmpty signalClick = new SignalEmpty();

	public Signal<Boolean> signalValue = new Signal<>();

	/** The gap when the theme has no {@code CheckBox} style. */
	private static final float DEFAULT_GAP = 8.0f;
	private final LinearLayout layout;
	private final CheckMark tick;
	private final Label label;

	/**
	 * Default constructor with "No Label" text.
	 */
	public CheckBox() {
		this("No Label");
	}

	/**
	 * Constructor with custom label text.
	 * @param basicLabel The label text to display
	 */
	public CheckBox(final String basicLabel) {
		final LinearLayout subs = new LinearLayout(DisplayMode.HORIZONTAL);
		this.layout = subs;
		subs.setLockExpand(Vector2b.TRUE);
		subs.setGravity(Gravity.CENTER);
		setSubWidget(subs);

		this.tick = new CheckMark();
		this.tick.setExpand(Vector2b.FALSE_TRUE);
		this.tick.setFill(Vector2b.FALSE);
		this.tick.setGravity(Gravity.CENTER);
		subs.subWidgetAdd(this.tick);
		this.tick.signalClick.connectAuto(this, CheckBox::eventTickClick);
		this.tick.signalUp.connectAuto(this, CheckBox::eventTickUp);
		this.tick.signalDown.connectAuto(this, CheckBox::eventTickDown);
		this.tick.signalValue.connectAuto(this, CheckBox::eventTickValue);

		this.label = new Label(basicLabel);
		this.label.setExpand(Vector2b.TRUE);
		this.label.setFill(Vector2b.FALSE);
		this.label.setGravity(Gravity.LEFT);
		subs.subWidgetAdd(this.label);
		this.label.signalPressed.connectAuto(this, CheckBox::eventLabelClick);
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

	@JsonProperty("label")
	@JacksonXmlProperty(isAttribute = true, localName = "label")
	public String getText() {
		return this.label.getText();
	}

	@JsonProperty("value")
	@JacksonXmlProperty(isAttribute = true, localName = "value")
	public boolean isChecked() {
		return this.tick.isChecked();
	}

	/**
	 * Set the label text.
	 * @param value The new label text
	 */
	public void setText(final String value) {
		this.label.setText(value);
	}

	/**
	 * Set the checkbox state.
	 * @param value true for checked, false for unchecked
	 */
	public void setChecked(final boolean value) {
		this.tick.setChecked(value);
	}

	/**
	 * Toggle the checkbox state.
	 */
	public void toggle() {
		setChecked(!isChecked());
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new CheckBox with label.
	 * @param label the label text
	 * @return a new CheckBox
	 */
	public static CheckBox create(final String label) {
		return new CheckBox(label);
	}

	/**
	 * Fluent method to set label text.
	 * @param label the label text
	 * @return this checkbox for chaining
	 */
	public CheckBox text(final String label) {
		setText(label);
		return this;
	}

	/**
	 * Fluent method to set checked state.
	 * @param checked true for checked
	 * @return this checkbox for chaining
	 */
	public CheckBox checked(final boolean checked) {
		setChecked(checked);
		return this;
	}

	/**
	 * Fluent method to connect a value change callback.
	 * @param callback the callback to invoke on value change
	 * @return this checkbox for chaining
	 */
	public CheckBox onValueChange(final java.util.function.Consumer<Boolean> callback) {
		keepConnection(this.signalValue.connect(callback::accept));
		return this;
	}

	/**
	 * Fluent method to connect a click callback.
	 * @param callback the callback to invoke when clicked
	 * @return this checkbox for chaining
	 */
	public CheckBox onClick(final Runnable callback) {
		keepConnection(this.signalClick.connect(callback));
		return this;
	}
}
