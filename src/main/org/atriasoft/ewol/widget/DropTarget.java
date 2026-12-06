/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import org.atriasoft.etk.math.Vector2f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Makes a widget a place where drags are dropped: it names the kinds it takes ({@link DragPayload#kind()}). While a
 * drag is over it, the widget is in the {@code drop-ok} state of its style when it takes it, {@code drop-refused} when
 * it does not, and the window draws a frame of that color around it; the pointer is the closed hand, or the
 * not-allowed sign over a target that refuses. Files and texts dragged from other programs come as the kinds
 * {@link DragPayload#FILES} and {@link DragPayload#TEXT}.
 * <pre>{@code
 * DropTarget.of(trash, "app/card").onDrop(drop -> cards.remove(drop.payload().value(Card.class)));
 * DropTarget.of(zone, DragPayload.FILES).onDrop(drop -> open(drop.payload().files()));
 * }</pre>
 * The events fire on what the user does only.
 */
public final class DropTarget {
	private static final Logger LOGGER = LoggerFactory.getLogger(DropTarget.class);

	/**
	 * A drop the target took.
	 * @param payload what was dropped
	 * @param position where, in the coordinates of the window (origin at the bottom left)
	 * @param source the widget it was dragged from, null for another program
	 * @param copy true when Control was held: the user asks for a copy rather than a move
	 */
	public record Drop(
			DragPayload payload,
			Vector2f position,
			Widget source,
			boolean copy) {}

	/** Where a drop lands in a widget that places it itself (a list, a tree): drawn by the window during the drag. */
	record Mark(
			Vector2f origin,
			Vector2f size,
			boolean line) {}

	/** A widget that places a drop at the pointer (a list between two rows, a tree into a folder). */
	interface Place {
		/**
		 * @return whether a drop at this point is taken; the mark to draw is then {@link #mark()}
		 */
		boolean accepts(DragPayload payload, Vector2f pos, Widget source);

		/** The mark of the last point accepted, in the coordinates of the window, null for none. */
		Mark mark();

		/** Take the drop (accepted at this point just before). */
		void drop(Drop drop);

		/** The drag left: forget the mark. */
		void clear();
	}

	private final Set<String> kinds = new LinkedHashSet<>();
	private Predicate<DragPayload> filter = null;
	private Place place = null;
	private final List<Consumer<DragPayload>> enterListeners = new ArrayList<>();
	private final List<Consumer<DragPayload>> leaveListeners = new ArrayList<>();
	private final List<Consumer<Drop>> dropListeners = new ArrayList<>();

	private DropTarget(final String... kinds) {
		this.kinds.addAll(Arrays.asList(kinds));
	}

	/**
	 * Make a widget a drop target of some kinds (it replaces the target it was).
	 * @param widget the widget
	 * @param kinds the kinds it takes ({@code "*"}: any)
	 * @return the target, to set its events
	 */
	public static DropTarget of(final Widget widget, final String... kinds) {
		if (widget == null) {
			throw new IllegalArgumentException("DropTarget.of(null, ...): give the widget that takes the drops");
		}
		if (kinds == null || kinds.length == 0) {
			throw new IllegalArgumentException("DropTarget.of(widget): name the kinds it takes (\"text\", \"files\", \"*\"...)");
		}
		final DropTarget target = new DropTarget(kinds);
		widget.dropTarget = target;
		return target;
	}

	/**
	 * The widget takes no drop any more.
	 * @param widget the widget
	 */
	public static void remove(final Widget widget) {
		if (widget != null) {
			widget.dropTarget = null;
		}
	}

	/**
	 * @param widget a widget
	 * @return the drop target it is, null when it is none
	 */
	public static DropTarget get(final Widget widget) {
		return widget == null ? null : widget.dropTarget;
	}

	/**
	 * @return the kinds it takes
	 */
	public Set<String> getKinds() {
		return Set.copyOf(this.kinds);
	}

	/**
	 * Take only the payloads of its kinds that pass a test as well (a card of another column, not of its own).
	 * @param filter the test (null: all of its kinds)
	 * @return this target
	 */
	public DropTarget accept(final Predicate<DragPayload> filter) {
		this.filter = filter;
		return this;
	}

	/**
	 * Called when a drag comes over the widget (taken or refused: the payload says what it is).
	 * @param listener takes the payload
	 * @return this target
	 */
	public DropTarget onDragEnter(final Consumer<DragPayload> listener) {
		this.enterListeners.add(listener);
		return this;
	}

	/**
	 * Called when a drag goes away from the widget without a drop (it moved out, or it was cancelled).
	 * @param listener takes the payload
	 * @return this target
	 */
	public DropTarget onDragLeave(final Consumer<DragPayload> listener) {
		this.leaveListeners.add(listener);
		return this;
	}

	/**
	 * Called when the user drops a payload the target takes.
	 * @param listener takes the drop
	 * @return this target
	 */
	public DropTarget onDrop(final Consumer<Drop> listener) {
		this.dropListeners.add(listener);
		return this;
	}

	DropTarget place(final Place place) {
		this.place = place;
		return this;
	}

	Place place() {
		return this.place;
	}

	/** Whether the target takes a payload, wherever it is dropped. */
	boolean takes(final DragPayload payload) {
		if (!this.kinds.contains("*") && !this.kinds.contains(payload.kind())) {
			return false;
		}
		try {
			return this.filter == null || this.filter.test(payload);
		} catch (final Throwable error) {
			LOGGER.error("The filter of a drop target failed: the drop is refused", error);
			return false;
		}
	}

	/** Whether the target takes a payload at a point of the window. */
	boolean takes(final DragPayload payload, final Vector2f pos, final Widget source) {
		if (!takes(payload)) {
			return false;
		}
		return this.place == null || this.place.accepts(payload, pos, source);
	}

	void fireEnter(final DragPayload payload) {
		fire(this.enterListeners, payload, "onDragEnter");
	}

	void fireLeave(final DragPayload payload) {
		if (this.place != null) {
			this.place.clear();
		}
		fire(this.leaveListeners, payload, "onDragLeave");
	}

	void fireDrop(final Drop drop) {
		if (this.place != null) {
			try {
				this.place.drop(drop);
			} catch (final Throwable error) {
				LOGGER.error("A drop failed", error);
			}
			this.place.clear();
		}
		fire(this.dropListeners, drop, "onDrop");
	}

	private static <V> void fire(final List<Consumer<V>> listeners, final V value, final String what) {
		for (final Consumer<V> listener : new ArrayList<>(listeners)) {
			try {
				listener.accept(value);
			} catch (final Throwable error) {
				LOGGER.error("{} failed", what, error);
			}
		}
	}
}
