package org.atriasoft.ewol.widget;

/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.ListIterator;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.gale.context.Cursor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * @ingroup ewolWidgetGroup
 * the Cotainer widget is a widget that have an only one subWidget
 */
public class MultiContainer extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(MultiContainer.class);

	/** The children: read and changed by the containers of this package only (getChildren() elsewhere). */
	final List<Widget> subWidget = new ArrayList<>();

	/**
	 * Constructor
	 */
	protected MultiContainer() {}

	/**
	 * The least size: the largest of the children (they share one slot, the whole container). A child that grows
	 * does not make the container grow: nothing propagates up.
	 */
	@Override
	protected void measure() {
		this.minSize = Vector2f.ZERO;
		this.maxSize = Vector2f.MAX_VALUE;
		for (final Widget it : this.subWidget) {
			if (it != null) {
				LayoutPass.measure(it);
				this.minSize = Vector2f.max(it.getMeasuredMinSize(), this.minSize);
			}
		}
		LOGGER.trace("[{}] Result min size : {}", getUid(), this.minSize);
	}

	@Override
	protected void drawWidgetTree(final int level) {
		super.drawWidgetTree(level);
		for (final Widget it : this.subWidget) {
			if (it != null) {
				it.drawWidgetTree(level + 1);
			}
		}
	}

	@Override
	public EwolObject findById(final String objectName) {
		EwolObject tmpObject = super.findById(objectName);
		if (tmpObject != null) {
			return tmpObject;
		}
		for (final Widget it : this.subWidget) {
			if (it != null) {
				tmpObject = it.findById(objectName);
				if (tmpObject != null) {
					return tmpObject;
				}
			}
		}
		return null;
	}

	/**
	 * @return the children, in their order (read-only: {@link #add}, {@link #insert}, {@link #remove},
	 *         {@link #replace}, {@link #clear} and {@link #setChildren} change them)
	 */
	@Override
	public List<Widget> getChildren() {
		return Collections.unmodifiableList(this.subWidget);
	}

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		// for all element in the sizer ...
		for (final Widget it : this.subWidget) {
			// a hidden child is not laid out any more: its old rectangle may now hold another widget
			if (it != null && it.isVisible()) {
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
	protected void onLayout() {
		for (final Widget it : this.subWidget) {
			if (it == null) {
				continue;
			}
			// every child in the same slot, the whole container (a layer)
			final boolean fill = it.fillsSlot();
			it.layoutInSlot(this.origin.add(this.offset), this.size, fill, fill, getChildAlign());
		}
	}

	@Override
	protected void onRegenerateDisplay() {
		regenerateDisplay();
	}
	
	protected void regenerateDisplay() {
		for (final Widget it : this.subWidget) {
			if (it != null) {
				it.systemRegenerateDisplay();
			}
		}
	}

	@Override
	protected void requestDestroyFromChild(final EwolObject child) {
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
			requestRedraw();
		}
	}

	@Override
	protected void setOffset(final Vector2f newVal) {
		if (this.offset != newVal) {
			super.setOffset(newVal);
			// recalculate the new sise and position of sub widget ...
			onLayout();
		}
	}

	/**
	 * Replace every child by the widgets of a list, in its order. A widget is in one place: one that has a parent leaves
	 * it, one listed twice is added once. The list is copied first (it may be the children of a container).
	 * @param listData the widgets (none null: IllegalArgumentException, checked before any change)
	 */
	public void setChildren(final List<Widget> listData) {
		if (listData == null) {
			throw new IllegalArgumentException(getClass().getSimpleName() + ".setChildren(null): give a list, clear() empties the container");
		}
		// a copy first: the list may be the live children of this container or of another one, which the moves below
		// change (each widget taken here leaves the container it was in)
		final List<Widget> widgets = new ArrayList<>(listData);
		for (int iii = 0; iii < widgets.size(); iii++) {
			checkChild(widgets.get(iii), "setChildren", iii);
		}
		// Clean all previous widget
		clear();
		// add separately all widgets
		for (final Widget elem : widgets) {
			if (this.subWidget.contains(elem)) {
				// a widget is in one place: listed twice, it is added once
				continue;
			}
			elem.setParent(this);
			this.subWidget.add(elem);
		}
		requestRedraw();
		requestLayout();
	}

	/**
	 * Add children at the end. A widget is in one place: one that has a parent leaves it, one already here moves to
	 * the end.
	 * @param widgets the widgets (none null: IllegalArgumentException, checked before the first is added)
	 * @return this container
	 */
	public MultiContainer add(final Widget... widgets) {
		if (widgets == null) {
			throw new IllegalArgumentException(getClass().getSimpleName() + ".add(null): a child is a widget, not null");
		}
		for (int iii = 0; iii < widgets.length; iii++) {
			checkChild(widgets[iii], "add", iii);
		}
		for (final Widget widget : widgets) {
			insertAt(-1, widget, "add");
		}
		return this;
	}

	/**
	 * Refuse a null child, naming the call and the position of the argument.
	 * @param widget the child
	 * @param call the method called
	 * @param index the position of the argument
	 */
	private void checkChild(final Widget widget, final String call, final int index) {
		if (widget == null) {
			throw new IllegalArgumentException(getClass().getSimpleName() + "." + call + "(...): the widget at " + index
					+ " is null, a child is a widget (nothing was changed)");
		}
	}

	/**
	 * Insert a child at a position. A widget is in one place: one that has a parent leaves it, one already here
	 * moves.
	 * @param index the position, from 0 (the first) to {@code getChildren().size()} (the end)
	 * @param widget the widget (not null)
	 * @return this container
	 * @throws IllegalArgumentException when the widget is null or the index outside the children
	 */
	public MultiContainer insert(final int index, final Widget widget) {
		if (index < 0 || index > this.subWidget.size()) {
			throw new IllegalArgumentException(getClass().getSimpleName() + ".insert(" + index + ", widget): the index goes from 0 to "
					+ this.subWidget.size() + " (the number of children)");
		}
		insertAt(index, widget, "insert");
		return this;
	}

	private void insertAt(final int index, final Widget widget, final String call) {
		if (widget == null) {
			throw new IllegalArgumentException(getClass().getSimpleName() + "." + call + "(null): a child is a widget, not null");
		}
		this.subWidget.removeIf(elem -> elem == widget);
		widget.setParent(this);
		// the widget ends at the index asked for (the end when it was further)
		this.subWidget.add(index < 0 ? this.subWidget.size() : Math.min(index, this.subWidget.size()), widget);
		requestRedraw();
		requestLayout();
	}

	/**
	 * Take a child out of this container (it is not destroyed: it can go elsewhere).
	 * @param newWidget the child; a widget that is not one does nothing
	 */
	public void remove(final Widget newWidget) {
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
				requestRedraw();
				requestLayout();
			}
		}
	}

	/**
	 * Take every child out of this container (they are not destroyed).
	 */
	public void clear() {
		if (this.subWidget.isEmpty()) {
			return;
		}
		for (final Widget it : this.subWidget) {
			if (it != null) {
				it.removeParent();
			}
		}
		this.subWidget.clear();
		requestRedraw();
		requestLayout();
	}

	/**
	 * Put a widget in the place of a child (the child leaves; the widget leaves its previous place).
	 * @param oldWidget the child to replace; a widget that is not one does nothing (a warning)
	 * @param newWidget the widget to put there (not null: IllegalArgumentException, {@link #remove(Widget)} takes a
	 *        child out)
	 */
	public void replace(final Widget oldWidget, final Widget newWidget) {
		if (newWidget == null) {
			throw new IllegalArgumentException(getClass().getSimpleName() + ".replace(old, null): a child is a widget, remove(old) takes it out");
		}
		boolean haveChange = false;
		if (newWidget != oldWidget && this.subWidget.contains(oldWidget)) {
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
			newWidget.setParent(this);
			it.set(newWidget);
			haveChange = true;
		}
		if (!haveChange) {
			LOGGER.warn("Request replace with a wrong old widget");
			return;
		}
		requestRedraw();
		requestLayout();
	}

	@Override
	protected void systemDraw(final DrawProperty displayProp) {
		if (this.propertyHide) {
			// widget is hidden ...
			return;
		}
		// local widget draw
		super.systemDraw(displayProp);
		// subwidget draw
		DrawProperty prop = displayProp;
		prop = clipOf(prop);
		final ListIterator<Widget> it = this.subWidget.listIterator(this.subWidget.size());
		while (it.hasPrevious()) {
			final Widget elem = it.previous();
			if (elem != null) {
				elem.systemDraw(prop);
			}
		}
	}

	@Override
	public void requestRedrawTree() {
		super.requestRedrawTree();
		for (final Widget it : this.subWidget) {
			if (it != null) {
				it.requestRedrawTree();
			}
		}
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public MultiContainer onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public MultiContainer onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public MultiContainer id(final String id) {
		super.id(id);
		return this;
	}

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
	public MultiContainer shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public MultiContainer visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public MultiContainer grow() {
		super.grow();
		return this;
	}

	@Override
	public MultiContainer grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public MultiContainer stretch() {
		super.stretch();
		return this;
	}

	@Override
	public MultiContainer stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public MultiContainer align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public MultiContainer minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public MultiContainer minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public MultiContainer minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public MultiContainer maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public MultiContainer maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public MultiContainer maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public MultiContainer width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public MultiContainer height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public MultiContainer widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public MultiContainer heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public MultiContainer clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public MultiContainer clearMaxSize() {
		super.clearMaxSize();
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

	@Override
	public MultiContainer cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
