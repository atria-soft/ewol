/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.List;
import java.util.function.Consumer;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A split pane widget that divides its space between two child widgets
 * with a draggable separator to resize them dynamically.
 */
public class SplitPane extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(SplitPane.class);

	public enum Orientation {
		HORIZONTAL,
		VERTICAL
	}

	/** The user dragged the separator (never a setter): the new split position, 0 to 1. */
	public static final WidgetEvent<Float> CHANGE = WidgetEvent.of(SplitPane.class, "CHANGE");

	protected Widget firstWidget = null;
	protected Widget secondWidget = null;

	protected Orientation propertyOrientation = Orientation.HORIZONTAL;
	protected float propertySplitPosition = 0.5f;
	protected float propertySeparatorSize = 8.0f;
	protected float propertyMinFirstSize = 50.0f;
	protected float propertyMinSecondSize = 50.0f;

	// Separator colors: the theme's "SplitPane" style (separator, separator-hover, separator-drag)

	protected CompositingDrawing drawing = new CompositingGC();

	private boolean isDragging = false;
	private boolean isHovering = false;
	private float dragStartPos = 0.0f;
	private float dragStartSplit = 0.0f;

	public SplitPane() {
		setMouseLimit(1);
		// it shares out the room it has: like a list or a scroll view, it grows and stretches by default
		this.propertyGrow = 1.0f;
		this.propertyStretch = true;
	}

	public SplitPane(final Orientation orientation) {
		this();
		this.propertyOrientation = orientation;
	}

	@Override
	public void calculateMinMaxSize() {
		super.calculateMinMaxSize();

		Vector2f minFirst = Vector2f.ZERO;
		Vector2f minSecond = Vector2f.ZERO;

		if (this.firstWidget != null) {
			this.firstWidget.calculateMinMaxSize();
			minFirst = this.firstWidget.getCalculateMinSize();
		}
		if (this.secondWidget != null) {
			this.secondWidget.calculateMinMaxSize();
			minSecond = this.secondWidget.getCalculateMinSize();
		}

		if (this.propertyOrientation == Orientation.HORIZONTAL) {
			this.minSize = new Vector2f(
				minFirst.x() + minSecond.x() + separatorPx(),
				Math.max(minFirst.y(), minSecond.y())
			);
		} else {
			this.minSize = new Vector2f(
				Math.max(minFirst.x(), minSecond.x()),
				minFirst.y() + minSecond.y() + separatorPx()
			);
		}

		LOGGER.trace("[{}] Result min size : {}", getId(), this.minSize);
	}

	@Override
	public void drawWidgetTree(int level) {
		super.drawWidgetTree(level);
		level++;
		if (this.firstWidget != null) {
			this.firstWidget.drawWidgetTree(level);
		}
		if (this.secondWidget != null) {
			this.secondWidget.drawWidgetTree(level);
		}
	}

	@Override
	public EwolObject getSubObjectNamed(final String objectName) {
		EwolObject tmpObject = super.getSubObjectNamed(objectName);
		if (tmpObject != null) {
			return tmpObject;
		}
		if (this.firstWidget != null) {
			tmpObject = this.firstWidget.getSubObjectNamed(objectName);
			if (tmpObject != null) {
				return tmpObject;
			}
		}
		if (this.secondWidget != null) {
			return this.secondWidget.getSubObjectNamed(objectName);
		}
		return null;
	}

	@Override
	public Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}

		// Check if position is on separator
		if (isOnSeparator(pos)) {
			return this;
		}

		// Check first widget
		if (this.firstWidget != null) {
			final Vector2f tmpSize = this.firstWidget.getSize();
			final Vector2f tmpOrigin = this.firstWidget.getOrigin();
			if (pos.x() >= tmpOrigin.x() && pos.x() <= tmpOrigin.x() + tmpSize.x()
					&& pos.y() >= tmpOrigin.y() && pos.y() <= tmpOrigin.y() + tmpSize.y()) {
				final Widget result = this.firstWidget.getWidgetAtPos(pos);
				if (result != null) {
					return result;
				}
			}
		}

		// Check second widget
		if (this.secondWidget != null) {
			final Vector2f tmpSize = this.secondWidget.getSize();
			final Vector2f tmpOrigin = this.secondWidget.getOrigin();
			if (pos.x() >= tmpOrigin.x() && pos.x() <= tmpOrigin.x() + tmpSize.x()
					&& pos.y() >= tmpOrigin.y() && pos.y() <= tmpOrigin.y() + tmpSize.y()) {
				final Widget result = this.secondWidget.getWidgetAtPos(pos);
				if (result != null) {
					return result;
				}
			}
		}
		return this;
	}

	private boolean isOnSeparator(final Vector2f pos) {
		final Vector2f relPos = pos.less(this.origin);
		final float separatorPos = getSeparatorPosition();

		if (this.propertyOrientation == Orientation.HORIZONTAL) {
			return relPos.x() >= separatorPos && relPos.x() <= separatorPos + separatorPx();
		} else {
			return relPos.y() >= separatorPos && relPos.y() <= separatorPos + separatorPx();
		}
	}

	/** The separator's thickness in pixels of the screen. */
	private float separatorPx() {
		return px(this.propertySeparatorSize);
	}

	private float getSeparatorPosition() {
		if (this.propertyOrientation == Orientation.HORIZONTAL) {
			return (this.size.x() - separatorPx()) * this.propertySplitPosition;
		} else {
			return (this.size.y() - separatorPx()) * this.propertySplitPosition;
		}
	}

	@Override
	public void onChangeSize() {
		super.onChangeSize();

		final float separatorPos = getSeparatorPosition();
		final Vector2f start = this.origin.add(this.offset);
		final Vector2f firstSize;
		final Vector2f secondOrigin;
		final Vector2f secondSize;
		if (this.propertyOrientation == Orientation.HORIZONTAL) {
			// First widget on the left, the second on the right
			final float secondX = separatorPos + separatorPx();
			firstSize = new Vector2f(separatorPos, this.size.y());
			secondOrigin = start.add(secondX, 0);
			secondSize = new Vector2f(this.size.x() - secondX, this.size.y());
		} else {
			// First widget at the bottom, the second at the top
			final float secondY = separatorPos + separatorPx();
			firstSize = new Vector2f(this.size.x(), separatorPos);
			secondOrigin = start.add(0, secondY);
			secondSize = new Vector2f(this.size.x(), this.size.y() - secondY);
		}
		// each pane is a slot: a child that grows or stretches fills it, the others sit in it by their alignment
		if (this.firstWidget != null) {
			final boolean fill = this.firstWidget.fillsSlot();
			this.firstWidget.layoutInSlot(start, firstSize, fill, fill, getChildAlign());
			this.firstWidget.markToRedraw();
		}
		if (this.secondWidget != null) {
			final boolean fill = this.secondWidget.fillsSlot();
			this.secondWidget.layoutInSlot(secondOrigin, secondSize, fill, fill, getChildAlign());
			this.secondWidget.markToRedraw();
		}

		markToRedraw();
	}

	@Override
	protected void onDraw() {
		this.drawing.draw();
	}

	@Override
	public void onRegenerateDisplay() {
		// Always regenerate sub-widgets first
		if (this.firstWidget != null) {
			this.firstWidget.systemRegenerateDisplay();
		}
		if (this.secondWidget != null) {
			this.secondWidget.systemRegenerateDisplay();
		}

		if (!needRedraw()) {
			return;
		}

		this.drawing.clear();

		// Draw separator
		final Style style = getStyle();
		final int state = getStyleState();
		Color separatorColor = style.color("separator", state, Color.GRAY);
		if (this.isDragging) {
			separatorColor = style.color("separator-drag", state, separatorColor);
		} else if (this.isHovering) {
			separatorColor = style.color("separator-hover", state, separatorColor);
		}

		this.drawing.setColor(separatorColor);

		// The whole separator takes the mouse; the theme may draw only a line in its middle
		// ("separator-line"), wider when the mouse is on it ("separator-line-active").
		final float lineWidth = style.number("separator-line", state, this.propertySeparatorSize);
		final float line = Math.min(separatorPx(), px(this.isDragging || this.isHovering
				? style.number("separator-line-active", state, lineWidth)
				: lineWidth));
		final float separatorPos = getSeparatorPosition() + (float) Math.floor((separatorPx() - line) * 0.5f);

		if (this.propertyOrientation == Orientation.HORIZONTAL) {
			this.drawing.setPos(new Vector2f(separatorPos, 0));
			this.drawing.rectangleWidth(new Vector2f(line, this.size.y()));
		} else {
			this.drawing.setPos(new Vector2f(0, separatorPos));
			this.drawing.rectangleWidth(new Vector2f(this.size.x(), line));
		}

		this.drawing.flush();
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f relPos = relativePosition(new Vector2f(event.pos().x(), event.pos().y()));
		final boolean onSeparator = isOnSeparator(event.pos());

		if (event.inputId() == 1) {
			if (event.status() == KeyStatus.down && onSeparator) {
				this.isDragging = true;
				if (this.propertyOrientation == Orientation.HORIZONTAL) {
					this.dragStartPos = event.pos().x();
				} else {
					this.dragStartPos = event.pos().y();
				}
				this.dragStartSplit = this.propertySplitPosition;
				markToRedraw();
				return true;
			} else if (event.status() == KeyStatus.up && this.isDragging) {
				this.isDragging = false;
				markToRedraw();
				return true;
			} else if (event.status() == KeyStatus.move && this.isDragging) {
				float currentPos;
				float totalSize;

				if (this.propertyOrientation == Orientation.HORIZONTAL) {
					currentPos = event.pos().x();
					totalSize = this.size.x() - separatorPx();
				} else {
					currentPos = event.pos().y();
					totalSize = this.size.y() - separatorPx();
				}

				if (totalSize > 0) {
					final float delta = currentPos - this.dragStartPos;
					float newSplit = this.dragStartSplit + delta / totalSize;

					// Apply minimum size constraints
					final float minFirstRatio = px(this.propertyMinFirstSize) / totalSize;
					final float minSecondRatio = px(this.propertyMinSecondSize) / totalSize;

					newSplit = FMath.avg(minFirstRatio, newSplit, 1.0f - minSecondRatio);

					if (Math.abs(newSplit - this.propertySplitPosition) > 0.001f) {
						this.propertySplitPosition = newSplit;
						emit(CHANGE, this.propertySplitPosition);
						onChangeSize();
					}
				}
				return true;
			} else if (event.status() == KeyStatus.move && !this.isDragging) {
				final boolean wasHovering = this.isHovering;
				this.isHovering = onSeparator;
				if (wasHovering != this.isHovering) {
					markToRedraw();
				}
			}
		}

		return false;
	}

	@Override
	public void requestDestroyFromChild(final EwolObject child) {
		if (this.firstWidget == child) {
			if (this.firstWidget != null) {
				this.firstWidget.removeParent();
				this.firstWidget = null;
				markToRedraw();
			}
		}
		if (this.secondWidget == child) {
			if (this.secondWidget != null) {
				this.secondWidget.removeParent();
				this.secondWidget = null;
				markToRedraw();
			}
		}
	}

	@Override
	public void setOffset(final Vector2f newVal) {
		if (this.offset.equals(newVal)) {
			return;
		}
		super.setOffset(newVal);
		onChangeSize();
	}

	@Override
	public void systemDraw(final DrawProperty displayProp) {
		if (this.propertyHide) {
			return;
		}
		super.systemDraw(displayProp);

		final DrawProperty prop = displayProp.withLimit(this.origin, this.size);

		if (this.firstWidget != null) {
			this.firstWidget.systemDraw(prop);
		}
		if (this.secondWidget != null) {
			this.secondWidget.systemDraw(prop);
		}
	}

	// ========================================================================
	// Property getters and setters
	// ========================================================================

	@JsonProperty("orientation")
	@JacksonXmlProperty(isAttribute = true, localName = "orientation")
	public Orientation getOrientation() {
		return this.propertyOrientation;
	}

	public void setOrientation(final Orientation orientation) {
		if (this.propertyOrientation == orientation) {
			return;
		}
		this.propertyOrientation = orientation;
		markToRedraw();
		requestUpdateSize();
	}

	@JsonProperty("split-position")
	@JacksonXmlProperty(isAttribute = true, localName = "split-position")
	public float getSplitPosition() {
		return this.propertySplitPosition;
	}

	/**
	 * Set the place of the separator, from the code ({@link #CHANGE} is not emitted).
	 * @param position the share of the first pane, 0 to 1 (clamped)
	 */
	public void setSplitPosition(final float position) {
		final float clamped = FMath.avg(0.0f, position, 1.0f);
		if (Math.abs(this.propertySplitPosition - clamped) < 0.001f) {
			return;
		}
		this.propertySplitPosition = clamped;
		markToRedraw();
		requestUpdateSize();
	}

	@JsonProperty("separator-size")
	@JacksonXmlProperty(isAttribute = true, localName = "separator-size")
	public float getSeparatorSize() {
		return this.propertySeparatorSize;
	}

	public void setSeparatorSize(final float size) {
		if (this.propertySeparatorSize == size) {
			return;
		}
		this.propertySeparatorSize = Math.max(1.0f, size);
		markToRedraw();
		requestUpdateSize();
	}

	@JsonProperty("min-first-size")
	@JacksonXmlProperty(isAttribute = true, localName = "min-first-size")
	public float getMinFirstSize() {
		return this.propertyMinFirstSize;
	}

	public void setMinFirstSize(final float size) {
		if (this.propertyMinFirstSize == size) {
			return;
		}
		this.propertyMinFirstSize = Math.max(0.0f, size);
	}

	@JsonProperty("min-second-size")
	@JacksonXmlProperty(isAttribute = true, localName = "min-second-size")
	public float getMinSecondSize() {
		return this.propertyMinSecondSize;
	}

	public void setMinSecondSize(final float size) {
		if (this.propertyMinSecondSize == size) {
			return;
		}
		this.propertyMinSecondSize = Math.max(0.0f, size);
	}

	/**
	 * Get the list of sub-widgets for XML parsing.
	 * Returns a list containing firstWidget and secondWidget (if set).
	 * @return list of child widgets
	 */
	@JsonProperty
	@JacksonXmlElementWrapper(useWrapping = false)
	public List<Widget> getSubWidgets() {
		if (this.firstWidget != null && this.secondWidget != null) {
			return List.of(this.firstWidget, this.secondWidget);
		} else if (this.firstWidget != null) {
			return List.of(this.firstWidget);
		} else if (this.secondWidget != null) {
			return List.of(this.secondWidget);
		}
		return List.of();
	}

	@Override
	public List<Widget> getChildWidgets() {
		return getSubWidgets();
	}

	/**
	 * Set the sub-widgets from XML parsing.
	 * The first widget in the list becomes the first widget,
	 * the second becomes the second widget.
	 * @param widgets list of widgets to add
	 */
	public void setSubWidgets(final List<Widget> widgets) {
		if (widgets == null || widgets.isEmpty()) {
			return;
		}
		if (widgets.size() >= 1) {
			setFirstWidget(widgets.get(0));
		}
		if (widgets.size() >= 2) {
			setSecondWidget(widgets.get(1));
		}
	}

	public Widget getFirstWidget() {
		return this.firstWidget;
	}

	public void setFirstWidget(final Widget widget) {
		if (widget != null && widget == this.secondWidget) {
			// moved from the other side: it is in one place
			this.secondWidget = null;
		}
		if (this.firstWidget != null && this.firstWidget != widget) {
			this.firstWidget.removeParent();
		}
		this.firstWidget = widget;
		if (this.firstWidget != null) {
			this.firstWidget.setParent(this);
		}
		markToRedraw();
		requestUpdateSize();
	}

	public Widget getSecondWidget() {
		return this.secondWidget;
	}

	public void setSecondWidget(final Widget widget) {
		if (widget != null && widget == this.firstWidget) {
			// moved from the other side: it is in one place
			this.firstWidget = null;
		}
		if (this.secondWidget != null && this.secondWidget != widget) {
			this.secondWidget.removeParent();
		}
		this.secondWidget = widget;
		if (this.secondWidget != null) {
			this.secondWidget.setParent(this);
		}
		markToRedraw();
		requestUpdateSize();
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a horizontal split pane.
	 * @return a new horizontal SplitPane
	 */
	public static SplitPane horizontal() {
		return new SplitPane(Orientation.HORIZONTAL);
	}

	/**
	 * Create a vertical split pane.
	 * @return a new vertical SplitPane
	 */
	public static SplitPane vertical() {
		return new SplitPane(Orientation.VERTICAL);
	}

	/**
	 * Create a new SplitPane with default settings.
	 * @return a new SplitPane
	 */
	public static SplitPane create() {
		return new SplitPane();
	}

	/**
	 * Fluent method to set orientation.
	 * @param orientation the orientation
	 * @return this split pane for chaining
	 */
	public SplitPane orientation(final Orientation orientation) {
		setOrientation(orientation);
		return this;
	}

	/**
	 * Fluent method to set split position.
	 * @param position the split position (0.0 to 1.0)
	 * @return this split pane for chaining
	 */
	public SplitPane splitPosition(final float position) {
		setSplitPosition(position);
		return this;
	}

	/**
	 * Fluent method to set separator size.
	 * @param size the separator size in pixels
	 * @return this split pane for chaining
	 */
	public SplitPane separatorSize(final float size) {
		setSeparatorSize(size);
		return this;
	}

	/**
	 * Fluent method to set minimum sizes.
	 * @param minFirst minimum size for first widget
	 * @param minSecond minimum size for second widget
	 * @return this split pane for chaining
	 */
	public SplitPane minSizes(final float minFirst, final float minSecond) {
		setMinFirstSize(minFirst);
		setMinSecondSize(minSecond);
		return this;
	}

	/**
	 * Fluent method to set the first (left/bottom) widget.
	 * @param widget the first widget
	 * @return this split pane for chaining
	 */
	public SplitPane first(final Widget widget) {
		setFirstWidget(widget);
		return this;
	}

	/**
	 * Fluent method to set the second (right/top) widget.
	 * @param widget the second widget
	 * @return this split pane for chaining
	 */
	public SplitPane second(final Widget widget) {
		setSecondWidget(widget);
		return this;
	}

	/**
	 * Fluent method to set left widget (alias for first in horizontal mode).
	 * @param widget the left widget
	 * @return this split pane for chaining
	 */
	public SplitPane left(final Widget widget) {
		return first(widget);
	}

	/**
	 * Fluent method to set right widget (alias for second in horizontal mode).
	 * @param widget the right widget
	 * @return this split pane for chaining
	 */
	public SplitPane right(final Widget widget) {
		return second(widget);
	}

	/**
	 * Fluent method to set bottom widget (alias for first in vertical mode).
	 * @param widget the bottom widget
	 * @return this split pane for chaining
	 */
	public SplitPane bottom(final Widget widget) {
		return first(widget);
	}

	/**
	 * Fluent method to set top widget (alias for second in vertical mode).
	 * @param widget the top widget
	 * @return this split pane for chaining
	 */
	public SplitPane top(final Widget widget) {
		return second(widget);
	}

	/**
	 * Add a listener of {@link #CHANGE}, called for each move of the separator by the user, with the new position (0 to
	 * 1). It lives as long as the widget, with nothing to keep; {@code subscribe(CHANGE, listener)} returns a
	 * subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public SplitPane onChange(final Consumer<Float> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	@Override
	public void markToRedrawTree() {
		super.markToRedrawTree();
		if (this.firstWidget != null) {
			this.firstWidget.markToRedrawTree();
		}
		if (this.secondWidget != null) {
			this.secondWidget.markToRedrawTree();
		}
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public SplitPane onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public SplitPane onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public SplitPane tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public SplitPane tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public SplitPane shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public SplitPane visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public SplitPane grow() {
		super.grow();
		return this;
	}

	@Override
	public SplitPane grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public SplitPane stretch() {
		super.stretch();
		return this;
	}

	@Override
	public SplitPane stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public SplitPane align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public SplitPane minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public SplitPane minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public SplitPane minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public SplitPane maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public SplitPane maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public SplitPane maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public SplitPane width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public SplitPane height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public SplitPane widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public SplitPane heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public SplitPane clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public SplitPane clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public SplitPane focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public SplitPane tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public SplitPane style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public SplitPane disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
