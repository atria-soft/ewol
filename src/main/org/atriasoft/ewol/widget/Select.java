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
import java.util.function.Function;
import java.util.function.IntConsumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.TextBase;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.internal.TranslatedText;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.meta.SelectListModel;
import org.atriasoft.ewol.widget.meta.SelectPopup;
import org.atriasoft.ewol.widget.meta.TypeAhead;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A drop-down list: one item of a list chosen, the others shown in a list that opens below it. The items are any
 * objects ({@code Select<Quality>}, {@code Select<File>}); each shows as its {@link #itemText(Function) text}
 * ({@code String.valueOf(item)} by default).
 *
 * <pre>{@code
 * final Select<Quality> quality = Select.create(Quality.values())
 *         .itemText(Quality::label)
 *         .value(Quality.HIGH)
 *         .onChange(chosen -> settings.setQuality(chosen));
 * }</pre>
 *
 * <p>The value is the item chosen ({@link #getValue()}, null for none: the placeholder shows); {@link #getSelectedIndex()}
 * is its position. Events (the user chose another item, from the list or the keyboard; the setters never emit):
 * {@link #CHANGE} ({@link #onChange(Consumer)}, the item) and {@link #INDEX_CHANGE} ({@link #onIndexChange}, its index);
 * {@code onChange((index, item) -> ...)} gets both at once.</p>
 *
 * <p>The selection is kept whatever the order of the calls: an index ({@code selectedIndex(1)}) or a value
 * ({@code value(b)}) whose item is not there yet selects nothing (the placeholder shows) until the item arrives, then it
 * is selected. An item is never null.</p>
 *
 * @param <T> the type of the items
 */
public class Select<T> extends AbstractBox {
	private static final Logger LOGGER = LoggerFactory.getLogger(Select.class);

	/** The user chose another item (never a setter): the item (a {@code T}: {@link #onChange(Consumer)} gives it typed). */
	public static final WidgetEvent<Object> CHANGE = WidgetEvent.of(Select.class, "CHANGE");
	/** The user chose another item (never a setter): its index, emitted after {@link #CHANGE}. */
	public static final WidgetEvent<Integer> INDEX_CHANGE = WidgetEvent.of(Select.class, "INDEX_CHANGE");

	// Items list
	private final List<T> items = new ArrayList<>();
	/** The text of an item. */
	private Function<? super T, String> itemText = String::valueOf;

	/** The selected index (-1 = none); past the items, it selects nothing until its item exists. */
	private int propertySelectedIndex = -1;
	/** A value asked for before its item existed, null for none: selected (and forgotten) when its item arrives. */
	private T wantedValue = null;
	/** The first drawing checked (in debug) that what was asked for is among the items. */
	private boolean waitingChecked = false;

	// Placeholder text when no selection
	private String propertyPlaceholder = "";

	// The letters typed on the closed select
	private final TypeAhead typeAhead = new TypeAhead();

	// Popup open state
	private boolean popupOpen = false;
	private Runnable popupClosedHook = null;
	private IntConsumer popupTabHook = null;
	/** The value is no valid one: the frame takes the danger color of the theme ({@code invalid} state). */
	private boolean invalid = false;
	// The open list, to close it with the select
	private SelectPopup openPopup = null;
	/** The listeners of a choice of the user run: an item change they make does not close the list (it closes next). */
	private boolean choosing = false;
	private boolean destroying = false;

	// UI components: the row holds the widget that shows the selection (the label unless setDisplay() changed it) and the arrow
	private final Label displayLabel;
	private Widget display;
	private final Icon arrowIcon;
	private final LinearLayout contentSizer;

	/**
	 * Default constructor.
	 */
	public Select() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		setMaxClickCount(1);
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
		this.contentSizer.add(this.displayLabel);
		this.display = this.displayLabel;

		// Arrow icon (chevron down when closed, chevron up when open)
		this.arrowIcon = Icon.create("chevron-down")
				.iconSize(16)
				.minSize(16, 16);
		this.arrowIcon.setStyleName("Select.arrow");
		this.arrowIcon.setAlign(Alignment.CENTER);
		this.contentSizer.add(this.arrowIcon);

		setPart(this.contentSizer);
		updateDisplay();
	}

	/**
	 * In debug, at the first drawing, a value or an index asked for that still has no item is logged (once): a typo in
	 * {@code value(x)} otherwise shows the placeholder without a word.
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
		if (this.wantedValue != null) {
			what = "value(" + this.wantedValue + ")";
		} else if (this.propertySelectedIndex >= this.items.size()) {
			what = "selectedIndex(" + this.propertySelectedIndex + ")";
		} else {
			return;
		}
		LOGGER.warn("Select.{} waits for an item, and none matches at the first drawing ({} items: {}): nothing is "
				+ "selected, the placeholder shows. Created at {}", what, this.items.size(), texts(), getSourceLocation());
	}

	/**
	 * Updates the arrow icon based on popup state.
	 */
	private void updateArrowIcon() {
		if (this.popupOpen) {
			this.arrowIcon.icon("chevron-up");
		} else {
			this.arrowIcon.icon("chevron-down");
		}
	}

	/**
	 * Widget author: shows the selection in another widget than the label of the select (one that shortens a long
	 * text, an icon and a text...), in the place of the label; {@link #updateDisplay()} then keeps it up to date.
	 * @param display the widget that shows the selection
	 * @throws IllegalArgumentException when display is null
	 */
	protected void setDisplay(final Widget display) {
		if (display == null) {
			throw new IllegalArgumentException("Select.setDisplay(null): give the widget that shows the selection");
		}
		if (display == this.display) {
			return;
		}
		this.contentSizer.replace(this.display, display);
		this.display = display;
		updateDisplay();
	}

	/**
	 * Widget author: shows the current selection; called when the selection, the items, the text of the items or the
	 * placeholder change. The select's own label shows the text of the item, or the placeholder in italics. A
	 * subclass that gave its widget with {@link #setDisplay(Widget)} overrides it (it may run before the subclass's
	 * fields are set: the constructor of the select calls it).
	 */
	protected void updateDisplay() {
		if (this.display != this.displayLabel) {
			return;
		}
		final int selected = getSelectedIndex();
		if (selected >= 0) {
			this.displayLabel.setText(textOf(this.items.get(selected)));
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
	 * The text an item shows (in the select, in its list, for the letters typed).
	 * @param item the item
	 * @return its text
	 * @throws IllegalStateException when the {@link #itemText(Function)} function gives null
	 */
	protected String textOf(final T item) {
		final String text = this.itemText.apply(item);
		if (text == null) {
			throw new IllegalStateException("Select.itemText gave null for the item " + item
					+ ": return \"\" for an item without text");
		}
		return text;
	}

	/** @return the texts of the items, in their order */
	private List<String> texts() {
		final List<String> out = new ArrayList<>(this.items.size());
		for (final T item : this.items) {
			out.add(TranslatedText.of(textOf(item)));
		}
		return out;
	}

	private static void checkItem(final Object item, final String call) {
		if (item == null) {
			throw new IllegalArgumentException("Select." + call + ": an item is never null (null is the value of no "
					+ "selection: setValue(null))");
		}
	}

	/**
	 * Get the list of items.
	 * @return a copy of the items (changing it changes nothing: use {@link #setItems}, {@link #add}, {@link #remove})
	 */
	public List<T> getItems() {
		return new ArrayList<>(this.items);
	}

	/**
	 * Set the list of items. The selection keeps its item, not its index: the value stays selected at its own index
	 * when that item is still equal there, else at its first place in the new list, and nothing is selected when it is not
	 * there. An index asked for by the code
	 * before its items ({@code selectedIndex(1).items(...)}) or a value asked for before its item
	 * ({@link #setValue}) waits for them. A list that is open closes (cancelled): it answers with a rank of the old items.
	 * No event: a setter never emits.
	 * @param items the items to set (an empty list for none)
	 * @throws IllegalArgumentException for a null list or a null item
	 */
	public void setItems(final List<? extends T> items) {
		if (items == null) {
			throw new IllegalArgumentException("Select.setItems(null): give an empty list for no item");
		}
		for (final T item : items) {
			checkItem(item, "setItems");
		}
		// the selection follows its item; an index that still waits for its items (past the old ones) is kept
		final T chosen = getValue();
		final int previousIndex = this.propertySelectedIndex;
		final boolean waiting = this.wantedValue == null && this.propertySelectedIndex >= this.items.size();
		this.items.clear();
		this.items.addAll(items);
		if (this.wantedValue == null && !waiting) {
			// with equal items ([A, B, A]) the selection stays on its own index when its item is still there
			if (chosen == null) {
				this.propertySelectedIndex = -1;
			} else if (previousIndex >= 0 && previousIndex < this.items.size()
					&& chosen.equals(this.items.get(previousIndex))) {
				this.propertySelectedIndex = previousIndex;
			} else {
				this.propertySelectedIndex = this.items.indexOf(chosen);
			}
		}
		itemsChanged();
	}

	/**
	 * The text each item shows ({@code String.valueOf(item)} by default): {@code itemText(Quality::label)}.
	 * @param itemText the text of an item (not null; it gives "" for an item without text, never null)
	 * @throws IllegalArgumentException for a null function
	 */
	public void setItemText(final Function<? super T, String> itemText) {
		if (itemText == null) {
			throw new IllegalArgumentException("Select.setItemText(null): give the text of an item, item -> ..."
					+ " (String::valueOf is the default)");
		}
		this.itemText = itemText;
		itemsChanged();
	}

	/**
	 * @return the function that gives the text of an item
	 */
	public Function<? super T, String> getItemText() {
		return this.itemText;
	}

	/**
	 * The items changed (a new list, an item added or removed, another text). The list that is open is a copy that
	 * answers with an index: it would give the rank clicked in the old items to the new ones, so it closes
	 * ({@link CloseResult#CANCELLED}, as Escape), unless the change comes from the listener of its own choice (which
	 * closes it next). Then select the value asked for before its item, if it is there now, and show the selection.
	 */
	private void itemsChanged() {
		final SelectPopup open = this.openPopup;
		if (open != null && !this.choosing) {
			open.close();
		}
		if (this.wantedValue != null) {
			final int index = this.items.indexOf(this.wantedValue);
			if (index >= 0) {
				this.propertySelectedIndex = index;
				this.wantedValue = null;
			}
		}
		updateDisplay();
		requestRedraw();
	}

	/**
	 * Remove the first item equal to one. The selection follows its item (see {@link #removeAt(int)}).
	 * @param item the item to remove (null: nothing, so {@code remove(getValue())} with nothing chosen is safe)
	 * @return true when it was there
	 */
	public boolean remove(final T item) {
		final int index = item == null ? -1 : this.items.indexOf(item);
		if (index < 0) {
			return false;
		}
		removeAt(index);
		return true;
	}

	/**
	 * Remove an item from the list. The selection follows its item: removing an item above it moves the index up,
	 * removing the selected item selects nothing. An index past the items (waiting for its item) stays as it is.
	 * @param index the index to remove
	 * @throws IndexOutOfBoundsException when there is no such item
	 */
	public void removeAt(final int index) {
		if (index < 0 || index >= this.items.size()) {
			throw new IndexOutOfBoundsException("Select.removeAt(" + index + "): there are " + this.items.size()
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
		updateDisplay();
		requestRedraw();
	}

	/**
	 * Remove all the items, and the selection.
	 */
	public void clear() {
		this.items.clear();
		this.propertySelectedIndex = -1;
		this.wantedValue = null;
		updateDisplay();
		requestRedraw();
	}

	/**
	 * Get the number of items.
	 * @return the item count
	 */
	public int getItemCount() {
		return this.items.size();
	}

	/**
	 * @param index the index of an item
	 * @return the item
	 * @throws IndexOutOfBoundsException when there is no such item
	 */
	public T getItem(final int index) {
		return this.items.get(index);
	}

	// ========================================================================
	// Property accessors
	// ========================================================================

	/**
	 * @return the index of the selected item, -1 when none is (or when the index asked for has no item yet)
	 */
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
		updateDisplay();
		requestRedraw();
	}

	/**
	 * The value: the item chosen.
	 * @return the selected item, null when none is
	 */
	public T getValue() {
		final int selected = getSelectedIndex();
		return selected >= 0 ? this.items.get(selected) : null;
	}

	/**
	 * Choose the first item equal to a value, from the code ({@link #CHANGE} is not emitted). A value that is not in
	 * the items yet (set before them: {@code value("b").items("a", "b")}) is kept and selected when its item arrives;
	 * until then nothing is selected.
	 * @param value the value to select, null to select none
	 */
	public void setValue(final T value) {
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
		updateDisplay();
		requestRedraw();
	}

	public String getPlaceholder() {
		return this.propertyPlaceholder;
	}

	public void setPlaceholder(final String placeholder) {
		if (Objects.equals(this.propertyPlaceholder, placeholder)) {
			return;
		}
		this.propertyPlaceholder = placeholder != null ? placeholder : "";
		updateDisplay();
		requestRedraw();
	}

	// ========================================================================
	// Event handling
	// ========================================================================

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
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
	protected boolean onEventInput(final EventInput event) {
		final Vector2f relPos = relativePosition(event.pos());
		final boolean over = isInside(relPos);

		if (event.status() == KeyStatus.leave) {
			requestRedraw();
			return true;
		}

		if (event.inputId() != 1) {
			return over;
		}

		if (KeyStatus.pressSingle == event.status() && over) {
			LOGGER.debug("Select clicked - opening popup");
			requestFocus(FocusCause.POINTER);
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
		final int found = SelectListModel.find(texts(), query.prefix(), query.next() ? current + 1 : Math.max(0, current));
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
		this.choosing = true;
		try {
			emit(CHANGE, (Object) this.items.get(index));
			emit(INDEX_CHANGE, index);
		} finally {
			this.choosing = false;
		}
	}

	/**
	 * The window this select is in: the one at the top of its parents, else the one of the context.
	 */
	private Window findWindows() {
		Widget widget = this;
		while (widget != null && !(widget instanceof Window)) {
			widget = widget.getParentWidget();
		}
		return widget instanceof final Window windows ? windows : getWindow();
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
		final SelectPopup popup = SelectPopup.create(texts(), getSelectedIndex())
				.anchorPosition(selectOrigin, selectSize);
		popup.onChoose(this::selectByUser);
		popup.onClose((final CloseResult result) -> popupClosed());
		if (this.popupTabHook != null) {
			popup.onTab(this.popupTabHook);
		}

		// Update state
		this.openPopup = popup;
		this.popupOpen = true;
		updateArrowIcon();

		popup.show(windows);
	}

	/**
	 * @return true while the list is open
	 */
	public boolean isPopupOpen() {
		return this.popupOpen;
	}

	/**
	 * A select that is destroyed closes its list (which would answer a select that is gone), once it is gone: the
	 * window does not give the focus back to it.
	 */
	@Override
	protected void onDispose() {
		this.destroying = true;
		final SelectPopup popup = this.openPopup;
		super.onDispose();
		if (popup != null) {
			popup.close();
		}
	}

	/**
	 * The list closed. The window gave the keyboard back to the widget that had it when the list opened (the select,
	 * when it is still shown and enabled); the arrow turns back.
	 */
	private void popupClosed() {
		this.openPopup = null;
		this.popupOpen = false;
		if (this.destroying || isDisposed()) {
			return;
		}
		updateArrowIcon();
		if (this.popupClosedHook != null) {
			this.popupClosedHook.run();
		}
	}

	/** A {@link Table} that ends its edit closes the list of its choice (no hook is called: it unset them first). */
	void closePopupFromTable() {
		final SelectPopup popup = this.openPopup;
		this.popupClosedHook = null;
		this.popupTabHook = null;
		if (popup != null) {
			popup.close();
		}
	}

	/**
	 * What a {@link Table} editing a choice does when the list closes (after a choice, or without one).
	 * @param hook the code to run, null for none
	 */
	void setPopupClosedHook(final Runnable hook) {
		this.popupClosedHook = hook;
	}

	/**
	 * What a {@link Table} editing a choice does when Tab or Shift+Tab is pressed in the list (it chooses the
	 * highlighted item and closes first).
	 * @param hook called with 1 or -1, null for none (the list keeps the key)
	 */
	void setPopupTabHook(final IntConsumer hook) {
		this.popupTabHook = hook;
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * @return true while the select shows that its value is not valid ({@link #setInvalid(boolean)})
	 */
	public boolean isInvalid() {
		return this.invalid;
	}

	/**
	 * Show that the value is not valid (or that it is again): the frame takes the danger color of the theme (the
	 * {@code invalid} state of the {@code Select} style). The application decides when ({@code Form.error}).
	 * @param invalid true for the invalid state
	 */
	public void setInvalid(final boolean invalid) {
		if (this.invalid == invalid) {
			return;
		}
		this.invalid = invalid;
		followSound();
		requestRedraw();
	}

	/**
	 * Fluent {@link #setInvalid(boolean)}.
	 * @param invalid true for the invalid state
	 * @return this select
	 */
	public Select<T> invalid(final boolean invalid) {
		setInvalid(invalid);
		return this;
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.invalid) {
			state |= StyleState.INVALID;
		}
		return state;
	}

	/**
	 * A select without items yet: {@code Select.<Quality>create()}.
	 * @param <T> the type of the items
	 * @return a new select
	 */
	public static <T> Select<T> create() {
		return new Select<>();
	}

	/**
	 * A select of these items: {@code Select.create("Low", "High")}, {@code Select.create(Quality.values())}.
	 * @param items the items (none null)
	 * @param <T> the type of the items
	 * @return a new select
	 */
	@SafeVarargs
	public static <T> Select<T> create(final T... items) {
		final Select<T> select = new Select<>();
		select.setItems(items == null ? null : Arrays.asList(items));
		return select;
	}

	/**
	 * A select of the items of a list.
	 * @param items the items (none null)
	 * @param <T> the type of the items
	 * @return a new select
	 */
	public static <T> Select<T> create(final List<? extends T> items) {
		final Select<T> select = new Select<>();
		select.setItems(items);
		return select;
	}

	/**
	 * Fluent method to set items from a list.
	 * @param items the items
	 * @return this select for chaining
	 */
	public Select<T> items(final List<? extends T> items) {
		setItems(items);
		return this;
	}

	/**
	 * Fluent method to set the items.
	 * @param items the items
	 * @return this select for chaining
	 */
	@SuppressWarnings("unchecked")
	public Select<T> items(final T... items) {
		setItems(items == null ? null : Arrays.asList(items));
		return this;
	}

	/**
	 * Add an item at the end of the list.
	 * @param item the item to add (not null)
	 * @return this select for chaining
	 * @throws IllegalArgumentException for a null item
	 */
	public Select<T> add(final T item) {
		checkItem(item, "add(null)");
		this.items.add(item);
		itemsChanged();
		return this;
	}

	/**
	 * Fluent method to set the text of the items ({@link #setItemText(Function)}).
	 * @param itemText the text of an item
	 * @return this select for chaining
	 */
	public Select<T> itemText(final Function<? super T, String> itemText) {
		setItemText(itemText);
		return this;
	}

	/**
	 * Fluent method to set selected index.
	 * @param index the index to select
	 * @return this select for chaining
	 */
	public Select<T> selectedIndex(final int index) {
		setSelectedIndex(index);
		return this;
	}

	/**
	 * Fluent method to choose the value ({@link #setValue}).
	 * @param value the item to select, null for none
	 * @return this select for chaining
	 */
	public Select<T> value(final T value) {
		setValue(value);
		return this;
	}

	/**
	 * Fluent method to set placeholder.
	 * @param placeholder the placeholder text
	 * @return this select for chaining
	 */
	public Select<T> placeholder(final String placeholder) {
		setPlaceholder(placeholder);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called for each item the user chooses, with the item. It lives as long as
	 * the widget, with nothing to keep; {@code subscribe(CHANGE, listener)} returns a subscription that removes it.
	 * @param listener called with the item chosen (not null)
	 * @return this select for chaining
	 */
	@SuppressWarnings("unchecked")
	public Select<T> onChange(final Consumer<? super T> listener) {
		subscribe(CHANGE, listener == null ? null : (final Object item) -> listener.accept((T) item));
		return this;
	}

	/**
	 * Add a listener of {@link #INDEX_CHANGE}, called for each item the user chooses, with its index. It lives as
	 * long as the widget, with nothing to keep; {@code subscribe(INDEX_CHANGE, listener)} returns a subscription that
	 * removes it.
	 * @param listener called with the index of the item chosen (not null)
	 * @return this select for chaining
	 */
	public Select<T> onIndexChange(final IntConsumer listener) {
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
	public Select<T> onChange(final BiConsumer<Integer, ? super T> listener) {
		subscribe(INDEX_CHANGE, listener == null ? null : (final Integer index) -> listener
				.accept(index, index >= 0 && index < this.items.size() ? this.items.get(index) : null));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public Select<T> borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public Select<T> borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public Select<T> background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public Select<T> transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public Select<T> border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Select<T> cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public Select<T> padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Select<T> padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public Select<T> padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public Select<T> margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Select<T> margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public Select<T> margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public Select<T> onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Select<T> onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Select<T> id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Select<T> tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Select<T> tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Select<T> shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Select<T> visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Select<T> grow() {
		super.grow();
		return this;
	}

	@Override
	public Select<T> grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Select<T> stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Select<T> stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Select<T> align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Select<T> minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Select<T> minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Select<T> minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Select<T> maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Select<T> maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Select<T> maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Select<T> width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Select<T> height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Select<T> widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Select<T> heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Select<T> clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Select<T> clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Select<T> focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Select<T> tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Select<T> style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Select<T> disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Select<T> cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
