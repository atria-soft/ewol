/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta;

import java.time.Duration;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Predicate;

import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Overlay;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The popup of a {@code MultiSelect}: a list of rows ({@link MultiSelectList}) below its field (or above it when
 * there is no room), as wide as the field at least. Unlike the popup of a {@code Select}, a choice does not close it:
 * the owner gives it the new rows. Escape, Alt+Up, Alt+Down and a click outside close it.
 *
 * <p>The popup has the keyboard focus: its owner sees every key first ({@link #setKeyHandler}: it types the search
 * there), then the list (arrows, Home/End, Page up/down, Enter, Space).</p>
 */
public final class MultiSelectPopup extends Widget implements Overlay {
	private static final float POPUP_MIN_WIDTH = 120.0f;
	private static final float POPUP_GAP = 2.0f;

	/** The user chose an option of the list: its index in the options of the select. */
	public static final WidgetEvent<Integer> TOGGLE = WidgetEvent.of(MultiSelectPopup.class, "TOGGLE");
	/** The list closed. */
	public static final WidgetEvent<CloseResult> CLOSE = WidgetEvent.of(MultiSelectPopup.class, "CLOSE");

	private Vector2f anchorOrigin = Vector2f.ZERO;
	private Vector2f anchorSize = Vector2f.ZERO;
	private final Box popupBox;
	/** The rows: the tests reach it through their MetaTestAccess (a popup is final). */
	final MultiSelectList list;
	private Vector2f popupOrigin = Vector2f.ZERO;
	private Vector2f popupSize = Vector2f.ZERO;
	private boolean closed = false;
	private Predicate<EventEntry> keyHandler = null;
	private EditsText editsText = null;
	private Predicate<Vector2f> passFilter = null;
	private BooleanSupplier anchorShown = null;
	/** The watch of the anchor, while the popup is shown. */
	private Subscription anchorWatch = null;

	public MultiSelectPopup() {
		setFocusable(true);
		setMaxClickCount(1);
		setStretch(true);
		this.popupBox = new Box() {
			@Override
			protected Widget displayParent() {
				return MultiSelectPopup.this;
			}
		};
		this.popupBox.setStyleName("SelectPopup.frame");
		OverlayMotion.setFrame(this, this.popupBox);
		this.list = new MultiSelectList();
		this.list.onToggle(index -> emit(TOGGLE, index));
		this.popupBox.setContent(this.list);
	}

	@Override
	protected Vector2f rowClickPoint(final Object row) {
		return this.list.rowClickPoint(row);
	}

	// ========================================================================
	// Content
	// ========================================================================

	/**
	 * Give the rows to the list.
	 * @param rows the rows
	 * @param reveal true to scroll to the highlighted row (the list was just opened)
	 */
	public void setRows(final List<MultiSelectRow> rows, final boolean reveal) {
		this.list.setRows(rows, reveal);
		requestRedraw();
		requestLayout();
	}

	/**
	 * Whether the list highlights a row by itself when it gets its rows (the default). Off, nothing is highlighted until
	 * the user moves or {@link #highlightOption(int)} is called.
	 * @param autoHighlight false to leave the rows not highlighted
	 */
	public void setAutoHighlight(final boolean autoHighlight) {
		this.list.setAutoHighlight(autoHighlight);
	}

	/**
	 * The style of the list of rows (default {@code MultiSelectList}); call before the popup is shown.
	 * @param styleName the name of a style that extends it
	 */
	public void setListStyle(final String styleName) {
		this.list.setStyleName(styleName);
	}

	/**
	 * @param texts the texts the width of the list is taken from
	 */
	public void setWidthTexts(final List<String> texts) {
		this.list.setWidthTexts(texts);
	}

	/**
	 * @param text the text shown when the list has no row
	 */
	public void setEmptyText(final String text) {
		this.list.setEmptyText(text);
	}

	/**
	 * @return the rows now shown
	 */
	public List<MultiSelectRow> getRows() {
		return this.list.getRows();
	}

	/**
	 * @return the option of the highlighted row, -1 for none
	 */
	public int getHighlightedOption() {
		return this.list.getHighlightedOption();
	}

	/**
	 * Highlight the row of an option.
	 * @param option its index in the options of the select
	 */
	public void highlightOption(final int option) {
		this.list.highlightOption(option);
	}

	/**
	 * The owner takes the keys first.
	 * @param handler gets each key, returns true when it used it; null for none
	 */
	public void setKeyHandler(final Predicate<EventEntry> handler) {
		this.keyHandler = handler;
	}

	/** Tells whether a key is text for the owner of the popup (see {@link #setEditsText}). */
	@FunctionalInterface
	public interface EditsText {
		/**
		 * @param special the modifiers held
		 * @param unicodeValue the character typed (null for none)
		 * @param kbMove the key
		 * @return true when the owner types with this key
		 */
		boolean test(KeySpecial special, Character unicodeValue, KeyKeyboard kbMove);
	}

	/**
	 * The keys the owner types with, for the window: while the popup has the focus, the shortcuts of the window leave
	 * these keys alone (see {@link Widget#editsTextWith}). Nothing by default.
	 * @param predicate asked for each key, returns true for a key of text; null for none
	 */
	public void setEditsText(final EditsText predicate) {
		this.editsText = predicate;
	}

	@Override
	protected boolean editsTextWith(final KeySpecial special, final Character unicodeValue, final KeyKeyboard kbMove) {
		return !this.closed && this.editsText != null && this.editsText.test(special, unicodeValue, kbMove);
	}

	/**
	 * A click outside of the list closes it, then goes on to the widget under the pointer when the filter accepts the
	 * position (default: always).
	 * @param filter gets the position in the window, returns true to pass the click on; null for always
	 */
	public void setPassFilter(final Predicate<Vector2f> filter) {
		this.passFilter = filter;
	}

	/**
	 * The popup closes itself when its anchor (the field that opened it) is no longer shown in the window: hidden, or
	 * with a parent that is, taken out of its parent or destroyed. It is checked once a frame, between two frames
	 * (never in a measure, a layout or a draw), from the moment the popup is shown. Call before {@link #show(Window)}.
	 * @param shown tells whether the anchor is shown now; null never closes the popup by itself (default)
	 */
	public void setAnchorShown(final BooleanSupplier shown) {
		this.anchorShown = shown;
	}

	private void watchAnchor() {
		stopWatchingAnchor();
		if (this.anchorShown != null) {
			this.anchorWatch = every(Duration.ZERO, () -> {
				if (!this.closed && !this.anchorShown.getAsBoolean()) {
					close();
				}
			});
		}
	}

	private void stopWatchingAnchor() {
		if (this.anchorWatch != null) {
			this.anchorWatch.unsubscribe();
			this.anchorWatch = null;
		}
	}

	/**
	 * Set the anchor position (where the field is).
	 * @param origin bottom-left corner of the anchor
	 * @param size size of the anchor
	 */
	public void setAnchorPosition(final Vector2f origin, final Vector2f size) {
		if (this.anchorOrigin.equals(origin) && this.anchorSize.equals(size)) {
			return;
		}
		this.anchorOrigin = origin;
		this.anchorSize = size;
		requestLayout();
	}

	// ========================================================================
	// Overlay
	// ========================================================================

	@Override
	public MultiSelectPopup show() {
		return show(Overlay.currentWindow(this));
	}

	@Override
	public MultiSelectPopup show(final Window window) {
		Overlay.checkWindow(window);
		Overlay.checkNotDestroyed(this);
		final Window shown = getShownWindow();
		if (shown == window) {
			return this;
		}
		if (shown != null) {
			throw new IllegalStateException("The list is shown over another window: close() it first");
		}
		this.closed = false;
		WidgetInternals.addPopup(window, this);
		watchAnchor();
		return this;
	}

	private Window getShownWindow() {
		final Widget up = getParentWidget();
		return up instanceof final Window window && window.isPopup(this) ? window : null;
	}

	@Override
	public boolean isShowing() {
		return getShownWindow() != null;
	}

	@Override
	public void close() {
		close(CloseResult.CANCELLED);
	}

	@Override
	public void close(final CloseResult result) {
		Overlay.checkResult(result);
		final Window window = getShownWindow();
		if (window == null || this.closed) {
			return;
		}
		this.closed = true;
		stopWatchingAnchor();
		WidgetInternals.removePopup(window, this);
		emit(CLOSE, result);
	}

	// ========================================================================
	// Frame, layout and drawing
	// ========================================================================

	/**
	 * @return the bottom-left corner of the frame of the list, in the window
	 */
	public Vector2f getFrameOrigin() {
		final Insets margin = this.popupBox.getMarginPx();
		return this.popupOrigin.add(margin.left(), margin.bottom());
	}

	/**
	 * @return the size of the frame of the list
	 */
	public Vector2f getFrameSize() {
		final Insets margin = this.popupBox.getMarginPx();
		return Vector2f.max(Vector2f.ZERO, this.popupSize.less(margin.toVector2f()));
	}

	/**
	 * @param pos the position in the window
	 * @return true on the frame of the list (not in the shadow around it)
	 */
	public boolean isInsideFrame(final Vector2f pos) {
		final Vector2f start = getFrameOrigin();
		final Vector2f stop = start.add(getFrameSize());
		return pos.x() >= start.x() && pos.x() < stop.x() && pos.y() >= start.y() && pos.y() < stop.y();
	}

	@Override
	protected void measure() {
		this.minSize = Vector2f.ZERO;
		this.maxSize = new Vector2f(Float.MAX_VALUE, Float.MAX_VALUE);
		WidgetInternals.measure(this.popupBox);
	}

	@Override
	protected void onLayout() {
		requestRedraw();
		final Insets margin = this.popupBox.getMarginPx();
		final float marginWidth = margin.left() + margin.right();
		final float frameWidth = Math.max(px(POPUP_MIN_WIDTH), this.anchorSize.x());
		final float minWidth = frameWidth + marginWidth;
		this.popupBox.minSize(minWidth / Ewol.getUiScale(), 0);
		WidgetInternals.measure(this.popupBox);
		final Vector2f popupMinSize = this.popupBox.getMeasuredMinSize();
		final float popupWidth = Math.min(Math.max(minWidth, popupMinSize.x()), Math.max(minWidth, this.size.x()));
		final float framing = this.popupBox.getBorderAggregation().toVector2f().y();
		float popupHeight = Math.max(popupMinSize.y(), this.list.getMeasuredMinSize().y() + framing);
		final float spaceBelow = this.anchorOrigin.y();
		final float spaceAbove = this.size.y() - (this.anchorOrigin.y() + this.anchorSize.y());
		final float anchorX = this.anchorOrigin.x() - margin.left();
		if (spaceBelow >= popupHeight || spaceBelow >= spaceAbove) {
			this.popupOrigin = new Vector2f(anchorX, this.anchorOrigin.y() - px(POPUP_GAP) - popupHeight + margin.top());
			if (this.popupOrigin.y() < 0) {
				popupHeight = this.anchorOrigin.y();
				this.popupOrigin = new Vector2f(anchorX, 0);
			}
		} else {
			this.popupOrigin = new Vector2f(anchorX,
					this.anchorOrigin.y() + this.anchorSize.y() + px(POPUP_GAP) - margin.bottom());
			if (this.popupOrigin.y() + popupHeight > this.size.y()) {
				popupHeight = this.size.y() - this.popupOrigin.y();
			}
		}
		this.popupOrigin = this.popupOrigin.withX(Math.max(-margin.left(),
				Math.min(this.popupOrigin.x(), this.size.x() - popupWidth + margin.right())));
		this.popupSize = new Vector2f(popupWidth, popupHeight);
		WidgetInternals.setOrigin(this.popupBox, this.popupOrigin);
		WidgetInternals.setSize(this.popupBox, this.popupSize);
		WidgetInternals.onLayout(this.popupBox);
	}

	@Override
	protected void onRegenerateDisplay() {
		consumeRedraw();
		WidgetInternals.systemRegenerateDisplay(this.popupBox);
	}

	@Override
	protected void systemDraw(final DrawProperty displayProp) {
		if (!isVisible()) {
			return;
		}
		final DrawProperty prop = displayProp.withLimit(this.popupOrigin, this.popupSize);
		WidgetInternals.systemDraw(this.popupBox, prop);
	}

	// ========================================================================
	// Events
	// ========================================================================

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (!isVisible()) {
			return null;
		}
		return this;
	}

	@Override
	protected boolean systemEventInput(final InputSystem event) {
		final Vector2f pos = event.event().pos();
		final boolean inside = isInsideFrame(pos);
		final Window window = getShownWindow();
		if (onEventInput(event.event())) {
			if (!inside && window != null && event.event().inputId() == 1
					&& event.event().status() == KeyStatus.pressSingle) {
				passClickOn(window, event);
			}
			return true;
		}
		final Widget target = inside ? hitChild(this.popupBox, pos) : null;
		final boolean forward = target != null && target != this && target != this.popupBox;
		notifyTooltipPointer(event, forward ? target : null);
		if (forward) {
			return WidgetInternals.systemEventInput(target, event);
		}
		return false;
	}

	/**
	 * The list is closed by a click outside of it: the click goes on to the widget under the pointer (a cross of a chip
	 * of the field, a button), so that it does its job in this one click. Not when the filter of the owner refuses the
	 * position (the body of the field: the click that closed the list must not open it again).
	 */
	private void passClickOn(final Window window, final InputSystem event) {
		if (this.passFilter != null && !this.passFilter.test(event.event().pos())) {
			return;
		}
		final Widget under = WidgetInternals.getWidgetAtPos(window, event.event().pos());
		if (under != null && under != window && under != this) {
			WidgetInternals.systemEventInput(under, new InputSystem(event.event(), under, event.realIdEvent()));
		}
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final boolean inside = isInsideFrame(event.pos());
		if (!inside && event.inputId() == 1 && event.status() == KeyStatus.pressSingle) {
			close();
			return true;
		}
		return false;
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (this.closed) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		if (special != null && special.getAlt() && event.status() == KeyStatus.down
				&& (event.type() == KeyKeyboard.UP || event.type() == KeyKeyboard.DOWN)) {
			close();
			return true;
		}
		if (this.keyHandler != null && this.keyHandler.test(event)) {
			return true;
		}
		if (event.status() == KeyStatus.down && event.type() == KeyKeyboard.CHARACTER && event.getChar() != null
				&& event.getChar() == 0x1B) {
			close();
			return true;
		}
		return this.list.onKey(event);
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * @return a new popup
	 */
	public static MultiSelectPopup create() {
		return new MultiSelectPopup();
	}

	/**
	 * Fluent {@link #setAnchorPosition(Vector2f, Vector2f)}.
	 * @param origin bottom-left corner of the anchor
	 * @param size size of the anchor
	 * @return this popup for chaining
	 */
	public MultiSelectPopup anchorPosition(final Vector2f origin, final Vector2f size) {
		setAnchorPosition(origin, size);
		return this;
	}

	/**
	 * Add a listener of {@link #TOGGLE}, called for each option the user chooses, with its index. It lives as long as
	 * the widget; {@code subscribe(TOGGLE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public MultiSelectPopup onToggle(final IntConsumer listener) {
		subscribe(TOGGLE, listener == null ? null : (final Integer index) -> listener.accept(index));
		return this;
	}

	/**
	 * Add a listener of {@link #CLOSE}, called for each closing of the list. It lives as long as the widget;
	 * {@code subscribe(CLOSE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	@Override
	public MultiSelectPopup onClose(final Consumer<CloseResult> listener) {
		subscribe(CLOSE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public MultiSelectPopup onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public MultiSelectPopup onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public MultiSelectPopup id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public MultiSelectPopup tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public MultiSelectPopup tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public MultiSelectPopup shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public MultiSelectPopup visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public MultiSelectPopup grow() {
		super.grow();
		return this;
	}

	@Override
	public MultiSelectPopup grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public MultiSelectPopup stretch() {
		super.stretch();
		return this;
	}

	@Override
	public MultiSelectPopup stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public MultiSelectPopup align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public MultiSelectPopup minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public MultiSelectPopup minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public MultiSelectPopup minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public MultiSelectPopup maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public MultiSelectPopup maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public MultiSelectPopup maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public MultiSelectPopup width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public MultiSelectPopup height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public MultiSelectPopup widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public MultiSelectPopup heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public MultiSelectPopup clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public MultiSelectPopup clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public MultiSelectPopup focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public MultiSelectPopup tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public MultiSelectPopup style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public MultiSelectPopup disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public MultiSelectPopup cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
