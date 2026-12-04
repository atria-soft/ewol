package org.atriasoft.ewol.widget.notification;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Widget;

/**
 * Abstract base class for notification management.
 * Subclass this to provide a custom notification rendering system.
 */
public abstract class NotificationManager {

	protected final ToastConfig config;

	protected NotificationManager(final ToastConfig config) {
		this.config = config != null ? config : new ToastConfig();
	}

	protected NotificationManager() {
		this(new ToastConfig());
	}

	/**
	 * Get the current configuration.
	 */
	public ToastConfig getConfig() {
		return this.config;
	}

	// -- Convenience API --

	/**
	 * Show a WARNING toast.
	 * @param title the title, plain text
	 * @param description the description, plain text
	 * @return the toast shown (to listen to its closing)
	 */
	public Toast warning(final String title, final String description) {
		return show(ToastType.WARNING, title, description);
	}

	/**
	 * Show an INFO toast.
	 * @param title the title, plain text
	 * @param description the description, plain text
	 * @return the toast shown (to listen to its closing)
	 */
	public Toast info(final String title, final String description) {
		return show(ToastType.INFO, title, description);
	}

	/**
	 * Show an ERROR toast.
	 * @param title the title, plain text
	 * @param description the description, plain text
	 * @return the toast shown (to listen to its closing)
	 */
	public Toast error(final String title, final String description) {
		return show(ToastType.ERROR, title, description);
	}

	/**
	 * Show a toast of a type.
	 * @param type the kind of toast (not null)
	 * @param title the title, plain text
	 * @param description the description, plain text
	 * @return the toast shown (to listen to its closing)
	 */
	public Toast show(final ToastType type, final String title, final String description) {
		final Toast toast = Toast.create(type, title, description);
		show(toast);
		return toast;
	}

	/**
	 * Show a toast (what {@link Toast#show()} calls): a manager that is subclassed adds it to what it draws, after
	 * {@link #attach(Toast)}. A toast shown already does not move.
	 * @param toast the toast (not null)
	 */
	public abstract void show(Toast toast);

	/**
	 * Give a toast the configuration of this manager and start its delay: a subclass calls it from
	 * {@link #show(Toast)}.
	 * @param toast the toast
	 */
	protected final void attach(final Toast toast) {
		toast.attach(this, this.config);
	}

	/**
	 * Take a toast away without closing it (INTERNAL: {@link Toast#close()} calls it; use {@code toast.close()}).
	 * @param toast the toast
	 */
	public abstract void remove(Toast toast);

	/**
	 * Close every toast shown ({@link CloseResult#CANCELLED}: their {@code onClose} listeners run).
	 */
	public abstract void dismissAll();

	// -- Rendering interface (called by Window) --

	/**
	 * Called during onChangeSize to layout toasts relative to window size.
	 */
	public abstract void onWindowChangeSize(Vector2f windowSize);

	/**
	 * Called during systemRegenerateDisplay.
	 */
	public abstract void onRegenerateDisplay();

	/**
	 * Called during systemDraw after popups.
	 */
	public abstract void onDraw(DrawProperty displayProp);

	/**
	 * Called during getWidgetAtPos to check if a toast is at the given position.
	 * @return the widget at pos inside a toast, or null
	 */
	public abstract Widget getWidgetAtPos(Vector2f pos);

	/**
	 * Check if there are active toasts.
	 */
	public abstract boolean hasActiveToasts();
}
