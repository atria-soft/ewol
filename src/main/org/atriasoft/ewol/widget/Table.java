/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.compositing.CompositingDrawing.StrokeCap;
import org.atriasoft.ewol.compositing.CompositingDrawing.StrokeJoin;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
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
 * <p><b>Edit.</b> With {@link #setEditable(boolean) editable}, a column that has a {@link CellEditor}
 * ({@link TableColumn#editor(CellEditor)}) is edited in place: F2 on the chosen row (the first editable cell, or the cell
 * the user clicked last) or a double click on the cell puts the editor over the cell; Enter writes it, Tab and Shift+Tab
 * write it and go to the next or the previous editable cell, Escape drops it. A click elsewhere, a focus that goes, a
 * sort or a scroll that takes the row out of view write it too (a text that fails its validation is dropped then).
 * A check cell shows a check mark and a click or Space toggles it. Enter and a double click on a cell with no editor
 * stay {@link #ACTIVATE}. The editor writes into the row with its setter, then {@link #CELL_EDIT} says what the user
 * changed ({@link #onCellEdit(Consumer)}; never for a setter of the code).</p>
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

	/**
	 * A cell the user edited: the row (already written by the setter of the editor), the column, and the text of the
	 * column before and after.
	 * @param <R> the type of the rows
	 */
	public record CellEdit<R>(R row, int column, String oldText, String newText) {}

	/** The user edited a cell (never a setter of the code): a {@link CellEdit}. */
	public static final WidgetEvent<CellEdit<?>> CELL_EDIT = WidgetEvent.of(Table.class, "CELL_EDIT");

	/** The node of a row: it knows its place in the model, to give the order back when the sort is removed. */
	private static final class RowNode<R> extends TreeNode<R> {
		private final int index;

		RowNode(final R row, final int index) {
			super(row, "", true);
			this.index = index;
		}
	}

	/** The edit in progress: a cell, its editor over it, and the text it had when the edit began. */
	private static final class Edit<R> {
		private final RowNode<R> node;
		private final int column;
		private final CellEditor.Session session;
		private final String oldText;
		/** Where the editor was placed last (x, y, width, height), null before its first placement. */
		private float[] rect = null;
		/** Whether the editor got the keyboard (done once, at its first placement). */
		private boolean focused = false;
		/** Whether the end of the edit is asked for the next frame (the cell is no more shown). */
		private boolean endPosted = false;
		/** The listener of the presses anywhere in the window, null when the table is in none. */
		private Subscription presses = null;

		Edit(final RowNode<R> node, final int column, final CellEditor.Session session, final String oldText) {
			this.node = node;
			this.column = column;
			this.session = session;
			this.oldText = oldText;
		}
	}

	private final TreeView<R> view;
	private final TreeNode<R> root = new TreeNode<>(null, "");
	private boolean editable = false;
	private Edit<R> editing = null;
	/** The frame timer that watches the table while it is edited (a hidden ancestor is seen nowhere else), null when none. */
	private Subscription watch = null;
	/** Tab (1) or Shift+Tab (-1) pressed in the list of a choice editor, until the list has closed; 0 for none. */
	private int pendingMove = 0;
	/** The column the user clicked last (or moved to with Tab): where F2 and Space act, -1 when unknown. */
	private int focusedColumn = -1;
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
	private TreeCellRenderer renderer(final TableColumn<R> column) {
		return (final CompositingDrawing gc, final CompositingText text, final TreeNode<?> node, final Vector2f pos,
				final Vector2f size, final boolean selected) -> {
			final R row = ((TreeNode<R>) node).getData();
			if (column.getEditor() != null && column.getEditor().isBool()) {
				drawCheck(gc, column, column.getEditor().isChecked(row), pos, size);
				return;
			}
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

	/** The box of a check cell, with its check mark when it is on: the colour and the side come from the theme. */
	private void drawCheck(final CompositingDrawing gc, final TableColumn<R> column, final boolean checked, final Vector2f pos,
			final Vector2f size) {
		final int state = this.view.getStyleState();
		final Color color = this.view.getStyle().color("check-color", state, Color.GRAY);
		final float side = Math.min(px(this.view.getStyle().number("check-size", state, 14.0f)), Math.max(1.0f, size.y()));
		float left = pos.x();
		if (column.getAlign() == Alignment.RIGHT) {
			left += Math.max(0.0f, size.x() - side);
		} else if (column.getAlign() == Alignment.CENTER) {
			left += Math.max(0.0f, (size.x() - side) / 2.0f);
		}
		final float bottom = pos.y() + (size.y() - side) / 2.0f;
		gc.setColor(color);
		gc.setPos(new Vector2f(left, bottom));
		final float border = Math.max(1.0f, px(this.view.getStyle().number("check-border", state, 1.0f)));
		final float radius = px(this.view.getStyle().number("check-radius", state, 2.0f));
		gc.rectangleBorderRadius(new Vector2f(side, side), border, radius);
		if (checked) {
			final float[] mark = { left + side * 0.22f, bottom + side * 0.52f, left + side * 0.42f, bottom + side * 0.28f,
					left + side * 0.78f, bottom + side * 0.74f };
			gc.polyline(mark, Math.max(1.5f, side * 0.14f), StrokeJoin.ROUND, StrokeCap.ROUND);
		}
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
		cancelEdit();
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
		if (this.editing != null && this.editing.node == node) {
			cancelEdit();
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
		endEdit();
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

	// ------------------------------------------------------------------ edit

	/** @return whether the user can edit the cells of the columns that have an editor (false by default) */
	public boolean isEditable() {
		return this.editable;
	}

	/**
	 * @param editable true to let the user edit the cells of the columns that have an editor
	 *        ({@link TableColumn#editor(CellEditor)}): F2, a double click, a click on a check cell. False ends the edit in
	 *        progress without writing it
	 */
	public void setEditable(final boolean editable) {
		if (!editable) {
			cancelEdit();
		}
		this.editable = editable;
		this.view.requestRedraw();
	}

	/**
	 * @param editable true to let the user edit the cells
	 * @return this table for chaining
	 * @see #setEditable(boolean)
	 */
	public Table<R> editable(final boolean editable) {
		setEditable(editable);
		return this;
	}

	/** Where a cell is drawn (x, y of its bottom left, width, height), null when it is not wholly shown: for the tests. */
	float[] cellBounds(final R row, final int column) {
		final RowNode<R> node = this.nodes.get(row);
		return node == null ? null : this.view.cellBounds(node, column);
	}

	/** The part of the table that shows rows (x, y, width, height), the editor is cut by it: for the tests. */
	float[] rowsArea() {
		return this.view.rowsArea();
	}

	/** The column the user clicked last or moved to with Tab, -1 when unknown: for the tests. */
	int focusedColumn() {
		return this.focusedColumn;
	}

	/** Scroll the rows by pixels, as the wheel does without its steps (x right, y down): for the tests. */
	void scrollRowsBy(final float x, final float y) {
		this.view.scrollPixels(x, y);
	}

	/** @return whether a cell is being edited now */
	public boolean isEditing() {
		return this.editing != null;
	}

	/** The text of a cell: the text of its column, else what its editor shows of the row. */
	private String cellText(final int column, final R row) {
		final TableColumn<R> described = this.columns.get(column);
		String out = null;
		if (described.getText() != null) {
			out = described.getText().apply(row);
		} else if (described.getEditor() != null) {
			out = described.getEditor().describe(row);
		}
		return out == null ? "" : out;
	}

	/** Whether the user can start a typed edit (not a check) in this column. */
	private boolean isTypedColumn(final int column) {
		return this.editable && column >= 0 && column < this.columns.size() && this.columns.get(column).getEditor() != null
				&& !this.columns.get(column).getEditor().isBool();
	}

	private boolean isBoolColumn(final int column) {
		return this.editable && column >= 0 && column < this.columns.size() && this.columns.get(column).getEditor() != null
				&& this.columns.get(column).getEditor().isBool();
	}

	/** Open the editor of a cell (a check is toggled). */
	private boolean startEdit(final RowNode<R> node, final int column) {
		if (!this.editable || column < 0 || column >= this.columns.size()) {
			return false;
		}
		final CellEditor<R> editor = this.columns.get(column).getEditor();
		if (editor == null) {
			return false;
		}
		if (this.editing != null) {
			if (this.editing.node == node && this.editing.column == column) {
				return true;
			}
			if (!finishEdit(true, false)) {
				return false;
			}
		}
		if (editor.isBool()) {
			toggleBool(node, column);
			return true;
		}
		final R row = node.getData();
		final String oldText = cellText(column, row);
		final CellEditor.Session session = editor.open(row, oldText);
		final Widget widget = session.widget();
		final Edit<R> edit = new Edit<>(node, column, session, oldText);
		this.editing = edit;
		widget.setParent(this);
		widget.onBlur(() -> editorBlurred(edit));
		if (widget instanceof final Select<?> select) {
			select.setPopupClosedHook(() -> popupClosed(edit));
			select.setPopupTabHook((final int direction) -> this.pendingMove = direction);
		}
		// the state is complete before the listeners of the selection are called
		this.focusedColumn = column;
		this.view.setFocusHeldByEditor(true);
		this.view.scrollToNode(node);
		this.view.scrollToColumn(column);
		if (this.watch == null) {
			this.watch = Ewol.every(Duration.ZERO, this::watchShown);
		}
		final Window window = getWindow();
		if (window != null) {
			edit.presses = window.watchPresses(this, (final Vector2f pos) -> pressedAnywhere(edit, pos));
		}
		widget.measure();
		requestRedraw();
		if (this.view.getSelectedNode() != node) {
			// the user moved to this row (Tab, F2, a double click): the selection says so as a click on it would
			this.view.selectNodeByUser(node);
		}
		return true;
	}

	/** Every frame while a cell is edited: a table no more shown in the tree (a parent hidden, a page gone) ends its edit. */
	private void watchShown() {
		if (this.editing == null) {
			stopWatch();
		} else if (!isShownInTree()) {
			endEdit();
		}
	}

	private void stopWatch() {
		final Subscription running = this.watch;
		this.watch = null;
		if (running != null) {
			running.unsubscribe();
		}
	}

	/** The cell of the edit is no more shown: the edit ends at the next frame, never from the drawing. */
	private void endEditLater(final Edit<R> edit) {
		if (edit.endPosted) {
			return;
		}
		edit.endPosted = true;
		Ewol.runLater(() -> {
			if (this.editing == edit) {
				endEdit();
			}
		});
	}

	@Override
	protected void onDispose() {
		stopWatch();
		super.onDispose();
	}

	private void toggleBool(final RowNode<R> node, final int column) {
		final R row = node.getData();
		final String oldText = cellText(column, row);
		this.columns.get(column).getEditor().toggle(row);
		committed(node, column, oldText);
	}

	/** The row has just been written by an editor: sort again, keep it shown and say what changed. */
	private void committed(final RowNode<R> node, final int column, final String oldText) {
		final R row = node.getData();
		this.view.requestRedraw();
		if (this.nodes.get(row) != node) {
			return;
		}
		if (this.sortColumn >= 0) {
			applySort();
		}
		scrollToRow(row);
		final String newText = cellText(column, row);
		if (!Objects.equals(oldText, newText)) {
			guard(() -> emit(CELL_EDIT, new CellEdit<R>(row, column, oldText, newText)));
		}
	}

	/**
	 * End the edit in progress.
	 * @param commit write the content into the row; when it is wrong the editor stays open (red, with its message) and the
	 *        result is false
	 * @param refocus give the keyboard back to the rows
	 * @return whether the edit is over
	 */
	private boolean finishEdit(final boolean commit, final boolean refocus) {
		final Edit<R> edit = this.editing;
		if (edit == null) {
			return true;
		}
		final Widget widget = edit.session.widget();
		if (commit) {
			final String error = edit.session.error();
			if (error != null) {
				edit.session.fail(error);
				widget.setTooltip(error);
				final Window window = getWindow();
				if (window != null) {
					window.getTooltipManager().onKeyboardFocus(widget);
				}
				return false;
			}
		}
		this.editing = null;
		stopWatch();
		if (edit.presses != null) {
			edit.presses.unsubscribe();
			edit.presses = null;
		}
		this.view.setFocusHeldByEditor(false);
		this.pendingMove = 0;
		if (widget instanceof final Select<?> select) {
			// a table no more shown leaves no list open over nothing
			select.closePopupFromTable();
		}
		final boolean hadFocus = widget.isFocused();
		widget.setTooltip(null);
		final Window window = getWindow();
		if (window != null) {
			window.getTooltipManager().dismiss();
		}
		widget.removeParent();
		if ((refocus || hadFocus) && isShownInTree()) {
			this.view.requestFocus(FocusCause.POINTER);
		}
		requestRedraw();
		if (commit && edit.session.isChanged()) {
			try {
				edit.session.apply();
			} catch (final Throwable error) {
				LOGGER.error("Table: the setter of an editor failed", error);
			}
			committed(edit.node, edit.column, edit.oldText);
		}
		return true;
	}

	/** End the edit by writing it, or dropping it when what is typed cannot be written. */
	private void endEdit() {
		final Edit<R> edit = this.editing;
		if (edit != null) {
			finishEdit(edit.session.error() == null, false);
		}
	}

	private void cancelEdit() {
		finishEdit(false, false);
	}

	private void editorBlurred(final Edit<R> edit) {
		if (this.editing != edit) {
			return;
		}
		if (edit.session.widget() instanceof final Select<?> select && select.isPopupOpen()) {
			return;
		}
		endEdit();
	}

	/**
	 * A press somewhere in the window, before it is dispatched: one outside the table ends the edit, even on a widget that
	 * takes no focus (a press in the table is the table's: a row, the scrollbar, the header). The open list of a choice
	 * editor takes the presses itself.
	 */
	private void pressedAnywhere(final Edit<R> edit, final Vector2f pos) {
		if (this.editing != edit) {
			return;
		}
		if (edit.session.widget() instanceof final Select<?> select && select.isPopupOpen()) {
			return;
		}
		final Vector2f origin = getOrigin();
		final Vector2f size = getSize();
		if (pos.x() >= origin.x() && pos.x() < origin.x() + size.x() && pos.y() >= origin.y() && pos.y() < origin.y() + size.y()) {
			return;
		}
		endEdit();
	}

	private void popupClosed(final Edit<R> edit) {
		final int move = this.pendingMove;
		this.pendingMove = 0;
		if (this.editing != edit) {
			return;
		}
		if (move != 0) {
			// Tab in the list: the highlighted item was chosen, the edit goes on to the next cell
			moveEdit(move);
			return;
		}
		// a click outside the list is swallowed by the list (nothing else gets the press), so the rows may take the keyboard
		finishEdit(true, true);
	}

	/** Tab (1) and Shift+Tab (-1): write this edit and open the next or the previous editable cell. */
	private boolean moveEdit(final int direction) {
		final Edit<R> edit = this.editing;
		if (edit == null) {
			return false;
		}
		final RowNode<R> from = edit.node;
		int column = edit.column;
		if (!finishEdit(true, false)) {
			return true;
		}
		final List<TreeNode<R>> order = this.root.getChildren();
		int rowIndex = order.indexOf(from);
		while (rowIndex >= 0) {
			column += direction;
			if (column < 0 || column >= this.columns.size()) {
				rowIndex += direction;
				if (rowIndex < 0 || rowIndex >= order.size()) {
					break;
				}
				column = direction > 0 ? -1 : this.columns.size();
				continue;
			}
			if (isTypedColumn(column)) {
				startEdit((RowNode<R>) order.get(rowIndex), column);
				return true;
			}
		}
		this.view.requestFocus(FocusCause.POINTER);
		return true;
	}

	/** Place the editor over its cell (called after each regeneration of the rows, never from a layout). */
	private void positionEditor() {
		final Edit<R> edit = this.editing;
		if (edit == null) {
			return;
		}
		final float[] cell = this.view.cellFrame(edit.node, edit.column);
		if (cell == null) {
			if (edit.focused || this.view.getSize().y() > 0.0f) {
				// the row went wholly out of view (scroll, removal), or it never was placed (the rows are laid out and the
				// cell is not there): the edit is over, so Enter, Escape and Tab are no more taken. The setter, the sort
				// and the event of the end are not run from the drawing: the next frame does
				endEditLater(edit);
			}
			return;
		}
		final Widget widget = edit.session.widget();
		widget.measure();
		final Vector2f min = widget.getMeasuredMinSize();
		final float right = getOrigin().x() + getSize().x();
		final float width = Math.min(Math.max(cell[2], min.x()), Math.max(cell[2], right - cell[0]));
		final float height = Math.max(cell[3], min.y());
		final float[] rect = { cell[0], cell[1] + (cell[3] - height) / 2.0f, width, height };
		if (edit.rect == null || !Arrays.equals(edit.rect, rect)) {
			edit.rect = rect;
			placeChild(widget, new Vector2f(rect[0], rect[1]), new Vector2f(width, height));
		}
		if (!edit.focused) {
			edit.focused = true;
			edit.session.focus();
		}
		widget.systemRegenerateDisplay();
	}

	@Override
	public List<Widget> getChildren() {
		return this.editing == null ? List.of() : List.of(this.editing.session.widget());
	}

	@Override
	public void setVisible(final boolean visible) {
		if (!visible) {
			// a table that is no more shown keeps no edit: what is typed is written, or dropped when it cannot be
			endEdit();
		}
		super.setVisible(visible);
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		if (this.editing != null) {
			// the cell moved perhaps: the next regeneration places the editor again (no layout is asked from here)
			this.editing.rect = null;
		}
	}

	@Override
	protected void regenerateDisplay() {
		super.regenerateDisplay();
		positionEditor();
	}

	@Override
	protected void systemDraw(final DrawProperty displayProp) {
		super.systemDraw(displayProp);
		final Edit<R> edit = this.editing;
		if (edit != null && edit.rect != null && !this.propertyHide) {
			edit.session.widget().systemDraw(clipToRows(clipOf(displayProp)));
		}
	}

	/** The part of a draw area that lies over the rows of the table: an editor half out of the rows is cut by them. */
	private DrawProperty clipToRows(final DrawProperty area) {
		final float[] rows = this.view.rowsArea();
		return area.withLimitKeepingRing(new Vector2f(rows[0], rows[1]), new Vector2f(rows[2], rows[3]));
	}

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		final Edit<R> edit = this.editing;
		if (edit != null && edit.rect != null && !this.propertyHide) {
			final float[] rect = edit.rect;
			final float[] rows = this.view.rowsArea();
			if (pos.x() >= rect[0] && pos.x() < rect[0] + rect[2] && pos.y() >= rect[1] && pos.y() < rect[1] + rect[3]
					&& pos.x() >= rows[0] && pos.x() < rows[0] + rows[2] && pos.y() >= rows[1] && pos.y() < rows[1] + rows[3]) {
				final Widget hit = edit.session.widget().getWidgetAtPos(pos);
				if (hit != null) {
					return hit;
				}
			}
		}
		return super.getWidgetAtPos(pos);
	}

	@Override
	protected void requestDestroyFromChild(final EwolObject child) {
		if (this.editing != null && child == this.editing.session.widget()) {
			this.editing = null;
			stopWatch();
			this.view.setFocusHeldByEditor(false);
			requestRedraw();
			return;
		}
		super.requestDestroyFromChild(child);
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return super.onEventEntry(event);
		}
		final Character value = event.getChar();
		final boolean character = event.type() == KeyKeyboard.CHARACTER && value != null;
		final Edit<R> edit = this.editing;
		if (edit != null) {
			if (!isShownInTree()) {
				// a page that went away under the edit: the keys are not ours
				endEdit();
				return false;
			}
			if (edit.session.widget() instanceof final Select<?> select && select.isPopupOpen()) {
				return false;
			}
			if (event.isEnter()) {
				finishEdit(true, true);
				return true;
			}
			if (character && value == 0x1B) {
				finishEdit(false, true);
				return true;
			}
			if (character && value == '\t' && (event.specialKey() == null || !event.specialKey().getCtrl())) {
				// Ctrl+Tab is the tab view's (the page switch)
				return moveEdit(event.specialKey() != null && event.specialKey().getShift() ? -1 : 1);
			}
			return false;
		}
		if (!this.editable) {
			return super.onEventEntry(event);
		}
		final TreeNode<R> selected = this.view.getSelectedNode();
		final RowNode<R> node = selected == null ? null : this.nodes.get(selected.getData());
		if (node == null) {
			return super.onEventEntry(event);
		}
		if (event.type() == KeyKeyboard.F2 && !event.repeat()) {
			int column = this.focusedColumn;
			if (!isTypedColumn(column)) {
				column = -1;
				for (int index = 0; index < this.columns.size() && column < 0; index++) {
					if (isTypedColumn(index)) {
						column = index;
					}
				}
			}
			return column >= 0 && startEdit(node, column);
		}
		if (character && value == ' ' && !event.repeat()) {
			int column = this.focusedColumn;
			if (!isBoolColumn(column)) {
				column = -1;
				for (int index = 0; index < this.columns.size() && column < 0; index++) {
					if (isBoolColumn(index)) {
						column = index;
					}
				}
			}
			if (column >= 0) {
				toggleBool(node, column);
				return true;
			}
		}
		return super.onEventEntry(event);
	}

	@Override
	protected boolean systemEventInput(final InputSystem event) {
		if (event.dest() == this.view && pointerOnRows(event.event())) {
			return true;
		}
		return super.systemEventInput(event);
	}

	/**
	 * A press on the rows, seen before the rows use it: it records the column, ends an edit a click on no row leaves, and
	 * takes a double click on an editable cell and a click on a check.
	 * @return whether the press is used
	 */
	private boolean pointerOnRows(final EventInput event) {
		if (event.type() != KeyType.mouse || event.inputId() != 1) {
			return false;
		}
		final boolean single = event.status() == KeyStatus.pressSingle;
		final boolean twice = event.status() == KeyStatus.pressDouble;
		if (!single && !twice) {
			return false;
		}
		final TreeNode<R> hit = this.view.nodeAtPosition(event.pos());
		if (hit == null) {
			// a press on a scrollbar scrolls (as it always does) and leaves the edit alone; the editor stays under it
			if (!this.view.isOnScrollbar(event.pos())) {
				endEdit();
			}
			return false;
		}
		final int column = this.view.columnAtPosition(event.pos());
		if (column >= 0) {
			this.focusedColumn = column;
		}
		final RowNode<R> node = this.nodes.get(hit.getData());
		if (node == null || !this.editable) {
			return false;
		}
		if (isBoolColumn(column)) {
			// two quick clicks are two toggles (the second arrives as a double press), never an activation
			endEdit();
			this.view.requestFocus(FocusCause.POINTER);
			toggleBool(node, column);
			return true;
		}
		if (twice && isTypedColumn(column)) {
			return startEdit(node, column);
		}
		return false;
	}

	// ------------------------------------------------------------------ listeners

	/**
	 * Add a listener of {@link #CELL_EDIT}, called each time the user edited a cell and the text of the column changed (a
	 * setter of the code does not call it). The row is already written.
	 * @param listener called with the row, the column, and the text of the column before and after (not null)
	 * @return this table for chaining
	 */
	@SuppressWarnings("unchecked")
	public Table<R> onCellEdit(final Consumer<CellEdit<R>> listener) {
		subscribe(CELL_EDIT, listener == null ? null : (final CellEdit<?> edit) -> listener.accept((CellEdit<R>) edit));
		return this;
	}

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
