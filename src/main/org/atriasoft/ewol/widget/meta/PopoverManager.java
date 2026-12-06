package org.atriasoft.ewol.widget.meta;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.WidgetManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * Manages popovers in a dedicated layer, separate from the popup stack.
 *
 * <p>This avoids the GUI shift caused by pushing popovers onto the popup stack
 * (which triggers a full layout recalculation). Popovers manage their own
 * layout and rendering, similar to how the notification manager handles toasts.</p>
 *
 * <p>Layer order (bottom to top):</p>
 * <ol>
 *   <li>Main widget tree</li>
 *   <li>Popup stack (SelectPopup, FileChooser, etc.)</li>
 *   <li><b>Popover layer (this manager)</b></li>
 *   <li>Toast notifications</li>
 * </ol>
 */
public class PopoverManager {
	private static final Logger LOGGER = LoggerFactory.getLogger(PopoverManager.class);

	private final List<Popover> activePopovers = new CopyOnWriteArrayList<>();
	private Vector2f windowSize = Vector2f.ZERO;

	/**
	 * Add a popover to the layer and lay it out.
	 */
	public void show(final Popover popover) {
		if (popover == null) {
			return;
		}
		this.activePopovers.add(popover);
		layoutPopover(popover);
		markGlobalRedraw();
		OverlayMotion.opened(popover, popover, null, OverlayMotion.Layer.POPOVER,
				prop -> WidgetInternals.systemDraw(popover, prop));
		LOGGER.debug("Popover shown (active={})", this.activePopovers.size());
	}

	/**
	 * Whether a popover is in the layer (shown over its window).
	 * @param popover the popover
	 * @return true when it is shown here
	 */
	public boolean contains(final Popover popover) {
		return popover != null && this.activePopovers.contains(popover);
	}

	/**
	 * Remove a popover from the layer.
	 */
	public void remove(final Popover popover) {
		if (this.activePopovers.remove(popover)) {
			markGlobalRedraw();
			OverlayMotion.closed(popover, popover, null, OverlayMotion.Layer.POPOVER,
					prop -> WidgetInternals.systemDraw(popover, prop));
			LOGGER.debug("Popover removed (active={})", this.activePopovers.size());
		}
	}

	/**
	 * Remove all active popovers.
	 */
	public void removeAll() {
		// each one closes (CANCELLED): its owner (a PopoverTrigger) and its listeners know it is gone
		for (final Popover popover : List.copyOf(this.activePopovers)) {
			popover.close();
		}
		if (!this.activePopovers.isEmpty()) {
			this.activePopovers.clear();
			markGlobalRedraw();
		}
	}

	/**
	 * Close the popover on top (Escape). A tooltip (a popover managed by a trigger) is closed and the key
	 * goes on: the first Escape is meant for the dialog, menu or entry the user is in, not for a tooltip
	 * that came by itself. A popover shown by the application takes the key.
	 * @return true when the key is used
	 */
	public boolean closeTopmostByKey() {
		if (this.activePopovers.isEmpty()) {
			return false;
		}
		final Popover top = this.activePopovers.get(this.activePopovers.size() - 1);
		top.closeByKey();
		return !top.isManaged();
	}

	/**
	 * @return the popovers shown, the one on top last (a copy: it does not change with the layer)
	 */
	public List<Popover> getActivePopovers() {
		return List.copyOf(this.activePopovers);
	}

	public boolean hasActivePopovers() {
		return !this.activePopovers.isEmpty();
	}

	// -- Layout --

	/**
	 * Called by Window when the window size changes.
	 */
	public void onWindowChangeSize(final Vector2f windowSize) {
		this.windowSize = windowSize;
		for (final Popover popover : this.activePopovers) {
			layoutPopover(popover);
		}
	}

	private void layoutPopover(final Popover popover) {
		if (this.windowSize.equals(Vector2f.ZERO)) {
			return;
		}
		WidgetInternals.measure(popover);
		WidgetInternals.setSize(popover, this.windowSize);
		WidgetInternals.setOrigin(popover, Vector2f.ZERO);
		WidgetInternals.onLayout(popover);
	}

	// -- Rendering --

	public void onRegenerateDisplay() {
		for (final Popover popover : this.activePopovers) {
			WidgetInternals.systemRegenerateDisplay(popover);
		}
	}

	public void onDraw(final DrawProperty displayProp) {
		for (final Popover popover : this.activePopovers) {
			OverlayMotion.draw(popover, displayProp, prop -> WidgetInternals.systemDraw(popover, prop));
		}
	}

	// -- Event routing --

	/**
	 * Check if a popover is at the given position. Returns the topmost
	 * popover's widget (or the popover itself for event handling).
	 */
	public Widget getWidgetAtPos(final Vector2f pos) {
		// Check in reverse order (last = topmost)
		final List<Popover> snapshot = List.copyOf(this.activePopovers);
		for (int i = snapshot.size() - 1; i >= 0; i--) {
			final Popover popover = snapshot.get(i);
			final Widget w = WidgetInternals.getWidgetAtPos(popover, pos);
			if (w != null) {
				return w;
			}
		}
		return null;
	}

	private void markGlobalRedraw() {
		final WidgetManager wm = Ewol.getContext().getWidgetManager();
		if (wm != null) {
			wm.markDrawingIsNeeded();
		}
	}
}
