/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.etk.math.Vector2f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Lays its children out one after the other, along one axis (see {@link Row} and {@link Column}, which fix the
 * initial orientation; the mode stays a property that can change at runtime).
 * <p>
 * Each child gets a slot: along the axis its natural size, plus a share of the free space when it grows ({@link
 * Widget#grow(float)}, by weight) or a percent of the layout ({@link Widget#widthPercent(float)}); across the axis the
 * whole layout, which it fills when it stretches ({@link Widget#stretch()}), else it keeps its natural size and sits
 * by its {@link Widget#align(Alignment)}. The layout's own {@code align} places the group when nothing grows, and is
 * the alignment of the children that have none: a row puts them on the left, vertically centered; a column at the
 * top, on the left. Nothing propagates up: a layout grows only when it is told to. A layout stretches across its
 * parent's axis by default.
 */
public class LinearLayout extends MultiContainer {
	private static final Logger LOGGER = LoggerFactory.getLogger(LinearLayout.class);

	public enum DisplayMode {
		HORIZONTAL, //!< Horizontal mode
		VERTICAL; //!< Vertical mode
	}

	/** The space around the children, in logical pixels. */
	protected float propertyPadding = 0.0f;
	protected DisplayMode propertyMode = DisplayMode.HORIZONTAL; //!< Method to display the widget list (vert/hory ...)
	/** The space between two consecutive visible children, in logical pixels. */
	protected float propertyGap = 0.0f;

	/**
	 * Constructor (horizontal).
	 */
	public LinearLayout() {
		this(DisplayMode.HORIZONTAL);
	}

	/**
	 * Constructor
	 * @param mode The mode to display the elements
	 */
	public LinearLayout(final DisplayMode mode) {
		this.propertyMode = mode;
		this.propertyStretch = true;
	}

	private boolean isVertical() {
		return this.propertyMode == DisplayMode.VERTICAL;
	}

	/** @return the gap in whole pixels of the screen */
	private float gapPixels() {
		return Math.round(px(this.propertyGap));
	}

	/** @return the padding in whole pixels of the screen */
	private float paddingPixels() {
		return Math.round(px(this.propertyPadding));
	}

	@Override
	protected Alignment getDefaultChildAlign() {
		return isVertical() ? Alignment.TOP_LEFT : Alignment.LEFT;
	}

	@Override
	public void calculateMinMaxSize() {
		LOGGER.trace("[{}] update minimum size", getId());
		final boolean vertical = isVertical();
		float along = 0.0f;
		float across = 0.0f;
		int visible = 0;
		for (final Widget it : this.subWidget) {
			if (it == null) {
				continue;
			}
			it.calculateMinMaxSize();
			if (!it.isVisible()) {
				continue;
			}
			final Vector2f least = it.getCalculateMinSize();
			along += wholePixels(vertical ? least.y() : least.x());
			across = Math.max(across, wholePixels(vertical ? least.x() : least.y()));
			visible++;
		}
		if (visible > 1) {
			along += gapPixels() * (visible - 1);
		}
		final float padding = 2.0f * paddingPixels();
		this.minSize = vertical ? new Vector2f(across + padding, along + padding)
				: new Vector2f(along + padding, across + padding);
		this.maxSize = Vector2f.MAX_VALUE;
		LOGGER.trace("[{}] Result min size : {}", getId(), this.minSize);
	}

	@JsonProperty("padding")
	@JacksonXmlProperty(isAttribute = true, localName = "padding")
	public float getPadding() {
		return this.propertyPadding;
	}

	@JsonProperty("mode")
	@JacksonXmlProperty(isAttribute = true, localName = "mode")
	public DisplayMode getMode() {
		return this.propertyMode;
	}

	@Override
	public void onChangeSize() {
		final boolean vertical = isVertical();
		final List<Widget> visible = new ArrayList<>();
		for (final Widget it : this.subWidget) {
			if (it != null && it.isVisible()) {
				visible.add(it);
			}
		}
		final float padding = paddingPixels();
		final float gap = gapPixels();
		final Vector2f inner = Vector2f.max(Vector2f.ZERO, this.size.less(2.0f * padding, 2.0f * padding));
		final float innerAlong = vertical ? inner.y() : inner.x();
		final float innerAcross = vertical ? inner.x() : inner.y();
		final int count = visible.size();
		final float available = Math.max(0.0f, innerAlong - (count > 1 ? gap * (count - 1) : 0.0f));
		// -1- the size of each child along the axis: its natural size, or its percent of the layout
		final float[] along = new float[count];
		final float[] largest = new float[count];
		float used = 0.0f;
		for (int iii = 0; iii < count; iii++) {
			final Widget it = visible.get(iii);
			final float least = wholePixels(vertical ? it.getCalculateMinSize().y() : it.getCalculateMinSize().x());
			largest[iii] = Math.max(least, vertical ? it.getCalculateMaxSize().y() : it.getCalculateMaxSize().x());
			final float percent = vertical ? it.getHeightPercent() : it.getWidthPercent();
			along[iii] = percent > 0.0f ? Math.min(largest[iii], Math.max(least, available * percent / 100.0f))
					: least;
			used += along[iii];
		}
		// -2- the free space goes to the children that grow, by weight, none over its largest size
		float free = available - used;
		final boolean[] full = new boolean[count];
		while (free > 0.01f) {
			float weights = 0.0f;
			for (int iii = 0; iii < count; iii++) {
				if (!full[iii]) {
					weights += visible.get(iii).getGrow();
				}
			}
			if (weights <= 0.0f) {
				break;
			}
			float given = 0.0f;
			for (int iii = 0; iii < count; iii++) {
				final float weight = visible.get(iii).getGrow();
				if (full[iii] || weight <= 0.0f) {
					continue;
				}
				float add = free * weight / weights;
				if (along[iii] + add >= largest[iii]) {
					add = largest[iii] - along[iii];
					full[iii] = true;
				}
				along[iii] += add;
				given += add;
			}
			free -= given;
			if (given <= 0.01f) {
				break;
			}
		}
		// -3- what is left (nothing grows, or all are at their largest) places the group by the layout's alignment
		float total = count > 1 ? gap * (count - 1) : 0.0f;
		for (int iii = 0; iii < count; iii++) {
			total += along[iii];
		}
		final Alignment groupAlign = getChildAlign();
		final float leftover = innerAlong - total;
		final float shift = leftover > 0.0f
				? (float) Math.floor(leftover * (vertical ? groupAlign.vertical() : groupAlign.horizontal()))
				: 0.0f;
		// -4- place each child in its slot: whole pixels, the rounding carried from one child to the next
		final Vector2f start = this.origin.add(this.offset);
		float cursor = shift;
		for (int iii = 0; iii < count; iii++) {
			final Widget it = visible.get(iii);
			final float from = Math.round(cursor);
			final float to = Math.round(cursor + along[iii]);
			final float slotAlong = to - from;
			final float sizeAcross = wholePixels(it.extentIn(innerAcross, vertical, it.isStretch()));
			final Vector2f slotOrigin;
			final Vector2f slotSize;
			final Vector2f childSize;
			if (vertical) {
				// the y axis goes up: the first child is at the top
				slotOrigin = new Vector2f(start.x() + padding, start.y() + this.size.y() - padding - to);
				slotSize = new Vector2f(innerAcross, slotAlong);
				childSize = new Vector2f(sizeAcross, slotAlong);
			} else {
				slotOrigin = new Vector2f(start.x() + padding + from, start.y() + padding);
				slotSize = new Vector2f(slotAlong, innerAcross);
				childSize = new Vector2f(slotAlong, sizeAcross);
			}
			final Vector2f childOrigin = slotOrigin.add(it.getEffectiveAlign(groupAlign).offset(slotSize.less(childSize)));
			it.setOrigin(childOrigin.clipInteger());
			it.setSize(childSize);
			it.onChangeSize();
			cursor += along[iii] + gap;
		}
		markToRedraw();
	}

	@JsonProperty("gap")
	@JacksonXmlProperty(isAttribute = true, localName = "gap")
	public float getGap() {
		return this.propertyGap;
	}

	/**
	 * Set the space in logical pixels between two consecutive children (none before the first, nor after the last).
	 * The gap is rounded to whole pixels, like the sizes and the positions the layout gives to the children:
	 * a gap of 7.5 is 8 (a fractional gap would alternate between 7 and 8 px from one child to the next).
	 * @param propertyGap the gap in logical pixels, negative values count as 0
	 */
	public void setGap(final float propertyGap) {
		final float gap = Math.round(Math.max(0.0f, propertyGap));
		if (this.propertyGap == gap) {
			return;
		}
		this.propertyGap = gap;
		markToRedraw();
		requestUpdateSize();
	}

	/**
	 * Set the space around the children, on the four sides, in logical pixels.
	 * @param padding the padding, negative values count as 0
	 */
	public void setPadding(final float padding) {
		final float value = Math.max(0.0f, padding);
		if (this.propertyPadding == value) {
			return;
		}
		this.propertyPadding = value;
		markToRedraw();
		requestUpdateSize();
	}

	public void setMode(final DisplayMode propertyMode) {
		if (this.propertyMode.equals(propertyMode)) {
			return;
		}
		this.propertyMode = propertyMode;
		markToRedraw();
		requestUpdateSize();
	}

	// ========================================================================
	// Fluent API (the factories are Row.of / Column.of)
	// ========================================================================

	/**
	 * Fluent method to set the space between two consecutive children.
	 * @param gap the gap in logical pixels, rounded to whole pixels (see {@link #setGap(float)})
	 * @return this layout for chaining
	 */
	public LinearLayout gap(final float gap) {
		setGap(gap);
		return this;
	}

	/**
	 * Fluent method to set the space around the children, on the four sides.
	 * @param padding the space in logical pixels
	 * @return this layout for chaining
	 */
	public LinearLayout padding(final float padding) {
		setPadding(padding);
		return this;
	}

	/**
	 * Fluent method to add a child widget.
	 * @param widget the widget to add
	 * @return this layout for chaining
	 */
	public LinearLayout add(final Widget widget) {
		subWidgetAdd(widget);
		return this;
	}

	/**
	 * Fluent method to add multiple child widgets.
	 * @param widgets the widgets to add
	 * @return this layout for chaining
	 */
	public LinearLayout add(final Widget... widgets) {
		for (final Widget widget : widgets) {
			subWidgetAdd(widget);
		}
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public LinearLayout onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public LinearLayout onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public LinearLayout tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public LinearLayout tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public LinearLayout shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public LinearLayout visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public LinearLayout grow() {
		super.grow();
		return this;
	}

	@Override
	public LinearLayout grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public LinearLayout stretch() {
		super.stretch();
		return this;
	}

	@Override
	public LinearLayout stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public LinearLayout align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public LinearLayout minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public LinearLayout minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public LinearLayout minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public LinearLayout maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public LinearLayout maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public LinearLayout maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public LinearLayout width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public LinearLayout height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public LinearLayout widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public LinearLayout heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public LinearLayout clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public LinearLayout clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public LinearLayout focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public LinearLayout tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public LinearLayout style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public LinearLayout disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
