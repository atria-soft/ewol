/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import org.atriasoft.etk.Dimension2f;

/**
 * A {@link LinearLayout} that starts vertical: its children are laid out top to bottom. The orientation is only the
 * initial one: {@link #setPropertyMode(DisplayMode)} still changes it at runtime.
 */
public class Column extends LinearLayout {

	/**
	 * Constructor.
	 */
	public Column() {
		super(DisplayMode.VERTICAL);
	}

	/**
	 * Create an empty vertical layout.
	 * @return a new Column
	 */
	public static Column create() {
		return new Column();
	}

	/**
	 * Create a vertical layout holding the given widgets.
	 * @param widgets the children, in order
	 * @return a new Column
	 */
	public static Column of(final Widget... widgets) {
		return new Column().add(widgets);
	}

	@Override
	public Column gap(final float gap) {
		super.gap(gap);
		return this;
	}

	@Override
	public Column padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Column border(final Dimension2f border) {
		super.border(border);
		return this;
	}

	@Override
	public Column add(final Widget widget) {
		super.add(widget);
		return this;
	}

	@Override
	public Column add(final Widget... widgets) {
		super.add(widgets);
		return this;
	}
}
