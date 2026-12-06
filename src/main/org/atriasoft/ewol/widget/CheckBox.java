package org.atriasoft.ewol.widget;

import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.gale.context.Cursor;
import java.util.function.Consumer;

/**
 * A box the user ticks, and its text (a click on either toggles it).
 * <pre>{@code
 * CheckBox.create("Send me the newsletter").checked(true)
 *         .onChange(checked -> settings.setNewsletter(checked));
 * }</pre>
 *
 * <p>Event: {@link #CHANGE} ({@link #onChange}), when the user checks or unchecks the box; {@link #setChecked} never
 * emits it.</p>
 */
public final class CheckBox extends CompoundWidget {
	/** The user checked or unchecked the box (never a setter): the new state. */
	public static final WidgetEvent<Boolean> CHANGE = WidgetEvent.of(CheckBox.class, "CHANGE");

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
		subs.setAlign(Alignment.CENTER);
		setPart(subs);

		this.tick = new CheckMark();
		this.tick.setAlign(Alignment.CENTER);
		subs.add(this.tick);
		// what the user does to the mark is what the user does to the box
		this.tick.onChange((final Boolean value) -> emit(CHANGE, value));

		this.label = new Label(basicLabel);
		// the label takes the rest of the width: a click there ticks too
		this.label.setGrow(1.0f);
		this.label.setAlign(Alignment.LEFT);
		subs.add(this.label);
		this.label.onClick(this.tick::toggleByUser);
		applyGap();
	}

	/** The space between the indicator and its content: the {@code gap} of the style (a metric of the theme). */
	private void applyGap() {
		this.layout.setGap(getStyle().number("gap", StyleState.NORMAL, DEFAULT_GAP));
	}

	@Override
	protected void measure() {
		// After a theme switch the window is laid out again: the new gap is taken here.
		applyGap();
		super.measure();
	}

	public String getText() {
		return this.label.getText();
	}

	public boolean isChecked() {
		return this.tick.isChecked();
	}

	/**
	 * @return true while the check box shows that it must be corrected ({@link #setInvalid(boolean)})
	 */
	public boolean isInvalid() {
		return this.tick.isInvalid();
	}

	/**
	 * Show that the state is not valid (a form that needs the box ticked): the box of the tick takes the danger color
	 * of the theme (the {@code invalid} state of the {@code CheckMark} style). The application decides when
	 * ({@code Form.error}).
	 * @param invalid true for the invalid state
	 */
	public void setInvalid(final boolean invalid) {
		this.tick.setInvalid(invalid);
	}

	/**
	 * Fluent {@link #setInvalid(boolean)}.
	 * @param invalid true for the invalid state
	 * @return this check box
	 */
	public CheckBox invalid(final boolean invalid) {
		setInvalid(invalid);
		return this;
	}

	/**
	 * Set the label text.
	 * @param value The new label text
	 */
	public void setText(final String value) {
		this.label.setText(value);
	}

	/**
	 * Set the checkbox state, from the code: {@link #CHANGE} is not emitted.
	 * @param value true for checked, false for unchecked
	 */
	public void setChecked(final boolean value) {
		this.tick.setChecked(value);
	}

	/**
	 * Toggle the checkbox state, from the code: {@link #CHANGE} is not emitted.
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
	 * Add a listener of {@link #CHANGE}, called for each change the user makes, with the new state. It lives as long as
	 * the widget, with nothing to keep; {@code subscribe(CHANGE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public CheckBox onChange(final Consumer<Boolean> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public CheckBox onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public CheckBox onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public CheckBox id(final String id) {
		super.id(id);
		return this;
	}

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
	public CheckBox shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public CheckBox visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public CheckBox grow() {
		super.grow();
		return this;
	}

	@Override
	public CheckBox grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public CheckBox stretch() {
		super.stretch();
		return this;
	}

	@Override
	public CheckBox stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public CheckBox align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public CheckBox minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public CheckBox minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public CheckBox minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public CheckBox maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public CheckBox maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public CheckBox maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public CheckBox width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public CheckBox height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public CheckBox widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public CheckBox heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public CheckBox clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public CheckBox clearMaxSize() {
		super.clearMaxSize();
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

	@Override
	public CheckBox cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
