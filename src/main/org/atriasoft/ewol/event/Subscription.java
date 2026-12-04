/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.event;

/**
 * A listener added by a {@code subscribe(...)}: {@link #unsubscribe()} removes it.
 *
 * <p>Nothing has to be kept for a listener to live: a listener of a widget lives as long as the widget, a listener of
 * a global event ({@code ThemeManager.onChange(owner, ...)}) as long as its owner. A subscription is only the way to
 * stop listening before that:</p>
 *
 * <pre>{@code
 * final Subscription live = slider.subscribe(Slider.CHANGE, value -> preview(value));
 * ...
 * live.unsubscribe();
 * }</pre>
 */
@FunctionalInterface
public interface Subscription {
	/**
	 * Remove the listener: it is not called any more, not even by an emission under way. A second call does nothing.
	 */
	void unsubscribe();
}
