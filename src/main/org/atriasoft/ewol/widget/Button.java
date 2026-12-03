package org.atriasoft.ewol.widget;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.esignal.Connection;
import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.etk.DimensionInsets;
import org.atriasoft.etk.Uri;

import java.util.ArrayList;
import java.util.List;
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
		labelWidget.setPropertyFontSize(12);
		labelWidget.setPropertyFill(Vector2b.FALSE);
		labelWidget.setPropertyExpand(Vector2b.FALSE);
		labelWidget.setPropertyGravity(Gravity.CENTER);
		labelWidget.setPropertyValue(label);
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

	/** Stored connections from fluent API to prevent GC */
	private final List<Connection> fluentConnections = new ArrayList<>();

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
		setPropertyExpand(Vector2b.TRUE);
		setPropertyFill(Vector2b.TRUE);
		// Colors, border, padding and margin come from the theme ("Button" style).
	}

	/**
	 * @deprecated The look of a button comes from the theme: choose a variant
	 *             ({@link #variant(ButtonVariant)}) or a style
	 *             ({@link #setPropertyStyle(String)}). Kept so that a layout with a
	 *             "config" attribute still loads; the value is not used.
	 * @return the value set, null by default
	 */
	@Deprecated
	@JsonProperty("config")
	@JacksonXmlProperty(isAttribute = true, localName = "config")
	public Uri getPropertyConfig() {
		return this.propertyConfig;
	}

	/**
	 * A button that holds only an icon takes the compact style
	 * {@code "Button.icon"} (a small square padding) when no style is chosen;
	 * with a variant it keeps the variant's look and the compact padding (see
	 * {@link #getPropertyPadding()}).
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
	public DimensionInsets getPropertyPadding() {
		if (!Unset.isSet(this.propertyPadding) && this.subWidget instanceof Icon && takesVariantStyle()) {
			final DimensionInsets compact = ThemeManager.style(Button.ICON_STYLE).insets("padding",
					StyleState.NORMAL, null);
			if (compact != null) {
				return compact;
			}
		}
		return super.getPropertyPadding();
	}

	/** Whether the style of the button is the default one or a variant's. */
	private boolean takesVariantStyle() {
		final String style = getPropertyStyle();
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
	 * @deprecated The look of a button comes from the theme: see {@link #getPropertyConfig()}.
	 * @param propertyConfig ignored, kept
	 */
	@Deprecated
	public void setPropertyConfig(final Uri propertyConfig) {
		this.propertyConfig = propertyConfig;
	}

	/**
	 * Choose the variant of the button (a style of the theme).
	 * @param variant the variant
	 */
	public void setPropertyVariant(final ButtonVariant variant) {
		setPropertyStyle(variant == null ? null : variant.styleName());
	}

	/**
	 * Fluent method to choose the variant of the button.
	 * @param variant {@link ButtonVariant#PRIMARY}, {@link ButtonVariant#FLAT}...
	 * @return this button for chaining
	 */
	public Button variant(final ButtonVariant variant) {
		setPropertyVariant(variant);
		return this;
	}

	/**
	 * @return true when the button shows as checked (the "checked" state of its style)
	 */
	@JsonProperty("checked")
	@JacksonXmlProperty(isAttribute = true, localName = "checked")
	public boolean getPropertyChecked() {
		return this.propertyChecked;
	}

	/**
	 * Show the button as checked (the selected item of a list, the open menu of a bar,
	 * a pressed toggle): its style takes its "checked" state. Clicks are not changed.
	 * @param checked true to show it checked
	 */
	public void setPropertyChecked(final boolean checked) {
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
		setPropertyChecked(checked);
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
		labelWidget.setPropertyFontSize(12);
		labelWidget.setPropertyFill(Vector2b.FALSE);
		labelWidget.setPropertyExpand(Vector2b.FALSE);
		labelWidget.setPropertyGravity(Gravity.CENTER);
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
		this.fluentConnections.add(this.signalClick.connect(callback));
		return this;
	}

	/**
	 * Fluent method to connect a down callback.
	 * @param callback the callback to invoke when pressed down
	 * @return this button for chaining
	 */
	public Button onDown(final Runnable callback) {
		this.fluentConnections.add(this.signalDown.connect(callback));
		return this;
	}

	/**
	 * Fluent method to connect an up callback.
	 * @param callback the callback to invoke when released
	 * @return this button for chaining
	 */
	public Button onUp(final Runnable callback) {
		this.fluentConnections.add(this.signalUp.connect(callback));
		return this;
	}
}
