/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.esignal.Signal;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.widget.meta.ColorPickerDialog;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorPreview;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * ColorPicker widget that displays a color preview and opens a popup for color selection.
 *
 * This is a simple widget that shows the current color as a colored rectangle (over a checkerboard, so that
 * a transparent color shows). When clicked, it opens a ColorPickerDialog for detailed color selection.
 *
 * Signals emitted:
 * - signalColorChanged: when the color is changed, while the popup is open as well (a live preview); if the
 *   popup is cancelled, the color the picker had when it was opened is given back (the value is restored
 *   and signalColorChanged is emitted with it), so that a listener that applied the live colors reverts.
 */
public class ColorPicker extends Box {
	private static final Logger LOGGER = LoggerFactory.getLogger(ColorPicker.class);

	public Signal<Color> signalColorChanged = new Signal<>();

	protected Color propertyValue = Color.WHITE;
	protected ColorPreview colorPreview;
	/** The color when the popup was opened, which a cancel gives back. */
	private Color valueBeforePopup = null;
	/** The last color told to the listeners of {@link #signalColorChanged} by the popup. */
	private Color lastEmitted = null;

	/**
	 * Default constructor.
	 */
	public ColorPicker() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		setMouseLimit(1);
		// The frame comes from the theme ("ColorPicker" style).
		setLeastInside(40, 30);

		// Create color preview
		this.colorPreview = ColorPreview.well();
		this.colorPreview.setNewColor(this.propertyValue);
		this.colorPreview.setStretch(true);
		this.colorPreview.minSize(30, 20);
		setSubWidget(this.colorPreview);
	}

	@JsonProperty("value")
	@JacksonXmlProperty(isAttribute = true, localName = "value")
	public Color getValue() {
		return this.propertyValue;
	}

	public void setValue(final Color value) {
		if (this.propertyValue.equals(value)) {
			return;
		}
		this.propertyValue = value;
		if (this.colorPreview != null) {
			this.colorPreview.setNewColor(value);
		}
		markToRedraw();
	}

	@Override
	public Widget getWidgetAtPos(final Vector2f pos) {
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
	public boolean onEventInput(final EventInput event) {
		final Vector2f relPos = relativePosition(event.pos());
		final boolean over = isInside(relPos);

		if (event.status() == KeyStatus.leave) {
			markToRedraw();
			return true;
		}

		if (event.inputId() != 1) {
			return over;
		}

		if (KeyStatus.pressSingle == event.status() && over) {
			LOGGER.debug("ColorPicker clicked - opening popup");
			keepFocus();
			openColorPickerPopup();
			return true;
		}

		return over;
	}

	/**
	 * Opens the color picker popup.
	 */
	protected void openColorPickerPopup() {
		final Window windows = getWindows();
		if (windows == null) {
			LOGGER.error("Cannot open popup: no windows found");
			return;
		}

		windows.popUpWidgetPush(createPopup());
	}

	/**
	 * The popup that sets the color of this picker, on the color it has now: the live colors and the selection
	 * set the value (and emit {@link #signalColorChanged}), a cancel gives back the color it has now.
	 * @return a new popup, not shown yet
	 */
	protected ColorPickerDialog createPopup() {
		this.valueBeforePopup = this.propertyValue;
		this.lastEmitted = this.propertyValue;
		final ColorPickerDialog popup = ColorPickerDialog.create(this.propertyValue);
		popup.signalColorChanged.connectAuto(this, ColorPicker::onCallbackColorChanged);
		popup.signalValidate.connectAuto(this, ColorPicker::onCallbackColorValidate);
		popup.signalCancel.connectAuto(this, ColorPicker::onCallbackCancel);
		return popup;
	}

	// Static callback methods for signal connections (avoid lambda GC issues)
	private static void onCallbackColorChanged(final ColorPicker self, final Color color) {
		self.setValue(color);
		self.lastEmitted = color;
		self.signalColorChanged.emit(color);
	}

	/** The selection: the listeners already have the color if the live changes gave it, they are told only if not. */
	private static void onCallbackColorValidate(final ColorPicker self, final Color color) {
		self.setValue(color);
		if (!color.equals(self.lastEmitted)) {
			self.lastEmitted = color;
			self.signalColorChanged.emit(color);
		}
	}

	/** The popup is cancelled: the picker has the color it had when the popup opened, and says so. */
	private static void onCallbackCancel(final ColorPicker self) {
		final Color before = self.valueBeforePopup;
		if (before != null && !before.equals(self.propertyValue)) {
			self.setValue(before);
			self.lastEmitted = before;
			self.signalColorChanged.emit(before);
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
	 * Fluent method to connect a color changed callback.
	 * @param callback the callback to invoke when color changes
	 * @return this picker for chaining
	 */
	public ColorPicker onColorChanged(final java.util.function.Consumer<Color> callback) {
		keepConnection(this.signalColorChanged.connect(callback));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Box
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

	// from SingleContainer
	@Override
	public ColorPicker child(final Widget widget) {
		super.child(widget);
		return this;
	}

	// from Widget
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
	// END fluent overrides
}
