/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import org.atriasoft.etk.math.Vector2f;

/**
 * Where a widget sits in the slot its parent hands out, when the slot is larger than the widget ({@link
 * Widget#align(Alignment)}); on a container, where its group of children sits and the default of its children.
 * The names read on the screen: {@code TOP} is the top of the slot (the y axis of the window goes up, the names do
 * not).
 */
public enum Alignment {
	TOP_LEFT(0.0f, 0.0f), //
	TOP(0.5f, 0.0f), //
	TOP_RIGHT(1.0f, 0.0f), //
	LEFT(0.0f, 0.5f), //
	CENTER(0.5f, 0.5f), //
	RIGHT(1.0f, 0.5f), //
	BOTTOM_LEFT(0.0f, 1.0f), //
	BOTTOM(0.5f, 1.0f), //
	BOTTOM_RIGHT(1.0f, 1.0f);

	private final float horizontal;
	private final float vertical;

	Alignment(final float horizontal, final float vertical) {
		this.horizontal = horizontal;
		this.vertical = vertical;
	}

	/**
	 * The horizontal part: 0 on the left, 0.5 in the middle, 1 on the right.
	 * @return the fraction of the free width left before the widget
	 */
	public float horizontal() {
		return this.horizontal;
	}

	/**
	 * The vertical part, from the top: 0 at the top, 0.5 in the middle, 1 at the bottom.
	 * @return the fraction of the free height left above the widget
	 */
	public float vertical() {
		return this.vertical;
	}

	/**
	 * The shift of a widget from the bottom left corner of its slot, in the coordinates of the window (y up).
	 * A free space that is negative (the widget overflows its slot) gives no shift on that axis: the widget starts
	 * at the left, and at the top.
	 * @param free the slot size minus the widget size
	 * @return the shift, in whole pixels
	 */
	public Vector2f offset(final Vector2f free) {
		final float x = free.x() > 0.0f ? (float) Math.floor(free.x() * this.horizontal) : 0.0f;
		final float y = free.y() > 0.0f ? (float) Math.floor(free.y() * (1.0f - this.vertical)) : free.y();
		return new Vector2f(x, y);
	}

	/**
	 * The same alignment along one axis, kept from another one on the other axis.
	 * @param horizontalFrom the alignment that gives the horizontal part
	 * @param verticalFrom the alignment that gives the vertical part
	 * @return the alignment that combines them
	 */
	public static Alignment of(final Alignment horizontalFrom, final Alignment verticalFrom) {
		for (final Alignment it : values()) {
			if (it.horizontal == horizontalFrom.horizontal && it.vertical == verticalFrom.vertical) {
				return it;
			}
		}
		return CENTER;
	}
}
