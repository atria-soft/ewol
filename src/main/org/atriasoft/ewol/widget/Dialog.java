/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.DimensionBorderRadius;
import org.atriasoft.etk.DimensionInsets;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeyStatus;

/**
 * Dialog is a structured popup with a title bar (including a close button),
 * a content area, and a footer button bar.
 *
 * <p>Structure:</p>
 * <pre>
 * Dialog (overlay)
 *   └── dialogBox (centered, 80%x80% by default)
 *         └── mainSizer (vertical)
 *               ├── titleBar (title label + close icon)
 *               ├── contentBox (user content)
 *               └── footerBox (user buttons)
 * </pre>
 *
 * <p>Example usage:</p>
 * <pre>{@code
 * Dialog dialog = Dialog.create()
 *     .title("My Dialog")
 *     .content(myContentWidget)
 *     .footer(Button.create("OK").onClick(() -> dialog.autoDestroy()))
 *     .footer(Button.create("Cancel").onClick(() -> dialog.autoDestroy()));
 *
 * windows.popUpWidgetPush(dialog);
 * }</pre>
 *
 * <p>Keyboard: Escape cancels ({@link #cancel()}: the {@link #onCancel(Runnable) cancel action} if
 * one is set, else the dialog closes), Enter runs the {@link #defaultButton(Button) default button}
 * unless the focused widget took the key (an {@link TextField} that validates, a button, a list).
 * The default button is the primary one: it gets the PRIMARY variant and stays the last of the
 * footer, at the right, after the secondary ones.</p>
 */
public class Dialog extends Popup {

	// ========================================================================
	// Colors: the theme ("Dialog", "Dialog.frame", "Dialog.header", "Dialog.content",
	// "Dialog.footer", "Dialog.close" styles), unless a skin is set
	// ========================================================================

	/** The style of the frame of a dialog of the theme: a raised surface. */
	private static final String FRAME_STYLE = "Dialog.frame";
	/** The style of the frame of a skinned dialog: plain, the skin colours its parts. */
	private static final String SKINNED_FRAME_STYLE = "Box";
	/** The label style of the title. */
	public static final String TITLE_STYLE = "Dialog.title";
	// The measures a skinned dialog keeps (the theme's when the skins were made): its look does not
	// move with the theme.
	private static final DimensionInsets SKIN_BAR_PADDING = new DimensionInsets(8, 12);
	private static final DimensionInsets SKIN_CONTENT_PADDING = new DimensionInsets(12);
	private static final DimensionInsets SKIN_CLOSE_PADDING = new DimensionInsets(2);
	private static final DimensionBorderRadius SKIN_HEADER_RADIUS = new DimensionBorderRadius(8, 8, 0, 0);
	private static final DimensionBorderRadius SKIN_FOOTER_RADIUS = new DimensionBorderRadius(0, 0, 8, 8);

	/** Skin given to the new dialogs, null to let them follow the theme. */
	private static volatile DialogSkin defaultSkin = null;

	/**
	 * Set the skin of every dialog created afterwards: its colours win over the
	 * theme. A dialog without skin follows the current theme, switched with
	 * {@code ThemeManager.set(...)}, which needs no skin.
	 * @param skin the skin, null to let the new dialogs follow the theme
	 */
	public static void setDefaultSkin(final DialogSkin skin) {
		defaultSkin = skin;
	}

	/**
	 * @return the skin given to the new dialogs, the one of the current theme if none is set
	 */
	public static DialogSkin getDefaultSkin() {
		final DialogSkin skin = defaultSkin;
		return skin != null ? skin : DialogSkin.fromTheme(ThemeManager.get());
	}

	// ========================================================================
	// Signal
	// ========================================================================

	public final SignalEmpty signalClose = new SignalEmpty();

	// ========================================================================
	// Internal widgets
	// ========================================================================

	private final Label titleLabel;
	private final Button closeButton;
	private final Box contentBox;
	private final LinearLayout footerSizer;
	private final Box dialogBox;
	private final Icon closeIcon;
	private Box titleBar;
	private Box footerBox;
	/** The skin set on this dialog, null when it follows the theme. */
	private DialogSkin skin = null;
	/** The button Enter presses, null when none is chosen. */
	private Button defaultButton = null;
	/** What Escape does instead of closing, null to close. */
	private Runnable cancelAction = null;
	/** The dialog is closing (or closed): {@link #handleClose()} does nothing more. */
	private boolean closing = false;

	// ========================================================================
	// Properties
	// ========================================================================

	private String propertyTitle = ETranslate.tr("ewol.dialog.title");

	// ========================================================================
	// Constructor
	// ========================================================================

	public Dialog() {
		// Override Popup defaults: Popup sets minSize=80% and expand=FALSE,
		// but Dialog needs to fill the entire window for the overlay effect.
		this.propertyMinSize = new Dimension2f(new Vector2f(100, 100), Distance.POURCENT);
		setExpand(Vector2b.TRUE);
		setFill(Vector2b.TRUE);

		// The overlay, the frame, its bars and the close button take their look
		// from the theme, unless a skin is set (setSkin).

		// Title label (its font from the theme's "Dialog.title" label style)
		this.titleLabel = new Label(this.propertyTitle);
		this.titleLabel.setStyleName(TITLE_STYLE);
		this.titleLabel.setExpand(Vector2b.TRUE_FALSE);
		this.titleLabel.setFill(Vector2b.TRUE_FALSE);

		// Close button (X)
		final Icon closeIcon = Icon.create("close");
		this.closeIcon = closeIcon;
		closeIcon.setIconSize(new Dimension2f(new Vector2f(16, 16), Distance.PIXEL));
		closeIcon.setExpand(Vector2b.FALSE);
		this.closeButton = new Button();
		this.closeButton.setExpand(Vector2b.FALSE);
		this.closeButton.setFill(Vector2b.FALSE);
		this.closeButton.setStyleName("Dialog.close");
		// Escape closes too: Tab goes from the content to the footer, not to the title bar
		this.closeButton.setTabStop(false);
		this.closeButton.setSubWidget(closeIcon);
		this.closeButton.signalClick.connectAuto(this, Dialog::onCloseClicked);

		// Content area
		this.contentBox = new Box();
		this.contentBox.setStyleName("Dialog.content");
		this.contentBox.setExpand(Vector2b.TRUE);
		this.contentBox.setFill(Vector2b.TRUE);

		// Footer sizer: the buttons at the right end (those that do not expand), the "gap" of the
		// theme's "Dialog.footer" style between them
		this.footerSizer = new LinearLayout(LinearLayout.DisplayMode.HORIZONTAL);
		this.footerSizer.setExpand(Vector2b.TRUE_FALSE);
		this.footerSizer.setFill(Vector2b.TRUE_FALSE);
		this.footerSizer.setGravity(Gravity.RIGHT);

		// Build the dialog structure
		this.dialogBox = buildDialogBox();

		// Set as the Popup's content
		setSubWidget(this.dialogBox);

		setFocusable(true);
		if (defaultSkin != null) {
			setSkin(defaultSkin);
		}
	}

	/**
	 * Dress this dialog with a skin (colours of the overlay, panels, border,
	 * close icon and title): they win over the theme, also after a theme switch.
	 * @param skin the skin, null to follow the theme again
	 */
	public void setSkin(final DialogSkin skin) {
		this.skin = skin;
		// A skin keeps the look it was made for: a plain frame (no rounded surface, no shadow) and a
		// plain title; without one, the frame and the title of the theme.
		this.dialogBox.setStyleName(skin == null ? FRAME_STYLE : SKINNED_FRAME_STYLE);
		this.titleLabel.setStyleName(skin == null ? TITLE_STYLE : null);
		// ... and the measures it was drawn with; null gives them back to the theme
		this.titleBar.setPadding(skin == null ? null : SKIN_BAR_PADDING);
		this.titleBar.setCornerRadius(skin == null ? null : SKIN_HEADER_RADIUS);
		this.contentBox.setPadding(skin == null ? null : SKIN_CONTENT_PADDING);
		this.footerBox.setPadding(skin == null ? null : SKIN_BAR_PADDING);
		this.footerBox.setCornerRadius(skin == null ? null : SKIN_FOOTER_RADIUS);
		this.closeButton.setPadding(skin == null ? null : SKIN_CLOSE_PADDING);
		this.footerSizer.setGravity(skin == null ? Gravity.RIGHT : Gravity.CENTER);
		// null colours give each part back to the theme
		setBackground(skin == null ? null : skin.overlay());
		this.closeIcon.setTint(skin == null ? null : skin.icon());
		this.closeButton.setBackground(skin == null ? null : skin.headerFooter());
		this.contentBox.setBackground(skin == null ? null : skin.content());
		this.contentBox.setBorderColor(skin == null ? null : skin.border());
		this.titleBar.setBackground(skin == null ? null : skin.headerFooter());
		this.footerBox.setBackground(skin == null ? null : skin.headerFooter());
		this.titleLabel.setTextColor(skin == null ? null : skin.title());
		markToRedrawTree();
	}

	/**
	 * @return the skin of this dialog, the one of the current theme if none is set
	 */
	public DialogSkin getSkin() {
		return this.skin != null ? this.skin : DialogSkin.fromTheme(ThemeManager.get());
	}

	/**
	 * Fluent method to set the skin.
	 * @param skin the skin
	 * @return this dialog for chaining
	 */
	public Dialog skin(final DialogSkin skin) {
		setSkin(skin);
		return this;
	}

	// ========================================================================
	// Layout
	// ========================================================================

	/**
	 * The frame of a dialog is its dialog box: the veil around it is "outside".
	 */
	@Override
	protected boolean isInsideFrame(final Vector2f pos) {
		final Vector2f start = this.dialogBox.getOrigin();
		final Vector2f stop = start.add(this.dialogBox.getSize());
		return pos.x() >= start.x() && pos.x() < stop.x() && pos.y() >= start.y() && pos.y() < stop.y();
	}

	/**
	 * A click on the veil, when {@link #closeOnOutsideClick(boolean)} is set, is a cancel.
	 */
	@Override
	protected void onOutsideClick() {
		cancel();
	}

	@Override
	public void calculateMinMaxSize() {
		// The room between the footer's widgets comes from the theme (it may change with it), none with a skin
		this.footerSizer.setGap(
				this.skin != null ? 0.0f : this.footerBox.getStyle().number("gap", StyleState.NORMAL, 0.0f));
		super.calculateMinMaxSize();
	}

	// ========================================================================
	// Drawing: the veil, then the shadow of the frame over it
	// ========================================================================

	/**
	 * The shadow of the "Dialog" style is the one of the dialog frame: it is drawn over the veil
	 * ({@link #regenerateDisplay()}), not under the whole dialog.
	 */
	@Override
	protected void drawShadow(final BorderRadius radius) {}

	@Override
	public void regenerateDisplay() {
		super.regenerateDisplay();
		if (this.skin != null) {
			// a skin keeps its plain frame
			return;
		}
		final Style style = getStyle();
		final int state = getStyleState();
		final Color color = style.color("shadow-color", state);
		if (color == null || color.a() <= 0.0f) {
			return;
		}
		final float blur = style.number("shadow-blur", state, 0.0f);
		final float offset = style.number("shadow-offset", state, 0.0f);
		final Vector2f frameStart = this.dialogBox.getOrigin().less(this.origin).less(0, offset);
		final Vector2f frameStop = frameStart.add(this.dialogBox.getSize());
		this.vectorialDraw.shadow(frameStart, frameStop, this.dialogBox.getCornerRadius().getPixel().getMax(),
				blur, color);
		this.vectorialDraw.flush();
	}

	@Override
	public void onChangeSize() {
		markToRedraw();
		if (this.propertyHide) {
			return;
		}
		if (this.subWidget == null) {
			return;
		}
		// The dialogBox has expand=FALSE so Box.onChangeSize() would give it
		// this.minSize (= 100% of window), making it fill the entire overlay.
		// Instead, use the child's own calculated size, clamped by its maxSize.
		final Insets offsetSubWidget = getBorderAggregation();
		final Vector2f availableSize = this.size.less(offsetSubWidget.toVector2f());
		final Vector2f childMin = this.subWidget.getCalculateMinSize();
		final Vector2f childMax = this.subWidget.getCalculateMaxSize();
		// Clamp child size between its min and max, within available space
		final float childW = Math.min(Math.min(childMax.x(), availableSize.x()), Math.max(childMin.x(), availableSize.x()));
		final float childH = Math.min(Math.min(childMax.y(), availableSize.y()), Math.max(childMin.y(), availableSize.y()));
		final Vector2f subWidgetSize = new Vector2f(childW, childH).clipInteger();
		// Center the dialogBox within the overlay
		final Vector2f freeSpace = availableSize.less(subWidgetSize);
		final Vector2f childOrigin = this.origin.add(offsetSubWidget.getOrigin())
				.add(new Vector2f(freeSpace.x() / 2.0f, freeSpace.y() / 2.0f)).clipInteger();
		this.subWidget.setOrigin(childOrigin);
		this.subWidget.setSize(subWidgetSize);
		this.subWidget.onChangeSize();
	}

	// ========================================================================
	// Layout construction
	// ========================================================================

	private Box buildTitleBar() {
		final Box bar = new Box();
		this.titleBar = bar;
		bar.setStyleName("Dialog.header");
		bar.setExpand(Vector2b.TRUE_FALSE);
		bar.setFill(Vector2b.TRUE_FALSE);

		final LinearLayout titleSizer = new LinearLayout(LinearLayout.DisplayMode.HORIZONTAL);
		titleSizer.setExpand(Vector2b.TRUE_FALSE);
		titleSizer.setFill(Vector2b.TRUE_FALSE);
		titleSizer.subWidgetAdd(this.titleLabel);

		// Expanding spacer pushes close icon to the right
		final Spacer expandSpacer = new Spacer();
		expandSpacer.setExpand(Vector2b.TRUE_FALSE);
		titleSizer.subWidgetAdd(expandSpacer);

		titleSizer.subWidgetAdd(this.closeButton);

		bar.setSubWidget(titleSizer);
		return bar;
	}

	private Box buildFooterBox() {
		final Box footer = new Box();
		this.footerBox = footer;
		footer.setStyleName("Dialog.footer");
		footer.setExpand(Vector2b.TRUE_FALSE);
		footer.setFill(Vector2b.TRUE_FALSE);
		footer.setSubWidget(this.footerSizer);
		return footer;
	}

	private Box buildDialogBox() {
		final Box dialog = new Box();
		dialog.setStyleName(FRAME_STYLE);
		dialog.setMinSize(new Dimension2f(new Vector2f(80, 80), Distance.POURCENT));
		dialog.setMaxSize(new Dimension2f(new Vector2f(80, 80), Distance.POURCENT));
		dialog.setExpand(Vector2b.FALSE);
		dialog.setFill(Vector2b.FALSE);

		final LinearLayout mainSizer = new LinearLayout(LinearLayout.DisplayMode.VERTICAL);
		mainSizer.setExpand(Vector2b.TRUE);
		mainSizer.setFill(Vector2b.TRUE);
		mainSizer.setLockExpand(Vector2b.TRUE);
		dialog.setSubWidget(mainSizer);

		mainSizer.subWidgetAdd(buildTitleBar());
		mainSizer.subWidgetAdd(this.contentBox);
		mainSizer.subWidgetAdd(buildFooterBox());

		return dialog;
	}

	// ========================================================================
	// Close behavior
	// ========================================================================

	static void onCloseClicked(final Dialog self) {
		self.handleClose();
	}

	/**
	 * Called when the close button is clicked.
	 * Default: emit signalClose and destroy.
	 * Subclasses can override to add pre-close logic.
	 */
	protected void handleClose() {
		// once: a key or a click that arrives late must not emit signalClose again
		if (this.closing || isDestroyed()) {
			return;
		}
		this.closing = true;
		this.signalClose.emit();
		autoDestroy();
	}

	// ========================================================================
	// Keyboard: Escape cancels, Enter presses the default button
	// ========================================================================

	/**
	 * Cancel the dialog, as Escape does: run the cancel action set with {@link #onCancel(Runnable)},
	 * else close ({@link #handleClose()}: {@link #signalClose} is emitted and the dialog destroyed).
	 * The cancel action replaces the closing: it closes the dialog itself ({@code dialog::destroy}),
	 * or does not (to ask for a confirmation first).
	 */
	public void cancel() {
		if (isDestroyed()) {
			return;
		}
		final Runnable action = this.cancelAction;
		if (action != null) {
			action.run();
		} else {
			handleClose();
		}
	}

	/**
	 * Set what Escape (and a click outside, with {@link #closeOnOutsideClick(boolean)}) does.
	 * @param action the action, replacing the closing; null to close again
	 */
	public void setCancelAction(final Runnable action) {
		this.cancelAction = action;
	}

	/**
	 * Fluent method to set what Escape does.
	 * @param action the action, replacing the closing (it must close the dialog if it should close)
	 * @return this dialog for chaining
	 */
	public Dialog onCancel(final Runnable action) {
		setCancelAction(action);
		return this;
	}

	/**
	 * Choose the button Enter presses: the main action of the dialog. It gets the PRIMARY variant
	 * (a DANGER one keeps its look: a destructive main action stays red) and takes the last place of
	 * the footer, at the right; the buttons added afterwards are placed before it.
	 * @param button the button, null for none
	 */
	public void setDefaultButton(final Button button) {
		final Button previous = this.defaultButton;
		if (previous == button) {
			return;
		}
		this.defaultButton = button;
		if (previous != null && ButtonVariant.PRIMARY.styleName().equals(previous.getStyleName())) {
			previous.setVariant(null);
		}
		if (button == null) {
			return;
		}
		if (!ButtonVariant.DANGER.styleName().equals(button.getStyleName())) {
			button.setVariant(ButtonVariant.PRIMARY);
		}
		moveDefaultButtonLast();
	}

	/**
	 * @return the button Enter presses, null when none is chosen
	 */
	public Button getDefaultButton() {
		return this.defaultButton;
	}

	/**
	 * Fluent method to choose the button Enter presses.
	 * @param button the main button of the dialog (primary variant, last of the footer)
	 * @return this dialog for chaining
	 */
	public Dialog defaultButton(final Button button) {
		setDefaultButton(button);
		return this;
	}

	/**
	 * Press the default button, as Enter does.
	 * @return true when there is one and it is enabled (it has been clicked)
	 */
	public boolean activateDefaultButton() {
		final Button button = this.defaultButton;
		if (isDestroyed() || button == null || button.isDisabled() || !button.isVisible()) {
			return false;
		}
		button.signalClick.emit();
		return true;
	}

	/** Keep the default button the last of the footer. */
	private void moveDefaultButtonLast() {
		final Button button = this.defaultButton;
		final List<Widget> widgets = this.footerSizer.getSubWidgets();
		if (button == null || widgets.isEmpty() || !widgets.contains(button)
				|| widgets.get(widgets.size() - 1) == button) {
			return;
		}
		this.footerSizer.subWidgetRemove(button);
		this.footerSizer.subWidgetAdd(button);
	}

	/**
	 * What Escape does. Default: {@link #cancel()}. A subclass with a state to leave first (a field
	 * being edited, a search to clear) takes the key here and gives it back with {@code cancel()}.
	 * @return true when the key was used
	 */
	protected boolean onEscape() {
		cancel();
		return true;
	}

	private static boolean isKey(final EventEntry event, final char key) {
		return event.type() == KeyKeyboard.CHARACTER && event.status() == KeyStatus.down
				&& event.getChar() != null && event.getChar() == key;
	}

	private static boolean isEnter(final EventEntry event) {
		return isKey(event, '\r') || isKey(event, '\n');
	}

	/**
	 * Escape and Enter of the dialog. A key reaches the widget that has the focus through its
	 * parents, the outermost first: the dialog would see Enter before an {@link TextField} that
	 * validates with it, Escape before a widget that leaves its own state with it. So these two keys
	 * (a real press: an auto-repeat is for the widgets, it must not confirm a dialog again or close
	 * the ones below) are offered first to the focused widget and the widgets around it up to the
	 * dialog, the closest first, once; only a key none of them used is the dialog's: Escape cancels
	 * ({@link #onEscape()}), Enter presses the default button. A dialog that is destroyed takes no key.
	 */
	@Override
	public boolean systemEventEntry(final EntrySystem event) {
		if (isDestroyed()) {
			return false;
		}
		final EventEntry entry = event.event();
		final boolean escape = isKey(entry, (char) 0x1B);
		if (entry.repeat() || !(escape || isEnter(entry))) {
			return super.systemEventEntry(event);
		}
		final Widget up = getParentWidget();
		if (up != null && up.systemEventEntry(event)) {
			return true;
		}
		if (!offerToFocusedWidget(entry) && !isDisabled()) {
			if (escape) {
				onEscape();
			} else {
				activateDefaultButton();
			}
		}
		// every widget of the chain had its turn: the key is not offered a second time
		return true;
	}

	private boolean offerToFocusedWidget(final EventEntry event) {
		// the widgets from the focused one up to this dialog; none when the focus is elsewhere
		final List<Widget> path = new ArrayList<>();
		Widget widget = getWidgetManager().focusGet();
		while (widget != null && widget != this) {
			path.add(widget);
			widget = widget.getParentWidget();
		}
		if (widget == null) {
			return false;
		}
		for (final Widget it : path) {
			if (!it.isDisabled() && it.onEventEntry(event)) {
				return true;
			}
		}
		return false;
	}

	// ========================================================================
	// Content and Footer API
	// ========================================================================

	/**
	 * Set the content widget displayed in the dialog body.
	 * @param widget the content widget
	 */
	public void setContentWidget(final Widget widget) {
		this.contentBox.setSubWidget(widget);
	}

	/**
	 * Get the content area Box (for advanced customization).
	 * @return the content Box
	 */
	protected Box getContentBox() {
		return this.contentBox;
	}

	/**
	 * Add a widget to the footer button bar, at the right end, before the {@link #setDefaultButton
	 * default button} that stays the last.
	 * @param widget the widget to add (typically a Button or Spacer)
	 */
	public void addFooterWidget(final Widget widget) {
		this.footerSizer.subWidgetAdd(widget);
		// the primary button stays the last, at the right: the secondary ones go before it
		moveDefaultButtonLast();
	}

	/**
	 * @return the widgets of the footer, in order (a copy)
	 */
	public List<Widget> getFooterWidgets() {
		return List.copyOf(this.footerSizer.getSubWidgets());
	}

	/**
	 * Get the footer LinearLayout directly (for advanced customization).
	 * @return the footer LinearLayout
	 */
	protected LinearLayout getFooterSizer() {
		return this.footerSizer;
	}

	// ========================================================================
	// Property accessors
	// ========================================================================

	public String getTitle() {
		return this.propertyTitle;
	}

	public void setTitle(final String title) {
		if (this.propertyTitle.equals(title)) {
			return;
		}
		this.propertyTitle = title;
		this.titleLabel.setText(this.propertyTitle);
	}

	/**
	 * Set the dialog box size using pixel dimensions.
	 * @param minWidth minimum width in pixels
	 * @param minHeight minimum height in pixels
	 * @param maxWidth maximum width in pixels
	 * @param maxHeight maximum height in pixels
	 */
	public void setDialogSize(final float minWidth, final float minHeight,
	                           final float maxWidth, final float maxHeight) {
		this.dialogBox.setMinSize(
				new Dimension2f(new Vector2f(minWidth, minHeight), Distance.PIXEL));
		this.dialogBox.setMaxSize(
				new Dimension2f(new Vector2f(maxWidth, maxHeight), Distance.PIXEL));
	}

	/**
	 * Set the dialog box size using percentage dimensions.
	 * @param widthPercent width as percentage (0-100)
	 * @param heightPercent height as percentage (0-100)
	 */
	public void setDialogSizePercent(final float widthPercent, final float heightPercent) {
		this.dialogBox.setMinSize(
				new Dimension2f(new Vector2f(widthPercent, heightPercent), Distance.POURCENT));
		this.dialogBox.setMaxSize(
				new Dimension2f(new Vector2f(widthPercent, heightPercent), Distance.POURCENT));
	}

	// ========================================================================
	// Helper methods
	// ========================================================================

	/**
	 * Create a horizontal spacer with fixed width.
	 * @param width width in pixels
	 * @return a new Spacer widget
	 */
	protected static Spacer createHorizontalSpacer(final float width) {
		final Spacer spacer = new Spacer();
		spacer.setMinSize(new Dimension2f(new Vector2f(width, 0), Distance.PIXEL));
		return spacer;
	}

	/**
	 * Create a vertical spacer with fixed height.
	 * @param height height in pixels
	 * @return a new Spacer widget
	 */
	protected static Spacer createVerticalSpacer(final float height) {
		final Spacer spacer = new Spacer();
		spacer.setMinSize(new Dimension2f(new Vector2f(0, height), Distance.PIXEL));
		return spacer;
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new Dialog.
	 * @return a new Dialog
	 */
	public static Dialog create() {
		return new Dialog();
	}

	/**
	 * Fluent method to set the title.
	 * @param title the dialog title
	 * @return this dialog for chaining
	 */
	public Dialog title(final String title) {
		setTitle(title);
		return this;
	}

	/**
	 * Fluent method to set the content widget.
	 * Overrides Popup.content() to set the dialog body content
	 * instead of the raw Popup child.
	 * @param widget the content widget
	 * @return this dialog for chaining
	 */
	@Override
	public Dialog content(final Widget widget) {
		setContentWidget(widget);
		return this;
	}

	/**
	 * Fluent method to add a footer widget.
	 * @param widget the widget to add to the footer
	 * @return this dialog for chaining
	 */
	public Dialog footer(final Widget widget) {
		addFooterWidget(widget);
		return this;
	}

	/**
	 * Fluent method to set dialog size in pixels.
	 * @param minW minimum width
	 * @param minH minimum height
	 * @param maxW maximum width
	 * @param maxH maximum height
	 * @return this dialog for chaining
	 */
	public Dialog dialogSize(final float minW, final float minH,
	                          final float maxW, final float maxH) {
		setDialogSize(minW, minH, maxW, maxH);
		return this;
	}

	/**
	 * Fluent method to set dialog size in percentage.
	 * @param widthPercent width percentage
	 * @param heightPercent height percentage
	 * @return this dialog for chaining
	 */
	public Dialog dialogSizePercent(final float widthPercent, final float heightPercent) {
		setDialogSizePercent(widthPercent, heightPercent);
		return this;
	}

	/**
	 * Fluent method to connect a close callback.
	 * @param callback the callback to invoke when the dialog is closed
	 * @return this dialog for chaining
	 */
	public Dialog onClose(final Runnable callback) {
		// the signal holds its callbacks weakly: the dialog keeps the connection
		keepConnection(this.signalClose.connect(callback));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Popup
	@Override
	public Dialog closeOnOutsideClick(final boolean closeOnOutside) {
		super.closeOnOutsideClick(closeOnOutside);
		return this;
	}

	// from Box
	@Override
	public Dialog borderWidth(final DimensionInsets borderWidth) {
		super.borderWidth(borderWidth);
		return this;
	}

	@Override
	public Dialog cornerRadius(final DimensionBorderRadius borderRadius) {
		super.cornerRadius(borderRadius);
		return this;
	}

	@Override
	public Dialog borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public Dialog background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public Dialog margin(final DimensionInsets margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Dialog padding(final DimensionInsets padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Dialog border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Dialog cornerRadius(final float radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public Dialog padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Dialog padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public Dialog padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public Dialog margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Dialog margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public Dialog margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from SingleContainer
	@Override
	public Dialog child(final Widget widget) {
		super.child(widget);
		return this;
	}

	// from Widget
	@Override
	public Dialog tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Dialog tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Dialog expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public Dialog expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public Dialog expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public Dialog fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public Dialog fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public Dialog fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public Dialog expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public Dialog expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public Dialog expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public Dialog gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public Dialog visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Dialog minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public Dialog minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public Dialog minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public Dialog minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public Dialog maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public Dialog maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public Dialog maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public Dialog maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
		return this;
	}

	@Override
	public Dialog focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Dialog tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Dialog style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Dialog disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
