package org.atriasoft.ewol.widget;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;

/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.compositing.CompositingGC;

public class Spacer extends Widget {
	private final CompositingDrawing vectorialDraw = new CompositingGC(); //!< Compositing drawing element
	@JsonProperty("color")
	@JacksonXmlProperty(isAttribute = true, localName = "color")
	protected Color propertyColor = Color.NONE; //!< Background color

	/** A flexible spacer expands along the axis of its sizer only: a row does not grow in height for it. */
	private boolean flexible = false;

	/**
	 * Main ructer
	 */
	public Spacer() {

	}

	public Color getPropertyColor() {
		return this.propertyColor;
	}

	@Override
	public Vector2b canExpand() {
		if (this.flexible && !getPropertyHide() && getParentWidget() instanceof final LinearLayout sizer) {
			return sizer.getPropertyMode() == LinearLayout.DisplayMode.VERTICAL ? Vector2b.FALSE_TRUE : Vector2b.TRUE_FALSE;
		}
		return super.canExpand();
	}

	@Override
	public Widget getWidgetAtPos(final Vector2f pos) {
		return null;
	}

	@Override
	public void onDraw() {
		this.vectorialDraw.draw();
	}

	@Override
	public void onRegenerateDisplay() {
		if (!needRedraw()) {
			return;
		}
		this.vectorialDraw.clear();

		if (this.propertyColor.a() == 0) {
			return;
		}
		this.vectorialDraw.setColor(this.propertyColor);
		this.vectorialDraw.setPos(Vector2f.ZERO);
		this.vectorialDraw.rectangleWidth(new Vector2f(this.size.x(), this.size.y()));
		//this.draw.setPos(new Vector2f(this.size.x() * 0.1f, this.size.y() * 0.1f, 0));
		//this.draw.rectangleWidth(new Vector2f(this.size.x() * 0.8f, this.size.y() * 0.8f, 0));

		this.vectorialDraw.flush();
	}

	public void setPropertyColor(final Color propertyColor) {
		if (propertyColor.equals(this.propertyColor)) {
			return;
		}
		this.propertyColor = propertyColor;
		markToRedraw();
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new Spacer.
	 * @return a new Spacer
	 */
	public static Spacer create() {
		return new Spacer();
	}

	/**
	 * Create a flexible Spacer: it takes all the free space of its sizer, along the sizer's own axis (a spacer
	 * in a row grows in width only, so the row does not grow in height for it; out of a sizer it expands both
	 * ways). Between two widgets of a LinearLayout it pushes them apart (a toolbar with its last button at the far end).
	 * @return a new expanding Spacer
	 */
	public static Spacer flex() {
		final Spacer spacer = new Spacer();
		spacer.setPropertyExpand(Vector2b.TRUE);
		spacer.setPropertyFill(Vector2b.TRUE);
		spacer.flexible = true;
		return spacer;
	}

	/**
	 * Fluent method to set color.
	 * @param color the background color
	 * @return this spacer for chaining
	 */
	public Spacer color(final Color color) {
		setPropertyColor(color);
		return this;
	}
}
