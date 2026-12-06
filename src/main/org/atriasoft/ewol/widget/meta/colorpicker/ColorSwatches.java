/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.colorpicker;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A row of color cells to click on. Either the palette of the theme ({@link #themePalette}: the colors
 * {@code swatch-1}... of the style, so that it follows a switch of theme) or a list of colors given
 * ({@link #colors}, the recent colors: the free cells are drawn empty).
 *
 * <p>Theme style {@code ColorPicker.swatches}: {@code swatch-1}, {@code swatch-2}... (the palette),
 * {@code size} (the height of a cell), {@code gap}, {@code border-color}, {@code border-radius},
 * {@code empty-color} (a free cell), {@code hover-color} and {@code selected-color} (the ring of the cell under the
 * mouse and of the one that is the color of the picker); the checkerboard is the style
 * {@code ColorPicker.checker}.</p>
 */
public final class ColorSwatches extends Widget {
	/** The user picked a swatch: its color. */
	public static final WidgetEvent<Color> PICK = WidgetEvent.of(ColorSwatches.class, "PICK");

	private final int slots;
	private final boolean themed;
	private final List<Color> colors = new ArrayList<>();
	private Color selected = null;
	private int hover = -1;

	private final CompositingGC under = new CompositingGC();
	private final CompositingGC fill = new CompositingGC();
	private final CompositingGC top = new CompositingGC();

	private ColorSwatches(final int slots, final boolean themed) {
		this.slots = slots;
		this.themed = themed;
		setStyleName("ColorPicker.swatches");
	}

	/**
	 * The palette of the theme.
	 * @param count how many cells
	 * @return the widget
	 */
	public static ColorSwatches themePalette(final int count) {
		return new ColorSwatches(count, true);
	}

	/**
	 * A row of colors given, with room for {@code slots} of them.
	 * @param slots how many cells
	 * @return the widget
	 */
	public static ColorSwatches colors(final int slots) {
		return new ColorSwatches(slots, false);
	}

	/**
	 * @param newColors the colors, the first at the left (the cells that remain are empty)
	 */
	public void setColors(final List<Color> newColors) {
		this.colors.clear();
		this.colors.addAll(newColors);
		requestRedraw();
	}

	/**
	 * @param color the color of the picker: the cell of this color is ringed; null for none
	 */
	public void setSelected(final Color color) {
		if (Objects.equals(this.selected, color)) {
			return;
		}
		this.selected = color;
		requestRedraw();
	}

	private Color colorOf(final Style style, final int index) {
		if (this.themed) {
			return style.color("swatch-" + (index + 1), 0, null);
		}
		return index < this.colors.size() ? this.colors.get(index) : null;
	}

	@Override
	protected void measure() {
		super.measure();
		final Style style = getStyle();
		final int state = getStyleState();
		this.minSize = Vector2f.max(this.minSize,
				new Vector2f(this.slots * px(16.0f), px(style.number("size", state, 24.0f))));
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		requestRedraw();
	}

	private float cellWidth(final float gap) {
		return Math.max(px(4.0f), (this.size.x() - (this.slots - 1) * gap) / this.slots);
	}

	private int cellAt(final float xxx) {
		final float gap = px(getStyle().number("gap", getStyleState(), 6.0f));
		final float width = cellWidth(gap);
		final int index = (int) Math.floor((xxx + gap * 0.5f) / (width + gap));
		if (index < 0 || index >= this.slots) {
			return -1;
		}
		final float left = index * (width + gap);
		if (xxx < left || xxx > left + width) {
			return -1;
		}
		return index;
	}

	private void setHover(final int cell) {
		if (cell != this.hover) {
			this.hover = cell;
			requestRedraw();
		}
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f rel = relativePosition(event.pos());
		if (event.status() == KeyStatus.leave) {
			setHover(-1);
			return false;
		}
		final int cell = cellAt(rel.x());
		if (event.inputId() == 0) {
			setHover(cell >= 0 && colorOf(getStyle(), cell) != null ? cell : -1);
			return false;
		}
		if (event.inputId() == 1 && cell >= 0) {
			final Color color = colorOf(getStyle(), cell);
			if (color != null) {
				if (event.status() == KeyStatus.pressSingle) {
					emit(PICK, color);
				}
				return true;
			}
		}
		return false;
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		final Style style = getStyle();
		final int state = getStyleState();
		final float gap = px(style.number("gap", state, 6.0f));
		final float height = px(style.number("size", state, 24.0f));
		final float radius = px(style.number("border-radius", state, 4.0f));
		final float one = px(1.0f);
		final float two = px(2.0f);
		final Color border = style.color("border-color", state, Color.GRAY);
		final Color empty = style.color("empty-color", state, new Color(0.0f, 0.0f, 0.0f, 0.04f));
		final Color hoverColor = style.color("hover-color", state, Color.GRAY);
		final Color selectedColor = style.color("selected-color", state, Color.BLUE);
		final float width = cellWidth(gap);
		final float bottom = Math.round((this.size.y() - height) * 0.5f);
		this.under.clear();
		this.fill.clear();
		this.top.clear();
		for (int iii = 0; iii < this.slots; iii++) {
			final float left = Math.round(iii * (width + gap));
			final float right = Math.round(iii * (width + gap) + width);
			final Color color = colorOf(style, iii);
			if (color == null) {
				ColorPaint.disc(this.fill, left, bottom, right, bottom + height, radius, empty);
				ColorPaint.frame(this.top, left, bottom, right, bottom + height, one, radius, border);
				continue;
			}
			if (color.a() < 1.0f) {
				ColorPaint.checker(this.under, left + one, bottom + one, right - one, bottom + height - one,
						Math.max(0.0f, radius - one));
			}
			ColorPaint.fill(this.fill, left + one, bottom + one, right - one, bottom + height - one,
					Math.max(0.0f, radius - one), null, null, true, (final float xxx, final float yyy) -> color);
			final boolean isSelected = this.selected != null && HsvColor.same8(this.selected, color);
			ColorPaint.frame(this.top, left, bottom, right, bottom + height, isSelected ? two : one, radius,
					isSelected ? selectedColor : border);
			if (iii == this.hover && !isSelected) {
				ColorPaint.frame(this.top, left, bottom, right, bottom + height, two, radius, hoverColor);
			}
		}
		this.under.flush();
		this.fill.flush();
		this.top.flush();
	}

	@Override
	protected void onDraw() {
		this.under.draw();
		this.fill.draw();
		this.top.draw();
	}

	/**
	 * Add a listener of {@link #PICK}, called for each swatch the user picks. It lives as long as the widget, with
	 * nothing to keep; {@code subscribe(PICK, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public ColorSwatches onPick(final Consumer<Color> listener) {
		subscribe(PICK, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public ColorSwatches onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public ColorSwatches onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public ColorSwatches id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public ColorSwatches tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public ColorSwatches tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public ColorSwatches shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public ColorSwatches visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public ColorSwatches grow() {
		super.grow();
		return this;
	}

	@Override
	public ColorSwatches grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public ColorSwatches stretch() {
		super.stretch();
		return this;
	}

	@Override
	public ColorSwatches stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public ColorSwatches align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public ColorSwatches minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public ColorSwatches minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public ColorSwatches minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public ColorSwatches maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public ColorSwatches maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public ColorSwatches maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public ColorSwatches width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public ColorSwatches height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public ColorSwatches widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public ColorSwatches heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public ColorSwatches clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public ColorSwatches clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public ColorSwatches focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public ColorSwatches tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public ColorSwatches style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public ColorSwatches disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public ColorSwatches cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
