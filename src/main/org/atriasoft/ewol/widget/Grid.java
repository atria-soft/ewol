/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.gale.context.Cursor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A grid: rows from the top, columns from the left. Each column is as wide as its widest cell (or the width set with
 * {@link #columnWidth(int, float)}); the free width goes to the columns by their weights ({@link #columns(float...)},
 * none by default: the columns keep their width and the group sits by the grid's {@code align}, on the left by
 * default). Each row is as high as its highest cell (or {@link #rowHeight(float)}). A cell is the slot of its widget:
 * the widget fills it when it grows or stretches, else keeps its natural size and sits by its alignment (by default on
 * the left, vertically centered: a label next to an entry). The grid stretches across its parent's axis, like every
 * layout.
 * <pre>
 * Grid.create().columns(0, 1, 2).gap(8)
 *     .addRow(Label.create("Wood"), woodBar, woodCount)
 *     .addRow(Label.create("Stone"), stoneBar, stoneCount);
 * </pre>
 * A form (labels and their fields) is a {@link Form}.
 */
public class Grid extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(Grid.class);

	/** A widget in its cell. */
	static final class Cell {
		public Widget widget;
		public int row;
		public int column;
	}

	/** The widgets, by row then by column. */
	private List<Cell> cells = new ArrayList<>();
	/** The weight of each column in the share of the free width (0: none). */
	private float[] columnWeights = new float[0];
	/** The width set on each column, in logical pixels (0: the widest cell's). */
	private float[] columnWidths = new float[0];
	/** The height of every row, in logical pixels (0: the highest cell's). */
	private float propertyRowHeight = 0.0f;
	/** The space between two columns, in logical pixels. */
	private float propertyColumnGap = 0.0f;
	/** The space between two rows, in logical pixels. */
	private float propertyRowGap = 0.0f;
	/** The space around the cells, in logical pixels. */
	private float propertyPadding = 0.0f;

	// computed by the measure (pixels of the screen)
	private float[] naturalWidths = new float[0];
	private float[] naturalHeights = new float[0];
	/** The rows that hold hidden widgets only, from the last measure. */
	private boolean[] collapsed = new boolean[0];

	/**
	 * Constructor.
	 */
	public Grid() {
		this.propertyStretch = true;
	}

	@Override
	protected Alignment getDefaultChildAlign() {
		return Alignment.LEFT;
	}

	/** @return the number of columns: the one of the weights set, or past the last cell */
	public int getColumnCount() {
		int count = Math.max(this.columnWeights.length, this.columnWidths.length);
		for (final Cell it : this.cells) {
			count = Math.max(count, it.column + 1);
		}
		return count;
	}

	/** @return the number of rows: past the last cell */
	public int getRowCount() {
		int count = 0;
		for (final Cell it : this.cells) {
			count = Math.max(count, it.row + 1);
		}
		return count;
	}

	/**
	 * The gap before a row, from the row above it: the row gap, unless the grid decides otherwise (the error line of
	 * a {@link Form} sits closer to its field).
	 * @param row the row, from 1
	 * @param rowGap the row gap in pixels of the screen
	 * @return the gap in pixels of the screen
	 */
	float rowGapBefore(final int row, final float rowGap) {
		return rowGap;
	}

	/** Whether a row holds widgets and all of them are hidden: it takes no height, and no gap. */
	private boolean[] collapsedRows(final int rows) {
		final boolean[] holds = new boolean[rows];
		final boolean[] shown = new boolean[rows];
		for (final Cell it : this.cells) {
			if (it.widget == null || it.row >= rows) {
				continue;
			}
			holds[it.row] = true;
			if (it.widget.isVisible()) {
				shown[it.row] = true;
			}
		}
		final boolean[] collapsed = new boolean[rows];
		for (int iii = 0; iii < rows; iii++) {
			collapsed[iii] = holds[iii] && !shown[iii];
		}
		return collapsed;
	}

	private static float at(final float[] values, final int index) {
		return index < values.length ? values[index] : 0.0f;
	}

	@Override
	protected void measure() {
		final int columns = getColumnCount();
		final int rows = getRowCount();
		this.naturalWidths = new float[columns];
		this.naturalHeights = new float[rows];
		this.collapsed = collapsedRows(rows);
		for (int iii = 0; iii < columns; iii++) {
			final float fixed = at(this.columnWidths, iii);
			this.naturalWidths[iii] = fixed > 0.0f ? Math.round(px(fixed)) : 0.0f;
		}
		final float rowHeight = this.propertyRowHeight > 0.0f ? Math.round(px(this.propertyRowHeight)) : 0.0f;
		for (int iii = 0; iii < rows; iii++) {
			this.naturalHeights[iii] = rowHeight;
		}
		// the widgets that count in the width of their column first, then the others (a form wraps its messages on
		// the width their column will have)
		for (final Cell it : this.cells) {
			if (it.widget != null && countsInColumnWidth(it)) {
				measureCell(it, rowHeight, true);
			}
		}
		for (final Cell it : this.cells) {
			if (it.widget != null && !countsInColumnWidth(it)) {
				fitToColumn(it, estimateColumnWidth(it.column));
				measureCell(it, rowHeight, false);
			}
		}
		final float padding = 2.0f * Math.round(px(this.propertyPadding));
		float width = padding + Math.round(px(this.propertyColumnGap)) * Math.max(0, columns - 1);
		for (final float it : this.naturalWidths) {
			width += it;
		}
		final float rowGap = Math.round(px(this.propertyRowGap));
		float height = padding;
		boolean first = true;
		for (int iii = 0; iii < rows; iii++) {
			if (this.collapsed[iii]) {
				this.naturalHeights[iii] = 0.0f;
				continue;
			}
			height += (first ? 0.0f : rowGapBefore(iii, rowGap)) + this.naturalHeights[iii];
			first = false;
		}
		this.minSize = new Vector2f(width, height);
		this.maxSize = Vector2f.MAX_VALUE;
		LOGGER.trace("[{}] grid {}x{} min size: {}", getUid(), columns, rows, this.minSize);
		requestRedraw();
	}

	private void measureCell(final Cell cell, final float rowHeight, final boolean countsInWidth) {
		LayoutPass.measure(cell.widget);
		if (!cell.widget.isVisible()) {
			return;
		}
		final Vector2f least = cell.widget.getMeasuredMinSize();
		if (countsInWidth && at(this.columnWidths, cell.column) <= 0.0f) {
			this.naturalWidths[cell.column] = Math.max(this.naturalWidths[cell.column], least.x());
		}
		if (rowHeight <= 0.0f) {
			this.naturalHeights[cell.row] = Math.max(this.naturalHeights[cell.row], least.y());
		}
	}

	/**
	 * Whether the widget of a cell counts in the natural width of its column (true; a form keeps its error messages
	 * out of it: they wrap).
	 * @param cell the cell
	 * @return true when the width of the widget makes the column wider
	 */
	boolean countsInColumnWidth(final Cell cell) {
		return true;
	}

	/**
	 * Called before the measure of a widget that does not count in the width of its column, with the width the column
	 * will have (its natural width, or the share it got of the width of the grid at its last layout).
	 * @param cell the cell
	 * @param columnWidth the width, in pixels of the screen, 0 when unknown
	 */
	void fitToColumn(final Cell cell, final float columnWidth) {
		// nothing by default
	}

	/** The width a column has: its natural one, plus its share of the width the grid had at its last layout. */
	private float estimateColumnWidth(final int column) {
		return this.size.x() > 0.0f ? distributeWidth(this.size.x())[column] : this.naturalWidths[column];
	}

	/** The width of each column in a grid of a width: the natural one, plus the share of the free width by weight. */
	private float[] distributeWidth(final float totalWidth) {
		final int columns = this.naturalWidths.length;
		final float padding = Math.round(px(this.propertyPadding));
		final float columnGap = Math.round(px(this.propertyColumnGap));
		final float[] widths = this.naturalWidths.clone();
		float used = 2.0f * padding + columnGap * Math.max(0, columns - 1);
		float weights = 0.0f;
		for (int iii = 0; iii < columns; iii++) {
			used += widths[iii];
			weights += at(this.columnWeights, iii);
		}
		final float free = totalWidth - used;
		if (free > 0.0f && weights > 0.0f) {
			float given = 0.0f;
			for (int iii = 0; iii < columns; iii++) {
				final float add = (float) Math.floor(free * at(this.columnWeights, iii) / weights);
				widths[iii] += add;
				given += add;
			}
			// the pixels the rounding left go to the last column that has a weight
			for (int iii = columns - 1; iii >= 0; iii--) {
				if (at(this.columnWeights, iii) > 0.0f) {
					widths[iii] += free - given;
					break;
				}
			}
		}
		return widths;
	}

	/**
	 * Called by the layout with the width of each column. A form compares it with the one its messages wrapped on at
	 * the measure.
	 * @param widths the width of each column, in pixels of the screen
	 */
	void onColumnWidths(final float[] widths) {
		// nothing by default
	}

	@Override
	protected void onLayout() {
		final int columns = this.naturalWidths.length;
		final int rows = this.naturalHeights.length;
		final float padding = Math.round(px(this.propertyPadding));
		final float columnGap = Math.round(px(this.propertyColumnGap));
		final float rowGap = Math.round(px(this.propertyRowGap));
		// the width of each column: its natural one, plus its share of the free width by weight
		final float[] widths = distributeWidth(this.size.x());
		float used = 2.0f * padding + columnGap * Math.max(0, columns - 1);
		float weights = 0.0f;
		for (int iii = 0; iii < columns; iii++) {
			used += this.naturalWidths[iii];
			weights += at(this.columnWeights, iii);
		}
		final float free = this.size.x() - used;
		float shift = 0.0f;
		if (free > 0.0f && weights <= 0.0f) {
			shift = (float) Math.floor(free * getChildAlign().horizontal());
		}
		onColumnWidths(widths);
		final float[] lefts = new float[columns];
		float cursor = this.origin.x() + padding + shift;
		for (int iii = 0; iii < columns; iii++) {
			lefts[iii] = cursor;
			cursor += widths[iii] + columnGap;
		}
		// the rows from the top (the y axis of the window goes up)
		final float[] bottoms = new float[rows];
		float top = this.origin.y() + this.size.y() - padding;
		boolean firstShown = true;
		for (int iii = 0; iii < rows; iii++) {
			if (!this.collapsed[iii]) {
				// a row under another one: the gap first
				top -= firstShown ? 0.0f : rowGapBefore(iii, rowGap);
				firstShown = false;
			}
			bottoms[iii] = top - this.naturalHeights[iii];
			top = bottoms[iii];
		}
		final Alignment cellAlign = getChildAlign();
		for (final Cell it : this.cells) {
			if (it.widget == null || it.column >= columns || it.row >= rows) {
				continue;
			}
			layoutCell(it, new Vector2f(lefts[it.column], bottoms[it.row]),
					new Vector2f(widths[it.column], this.naturalHeights[it.row]), cellAlign);
		}
		requestRedraw();
	}

	/**
	 * Lay a widget out in its cell: it fills the cell when it grows or stretches, else keeps its natural size and sits
	 * by its alignment. A grid that decides otherwise for some cells (the fields of a {@link Form}) overrides it.
	 * @param cell the cell and its widget
	 * @param origin the bottom left of the cell, in the coordinates of the window
	 * @param size the size of the cell
	 * @param align the alignment of the cells (the widget's own wins)
	 */
	void layoutCell(final Cell cell, final Vector2f origin, final Vector2f size, final Alignment align) {
		final boolean fill = cell.widget.fillsSlot();
		cell.widget.layoutInSlot(origin, size, fill, fill, align);
	}

	@Override
	public List<Widget> getChildren() {
		final List<Widget> out = new ArrayList<>();
		for (final Cell it : this.cells) {
			if (it.widget != null) {
				out.add(it.widget);
			}
		}
		return out;
	}

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		for (final Cell it : this.cells) {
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
				break;
			}
		}
		return null;
	}

	@Override
	protected void onRegenerateDisplay() {
		for (final Cell it : this.cells) {
			if (it.widget != null) {
				it.widget.onRegenerateDisplay();
			}
		}
	}

	/**
	 * The weights of the columns in the share of the free width, from the left: 0 keeps the width of the widest cell
	 * (the label column of a form), 1 and 2 share the rest by a third and two thirds. Without weights the columns
	 * keep their width.
	 * @param weights the weight of each column (the count also sets the least number of columns)
	 */
	public void setColumnWeights(final float... weights) {
		this.columnWeights = weights == null ? new float[0] : weights.clone();
		for (int iii = 0; iii < this.columnWeights.length; iii++) {
			// a weight is never negative (like grow): a negative or NaN one keeps the width of the column
			if (!(this.columnWeights[iii] > 0.0f)) {
				this.columnWeights[iii] = 0.0f;
			}
		}
		requestLayout();
		requestRedraw();
	}

	/**
	 * Set the width of a column, in logical pixels.
	 * @param column the column, from 0 on the left
	 * @param width the width, 0 for the widest cell's
	 */
	public void setColumnWidth(final int column, final float width) {
		if (column < 0) {
			throw new IllegalArgumentException("A column is 0 or more, not " + column);
		}
		if (column >= this.columnWidths.length) {
			final float[] next = new float[column + 1];
			System.arraycopy(this.columnWidths, 0, next, 0, this.columnWidths.length);
			this.columnWidths = next;
		}
		this.columnWidths[column] = Math.max(0.0f, width);
		requestLayout();
		requestRedraw();
	}

	/**
	 * Set the height of every row, in logical pixels.
	 * @param height the height, 0 for the highest cell's of each row
	 */
	public void setRowHeight(final float height) {
		this.propertyRowHeight = Math.max(0.0f, height);
		requestLayout();
		requestRedraw();
	}

	/**
	 * Set the space between two columns and between two rows, in logical pixels.
	 * @param columnGap between two columns
	 * @param rowGap between two rows
	 */
	public void setGap(final float columnGap, final float rowGap) {
		this.propertyColumnGap = Math.round(Math.max(0.0f, columnGap));
		this.propertyRowGap = Math.round(Math.max(0.0f, rowGap));
		requestLayout();
		requestRedraw();
	}

	/**
	 * Set the space around the cells, in logical pixels.
	 * @param padding the space on the four sides
	 */
	public void setPadding(final float padding) {
		this.propertyPadding = Math.max(0.0f, padding);
		requestLayout();
		requestRedraw();
	}

	/**
	 * Put a widget in a cell. A widget already in the grid moves (it is in one place); a widget already in the cell
	 * leaves it.
	 * @param newWidget the widget (not null: IllegalArgumentException)
	 * @param row the row, from 0 at the top
	 * @param column the column, from 0 on the left
	 */
	public void put(final Widget newWidget, final int row, final int column) {
		if (newWidget == null) {
			throw new IllegalArgumentException("Cannot add a null widget to " + getClass().getSimpleName());
		}
		if (row < 0 || column < 0) {
			throw new IllegalArgumentException("A cell is at row and column 0 or more, not " + row + "," + column);
		}
		// moved from another cell of this grid: it is in one place
		this.cells.removeIf(cell -> cell.widget == newWidget && (cell.row != row || cell.column != column));
		final Cell prop = new Cell();
		prop.row = row;
		prop.column = column;
		prop.widget = newWidget;
		// a key reaches it through its parents, a disabled or hidden grid hides it from Tab
		newWidget.setParent(this);
		requestLayout();
		requestRedraw();
		// in the order of reading: by row, then by column (the order of Tab)
		for (int iii = 0; iii < this.cells.size(); iii++) {
			final Cell it = this.cells.get(iii);
			if (it.row < row || (it.row == row && it.column < column)) {
				continue;
			}
			if (it.row == row && it.column == column) {
				// The cell is taken: the new widget replaces the old one.
				if (it.widget != null && it.widget != newWidget) {
					it.widget.removeParent();
				}
				it.widget = newWidget;
				return;
			}
			this.cells.add(iii, prop);
			return;
		}
		this.cells.add(prop);
	}

	/**
	 * Take the widget of a cell out of the grid.
	 * @param row the row
	 * @param column the column
	 * @return the widget that was there, null when the cell was empty
	 */
	public Widget removeAt(final int row, final int column) {
		for (int iii = 0; iii < this.cells.size(); iii++) {
			if (this.cells.get(iii).row == row && this.cells.get(iii).column == column) {
				final Cell removed = this.cells.remove(iii);
				unParent(removed);
				requestLayout();
				requestRedraw();
				return removed.widget;
			}
		}
		return null;
	}

	/**
	 * The widget of a cell.
	 * @param row the row
	 * @param column the column
	 * @return the widget, null when the cell is empty
	 */
	public Widget getAt(final int row, final int column) {
		for (final Cell it : this.cells) {
			if (it.row == row && it.column == column) {
				return it.widget;
			}
		}
		return null;
	}

	/**
	 * Take a widget out of the grid.
	 * @param newWidget the widget
	 */
	public void remove(final Widget newWidget) {
		for (int iii = 0; iii < this.cells.size(); iii++) {
			if (newWidget == this.cells.get(iii).widget) {
				unParent(this.cells.remove(iii));
				requestLayout();
				requestRedraw();
				return;
			}
		}
		LOGGER.warn("[{}] Cannot remove unExistant widget", getUid());
	}

	/**
	 * Take every widget out of the grid.
	 */
	public void clear() {
		for (final Cell it : this.cells) {
			unParent(it);
		}
		this.cells.clear();
		requestLayout();
		requestRedraw();
	}

	/** A child destroyed leaves its cell (it has the grid as parent: it asks it). */
	@Override
	protected void requestDestroyFromChild(final EwolObject child) {
		for (int iii = this.cells.size() - 1; iii >= 0; iii--) {
			if (this.cells.get(iii).widget == child) {
				unParent(this.cells.remove(iii));
				requestRedraw();
			}
		}
	}

	/** A widget taken out of the grid is no child of it any more. */
	private void unParent(final Cell removed) {
		if (removed != null && removed.widget != null) {
			removed.widget.removeParent();
		}
	}

	@Override
	protected void systemDraw(final DrawProperty displayProp) {
		super.systemDraw(displayProp);
		for (final Cell it : this.cells) {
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
	 * Fluent method to put a widget in a cell ({@link #put(Widget, int, int)}).
	 * @param widget the widget
	 * @param row the row, from 0 at the top
	 * @param column the column, from 0 on the left
	 * @return this grid for chaining
	 */
	public Grid add(final Widget widget, final int row, final int column) {
		put(widget, row, column);
		return this;
	}

	/**
	 * Fluent method to add a row under the last one, its widgets from the left (a null leaves the cell empty).
	 * @param widgets the widgets of the row
	 * @return this grid for chaining
	 */
	public Grid addRow(final Widget... widgets) {
		final int row = getRowCount();
		for (int iii = 0; iii < widgets.length; iii++) {
			if (widgets[iii] != null) {
				put(widgets[iii], row, iii);
			}
		}
		return this;
	}

	/**
	 * Fluent method to set the weights of the columns ({@link #setColumnWeights(float...)}).
	 * @param weights the weight of each column, 0 for none
	 * @return this grid for chaining
	 */
	public Grid columns(final float... weights) {
		setColumnWeights(weights);
		return this;
	}

	/**
	 * Fluent method to set the width of a column, in logical pixels.
	 * @param column the column
	 * @param width the width, 0 for the widest cell's
	 * @return this grid for chaining
	 */
	public Grid columnWidth(final int column, final float width) {
		setColumnWidth(column, width);
		return this;
	}

	/**
	 * Fluent method to set the height of every row, in logical pixels.
	 * @param height the height, 0 for the highest cell's of each row
	 * @return this grid for chaining
	 */
	public Grid rowHeight(final float height) {
		setRowHeight(height);
		return this;
	}

	/**
	 * Fluent method to set the same space between the columns and between the rows, in logical pixels.
	 * @param gap the space
	 * @return this grid for chaining
	 */
	public Grid gap(final float gap) {
		setGap(gap, gap);
		return this;
	}

	/**
	 * Fluent method to set the space between the columns and between the rows, in logical pixels.
	 * @param columnGap between two columns
	 * @param rowGap between two rows
	 * @return this grid for chaining
	 */
	public Grid gap(final float columnGap, final float rowGap) {
		setGap(columnGap, rowGap);
		return this;
	}

	/**
	 * Fluent method to set the space around the cells, in logical pixels.
	 * @param padding the space on the four sides
	 * @return this grid for chaining
	 */
	public Grid padding(final float padding) {
		setPadding(padding);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Grid onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Grid onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Grid id(final String id) {
		super.id(id);
		return this;
	}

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
	public Grid shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Grid visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Grid grow() {
		super.grow();
		return this;
	}

	@Override
	public Grid grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Grid stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Grid stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Grid align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Grid minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Grid minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Grid minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Grid maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Grid maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Grid maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Grid width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Grid height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Grid widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Grid heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Grid clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Grid clearMaxSize() {
		super.clearMaxSize();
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

	@Override
	public Grid cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
