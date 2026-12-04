/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A frame shown over the window: {@code Popup.create().content(widget).show()}. It is an {@link Overlay}: it closes
 * with {@link #close()} or Escape ({@link #cancel()}), and with a click outside of it when
 * {@link #closeOnOutsideClick(boolean)} is set; {@link #onClose(Consumer)} hears every closing. A closed pop-up can be
 * shown again.
 *
 * <p>Size: the least size of its content; a content that grows ({@code grow()}: a list, a tree, a scroll view, a
 * split pane by default) takes 80 % of the window. A size asked for ({@link #size(float, float)},
 * {@link #sizePercent(float, float)}, {@code minWidth}...) is kept up to the window, never more, and never under
 * what the content needs: a {@code maxWidth} lower than the content leaves the frame as wide as the content.</p>
 */
public class Popup extends Box implements Overlay {
	/** The part of the window a content that grows takes, in percent. */
	public static final float GROWING_CONTENT_PERCENT = 80.0f;

	/** The pop-up closed (every path: Escape, a button, a click outside, the code): how it closed. */
	public static final WidgetEvent<CloseResult> CLOSE = WidgetEvent.of(Popup.class, "CLOSE");

	protected boolean propertyCloseOutEvent = false;
	/** What Escape (and the close paths that cancel) does instead of closing, null to close. */
	private Runnable cancelAction = null;

	/**
	 * Constructor
	 */
	public Popup() {
		// its content's size (see extentIn), centered
	}

	@JsonProperty("out-click-remove")
	@JacksonXmlProperty(isAttribute = true, localName = "out-click-remove")
	public boolean isCloseOnOutsideClick() {
		return this.propertyCloseOutEvent;
	}

	/**
	 * Whether a position is inside the frame of this pop-up, the part a click does not dismiss.
	 * A pop-up is its own frame; a {@link Dialog}, which fills the window with a veil, answers for
	 * its dialog box.
	 * @param pos the position, in window coordinates
	 * @return true on the frame (its upper bounds excluded)
	 */
	protected boolean isInsideFrame(final Vector2f pos) {
		return pos.x() >= this.origin.x() && pos.x() < this.origin.x() + this.size.x()
				&& pos.y() >= this.origin.y() && pos.y() < this.origin.y() + this.size.y();
	}

	/**
	 * Called when the pop-up closes on a click outside of its frame ({@link #closeOnOutsideClick(boolean)}).
	 * Default: {@link #cancel()}.
	 */
	protected void onOutsideClick() {
		cancel();
	}

	/**
	 * With the close on outside click, a position outside of the frame belongs to the pop-up (it
	 * would belong to nobody otherwise, and the click would be lost).
	 */
	@Override
	public Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		if (this.propertyCloseOutEvent && !isInsideFrame(pos)) {
			return this;
		}
		return super.getWidgetAtPos(pos);
	}

	@Override
	public boolean onEventInput(final EventInput event) {
		if (!this.propertyCloseOutEvent) {
			return false;
		}
		// A click (the first button) that ends outside of the frame: the pointer pressed and released there
		if (event.inputId() != 1 || event.status() != KeyStatus.pressSingle) {
			return false;
		}
		if (isInsideFrame(event.pos())) {
			return false;
		}
		onOutsideClick();
		return true;
	}

	public void setCloseOnOutsideClick(final boolean propertyCloseOutEvent) {
		if (this.propertyCloseOutEvent == propertyCloseOutEvent) {
			return;
		}
		this.propertyCloseOutEvent = propertyCloseOutEvent;
	}

	// ========================================================================
	// Size: the content's, 80 % of the window for a content that grows
	// ========================================================================

	/**
	 * The size of the frame on one axis in the window: the size asked for (fixed, percent of the window), else the
	 * least size of the content, else {@link #GROWING_CONTENT_PERCENT} of the window for a content that grows; within
	 * the least and the largest sizes, never more than the window. A frame is never smaller than its content (a
	 * {@code maxWidth}, or a size asked for, does not cut it): only the window can.
	 * @param frame the widget that is the frame
	 * @param content what the frame holds (null for none)
	 * @param window the size of the window on that axis
	 * @param horizontal the axis: true for the width
	 * @return the size of the frame
	 */
	protected static float frameExtent(final Widget frame, final Widget content, final float window,
			final boolean horizontal) {
		final Vector2f min = frame.getCalculateMinSize();
		final Vector2f max = frame.getCalculateMaxSize();
		// the content's own least size: the one of the frame is lowered by a maximum the application asked for
		final float contentLeast = horizontal ? frame.minSize.x() : frame.minSize.y();
		final float least = Math.max(horizontal ? min.x() : min.y(), contentLeast);
		final float largest = Math.max(least, horizontal ? max.x() : max.y());
		final float percent = horizontal ? frame.getWidthPercent() : frame.getHeightPercent();
		float wanted = least;
		if (percent > 0.0f) {
			wanted = window * percent / 100.0f;
		} else if (content != null && content.isVisible() && content.getGrow() > 0.0f) {
			wanted = window * GROWING_CONTENT_PERCENT / 100.0f;
		}
		return Math.min(window, Math.min(largest, Math.max(least, wanted)));
	}

	/** A pop-up is its own frame: in the window, it takes its content's size (see {@link #frameExtent}). */
	@Override
	public float extentIn(final float slot, final boolean horizontal, final boolean fill) {
		return frameExtent(this, this.subWidget, slot, horizontal);
	}

	/**
	 * Fluent method to set the size of the frame, in logical pixels (kept up to the window).
	 * @param width the width
	 * @param height the height
	 * @return this pop-up for chaining
	 */
	public Popup size(final float width, final float height) {
		setWidth(width);
		setHeight(height);
		return this;
	}

	/**
	 * Fluent method to set the size of the frame in percent of the window.
	 * @param widthPercent the width (0 to 100)
	 * @param heightPercent the height (0 to 100)
	 * @return this pop-up for chaining
	 */
	public Popup sizePercent(final float widthPercent, final float heightPercent) {
		setWidthPercent(widthPercent);
		setHeightPercent(heightPercent);
		return this;
	}

	// ========================================================================
	// Overlay: show, close, cancel
	// ========================================================================

	/**
	 * @return the window this pop-up is shown over, null when it is not shown
	 */
	protected Window getShownWindow() {
		final Widget up = getParentWidget();
		return up instanceof final Window window && window.isPopup(this) ? window : null;
	}

	@Override
	public boolean isShowing() {
		return getShownWindow() != null;
	}

	@Override
	public Popup show() {
		return show(Overlay.currentWindow(this));
	}

	@Override
	public Popup show(final Window window) {
		Overlay.checkWindow(window);
		Overlay.checkNotDestroyed(this);
		final Window shown = getShownWindow();
		if (shown == window) {
			return this;
		}
		if (shown != null) {
			throw new IllegalStateException(getClass().getSimpleName() + " is shown over another window: close() it "
					+ "first");
		}
		onShowing();
		window.addPopup(this);
		onShown();
		return this;
	}

	/** Called before the pop-up is shown (each time): a subclass gets its state ready. */
	protected void onShowing() {}

	/** Called once the pop-up is shown (each time): a subclass gives the focus to one of its widgets. */
	protected void onShown() {}

	@Override
	public void close() {
		close(CloseResult.CANCELLED);
	}

	@Override
	public void close(final CloseResult result) {
		Overlay.checkResult(result);
		// It is out of the window before anything is told: a close() during the broadcast of onClose (a late key, a
		// listener) finds it not shown and does nothing; one after a listener showed it again closes it again.
		final Window window = getShownWindow();
		if (window == null) {
			return;
		}
		window.removePopup(this);
		onClosing(result);
		emit(CLOSE, result);
	}

	/**
	 * Called when the pop-up closes, once it left the window and before the {@link #CLOSE} listeners: a subclass
	 * emits its value (the color, the paths) to its {@code onConfirm} listeners here.
	 * @param result how it closed
	 */
	protected void onClosing(final CloseResult result) {}

	@Override
	public Popup onClose(final Consumer<CloseResult> listener) {
		subscribe(CLOSE, listener);
		return this;
	}

	/**
	 * Cancel, as Escape does (and a click outside with {@link #closeOnOutsideClick(boolean)}, the close and cancel
	 * buttons of a dialog): run the {@link #cancelAction(Runnable) cancel action} when one is set, else
	 * {@link #close()} ({@link CloseResult#CANCELLED}). Nothing when the pop-up is not shown. A subclass that decides
	 * what these do overrides it.
	 */
	public void cancel() {
		if (isDestroyed() || !isShowing()) {
			return;
		}
		final Runnable action = this.cancelAction;
		if (action != null) {
			action.run();
		} else {
			close(CloseResult.CANCELLED);
		}
	}

	/**
	 * Set what Escape (and the other ways to cancel: {@link #cancel()}) does instead of closing.
	 * @param action the action, replacing the closing (it calls {@code close()} itself if it should close, nothing to
	 *     refuse: a loading dialog); null to close again
	 */
	public void setCancelAction(final Runnable action) {
		this.cancelAction = action;
	}

	/**
	 * Fluent method to set what Escape does (an action, not a listener: there is one, the last one set).
	 * @param action the action, replacing the closing (it must close the pop-up if it should close); null to close
	 * @return this pop-up for chaining
	 */
	public Popup cancelAction(final Runnable action) {
		setCancelAction(action);
		return this;
	}

	// ========================================================================
	// Keyboard: Escape cancels
	// ========================================================================

	/**
	 * What Escape does. Default: {@link #cancel()}. A subclass with a state to leave first (a field
	 * being edited, a search to clear) takes the key here and gives it back with {@code cancel()}.
	 * @return true when the key was used
	 */
	protected boolean onEscape() {
		cancel();
		return true;
	}

	/**
	 * What Enter does when no widget of the pop-up used it. Default: nothing ({@link Dialog} presses its primary
	 * button).
	 * @return true when the pop-up uses Enter
	 */
	protected boolean usesEnter() {
		return false;
	}

	/** Enter, when {@link #usesEnter()}: the pop-up's own action. */
	protected void onEnter() {}

	private static boolean isKey(final EventEntry event, final char key) {
		return event.type() == KeyKeyboard.CHARACTER && event.status() == KeyStatus.down
				&& event.getChar() != null && event.getChar() == key;
	}

	private static boolean isEnter(final EventEntry event) {
		return event.isEnter();
	}

	/**
	 * Escape (and Enter for a pop-up that uses it) of the pop-up. A key reaches the widget that has the focus through
	 * its parents, the outermost first: the pop-up would see Enter before a {@link TextField} that validates with it,
	 * Escape before a widget that leaves its own state with it. So these keys (a real press: an auto-repeat is for the
	 * widgets, it must not confirm a dialog again or close the ones below) are offered first to the focused widget
	 * and the widgets around it up to the pop-up, the closest first, once; only a key none of them used is the
	 * pop-up's: Escape cancels ({@link #onEscape()}), Enter runs {@link #onEnter()}. A pop-up that is not shown takes
	 * no key.
	 */
	@Override
	public boolean systemEventEntry(final EntrySystem event) {
		if (isDestroyed() || !isShowing()) {
			return false;
		}
		final EventEntry entry = event.event();
		final boolean escape = isKey(entry, (char) 0x1B);
		final boolean enter = usesEnter() && isEnter(entry);
		if (entry.repeat() || !(escape || enter)) {
			return super.systemEventEntry(event);
		}
		final Widget up = getParentWidget();
		if (up != null && up.systemEventEntry(event)) {
			return true;
		}
		if (!offerToFocusedWidget(entry) && !isDisabled()) {
			if (escape) {
				onEscape();
			} else {
				onEnter();
			}
		}
		// every widget of the chain had its turn: the key is not offered a second time
		return true;
	}

	private boolean offerToFocusedWidget(final EventEntry event) {
		// the widgets from the focused one up to this pop-up; none when the focus is elsewhere
		final List<Widget> path = new ArrayList<>();
		Widget widget = getWidgetManager().focusGet();
		while (widget != null && widget != this) {
			path.add(widget);
			widget = widget.getParentWidget();
		}
		if (widget == null) {
			return false;
		}
		for (final Widget it : path) {
			if (!it.isDisabled() && it.onEventEntry(event)) {
				return true;
			}
		}
		return false;
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new Popup.
	 * @return a new Popup
	 */
	public static Popup create() {
		return new Popup();
	}

	/**
	 * Fluent method to set close on outside click.
	 * @param closeOnOutside true to close when clicking outside
	 * @return this popup for chaining
	 */
	public Popup closeOnOutsideClick(final boolean closeOnOutside) {
		setCloseOnOutsideClick(closeOnOutside);
		return this;
	}

	/**
	 * Fluent method to set the content widget.
	 * @param widget the widget to display in popup
	 * @return this popup for chaining
	 */
	public Popup content(final Widget widget) {
		setSubWidget(widget);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Box
	@Override
	public Popup borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public Popup borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public Popup background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public Popup border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Popup cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public Popup padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Popup padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public Popup padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public Popup margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Popup margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public Popup margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from SingleContainer
	@Override
	public Popup child(final Widget widget) {
		super.child(widget);
		return this;
	}

	// from Widget
	@Override
	public Popup onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Popup onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Popup tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Popup tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Popup shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Popup visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Popup grow() {
		super.grow();
		return this;
	}

	@Override
	public Popup grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Popup stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Popup stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Popup align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Popup minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Popup minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Popup minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Popup maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Popup maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Popup maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Popup width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Popup height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Popup widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Popup heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Popup clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Popup clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Popup focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Popup tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Popup style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Popup disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
