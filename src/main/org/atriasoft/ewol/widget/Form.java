/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import org.atriasoft.etk.math.Vector2f;

/**
 * A form: rows of a label and its field, from the top. The labels make a column as wide as the widest of them; the
 * fields make the column on their right, which takes the rest of the width, and a field fills it. A widget alone
 * ({@code row(widget)}: a check box, a note, the buttons) sits in the column of the fields at its natural size.
 *
 * <pre>{@code
 * Form.create()
 *         .row("Name", TextField.create().placeholder("Name"))
 *         .row("Quality", Select.create(Quality.values()))
 *         .row(CheckBox.create("Administrator"));
 * form.error(name, "The name is required");     // the field turns red, the message shows under it
 * form.error(name, null);                       // valid again: the message and its room are gone
 * }</pre>
 *
 * <p>A field the user must correct is marked, and told, with {@link #error(Widget, String)}: the message shows under
 * the field, and takes no room while there is none.</p>
 *
 * <p>12 pixels between the labels and the fields, 8 between the rows ({@code gap(column, row)} changes them);
 * {@code columnWidth(0, width)} gives the labels a width (two forms one above the other, aligned). A form stretches
 * across its slot, like a layout. The label of a field that is at least twice as high as the label (a list, a tall
 * area) sits at the top of its row, not at its middle; with only widgets alone ({@code row(widget)}) the 12 pixels
 * of the labels' column are not left empty at the left.</p>
 *
 * <p>A form is a compound widget, built by composition: it holds a {@link Grid} of two columns that nobody else can
 * reach, and is made of rows only: it has none of the {@code add}, {@code put} or {@code setContent} of a grid or a
 * container (the ones it inherits from its single-child base throw and name {@code row(...)}).</p>
 */
public final class Form extends CompoundWidget {
	/** Between the column of the labels and the one of the fields, in logical pixels. */
	public static final float COLUMN_GAP = 12.0f;
	/** Between two rows, in logical pixels. */
	public static final float ROW_GAP = 8.0f;
	/** Between a field and its error message, in logical pixels (at most the gap between the rows). */
	public static final float ERROR_GAP = 2.0f;

	/** The grid of two columns, labels then fields: what the form is made of. */
	private static final class FormGrid extends Grid {
		FormGrid() {
			setColumnWeights(0, 1);
		}

		/** The width, in pixels of the screen, the messages wrapped on at the last measure. */
		private float wrappedAt = 0.0f;

		/** The error message of a row is the odd grid row under it, in the column of the fields. */
		private static boolean isMessage(final Cell cell) {
			return cell.row % 2 == 1 && cell.column == 1 && cell.widget instanceof Label;
		}

		/** A message wraps: it is no part of the natural width of the column of the fields (or a long one would
		 * push the form out of its window). */
		@Override
		boolean countsInColumnWidth(final Cell cell) {
			return !isMessage(cell);
		}

		/** A message wraps on the width of its field: the column of the fields, as wide as it will be laid out. */
		@Override
		void fitToColumn(final Cell cell, final float columnWidth) {
			if (isMessage(cell)) {
				this.wrappedAt = columnWidth;
				((Label) cell.widget).setWrapWidth(columnWidth);
			}
		}

		/** A column wider or narrower than the messages were measured for (the window was resized): measure again. */
		@Override
		void onColumnWidths(final float[] widths) {
			if (widths.length < 2 || Math.abs(widths[1] - this.wrappedAt) <= 0.5f) {
				return;
			}
			for (final Widget child : getChildren()) {
				if (child instanceof final Label label && label.isVisible() && !label.getText().isEmpty()
						&& label.hasWrapWidth()) {
					requestLayout();
					return;
				}
			}
		}

		/** The error line of a row is the odd grid row under it: it sits closer to its field than a row would. */
		@Override
		float rowGapBefore(final int row, final float rowGap) {
			return row % 2 == 1 ? Math.min(rowGap, Math.round(px(ERROR_GAP))) : rowGap;
		}

		/**
		 * The field of a labelled row fills the width of its column; its label sits at the top of the row when the
		 * field is tall (twice its height); the rest is laid out as in a grid.
		 */
		@Override
		void layoutCell(final Cell cell, final Vector2f origin, final Vector2f size, final Alignment align) {
			if (cell.column == 1 && getAt(cell.row, 0) != null) {
				cell.widget.layoutInSlot(origin, size, true, cell.widget.fillsSlot(), align);
				return;
			}
			if (cell.column == 0) {
				final Widget field = getAt(cell.row, 1);
				if (field != null && field.getMeasuredMinSize().y() >= 2.0f * cell.widget.getMeasuredMinSize().y()) {
					super.layoutCell(cell, origin, size, Alignment.TOP_LEFT);
					return;
				}
			}
			super.layoutCell(cell, origin, size, align);
		}
	}

	private final FormGrid grid;
	private float columnGap = COLUMN_GAP;
	private float rowGap = ROW_GAP;

	/**
	 * An empty form: {@code Form.create().row("Name", name)}.
	 */
	public Form() {
		this(new FormGrid());
	}

	private Form(final FormGrid grid) {
		this.grid = grid;
		setPart(grid);
		// a layout: it stretches across its slot, as a grid does
		this.propertyStretch = true;
		applyGap();
	}

	/**
	 * Create an empty form.
	 * @return a new form
	 */
	public static Form create() {
		return new Form();
	}

	/** The gap between the columns, which is none while no row has a label (the column of the labels is empty). */
	private void applyGap() {
		boolean labels = false;
		for (int row = 0; row < this.grid.getRowCount() && !labels; row++) {
			labels = this.grid.getAt(row, 0) != null;
		}
		this.grid.setGap(labels ? this.columnGap : 0.0f, this.rowGap);
	}

	/**
	 * Add a row under the last one: a label and its field. The field fills the column of the fields (its height stays
	 * its own, unless it grows or stretches).
	 * @param label the text of the label (not null; "" for an empty label)
	 * @param field the field (not null)
	 * @return this form for chaining
	 * @throws IllegalArgumentException for a null label or field
	 */
	public Form row(final String label, final Widget field) {
		if (label == null) {
			throw new IllegalArgumentException("Form.row(null, field): give the text of the label (or row(widget) for a "
					+ "row without label)");
		}
		if (field == null) {
			throw new IllegalArgumentException("Form.row(\"" + label + "\", null): give the field of the row");
		}
		final int row = 2 * getRowCount();
		this.grid.put(Label.create(label), row, 0);
		this.grid.put(field, row, 1);
		this.grid.put(Label.error(""), row + 1, 1);
		applyGap();
		return this;
	}

	/**
	 * Add a row under the last one: a widget alone, in the column of the fields, at its natural size (a check box, a
	 * note, the buttons of the form).
	 * @param widget the widget (not null)
	 * @return this form for chaining
	 * @throws IllegalArgumentException for a null widget
	 */
	public Form row(final Widget widget) {
		if (widget == null) {
			throw new IllegalArgumentException("Form.row(null): give the widget of the row");
		}
		final int row = 2 * getRowCount();
		this.grid.put(widget, row, 1);
		this.grid.put(Label.error(""), row + 1, 1);
		applyGap();
		return this;
	}

	/**
	 * @return the number of rows
	 */
	public int getRowCount() {
		// each row is two rows of the grid: the field, and under it the room of its error message
		return this.grid.getRowCount() / 2;
	}

	/**
	 * The text of the label of a row. The label itself stays the form's (a widget in one place: given out, it could be
	 * moved to another container and break the composition).
	 * @param row the index of a row, from 0
	 * @return the text of the label of the row, null for a row of a widget alone (or past the rows)
	 */
	public String getLabelText(final int row) {
		return this.grid.getAt(2 * row, 0) instanceof final Label label ? label.getText() : null;
	}

	/**
	 * @param row the index of a row, from 0
	 * @return the field of the row (the widget alone of a row without label), null past the rows
	 */
	public Widget getField(final int row) {
		return this.grid.getAt(2 * row, 1);
	}

	/**
	 * Mark a field the user must correct, and say why: a {@link TextField} (a {@link
	 * org.atriasoft.ewol.widget.meta.colorpicker.ColorField} too), a {@link NumberField}, a {@link Select}, a {@link
	 * CheckBox} or a {@link RadioGroup} takes the danger color of the theme (the frame, the box, the rings), and the
	 * message shows under the field in the danger color. Any other widget shows the message only. {@code null} or an empty message makes the field valid again: the
	 * frame is back, and the message takes no room, so the rows keep their even spacing. The application decides when,
	 * usually when the user submits.
	 * <pre>{@code
	 * form.error(name, name.getText().isBlank() ? "The name is required" : null);
	 * }</pre>
	 * @param field a field of this form (the widget given to {@code row})
	 * @param message the message, null or "" for none
	 * @return this form for chaining
	 * @throws IllegalArgumentException when the widget is no field of this form
	 */
	public Form error(final Widget field, final String message) {
		for (int row = 0; row < getRowCount(); row++) {
			if (this.grid.getAt(2 * row, 1) == field && field != null) {
				final String text = message == null ? "" : message;
				if (this.grid.getAt(2 * row + 1, 1) instanceof final Label error) {
					error.setText(text);
				}
				markInvalid(field, !text.isEmpty());
				return this;
			}
		}
		throw new IllegalArgumentException("Form.error(" + field + ", ...): this widget is not a field of the form; give "
				+ "the widget passed to row(label, field)");
	}

	/** The danger state of the theme on the fields that have one (the others show the message only). */
	private static void markInvalid(final Widget field, final boolean invalid) {
		if (field instanceof final TextField entry) {
			entry.setInvalid(invalid);
		} else if (field instanceof final NumberField number) {
			number.setInvalid(invalid);
		} else if (field instanceof final Select<?> select) {
			select.setInvalid(invalid);
		} else if (field instanceof final CheckBox check) {
			check.setInvalid(invalid);
		} else if (field instanceof final RadioGroup<?> group) {
			group.setInvalid(invalid);
		}
	}

	/**
	 * The width of a column, in logical pixels, instead of the width of its widest widget: {@code columnWidth(0, 120)}
	 * gives the labels a width, to align two forms one above the other.
	 * @param column 0 for the labels, 1 for the fields
	 * @param width the width, 0 for the natural one
	 */
	public void setColumnWidth(final int column, final float width) {
		this.grid.setColumnWidth(column, width);
	}

	/**
	 * Fluent {@link #setColumnWidth(int, float)}.
	 * @param column 0 for the labels, 1 for the fields
	 * @param width the width in logical pixels, 0 for the natural one
	 * @return this form for chaining
	 */
	public Form columnWidth(final int column, final float width) {
		setColumnWidth(column, width);
		return this;
	}

	/**
	 * The space between the columns and between the rows, in logical pixels (12 and 8 by default).
	 * @param columnGap between the labels and the fields
	 * @param rowGap between two rows
	 */
	public void setGap(final float columnGap, final float rowGap) {
		this.columnGap = columnGap;
		this.rowGap = rowGap;
		applyGap();
	}

	/**
	 * Fluent {@link #setGap(float, float)} with the same space between the columns and between the rows.
	 * @param gap in logical pixels
	 * @return this form for chaining
	 */
	public Form gap(final float gap) {
		setGap(gap, gap);
		return this;
	}

	/**
	 * Fluent {@link #setGap(float, float)}.
	 * @param columnGap between the labels and the fields
	 * @param rowGap between two rows
	 * @return this form for chaining
	 */
	public Form gap(final float columnGap, final float rowGap) {
		setGap(columnGap, rowGap);
		return this;
	}

	/**
	 * The space around the rows, in logical pixels (none by default).
	 * @param padding the space on each side
	 */
	public void setPadding(final float padding) {
		this.grid.setPadding(padding);
	}

	/**
	 * Fluent {@link #setPadding(float)}.
	 * @param padding the space on each side, in logical pixels
	 * @return this form for chaining
	 */
	public Form padding(final float padding) {
		setPadding(padding);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Form onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Form onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Form id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Form tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Form tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Form shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Form visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Form grow() {
		super.grow();
		return this;
	}

	@Override
	public Form grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Form stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Form stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Form align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Form minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Form minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Form minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Form maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Form maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Form maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Form width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Form height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Form widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Form heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Form clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Form clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Form focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Form tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Form style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Form disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
