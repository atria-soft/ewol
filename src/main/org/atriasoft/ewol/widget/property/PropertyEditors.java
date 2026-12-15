/**
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.property;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleConsumer;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.AngleSlider;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.Switch;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorField;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorHex;
import org.atriasoft.ewol.widget.model.SpinPosition;

/**
 * The editors of the kinds of rows.
 */
final class PropertyEditors {
	private PropertyEditors() {}

	/** A text field. */
	static final class TextEditor extends PropertyEditor<String> {
		private final TextField field = TextField.create();
		private boolean dirty = false;

		TextEditor(final Property<String> property, final PropertyHost host) {
			super(property, host);
			this.field.onChange(text -> {
				if (!isLoading()) {
					this.dirty = true;
				}
			});
			this.field.onSubmit(text -> commitPending());
			track(this.field);
		}

		@Override
		List<Part> parts() {
			return List.of(new Part(this.field, true));
		}

		@Override
		void show(final String value) {
			this.field.setText(value == null ? "" : value);
			this.dirty = false;
		}

		@Override
		boolean editing() {
			return this.dirty;
		}

		@Override
		void commitPending() {
			if (!this.dirty) {
				return;
			}
			this.dirty = false;
			submit(this.field.getText());
		}

		@Override
		void setInvalid(final boolean invalid) {
			this.field.setInvalid(invalid);
		}
	}

	/** A switch. */
	static final class BoolEditor extends PropertyEditor<Boolean> {
		private final Switch toggle = Switch.create();

		BoolEditor(final Property<Boolean> property, final PropertyHost host) {
			super(property, host);
			this.toggle.onChange(value -> {
				if (!isLoading()) {
					submit(value);
				}
			});
		}

		@Override
		List<Part> parts() {
			return List.of(new Part(this.toggle, false));
		}

		@Override
		void show(final Boolean value) {
			this.toggle.setChecked(value != null && value);
		}

		@Override
		void setInvalid(final boolean invalid) {
			this.toggle.setInvalid(invalid);
		}
	}

	/** A read only text. */
	static final class InfoEditor extends PropertyEditor<String> {
		private final Label label = Label.create("");

		InfoEditor(final Property<String> property, final PropertyHost host) {
			super(property, host);
			// left, like the names and the text fields (a label centers itself in its slot otherwise)
			this.label.align(Alignment.LEFT);
		}

		@Override
		List<Part> parts() {
			return List.of(new Part(this.label, true));
		}

		@Override
		void show(final String value) {
			this.label.setText(value == null ? "" : value);
		}

		@Override
		boolean usesSetter() {
			return false;
		}
	}

	/** A button. */
	static final class ActionEditor extends PropertyEditor<Void> {
		private final Button button;

		ActionEditor(final Property<Void> property, final PropertyHost host, final String text, final Runnable action) {
			super(property, host);
			this.button = Button.create(text, action);
		}

		@Override
		List<Part> parts() {
			return List.of(new Part(this.button, false));
		}

		@Override
		void show(final Void value) {}

		@Override
		boolean usesSetter() {
			return false;
		}
	}

	/** A widget of the application. */
	static final class CustomEditor extends PropertyEditor<Void> {
		private final Widget widget;

		CustomEditor(final Property<Void> property, final PropertyHost host, final Widget widget) {
			super(property, host);
			this.widget = widget;
		}

		@Override
		List<Part> parts() {
			return List.of(new Part(this.widget, true));
		}

		@Override
		void show(final Void value) {}

		@Override
		boolean usesSetter() {
			return false;
		}
	}

	/**
	 * A number field with its unit. The value is given to the setter when it is stepped (buttons, keys, wheel) and when
	 * what was typed is validated (Enter, or the focus leaves).
	 */
	static final class NumericEditor<N extends Number> extends PropertyEditor<N> {
		private final Property.Numeric<N> kind;
		private final NumberField field = NumberField.create();
		private final Label unit;
		private double last = 0.0;

		NumericEditor(final Property.Numeric<N> kind, final PropertyHost host) {
			super(kind, host);
			this.kind = kind;
			this.field.setDecimals(kind.decimalCount());
			this.field.setRange(kind.fieldMin(), kind.fieldMax());
			this.field.setIncrement(kind.step());
			this.unit = kind.unitText() == null ? null : Label.muted(kind.unitText());
			this.field.onChange(value -> {
				if (!isLoading() && !this.field.isEditing()) {
					push(value);
				}
			});
			track(this.field);
		}

		@Override
		List<Part> parts() {
			if (this.unit == null) {
				return List.of(new Part(this.field, true));
			}
			return List.of(new Part(this.field, true), new Part(this.unit, false));
		}

		@Override
		void show(final N value) {
			if (value != null) {
				this.field.setValue(value.doubleValue());
			}
			this.last = this.field.getValue();
		}

		@Override
		boolean editing() {
			return this.field.isEditing();
		}

		private void push(final double value) {
			if (value == this.last) {
				return;
			}
			this.last = value;
			submit(this.kind.fromDouble(value));
		}

		@Override
		void commitPending() {
			if (this.field.isEditing()) {
				this.field.commit();
			}
			push(this.field.getValue());
		}

		@Override
		void setInvalid(final boolean invalid) {
			this.field.setInvalid(invalid);
		}

		@Override
		Scrub nameScrub() {
			return new FieldScrub(this.field, this.kind.step(), this.kind.min(), this.kind.max(), this.kind.decimalCount(),
					this::push, this::reload);
		}
	}

	/** The scrub of a number field. */
	static final class FieldScrub implements PropertyEditor.Scrub {
		private final NumberField field;
		private final double step;
		private final double min;
		private final double max;
		private final int decimals;
		private final DoubleConsumer onCommit;
		private final Runnable onCancel;

		FieldScrub(final NumberField field, final double step, final double min, final double max, final int decimals,
				final DoubleConsumer onCommit, final Runnable onCancel) {
			this.field = field;
			this.step = step;
			this.min = min;
			this.max = max;
			this.decimals = decimals;
			this.onCommit = onCommit;
			this.onCancel = onCancel;
		}

		@Override
		public double start() {
			return this.field.getValue();
		}

		@Override
		public double step() {
			return this.step;
		}

		@Override
		public double min() {
			return this.min;
		}

		@Override
		public double max() {
			return this.max;
		}

		@Override
		public void preview(final double value) {
			this.field.setValue(PropertyEditor.quantize(value, this.decimals));
		}

		@Override
		public void commit(final double value) {
			this.field.setValue(PropertyEditor.quantize(value, this.decimals));
			this.onCommit.accept(this.field.getValue());
		}

		@Override
		public void cancel() {
			this.onCancel.run();
		}
	}

	/** A slider and its value. */
	static final class SliderEditor extends PropertyEditor<Double> {
		private final Slider slider = Slider.create();
		private final Label value = Label.muted("");
		private final int decimals;

		SliderEditor(final Property.SliderRow kind, final PropertyHost host) {
			super(kind, host);
			this.decimals = kind.decimalCount();
			this.slider.setRange(kind.min(), kind.max());
			this.slider.setStep(kind.step());
			// a drag: the setter follows it, one change at its end from the value before it
			this.slider.onChange(number -> {
				showValue(number);
				if (!isLoading()) {
					submitLive(number);
				}
			});
			this.slider.onChangeEnd(number -> submitLiveEnd());
		}

		private void showValue(final double number) {
			this.value.setText(String.format(Locale.ROOT, "%." + this.decimals + "f", number));
		}

		@Override
		List<Part> parts() {
			return List.of(new Part(this.slider, true), new Part(this.value, false));
		}

		@Override
		void show(final Double number) {
			if (number != null) {
				this.slider.setValue(number);
			}
			showValue(this.slider.getValue());
		}
	}

	/** A select. */
	static final class ChoiceEditor<V> extends PropertyEditor<V> {
		private final Select<V> select = Select.create();

		ChoiceEditor(final Property.Choice<V> kind, final PropertyHost host) {
			super(kind, host);
			this.select.setItems(kind.items());
			this.select.setItemText(kind.labelFunction());
			this.select.onChange((final V value) -> {
				if (!isLoading()) {
					submit(value);
				}
			});
		}

		@Override
		List<Part> parts() {
			return List.of(new Part(this.select, true));
		}

		@Override
		void show(final V value) {
			this.select.setValue(value);
		}

		@Override
		void setInvalid(final boolean invalid) {
			this.select.setInvalid(invalid);
		}
	}

	/** A hex field. */
	static final class ColorEditor extends PropertyEditor<Color> {
		private final boolean alpha;
		private final ColorField field = new ColorField();
		private boolean dirty = false;
		private String shown = "";

		ColorEditor(final Property.ColorRow kind, final PropertyHost host) {
			super(kind, host);
			this.alpha = kind.hasAlpha();
			this.field.setMaxLength(this.alpha ? 9 : 7);
			this.field.onChange(text -> {
				if (!isLoading()) {
					this.dirty = true;
				}
			});
			this.field.onSubmit(text -> commitPending());
			this.field.onCommit(this::commitPending);
			track(this.field);
		}

		@Override
		List<Part> parts() {
			return List.of(new Part(this.field, true));
		}

		@Override
		void show(final Color value) {
			if (value != null) {
				this.shown = this.alpha ? ColorHex.formatWithAlpha(value) : ColorHex.formatOpaque(value);
				this.field.setText(this.shown);
			}
			this.dirty = false;
			this.field.setInvalid(false);
		}

		@Override
		boolean editing() {
			return this.dirty;
		}

		@Override
		void commitPending() {
			if (!this.dirty) {
				return;
			}
			this.dirty = false;
			final String text = this.field.getText();
			final Color color = ColorHex.parse(text);
			if (color == null) {
				reject("_T{ewol.property.invalidColor}");
				return;
			}
			if (text.trim().equalsIgnoreCase(this.shown)) {
				reject(null);
				return;
			}
			submit(color);
		}

		@Override
		void setInvalid(final boolean invalid) {
			this.field.setInvalid(invalid);
		}
	}

	/** Two or three number fields, each with the letter of its axis. */
	static final class VectorEditor<V> extends PropertyEditor<V> {
		/** The width of the text of a field of an axis that has no range, in logical pixels. */
		private static final float VECTOR_TEXT_WIDTH = 56.0f;
		private final Property.VectorRow<V> kind;
		private final NumberField[] fields;
		private final PropertyName[] axes;
		private double[] last;

		VectorEditor(final Property.VectorRow<V> kind, final PropertyHost host) {
			super(kind, host);
			this.kind = kind;
			final int count = kind.dimension();
			this.fields = new NumberField[count];
			this.axes = new PropertyName[count];
			this.last = new double[count];
			// the axis letters are symbols, not words: they are not translated on purpose
			final String[] letters = { "X", "Y", "Z" };
			for (int i = 0; i < count; i++) {
				final NumberField field = NumberField.create();
				// no step buttons: three fields with them need more than a row of the grid gives, and the axis
				// letter scrubs the value (the arrow keys of the entry step it too)
				field.setSpinMode(SpinPosition.NONE_NONE);
				field.setDecimals(kind.decimalCount());
				field.setRange(kind.fieldMin(), kind.fieldMax());
				// three fields share the editor cell: room for a value such as -123.4, not for twelve digits
				field.setUnboundedTextWidth(VECTOR_TEXT_WIDTH);
				field.setIncrement(kind.step());
				field.onChange(value -> {
					if (!isLoading() && !field.isEditing()) {
						push();
					}
				});
				track(field);
				this.fields[i] = field;
				this.axes[i] = new PropertyName(letters[i], i);
				this.axes[i].setScrub(new FieldScrub(field, kind.step(), kind.min(), kind.max(), kind.decimalCount(),
						value -> push(), this::reload));
				this.axes[i].setFocusTarget(() -> field);
			}
		}

		@Override
		List<Part> parts() {
			final List<Part> out = new ArrayList<>();
			for (int i = 0; i < this.fields.length; i++) {
				out.add(new Part(this.axes[i], false));
				out.add(new Part(this.fields[i], true));
			}
			return out;
		}

		@Override
		void show(final V value) {
			if (value != null) {
				final double[] parts = this.kind.split(value);
				for (int i = 0; i < this.fields.length; i++) {
					this.fields[i].setValue(parts[i]);
				}
			}
			this.last = current();
		}

		private double[] current() {
			final double[] out = new double[this.fields.length];
			for (int i = 0; i < out.length; i++) {
				out[i] = this.fields[i].getValue();
			}
			return out;
		}

		@Override
		boolean editing() {
			for (final NumberField field : this.fields) {
				if (field.isEditing()) {
					return true;
				}
			}
			return false;
		}

		private void push() {
			final double[] now = current();
			if (Arrays.equals(now, this.last)) {
				return;
			}
			this.last = now;
			submit(this.kind.join(now));
		}

		@Override
		void commitPending() {
			for (final NumberField field : this.fields) {
				if (field.isEditing()) {
					field.commit();
				}
			}
			push();
		}

		@Override
		void setInvalid(final boolean invalid) {
			for (final NumberField field : this.fields) {
				field.setInvalid(invalid);
			}
		}
	}

	/** An angle slider. */
	static final class AngleEditor extends PropertyEditor<Double> {
		private final AngleSlider slider = AngleSlider.create();

		AngleEditor(final Property.AngleRow kind, final PropertyHost host) {
			super(kind, host);
			this.slider.setRange(kind.min(), kind.max());
			this.slider.setStep(kind.step());
			// a drag: the setter follows it, one change at its end from the value before it
			this.slider.onChange(value -> {
				if (!isLoading()) {
					submitLive(value);
				}
			});
			this.slider.onChangeEnd(value -> submitLiveEnd());
		}

		@Override
		List<Part> parts() {
			return List.of(new Part(this.slider, true));
		}

		@Override
		void show(final Double value) {
			if (value != null) {
				this.slider.setValue(value);
			}
		}
	}
}
