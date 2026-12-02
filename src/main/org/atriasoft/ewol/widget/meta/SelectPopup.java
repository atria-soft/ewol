/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.esignal.Signal;
import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Sizer;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * SelectPopup is a popup widget displaying a scrollable list of items for selection.
 *
 * <p>Used by the Select widget to display the dropdown list.</p>
 * <p>The popup positions itself below or above the anchor widget depending on available space.</p>
 */
public class SelectPopup extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(SelectPopup.class);

	// Look: the theme's "SelectPopup.frame" (the box) and "SelectPopup.item" (each item, a flat
	// button: hover from its style, the selected item in its "checked" state) styles
	private static final float POPUP_MAX_HEIGHT = 300.0f;
	private static final float POPUP_MIN_WIDTH = 120.0f;
	/** The room between the popup and the select it opens from. */
	private static final float POPUP_GAP = 2.0f;

	public Signal<Integer> signalSelectionChanged = new Signal<>();

	public SignalEmpty signalClosed = new SignalEmpty();

	// Items
	protected final List<String> items = new ArrayList<>();
	protected int selectedIndex = -1;

	// Anchor position (position of the Select widget)
	protected Vector2f anchorOrigin = Vector2f.ZERO;
	protected Vector2f anchorSize = Vector2f.ZERO;

	// UI components - internal popup box
	protected Box popupBox;
	protected Sizer itemsContainer;
	protected ScrollView scrollView;
	protected final List<Button> itemButtons = new ArrayList<>();

	// Keep references to signal connections to prevent GC
	protected final List<org.atriasoft.esignal.Connection> signalConnections = new ArrayList<>();

	// Computed popup position and size
	protected Vector2f popupOrigin = Vector2f.ZERO;
	protected Vector2f popupSize = Vector2f.ZERO;


	/**
	 * Default constructor.
	 */
	public SelectPopup() {
		this.propertyCanFocus = true;
		setMouseLimit(1);
		// This widget fills the whole window
		setPropertyExpand(Vector2b.TRUE);
		setPropertyFill(Vector2b.TRUE);

		// Create popup box with border
		this.popupBox = new Box();
		this.popupBox.setPropertyExpand(Vector2b.FALSE);
		// the list takes the whole box (sized by onChangeSize to the height of the items)
		this.popupBox.setPropertyFill(Vector2b.TRUE);
		this.popupBox.setPropertyStyle("SelectPopup.frame");
		// Don't set parent - we manage events ourselves to avoid bubbling issues

		// Create items container
		this.itemsContainer = Sizer.vertical();
		this.itemsContainer.setPropertyExpand(Vector2b.TRUE);
		this.itemsContainer.setPropertyFill(Vector2b.TRUE);

		// Wrap in ScrollView for scrollable list
		this.scrollView = ScrollView.create();
		this.scrollView.setPropertyExpand(Vector2b.TRUE);
		this.scrollView.setPropertyFill(Vector2b.TRUE);
		this.scrollView.setPropertyShowHorizontal(false);
		this.scrollView.setPropertyShowVertical(true);
		this.scrollView.setSubWidget(this.itemsContainer);

		this.popupBox.setSubWidget(this.scrollView);
	}

	/**
	 * Constructor with items.
	 */
	public SelectPopup(final List<String> items, final int selectedIndex) {
		this();
		setItems(items);
		this.selectedIndex = selectedIndex;
		updateItemsDisplay();
	}

	/**
	 * Set the anchor position (where the Select widget is).
	 * @param origin bottom-left corner of the anchor
	 * @param size size of the anchor
	 */
	public void setAnchorPosition(final Vector2f origin, final Vector2f size) {
		this.anchorOrigin = origin;
		this.anchorSize = size;
	}

	/**
	 * Set the items list.
	 */
	public void setItems(final List<String> items) {
		this.items.clear();
		if (items != null) {
			this.items.addAll(items);
		}
		updateItemsDisplay();
	}

	/**
	 * Update the items display.
	 */
	protected void updateItemsDisplay() {
		if (this.itemsContainer == null) {
			return;
		}

		// Clear existing
		this.itemsContainer.subWidgetRemoveAll();
		this.itemButtons.clear();
		this.signalConnections.clear();

		// Create buttons for each item
		for (int i = 0; i < this.items.size(); i++) {
			final int index = i;
			final String item = this.items.get(i);

			final Button itemButton = new Button();
			itemButton.setPropertyExpand(Vector2b.TRUE_FALSE);
			itemButton.setPropertyFill(Vector2b.TRUE);
			itemButton.setPropertyStyle("SelectPopup.item");
			itemButton.setPropertyChecked(index == this.selectedIndex);

			// Create label for item
			final Label label = new Label(item);
			label.setPropertyFontSize(12);
			label.setPropertyExpand(Vector2b.TRUE_FALSE);
			label.setPropertyFill(Vector2b.TRUE);
			label.setPropertyGravity(Gravity.LEFT);
			itemButton.setSubWidget(label);

			// Connect click handler - store connections to prevent GC
			this.signalConnections.add(itemButton.signalClick.connect(() -> onItemClicked(index)));
			this.signalConnections.add(itemButton.signalEnter.connect(() -> onItemHover(index, true)));
			this.signalConnections.add(itemButton.signalLeave.connect(() -> onItemHover(index, false)));

			this.itemButtons.add(itemButton);
			this.itemsContainer.subWidgetAdd(itemButton);
		}

		markToRedraw();
	}

	/**
	 * Handle item click.
	 */
	protected void onItemClicked(final int index) {
		LOGGER.info("Item clicked: {} ({})", index, this.items.get(index));
		this.signalSelectionChanged.emit(index);
		closePopup();
	}

	/**
	 * Handle item hover.
	 */
	protected void onItemHover(final int index, final boolean hovering) {
		// the hover look comes from the item's style (Button hover state)
		if (index >= 0 && index < this.itemButtons.size()) {
			this.itemButtons.get(index).markToRedraw();
		}
	}

	/**
	 * Close the popup and emit closed signal.
	 */
	protected void closePopup() {
		this.signalClosed.emit();
		autoDestroy();
	}

	/**
	 * Check if a position is inside the popup box.
	 */
	protected boolean isInsidePopup(final Vector2f pos) {
		return isInsideFrame(pos);
	}

	/**
	 * @return the bottom-left corner of the frame of the list, in the window (its box without the
	 *         margin that keeps room for its shadow)
	 */
	public Vector2f getFrameOrigin() {
		final Insets margin = this.popupBox.getPropertyMargin().getPixel();
		return this.popupOrigin.add(margin.left(), margin.bottom());
	}

	/**
	 * @return the size of the frame of the list (its box without the margin of its shadow)
	 */
	public Vector2f getFrameSize() {
		final Insets margin = this.popupBox.getPropertyMargin().getPixel();
		return Vector2f.max(Vector2f.ZERO, this.popupSize.less(margin.toVector2f()));
	}

	/**
	 * Whether a position is on the frame of the list: a click in the shadow around it, or on the
	 * select under the margin, is outside.
	 * @param pos the position in the window
	 * @return true on the frame (its upper bounds excluded)
	 */
	public boolean isInsideFrame(final Vector2f pos) {
		final Vector2f start = getFrameOrigin();
		final Vector2f stop = start.add(getFrameSize());
		return pos.x() >= start.x() && pos.x() < stop.x() && pos.y() >= start.y() && pos.y() < stop.y();
	}

	@Override
	public void calculateMinMaxSize() {
		// This widget fills the whole window
		this.minSize = Vector2f.ZERO;
		this.maxSize = new Vector2f(Float.MAX_VALUE, Float.MAX_VALUE);

		// Calculate popup box size
		this.popupBox.calculateMinMaxSize();
	}

	@Override
	public void onChangeSize() {
		markToRedraw();

		// The frame is drawn inside the margin of the box (the room of its shadow): the frame, not the
		// margin, is placed against the anchor, and is at least as wide as the anchor.
		final Insets margin = this.popupBox.getPropertyMargin().getPixel();
		final float marginWidth = margin.left() + margin.right();
		final float frameWidth = Math.max(POPUP_MIN_WIDTH, this.anchorSize.x());
		final float minWidth = frameWidth + marginWidth;
		// the min size of a box is the one of its content: the frame (border, padding) comes around it
		final float inside = this.popupBox.getBorderInsideAggregation().toVector2f().x();
		this.popupBox.setPropertyMinSize(new Dimension2f(new Vector2f(frameWidth - inside, 0), Distance.PIXEL));

		// Calculate popup box min size
		this.popupBox.calculateMinMaxSize();
		final Vector2f popupMinSize = this.popupBox.getCalculateMinSize();

		// Popup width: at least anchor width or content width
		float popupWidth = Math.max(minWidth, popupMinSize.x());

		// Popup height: the height of the items (the list scrolls past the max), with the frame around them
		final float framing = this.popupBox.getBorderAggregation().toVector2f().y();
		float popupHeight = Math.min(
				Math.max(popupMinSize.y(), this.itemsContainer.getCalculateMinSize().y() + framing),
				POPUP_MAX_HEIGHT + framing);

		// Determine if popup should appear below or above the anchor
		// In ewol, Y=0 is at the bottom, Y increases upward
		final float spaceBelow = this.anchorOrigin.y();
		final float spaceAbove = this.size.y() - (this.anchorOrigin.y() + this.anchorSize.y());
		final float anchorX = this.anchorOrigin.x() - margin.left();

		if (spaceBelow >= popupHeight || spaceBelow >= spaceAbove) {
			// Position below the anchor
			this.popupOrigin = new Vector2f(anchorX, this.anchorOrigin.y() - POPUP_GAP - popupHeight + margin.top());
			if (this.popupOrigin.y() < 0) {
				popupHeight = this.anchorOrigin.y();
				this.popupOrigin = new Vector2f(anchorX, 0);
			}
		} else {
			// Position above the anchor
			this.popupOrigin = new Vector2f(anchorX,
					this.anchorOrigin.y() + this.anchorSize.y() + POPUP_GAP - margin.bottom());
			if (this.popupOrigin.y() + popupHeight > this.size.y()) {
				popupHeight = this.size.y() - this.popupOrigin.y();
			}
		}

		// Clamp X position: the frame (not its shadow margin) stays inside the window
		this.popupOrigin = this.popupOrigin.withX(Math.max(-margin.left(),
				Math.min(this.popupOrigin.x(), this.size.x() - popupWidth + margin.right())));

		this.popupSize = new Vector2f(popupWidth, popupHeight);

		// Set popup box position and size
		this.popupBox.setOrigin(this.popupOrigin);
		this.popupBox.setSize(this.popupSize);
		this.popupBox.onChangeSize();
	}

	@Override
	public void onRegenerateDisplay() {
		if (!needRedraw()) {
			return;
		}
		this.popupBox.systemRegenerateDisplay();
	}

	@Override
	public void systemDraw(final DrawProperty displayProp) {
		if (this.propertyHide) {
			return;
		}
		// Only draw the popup box (not the whole overlay)
		final DrawProperty prop = displayProp.withLimit(this.popupOrigin, this.popupSize);
		this.popupBox.systemDraw(prop);
	}

	@Override
	public Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		// Always return this - we handle event dispatching ourselves
		return this;
	}

	@Override
	public boolean systemEventInput(final InputSystem event) {
		final Vector2f pos = event.event().pos();
		final boolean inside = isInsidePopup(pos);

		if (onEventInput( event.event())) {
			return true;
		}
		// If inside popup, find the target widget and forward the event
		if (inside) {
			final Widget target = this.popupBox.getWidgetAtPos(pos);
			if (target != null && target != this && target != this.popupBox) {
				// Forward event - no parent set on popupBox so no bubbling back
				return target.systemEventInput(event);
			}
		}
		return false;
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final boolean inside = isInsidePopup(event.pos());
		// Close popup when clicking outside
		if (!inside && event.inputId() == 1 && event.status() == KeyStatus.pressSingle) {
			LOGGER.debug("Click outside popup - closing");
			closePopup();
			return true;
		}
		return false;
	}

	// ========================================================================
	// Factory methods
	// ========================================================================

	/**
	 * Create a new SelectPopup.
	 * @return a new SelectPopup
	 */
	public static SelectPopup create() {
		return new SelectPopup();
	}

	/**
	 * Create a new SelectPopup with items.
	 * @param items the items to display
	 * @param selectedIndex the currently selected index
	 * @return a new SelectPopup
	 */
	public static SelectPopup create(final List<String> items, final int selectedIndex) {
		return new SelectPopup(items, selectedIndex);
	}

	/**
	 * Fluent method to set items.
	 * @param items the items
	 * @return this popup for chaining
	 */
	public SelectPopup items(final List<String> items) {
		setItems(items);
		return this;
	}

	/**
	 * Fluent method to set selected index.
	 * @param index the selected index
	 * @return this popup for chaining
	 */
	public SelectPopup selectedIndex(final int index) {
		this.selectedIndex = index;
		updateItemsDisplay();
		return this;
	}

	/**
	 * Fluent method to set anchor position.
	 * @param origin bottom-left corner of the anchor
	 * @param size size of the anchor
	 * @return this popup for chaining
	 */
	public SelectPopup anchorPosition(final Vector2f origin, final Vector2f size) {
		setAnchorPosition(origin, size);
		return this;
	}
}
