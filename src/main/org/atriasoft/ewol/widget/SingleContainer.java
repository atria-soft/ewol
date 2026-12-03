/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.object.EwolObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/*
 * @ingroup ewolWidgetGroup
 * the Cotainer widget is a widget that have an only one subWidget
 */
public class SingleContainer extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(SingleContainer.class);
	protected Widget subWidget = null;

	/**
	 * Constructor
	 */
	public SingleContainer() {}
	
	/**
	 * Constructor with his child: the child gets this container as parent (and leaves the one it had).
	 * @param subWidget the child, null for none
	 */
	public SingleContainer(final Widget subWidget) {
		if (subWidget != null) {
			// not setSubWidget(): an overridable method must not run before the subclass is built
			this.subWidget = subWidget;
			subWidget.setParent(this);
		}
	}

	@Override
	public void calculateMinMaxSize() {
		// call main class
		super.calculateMinMaxSize();
		// call sub classes
		if (this.subWidget != null) {
			this.subWidget.calculateMinMaxSize();
			final Vector2f min = this.subWidget.getCalculateMinSize();
			this.minSize = Vector2f.max(this.minSize, min);
		}
		LOGGER.trace("[{}] Result min size : {}", getId(), this.minSize);
	}

	@Override
	public void drawWidgetTree(int level) {
		super.drawWidgetTree(level);
		level++;
		if (this.subWidget != null) {
			this.subWidget.drawWidgetTree(level);
		}
	}

	@Override
	public EwolObject getSubObjectNamed(final String objectName) {
		final EwolObject tmpObject = super.getSubObjectNamed(objectName);
		if (tmpObject != null) {
			return tmpObject;
		}
		if (this.subWidget != null) {
			return this.subWidget.getSubObjectNamed(objectName);
		}
		return null;
	}

	/**
	 * get the main node widget
	 * @return the requested pointer on the node
	 */
	@JsonIgnore
	public Widget getSubWidget() {
		return this.subWidget;
	}

	@Override
	public List<Widget> getChildWidgets() {
		return this.subWidget == null ? List.of() : List.of(this.subWidget);
	}

	/**
	 * Jackson XML deserialization: capture any unknown element as the child widget.
	 * Widget types appear as XML elements whose names are the widget type.
	 */
	@JsonAnySetter
	public void setChildWidget(final String name, final Widget widget) {
		if (widget != null) {
			setSubWidget(widget);
		}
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

	//	@Override
	//	public boolean loadXML(final XmlElement node) {
	//		if (node == null) {
	//			return false;
	//		}
	//		// parse generic properties:
	//		super.loadXML(node);
	//		// remove previous element:
	//		subWidgetRemove();
	//		// parse all the elements:
	//		for (XmlNode it : node.getNodes()) {
	//			if (!it.isElement()) {
	//				// trash here all that is not element
	//				continue;
	//			}
	//			XmlElement pNode = it.toElement();
	//			String widgetName = pNode.getValue();
	//			LOGGER.trace("[" + getId() + "] t=" + getClass().getCanonicalName() + " Load node name : '" + widgetName + "'");
	//			if (!getWidgetManager().exist(widgetName)) {
	//				LOGGER.error("Unknown basic node='" + widgetName + "' not in : [" + getWidgetManager().list() + "]");
	//				continue;
	//			}
	//			if (getSubWidget() != null) {
	//				LOGGER.error("Can only have one subWidget ??? node='" + widgetName + "'");
	//				continue;
	//			}
	//			LOGGER.debug("try to create subwidget : '" + widgetName + "'");
	//			Widget tmpWidget = getWidgetManager().create(widgetName, pNode);
	//			if (tmpWidget == null) {
	//				LOGGER.error("Can not create the widget : '" + widgetName + "'");
	//				continue;
	//			}
	//			// add widget :
	//			setSubWidget(tmpWidget);
	//			if (!tmpWidget.loadXML(pNode)) {
	//				LOGGER.error("can not load widget properties : '" + widgetName + "'");
	//				return false;
	//			}
	//		}
	//		if (node.getNodes().size() != 0 && this.subWidget == null) {
	//			LOGGER.warn("Load container with no data inside");
	//		}
	//		return true;
	//	}

	@Override
	public void onChangeSize() {
		super.onChangeSize();
		if (this.propertyHide) {
			return;
		}
		if (this.subWidget == null) {
			return;
		}
		Vector2f origin = this.origin.add(this.offset);
		final Vector2f minSize = this.subWidget.getCalculateMinSize();
		final Vector2b expand = this.subWidget.getExpand();
		origin = origin.add(this.propertyGravity.gravityGenerateDelta(minSize.less(this.size)));
		this.subWidget.setOrigin(origin);
		this.subWidget.setSize(this.size);
		this.subWidget.onChangeSize();
	}

	@Override
	public void onRegenerateDisplay() {
		regenerateDisplay();
	}

	public void regenerateDisplay() {
		if (this.subWidget != null) {
			this.subWidget.systemRegenerateDisplay();
		}
	}
	
	@Override
	public void requestDestroyFromChild(final EwolObject child) {
		if (this.subWidget != child) {
			return;
		}
		if (this.subWidget == null) {
			return;
		}
		this.subWidget.removeParent();
		this.subWidget = null;
		markToRedraw();
	}

	@Override
	public void setOffset(final Vector2f newVal) {
		if (this.offset.equals(newVal)) {
			return;
		}
		super.setOffset(newVal);
		// recalculate the new sise and position of sub widget ...
		onChangeSize();

	}

	/**
	 * set the subWidget node widget.
	 * @param newWidget The widget to add, null to remove the one there is.
	 */
	public void setSubWidget(final Widget newWidget) {
		if (newWidget == null) {
			subWidgetRemove();
			return;
		}
		subWidgetRemove();
		this.subWidget = newWidget;
		if (this.subWidget != null) {
			this.subWidget.setParent(this);
		}
		markToRedraw();
		requestUpdateSize();
	}

	/**
	 * remove the subWidget node (async).
	 */
	public void subWidgetRemove() {
		if (this.subWidget != null) {
			this.subWidget.removeParent();
			this.subWidget = null;
			markToRedraw();
			requestUpdateSize();
		}
	}

	/**
	 * Replace a old subwidget with a new one.
	 * @param oldWidget The widget to replace.
	 * @param newWidget The widget to set.
	 */
	public void subWidgetReplace(final Widget oldWidget, final Widget newWidget) {
		if (this.subWidget != oldWidget) {
			LOGGER.warn("Request replace with a wrong old widget");
			return;
		}
		this.subWidget.removeParent();
		this.subWidget = newWidget;
		if (this.subWidget != null) {
			this.subWidget.setParent(this);
		}
		markToRedraw();
		requestUpdateSize();
	}

	/**
	 * Unlink the subwidget Node.
	 */
	public void subWidgetUnLink() {
		if (this.subWidget != null) {
			this.subWidget.removeParent();
		}
		this.subWidget = null;
	}

	@Override
	public void systemDraw(final DrawProperty displayProp) {
		if (this.propertyHide) {
			// widget is hidden ...
			return;
		}
		super.systemDraw(displayProp);
		if (this.subWidget != null) {
			final DrawProperty prop = displayProp.withLimit(this.origin, this.size);
			this.subWidget.systemDraw(prop);
		} else {
			LOGGER.trace("[{}]       ++++++ : [null]", getId());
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
	public SingleContainer child(final Widget widget) {
		setSubWidget(widget);
		return this;
	}

	@Override
	public void markToRedrawTree() {
		super.markToRedrawTree();
		if (this.subWidget != null) {
			this.subWidget.markToRedrawTree();
		}
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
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
	public SingleContainer expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public SingleContainer expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public SingleContainer expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public SingleContainer fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public SingleContainer fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public SingleContainer fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public SingleContainer expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public SingleContainer expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public SingleContainer expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public SingleContainer gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public SingleContainer visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public SingleContainer minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public SingleContainer minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public SingleContainer minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public SingleContainer minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public SingleContainer maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public SingleContainer maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public SingleContainer maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public SingleContainer maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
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
