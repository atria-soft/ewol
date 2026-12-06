/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.context.Cursor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
 * <p>The form can also hold the state of an edit:</p>
 * <pre>{@code
 * final Form form = Form.create().row("Name", name).row("E-mail", email)
 *         .required(name)                                              // " *" after the label, "Required" when empty
 *         .validate(email, text -> text.contains("@") ? null : "No @") // shown once the user leaves the field
 *         .submitButton(save).resetButton(cancel)                      // enabled while the form is modified
 *         .onSubmit(values -> store(values));                          // a valid form; then saved
 * column.add(form.summary(), form);                                    // the errors; a click focuses the field
 * }</pre>
 * <ul>
 * <li><b>Start values</b>: the values of the fields when their rows are added, then the last {@link #load(Map)},
 * {@link #save()} or submit. {@link #isModified()} compares with them: a field typed back to its start value is not
 * modified. {@link #reset()} (the reset button) brings them back. A field the code fills after its {@code row} keeps
 * the start value it had then: fill the fields before the rows, or call {@code save()} (or give the values with
 * {@code load}) once the setup is done.</li>
 * <li><b>Checks</b>: a required field, and the rules of {@code validate}, show their message when the user leaves a
 * field changed, then live at each change, and on all the fields at a submit. The other fields keep the messages the
 * application gives with {@link #error(Widget, String)}.</li>
 * <li><b>Events</b>, for what the user did only: {@link #MODIFIED_CHANGE} (a change of a field, its reset button, a
 * submit) and {@link #SUBMIT}. {@code load}, {@code save}, {@code reset} and the setters of the fields from the code
 * emit nothing, and the buttons follow the setters at the next change of the user (or {@code save()}).</li>
 * </ul>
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

	/**
	 * The user changed what the form holds compared with its start values (true), or brought it back to them, saved it
	 * or reset it (false). For what the user did only: {@link #load(Map)}, {@link #save()}, {@link #reset()} and the
	 * setters of the fields never emit.
	 */
	public static final WidgetEvent<Boolean> MODIFIED_CHANGE = WidgetEvent.of(Form.class, "MODIFIED_CHANGE");
	/**
	 * The user submitted a valid form (its submit button, or {@link #submit()} on Enter): the values of its fields, in
	 * the order of the rows.
	 */
	public static final WidgetEvent<Map<Widget, Object>> SUBMIT = WidgetEvent.of(Form.class, "SUBMIT");

	private static final Logger LOGGER = LoggerFactory.getLogger(Form.class);
	/** The mark after the label of a required field when the theme gives none ({@code required-mark}). */
	private static final String DEFAULT_REQUIRED_MARK = " *";
	/** The message of an empty required field. */
	private static final String REQUIRED_MESSAGE = "_T{ewol.form.required}";

	/** A row of the form: its field, its label, its message, and the state of its value. */
	private static final class Entry {
		final Widget field;
		/** The label of the row, null for a widget alone. */
		final Label label;
		/** The text of the label as the application gave it (without the required mark). */
		final String labelText;
		/** The room of the error message, under the field. */
		final Label message;
		/** The rules of {@code validate}, in the order given: the first message wins. */
		final List<Supplier<String>> rules = new ArrayList<>();
		/** The value the form compares with ({@link #isModified()}), null for a widget that holds no value. */
		Object start;
		boolean required = false;
		/** The user changed the field since the form was loaded, saved or reset. */
		boolean changed = false;
		/** The message of the rules shows: the field was left changed, or the user submitted. */
		boolean shown = false;
		/** The message shown is one of the application ({@link #error(Widget, String)}), not of the form's checks. */
		boolean applicationError = false;

		Entry(final Widget field, final Label label, final String labelText, final Label message) {
			this.field = field;
			this.label = label;
			this.labelText = labelText;
			this.message = message;
			this.start = valueOf(field);
		}

		/** Whether the form checks the field by itself (required, or rules): else its message is the application's. */
		boolean checked() {
			return this.required || !this.rules.isEmpty();
		}
	}

	/**
	 * The summary of the errors: a title, then one line per message, which gives the focus to its field. The lines are
	 * kept from one refresh to the next, their text and their field updated: a press on a line takes the focus out of
	 * a field, which refreshes the summary, and the release still lands on the line pressed. Only the lines past the
	 * count of the errors are added or taken away.
	 */
	private static final class ErrorSummary extends CompoundWidget {
		private final Column lines = Column.create().gap(2.0f);
		/** The lines under the title, one per field in error. */
		private final List<Label> entryLines = new ArrayList<>();
		/** The rows in error, in the order of the lines. */
		private final List<Entry> errors = new ArrayList<>();
		/** The revision of the translations the lines were made with: a new language makes them again. */
		private int translationRevision = -1;

		ErrorSummary() {
			setPart(this.lines);
			this.lines.add(Label.create("_T{ewol.form.summary.title}"));
			setVisible(false);
		}

		void show(final List<Entry> errors) {
			this.errors.clear();
			this.errors.addAll(errors);
			while (this.entryLines.size() < errors.size()) {
				final int index = this.entryLines.size();
				final Label line = Label.error("").onClick(() -> focusLine(index));
				this.entryLines.add(line);
				this.lines.add(line);
			}
			while (this.entryLines.size() > errors.size()) {
				this.lines.remove(this.entryLines.remove(this.entryLines.size() - 1));
			}
			applyTexts();
			setVisible(!errors.isEmpty());
		}

		/** The text of each line: "label: message" (the message alone for a widget without label), translated now. */
		private void applyTexts() {
			this.translationRevision = ETranslate.getRevision();
			for (int iii = 0; iii < this.errors.size(); iii++) {
				final Entry entry = this.errors.get(iii);
				final String text = entry.labelText == null || entry.labelText.isEmpty() ? entry.message.getText()
						: ETranslate.tr("ewol.form.summary.entry", entry.labelText, entry.message.getText());
				final Label line = this.entryLines.get(iii);
				if (!text.equals(line.getText())) {
					line.setText(text);
				}
			}
		}

		/** A click on a line: its field gets the focus. */
		private void focusLine(final int index) {
			try {
				if (index < this.errors.size()) {
					this.errors.get(index).field.requestFocus();
				}
			} catch (final Throwable ex) {
				LOGGER.error("Form: the focus to the field of line {} failed", index, ex);
			}
		}

		/** The language changed: the lines are made again in it (the title, a label, follows by itself). */
		@Override
		protected void measure() {
			if (this.translationRevision != ETranslate.getRevision()) {
				applyTexts();
			}
			super.measure();
		}
	}

	private final FormGrid grid;
	private float columnGap = COLUMN_GAP;
	private float rowGap = ROW_GAP;
	/** The rows, in order. */
	private final List<Entry> entries = new ArrayList<>();
	/** The summary of the errors, created when asked ({@link #summary()}). */
	private ErrorSummary summary = null;
	/** The buttons that follow the modified state. */
	private final List<Button> stateButtons = new ArrayList<>();
	/** The modified state the buttons and {@link #MODIFIED_CHANGE} last told. */
	private boolean modifiedTold = false;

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
		final Label title = Label.create(label);
		final Label message = Label.error("");
		this.grid.put(title, row, 0);
		this.grid.put(field, row, 1);
		this.grid.put(message, row + 1, 1);
		addEntry(new Entry(field, title, label, message));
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
		final Label message = Label.error("");
		this.grid.put(widget, row, 1);
		this.grid.put(message, row + 1, 1);
		addEntry(new Entry(widget, null, null, message));
		applyGap();
		return this;
	}

	/** A new row: the form follows what the user does in its field (a change, the focus going out). */
	private void addEntry(final Entry entry) {
		this.entries.add(entry);
		final Runnable changed = () -> {
			try {
				onUserChange(entry);
			} catch (final Throwable ex) {
				LOGGER.error("Form: the change of {} failed", entry.field, ex);
			}
		};
		final Widget field = entry.field;
		if (field instanceof final TextField text) {
			text.subscribe(TextField.CHANGE, value -> changed.run());
		} else if (field instanceof final TextArea area) {
			area.subscribe(TextArea.CHANGE, value -> changed.run());
		} else if (field instanceof final NumberField number) {
			number.subscribe(NumberField.CHANGE, value -> changed.run());
		} else if (field instanceof final Select<?> select) {
			select.subscribe(Select.CHANGE, value -> changed.run());
		} else if (field instanceof final RadioGroup<?> group) {
			group.subscribe(RadioGroup.CHANGE, value -> changed.run());
		} else if (field instanceof final CheckBox check) {
			check.subscribe(CheckBox.CHANGE, value -> changed.run());
		} else if (field instanceof final Switch toggle) {
			toggle.subscribe(Switch.CHANGE, value -> changed.run());
		} else {
			return;
		}
		field.subscribe(BLUR, () -> {
			try {
				onUserLeave(entry);
			} catch (final Throwable ex) {
				LOGGER.error("Form: leaving {} failed", entry.field, ex);
			}
		});
	}

	/** The value of a field, null for a widget that holds none (compared with {@code Objects.equals}). */
	private static Object valueOf(final Widget field) {
		if (field instanceof final TextField text) {
			return text.getText();
		}
		if (field instanceof final TextArea area) {
			return area.getText();
		}
		if (field instanceof final NumberField number) {
			return number.getValue();
		}
		if (field instanceof final Select<?> select) {
			return select.getValue();
		}
		if (field instanceof final RadioGroup<?> group) {
			return group.getValue();
		}
		if (field instanceof final CheckBox check) {
			return check.isChecked();
		}
		if (field instanceof final Switch toggle) {
			return toggle.isChecked();
		}
		return null;
	}

	/** Whether a field holds a value the form follows. */
	private static boolean holdsValue(final Widget field) {
		return field instanceof TextField || field instanceof TextArea || field instanceof NumberField
				|| field instanceof Select || field instanceof RadioGroup || field instanceof CheckBox
				|| field instanceof Switch;
	}

	/** Give a field a value, as a setter does (no event). */
	@SuppressWarnings("unchecked")
	private static void setValueOf(final Widget field, final Object value) {
		if (field instanceof final TextField text) {
			text.setText(value == null ? "" : value.toString());
		} else if (field instanceof final TextArea area) {
			area.setText(value == null ? "" : value.toString());
		} else if (field instanceof final NumberField number) {
			if (value instanceof final Number amount) {
				number.setValue(amount.doubleValue());
			}
		} else if (field instanceof final Select<?> select) {
			((Select<Object>) select).setValue(value);
		} else if (field instanceof final RadioGroup<?> group) {
			((RadioGroup<Object>) group).setValue(value);
		} else if (field instanceof final CheckBox check) {
			check.setChecked(Boolean.TRUE.equals(value));
		} else if (field instanceof final Switch toggle) {
			toggle.setChecked(Boolean.TRUE.equals(value));
		}
	}

	/**
	 * Check a value {@link #load(Map)} gives a field: the type {@link #getValues()} gives for it.
	 * @throws IllegalArgumentException when the field holds no value, or the value has not its type
	 */
	private static void checkLoadValue(final Widget field, final Object value) {
		final String wanted;
		if (field instanceof TextField || field instanceof TextArea) {
			wanted = value == null || value instanceof String ? null : "a String";
		} else if (field instanceof NumberField) {
			wanted = value instanceof Number ? null : "a Number";
		} else if (field instanceof CheckBox || field instanceof Switch) {
			wanted = value instanceof Boolean ? null : "a Boolean";
		} else if (field instanceof Select || field instanceof RadioGroup) {
			// the values of a choice are of the application's type (erased here): any value, null for none
			wanted = null;
		} else {
			throw new IllegalArgumentException("Form.load: " + field + " holds no value");
		}
		if (wanted != null) {
			throw new IllegalArgumentException("Form.load: " + field + " takes " + wanted + ", not "
					+ (value == null ? "null" : value.getClass().getSimpleName() + " " + value));
		}
	}

	/**
	 * Whether a field is empty, for a required one: no text, nothing chosen, not checked; a number never is. An
	 * unchecked box is empty for {@code required} only: its rules still run on it (see {@link #check(Entry)}).
	 */
	private static boolean isEmpty(final Widget field) {
		final Object value = valueOf(field);
		if (value == null) {
			return holdsValue(field);
		}
		if (value instanceof final String text) {
			return text.isBlank();
		}
		if (value instanceof final Boolean checked) {
			return !checked;
		}
		return false;
	}

	/** The user changed a field: shown messages follow it live, the buttons follow the modified state. */
	private void onUserChange(final Entry entry) {
		entry.changed = true;
		if (entry.checked() && (entry.shown || entry.applicationError)) {
			// a message of the application goes at the first change of the user: the form's checks take it back
			entry.applicationError = false;
			showMessage(entry, entry.shown ? check(entry) : null);
		}
		tellModified(true);
	}

	/** The focus left a field the user changed: its rules show from now on. */
	private void onUserLeave(final Entry entry) {
		if (!entry.changed || !entry.checked() || entry.applicationError) {
			return;
		}
		entry.shown = true;
		showMessage(entry, check(entry));
	}

	/**
	 * The message of a field the form checks: "required" when it is empty, else the first message of its rules. The
	 * rules do not run on an empty text or an empty choice (that is the business of {@code required}), but they do on
	 * an unchecked box: false is a value a rule can refuse.
	 * @return the message, null when the field is valid
	 */
	private static String check(final Entry entry) {
		if (isEmpty(entry.field)) {
			if (entry.required) {
				return REQUIRED_MESSAGE;
			}
			if (!(valueOf(entry.field) instanceof Boolean)) {
				return null;
			}
		}
		for (final Supplier<String> rule : entry.rules) {
			String message = null;
			try {
				message = rule.get();
			} catch (final Throwable ex) {
				LOGGER.error("Form: a rule of {} failed", entry.field, ex);
			}
			if (message != null && !message.isEmpty()) {
				return message;
			}
		}
		return null;
	}

	/** Show a message under a field (null: none), mark the field, refresh the summary. */
	private void showMessage(final Entry entry, final String message) {
		final String text = message == null ? "" : message;
		entry.message.setText(text);
		markInvalid(entry.field, !text.isEmpty());
		refreshSummary();
	}

	private void refreshSummary() {
		if (this.summary == null) {
			return;
		}
		final List<Entry> errors = new ArrayList<>();
		for (final Entry entry : this.entries) {
			if (!entry.message.getText().isEmpty()) {
				errors.add(entry);
			}
		}
		this.summary.show(errors);
	}

	/** Tell the modified state to the buttons, and to the listeners for what the user did, when it changed. */
	private void tellModified(final boolean user) {
		final boolean modified = isModified();
		if (modified == this.modifiedTold) {
			return;
		}
		this.modifiedTold = modified;
		for (final Button button : this.stateButtons) {
			button.setDisabled(!modified);
		}
		if (user) {
			emit(MODIFIED_CHANGE, modified);
		}
	}

	/** @return the row of a field of this form */
	private Entry entryOf(final Widget field, final String what) {
		for (final Entry entry : this.entries) {
			if (entry.field == field && field != null) {
				return entry;
			}
		}
		throw new IllegalArgumentException("Form." + what + "(" + field + ", ...): this widget is not a field of the "
				+ "form; give the widget passed to row(label, field)");
	}

	/** The label of a required field ends with the mark of the theme. */
	private void applyRequiredMark(final Entry entry) {
		if (entry.label == null) {
			return;
		}
		final String mark = getStyle().text("required-mark", StyleState.NORMAL, DEFAULT_REQUIRED_MARK);
		final String text = entry.required ? entry.labelText + (mark == null ? "" : mark) : entry.labelText;
		if (!text.equals(entry.label.getText())) {
			entry.label.setText(text);
		}
	}

	/** The mark of the required fields, read again after a theme switch. */
	@Override
	protected void measure() {
		for (final Entry entry : this.entries) {
			if (entry.required) {
				applyRequiredMark(entry);
			}
		}
		super.measure();
	}

	/**
	 * Make a field required: its label ends with the {@code required-mark} of the theme (" *"), and it is in error
	 * ("Required", translated) when it is empty: no text (blank), nothing chosen in a {@link Select} or a {@link
	 * RadioGroup}, a {@link CheckBox} or a {@link Switch} not checked; a {@link NumberField} always holds a number.
	 * The message shows as the ones of {@link #validate(TextField, Function)}.
	 * @param field a field of this form
	 * @param required true for a required field
	 * @throws IllegalArgumentException when the widget is no field of this form
	 */
	public void setRequired(final Widget field, final boolean required) {
		final Entry entry = entryOf(field, "setRequired");
		entry.required = required;
		applyRequiredMark(entry);
		if (entry.shown) {
			showMessage(entry, check(entry));
		}
	}

	/**
	 * @param field a field of this form
	 * @return whether the field is required
	 * @throws IllegalArgumentException when the widget is no field of this form
	 */
	public boolean isRequired(final Widget field) {
		return entryOf(field, "isRequired").required;
	}

	/**
	 * Fluent {@link #setRequired(Widget, boolean)}: the field is required.
	 * @param field a field of this form
	 * @return this form for chaining
	 */
	public Form required(final Widget field) {
		setRequired(field, true);
		return this;
	}

	private Form addRule(final Widget field, final Supplier<String> rule) {
		if (rule == null) {
			throw new IllegalArgumentException("Form.validate(" + field + ", null): give the rule");
		}
		entryOf(field, "validate").rules.add(rule);
		return this;
	}

	/**
	 * A rule of a field: given the value, it returns the message to show, or null when the value is valid. A field can
	 * have several rules: the first message wins. The form runs them by itself (the application calls no
	 * {@link #error(Widget, String)} for them):
	 * <ul>
	 * <li>not while the user types a first time: the message shows when the focus leaves a field the user changed,</li>
	 * <li>then at each change of that field, live, until the form is reset, saved or loaded,</li>
	 * <li>on all the fields when the user submits ({@link #check()}).</li>
	 * </ul>
	 * <p>The rules do not run on an empty text, number or choice: such a field is in error only when it is required
	 * ({@link #setRequired(Widget, boolean)}). They run on a {@link CheckBox} or a {@link Switch} checked or not: a rule
	 * sees false too ({@code required} alone counts false as empty). A rule that throws is logged and counts as
	 * valid.</p>
	 * <pre>{@code
	 * form.validate(email, text -> text.contains("@") ? null : "An e-mail address has an @");
	 * }</pre>
	 * @param field a field of this form
	 * @param rule the value, to the message or null
	 * @return this form for chaining
	 * @throws IllegalArgumentException when the widget is no field of this form, or the rule is null
	 */
	public Form validate(final TextField field, final Function<String, String> rule) {
		return addRule(field, rule == null ? null : () -> rule.apply(field.getText()));
	}

	/**
	 * A rule of a text area: see {@link #validate(TextField, Function)}.
	 * @param field a field of this form
	 * @param rule the value, to the message or null
	 * @return this form for chaining
	 */
	public Form validate(final TextArea field, final Function<String, String> rule) {
		return addRule(field, rule == null ? null : () -> rule.apply(field.getText()));
	}

	/**
	 * A rule of a number field: see {@link #validate(TextField, Function)}.
	 * @param field a field of this form
	 * @param rule the value, to the message or null
	 * @return this form for chaining
	 */
	public Form validate(final NumberField field, final Function<Double, String> rule) {
		return addRule(field, rule == null ? null : () -> rule.apply(field.getValue()));
	}

	/**
	 * A rule of a select: see {@link #validate(TextField, Function)}.
	 * @param field a field of this form
	 * @param rule the value, to the message or null
	 * @param <T> the values of the select
	 * @return this form for chaining
	 */
	public <T> Form validate(final Select<T> field, final Function<T, String> rule) {
		return addRule(field, rule == null ? null : () -> rule.apply(field.getValue()));
	}

	/**
	 * A rule of a radio group: see {@link #validate(TextField, Function)}.
	 * @param field a field of this form
	 * @param rule the value, to the message or null
	 * @param <T> the values of the group
	 * @return this form for chaining
	 */
	public <T> Form validate(final RadioGroup<T> field, final Function<T, String> rule) {
		return addRule(field, rule == null ? null : () -> rule.apply(field.getValue()));
	}

	/**
	 * A rule of a check box: see {@link #validate(TextField, Function)}.
	 * @param field a field of this form
	 * @param rule the value, to the message or null
	 * @return this form for chaining
	 */
	public Form validate(final CheckBox field, final Function<Boolean, String> rule) {
		return addRule(field, rule == null ? null : () -> rule.apply(field.isChecked()));
	}

	/**
	 * A rule of a switch: see {@link #validate(TextField, Function)}.
	 * @param field a field of this form
	 * @param rule the value, to the message or null
	 * @return this form for chaining
	 */
	public Form validate(final Switch field, final Function<Boolean, String> rule) {
		return addRule(field, rule == null ? null : () -> rule.apply(field.isChecked()));
	}

	/**
	 * Check every field the form checks (required, rules) and show all their messages, as a submit does; the first
	 * field in error gets the focus. The messages the application gave with {@link #error(Widget, String)} to the
	 * other fields stay.
	 * @return whether the form is valid: no message shows
	 */
	public boolean check() {
		Entry first = null;
		for (final Entry entry : this.entries) {
			if (entry.checked()) {
				entry.shown = true;
				entry.applicationError = false;
				final String message = check(entry);
				entry.message.setText(message == null ? "" : message);
				markInvalid(entry.field, message != null);
			}
			if (first == null && !entry.message.getText().isEmpty()) {
				first = entry;
			}
		}
		refreshSummary();
		if (first != null) {
			first.field.requestFocus();
		}
		return first == null;
	}

	/**
	 * Check a field again whose rules read another field: the confirmation of a password, when the password changes.
	 * Its message follows only when it already shows (the user left the field changed, or submitted): a field the
	 * user did not touch yet shows nothing before its turn. A message of {@link #error(Widget, String)} stays.
	 * <pre>{@code
	 * password.onChange(text -> form.recheck(confirm));
	 * }</pre>
	 * @param field a field of this form
	 * @return this form for chaining
	 * @throws IllegalArgumentException when the widget is no field of this form
	 */
	public Form recheck(final Widget field) {
		final Entry entry = entryOf(field, "recheck");
		if (entry.checked() && entry.shown && !entry.applicationError) {
			showMessage(entry, check(entry));
		}
		return this;
	}

	/**
	 * @return whether the form is valid, without showing anything: every required field filled, every rule met, and no
	 *         message of {@link #error(Widget, String)} showing (on a field the form checks, such a message holds
	 *         until the user changes that field, or the form checks it again)
	 */
	public boolean isValid() {
		for (final Entry entry : this.entries) {
			final boolean invalid = entry.checked() ? entry.applicationError || check(entry) != null
					: !entry.message.getText().isEmpty();
			if (invalid) {
				return false;
			}
		}
		return true;
	}

	/**
	 * @return whether a field holds another value than its start value: the one it had when its row was added, or
	 *         the last {@link #load(Map)} or {@link #save()}. A field the user brings back to it is no longer modified.
	 *         It counts the setters of the fields too (the buttons follow at the next change of the user).
	 */
	public boolean isModified() {
		for (final Entry entry : this.entries) {
			if (holdsValue(entry.field) && !Objects.equals(entry.start, valueOf(entry.field))) {
				return true;
			}
		}
		return false;
	}

	/**
	 * The values of the fields, in the order of the rows: a {@link TextField} or a {@link TextArea} gives a
	 * {@code String}, a {@link NumberField} a {@code Double}, a {@link Select} or a {@link RadioGroup} its value (null
	 * when none is chosen), a {@link CheckBox} or a {@link Switch} a {@code Boolean}. The other widgets are not in it.
	 * @return a new map, field to value
	 */
	public Map<Widget, Object> getValues() {
		final Map<Widget, Object> out = new LinkedHashMap<>();
		for (final Entry entry : this.entries) {
			if (holdsValue(entry.field)) {
				out.put(entry.field, valueOf(entry.field));
			}
		}
		return out;
	}

	/**
	 * Give the fields their values (a record read from a file, a server) and make them the start values: the form is
	 * not modified, its messages are cleared. A field not in the map keeps its value. No event: this is no change of
	 * the user.
	 * <p>Every key and value is checked before any is given: a wrong one throws and leaves all the fields as they
	 * were.</p>
	 * @param values field to value, as {@link #getValues()} gives them
	 * @return this form for chaining
	 * @throws IllegalArgumentException when a widget is no field of this form or holds no value, or a value has not
	 *                                  the type of its field (see {@link #getValues()})
	 */
	public Form load(final Map<Widget, Object> values) {
		for (final Map.Entry<Widget, Object> value : values.entrySet()) {
			checkLoadValue(entryOf(value.getKey(), "load").field, value.getValue());
		}
		for (final Map.Entry<Widget, Object> value : values.entrySet()) {
			setValueOf(value.getKey(), value.getValue());
		}
		save();
		clearMessages();
		return this;
	}

	/**
	 * The current values become the start values: the form is not modified any more (what Save does once the values
	 * are stored). No event.
	 */
	public void save() {
		saveValues();
		tellModified(false);
	}

	private void saveValues() {
		for (final Entry entry : this.entries) {
			entry.start = valueOf(entry.field);
			entry.changed = false;
		}
	}

	/**
	 * The fields take back their start values, and the messages of the rules are cleared (what Cancel does). No event.
	 */
	public void reset() {
		resetValues();
		tellModified(false);
	}

	private void resetValues() {
		for (final Entry entry : this.entries) {
			if (holdsValue(entry.field)) {
				setValueOf(entry.field, entry.start);
			}
			entry.changed = false;
		}
		clearMessages();
	}

	/** The messages of the fields the form checks are cleared, and shown no more until the user leaves a field. */
	private void clearMessages() {
		for (final Entry entry : this.entries) {
			if (entry.checked()) {
				entry.shown = false;
				entry.applicationError = false;
				entry.message.setText("");
				markInvalid(entry.field, false);
			}
		}
		refreshSummary();
	}

	/**
	 * Submit, as the submit button does (call it on Enter in a field: {@code name.onSubmit(text -> form.submit())}):
	 * {@link #check()} the form; when it is valid, {@link #SUBMIT} goes to the listeners with the values, then the form
	 * is saved, unless a listener gave a field an error ({@link #error(Widget, String)}: the server refused a value).
	 * When it is not valid, the messages and the summary show and the first field in error gets the focus.
	 * @return whether the form was valid and submitted
	 */
	public boolean submit() {
		if (!check()) {
			return false;
		}
		emit(SUBMIT, getValues());
		for (final Entry entry : this.entries) {
			if (!entry.message.getText().isEmpty()) {
				return false;
			}
		}
		saveValues();
		// a submit of the user: the listeners of the modified state hear that it is saved
		tellModified(true);
		return true;
	}

	/**
	 * The button that submits the form ({@link #submit()}): it is enabled while the form is modified, so a Save
	 * stays grey until there is something to save. It is not disabled by an error: a press shows the messages, the
	 * summary, and puts the focus on the first field in error.
	 * @param button the button (placed by the application, often under the form)
	 * @return this form for chaining
	 */
	public Form submitButton(final Button button) {
		button.onClick(() -> {
			try {
				submit();
			} catch (final Throwable ex) {
				LOGGER.error("Form: the submit failed", ex);
			}
		});
		followModified(button);
		return this;
	}

	/**
	 * The button that brings the start values back ({@link #reset()}: a Cancel): it is enabled while the form is
	 * modified.
	 * @param button the button (placed by the application)
	 * @return this form for chaining
	 */
	public Form resetButton(final Button button) {
		button.onClick(() -> {
			try {
				resetValues();
				// a reset of the user: the listeners of the modified state hear it
				tellModified(true);
			} catch (final Throwable ex) {
				LOGGER.error("Form: the reset failed", ex);
			}
		});
		followModified(button);
		return this;
	}

	private void followModified(final Button button) {
		this.stateButtons.add(button);
		button.setDisabled(!this.modifiedTold);
	}

	/**
	 * The summary of the errors of this form, for the application to place (above the form, or by its buttons): a
	 * title ("Correct these fields:"), then a line "label: message" for each field in error; a click on a line gives
	 * the focus to its field. It shows only while a message shows. One summary per form: the same widget each call.
	 * @return the summary widget
	 */
	public Widget summary() {
		if (this.summary == null) {
			this.summary = new ErrorSummary();
			refreshSummary();
		}
		return this.summary;
	}

	/**
	 * Add a listener of {@link #MODIFIED_CHANGE}: true when the user modified the form, false when it is back to its
	 * start values (changed back, reset, submitted). It lives as long as the widget.
	 * @param listener the listener (not null)
	 * @return this form for chaining
	 */
	public Form onModifiedChange(final Consumer<Boolean> listener) {
		subscribe(MODIFIED_CHANGE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #SUBMIT}: the user submitted a valid form; the values of its fields, in the order of the
	 * rows. A listener that gives a field an error ({@link #error(Widget, String)}) keeps the form modified.
	 * @param listener the listener (not null)
	 * @return this form for chaining
	 */
	public Form onSubmit(final Consumer<Map<Widget, Object>> listener) {
		subscribe(SUBMIT, listener);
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
		// the text the application gave: without the mark of a required field
		return row >= 0 && row < this.entries.size() ? this.entries.get(row).labelText : null;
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
	 * org.atriasoft.ewol.widget.meta.colorpicker.ColorField} too), a {@link TextArea}, a {@link NumberField}, a {@link
	 * Select}, a {@link CheckBox}, a {@link Switch} or a {@link RadioGroup} takes the danger color of the theme (the
	 * frame, the box, the rings), and the message shows under the field in the danger color (and in the
	 * {@link #summary()}). Any other widget shows the message only. {@code null} or an empty message makes the field
	 * valid again: the frame is back, and the message takes no room, so the rows keep their even spacing.
	 * <p>The application decides when, for what the form does not check by itself: a value the server refused, from a
	 * listener of {@link #onSubmit(Consumer)} (the form then stays modified). On a field with rules or required, the
	 * message holds until the user changes that field (the form's own checks take over), or the form checks it again
	 * ({@link #check()}, a submit, a reset, a load); while it shows, {@link #isValid()} is false.</p>
	 * <pre>{@code
	 * form.error(name, "This name is taken");
	 * }</pre>
	 * @param field a field of this form (the widget given to {@code row})
	 * @param message the message, null or "" for none
	 * @return this form for chaining
	 * @throws IllegalArgumentException when the widget is no field of this form
	 */
	public Form error(final Widget field, final String message) {
		final Entry entry = entryOf(field, "error");
		entry.applicationError = message != null && !message.isEmpty();
		showMessage(entry, message);
		return this;
	}

	/** The danger state of the theme on the fields that have one (the others show the message only). */
	private static void markInvalid(final Widget field, final boolean invalid) {
		if (field instanceof final TextField entry) {
			entry.setInvalid(invalid);
		} else if (field instanceof final TextArea area) {
			area.setInvalid(invalid);
		} else if (field instanceof final Switch toggle) {
			toggle.setInvalid(invalid);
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

	@Override
	public Form cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
