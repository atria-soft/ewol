package org.atriasoft.ewol.widget;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.esignal.Signal;
import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.etk.Dimension2f;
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

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from SingleContainer
	@Override
	public CheckBox child(final Widget widget) {
		super.child(widget);
		return this;
	}

	// from Widget
	@Override
	public CheckBox tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public CheckBox tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public CheckBox expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public CheckBox expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public CheckBox expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public CheckBox fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public CheckBox fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public CheckBox fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public CheckBox expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public CheckBox expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public CheckBox expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public CheckBox gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public CheckBox visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public CheckBox minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public CheckBox minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public CheckBox minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public CheckBox minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public CheckBox maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public CheckBox maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public CheckBox maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public CheckBox maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
		return this;
	}

	@Override
	public CheckBox focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public CheckBox tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public CheckBox style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public CheckBox disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
