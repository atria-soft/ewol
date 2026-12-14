package org.atriasoft.ewol.widget.map;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * A map of a bounded size that forgets the entry used the longest time ago (least recently used), and hands every
 * entry it drops to a callback (the tiles release their texture there).
 * @param <K> the key
 * @param <V> the value
 */
final class TileLru<K, V> {
	private final LinkedHashMap<K, V> map = new LinkedHashMap<>(64, 0.75f, true);
	private final BiConsumer<K, V> evicted;
	private int capacity;
	private Set<K> pinned = Set.of();

	/**
	 * @param capacity the most entries it keeps (1 or more)
	 * @param evicted called with each entry it drops (null: nothing)
	 */
	TileLru(final int capacity, final BiConsumer<K, V> evicted) {
		this.capacity = Math.max(1, capacity);
		this.evicted = evicted;
	}

	int capacity() {
		return this.capacity;
	}

	/** Change the size, and drop the oldest entries beyond it. */
	void setCapacity(final int capacity) {
		this.capacity = Math.max(1, capacity);
		trim();
	}

	int size() {
		return this.map.size();
	}

	/** @return the value, which becomes the most recent one; null when there is none */
	V get(final K key) {
		return this.map.get(key);
	}

	/** @return the value without changing the order; null when there is none */
	V peek(final K key) {
		for (final Map.Entry<K, V> entry : this.map.entrySet()) {
			if (entry.getKey().equals(key)) {
				return entry.getValue();
			}
		}
		return null;
	}

	boolean containsKey(final K key) {
		return this.map.containsKey(key);
	}

	/** Add or replace an entry (a replaced value goes to the callback), then drop the oldest ones beyond the size. */
	void put(final K key, final V value) {
		final V old = this.map.put(key, value);
		if (old != null && old != value && this.evicted != null) {
			this.evicted.accept(key, old);
		}
		trim();
	}

	/** Drop an entry (through the callback). */
	void remove(final K key) {
		final V old = this.map.remove(key);
		if (old != null && this.evicted != null) {
			this.evicted.accept(key, old);
		}
	}

	/** Drop the entries a test accepts (through the callback). */
	void removeIf(final Predicate<K> test) {
		final List<K> drop = new ArrayList<>();
		for (final K key : this.map.keySet()) {
			if (test.test(key)) {
				drop.add(key);
			}
		}
		for (final K key : drop) {
			remove(key);
		}
	}

	/** Drop every entry (through the callback). */
	void clear() {
		removeIf(key -> true);
	}

	/** @return the keys, the oldest first */
	List<K> keys() {
		return new ArrayList<>(this.map.keySet());
	}

	/**
	 * Keep these keys whatever their age: the size then goes beyond the capacity while they need it (the tiles in view
	 * and around it, which an eviction would only make the map ask again, forever). Replaces the keys given before.
	 * @param keys the keys never dropped by the size (empty: none)
	 */
	void pin(final Set<K> keys) {
		this.pinned = Set.copyOf(keys);
		trim();
	}

	private void trim() {
		final Iterator<Map.Entry<K, V>> it = this.map.entrySet().iterator();
		while (this.map.size() > this.capacity && it.hasNext()) {
			final Map.Entry<K, V> oldest = it.next();
			if (this.pinned.contains(oldest.getKey())) {
				continue;
			}
			it.remove();
			if (this.evicted != null) {
				this.evicted.accept(oldest.getKey(), oldest.getValue());
			}
		}
	}
}
