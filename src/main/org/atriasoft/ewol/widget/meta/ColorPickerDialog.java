/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.internal.ScreenPick;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.DialogSkin;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorField;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorHex;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorPlane;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorPreview;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorStrip;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorSwatches;
import org.atriasoft.ewol.widget.meta.colorpicker.HsvColor;
import org.atriasoft.ewol.widget.meta.colorpicker.RecentColors;
import org.atriasoft.ewol.widget.notification.Toast;
import org.atriasoft.gale.context.ColorPickHandle;
import org.atriasoft.gale.context.ColorPickResult;
import org.atriasoft.gale.context.Cursor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * ColorPickerDialog is a dialog to choose a color, the way the picker of a design tool does.
 *
 * <ul>
 *   <li>a saturation/value square and a hue strip, then an alpha strip over a checkerboard: dragged with the
 *       mouse, moved with the arrows (shift: 10 times more) when they have the focus; the model is hue,
 *       saturation, value and alpha, so a grey or a black keeps its hue;</li>
 *   <li>the old color and the new one side by side over a checkerboard (a click on the old one goes back to
 *       it);</li>
 *   <li>the hex code ({@code #RGB}, {@code #RRGGBB}, {@code #RRGGBBAA}, with or without {@code #}; it is not
 *       rewritten while typing, and shows when it is invalid), and the channels R, G, B, A (0-255, up and down
 *       step);</li>
 *   <li>the palette of the theme, and the colors chosen before (this session);</li>
 *   <li>an eyedropper button, next to the hex code, that picks a color anywhere on the screen, other programs
 *       included (see {@link #setEyedropper(boolean)}): the button shows as checked while the pick waits, a click on it
 *       or Escape gives the pick up (the dialog stays open), a color picked is a change of the user ({@link #CHANGE}),
 *       a cancel leaves the color alone and a failure says so in a toast. It is hidden where gale cannot pick.</li>
 * </ul>
 *
 * <p>The popup tells each change while the user works ({@link #CHANGE}, so that a scene can preview
 * the color). Select ({@link #CONFIRM}) confirms it, puts it in the recent colors and closes
 * {@link CloseResult#CONFIRMED}. Cancel, Escape and the close button give the original color back ({@link #CHANGE}
 * with it, if the color had moved), then close {@link CloseResult#CANCELLED}: a listener that applied the live colors
 * is back to what it was. Shown again, the picker starts from its color of now.</p>
 *
 * <p>Example usage:</p>
 * <pre>{@code
 * ColorPickerDialog.create(Color.CORAL)
 *     .onChange((final Color color) -> preview(color))
 *     .onConfirm((final Color color) -> apply(color))
 *     .onCancel(() -> revert())
 *     .show();
 * }</pre>
 *
 * <p>Theme styles: {@code ColorPicker.plane}, {@code ColorPicker.strip}, {@code ColorPicker.preview},
 * {@code ColorPicker.swatches}, {@code ColorPicker.checker}.</p>
 */
public final class ColorPickerDialog extends Dialog {
	private static final Logger LOGGER = LoggerFactory.getLogger(ColorPickerDialog.class);

	/**
	 * The title of a new picker, in English (what it always was); {@link #defaultTitle()} is the one in the language.
	 */
	public static final String DEFAULT_TITLE = "Choose a color";
	/** The key of the title of a new picker, as a marker ({@code _T{key}}) for what translates it when shown. */
	public static final String DEFAULT_TITLE_KEY = "_T{ewol.colorpicker.title}";

	/**
	 * @return the title of a new picker, in the language of the user ({@link #DEFAULT_TITLE} in English)
	 */
	public static String defaultTitle() {
		return ETranslate.get(DEFAULT_TITLE_KEY);
	}

	/**
	 * The number of cells of the palette of the theme: the keys {@code swatch-1}... of {@code ColorPicker.swatches}.
	 */
	private static final int PALETTE_SIZE = 10;
	/** The tooltip of the preview: its old half (at the left) gives the color back. */
	public static final String TIP_OLD = "_T{ewol.colorpicker.tip.old}";
	/** The tooltip of the eyedropper button. */
	public static final String TIP_EYEDROPPER = "_T{ewol.colorpicker.tip.eyedropper}";
	/** The tooltip of the eyedropper button while a pick waits. */
	public static final String TIP_PICKING = "_T{ewol.colorpicker.tip.picking}";
	/** The name of the icon of the eyedropper button, in theme/icon. */
	private static final String EYEDROPPER_ICON = "colorize";

	// ========================================================================
	// Events
	// ========================================================================

	/** The user picked a color (live, before the confirmation; the original color again on a cancel): the color. */
	public static final WidgetEvent<Color> CHANGE = WidgetEvent.of(ColorPickerDialog.class, "CHANGE");
	/** The user confirmed a color: the color (before the {@link #CLOSE} listeners). */
	public static final WidgetEvent<Color> CONFIRM = WidgetEvent.of(ColorPickerDialog.class, "CONFIRM");

	// ========================================================================
	// Properties
	// ========================================================================

	private String propertyLabelTitle = defaultTitle();
	private String propertyLabelSelect = ETranslate.tr("ewol.common.select");
	private String propertyLabelCancel = ETranslate.tr("ewol.common.cancel");

	/** The color the picker was opened on: Cancel gives it back. */
	private Color originalColor = Color.WHITE;
	/** The color now. */
	private Color currentColor = Color.WHITE;
	/** The color the listeners were told last. */
	private Color lastEmitted = Color.WHITE;
	/** The model of the color now. */
	private HsvColor hsv = HsvColor.WHITE;
	/** The user changed the color: setting the value does not move the original one anymore. */
	private boolean touched = false;
	/** The alpha a hex code without alpha keeps: the one the color has, except for what the hex field itself made. */
	private float hexBaseAlpha = 1.0f;
	/** Selected or cancelled: shown again, the picker starts from its color of now. */
	private boolean finished = false;
	/** The option of the eyedropper: shown where the platform can pick a color from the screen. */
	private boolean propertyEyedropper = true;
	/** The pick that waits for the user (the eyedropper is active), null when none. */
	private ColorPickHandle pickHandle = null;
	/** The number of the last pick: the result of an older one, given up, is ignored. */
	private int pickSerial = 0;
	/** The platform answered that it cannot pick (the button is hidden for the rest of this picker). */
	private boolean pickUnavailable = false;

	// ========================================================================
	// Internal widgets
	// ========================================================================

	private final ColorPlane plane = ColorPlane.create();
	private final ColorStrip hueStrip = ColorStrip.hue();
	private final ColorStrip alphaStrip = ColorStrip.alpha();
	private final ColorPreview preview = ColorPreview.create();
	private final ColorField hexField = new ColorField();
	private final List<Channel> channels = new ArrayList<>();
	private final ColorSwatches themeSwatches = ColorSwatches.themePalette(PALETTE_SIZE);
	private final ColorSwatches recentSwatches = ColorSwatches.colors(RecentColors.MAX);
	private final Button selectButton;
	private final Button cancelButton;
	private final Button eyedropperButton = Button.icon(EYEDROPPER_ICON);

	/** A field of R, G, B or A. */
	private static final class Channel {
		final ColorPickerDialog popup;
		final ColorField field = new ColorField().stepWithArrows(true);
		final int index;

		Channel(final ColorPickerDialog popup, final int index) {
			this.popup = popup;
			this.index = index;
			this.field.maxLength(3);
		}

		/**
		 * Typing: the digits only, and the invalid state once the number can no longer be valid. The color
		 * moves at the commit, so that the intermediate values (the 2 of 255) do not drift the hue.
		 */
		static void onModify(final Channel self, final String text) {
			String digits = text.replaceAll("[^0-9]", "");
			if (digits.length() > 3) {
				digits = digits.substring(0, 3);
			}
			if (!digits.equals(text)) {
				self.field.setText(digits);
			}
			self.field.setInvalid(!digits.isEmpty() && Integer.parseInt(digits) > 255);
		}

		/** Enter, focus lost: a valid number is the channel, anything else gives back the color's value. */
		static void onCommit(final Channel self) {
			final String digits = self.field.getText().replaceAll("[^0-9]", "");
			if (!digits.isEmpty() && digits.length() <= 3 && Integer.parseInt(digits) <= 255) {
				self.popup.setChannel(self.index, Integer.parseInt(digits), null);
			}
			self.field.setInvalid(false);
			self.field.setText(Integer.toString(self.popup.channelValue(self.index)));
		}

		static void onStep(final Channel self, final Integer delta) {
			self.field.setInvalid(false);
			self.popup.setChannel(self.index, Math.max(0, Math.min(255, self.popup.channelValue(self.index) + delta)), null);
		}

		/** Enter commits; a number that had to be corrected stays on screen, else the default button selects. */
		static void onEnter(final Channel self, final String text) {
			// the same test as onCommit: the digits of the text are the number
			final String digits = self.field.getText().replaceAll("[^0-9]", "");
			final boolean clean = !digits.isEmpty() && digits.length() <= 3 && Integer.parseInt(digits) <= 255;
			onCommit(self);
			if (!clean) {
				self.field.consumeEnter();
			}
		}
	}

	// ========================================================================
	// Constructor
	// ========================================================================

	public ColorPickerDialog() {
		super.setTitle(this.propertyLabelTitle);
		// 400 wide, up to 640 high (the plane takes the height)
		minSize(400, 400);
		maxSize(400, 640);

		for (int iii = 0; iii < 4; iii++) {
			this.channels.add(new Channel(this, iii));
		}
		this.hexField.maxLength(9);

		this.cancelButton = fixed(Button.create(this.propertyLabelCancel, this::cancel));
		this.selectButton = fixed(Button.primary(this.propertyLabelSelect, this::select));

		this.plane.onChange((final HsvColor color) -> onPicked(this, color));
		this.hueStrip.onChange((final HsvColor color) -> onPicked(this, color));
		this.alphaStrip.onChange((final HsvColor color) -> onPicked(this, color));
		this.preview.onOldClick(() -> onOldClicked(this));
		this.themeSwatches.onPick((final Color color) -> onSwatch(this, color));
		this.recentSwatches.onPick((final Color color) -> onSwatch(this, color));
		this.hexField.onChange((final String text) -> onHexModify(this, text));
		this.hexField.onCommit(() -> commitHex(this));
		this.hexField.onSubmit((final String text) -> onHexEnter(this, text));
		for (final Channel channel : this.channels) {
			channel.field.onChange((final String text) -> Channel.onModify(channel, text));
			channel.field.onCommit(() -> Channel.onCommit(channel));
			channel.field.onStep((final Integer delta) -> Channel.onStep(channel, delta));
			channel.field.onSubmit((final String text) -> Channel.onEnter(channel, text));
		}

		final LinearLayout content = buildContent();
		// it takes the room it is given (the plane grows), up to the largest size of the frame
		content.setGrow(1.0f);
		super.setContent(content);

		// Cancel, then Select (the primary one, last at the right); Enter selects, Escape cancels
		addFooter(this.cancelButton);
		addFooter(this.selectButton);
		setCancelButton(this.cancelButton);
		setPrimaryButton(this.selectButton);

		this.recentSwatches.setColors(RecentColors.get());
		this.preview.setOldColor(this.originalColor);
		showModel(null);
	}

	public ColorPickerDialog(final Color initialColor) {
		this();
		setValue(initialColor);
	}

	// ========================================================================
	// Layout construction
	// ========================================================================

	/**
	 * @param button a button of the footer
	 * @return the button, at its own size
	 */
	private static Button fixed(final Button button) {
		button.minSize(88, 10);
		return button;
	}

	private static Label caption(final String text) {
		final Label label = Label.muted(text);
		label.minWidth(40);
		return label;
	}

	private LinearLayout buildContent() {
		// the plane takes the height the dialog has, the strips its width
		this.plane.grow().stretch();
		this.hueStrip.stretch();
		this.alphaStrip.stretch();

		// the old and the new color, and the hex code
		this.preview.stretch();
		this.preview.minSize(80, 36);
		this.preview.setTooltip(TIP_OLD);
		final Row oldNew = Row.of(caption(ETranslate.tr("ewol.colorpicker.old")).grow(),
				caption(ETranslate.tr("ewol.colorpicker.new")).grow()).gap(0);
		final Column previewBox = Column.of(this.preview, oldNew).gap(2);
		previewBox.grow();
		this.hexField.stretch();
		this.hexField.grow();
		this.eyedropperButton.onClick(this::toggleEyedropper);
		final Row hexLine = Row.of(this.hexField, this.eyedropperButton).gap(4);
		final Column hexBox = Column.of(hexLine, caption(ETranslate.tr("ewol.colorpicker.hex"))).gap(2);
		hexBox.minSize(168, 0);
		refreshEyedropper();
		final Row previewRow = Row.of(previewBox, hexBox).gap(12);

		// R G B A
		final String[] names = { ETranslate.tr("ewol.colorpicker.red"), ETranslate.tr("ewol.colorpicker.green"),
				ETranslate.tr("ewol.colorpicker.blue"), ETranslate.tr("ewol.colorpicker.alpha") };
		final Row channelRow = Row.create().gap(8);
		for (int iii = 0; iii < 4; iii++) {
			final Channel channel = this.channels.get(iii);
			channel.field.stretch();
			final Column column = Column.of(channel.field, caption(names[iii])).gap(2);
			// the four channels share the width
			column.grow();
			channelRow.add(column);
		}

		// the swatches
		this.themeSwatches.grow();
		this.recentSwatches.grow();
		// both labels get the room of the longer one, so that the two rows of swatches line up in any language
		final String themeText = ETranslate.tr("ewol.colorpicker.theme");
		final String recentText = ETranslate.tr("ewol.colorpicker.recent");
		final float labelWidth = Math.max(52.0f, Math.max(labelWidth(themeText), labelWidth(recentText)));
		final Row themeRow = Row.of(sideLabel(themeText, labelWidth), this.themeSwatches).gap(8);
		final Row recentRow = Row.of(sideLabel(recentText, labelWidth), this.recentSwatches).gap(8);

		final Column content = Column.of(this.plane, this.hueStrip, this.alphaStrip, previewRow, channelRow, themeRow,
				recentRow).gap(8);
		return content;
	}

	/**
	 * The width a muted label needs for a text: measured with the font it is drawn with (the style's font size),
	 * plus the 6 logical px that a label adds around its text (see {@code Label.measure}).
	 */
	private static float labelWidth(final String text) {
		final CompositingText measure = new CompositingText();
		final float size = ThemeManager.style(Label.MUTED_STYLE).number("font-size", StyleState.NORMAL, 0.0f);
		measure.setFontSize(size > 0.0f ? Math.round(size) : 0);
		// the measure is in pixels of the screen, a minimum width in logical pixels
		return (float) Math.ceil(measure.calculateSize(text).x() / Ewol.getUiScale()) + 6.0f;
	}

	private static Label sideLabel(final String text, final float width) {
		final Label label = Label.muted(text);
		label.minWidth(width);
		return label;
	}

	// ========================================================================
	// Changes by the user
	// ========================================================================

	static void onPicked(final ColorPickerDialog self, final HsvColor color) {
		self.change(color, null);
	}

	static void onSwatch(final ColorPickerDialog self, final Color color) {
		self.change(HsvColor.fromColor(color, self.hsv), null);
	}

	static void onOldClicked(final ColorPickerDialog self) {
		self.change(HsvColor.fromColor(self.originalColor, self.hsv), null);
		// the exact original, not its 8 bits
		if (HsvColor.same8(self.currentColor, self.originalColor)) {
			self.currentColor = self.originalColor;
			self.emitLive();
		}
	}

	/**
	 * Typing in the hex field: the color follows at 6 and 8 digits only (3 and 4 digits are on the way to
	 * something else, they apply at the commit). The field shows the invalid state as soon as the text cannot
	 * become a code any more (too many digits, a character that is not hex).
	 */
	static void onHexModify(final ColorPickerDialog self, final String text) {
		final String trimmed = text.trim();
		final String digits = trimmed.startsWith("#") ? trimmed.substring(1) : trimmed;
		if (digits.length() > 8 || !digits.matches("[0-9A-Fa-f]*")) {
			self.hexField.setInvalid(true);
			return;
		}
		self.hexField.setInvalid(false);
		if (digits.length() == 6 || digits.length() == 8) {
			self.applyHex(text, self.hexField);
		}
	}

	/**
	 * Take the color of a hex code. A code without alpha ({@code #RGB}, {@code #RRGGBB}) keeps the opacity the
	 * color had before the hex field was edited, so that typing {@code #FF0000} does not pass through
	 * {@code #FF00} (alpha 0).
	 */
	private void applyHex(final String text, final ColorField except) {
		final Color parsed = ColorHex.parse(text);
		if (parsed == null) {
			return;
		}
		Color color = parsed;
		if (!ColorHex.hasAlpha(text)) {
			color = new Color(parsed.r(), parsed.g(), parsed.b(), this.hexBaseAlpha);
		}
		change(HsvColor.fromColor(color, this.hsv), except);
	}

	/** The hex field is done (focus lost, Enter): its text is the color, in its normal form. */
	static void commitHex(final ColorPickerDialog self) {
		if (ColorHex.parse(self.hexField.getText()) != null) {
			self.applyHex(self.hexField.getText(), self.hexField);
		}
		self.hexField.setInvalid(false);
		self.hexField.setText(ColorHex.format(self.currentColor));
	}

	/**
	 * Enter in the hex field commits it; a code that is not valid is put back to the color and stays on
	 * screen, else Enter goes on to the default button, which selects the color.
	 */
	static void onHexEnter(final ColorPickerDialog self, final String text) {
		final boolean valid = ColorHex.parse(self.hexField.getText()) != null;
		commitHex(self);
		if (!valid) {
			self.hexField.consumeEnter();
		}
	}

	private int channelValue(final int index) {
		switch (index) {
			case 0:
				return HsvColor.to8(this.currentColor.r());
			case 1:
				return HsvColor.to8(this.currentColor.g());
			case 2:
				return HsvColor.to8(this.currentColor.b());
			default:
				return HsvColor.to8(this.currentColor.a());
		}
	}

	private void setChannel(final int index, final int value, final ColorField except) {
		final float level = value / 255.0f;
		if (index == 3) {
			change(this.hsv.withAlpha(level), except);
			return;
		}
		final Color now = this.hsv.toColor8();
		final Color next = new Color(index == 0 ? level : now.r(), index == 1 ? level : now.g(),
				index == 2 ? level : now.b(), this.hsv.alpha());
		change(HsvColor.fromColor(next, this.hsv), except);
	}

	/**
	 * The user changes the color.
	 * @param next the new model
	 * @param except the field being typed in, which keeps its text (null: all are written)
	 */
	private void change(final HsvColor next, final ColorField except) {
		if (this.finished) {
			return;
		}
		final Color nextColor = next.toColor8();
		if (!nextColor.equals(this.currentColor)) {
			this.touched = true;
		}
		this.hsv = next;
		this.currentColor = nextColor;
		if (except != this.hexField) {
			this.hexBaseAlpha = next.alpha();
		}
		showModel(except);
		emitLive();
	}

	private void emitLive() {
		if (this.currentColor.equals(this.lastEmitted)) {
			return;
		}
		this.lastEmitted = this.currentColor;
		emit(CHANGE, this.currentColor);
	}

	/** Show the color now in every widget. */
	private void showModel(final ColorField except) {
		this.plane.setModel(this.hsv);
		this.hueStrip.setModel(this.hsv);
		this.alphaStrip.setModel(this.hsv);
		this.preview.setNewColor(this.currentColor);
		this.themeSwatches.setSelected(this.currentColor);
		this.recentSwatches.setSelected(this.currentColor);
		if (except != this.hexField) {
			this.hexField.setInvalid(false);
			this.hexField.setText(ColorHex.format(this.currentColor));
		}
		for (final Channel channel : this.channels) {
			if (except != channel.field) {
				channel.field.setInvalid(false);
				channel.field.setText(Integer.toString(channelValue(channel.index)));
			}
		}
	}

	// ========================================================================
	// Eyedropper
	// ========================================================================

	/**
	 * @return true when the eyedropper is on (the default): the button shows where the platform can pick a color from
	 *     the screen
	 */
	public boolean isEyedropper() {
		return this.propertyEyedropper;
	}

	/**
	 * Turn the eyedropper button on or off (on by default). On, it is still hidden where nothing can pick a color from
	 * the screen ({@link #isEyedropperShown()}). Nothing is emitted.
	 * @param enabled true to offer the eyedropper
	 */
	public void setEyedropper(final boolean enabled) {
		if (this.propertyEyedropper == enabled) {
			return;
		}
		this.propertyEyedropper = enabled;
		if (!enabled) {
			cancelPick();
		}
		refreshEyedropper();
	}

	/**
	 * @return true when the eyedropper button is shown: the option is on and the platform can pick a color from the
	 *     screen (and did not answer that it cannot since)
	 */
	public boolean isEyedropperShown() {
		return this.propertyEyedropper && !this.pickUnavailable && ScreenPick.isSupported();
	}

	/**
	 * @return true while a pick waits for the user (the eyedropper button shows as checked)
	 */
	public boolean isPicking() {
		return this.pickHandle != null;
	}

	/** The button follows the option, the platform and the pick under way. */
	private void refreshEyedropper() {
		final boolean picking = isPicking();
		this.eyedropperButton.setVisible(isEyedropperShown());
		this.eyedropperButton.setChecked(picking);
		this.eyedropperButton.setTooltip(picking ? TIP_PICKING : TIP_EYEDROPPER);
	}

	/** A click on the eyedropper: it starts a pick, or gives the one that waits up. */
	private void toggleEyedropper() {
		if (isPicking()) {
			cancelPick();
		} else {
			startPick();
		}
	}

	private void startPick() {
		if (this.finished || !isEyedropperShown()) {
			return;
		}
		this.pickSerial++;
		final int serial = this.pickSerial;
		this.pickHandle = ScreenPick.pick((final ColorPickResult result) -> onPickResult(serial, result));
		refreshEyedropper();
	}

	/** Give the pick that waits up (Escape, a second click, a closing): the color does not change, nothing is said. */
	private void cancelPick() {
		final ColorPickHandle handle = this.pickHandle;
		if (handle == null) {
			return;
		}
		this.pickHandle = null;
		this.pickSerial++;
		handle.cancel();
		refreshEyedropper();
	}

	/** The end of a pick, on the UI thread: a color is a change of the user, a failure is told, a cancel is silent. */
	private void onPickResult(final int serial, final ColorPickResult result) {
		if (serial != this.pickSerial || this.pickHandle == null) {
			// given up since
			return;
		}
		this.pickHandle = null;
		try {
			switch (result.status()) {
				case PICKED:
					pick(result.color());
					break;
				case UNSUPPORTED:
					this.pickUnavailable = true;
					tellPickProblem(ETranslate.tr("ewol.colorpicker.eyedropper.unavailable"));
					break;
				case FAILED:
					// the message of gale is for the log (English, may be null); the user reads the translated text
					LOGGER.warn("ColorPickerDialog: the pick failed: {}", result.message());
					tellPickProblem(ETranslate.tr("ewol.colorpicker.eyedropper.failed"));
					break;
				case CANCELLED:
				default:
					break;
			}
		} catch (final Throwable error) {
			LOGGER.error("ColorPickerDialog: the end of the pick failed", error);
		}
		refreshEyedropper();
	}

	private void tellPickProblem(final String text) {
		final Window window = getWindow();
		if (window != null) {
			Toast.error(ETranslate.tr("ewol.colorpicker.eyedropper.title"), text).show(window);
		}
	}

	/** Escape gives a waiting pick up first: the dialog stays open. */
	@Override
	protected boolean onEscape() {
		if (isPicking()) {
			cancelPick();
			return true;
		}
		return super.onEscape();
	}

	// ========================================================================
	// Select, cancel
	// ========================================================================

	/**
	 * Choose a color as the user does with the swatches: the pickers show it, {@link #CHANGE} is emitted
	 * if it is not the color already given to the listeners.
	 * @param color the color
	 */
	public void pick(final Color color) {
		if (color != null) {
			change(HsvColor.fromColor(color, this.hsv), null);
		}
	}

	/**
	 * Select the color now (the Select button, Enter): the dialog closes {@link CloseResult#CONFIRMED}, the color goes
	 * first in the recent colors and {@link #CONFIRM} is emitted.
	 */
	public void select() {
		close(CloseResult.CONFIRMED);
	}

	/**
	 * Shown again after a closing: the picker starts from its color of now (the "old" half of the preview, what a
	 * cancel gives back).
	 */
	@Override
	protected void onShowing() {
		// the platform may have changed since the last time
		refreshEyedropper();
		if (!this.finished) {
			return;
		}
		this.finished = false;
		this.touched = false;
		this.originalColor = this.currentColor;
		this.lastEmitted = this.currentColor;
		this.preview.setOldColor(this.currentColor);
		showModel(null);
	}

	/**
	 * Confirmed: the color goes first in the recent colors, {@link #CONFIRM} is emitted. Cancelled (Escape, the Cancel
	 * button, the close button, {@code close()}): the original color is given back to the listeners of
	 * {@link #CHANGE} if the color had moved.
	 */
	@Override
	protected void onClosing(final CloseResult result) {
		cancelPick();
		this.finished = true;
		if (result == CloseResult.CONFIRMED) {
			if (this.touched) {
				RecentColors.push(this.currentColor);
			}
			emit(CONFIRM, this.currentColor);
			return;
		}
		if (!this.lastEmitted.equals(this.originalColor)) {
			this.lastEmitted = this.originalColor;
			this.currentColor = this.originalColor;
			this.hsv = HsvColor.fromColor(this.originalColor, this.hsv);
			showModel(null);
			emit(CHANGE, this.originalColor);
		}
	}

	// ========================================================================
	// Property accessors
	// ========================================================================

	/**
	 * @return the color now (the original one if the user did not change it)
	 */
	public Color getCurrentColor() {
		return this.currentColor;
	}

	public Color getValue() {
		return this.currentColor;
	}

	/**
	 * Set the color shown (nothing is emitted). While the user did not change the color, it is also the original
	 * one: the "old" half of the preview, and what a cancel gives back.
	 * @param value the color
	 */
	public void setValue(final Color value) {
		if (value == null) {
			return;
		}
		this.currentColor = value;
		this.lastEmitted = value;
		this.hsv = HsvColor.fromColor(value, this.hsv);
		this.hexBaseAlpha = value.a();
		if (!this.touched) {
			this.originalColor = value;
			this.preview.setOldColor(value);
		}
		showModel(null);
	}

	/**
	 * @return the color the picker was opened on, which a cancel gives back
	 */
	public Color getOriginalColor() {
		return this.originalColor;
	}

	/**
	 * @param color the color a cancel gives back, if it is not the one shown first
	 */
	public void setOriginalColor(final Color color) {
		if (color == null) {
			return;
		}
		this.originalColor = color;
		this.touched = true;
		this.preview.setOldColor(color);
	}

	public String getTitle() {
		return this.propertyLabelTitle;
	}

	public void setTitle(final String title) {
		if (this.propertyLabelTitle.equals(title)) {
			return;
		}
		this.propertyLabelTitle = title;
		super.setTitle(this.propertyLabelTitle);
	}

	public String getConfirmLabel() {
		return this.propertyLabelSelect;
	}

	public void setConfirmLabel(final String label) {
		if (this.propertyLabelSelect.equals(label)) {
			return;
		}
		this.propertyLabelSelect = label;
		this.selectButton.text(label);
	}

	public String getCancelLabel() {
		return this.propertyLabelCancel;
	}

	public void setCancelLabel(final String label) {
		if (this.propertyLabelCancel.equals(label)) {
			return;
		}
		this.propertyLabelCancel = label;
		this.cancelButton.text(label);
	}

	/**
	 * Read a hex code ({@code #RGB}, {@code #RRGGBB}, {@code #RRGGBBAA}, the {@code #} optional).
	 * @param hex the text
	 * @return the color, null if it is not one
	 */
	static Color hexToColor(final String hex) {
		return ColorHex.parse(hex);
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	public static ColorPickerDialog create() {
		return new ColorPickerDialog();
	}

	public static ColorPickerDialog create(final Color color) {
		return new ColorPickerDialog(color);
	}

	public ColorPickerDialog value(final Color color) {
		setValue(color);
		return this;
	}

	/**
	 * Turn the eyedropper on or off (on by default; hidden where the platform cannot pick a color from the screen).
	 * @param enabled true to offer the eyedropper
	 * @return this dialog for chaining
	 */
	public ColorPickerDialog eyedropper(final boolean enabled) {
		setEyedropper(enabled);
		return this;
	}

	public ColorPickerDialog title(final String title) {
		setTitle(title);
		return this;
	}

	public ColorPickerDialog confirmLabel(final String label) {
		setConfirmLabel(label);
		return this;
	}

	public ColorPickerDialog cancelLabel(final String label) {
		setCancelLabel(label);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called for each color the user picks. It lives as long as the widget, with
	 * nothing to keep; {@code subscribe(CHANGE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public ColorPickerDialog onChange(final Consumer<Color> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #CONFIRM}, called when the user confirms a color, with the color, before the
	 * {@link #CLOSE} listeners. It lives as long as the widget, with nothing to keep; {@code subscribe(CONFIRM,
	 * listener)} returns a subscription that removes it. {@code onCancel(Runnable)} hears the other way, after the
	 * original color is given back. {@link #onConfirm(Runnable)} runs at the same moment but gets no color.
	 * A lambda picks the overload by its parameter list ({@code () -> ...} or {@code value -> ...}); a method reference
	 * to an overloaded method ({@code onConfirm(System.out::println)}) does not compile as it fits both: write the
	 * lambda.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public ColorPickerDialog onConfirm(final Consumer<Color> listener) {
		subscribe(CONFIRM, listener);
		return this;
	}

	/**
	 * Add a listener of a confirmed closing that does not need the color: see {@link #onConfirm(Consumer)} for the
	 * lambda to write rather than a method reference.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	@Override
	public ColorPickerDialog onConfirm(final Runnable listener) {
		super.onConfirm(listener);
		return this;
	}

	/**
	 * The content of a color picker dialog is its plane, its strip and its fields: it is not replaced (a dialog of your own is {@code Dialog.create().content(widget)}).
	 * A {@code Dialog} subclass keeps the content API of the dialog: this one refuses it (see doc/API_CONVENTIONS.md).
	 * @param widget ignored
	 * @throws IllegalStateException always
	 */
	@Override
	public void setContent(final Widget widget) {
		throw refuse("setContent(widget)");
	}

	/**
	 * The content of a color picker dialog is its plane, its strip and its fields: it is not taken away.
	 * @throws IllegalStateException always
	 */
	@Override
	public void clearContent() {
		throw refuse("clearContent()");
	}

	/**
	 * A color picker dialog has no content of yours: its body (its plane, its strip and its fields) is its own and stays out of reach.
	 * @return null always
	 */
	@Override
	public Widget getContent() {
		return null;
	}

	private static IllegalStateException refuse(final String call) {
		return new IllegalStateException("ColorPickerDialog." + call + ": a color picker dialog is made of its plane, its strip and its fields and nothing else, "
				+ "it has no content of yours; Dialog.create().content(widget) builds a dialog of your own");
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Dialog
	@Override
	public ColorPickerDialog skin(final DialogSkin skin) {
		super.skin(skin);
		return this;
	}

	@Override
	public ColorPickerDialog button(final String label, final Runnable action) {
		super.button(label, action);
		return this;
	}

	@Override
	public ColorPickerDialog button(final String label) {
		super.button(label);
		return this;
	}

	@Override
	public ColorPickerDialog primaryButton(final String label, final Runnable action) {
		super.primaryButton(label, action);
		return this;
	}

	@Override
	public ColorPickerDialog primaryButton(final String label) {
		super.primaryButton(label);
		return this;
	}

	@Override
	public ColorPickerDialog cancelButton(final String label) {
		super.cancelButton(label);
		return this;
	}

	@Override
	public ColorPickerDialog cancelButton() {
		super.cancelButton();
		return this;
	}

	@Override
	public ColorPickerDialog confirmButton(final String label) {
		super.confirmButton(label);
		return this;
	}

	@Override
	public ColorPickerDialog confirmButton(final String label, final ButtonVariant variant) {
		super.confirmButton(label, variant);
		return this;
	}

	@Override
	public ColorPickerDialog onCancel(final Runnable listener) {
		super.onCancel(listener);
		return this;
	}

	@Override
	public ColorPickerDialog addFooter(final Widget widget) {
		super.addFooter(widget);
		return this;
	}

	@Override
	public ColorPickerDialog content(final Widget widget) {
		super.content(widget);
		return this;
	}

	// from Popup
	@Override
	public ColorPickerDialog placement(final Alignment placement) {
		super.placement(placement);
		return this;
	}

	@Override
	public ColorPickerDialog windowMargin(final float margin) {
		super.windowMargin(margin);
		return this;
	}

	@Override
	public ColorPickerDialog windowMargin(final float vertical, final float horizontal) {
		super.windowMargin(vertical, horizontal);
		return this;
	}

	@Override
	public ColorPickerDialog windowMargin(final float top, final float right, final float bottom, final float left) {
		super.windowMargin(top, right, bottom, left);
		return this;
	}

	@Override
	public ColorPickerDialog size(final float width, final float height) {
		super.size(width, height);
		return this;
	}

	@Override
	public ColorPickerDialog sizePercent(final float widthPercent, final float heightPercent) {
		super.sizePercent(widthPercent, heightPercent);
		return this;
	}

	@Override
	public ColorPickerDialog show() {
		super.show();
		return this;
	}

	@Override
	public ColorPickerDialog show(final Window window) {
		super.show(window);
		return this;
	}

	@Override
	public ColorPickerDialog onClose(final Consumer<CloseResult> listener) {
		super.onClose(listener);
		return this;
	}

	@Override
	public ColorPickerDialog cancelAction(final Runnable action) {
		super.cancelAction(action);
		return this;
	}

	@Override
	public ColorPickerDialog closeOnOutsideClick(final boolean closeOnOutside) {
		super.closeOnOutsideClick(closeOnOutside);
		return this;
	}

	// from AbstractBox
	@Override
	public ColorPickerDialog borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public ColorPickerDialog borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public ColorPickerDialog background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public ColorPickerDialog transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public ColorPickerDialog border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public ColorPickerDialog cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public ColorPickerDialog padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public ColorPickerDialog padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public ColorPickerDialog padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public ColorPickerDialog margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public ColorPickerDialog margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public ColorPickerDialog margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public ColorPickerDialog onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public ColorPickerDialog onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public ColorPickerDialog id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public ColorPickerDialog tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public ColorPickerDialog tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public ColorPickerDialog shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public ColorPickerDialog visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public ColorPickerDialog grow() {
		super.grow();
		return this;
	}

	@Override
	public ColorPickerDialog grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public ColorPickerDialog stretch() {
		super.stretch();
		return this;
	}

	@Override
	public ColorPickerDialog stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public ColorPickerDialog align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public ColorPickerDialog minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public ColorPickerDialog minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public ColorPickerDialog minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public ColorPickerDialog maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public ColorPickerDialog maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public ColorPickerDialog maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public ColorPickerDialog width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public ColorPickerDialog height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public ColorPickerDialog widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public ColorPickerDialog heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public ColorPickerDialog clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public ColorPickerDialog clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public ColorPickerDialog focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public ColorPickerDialog tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public ColorPickerDialog style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public ColorPickerDialog disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public ColorPickerDialog cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
