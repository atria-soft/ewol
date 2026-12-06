package org.atriasoft.ewol;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;

/**
 * @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */

//@formatter:off
	/*
                                                            /- windowsSize
		*--------------------------------------------------*
		|                                                  |
		|                                                  |
		|                                    size          |
		|                                   /              |
		|              o-------------------o               |
		|              |                   |               |
		|              |                   |               |
		|              |                   |               |
		|              |                   |               |
		|              |                   |               |
		|              |                   |               |
		|              |                   |               |
		|              |                   |               |
		|              o-------------------o               |
		|             /                                    |
		|       origin                                     |
		|                                                  |
		*--------------------------------------------------*
		/
		(0,0)
	 */
	//@formatter:on
/**
 * The clip a widget is drawn in: the part of the window its parents leave it ({@code origin}, {@code size}), and the
 * part the focus ring of the keyboard may show in ({@code ringOrigin}, {@code ringSize}). The ring lies outside the
 * frame of the focused widget, and is drawn after its layer: the containers that hold their children tight (a row, a
 * box) do not cut it ({@link #withLimitKeepingRing}), a scrolling view and a layer do ({@link #withLimit}).
 * @param windowsSize the size of the window
 * @param origin the start of the clip, in the window
 * @param size the size of the clip
 * @param ringOrigin the start of the part the focus ring may show in
 * @param ringSize the size of the part the focus ring may show in
 */
public record DrawProperty(
		Vector2i windowsSize,
		Vector2i origin,
		Vector2i size,
		Vector2i ringOrigin,
		Vector2i ringSize) {
	public DrawProperty() {
		this(Vector2i.ZERO, Vector2i.ZERO, Vector2i.ZERO);
	}

	/**
	 * A clip whose focus ring is cut as the drawing.
	 * @param windowsSize the size of the window
	 * @param origin the start of the clip, in the window
	 * @param size the size of the clip
	 */
	public DrawProperty(final Vector2i windowsSize, final Vector2i origin, final Vector2i size) {
		this(windowsSize, origin, size, origin, size);
	}

	/**
	 * The clip cut by a rectangle, the focus ring too: a scrolling view or a layer limits what is inside it.
	 * @param originIn the start of the rectangle, in the window
	 * @param size the size of the rectangle
	 * @return the clip inside both
	 */
	public DrawProperty withLimit(final Vector2f originIn, final Vector2f size) {
		final Vector2i[] clip = cut(this.origin, this.size, originIn, size);
		final Vector2i[] ring = cut(this.ringOrigin, this.ringSize, originIn, size);
		return new DrawProperty(this.windowsSize, clip[0], clip[1], ring[0], ring[1]);
	}

	/**
	 * The clip cut by a rectangle, the focus ring kept: a widget that holds its children tight (a row around its
	 * buttons) cuts what they draw, not the ring of the focused one, which lies outside it.
	 * @param originIn the start of the rectangle, in the window
	 * @param size the size of the rectangle
	 * @return the clip inside both, with the part of the ring of this one
	 */
	public DrawProperty withLimitKeepingRing(final Vector2f originIn, final Vector2f size) {
		final Vector2i[] clip = cut(this.origin, this.size, originIn, size);
		return new DrawProperty(this.windowsSize, clip[0], clip[1], this.ringOrigin, this.ringSize);
	}

	private static Vector2i[] cut(final Vector2i origin, final Vector2i size, final Vector2f originIn, final Vector2f sizeIn) {
		final Vector2i start = origin.max((int) originIn.x(), (int) originIn.y());
		final Vector2i stop = size.add(origin).min((int) (originIn.x() + sizeIn.x()), (int) (originIn.y() + sizeIn.y()));
		return new Vector2i[] { start, stop.less(start) };
	}

	@Override
	public String toString() {
		return "DrawProperty [windowsSize=" + this.windowsSize + ", start=" + this.origin + ", stop=" + this.origin.add(this.size)
				+ ", ring start=" + this.ringOrigin + ", ring stop=" + this.ringOrigin.add(this.ringSize) + "]";
	}
}
