/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.colorpicker;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.gale.key.KeyKeyboard;

/**
 * The saturation/value square of the color picker: saturation grows to the right, value (brightness) upward, for
 * the hue the model has. A ring marks the color; it is dragged with the mouse, moved by 1 % with the arrows
 * (10 % with shift) when the square has the focus.
 *
 * <p>Theme style {@code ColorPicker.plane}: {@code border-color}, {@code border-width}, {@code border-radius}
 * (its {@code focused} state draws the focus), {@code min-width}, {@code min-height} (of the square itself),
 * {@code cursor-radius} (of the ring, also the room around the square), {@code cursor-color} (the ring),
 * {@code cursor-halo} (the dark lines on its sides).</p>
 */
public class ColorPlane extends ColorControl {
	private static final float DEFAULT_RADIUS = 9.0f;

	public ColorPlane() {
		super("ColorPicker.plane");
	}

	public static ColorPlane create() {
		return new ColorPlane();
	}

	private float margin() {
		return getStyle().number("cursor-radius", getStyleState(), DEFAULT_RADIUS);
	}

	@Override
	public void calculateMinMaxSize() {
		super.calculateMinMaxSize();
		final Style style = getStyle();
		final int state = getStyleState();
		final float pad = margin() * 2.0f;
		this.minSize = Vector2f.max(this.minSize, new Vector2f(style.number("min-width", state, 200.0f) + pad,
				style.number("min-height", state, 120.0f) + pad));
		checkMinSize();
	}

	@Override
	protected Object[] gradientKey() {
		return new Object[] { Float.valueOf(this.model.hue()) };
	}

	@Override
	protected void drawGradient(final CompositingGC gc, final Style style, final int state) {
		final float pad = margin();
		final float border = style.number("border-width", state, 1.0f);
		final float radius = style.number("border-radius", state, 4.0f);
		final float x0 = pad + border;
		final float y0 = pad + border;
		final float x1 = this.size.x() - pad - border;
		final float y1 = this.size.y() - pad - border;
		final float hue = this.model.hue();
		final float width = x1 - x0;
		final float height = y1 - y0;
		ColorPaint.fill(gc, x0, y0, x1, y1, Math.max(0.0f, radius - border), null, null, false,
				(final float xxx, final float yyy) -> new HsvColor(hue, (xxx - x0) / width, (yyy - y0) / height, 1.0f).toColor());
	}

	@Override
	protected void drawTop(final CompositingGC gc, final Style style, final int state) {
		final float pad = margin();
		final float border = style.number("border-width", state, 1.0f);
		final float radius = style.number("border-radius", state, 4.0f);
		ColorPaint.frame(gc, pad, pad, this.size.x() - pad, this.size.y() - pad, border, radius,
				style.color("border-color", state, Color.GRAY));
		final float x0 = pad + border;
		final float y0 = pad + border;
		final float width = this.size.x() - 2.0f * (pad + border);
		final float height = this.size.y() - 2.0f * (pad + border);
		final float cx = x0 + this.model.saturation() * width;
		final float cy = y0 + this.model.value() * height;
		ColorPaint.cursor(gc, cx, cy, pad, style.color("cursor-color", state, Color.WHITE),
				style.color("cursor-halo", state, new Color(0.0f, 0.0f, 0.0f, 0.45f)),
				opaque(this.model.toColor()));
	}

	@Override
	protected HsvColor colorAt(final float xxx, final float yyy) {
		final Style style = getStyle();
		final int state = getStyleState();
		final float pad = margin();
		final float border = style.number("border-width", state, 1.0f);
		final float x0 = pad + border;
		final float y0 = pad + border;
		final float width = this.size.x() - 2.0f * (pad + border);
		final float height = this.size.y() - 2.0f * (pad + border);
		if (width <= 0.0f || height <= 0.0f) {
			return null;
		}
		return this.model.withSaturationValue(clamp((xxx - x0) / width, 0.0f, 1.0f),
				clamp((yyy - y0) / height, 0.0f, 1.0f));
	}

	@Override
	protected HsvColor colorAfterKey(final KeyKeyboard key, final boolean big) {
		final float step = big ? 0.1f : 0.01f;
		switch (key) {
			case LEFT:
				return this.model.withSaturationValue(this.model.saturation() - step, this.model.value());
			case RIGHT:
				return this.model.withSaturationValue(this.model.saturation() + step, this.model.value());
			case UP:
				return this.model.withSaturationValue(this.model.saturation(), this.model.value() + step);
			case DOWN:
				return this.model.withSaturationValue(this.model.saturation(), this.model.value() - step);
			default:
				return null;
		}
	}
}
