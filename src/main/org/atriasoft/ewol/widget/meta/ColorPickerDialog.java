/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.esignal.Signal;
import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.DimensionBorderRadius;
import org.atriasoft.etk.DimensionInsets;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.DialogSkin;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorField;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorHex;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorPlane;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorPreview;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorStrip;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorSwatches;
import org.atriasoft.ewol.widget.meta.colorpicker.HsvColor;
import org.atriasoft.ewol.widget.meta.colorpicker.RecentColors;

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
 *   <li>the palette of the theme, and the colors chosen before (this session).</li>
 * </ul>
 *
 * <p>The popup tells each change while the user works ({@link #signalColorChanged}, so that a scene can preview
 * the color). Select ({@link #signalValidate}) confirms it and puts it in the recent colors. Cancel, Escape and the
 * close button give the original color back ({@link #signalColorChanged} with it, if the color had moved), then
 * emit {@link #signalCancel}: a listener that applied the live colors is back to what it was.</p>
 *
 * <p>Example usage:</p>
 * <pre>{@code
 * ColorPickerDialog picker = ColorPickerDialog.create(Color.CORAL);
 * picker.signalColorChanged.connectAuto(this, MyClass::onColorPreview);
 * picker.signalValidate.connectAuto(this, MyClass::onColorSelected);
 * picker.signalCancel.connectAuto(this, MyClass::onColorCanceled);
 * windows.popUpWidgetPush(picker);
 * }</pre>
 *
 * <p>Theme styles: {@code ColorPicker.plane}, {@code ColorPicker.strip}, {@code ColorPicker.preview},
 * {@code ColorPicker.swatches}, {@code ColorPicker.checker}.</p>
 */
public class ColorPickerDialog extends Dialog {
	/** The title of a new picker, in English (what it always was); {@link #defaultTitle()} is the one in the language. */
	public static final String DEFAULT_TITLE = "Choose a color";
	/** The key of the title of a new picker, as a marker ({@code _T{key}}) for what translates it when shown. */
	public static final String DEFAULT_TITLE_KEY = "_T{ewol.colorpicker.title}";

	/**
	 * @return the title of a new picker, in the language of the user ({@link #DEFAULT_TITLE} in English)
	 */
	public static String defaultTitle() {
		return ETranslate.get(DEFAULT_TITLE_KEY);
	}

	/** The number of cells of the palette of the theme: the keys {@code swatch-1}... of {@code ColorPicker.swatches}. */
	private static final int PALETTE_SIZE = 10;
	/** The tooltip of the preview: its old half (at the left) gives the color back. */
	public static final String TIP_OLD = "_T{ewol.colorpicker.tip.old}";

	// ========================================================================
	// Signals
	// ========================================================================

	/** The color moves while the user works, and goes back to the original one on a cancel (if it had moved). */
	public final Signal<Color> signalColorChanged = new Signal<>();
	/** The user selects the color: the final one. */
	public final Signal<Color> signalValidate = new Signal<>();
	/** The user cancels (after {@link #signalColorChanged} gave the original color back). */
	public final SignalEmpty signalCancel = new SignalEmpty();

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
	/** Selected or cancelled: nothing more to say. */
	private boolean finished = false;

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
		setDialogSize(400, 400, 400, 640);

		for (int iii = 0; iii < 4; iii++) {
			this.channels.add(new Channel(this, iii));
		}
		this.hexField.maxLength(9);

		this.cancelButton = fixed(Button.create(this.propertyLabelCancel, this::cancel));
		this.selectButton = fixed(Button.primary(this.propertyLabelSelect, this::select));

		this.plane.signalChanged.connectAuto(this, ColorPickerDialog::onPicked);
		this.hueStrip.signalChanged.connectAuto(this, ColorPickerDialog::onPicked);
		this.alphaStrip.signalChanged.connectAuto(this, ColorPickerDialog::onPicked);
		this.preview.signalOldClicked.connectAuto(this, ColorPickerDialog::onOldClicked);
		this.themeSwatches.signalPick.connectAuto(this, ColorPickerDialog::onSwatch);
		this.recentSwatches.signalPick.connectAuto(this, ColorPickerDialog::onSwatch);
		this.hexField.signalModify.connectAuto(this, ColorPickerDialog::onHexModify);
		this.hexField.signalCommit.connectAuto(this, ColorPickerDialog::commitHex);
		this.hexField.signalEnter.connectAuto(this, ColorPickerDialog::onHexEnter);
		for (final Channel channel : this.channels) {
			channel.field.signalModify.connectAuto(channel, Channel::onModify);
			channel.field.signalCommit.connectAuto(channel, Channel::onCommit);
			channel.field.signalStep.connectAuto(channel, Channel::onStep);
			channel.field.signalEnter.connectAuto(channel, Channel::onEnter);
		}

		setContentWidget(buildContent());

		// Cancel, then Select (the primary one, last at the right); Enter selects, Escape cancels
		addFooterWidget(this.cancelButton);
		addFooterWidget(this.selectButton);
		setDefaultButton(this.selectButton);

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
		button.setExpand(Vector2b.FALSE);
		button.setFill(Vector2b.FALSE);
		button.setMinSize(new Dimension2f(new Vector2f(88, 10), Distance.PIXEL));
		return button;
	}

	private static Label caption(final String text) {
		final Label label = Label.muted(text);
		label.minSizePixelX(40);
		return label;
	}

	private LinearLayout buildContent() {
		this.plane.expand(true, true).fill(true, true);
		this.hueStrip.expand(true, false).fill(true, false);
		this.alphaStrip.expand(true, false).fill(true, false);

		// the old and the new color, and the hex code
		this.preview.expand(true, false).fill(true, true);
		this.preview.minSizePixel(80, 36);
		this.preview.setTooltip(TIP_OLD);
		final Row oldNew = Row.of(caption(ETranslate.tr("ewol.colorpicker.old")).expand(true, false).fill(true, false),
				caption(ETranslate.tr("ewol.colorpicker.new")).expand(true, false).fill(true, false)).gap(0);
		oldNew.expand(true, false).fill(true, false);
		final Column previewBox = Column.of(this.preview, oldNew).gap(2);
		previewBox.expand(true, false).fill(true, false);
		this.hexField.expand(true, false).fill(true, false);
		final Column hexBox = Column.of(this.hexField, caption(ETranslate.tr("ewol.colorpicker.hex")).expand(true, false).fill(true, false)).gap(2);
		hexBox.expand(false, false).fill(true, false);
		hexBox.minSizePixel(128, 0);
		final Row previewRow = Row.of(previewBox, hexBox).gap(12);
		previewRow.expand(true, false).fill(true, false);

		// R G B A
		final String[] names = { ETranslate.tr("ewol.colorpicker.red"), ETranslate.tr("ewol.colorpicker.green"),
				ETranslate.tr("ewol.colorpicker.blue"), ETranslate.tr("ewol.colorpicker.alpha") };
		final Row channelRow = Row.create().gap(8);
		channelRow.expand(true, false).fill(true, false);
		for (int iii = 0; iii < 4; iii++) {
			final Channel channel = this.channels.get(iii);
			channel.field.expand(true, false).fill(true, false);
			final Column column = Column.of(channel.field, caption(names[iii]).expand(true, false).fill(true, false))
					.gap(2);
			column.expand(true, false).fill(true, false);
			channelRow.add(column);
		}

		// the swatches
		this.themeSwatches.expand(true, false).fill(true, false);
		this.recentSwatches.expand(true, false).fill(true, false);
		// both labels get the room of the longer one, so that the two rows of swatches line up in any language
		final String themeText = ETranslate.tr("ewol.colorpicker.theme");
		final String recentText = ETranslate.tr("ewol.colorpicker.recent");
		final float labelWidth = Math.max(52.0f, Math.max(labelWidth(themeText), labelWidth(recentText)));
		final Row themeRow = Row.of(sideLabel(themeText, labelWidth), this.themeSwatches).gap(8);
		themeRow.expand(true, false).fill(true, false);
		final Row recentRow = Row.of(sideLabel(recentText, labelWidth), this.recentSwatches).gap(8);
		recentRow.expand(true, false).fill(true, false);

		final Column content = Column.of(this.plane, this.hueStrip, this.alphaStrip, previewRow, channelRow, themeRow,
				recentRow).gap(8);
		content.expand(true, true).fill(true, true);
		return content;
	}

	/**
	 * The width a muted label needs for a text: measured with the font it is drawn with (the style's font size),
	 * plus the 6 px that a label adds around its text (see {@code Label.calculateMinMaxSize}).
	 */
	private static float labelWidth(final String text) {
		final CompositingText measure = new CompositingText();
		final float size = ThemeManager.style(Label.MUTED_STYLE).number("font-size", StyleState.NORMAL, 0.0f);
		measure.setFontSize(size > 0.0f ? Math.round(size) : 0);
		return (float) Math.ceil(measure.calculateSize(text).x()) + 6.0f;
	}

	private static Label sideLabel(final String text, final float width) {
		final Label label = Label.muted(text);
		label.minSizePixelX(width);
		label.expand(false, false).fill(false, false);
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
		this.signalColorChanged.emit(this.currentColor);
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
	// Select, cancel
	// ========================================================================

	/**
	 * Choose a color as the user does with the swatches: the pickers show it, {@link #signalColorChanged} is emitted
	 * if it is not the color already given to the listeners.
	 * @param color the color
	 */
	public void pick(final Color color) {
		if (color != null) {
			change(HsvColor.fromColor(color, this.hsv), null);
		}
	}

	/**
	 * Select the color now: it goes first in the recent colors, {@link #signalValidate} is emitted and the popup closes.
	 */
	public void select() {
		if (this.finished || isDestroyed()) {
			return;
		}
		this.finished = true;
		if (this.touched) {
			RecentColors.push(this.currentColor);
		}
		this.signalValidate.emit(this.currentColor);
		autoDestroy();
	}

	/**
	 * Cancel (Escape, the Cancel button, the close button): the original color is given back to the listeners of
	 * {@link #signalColorChanged} if the color had moved, then {@link #signalCancel} is emitted.
	 */
	@Override
	protected void handleClose() {
		if (isDestroyed() || this.finished) {
			return;
		}
		this.finished = true;
		if (!this.lastEmitted.equals(this.originalColor)) {
			this.lastEmitted = this.originalColor;
			this.currentColor = this.originalColor;
			this.signalColorChanged.emit(this.originalColor);
		}
		this.signalCancel.emit();
		super.handleClose();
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
		this.selectButton.label(label);
	}

	public String getCancelLabel() {
		return this.propertyLabelCancel;
	}

	public void setCancelLabel(final String label) {
		if (this.propertyLabelCancel.equals(label)) {
			return;
		}
		this.propertyLabelCancel = label;
		this.cancelButton.label(label);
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

	public ColorPickerDialog onColorChanged(final java.util.function.Consumer<Color> callback) {
		keepConnection(this.signalColorChanged.connect(callback));
		return this;
	}

	public ColorPickerDialog onValidate(final java.util.function.Consumer<Color> callback) {
		keepConnection(this.signalValidate.connect(callback));
		return this;
	}

	/**
	 * What to do on a cancel (this replaces {@link Dialog#onCancel(Runnable)}: the cancel action of a color picker
	 * is {@link #signalCancel}, emitted by the closing).
	 * @param callback the callback of {@link #signalCancel}
	 * @return this popup for chaining
	 */
	@Override
	public ColorPickerDialog onCancel(final Runnable callback) {
		keepConnection(this.signalCancel.connect(callback));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Dialog
	@Override
	public ColorPickerDialog skin(final DialogSkin skin) {
		super.skin(skin);
		return this;
	}

	@Override
	public ColorPickerDialog defaultButton(final Button button) {
		super.defaultButton(button);
		return this;
	}

	@Override
	public ColorPickerDialog content(final Widget widget) {
		super.content(widget);
		return this;
	}

	@Override
	public ColorPickerDialog footer(final Widget widget) {
		super.footer(widget);
		return this;
	}

	@Override
	public ColorPickerDialog dialogSize(final float minW, final float minH, final float maxW, final float maxH) {
		super.dialogSize(minW, minH, maxW, maxH);
		return this;
	}

	@Override
	public ColorPickerDialog dialogSizePercent(final float widthPercent, final float heightPercent) {
		super.dialogSizePercent(widthPercent, heightPercent);
		return this;
	}

	@Override
	public ColorPickerDialog onClose(final Runnable callback) {
		super.onClose(callback);
		return this;
	}

	// from Popup
	@Override
	public ColorPickerDialog closeOnOutsideClick(final boolean closeOnOutside) {
		super.closeOnOutsideClick(closeOnOutside);
		return this;
	}

	// from Box
	@Override
	public ColorPickerDialog borderWidth(final DimensionInsets borderWidth) {
		super.borderWidth(borderWidth);
		return this;
	}

	@Override
	public ColorPickerDialog cornerRadius(final DimensionBorderRadius borderRadius) {
		super.cornerRadius(borderRadius);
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
	public ColorPickerDialog margin(final DimensionInsets margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public ColorPickerDialog padding(final DimensionInsets padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public ColorPickerDialog border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public ColorPickerDialog cornerRadius(final float radius) {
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

	// from SingleContainer
	@Override
	public ColorPickerDialog child(final Widget widget) {
		super.child(widget);
		return this;
	}

	// from Widget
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
	public ColorPickerDialog expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public ColorPickerDialog expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public ColorPickerDialog expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public ColorPickerDialog fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public ColorPickerDialog fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public ColorPickerDialog fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public ColorPickerDialog expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public ColorPickerDialog expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public ColorPickerDialog expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public ColorPickerDialog gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public ColorPickerDialog visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public ColorPickerDialog minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public ColorPickerDialog minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public ColorPickerDialog minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public ColorPickerDialog minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public ColorPickerDialog maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public ColorPickerDialog maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public ColorPickerDialog maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public ColorPickerDialog maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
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
	// END fluent overrides
}
