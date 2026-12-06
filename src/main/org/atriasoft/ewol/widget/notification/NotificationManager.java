package org.atriasoft.ewol.widget.notification;

import java.util.List;

import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Widget;

/**
 * Abstract base class for notification management.
 * Subclass this to provide a custom notification rendering system: {@link #attach(Toast)} gives a toast its
 * configuration, {@link #advance}, {@link #measure}, {@link #place}, {@link #regenerate}, {@link #draw} and
 * {@link #hit} do what a manager does to the toasts it shows, from a class of any package.
 */
public abstract class NotificationManager {

	final ToastConfig config;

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
	 * Count a toast's delay down (what a manager does each frame for the toast it shows): the time is added to the
	 * toast's elapsed time.
	 * @param toast the toast
	 * @param deltaSeconds the seconds since the last call
	 * @return true when its delay is over: the manager closes it ({@code toast.close()})
	 */
	protected final boolean advance(final Toast toast, final float deltaSeconds) {
		return toast.advanceTime(deltaSeconds);
	}

	/**
	 * The room a toast keeps around its frame for its shadow: the frame is the toast's box less this margin.
	 * @param toast the toast
	 * @return the margin, in pixels of the screen
	 */
	protected final Insets getShadowMargin(final Toast toast) {
		return toast.getShadowMargin();
	}

	/**
	 * The size a toast needs, shadow room included (measure it before {@link #place}).
	 * @param toast the toast
	 * @return the least size, in pixels of the screen
	 */
	protected final Vector2f measure(final Toast toast) {
		return toast.getCalculatedMinSize();
	}

	/**
	 * Place a toast: its box (the frame and the room of its shadow) at a position and a size, in the coordinates of
	 * the window.
	 * @param toast the toast
	 * @param origin the bottom left of the box
	 * @param size the size of the box
	 */
	protected final void place(final Toast toast, final Vector2f origin, final Vector2f size) {
		toast.layoutAt(origin, size);
	}

	/**
	 * Build again what changed in a toast (called from {@link #onRegenerateDisplay()}).
	 * @param toast the toast
	 */
	protected final void regenerate(final Toast toast) {
		toast.regenerate();
	}

	/**
	 * Draw a toast (called from {@link #onDraw(DrawProperty)}).
	 * @param toast the toast
	 * @param displayProp the drawing properties given to {@code onDraw}
	 */
	protected final void draw(final Toast toast, final DrawProperty displayProp) {
		toast.draw(displayProp);
	}

	/**
	 * The widget of a toast under a position, the close icon for instance (called from
	 * {@link #getWidgetAtPos(Vector2f)}).
	 * @param toast the toast
	 * @param pos the position in the window
	 * @return the widget, null when none is there
	 */
	protected final Widget hit(final Toast toast, final Vector2f pos) {
		return WidgetInternals.getWidgetAtPos(toast.getRootBox(), pos);
	}

	/**
	 * Take a toast away without closing it (INTERNAL: {@link Toast#close()} calls it; use {@code toast.close()}).
	 * @param toast the toast
	 */
	public abstract void remove(Toast toast);

	/**
	 * Close every toast shown ({@link CloseResult#CANCELLED}: their {@code onClose} listeners run).
	 */
	public abstract void closeAll();

	// -- Rendering interface (called by Window) --

	/**
	 * Called during onLayout to layout toasts relative to window size.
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
	 * The toasts this manager shows now, the oldest first (a test reads them: {@code HeadlessUi.toasts()}); a toast
	 * queued behind the ones shown (past {@code maxVisibleToasts}) is not there yet.
	 * @return a copy of the list, maybe empty
	 */
	public abstract List<Toast> getToasts();

	/**
	 * Check if there are active toasts.
	 * @return true when at least one toast is shown (or queued, for the default manager)
	 */
	public boolean hasActiveToasts() {
		return !getToasts().isEmpty();
	}
}
