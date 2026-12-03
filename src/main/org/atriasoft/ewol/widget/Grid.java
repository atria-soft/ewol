/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.object.EwolObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Grid container for placing widgets in rows and columns.
 */
public class Grid extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(Grid.class);
	
	protected class GirdProperties {
		public Widget widget;
		public int row;
		public int col;
	}

	protected int sizeRow = 0;
	protected int uniformSizeRow = 0;
	protected List<Integer> sizeCol = new ArrayList<>();
	protected List<GirdProperties> subWidget = new ArrayList<>();
	protected Widget tmpWidget = null;
	protected boolean gravityBottom = true;

	protected Vector2f propertyBorderSize = Vector2f.ZERO;

	/**
	 * Constructor
	 */
	public Grid() {

	}

	@Override
	public void calculateMinMaxSize() {
		for (int iii = 0; iii < this.sizeCol.size(); iii++) {
			if (this.sizeCol.get(iii) <= 0) {
				this.sizeCol.set(iii, 0);
			}
		}
		//LOGGER.debug("Update minimum size");
		this.minSize = this.propertyMinSize.getPixel();
		this.maxSize = this.propertyMaxSize.getPixel();
		this.uniformSizeRow = 0;
		this.minSize = this.minSize.add(this.propertyBorderSize.multiply(2));
		int lastLineID = 0;
		for (int iii = 0; iii < this.subWidget.size(); iii++) {
			if (this.subWidget.get(iii).row > lastLineID) {
				// change of line :
				lastLineID = this.subWidget.get(iii).row;
			}
			if (this.subWidget.get(iii).widget != null) {
				this.subWidget.get(iii).widget.calculateMinMaxSize();
				final Vector2f tmpSize = this.subWidget.get(iii).widget.getCalculateMinSize();
				LOGGER.trace("     [{}] subWidgetMinSize={}", iii, tmpSize);
				// for all we get the max size :
				this.uniformSizeRow = Math.max((int) tmpSize.y(), this.uniformSizeRow);
				// for the colomn size : We set the autamatic value in negative :
				if (this.sizeCol.get(this.subWidget.get(iii).col) <= 0) {
					this.sizeCol.set(this.subWidget.get(iii).col,
							Math.min(this.sizeCol.get(this.subWidget.get(iii).col), (int) -tmpSize.x()));
				}
			}
		}

		if (this.sizeRow > 0) {
			this.uniformSizeRow = this.sizeRow;
		}
		int tmpSizeWidth = 0;
		for (final Integer element : this.sizeCol) {
			tmpSizeWidth += Math.abs(element);
		}
		LOGGER.trace("     tmpSizeWidth={}", tmpSizeWidth);
		LOGGER.trace("     this.uniformSizeRow={}", this.uniformSizeRow);
		this.minSize = this.minSize.add(tmpSizeWidth, (lastLineID + 1) * this.uniformSizeRow);

		LOGGER.trace("Calculate min size: {}", this.minSize);

		//LOGGER.debug("Vert Result : expand="+ this.userExpand + "  minSize="+ this.minSize);
	}

	/**
	 * get the current border size of the current element:
	 * @return the border size (0 if not used)
	 */
	public Vector2f getBorderSize() {
		return this.propertyBorderSize;
	}

	/**
	 * get the size view of a colomn.
	 * @param colId Id of the colomn [0..x].
	 * @return The size of the colomn.
	 */
	public int getColSize(final int colId) {
		if ((long) this.sizeCol.size() > colId) {
			if (this.sizeCol.get(colId) <= 0) {
				return 0;
			}
			return this.sizeCol.get(colId);
		}
		LOGGER.error("Can not get the Column size: {} we have {} column", colId + 1, this.sizeCol.size());
		return 0;
	}

	/**
	 * get the size view of the lines.
	 * @return The size of the lines.
	 */
	public int getRowSize() {
		return this.sizeRow;
	}

	@Override
	public List<Widget> getChildWidgets() {
		final List<Widget> out = new ArrayList<>();
		for (final GirdProperties it : this.subWidget) {
			if (it.widget != null) {
				out.add(it.widget);
			}
		}
		return out;
	}

	@Override
	public Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		// for all element in the sizer ...
		for (final GirdProperties it : this.subWidget) {
			if (it.widget == null) {
				continue;
			}
			final Vector2f tmpSize = it.widget.getSize();
			final Vector2f tmpOrigin = it.widget.getOrigin();
			if ((tmpOrigin.x() <= pos.x() && tmpOrigin.x() + tmpSize.x() >= pos.x())
					&& (tmpOrigin.y() <= pos.y() && tmpOrigin.y() + tmpSize.y() >= pos.y())) {
				final Widget tmpWidget = it.widget.getWidgetAtPos(pos);
				if (tmpWidget != null) {
					return tmpWidget;
				}
				// stop searching
				break;
			}
		}
		return null;
	}

	@Override
	public void onChangeSize() {
		//LOGGER.debug("Update size");
		this.size = this.size.less(this.propertyBorderSize.multiply(2));

		for (int iii = 0; iii < this.subWidget.size(); iii++) {
			if (this.subWidget.get(iii).widget != null) {
				//calculate the origin :
				Vector2f tmpOrigin = this.origin.add(this.propertyBorderSize);
				if (!this.gravityBottom) {
					tmpOrigin = tmpOrigin.add(0, this.size.y() - this.propertyBorderSize.y());
				}

				int tmpSizeWidth = 0;
				for (int jjj = 0; jjj < this.subWidget.get(iii).col; jjj++) {
					tmpSizeWidth += Math.abs(this.sizeCol.get(jjj));
				}
				// adding Y origin :
				int addingPos = 0;
				if (this.gravityBottom) {
					addingPos = (this.subWidget.get(iii).row) * this.uniformSizeRow;
				} else {
					addingPos = -(this.subWidget.get(iii).row + 1) * this.uniformSizeRow;
				}
				tmpOrigin = tmpOrigin.add(tmpSizeWidth, addingPos);

				LOGGER.trace("     [{}] set subwidget origin={} size={}", iii, tmpOrigin,
						new Vector2f(Math.abs(this.sizeCol.get(this.subWidget.get(iii).col)), this.uniformSizeRow));
				// set the origin :
				this.subWidget.get(iii).widget.setOrigin(tmpOrigin.clipInteger());
				// all time set all the space .
				this.subWidget.get(iii).widget.setSize(
						(new Vector2f(Math.abs(this.sizeCol.get(this.subWidget.get(iii).col)), this.uniformSizeRow))
								.clipInteger());
				this.subWidget.get(iii).widget.onChangeSize();
			}
		}
		this.size = this.size.add(this.propertyBorderSize.multiply(0.5f));
		LOGGER.trace("Calculate size: {}", this.size);
		markToRedraw();
	}

	@Override
	public void onRegenerateDisplay() {
		for (final GirdProperties it : this.subWidget) {
			if (it.widget != null) {
				it.widget.onRegenerateDisplay();
			}
		}
	}

	/**
	 * set the number of colomn
	 * @param colNumber Nuber of colomn
	 */
	public void setColNumber(final int colNumber) {
		if ((long) this.sizeCol.size() > colNumber) {
			// remove the sub-widgets of the removed columns:
			for (int iii = this.subWidget.size() - 1; iii >= 0; iii--) {
				if (this.subWidget.get(iii).col > (colNumber - 1)) {
					if (this.subWidget.get(iii).widget == null) {
						LOGGER.warn("[{}] Must not have null pointer on the subWidget list", getId());
					}
					this.subWidget.remove(iii);
				}
			}
			// remove the columns:
			while (this.sizeCol.size() > Math.max(colNumber, 0)) {
				this.sizeCol.remove(this.sizeCol.size() - 1);
			}
		} else {
			// just add the col size:
			for (int iii = this.sizeCol.size() - 1; iii < colNumber - 1; iii++) {
				this.sizeCol.add(0);
			}
		}
	}

	/**
	 * change a size view of a colomn.
	 * @param colId Id of the colomn [0..x].
	 * @param size size of the colomn.
	 */
	public void setColSize(final int colId, final int size) {
		if ((long) this.sizeCol.size() > colId) {
			this.sizeCol.set(colId, size);
		} else {
			LOGGER.error("Can not set the Column size: {} at {}px  we have {} column", colId + 1, size,
					this.sizeCol.size());
		}
	}

	/**
	 * set the gravity of the widget on the Button (index 0 is on bottom)
	 */
	public void setGravityBottom() {
		this.gravityBottom = true;
		markToRedraw();
	}

	/**
	 * set the gravity of the widget on the Top (index 0 is on top)
	 */
	public void setGravityTop() {
		this.gravityBottom = false;
		markToRedraw();
	}

	public void setBorderSize(final Vector2f propertyBorderSize) {
		this.propertyBorderSize = propertyBorderSize;
		if (this.propertyBorderSize.x() < 0) {
			LOGGER.error("Try to set a border size <0 on x: {}  == > restore to 0", this.propertyBorderSize.x());
			this.propertyBorderSize = this.propertyBorderSize.withX(0);
		}
		if (this.propertyBorderSize.y() < 0) {
			LOGGER.error("Try to set a border size <0 on y: {}  == > restore to 0", this.propertyBorderSize.y());
			this.propertyBorderSize = this.propertyBorderSize.withY(0);
		}
		markToRedraw();
		requestUpdateSize();
	}

	/**
	 * change a size view of a line.
	 * @param size size of the line.
	 */
	public void setRowSize(final int size) {
		this.sizeRow = size;
	}

	/**
	 * add at end position a Widget (note : This system use an inverted phylisophie (button to top, and left to right)
	 * @param colId Id of the colomn [0..x].
	 * @param rowId Id of the row [0..y].
	 * @param newWidget the element pointer (not null: IllegalArgumentException)
	 */
	public void subWidgetAdd(final int colId, final int rowId, final Widget newWidget) {
		if (newWidget == null) {
			throw new IllegalArgumentException("Cannot add a null widget to " + getClass().getSimpleName());
		}
		// moved from another cell of this grid: it is in one place
		this.subWidget.removeIf(cell -> cell.widget == newWidget && (cell.row != rowId || cell.col != colId));
		final GirdProperties prop = new GirdProperties();
		prop.row = rowId;
		prop.col = colId;
		prop.widget = newWidget;
		// a key reaches it through its parents, a disabled or hidden grid hides it from Tab
		newWidget.setParent(this);

		// need to find the correct position :
		for (int iii = 0; iii < this.subWidget.size(); iii++) {
			if (this.subWidget.get(iii).row < prop.row) {
				continue;
			} else if (this.subWidget.get(iii).row > prop.row) {
				// find a new position;
				this.subWidget.add(iii, prop);
				return;
			} else if (this.subWidget.get(iii).col < prop.col) {
				continue;
			} else if (this.subWidget.get(iii).col > prop.col) {
				// find a new position;
				this.subWidget.add(iii, prop);
				return;
			} else {
				// The cell is taken: the new widget replaces the old one.
				final Widget previous = this.subWidget.get(iii).widget;
				if (previous != null && previous != newWidget) {
					previous.removeParent();
				}
				this.subWidget.get(iii).widget = newWidget;
				return;
			}
		}
		// not find  == > just adding it ...
		this.subWidget.add(prop);
	}

	/**
	 * remove definitly a widget from the system and this Grid.
	 * @param colId Id of the colomn [0..x].
	 * @param rowId Id of the row [0..y].
	 */
	public void subWidgetRemove(final int colId, final int rowId) {
		if (colId < 0 || rowId < 0) {
			LOGGER.warn("[{}] try to remove widget with id < 0 col={} row={}", getId(), colId, rowId);
			return;
		}
		final int errorControl = this.subWidget.size();
		// try to find it ...
		for (int iii = 0; iii < this.subWidget.size(); iii++) {
			if (this.subWidget.get(iii).row == rowId && this.subWidget.get(iii).col == colId) {
				unParent(this.subWidget.remove(iii));
				return;
			}
		}
		LOGGER.warn("[{}] Cannot remove unExistant widget", getId());
	}

	/**
	 * remove definitly a widget from the system and this Grid.
	 * @param newWidget the element pointer.
	 */
	public void subWidgetRemove(final Widget newWidget) {
		for (int iii = 0; iii < this.subWidget.size(); iii++) {
			if (newWidget == this.subWidget.get(iii).widget) {
				unParent(this.subWidget.remove(iii));
				return;
			}
		}
		LOGGER.warn("[{}] Cannot remove unExistant widget", getId());
	}

	/**
	 * remove all sub element from the widget.
	 */
	public void subWidgetRemoveAll() {
		for (final GirdProperties it : this.subWidget) {
			unParent(it);
		}
		this.subWidget.clear();
	}

	/**
	 * Just unlick the specify widget, this function does not remove it from the system (if you can, do nt use it ...).
	 * @param colId Id of the colomn [0..x].
	 * @param rowId Id of the row [0..y].
	 */
	public void subWidgetUnLink(final int colId, final int rowId) {
		if (colId < 0 || rowId < 0) {
			LOGGER.warn("[{}] try to Unlink widget with id < 0 col={} row={}", getId(), colId, rowId);
			return;
		}
		// try to find it ...
		for (int iii = 0; iii < this.subWidget.size(); iii++) {
			if (this.subWidget.get(iii).row == rowId && this.subWidget.get(iii).col == colId) {
				unParent(this.subWidget.remove(iii));
				return;
			}
		}
		LOGGER.warn("[{}] Cannot unLink unExistant widget", getId());
	}

	/**
	 * Just unlick the specify widget, this function does not remove it from the system (if you can, do nt use it ...).
	 * @param newWidget the element pointer.
	 */
	public void subWidgetUnLink(final Widget newWidget) {
		if (newWidget == null) {
			return;
		}
		for (int iii = 0; iii < this.subWidget.size(); iii++) {
			if (newWidget == this.subWidget.get(iii).widget) {
				unParent(this.subWidget.remove(iii));
				return;
			}
		}
	}

	/** A child destroyed leaves its cell (it has the grid as parent: it asks it). */
	@Override
	public void requestDestroyFromChild(final EwolObject child) {
		for (int iii = this.subWidget.size() - 1; iii >= 0; iii--) {
			if (this.subWidget.get(iii).widget == child) {
				unParent(this.subWidget.remove(iii));
				markToRedraw();
			}
		}
	}

	/** A widget taken out of the grid is no child of it any more. */
	private void unParent(final GirdProperties removed) {
		if (removed != null && removed.widget != null) {
			removed.widget.removeParent();
		}
	}

	@Override
	public void systemDraw(final DrawProperty displayProp) {
		super.systemDraw(displayProp);
		for (final GirdProperties it : this.subWidget) {
			if (it.widget != null) {
				it.widget.systemDraw(displayProp);
			}
		}
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new Grid.
	 * @return a new Grid
	 */
	public static Grid create() {
		return new Grid();
	}

	/**
	 * Create a new Grid with specified columns.
	 * @param columns number of columns
	 * @return a new Grid
	 */
	public static Grid create(final int columns) {
		final Grid gird = new Grid();
		gird.setColNumber(columns);
		return gird;
	}

	/**
	 * Fluent method to set number of columns.
	 * @param columns number of columns
	 * @return this gird for chaining
	 */
	public Grid columns(final int columns) {
		setColNumber(columns);
		return this;
	}

	/**
	 * Fluent method to set row size.
	 * @param size size of rows
	 * @return this gird for chaining
	 */
	public Grid rowSize(final int size) {
		setRowSize(size);
		return this;
	}

	/**
	 * Fluent method to set border size.
	 * @param border the border size
	 * @return this gird for chaining
	 */
	public Grid border(final Vector2f border) {
		setBorderSize(border);
		return this;
	}

	/**
	 * Fluent method to add a widget at position.
	 * @param col column index
	 * @param row row index
	 * @param widget the widget to add
	 * @return this gird for chaining
	 */
	public Grid add(final int col, final int row, final Widget widget) {
		subWidgetAdd(col, row, widget);
		return this;
	}

	/**
	 * Fluent method to set gravity to bottom.
	 * @return this gird for chaining
	 */
	public Grid gravityBottom() {
		setGravityBottom();
		return this;
	}

	/**
	 * Fluent method to set gravity to top.
	 * @return this gird for chaining
	 */
	public Grid gravityTop() {
		setGravityTop();
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Grid tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Grid tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Grid expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public Grid expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public Grid expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public Grid fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public Grid fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public Grid fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public Grid expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public Grid expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public Grid expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public Grid gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public Grid visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Grid minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public Grid minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public Grid minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public Grid minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public Grid maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public Grid maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public Grid maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public Grid maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
		return this;
	}

	@Override
	public Grid focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Grid tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Grid style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Grid disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
