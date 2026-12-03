package org.atriasoft.ewol.widget.notification;

import org.atriasoft.esignal.Connection;
import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.DimensionBorderRadius;
import org.atriasoft.etk.DimensionInsets;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;

/**
 * Individual toast notification widget.
 * Composed of a Box containing a title, description, and close button.
 */
public class Toast {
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

	/** Signal emitted when the toast requests dismissal (close clicked or timeout) */
	public final SignalEmpty signalDismiss = new SignalEmpty();

	private final ToastType type;
	private final String title;
	private final String description;
	private float timeoutSeconds;
	private float elapsedSeconds = 0.0f;

	private final Box rootBox;
	@SuppressWarnings("unused")
	private final Connection closeConnection;

	// Per-toast overrides (null = use global default)
	private Gravity overridePosition;
	private Float overrideWidth;
	private Float overrideTimeout;

	public Toast(final ToastType type, final String title, final String description,
			final ToastConfig config) {
		this.type = type;
		this.title = title;
		this.description = description;
		this.timeoutSeconds = config.getTimeoutSeconds();

		// Title label (bold), in the text color of the toast's style
		final Label titleLabel = new Label("<b>" + escapeXml(title) + "</b>");
		titleLabel.setPropertyFontSize(config.getTitleFontSize());
		titleLabel.setPropertyAutoTranslate(false);
		titleLabel.setPropertyExpand(Vector2b.TRUE_FALSE);
		titleLabel.setPropertyFill(Vector2b.TRUE_FALSE);
		titleLabel.setPropertyGravity(Gravity.LEFT);

		// Description label, in the text color of the style "Toast.description" (else the toast's)
		final Label descriptionLabel = new Label(escapeXml(description));
		descriptionLabel.setPropertyStyle(DESCRIPTION_STYLE);
		descriptionLabel.setPropertyFontSize(config.getDescriptionFontSize());
		descriptionLabel.setPropertyAutoTranslate(false);
		descriptionLabel.setPropertyExpand(Vector2b.TRUE_FALSE);
		descriptionLabel.setPropertyFill(Vector2b.TRUE_FALSE);
		descriptionLabel.setPropertyGravity(Gravity.LEFT);

		// The icon of the type, in its accent color (the "accent-color" of the type's style)
		final Icon typeIcon = new AccentIcon(type);
		typeIcon.icon(type.iconName());
		typeIcon.setPropertyIconSize(new Dimension2f(new Vector2f(TYPE_ICON_SIZE, TYPE_ICON_SIZE), Distance.PIXEL));
		typeIcon.setPropertyExpand(Vector2b.FALSE);
		typeIcon.setPropertyFill(Vector2b.FALSE);
		typeIcon.setPropertyGravity(Gravity.TOP);

		// Close icon, in the text color of the style "Toast.close" (else the toast's)
		final Icon closeIcon = Icon.create("close")
				.background(Color.NONE);
		closeIcon.setPropertyStyle(CLOSE_STYLE);
		closeIcon.setPropertyIconSize(new Dimension2f(new Vector2f(CLOSE_ICON_SIZE, CLOSE_ICON_SIZE), Distance.PIXEL));
		closeIcon.setPropertyMinSize(new Dimension2f(
				new Vector2f(CLOSE_ICON_SIZE, CLOSE_ICON_SIZE), Distance.PIXEL));
		closeIcon.setPropertyExpand(Vector2b.FALSE);
		closeIcon.setPropertyGravity(Gravity.TOP);
		this.closeConnection = closeIcon.signalPressed.connect(this::onCloseClicked);

		// Text column: vertical sizer with title + description
		final Column textColumn = Column.create()
				.add(titleLabel)
				.add(descriptionLabel);
		textColumn.setPropertyExpand(Vector2b.TRUE_FALSE);
		textColumn.setPropertyFill(Vector2b.TRUE_FALSE);
		textColumn.setPropertyGravity(Gravity.TOP_LEFT);

		// Main horizontal layout: type icon, text column, close icon
		final Row mainRow = Row.create()
				.add(typeIcon)
				.add(textColumn)
				.add(closeIcon)
				.gap(ROW_GAP);
		mainRow.setPropertyExpand(Vector2b.TRUE_FALSE);
		mainRow.setPropertyFill(Vector2b.TRUE_FALSE);
		mainRow.setPropertyGravity(Gravity.TOP_LEFT);

		// Root box: the theme's "Toast.info", "Toast.warning", "Toast.error" styles (a raised card, its
		// margin keeps room for its shadow); the frame metrics of the config win over them.
		this.rootBox = new Box();
		this.rootBox.setPropertyStyle(type.styleName());
		this.rootBox.setPropertyBorderWidth(new DimensionInsets(config.getBorderWidth()));
		this.rootBox.setPropertyBorderRadius(new DimensionBorderRadius(config.getBorderRadius()));
		this.rootBox.setPropertyPadding(new DimensionInsets(config.getPadding()));
		this.rootBox.setPropertyExpand(Vector2b.FALSE);
		this.rootBox.setPropertyFill(Vector2b.TRUE_FALSE);
		// The min size of a box is the one of its content: the frame (border, padding) is the
		// configured width, the margin comes around it.
		final float contentWidth = Math.max(0.0f,
				config.getWidth() - 2.0f * (config.getPadding() + config.getBorderWidth()));
		this.rootBox.setPropertyMinSize(new Dimension2f(new Vector2f(contentWidth, 0), Distance.PIXEL));
		this.rootBox.setPropertyMaxSize(new Dimension2f(new Vector2f(contentWidth, Float.MAX_VALUE), Distance.PIXEL));
		this.rootBox.setSubWidget(mainRow);
	}

	/**
	 * @return the room kept around the frame of the toast for its shadow (the margin of its box)
	 */
	public Insets getShadowMargin() {
		return this.rootBox.getPropertyMargin().getPixel();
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

	private void onCloseClicked() {
		this.signalDismiss.emit();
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
		return this.rootBox;
	}

	/**
	 * Position and size the toast at the given location.
	 */
	public void layoutAt(final Vector2f origin, final Vector2f size) {
		this.rootBox.calculateMinMaxSize();
		this.rootBox.setOrigin(origin);
		this.rootBox.setSize(size);
		this.rootBox.onChangeSize();
	}

	/**
	 * Get the calculated minimum size of the toast.
	 */
	public Vector2f getCalculatedMinSize() {
		this.rootBox.calculateMinMaxSize();
		return this.rootBox.getCalculateMinSize();
	}

	/**
	 * Regenerate the display of the toast, called on each frame: only what changed is built again
	 * (a new place or size, a hovered close icon, a new theme mark their widget to redraw). Marking
	 * the whole toast here rebuilt its frame and its shadow on each frame, and asked for one more.
	 */
	public void regenerate() {
		this.rootBox.systemRegenerateDisplay();
	}

	/**
	 * Draw the toast.
	 */
	public void draw(final DrawProperty displayProp) {
		this.rootBox.systemDraw(displayProp);
	}

	// Per-toast overrides (fluent API)

	public Toast overridePosition(final Gravity position) {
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

	public Gravity getOverridePosition() {
		return this.overridePosition;
	}

	public Float getOverrideWidth() {
		return this.overrideWidth;
	}

	public Float getOverrideTimeout() {
		return this.overrideTimeout;
	}

	private static String escapeXml(final String text) {
		if (text == null) {
			return "";
		}
		return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
