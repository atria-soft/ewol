package org.atriasoft.ewol.widget;

/**
 * The side of a {@link TabView} where its bar of tabs stands. The top and the bottom give a row of tabs; the left and
 * the right give a column of tabs (a settings page with its sections listed down the side).
 */
public enum TabPlacement {
	/** Over the pages (the default). */
	TOP,
	/** Under the pages. */
	BOTTOM,
	/** At the left of the pages: a column of tabs. */
	LEFT,
	/** At the right of the pages: a column of tabs. */
	RIGHT;

	/**
	 * @return true for {@link #LEFT} and {@link #RIGHT}, whose bar is a column
	 */
	public boolean isSide() {
		return this == LEFT || this == RIGHT;
	}
}
