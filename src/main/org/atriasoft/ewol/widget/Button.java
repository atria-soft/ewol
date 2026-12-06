package org.atriasoft.ewol.widget;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.SoundPlayer;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.theme.Unset;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A button: a text (or any widget) the user clicks, or presses with Enter or Space when it has the focus.
 * <pre>{@code
 * Button.create("Cancel", () -> dialog.close());
 * Button.primary("Save", () -> save());                 // the accent of the theme; Button.danger: destructive
 * Button.icon("delete", () -> remove()).tooltip("Delete");
 * }</pre>
 *
 * <p>Events: {@link #CLICK} ({@link #onClick}, a click or Enter), {@link #PRESS} ({@link #onPress}) and
 * {@link #RELEASE} ({@link #onRelease}) of the mouse button, {@link #HOVER_ENTER} ({@link #onHoverEnter}) and
 * {@link #HOVER_LEAVE} ({@link #onHoverLeave}) of the cursor.</p>
 */
public final class Button extends Box {
	private static final Logger LOGGER = LoggerFactory.getLogger(Button.class);
	/** The style of a button that holds only an icon. */
	public static final String ICON_STYLE = "Button.icon";

	/** The pointer pressed the button (before the release). */
	public static final WidgetEvent<Void> PRESS = WidgetEvent.of(Button.class, "PRESS");

	/** The pointer released the button it pressed. */
	public static final WidgetEvent<Void> RELEASE = WidgetEvent.of(Button.class, "RELEASE");

	/** The user clicked the button, or pressed Enter on it while it has the focus. */
	public static final WidgetEvent<Void> CLICK = WidgetEvent.of(Button.class, "CLICK");

	/** The pointer entered the button. */
	public static final WidgetEvent<Void> HOVER_ENTER = WidgetEvent.of(Button.class, "HOVER_ENTER");

	/** The pointer left the button. */
	public static final WidgetEvent<Void> HOVER_LEAVE = WidgetEvent.of(Button.class, "HOVER_LEAVE");

	private boolean buttonPressed = false;
	private boolean propertyChecked = false;
	/** {@link #HOVER_ENTER} was emitted and {@link #HOVER_LEAVE} not yet: the leave is owed. */
	private boolean hoverEnterTold = false;

	/**
	 * Default constructor.
	 */
	public Button() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		setMaxClickCount(1);
		// natural size, like every control: grow() or stretch() makes it larger
		// Colors, border, padding and margin come from the theme ("Button" style).
	}

	/**
	 * A button that holds only an icon takes the compact style
	 * {@code "Button.icon"} (a small square padding) when no style is chosen;
	 * with a variant it keeps the variant's look and the compact padding (see
	 * {@link #getPadding()}).
	 */
	@Override
	protected String getImplicitStyleName() {
		return this.subWidget instanceof Icon ? Button.ICON_STYLE : null;
	}

	/**
	 * The padding: the one set on the button; else, for a button that holds
	 * only an icon and takes the default style or a variant, the compact one of
	 * {@code "Button.icon"} (a 30 x 30 toolbar button stays so in
	 * {@code variant(FLAT)}); else the one of its style. A style the
	 * application chose (not a variant) decides its padding.
	 * @return the padding
	 */
	@Override
	public Insets getPadding() {
		if (!Unset.isSet(this.propertyPadding) && this.subWidget instanceof Icon && takesVariantStyle()) {
			final Insets compact = ThemeManager.style(Button.ICON_STYLE).insets("padding",
					StyleState.NORMAL, null);
			if (compact != null) {
				return compact;
			}
		}
		return super.getPadding();
	}

	/** Whether the style of the button is the default one or a variant's. */
	private boolean takesVariantStyle() {
		final String style = getStyleName();
		if (style == null) {
			return true;
		}
		for (final ButtonVariant variant : ButtonVariant.values()) {
			if (variant.styleName().equals(style)) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.buttonPressed) {
			state |= StyleState.PRESSED;
		}
		if (this.propertyChecked) {
			state |= StyleState.CHECKED;
		}
		return state;
	}

	/** Press the button as the user does with Enter (a dialog's default button): emit {@link #CLICK}. */
	void activate() {
		click();
	}

	/** The button acts: the sound of the theme ({@code sound-click}), then {@link #CLICK}. */
	private void click() {
		ThemeManager.playSound(getStyle(), SoundPlayer.CLICK_KEY, getStyleState());
		emit(CLICK);
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.isEnter()) {
			activate();
			return true;
		}
		return super.onEventEntry(event);
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f relPos = relativePosition(event.pos());
		final boolean over = isInside(relPos);

		// the pointer leaves, or its state is reset (a popup opens): the press is over (hover is the base widget's)
		if (event.status() == KeyStatus.leave || event.status() == KeyStatus.abort) {
			cancelPress();
			return true;
		}

		// a move of the pointer without a button down: hover is followed by the base widget
		if (event.inputId() == 0) {
			return over;
		}

		// Only handle primary mouse button (inputId == 1)
		if (event.inputId() != 1) {
			return false;
		}

		if (KeyStatus.pressSingle == event.status() && over) {
			requestFocus(FocusCause.POINTER);
			click();
			LOGGER.debug("Button click event generated");
			return true;
		}

		if (KeyStatus.down == event.status() && over) {
			requestFocus(FocusCause.POINTER);
			this.buttonPressed = true;
			requestRedrawTree();
			emit(PRESS);
			return true;
		}

		if (KeyStatus.move == event.status()) {
			if (this.buttonPressed) {
				requestRedraw();
			}
			return over;
		}

		if (KeyStatus.up == event.status() && this.buttonPressed) {
			requestFocus(FocusCause.POINTER);
			this.buttonPressed = false;
			emit(RELEASE);
			requestRedrawTree();
			return true;
		}

		return false;
	}

	@Override
	protected void onGetFocus() {
		requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		this.buttonPressed = false;
		requestRedrawTree();
		LOGGER.trace("{}: Lost focus", getId());
	}

	/**
	 * Check if the button is currently pressed.
	 * @return true if the button is pressed
	 */
	public boolean isPressed() {
		return this.buttonPressed;
	}

	/**
	 * Forget that the button is held down: for a button disabled while it is pressed, whose release
	 * will never be delivered (a disabled widget takes no input).
	 */
	public void cancelPress() {
		if (this.buttonPressed) {
			this.buttonPressed = false;
			requestRedrawTree();
		}
	}

	/**
	 * The pointer entered or left the button: {@link #HOVER_ENTER} when it enters an enabled button, and
	 * {@link #HOVER_LEAVE} when it leaves a button that told {@link #HOVER_ENTER}, disabled since or not: the two
	 * always come in pairs.
	 */
	@Override
	protected void onHoverChange(final boolean hovered) {
		super.onHoverChange(hovered);
		if (hovered && !this.hoverEnterTold && !isDisabled()) {
			this.hoverEnterTold = true;
			emit(HOVER_ENTER);
		} else if (!hovered && this.hoverEnterTold) {
			this.hoverEnterTold = false;
			emit(HOVER_LEAVE);
		}
	}

	/**
	 * Choose the variant of the button (a style of the theme).
	 * @param variant the variant
	 */
	public void setVariant(final ButtonVariant variant) {
		setStyleName(variant == null ? null : variant.styleName());
	}

	/**
	 * Fluent method to choose the variant of the button.
	 * @param variant {@link ButtonVariant#PRIMARY}, {@link ButtonVariant#FLAT}...
	 * @return this button for chaining
	 */
	public Button variant(final ButtonVariant variant) {
		setVariant(variant);
		return this;
	}

	/**
	 * @return true when the button shows as checked (the "checked" state of its style)
	 */
	public boolean isChecked() {
		return this.propertyChecked;
	}

	/**
	 * Show the button as checked (the selected item of a list, the open menu of a bar,
	 * a pressed toggle): its style takes its "checked" state. Clicks are not changed.
	 * @param checked true to show it checked
	 */
	public void setChecked(final boolean checked) {
		if (this.propertyChecked == checked) {
			return;
		}
		this.propertyChecked = checked;
		requestRedrawTree();
	}

	/**
	 * Fluent method to show the button as checked.
	 * @param checked true to show it checked
	 * @return this button for chaining
	 */
	public Button checked(final boolean checked) {
		setChecked(checked);
		return this;
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new Button.
	 * @return a new Button
	 */
	public static Button create() {
		return new Button();
	}

	/**
	 * Create a button that shows a text; its action comes later, {@code onClick(...)}.
	 * @param text the text to display
	 * @return a new Button
	 */
	public static Button create(final String text) {
		final Button out = new Button();
		out.setText(text);
		return out;
	}

	/**
	 * Create a button that shows a text, with its click action.
	 * @param text the text to display
	 * @param onClick the action run on each click, null for a button that does nothing (yet)
	 * @return a new Button
	 */
	public static Button create(final String text, final Runnable onClick) {
		return withAction(create(text), onClick);
	}

	/**
	 * Create a button that holds only an icon (it takes the compact style {@code Button.icon}); its action comes later,
	 * {@code onClick(...)}.
	 * @param iconName the name of the icon, in theme/icon/ (without the .svg extension)
	 * @return a new icon Button
	 */
	public static Button icon(final String iconName) {
		final Button out = new Button();
		out.setContent(Icon.create(iconName));
		return out;
	}

	/**
	 * Create a button that holds only an icon (it takes the compact style {@code Button.icon}).
	 * @param iconName the name of the icon, in theme/icon/ (without the .svg extension)
	 * @param onClick the action run on each click, null for a button that does nothing (yet)
	 * @return a new icon Button
	 */
	public static Button icon(final String iconName, final Runnable onClick) {
		return withAction(icon(iconName), onClick);
	}

	/**
	 * Create the main action of a view: a button with a text, filled with the primary color; its action comes later,
	 * {@code onClick(...)}.
	 * @param text the text to display
	 * @return a new primary Button
	 */
	public static Button primary(final String text) {
		return create(text).variant(ButtonVariant.PRIMARY);
	}

	/**
	 * Create the main action of a view: a button with a text, filled with the primary color.
	 * @param text the text to display
	 * @param onClick the action run on each click, null for a button that does nothing (yet)
	 * @return a new primary Button
	 */
	public static Button primary(final String text, final Runnable onClick) {
		return withAction(primary(text), onClick);
	}

	/**
	 * Create a destructive action: a button with a text, filled with the danger color; its action comes later,
	 * {@code onClick(...)}.
	 * @param text the text to display
	 * @return a new danger Button
	 */
	public static Button danger(final String text) {
		return create(text).variant(ButtonVariant.DANGER);
	}

	/**
	 * Create a destructive action: a button with a text, filled with the danger color.
	 * @param text the text to display
	 * @param onClick the action run on each click, null for a button that does nothing (yet)
	 * @return a new danger Button
	 */
	public static Button danger(final String text, final Runnable onClick) {
		return withAction(danger(text), onClick);
	}

	/** The factories take a null action for a button that does nothing yet ({@link #onClick} refuses null). */
	private static Button withAction(final Button button, final Runnable onClick) {
		if (onClick != null) {
			button.onClick(onClick);
		}
		return button;
	}

	/**
	 * The text the button shows: the text of its label.
	 * @return the text, null when the button holds no label (an icon, a widget of its own)
	 */
	public String getText() {
		return getContent() instanceof final Label label ? label.getText() : null;
	}

	/**
	 * Change the text the button shows. Its label keeps its look; a button that holds no label (an icon) gets one in
	 * place of its content.
	 * @param text the text to display
	 */
	public void setText(final String text) {
		if (getContent() instanceof final Label label) {
			label.setText(text);
			return;
		}
		final Label labelWidget = new Label(text);
		labelWidget.setFontSize(12);
		labelWidget.setAlign(Alignment.CENTER);
		setContent(labelWidget);
	}

	/**
	 * Fluent form of {@link #setText(String)}.
	 * @param text the text to display
	 * @return this button for chaining
	 */
	public Button text(final String text) {
		setText(text);
		return this;
	}

	/**
	 * Add a listener of {@link #CLICK}, called for each click. It lives as long as the widget, with nothing
	 * to keep; {@code subscribe(CLICK, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Button onClick(final Runnable listener) {
		subscribe(CLICK, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #PRESS}, called for each press of the pointer on the button. It lives as long as the
	 * widget, with nothing to keep; {@code subscribe(PRESS, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Button onPress(final Runnable listener) {
		subscribe(PRESS, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #RELEASE}, called for each release of a press. It lives as long as the widget, with
	 * nothing to keep; {@code subscribe(RELEASE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Button onRelease(final Runnable listener) {
		subscribe(RELEASE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #HOVER_ENTER}, called for each time the pointer enters the button. It lives as long as
	 * the widget, with nothing to keep; {@code subscribe(HOVER_ENTER, listener)} returns a subscription that removes
	 * it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Button onHoverEnter(final Runnable listener) {
		subscribe(HOVER_ENTER, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #HOVER_LEAVE}, called for each time the pointer leaves the button. It lives as long as
	 * the widget, with nothing to keep; {@code subscribe(HOVER_LEAVE, listener)} returns a subscription that removes
	 * it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Button onHoverLeave(final Runnable listener) {
		subscribe(HOVER_LEAVE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Box
	@Override
	public Button content(final Widget widget) {
		super.content(widget);
		return this;
	}

	// from AbstractBox
	@Override
	public Button borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public Button borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public Button background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public Button transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public Button border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Button cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public Button padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Button padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public Button padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public Button margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Button margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public Button margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public Button onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Button onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Button id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Button tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Button tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Button shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Button visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Button grow() {
		super.grow();
		return this;
	}

	@Override
	public Button grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Button stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Button stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Button align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Button minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Button minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Button minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Button maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Button maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Button maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Button width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Button height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Button widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Button heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Button clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Button clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Button focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Button tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Button style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Button disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Button cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
