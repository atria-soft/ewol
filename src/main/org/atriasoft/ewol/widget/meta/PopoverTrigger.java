package org.atriasoft.ewol.widget.meta;

import java.util.function.Supplier;

import org.atriasoft.esignal.Connection;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.EventTime;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.SingleContainer;
import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A transparent wrapper widget that shows a {@link Popover} when the user
 * hovers over the child widget for a configurable delay.
 *
 * <p>PopoverTrigger extends {@link SingleContainer} so it is invisible in the
 * widget tree — the child widget is laid out exactly as if PopoverTrigger
 * were not there. Events pass through to the child normally.</p>
 *
 * <p>The popover opens when the mouse rests on the child, or at once when the child gets the keyboard
 * focus (while the mouse is not on it). It closes when the mouse has left both the child and the
 * popover for a short while, when the child loses the focus that opened it, or on Escape.</p>
 *
 * <pre>{@code
 * PopoverTrigger.create(Label.create("What is a seed?"))
 *         .popoverContent(() -> Label.create("The number the map is generated from."))   // built at each opening
 *         .hoverDelay(0.2f)
 *         .position(PopoverPosition.RIGHT);
 * }</pre>
 */
public final class PopoverTrigger extends SingleContainer {
	private static final Logger LOGGER = LoggerFactory.getLogger(PopoverTrigger.class);

	// Configuration — factory creates fresh content for each popover cycle
	private Supplier<Widget> popoverContentFactory;
	private PopoverPosition preferredPosition = PopoverPosition.AUTO;
	private float hoverDelaySeconds = 0.2f;
	private Color popoverColor;
	private Color popoverBorderColor;
	private boolean followMouseEnabled = false;

	// Hover state
	private boolean mouseHover = false;
	private float hoverElapsed = 0.0f;
	private Vector2f lastMousePos = Vector2f.ZERO;

	// Timer
	private Connection periodicConnection;

	// Once the popover is open, the pointer is polled: the popover receives no mouse event, so
	// nothing else tells that the mouse left both the trigger and the popover.
	private Connection watchConnection;
	private float idleElapsed = 0.0f;
	/** How long the pointer may be outside the trigger and the popover before it closes. */
	static final float CLOSE_GRACE_SECONDS = 0.15f;

	// The popover was opened by the keyboard focus on the content: it stays open as long as it has it
	private boolean focusHeld = false;

	// Active popover
	private Popover currentPopover;
	private Subscription dismissSubscription;

	public PopoverTrigger() {
	}

	public PopoverTrigger(final Widget child) {
		setContent(child);
	}

	// ========================================================================
	// Properties
	// ========================================================================

	public float getHoverDelaySeconds() {
		return this.hoverDelaySeconds;
	}

	public void setHoverDelaySeconds(final float hoverDelaySeconds) {
		this.hoverDelaySeconds = hoverDelaySeconds;
	}

	public PopoverPosition getPreferredPosition() {
		return this.preferredPosition;
	}

	public void setPreferredPosition(final PopoverPosition position) {
		this.preferredPosition = position;
	}

	// ========================================================================
	// Event handling — observe hover, don't consume
	// ========================================================================

	/**
	 * Intercept events as they bubble up from the child widget.
	 * We observe hover state but never consume the event.
	 */
	@Override
	protected boolean systemEventInput(final InputSystem event) {
		observeHoverEvent(event.event());
		return super.systemEventInput(event);
	}

	/**
	 * Observe mouse movement to detect hover enter/leave.
	 * Follows the same pattern as {@link org.atriasoft.ewol.widget.Button}.
	 */
	private void observeHoverEvent(final EventInput event) {
		final Vector2f relPos = relativePosition(event.pos());
		final boolean over = isInsideTrigger(relPos);

		// Handle cursor leave from a child widget.
		// The InputManager sends 'leave' when the mouse exits the bounds of the
		// *target* widget (a child Label/Button), not the trigger itself.
		// Only close if the mouse is truly outside both the trigger AND the popover.
		if (event.status() == KeyStatus.leave) {
			if (this.mouseHover) {
				// Still inside the trigger area? Keep the popover open.
				if (over) {
					return;
				}
				// An open popover is closed by the pointer watch, after a short delay: the mouse
				// may be on its way to the popover.
				if (this.currentPopover != null) {
					LOGGER.debug("PopoverTrigger[{}]: mouse LEAVE trigger, popover open", getUid());
					startWatch();
					return;
				}
				LOGGER.debug("PopoverTrigger[{}]: mouse LEAVE", getUid());
				this.mouseHover = false;
				cancelHover();
			}
			return;
		}

		// Mouse movement (inputId == 0 means cursor movement without button)
		if (event.inputId() == 0) {
			this.lastMousePos = event.pos();
			if (over && !this.mouseHover) {
				LOGGER.debug("PopoverTrigger[{}]: mouse ENTER, starting {}s timer", getUid(), this.hoverDelaySeconds);
				this.mouseHover = true;
				// the mouse takes over from the focus: the popover closes when the mouse leaves
				this.focusHeld = false;
				startHoverTimer();
			} else if (!over && this.mouseHover) {
				LOGGER.debug("PopoverTrigger[{}]: mouse EXIT (no longer inside)", getUid());
				if (this.currentPopover != null) {
					startWatch();
				} else {
					this.mouseHover = false;
					cancelHover();
				}
			} else if (over && this.followMouseEnabled && this.currentPopover != null) {
				// Follow-mouse mode: fast relocation without full relayout
				this.currentPopover.relocateToAnchor(event.pos());
			}
		}
	}

	private boolean isInsideTrigger(final Vector2f relPos) {
		return relPos.x() >= 0 && relPos.y() >= 0
				&& relPos.x() <= this.size.x() && relPos.y() <= this.size.y();
	}

	// ========================================================================
	// Timer — periodic call for hover delay
	// ========================================================================

	private void startHoverTimer() {
		this.hoverElapsed = 0.0f;
		if (this.periodicConnection == null || !this.periodicConnection.isConnected()) {
			this.periodicConnection = UiLoop.FRAME.connect(this::onPeriodicCall);
		}
	}

	private void onPeriodicCall(final EventTime event) {
		this.hoverElapsed += event.getTimeDeltaCallSecond();
		if (this.hoverElapsed >= this.hoverDelaySeconds) {
			stopPeriodicCall();
			showPopover();
		}
	}

	private void stopPeriodicCall() {
		if (this.periodicConnection != null) {
			this.periodicConnection.close();
			this.periodicConnection = null;
		}
	}

	private void cancelHover() {
		stopPeriodicCall();
		// the focus on the content keeps it open
		if (!this.focusHeld) {
			closePopover();
		}
	}

	// ========================================================================
	// Pointer watch — closes the open popover when the mouse left it
	// ========================================================================

	private void startWatch() {
		this.idleElapsed = 0.0f;
		if (this.watchConnection == null || !this.watchConnection.isConnected()) {
			this.watchConnection = UiLoop.FRAME.connect(this::onWatchCall);
		}
	}

	private void stopWatch() {
		if (this.watchConnection != null) {
			this.watchConnection.close();
			this.watchConnection = null;
		}
	}

	private void onWatchCall(final EventTime event) {
		final Vector2f pointer = Ewol.getContext().getMousePosition();
		if (pointer != null) {
			watchPointer(pointer, event.getTimeDeltaCallSecond());
		}
	}

	/**
	 * One step of the pointer watch: the popover closes once the pointer has been outside both the
	 * trigger and the popover for {@link #CLOSE_GRACE_SECONDS}, unless the content has the focus.
	 * @param pointer the position of the mouse in the window
	 * @param deltaSeconds the time since the previous step
	 */
	void watchPointer(final Vector2f pointer, final float deltaSeconds) {
		if (this.currentPopover == null) {
			stopWatch();
			return;
		}
		if (isDisposed()) {
			releasePopover();
			return;
		}
		if (this.focusHeld || isInsideTrigger(relativePosition(pointer))
				|| this.currentPopover.isInsideHoverZone(pointer)) {
			this.idleElapsed = 0.0f;
			return;
		}
		this.idleElapsed += deltaSeconds;
		if (this.idleElapsed >= CLOSE_GRACE_SECONDS) {
			LOGGER.debug("PopoverTrigger[{}]: pointer left the trigger and the popover, closing", getUid());
			this.mouseHover = false;
			closePopover();
		}
	}

	// ========================================================================
	// Keyboard focus — the popover opens when the content gets it
	// ========================================================================

	/**
	 * Only a focus given on behalf of the keyboard ({@link Widget#requestFocus(FocusCause.KEYBOARD)}) opens the
	 * popover: not one given by code (a select that takes it back when its list closes, the first widget
	 * of a dialog) or by a click.
	 */
	@Override
	protected void onDescendantFocusChange(final Widget widget, final boolean focused) {
		if (focused) {
			// With the mouse on the trigger, the hover delay decides
			if (getWidgetManager().isKeyboardFocusChange() && !this.mouseHover && this.currentPopover == null
					&& this.popoverContentFactory != null) {
				showPopover();
				this.focusHeld = this.currentPopover != null;
			}
		} else if (this.focusHeld) {
			this.focusHeld = false;
			if (!this.mouseHover) {
				closePopover();
			}
		}
	}

	// ========================================================================
	// Detached or destroyed: nothing may stay behind
	// ========================================================================

	@Override
	protected void removeParent() {
		releasePopover();
		super.removeParent();
	}

	@Override
	protected void onDispose() {
		releasePopover();
		super.onDispose();
	}

	/** Stop the timers and close the popover: the trigger is out of the tree. */
	private void releasePopover() {
		stopPeriodicCall();
		stopWatch();
		this.mouseHover = false;
		this.focusHeld = false;
		if (this.currentPopover != null) {
			closePopover();
		}
	}

	// ========================================================================
	// Popover lifecycle
	// ========================================================================

	private void showPopover() {
		if (this.popoverContentFactory == null) {
			return;
		}
		if (this.currentPopover != null) {
			return; // already showing
		}
		final Window window = getWindow();
		if (window == null) {
			return; // not in a window: nothing to show over
		}

		final Widget content = this.popoverContentFactory.get();
		if (content == null) {
			throw new IllegalStateException("PopoverTrigger.popoverContent(factory): the factory returned null for the popover of this trigger; "
					+ "return the widget to show in the popover (a new one each time the popover opens)");
		}
		final Popover popover = Popover.create()
				.content(content)
				.position(this.preferredPosition)
				.closeOnOutsideClick(false)
				.closeOnHoverLeave(false)
				.managed(true);

		// Anchor to mouse position or widget position
		if (this.followMouseEnabled) {
			popover.anchor(this.lastMousePos);
		} else {
			popover.anchor(getOrigin(), getSize());
		}

		if (this.popoverColor != null) {
			popover.color(this.popoverColor);
		}
		if (this.popoverBorderColor != null) {
			popover.borderColor(this.popoverBorderColor);
		}

		this.currentPopover = popover;
		this.dismissSubscription = popover.subscribe(Popover.CLOSE,
				(final CloseResult result) -> onPopoverDismissed());
		popover.show(window);
		startWatch();
		LOGGER.debug("Popover shown for trigger {}", getUid());
	}

	private void closePopover() {
		if (this.currentPopover != null) {
			this.currentPopover.close();
			// onPopoverDismissed is called by its CLOSE event
		}
	}

	private void onPopoverDismissed() {
		// Closed with Escape while the mouse is still on the trigger: it does not open again until
		// the mouse left it
		final boolean byKey = this.currentPopover != null && this.currentPopover.isClosedByKey();
		this.currentPopover = null;
		this.focusHeld = false;
		if (!byKey) {
			this.mouseHover = false;
		}
		stopWatch();
		if (this.dismissSubscription != null) {
			this.dismissSubscription.unsubscribe();
			this.dismissSubscription = null;
		}
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	public static PopoverTrigger create() {
		return new PopoverTrigger();
	}

	public static PopoverTrigger create(final Widget child) {
		return new PopoverTrigger(child);
	}

	/**
	 * Set a factory that creates fresh popover content each time the popover is shown.
	 * A new widget is created for each show cycle to avoid stale internal state.
	 */
	public PopoverTrigger popoverContent(final Supplier<Widget> factory) {
		this.popoverContentFactory = factory;
		return this;
	}

	public PopoverTrigger hoverDelay(final float seconds) {
		this.hoverDelaySeconds = seconds;
		return this;
	}

	public PopoverTrigger position(final PopoverPosition position) {
		this.preferredPosition = position;
		return this;
	}

	public PopoverTrigger popoverColor(final Color color) {
		this.popoverColor = color;
		return this;
	}

	public PopoverTrigger popoverBorderColor(final Color color) {
		this.popoverBorderColor = color;
		return this;
	}

	/**
	 * Enable follow-mouse mode: the popover tracks the cursor position
	 * instead of anchoring on the widget.
	 */
	public PopoverTrigger followMouse(final boolean follow) {
		this.followMouseEnabled = follow;
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from SingleContainer
	@Override
	public PopoverTrigger content(final Widget widget) {
		super.content(widget);
		return this;
	}

	// from Widget
	@Override
	public PopoverTrigger onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public PopoverTrigger onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public PopoverTrigger id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public PopoverTrigger tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public PopoverTrigger tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public PopoverTrigger shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public PopoverTrigger visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public PopoverTrigger grow() {
		super.grow();
		return this;
	}

	@Override
	public PopoverTrigger grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public PopoverTrigger stretch() {
		super.stretch();
		return this;
	}

	@Override
	public PopoverTrigger stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public PopoverTrigger align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public PopoverTrigger minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public PopoverTrigger minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public PopoverTrigger minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public PopoverTrigger maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public PopoverTrigger maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public PopoverTrigger maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public PopoverTrigger width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public PopoverTrigger height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public PopoverTrigger widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public PopoverTrigger heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public PopoverTrigger clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public PopoverTrigger clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public PopoverTrigger focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public PopoverTrigger tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public PopoverTrigger style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public PopoverTrigger disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public PopoverTrigger cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
