/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;

import org.atriasoft.ewol.widget.model.SpinPosition;

/**
 * How the user edits the cells of a column of an editable {@link Table}: a text, a number, a choice in a list or a
 * check mark. Give it to {@link TableColumn#editor(CellEditor)}; the table puts the editor over the cell when the user
 * starts the edit (F2, a double click), writes the result into the row with the setter given here, then tells the
 * application ({@link Table#onCellEdit}).
 * <pre>{@code
 * TableColumn.of("Name", (final Item item) -> item.name)
 *         .editor(CellEditor.text((final Item item, final String name) -> item.name = name)
 *                 .validate((final String name) -> name.isBlank() ? "A name is needed" : null))
 * TableColumn.of("Quantity", (final Item item) -> String.valueOf(item.quantity))
 *         .editor(CellEditor.number((final Item item) -> (double) item.quantity,
 *                 (final Item item, final Double value) -> item.quantity = value.intValue()).range(0, 99))
 * }</pre>
 * @param <R> the type of the rows
 */
public final class CellEditor<R> {

	/** The kind of an editor. */
	enum Kind {
		TEXT, NUMBER, CHOICE, BOOL
	}

	/** An editor widget open on a row: what the table needs to place it, check it and write it. */
	interface Session {
		/** @return the widget over the cell */
		Widget widget();

		/** @return the message of what is wrong with the content, null when it can be written */
		String error();

		/** @return whether the content is not the value the row had when the editor opened */
		boolean isChanged();

		/** Write the content into the row (only when {@link #error()} is null). */
		void apply();

		/** Show the content as wrong, with a message. */
		void fail(final String message);

		/** Give the keyboard to the editor and select what the user is going to replace. */
		void focus();
	}

	/** Opens the editor of a row. */
	private interface Opener<R> {
		Session open(final R row, final String columnText);
	}

	private final Kind kind;
	private final Opener<R> opener;
	private final Function<R, String> describer;
	private Function<String, String> validator = null;
	private double min = -Double.MAX_VALUE;
	private double max = Double.MAX_VALUE;
	private double step = 1.0;
	private int decimals = 0;
	private Predicate<R> boolGetter = null;
	private BiConsumer<R, Boolean> boolSetter = null;

	private CellEditor(final Kind kind, final Opener<R> opener, final Function<R, String> describer) {
		this.kind = kind;
		this.opener = opener;
		this.describer = describer;
	}

	/**
	 * A text typed in a field. The text at the start is the one of the cell.
	 * @param setter writes the text into the row
	 * @param <R> the type of the rows
	 * @return the editor
	 */
	public static <R> CellEditor<R> text(final BiConsumer<R, String> setter) {
		if (setter == null) {
			throw new IllegalArgumentException("CellEditor.text(null): give the setter that writes the text into the row");
		}
		final CellEditor<R>[] holder = newHolder();
		holder[0] = new CellEditor<>(Kind.TEXT, (final R row, final String columnText) -> {
			final TextField field = TextField.create();
			field.setStyleName("Table.editor");
			final String initial = columnText == null ? "" : columnText;
			field.setText(initial);
			final Function<String, String> validator = holder[0].validator;
			field.onChange((final String value) -> {
				field.setInvalid(false);
				field.setTooltip(null);
			});
			return new Session() {
				@Override
				public Widget widget() {
					return field;
				}

				@Override
				public String error() {
					return validator == null ? null : validator.apply(field.getText());
				}

				@Override
				public boolean isChanged() {
					return !initial.equals(field.getText());
				}

				@Override
				public void apply() {
					setter.accept(row, field.getText());
				}

				@Override
				public void fail(final String message) {
					field.setInvalid(true);
					field.setTooltip(message);
				}

				@Override
				public void focus() {
					field.requestFocus(FocusCause.OTHER);
					field.selectAll();
				}
			};
		}, (final R row) -> "");
		return holder[0];
	}

	/**
	 * A number typed in a field, without the step buttons (the arrows of the keyboard still step it).
	 * @param getter reads the number of the row
	 * @param setter writes the number into the row
	 * @param <R> the type of the rows
	 * @return the editor; {@link #range(double, double)}, {@link #step(double)} and {@link #decimals(int)} tune it
	 */
	public static <R> CellEditor<R> number(final Function<R, Double> getter, final BiConsumer<R, Double> setter) {
		if (getter == null || setter == null) {
			throw new IllegalArgumentException("CellEditor.number(getter, setter): give both, the one that reads the number of a row and the one that writes it");
		}
		final CellEditor<R>[] holder = newHolder();
		holder[0] = new CellEditor<>(Kind.NUMBER, (final R row, final String columnText) -> {
			final CellEditor<R> self = holder[0];
			final NumberField field = NumberField.create();
			field.setStyleName("Table.editor.number");
			field.setEntryStyleName("Table.editor");
			field.setSpinMode(SpinPosition.NONE_NONE);
			field.setDecimals(self.decimals);
			field.setRange(self.min, self.max);
			field.setIncrement(self.step);
			final Double value = getter.apply(row);
			final double initial = value == null ? 0.0 : value;
			field.setValue(initial);
			return new Session() {
				@Override
				public Widget widget() {
					return field;
				}

				@Override
				public String error() {
					// out of the range or with too many decimals is moved into the range and rounded when written (see
					// range): only a text that is no number at all is refused
					return NumberField.parse(field.getText(), field.getDecimals()) == null ? "_T{ewol.table.invalidNumber}" : null;
				}

				@Override
				public boolean isChanged() {
					field.commit();
					return field.getValue() != initial;
				}

				@Override
				public void apply() {
					field.commit();
					setter.accept(row, field.getValue());
				}

				@Override
				public void fail(final String message) {
					field.setInvalid(true);
					field.setTooltip(message);
				}

				@Override
				public void focus() {
					field.requestFocus(FocusCause.OTHER);
					if (field.widgetEntry != null) {
						field.widgetEntry.selectAll();
					}
				}
			};
		}, (final R row) -> {
			final Double value = getter.apply(row);
			return value == null ? "" : holder[0].formatNumber(value);
		});
		return holder[0];
	}

	/**
	 * A choice in a list: the editor is the list of a {@link Select}, open at once; choosing an item ends the edit.
	 * @param items the items to choose from
	 * @param getter reads the item of the row
	 * @param label the text of an item
	 * @param setter writes the item into the row
	 * @param <R> the type of the rows
	 * @param <T> the type of the items
	 * @return the editor
	 */
	public static <R, T> CellEditor<R> choice(final List<T> items, final Function<R, T> getter, final Function<T, String> label,
			final BiConsumer<R, T> setter) {
		if (items == null || getter == null || label == null || setter == null) {
			throw new IllegalArgumentException("CellEditor.choice(items, getter, label, setter): give the four, none can be null");
		}
		final Function<R, String> describer = (final R row) -> {
			final T value = getter.apply(row);
			return value == null ? "" : label.apply(value);
		};
		return new CellEditor<>(Kind.CHOICE, (final R row, final String columnText) -> {
			final Select<T> select = Select.create(items);
			select.setStyleName("Table.editor.select");
			select.setItemText(label);
			select.setValue(getter.apply(row));
			return new ChoiceSession<>(select, row, setter);
		}, describer);
	}

	/**
	 * A check mark, drawn in the cell: a click or the Space key toggles it, with no editor over the cell.
	 * @param getter tells whether the row is checked
	 * @param setter writes the check into the row
	 * @param <R> the type of the rows
	 * @return the editor
	 */
	public static <R> CellEditor<R> bool(final Predicate<R> getter, final BiConsumer<R, Boolean> setter) {
		if (getter == null || setter == null) {
			throw new IllegalArgumentException("CellEditor.bool(getter, setter): give both, the one that reads the check of a row and the one that writes it");
		}
		final CellEditor<R> editor = new CellEditor<>(Kind.BOOL, null, (final R row) -> String.valueOf(getter.test(row)));
		editor.boolGetter = getter;
		editor.boolSetter = setter;
		return editor;
	}

	/** An array of one editor, to let the opener of an editor read the settings its factory returns later. */
	@SuppressWarnings("unchecked")
	private static <R> CellEditor<R>[] newHolder() {
		return (CellEditor<R>[]) new CellEditor<?>[1];
	}

	/** The session of a choice: the select is the editor, and its list is open. */
	private static final class ChoiceSession<R, T> implements Session {
		private final Select<T> select;
		private final R row;
		private final BiConsumer<R, T> setter;
		private final T initial;

		ChoiceSession(final Select<T> select, final R row, final BiConsumer<R, T> setter) {
			this.select = select;
			this.row = row;
			this.setter = setter;
			this.initial = select.getValue();
		}

		@Override
		public Widget widget() {
			return this.select;
		}

		@Override
		public boolean isChanged() {
			return !Objects.equals(this.initial, this.select.getValue());
		}

		@Override
		public String error() {
			return null;
		}

		@Override
		public void apply() {
			this.setter.accept(this.row, this.select.getValue());
		}

		@Override
		public void fail(final String message) {
			this.select.setInvalid(true);
			this.select.setTooltip(message);
		}

		@Override
		public void focus() {
			this.select.requestFocus(FocusCause.OTHER);
			this.select.openSelectPopup();
		}
	}

	/**
	 * Check what the user typed: the message of what is wrong, or null when the text is fine. The edit stays open, red,
	 * with the message in a tooltip under the cell, until the text is fine or the user presses Escape.
	 * @param validator the check of the text (a text editor only)
	 * @return this editor
	 */
	public CellEditor<R> validate(final Function<String, String> validator) {
		if (this.kind != Kind.TEXT) {
			throw new IllegalStateException("CellEditor.validate(...): only a text editor checks a text, this one is " + this.kind);
		}
		this.validator = validator;
		return this;
	}

	/**
	 * The range of the number (a number editor only); out of it, the value is moved into it.
	 * @param min the least value
	 * @param max the greatest value
	 * @return this editor
	 */
	public CellEditor<R> range(final double min, final double max) {
		checkNumber("range");
		this.min = min;
		this.max = max;
		return this;
	}

	/**
	 * How much the arrows of the keyboard add to the number (a number editor only), 1 by default.
	 * @param step the step
	 * @return this editor
	 */
	public CellEditor<R> step(final double step) {
		checkNumber("step");
		this.step = step;
		return this;
	}

	/**
	 * The digits after the decimal point of the number (a number editor only), 0 by default.
	 * @param decimals the number of digits
	 * @return this editor
	 */
	public CellEditor<R> decimals(final int decimals) {
		checkNumber("decimals");
		this.decimals = Math.max(0, decimals);
		return this;
	}

	private void checkNumber(final String call) {
		if (this.kind != Kind.NUMBER) {
			throw new IllegalStateException("CellEditor." + call + "(...): only a number editor has one, this one is " + this.kind);
		}
	}

	private String formatNumber(final double value) {
		if (this.decimals <= 0) {
			return Long.toString(Math.round(value));
		}
		return String.format(Locale.ROOT, "%." + this.decimals + "f", value);
	}

	/** @return the kind of the editor */
	Kind kind() {
		return this.kind;
	}

	/** @return whether the cell is a check mark, with no editor over it */
	boolean isBool() {
		return this.kind == Kind.BOOL;
	}

	/** @return whether a row is checked (a check editor) */
	boolean isChecked(final R row) {
		return this.boolGetter.test(row);
	}

	/** Toggle the check of a row (a check editor). */
	void toggle(final R row) {
		this.boolSetter.accept(row, !this.boolGetter.test(row));
	}

	/** @return the text the editor shows for a row, for a column that has no text of its own */
	String describe(final R row) {
		return this.describer.apply(row);
	}

	/** Open the editor on a row. */
	Session open(final R row, final String columnText) {
		return this.opener.open(row, columnText);
	}
}
