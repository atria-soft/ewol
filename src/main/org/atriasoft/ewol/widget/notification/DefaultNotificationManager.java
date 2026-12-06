package org.atriasoft.ewol.widget.notification;

import org.atriasoft.ewol.internal.WidgetInternals;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.atriasoft.esignal.Connection;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.event.EventTime;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.WidgetManager;
import org.atriasoft.ewol.widget.Alignment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Default notification manager implementation.
 * Manages toast lifecycle, stacking, timeouts, and rendering.
 */
public class DefaultNotificationManager extends NotificationManager {
	private static final Logger LOGGER = LoggerFactory.getLogger(DefaultNotificationManager.class);

	private final List<ToastEntry> activeToasts = new CopyOnWriteArrayList<>();
	private Vector2f windowSize = Vector2f.ZERO;
	private Connection periodicConnection;

	private static class ToastEntry {
		final Toast toast;
		Vector2f origin = Vector2f.ZERO;
		Vector2f size = Vector2f.ZERO;
		// the visible card, without the margin of its shadow: it alone takes the clicks
		Vector2f frameOrigin = Vector2f.ZERO;
		Vector2f frameSize = Vector2f.ZERO;
		// in the visible range once: it opened (its sound, its animation); a toast queued behind is not shown yet
		boolean shown = false;

		ToastEntry(final Toast toast) {
			this.toast = toast;
		}
	}

	public DefaultNotificationManager() {
		super();
	}

	public DefaultNotificationManager(final ToastConfig config) {
		super(config);
	}

	// -- Showing, removing --

	@Override
	public void show(final Toast toast) {
		if (toast == null) {
			throw new IllegalArgumentException("show(toast): the toast is null; build one with Toast.info(title, text) "
					+ "(or warning, error) and show() it, or call notifications().info(title, text)");
		}
		for (final ToastEntry entry : this.activeToasts) {
			if (entry.toast == toast) {
				return;
			}
		}
		attach(toast);
		this.activeToasts.add(new ToastEntry(toast));

		ensurePeriodicCallActive();
		relayout();
		markGlobalRedraw();
		openVisible();

		LOGGER.debug("Toast shown: [{}] {} (activeToasts={})", toast.getType(), toast.getTitle(),
				this.activeToasts.size());
	}

	@Override
	public void remove(final Toast toast) {
		for (final ToastEntry entry : this.activeToasts) {
			if (entry.toast == toast) {
				this.activeToasts.remove(entry);
				if (entry.shown) {
					OverlayMotion.closed(toast, toast.getRootBox(), null, OverlayMotion.Layer.TOAST, toast::draw);
				}
				break;
			}
		}
		relayout();
		markGlobalRedraw();
		openVisible();
		if (this.activeToasts.isEmpty()) {
			stopPeriodicCall();
		}
	}

	/** The toasts that entered the visible range (the first {@code maxVisibleToasts}) open: their sound, their motion. */
	private void openVisible() {
		final List<ToastEntry> snapshot = List.copyOf(this.activeToasts);
		final int count = Math.min(snapshot.size(), this.config.getMaxVisibleToasts());
		for (int i = 0; i < count; i++) {
			final ToastEntry entry = snapshot.get(i);
			if (!entry.shown) {
				entry.shown = true;
				OverlayMotion.opened(entry.toast, entry.toast.getRootBox(), null, OverlayMotion.Layer.TOAST,
						entry.toast::draw);
			}
		}
	}

	@Override
	public void closeAll() {
		// each toast leaves through close(): a toast an onClose listener shows meanwhile stays (and is drawn)
		for (final ToastEntry entry : List.copyOf(this.activeToasts)) {
			entry.toast.close();
		}
		if (this.activeToasts.isEmpty()) {
			stopPeriodicCall();
		}
		markGlobalRedraw();
	}

	// -- Periodic call for timeout tracking --

	private void ensurePeriodicCallActive() {
		if (this.periodicConnection != null && this.periodicConnection.isConnected()) {
			return;
		}
		this.periodicConnection = UiLoop.FRAME.connect(this::onPeriodicCall);
	}

	private void stopPeriodicCall() {
		if (this.periodicConnection != null) {
			this.periodicConnection.close();
			this.periodicConnection = null;
		}
	}

	private void onPeriodicCall(final EventTime event) {
		if (this.activeToasts.isEmpty()) {
			return;
		}
		// Only the front toast (index 0, oldest) counts down its timeout.
		// Others wait until they become the front toast.
		final float delta = event.getTimeDeltaCallSecond();
		final ToastEntry front = this.activeToasts.get(0);
		if (front.toast.advanceTime(delta)) {
			// the end of its delay: it closes CANCELLED
			front.toast.close();
		}
	}

	/**
	 * Notify the widget manager that a redraw is needed.
	 * Since toast widgets are not in the normal widget tree, we must
	 * explicitly tell the framework to schedule a redraw cycle.
	 */
	private void markGlobalRedraw() {
		final WidgetManager wm = Ewol.getContext().getWidgetManager();
		if (wm != null) {
			wm.markDrawingIsNeeded();
		}
	}

	// -- Layout --

	@Override
	public void onWindowChangeSize(final Vector2f windowSize) {
		this.windowSize = windowSize;
		relayout();
	}

	/**
	 * Recalculate positions of all active toasts based on their alignment and stacking.
	 * The front toast (index 0, oldest) is fully visible at the anchor position.
	 * Newer toasts are stacked behind it with a small visible offset, so many
	 * notifications can be shown without covering the entire screen.
	 */
	private void relayout() {
		if (this.windowSize.equals(Vector2f.ZERO)) {
			LOGGER.warn("relayout: windowSize is ZERO, skipping");
			return;
		}
		if (this.activeToasts.isEmpty()) {
			return;
		}

		final Alignment pos = this.config.getPosition();
		// the config is in logical pixels, the layout in pixels of the screen
		final float scale = Ewol.getUiScale();
		final Vector2f margin = this.config.getEdgeMargin().multiply(scale);
		final float stackOffset = this.config.getStackSpacing() * scale;
		// The visible card (the frame) is the configured width, the edge margin away from the window
		// border; the box of a toast is larger by the margin that keeps room for its shadow.
		final float frameWidth = this.config.getWidth() * scale;

		// Determine the X of the frame based on horizontal gravity
		final float frameX;
		if (pos.horizontal() == 0.0f) {
			frameX = margin.x();
		} else if (pos.horizontal() == 1.0f) {
			frameX = this.windowSize.x() - frameWidth - margin.x();
		} else {
			frameX = (this.windowSize.x() - frameWidth) / 2.0f;
		}

		// Stack direction: BOTTOM = stack upward, TOP = stack downward
		final boolean stackUpward = (pos.vertical() != 0.0f);

		// Index 0 = oldest = front toast (fully visible at base margin).
		// Index N = newest = behind, with N * stackOffset further from anchor.
		// Only layout the first maxVisibleToasts; the rest wait in queue.
		final List<ToastEntry> snapshot = List.copyOf(this.activeToasts);
		final int count = Math.min(snapshot.size(), this.config.getMaxVisibleToasts());

		for (int i = 0; i < count; i++) {
			final ToastEntry entry = snapshot.get(i);
			final Insets room = entry.toast.getShadowMargin();
			final Vector2f minSize = entry.toast.getCalculatedMinSize();
			final float toastHeight = minSize.y();

			final float offsetFromAnchor = i * stackOffset;

			float originY;
			if (stackUpward) {
				originY = margin.y() + offsetFromAnchor - room.bottom();
			} else {
				originY = this.windowSize.y() - margin.y() - toastHeight - offsetFromAnchor + room.top();
			}

			// Aligned on the front one: a stacked toast only peeks out past its top (or bottom) edge,
			// which keeps the deck tidy (shifting it sideways too showed its side and its shadow)
			entry.origin = new Vector2f(frameX - room.left(), originY);
			entry.size = new Vector2f(frameWidth + room.left() + room.right(), toastHeight);
			entry.frameOrigin = entry.origin.add(room.left(), room.bottom());
			entry.frameSize = Vector2f.max(Vector2f.ZERO, entry.size.less(room.toVector2f()));
			entry.toast.layoutAt(entry.origin, entry.size);
		}
	}

	// -- Rendering --

	@Override
	public void onRegenerateDisplay() {
		final List<ToastEntry> snapshot = List.copyOf(this.activeToasts);
		final int count = Math.min(snapshot.size(), this.config.getMaxVisibleToasts());
		for (int i = 0; i < count; i++) {
			snapshot.get(i).toast.regenerate();
		}
	}

	@Override
	public void onDraw(final DrawProperty displayProp) {
		// Draw in reverse order: newest (back) first, oldest (front) last
		// so the front toast is rendered on top.
		final List<ToastEntry> snapshot = List.copyOf(this.activeToasts);
		final int count = Math.min(snapshot.size(), this.config.getMaxVisibleToasts());
		for (int i = count - 1; i >= 0; i--) {
			final Toast toast = snapshot.get(i).toast;
			OverlayMotion.draw(toast, displayProp, toast::draw);
		}
	}

	@Override
	public Widget getWidgetAtPos(final Vector2f pos) {
		// Check front toast first (index 0 = oldest, visually on top)
		final List<ToastEntry> snapshot = List.copyOf(this.activeToasts);
		final int count = Math.min(snapshot.size(), this.config.getMaxVisibleToasts());
		for (int i = 0; i < count; i++) {
			final ToastEntry entry = snapshot.get(i);
			// the frame only: the transparent margin around it (its shadow) leaves the clicks to
			// what is under it
			if (pos.x() >= entry.frameOrigin.x()
					&& pos.x() < entry.frameOrigin.x() + entry.frameSize.x()
					&& pos.y() >= entry.frameOrigin.y()
					&& pos.y() < entry.frameOrigin.y() + entry.frameSize.y()) {
				return WidgetInternals.getWidgetAtPos(entry.toast.getRootBox(), pos);
			}
		}
		return null;
	}

	@Override
	public List<Toast> getToasts() {
		// the first maxVisibleToasts, the ones drawn: the others wait in the queue, not shown yet
		final List<ToastEntry> snapshot = List.copyOf(this.activeToasts);
		final int count = Math.min(snapshot.size(), this.config.getMaxVisibleToasts());
		final List<Toast> out = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			out.add(snapshot.get(i).toast);
		}
		return out;
	}

	@Override
	public boolean hasActiveToasts() {
		return !this.activeToasts.isEmpty();
	}
}
