/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.awt.image.BufferedImage;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.theme.ThemeManager;

/**
 * The blurred window under the veil of a window's pop-ups: the pop-up on top whose style has a {@code backdrop-blur}
 * gets the window drawn under it, blurred, once when it opens. It is made again when the window is resized, when the
 * theme changes, and when what lies under the pop-up is built again (at most every {@link #CONTENT_DELAY_MILLIS}):
 * never at each frame.
 */
final class Backdrop {
	/** The least time between two captures made because the content under the pop-up changed. */
	static final long CONTENT_DELAY_MILLIS = 300;

	/** What the window draws under a pop-up. */
	interface Under {
		void draw(Widget popup);
	}

	private BackdropRenderer renderer;
	private LongSupplier clock = System::currentTimeMillis;
	/** The pop-up that has the image, null for none. */
	private WeakReference<Popup> target = new WeakReference<>(null);
	/** The pop-ups given an image, to drop it once they are closed and gone. */
	private final List<WeakReference<Popup>> given = new ArrayList<>();
	private Vector2f size = Vector2f.ZERO;
	private Vector2f origin = Vector2f.ZERO;
	/** The size and origin last seen when they differed from the image's, and since when they have not changed. */
	private Vector2f seenSize = Vector2f.ZERO;
	private Vector2f seenOrigin = Vector2f.ZERO;
	private long geometrySince = 0;
	private long themeGeneration = -1;
	private float sigma = 0.0f;
	private boolean contentChanged = false;
	private long lastCapture = 0;
	private int captures = 0;
	/** A capture whose pixels come back at the end of its frame (Vulkan) was asked for: its image is taken in a later frame. */
	private boolean awaiting = false;
	/**
	 * The pop-up whose capture was lost to a widget under it that threw: it keeps the plain veil until it is closed, the window is not
	 * drawn off screen again for it every few hundred milliseconds to fail the same way.
	 */
	private WeakReference<Popup> failed = new WeakReference<>(null);

	Backdrop(final BackdropRenderer renderer) {
		this.renderer = renderer;
	}

	/**
	 * The pop-up that gets the blurred window: the one on top with a blur, null when none has one.
	 * @param popups the pop-ups of the window, the one on top last
	 * @return the pop-up, or null
	 */
	static Popup targetOf(final List<Widget> popups) {
		for (int i = popups.size() - 1; i >= 0; i--) {
			if (popups.get(i) instanceof final Popup popup && popup.backdropBlur() > 0.0f) {
				return popup;
			}
		}
		return null;
	}

	/** What lies under the pop-up of the image was built again in this frame. */
	void contentChanged() {
		this.contentChanged = true;
	}

	/**
	 * Before the window is drawn: make the image when the pop-up on top asks for one and it is missing or stale.
	 * @param window the window
	 * @param popups its pop-ups, the one on top last
	 * @param windowSize its size, in pixels of the screen
	 * @param clear its background
	 * @param under what draws the window under a pop-up
	 */
	void update(final Window window, final List<Widget> popups, final Vector2f windowSize, final Color clear,
			final Under under) {
		dropClosed(popups);
		final Popup popup = targetOf(popups);
		dropUnwanted(popups, popup);
		final Popup previous = this.target.get();
		if (popup == null) {
			this.target = new WeakReference<>(null);
			this.contentChanged = false;
			this.awaiting = false;
			// no pop-up with a blur is left: a pop-up shown again later has its chance
			this.failed = new WeakReference<>(null);
			if (this.given.isEmpty()) {
				this.renderer.release();
			}
			return;
		}
		if (popup == this.failed.get()) {
			return;
		}
		if (this.awaiting) {
			takeLateImage(window, popup);
		}
		final float blur = popup.backdropBlur();
		final long now = this.clock.getAsLong();
		final Vector2f origin = popup.getOrigin();
		boolean waiting = false;
		boolean geometryStale = false;
		if (!windowSize.equals(this.size) || !origin.equals(this.origin)) {
			// resized or moved: the last image stays, stretched, until the geometry has been stable for a while
			if (!windowSize.equals(this.seenSize) || !origin.equals(this.seenOrigin)) {
				this.seenSize = windowSize;
				this.seenOrigin = origin;
				this.geometrySince = now;
			}
			geometryStale = now - this.geometrySince >= CONTENT_DELAY_MILLIS;
			if (!geometryStale) {
				popup.fitBackdrop(windowSize);
				waiting = true;
			}
		}
		final boolean stale = popup != previous || geometryStale
				|| this.themeGeneration != ThemeManager.generation() || blur != this.sigma
				|| this.contentChanged && now - this.lastCapture >= CONTENT_DELAY_MILLIS;
		if (!stale) {
			if (waiting || this.contentChanged) {
				// too soon: one more frame, the capture comes when the delay is over
				window.getWidgetManager().markDrawingIsNeeded();
			}
			return;
		}
		this.target = new WeakReference<>(popup);
		this.size = windowSize;
		this.origin = origin;
		this.seenSize = windowSize;
		this.seenOrigin = origin;
		this.themeGeneration = ThemeManager.generation();
		this.sigma = blur;
		this.contentChanged = false;
		this.lastCapture = now;
		this.captures++;
		final BufferedImage image = this.renderer.capture((int) windowSize.x(), (int) windowSize.y(), blur, clear,
				() -> under.draw(popup));
		if (image == null && this.renderer.widgetFailed()) {
			this.failed = new WeakReference<>(popup);
			popup.setBackdrop(null, windowSize);
			return;
		}
		this.awaiting = image == null && this.renderer.isPending();
		if (this.awaiting) {
			// the pixels come back at the end of the frame: the image the pop-up has stays, stretched to the window, until the late
			// image replaces it (a pop-up over an animation is captured every few hundred milliseconds: no frame of plain veil between)
			popup.fitBackdrop(windowSize);
		} else {
			popup.setBackdrop(image, windowSize);
		}
		if (image != null) {
			remember(popup);
			// the image reaches the graphic card at the next frame
			window.getWidgetManager().markDrawingIsNeeded();
		} else if (this.awaiting) {
			// the pixels are back at the end of this frame: one more to take them
			window.getWidgetManager().markDrawingIsNeeded();
		}
	}

	/**
	 * The image of a capture whose pixels were not there at once (the readback of the render device ends with the frame): taken when they
	 * are, for the pop-up it was made for, else one more frame is asked for.
	 */
	private void takeLateImage(final Window window, final Popup popup) {
		final BufferedImage image = this.renderer.poll();
		if (image == null) {
			if (this.renderer.isPending()) {
				window.getWidgetManager().markDrawingIsNeeded();
			} else {
				this.awaiting = false;
			}
			return;
		}
		this.awaiting = false;
		if (this.target.get() == popup) {
			popup.setBackdrop(image, this.size);
			remember(popup);
			// the image reaches the graphic card at the next frame
			window.getWidgetManager().markDrawingIsNeeded();
		}
	}

	private void remember(final Popup popup) {
		for (final WeakReference<Popup> it : this.given) {
			if (it.get() == popup) {
				return;
			}
		}
		this.given.add(new WeakReference<>(popup));
	}

	/** Drop the image of the pop-ups closed, once they no longer fade out. */
	private void dropClosed(final List<Widget> popups) {
		if (OverlayMotion.isRunning()) {
			return;
		}
		final Popup lost = this.failed.get();
		if (lost == null || !popups.contains(lost)) {
			// the pop-up whose capture failed is closed (or gone): shown again, it has its chance
			this.failed = new WeakReference<>(null);
		}
		if (this.given.isEmpty()) {
			return;
		}
		this.given.removeIf(it -> {
			final Popup popup = it.get();
			if (popup == null) {
				return true;
			}
			if (popups.contains(popup)) {
				return false;
			}
			popup.setBackdrop(null, Vector2f.ZERO);
			return true;
		});
	}

	/** Drop the image of the pop-ups still open that are not the target any more (their blur is gone, or another is on top). */
	private void dropUnwanted(final List<Widget> popups, final Popup target) {
		this.given.removeIf(it -> {
			final Popup popup = it.get();
			if (popup == null) {
				return true;
			}
			if (popup == target || !popups.contains(popup)) {
				return false;
			}
			popup.setBackdrop(null, Vector2f.ZERO);
			return true;
		});
	}

	/** The window goes away: give back the images and what the renderer keeps on the graphic card. */
	void release() {
		for (final WeakReference<Popup> it : this.given) {
			final Popup popup = it.get();
			if (popup != null) {
				popup.setBackdrop(null, Vector2f.ZERO);
			}
		}
		this.given.clear();
		this.target = new WeakReference<>(null);
		this.renderer.release();
	}

	/** @return how many captures were asked for (the tests) */
	int captures() {
		return this.captures;
	}

	/** Use another renderer (the tests). */
	void setRenderer(final BackdropRenderer renderer) {
		this.renderer.release();
		this.renderer = renderer;
	}

	/** Use another clock, in milliseconds (the tests). */
	void setClock(final LongSupplier clock) {
		this.clock = clock;
	}
}
