/**
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.property;

import java.util.List;

import org.atriasoft.ewol.widget.Widget;

/**
 * The editor of a row: the widgets of its cell, and what the row asks of them (show a value, give back what is being
 * typed, take the error state).
 * @param <T> the type of the value
 */
abstract class PropertyEditor<T> {
	/**
	 * One widget of the cell of the editor.
	 * @param widget the widget
	 * @param flex whether it takes the room that is left (else its natural width)
	 */
	record Part(Widget widget, boolean flex) {}

	/** What a drag on a name (or on the letter of an axis) changes. */
	interface Scrub {
		/** @return the value the drag starts from */
		double start();

		/** @return what a pixel of the drag changes */
		double step();

		/** @return the least value */
		double min();

		/** @return the largest value */
		double max();

		/** Show a value during the drag, without telling the object. */
		void preview(double value);

		/** The drag ended: give the value to the setter. */
		void commit(double value);

		/** The drag was cancelled: show the value of the object again. */
		void cancel();
	}

	private final Property<T> property;
	private final PropertyHost host;
	private boolean loading = false;
	private boolean focused = false;
	/** A drag runs ({@link #submitLive}): the setter follows it, the change is told at its end. */
	private boolean live = false;
	/** The value the getter gave when the drag began. */
	private T liveStart = null;

	PropertyEditor(final Property<T> property, final PropertyHost host) {
		this.property = property;
		this.host = host;
	}

	/** @return the widgets of the cell, in order */
	abstract List<Part> parts();

	/**
	 * Show a value in the widgets, without telling anybody.
	 * @param value the value of the getter
	 */
	abstract void show(T value);

	/** @return whether the user is typing in the editor (a refresh does not overwrite it) */
	boolean editing() {
		return false;
	}

	/** Give what was typed to the setter (Enter, or the focus left the editor). */
	void commitPending() {}

	/** @return whether the editor reads and writes (false for a button, a widget of the application, a text) */
	boolean usesSetter() {
		return true;
	}

	/** @return what a drag on the name of the row changes, null if it changes nothing */
	Scrub nameScrub() {
		return null;
	}

	/**
	 * Show the error state, or end it.
	 * @param invalid whether the value was refused
	 */
	void setInvalid(final boolean invalid) {}

	final Property<T> property() {
		return this.property;
	}

	final boolean isLoading() {
		return this.loading;
	}

	/** @return whether the focus is in the editor */
	final boolean hasFocus() {
		return this.focused;
	}

	final void setEnabled(final boolean enabled) {
		for (final Part part : parts()) {
			part.widget().setDisabled(!enabled);
		}
	}

	/** Read the getter and show it, unless the user is typing. */
	final void load() {
		if (editing()) {
			return;
		}
		reload();
	}

	/** Read the getter and show it, in any case (Escape, a refresh of a row in error). */
	final void reload() {
		this.loading = true;
		try {
			show(this.property.read());
		} finally {
			this.loading = false;
		}
	}

	/**
	 * Give a value to the host.
	 * @param value the value the user gave
	 */
	final void submit(final T value) {
		if (!this.host.isEditable(this.property)) {
			// the row was disabled (or has no setter) while the user was typing: the draft goes, nothing is written
			reload();
			this.host.reject(this.property, null);
			setInvalid(false);
			return;
		}
		setInvalid(!this.host.commit(this.property, value));
	}

	/**
	 * Give a value of a drag that runs: the setter follows it, and one {@link PropertyChange} is told at its end
	 * ({@link #submitLiveEnd()}), from the value before the drag.
	 * @param value the value the user gave
	 */
	final void submitLive(final T value) {
		if (!this.host.isEditable(this.property)) {
			reload();
			return;
		}
		if (!this.live) {
			this.live = true;
			this.liveStart = this.property.read();
		}
		setInvalid(!this.host.commitLive(this.property, value));
	}

	/** The end of a drag given through {@link #submitLive}: one change from the value before it, if it changed. */
	final void submitLiveEnd() {
		if (!this.live) {
			return;
		}
		this.live = false;
		final T before = this.liveStart;
		this.liveStart = null;
		this.host.endLive(this.property, before);
	}

	/**
	 * Refuse what was typed with a message under the row (a text that cannot be read as a value).
	 * @param message the message, null to end the error
	 */
	final void reject(final String message) {
		this.host.reject(this.property, message);
		setInvalid(message != null);
	}

	/**
	 * Follow the focus of a widget of the cell: leaving it gives what was typed.
	 * @param widget a widget of the cell that takes the focus
	 */
	final void track(final Widget widget) {
		widget.onFocus(() -> this.focused = true);
		widget.onBlur(() -> {
			this.focused = false;
			commitPending();
		});
	}

	/**
	 * Round a value to a number of decimals.
	 * @param value the value
	 * @param decimals the decimals
	 * @return the value rounded
	 */
	static double quantize(final double value, final int decimals) {
		double factor = 1.0;
		for (int i = 0; i < decimals; i++) {
			factor *= 10.0;
		}
		return Math.rint(value * factor) / factor;
	}
}
