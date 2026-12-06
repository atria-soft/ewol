/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Two panes and a bar between them that the user drags.
 * <pre>{@code
 * SplitPane.horizontal().first(tree).second(editor).splitPosition(0.3f)   // 0..1: where the bar is
 *         .onChange(position -> settings.setSplit(position));           // the user dragged it
 * }</pre>
 * <p>It grows and stretches by default; {@code SplitPane.vertical()} puts the panes one over the other.</p>
 */
public final class SplitPane extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(SplitPane.class);

	/** What an arrow key moves the separator by, in logical pixels. */
	static final int KEY_STEP = 16;

	public enum Orientation {
		HORIZONTAL,
		VERTICAL
	}

	/** The user dragged the separator (never a setter): the new split position, 0 to 1. */
	public static final WidgetEvent<Float> CHANGE = WidgetEvent.of(SplitPane.class, "CHANGE");

	private Widget firstWidget = null;
	private Widget secondWidget = null;

	private Orientation propertyOrientation = Orientation.HORIZONTAL;
	private float propertySplitPosition = 0.5f;
	private float propertySeparatorSize = 8.0f;
	private float propertyMinFirstSize = 50.0f;
	private float propertyMinSecondSize = 50.0f;

	// Separator colors: the theme's "SplitPane" style (separator, separator-hover, separator-drag)

	private CompositingDrawing drawing = new CompositingGC();

	private boolean isDragging = false;
	private boolean isHovering = false;
	private float dragStartPos = 0.0f;
	private float dragStartSplit = 0.0f;

	public SplitPane() {
		setMaxClickCount(1);
		// the keys move the separator (Tab reaches it, a click on it too)
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		setKeyboardRepeat(true);
		// it shares out the room it has: like a list or a scroll view, it grows and stretches by default
		this.propertyGrow = 1.0f;
		this.propertyStretch = true;
	}

	public SplitPane(final Orientation orientation) {
		this();
		this.propertyOrientation = orientation;
	}

	@Override
	protected void measure() {
		super.measure();

		Vector2f minFirst = Vector2f.ZERO;
		Vector2f minSecond = Vector2f.ZERO;

		if (this.firstWidget != null) {
			this.firstWidget.measure();
			minFirst = this.firstWidget.getMeasuredMinSize();
		}
		if (this.secondWidget != null) {
			this.secondWidget.measure();
			minSecond = this.secondWidget.getMeasuredMinSize();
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

		LOGGER.trace("[{}] Result min size : {}", getUid(), this.minSize);
	}

	@Override
	protected void drawWidgetTree(final int level) {
		super.drawWidgetTree(level);
		if (this.firstWidget != null) {
			this.firstWidget.drawWidgetTree(level + 1);
		}
		if (this.secondWidget != null) {
			this.secondWidget.drawWidgetTree(level + 1);
		}
	}

	@Override
	public EwolObject findById(final String objectName) {
		EwolObject tmpObject = super.findById(objectName);
		if (tmpObject != null) {
			return tmpObject;
		}
		if (this.firstWidget != null) {
			tmpObject = this.firstWidget.findById(objectName);
			if (tmpObject != null) {
				return tmpObject;
			}
		}
		if (this.secondWidget != null) {
			return this.secondWidget.findById(objectName);
		}
		return null;
	}

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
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
	protected void onLayout() {
		super.onLayout();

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
			this.firstWidget.requestRedraw();
		}
		if (this.secondWidget != null) {
			final boolean fill = this.secondWidget.fillsSlot();
			this.secondWidget.layoutInSlot(secondOrigin, secondSize, fill, fill, getChildAlign());
			this.secondWidget.requestRedraw();
		}

		requestRedraw();
	}

	@Override
	protected void onDraw() {
		this.drawing.draw();
	}

	@Override
	protected void onRegenerateDisplay() {
		// Always regenerate sub-widgets first
		if (this.firstWidget != null) {
			this.firstWidget.systemRegenerateDisplay();
		}
		if (this.secondWidget != null) {
			this.secondWidget.systemRegenerateDisplay();
		}

		if (!consumeRedraw()) {
			return;
		}

		this.drawing.clear();

		// Draw separator
		final Style style = getStyle();
		final int state = getStyleState();
		Color separatorColor = style.color("separator", state, Color.GRAY);
		if (this.isDragging) {
			separatorColor = style.color("separator-drag", state, separatorColor);
		} else if (this.isHovering || isFocusRingShown()) {
			separatorColor = style.color("separator-hover", state, separatorColor);
		}

		this.drawing.setColor(separatorColor);

		// The whole separator takes the mouse; the theme may draw only a line in its middle
		// ("separator-line"), wider when the mouse is on it ("separator-line-active").
		final float lineWidth = style.number("separator-line", state, this.propertySeparatorSize);
		final float line = Math.min(separatorPx(), px(this.isDragging || this.isHovering || isFocusRingShown()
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

	/**
	 * The user moves the separator (the mouse or a key): within the least size of each pane, and {@link #CHANGE} is emitted
	 * when it did move.
	 * @param wanted the share of the first pane wanted, 0 to 1
	 * @param totalSize the room the two panes share, in pixels of the screen
	 */
	private void moveByUser(final float wanted, final float totalSize) {
		final float minFirstRatio = px(this.propertyMinFirstSize) / totalSize;
		final float minSecondRatio = px(this.propertyMinSecondSize) / totalSize;
		final float newSplit = FMath.avg(minFirstRatio, wanted, 1.0f - minSecondRatio);
		if (Math.abs(newSplit - this.propertySplitPosition) > 0.001f) {
			this.propertySplitPosition = newSplit;
			emit(CHANGE, this.propertySplitPosition);
			onLayout();
		}
	}

	/** The separator is a double arrow over the bar, and stays one while it is dragged wherever the pointer goes. */
	@Override
	protected Cursor getCursorAt(final Vector2f pos) {
		if (!isDisabled() && (this.isDragging || isOnSeparator(pos))) {
			return this.propertyOrientation == Orientation.HORIZONTAL ? Cursor.resizeColumn : Cursor.resizeRow;
		}
		return super.getCursorAt(pos);
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	@Override
	protected void onGetFocus() {
		requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		requestRedraw();
	}

	/**
	 * With the focus (Tab, or a click on the bar): the arrow keys along the axis of the bar (Left and Right for side by side
	 * panes, Up and Down for stacked ones) move it by {@value #KEY_STEP} logical pixels, Page Up and Page Down by ten times
	 * that, Home and End go to the least share of the first pane and to the most. {@link #CHANGE} is emitted as for the
	 * mouse. The keys follow what the eye sees: Left and Right move a bar of side by side panes to the left and to the right,
	 * Up and Down move a bar of stacked panes up and down on the screen (Page Up is Left or Up, Page Down is Right or Down).
	 * The first pane of stacked panes is the lower one, so Home is the bar at the bottom and End the bar at the top.
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		// the keys of a widget inside a pane pass through here first: only the bar's own focus moves it
		if (event.status() != KeyStatus.down || isDisabled() || !isFocused()) {
			return false;
		}
		final boolean horizontal = this.propertyOrientation == Orientation.HORIZONTAL;
		final float totalSize = (horizontal ? this.size.x() : this.size.y()) - separatorPx();
		if (totalSize <= 0.0f) {
			return false;
		}
		final float step = px(KEY_STEP) / totalSize;
		switch (event.type()) {
			case LEFT:
				return horizontal && keyMove(-step, totalSize);
			case RIGHT:
				return horizontal && keyMove(step, totalSize);
			// stacked panes: the first one is at the bottom (y goes up), so the bar goes up as its share grows
			case UP:
				return !horizontal && keyMove(step, totalSize);
			case DOWN:
				return !horizontal && keyMove(-step, totalSize);
			case PAGE_UP:
				return keyMove(horizontal ? -step * 10.0f : step * 10.0f, totalSize);
			case PAGE_DOWN:
				return keyMove(horizontal ? step * 10.0f : -step * 10.0f, totalSize);
			case START:
				return keyMove(-1.0f, totalSize);
			case END:
				return keyMove(1.0f, totalSize);
			default:
				return false;
		}
	}

	private boolean keyMove(final float change, final float totalSize) {
		moveByUser(this.propertySplitPosition + change, totalSize);
		return true;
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
				requestRedraw();
				return true;
			} else if (event.status() == KeyStatus.up && this.isDragging) {
				this.isDragging = false;
				requestRedraw();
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
					moveByUser(this.dragStartSplit + delta / totalSize, totalSize);
				}
				return true;
			} else if (event.status() == KeyStatus.move && !this.isDragging) {
				final boolean wasHovering = this.isHovering;
				this.isHovering = onSeparator;
				if (wasHovering != this.isHovering) {
					requestRedraw();
				}
			}
		}

		return false;
	}

	@Override
	protected void requestDestroyFromChild(final EwolObject child) {
		if (this.firstWidget == child) {
			if (this.firstWidget != null) {
				this.firstWidget.removeParent();
				this.firstWidget = null;
				requestRedraw();
			}
		}
		if (this.secondWidget == child) {
			if (this.secondWidget != null) {
				this.secondWidget.removeParent();
				this.secondWidget = null;
				requestRedraw();
			}
		}
	}

	@Override
	protected void setOffset(final Vector2f newVal) {
		if (this.offset.equals(newVal)) {
			return;
		}
		super.setOffset(newVal);
		onLayout();
	}

	@Override
	protected void systemDraw(final DrawProperty displayProp) {
		if (this.propertyHide) {
			return;
		}
		super.systemDraw(displayProp);

		final DrawProperty prop = clipOf(displayProp);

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

	public Orientation getOrientation() {
		return this.propertyOrientation;
	}

	public void setOrientation(final Orientation orientation) {
		if (this.propertyOrientation == orientation) {
			return;
		}
		this.propertyOrientation = orientation;
		requestRedraw();
		requestLayout();
	}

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
		requestRedraw();
		requestLayout();
	}

	public float getSeparatorSize() {
		return this.propertySeparatorSize;
	}

	public void setSeparatorSize(final float size) {
		if (this.propertySeparatorSize == size) {
			return;
		}
		this.propertySeparatorSize = Math.max(1.0f, size);
		requestRedraw();
		requestLayout();
	}

	public float getMinFirstSize() {
		return this.propertyMinFirstSize;
	}

	public void setMinFirstSize(final float size) {
		if (this.propertyMinFirstSize == size) {
			return;
		}
		this.propertyMinFirstSize = Math.max(0.0f, size);
	}

	public float getMinSecondSize() {
		return this.propertyMinSecondSize;
	}

	public void setMinSecondSize(final float size) {
		if (this.propertyMinSecondSize == size) {
			return;
		}
		this.propertyMinSecondSize = Math.max(0.0f, size);
	}

	@Override
	public List<Widget> getChildren() {
		if (this.firstWidget != null && this.secondWidget != null) {
			return List.of(this.firstWidget, this.secondWidget);
		} else if (this.firstWidget != null) {
			return List.of(this.firstWidget);
		} else if (this.secondWidget != null) {
			return List.of(this.secondWidget);
		}
		return List.of();
	}

	public Widget getFirst() {
		return this.firstWidget;
	}

	public void setFirst(final Widget widget) {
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
		requestRedraw();
		requestLayout();
	}

	public Widget getSecond() {
		return this.secondWidget;
	}

	public void setSecond(final Widget widget) {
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
		requestRedraw();
		requestLayout();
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
		setFirst(widget);
		return this;
	}

	/**
	 * Fluent method to set the second (right/top) widget.
	 * @param widget the second widget
	 * @return this split pane for chaining
	 */
	public SplitPane second(final Widget widget) {
		setSecond(widget);
		return this;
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
	public void requestRedrawTree() {
		super.requestRedrawTree();
		if (this.firstWidget != null) {
			this.firstWidget.requestRedrawTree();
		}
		if (this.secondWidget != null) {
			this.secondWidget.requestRedrawTree();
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
	public SplitPane id(final String id) {
		super.id(id);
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

	@Override
	public SplitPane cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
