/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingImage;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.context.Cursor;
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
 *
 * <p>Placement: the frame is centered by default. {@link #placement(Alignment)} anchors it (a corner, a side) and
 * {@link #windowMargin(float)} keeps a margin between it and the edges of the window; both hold when the window is
 * resized, and come from the theme (the {@code placement} and {@code window-margin} keys of the style) when the code
 * sets none. A percent of the window ({@code sizePercent(97, 80)}) is cut to the room the margin leaves, but never
 * under the least size of the content: on a window too small for both, the margin shrinks first (down to nothing),
 * and only the window cuts the frame.</p>
 */
public class Popup extends Box implements Overlay {
	/** The part of the window a content that grows takes, in percent. */
	public static final float GROWING_CONTENT_PERCENT = 80.0f;

	/** The pop-up closed (every path: Escape, a button, a click outside, the code): how it closed. */
	public static final WidgetEvent<CloseResult> CLOSE = WidgetEvent.of(Popup.class, "CLOSE");

	private boolean propertyCloseOutEvent = false;
	/** What Escape (and the close paths that cancel) does instead of closing, null to close. */
	private Runnable cancelAction = null;

	/**
	 * Constructor
	 */
	public Popup() {
		// its content's size (see extentIn), centered
	}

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
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		if (this.propertyCloseOutEvent && !isInsideFrame(pos)) {
			return this;
		}
		return super.getWidgetAtPos(pos);
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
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
	 * the least and the largest sizes, cut to the room the margin leaves, never more than the window. A frame is never
	 * smaller than its content (a {@code maxWidth}, a size asked for, or the room left by the margin does not cut it):
	 * only the window can, and the margin gives way ({@link #frameOriginIn}).
	 * @param frame the widget that is the frame
	 * @param content what the frame holds (null for none)
	 * @param window the size of the window on that axis
	 * @param room the room the margin to the edges leaves on that axis (the window less the margin): the frame is cut
	 *            to it, but never under its least size
	 * @param horizontal the axis: true for the width
	 * @return the size of the frame
	 */
	protected static float frameExtent(final Widget frame, final Widget content, final float window, final float room,
			final boolean horizontal) {
		final Vector2f min = frame.getMeasuredMinSize();
		final Vector2f max = frame.getMeasuredMaxSize();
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
		final float cut = Math.min(room, Math.min(largest, Math.max(least, wanted)));
		return Math.min(window, Math.max(least, cut));
	}

	/** A pop-up is its own frame: in the window, it takes its content's size (see {@link #frameExtent}). */
	@Override
	float extentIn(final float slot, final boolean horizontal, final boolean fill) {
		return frameExtent(this, this.subWidget, slot, slot, horizontal);
	}

	// ========================================================================
	// Placement: the anchor in the window and the margin kept to its edges
	// ========================================================================

	/** The theme key (a word: {@code center}, {@code top-left}, {@code bottom-right}...) of the placement. */
	public static final String PLACEMENT_KEY = "placement";
	/** The theme key (insets) of the margin kept between the frame and the edges of the window. */
	public static final String WINDOW_MARGIN_KEY = "window-margin";

	/** The margin kept to the edges of the window, in logical pixels; null: the theme's {@code window-margin}. */
	private Insets propertyWindowMargin = null;

	/**
	 * Where the frame sits in the window: the one set ({@link #setPlacement(Alignment)}, which is the same as
	 * {@code align}), else the {@code placement} of the style (the {@code Popup} or {@code Dialog} style, or the one
	 * given with {@code style(...)}), else {@link Alignment#CENTER}.
	 * @return the anchor of the frame, never null
	 */
	public Alignment getPlacement() {
		final Alignment own = getAlign();
		if (own != null) {
			return own;
		}
		final String word = getStyle().text(PLACEMENT_KEY, StyleState.NORMAL, "center");
		for (final Alignment it : Alignment.values()) {
			if (it.name().toLowerCase(Locale.ROOT).replace('_', '-').equals(word.trim().toLowerCase(Locale.ROOT))) {
				return it;
			}
		}
		return Alignment.CENTER;
	}

	/**
	 * Set where the frame sits in the window: a corner, a side, or the center (the default). The frame keeps its size
	 * and stays against that anchor when the window is resized. It is the {@code align} of the pop-up: both set the
	 * same value.
	 * @param placement the anchor, null for the one of the theme (the center by default)
	 */
	public void setPlacement(final Alignment placement) {
		setAlign(placement);
	}

	/**
	 * Fluent method to set where the frame sits in the window.
	 * @param placement the anchor ({@link Alignment#BOTTOM_RIGHT}: the corner, {@link Alignment#CENTER}: the default)
	 * @return this pop-up for chaining
	 */
	public Popup placement(final Alignment placement) {
		setPlacement(placement);
		return this;
	}

	/**
	 * The margin kept between the frame and the edges of the window, in logical pixels: the one set, else the
	 * {@code window-margin} of the style, else none.
	 * @return the margin of each side
	 */
	public Insets getWindowMargin() {
		if (this.propertyWindowMargin != null) {
			return this.propertyWindowMargin;
		}
		return getStyle().insets(WINDOW_MARGIN_KEY, StyleState.NORMAL, new Insets(0.0f, 0.0f, 0.0f, 0.0f));
	}

	/**
	 * Set the margin kept between the frame and the edges of the window. The frame never goes into it (a size asked for
	 * is cut to the room that is left), and it is kept when the window is resized. It is not the {@code margin} of the
	 * box: that one is the room the frame keeps around itself in its parent.
	 * @param margin the margin of each side in logical pixels, null for the theme's again
	 */
	public void setWindowMargin(final Insets margin) {
		if (this.propertyWindowMargin == margin || this.propertyWindowMargin != null && this.propertyWindowMargin.equals(margin)) {
			return;
		}
		this.propertyWindowMargin = margin;
		onLayoutPropertyChange();
	}

	/**
	 * Fluent method to set the same margin to the edges of the window on the four sides.
	 * @param margin the margin in logical pixels
	 * @return this pop-up for chaining
	 */
	public Popup windowMargin(final float margin) {
		setWindowMargin(new Insets(margin, margin, margin, margin));
		return this;
	}

	/**
	 * Fluent method to set the margin to the edges of the window.
	 * @param vertical the margin to the top and bottom edges in logical pixels
	 * @param horizontal the margin to the left and right edges in logical pixels
	 * @return this pop-up for chaining
	 */
	public Popup windowMargin(final float vertical, final float horizontal) {
		setWindowMargin(new Insets(vertical, horizontal, vertical, horizontal));
		return this;
	}

	/**
	 * Fluent method to set the margin to the edges of the window, side by side.
	 * @param top the margin to the top edge in logical pixels
	 * @param right the margin to the right edge in logical pixels
	 * @param bottom the margin to the bottom edge in logical pixels
	 * @param left the margin to the left edge in logical pixels
	 * @return this pop-up for chaining
	 */
	public Popup windowMargin(final float top, final float right, final float bottom, final float left) {
		setWindowMargin(new Insets(top, right, bottom, left));
		return this;
	}

	/**
	 * The room the frame may take in a slot (the window): the slot less the margin to its edges, never negative, in
	 * whole pixels (the room is floored: a fractional scale must not push a frame a pixel into the margin).
	 * @param slot the size of the slot, in pixels of the screen
	 * @return the room, in pixels of the screen
	 */
	final Vector2f roomIn(final Vector2f slot) {
		final Insets gap = px(getWindowMargin());
		return new Vector2f((float) Math.floor(Math.max(0.0f, slot.x() - gap.left() - gap.right())),
				(float) Math.floor(Math.max(0.0f, slot.y() - gap.top() - gap.bottom())));
	}

	/**
	 * The margin on one axis that is kept for a frame: the margin asked for, shrunk (both sides together, in the same
	 * proportion) when the frame, which is never cut below its least size, leaves less room than that in the slot.
	 * @param before the margin before the frame (left, or bottom)
	 * @param after the margin after the frame (right, or top)
	 * @param slot the size of the slot on that axis
	 * @param frame the size of the frame on that axis
	 * @return the margin before the frame and the margin after it
	 */
	private static float[] keptMargin(final float before, final float after, final float slot, final float frame) {
		final float asked = before + after;
		final float free = Math.max(0.0f, slot - frame);
		if (asked <= free || asked <= 0.0f) {
			return new float[] { before, after };
		}
		final float scale = free / asked;
		return new float[] { before * scale, after * scale };
	}

	/**
	 * Where a frame of a given size starts in a slot: against the anchor, in the room left by the margin. A frame that
	 * the margin would squeeze under its least size keeps that size: the margin gives way first.
	 * @param slotOrigin the bottom left corner of the slot
	 * @param slot the size of the slot
	 * @param frame the size of the frame
	 * @return the bottom left corner of the frame, in whole pixels
	 */
	final Vector2f frameOriginIn(final Vector2f slotOrigin, final Vector2f slot, final Vector2f frame) {
		final Insets gap = px(getWindowMargin());
		final float[] horizontal = keptMargin(gap.left(), gap.right(), slot.x(), frame.x());
		final float[] vertical = keptMargin(gap.bottom(), gap.top(), slot.y(), frame.y());
		final Vector2f room = new Vector2f(Math.max(0.0f, slot.x() - horizontal[0] - horizontal[1]),
				Math.max(0.0f, slot.y() - vertical[0] - vertical[1]));
		final Vector2f shift = getPlacement().offset(room.less(frame));
		return slotOrigin.add(new Vector2f(horizontal[0], vertical[0])).add(shift).clipInteger();
	}

	/** Whether this pop-up is the frame itself (a {@link Dialog} fills the window with a veil and places a frame in it). */
	boolean isOwnFrame() {
		return true;
	}

	/** The widget that is the visible frame: this pop-up, or the frame box of a {@link Dialog}. */
	Widget frameWidget() {
		return this;
	}

	// ========================================================================
	// Backdrop: the window under the veil, blurred
	// ========================================================================

	/** The theme key (a number, in logical pixels, 0: none) of the blur of the window under the veil. */
	public static final String BACKDROP_BLUR_KEY = "backdrop-blur";

	/** The blurred window drawn under the veil, null when there is none. */
	private CompositingImage backdropDraw = null;
	/** The image was set in this frame: it reaches the graphic card at the next one, drawn from then on. */
	private boolean backdropPending = false;
	/** The graphic card has had a texture of the image: a new image replaces it with no frame of plain veil. */
	private boolean backdropSent = false;

	/**
	 * The blur of the window under the veil: the {@code backdrop-blur} of the style, in pixels of the screen; 0 for a
	 * pop-up that is its own frame (it has no veil to blur under).
	 * @return the spread of the blur, 0 for none
	 */
	float backdropBlur() {
		if (isOwnFrame()) {
			return 0.0f;
		}
		return px(Math.max(0.0f, getStyle().number(BACKDROP_BLUR_KEY, StyleState.NORMAL, 0.0f)));
	}

	/**
	 * Set the image drawn under the veil, stretched over the window; it fades with the veil when the pop-up opens or
	 * closes.
	 * @param image the blurred window, top row first; null to drop it (the plain veil)
	 * @param windowSize the size of the window, in pixels of the screen
	 */
	void setBackdrop(final BufferedImage image, final Vector2f windowSize) {
		if (image == null) {
			if (this.backdropDraw != null) {
				this.backdropDraw.release();
				this.backdropDraw = null;
			}
			this.backdropPending = false;
			this.backdropSent = false;
			return;
		}
		if (this.backdropDraw == null || this.backdropDraw.isReleased()) {
			this.backdropDraw = new CompositingImage();
			this.backdropSent = false;
		}
		this.backdropDraw.setSource(image);
		fitBackdrop(windowSize);
		// only a first image waits a frame for the graphic card: a new one over a sent texture is drawn at once
		this.backdropPending = !this.backdropSent;
	}

	/**
	 * Stretch the image over the window and put it at the origin of the veil again (the window was resized: the image
	 * stays, stretched, until a new one comes).
	 * @param windowSize the size of the window, in pixels of the screen
	 */
	void fitBackdrop(final Vector2f windowSize) {
		if (this.backdropDraw == null) {
			return;
		}
		this.backdropDraw.clear();
		this.backdropDraw.setPos(new Vector2f(-getOrigin().x(), -getOrigin().y()));
		this.backdropDraw.print(windowSize);
		this.backdropDraw.flush();
	}

	/** @return whether the image waits for the graphic card, the plain veil being drawn (the tests) */
	boolean backdropWaits() {
		return this.backdropPending;
	}

	/** @return whether an image is drawn under the veil (the tests) */
	boolean hasBackdrop() {
		return this.backdropDraw != null;
	}

	@Override
	protected void onDrawBox() {
		if (this.backdropDraw != null) {
			if (this.backdropPending) {
				// not on the graphic card before the next frame: the plain veil this once
				this.backdropPending = false;
				this.backdropSent = true;
			} else {
				this.backdropDraw.draw(true);
			}
		}
		super.onDrawBox();
	}

	/**
	 * A pop-up is its own frame: it takes its size ({@link #frameExtent}) within the room the margin leaves in the
	 * window, and sits against its {@link #getPlacement() anchor}.
	 */
	@Override
	protected void layoutInSlot(final Vector2f slotOrigin, final Vector2f slotSize, final boolean fillX,
			final boolean fillY, final Alignment inherited) {
		if (!isOwnFrame()) {
			super.layoutInSlot(slotOrigin, slotSize, fillX, fillY, inherited);
			return;
		}
		final Vector2f room = roomIn(slotSize);
		final Vector2f size = new Vector2f(wholePixels(frameExtent(this, this.subWidget, slotSize.x(), room.x(), true)),
				wholePixels(frameExtent(this, this.subWidget, slotSize.y(), room.y(), false)));
		setOrigin(frameOriginIn(slotOrigin, slotSize, size));
		setSize(size);
		LayoutPass.place(this);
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
		window.addPopup(this, false);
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
		if (isDisposed() || !isShowing()) {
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
	protected boolean systemEventEntry(final EntrySystem event) {
		if (isDisposed() || !isShowing()) {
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
		setContent(widget);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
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
	public Popup transition(final String css) {
		super.transition(css);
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
	public Popup id(final String id) {
		super.id(id);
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

	@Override
	public Popup cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
