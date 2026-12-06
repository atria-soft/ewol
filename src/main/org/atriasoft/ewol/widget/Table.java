/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.gale.context.Cursor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A table: a list of rows shown in columns, for the editors (the files of a folder, the layers of a map, the results of
 * a search). Each column has a header, a text or a drawing for its cells, an alignment and its widths; a click on a
 * header sorts, the border of a header is dragged to resize (a double click on it fits the column to its content), the
 * rows are chosen by the mouse and the keys.
 * <pre>{@code
 * final Table<File> files = Table.<File>create()
 *         .column(TableColumn.of("_T{files.name}", (final File file) -> file.name()).flex())
 *         .column(TableColumn.of("_T{files.size}", (final File file) -> Formats.bytes(file.size()))
 *                 .align(Alignment.RIGHT).fixedWidth(90).comparator(Comparator.comparingLong(File::size)))
 *         .rows(allFiles)
 *         .multiSelect(true)
 *         .onActivate((final File file) -> open(file));
 * }</pre>
 *
 * <p><b>Rows.</b> {@link #setRows(List)} gives the model: any object. The table keeps the order the rows were given
 * ({@link #getRows()}) and shows them in the order of the sort ({@link #getSortedRows()}). A cell is drawn, not a
 * widget (no widget is built per row): ten thousand rows cost only the ones in view.</p>
 *
 * <p><b>Sort.</b> A click on the header of a sortable column sorts ascending, a second click descending, a third none;
 * {@link #SORT_CHANGE} is emitted for the click of the user only, {@link #setSort(int, SortDirection)} is silent. A
 * column sorts by its comparator, else by its text.</p>
 *
 * <p><b>Choice.</b> A click chooses a row; with {@link #setMultiSelect(boolean) multiSelect}, Ctrl+click toggles and
 * Shift+click or Shift+arrows choose a range, Ctrl+A all of them. Up, Down, Page Up, Page Down, Home and End move the
 * choice, Enter and a double click activate the row. {@link #SELECTION_CHANGE} and {@link #ACTIVATE} come from the user
 * only; {@link #setSelectedRows(Collection)} is silent.</p>
 *
 * @param <R> the type of the rows
 */
public final class Table<R> extends CompoundWidget {
	private static final Logger LOGGER = LoggerFactory.getLogger(Table.class);

	/** A sort the user asked for with a click on a header: the column and the direction (NONE: no more sort). */
	public record SortChange(int column, SortDirection direction) {}

	/** The user sorted by a column (a click on its header, never a setter). */
	public static final WidgetEvent<SortChange> SORT_CHANGE = WidgetEvent.of(Table.class, "SORT_CHANGE");
	/** The user chose other rows (a click, a key, never a setter): the rows chosen, in the order of the choice. */
	public static final WidgetEvent<List<?>> SELECTION_CHANGE = WidgetEvent.of(Table.class, "SELECTION_CHANGE");
	/** The user activated a row (a double click, Enter): the row. */
	public static final WidgetEvent<Object> ACTIVATE = WidgetEvent.of(Table.class, "ACTIVATE");

	/** The node of a row: it knows its place in the model, to give the order back when the sort is removed. */
	private static final class RowNode<R> extends TreeNode<R> {
		private final int index;

		RowNode(final R row, final int index) {
			super(row, "", true);
			this.index = index;
		}
	}

	private final TreeView<R> view;
	private final TreeNode<R> root = new TreeNode<>(null, "");
	private final List<TableColumn<R>> columns = new ArrayList<>();
	private final List<R> rows = new ArrayList<>();
	private final Map<R, RowNode<R>> nodes = new IdentityHashMap<>();
	private int nextIndex = 0;
	private int sortColumn = -1;
	private SortDirection sortDirection = SortDirection.NONE;

	/** An empty table: add columns ({@link #column(TableColumn)}) and rows ({@link #setRows(List)}). */
	public Table() {
		this.view = TreeView.create(this.root);
		this.view.setStyleName("Table");
		this.view.setShowRoot(false);
		this.view.setFlat(true);
		this.view.setHoverRows(true);
		this.view.setStripedRows(true);
		this.view.setEmptyText("_T{ewol.table.empty}");
		this.root.setExpanded(true);
		this.view.subscribe(TreeView.SELECT, (final TreeNode<?> node) -> guard(this::selectionChanged));
		this.view.subscribe(TreeView.ACTIVATE, (final TreeNode<?> node) -> guard(() -> activated(node)));
		this.view.subscribe(TreeView.HEADER_CLICK, (final Integer column) -> guard(() -> headerClicked(column)));
		setPart(this.view);
	}

	/**
	 * @param <R> the type of the rows
	 * @return a new empty table
	 */
	public static <R> Table<R> create() {
		return new Table<>();
	}

	/** An error of a listener must not stop the interface. */
	private static void guard(final Runnable action) {
		try {
			action.run();
		} catch (final Throwable error) {
			LOGGER.error("Table: a listener failed", error);
		}
	}

	// ------------------------------------------------------------------ columns

	/**
	 * Add a column at the right of the others.
	 * @param described the column, described before (the table takes a copy of what it says now: changing the
	 *        description afterwards does not change the column of the table)
	 */
	public void addColumn(final TableColumn<R> described) {
		if (described == null) {
			throw new IllegalArgumentException("Table.addColumn(null): give a TableColumn");
		}
		// the table keeps the column as it is now: a later change of the description does not reach it
		final TableColumn<R> column = described.copy();
		this.columns.add(column);
		final TreeColumn treeColumn = new TreeColumn(column.getHeader(), column.getWidth(), renderer(column));
		treeColumn.setAlign(column.getAlign());
		treeColumn.setMinWidth(column.getMinWidth());
		treeColumn.setFlex(column.isFlex());
		treeColumn.setResizable(column.isResizable());
		treeColumn.setSortable(column.getOrder() != null);
		if (column.getText() != null) {
			final TableColumn<R> typed = column;
			treeColumn.setTextOf((final TreeNode<?> node) -> text(typed, node));
		}
		this.view.addColumn(treeColumn);
	}

	/**
	 * @param column the column to add
	 * @return this table for chaining
	 * @see #addColumn(TableColumn)
	 */
	public Table<R> column(final TableColumn<R> column) {
		addColumn(column);
		return this;
	}

	/** @return the number of columns */
	public int getColumnCount() {
		return this.columns.size();
	}

	/**
	 * @param index the column, 0 to the count less one
	 * @return its width on the screen, in logical pixels (what the user dragged it to, or the width of a flex column)
	 */
	public float getColumnWidth(final int index) {
		return this.view.getColumnWidth(index);
	}

	/**
	 * Fit a column to its content, as a double click on its border does: as wide as its header and its widest cell.
	 * Nothing is emitted.
	 * @param index the column
	 */
	public void fitColumn(final int index) {
		this.view.fitColumn(index);
	}

	@SuppressWarnings("unchecked")
	private static <R> String text(final TableColumn<R> column, final TreeNode<?> node) {
		final String text = column.getText().apply(((TreeNode<R>) node).getData());
		return text == null ? "" : text;
	}

	@SuppressWarnings("unchecked")
	private static <R> TreeCellRenderer renderer(final TableColumn<R> column) {
		return (final CompositingDrawing gc, final CompositingText text, final TreeNode<?> node, final Vector2f pos,
				final Vector2f size, final boolean selected) -> {
			final R row = ((TreeNode<R>) node).getData();
			if (column.getPainter() != null) {
				column.getPainter().paint(gc, text, row, pos, size, selected);
				return;
			}
			final String value = text(column, node);
			float left = pos.x();
			if (column.getAlign() != Alignment.LEFT && !value.isEmpty()) {
				final float room = Math.max(0.0f, size.x() - text.calculateSize(value).x());
				left += column.getAlign() == Alignment.RIGHT ? room : room / 2.0f;
			}
			text.setPos(new Vector2f(left, pos.y()));
			text.print(value);
		};
	}

	// ------------------------------------------------------------------ rows

	/**
	 * Show these rows: the table keeps the list as given. The choice is cleared (silently) and the sort in force
	 * applies to the new rows.
	 * @param rows the rows (not null; no null row, and no object twice: a row is known by its identity)
	 * @throws IllegalArgumentException for a null row or an object given twice; the table is left as it was
	 */
	public void setRows(final List<? extends R> rows) {
		if (rows == null) {
			throw new IllegalArgumentException("Table.setRows(null): give a list, empty for no row");
		}
		// everything is checked before the table changes
		final Map<R, Boolean> seen = new IdentityHashMap<>();
		for (final R row : rows) {
			if (row == null) {
				throw new IllegalArgumentException("Table.setRows: a row is null; a row is an object of the model");
			}
			if (seen.put(row, Boolean.TRUE) != null) {
				throw new IllegalArgumentException("Table.setRows: " + row + " is given twice; a row is known by its identity, "
						+ "give each row once (a new object per line)");
			}
		}
		this.rows.clear();
		this.nodes.clear();
		this.nextIndex = 0;
		final List<RowNode<R>> created = new ArrayList<>(rows.size());
		for (final R row : rows) {
			this.rows.add(row);
			final RowNode<R> node = new RowNode<>(row, this.nextIndex++);
			this.nodes.put(row, node);
			created.add(node);
		}
		this.view.setSelectedNode(null);
		this.root.removeAllChildren();
		this.root.addChildren(created);
		applySort();
	}

	/**
	 * @param rows the rows
	 * @return this table for chaining
	 * @see #setRows(List)
	 */
	public Table<R> rows(final List<? extends R> rows) {
		setRows(rows);
		return this;
	}

	/**
	 * Add a row at the end (it takes its place in the sort in force).
	 * @param row the row
	 * @throws IllegalArgumentException for null or an object the table has already
	 */
	public void addRow(final R row) {
		if (row == null) {
			throw new IllegalArgumentException("Table.addRow(null): a row is an object of the model");
		}
		if (this.nodes.containsKey(row)) {
			throw new IllegalArgumentException("Table.addRow: " + row + " is already a row; a row is known by its identity, "
					+ "give each row once (a new object per line)");
		}
		final RowNode<R> node = new RowNode<>(row, this.nextIndex++);
		this.rows.add(row);
		this.nodes.put(row, node);
		this.root.addChild(node);
		applySort();
	}

	/**
	 * Remove a row (compared by identity).
	 * @param row the row
	 * @return whether the table had it
	 */
	public boolean removeRow(final R row) {
		final RowNode<R> node = this.nodes.remove(row);
		if (node == null) {
			return false;
		}
		this.rows.removeIf(item -> item == row);
		this.root.removeChild(node);
		return true;
	}

	/** @return the rows in the order they were given, unmodifiable */
	public List<R> getRows() {
		return Collections.unmodifiableList(this.rows);
	}

	/** @return the rows in the order they are shown (the sort applied), a copy */
	public List<R> getSortedRows() {
		final List<R> out = new ArrayList<>(this.root.getChildren().size());
		for (final TreeNode<R> node : this.root.getChildren()) {
			out.add(node.getData());
		}
		return out;
	}

	/** @return the number of rows */
	public int getRowCount() {
		return this.rows.size();
	}

	/**
	 * Scroll to show a row.
	 * @param row a row of the table
	 */
	public void scrollToRow(final R row) {
		final RowNode<R> node = this.nodes.get(row);
		if (node != null) {
			this.view.scrollToNode(node);
		}
	}

	// ------------------------------------------------------------------ sort

	/** @return the column the rows are sorted by, -1 for none */
	public int getSortColumn() {
		return this.sortColumn;
	}

	/** @return the direction of the sort, NONE when the rows are in the order they were given */
	public SortDirection getSortDirection() {
		return this.sortDirection;
	}

	/**
	 * Sort by a column, from the code ({@link #SORT_CHANGE} is not emitted).
	 * @param column the column, 0 to the count less one (ignored for NONE)
	 * @param direction the direction, NONE for the order the rows were given
	 * @throws IllegalArgumentException for a column that does not exist or cannot sort
	 */
	public void setSort(final int column, final SortDirection direction) {
		if (direction == null || direction == SortDirection.NONE) {
			this.sortColumn = -1;
			this.sortDirection = SortDirection.NONE;
		} else {
			if (column < 0 || column >= this.columns.size()) {
				throw new IllegalArgumentException("Table.setSort(" + column + ", " + direction + "): the table has "
						+ this.columns.size() + " columns (0 to " + (this.columns.size() - 1) + ")");
			}
			if (this.columns.get(column).getOrder() == null) {
				throw new IllegalArgumentException("Table.setSort(" + column + ", " + direction + "): the column '"
						+ this.columns.get(column).getHeader() + "' does not sort; give it a text or a comparator");
			}
			this.sortColumn = column;
			this.sortDirection = direction;
		}
		applySort();
	}

	/**
	 * @param column the column
	 * @param direction the direction
	 * @return this table for chaining
	 * @see #setSort(int, SortDirection)
	 */
	public Table<R> sort(final int column, final SortDirection direction) {
		setSort(column, direction);
		return this;
	}

	private void applySort() {
		for (int index = 0; index < this.columns.size(); index++) {
			this.view.getColumns().get(index).setSort(index == this.sortColumn ? this.sortDirection : SortDirection.NONE);
		}
		final Comparator<TreeNode<R>> order;
		if (this.sortColumn < 0) {
			order = Comparator.comparingInt((final TreeNode<R> node) -> ((RowNode<R>) node).index);
		} else {
			final Comparator<? super R> byColumn = this.columns.get(this.sortColumn).getOrder();
			final Comparator<TreeNode<R>> ascending = (final TreeNode<R> left, final TreeNode<R> right) -> byColumn
					.compare(left.getData(), right.getData());
			order = this.sortDirection == SortDirection.DESCENDING ? ascending.reversed() : ascending;
		}
		this.root.sortChildren(order);
	}

	private void headerClicked(final int column) {
		final SortDirection next = column == this.sortColumn ? this.sortDirection.next() : SortDirection.ASCENDING;
		setSort(column, next);
		emit(SORT_CHANGE, new SortChange(column, next));
	}

	// ------------------------------------------------------------------ choice

	/** @return whether Ctrl and Shift choose many rows (false: one row at a time) */
	public boolean isMultiSelect() {
		return this.view.isMultiSelect();
	}

	/**
	 * @param multiSelect true to let the user choose many rows (Ctrl, Shift, Ctrl+A)
	 */
	public void setMultiSelect(final boolean multiSelect) {
		this.view.setMultiSelect(multiSelect);
	}

	/**
	 * @param multiSelect true for many rows
	 * @return this table for chaining
	 * @see #setMultiSelect(boolean)
	 */
	public Table<R> multiSelect(final boolean multiSelect) {
		setMultiSelect(multiSelect);
		return this;
	}

	/** @return the rows chosen, in the order of the choice (empty for none) */
	public List<R> getSelectedRows() {
		final List<R> out = new ArrayList<>();
		for (final TreeNode<R> node : this.view.getSelectedNodes()) {
			out.add(node.getData());
		}
		return out;
	}

	/** @return the row the keys move from (the last one chosen), null for none */
	public R getSelectedRow() {
		final TreeNode<R> node = this.view.getSelectedNode();
		return node == null ? null : node.getData();
	}

	/**
	 * Choose rows from the code ({@link #SELECTION_CHANGE} is not emitted). Without {@code multiSelect} only the first is
	 * kept.
	 * @param rows rows of the table, empty to choose none
	 * @throws IllegalArgumentException for a row that is not in the table
	 */
	public void setSelectedRows(final Collection<? extends R> rows) {
		final List<TreeNode<R>> chosen = new ArrayList<>(rows.size());
		for (final R row : rows) {
			final RowNode<R> node = this.nodes.get(row);
			if (node == null) {
				throw new IllegalArgumentException("Table.setSelectedRows: " + row + " is not a row of the table; give it with setRows or addRow first");
			}
			chosen.add(node);
		}
		this.view.setSelectedNodes(chosen);
	}

	/**
	 * @param rows the rows to choose
	 * @return this table for chaining
	 * @see #setSelectedRows(Collection)
	 */
	public Table<R> selectedRows(final Collection<? extends R> rows) {
		setSelectedRows(rows);
		return this;
	}

	/** Choose no row, from the code (nothing is emitted). */
	public void clearSelection() {
		this.view.setSelectedNode(null);
	}

	private void selectionChanged() {
		emit(SELECTION_CHANGE, getSelectedRows());
	}

	private void activated(final TreeNode<?> node) {
		emit(ACTIVATE, node.getData());
	}

	// ------------------------------------------------------------------ look

	/** @return the text shown while there is no row */
	public String getEmptyText() {
		return this.view.getEmptyText();
	}

	/**
	 * @param emptyText the text shown in the middle of the table while it has no row ({@code _T{key}} is translated),
	 *        null for none; "No items" by default
	 */
	public void setEmptyText(final String emptyText) {
		this.view.setEmptyText(emptyText);
	}

	/**
	 * @param emptyText the text of an empty table
	 * @return this table for chaining
	 * @see #setEmptyText(String)
	 */
	public Table<R> emptyText(final String emptyText) {
		setEmptyText(emptyText);
		return this;
	}

	/** @param zebra true (default) to shade every other row, with the theme's second background */
	public void setZebra(final boolean zebra) {
		this.view.setStripedRows(zebra);
	}

	/**
	 * @param zebra true to shade every other row
	 * @return this table for chaining
	 * @see #setZebra(boolean)
	 */
	public Table<R> zebra(final boolean zebra) {
		setZebra(zebra);
		return this;
	}

	/** @param hover true (default) to highlight the row under the pointer */
	public void setHover(final boolean hover) {
		this.view.setHoverRows(hover);
	}

	/**
	 * @param hover true to highlight the row under the pointer
	 * @return this table for chaining
	 * @see #setHover(boolean)
	 */
	public Table<R> hover(final boolean hover) {
		setHover(hover);
		return this;
	}

	/** Give the keyboard focus to the rows, as a click on them does. */
	public void focusRows() {
		this.view.requestFocus();
	}

	// ------------------------------------------------------------------ listeners

	/**
	 * Add a listener of {@link #SORT_CHANGE}, called for each click of the user on a sortable header.
	 * @param listener called with the column and the direction (not null)
	 * @return this table for chaining
	 */
	public Table<R> onSortChange(final Consumer<SortChange> listener) {
		subscribe(SORT_CHANGE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #SELECTION_CHANGE}, called each time the user chooses other rows.
	 * @param listener called with the rows chosen (not null)
	 * @return this table for chaining
	 */
	@SuppressWarnings("unchecked")
	public Table<R> onSelectionChange(final Consumer<List<R>> listener) {
		subscribe(SELECTION_CHANGE, listener == null ? null : (final List<?> rows) -> listener.accept((List<R>) rows));
		return this;
	}

	/**
	 * Add a listener of {@link #ACTIVATE}, called each time the user activates a row (a double click, Enter).
	 * @param listener called with the row (not null)
	 * @return this table for chaining
	 */
	@SuppressWarnings("unchecked")
	public Table<R> onActivate(final Consumer<R> listener) {
		subscribe(ACTIVATE, listener == null ? null : (final Object row) -> listener.accept((R) row));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Table<R> onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Table<R> onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Table<R> id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Table<R> tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Table<R> tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Table<R> shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Table<R> visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Table<R> grow() {
		super.grow();
		return this;
	}

	@Override
	public Table<R> grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Table<R> stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Table<R> stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Table<R> align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Table<R> minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Table<R> minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Table<R> minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Table<R> maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Table<R> maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Table<R> maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Table<R> width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Table<R> height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Table<R> widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Table<R> heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Table<R> clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Table<R> clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Table<R> focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Table<R> tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Table<R> style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Table<R> disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Table<R> cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
