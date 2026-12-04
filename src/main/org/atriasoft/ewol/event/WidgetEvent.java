/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.event;

/**
 * An event of a widget, the key of {@code Widget.subscribe(event, listener)}. Each widget class declares its events as
 * constants next to their {@code onX(...)} method: {@code Button.CLICK} and {@code onClick(...)}, {@code Slider.CHANGE}
 * and {@code onChange(...)}... The {@code onX(...)} method is the way to listen; {@code subscribe(...)} is the way to
 * listen and stop later (it returns a {@link Subscription}).
 *
 * <pre>{@code
 * button.onClick(() -> save());                                         // lives as long as the button
 * final Subscription s = slider.subscribe(Slider.CHANGE, v -> preview(v)); // the same, removed by s.unsubscribe()
 * }</pre>
 *
 * <p>A custom widget declares its own events the same way and emits them from its input handling (never from a
 * setter):</p>
 *
 * <pre>{@code
 * public static final WidgetEvent<Integer> CHANGE = WidgetEvent.of(Dial.class, "CHANGE");
 * public Dial onChange(final Consumer<Integer> listener) { subscribe(CHANGE, listener); return this; }
 * ... emit(CHANGE, this.value);   // in onEventInput, when the user turned the dial
 * }</pre>
 *
 * @param <V> the value given to the listeners ({@link Void} for an event without value, whose listener is a
 *            {@link Runnable})
 */
public final class WidgetEvent<V> {
	private final Class<?> owner;
	private final String name;

	private WidgetEvent(final Class<?> owner, final String name) {
		this.owner = owner;
		this.name = name;
	}

	/**
	 * Declare an event of a widget class.
	 * @param owner the widget class that emits it (its subclasses emit it too)
	 * @param name the name of the constant ({@code "CLICK"}), for the messages
	 * @param <V> the value given to the listeners ({@link Void}: none)
	 * @return the event
	 */
	public static <V> WidgetEvent<V> of(final Class<?> owner, final String name) {
		if (owner == null || name == null || name.isEmpty()) {
			throw new IllegalArgumentException("A widget event needs the class that emits it and a name");
		}
		return new WidgetEvent<>(owner, name);
	}

	/**
	 * @return the widget class that emits the event (its subclasses emit it too)
	 */
	public Class<?> getOwner() {
		return this.owner;
	}

	/**
	 * @return the name of the event ({@code "CLICK"})
	 */
	public String getName() {
		return this.name;
	}

	/**
	 * @param widget a widget
	 * @return whether the widget emits this event (it is an instance of {@link #getOwner()})
	 */
	public boolean isEventOf(final Object widget) {
		return this.owner.isInstance(widget);
	}

	@Override
	public String toString() {
		return this.owner.getSimpleName() + "." + this.name;
	}
}
