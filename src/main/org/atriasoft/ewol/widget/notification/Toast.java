package org.atriasoft.ewol.widget.notification;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.TextBase;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Overlay;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * A toast: a short message at an edge of the window that goes after a delay.
 *
 * <pre>{@code
 * Toast.info("Saved", "map.emap").show();              // or window.notifications().info("Saved", "map.emap")
 * Toast.error("Cannot open", reason).overrideTimeout(8).onClose(result -> ...).show();
 * }</pre>
 *
 * <p>It is an {@link Overlay}: its close icon, the end of its delay and {@link #close()} close it
 * {@link CloseResult#CANCELLED}; it takes no key. A closed toast can be shown again (its delay starts again). Its
 * frame is a Box holding a title, a description and the close icon, in the theme's {@code Toast.info},
 * {@code Toast.warning}, {@code Toast.error} styles.</p>
 */
public final class Toast implements Overlay {
	/** The style of the description (its text color); the toast's style when the theme has none. */
	private static final String DESCRIPTION_STYLE = "Toast.description";
	/** The style of the close icon (its text color). */
	private static final String CLOSE_STYLE = "Toast.close";
	private static final float TYPE_ICON_SIZE = 20.0f;
	private static final float CLOSE_ICON_SIZE = 16.0f;
	private static final float ROW_GAP = 10.0f;

	/** The icon of the type of a toast: it takes the {@code accent-color} of the type's style. */
	private static final class AccentIcon extends Icon {
		private final ToastType type;

		AccentIcon(final ToastType type) {
			this.type = type;
		}

		@Override
		protected Color getThemeTextColor(final int state) {
			return ThemeManager.style(this.type.styleName()).color("accent-color", state);
		}
	}

	private final ToastType type;
	private final String title;
	private final String description;
	private float timeoutSeconds;
	private float elapsedSeconds = 0.0f;

	/** The frame, built with the configuration of the manager that shows the toast first (or the one given). */
	private Box rootBox = null;
	/** The manager that shows the toast, null when it is not shown. */
	private NotificationManager shownBy = null;
	/** The listeners of the closings. */
	private final List<Consumer<CloseResult>> closeListeners = new ArrayList<>();

	// Per-toast overrides (null = use global default)
	private Alignment overridePosition;
	private Float overrideWidth;
	private Float overrideTimeout;

	/**
	 * A toast built with a configuration (its sizes and its delay); {@link #create} leaves it to the manager that
	 * shows it.
	 * @param type the kind of toast (not null)
	 * @param title the title, plain text
	 * @param description the description, plain text
	 * @param config the sizes and the delay (not null)
	 */
	public Toast(final ToastType type, final String title, final String description,
			final ToastConfig config) {
		this(type, title, description);
		build(config);
	}

	private Toast(final ToastType type, final String title, final String description) {
		if (type == null) {
			throw new IllegalArgumentException("Toast: the type is null (ToastType.INFO, WARNING or ERROR)");
		}
		this.type = type;
		this.title = title;
		this.description = description;
	}

	/**
	 * A toast of a type, to show: {@code Toast.create(ToastType.INFO, "Saved", name).show()}.
	 * @param type the kind of toast (not null)
	 * @param title the title, plain text
	 * @param description the description, plain text
	 * @return a new toast, not shown
	 */
	public static Toast create(final ToastType type, final String title, final String description) {
		return new Toast(type, title, description);
	}

	/**
	 * @param title the title, plain text
	 * @param description the description, plain text
	 * @return a new information toast, not shown
	 */
	public static Toast info(final String title, final String description) {
		return create(ToastType.INFO, title, description);
	}

	/**
	 * @param title the title, plain text
	 * @param description the description, plain text
	 * @return a new warning toast, not shown
	 */
	public static Toast warning(final String title, final String description) {
		return create(ToastType.WARNING, title, description);
	}

	/**
	 * @param title the title, plain text
	 * @param description the description, plain text
	 * @return a new error toast, not shown
	 */
	public static Toast error(final String title, final String description) {
		return create(ToastType.ERROR, title, description);
	}

	/** Build the frame with a configuration, once (the delay asked for with overrideTimeout wins). */
	private void build(final ToastConfig config) {
		if (this.rootBox != null) {
			return;
		}
		if (this.overrideTimeout == null) {
			this.timeoutSeconds = config.getTimeoutSeconds();
		}
		final ToastType type = this.type;
		final String title = this.title;
		final String description = this.description;

		// Title label (bold), in the text color of the toast's style
		final Label titleLabel = new Label("")
				.markup("<b>" + TextBase.escapeMarkup(title == null ? "" : title) + "</b>");
		titleLabel.setFontSize(config.getTitleFontSize());
		titleLabel.setAutoTranslate(false);
		// the texts take the width of the card (a click anywhere on it reaches the toast)
		titleLabel.setStretch(true);
		titleLabel.setAlign(Alignment.LEFT);

		// Description label, in the text color of the style "Toast.description" (else the toast's)
		final Label descriptionLabel = new Label(description == null ? "" : description);
		descriptionLabel.setStyleName(DESCRIPTION_STYLE);
		descriptionLabel.setFontSize(config.getDescriptionFontSize());
		descriptionLabel.setAutoTranslate(false);
		descriptionLabel.setStretch(true);
		descriptionLabel.setAlign(Alignment.LEFT);

		// The icon of the type, in its accent color (the "accent-color" of the type's style)
		final Icon typeIcon = new AccentIcon(type);
		typeIcon.icon(type.iconName());
		typeIcon.setIconSize(TYPE_ICON_SIZE);
		typeIcon.setAlign(Alignment.TOP);

		// Close icon, in the text color of the style "Toast.close" (else the toast's)
		final Icon closeIcon = Icon.create("close")
				.secondaryTint(Color.NONE);
		closeIcon.setStyleName(CLOSE_STYLE);
		closeIcon.setIconSize(CLOSE_ICON_SIZE);
		closeIcon.minSize(CLOSE_ICON_SIZE, CLOSE_ICON_SIZE);
		closeIcon.setAlign(Alignment.TOP);
		closeIcon.onClick(this::close);

		// Text column: vertical sizer with title + description
		final Column textColumn = Column.create()
				.add(titleLabel)
				.add(descriptionLabel);
		// the text takes the width between the two icons (the close icon at the right end)
		textColumn.setGrow(1.0f);
		textColumn.setAlign(Alignment.TOP_LEFT);

		// Main horizontal layout: type icon, text column, close icon
		final Row mainRow = Row.create()
				.add(typeIcon)
				.add(textColumn)
				.add(closeIcon)
				.gap(ROW_GAP);
		mainRow.setAlign(Alignment.TOP_LEFT);

		// Root box: the theme's "Toast.info", "Toast.warning", "Toast.error" styles (a raised card, its
		// margin keeps room for its shadow); the frame metrics of the config win over them.
		this.rootBox = new Box();
		this.rootBox.setStyleName(type.styleName());
		this.rootBox.setBorderWidth(new Insets(config.getBorderWidth()));
		this.rootBox.setCornerRadius(new BorderRadius(config.getBorderRadius()));
		this.rootBox.setPadding(new Insets(config.getPadding()));
		// The frame (border, padding) is the configured width: the content is that width without them,
		// the margin comes around it.
		final float contentWidth = Math.max(0.0f,
				config.getWidth() - 2.0f * (config.getPadding() + config.getBorderWidth()));
		mainRow.setWidth(contentWidth);
		this.rootBox.setContent(mainRow);
	}

	/** The frame, built with the default configuration when no manager built it yet. */
	private Box frame() {
		build(new ToastConfig());
		return this.rootBox;
	}

	// ========================================================================
	// Overlay
	// ========================================================================

	@Override
	public Toast show() {
		return show(Overlay.currentWindow(this));
	}

	/**
	 * Show the toast over a window, through its {@link Window#notifications() notification manager}.
	 * @param window the window (not null)
	 * @return this toast
	 */
	@Override
	public Toast show(final Window window) {
		Overlay.checkWindow(window);
		final NotificationManager manager = window.notifications();
		if (this.shownBy == manager) {
			return this;
		}
		if (this.shownBy != null) {
			throw new IllegalStateException("The toast is shown over another window: close() it first");
		}
		manager.show(this);
		return this;
	}

	/**
	 * The manager shows the toast (INTERNAL: called by {@link NotificationManager#show(Toast)}): its frame is built
	 * with the manager's configuration, its delay starts.
	 * @param manager the manager
	 * @param config its configuration
	 */
	void attach(final NotificationManager manager, final ToastConfig config) {
		build(config);
		this.shownBy = manager;
		this.elapsedSeconds = 0.0f;
	}

	@Override
	public boolean isShowing() {
		return this.shownBy != null;
	}

	@Override
	public void close() {
		close(CloseResult.CANCELLED);
	}

	/**
	 * Close the toast: it leaves its manager, then the {@link #onClose} listeners run. Nothing when it is not shown.
	 * @param result how it closed
	 */
	@Override
	public void close(final CloseResult result) {
		Overlay.checkResult(result);
		final NotificationManager manager = this.shownBy;
		if (manager == null) {
			return;
		}
		this.shownBy = null;
		manager.remove(this);
		for (final Consumer<CloseResult> listener : List.copyOf(this.closeListeners)) {
			listener.accept(result);
		}
	}

	/**
	 * Add a listener of each closing (its close icon, the end of its delay, the code). It lives as long as the toast.
	 * @param listener the listener, given how it closed (not null)
	 * @return this toast
	 */
	@Override
	public Toast onClose(final Consumer<CloseResult> listener) {
		if (listener == null) {
			throw new IllegalArgumentException("Toast: the listener of onClose is null");
		}
		this.closeListeners.add(listener);
		return this;
	}

	/**
	 * @return the room kept around the frame of the toast for its shadow (the margin of its box)
	 */
	public Insets getShadowMargin() {
		return frame().getMarginPx();
	}

	/**
	 * Advance the toast elapsed time.
	 * @param deltaSeconds seconds since last call
	 * @return true if the toast has timed out
	 */
	public boolean advanceTime(final float deltaSeconds) {
		if (this.timeoutSeconds <= 0) {
			return false;
		}
		this.elapsedSeconds += deltaSeconds;
		return this.elapsedSeconds >= this.timeoutSeconds;
	}

	public ToastType getType() {
		return this.type;
	}

	public String getTitle() {
		return this.title;
	}

	public String getDescription() {
		return this.description;
	}

	public Box getRootBox() {
		return frame();
	}

	/**
	 * Position and size the toast at the given location.
	 */
	public void layoutAt(final Vector2f origin, final Vector2f size) {
		final Box box = frame();
		WidgetInternals.measure(box);
		WidgetInternals.setOrigin(box, origin);
		WidgetInternals.setSize(box, size);
		WidgetInternals.onLayout(box);
	}

	/**
	 * Get the calculated minimum size of the toast.
	 */
	public Vector2f getCalculatedMinSize() {
		final Box box = frame();
		WidgetInternals.measure(box);
		return box.getMeasuredMinSize();
	}

	/**
	 * Regenerate the display of the toast, called on each frame: only what changed is built again
	 * (a new place or size, a hovered close icon, a new theme mark their widget to redraw). Marking
	 * the whole toast here rebuilt its frame and its shadow on each frame, and asked for one more.
	 */
	public void regenerate() {
		WidgetInternals.systemRegenerateDisplay(frame());
	}

	/**
	 * Draw the toast.
	 */
	public void draw(final DrawProperty displayProp) {
		WidgetInternals.systemDraw(frame(), displayProp);
	}

	// Per-toast overrides (fluent API)

	public Toast overridePosition(final Alignment position) {
		this.overridePosition = position;
		return this;
	}

	public Toast overrideWidth(final float width) {
		this.overrideWidth = width;
		return this;
	}

	public Toast overrideTimeout(final float timeout) {
		this.overrideTimeout = timeout;
		this.timeoutSeconds = timeout;
		return this;
	}

	public Alignment getOverridePosition() {
		return this.overridePosition;
	}

	public Float getOverrideWidth() {
		return this.overrideWidth;
	}

	public Float getOverrideTimeout() {
		return this.overrideTimeout;
	}
}
