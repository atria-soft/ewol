package org.atriasoft.ewol.widget;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.esignal.Connection;
import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.DimensionBorderRadius;
import org.atriasoft.etk.DimensionInsets;
import org.atriasoft.etk.Uri;

import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.EventTime;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.theme.Unset;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Button widget that can be clicked by the user.
 *
 * Signals emitted:
 * - signalDown: when button is pressed down
 * - signalUp: when button is released
 * - signalClick: when button is clicked (press + release)
 * - signalEnter: when cursor enters the button area
 * - signalLeave: when cursor leaves the button area
 */
public class Button extends Box {
	private static final Logger LOGGER = LoggerFactory.getLogger(Button.class);
	/** The style of a button that holds only an icon. */
	public static final String ICON_STYLE = "Button.icon";

	/**
	 * Factory method to create a button with a label.
	 * @param label The text to display on the button
	 * @return A new Button instance with the label set
	 */
	public static Button createLabelButton(final String label) {
		final Button out = new Button();
		final Label labelWidget = new Label();
		labelWidget.setFontSize(12);
		labelWidget.setFill(Vector2b.FALSE);
		labelWidget.setExpand(Vector2b.FALSE);
		labelWidget.setGravity(Gravity.CENTER);
		labelWidget.setText(label);
		out.setSubWidget(labelWidget);
		return out;
	}

	/**
	 * Periodic call to update graphic display.
	 * @param self The button instance
	 * @param event Time generic event
	 */
	protected static void periodicCall(final Button self, final EventTime event) {
		LOGGER.trace("Periodic call on Button({})", event);
		self.markToRedraw();
	}

	/** Periodic call handle to remove it when needed */
	protected Connection periodicConnectionHandle = new Connection();

	/** Kept for the "config" attribute of older layouts: the look of a button comes from the theme now. */
	private Uri propertyConfig = null;

	public SignalEmpty signalDown = new SignalEmpty();

	public SignalEmpty signalUp = new SignalEmpty();

	public SignalEmpty signalClick = new SignalEmpty();

	public SignalEmpty signalEnter = new SignalEmpty();

	public SignalEmpty signalLeave = new SignalEmpty();

	private boolean buttonPressed = false;
	private boolean mouseHover = false;
	private boolean propertyChecked = false;

	/**
	 * Default constructor.
	 */
	public Button() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		setMouseLimit(1);
		setExpand(Vector2b.TRUE);
		setFill(Vector2b.TRUE);
		// Colors, border, padding and margin come from the theme ("Button" style).
	}

	/**
	 * @deprecated The look of a button comes from the theme: choose a variant
	 *             ({@link #variant(ButtonVariant)}) or a style
	 *             ({@link #setStyleName(String)}). Kept so that a layout with a
	 *             "config" attribute still loads; the value is not used.
	 * @return the value set, null by default
	 */
	@Deprecated
	@JsonProperty("config")
	@JacksonXmlProperty(isAttribute = true, localName = "config")
	public Uri getConfig() {
		return this.propertyConfig;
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
	public DimensionInsets getPadding() {
		if (!Unset.isSet(this.propertyPadding) && this.subWidget instanceof Icon && takesVariantStyle()) {
			final DimensionInsets compact = ThemeManager.style(Button.ICON_STYLE).insets("padding",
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
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.mouseHover) {
			state |= StyleState.HOVER;
		}
		if (this.buttonPressed) {
			state |= StyleState.PRESSED;
		}
		if (this.propertyChecked) {
			state |= StyleState.CHECKED;
		}
		return state;
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.type() == KeyKeyboard.CHARACTER && event.status() == KeyStatus.down && event.getChar() == '\r') {
			this.signalClick.emit();
			return true;
		}
		return super.onEventEntry(event);
	}

	@Override
	public boolean onEventInput(final EventInput event) {
		final Vector2f relPos = relativePosition(event.pos());
		final boolean over = isInside(relPos);

		// Handle cursor leave event
		if (event.status() == KeyStatus.leave) {
			if (this.mouseHover) {
				this.mouseHover = false;
				this.signalLeave.emit();
			}
			this.buttonPressed = false;
			markToRedrawTree();
			return true;
		}

		// Handle hover detection (inputId == 0 means cursor movement without button press)
		if (event.inputId() == 0) {
			if (over && !this.mouseHover) {
				this.mouseHover = true;
				this.signalEnter.emit();
				markToRedrawTree();
			} else if (!over && this.mouseHover) {
				this.mouseHover = false;
				this.signalLeave.emit();
				markToRedrawTree();
			}
			return over;
		}

		// Only handle primary mouse button (inputId == 1)
		if (event.inputId() != 1) {
			return false;
		}

		if (KeyStatus.pressSingle == event.status() && over) {
			keepFocus();
			this.signalClick.emit();
			LOGGER.debug("Button click event generated");
			return true;
		}

		if (KeyStatus.down == event.status() && over) {
			keepFocus();
			this.buttonPressed = true;
			markToRedrawTree();
			this.signalDown.emit();
			return true;
		}

		if (KeyStatus.move == event.status()) {
			if (this.buttonPressed) {
				markToRedraw();
			}
			return over;
		}

		if (KeyStatus.up == event.status() && this.buttonPressed) {
			keepFocus();
			this.buttonPressed = false;
			this.signalUp.emit();
			markToRedrawTree();
			return true;
		}

		return false;
	}

	@Override
	protected void onGetFocus() {
		markToRedraw();
	}

	@Override
	protected void onLostFocus() {
		this.buttonPressed = false;
		markToRedrawTree();
		LOGGER.trace("{}: Lost focus", this.name);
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
			markToRedrawTree();
		}
	}

	/**
	 * Check if the mouse is hovering over the button.
	 * @return true if the mouse is over the button
	 */
	public boolean isHovered() {
		return this.mouseHover;
	}

	/**
	 * @deprecated The look of a button comes from the theme: see {@link #getConfig()}.
	 * @param propertyConfig ignored, kept
	 */
	@Deprecated
	public void setConfig(final Uri propertyConfig) {
		this.propertyConfig = propertyConfig;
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
	@JsonProperty("checked")
	@JacksonXmlProperty(isAttribute = true, localName = "checked")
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
		markToRedrawTree();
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
	 * Create a new Button with a label.
	 * @param label the text to display
	 * @return a new Button with label
	 */
	public static Button create(final String label) {
		return createLabelButton(label);
	}

	/**
	 * Create a button with a label and its click action.
	 * @param label the text to display
	 * @param onClick the action run on each click, null for a button that does nothing (yet)
	 * @return a new Button
	 */
	public static Button create(final String label, final Runnable onClick) {
		return createLabelButton(label).onClick(onClick);
	}

	/**
	 * Create a button that holds only an icon (it takes the compact style {@code Button.icon}).
	 * @param iconName the name of the icon, in theme/icon/ (without the .svg extension)
	 * @param onClick the action run on each click
	 * @return a new icon Button
	 */
	public static Button icon(final String iconName, final Runnable onClick) {
		final Button out = new Button();
		out.setSubWidget(Icon.create(iconName));
		return out.onClick(onClick);
	}

	/**
	 * Create the main action of a view: a button with a label, filled with the primary color.
	 * @param label the text to display
	 * @param onClick the action run on each click
	 * @return a new primary Button
	 */
	public static Button primary(final String label, final Runnable onClick) {
		return createLabelButton(label).variant(ButtonVariant.PRIMARY).onClick(onClick);
	}

	/**
	 * Create a destructive action: a button with a label, filled with the danger color.
	 * @param label the text to display
	 * @param onClick the action run on each click
	 * @return a new danger Button
	 */
	public static Button danger(final String label, final Runnable onClick) {
		return createLabelButton(label).variant(ButtonVariant.DANGER).onClick(onClick);
	}

	/**
	 * Fluent method to set button label (creates a Label child).
	 * @param label the text to display
	 * @return this button for chaining
	 */
	public Button label(final String label) {
		final Label labelWidget = new Label(label);
		labelWidget.setFontSize(12);
		labelWidget.setFill(Vector2b.FALSE);
		labelWidget.setExpand(Vector2b.FALSE);
		labelWidget.setGravity(Gravity.CENTER);
		setSubWidget(labelWidget);
		return this;
	}

	/**
	 * Fluent method to connect a click callback.
	 * @param callback the callback to invoke when clicked, null connects nothing
	 * @return this button for chaining
	 */
	public Button onClick(final Runnable callback) {
		if (callback == null) {
			return this;
		}
		keepConnection(this.signalClick.connect(callback));
		return this;
	}

	/**
	 * Fluent method to connect a down callback.
	 * @param callback the callback to invoke when pressed down
	 * @return this button for chaining
	 */
	public Button onDown(final Runnable callback) {
		keepConnection(this.signalDown.connect(callback));
		return this;
	}

	/**
	 * Fluent method to connect an up callback.
	 * @param callback the callback to invoke when released
	 * @return this button for chaining
	 */
	public Button onUp(final Runnable callback) {
		keepConnection(this.signalUp.connect(callback));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Box
	@Override
	public Button borderWidth(final DimensionInsets borderWidth) {
		super.borderWidth(borderWidth);
		return this;
	}

	@Override
	public Button cornerRadius(final DimensionBorderRadius borderRadius) {
		super.cornerRadius(borderRadius);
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
	public Button margin(final DimensionInsets margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Button padding(final DimensionInsets padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Button border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Button cornerRadius(final float radius) {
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

	// from SingleContainer
	@Override
	public Button child(final Widget widget) {
		super.child(widget);
		return this;
	}

	// from Widget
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
	public Button expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public Button expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public Button expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public Button fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public Button fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public Button fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public Button expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public Button expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public Button expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public Button gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public Button visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Button minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public Button minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public Button minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public Button minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public Button maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public Button maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public Button maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public Button maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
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
	// END fluent overrides
}
