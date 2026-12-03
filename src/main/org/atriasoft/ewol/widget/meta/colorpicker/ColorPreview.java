/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.colorpicker;

import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A color over a checkerboard, so that its transparency shows. With an old color it is cut in two halves, the old
 * one at the left and the new one at the right; a click on the old half tells {@link #signalOldClicked} (the
 * color picker goes back to it).
 *
 * <p>Theme style {@code ColorPicker.preview} (the style {@code ColorPicker.well} when it shows one color, inside
 * the button that opens the picker): {@code border-color}, {@code border-width}, {@code border-radius},
 * {@code divider-color} (between the halves), {@code hover-color} (over the old half under the mouse),
 * {@code min-width}, {@code min-height}; the checkerboard is the style {@code ColorPicker.checker}.</p>
 */
public class ColorPreview extends Widget {
	/** The old half is clicked. */
	public final SignalEmpty signalOldClicked = new SignalEmpty();

	private Color newColor = Color.WHITE;
	private Color oldColor = null;
	private boolean hoverOld = false;

	private final CompositingGC under = new CompositingGC();
	private final CompositingGC fill = new CompositingGC();
	private final CompositingGC top = new CompositingGC();

	/**
	 * @param styleName the theme style, "ColorPicker.preview" or "ColorPicker.well"
	 */
	public ColorPreview(final String styleName) {
		setStyleName(styleName);
	}

	/**
	 * A preview of an old and a new color.
	 * @return the widget
	 */
	public static ColorPreview create() {
		return new ColorPreview("ColorPicker.preview");
	}

	/**
	 * A preview of one color, that fills a frame.
	 * @return the widget
	 */
	public static ColorPreview well() {
		return new ColorPreview("ColorPicker.well");
	}

	/**
	 * @param color the new color, the one shown at the right
	 */
	public void setNewColor(final Color color) {
		if (this.newColor.equals(color)) {
			return;
		}
		this.newColor = color;
		markToRedraw();
	}

	public Color getNewColor() {
		return this.newColor;
	}

	/**
	 * @param color the old color, the one shown at the left; null to show the new color alone
	 */
	public void setOldColor(final Color color) {
		if (color == null ? this.oldColor == null : color.equals(this.oldColor)) {
			return;
		}
		this.oldColor = color;
		this.hoverOld = false;
		markToRedraw();
	}

	public Color getOldColor() {
		return this.oldColor;
	}

	@Override
	public void calculateMinMaxSize() {
		super.calculateMinMaxSize();
		final Style style = getStyle();
		final int state = getStyleState();
		this.minSize = Vector2f.max(this.minSize,
				new Vector2f(style.number("min-width", state, 32.0f), style.number("min-height", state, 20.0f)));
		checkMinSize();
	}

	@Override
	public void onChangeSize() {
		super.onChangeSize();
		markToRedraw();
	}

	private boolean isOldHalf(final Vector2f rel) {
		return this.oldColor != null && rel.x() >= 0.0f && rel.x() < this.size.x() * 0.5f && rel.y() >= 0.0f
				&& rel.y() <= this.size.y();
	}

	private void setHoverOld(final boolean hover) {
		if (hover != this.hoverOld) {
			this.hoverOld = hover;
			markToRedraw();
		}
	}

	@Override
	public boolean onEventInput(final EventInput event) {
		final Vector2f rel = relativePosition(event.pos());
		if (event.status() == KeyStatus.leave) {
			setHoverOld(false);
			return false;
		}
		if (event.inputId() == 0) {
			setHoverOld(isOldHalf(rel));
			return false;
		}
		if (event.inputId() == 1 && isOldHalf(rel)) {
			if (event.status() == KeyStatus.pressSingle) {
				this.signalOldClicked.emit();
			}
			return true;
		}
		return false;
	}

	@Override
	public void onRegenerateDisplay() {
		if (!needRedraw()) {
			return;
		}
		final Style style = getStyle();
		final int state = getStyleState();
		final float border = style.number("border-width", state, 1.0f);
		final float radius = style.number("border-radius", state, 4.0f);
		final float x0 = border;
		final float y0 = border;
		final float x1 = this.size.x() - border;
		final float y1 = this.size.y() - border;
		final float inner = Math.max(0.0f, radius - border);
		final float mid = Math.round(this.size.x() * 0.5f);
		final Color newOpaque = this.newColor;
		final Color old = this.oldColor;
		this.under.clear();
		this.fill.clear();
		this.top.clear();
		ColorPaint.checker(this.under, x0, y0, x1, y1, inner);
		final float[] cuts = old == null ? null : new float[] { mid };
		ColorPaint.fill(this.fill, x0, y0, x1, y1, inner, cuts, null, true,
				(final float xxx, final float yyy) -> old != null && xxx < mid ? old : newOpaque);
		if (this.hoverOld) {
			final Color hover = style.color("hover-color", state, new Color(1.0f, 1.0f, 1.0f, 0.25f));
			final Color none = new Color(0.0f, 0.0f, 0.0f, 0.0f);
			ColorPaint.fill(this.top, x0, y0, x1, y1, inner, cuts, null, true, (final float xxx, final float yyy) -> xxx < mid ? hover : none);
		}
		if (old != null) {
			final Color divider = style.color("divider-color", state, new Color(0.0f, 0.0f, 0.0f, 0.2f));
			ColorPaint.disc(this.top, mid - 0.5f, y0, mid + 0.5f, y1, 0.0f, divider);
		}
		ColorPaint.frame(this.top, 0.0f, 0.0f, this.size.x(), this.size.y(), border, radius,
				style.color("border-color", state, Color.GRAY));
		this.under.flush();
		this.fill.flush();
		this.top.flush();
	}

	@Override
	protected void onThemeChange() {
		markToRedraw();
	}

	@Override
	protected void onDraw() {
		this.under.draw();
		this.fill.draw();
		this.top.draw();
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public ColorPreview tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public ColorPreview tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public ColorPreview expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public ColorPreview expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public ColorPreview expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public ColorPreview fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public ColorPreview fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public ColorPreview fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public ColorPreview expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public ColorPreview expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public ColorPreview expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public ColorPreview gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public ColorPreview visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public ColorPreview minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public ColorPreview minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public ColorPreview minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public ColorPreview minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public ColorPreview maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public ColorPreview maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public ColorPreview maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public ColorPreview maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
		return this;
	}

	@Override
	public ColorPreview focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public ColorPreview tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public ColorPreview style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public ColorPreview disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
