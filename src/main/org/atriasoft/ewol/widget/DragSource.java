/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import org.atriasoft.etk.math.Vector2f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Makes a widget a source of drags: the user presses it, moves the pointer past a small distance (the
 * {@code threshold} of the theme, so that a click stays a click), and a ghost of it follows the pointer until the
 * button goes up over a {@link DropTarget} that takes it. Escape, or a release where nothing takes it, sends the ghost
 * back. The widget keeps its own events: a press that does not move is a click as before.
 * <pre>{@code
 * DragSource.of(label, DragPayload.text("Apple")).onDragEnd(end -> status.setText(end.dropped() ? "moved" : "kept"));
 * }</pre>
 * The ghost is a chip with the text of the payload ({@link #label(String)} to change it), or a widget of the
 * application ({@link #ghost(Supplier)}), drawn faded. The events fire on what the user does only.
 */
public final class DragSource {
	private static final Logger LOGGER = LoggerFactory.getLogger(DragSource.class);

	/**
	 * How a drag ended.
	 * @param payload what was dragged
	 * @param dropped true when a target took it, false when it was cancelled (Escape) or refused
	 * @param target the widget that took it, null when it was not dropped
	 */
	public record End(
			DragPayload payload,
			boolean dropped,
			Widget target) {}

	private final Function<Vector2f, DragPayload> payloadAt;
	private String label = null;
	private Supplier<Widget> ghost = null;
	private final List<Consumer<DragPayload>> startListeners = new ArrayList<>();
	private final List<Consumer<End>> endListeners = new ArrayList<>();

	DragSource(final Function<Vector2f, DragPayload> payloadAt) {
		this.payloadAt = payloadAt;
	}

	/**
	 * Make a widget a source of drags of one payload (it replaces the source it had).
	 * @param widget the widget the user drags
	 * @param payload what it carries
	 * @return the source, to set its ghost and its events
	 */
	public static DragSource of(final Widget widget, final DragPayload payload) {
		if (payload == null) {
			throw new IllegalArgumentException("DragSource.of(widget, null): give a payload (DragPayload.text(\"...\"))");
		}
		return at(widget, pos -> payload);
	}

	/**
	 * Make a widget a source of drags whose payload is made when the drag starts (it replaces the source it had).
	 * @param widget the widget the user drags
	 * @param payload what it carries now (null: no drag this time)
	 * @return the source, to set its ghost and its events
	 */
	public static DragSource of(final Widget widget, final Supplier<DragPayload> payload) {
		if (payload == null) {
			throw new IllegalArgumentException("DragSource.of(widget, null): give what makes the payload");
		}
		return at(widget, pos -> payload.get());
	}

	/**
	 * Make a widget a source of drags whose payload depends on where it was pressed (a row of a list).
	 * @param widget the widget the user drags
	 * @param payloadAt the payload for a point of the window where the button went down (null: no drag from there)
	 * @return the source
	 */
	static DragSource at(final Widget widget, final Function<Vector2f, DragPayload> payloadAt) {
		if (widget == null) {
			throw new IllegalArgumentException("DragSource.of(null, ...): give the widget to drag");
		}
		final DragSource source = new DragSource(payloadAt);
		widget.dragSource = source;
		return source;
	}

	/**
	 * The widget is no source of drags any more.
	 * @param widget the widget
	 */
	public static void remove(final Widget widget) {
		if (widget != null) {
			widget.dragSource = null;
		}
	}

	/**
	 * @param widget a widget
	 * @return its source of drags, null when it has none
	 */
	public static DragSource get(final Widget widget) {
		return widget == null ? null : widget.dragSource;
	}

	/**
	 * The text of the chip that follows the pointer (the text of the payload by default).
	 * @param label the text (translated when the application has a translation of it)
	 * @return this source
	 */
	public DragSource label(final String label) {
		this.label = label;
		return this;
	}

	/**
	 * A widget of the application drawn faded under the pointer instead of the chip: made once per drag.
	 * @param ghost what makes it (null: the chip)
	 * @return this source
	 */
	public DragSource ghost(final Supplier<Widget> ghost) {
		this.ghost = ghost;
		return this;
	}

	/**
	 * Called when the user starts a drag (the pointer moved past the threshold).
	 * @param listener takes the payload
	 * @return this source
	 */
	public DragSource onDragStart(final Consumer<DragPayload> listener) {
		this.startListeners.add(listener);
		return this;
	}

	/**
	 * Called when a drag ends: dropped on a target, or cancelled (Escape, a release where nothing takes it).
	 * @param listener takes how it ended
	 * @return this source
	 */
	public DragSource onDragEnd(final Consumer<End> listener) {
		this.endListeners.add(listener);
		return this;
	}

	DragPayload payloadAt(final Vector2f pos) {
		return this.payloadAt.apply(pos);
	}

	String labelFor(final DragPayload payload) {
		return this.label != null ? this.label : payload.text();
	}

	Widget makeGhost() {
		if (this.ghost == null) {
			return null;
		}
		try {
			return this.ghost.get();
		} catch (final Throwable error) {
			LOGGER.error("The ghost of a drag failed: the chip is shown", error);
			return null;
		}
	}

	void fireStart(final DragPayload payload) {
		for (final Consumer<DragPayload> listener : new ArrayList<>(this.startListeners)) {
			try {
				listener.accept(payload);
			} catch (final Throwable error) {
				LOGGER.error("onDragStart failed", error);
			}
		}
	}

	void fireEnd(final End end) {
		for (final Consumer<End> listener : new ArrayList<>(this.endListeners)) {
			try {
				listener.accept(end);
			} catch (final Throwable error) {
				LOGGER.error("onDragEnd failed", error);
			}
		}
	}
}
