/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.colorpicker;

import java.util.function.Consumer;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;

/**
 * A strip of the color picker: the hue (all the hues, from red to red), or the alpha (from clear to opaque, over a
 * checkerboard, in the color picked). A ring marks the value; it is dragged with the mouse, moved by one step
 * with left and right (ten with shift) when the strip has the focus.
 *
 * <p>Theme style {@code ColorPicker.strip}: {@code border-color}, {@code border-width}, {@code border-radius}
 * (its {@code focused} state draws the focus), {@code bar-height}, {@code cursor-radius} (of the ring, also the
 * room at each end), {@code cursor-color}, {@code cursor-halo}; the checkerboard is the style
 * {@code ColorPicker.checker}.</p>
 */
public final class ColorStrip extends ColorControl {
	/** What the strip sets. */
	public enum Kind {
		/** The hue, 0 to 360 degrees. */
		HUE,
		/** The alpha, 0 to 1. */
		ALPHA
	}

	private static final float DEFAULT_RADIUS = 9.0f;

	private final Kind kind;

	public ColorStrip(final Kind kind) {
		super("ColorPicker.strip");
		this.kind = kind;
	}

	public static ColorStrip hue() {
		return new ColorStrip(Kind.HUE);
	}

	public static ColorStrip alpha() {
		return new ColorStrip(Kind.ALPHA);
	}

	public Kind getKind() {
		return this.kind;
	}

	private float pad() {
		return px(getStyle().number("cursor-radius", getStyleState(), DEFAULT_RADIUS));
	}

	@Override
	protected void measure() {
		super.measure();
		final float pad = pad();
		this.minSize = Vector2f.max(this.minSize, new Vector2f(pad * 6.0f, pad * 2.0f + px(2.0f)));
	}

	@Override
	protected Object[] gradientKey() {
		if (this.kind == Kind.ALPHA) {
			return new Object[] { Float.valueOf(this.model.hue()), Float.valueOf(this.model.saturation()),
					Float.valueOf(this.model.value()) };
		}
		return new Object[0];
	}

	/** The bar: left, bottom, right, top, inside the frame. */
	private float[] bar(final Style style, final int state, final boolean inside) {
		final float pad = pad();
		final float height = px(style.number("bar-height", state, 12.0f));
		final float border = inside ? px(style.number("border-width", state, 1.0f)) : 0.0f;
		final float bottom = Math.round((this.size.y() - height) * 0.5f);
		return new float[] { pad + border, bottom + border, this.size.x() - pad - border, bottom + height - border };
	}

	@Override
	protected void drawUnder(final CompositingGC gc, final Style style, final int state) {
		if (this.kind != Kind.ALPHA) {
			return;
		}
		final float[] bar = bar(style, state, true);
		ColorPaint.checker(gc, bar[0], bar[1], bar[2], bar[3], Math.max(0.0f, radius(style, state) - px(1.0f)));
	}

	private static float radius(final Style style, final int state) {
		return px(style.number("border-radius", state, 6.0f));
	}

	@Override
	protected void drawGradient(final CompositingGC gc, final Style style, final int state) {
		final float[] bar = bar(style, state, true);
		final float x0 = bar[0];
		final float width = bar[2] - bar[0];
		if (this.kind == Kind.HUE) {
			ColorPaint.fill(gc, bar[0], bar[1], bar[2], bar[3], Math.max(0.0f, radius(style, state) - px(1.0f)), null, null,
					false, (final float xxx, final float yyy) -> HsvColor.hueColor(360.0f * (xxx - x0) / width));
		} else {
			final Color base = new HsvColor(this.model.hue(), this.model.saturation(), this.model.value(), 1.0f).toColor();
			ColorPaint.fill(gc, bar[0], bar[1], bar[2], bar[3], Math.max(0.0f, radius(style, state) - px(1.0f)), null, null,
					false, (final float xxx, final float yyy) -> new Color(base.r(), base.g(), base.b(), (xxx - x0) / width));
		}
	}

	@Override
	protected void drawTop(final CompositingGC gc, final Style style, final int state) {
		final float[] frame = bar(style, state, false);
		ColorPaint.frame(gc, frame[0], frame[1], frame[2], frame[3], px(style.number("border-width", state, 1.0f)),
				radius(style, state), style.color("border-color", state, Color.GRAY));
		final float pad = pad();
		final float width = this.size.x() - 2.0f * pad;
		final float ratio = this.kind == Kind.HUE ? this.model.hue() / 360.0f : this.model.alpha();
		final Color inside = this.kind == Kind.HUE ? HsvColor.hueColor(this.model.hue())
				: opaque(this.model.toColor());
		ColorPaint.cursor(gc, pad + ratio * width, this.size.y() * 0.5f, pad, style.color("cursor-color", state, Color.WHITE),
				style.color("cursor-halo", state, new Color(0.0f, 0.0f, 0.0f, 0.45f)), inside);
	}

	@Override
	protected HsvColor colorAt(final float xxx, final float yyy) {
		final float pad = pad();
		final float width = this.size.x() - 2.0f * pad;
		if (width <= 0.0f) {
			return null;
		}
		final float ratio = clamp((xxx - pad) / width, 0.0f, 1.0f);
		if (this.kind == Kind.HUE) {
			return this.model.withHue(ratio * 360.0f);
		}
		return this.model.withAlpha(ratio);
	}

	@Override
	protected HsvColor colorAfterKey(final KeyKeyboard key, final boolean big) {
		final int direction;
		switch (key) {
			case LEFT:
			case DOWN:
				direction = -1;
				break;
			case RIGHT:
			case UP:
				direction = 1;
				break;
			default:
				return null;
		}
		final int steps = direction * (big ? 10 : 1);
		if (this.kind == Kind.HUE) {
			return this.model.withHue(this.model.hue() + steps);
		}
		return this.model.withAlpha(this.model.alpha() + steps / 255.0f);
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from ColorControl
	@Override
	public ColorStrip onChange(final Consumer<HsvColor> listener) {
		super.onChange(listener);
		return this;
	}

	// from Widget
	@Override
	public ColorStrip onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public ColorStrip onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public ColorStrip id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public ColorStrip tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public ColorStrip tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public ColorStrip shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public ColorStrip visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public ColorStrip grow() {
		super.grow();
		return this;
	}

	@Override
	public ColorStrip grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public ColorStrip stretch() {
		super.stretch();
		return this;
	}

	@Override
	public ColorStrip stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public ColorStrip align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public ColorStrip minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public ColorStrip minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public ColorStrip minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public ColorStrip maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public ColorStrip maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public ColorStrip maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public ColorStrip width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public ColorStrip height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public ColorStrip widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public ColorStrip heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public ColorStrip clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public ColorStrip clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public ColorStrip focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public ColorStrip tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public ColorStrip style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public ColorStrip disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public ColorStrip cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
