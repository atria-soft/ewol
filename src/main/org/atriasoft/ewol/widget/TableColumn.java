/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.Comparator;
import java.util.function.Function;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.compositing.CompositingText;

/**
 * A column of a {@link Table}: its header, how a cell shows a row, its alignment, its widths and its order. Describe it
 * before giving it to {@link Table#column(TableColumn)}: the table takes a copy of what it says then.
 * <pre>{@code
 * TableColumn.of("_T{files.name}", (final File file) -> file.name())     // the text of a cell
 *         .width(200).minWidth(80).flex()                                // preferred and least width, takes the rest
 * TableColumn.of("_T{files.size}", (final File file) -> Formats.bytes(file.size()))
 *         .align(Alignment.RIGHT).comparator(Comparator.comparingLong(File::size))
 * }</pre>
 * <p>A column sorts when it has a text (the order of the texts, without the case) or a comparator of its own, unless
 * {@link #unsortable()}.</p>
 * @param <R> the type of the rows
 */
public final class TableColumn<R> {

	/**
	 * Draws the cell of a row by itself (a bar, a color swatch, an icon): a cell is a drawing, not a widget, so that ten
	 * thousand rows cost only the ones in view.
	 * @param <R> the type of the rows
	 */
	@FunctionalInterface
	public interface Painter<R> {
		/**
		 * @param gc the shapes of the table
		 * @param text the text of the table
		 * @param row the row of the cell
		 * @param pos the bottom left corner of the cell, in the coordinates of the widget (the cell is clipped)
		 * @param size the size of the cell
		 * @param selected whether the row is chosen
		 */
		void paint(final CompositingDrawing gc, final CompositingText text, final R row, final Vector2f pos,
				final Vector2f size, final boolean selected);
	}

	private final String header;
	private final Function<R, String> text;
	private Painter<R> painter = null;
	private Alignment align = Alignment.LEFT;
	private float width = 100.0f;
	private float minWidth = 0.0f;
	private boolean flex = false;
	private boolean resizable = true;
	private boolean sortable = true;
	private Comparator<? super R> comparator = null;
	private CellEditor<R> editor = null;

	private TableColumn(final String header, final Function<R, String> text) {
		this.header = header;
		this.text = text;
	}

	/**
	 * A column whose cell is the text of the row.
	 * @param header the header ({@code _T{key}} is translated)
	 * @param text the text of the cell of a row (not null; null for a row gives an empty cell)
	 * @param <R> the type of the rows
	 * @return the column
	 */
	public static <R> TableColumn<R> of(final String header, final Function<R, String> text) {
		if (text == null) {
			throw new IllegalArgumentException("TableColumn.of(\"" + header + "\", null): give the text of a cell, or use TableColumn.painted(header, painter)");
		}
		return new TableColumn<>(header, text);
	}

	/**
	 * A column whose cell is drawn by the application. It sorts only with a {@link #comparator(Comparator)}.
	 * @param header the header ({@code _T{key}} is translated)
	 * @param painter the drawing of a cell
	 * @param <R> the type of the rows
	 * @return the column
	 */
	public static <R> TableColumn<R> painted(final String header, final Painter<R> painter) {
		if (painter == null) {
			throw new IllegalArgumentException("TableColumn.painted(\"" + header + "\", null): give the drawing of a cell");
		}
		final TableColumn<R> column = new TableColumn<>(header, null);
		column.painter = painter;
		return column;
	}

	/**
	 * @param align the alignment of the header and of the text of the cells: LEFT (default), CENTER or RIGHT
	 * @return this column
	 */
	public TableColumn<R> align(final Alignment align) {
		if (align != Alignment.LEFT && align != Alignment.CENTER && align != Alignment.RIGHT) {
			throw new IllegalArgumentException("TableColumn.align(" + align + "): give LEFT, CENTER or RIGHT");
		}
		this.align = align;
		return this;
	}

	/**
	 * @param width the preferred width in logical pixels (100 by default)
	 * @return this column
	 */
	public TableColumn<R> width(final float width) {
		this.width = Math.max(1.0f, width);
		return this;
	}

	/**
	 * @param minWidth the least width in logical pixels, for the drag of the user and for a flex column in a narrow
	 *        table (0: the default of the view)
	 * @return this column
	 */
	public TableColumn<R> minWidth(final float minWidth) {
		this.minWidth = Math.max(0.0f, minWidth);
		return this;
	}

	/**
	 * A width the user cannot change.
	 * @param width the width in logical pixels
	 * @return this column
	 */
	public TableColumn<R> fixedWidth(final float width) {
		this.width = Math.max(1.0f, width);
		this.resizable = false;
		return this;
	}

	/**
	 * The column takes the width the others leave (one column per table).
	 * @return this column
	 */
	public TableColumn<R> flex() {
		this.flex = true;
		return this;
	}

	/**
	 * The order of the column.
	 * @param comparator the order of two rows, smallest first
	 * @return this column
	 */
	public TableColumn<R> comparator(final Comparator<? super R> comparator) {
		this.comparator = comparator;
		return this;
	}

	/**
	 * A header that does nothing when clicked.
	 * @return this column
	 */
	public TableColumn<R> unsortable() {
		this.sortable = false;
		return this;
	}

	/**
	 * How the user edits the cells of the column, when the table is {@link Table#editable(boolean)}.
	 * @param editor a text, a number, a choice or a check mark; null for a column the user cannot edit
	 * @return this column
	 */
	public TableColumn<R> editor(final CellEditor<R> editor) {
		this.editor = editor;
		return this;
	}

	/** @return the editor of the cells, null when the column cannot be edited */
	public CellEditor<R> getEditor() {
		return this.editor;
	}

	/** @return a copy of the column as it is now: what {@link Table} keeps, so that a later change of this one does not reach it */
	TableColumn<R> copy() {
		final TableColumn<R> out = new TableColumn<>(this.header, this.text);
		out.painter = this.painter;
		out.align = this.align;
		out.width = this.width;
		out.minWidth = this.minWidth;
		out.flex = this.flex;
		out.resizable = this.resizable;
		out.sortable = this.sortable;
		out.comparator = this.comparator;
		out.editor = this.editor;
		return out;
	}

	/** @return the header text */
	public String getHeader() {
		return this.header;
	}

	/** @return the text of a cell for a row, null for a painted column */
	public Function<R, String> getText() {
		return this.text;
	}

	/** @return the drawing of a cell, null for a text column */
	public Painter<R> getPainter() {
		return this.painter;
	}

	/** @return the alignment */
	public Alignment getAlign() {
		return this.align;
	}

	/** @return the preferred width in logical pixels */
	public float getWidth() {
		return this.width;
	}

	/** @return the least width in logical pixels, 0 for the default of the view */
	public float getMinWidth() {
		return this.minWidth;
	}

	/** @return whether the column takes the width the others leave */
	public boolean isFlex() {
		return this.flex;
	}

	/** @return whether the user can drag the border of the column */
	public boolean isResizable() {
		return this.resizable;
	}

	/** @return the order of the column: its comparator, else the order of the texts (without the case), null for none */
	public Comparator<? super R> getOrder() {
		if (!this.sortable) {
			return null;
		}
		if (this.comparator != null) {
			return this.comparator;
		}
		if (this.text == null) {
			return null;
		}
		return (final R left, final R right) -> {
			final String leftText = this.text.apply(left);
			final String rightText = this.text.apply(right);
			return String.CASE_INSENSITIVE_ORDER.compare(leftText == null ? "" : leftText, rightText == null ? "" : rightText);
		};
	}
}
