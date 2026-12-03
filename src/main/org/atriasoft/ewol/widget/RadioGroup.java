package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.esignal.Connection;
import org.atriasoft.esignal.Signal;
import org.atriasoft.ewol.event.EventEntry;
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
 *     .onSelectionChanged(index -> System.out.println("Selected: " + index));
 * }</pre>
 *
 * Signals emitted:
 * - signalSelectionChanged: when the selected index changes (emits the new index)
 *
 * <p>Keyboard: the group is one tab stop (the radio checked, else the first one); the arrows move to the previous
 * or next radio and check it, around the group.</p>
 */
public class RadioGroup extends LinearLayout {

	public Signal<Integer> signalSelectionChanged = new Signal<>();

	private final List<RadioButton> radioButtons = new ArrayList<>();
	private final List<Connection> radioConnections = new ArrayList<>();
	private int selectedIndex = -1;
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
		final int index = this.radioButtons.size();
		this.radioButtons.add(radioButton);
		subWidgetAdd(radioButton);

		final Connection connection = radioButton.signalValue.connect((final Boolean value) -> {
			if (this.updating) {
				return;
			}
			if (Boolean.TRUE.equals(value)) {
				selectIndex(index);
			}
		});
		this.radioConnections.add(connection);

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
	 * Select a radio button by index.
	 * @param index the index to select (-1 to deselect all)
	 */
	private void selectIndex(final int index) {
		if (this.selectedIndex == index) {
			return;
		}
		this.updating = true;
		try {
			// Deselect all others
			for (int i = 0; i < this.radioButtons.size(); i++) {
				if (i != index) {
					this.radioButtons.get(i).setChecked(false);
				}
			}
			// Ensure the selected one is selected
			if (index >= 0 && index < this.radioButtons.size()) {
				this.radioButtons.get(index).setChecked(true);
			}
			this.selectedIndex = index;
		} finally {
			this.updating = false;
		}
		this.signalSelectionChanged.emit(index);
	}

	public int getSelectedIndex() {
		return this.selectedIndex;
	}

	public void setSelectedIndex(final int index) {
		if (index < -1 || index >= this.radioButtons.size()) {
			return;
		}
		selectIndex(index);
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
			selectIndex(next);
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

	public RadioGroup onSelectionChanged(final Consumer<Integer> callback) {
		keepConnection(this.signalSelectionChanged.connect(callback::accept));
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
