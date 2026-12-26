/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.gale.context.Cursor;

/**
 * Dialog is a structured popup with a title bar (including a close button),
 * a content area, and a footer button bar.
 *
 * <pre>{@code
 * Dialog.create().title("Settings").content(form)
 *     .cancelButton()                                   // Escape, or the close button: the same
 *     .primaryButton("Save", () -> save(form))          // Enter; closes after the action
 *     .show();
 * Dialog.confirm("Delete the user?", "This cannot be undone.")
 *     .confirmButton("Delete", ButtonVariant.DANGER)
 *     .onConfirm(() -> delete())
 *     .show();
 * }</pre>
 *
 * <p>Structure:</p>
 * <pre>
 * Dialog (the veil over the window)
 *   └── dialogBox (the frame, centered: its content's size, 80 % of the window for a content that grows)
 *         └── mainSizer (vertical)
 *               ├── titleBar (title label + close icon)
 *               ├── contentBox (user content)
 *               └── footerBox (user buttons)
 * </pre>
 *
 * <p>It is an {@link Overlay}: {@link #show()}, {@link #close()} / {@link #close(CloseResult)}, {@link #onClose}
 * (every closing), {@link #onConfirm(Runnable)} (closed by an action), {@link #onCancel(Runnable)} (closed without
 * one). A closed dialog can be shown again.</p>
 *
 * <p>Keyboard: Escape cancels ({@link #cancel()}: the {@link #cancelAction(Runnable) cancel action} if one is set,
 * else the dialog closes {@link CloseResult#CANCELLED}), Enter presses the {@link #primaryButton primary button}
 * unless the focused widget took the key (a {@link TextField} that validates, a button, a list). The primary button
 * has the PRIMARY variant and stays the last of the footer, at the right, after the other buttons (which keep the default look).</p>
 *
 * <p>Size: {@code minWidth}, {@code maxSize}, {@link #size(float, float)}, {@link #sizePercent(float, float)}... size
 * the frame, not the veil.</p>
 *
 * <p>Placement: the frame is centered by default. {@link #placement(Alignment)} anchors it in the window (a corner, a
 * side), {@link #windowMargin(float)} keeps a margin between it and the window's edges; both hold when the window is
 * resized. {@code Dialog.create().placement(Alignment.BOTTOM_RIGHT).windowMargin(20).sizePercent(97, 80)} is a frame
 * 20 px from the edges of the window at most 97 % wide and 80 % high (a percent is the part of the window, cut to the
 * room the margin leaves).</p>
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
	/** The least width of the buttons the dialog makes ({@link #button}, {@link #primaryButton}...), logical px. */
	public static final float BUTTON_MIN_WIDTH = 88.0f;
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
	private Button primaryButton = null;
	/** The button of {@link #cancelButton(String)}, null when none was added. */
	private Button cancelButton = null;
	/** The result of the button whose action runs now (a bare {@link #close()} takes it), null outside an action. */
	private CloseResult buttonResult = null;

	// ========================================================================
	// Properties
	// ========================================================================

	private String propertyTitle = ETranslate.tr("ewol.dialog.title");

	// ========================================================================
	// Constructor
	// ========================================================================

	public Dialog() {
		// The dialog fills the whole window (the veil), its frame is centered in it
		this.propertyStretch = true;

		// The overlay, the frame, its bars and the close button take their look
		// from the theme, unless a skin is set (setSkin).

		// Title label (its font from the theme's "Dialog.title" label style)
		this.titleLabel = new Label(this.propertyTitle);
		this.titleLabel.setStyleName(TITLE_STYLE);

		// Close button (X): it cancels, as Escape does
		final Icon closeIcon = Icon.create("close");
		this.closeIcon = closeIcon;
		closeIcon.setIconSize(16);
		this.closeButton = new Button();
		this.closeButton.setStyleName("Dialog.close");
		// Escape closes too: Tab goes from the content to the footer, not to the title bar
		this.closeButton.setTabStop(false);
		this.closeButton.setContent(closeIcon);
		this.closeButton.onClick(this::cancel);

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
		// it opens and closes from the center of its frame; the veil fades, it does not scale
		OverlayMotion.setFrame(this, this.dialogBox);

		// the frame is the child of the popup; setContent(w) of a dialog sets its content, inside the frame
		super.setContent(this.dialogBox);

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
		requestRedrawTree();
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
	 * The veil fills the window, never more: a frame asked larger than the window is kept to it (the frame takes its
	 * content's size: {@link #onLayout()}).
	 */
	@Override
	float extentIn(final float slot, final boolean horizontal, final boolean fill) {
		return slot;
	}

	@Override
	protected void measure() {
		// The room between the footer's widgets comes from the theme (it may change with it), none with a skin
		this.footerSizer.setGap(
				this.skin != null ? 0.0f : this.footerBox.getStyle().number("gap", StyleState.NORMAL, 0.0f));
		super.measure();
	}

	/** The veil fills the window: only its frame is placed ({@link #onLayout()}). */
	@Override
	boolean isOwnFrame() {
		return false;
	}

	@Override
	Widget frameWidget() {
		return this.dialogBox;
	}

	/**
	 * The veil takes the window; the frame sits against the {@link #getPlacement() anchor} (the center by default) in
	 * the room the {@link #getWindowMargin() margin} to the edges leaves: the least size of its content, or 80 % of
	 * the window for a content that grows, or the size asked for (kept up to that room).
	 */
	@Override
	protected void onLayout() {
		super.onLayout();
		if (this.propertyHide) {
			return;
		}
		final Vector2f window = this.insidePositionStop.less(this.insidePositionStart);
		final Vector2f room = roomIn(window);
		final Widget content = this.contentBox.getContent();
		final Vector2f frame = new Vector2f(wholePixels(frameExtent(this.dialogBox, content, window.x(), room.x(), true)),
				wholePixels(frameExtent(this.dialogBox, content, window.y(), room.y(), false)));
		final Vector2f start = frameOriginIn(this.insidePositionStart, window, frame);
		// placed as computed: its own percent is already in the frame (layoutInSlot would take it a second time)
		this.dialogBox.setOrigin(start);
		this.dialogBox.setSize(frame);
		LayoutPass.place(this.dialogBox);
	}

	// The sizes asked for are the frame's: the veil always fills the window

	@Override
	public float getMinWidth() {
		return this.dialogBox.getMinWidth();
	}

	@Override
	public void setMinWidth(final float width) {
		this.dialogBox.setMinWidth(width);
	}

	@Override
	public float getMinHeight() {
		return this.dialogBox.getMinHeight();
	}

	@Override
	public void setMinHeight(final float height) {
		this.dialogBox.setMinHeight(height);
	}

	@Override
	public float getMaxWidth() {
		return this.dialogBox.getMaxWidth();
	}

	@Override
	public void setMaxWidth(final float width) {
		this.dialogBox.setMaxWidth(width);
	}

	@Override
	public float getMaxHeight() {
		return this.dialogBox.getMaxHeight();
	}

	@Override
	public void setMaxHeight(final float height) {
		this.dialogBox.setMaxHeight(height);
	}

	@Override
	public float getWidth() {
		return this.dialogBox.getWidth();
	}

	@Override
	public void setWidth(final float width) {
		this.dialogBox.setWidth(width);
	}

	@Override
	public float getHeight() {
		return this.dialogBox.getHeight();
	}

	@Override
	public void setHeight(final float height) {
		this.dialogBox.setHeight(height);
	}

	@Override
	public float getWidthPercent() {
		return this.dialogBox.getWidthPercent();
	}

	@Override
	public void setWidthPercent(final float percent) {
		this.dialogBox.setWidthPercent(percent);
	}

	@Override
	public float getHeightPercent() {
		return this.dialogBox.getHeightPercent();
	}

	@Override
	public void setHeightPercent(final float percent) {
		this.dialogBox.setHeightPercent(percent);
	}

	// ========================================================================
	// Drawing: the veil, then the shadow of the frame over it
	// ========================================================================

	/** The shadow and the glow of the frame, over the veil and its images, under the frame; null with a skin. */
	private CompositingGC frameShadowDraw = null;

	/**
	 * The shadow and the glow of the "Dialog" style are those of the dialog frame: they are drawn over the veil
	 * ({@link #regenerateDisplay()}), not under the whole dialog.
	 */
	@Override
	protected void drawShadow(final BorderRadius radius) {}

	@Override
	protected void regenerateDisplay() {
		super.regenerateDisplay();
		if (this.skin != null) {
			// a skin keeps its plain frame
			if (this.frameShadowDraw != null) {
				this.frameShadowDraw.release();
				this.frameShadowDraw = null;
			}
			return;
		}
		if (this.frameShadowDraw == null) {
			this.frameShadowDraw = new CompositingGC();
		}
		this.frameShadowDraw.clear();
		final Vector2f frameStart = this.dialogBox.getOrigin().less(this.origin);
		final Vector2f frameStop = frameStart.add(this.dialogBox.getSize());
		drawShadowAndGlow(this.frameShadowDraw, frameStart, frameStop, this.dialogBox.getCornerRadiusPx().getMax());
		this.frameShadowDraw.flush();
	}

	/** The veil (and its images), then the shadow of the frame over it; the frame is the content, drawn after. */
	@Override
	protected void onDrawBox() {
		super.onDrawBox();
		if (this.frameShadowDraw != null) {
			this.frameShadowDraw.draw(true);
		}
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
		titleSizer.add(this.titleLabel);

		// a flexible spacer pushes the close button to the right
		titleSizer.add(Spacer.flex());

		titleSizer.add(this.closeButton);

		bar.setContent(titleSizer);
		return bar;
	}

	private Box buildFooterBox() {
		final Box footer = new Box();
		this.footerBox = footer;
		footer.setStyleName("Dialog.footer");
		footer.setStretch(true);
		footer.setContent(this.footerSizer);
		return footer;
	}

	private Box buildDialogBox() {
		final Box dialog = new Box();
		dialog.setStyleName(FRAME_STYLE);
		// its size is given by the dialog (onLayout): the content's, 80 % of the window for a content that grows

		final LinearLayout mainSizer = new LinearLayout(LinearLayout.DisplayMode.VERTICAL);
		dialog.setContent(mainSizer);

		mainSizer.add(buildTitleBar());
		mainSizer.add(this.contentBox);
		mainSizer.add(buildFooterBox());

		return dialog;
	}

	// ========================================================================
	// Keyboard: Enter presses the primary button (Escape: Popup)
	// ========================================================================

	@Override
	protected boolean usesEnter() {
		return true;
	}

	@Override
	protected void onEnter() {
		pressPrimaryButton();
	}

	/**
	 * Make a button of the footer the primary one, the one Enter presses: it gets the PRIMARY variant (a DANGER one
	 * keeps its look: a destructive main action stays red) and takes the last place of the footer, at the right; the
	 * buttons added afterwards are placed before it. For a subclass whose button closes the dialog itself (an
	 * application uses {@link #primaryButton(String, Runnable)}, which closes after its action).
	 * @param button the button, null for none
	 */
	protected void setPrimaryButton(final Button button) {
		final Button previous = this.primaryButton;
		if (previous == button) {
			return;
		}
		this.primaryButton = button;
		if (previous != null && ButtonVariant.PRIMARY.styleName().equals(previous.getStyleName())) {
			previous.setVariant(null);
		}
		if (button == null) {
			return;
		}
		if (!ButtonVariant.DANGER.styleName().equals(button.getStyleName())) {
			button.setVariant(ButtonVariant.PRIMARY);
		}
		movePrimaryButtonLast();
	}

	/**
	 * Register a button of the footer as the cancel button: {@link #cancelButton(String)} then refuses to add a second
	 * one, as {@link #primaryButton(String, Runnable)} refuses a second primary button. For a subclass that makes its
	 * own Cancel button and wires it to {@link #cancel()} (a ready-made dialog: the color picker, the file chooser).
	 * @param button the button, null for none
	 */
	protected void setCancelButton(final Button button) {
		this.cancelButton = button;
	}

	/**
	 * @return the button Enter presses, null when there is none
	 */
	public Button getPrimaryButton() {
		return this.primaryButton;
	}

	/**
	 * Press the primary button, as Enter does.
	 * @return true when the dialog is shown and its primary button enabled (it has been clicked)
	 */
	public boolean pressPrimaryButton() {
		final Button button = this.primaryButton;
		if (!isShowing() || button == null || button.isDisabled() || !button.isVisible()) {
			return false;
		}
		button.activate();
		return true;
	}

	/** Keep the primary button the last of the footer. */
	private void movePrimaryButtonLast() {
		final Button button = this.primaryButton;
		final List<Widget> widgets = this.footerSizer.getChildren();
		if (button == null || widgets.isEmpty() || !widgets.contains(button)
				|| widgets.get(widgets.size() - 1) == button) {
			return;
		}
		this.footerSizer.remove(button);
		this.footerSizer.add(button);
	}

	// ========================================================================
	// Buttons: each one closes after its action
	// ========================================================================

	private static String checkLabel(final String label, final String call) {
		if (label == null) {
			throw new IllegalArgumentException(call + "(label, ...): the label is null");
		}
		return label;
	}

	private static Runnable checkAction(final Runnable action, final String call) {
		if (action == null) {
			throw new IllegalArgumentException(call + "(label, action): the action is null; " + call
					+ "(label) is a button that only closes the dialog");
		}
		return action;
	}

	/**
	 * A button of the footer, at least {@link #BUTTON_MIN_WIDTH} wide.
	 * @param label its text
	 * @param action what it does
	 * @return the button
	 */
	protected static Button footerButton(final String label, final Runnable action) {
		final Button button = Button.create(label, action);
		button.setMinWidth(BUTTON_MIN_WIDTH);
		return button;
	}

	/**
	 * Run the action of a button, then close {@link CloseResult#CONFIRMED} (an action that throws keeps it open). A
	 * bare {@link #close()} in the action closes at once with the result of the button.
	 */
	private void runThenClose(final Runnable action) {
		final CloseResult outer = this.buttonResult;
		this.buttonResult = CloseResult.CONFIRMED;
		try {
			action.run();
		} finally {
			this.buttonResult = outer;
		}
		close(CloseResult.CONFIRMED);
	}

	/**
	 * Close the dialog: {@link CloseResult#CANCELLED}, except when called from the action of a button
	 * ({@link #button(String, Runnable)}, {@link #primaryButton(String, Runnable)}), where it takes the result of that
	 * button, {@link CloseResult#CONFIRMED}: an action that closes the dialog itself is still an action, and the
	 * {@code onConfirm} listeners run. Not when the action cancels ({@link #cancel()}), closes the top pop-up of the
	 * window or destroys the dialog: that is {@link CloseResult#CANCELLED}. {@link #close(CloseResult)} always closes
	 * with the result given.
	 */
	@Override
	public void close() {
		close(this.buttonResult != null ? this.buttonResult : CloseResult.CANCELLED);
	}

	/**
	 * Cancel, as {@link Popup#cancel()} does, also from the action of a button: a bare {@link #close()} in the
	 * {@link #cancelAction(Runnable) cancel action} closes {@link CloseResult#CANCELLED}, never with the result of the
	 * button whose action called {@code cancel()}.
	 */
	@Override
	public void cancel() {
		final CloseResult outer = this.buttonResult;
		this.buttonResult = CloseResult.CANCELLED;
		try {
			super.cancel();
		} finally {
			this.buttonResult = outer;
		}
	}

	/**
	 * Add a button to the footer: its action runs, then the dialog closes {@link CloseResult#CONFIRMED} (an action that
	 * throws keeps the dialog open; an action that calls {@link #close()} closes it {@code CONFIRMED} too). It goes
	 * before the primary button.
	 * @param label the text of the button (not null)
	 * @param action what it does (not null)
	 * @return this dialog for chaining
	 */
	public Dialog button(final String label, final Runnable action) {
		checkLabel(label, "button");
		checkAction(action, "button");
		addFooter(footerButton(label, () -> runThenClose(action)));
		return this;
	}

	/**
	 * Add a button to the footer that closes the dialog {@link CloseResult#CONFIRMED} (its {@code onConfirm} listeners
	 * run).
	 * @param label the text of the button (not null)
	 * @return this dialog for chaining
	 */
	public Dialog button(final String label) {
		return button(label, () -> {});
	}

	/**
	 * Add the primary button: Enter presses it, it has the primary look and the last place, at the right. Its action
	 * runs, then the dialog closes {@link CloseResult#CONFIRMED} (also when the action calls {@link #close()}).
	 * @param label the text of the button (not null)
	 * @param action what it does (not null)
	 * @return this dialog for chaining
	 * @throws IllegalStateException when the dialog has a primary button already
	 */
	public Dialog primaryButton(final String label, final Runnable action) {
		checkLabel(label, "primaryButton");
		checkAction(action, "primaryButton");
		if (this.primaryButton != null) {
			throw new IllegalStateException("The dialog has a primary button already: add the other ones with "
					+ "button(label, action), or change it with confirmButton(label)");
		}
		final Button button = footerButton(label, () -> runThenClose(action));
		addFooter(button);
		setPrimaryButton(button);
		return this;
	}

	/**
	 * Add the primary button, which closes the dialog {@link CloseResult#CONFIRMED} (its {@code onConfirm} listeners
	 * run): see {@link #primaryButton(String, Runnable)}.
	 * @param label the text of the button (not null)
	 * @return this dialog for chaining
	 */
	public Dialog primaryButton(final String label) {
		return primaryButton(label, () -> {});
	}

	/**
	 * Add the cancel button: it does what Escape does ({@link #cancel()}: the cancel action, else close
	 * {@link CloseResult#CANCELLED}). It goes before the primary button.
	 * @param label the text of the button (not null)
	 * @return this dialog for chaining
	 * @throws IllegalStateException when the dialog has a cancel button already
	 */
	public Dialog cancelButton(final String label) {
		checkLabel(label, "cancelButton");
		if (this.cancelButton != null) {
			throw new IllegalStateException("The dialog has a cancel button already: add the other ones with "
					+ "button(label, action)");
		}
		this.cancelButton = footerButton(label, this::cancel);
		addFooter(this.cancelButton);
		return this;
	}

	/**
	 * Add the cancel button, labelled "Cancel" in the language of the user: see {@link #cancelButton(String)}.
	 * @return this dialog for chaining
	 */
	public Dialog cancelButton() {
		return cancelButton(ETranslate.tr("ewol.common.cancel"));
	}

	/**
	 * Change the text of the primary button (the OK of {@link #confirm} and {@link #prompt}).
	 * @param label the text (not null)
	 * @return this dialog for chaining
	 * @throws IllegalStateException when the dialog has no primary button
	 */
	public Dialog confirmButton(final String label) {
		return confirmButton(label, ButtonVariant.PRIMARY);
	}

	/**
	 * Change the text and the look of the primary button (the OK of {@link #confirm} and {@link #prompt}):
	 * {@code confirmButton("Delete", ButtonVariant.DANGER)} for a destructive action.
	 * @param label the text (not null)
	 * @param variant the look (null: primary)
	 * @return this dialog for chaining
	 * @throws IllegalStateException when the dialog has no primary button
	 */
	public Dialog confirmButton(final String label, final ButtonVariant variant) {
		checkLabel(label, "confirmButton");
		final Button button = this.primaryButton;
		if (button == null) {
			throw new IllegalStateException("The dialog has no primary button to change: add one with "
					+ "primaryButton(label, action)");
		}
		button.text(label);
		button.setVariant(variant == null ? ButtonVariant.PRIMARY : variant);
		return this;
	}

	// ========================================================================
	// Listeners of the closing
	// ========================================================================

	/**
	 * Add a listener of a closing {@link CloseResult#CONFIRMED}: a button other than the cancel one, Enter. It runs
	 * with the {@link #CLOSE} listeners, in the order they were added; it lives as long as the dialog.
	 * @param listener the listener (not null)
	 * @return this dialog for chaining
	 */
	public Dialog onConfirm(final Runnable listener) {
		if (listener == null) {
			throw new IllegalArgumentException(getClass().getSimpleName() + ": the listener of onConfirm is null");
		}
		subscribe(CLOSE, (final CloseResult result) -> {
			if (result == CloseResult.CONFIRMED) {
				listener.run();
			}
		});
		return this;
	}

	/**
	 * Add a listener of a closing {@link CloseResult#CANCELLED}: Escape, the close or cancel button, a click outside,
	 * {@link #close()}. It runs with the {@link #CLOSE} listeners, in the order they were added; it lives as long as
	 * the dialog.
	 * @param listener the listener (not null)
	 * @return this dialog for chaining
	 */
	public Dialog onCancel(final Runnable listener) {
		if (listener == null) {
			throw new IllegalArgumentException(getClass().getSimpleName() + ": the listener of onCancel is null");
		}
		subscribe(CLOSE, (final CloseResult result) -> {
			if (result == CloseResult.CANCELLED) {
				listener.run();
			}
		});
		return this;
	}

	// ========================================================================
	// Content and Footer API
	// ========================================================================

	/**
	 * Set the content widget displayed in the dialog body.
	 * @param widget the content widget
	 * @throws IllegalArgumentException when it is null: {@link #clearContent()} empties the body
	 */
	public void setContent(final Widget widget) {
		if (widget == null) {
			throw new IllegalArgumentException(getClass().getSimpleName() + ".setContent(null): clearContent() empties the body");
		}
		this.contentBox.setContent(widget);
	}

	/** The part only: its frame (or its row) holds the content {@link #getChildren()} gives, a walk of the tree goes through it once. */
	@Override
	List<Widget> treeChildren() {
		final Widget part = getPart();
		return part == null ? List.of() : List.of(part);
	}

	/**
	 * Take the content out of the dialog body (it is not destroyed).
	 */
	@Override
	public void clearContent() {
		this.contentBox.clearContent();
	}

	/**
	 * @return the content of the dialog body, null when none is set
	 */
	public Widget getContent() {
		return this.contentBox.getContent();
	}

	/**
	 * Get the content area Box (for advanced customization).
	 * @return the content Box
	 */
	protected Box getContentBox() {
		return this.contentBox;
	}

	/**
	 * Add a widget to the footer, at the right end, before the primary button that stays the last. It closes nothing
	 * by itself: {@link #button(String, Runnable)} adds a button that closes.
	 * @param widget the widget to add (a label, a field, a spacer, a button that does not close)
	 * @return this dialog for chaining
	 */
	public Dialog addFooter(final Widget widget) {
		this.footerSizer.add(widget);
		// the primary button stays the last, at the right: the other ones go before it
		movePrimaryButtonLast();
		return this;
	}

	/**
	 * @return the widgets of the footer, in order (a copy)
	 */
	public List<Widget> getFooterWidgets() {
		return List.copyOf(this.footerSizer.getChildren());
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
		if (title == null) {
			throw new IllegalArgumentException(getClass().getSimpleName() + ": the title is null (\"\" for none)");
		}
		if (this.propertyTitle.equals(title)) {
			return;
		}
		this.propertyTitle = title;
		this.titleLabel.setText(this.propertyTitle);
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
	 * The text of a ready-made dialog, as plain text.
	 * @param text the text
	 * @param call the call and the name of the text, for the message: "confirm(title, message)", "message"
	 */
	static Label message(final String text, final String call, final String name) {
		if (text == null) {
			throw new IllegalArgumentException("Dialog." + call + ": the " + name + " is null");
		}
		return new Label(text);
	}

	/**
	 * A dialog that asks to confirm: the message, Cancel and OK (the primary button, Enter).
	 * {@link #confirmButton(String, ButtonVariant)} changes OK, {@link #onConfirm(Runnable)} gets the confirmation.
	 * @param title the title (not null)
	 * @param message the question, plain text (not null)
	 * @return a new dialog, to show
	 */
	public static Dialog confirm(final String title, final String message) {
		final Dialog dialog = create().title(title).content(message(message, "confirm(title, message)", "message"));
		dialog.cancelButton();
		dialog.primaryButton(ETranslate.tr("ewol.common.ok"));
		return dialog;
	}

	/**
	 * A dialog that tells something: the message and OK (Enter, Escape).
	 * @param title the title (not null)
	 * @param message the message, plain text (not null)
	 * @return a new dialog, to show
	 */
	public static Dialog alert(final String title, final String message) {
		return create().title(title).content(message(message, "alert(title, message)", "message")).primaryButton(ETranslate.tr("ewol.common.ok"));
	}

	/**
	 * A dialog that asks for a text: a label, a field that has the focus, Cancel and OK. See {@link PromptDialog}.
	 * @param title the title (not null)
	 * @param label what to type, plain text (not null)
	 * @return a new dialog, to show
	 */
	public static PromptDialog prompt(final String title, final String label) {
		return new PromptDialog(title, label);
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
		setContent(widget);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Popup
	@Override
	public Dialog placement(final Alignment placement) {
		super.placement(placement);
		return this;
	}

	@Override
	public Dialog windowMargin(final float margin) {
		super.windowMargin(margin);
		return this;
	}

	@Override
	public Dialog windowMargin(final float vertical, final float horizontal) {
		super.windowMargin(vertical, horizontal);
		return this;
	}

	@Override
	public Dialog windowMargin(final float top, final float right, final float bottom, final float left) {
		super.windowMargin(top, right, bottom, left);
		return this;
	}

	@Override
	public Dialog size(final float width, final float height) {
		super.size(width, height);
		return this;
	}

	@Override
	public Dialog sizePercent(final float widthPercent, final float heightPercent) {
		super.sizePercent(widthPercent, heightPercent);
		return this;
	}

	@Override
	public Dialog show() {
		super.show();
		return this;
	}

	@Override
	public Dialog show(final Window window) {
		super.show(window);
		return this;
	}

	@Override
	public Dialog onClose(final Consumer<CloseResult> listener) {
		super.onClose(listener);
		return this;
	}

	@Override
	public Dialog cancelAction(final Runnable action) {
		super.cancelAction(action);
		return this;
	}

	@Override
	public Dialog closeOnOutsideClick(final boolean closeOnOutside) {
		super.closeOnOutsideClick(closeOnOutside);
		return this;
	}

	// from AbstractBox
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
	public Dialog transition(final String css) {
		super.transition(css);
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
	public Dialog id(final String id) {
		super.id(id);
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

	@Override
	public Dialog cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
