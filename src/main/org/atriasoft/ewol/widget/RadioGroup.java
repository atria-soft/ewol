package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * RadioGroup manages a group of {@link RadioButton} widgets with exclusive selection.
 * When one radio button is selected, all others are automatically deselected.
 *
 * <p>Extends {@link LinearLayout} for layout (vertical by default).</p>
 *
 * <p>Example usage:</p>
 * <pre>{@code
 * RadioGroup group = RadioGroup.vertical()
 *     .addRadio("Option A")
 *     .addRadio("Option B")
 *     .addRadio("Option C")
 *     .selectedIndex(0)
 *     .onChange((final String text) -> System.out.println("Selected: " + text));
 * }</pre>
 *
 * <p>Events (the user checked another radio, by the mouse or the arrows; the setters never emit): {@link #CHANGE}
 * ({@link #onChange}, the text of the radio) and {@link #INDEX_CHANGE} ({@link #onIndexChange}, its index).</p>
 *
 * <p>Keyboard: the group is one tab stop (the radio checked, else the first one); the arrows move to the previous
 * or next radio and check it, around the group.</p>
 */
public class RadioGroup extends LinearLayout {

	/**
	 * The user checked another radio of the group (never a setter): its text ({@link RadioButton#getText()}, null for
	 * a radio whose content is not a label: listen to {@link #INDEX_CHANGE} then).
	 */
	public static final WidgetEvent<String> CHANGE = WidgetEvent.of(RadioGroup.class, "CHANGE");
	/** The user checked another radio of the group (never a setter): its index. */
	public static final WidgetEvent<Integer> INDEX_CHANGE = WidgetEvent.of(RadioGroup.class, "INDEX_CHANGE");

	private final List<RadioButton> radioButtons = new ArrayList<>();
	private int selectedIndex = -1;
	/** The index the code asked for before its radio was added (-1: none): applied when it arrives. */
	private int pendingIndex = -1;
	private boolean updating = false;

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
		super(mode);
		// a control: its natural size
		this.propertyStretch = false;
	}

	/**
	 * Add a RadioButton to this group.
	 * The button is connected for exclusive selection management.
	 * @param radioButton the radio button to add
	 * @return this group for chaining
	 */
	public RadioGroup addRadio(final RadioButton radioButton) {
		if (radioButton == null) {
			throw new IllegalArgumentException("RadioGroup.addRadio: the radio button is null");
		}
		final int index = this.radioButtons.size();
		this.radioButtons.add(radioButton);
		subWidgetAdd(radioButton);
		// the user checked it (a radio cannot be unchecked by the user): the others go
		radioButton.onChange((final Boolean value) -> {
			if (!this.updating && Boolean.TRUE.equals(value)) {
				selectIndex(index, true);
			}
		});
		if (this.pendingIndex == index) {
			this.pendingIndex = -1;
			selectIndex(index, false);
		} else if (radioButton.isChecked()) {
			// a radio checked before it joined: the group follows it
			selectIndex(index, false);
		}
		return this;
	}

	/**
	 * Add a radio button with a text label.
	 * @param label the label text
	 * @return this group for chaining
	 */
	public RadioGroup addRadio(final String label) {
		return addRadio(new RadioButton(label));
	}

	/**
	 * Add a radio button with an arbitrary widget content.
	 * @param content the widget content
	 * @return this group for chaining
	 */
	public RadioGroup addRadioWidget(final Widget content) {
		return addRadio(new RadioButton(content));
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
			emit(CHANGE, this.radioButtons.get(index).getText());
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
	 * @return the index of the radio checked, -1 for none (an index asked for before its radio is added gives -1
	 *         until the radio arrives)
	 */
	public int getSelectedIndex() {
		return this.selectedIndex;
	}

	/**
	 * Check a radio from the code: {@link #CHANGE} and {@link #INDEX_CHANGE} are not emitted. An index past the radios
	 * added so far is kept and applied when its radio is added ({@code selectedIndex(1)} before {@code addRadio}
	 * works).
	 * @param index the index of the radio, -1 to uncheck them all
	 * @throws IllegalArgumentException for an index under -1
	 */
	public void setSelectedIndex(final int index) {
		if (index < -1) {
			throw new IllegalArgumentException("RadioGroup.setSelectedIndex(" + index
					+ "): give the index of a radio (0 for the first one), or -1 to uncheck them all");
		}
		if (index >= this.radioButtons.size()) {
			this.pendingIndex = index;
			selectIndex(-1, false);
			return;
		}
		this.pendingIndex = -1;
		selectIndex(index, false);
	}

	/**
	 * Get the currently selected RadioButton (or null if none).
	 * @return the selected radio button
	 */
	public RadioButton getSelected() {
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
			indicator.keepFocusFromKeyboard();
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
	 * Get the list of radio buttons in this group.
	 * @return unmodifiable view of radio buttons
	 */
	public List<RadioButton> getRadioButtons() {
		return List.copyOf(this.radioButtons);
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	public static RadioGroup vertical() {
		return new RadioGroup(DisplayMode.VERTICAL);
	}

	public static RadioGroup horizontal() {
		return new RadioGroup(DisplayMode.HORIZONTAL);
	}

	public RadioGroup selectedIndex(final int index) {
		setSelectedIndex(index);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called for each choice the user makes, with the text of the radio (null for a
	 * radio whose content is not a label). It lives as long as the widget, with nothing to keep;
	 * {@code subscribe(CHANGE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public RadioGroup onChange(final Consumer<String> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #INDEX_CHANGE}, called for each choice the user makes, with the index of the radio. It
	 * lives as long as the widget, with nothing to keep; {@code subscribe(INDEX_CHANGE, listener)} returns a
	 * subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public RadioGroup onIndexChange(final IntConsumer listener) {
		subscribe(INDEX_CHANGE, listener == null ? null : (final Integer index) -> listener.accept(index));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from LinearLayout
	@Override
	public RadioGroup gap(final float gap) {
		super.gap(gap);
		return this;
	}

	@Override
	public RadioGroup padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public RadioGroup add(final Widget widget) {
		super.add(widget);
		return this;
	}

	@Override
	public RadioGroup add(final Widget... widgets) {
		super.add(widgets);
		return this;
	}

	// from Widget
	@Override
	public RadioGroup onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public RadioGroup onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public RadioGroup tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public RadioGroup tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public RadioGroup shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public RadioGroup visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public RadioGroup grow() {
		super.grow();
		return this;
	}

	@Override
	public RadioGroup grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public RadioGroup stretch() {
		super.stretch();
		return this;
	}

	@Override
	public RadioGroup stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public RadioGroup align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public RadioGroup minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public RadioGroup minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public RadioGroup minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public RadioGroup maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public RadioGroup maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public RadioGroup maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public RadioGroup width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public RadioGroup height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public RadioGroup widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public RadioGroup heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public RadioGroup clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public RadioGroup clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public RadioGroup focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public RadioGroup tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public RadioGroup style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public RadioGroup disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
