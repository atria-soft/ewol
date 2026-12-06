/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.internal;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import org.atriasoft.ewol.event.Subscription;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The listeners of a global event (the theme...) that live as long as their owner: the owner is held weakly, the
 * listener strongly, and the listener gets the owner as its first argument, so that it does not have to capture it (a
 * listener that captures its owner keeps it alive for ever). When the owner is collected its listener goes at the next
 * emission. Internal to ewol: the public face is a static {@code onX(owner, listener)}, such as
 * {@code ThemeManager.onChange}.
 *
 * @param <V> the value given to the listeners
 */
public final class OwnerListeners<V> {
	/** A listener and its owner; {@code active} goes false when it is removed (even during an emission). */
	private static final class Entry<V> {
		private final WeakReference<Object> owner;
		private final BiConsumer<Object, V> listener;
		private volatile boolean active = true;

		Entry(final Object owner, final BiConsumer<Object, V> listener) {
			this.owner = new WeakReference<>(owner);
			this.listener = listener;
		}
	}

	private static final Logger LOGGER = LoggerFactory.getLogger(OwnerListeners.class);

	private final String eventName;
	private final List<Entry<V>> entries = new ArrayList<>();

	/**
	 * @param eventName the name of the event, for the messages ({@code "ThemeManager.onChange"})
	 */
	public OwnerListeners(final String eventName) {
		this.eventName = eventName;
	}

	/**
	 * Add a listener that lives as long as its owner.
	 * @param owner the object the listener works for, held weakly (not null)
	 * @param listener called with the owner and the value (not null); it must not capture the owner
	 * @param <O> the type of the owner
	 * @return the subscription that removes the listener before its owner goes
	 */
	@SuppressWarnings("unchecked")
	public <O> Subscription add(final O owner, final BiConsumer<? super O, ? super V> listener) {
		if (owner == null) {
			throw new IllegalArgumentException(this.eventName + ": the owner is null; give the object the listener"
					+ " works for (it is held weakly, the listener goes with it)");
		}
		if (listener == null) {
			throw new IllegalArgumentException(this.eventName + ": the listener is null");
		}
		final Entry<V> entry = new Entry<>(owner, (final Object who, final V value) -> ((BiConsumer<Object, Object>) listener)
				.accept(who, value));
		synchronized (this.entries) {
			this.entries.add(entry);
		}
		return () -> remove(entry);
	}

	private void remove(final Entry<V> entry) {
		entry.active = false;
		synchronized (this.entries) {
			this.entries.remove(entry);
		}
	}

	/**
	 * Call the listeners whose owner is alive, in the order they were added; drop those whose owner was collected. A
	 * listener that throws is logged and the next ones are still called: the change that emits is never broken.
	 * @param value the value given to the listeners
	 */
	public void emit(final V value) {
		final List<Entry<V>> snapshot;
		synchronized (this.entries) {
			if (this.entries.isEmpty()) {
				return;
			}
			snapshot = new ArrayList<>(this.entries);
		}
		for (final Entry<V> entry : snapshot) {
			if (!entry.active) {
				continue;
			}
			final Object owner = entry.owner.get();
			if (owner == null) {
				remove(entry);
				continue;
			}
			try {
				entry.listener.accept(owner, value);
			} catch (final Throwable ex) {
				LOGGER.error("A listener of {} threw on {}: the next listeners are still called", this.eventName, value, ex);
			}
		}
	}

	/**
	 * @return the number of listeners whose owner is still alive (the others are dropped)
	 */
	public int size() {
		synchronized (this.entries) {
			this.entries.removeIf(entry -> entry.owner.get() == null);
			return this.entries.size();
		}
	}
}
