/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import org.atriasoft.ewol.event.WidgetEvent;

/**
 * Emit the event of a widget from a test, as its input handling does ({@code emit} is protected: this class is in the
 * package of {@link Widget}, in the tests only). For the tests of the listeners themselves (kept, removed, typed); a
 * test of a behaviour drives the widget with real input ({@code test.atriasoft.ewol.UserInput}).
 */
public final class TestEvents {
	private TestEvents() {}

	/**
	 * Emit an event without value.
	 * @param widget the widget
	 * @param event one of its events
	 */
	public static void emit(final Widget widget, final WidgetEvent<Void> event) {
		widget.emit(event);
	}

	/**
	 * Emit an event with its value.
	 * @param widget the widget
	 * @param event one of its events
	 * @param value the value given to the listeners
	 * @param <V> the type of the value
	 */
	public static <V> void emit(final Widget widget, final WidgetEvent<V> event, final V value) {
		widget.emit(event, value);
	}
}
