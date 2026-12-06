package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A group of {@link RadioButton}s, one checked at a time: the choice of one value among a few, each radio standing
 * for a value of type {@code T} (an enum, a string, a number).
 *
 * <pre>{@code
 * final RadioGroup<Quality> quality = RadioGroup.<Quality>vertical()
 *         .add(Quality.LOW, "Low")
 *         .add(Quality.HIGH, "High")
 *         .value(Quality.HIGH)
 *         .onChange(chosen -> settings.setQuality(chosen));
 * RadioGroup.<String>horizontal().add("Small").add("Large");      // a radio's text: String.valueOf(value)
 * }</pre>
 *
 * <p>The value is the value of the radio checked ({@link #getValue()}, null for none); {@link #getSelectedIndex()} is
 * its position. Events (the user checked another radio, by the mouse or the arrows; the setters never emit):
 * {@link #CHANGE} ({@link #onChange}, the value) and {@link #INDEX_CHANGE} ({@link #onIndexChange}, its index). A value
 * or an index given before its radio is added is checked when the radio arrives.</p>
 *
 * <p>The group lays its radios out in a row or a column (vertical by default, {@link #gap(float)} between them); it
 * holds radios only, made by the group: {@link #add(Object, Widget)} makes a radio of any widget, {@link #remove(Object)}
 * and {@link #clear()} take them away (and destroy them, where a container's {@code remove(w)} and {@code clear()} only
 * detach), {@link #getRadioButtons()} lists them. It is a {@link CompoundWidget}: no {@code add(Widget...)},
 * {@code insert}, {@code remove(Widget)} nor {@code setChildren}, and no children: {@link #getChildren()} is empty.</p>
 *
 * <p>Keyboard: the group is one tab stop (the radio checked, else the first one); the arrows move to the previous
 * or next radio and check it, around the group.</p>
 *
 * @param <T> the type of the values
 */
public final class RadioGroup<T> extends CompoundWidget {
	private static final Logger LOGGER = LoggerFactory.getLogger(RadioGroup.class);

	/** The user checked another radio of the group (never a setter): its value (a {@code T}: {@link #onChange} gives it typed). */
	public static final WidgetEvent<Object> CHANGE = WidgetEvent.of(RadioGroup.class, "CHANGE");
	/** The user checked another radio of the group (never a setter): its index. */
	public static final WidgetEvent<Integer> INDEX_CHANGE = WidgetEvent.of(RadioGroup.class, "INDEX_CHANGE");

	private final List<RadioButton> radioButtons = new ArrayList<>();
	/** The choice is no valid one: every radio takes the danger state of the theme. */
	private boolean invalid = false;
	/** The value of each radio, in the order of the radios. */
	private final List<T> values = new ArrayList<>();
	private int selectedIndex = -1;
	/** The index the code asked for before its radio was added (-1: none): applied when it arrives. */
	private int pendingIndex = -1;
	/** The value the code asked for before its radio was added (null: none): checked when it arrives. */
	private T pendingValue = null;
	private boolean updating = false;
	/** The first drawing checked (in debug) that what was asked for has its radio. */
	private boolean waitingChecked = false;

	/**
	 * The row or the column of the radios: a part of the group, which groups them by the alignment of the group and
	 * tells it when a radio leaves.
	 */
	private final class Radios extends LinearLayout {
		Radios(final DisplayMode mode) {
			super(mode);
		}

		@Override
		protected Alignment getChildAlign() {
			return RadioGroup.this.getChildAlign();
		}

		@Override
		protected void requestDestroyFromChild(final EwolObject child) {
			radioLeft(child);
			super.requestDestroyFromChild(child);
		}
	}

	private final Radios radios;

	/**
	 * Constructor with default vertical layout.
	 */
	public RadioGroup() {
		this(DisplayMode.VERTICAL);
	}

	/**
	 * Constructor with specified layout mode.
	 * @param mode The display mode (HORIZONTAL or VERTICAL)
	 */
	public RadioGroup(final DisplayMode mode) {
		this.radios = new Radios(mode);
		// a control: its natural size (the layout of its radios fills it)
		this.propertyStretch = false;
		setPart(this.radios);
	}

	/** The radios are at the top left of a column, on the left of a row (as in any layout), unless {@code align(...)}. */
	@Override
	protected Alignment getDefaultChildAlign() {
		return this.radios.getMode() == DisplayMode.VERTICAL ? Alignment.TOP_LEFT : Alignment.LEFT;
	}

	/** @return the space between two radios, in logical pixels */
	public float getGap() {
		return this.radios.getGap();
	}

	/**
	 * Set the space between two radios, in logical pixels (rounded to whole pixels).
	 * @param gap the gap, negative values count as 0
	 */
	public void setGap(final float gap) {
		this.radios.setGap(gap);
	}

	/**
	 * Fluent {@link #setGap(float)}.
	 * @param gap the space between two radios, in logical pixels
	 * @return this group for chaining
	 */
	public RadioGroup<T> gap(final float gap) {
		setGap(gap);
		return this;
	}

	/** @return the space around the radios, in logical pixels */
	public float getPadding() {
		return this.radios.getPadding();
	}

	/**
	 * Set the space around the radios, on the four sides, in logical pixels.
	 * @param padding the padding, negative values count as 0
	 */
	public void setPadding(final float padding) {
		this.radios.setPadding(padding);
	}

	/**
	 * Fluent {@link #setPadding(float)}.
	 * @param padding the space around the radios, in logical pixels
	 * @return this group for chaining
	 */
	public RadioGroup<T> padding(final float padding) {
		setPadding(padding);
		return this;
	}

	/**
	 * Add a radio for a value, with its text: {@code String.valueOf(value)}.
	 * @param value the value of the radio (not null)
	 * @return this group for chaining
	 * @throws IllegalArgumentException for a null value
	 */
	public RadioGroup<T> add(final T value) {
		return add(value, value == null ? "" : String.valueOf(value));
	}

	/**
	 * Add a radio for a value, with the text it shows.
	 * @param value the value of the radio (not null)
	 * @param text the text of the radio
	 * @return this group for chaining
	 * @throws IllegalArgumentException for a null value
	 */
	public RadioGroup<T> add(final T value, final String text) {
		checkValue(value, "add");
		return addRadio(value, new RadioButton(text));
	}

	/**
	 * Add a radio for a value, whose content is any widget (an icon and a text, a color swatch...).
	 * @param value the value of the radio (not null)
	 * @param content what the radio shows beside its mark
	 * @return this group for chaining
	 * @throws IllegalArgumentException for a null value or content
	 */
	public RadioGroup<T> add(final T value, final Widget content) {
		checkValue(value, "add");
		if (content == null) {
			throw new IllegalArgumentException("RadioGroup.add(" + value + ", null): give the widget the radio shows");
		}
		return addRadio(value, new RadioButton(content));
	}

	private static void checkValue(final Object value, final String call) {
		if (value == null) {
			throw new IllegalArgumentException("RadioGroup." + call + "(null, ...): a radio has a value (null is the "
					+ "value of no radio checked: setValue(null))");
		}
	}

	private RadioGroup<T> addRadio(final T value, final RadioButton radioButton) {
		final int index = this.radioButtons.size();
		this.radioButtons.add(radioButton);
		radioButton.setInvalid(this.invalid);
		this.values.add(value);
		this.radios.add(radioButton);
		// the user checked it (a radio cannot be unchecked by the user): the others go (its place may change when
		// another radio is removed)
		radioButton.onChange((final Boolean checked) -> {
			if (!this.updating && Boolean.TRUE.equals(checked)) {
				selectIndex(this.radioButtons.indexOf(radioButton), true);
			}
		});
		if (this.pendingValue != null && this.pendingValue.equals(value)) {
			this.pendingValue = null;
			selectIndex(index, false);
		} else if (this.pendingIndex == index) {
			this.pendingIndex = -1;
			selectIndex(index, false);
		}
		return this;
	}

	/**
	 * Check one radio and uncheck the others.
	 * @param index the index to select (-1 to deselect all)
	 * @param byUser true for what the user did (the radios unchecked and the group emit their events), false for the
	 *               code (nothing is emitted)
	 */
	private void selectIndex(final int index, final boolean byUser) {
		if (this.selectedIndex == index) {
			return;
		}
		this.updating = true;
		try {
			for (int iii = 0; iii < this.radioButtons.size(); iii++) {
				final RadioButton radio = this.radioButtons.get(iii);
				final boolean checked = iii == index;
				if (byUser) {
					radio.setCheckedByUser(checked);
				} else {
					radio.setChecked(checked);
				}
			}
			this.selectedIndex = index;
		} finally {
			this.updating = false;
		}
		if (byUser && index >= 0) {
			emit(CHANGE, (Object) this.values.get(index));
			emit(INDEX_CHANGE, index);
		}
	}

	/**
	 * A radio of the group was checked or unchecked by the code ({@link RadioButton#setChecked}): the group follows,
	 * without event.
	 * @param radio the radio
	 * @param checked its new state
	 */
	void onRadioSet(final RadioButton radio, final boolean checked) {
		if (this.updating) {
			return;
		}
		final int index = this.radioButtons.indexOf(radio);
		if (index < 0) {
			return;
		}
		if (checked) {
			selectIndex(index, false);
		} else if (index == this.selectedIndex) {
			this.selectedIndex = -1;
		}
	}

	/**
	 * Remove the radio of the first value equal to one, and destroy it: unlike {@code remove(w)} of a container, which
	 * only detaches its child, this destroys the radio. The widget given to {@link #add(Object, Widget)} is not
	 * destroyed: it stays in the destroyed radio, and leaves it when another container takes it. The selection follows
	 * its radio: removing the radio checked checks none (and tells nothing: a setter never emits).
	 * @param value the value to remove (null: nothing, so {@code remove(getValue())} with none checked is safe)
	 * @return true when there was a radio for it
	 */
	public boolean remove(final T value) {
		final int index = value == null ? -1 : this.values.indexOf(value);
		if (index < 0) {
			return false;
		}
		// the radio takes itself out of the group (requestDestroyFromChild)
		this.radioButtons.get(index).dispose();
		return true;
	}

	/**
	 * Remove all the radios, and the selection, an index or a value waiting for its radio too. Unlike {@code clear()} of a
	 * container, which only detaches its children, the radios are destroyed; the widgets given to
	 * {@link #add(Object, Widget)} are not (see {@link #remove(Object)}).
	 */
	public void clear() {
		for (final RadioButton radio : new ArrayList<>(this.radioButtons)) {
			radio.dispose();
		}
		this.pendingIndex = -1;
		this.pendingValue = null;
		this.selectedIndex = -1;
	}

	/**
	 * A radio left the group (it is destroyed, or added to another container): the group forgets it and its value; the
	 * selection follows its radio.
	 * @param child the widget that leaves the layout of the radios
	 */
	private void radioLeft(final EwolObject child) {
		final int index = child instanceof final RadioButton radio ? this.radioButtons.indexOf(radio) : -1;
		if (index >= 0) {
			this.radioButtons.remove(index);
			this.values.remove(index);
			if (index == this.selectedIndex) {
				this.selectedIndex = -1;
			} else if (index < this.selectedIndex) {
				this.selectedIndex--;
			}
		}
	}

	/**
	 * In debug, at the first drawing, a value or an index asked for that still has no radio is logged (once): a typo in
	 * {@code value(x)} otherwise leaves every radio unchecked without a word.
	 */
	@Override
	protected void systemDraw(final DrawProperty displayProp) {
		if (!this.waitingChecked && !this.propertyHide) {
			this.waitingChecked = true;
			if (Ewol.isDebug()) {
				warnWaiting();
			}
		}
		super.systemDraw(displayProp);
	}

	private void warnWaiting() {
		final String what;
		if (this.pendingValue != null) {
			what = "value(" + this.pendingValue + ")";
		} else if (this.pendingIndex >= 0) {
			what = "selectedIndex(" + this.pendingIndex + ")";
		} else {
			return;
		}
		LOGGER.warn("RadioGroup.{} waits for a radio, and none matches at the first drawing ({} radios: {}): none is "
				+ "checked. Created at {}", what, this.values.size(), this.values, getSourceLocation());
	}

	/**
	 * @return the index of the radio checked, -1 for none (an index asked for before its radio is added gives -1
	 *         until the radio arrives)
	 */
	public int getSelectedIndex() {
		return this.selectedIndex;
	}

	/**
	 * Check a radio from the code: {@link #CHANGE} and {@link #INDEX_CHANGE} are not emitted. An index past the radios
	 * added so far is kept and applied when its radio is added ({@code selectedIndex(1)} before {@code add} works).
	 * @param index the index of the radio, -1 to uncheck them all
	 * @throws IllegalArgumentException for an index under -1
	 */
	public void setSelectedIndex(final int index) {
		if (index < -1) {
			throw new IllegalArgumentException("RadioGroup.setSelectedIndex(" + index
					+ "): give the index of a radio (0 for the first one), or -1 to uncheck them all");
		}
		this.pendingValue = null;
		if (index >= this.radioButtons.size()) {
			this.pendingIndex = index;
			selectIndex(-1, false);
			return;
		}
		this.pendingIndex = -1;
		selectIndex(index, false);
	}

	/**
	 * The value: the value of the radio checked.
	 * @return it, null when no radio is checked
	 */
	public T getValue() {
		return this.selectedIndex >= 0 && this.selectedIndex < this.values.size() ? this.values.get(this.selectedIndex)
				: null;
	}

	/**
	 * Check the first radio of a value, from the code ({@link #CHANGE} is not emitted). A value whose radio is not added
	 * yet is kept and checked when it arrives ({@code value(HIGH)} before {@code add(HIGH, "High")} works).
	 * @param value the value, null to uncheck them all
	 */
	public void setValue(final T value) {
		if (value == null) {
			setSelectedIndex(-1);
			return;
		}
		final int index = this.values.indexOf(value);
		if (index >= 0) {
			setSelectedIndex(index);
			return;
		}
		this.pendingIndex = -1;
		this.pendingValue = value;
		selectIndex(-1, false);
	}

	/**
	 * @return true while the group shows that its choice is not valid ({@link #setInvalid(boolean)})
	 */
	public boolean isInvalid() {
		return this.invalid;
	}

	/**
	 * Show that the choice is not valid (nothing chosen where a choice is needed): the ring of each radio takes the
	 * danger color of the theme (the {@code invalid} state of the {@code RadioMark} style), also for a radio added
	 * later. The application decides when ({@code Form.error}).
	 * @param invalid true for the invalid state
	 */
	public void setInvalid(final boolean invalid) {
		this.invalid = invalid;
		for (final RadioButton radio : this.radioButtons) {
			radio.setInvalid(invalid);
		}
	}

	/**
	 * Fluent {@link #setInvalid(boolean)}.
	 * @param invalid true for the invalid state
	 * @return this group
	 */
	public RadioGroup<T> invalid(final boolean invalid) {
		setInvalid(invalid);
		return this;
	}

	/**
	 * Get the radio checked (the widget; {@link #getValue()} is its value).
	 * @return the radio checked, null for none
	 */
	public RadioButton getSelectedRadio() {
		if (this.selectedIndex >= 0 && this.selectedIndex < this.radioButtons.size()) {
			return this.radioButtons.get(this.selectedIndex);
		}
		return null;
	}

	/**
	 * The group is one tab stop: the radio that has the focus, else the one checked, else the first one Tab can
	 * reach. The other stops in it (a field in the content of a radio) stay stops.
	 */
	@Override
	protected void collectTabStops(final List<Widget> out) {
		final List<Widget> inside = new ArrayList<>();
		super.collectTabStops(inside);
		final List<Widget> indicators = new ArrayList<>();
		for (final RadioButton radio : this.radioButtons) {
			indicators.add(radio.getIndicator());
		}
		Widget chosen = getWidgetManager().focusGet();
		if (!indicators.contains(chosen) || !inside.contains(chosen)) {
			chosen = null;
			for (final RadioButton radio : this.radioButtons) {
				if (radio.isChecked() && inside.contains(radio.getIndicator())) {
					chosen = radio.getIndicator();
					break;
				}
			}
		}
		for (final Widget stop : inside) {
			if (chosen == null && indicators.contains(stop)) {
				chosen = stop;
			}
			if (stop == chosen || !indicators.contains(stop)) {
				out.add(stop);
			}
		}
	}

	/**
	 * The arrows, while a radio of the group has the focus: Up or Left check the previous radio and give it the focus,
	 * Down or Right the next one, around the group, past the ones hidden or disabled. A held arrow repeats.
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return super.onEventEntry(event);
		}
		final int step = switch (event.type()) {
			case UP, LEFT -> -1;
			case DOWN, RIGHT -> 1;
			default -> 0;
		};
		final KeySpecial special = event.specialKey();
		if (step == 0 || special != null && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return super.onEventEntry(event);
		}
		final Widget focused = getWidgetManager().focusGet();
		int index = -1;
		for (int iii = 0; iii < this.radioButtons.size(); iii++) {
			if (this.radioButtons.get(iii).getIndicator() == focused) {
				index = iii;
			}
		}
		if (index < 0) {
			return super.onEventEntry(event);
		}
		final int size = this.radioButtons.size();
		for (int iii = 1; iii < size; iii++) {
			final int next = Math.floorMod(index + step * iii, size);
			final RadioMark indicator = this.radioButtons.get(next).getIndicator();
			if (indicator.isDisabled() || !isShownInGroup(indicator)) {
				continue;
			}
			selectIndex(next, true);
			indicator.requestFocus(FocusCause.KEYBOARD);
			return true;
		}
		return true;
	}

	private boolean isShownInGroup(final Widget widget) {
		for (Widget it = widget; it != null && it != this; it = it.getParentWidget()) {
			if (it.propertyHide) {
				return false;
			}
		}
		return true;
	}

	/**
	 * @return the values of the radios, in the order of the radios ({@link #getRadioButtons()})
	 */
	public List<T> getValues() {
		return Collections.unmodifiableList(new ArrayList<>(this.values));
	}

	/**
	 * Get the list of radio buttons in this group.
	 * @return unmodifiable view of radio buttons
	 */
	public List<RadioButton> getRadioButtons() {
		return List.copyOf(this.radioButtons);
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * A group whose radios are one under the other: {@code RadioGroup.<Quality>vertical()}.
	 * @param <T> the type of the values
	 * @return a new group
	 */
	public static <T> RadioGroup<T> vertical() {
		return new RadioGroup<>(DisplayMode.VERTICAL);
	}

	/**
	 * A group whose radios are side by side: {@code RadioGroup.<String>horizontal()}.
	 * @param <T> the type of the values
	 * @return a new group
	 */
	public static <T> RadioGroup<T> horizontal() {
		return new RadioGroup<>(DisplayMode.HORIZONTAL);
	}

	/**
	 * Fluent method to check a radio by its index ({@link #setSelectedIndex}).
	 * @param index the index, -1 for none
	 * @return this group for chaining
	 */
	public RadioGroup<T> selectedIndex(final int index) {
		setSelectedIndex(index);
		return this;
	}

	/**
	 * Fluent method to check the radio of a value ({@link #setValue}).
	 * @param value the value, null for none
	 * @return this group for chaining
	 */
	public RadioGroup<T> value(final T value) {
		setValue(value);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called for each choice the user makes, with the value of the radio. It lives
	 * as long as the widget, with nothing to keep; {@code subscribe(CHANGE, listener)} returns a subscription that
	 * removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	@SuppressWarnings("unchecked")
	public RadioGroup<T> onChange(final Consumer<? super T> listener) {
		subscribe(CHANGE, listener == null ? null : (final Object value) -> listener.accept((T) value));
		return this;
	}

	/**
	 * Add a listener of {@link #INDEX_CHANGE}, called for each choice the user makes, with the index of the radio. It
	 * lives as long as the widget, with nothing to keep; {@code subscribe(INDEX_CHANGE, listener)} returns a
	 * subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public RadioGroup<T> onIndexChange(final IntConsumer listener) {
		subscribe(INDEX_CHANGE, listener == null ? null : (final Integer index) -> listener.accept(index));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public RadioGroup<T> onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public RadioGroup<T> onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public RadioGroup<T> id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public RadioGroup<T> tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public RadioGroup<T> tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public RadioGroup<T> shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public RadioGroup<T> visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public RadioGroup<T> grow() {
		super.grow();
		return this;
	}

	@Override
	public RadioGroup<T> grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public RadioGroup<T> stretch() {
		super.stretch();
		return this;
	}

	@Override
	public RadioGroup<T> stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public RadioGroup<T> align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public RadioGroup<T> minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public RadioGroup<T> minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public RadioGroup<T> minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public RadioGroup<T> maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public RadioGroup<T> maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public RadioGroup<T> maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public RadioGroup<T> width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public RadioGroup<T> height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public RadioGroup<T> widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public RadioGroup<T> heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public RadioGroup<T> clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public RadioGroup<T> clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public RadioGroup<T> focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public RadioGroup<T> tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public RadioGroup<T> style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public RadioGroup<T> disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public RadioGroup<T> cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
