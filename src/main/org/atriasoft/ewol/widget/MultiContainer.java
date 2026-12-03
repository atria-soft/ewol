package org.atriasoft.ewol.widget;

/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */

import java.util.ArrayList;
import java.util.List;
import java.util.ListIterator;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.object.EwolObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * @ingroup ewolWidgetGroup
 * the Cotainer widget is a widget that have an only one subWidget
 */
public class MultiContainer extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(MultiContainer.class);

	/** Lock the expand of sub widgets */
	protected Vector2b propertyLockExpand = Vector2b.FALSE;
	protected Vector2b childrenGrow = Vector2b.FALSE;
	protected List<Widget> subWidget = new ArrayList<>();

	/**
	 * Constructor
	 */
	protected MultiContainer() {}

	@Override
	public void calculateMinMaxSize() {
		this.childrenGrow = Vector2b.FALSE;
		this.minSize = Vector2f.ZERO;
		this.maxSize = Vector2f.MAX_VALUE;
		//LOGGER.error("[" + getId() + "] {" + getObjectType() + "} set min size : " +  this.minSize);
		for (final Widget it : this.subWidget) {
			if (it != null) {
				it.calculateMinMaxSize();
				final Vector2b childrenGrowProp = it.canExpand();
				if (childrenGrowProp.x()) {
					this.childrenGrow = this.childrenGrow.withX(true);
				}
				if (childrenGrowProp.y()) {
					this.childrenGrow = this.childrenGrow.withY(true);
				}
				final Vector2f tmpSize = it.getCalculateMinSize();
				this.minSize = Vector2f.max(tmpSize, this.minSize);
			}
		}
		LOGGER.trace("[{}] Result min size : {}", getId(), this.minSize);
	}

	// herited function
	@Override
	public Vector2b canExpand() {
		Vector2b res = this.propertyExpand;
		if (!this.propertyLockExpand.x()) {
			if (this.childrenGrow.x()) {
				res = res.withX(true);
			}
		}
		if (!this.propertyLockExpand.y()) {
			if (this.childrenGrow.y()) {
				res = res.withY(true);
			}
		}
		//LOGGER.debug("Expand check : user=" + this.userExpand + " lock=" + propertyLockExpand + " sub=" + this.childrenGrow + " res=" + res);
		return res;
	}

	@Override
	public void drawWidgetTree(int level) {
		super.drawWidgetTree(level);
		level++;
		for (final Widget it : this.subWidget) {
			if (it != null) {
				it.drawWidgetTree(level);
			}
		}
	}

	@JsonProperty("lock")
	@JacksonXmlProperty(isAttribute = true, localName = "lock")
	public Vector2b getLockExpand() {
		return this.propertyLockExpand;
	}

	@Override
	public EwolObject getSubObjectNamed(final String objectName) {
		EwolObject tmpObject = super.getSubObjectNamed(objectName);
		if (tmpObject != null) {
			return tmpObject;
		}
		for (final Widget it : this.subWidget) {
			if (it != null) {
				tmpObject = it.getSubObjectNamed(objectName);
				if (tmpObject != null) {
					return tmpObject;
				}
			}
		}
		return null;
	}

	@JsonIgnore
	public List<Widget> getSubWidgets() {
		return this.subWidget;
	}

	@Override
	public List<Widget> getChildWidgets() {
		return this.subWidget;
	}

	/**
	 * Jackson XML deserialization: capture any unknown element as a child widget.
	 * Widget types (LinearLayout, Label, etc.) appear as XML elements whose names are the
	 * widget type, not a fixed property name. @JsonAnySetter captures these.
	 */
	@JsonAnySetter
	public void addChildWidget(final String name, final Widget widget) {
		if (widget != null) {
			widget.setParent(this);
			this.subWidget.add(widget);
		}
	}

	@Override
	public Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		// for all element in the sizer ...
		for (final Widget it : this.subWidget) {
			if (it != null) {
				final Vector2f tmpSize = it.getSize();
				final Vector2f tmpOrigin = it.getOrigin();
				if ((tmpOrigin.x() <= pos.x() && tmpOrigin.x() + tmpSize.x() >= pos.x())
						&& (tmpOrigin.y() <= pos.y() && tmpOrigin.y() + tmpSize.y() >= pos.y())) {
					final Widget tmpWidget = it.getWidgetAtPos(pos);
					if (tmpWidget != null) {
						return tmpWidget;
					}
					// stop searching
					break;
				}
			}
		}
		return null;
	}

	@Override
	public void onChangeSize() {
		for (final Widget it : this.subWidget) {
			if (it == null) {
				continue;
			}
			it.setOrigin(this.origin.add(this.offset));
			it.setSize(this.size);
			it.onChangeSize();
		}
	}

	@Override
	public void onRegenerateDisplay() {
		regenerateDisplay();
	}
	
	public void regenerateDisplay() {
		for (final Widget it : this.subWidget) {
			if (it != null) {
				it.systemRegenerateDisplay();
			}
		}
	}

	@Override
	public void requestDestroyFromChild(final EwolObject child) {
		ListIterator<Widget> it = this.subWidget.listIterator();
		while (it.hasNext()) {
			final Widget elem = it.next();
			if (elem != child) {
				continue;
			}
			if (elem == null) {
				it.remove();
				continue;
			}
			elem.removeParent();
			it.remove();
			it = this.subWidget.listIterator();
			markToRedraw();
		}
	}

	@Override
	public void setOffset(final Vector2f newVal) {
		if (this.offset != newVal) {
			super.setOffset(newVal);
			// recalculate the new sise and position of sub widget ...
			onChangeSize();
		}
	}

	public void setLockExpand(final Vector2b propertyLockExpand) {
		if (propertyLockExpand.equals(this.propertyLockExpand)) {
			return;
		}
		this.propertyLockExpand = propertyLockExpand;
		markToRedraw();
		requestUpdateSize();
	}

	public void setSubWidgets(final List<Widget> listData) {
		// a copy first: the list may be the live children of this container or of another one, which the moves below
		// change (each widget taken here leaves the container it was in)
		final List<Widget> widgets = new ArrayList<>(listData);
		// Clean all previous widget
		subWidgetRemoveAll();
		// add separately all widgets
		for (final Widget elem : widgets) {
			if (elem == null || this.subWidget.contains(elem)) {
				// a widget is in one place: listed twice, it is added once
				continue;
			}
			elem.setParent(this);
			this.subWidget.add(elem);
		}
		markToRedraw();
		requestUpdateSize();
	}

	/**
	 * add at end position a Widget (note : This system use an inverted phylisophie (button to top, and left to right)
	 * @param newWidget the element pointer (not null: IllegalArgumentException)
	 * @return the ID of the set element
	 */
	public int subWidgetAdd(final Widget newWidget) {
		if (newWidget == null) {
			throw new IllegalArgumentException("Cannot add a null widget to " + getClass().getSimpleName());
		}
		// a child added again moves to the end (one from another parent leaves it in setParent)
		this.subWidget.removeIf(elem -> elem == newWidget);
		newWidget.setParent(this);
		this.subWidget.add(newWidget);
		markToRedraw();
		requestUpdateSize();
		// added at the last eelement :
		return newWidget.getId();
	}

	//! @previous
	public int subWidgetAddBack(final Widget newWidget) {
		return subWidgetAdd(newWidget);
	}

	//! @previous
	public int subWidgetAddEnd(final Widget newWidget) {
		return subWidgetAdd(newWidget);
	}

	//! @previous
	public int subWidgetAddFront(final Widget newWidget) {
		return subWidgetAddStart(newWidget);
	}

	/**
	 * add at start position a Widget (note : This system use an inverted phylisophie (button to top, and left to right)
	 * @param newWidget the element pointer (not null: IllegalArgumentException)
	 * @return the ID of the set element
	 */
	public int subWidgetAddStart(final Widget newWidget) {
		if (newWidget == null) {
			throw new IllegalArgumentException("Cannot add a null widget to " + getClass().getSimpleName());
		}
		// a child added again moves to the start (one from another parent leaves it in setParent)
		this.subWidget.removeIf(elem -> elem == newWidget);
		newWidget.setParent(this);
		this.subWidget.add(0, newWidget);
		markToRedraw();
		requestUpdateSize();
		return newWidget.getId();
	}

	/**
	 * remove definitly a widget from the system and this layer.
	 * @param newWidget the element pointer.
	 */
	public void subWidgetRemove(final Widget newWidget) {
		if (newWidget == null) {
			return;
		}
		final int errorControl = this.subWidget.size();

		final ListIterator<Widget> it = this.subWidget.listIterator();
		while (it.hasNext()) {
			final Widget elem = it.next();
			if (newWidget == elem) {
				elem.removeParent();
				it.remove();
				markToRedraw();
				requestUpdateSize();
			}
		}
	}

	/**
	 * remove all sub element from the widget.
	 */
	public void subWidgetRemoveAll() {
		if (this.subWidget.isEmpty()) {
			return;
		}
		for (final Widget it : this.subWidget) {
			if (it != null) {
				it.removeParent();
			}
		}
		this.subWidget.clear();
		markToRedraw();
		requestUpdateSize();
	}

	/**
	 * remove all sub element from the widget (delayed to prevent remove in the callbback).
	 */
	public void subWidgetRemoveAllDelayed() {
		subWidgetRemoveAll();
	}

	/**
	 * Replace a old subwidget with a new one.
	 * @param oldWidget The widget to replace.
	 * @param newWidget The widget to set.
	 */
	public void subWidgetReplace(final Widget oldWidget, final Widget newWidget) {
		boolean haveChange = false;
		if (newWidget != null && newWidget != oldWidget && this.subWidget.contains(oldWidget)) {
			// a child of this container that replaces another moves to its place (it is not there twice)
			this.subWidget.removeIf(elem -> elem == newWidget);
		}
		final ListIterator<Widget> it = this.subWidget.listIterator();
		while (it.hasNext()) {
			final Widget elem = it.next();
			if (elem != oldWidget) {
				continue;
			}
			elem.removeParent();
			if (newWidget != null) {
				newWidget.setParent(this);
			}
			it.set(newWidget);
			haveChange = true;
		}
		if (!haveChange) {
			LOGGER.warn("Request replace with a wrong old widget");
			return;
		}
		markToRedraw();
		requestUpdateSize();
	}

	/**
	 * Just unlock the specify widget, this function does not remove it from the system (if you can, do nt use it ...)
	 * @param newWidget the element pointer.
	 */
	public void subWidgetUnLink(final Widget newWidget) {
		if (newWidget == null) {
			return;
		}
		final ListIterator<Widget> it = this.subWidget.listIterator();
		while (it.hasNext()) {
			final Widget elem = it.next();
			if (newWidget == elem) {
				elem.removeParent();
				it.remove();
				markToRedraw();
				requestUpdateSize();
			}
		}
	}

	@Override
	public void systemDraw(final DrawProperty displayProp) {
		if (this.propertyHide) {
			// widget is hidden ...
			return;
		}
		// local widget draw
		super.systemDraw(displayProp);
		// subwidget draw
		DrawProperty prop = displayProp;
		prop = prop.withLimit(this.origin, this.size);
		final ListIterator<Widget> it = this.subWidget.listIterator(this.subWidget.size());
		while (it.hasPrevious()) {
			final Widget elem = it.previous();
			if (elem != null) {
				elem.systemDraw(prop);
			}
		}
	}

	// ========================================================================
	// Fluent API methods
	// ========================================================================

	/**
	 * Fluent method to lock expand property.
	 * @param x lock horizontal expand
	 * @param y lock vertical expand
	 * @return this container for chaining
	 */
	public MultiContainer lockExpand(final boolean x, final boolean y) {
		setLockExpand(new Vector2b(x, y));
		return this;
	}

	@Override
	public void markToRedrawTree() {
		super.markToRedrawTree();
		for (final Widget it : this.subWidget) {
			if (it != null) {
				it.markToRedrawTree();
			}
		}
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public MultiContainer tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public MultiContainer tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public MultiContainer expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public MultiContainer expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public MultiContainer expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public MultiContainer fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public MultiContainer fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public MultiContainer fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public MultiContainer expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public MultiContainer expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public MultiContainer expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public MultiContainer gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public MultiContainer visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public MultiContainer minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public MultiContainer minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public MultiContainer minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public MultiContainer minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public MultiContainer maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public MultiContainer maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public MultiContainer maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public MultiContainer maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
		return this;
	}

	@Override
	public MultiContainer focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public MultiContainer tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public MultiContainer style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public MultiContainer disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
