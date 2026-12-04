/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.TextBase;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.widget.meta.SelectListModel;
import org.atriasoft.ewol.widget.meta.SelectPopup;
import org.atriasoft.ewol.widget.meta.TypeAhead;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Select widget (ComboBox/Dropdown) that displays the selected item
 * and opens a popup list for selection.
 *
 * <p>Example usage:</p>
 * <pre>{@code
 * Select select = Select.create()
 *     .items("Option 1", "Option 2", "Option 3")
 *     .selectedIndex(0)
 *     .onChange((final String value) -> System.out.println("Selected: " + value));
 * }</pre>
 *
 * <p>Events (the user chose another item, from the list or the keyboard; the setters never emit): {@link #CHANGE}
 * ({@link #onChange}, the item) and {@link #INDEX_CHANGE} ({@link #onIndexChange}, its index); {@code onChange((index, item) -> ...)}
 * gets both at once.</p>
 *
 * <p>The selection is kept whatever the order of the calls: an index ({@code selectedIndex(1)}) or a value
 * ({@code selectedValue("b")}) whose item is not there yet selects nothing (the placeholder shows) until the item
 * arrives, then it is selected.</p>
 */
public class Select extends Box {
	private static final Logger LOGGER = LoggerFactory.getLogger(Select.class);

	/** The user chose another item (never a setter): the item. */
	public static final WidgetEvent<String> CHANGE = WidgetEvent.of(Select.class, "CHANGE");
	/** The user chose another item (never a setter): its index, emitted after {@link #CHANGE}. */
	public static final WidgetEvent<Integer> INDEX_CHANGE = WidgetEvent.of(Select.class, "INDEX_CHANGE");

	// Items list
	protected final List<String> items = new ArrayList<>();

	/** The selected index (-1 = none); past the items, it selects nothing until its item exists. */
	protected int propertySelectedIndex = -1;
	/** A value asked for before its item existed, null for none: selected (and forgotten) when its item arrives. */
	private String wantedValue = null;

	// Placeholder text when no selection
	protected String propertyPlaceholder = "";

	// The letters typed on the closed select
	private final TypeAhead typeAhead = new TypeAhead();

	// Popup open state
	protected boolean popupOpen = false;
	// The open list, to close it with the select
	private SelectPopup openPopup = null;
	private boolean destroying = false;

	// UI components
	protected Label displayLabel;
	protected Icon arrowIcon;
	protected LinearLayout contentSizer;

	/**
	 * Default constructor.
	 */
	public Select() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		setMouseLimit(1);
		// Frame and colors come from the theme ("Select" style).
		// The content (the label is 22 high): with the padding of the theme, as high as a button.
		setLeastInside(100, 22);

		// Create horizontal layout
		this.contentSizer = Row.create();

		// Display label for selected item
		this.displayLabel = new Label();
		// the label takes the width, the arrow stays at the right end
		this.displayLabel.setGrow(1.0f);
		this.displayLabel.setAlign(Alignment.LEFT);
		this.contentSizer.subWidgetAdd(this.displayLabel);

		// Arrow icon (chevron down when closed, chevron up when open)
		this.arrowIcon = Icon.create("chevron-down")
				.iconSize(16)
				.minSize(16, 16);
		this.arrowIcon.setStyleName("Select.arrow");
		this.arrowIcon.setAlign(Alignment.CENTER);
		this.contentSizer.subWidgetAdd(this.arrowIcon);

		setSubWidget(this.contentSizer);
		updateDisplayLabel();
	}

	/**
	 * Updates the arrow icon based on popup state.
	 */
	protected void updateArrowIcon() {
		if (this.arrowIcon == null) {
			return;
		}
		if (this.popupOpen) {
			this.arrowIcon.icon("chevron-up");
		} else {
			this.arrowIcon.icon("chevron-down");
		}
	}

	/**
	 * Updates the display label with the current selection.
	 */
	protected void updateDisplayLabel() {
		if (this.displayLabel == null) {
			return;
		}
		final int selected = getSelectedIndex();
		if (selected >= 0) {
			this.displayLabel.setText(this.items.get(selected));
		} else if (!this.propertyPlaceholder.isEmpty()) {
			this.displayLabel.setMarkup("<i>" + TextBase.escapeMarkup(this.propertyPlaceholder) + "</i>");
		} else {
			this.displayLabel.setText("");
		}
	}

	// ========================================================================
	// Items management
	// ========================================================================

	/**
	 * Get the list of items.
	 * @return copy of items list
	 */
	public List<String> getItems() {
		return new ArrayList<>(this.items);
	}

	/**
	 * Set the list of items. The selected index is kept: past the new items it selects nothing until its item
	 * exists; a value asked for before its item ({@link #setSelectedValue}) is selected when it is in the list.
	 * @param items the items to set (null: none)
	 */
	public void setItems(final List<String> items) {
		this.items.clear();
		if (items != null) {
			for (final String item : items) {
				if (item != null) {
					this.items.add(item);
				}
			}
		}
		itemsChanged();
	}

	/**
	 * Add an item to the list.
	 * @param item the item to add (null is ignored)
	 */
	public void addItem(final String item) {
		if (item != null) {
			this.items.add(item);
			itemsChanged();
		}
	}

	/** Select the value asked for before its item, if it is there now, and show the selection. */
	private void itemsChanged() {
		if (this.wantedValue != null) {
			final int index = this.items.indexOf(this.wantedValue);
			if (index >= 0) {
				this.propertySelectedIndex = index;
				this.wantedValue = null;
			}
		}
		updateDisplayLabel();
		markToRedraw();
	}

	/**
	 * Remove an item from the list. The selection follows its item: removing an item above it moves the index up,
	 * removing the selected item selects nothing. An index past the items (waiting for its item) stays as it is.
	 * @param index the index to remove
	 * @throws IndexOutOfBoundsException when there is no such item
	 */
	public void removeItem(final int index) {
		if (index < 0 || index >= this.items.size()) {
			throw new IndexOutOfBoundsException("Select.removeItem(" + index + "): there are " + this.items.size()
					+ " items (indexes 0 to " + (this.items.size() - 1) + ")");
		}
		// an index that waits for its item (past the items) waits for that index still
		final boolean waiting = this.propertySelectedIndex >= this.items.size();
		this.items.remove(index);
		if (this.wantedValue == null && !waiting) {
			if (index < this.propertySelectedIndex) {
				this.propertySelectedIndex--;
			} else if (index == this.propertySelectedIndex) {
				this.propertySelectedIndex = -1;
			}
		}
		updateDisplayLabel();
		markToRedraw();
	}

	/**
	 * Clear all items, and the selection.
	 */
	public void clearItems() {
		this.items.clear();
		this.propertySelectedIndex = -1;
		this.wantedValue = null;
		updateDisplayLabel();
		markToRedraw();
	}

	/**
	 * Get the number of items.
	 * @return the item count
	 */
	public int getItemCount() {
		return this.items.size();
	}

	// ========================================================================
	// Property accessors
	// ========================================================================

	/**
	 * @return the index of the selected item, -1 when none is (or when the index asked for has no item yet)
	 */
	@JsonProperty("selected-index")
	@JacksonXmlProperty(isAttribute = true, localName = "selected-index")
	public int getSelectedIndex() {
		if (this.wantedValue != null || this.propertySelectedIndex >= this.items.size()) {
			return -1;
		}
		return this.propertySelectedIndex;
	}

	/**
	 * Select an item, from the code ({@link #CHANGE} is not emitted). An index past the items (set before them:
	 * {@code selectedIndex(1).items("x", "y")}) is kept and selected when its item arrives; until then nothing is
	 * selected.
	 * @param index the index of the item, -1 for none
	 * @throws IllegalArgumentException for an index below -1
	 */
	public void setSelectedIndex(final int index) {
		if (index < -1) {
			throw new IllegalArgumentException("Select.setSelectedIndex(" + index
					+ "): give the index of an item (0 for the first one), or -1 to select none");
		}
		this.wantedValue = null;
		if (this.propertySelectedIndex == index) {
			return;
		}
		this.propertySelectedIndex = index;
		updateDisplayLabel();
		markToRedraw();
	}

	/**
	 * Get the currently selected value.
	 * @return the selected value, or null if no selection
	 */
	public String getSelectedValue() {
		final int selected = getSelectedIndex();
		return selected >= 0 ? this.items.get(selected) : null;
	}

	/**
	 * Select the first item equal to a value, from the code ({@link #CHANGE} is not emitted). A value that is not
	 * in the items yet (set before them: {@code selectedValue("b").items("a", "b")}) is kept and selected when its
	 * item arrives; until then nothing is selected.
	 * @param value the value to select, null to select none
	 */
	public void setSelectedValue(final String value) {
		if (value == null) {
			setSelectedIndex(-1);
			return;
		}
		final int index = this.items.indexOf(value);
		if (index >= 0) {
			setSelectedIndex(index);
			return;
		}
		this.wantedValue = value;
		this.propertySelectedIndex = -1;
		updateDisplayLabel();
		markToRedraw();
	}

	@JsonProperty("placeholder")
	@JacksonXmlProperty(isAttribute = true, localName = "placeholder")
	public String getPlaceholder() {
		return this.propertyPlaceholder;
	}

	public void setPlaceholder(final String placeholder) {
		if (Objects.equals(this.propertyPlaceholder, placeholder)) {
			return;
		}
		this.propertyPlaceholder = placeholder != null ? placeholder : "";
		updateDisplayLabel();
		markToRedraw();
	}

	// ========================================================================
	// Event handling
	// ========================================================================

	@Override
	public Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		final Vector2f relPos = relativePosition(pos);
		if (isInside(relPos)) {
			return this;
		}
		return null;
	}

	@Override
	public boolean onEventInput(final EventInput event) {
		final Vector2f relPos = relativePosition(event.pos());
		final boolean over = isInside(relPos);

		if (event.status() == KeyStatus.leave) {
			markToRedraw();
			return true;
		}

		if (event.inputId() != 1) {
			return over;
		}

		if (KeyStatus.pressSingle == event.status() && over) {
			LOGGER.debug("Select clicked - opening popup");
			keepFocus();
			openSelectPopup();
			return true;
		}

		return over;
	}

	/**
	 * Keyboard on the closed select (while the popup is open, it has the focus): Space,
	 * Alt+Up or Alt+Down open the list; Up, Down, Home and End change the value at once (and emit
	 * {@link #CHANGE}); letters jump to the next item that starts with them.
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down || this.items.isEmpty()) {
			return super.onEventEntry(event);
		}
		final KeySpecial special = event.specialKey();
		final boolean ctrl = special != null && special.getCtrl();
		final boolean alt = special != null && special.getAlt();
		final int count = this.items.size();
		final int current = getSelectedIndex();
		switch (event.type()) {
			case UP:
			case DOWN:
				if (alt) {
					openSelectPopup();
				} else if (event.type() == KeyKeyboard.DOWN) {
					changeSelection(current < 0 ? 0 : current + 1);
				} else {
					changeSelection(current < 0 ? count - 1 : current - 1);
				}
				return true;
			case START:
				changeSelection(0);
				return true;
			case END:
				changeSelection(count - 1);
				return true;
			case CHARACTER:
				break;
			default:
				return super.onEventEntry(event);
		}
		final Character typed = event.getChar();
		if (typed == null || ctrl || alt) {
			return super.onEventEntry(event);
		}
		final char value = typed;
		// Enter is not ours (a dialog's default button takes it), as in GTK and Window
		if (value == ' ') {
			openSelectPopup();
			return true;
		}
		if (Character.isISOControl(value) || !Character.isDefined(value)) {
			return super.onEventEntry(event);
		}
		final TypeAhead.Query query = this.typeAhead.type(value, System.nanoTime());
		final int found = SelectListModel.find(this.items, query.prefix(), query.next() ? current + 1 : Math.max(0, current));
		if (found >= 0) {
			changeSelection(found);
		}
		return true;
	}

	/**
	 * The user changes the value without opening the list: the new row is kept inside the items
	 * (the first and the last are the ends, no wrap), and the events say so when it differs.
	 */
	private void changeSelection(final int index) {
		selectByUser(Math.max(0, Math.min(index, this.items.size() - 1)));
	}

	/** The user chose an item: select it and emit the events when it differs. */
	private void selectByUser(final int index) {
		if (index < 0 || index >= this.items.size() || index == getSelectedIndex()) {
			return;
		}
		setSelectedIndex(index);
		emit(CHANGE, this.items.get(index));
		emit(INDEX_CHANGE, index);
	}

	/**
	 * The window this select is in: the one at the top of its parents, else the one of the context.
	 */
	private Window findWindows() {
		Widget widget = this;
		while (widget != null && !(widget instanceof Window)) {
			widget = widget.getParentWidget();
		}
		return widget instanceof final Window windows ? windows : getWindows();
	}

	/**
	 * Whether this select is still in a window (a select taken out of its parent is not).
	 */
	private boolean isInTree() {
		Widget widget = this;
		while (widget != null && !(widget instanceof Window)) {
			widget = widget.getParentWidget();
		}
		return widget != null;
	}

	/**
	 * Opens the selection popup.
	 */
	protected void openSelectPopup() {
		final Window windows = findWindows();
		if (windows == null) {
			LOGGER.error("Cannot open popup: no windows found");
			return;
		}

		if (this.items.isEmpty() || this.openPopup != null) {
			LOGGER.debug("No items to display, or already open");
			return;
		}

		// Calculate position for popup (below or above the Select widget)
		// origin is the bottom-left corner of the widget in window coordinates
		final Vector2f selectOrigin = this.origin;
		final Vector2f selectSize = this.size;

		// Create the popup with anchor position
		final SelectPopup popup = SelectPopup.create(this.items, getSelectedIndex())
				.anchorPosition(selectOrigin, selectSize);
		popup.onChoose(this::selectByUser);
		popup.onClose(this::popupClosed);

		// Update state
		this.openPopup = popup;
		this.popupOpen = true;
		updateArrowIcon();

		windows.popUpWidgetPush(popup);
	}

	/**
	 * @return true while the list is open
	 */
	public boolean isPopupOpen() {
		return this.popupOpen;
	}

	/** A select that is destroyed closes its list (which would answer a select that is gone). */
	@Override
	protected void autoDestroy() {
		this.destroying = true;
		final SelectPopup popup = this.openPopup;
		if (popup != null) {
			popup.close();
		}
		super.autoDestroy();
	}

	/**
	 * The list is closing. The keyboard goes back to the select when the focus was on the popup
	 * (or its list) and the select is still in the window: this runs before the popup leaves the
	 * window, which then finds the focus elsewhere and leaves it there (else it goes to the pop-up
	 * below). A select that is gone or taken out of the tree is left alone.
	 */
	private void popupClosed() {
		final SelectPopup popup = this.openPopup;
		this.openPopup = null;
		this.popupOpen = false;
		updateArrowIcon();
		if (popup == null || this.destroying || isDestroyed() || !isInTree()) {
			return;
		}
		final Widget focused = getWidgetManager().focusGet();
		if (focused != null && (focused == popup || focused == popup.getList())) {
			keepFocus();
		}
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new Select.
	 * @return a new Select
	 */
	public static Select create() {
		return new Select();
	}

	/**
	 * Create a new Select with items.
	 * @param items the items
	 * @return a new Select
	 */
	public static Select create(final List<String> items) {
		final Select select = new Select();
		select.setItems(items);
		return select;
	}

	/**
	 * Create a new Select with items.
	 * @param items the items
	 * @return a new Select
	 */
	public static Select create(final String... items) {
		return new Select().items(items);
	}

	/**
	 * Fluent method to set items from a list.
	 * @param items the items
	 * @return this select for chaining
	 */
	public Select items(final List<String> items) {
		setItems(items);
		return this;
	}

	/**
	 * Fluent method to set items from varargs.
	 * @param items the items
	 * @return this select for chaining
	 */
	public Select items(final String... items) {
		setItems(items == null ? null : Arrays.asList(items));
		return this;
	}

	/**
	 * Fluent method to add an item.
	 * @param item the item to add
	 * @return this select for chaining
	 */
	public Select item(final String item) {
		addItem(item);
		return this;
	}

	/**
	 * Fluent method to set selected index.
	 * @param index the index to select
	 * @return this select for chaining
	 */
	public Select selectedIndex(final int index) {
		setSelectedIndex(index);
		return this;
	}

	/**
	 * Fluent method to set selected value.
	 * @param value the value to select
	 * @return this select for chaining
	 */
	public Select selectedValue(final String value) {
		setSelectedValue(value);
		return this;
	}

	/**
	 * Fluent method to set placeholder.
	 * @param placeholder the placeholder text
	 * @return this select for chaining
	 */
	public Select placeholder(final String placeholder) {
		setPlaceholder(placeholder);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called for each item the user chooses, with the item. It lives as long as
	 * the widget, with nothing to keep; {@code subscribe(CHANGE, listener)} returns a subscription that removes it.
	 * @param listener called with the item chosen (not null)
	 * @return this select for chaining
	 */
	public Select onChange(final Consumer<String> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #INDEX_CHANGE}, called for each item the user chooses, with its index. It lives as
	 * long as the widget, with nothing to keep; {@code subscribe(INDEX_CHANGE, listener)} returns a subscription that
	 * removes it.
	 * @param listener called with the index of the item chosen (not null)
	 * @return this select for chaining
	 */
	public Select onIndexChange(final IntConsumer listener) {
		subscribe(INDEX_CHANGE, listener == null ? null : (final Integer index) -> listener.accept(index));
		return this;
	}

	/**
	 * Add a listener of the choice of the user that takes its index and its item together: it is called once for each
	 * item the user chooses (on {@link #INDEX_CHANGE}, with the item the index points at). It lives as long as the
	 * widget, with nothing to keep. {@code onChange(v -> ...)} (the item alone) and {@code onChange((i, v) -> ...)} are
	 * told apart by the number of parameters of the lambda. A reference to an overloaded method
	 * ({@code onChange(list::add)}) fits both and does not compile: write the lambda, {@code v -> list.add(v)}.
	 * {@code subscribe(INDEX_CHANGE, listener)} returns a subscription that removes a listener.
	 * @param listener called with the index and the item chosen (not null)
	 * @return this select for chaining
	 */
	public Select onChange(final BiConsumer<Integer, String> listener) {
		subscribe(INDEX_CHANGE, listener == null ? null : (final Integer index) -> listener
				.accept(index, index >= 0 && index < this.items.size() ? this.items.get(index) : null));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Box
	@Override
	public Select borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public Select borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public Select background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public Select border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Select cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public Select padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Select padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public Select padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public Select margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Select margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public Select margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from SingleContainer
	@Override
	public Select child(final Widget widget) {
		super.child(widget);
		return this;
	}

	// from Widget
	@Override
	public Select onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Select onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Select tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Select tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Select shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Select visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Select grow() {
		super.grow();
		return this;
	}

	@Override
	public Select grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Select stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Select stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Select align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Select minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Select minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Select minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Select maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Select maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Select maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Select width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Select height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Select widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Select heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Select clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Select clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Select focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Select tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Select style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Select disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
