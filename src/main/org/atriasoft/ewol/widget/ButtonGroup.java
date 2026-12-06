package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Insets;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * Buttons stuck together: the inner corners are square and a border is shared by two neighbours. Three ways to use
 * them ({@link ButtonGroupMode}): plain actions, a segmented single choice, or toggles.
 * <pre>{@code
 * ButtonGroup.single("Day", "Week", "Month").select(1).onChange(index -> showRange(index));
 * ButtonGroup.multiple("Bold", "Italic").onChange(index -> refresh());
 * ButtonGroup.of(Button.create("Cut"), Button.create("Copy"), Button.create("Paste"));
 * }</pre>
 *
 * <p>The buttons are real {@link Button}s (the style, the variant, the content, the tooltip, {@code onClick} of each
 * one work); the group owns their corners and their borders, so what the application set on those is replaced.</p>
 *
 * <p>{@link #CHANGE} ({@link #onChange}) tells the index of the button the user pressed, in every mode: in the
 * choice modes the selection has changed (ask {@link #getSelectedIndex()} or {@link #getSelectedIndices()}); a click
 * on the button already selected of a single choice changes nothing and tells nothing. The setters
 * ({@link #setSelectedIndex(int)}...) never emit.</p>
 *
 * <p>The keyboard: the buttons of an action group or of toggles are separate tab stops (Enter or Space presses the
 * focused one). A single choice is one tab stop, as a {@link RadioGroup}: Tab reaches the selected button (or the
 * first), the arrows move the selection and the focus along the group, around it.</p>
 */
public final class ButtonGroup extends CompoundWidget {
	/** The user pressed a button (never a setter): its index. */
	public static final WidgetEvent<Integer> CHANGE = WidgetEvent.of(ButtonGroup.class, "CHANGE");

	private final LinearLayout row = new LinearLayout(DisplayMode.HORIZONTAL);
	private final List<Button> buttons = new ArrayList<>();
	private ButtonGroupMode mode = ButtonGroupMode.ACTION;

	/** An empty group of plain buttons. */
	public ButtonGroup() {
		this.row.setAlign(Alignment.LEFT);
		setPart(this.row);
		this.propertyStretch = false;
		setFocusable(false);
		setTabStop(false);
	}

	// ========================================================================
	// Content
	// ========================================================================

	/**
	 * A group of plain buttons.
	 * @param buttons the buttons, in order
	 * @return a new ButtonGroup in the mode {@link ButtonGroupMode#ACTION}
	 */
	public static ButtonGroup of(final Button... buttons) {
		return build(ButtonGroupMode.ACTION, buttons);
	}

	/**
	 * A segmented single choice from texts.
	 * @param texts the texts of the buttons (plain, or {@code _T{key}})
	 * @return a new ButtonGroup in the mode {@link ButtonGroupMode#SINGLE}, nothing selected
	 */
	public static ButtonGroup single(final String... texts) {
		return build(ButtonGroupMode.SINGLE, texts(texts));
	}

	/**
	 * A segmented single choice from buttons.
	 * @param buttons the buttons, in order
	 * @return a new ButtonGroup in the mode {@link ButtonGroupMode#SINGLE}, nothing selected
	 */
	public static ButtonGroup single(final Button... buttons) {
		return build(ButtonGroupMode.SINGLE, buttons);
	}

	/**
	 * Toggle buttons from texts.
	 * @param texts the texts of the buttons (plain, or {@code _T{key}})
	 * @return a new ButtonGroup in the mode {@link ButtonGroupMode#MULTIPLE}, nothing selected
	 */
	public static ButtonGroup multiple(final String... texts) {
		return build(ButtonGroupMode.MULTIPLE, texts(texts));
	}

	/**
	 * Toggle buttons.
	 * @param buttons the buttons, in order
	 * @return a new ButtonGroup in the mode {@link ButtonGroupMode#MULTIPLE}, nothing selected
	 */
	public static ButtonGroup multiple(final Button... buttons) {
		return build(ButtonGroupMode.MULTIPLE, buttons);
	}

	private static Button[] texts(final String... texts) {
		final Button[] out = new Button[texts.length];
		for (int iii = 0; iii < texts.length; iii++) {
			out[iii] = Button.create(texts[iii]);
		}
		return out;
	}

	private static ButtonGroup build(final ButtonGroupMode mode, final Button... buttons) {
		final ButtonGroup group = new ButtonGroup();
		group.mode = mode;
		for (final Button button : buttons) {
			group.add(button);
		}
		return group;
	}

	/**
	 * Add a button at the end.
	 * @param button the button (not null)
	 * @return this group
	 * @throws IllegalArgumentException for a null button
	 */
	public ButtonGroup add(final Button button) {
		if (button == null) {
			throw new IllegalArgumentException("ButtonGroup.add(null): give the button to add");
		}
		this.buttons.add(button);
		button.setStretch(true);
		this.row.add(button);
		button.subscribe(Button.CLICK, () -> pressedByUser(button));
		requestLayout();
		return this;
	}

	/**
	 * Add a button with its text at the end.
	 * @param text a plain text or a {@code _T{key}}
	 * @return this group
	 */
	public ButtonGroup add(final String text) {
		return add(Button.create(text));
	}

	/** @return the buttons, in order */
	public List<Button> getButtons() {
		return List.copyOf(this.buttons);
	}

	/**
	 * @param index the index of a button
	 * @return the button
	 * @throws IndexOutOfBoundsException when there is none at this index
	 */
	public Button getButton(final int index) {
		return this.buttons.get(index);
	}

	/** @return the mode of the group */
	public ButtonGroupMode getMode() {
		return this.mode;
	}

	/**
	 * Change what the buttons do. Going to a single choice keeps the first button selected, going to plain buttons
	 * clears the selection. Nothing is emitted.
	 * @param mode the mode (not null)
	 */
	public void setMode(final ButtonGroupMode mode) {
		if (mode == null) {
			throw new IllegalArgumentException("ButtonGroup.setMode(null): give ButtonGroupMode.ACTION, SINGLE or MULTIPLE");
		}
		this.mode = mode;
		boolean kept = false;
		for (final Button button : this.buttons) {
			if (mode == ButtonGroupMode.ACTION || mode == ButtonGroupMode.SINGLE && kept) {
				button.setChecked(false);
			}
			kept |= button.isChecked();
		}
	}

	/**
	 * Fluent {@link #setMode(ButtonGroupMode)}.
	 * @param mode the mode
	 * @return this group
	 */
	public ButtonGroup mode(final ButtonGroupMode mode) {
		setMode(mode);
		return this;
	}

	// ========================================================================
	// Selection
	// ========================================================================

	/** @return the index of the selected button of a single choice, the first selected one of toggles, -1 for none */
	public int getSelectedIndex() {
		for (int iii = 0; iii < this.buttons.size(); iii++) {
			if (this.buttons.get(iii).isChecked()) {
				return iii;
			}
		}
		return -1;
	}

	/** @return the indices of the buttons selected, in order (empty for plain buttons) */
	public List<Integer> getSelectedIndices() {
		final List<Integer> out = new ArrayList<>();
		for (int iii = 0; iii < this.buttons.size(); iii++) {
			if (this.buttons.get(iii).isChecked()) {
				out.add(iii);
			}
		}
		return out;
	}

	/**
	 * Select a button from the code: nothing is emitted. In a single choice the others are unselected; in toggles the
	 * others stay as they are.
	 * @param index the index of the button, -1 to select none of a single choice
	 */
	public void setSelectedIndex(final int index) {
		if (index < -1) {
			throw new IllegalArgumentException("ButtonGroup.setSelectedIndex(" + index + "): an index from 0, or -1 for none");
		}
		if (this.mode == ButtonGroupMode.ACTION) {
			return;
		}
		if (index >= this.buttons.size()) {
			throw new IndexOutOfBoundsException("ButtonGroup.setSelectedIndex(" + index + "): the group has "
					+ this.buttons.size() + " buttons");
		}
		if (this.mode == ButtonGroupMode.SINGLE) {
			for (int iii = 0; iii < this.buttons.size(); iii++) {
				this.buttons.get(iii).setChecked(iii == index);
			}
		} else if (index >= 0) {
			this.buttons.get(index).setChecked(true);
		}
	}

	/**
	 * Select or unselect one button of toggles from the code: nothing is emitted.
	 * @param index the index of the button
	 * @param selected true for selected
	 */
	public void setSelected(final int index, final boolean selected) {
		if (index < 0) {
			throw new IllegalArgumentException("ButtonGroup.setSelected(" + index + "): give the index of a button, from 0");
		}
		if (this.mode == ButtonGroupMode.MULTIPLE) {
			this.buttons.get(index).setChecked(selected);
		} else if (selected) {
			setSelectedIndex(index);
		} else if (this.mode == ButtonGroupMode.SINGLE && this.buttons.get(index).isChecked()) {
			setSelectedIndex(-1);
		}
	}

	/**
	 * Fluent {@link #setSelectedIndex(int)}.
	 * @param index the index of the button
	 * @return this group
	 */
	public ButtonGroup select(final int index) {
		setSelectedIndex(index);
		return this;
	}

	// ========================================================================
	// What the user does
	// ========================================================================

	private void pressedByUser(final Button button) {
		final int index = this.buttons.indexOf(button);
		if (index < 0 || button.isDisabled()) {
			return;
		}
		switch (this.mode) {
			case SINGLE:
				if (button.isChecked()) {
					return;
				}
				for (final Button other : this.buttons) {
					other.setChecked(other == button);
				}
				break;
			case MULTIPLE:
				button.setChecked(!button.isChecked());
				break;
			default:
				break;
		}
		emit(CHANGE, index);
	}

	// ========================================================================
	// Keyboard
	// ========================================================================

	/**
	 * A single choice is one tab stop: the button that has the focus, else the selected one, else the first one Tab
	 * can reach. Plain buttons and toggles stay separate stops.
	 */
	@Override
	protected void collectTabStops(final List<Widget> out) {
		if (this.mode != ButtonGroupMode.SINGLE) {
			super.collectTabStops(out);
			return;
		}
		final List<Widget> inside = new ArrayList<>();
		super.collectTabStops(inside);
		Widget chosen = getWidgetManager().focusGet();
		if (!this.buttons.contains(chosen) || !inside.contains(chosen)) {
			chosen = null;
			for (final Button button : this.buttons) {
				if (button.isChecked() && inside.contains(button)) {
					chosen = button;
					break;
				}
			}
		}
		for (final Widget stop : inside) {
			if (chosen == null && this.buttons.contains(stop)) {
				chosen = stop;
			}
			if (stop == chosen || !this.buttons.contains(stop)) {
				out.add(stop);
			}
		}
	}

	/**
	 * Space presses the focused button (Enter does it by itself); in a single choice the arrows move the selection
	 * and the focus to the previous or next button, around the group.
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return super.onEventEntry(event);
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return super.onEventEntry(event);
		}
		final Widget focused = getWidgetManager().focusGet();
		final int index = this.buttons.indexOf(focused);
		if (index < 0) {
			return super.onEventEntry(event);
		}
		if (event.type() == KeyKeyboard.CHARACTER && event.getChar() != null && event.getChar() == ' ') {
			if (!event.repeat() && !this.buttons.get(index).isDisabled()) {
				this.buttons.get(index).activate();
			}
			return true;
		}
		if (this.mode != ButtonGroupMode.SINGLE) {
			return super.onEventEntry(event);
		}
		final int step = switch (event.type()) {
			case UP, LEFT -> -1;
			case DOWN, RIGHT -> 1;
			default -> 0;
		};
		if (step == 0) {
			return super.onEventEntry(event);
		}
		final int size = this.buttons.size();
		for (int iii = 1; iii < size; iii++) {
			final Button next = this.buttons.get(Math.floorMod(index + step * iii, size));
			if (next.isDisabled() || !next.isVisible()) {
				continue;
			}
			next.requestFocus(FocusCause.KEYBOARD);
			next.activate();
			return true;
		}
		return true;
	}

	// ========================================================================
	// The join
	// ========================================================================

	/** The inner corners go, and the left border of a button that is not the first (its neighbour's right one is shared). */
	private void joinButtons() {
		final List<Button> shown = new ArrayList<>();
		for (final Button button : this.buttons) {
			if (button.isVisible()) {
				shown.add(button);
			}
		}
		for (int iii = 0; iii < shown.size(); iii++) {
			final Button button = shown.get(iii);
			final boolean left = iii > 0;
			final boolean right = iii < shown.size() - 1;
			final Style style = button.getStyle();
			final BorderRadius radius = style.radius("border-radius", StyleState.NORMAL, BorderRadius.ZERO);
			final Insets border = style.insets("border-width", StyleState.NORMAL, Insets.ZERO);
			button.setCornerRadius(new BorderRadius(left ? 0.0f : radius.topLeft(), right ? 0.0f : radius.topRight(),
					right ? 0.0f : radius.bottomRight(), left ? 0.0f : radius.bottomLeft()));
			button.setBorderWidth(new Insets(border.top(), border.right(), border.bottom(), left ? 0.0f : border.left()));
		}
	}

	@Override
	protected void measure() {
		joinButtons();
		super.measure();
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Add a listener of {@link #CHANGE}, called when the user presses a button, with its index.
	 * @param listener the listener (not null)
	 * @return this group
	 */
	public ButtonGroup onChange(final Consumer<Integer> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public ButtonGroup onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public ButtonGroup onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public ButtonGroup id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public ButtonGroup tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public ButtonGroup tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public ButtonGroup shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public ButtonGroup visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public ButtonGroup grow() {
		super.grow();
		return this;
	}

	@Override
	public ButtonGroup grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public ButtonGroup stretch() {
		super.stretch();
		return this;
	}

	@Override
	public ButtonGroup stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public ButtonGroup align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public ButtonGroup minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public ButtonGroup minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public ButtonGroup minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public ButtonGroup maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public ButtonGroup maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public ButtonGroup maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public ButtonGroup width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public ButtonGroup height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public ButtonGroup widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public ButtonGroup heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public ButtonGroup clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public ButtonGroup clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public ButtonGroup focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public ButtonGroup tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public ButtonGroup style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public ButtonGroup disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public ButtonGroup cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
