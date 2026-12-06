/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.widget.meta.ColorPickerDialog;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorPreview;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A button that shows a color and opens the color picker dialog.
 * <pre>{@code
 * ColorPicker.create(Color.CORAL).onChange(color -> preview.setBackground(color));
 * }</pre>
 *
 * <p>The color is drawn over a checkerboard, so that a transparent color shows.</p>
 *
 * <p>The popup has an eyedropper that picks a color anywhere on the screen ({@link #eyedropper(boolean)}, on by
 * default, hidden where the platform cannot pick).</p>
 *
 * <p>Event: {@link #CHANGE} ({@link #onChange}), when the user changes the color, while the popup is open as well
 * (a live preview); if the popup is cancelled, the color the picker had when it was opened is given back (the value
 * is restored and CHANGE is emitted with it), so that a listener that applied the live colors reverts. The setters
 * never emit.</p>
 */
public final class ColorPicker extends AbstractBox {
	private static final Logger LOGGER = LoggerFactory.getLogger(ColorPicker.class);

	/**
	 * The user picked a color (live while the picker is open, the color back on a cancel; never a setter): the color.
	 */
	public static final WidgetEvent<Color> CHANGE = WidgetEvent.of(ColorPicker.class, "CHANGE");

	private Color propertyValue = Color.WHITE;
	private ColorPreview colorPreview;
	/** The color when the popup was opened, which a cancel gives back. */
	private Color valueBeforePopup = null;
	/** The last color told to the listeners of {@link #CHANGE} by the popup. */
	private Color lastEmitted = null;
	/** The option of the eyedropper of the popup. */
	private boolean propertyEyedropper = true;

	/**
	 * Default constructor.
	 */
	public ColorPicker() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		setMaxClickCount(1);
		// The frame comes from the theme ("ColorPicker" style).
		setLeastInside(40, 30);

		// Create color preview
		this.colorPreview = ColorPreview.well();
		this.colorPreview.setNewColor(this.propertyValue);
		this.colorPreview.setStretch(true);
		this.colorPreview.minSize(30, 20);
		setPart(this.colorPreview);
	}

	public Color getValue() {
		return this.propertyValue;
	}

	/**
	 * Set the color, from the code ({@link #CHANGE} is not emitted).
	 * @param value the color (not null: {@link Color#NONE} for none)
	 * @throws IllegalArgumentException for a null color
	 */
	public void setValue(final Color value) {
		if (value == null) {
			throw new IllegalArgumentException("ColorPicker.setValue(null): give a color (Color.NONE for none)");
		}
		if (this.propertyValue.equals(value)) {
			return;
		}
		this.propertyValue = value;
		if (this.colorPreview != null) {
			this.colorPreview.setNewColor(value);
		}
		requestRedraw();
	}

	/**
	 * @return true when the popup offers the eyedropper (the default): see {@link #setEyedropper(boolean)}
	 */
	public boolean isEyedropper() {
		return this.propertyEyedropper;
	}

	/**
	 * Offer the eyedropper in the popup or not (on by default). The eyedropper picks a color anywhere on the screen,
	 * other programs included; its button shows in the popup, next to the hex code, only where the platform can pick
	 * (gale: the desktop portal, or a screen capture on X11, Windows and macOS). A color picked is a change of the user:
	 * it sets the value and emits {@link #CHANGE} like any other color of the popup. Nothing is emitted by the setter.
	 * @param enabled true to offer it
	 */
	public void setEyedropper(final boolean enabled) {
		this.propertyEyedropper = enabled;
	}

	/**
	 * Fluent method to offer the eyedropper in the popup or not.
	 * @param enabled true to offer it (the default)
	 * @return this picker for chaining
	 */
	public ColorPicker eyedropper(final boolean enabled) {
		setEyedropper(enabled);
		return this;
	}

	/** A click gives the focus without the ring: the ring tells the keyboard user where the keys go. */
	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		// ColorPicker handles its own events, don't delegate to subWidget (Spacer returns null)
		final Vector2f relPos = relativePosition(pos);
		if (isInside(relPos)) {
			return this;
		}
		return null;
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f relPos = relativePosition(event.pos());
		final boolean over = isInside(relPos);

		if (event.status() == KeyStatus.leave) {
			requestRedraw();
			return true;
		}

		if (event.inputId() != 1) {
			return over;
		}

		if (KeyStatus.pressSingle == event.status() && over) {
			LOGGER.debug("ColorPicker clicked - opening popup");
			requestFocus(FocusCause.POINTER);
			openColorPickerPopup();
			return true;
		}

		return over;
	}

	/**
	 * Opens the color picker popup.
	 */
	private void openColorPickerPopup() {
		final Window windows = getWindow();
		if (windows == null) {
			LOGGER.error("Cannot open popup: no windows found");
			return;
		}

		createPopup().show(windows);
	}

	/**
	 * The popup that sets the color of this picker, on the color it has now: the live colors and the selection
	 * set the value (and emit {@link #CHANGE}), a cancel gives back the color it has now.
	 * @return a new popup, not shown yet
	 */
	ColorPickerDialog createPopup() {
		this.valueBeforePopup = this.propertyValue;
		this.lastEmitted = this.propertyValue;
		final ColorPickerDialog popup = ColorPickerDialog.create(this.propertyValue);
		popup.setEyedropper(this.propertyEyedropper);
		popup.onChange(this::popupColorChanged);
		popup.onConfirm(this::popupValidated);
		popup.onCancel(this::popupCancelled);
		return popup;
	}

	/** A live change in the popup: the picker takes the color and says so. */
	private void popupColorChanged(final Color color) {
		setValue(color);
		this.lastEmitted = color;
		emit(CHANGE, color);
	}

	/** The selection: the listeners already have the color if the live changes gave it, they are told only if not. */
	private void popupValidated(final Color color) {
		setValue(color);
		if (!color.equals(this.lastEmitted)) {
			this.lastEmitted = color;
			emit(CHANGE, color);
		}
	}

	/** The popup is cancelled: the picker has the color it had when the popup opened, and says so. */
	private void popupCancelled() {
		final Color before = this.valueBeforePopup;
		if (before != null && !before.equals(this.propertyValue)) {
			setValue(before);
			this.lastEmitted = before;
			emit(CHANGE, before);
		}
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new ColorPicker.
	 * @return a new ColorPicker
	 */
	public static ColorPicker create() {
		return new ColorPicker();
	}

	/**
	 * Create a new ColorPicker with initial color.
	 * @param color initial color
	 * @return a new ColorPicker
	 */
	public static ColorPicker create(final Color color) {
		final ColorPicker picker = new ColorPicker();
		picker.setValue(color);
		return picker;
	}

	/**
	 * Fluent method to set color value.
	 * @param color the color
	 * @return this picker for chaining
	 */
	public ColorPicker value(final Color color) {
		setValue(color);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called for each color the user picks. It lives as long as the widget, with
	 * nothing to keep; {@code subscribe(CHANGE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public ColorPicker onChange(final Consumer<Color> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public ColorPicker borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public ColorPicker borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public ColorPicker background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public ColorPicker transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public ColorPicker border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public ColorPicker cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public ColorPicker padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public ColorPicker padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public ColorPicker padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public ColorPicker margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public ColorPicker margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public ColorPicker margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public ColorPicker onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public ColorPicker onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public ColorPicker id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public ColorPicker tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public ColorPicker tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public ColorPicker shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public ColorPicker visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public ColorPicker grow() {
		super.grow();
		return this;
	}

	@Override
	public ColorPicker grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public ColorPicker stretch() {
		super.stretch();
		return this;
	}

	@Override
	public ColorPicker stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public ColorPicker align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public ColorPicker minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public ColorPicker minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public ColorPicker minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public ColorPicker maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public ColorPicker maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public ColorPicker maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public ColorPicker width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public ColorPicker height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public ColorPicker widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public ColorPicker heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public ColorPicker clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public ColorPicker clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public ColorPicker focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public ColorPicker tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public ColorPicker style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public ColorPicker disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public ColorPicker cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
