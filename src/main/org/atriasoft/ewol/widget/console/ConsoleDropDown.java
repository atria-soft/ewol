/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.console;

import java.time.Duration;

import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Popup;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;

/**
 * The frame of a drop-down {@link Console}: a pop-up as wide as the window that slides in from its top. The slide moves
 * the top margin of the window from the height of the frame (out) to 0 (in), and follows the animation setting of the
 * theme (no slide when the animations are off).
 */
final class ConsoleDropDown extends Popup {
	private static final String STYLE_NAME = "ConsoleDropDown";
	private static final float HIDDEN = 100000.0f;
	private static final float SLIDE_MILLIS = 180.0f;

	private final Console console;
	private Subscription slide = null;
	private long slideStart = 0L;
	private boolean closing = false;
	private float shown = 0.0f;
	private float from = 0.0f;
	private float target = 1.0f;
	private Widget focusBefore = null;

	ConsoleDropDown(final Console console) {
		this.console = console;
		setStyleName(STYLE_NAME);
		setContent(console);
	}

	/** Open on a window when closed, close when open. */
	void toggle(final Window window) {
		if (isShowing()) {
			toggle();
		} else {
			show(window);
		}
	}

	/** Close with a slide; while it slides (in or out), turn around from where it is. */
	void toggle() {
		if (!isShowing()) {
			return;
		}
		if (!ThemeManager.isAnimations()) {
			close(CloseResult.CANCELLED);
			return;
		}
		this.closing = !this.closing;
		startSlide(this.closing ? 0.0f : 1.0f);
	}

	/** Escape slides it away like the key does. */
	@Override
	protected boolean onEscape() {
		if (!this.closing) {
			toggle();
		}
		return true;
	}

	/** Close at once, with no slide (the console is bound to another window, or unbound). */
	void closeNow() {
		if (isShowing()) {
			close(CloseResult.CANCELLED);
		}
	}

	/** @return true while it slides out */
	boolean isClosing() {
		return this.closing;
	}

	/** @return how much of the drop-down shows, 0 (hidden) to 1 (fully open) */
	float shown() {
		return this.shown;
	}

	@Override
	protected void onShowing() {
		final Style style = getStyle();
		sizePercent(100.0f, style.number("drop-down-height", getStyleState(), 33.0f));
		this.closing = false;
		this.focusBefore = getWidgetManager() == null ? null : getWidgetManager().focusGet();
		if (ThemeManager.isAnimations()) {
			this.shown = 0.0f;
			windowMargin(-HIDDEN, 0.0f, 0.0f, 0.0f);
			startSlide(1.0f);
		} else {
			this.shown = 1.0f;
			windowMargin(0.0f);
		}
	}

	@Override
	protected void onShown() {
		this.console.focusInput();
	}

	@Override
	protected void onClosing(final CloseResult result) {
		stopSlide();
		this.closing = false;
		if (this.focusBefore != null && !this.focusBefore.isDisposed()) {
			this.focusBefore.requestFocus();
		}
		this.focusBefore = null;
	}

	/** Slide from where it is to a target (1 open, 0 hidden): a turn around is as short as the way left. */
	private void startSlide(final float to) {
		stopSlide();
		this.from = this.shown;
		this.target = to;
		this.slideStart = ThemeManager.animationTime();
		this.slide = every(Duration.ZERO, () -> tick());
	}

	private void stopSlide() {
		if (this.slide != null) {
			this.slide.unsubscribe();
			this.slide = null;
		}
	}

	private void tick() {
		final float height = getSize().y() / Math.max(0.001f, px(1.0f));
		if (height <= 0.0f) {
			return;
		}
		final float elapsed = (ThemeManager.animationTime() - this.slideStart) / 1.0e6f;
		final float duration = SLIDE_MILLIS * Math.max(0.1f, Math.abs(this.target - this.from));
		final float t = Math.max(0.0f, Math.min(1.0f, elapsed / duration));
		final float eased = 1.0f - (1.0f - t) * (1.0f - t);
		this.shown = this.from + (this.target - this.from) * eased;
		windowMargin(-height * (1.0f - this.shown), 0.0f, 0.0f, 0.0f);
		if (t >= 1.0f) {
			stopSlide();
			if (this.closing) {
				close(CloseResult.CANCELLED);
			}
		}
	}
}
