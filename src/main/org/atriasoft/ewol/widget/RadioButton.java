package org.atriasoft.ewol.widget;

import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.gale.context.Cursor;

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
 * <p>Event: {@link #CHANGE} ({@link #onChange}), when the user checks the radio, or when its group unchecks it because
 * the user checked another one; {@link #setChecked} never emits it.</p>
 */
public final class RadioButton extends SingleContainer {
	/**
	 * The user checked the radio, or its group unchecked it after the user checked another one (never a setter): the
	 * new state.
	 */
	public static final WidgetEvent<Boolean> CHANGE = WidgetEvent.of(RadioButton.class, "CHANGE");

	/** The gap when the theme has no {@code RadioButton} style. */
	private static final float DEFAULT_GAP = 8.0f;
	private final LinearLayout layout;
	private final RadioMark indicator;
	/** What is shown next to the mark, null for nothing. */
	private Widget content;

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
		subs.setAlign(Alignment.CENTER);
		super.setContent(subs);

		this.indicator = new RadioMark();
		this.indicator.setAlign(Alignment.CENTER);
		subs.add(this.indicator);
		// what the user does to the mark is what the user does to the radio
		this.indicator.onChange((final Boolean value) -> emit(CHANGE, value));

		placeContent(contentWidget);
		applyGap();
	}

	/**
	 * Set the content shown next to the mark (the mark stays): the one there was leaves.
	 * @param newWidget the content
	 * @throws IllegalArgumentException when it is null: {@link #clearContent()} leaves the mark alone
	 */
	@Override
	public void setContent(final Widget newWidget) {
		if (newWidget == null) {
			throw new IllegalArgumentException("RadioButton.setContent(null): clearContent() leaves the mark alone");
		}
		if (newWidget == this.content) {
			return;
		}
		if (this.content != null) {
			this.layout.remove(this.content);
		}
		placeContent(newWidget);
	}

	/** The part only: its frame (or its row) holds the content {@link #getChildren()} gives, a walk of the tree goes through it once. */
	@Override
	List<Widget> treeChildren() {
		final Widget part = getPart();
		return part == null ? List.of() : List.of(part);
	}

	/**
	 * Take the content next to the mark out (it is not destroyed): the mark stays alone.
	 */
	@Override
	public void clearContent() {
		if (this.content == null) {
			return;
		}
		this.layout.remove(this.content);
		this.content = null;
	}

	private void placeContent(final Widget contentWidget) {
		this.content = contentWidget;
		if (contentWidget == null) {
			return;
		}
		// the content takes the rest of the width: a click there selects too
		contentWidget.setGrow(1.0f);
		contentWidget.setAlign(Alignment.LEFT);
		this.layout.add(contentWidget);
		if (contentWidget instanceof final Label label) {
			label.onClick(() -> {
				if (this.content == label) {
					this.indicator.setCheckedByUser(true);
				}
			});
		}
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

	private static Label createLabel(final String text) {
		return new Label(text);
	}

	public boolean isChecked() {
		return this.indicator.isChecked();
	}

	/** @return whether the mark takes the danger state of the theme (a group that must be corrected says so) */
	boolean isInvalid() {
		return this.indicator.isInvalid();
	}

	/** @param invalid whether the mark takes the danger state of the theme */
	void setInvalid(final boolean invalid) {
		this.indicator.setInvalid(invalid);
	}

	/**
	 * Check or uncheck the radio, from the code: {@link #CHANGE} is not emitted (in a {@link RadioGroup}, the group
	 * follows: the other radios are unchecked).
	 * @param value the new state
	 */
	public void setChecked(final boolean value) {
		this.indicator.setChecked(value);
		// in a group, the radio is in the layout of its radios
		final Widget up = getParentWidget();
		if (up != null && up.getParentWidget() instanceof final RadioGroup<?> group) {
			group.onRadioSet(this, value);
		}
	}

	/**
	 * @return the text of the radio when its content is a label, else null
	 */
	public String getText() {
		return this.content instanceof final Label label ? label.getText() : null;
	}

	/**
	 * Change the text next to the mark: the text of its label, or a new label in place of another content.
	 * @param text the text to display
	 */
	public void setText(final String text) {
		if (this.content instanceof final Label label) {
			label.setText(text);
			return;
		}
		setContent(createLabel(text));
	}

	/**
	 * Fluent form of {@link #setText(String)}.
	 * @param text the text to display
	 * @return this radio for chaining
	 */
	public RadioButton text(final String text) {
		setText(text);
		return this;
	}

	/**
	 * Check or uncheck the radio on behalf of the user (its group unchecking it after the user checked another one):
	 * {@link #CHANGE} is emitted when the state changes.
	 * @param value the new state
	 */
	void setCheckedByUser(final boolean value) {
		this.indicator.setCheckedByUser(value);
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

	/**
	 * Add a listener of {@link #CHANGE}, called for each change the user makes, with the new state. It lives as long as
	 * the widget, with nothing to keep; {@code subscribe(CHANGE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public RadioButton onChange(final Consumer<Boolean> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from SingleContainer
	@Override
	public RadioButton content(final Widget widget) {
		super.content(widget);
		return this;
	}

	// from Widget
	@Override
	public RadioButton onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public RadioButton onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public RadioButton id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public RadioButton tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public RadioButton tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public RadioButton shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public RadioButton visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public RadioButton grow() {
		super.grow();
		return this;
	}

	@Override
	public RadioButton grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public RadioButton stretch() {
		super.stretch();
		return this;
	}

	@Override
	public RadioButton stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public RadioButton align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public RadioButton minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public RadioButton minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public RadioButton minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public RadioButton maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public RadioButton maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public RadioButton maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public RadioButton width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public RadioButton height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public RadioButton widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public RadioButton heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public RadioButton clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public RadioButton clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public RadioButton focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public RadioButton tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public RadioButton style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public RadioButton disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public RadioButton cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
