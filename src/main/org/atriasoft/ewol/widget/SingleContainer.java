/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.object.EwolObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/*
 * @ingroup ewolWidgetGroup
 * the Cotainer widget is a widget that have an only one subWidget
 */
public class SingleContainer extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(SingleContainer.class);
	/** The child: read and changed by the containers of this package only (getContent() elsewhere). */
	Widget subWidget = null;

	/**
	 * Constructor
	 */
	public SingleContainer() {}
	
	/**
	 * Constructor with his child: the child gets this container as parent (and leaves the one it had).
	 * @param subWidget the child (the constructor without argument makes an empty container)
	 * @throws IllegalArgumentException when the child is null
	 */
	public SingleContainer(final Widget subWidget) {
		if (subWidget == null) {
			throw new IllegalArgumentException(getClass().getSimpleName() + "(null): give the child, or build it empty");
		}
		// not setContent(): an overridable method must not run before the subclass is built
		this.subWidget = subWidget;
		subWidget.setParent(this);
	}

	@Override
	protected void measure() {
		// call main class
		super.measure();
		// call sub classes
		if (this.subWidget != null) {
			this.subWidget.measure();
			final Vector2f min = this.subWidget.getMeasuredMinSize();
			this.minSize = Vector2f.max(this.minSize, min);
		}
		LOGGER.trace("[{}] Result min size : {}", getUid(), this.minSize);
	}

	@Override
	protected void drawWidgetTree(int level) {
		super.drawWidgetTree(level);
		level++;
		if (this.subWidget != null) {
			this.subWidget.drawWidgetTree(level);
		}
	}

	@Override
	public EwolObject findById(final String objectName) {
		final EwolObject tmpObject = super.findById(objectName);
		if (tmpObject != null) {
			return tmpObject;
		}
		if (this.subWidget != null) {
			return this.subWidget.findById(objectName);
		}
		return null;
	}

	/**
	 * get the main node widget
	 * @return the requested pointer on the node
	 */
	public Widget getContent() {
		return this.subWidget;
	}

	@Override
	public List<Widget> getChildren() {
		return this.subWidget == null ? List.of() : List.of(this.subWidget);
	}

	@Override
	public Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		if (this.subWidget != null) {
			return this.subWidget.getWidgetAtPos(pos);
		}
		return this;
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		if (this.propertyHide) {
			return;
		}
		if (this.subWidget == null) {
			return;
		}
		// one slot, the whole container: the child fills it when it grows or stretches, else keeps its natural size
		final boolean fill = this.subWidget.fillsSlot();
		this.subWidget.layoutInSlot(this.origin.add(this.offset), this.size, fill, fill, getChildAlign());
	}

	@Override
	protected void onRegenerateDisplay() {
		regenerateDisplay();
	}

	protected void regenerateDisplay() {
		if (this.subWidget != null) {
			this.subWidget.systemRegenerateDisplay();
		}
	}
	
	@Override
	protected void requestDestroyFromChild(final EwolObject child) {
		if (this.subWidget != child) {
			return;
		}
		if (this.subWidget == null) {
			return;
		}
		this.subWidget.removeParent();
		this.subWidget = null;
		requestRedraw();
	}

	@Override
	protected void setOffset(final Vector2f newVal) {
		if (this.offset.equals(newVal)) {
			return;
		}
		super.setOffset(newVal);
		// recalculate the new sise and position of sub widget ...
		onLayout();

	}

	/**
	 * Set the child: the one there was leaves (it is not destroyed), the new one leaves the container it was in.
	 * @param newWidget the child
	 * @throws IllegalArgumentException when the child is null: {@link #clearContent()} empties the container
	 */
	public void setContent(final Widget newWidget) {
		if (newWidget == null) {
			throw new IllegalArgumentException(getClass().getSimpleName() + ".setContent(null): clearContent() empties it");
		}
		if (newWidget == this.subWidget) {
			return;
		}
		if (this.subWidget != null) {
			this.subWidget.removeParent();
			this.subWidget = null;
		}
		if (newWidget != null) {
			this.subWidget = newWidget;
			newWidget.setParent(this);
		}
		requestRedraw();
		requestLayout();
	}

	/**
	 * Take the child out (it is not destroyed: it can go elsewhere); an empty container stays empty.
	 */
	public void clearContent() {
		if (this.subWidget == null) {
			return;
		}
		this.subWidget.removeParent();
		this.subWidget = null;
		requestRedraw();
		requestLayout();
	}

	@Override
	protected void systemDraw(final DrawProperty displayProp) {
		if (this.propertyHide) {
			// widget is hidden ...
			return;
		}
		super.systemDraw(displayProp);
		if (this.subWidget != null) {
			final DrawProperty prop = displayProp.withLimit(this.origin, this.size);
			this.subWidget.systemDraw(prop);
		} else {
			LOGGER.trace("[{}]       ++++++ : [null]", getUid());
		}
	}

	// ========================================================================
	// Fluent API methods
	// ========================================================================

	/**
	 * Fluent method to set the child widget.
	 * @param widget the child widget
	 * @return this container for chaining
	 */
	public SingleContainer content(final Widget widget) {
		setContent(widget);
		return this;
	}

	@Override
	public void requestRedrawTree() {
		super.requestRedrawTree();
		if (this.subWidget != null) {
			this.subWidget.requestRedrawTree();
		}
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public SingleContainer onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public SingleContainer onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public SingleContainer id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public SingleContainer tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public SingleContainer tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public SingleContainer shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public SingleContainer visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public SingleContainer grow() {
		super.grow();
		return this;
	}

	@Override
	public SingleContainer grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public SingleContainer stretch() {
		super.stretch();
		return this;
	}

	@Override
	public SingleContainer stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public SingleContainer align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public SingleContainer minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public SingleContainer minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public SingleContainer minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public SingleContainer maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public SingleContainer maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public SingleContainer maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public SingleContainer width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public SingleContainer height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public SingleContainer widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public SingleContainer heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public SingleContainer clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public SingleContainer clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public SingleContainer focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public SingleContainer tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public SingleContainer style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public SingleContainer disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
