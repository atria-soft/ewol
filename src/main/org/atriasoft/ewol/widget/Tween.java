/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.time.Duration;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.theme.OpenAnimation;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;

/**
 * A value that goes from one number to another along the {@code slide-animation} of a widget's style, driven by the
 * timer of its owner. It jumps at once when the animations are off or the style has none. Internal: the push mode of
 * a {@link Drawer} and the collapse of a {@link Sidebar} use it.
 */
final class Tween {
	private final Widget owner;
	private final Runnable onStep;
	private float value;
	private float from;
	private float to;
	private long start = 0L;
	private OpenAnimation animation = null;
	private Subscription timer = null;

	Tween(final Widget owner, final float initial, final Runnable onStep) {
		this.owner = owner;
		this.onStep = onStep;
		this.value = initial;
		this.from = initial;
		this.to = initial;
	}

	/** @return the value now */
	float get() {
		return this.value;
	}

	/** @return whether it is moving */
	boolean isRunning() {
		return this.timer != null;
	}

	/** @return the slide of the style of {@code widget}, null when nothing slides (none, or the animations off) */
	static OpenAnimation slideOf(final Widget widget) {
		if (!ThemeManager.isAnimations()) {
			return null;
		}
		if (widget.getStyle().get(OpenAnimation.SLIDE_KEY, StyleState.NORMAL) instanceof final OpenAnimation animation
				&& animation.isSlide() && !animation.isNone()) {
			return animation;
		}
		return null;
	}

	/** Jump to a value, at once. */
	void jump(final float target) {
		stop();
		this.value = target;
		this.from = target;
		this.to = target;
		this.onStep.run();
	}

	/**
	 * Go to a value along the slide of the owner's style, at once when it has none or when the owner has not been laid
	 * out yet (nothing is shown: there is nothing to slide).
	 */
	void go(final float target) {
		if (target == this.to && (this.timer != null || this.value == target)) {
			return;
		}
		// a widget that was never laid out still has the initial size of the widget
		final boolean laidOut = this.owner.size != Vector2f.VALUE_16;
		final OpenAnimation slide = this.owner.isDisposed() || !laidOut ? null : slideOf(this.owner);
		if (slide == null) {
			jump(target);
			return;
		}
		this.animation = slide;
		this.from = this.value;
		this.to = target;
		this.start = ThemeManager.animationTime();
		if (this.timer == null) {
			this.timer = this.owner.every(Duration.ZERO, this::frame);
		}
	}

	private void frame() {
		final OpenAnimation slide = this.animation;
		if (slide == null) {
			stop();
			return;
		}
		final float elapsed = (ThemeManager.animationTime() - this.start) / 1_000_000.0f;
		if (elapsed >= slide.getDuration()) {
			jump(this.to);
			return;
		}
		final float shown = slide.shown(elapsed, false);
		this.value = this.from + (this.to - this.from) * shown;
		this.onStep.run();
	}

	/** Stop moving, where it is. */
	void stop() {
		this.animation = null;
		if (this.timer != null) {
			this.timer.unsubscribe();
			this.timer = null;
		}
	}
}
