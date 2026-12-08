/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.internal;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;

import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.ewol.theme.OpenAnimation;
import org.atriasoft.ewol.theme.SoundPlayer;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;

/**
 * The opening and the closing of the overlays (pop-ups, dialogs, menus, popovers, toasts): their sound
 * ({@code sound-open}, {@code sound-close}) and their animation ({@code open-animation}, {@code close-animation} of the
 * style of the overlay: a fade, a scale from the center of its frame, or both). An overlay that opens is drawn faded
 * and scaled until its animation ends; one that closes leaves the window at once (its listeners hear it, it takes no
 * input) and is drawn a little longer, a "ghost", while it fades out. Internal: the layers of the window call it.
 * <p>The fade is a uniform of ewol's shaders ({@link #opacity()}, given by each compositing when it draws), the scale
 * a move of the viewport of each widget drawn ({@link #setViewPort}); both are 1 outside an overlay that moves.
 * Nothing runs when no overlay moves: {@link #tick(Window)} then says so, and the window asks for no frame.</p>
 */
public final class OverlayMotion {
	/** The layer an overlay is drawn on: a ghost is drawn on the layer it left. */
	public enum Layer {
		/** The pop-ups of the window (dialogs, menus, select lists). */
		POPUP,
		/** The popovers. */
		POPOVER,
		/** The toasts. */
		TOAST
	}

	/**
	 * An overlay that moves: since when, how, the widget drawn for it, its window (null: any). It holds the overlay
	 * weakly (no static table keeps a widget alive), except the drawer of a ghost: a closed overlay is drawn until its
	 * animation ends, then dropped. The drawer of an opening overlay is null (its layer gives it at each frame).
	 */
	private record Motion(WeakReference<Object> key, Layer layer, WeakReference<Window> window, long start,
			OpenAnimation animation, WeakReference<Widget> root, Consumer<DrawProperty> drawer) {
		boolean on(final Window shown) {
			final Window owner = this.window.get();
			return owner == null || owner == shown;
		}

		float elapsed(final long now) {
			return (now - this.start) / 1_000_000.0f;
		}

		boolean isKey(final Object overlay) {
			return this.key.get() == overlay;
		}

		/** Whether it ended: its time is over, or its widget is gone or disposed. */
		boolean ended(final long now) {
			final Widget widget = this.root.get();
			return widget == null || widget.isDisposed() || elapsed(now) >= this.animation.getDuration();
		}
	}

	/**
	 * The frame of an overlay that fills the window (a dialog and its veil, a menu): its center stays in place. The
	 * value is weak: the frame is a child of the overlay, it would keep its key alive.
	 */
	private static final Map<Widget, WeakReference<Widget>> FRAMES = new WeakHashMap<>();
	private static final Map<Object, Motion> OPENING = new WeakHashMap<>();
	private static final List<Motion> GHOSTS = new ArrayList<>();
	/** The opacity of what is drawn now. */
	private static float opacity = 1.0f;
	/** The scale of what is drawn now, around ({@link #centerX}, {@link #centerY}). */
	private static float scale = 1.0f;
	private static float centerX = 0.0f;
	private static float centerY = 0.0f;
	/** The widget the scale leaves alone (the veil of a dialog, which fills the window), null for none. */
	private static Widget unscaled = null;
	/** The overlays that slide in from an edge (a drawer): the way the frame goes out. */
	private static final Map<Object, int[]> SLIDES = new WeakHashMap<>();
	/** The move of what is drawn now, in pixels of the screen: the slide of the overlay that opens or closes. */
	private static float slideX = 0.0f;
	private static float slideY = 0.0f;

	/**
	 * Name the frame of an overlay that fills the window: the scale keeps the center of the frame, and leaves the
	 * overlay itself (a veil, or nothing drawn) at its size. An overlay without a frame scales around its own center.
	 * @param overlay the overlay (the widget shown)
	 * @param frame the frame drawn in it
	 */
	public static void setFrame(final Widget overlay, final Widget frame) {
		FRAMES.put(overlay, new WeakReference<>(frame));
	}

	/**
	 * Make an overlay slide in from an edge (a drawer): its frame ({@link #setFrame}) goes from outside the window to its
	 * place along the {@code slide-animation} of its style ({@code "slide 250ms ease-out"}), and back when it closes;
	 * the overlay itself (the veil) does not move. Nothing slides when the style has no such key or the animations are
	 * off.
	 * @param overlay the overlay (the widget shown)
	 * @param directionX the way the frame goes out of the window along x: -1 to the left, 1 to the right, 0 for none
	 * @param directionY the way the frame goes out along y (up from the bottom of the window): -1 down, 1 up, 0 for none
	 */
	public static void setSlide(final Widget overlay, final int directionX, final int directionY) {
		if (directionX == 0 && directionY == 0) {
			SLIDES.remove(overlay);
		} else {
			SLIDES.put(overlay, new int[] { directionX, directionY });
		}
	}

	/** The slide of an overlay: its {@code slide-animation}, null when it does not slide or nothing animates. */
	private static OpenAnimation slideAnimation(final Object key, final Style style) {
		if (!SLIDES.containsKey(key) || !ThemeManager.isAnimations() || style == null) {
			return null;
		}
		if (style.get(OpenAnimation.SLIDE_KEY, StyleState.NORMAL) instanceof final OpenAnimation animation
				&& animation.isSlide() && !animation.isNone()) {
			return animation;
		}
		return null;
	}

	/**
	 * The opacity of what is drawn now: each compositing gives it to its shader ({@code in_opacity}).
	 * @return 0 to 1, 1 outside an overlay that fades
	 */
	public static float opacity() {
		return opacity;
	}

	/**
	 * Draw something faded (the ghost of a drag and drop): the opacity of what is drawn is multiplied by
	 * {@code alpha} while the drawer runs.
	 * @param alpha the opacity, 0 to 1
	 * @param drawer what draws
	 */
	public static void drawFaded(final float alpha, final Runnable drawer) {
		final float oldOpacity = opacity;
		opacity = oldOpacity * Math.max(0.0f, Math.min(1.0f, alpha));
		try {
			drawer.run();
		} finally {
			opacity = oldOpacity;
		}
	}

	/**
	 * Set the viewport of a widget drawn: its own place, scaled around the center of the overlay that moves.
	 * @param widget the widget drawn
	 * @param origin the origin of its viewport, in the window
	 * @param size the size of its viewport
	 */
	public static void setViewPort(final Widget widget, final Vector2i origin, final Vector2i size) {
		if (widget == unscaled || scale == 1.0f && slideX == 0.0f && slideY == 0.0f) {
			UiFrame.viewport(origin.x(), origin.y(), size.x(), size.y());
			return;
		}
		UiFrame.viewport(centerX + (origin.x() - centerX) * scale + slideX, centerY + (origin.y() - centerY) * scale + slideY,
				size.x() * scale, size.y() * scale);
	}

	/**
	 * A rectangle of a widget drawn, moved the way {@link #setViewPort} moves a viewport: scaled around the center of the overlay that
	 * opens or closes, slid with it. The rectangle of a widget for the 3D views follows the animation as the 2D drawing does.
	 * @param widget the widget drawn
	 * @param x left edge in the window
	 * @param y bottom edge in the window
	 * @param width width
	 * @param height height
	 * @return x, y, width and height as drawn now (the arguments when nothing moves)
	 */
	public static float[] moved(final Widget widget, final float x, final float y, final float width, final float height) {
		if (widget == unscaled || scale == 1.0f && slideX == 0.0f && slideY == 0.0f) {
			return new float[] { x, y, width, height };
		}
		return new float[] { centerX + (x - centerX) * scale + slideX, centerY + (y - centerY) * scale + slideY, width * scale,
				height * scale };
	}

	/**
	 * An overlay opens: its sound plays, and its animation starts (when the animations are on).
	 * @param key the overlay (the widget, or the toast)
	 * @param root the widget drawn for it, whose style gives the keys
	 * @param window its window, null when the layer does not know it
	 * @param layer its layer
	 * @param drawer what draws it
	 */
	public static void opened(final Object key, final Widget root, final Window window, final Layer layer,
			final Consumer<DrawProperty> drawer) {
		final Style style = root.getStyle();
		final long now = ThemeManager.animationTime();
		dropEnded(now);
		GHOSTS.removeIf(ghost -> ghost.isKey(key));
		ThemeManager.playSound(style, SoundPlayer.OPEN_KEY, StyleState.NORMAL);
		final OpenAnimation slide = slideAnimation(key, style);
		final OpenAnimation animation = slide != null ? slide : animation(style, OpenAnimation.OPEN_KEY);
		if (animation == null) {
			OPENING.remove(key);
			return;
		}
		OPENING.put(key, new Motion(new WeakReference<>(key), layer, new WeakReference<>(window), now, animation,
				new WeakReference<>(root), null));
		markDrawingIsNeeded(root);
	}

	/**
	 * An overlay closed: its sound plays, and it is drawn a little longer while it goes (when the animations are on):
	 * its {@code close-animation}, else its {@code open-animation} played backwards.
	 * @param key the overlay (the widget, or the toast)
	 * @param root the widget drawn for it, whose style gives the keys
	 * @param window the window it left, null when the layer does not know it
	 * @param layer the layer it was drawn on
	 * @param drawer what draws it
	 */
	public static void closed(final Object key, final Widget root, final Window window, final Layer layer,
			final Consumer<DrawProperty> drawer) {
		final Style style = root.getStyle();
		final long now = ThemeManager.animationTime();
		dropEnded(now);
		OPENING.remove(key);
		GHOSTS.removeIf(ghost -> ghost.isKey(key));
		ThemeManager.playSound(style, SoundPlayer.CLOSE_KEY, StyleState.NORMAL);
		final OpenAnimation slide = slideAnimation(key, style);
		final OpenAnimation close = animation(style, OpenAnimation.CLOSE_KEY);
		final OpenAnimation animation = slide != null ? slide
				: close != null || hasKey(style, OpenAnimation.CLOSE_KEY) ? close
						: animation(style, OpenAnimation.OPEN_KEY);
		if (animation == null) {
			return;
		}
		GHOSTS.add(new Motion(new WeakReference<>(key), layer, new WeakReference<>(window), now, animation,
				new WeakReference<>(root), drawer));
		markDrawingIsNeeded(root);
	}

	/** Whether a style names a key at all (a {@code close-animation: none} hides the open one played backwards). */
	private static boolean hasKey(final Style style, final String key) {
		return style != null && style.get(key, StyleState.NORMAL) != null;
	}

	/** Drop the animations that ended (their time is over, or their widget is gone). */
	private static void dropEnded(final long now) {
		OPENING.values().removeIf(motion -> motion.ended(now));
		GHOSTS.removeIf(ghost -> ghost.ended(now));
	}

	/** The animation a style gives, null for none or when the animations are off. */
	private static OpenAnimation animation(final Style style, final String key) {
		if (!ThemeManager.isAnimations() || style == null) {
			return null;
		}
		if (style.get(key, StyleState.NORMAL) instanceof final OpenAnimation animation && !animation.isNone()) {
			return animation;
		}
		return null;
	}

	private static void markDrawingIsNeeded(final Widget widget) {
		try {
			widget.getWidgetManager().markDrawingIsNeeded();
		} catch (final RuntimeException ex) {
			// no context (a widget built alone): nothing to draw
		}
	}

	/**
	 * Draw an overlay, faded and scaled while it opens.
	 * @param key the overlay
	 * @param displayProp what its layer draws with
	 * @param drawer what draws it
	 */
	public static void draw(final Object key, final DrawProperty displayProp, final Consumer<DrawProperty> drawer) {
		final Motion opening = OPENING.isEmpty() ? null : OPENING.get(key);
		if (opening == null) {
			drawer.accept(displayProp);
			// the focus ring of a widget of the overlay, over it
			WidgetInternals.drawPendingFocusRing();
			return;
		}
		final float elapsed = opening.elapsed(ThemeManager.animationTime());
		drawMoved(opening.animation().shown(elapsed, false), opening, displayProp, drawer);
	}

	/**
	 * Draw the overlays of a layer that closed and still go, over the live ones.
	 * @param window the window drawn
	 * @param layer the layer drawn
	 * @param displayProp what the layer draws with
	 */
	public static void drawGhosts(final Window window, final Layer layer, final DrawProperty displayProp) {
		if (GHOSTS.isEmpty()) {
			return;
		}
		final long now = ThemeManager.animationTime();
		for (final Motion ghost : List.copyOf(GHOSTS)) {
			if (ghost.layer() != layer || !ghost.on(window) || ghost.ended(now)) {
				continue;
			}
			drawMoved(ghost.animation().shown(ghost.elapsed(now), true), ghost, displayProp, ghost.drawer());
		}
	}

	private static void drawMoved(final float shown, final Motion motion, final DrawProperty displayProp,
			final Consumer<DrawProperty> drawer) {
		final Widget root = motion.root().get();
		if (root == null) {
			drawer.accept(displayProp);
			WidgetInternals.drawPendingFocusRing();
			return;
		}
		final float oldOpacity = opacity;
		final float oldScale = scale;
		final float oldX = centerX;
		final float oldY = centerY;
		final Widget oldUnscaled = unscaled;
		final float oldSlideX = slideX;
		final float oldSlideY = slideY;
		final WeakReference<Widget> frameRef = FRAMES.get(root);
		final Widget frame = frameRef == null ? null : frameRef.get();
		final Widget center = frame != null ? frame : root;
		opacity = oldOpacity * motion.animation().opacityAt(shown);
		scale = motion.animation().scaleAt(shown);
		centerX = center.getOrigin().x() + center.getSize().x() * 0.5f;
		centerY = center.getOrigin().y() + center.getSize().y() * 0.5f;
		unscaled = frame != null ? root : null;
		final int[] slide = SLIDES.get(root);
		if (slide != null && motion.animation().isSlide()) {
			// the frame comes in from outside of the window along its edge
			slideX = slide[0] * center.getSize().x() * (1.0f - shown);
			slideY = slide[1] * center.getSize().y() * (1.0f - shown);
		}
		try {
			drawer.accept(displayProp);
			// the focus ring of a widget of the overlay, faded and scaled with it
			WidgetInternals.drawPendingFocusRing();
		} finally {
			opacity = oldOpacity;
			scale = oldScale;
			centerX = oldX;
			centerY = oldY;
			unscaled = oldUnscaled;
			slideX = oldSlideX;
			slideY = oldSlideY;
		}
	}

	/**
	 * Drop the animations that ended: called by a window before it is drawn.
	 * @param window the window
	 * @return true while an overlay of the window opens or closes: the window asks for one more frame
	 */
	public static boolean tick(final Window window) {
		if (OPENING.isEmpty() && GHOSTS.isEmpty()) {
			return false;
		}
		final long now = ThemeManager.animationTime();
		boolean running = false;
		final Iterator<Motion> opening = OPENING.values().iterator();
		while (opening.hasNext()) {
			final Motion motion = opening.next();
			if (motion.ended(now)) {
				opening.remove();
				// the last frame of the motion is not the final one: draw once more without it
				running = true;
			} else if (motion.on(window)) {
				running = true;
			}
		}
		final Iterator<Motion> ghosts = GHOSTS.iterator();
		while (ghosts.hasNext()) {
			final Motion ghost = ghosts.next();
			if (ghost.ended(now)) {
				ghosts.remove();
				running = true;
			} else if (ghost.on(window)) {
				running = true;
			}
		}
		return running;
	}

	/**
	 * Whether an overlay opens or closes now (tests).
	 * @return true while an animation of an overlay runs
	 */
	public static boolean isRunning() {
		return !OPENING.isEmpty() || !GHOSTS.isEmpty();
	}

	/** Forget every animation (tests). */
	public static void clear() {
		OPENING.clear();
		GHOSTS.clear();
	}

	private OverlayMotion() {}
}
