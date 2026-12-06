package org.atriasoft.ewol.widget;

import java.util.function.Consumer;

import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.gale.context.Cursor;

/**
 * An on/off toggle: a track with a knob that slides to the right when on, and its text beside it (a click on either
 * toggles it). The settings of an application or a game: music on, fullscreen, invert the mouse.
 * <pre>{@code
 * Switch.create("Music").checked(settings.isMusic())
 *         .onChange(on -> settings.setMusic(on));
 * }</pre>
 *
 * <p>The keyboard: a tab stop; Space or Enter toggles it. The knob slides with the theme's transition (the item that
 * names {@code knob}, {@code SwitchMark} style) when the user toggles it, never when the animations are off, and jumps
 * when the code sets the state. The text is a plain text or a {@code _T{key}}, which follows the language as a
 * {@link Label} does; an empty text leaves the switch alone.</p>
 *
 * <p>Event: {@link #CHANGE} ({@link #onChange}), when the user turns it on or off; {@link #setChecked} and
 * {@link #toggle} never emit it.</p>
 */
public final class Switch extends CompoundWidget {
	/** The user turned the switch on or off (never a setter): the new state. */
	public static final WidgetEvent<Boolean> CHANGE = WidgetEvent.of(Switch.class, "CHANGE");

	/** The gap when the theme has no {@code Switch} style. */
	private static final float DEFAULT_GAP = 8.0f;
	private final LinearLayout layout;
	private final SwitchMark mark;
	private final Label label;

	/** A switch without text. */
	public Switch() {
		this("");
	}

	/**
	 * A switch with its text.
	 * @param text the text beside the switch: a plain text or a {@code _T{key}}
	 */
	public Switch(final String text) {
		final LinearLayout subs = new LinearLayout(DisplayMode.HORIZONTAL);
		this.layout = subs;
		subs.setAlign(Alignment.CENTER);
		setPart(subs);

		this.mark = new SwitchMark();
		this.mark.setAlign(Alignment.CENTER);
		subs.add(this.mark);
		// what the user does to the mark is what the user does to the switch
		this.mark.onChange((final Boolean value) -> emit(CHANGE, value));

		this.label = new Label(text == null ? "" : text);
		this.label.setVisible(text != null && !text.isEmpty());
		// the text takes the rest of the width: a click there toggles too, and gives the focus to the switch
		this.label.setGrow(1.0f);
		this.label.setAlign(Alignment.LEFT);
		subs.add(this.label);
		this.label.onClick(() -> {
			if (!this.mark.isDisabled()) {
				this.mark.requestFocus(FocusCause.POINTER);
				this.mark.toggleByUser();
			}
		});
		applyGap();
	}

	/** The space between the track and the text: the {@code gap} of the style (a metric of the theme). */
	private void applyGap() {
		this.layout.setGap(getStyle().number("gap", StyleState.NORMAL, DEFAULT_GAP));
	}

	@Override
	protected void measure() {
		// After a theme switch the window is laid out again: the new gap is taken here.
		applyGap();
		super.measure();
	}

	/** @return the text beside the switch, as given (a {@code _T{key}} stays one) */
	public String getText() {
		return this.label.getText();
	}

	/**
	 * Set the text beside the switch.
	 * @param text a plain text or a {@code _T{key}}; empty for none
	 */
	public void setText(final String text) {
		final String value = text == null ? "" : text;
		this.label.setText(value);
		this.label.setVisible(!value.isEmpty());
	}

	/** @return whether the switch is on */
	public boolean isChecked() {
		return this.mark.isChecked();
	}

	/**
	 * Turn the switch on or off, from the code: the knob jumps there and {@link #CHANGE} is not emitted.
	 * @param value true for on
	 */
	public void setChecked(final boolean value) {
		this.mark.setChecked(value);
	}

	/** Toggle the switch, from the code: {@link #CHANGE} is not emitted. */
	public void toggle() {
		setChecked(!isChecked());
	}

	/** @return true while the switch shows that it must be corrected ({@link #setInvalid(boolean)}) */
	public boolean isInvalid() {
		return this.mark.isInvalid();
	}

	/**
	 * Show that the state is not valid (a form that needs it on): the track takes the danger state of the theme
	 * (the {@code invalid} state of the {@code SwitchMark} style). The application decides when ({@code Form.error}).
	 * @param invalid true for the invalid state
	 */
	public void setInvalid(final boolean invalid) {
		this.mark.setInvalid(invalid);
	}

	/**
	 * Fluent {@link #setInvalid(boolean)}.
	 * @param invalid true for the invalid state
	 * @return this switch
	 */
	public Switch invalid(final boolean invalid) {
		setInvalid(invalid);
		return this;
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a switch, off, with its text.
	 * @param text the text beside it: a plain text or a {@code _T{key}}
	 * @return a new Switch
	 */
	public static Switch create(final String text) {
		return new Switch(text);
	}

	/**
	 * Create a switch, off, without text.
	 * @return a new Switch
	 */
	public static Switch create() {
		return new Switch();
	}

	/**
	 * Fluent {@link #setText(String)}.
	 * @param text a plain text or a {@code _T{key}}
	 * @return this switch
	 */
	public Switch text(final String text) {
		setText(text);
		return this;
	}

	/**
	 * Fluent {@link #setChecked(boolean)}.
	 * @param checked true for on
	 * @return this switch
	 */
	public Switch checked(final boolean checked) {
		setChecked(checked);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called for each change the user makes, with the new state. It lives as long as
	 * the widget, with nothing to keep; {@code subscribe(CHANGE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Switch onChange(final Consumer<Boolean> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Switch onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Switch onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Switch id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Switch tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Switch tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Switch shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Switch visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Switch grow() {
		super.grow();
		return this;
	}

	@Override
	public Switch grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Switch stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Switch stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Switch align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Switch minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Switch minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Switch minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Switch maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Switch maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Switch maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Switch width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Switch height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Switch widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Switch heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Switch clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Switch clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Switch focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Switch tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Switch style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Switch disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Switch cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
