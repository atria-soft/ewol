/**
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.property;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.widget.Widget;

/**
 * One row of a {@link PropertyGrid}: a name, a getter that reads the value of the edited object, a setter that
 * writes it, and the editor of its kind. A property is made by one of the factories ({@link #text}, {@link #bool},
 * {@link #integer}, {@link #number}, {@link #slider}, {@link #choice}, {@link #color}, {@link #vector2},
 * {@link #vector3}, {@link #angle}, {@link #info}, {@link #action}, {@link #custom}), then given to the grid:
 * <pre>{@code
 * grid.section("Transform",
 *     Property.vector3("Position", () -> this.position, value -> this.position = value),
 *     Property.angle("Rotation", () -> this.rotation, value -> this.rotation = value).defaultValue(0.0));
 * }</pre>
 * The name is given translated by the application. A property without a setter is read only. The methods of a
 * kind of row ({@code range}, {@code step}, {@code unit}...) and the common ones ({@link #help}, {@link #enabled},
 * {@link #visible}, {@link #defaultValue}, {@link #validate}) chain in any order: each keeps the type of the row.
 * A name, a getter, a list of items, a widget or an action that is null is refused at once
 * ({@link NullPointerException} with a message). There is no reflection and no annotation: the application says
 * what to read and what to write.
 * @param <T> the type of the value
 */
public abstract class Property<T> {
	private final String name;
	private final Supplier<T> getter;
	private final Consumer<T> setter;
	private String help = null;
	private BooleanSupplier enabled = null;
	private BooleanSupplier visible = null;
	private T defaultValue = null;
	private Function<T, String> validator = null;

	Property(final String name, final Supplier<T> getter, final Consumer<T> setter) {
		this.name = Objects.requireNonNull(name, "the name of a property is required");
		this.getter = getter;
		this.setter = setter;
	}

	/** The getter of a row that reads a value: required (the setter may be null for a read only row). */
	private static <X> Supplier<X> required(final Supplier<X> getter) {
		return Objects.requireNonNull(getter, "the getter of a property is required");
	}

	/**
	 * A text row: a text field, committed by Enter or by leaving the field (Escape gives the value back).
	 * @param name the name of the row, translated
	 * @param getter reads the value
	 * @param setter writes the value, null for a read only row
	 * @return the property
	 */
	public static Property<String> text(final String name, final Supplier<String> getter, final Consumer<String> setter) {
		return new TextProperty(name, required(getter), setter);
	}

	/**
	 * A boolean row: a switch, committed at once.
	 * @param name the name of the row, translated
	 * @param getter reads the value
	 * @param setter writes the value, null for a read only row
	 * @return the property
	 */
	public static Property<Boolean> bool(final String name, final Supplier<Boolean> getter, final Consumer<Boolean> setter) {
		return new BoolProperty(name, required(getter), setter);
	}

	/**
	 * An integer row: a number field with its buttons, the name of the row scrubs it by a drag.
	 * @param name the name of the row, translated
	 * @param getter reads the value
	 * @param setter writes the value, null for a read only row
	 * @return the property, to give a {@link Numeric#range range}, a {@link Numeric#step step} or a {@link Numeric#unit unit}
	 */
	public static Numeric<Integer> integer(final String name, final Supplier<Integer> getter, final Consumer<Integer> setter) {
		return new Numeric<>(name, required(getter), setter, true);
	}

	/**
	 * A number row: a number field with its buttons (two decimals by default), the name of the row scrubs it.
	 * @param name the name of the row, translated
	 * @param getter reads the value
	 * @param setter writes the value, null for a read only row
	 * @return the property, to give a {@link Numeric#range range}, a {@link Numeric#step step}, the
	 *         {@link Numeric#decimals decimals} or a {@link Numeric#unit unit}
	 */
	public static Numeric<Double> number(final String name, final Supplier<Double> getter, final Consumer<Double> setter) {
		return new Numeric<>(name, required(getter), setter, false);
	}

	/**
	 * A slider row: a slider and its value, committed while it is dragged.
	 * @param name the name of the row, translated
	 * @param getter reads the value
	 * @param setter writes the value, null for a read only row
	 * @return the property, to give a {@link SliderRow#range range}
	 */
	public static SliderRow slider(final String name, final Supplier<Double> getter, final Consumer<Double> setter) {
		return new SliderRow(name, required(getter), setter);
	}

	/**
	 * A choice row: a select over a list of values, committed at once.
	 * @param <V> the type of the values
	 * @param name the name of the row, translated
	 * @param getter reads the value
	 * @param setter writes the value, null for a read only row
	 * @param items the values to choose from
	 * @return the property, to give the {@link Choice#label label function}
	 */
	public static <V> Choice<V> choice(final String name, final Supplier<V> getter, final Consumer<V> setter,
			final List<? extends V> items) {
		Objects.requireNonNull(items, "the items of a choice are required");
		return new Choice<>(name, required(getter), setter, new ArrayList<V>(items));
	}

	/**
	 * A choice row over the constants of an enum (labelled by their name until {@link Choice#label} says otherwise).
	 * @param <E> the enum
	 * @param name the name of the row, translated
	 * @param type the enum
	 * @param getter reads the value
	 * @param setter writes the value, null for a read only row
	 * @return the property
	 */
	public static <E extends Enum<E>> Choice<E> choice(final String name, final Class<E> type, final Supplier<E> getter,
			final Consumer<E> setter) {
		Objects.requireNonNull(type, "the enum of a choice is required");
		final Choice<E> out = new Choice<>(name, required(getter), setter, List.of(type.getEnumConstants()));
		out.label(Enum::name);
		return out;
	}

	/**
	 * A colour row: a hex field ({@code #RRGGBB}, or {@code #RRGGBBAA} with {@link ColorRow#alpha alpha}), committed
	 * by Enter or by leaving the field.
	 * @param name the name of the row, translated
	 * @param getter reads the value
	 * @param setter writes the value, null for a read only row
	 * @return the property
	 */
	public static ColorRow color(final String name, final Supplier<Color> getter, final Consumer<Color> setter) {
		return new ColorRow(name, required(getter), setter);
	}

	/**
	 * A row of two number fields on one line, marked X and Y; dragging a letter scrubs its field.
	 * @param name the name of the row, translated
	 * @param getter reads the value
	 * @param setter writes the value, null for a read only row
	 * @return the property
	 */
	public static VectorRow<Vector2f> vector2(final String name, final Supplier<Vector2f> getter, final Consumer<Vector2f> setter) {
		return new VectorRow<>(name, required(getter), setter, 2, value -> new double[] { value.x(), value.y() },
				parts -> new Vector2f((float) parts[0], (float) parts[1]));
	}

	/**
	 * A row of three number fields on one line, marked X, Y and Z; dragging a letter scrubs its field.
	 * @param name the name of the row, translated
	 * @param getter reads the value
	 * @param setter writes the value, null for a read only row
	 * @return the property
	 */
	public static VectorRow<Vector3f> vector3(final String name, final Supplier<Vector3f> getter, final Consumer<Vector3f> setter) {
		return new VectorRow<>(name, required(getter), setter, 3, value -> new double[] { value.x(), value.y(), value.z() },
				parts -> new Vector3f((float) parts[0], (float) parts[1], (float) parts[2]));
	}

	/**
	 * An angle row: an angle slider, in degrees, committed while it is dragged.
	 * @param name the name of the row, translated
	 * @param getter reads the value in degrees
	 * @param setter writes the value in degrees, null for a read only row
	 * @return the property
	 */
	public static AngleRow angle(final String name, final Supplier<Double> getter, final Consumer<Double> setter) {
		return new AngleRow(name, required(getter), setter);
	}

	/**
	 * A read only row that shows a text, read again at each {@link PropertyGrid#refresh()}. {@code defaultValue} and
	 * {@code validate} mean nothing on it (there is no setter, so no reset button and no edit to check).
	 * @param name the name of the row, translated
	 * @param getter reads the text
	 * @return the property
	 */
	public static Property<String> info(final String name, final Supplier<String> getter) {
		return new InfoProperty(name, required(getter));
	}

	/**
	 * A row with a button in its editor cell. It reads and writes nothing, and the grid emits no change for it:
	 * {@code defaultValue} and {@code validate} mean nothing on it.
	 * @param name the name of the row, translated
	 * @param buttonText the text of the button, translated
	 * @param action what the button does
	 * @return the property
	 */
	public static Property<Void> action(final String name, final String buttonText, final Runnable action) {
		Objects.requireNonNull(buttonText, "the text of the button is required");
		Objects.requireNonNull(action, "the action of the button is required");
		return new ActionProperty(name, buttonText, action);
	}

	/**
	 * A row with a widget of the application in its editor cell (the grid places it, and it reads and writes
	 * nothing of the grid).
	 * @param name the name of the row, translated
	 * @param widget the widget of the cell
	 * @return the property
	 */
	public static Property<Void> custom(final String name, final Widget widget) {
		Objects.requireNonNull(widget, "the widget of a custom row is required");
		return new CustomProperty(name, widget);
	}

	// ------------------------------------------------------------------------
	// The common methods
	// ------------------------------------------------------------------------

	/**
	 * A help text: the tooltip of the name of the row (the name is in it too, whole when it was cut), also searched.
	 * @param text the help, translated
	 * @return this property
	 */
	public Property<T> help(final String text) {
		this.help = Objects.requireNonNull(text, "the help of a property is required");
		return this;
	}

	/**
	 * Say when the row can be edited (read again after each edit and at each refresh): a row that is not enabled shows
	 * its value and takes no focus.
	 * @param enabled the condition
	 * @return this property
	 */
	public Property<T> enabled(final BooleanSupplier enabled) {
		this.enabled = Objects.requireNonNull(enabled, "the condition of enabled is required");
		return this;
	}

	/**
	 * Say when the row is shown (read again after each edit and at each refresh).
	 * @param visible the condition
	 * @return this property
	 */
	public Property<T> visible(final BooleanSupplier visible) {
		this.visible = Objects.requireNonNull(visible, "the condition of visible is required");
		return this;
	}

	/**
	 * The default value: a row whose value differs shows its name in bold, with a small button that gives the default
	 * to the setter (a user action: the grid emits a change). A null default is refused ({@link NullPointerException}):
	 * a row without a default is a row that never calls {@code defaultValue}.
	 * @param value the default value
	 * @return this property
	 */
	public Property<T> defaultValue(final T value) {
		this.defaultValue = Objects.requireNonNull(value, "the default value of a property is required");
		return this;
	}

	/**
	 * A rule for the value an editor gives: a message (translated) when it is not acceptable, null when it is. The
	 * setter is not called for a value that is not, the editor takes the error state, the message shows under the row and
	 * the object keeps its last good value.
	 * @param rule the rule
	 * @return this property
	 */
	public Property<T> validate(final Function<T, String> rule) {
		this.validator = Objects.requireNonNull(rule, "the rule of a property is required");
		return this;
	}

	/**
	 * @return the name of the row
	 */
	public String name() {
		return this.name;
	}

	/**
	 * @return the help text, null if none
	 */
	public String help() {
		return this.help;
	}

	/**
	 * @return whether the row has no setter
	 */
	public boolean isReadOnly() {
		return this.setter == null;
	}

	/**
	 * @return the value the getter gives now (null for a row that reads nothing)
	 */
	public T value() {
		return read();
	}

	// ------------------------------------------------------------------------
	// For the grid
	// ------------------------------------------------------------------------

	T read() {
		return this.getter == null ? null : this.getter.get();
	}

	/**
	 * The value the property has after a write of {@code written}: the getter read back, or {@code written} for a row
	 * without a getter.
	 */
	T readBack(final T written) {
		return this.getter == null ? written : this.getter.get();
	}

	void write(final T value) {
		if (this.setter != null) {
			this.setter.accept(value);
		}
	}

	/**
	 * Give an old value back to the setter, with the checks of a commit: the row has a setter and is enabled, the old
	 * value passes the rule, and the getter still gives the value the change wrote (nothing was edited since).
	 * @param old the old value of a {@link PropertyChange}
	 * @param written the value that change wrote
	 * @return whether the setter got the old value
	 */
	boolean undoObject(final Object old, final Object written) {
		if (!canUndoObject(old, written)) {
			return false;
		}
		write(cast(old));
		return true;
	}

	/** Whether {@link #undoObject} would write now (the same checks, nothing written). */
	boolean canUndoObject(final Object old, final Object written) {
		return this.setter != null && isEnabledNow() && check(cast(old)) == null && Objects.equals(read(), written);
	}

	@SuppressWarnings("unchecked")
	private T cast(final Object value) {
		return (T) value;
	}

	boolean isEnabledNow() {
		return this.enabled == null || this.enabled.getAsBoolean();
	}

	boolean isVisibleNow() {
		return this.visible == null || this.visible.getAsBoolean();
	}

	T defaultOrNull() {
		return this.defaultValue;
	}

	boolean isModified() {
		return this.defaultValue != null && this.getter != null && this.setter != null
				&& !Objects.equals(this.defaultValue, read());
	}

	String check(final T value) {
		return this.validator == null ? null : this.validator.apply(value);
	}

	abstract PropertyEditor<T> createEditor(PropertyHost host);

	// ------------------------------------------------------------------------
	// The kinds
	// ------------------------------------------------------------------------

	private static final class TextProperty extends Property<String> {
		TextProperty(final String name, final Supplier<String> getter, final Consumer<String> setter) {
			super(name, getter, setter);
		}

		@Override
		PropertyEditor<String> createEditor(final PropertyHost host) {
			return new PropertyEditors.TextEditor(this, host);
		}
	}

	private static final class BoolProperty extends Property<Boolean> {
		BoolProperty(final String name, final Supplier<Boolean> getter, final Consumer<Boolean> setter) {
			super(name, getter, setter);
		}

		@Override
		PropertyEditor<Boolean> createEditor(final PropertyHost host) {
			return new PropertyEditors.BoolEditor(this, host);
		}
	}

	private static final class InfoProperty extends Property<String> {
		InfoProperty(final String name, final Supplier<String> getter) {
			super(name, getter, null);
		}

		@Override
		PropertyEditor<String> createEditor(final PropertyHost host) {
			return new PropertyEditors.InfoEditor(this, host);
		}
	}

	private static final class ActionProperty extends Property<Void> {
		private final String buttonText;
		private final Runnable action;

		ActionProperty(final String name, final String buttonText, final Runnable action) {
			super(name, null, null);
			this.buttonText = buttonText;
			this.action = action;
		}

		@Override
		PropertyEditor<Void> createEditor(final PropertyHost host) {
			return new PropertyEditors.ActionEditor(this, host, this.buttonText, this.action);
		}
	}

	private static final class CustomProperty extends Property<Void> {
		private final Widget widget;

		CustomProperty(final String name, final Widget widget) {
			super(name, null, null);
			this.widget = widget;
		}

		@Override
		PropertyEditor<Void> createEditor(final PropertyHost host) {
			return new PropertyEditors.CustomEditor(this, host, this.widget);
		}
	}

	/**
	 * An integer or a number row: its range, its step (the buttons, the keys, the scrub), its decimals and the unit
	 * written after the value.
	 * @param <N> {@link Integer} or {@link Double}
	 */
	public static final class Numeric<N extends Number> extends Property<N> {
		private final boolean integer;
		private double min;
		private double max;
		/** Whether {@link #range(double, double)} was called: else the field has no range (its natural width stays small). */
		private boolean ranged = false;
		private double step;
		private int decimals;
		private String unit = null;

		Numeric(final String name, final Supplier<N> getter, final Consumer<N> setter, final boolean integer) {
			super(name, getter, setter);
			this.integer = integer;
			this.min = integer ? Integer.MIN_VALUE : -1.0e9;
			this.max = integer ? Integer.MAX_VALUE : 1.0e9;
			this.step = integer ? 1.0 : 0.1;
			this.decimals = integer ? 0 : 2;
		}

		/**
		 * @param min the least value
		 * @param max the largest value
		 * @return this property
		 */
		public Numeric<N> range(final double min, final double max) {
			this.min = min;
			this.max = max;
			this.ranged = true;
			return this;
		}

		/**
		 * @param step what a button, an arrow key and a pixel of scrub change (1 for an integer, 0.1 for a number)
		 * @return this property
		 */
		public Numeric<N> step(final double step) {
			this.step = step;
			return this;
		}

		/**
		 * @param decimals the decimals of a number row (ignored by an integer row)
		 * @return this property
		 */
		public Numeric<N> decimals(final int decimals) {
			if (!this.integer) {
				this.decimals = decimals;
			}
			return this;
		}

		/**
		 * @param unit the unit shown after the value, translated if it is a word (m, kg, %)
		 * @return this property
		 */
		public Numeric<N> unit(final String unit) {
			this.unit = unit;
			return this;
		}

		boolean isInteger() {
			return this.integer;
		}

		double min() {
			return this.min;
		}

		double max() {
			return this.max;
		}

		/** @return the least value the field takes: none (infinite) unless the application gave a range */
		double fieldMin() {
			return this.ranged ? this.min : Double.NEGATIVE_INFINITY;
		}

		/** @return the largest value the field takes: none (infinite) unless the application gave a range */
		double fieldMax() {
			return this.ranged ? this.max : Double.POSITIVE_INFINITY;
		}

		double step() {
			return this.step;
		}

		int decimalCount() {
			return this.decimals;
		}

		String unitText() {
			return this.unit;
		}

		@SuppressWarnings("unchecked")
		N fromDouble(final double value) {
			if (this.integer) {
				// an integer row with no range has an unbounded field: what is typed stays in the int
				return (N) Integer.valueOf((int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, Math.round(value))));
			}
			return (N) Double.valueOf(value);
		}

		/** {@inheritDoc} */
		@Override
		public Numeric<N> help(final String text) {
			super.help(text);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public Numeric<N> enabled(final BooleanSupplier enabled) {
			super.enabled(enabled);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public Numeric<N> visible(final BooleanSupplier visible) {
			super.visible(visible);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public Numeric<N> defaultValue(final N value) {
			super.defaultValue(value);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public Numeric<N> validate(final Function<N, String> rule) {
			super.validate(rule);
			return this;
		}

		@Override
		PropertyEditor<N> createEditor(final PropertyHost host) {
			return new PropertyEditors.NumericEditor<>(this, host);
		}
	}

	/** A slider row: its range, its step and the decimals of the value shown. */
	public static final class SliderRow extends Property<Double> {
		private double min = 0.0;
		private double max = 1.0;
		private double step = 0.01;
		private int decimals = 2;

		SliderRow(final String name, final Supplier<Double> getter, final Consumer<Double> setter) {
			super(name, getter, setter);
		}

		/**
		 * @param min the least value (0 by default)
		 * @param max the largest value (1 by default)
		 * @return this property
		 */
		public SliderRow range(final double min, final double max) {
			this.min = min;
			this.max = max;
			return this;
		}

		/**
		 * @param step the step the value snaps to (0.01 by default)
		 * @return this property
		 */
		public SliderRow step(final double step) {
			this.step = step;
			return this;
		}

		/**
		 * @param decimals the decimals of the value shown (2 by default)
		 * @return this property
		 */
		public SliderRow decimals(final int decimals) {
			this.decimals = decimals;
			return this;
		}

		double min() {
			return this.min;
		}

		double max() {
			return this.max;
		}

		double step() {
			return this.step;
		}

		int decimalCount() {
			return this.decimals;
		}

		/** {@inheritDoc} */
		@Override
		public SliderRow help(final String text) {
			super.help(text);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public SliderRow enabled(final BooleanSupplier enabled) {
			super.enabled(enabled);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public SliderRow visible(final BooleanSupplier visible) {
			super.visible(visible);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public SliderRow defaultValue(final Double value) {
			super.defaultValue(value);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public SliderRow validate(final Function<Double, String> rule) {
			super.validate(rule);
			return this;
		}

		@Override
		PropertyEditor<Double> createEditor(final PropertyHost host) {
			return new PropertyEditors.SliderEditor(this, host);
		}
	}

	/**
	 * A choice row.
	 * @param <V> the type of the values
	 */
	public static final class Choice<V> extends Property<V> {
		private final List<V> items;
		private Function<? super V, String> label = String::valueOf;

		Choice(final String name, final Supplier<V> getter, final Consumer<V> setter, final List<V> items) {
			super(name, getter, setter);
			this.items = items;
		}

		/**
		 * @param label what a value shows in the list (translated; {@link String#valueOf} by default, the name of
		 *        the constant for an enum)
		 * @return this property
		 */
		public Choice<V> label(final Function<? super V, String> label) {
			this.label = Objects.requireNonNull(label, "the label function of a choice is required");
			return this;
		}

		List<V> items() {
			return this.items;
		}

		Function<? super V, String> labelFunction() {
			return this.label;
		}

		/** {@inheritDoc} */
		@Override
		public Choice<V> help(final String text) {
			super.help(text);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public Choice<V> enabled(final BooleanSupplier enabled) {
			super.enabled(enabled);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public Choice<V> visible(final BooleanSupplier visible) {
			super.visible(visible);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public Choice<V> defaultValue(final V value) {
			super.defaultValue(value);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public Choice<V> validate(final Function<V, String> rule) {
			super.validate(rule);
			return this;
		}

		@Override
		PropertyEditor<V> createEditor(final PropertyHost host) {
			return new PropertyEditors.ChoiceEditor<>(this, host);
		}
	}

	/** A colour row. */
	public static final class ColorRow extends Property<Color> {
		private boolean alpha = false;

		ColorRow(final String name, final Supplier<Color> getter, final Consumer<Color> setter) {
			super(name, getter, setter);
		}

		/**
		 * @param alpha whether the colour has an alpha channel ({@code #RRGGBBAA})
		 * @return this property
		 */
		public ColorRow alpha(final boolean alpha) {
			this.alpha = alpha;
			return this;
		}

		boolean hasAlpha() {
			return this.alpha;
		}

		/** {@inheritDoc} */
		@Override
		public ColorRow help(final String text) {
			super.help(text);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public ColorRow enabled(final BooleanSupplier enabled) {
			super.enabled(enabled);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public ColorRow visible(final BooleanSupplier visible) {
			super.visible(visible);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public ColorRow defaultValue(final Color value) {
			super.defaultValue(value);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public ColorRow validate(final Function<Color, String> rule) {
			super.validate(rule);
			return this;
		}

		@Override
		PropertyEditor<Color> createEditor(final PropertyHost host) {
			return new PropertyEditors.ColorEditor(this, host);
		}
	}

	/**
	 * A row of two or three number fields.
	 * @param <V> {@code Vector2f} or {@code Vector3f}
	 */
	public static final class VectorRow<V> extends Property<V> {
		private final int dimension;
		private final Function<V, double[]> split;
		private final Function<double[], V> join;
		private double min = -1.0e9;
		private double max = 1.0e9;
		/** Whether {@link #range(double, double)} was called: else the fields have no range (their natural width stays small). */
		private boolean ranged = false;
		private double step = 0.1;
		private int decimals = 2;

		VectorRow(final String name, final Supplier<V> getter, final Consumer<V> setter, final int dimension,
				final Function<V, double[]> split, final Function<double[], V> join) {
			super(name, getter, setter);
			this.dimension = dimension;
			this.split = split;
			this.join = join;
		}

		/**
		 * @param min the least value of a component
		 * @param max the largest value of a component
		 * @return this property
		 */
		public VectorRow<V> range(final double min, final double max) {
			this.min = min;
			this.max = max;
			this.ranged = true;
			return this;
		}

		/**
		 * @param step what a button, an arrow key and a pixel of scrub change (0.1 by default)
		 * @return this property
		 */
		public VectorRow<V> step(final double step) {
			this.step = step;
			return this;
		}

		/**
		 * @param decimals the decimals of a component (2 by default)
		 * @return this property
		 */
		public VectorRow<V> decimals(final int decimals) {
			this.decimals = decimals;
			return this;
		}

		int dimension() {
			return this.dimension;
		}

		double[] split(final V value) {
			return this.split.apply(value);
		}

		V join(final double[] parts) {
			return this.join.apply(parts);
		}

		double min() {
			return this.min;
		}

		double max() {
			return this.max;
		}

		/** @return the least value of a field: none (infinite) unless the application gave a range */
		double fieldMin() {
			return this.ranged ? this.min : Double.NEGATIVE_INFINITY;
		}

		/** @return the largest value of a field: none (infinite) unless the application gave a range */
		double fieldMax() {
			return this.ranged ? this.max : Double.POSITIVE_INFINITY;
		}

		double step() {
			return this.step;
		}

		int decimalCount() {
			return this.decimals;
		}

		/** {@inheritDoc} */
		@Override
		public VectorRow<V> help(final String text) {
			super.help(text);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public VectorRow<V> enabled(final BooleanSupplier enabled) {
			super.enabled(enabled);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public VectorRow<V> visible(final BooleanSupplier visible) {
			super.visible(visible);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public VectorRow<V> defaultValue(final V value) {
			super.defaultValue(value);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public VectorRow<V> validate(final Function<V, String> rule) {
			super.validate(rule);
			return this;
		}

		@Override
		PropertyEditor<V> createEditor(final PropertyHost host) {
			return new PropertyEditors.VectorEditor<>(this, host);
		}
	}

	/** An angle row, in degrees. */
	public static final class AngleRow extends Property<Double> {
		private double min = 0.0;
		private double max = 360.0;
		private double step = 1.0;

		AngleRow(final String name, final Supplier<Double> getter, final Consumer<Double> setter) {
			super(name, getter, setter);
		}

		/**
		 * @param min the least angle in degrees (0 by default)
		 * @param max the largest angle in degrees (360 by default)
		 * @return this property
		 */
		public AngleRow range(final double min, final double max) {
			this.min = min;
			this.max = max;
			return this;
		}

		/**
		 * @param step the step in degrees the angle snaps to (1 by default)
		 * @return this property
		 */
		public AngleRow step(final double step) {
			this.step = step;
			return this;
		}

		double min() {
			return this.min;
		}

		double max() {
			return this.max;
		}

		double step() {
			return this.step;
		}

		/** {@inheritDoc} */
		@Override
		public AngleRow help(final String text) {
			super.help(text);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public AngleRow enabled(final BooleanSupplier enabled) {
			super.enabled(enabled);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public AngleRow visible(final BooleanSupplier visible) {
			super.visible(visible);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public AngleRow defaultValue(final Double value) {
			super.defaultValue(value);
			return this;
		}

		/** {@inheritDoc} */
		@Override
		public AngleRow validate(final Function<Double, String> rule) {
			super.validate(rule);
			return this;
		}

		@Override
		PropertyEditor<Double> createEditor(final PropertyHost host) {
			return new PropertyEditors.AngleEditor(this, host);
		}
	}
}
