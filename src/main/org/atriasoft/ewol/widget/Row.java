/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import org.atriasoft.etk.Dimension2f;

/**
 * A {@link LinearLayout} that starts horizontal: its children are laid out left to right. The orientation is only the
 * initial one: {@link #setPropertyMode(DisplayMode)} still changes it at runtime.
 */
public class Row extends LinearLayout {

	/**
	 * Constructor.
	 */
	public Row() {
		super(DisplayMode.HORIZONTAL);
	}

	/**
	 * Create an empty horizontal layout.
	 * @return a new Row
	 */
	public static Row create() {
		return new Row();
	}

	/**
	 * Create a horizontal layout holding the given widgets.
	 * @param widgets the children, in order
	 * @return a new Row
	 */
	public static Row of(final Widget... widgets) {
		return new Row().add(widgets);
	}

	@Override
	public Row gap(final float gap) {
		super.gap(gap);
		return this;
	}

	@Override
	public Row padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Row border(final Dimension2f border) {
		super.border(border);
		return this;
	}

	@Override
	public Row add(final Widget widget) {
		super.add(widget);
		return this;
	}

	@Override
	public Row add(final Widget... widgets) {
		super.add(widgets);
		return this;
	}
}
