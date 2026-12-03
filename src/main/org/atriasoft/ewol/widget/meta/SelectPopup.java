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
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * SelectPopup is a popup widget displaying a scrollable list of items for selection.
 *
 * <p>Used by the Select widget to display the dropdown list. The list is one widget that draws
 * only its visible rows ({@link SelectList}): it shows at most {@code max-rows} rows of its theme
 * style, scrolls to the current value when it opens, and is driven by the keyboard (the popup has
 * the focus). Escape or a click outside closes it without a choice.</p>
 * <p>The popup positions itself below or above the anchor widget depending on available space,
 * and is at least as wide as the anchor.</p>
 */
public class SelectPopup extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(SelectPopup.class);

	// Look: the theme's "SelectPopup.frame" (the box) and "SelectList" (the rows) styles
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
	protected SelectList list;

	// Computed popup position and size
	protected Vector2f popupOrigin = Vector2f.ZERO;
	protected Vector2f popupSize = Vector2f.ZERO;

	/** The popup is closed: it answers nothing more (a second click, a key repeated). */
	private boolean closed = false;

	/**
	 * Default constructor.
	 */
	public SelectPopup() {
		this.propertyCanFocus = true;
		setMouseLimit(1);
		// This widget fills the whole window
		setExpand(Vector2b.TRUE);
		setFill(Vector2b.TRUE);

		// Create popup box with border
		this.popupBox = new Box();
		this.popupBox.setExpand(Vector2b.FALSE);
		// the list takes the whole box (sized by onChangeSize to the height of the rows)
		this.popupBox.setFill(Vector2b.TRUE);
		this.popupBox.setStyleName("SelectPopup.frame");
		// Don't set parent - we manage events ourselves to avoid bubbling issues

		this.list = new SelectList();
		this.list.setExpand(Vector2b.TRUE);
		this.list.setFill(Vector2b.TRUE);
		this.list.signalChoose.connectAuto(this, SelectPopup::onItemChosen);
		this.list.signalCancel.connectAuto(this, SelectPopup::closePopup);
		this.popupBox.setSubWidget(this.list);
	}

	/**
	 * Constructor with items.
	 */
	public SelectPopup(final List<String> items, final int selectedIndex) {
		this();
		this.selectedIndex = selectedIndex;
		setItems(items);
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
	 * @return the list that draws the rows (its model holds the highlight)
	 */
	public SelectList getList() {
		return this.list;
	}

	/**
	 * Give the items and the current value to the list.
	 */
	protected void updateItemsDisplay() {
		this.list.setContent(this.items, this.selectedIndex);
		markToRedraw();
	}

	/**
	 * Handle the choice of a row (a click, Enter or Space).
	 */
	protected void onItemChosen(final Integer index) {
		if (this.closed || index == null || index < 0 || index >= this.items.size()) {
			return;
		}
		LOGGER.debug("Item chosen: {} ({})", index, this.items.get(index));
		this.signalSelectionChanged.emit(index);
		closePopup();
	}

	/**
	 * Close the popup without a choice (what Escape does).
	 */
	public void close() {
		closePopup();
	}

	/**
	 * Close the popup and emit closed signal.
	 */
	protected void closePopup() {
		if (this.closed) {
			return;
		}
		this.closed = true;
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
		final Insets margin = this.popupBox.getMargin().getPixel();
		return this.popupOrigin.add(margin.left(), margin.bottom());
	}

	/**
	 * @return the size of the frame of the list (its box without the margin of its shadow)
	 */
	public Vector2f getFrameSize() {
		final Insets margin = this.popupBox.getMargin().getPixel();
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
		final Insets margin = this.popupBox.getMargin().getPixel();
		final float marginWidth = margin.left() + margin.right();
		final float frameWidth = Math.max(POPUP_MIN_WIDTH, this.anchorSize.x());
		final float minWidth = frameWidth + marginWidth;
		// the min size of a box is the one of its content: the frame (border, padding) comes around it
		final float inside = this.popupBox.getBorderInsideAggregation().toVector2f().x();
		this.popupBox.setMinSize(new Dimension2f(new Vector2f(frameWidth - inside, 0), Distance.PIXEL));

		// Calculate popup box min size
		this.popupBox.calculateMinMaxSize();
		final Vector2f popupMinSize = this.popupBox.getCalculateMinSize();

		// Popup width: at least the anchor width, or the widest item (but in the window)
		float popupWidth = Math.min(Math.max(minWidth, popupMinSize.x()), Math.max(minWidth, this.size.x()));

		// Popup height: the rows shown (the list scrolls past its max-rows), with the frame around them
		final float framing = this.popupBox.getBorderAggregation().toVector2f().y();
		float popupHeight = Math.max(popupMinSize.y(), this.list.getCalculateMinSize().y() + framing);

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
		// The box and the list are not children of the popup (no parent, so no markToRedrawTree
		// reaches the popup): a highlight that moves marks only the list. Ask them every time, each
		// regenerates only when it was marked.
		needRedraw();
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

		if (onEventInput(event.event())) {
			return true;
		}
		// If inside popup, find the target widget and forward the event
		final Widget target = inside ? this.popupBox.getWidgetAtPos(pos) : null;
		final boolean forward = target != null && target != this && target != this.popupBox;
		// the widget the pointer is on (not the popup that got the event) gives the tooltip
		notifyTooltipPointer(event, forward ? target : null);
		if (forward) {
			// Forward event - no parent set on popupBox so no bubbling back
			return target.systemEventInput(event);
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

	/**
	 * The popup has the focus: the keys go to the list (arrows, Home/End, Page up/down, Enter,
	 * Space, Escape, letters). Alt+Up and Alt+Down close it, as they open the select.
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (this.closed) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		if (special != null && special.getAlt() && event.status() == KeyStatus.down
				&& (event.type() == KeyKeyboard.UP || event.type() == KeyKeyboard.DOWN)) {
			closePopup();
			return true;
		}
		return this.list.onKey(event);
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

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public SelectPopup tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public SelectPopup tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public SelectPopup expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public SelectPopup expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public SelectPopup expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public SelectPopup fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public SelectPopup fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public SelectPopup fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public SelectPopup expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public SelectPopup expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public SelectPopup expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public SelectPopup gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public SelectPopup visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public SelectPopup minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public SelectPopup minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public SelectPopup minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public SelectPopup minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public SelectPopup maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public SelectPopup maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public SelectPopup maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public SelectPopup maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
		return this;
	}

	@Override
	public SelectPopup focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public SelectPopup tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public SelectPopup style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public SelectPopup disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
