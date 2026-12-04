/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.WidgetEvent;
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
 * <p>Keyboard: Escape cancels ({@link #cancel()}: the {@link #cancelAction(Runnable) cancel action} if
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
	private static final Insets SKIN_BAR_PADDING = new Insets(8, 12, 8, 12);
	private static final Insets SKIN_CONTENT_PADDING = new Insets(12);
	private static final Insets SKIN_CLOSE_PADDING = new Insets(2);
	private static final BorderRadius SKIN_HEADER_RADIUS = new BorderRadius(8, 8, 0, 0);
	private static final BorderRadius SKIN_FOOTER_RADIUS = new BorderRadius(0, 0, 8, 8);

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
	// Event
	// ========================================================================

	/** The dialog closed (Escape, its close button, a click outside). */
	public static final WidgetEvent<Void> CLOSE = WidgetEvent.of(Dialog.class, "CLOSE");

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
		// Not the 80 % of a pop-up: the dialog fills the whole window (the veil), its frame is 80 % of it
		this.propertyWidthPercent = 0.0f;
		this.propertyHeightPercent = 0.0f;
		this.propertyStretch = true;

		// The overlay, the frame, its bars and the close button take their look
		// from the theme, unless a skin is set (setSkin).

		// Title label (its font from the theme's "Dialog.title" label style)
		this.titleLabel = new Label(this.propertyTitle);
		this.titleLabel.setStyleName(TITLE_STYLE);

		// Close button (X)
		final Icon closeIcon = Icon.create("close");
		this.closeIcon = closeIcon;
		closeIcon.setIconSize(16);
		this.closeButton = new Button();
		this.closeButton.setStyleName("Dialog.close");
		// Escape closes too: Tab goes from the content to the footer, not to the title bar
		this.closeButton.setTabStop(false);
		this.closeButton.setSubWidget(closeIcon);
		this.closeButton.onClick(() -> onCloseClicked(this));

		// Content area
		this.contentBox = new Box();
		this.contentBox.setStyleName("Dialog.content");
		this.contentBox.setGrow(1.0f);
		this.contentBox.setStretch(true);

		// Footer sizer: the buttons at the right end (those that do not grow), the "gap" of the
		// theme's "Dialog.footer" style between them
		this.footerSizer = new LinearLayout(LinearLayout.DisplayMode.HORIZONTAL);
		this.footerSizer.setAlign(Alignment.RIGHT);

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
		this.footerSizer.setAlign(skin == null ? Alignment.RIGHT : Alignment.CENTER);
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
		final float blur = px(style.number("shadow-blur", state, 0.0f));
		final float offset = px(style.number("shadow-offset", state, 0.0f));
		final Vector2f frameStart = this.dialogBox.getOrigin().less(this.origin).less(0, offset);
		final Vector2f frameStop = frameStart.add(this.dialogBox.getSize());
		this.vectorialDraw.shadow(frameStart, frameStop, this.dialogBox.getCornerRadiusPx().getMax(),
				blur, color);
		this.vectorialDraw.flush();
	}

	// ========================================================================
	// Layout construction
	// ========================================================================

	private Box buildTitleBar() {
		final Box bar = new Box();
		this.titleBar = bar;
		bar.setStyleName("Dialog.header");
		bar.setStretch(true);

		final LinearLayout titleSizer = new LinearLayout(LinearLayout.DisplayMode.HORIZONTAL);
		titleSizer.subWidgetAdd(this.titleLabel);

		// a flexible spacer pushes the close button to the right
		titleSizer.subWidgetAdd(Spacer.flex());

		titleSizer.subWidgetAdd(this.closeButton);

		bar.setSubWidget(titleSizer);
		return bar;
	}

	private Box buildFooterBox() {
		final Box footer = new Box();
		this.footerBox = footer;
		footer.setStyleName("Dialog.footer");
		footer.setStretch(true);
		footer.setSubWidget(this.footerSizer);
		return footer;
	}

	private Box buildDialogBox() {
		final Box dialog = new Box();
		dialog.setStyleName(FRAME_STYLE);
		// 80 % of the window by default (or its content, when larger); it fills its slot within its largest size
		// when a size in pixels is asked (setDialogSize)
		dialog.setWidthPercent(80.0f);
		dialog.setHeightPercent(80.0f);
		dialog.setStretch(true);

		final LinearLayout mainSizer = new LinearLayout(LinearLayout.DisplayMode.VERTICAL);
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
	 * Default: emit {@link #CLOSE} and destroy.
	 * Subclasses can override to add pre-close logic.
	 */
	protected void handleClose() {
		// once: a key or a click that arrives late must not emit CLOSE again
		if (this.closing || isDestroyed()) {
			return;
		}
		this.closing = true;
		emit(CLOSE);
		autoDestroy();
	}

	// ========================================================================
	// Keyboard: Escape cancels, Enter presses the default button
	// ========================================================================

	/**
	 * Cancel the dialog, as Escape does: run the cancel action set with {@link #cancelAction(Runnable)},
	 * else close ({@link #handleClose()}: {@link #CLOSE} is emitted and the dialog destroyed).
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
	 * Fluent method to set what Escape does (an action, not a listener: there is one, the last one set).
	 * @param action the action, replacing the closing (it must close the dialog if it should close); null to close
	 * @return this dialog for chaining
	 */
	public Dialog cancelAction(final Runnable action) {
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
		button.activate();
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
		this.dialogBox.setWidthPercent(0.0f);
		this.dialogBox.setHeightPercent(0.0f);
		this.dialogBox.minSize(minWidth, minHeight).maxSize(maxWidth, maxHeight);
	}

	/**
	 * Set the dialog box size using percentage dimensions.
	 * @param widthPercent width as percentage (0-100)
	 * @param heightPercent height as percentage (0-100)
	 */
	public void setDialogSizePercent(final float widthPercent, final float heightPercent) {
		this.dialogBox.clearMinSize().clearMaxSize();
		this.dialogBox.setWidthPercent(widthPercent);
		this.dialogBox.setHeightPercent(heightPercent);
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
		return new Spacer().minWidth(width);
	}

	/**
	 * Create a vertical spacer with fixed height.
	 * @param height height in pixels
	 * @return a new Spacer widget
	 */
	protected static Spacer createVerticalSpacer(final float height) {
		return new Spacer().minHeight(height);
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
	 * Add a listener of {@link #CLOSE}, called when the dialog closes (Escape, its close button, a click outside, the
	 * code). It lives as long as the widget, with nothing to keep; {@code subscribe(CLOSE, listener)} returns a
	 * subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this dialog for chaining
	 */
	public Dialog onClose(final Runnable listener) {
		subscribe(CLOSE, listener);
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
	public Dialog borderWidth(final float width) {
		super.borderWidth(width);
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
	public Dialog border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Dialog cornerRadius(final float... radius) {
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
	public Dialog onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Dialog onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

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
	public Dialog shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Dialog visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Dialog grow() {
		super.grow();
		return this;
	}

	@Override
	public Dialog grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Dialog stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Dialog stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Dialog align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Dialog minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Dialog minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Dialog minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Dialog maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Dialog maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Dialog maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Dialog width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Dialog height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Dialog widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Dialog heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Dialog clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Dialog clearMaxSize() {
		super.clearMaxSize();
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
