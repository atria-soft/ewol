/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

/**
 * The edge of the window or of the container a {@link Drawer} comes from, and the side of a {@link Sidebar} (left or
 * right only).
 */
public enum DrawerSide {
	/** From the left edge. */
	LEFT(-1, 0),
	/** From the right edge. */
	RIGHT(1, 0),
	/** From the top edge. */
	TOP(0, 1),
	/** From the bottom edge. */
	BOTTOM(0, -1);

	private final int outX;
	private final int outY;

	DrawerSide(final int outX, final int outY) {
		this.outX = outX;
		this.outY = outY;
	}

	/** @return whether the panel is on the left or on the right, its length is then its width */
	public boolean isVertical() {
		return this == LEFT || this == RIGHT;
	}

	/** @return the way the panel goes out of the window along x (-1 left, 1 right, 0 none) */
	int outX() {
		return this.outX;
	}

	/** @return the way the panel goes out of the window along y, y up (-1 down, 1 up, 0 none) */
	int outY() {
		return this.outY;
	}
}
