/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.function.Consumer;

/**
 * What is shown over a window and closes: {@link Popup} and {@link Dialog} (and its subclasses), the popover, the
 * menu, the list of a select and the toast.
 *
 * <ul>
 *   <li>{@link #show()} shows it over the window of the context, {@link #show(Window)} over a given one; showing it
 *       when it is shown does nothing.</li>
 *   <li>{@link #close()} closes it {@link CloseResult#CANCELLED}, {@link #close(CloseResult)} with a result; closing
 *       an overlay that is not shown does nothing.</li>
 *   <li>{@link #onClose(Consumer)} listens to every closing, once each, after the overlay left the window.</li>
 *   <li>A closed overlay can be shown again: it keeps its content, its state and its listeners.</li>
 * </ul>
 */
public interface Overlay {
	/**
	 * Show this overlay over the window of the context.
	 * @return this overlay
	 * @throws IllegalStateException when no window is shown yet (use {@link #show(Window)})
	 */
	Overlay show();

	/**
	 * Show this overlay over a window.
	 * @param window the window (not null)
	 * @return this overlay
	 * @throws IllegalArgumentException when the window is null
	 * @throws IllegalStateException when the overlay is shown over another window (close it first)
	 */
	Overlay show(Window window);

	/**
	 * Close this overlay {@link CloseResult#CANCELLED}: its {@code onClose} listeners run once. Nothing when it is not
	 * shown.
	 */
	void close();

	/**
	 * Close this overlay with a result: its {@code onClose} listeners run once with it. Nothing when it is not shown.
	 * @param result how it closed (not null)
	 */
	void close(CloseResult result);

	/**
	 * @return true while the overlay is shown
	 */
	boolean isShowing();

	/**
	 * Add a listener of each closing (every path: Escape, a click outside, a button, the code). It lives as long as
	 * the overlay.
	 * @param listener the listener, given how it closed (not null)
	 * @return this overlay
	 */
	Overlay onClose(Consumer<CloseResult> listener);

	/**
	 * The window of the context, for {@link #show()}.
	 * @param what the overlay, named in the message
	 * @return the window shown
	 * @throws IllegalStateException when there is none
	 */
	static Window currentWindow(final Object what) {
		final Window window = org.atriasoft.ewol.Ewol.getContext().getWindows();
		if (window == null) {
			throw new IllegalStateException("Cannot show the " + what.getClass().getSimpleName()
					+ ": no window is shown yet. Show it once the application has its window (Ewol.run(args, "
					+ "app -> app.show(window))), or give the window: show(window)");
		}
		return window;
	}

	/**
	 * Check the window given to {@link #show(Window)}.
	 * @param window the window
	 * @return the window
	 * @throws IllegalArgumentException when it is null
	 */
	static Window checkWindow(final Window window) {
		if (window == null) {
			throw new IllegalArgumentException("show(window): the window is null; show() uses the window of the context");
		}
		return window;
	}

	/**
	 * Check that an overlay about to be shown is not destroyed.
	 * @param overlay the overlay, a widget
	 * @throws IllegalStateException when it is destroyed (the message says to build a new one)
	 */
	static void checkNotDestroyed(final Widget overlay) {
		if (overlay.isDestroyed()) {
			throw new IllegalStateException(overlay.getClass().getSimpleName() + " is destroyed: build a new one to "
					+ "show it (close() closes an overlay that can be shown again; destroy() is for good)");
		}
	}

	/**
	 * Check a result given to {@link #close(CloseResult)}.
	 * @param result the result
	 * @return the result
	 * @throws IllegalArgumentException when it is null
	 */
	static CloseResult checkResult(final CloseResult result) {
		if (result == null) {
			throw new IllegalArgumentException("close(result): the result is null; use close() to cancel, or "
					+ "close(CloseResult.CONFIRMED)");
		}
		return result;
	}
}
