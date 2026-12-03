/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.esignal.Signal;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.DimensionBorderRadius;
import org.atriasoft.etk.DimensionInsets;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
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
 *     .onSelectionChanged((index, value) -> System.out.println("Selected: " + value));
 * }</pre>
 *
 * Signals emitted:
 * - signalSelectionChanged: when selection changes (emits index)
 */
public class Select extends Box {
	private static final Logger LOGGER = LoggerFactory.getLogger(Select.class);


	public Signal<Integer> signalSelectionChanged = new Signal<>();

	// Items list
	protected final List<String> items = new ArrayList<>();

	// Currently selected index (-1 = no selection)
	protected int propertySelectedIndex = -1;
	/** An index asked for past the items (before they were given), -1 for none: selected when its item exists. */
	private int pendingSelectedIndex = -1;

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
		setExpand(Vector2b.FALSE);
		setFill(Vector2b.FALSE);
		// Frame and colors come from the theme ("Select" style).
		// The content (the label is 22 high): with the padding of the theme, as high as a button.
		setMinSize(new Dimension2f(new Vector2f(100, 22), Distance.PIXEL));

		// Create horizontal layout
		this.contentSizer = Row.create();
		this.contentSizer.setExpand(Vector2b.TRUE);
		this.contentSizer.setFill(Vector2b.TRUE);

		// Display label for selected item
		this.displayLabel = new Label();
		this.displayLabel.setExpand(Vector2b.TRUE_FALSE);
		this.displayLabel.setFill(Vector2b.TRUE);
		this.displayLabel.setGravity(Gravity.LEFT);
		this.contentSizer.subWidgetAdd(this.displayLabel);

		// Arrow icon (chevron down when closed, chevron up when open)
		this.arrowIcon = Icon.create("chevron-down")
				.iconSize(new Dimension2f(new Vector2f(16, 16)))
				.minSize(new Dimension2f(new Vector2f(16, 16)));
		this.arrowIcon.setStyleName("Select.arrow");
		this.arrowIcon.setExpand(Vector2b.FALSE);
		this.arrowIcon.setFill(Vector2b.FALSE);
		this.arrowIcon.setGravity(Gravity.CENTER);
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
		if (this.propertySelectedIndex >= 0 && this.propertySelectedIndex < this.items.size()) {
			this.displayLabel.setText(this.items.get(this.propertySelectedIndex));
		} else if (!this.propertyPlaceholder.isEmpty()) {
			this.displayLabel.setText("<i>" + this.propertyPlaceholder + "</i>");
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
	 * Set the list of items.
	 * @param items the items to set
	 */
	public void setItems(final List<String> items) {
		this.items.clear();
		if (items != null) {
			this.items.addAll(items);
		}
		final boolean pendingApplied = applyPendingSelectedIndex();
		// the index waiting for its item is for the first list given: it fits or it is dropped
		this.pendingSelectedIndex = -1;
		if (!pendingApplied && this.propertySelectedIndex >= this.items.size()) {
			// Reset selection if out of bounds
			this.propertySelectedIndex = this.items.isEmpty() ? -1 : 0;
		}
		updateDisplayLabel();
		markToRedraw();
	}

	/**
	 * Select the index asked for before its item existed ({@code selectedIndex(1)} before {@code items(...)}), once
	 * there is such an item: the selection changes then, and {@link #signalSelectionChanged} says so.
	 * @return true if it was selected
	 */
	private boolean applyPendingSelectedIndex() {
		if (this.pendingSelectedIndex < 0 || this.pendingSelectedIndex >= this.items.size()) {
			return false;
		}
		final int previous = this.propertySelectedIndex;
		this.propertySelectedIndex = this.pendingSelectedIndex;
		this.pendingSelectedIndex = -1;
		if (previous != this.propertySelectedIndex) {
			updateDisplayLabel();
			this.signalSelectionChanged.emit(this.propertySelectedIndex);
		}
		return true;
	}

	/**
	 * Add an item to the list.
	 * @param item the item to add
	 */
	public void addItem(final String item) {
		if (item != null) {
			this.items.add(item);
			applyPendingSelectedIndex();
			updateDisplayLabel();
			markToRedraw();
		}
	}

	/**
	 * Remove an item from the list.
	 * @param index the index to remove
	 */
	public void removeItem(final int index) {
		if (index >= 0 && index < this.items.size()) {
			this.items.remove(index);
			if (this.propertySelectedIndex >= this.items.size()) {
				this.propertySelectedIndex = this.items.isEmpty() ? -1 : this.items.size() - 1;
			}
			updateDisplayLabel();
			markToRedraw();
		}
	}

	/**
	 * Clear all items.
	 */
	public void clearItems() {
		this.items.clear();
		this.propertySelectedIndex = -1;
		this.pendingSelectedIndex = -1;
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

	@JsonProperty("selected-index")
	@JacksonXmlProperty(isAttribute = true, localName = "selected-index")
	public int getSelectedIndex() {
		return this.propertySelectedIndex;
	}

	/**
	 * Select an item. An index past the items (set before them: {@code selectedIndex(1).items("x", "y")}) is kept
	 * and selected when its item arrives; until then the index is clamped to the items there were when it was set
	 * (none for an empty list).
	 * @param index the index of the item, -1 for none
	 */
	public void setSelectedIndex(final int index) {
		this.pendingSelectedIndex = index >= this.items.size() ? index : -1;
		final int newIndex = Math.max(-1, Math.min(index, this.items.size() - 1));
		if (this.propertySelectedIndex == newIndex) {
			return;
		}
		this.propertySelectedIndex = newIndex;
		updateDisplayLabel();
		markToRedraw();
	}

	/**
	 * Get the currently selected value.
	 * @return the selected value, or null if no selection
	 */
	public String getSelectedValue() {
		if (this.propertySelectedIndex >= 0 && this.propertySelectedIndex < this.items.size()) {
			return this.items.get(this.propertySelectedIndex);
		}
		return null;
	}

	/**
	 * Set selection by value.
	 * @param value the value to select
	 */
	public void setSelectedValue(final String value) {
		final int index = this.items.indexOf(value);
		if (index >= 0) {
			setSelectedIndex(index);
		}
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
	 * {@link #signalSelectionChanged}); letters jump to the next item that starts with them.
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
		final int current = this.propertySelectedIndex;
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
	 * (the first and the last are the ends, no wrap), and the signal says so when it differs.
	 */
	private void changeSelection(final int index) {
		final int target = Math.max(0, Math.min(index, this.items.size() - 1));
		if (target == this.propertySelectedIndex) {
			return;
		}
		setSelectedIndex(target);
		this.signalSelectionChanged.emit(target);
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
		final SelectPopup popup = SelectPopup.create(this.items, this.propertySelectedIndex)
				.anchorPosition(selectOrigin, selectSize);
		popup.signalSelectionChanged.connectAuto(this, Select::onCallbackSelectionChanged);
		popup.signalClosed.connectAuto(this, Select::onCallbackPopupClosed);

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

	// Static callback for signal connection
	private static void onCallbackSelectionChanged(final Select self, final Integer index) {
		if (index != null && index >= 0 && index < self.items.size() && index != self.propertySelectedIndex) {
			self.setSelectedIndex(index);
			self.signalSelectionChanged.emit(index);
		}
	}

	/**
	 * The list is closing. The keyboard goes back to the select when the focus was on the popup
	 * (or its list) and the select is still in the window: this runs before the popup leaves the
	 * window, which then finds the focus elsewhere and leaves it there (else it goes to the pop-up
	 * below). A select that is gone or taken out of the tree is left alone.
	 */
	private static void onCallbackPopupClosed(final Select self) {
		final SelectPopup popup = self.openPopup;
		self.openPopup = null;
		self.popupOpen = false;
		self.updateArrowIcon();
		if (popup == null || self.destroying || self.isDestroyed() || !self.isInTree()) {
			return;
		}
		Widget focused = self.getWidgetManager().focusGet();
		if (focused != null && (focused == popup || focused == popup.getList())) {
			self.keepFocus();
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
		final Select select = new Select();
		if (items != null) {
			for (final String item : items) {
				select.addItem(item);
			}
		}
		return select;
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
		final List<String> list = new ArrayList<>();
		if (items != null) {
			for (final String item : items) {
				if (item != null) {
					list.add(item);
				}
			}
		}
		setItems(list);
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
	 * Fluent method to connect a selection changed callback.
	 * @param callback the callback to invoke when selection changes
	 * @return this select for chaining
	 */
	public Select onSelectionChanged(final java.util.function.Consumer<Integer> callback) {
		keepConnection(this.signalSelectionChanged.connect(callback::accept));
		return this;
	}

	/**
	 * Fluent method to connect a selection changed callback with value.
	 * @param callback the callback to invoke when selection changes (receives index and value)
	 * @return this select for chaining
	 */
	public Select onSelectionChanged(final java.util.function.BiConsumer<Integer, String> callback) {
		keepConnection(this.signalSelectionChanged.connect((final Integer index) -> {
			final String value = (index >= 0 && index < this.items.size()) ? this.items.get(index) : null;
			callback.accept(index, value);
		}));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Box
	@Override
	public Select borderWidth(final DimensionInsets borderWidth) {
		super.borderWidth(borderWidth);
		return this;
	}

	@Override
	public Select cornerRadius(final DimensionBorderRadius borderRadius) {
		super.cornerRadius(borderRadius);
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
	public Select margin(final DimensionInsets margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Select padding(final DimensionInsets padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Select border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Select cornerRadius(final float radius) {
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
	public Select expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public Select expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public Select expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public Select fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public Select fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public Select fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public Select expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public Select expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public Select expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public Select gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public Select visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Select minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public Select minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public Select minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public Select minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public Select maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public Select maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public Select maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public Select maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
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
