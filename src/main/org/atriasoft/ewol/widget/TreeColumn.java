/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.function.Function;

/**
 * Describes a column in a TreeView.
 * Column 0 is the "tree column" (indented, with chevrons), unless the view is {@link TreeView#setFlat flat}.
 * <p>The other properties (header alignment, least width, flex, resizing, sort) are for the views of lists
 * ({@link Table} uses them): the defaults keep the column of a tree as it always was.</p>
 */
public class TreeColumn {
	private final String name;
	private float width;
	private final TreeCellRenderer renderer;
	private Alignment align = Alignment.LEFT;
	private float minWidth = 0.0f;
	private boolean flex = false;
	private boolean resizable = true;
	private boolean sortable = false;
	private SortDirection sort = SortDirection.NONE;
	private Function<TreeNode<?>, String> textOf = null;

	/**
	 * Create a column definition.
	 * @param name The column header label ({@code _T{key}} is translated).
	 * @param width The column width in pixels.
	 * @param renderer The cell renderer for this column.
	 */
	public TreeColumn(final String name, final float width, final TreeCellRenderer renderer) {
		this.name = name;
		this.width = width;
		this.renderer = renderer;
	}

	public String getName() {
		return this.name;
	}

	public float getWidth() {
		return this.width;
	}

	public void setWidth(final float width) {
		this.width = width;
	}

	public TreeCellRenderer getRenderer() {
		return this.renderer;
	}

	/** @return the alignment of the header text: LEFT, CENTER or RIGHT (LEFT by default) */
	public Alignment getAlign() {
		return this.align;
	}

	/**
	 * The alignment of the header text (the cells are aligned by their renderer).
	 * @param align LEFT, CENTER or RIGHT
	 * @throws IllegalArgumentException for another alignment
	 */
	public void setAlign(final Alignment align) {
		if (align != Alignment.LEFT && align != Alignment.CENTER && align != Alignment.RIGHT) {
			throw new IllegalArgumentException("TreeColumn.setAlign(" + align + "): give LEFT, CENTER or RIGHT");
		}
		this.align = align;
	}

	/** @return the least width in logical pixels the user can drag the column to, 0 for the view's default */
	public float getMinWidth() {
		return this.minWidth;
	}

	/**
	 * @param minWidth the least width in logical pixels (also the width of a flex column when the view is narrow), 0
	 *        for the view's default
	 */
	public void setMinWidth(final float minWidth) {
		this.minWidth = Math.max(0.0f, minWidth);
	}

	/** @return whether the column takes the width the others leave */
	public boolean isFlex() {
		return this.flex;
	}

	/**
	 * A flex column takes the width left by the other columns (at least its least width); only one column per view
	 * should flex. Dragging its border sets a width of its own and ends the flex.
	 * @param flex true for a flex column
	 */
	public void setFlex(final boolean flex) {
		this.flex = flex;
	}

	/** @return whether the user can drag the right border of the column */
	public boolean isResizable() {
		return this.resizable;
	}

	/** @param resizable false for a column of fixed width */
	public void setResizable(final boolean resizable) {
		this.resizable = resizable;
	}

	/** @return whether a click on the header asks to sort by this column ({@link TreeView#HEADER_CLICK}) */
	public boolean isSortable() {
		return this.sortable;
	}

	/** @param sortable true to make the header a button */
	public void setSortable(final boolean sortable) {
		this.sortable = sortable;
	}

	/** @return the arrow drawn in the header: the sort the application shows (the view does not sort) */
	public SortDirection getSort() {
		return this.sort;
	}

	/** @param sort the arrow to draw in the header, NONE for none */
	public void setSort(final SortDirection sort) {
		this.sort = sort == null ? SortDirection.NONE : sort;
	}

	/** @return the text of a cell, used to fit the column to its content (null: the column cannot fit) */
	public Function<TreeNode<?>, String> getTextOf() {
		return this.textOf;
	}

	/** @param textOf the text of the cell of a node, null for none */
	public void setTextOf(final Function<TreeNode<?>, String> textOf) {
		this.textOf = textOf;
	}
}
