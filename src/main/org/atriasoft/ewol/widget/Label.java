/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Configs;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Padding;
import org.atriasoft.ewol.compositing.AlignMode;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.FontFamily;
import org.atriasoft.ewol.compositing.Gradient;
import org.atriasoft.ewol.compositing.TextBase;
import org.atriasoft.ewol.compositing.TextEffects;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.internal.LayoutFacts;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.Unset;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A text. {@link #setText(String)} shows it as it is, {@link #setMarkup(String)} reads {@code <b>}, {@code <i>},
 * {@code <font color=...>} and {@code <br/>}.
 * <pre>{@code
 * Label.create("Bob <admin>");                                  // shown as it is
 * Label.create("").markup("<b>Bold</b> and <i>italic</i>");
 * Label.title("Settings");  Label.muted("A quiet note");  Label.error("The name is required");
 * }</pre>
 * <p>A key of the translations ({@code _T{key}}) is translated in both (see {@link #setAutoTranslate}), and again
 * when the language changes ({@code ETranslate.setLanguage}): the label follows the language by itself. A text of the
 * user put in a markup goes through {@code TextBase.escapeMarkup} first.</p>
 *
 * <p>Event: {@link #CLICK} ({@link #onClick}), when the user clicks the label.</p>
 */
public class Label extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(Label.class);
	/** A tag of the markup, taken out of the text the layout dump shows. */
	private static final Pattern MARKUP_TAG = Pattern.compile("<[^>]*>");
	/** The style of a quiet text (the muted text color). */
	public static final String MUTED_STYLE = "Label.muted";
	/** The key of the size of the text, inherited from the widgets around the label. */
	private static final String FONT_SIZE_KEY = "font-size";
	/** The style of an error message (the danger color of the theme). */
	public static final String ERROR_STYLE = "Label.error";
	/** The style of a page title (large and bold). */
	public static final String TITLE_STYLE = "Label.title";
	/** The style of a section heading (a little larger than the text, bold). */
	public static final String HEADING_STYLE = "Label.heading";
	/** The user clicked the label. */
	public static final WidgetEvent<Void> CLICK = WidgetEvent.of(Label.class, "CLICK");
	private String propertyValue = "";
	/** The text is markup ({@link #setMarkup}), else a plain text ({@link #setText}). */
	private boolean propertyMarkup = false;
	private float propertyFontSize = 0.0f;
	private final CompositingText textCompose = new CompositingText();
	private String value = "";
	private static final String ELLIPSIS = "…";
	private float cutWidth = 0.0f;
	private boolean ellipsized = false;
	/** An error label ({@link #error}): hidden while its text is empty. */
	private boolean hiddenWhenEmpty = false;
	/** The application hid the label ({@link #setVisible}): a text does not show it again, even an error label. */
	private boolean hiddenByApplication = false;
	/** The width, in pixels of the screen, the text wraps on, 0 for none: set by a form for its messages. */
	private float wrapWidth = 0.0f;
	/** The width the lines of the last measure stopped at (see {@link #wrapWidth}), for the drawing. */
	private float wrapStop = 0.0f;
	// Last measure of the decorated text: it only depends on the text, the width limit and the font (with its glyphs).
	private String measuredValue = null;
	private float measuredAlignmentStop = 0.0f;
	private long measuredFontRevision = -1;
	private Vector2f measuredSize = Vector2f.ZERO;
	/** The texts the label keeps room for ({@link #setReservedTexts}), and the width of the widest at a font revision. */
	private List<String> reservedTexts = List.of();
	private long reservedRevision = -1;
	private float reservedWidthCache = 0.0f;
	// Room above the first line, in pixels of the screen: 3 logical px, more when the accents of the capitals
	// rise higher (large fonts). It is set by measure.
	private float accentRoom = 3.0f;
	/** The room of the effects of the text (shadow, outline) on each side, in pixels of the screen: left, top, right, bottom. */
	private float[] inkRoom = { 0.0f, 0.0f, 0.0f, 0.0f };

	/** The text color set on the label, Unset to take the one of the widgets around it (theme). */
	private Color propertyTextColor = Unset.COLOR;
	private boolean propertyAutoTranslate = true;
	/** The revision of the translations {@link #value} was translated with ({@code ETranslate.getRevision()}). */
	private int translatedRevision = -1;

	public Label() {
		this("---");
	}
	
	public Label(final String label) {
		setMaxClickCount(1);
		setFocusable(false);
		setText(label);
	}
	
	/**
	 * Translate the {@code _T{key}} markers of the text again when the translations changed (a new language) since
	 * they were: the label follows the language without its application doing anything.
	 * @param measuring true from {@link #measure()}, which takes the new size itself; false elsewhere, where a new text
	 *                  asks for a layout (its width changes)
	 */
	private void refreshTranslation(final boolean measuring) {
		if (!this.propertyAutoTranslate || !this.propertyValue.contains("_T{")) {
			return;
		}
		final int revision = ETranslate.getRevision();
		if (revision == this.translatedRevision) {
			return;
		}
		final String translated = ETranslate.get(this.propertyValue);
		this.translatedRevision = revision;
		if (translated.equals(this.value)) {
			return;
		}
		this.value = translated;
		requestRedraw();
		if (!measuring) {
			requestLayout();
		}
	}

	@Override
	protected void measure() {
		refreshTranslation(true);
		LOGGER.trace("calculateMinMaxSize !!! data = '{}'", this.value);
		final Vector2f tmpMax = getAskedMaxSize();
		final Vector2f tmpMin = getAskedMinSize();
		//EWOL_DEBUG("[" + getId() + "] {" + getObjectType() + "} tmpMax : " + tmpMax);
		final float alignmentStop;
		final float wrapLimit = this.wrapWidth > 0.0f ? Math.min(tmpMax.x(), this.wrapWidth) : tmpMax.x();
		if (this.wrapWidth > 0.0f) {
			// the lines are measured to fit, with the room the label adds on both sides (below): it is no wider than asked
			alignmentStop = wrapLimit - px(6) - 1.0f;
		} else if (wrapLimit <= 999999) {
			alignmentStop = wrapLimit - px(4);
			//EWOL_DEBUG("[" + getId() + "] {" + getObjectType() + "}     force Alignment ");
		} else {
			alignmentStop = 0;
		}
		this.textCompose.setTextAlignment(0, alignmentStop, AlignMode.LEFT);
		// The font of the style first: the measure below is the one of the font the text is drawn with.
		applyFont();
		// before the revision is read: the measure of the rise may add a glyph to the font
		this.accentRoom = Math.max(px(3), (float) Math.ceil(this.textCompose.calculateAccentRise()));
		this.wrapStop = alignmentStop;
		final String markup = getMarkup();
		Vector2f minSize;
		final long fontRevision = this.textCompose.getMetricsRevision();
		if (this.measuredValue != null && this.measuredValue.equals(markup) && this.measuredAlignmentStop == alignmentStop
				&& this.measuredFontRevision == fontRevision) {
			minSize = this.measuredSize;
		} else {
			minSize = this.textCompose.calculateSizeDecorated(markup);
			// a measure that adds glyphs to the font changes its revision: keeping the one read before
			// it measures the text once more at the next layout, with the atlas as it is now
			this.measuredValue = markup;
			this.measuredAlignmentStop = alignmentStop;
			this.measuredFontRevision = fontRevision;
			this.measuredSize = minSize;
		}
		final float reserved = reservedWidth(fontRevision);
		if (reserved > minSize.x()) {
			minSize = new Vector2f(reserved, minSize.y());
		}
		this.textCompose.flush();
		// the room of the effects of the base around the text (a shadow, an outline): the box of the label does not cut
		// them (the effects of a state draw in the same room)
		// the same room on both sides: a centered text stays centered whatever the side its shadow falls on
		final float[] ink = readTextEffects(true).getInkOverflow();
		final float side = px(Math.max(ink[0], ink[2]));
		final float upDown = px(Math.max(ink[1], ink[3]));
		this.inkRoom = new float[] { side, upDown, side, upDown };
		// with the px(4) added below: px(3) under the lines and accentRoom (px(3) or more) above them
		minSize = minSize.add(px(2) + this.inkRoom[0] + this.inkRoom[2],
				this.accentRoom - px(1) + this.inkRoom[1] + this.inkRoom[3]);
		//EWOL_DEBUG("[" + getId() + "] {" + getObjectType() + "} minSize : " + minSize);
		
		this.minSize = new Vector2f(FMath.avg(tmpMin.x(), px(4) + minSize.x(), tmpMax.x()), //
				FMath.avg(tmpMin.y(), px(4) + minSize.y(), tmpMax.y()));
		LOGGER.trace("[{}] Result min size : {}", getUid(), this.minSize);
	}
	
	/**
	 * Wrap the text on a width, as a maximum width does, from a measure of the container that holds the label (a form
	 * for its messages): nothing is laid out again, the container is measuring.
	 * @param width the width in pixels of the screen, 0 for none
	 */
	void setWrapWidth(final float width) {
		this.wrapWidth = Math.max(0.0f, width);
	}

	/** @return whether the label wraps on a width of its container */
	boolean hasWrapWidth() {
		return this.wrapWidth > 0.0f;
	}

	/** The words of a text in lines no wider than a width (a word wider than it has a line of its own). */
	private String wrapLines(final String text, final float stop) {
		final StringBuilder out = new StringBuilder();
		final float space = this.textCompose.calculateSize(' ').x();
		float lineWidth = 0.0f;
		for (final String word : text.split(" ", -1)) {
			final float wordWidth = this.textCompose.calculateSize(word).x();
			if (lineWidth > 0.0f && lineWidth + space + wordWidth > stop) {
				out.append('\n');
				lineWidth = 0.0f;
			} else if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') {
				out.append(' ');
				lineWidth += space;
			}
			out.append(word);
			lineWidth += wordWidth;
		}
		return out.toString();
	}

	/**
	 * Show or hide the label. An error label ({@link #error(String)}) with no text stays hidden whatever is asked, and
	 * one the application hid stays hidden whatever text it gets.
	 * @param visible false to take the label out of the layout
	 */
	@Override
	public void setVisible(final boolean visible) {
		this.hiddenByApplication = !visible;
		super.setVisible(visible && !(this.hiddenWhenEmpty && this.propertyValue.isEmpty()));
	}

	/**
	 * The font size set on the label, 0 when none is set (then the style's {@code font-size} applies): what
	 * {@link #setFontSize(float)} gave. The size the text is drawn with is {@link #getEffectiveFontSize()}.
	 * @return the size, 0 for the one of the theme or the system
	 */
	public float getFontSize() {
		return this.propertyFontSize;
	}

	/**
	 * The font size the text is drawn with, in the unit of the {@code font-size} of the theme: the one set on the label
	 * ({@link #setFontSize(float)}), else the {@code font-size} of its style or of the nearest widget around it that
	 * sets one (inherited, as in CSS), else the size of the system's font. Never 0, unlike {@link #getFontSize()}: a
	 * label twice as big as another is {@code fontSize(other.getEffectiveFontSize() * 2)}.
	 * @return the size, rounded to a whole size as the font is loaded
	 */
	public float getEffectiveFontSize() {
		final int size = getFontSizeToDraw();
		return size > 0 ? size : Configs.getConfigFonts().getSize();
	}

	/**
	 * The font the text is drawn with: the first registered font of the {@code font-family} of its style or of the
	 * nearest widget around it that sets one (inherited, as in CSS), else the font of the configuration. A font file of
	 * a theme ({@code url(fonts/Title.svg)}) is named {@code url(its URI)}.
	 * @return the name of the font
	 */
	public String getEffectiveFontName() {
		final String name = getFontNameToDraw();
		return name.isEmpty() ? Configs.getConfigFonts().getName() : name;
	}

	/** The font of the inherited {@code font-family} the text is drawn with, "" for the font of the configuration. */
	private String getFontNameToDraw() {
		final Object family = getInheritedTextStyle(Theme.FONT_FAMILY_KEY, true);
		return family instanceof final FontFamily fonts ? fonts.pick() : "";
	}

	/**
	 * The font size the text is drawn with: the one set on the label, else the {@code font-size} of the base of its style
	 * or of the nearest widget around it that sets one (inherited, as in CSS), else 0 (the system default). It goes
	 * through {@link CompositingText#setFont}, which changes the metrics revision the cached measure depends on.
	 */
	private int getFontSizeToDraw() {
		if (this.propertyFontSize > 0.0f) {
			return Math.round(this.propertyFontSize);
		}
		Object size = getInheritedTextStyle(FONT_SIZE_KEY, true);
		if (size instanceof final List<?> list && list.size() == 1) {
			size = list.get(0);
		}
		return size instanceof final Float value && value > 0.0f ? Math.round(value) : 0;
	}

	/**
	 * Gives the font of the label (set, or style's) to the text composition, with the keys of the text the theme gives
	 * it or the widgets around it: {@code font-family}, {@code letter-spacing}, {@code text-transform} (read in the
	 * base: they change the size), {@code text-shadow} and {@code -webkit-text-stroke} (in the state).
	 */
	private void applyFont() {
		// the font and the effects together, one load: the effects choose the atlas, with room for the effects of every
		// state (a glow on hover does not load another atlas)
		this.textCompose.setFont(getFontNameToDraw(), getFontSizeToDraw(), readTextEffects(false), readEffectRoom());
		final Object spacing = getInheritedTextStyle(Theme.LETTER_SPACING_KEY, true);
		this.textCompose.setLetterSpacing(spacing instanceof final Float value ? value : 0.0f);
		final Object transform = getInheritedTextStyle(Theme.TEXT_TRANSFORM_KEY, true);
		this.textCompose.setTextTransform(transform instanceof final String value ? value : null);
	}

	/**
	 * The effects of the text: the {@code text-shadow} and {@code -webkit-text-stroke} (or {@code text-stroke}) of the
	 * nearest style that sets them.
	 * @param base true for the ones of the base of the styles (the room the layout keeps), false for the state's
	 */
	private TextEffects readTextEffects(final boolean base) {
		final Object shadows = getInheritedTextStyle(Theme.TEXT_SHADOW_KEY, base);
		// either name of the outline: the one a nearer layer sets wins
		final Object stroke = getInheritedTextStyle(Theme.TEXT_STROKE_KEY, Theme.TEXT_STROKE_SHORT_KEY, base);
		if (shadows == null && stroke == null) {
			return TextEffects.NONE;
		}
		return new TextEffects(toShadows(shadows), stroke instanceof final TextEffects.Stroke outline ? outline : null);
	}

	/** The shadows of a value of {@code text-shadow}, empty for another value. */
	private static List<TextEffects.Shadow> toShadows(final Object shadows) {
		final List<TextEffects.Shadow> list = new ArrayList<>();
		if (shadows instanceof final List<?> values) {
			for (final Object value : values) {
				if (value instanceof final TextEffects.Shadow shadow) {
					list.add(shadow);
				}
			}
		}
		return list;
	}

	/** The largest effects the text may take, whatever the state: the atlas keeps room for them. */
	private TextEffects readEffectRoom() {
		final List<TextEffects> all = new ArrayList<>();
		for (final Object shadows : getInheritedTextStyleValues(Theme.TEXT_SHADOW_KEY)) {
			all.add(new TextEffects(toShadows(shadows), TextEffects.Stroke.NONE));
		}
		for (final Object stroke : getInheritedTextStyleValues(Theme.TEXT_STROKE_KEY, Theme.TEXT_STROKE_SHORT_KEY)) {
			if (stroke instanceof final TextEffects.Stroke outline) {
				all.add(new TextEffects(List.of(), outline));
			}
		}
		return TextEffects.room(all);
	}

	/**
	 * Keep the label at least as wide as the widest of some texts (plain, already translated), in the font it is drawn
	 * with: a time or a button whose text changes does not move what is next to it. Used inside the package (Timer).
	 * @param texts the texts it may show, none to reserve nothing
	 * @return whether the reservation changed (the caller asks for the layout)
	 */
	boolean setReservedTexts(final String... texts) {
		final List<String> next = List.of(texts);
		if (next.equals(this.reservedTexts)) {
			return false;
		}
		this.reservedTexts = next;
		this.reservedRevision = -1;
		return true;
	}

	/** The widest of the reserved texts, in the font of the label (measured again when the font changes). */
	private float reservedWidth(final long fontRevision) {
		if (this.reservedTexts.isEmpty()) {
			return 0.0f;
		}
		if (this.reservedRevision != fontRevision) {
			float widest = 0.0f;
			for (final String text : this.reservedTexts) {
				widest = Math.max(widest, this.textCompose.calculateSizeDecorated(decorate(TextBase.escapeMarkup(text))).x());
			}
			this.reservedRevision = fontRevision;
			this.reservedWidthCache = widest;
		}
		return this.reservedWidthCache;
	}

	/** The text as drawn: the value (escaped when it is plain), in bold if the style's {@code font-bold} says so. */
	private String getMarkup() {
		final String markup;
		if (this.propertyMarkup) {
			markup = this.value;
		} else if (this.wrapWidth > 0.0f) {
			// wrapped by a container (setWrapWidth): the lines of the last measure, joined by <br/>
			markup = TextBase.escapeMarkup(wrapLines(this.value, this.wrapStop)).replace("\n", "<br/>");
		} else {
			markup = TextBase.escapeMarkup(this.value);
		}
		return decorate(markup);
	}

	/** The markup in italics and in bold when the style says so. */
	private String decorate(final String markup) {
		String out = markup;
		if (getInheritedTextStyle(Theme.FONT_STYLE_KEY, true) instanceof final Boolean italic && italic) {
			out = "<i>" + out + "</i>";
		}
		if (isBoldStyle()) {
			out = "<b>" + out + "</b>";
		}
		return out;
	}

	/** Whether the style draws the text in bold: the label's own font-weight, else its own font-bold, else a font-weight of the widgets around it. */
	private boolean isBoldStyle() {
		Object weight = getStyle().get(Theme.FONT_WEIGHT_KEY, StyleState.NORMAL);
		if (weight == null) {
			weight = getStyle().get("font-bold", StyleState.NORMAL);
		}
		if (weight == null) {
			weight = getInheritedTextStyle(Theme.FONT_WEIGHT_KEY, true);
		}
		return weight instanceof final Boolean bold && bold;
	}

	/**
	 * @return the text given to {@link #setText(String)}, or the markup given to {@link #setMarkup(String)}
	 */
	public String getText() {
		return this.propertyValue;
	}

	/**
	 * @return the text as the label reads it to the user: {@link #getText()} with its {@code _T{key}} markers translated
	 *         in the language of the moment (the same text when there is none, or after {@code autoTranslate(false)})
	 */
	public String getDisplayedText() {
		refreshTranslation(false);
		return this.value;
	}

	/**
	 * @return whether the text is markup ({@link #setMarkup(String)}), not a plain text
	 */
	public boolean isMarkup() {
		return this.propertyMarkup;
	}
	
	public boolean isAutoTranslate() {
		return this.propertyAutoTranslate;
	}

	@Override
	LayoutFacts layoutFacts() {
		// the text already displayed (the value of the last measure): no re-translation, no layout asked by a dump
		final String shown = this.value;
		final String plain = this.propertyMarkup ? MARKUP_TAG.matcher(shown).replaceAll("") : shown;
		// the color of a markup that sets one, a gradient, and a text with a shadow or an outline (drawn in other colors
		// around it) are not one color against the background: unknown
		final boolean oneColor = getInheritedTextGradient() == null && !(this.propertyMarkup && shown.contains("color="))
				&& readTextEffects(false).isEmpty();
		return super.layoutFacts().withText(plain, this.measuredSize.x(), oneColor ? getInheritedTextColor() : null,
				getEffectiveFontSize(), isBoldStyle());
	}

	@Override
	protected void onDraw() {
		this.textCompose.draw();
	}
	
	@Override
	protected boolean onEventInput(final EventInput event) {
		//LOGGER.debug("Event on Label ...");
		if (event.inputId() == 1) {
			if (KeyStatus.pressSingle == event.status()) {
				// nothing to do ...
				emit(CLICK);
				return true;
			}
		}
		return false;
	}
	
	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		this.textCompose.clear();
		applyFont();
		//final int paddingSize = 2;
		final float edge = px(2);
		// px(3) under the lines, accentRoom above them (measure): the accents of the capitals rise
		// above the em box a line holds
		final Padding padding = new Padding(edge + this.inkRoom[0], this.accentRoom + this.inkRoom[1],
				edge + this.inkRoom[2], edge + this.inkRoom[3]);
		
		final Vector2f tmpMax = getAskedMaxSize();
		// to know the size of one line :
		final Vector2f minSize = this.textCompose.calculateSize('A');
		
		//minSize.setX(etk::max(minSize.x(), this.minSize.x()));
		//minSize.setY(etk::max(minSize.y(), this.minSize.y()));
		if (tmpMax.x() <= 999999) {
			this.textCompose.setTextAlignment(0, tmpMax.x() - padding.x(), AlignMode.LEFT);
		}
		
		//Vector2f localSize = this.minSize.clipInteger();
		// a label given less width than its text needs (a chip of a full line) cuts the text with an ellipsis, when it was asked to
		final boolean cut = this.cutWidth > 0.0f && !this.propertyMarkup && this.wrapWidth <= 0.0f
				&& this.cutWidth < this.minSize.x() - 0.5f;
		final Vector2f tmpSizeShaper = cut ? new Vector2f(this.cutWidth, this.minSize.y()) : this.minSize;
		this.ellipsized = cut;

		// the text sits in the size the layout gave by the alignment: the label's, else the one its parent gives
		// (left in a row or a column, centered in a button)
		final Vector2f delta = getContentAlign().offset(cut ? this.size.less(this.minSize).withX(0.0f) : this.size.less(this.minSize));
		final Vector2f tmpOriginShaper = delta;
		final Vector2f tmpSizeText = tmpSizeShaper.less(padding.x(), padding.y());
		
		Vector2f tmpTextOrigin = tmpOriginShaper;
		//localSize = localSize.less(2 * paddingSize, 2 * paddingSize, 0);
		
		//tmpTextOrigin = tmpTextOrigin.withY(tmpTextOrigin.y() + (this.minSize.y() - 2 * paddingSize) - minSize.y());
		tmpTextOrigin = tmpTextOrigin
				.withY(tmpTextOrigin.y() + this.minSize.y() - this.textCompose.getHeight() - padding.top());// - this.minSize.y() - paddingSize);
		tmpTextOrigin = tmpTextOrigin.withX(tmpTextOrigin.x() + padding.left());
		
		final Vector2f textPos = new Vector2f(tmpTextOrigin.x(), tmpTextOrigin.y());
		
		final Vector2f drawClippingPos = tmpOriginShaper.less(new Vector2f(padding.left(), padding.bottom()));
		final Vector2f drawClippingSize = tmpOriginShaper.add(tmpSizeShaper); /// new  Vector2f((this.size.x() - paddingSize), (this.size.y() - paddingSize), 1);
		
		// clean the element
		this.textCompose.reset();
		this.textCompose.setDefaultColorFg(getInheritedTextColor());
		this.textCompose.setDefaultColorBg(Color.NONE);
		this.textCompose.setPos(tmpTextOrigin);
		LOGGER.trace("[{}] '{}' display at pos={}, size={}", getUid(), this.value, tmpTextOrigin, this.size);
		this.textCompose.setTextAlignment(tmpTextOrigin.x(), tmpTextOrigin.x() + tmpSizeText.x(), AlignMode.LEFT);
		this.textCompose.setClipping(drawClippingPos, drawClippingSize);
		// a text-color gradient spans the text (its first line's top to its last line's bottom)
		final Gradient gradient = getInheritedTextGradient();
		if (gradient != null) {
			final Vector2f textSize = this.measuredSize;
			this.textCompose.setFillGradient(gradient,
					new Vector2f(tmpTextOrigin.x(), tmpTextOrigin.y() + this.textCompose.getHeight() - textSize.y()),
					textSize);
		} else {
			this.textCompose.setFillGradient(null, Vector2f.ZERO, Vector2f.ZERO);
		}
		if (cut) {
			this.textCompose.printDecorated(decorate(TextBase.escapeMarkup(cutToWidth(this.value, tmpSizeText.x()))));
		} else {
			this.textCompose.printDecorated(getMarkup());
		}
		this.textCompose.flush();
	}

	/** The longest start of a text that fits a width once the ellipsis follows it. */
	private String cutToWidth(final String text, final float width) {
		int low = 0;
		int high = text.length();
		while (low < high) {
			final int middle = (low + high + 1) / 2;
			final String start = text.substring(0, middle).stripTrailing() + ELLIPSIS;
			if (this.textCompose.calculateSizeDecorated(decorate(TextBase.escapeMarkup(start))).x() <= width) {
				low = middle;
			} else {
				high = middle - 1;
			}
		}
		return text.substring(0, low).stripTrailing() + ELLIPSIS;
	}

	/**
	 * Cut the text with an ellipsis to a width, the room its container gives it (its least size stays the one of the
	 * whole text). A markup or a wrapped text is never cut.
	 * @param width the width of the room in pixels of the screen, 0 for the whole text
	 */
	void setCutWidth(final float width) {
		if (this.cutWidth != width) {
			this.cutWidth = width;
			requestRedraw();
		}
	}

	/** @return whether the last drawing of the label showed a text cut with an ellipsis */
	boolean isEllipsized() {
		return this.ellipsized;
	}
	
	public void setAutoTranslate(final boolean propertyAutoTranslate) {
		if (this.propertyAutoTranslate == propertyAutoTranslate) {
			return;
		}
		this.propertyAutoTranslate = propertyAutoTranslate;
		this.translatedRevision = -1;
		if (propertyAutoTranslate) {
			this.value = ETranslate.get(this.propertyValue);
		} else {
			this.value = this.propertyValue;
		}
		requestRedraw();
		requestLayout();
	}

	@Override
	protected Color getAppTextColor() {
		return Unset.isSet(this.propertyTextColor) ? this.propertyTextColor : null;
	}

	/**
	 * The color of the text: the one set on the label, else the theme's
	 * (the {@code text-color} of the label's style or of the widgets around it).
	 * @return the color
	 */
	public Color getTextColor() {
		return getInheritedTextColor();
	}

	/**
	 * Set the colour of the text (markup colours still win), overriding the theme one.
	 * @param textColor the colour, null to follow the theme
	 */
	public void setTextColor(final Color textColor) {
		final Color next = textColor == null ? Unset.COLOR : textColor;
		if (this.propertyTextColor == next) {
			return;
		}
		this.propertyTextColor = next;
		requestRedraw();
	}

	/**
	 * Fluent method to set the colour of the text.
	 * @param textColor the colour, null to follow the theme
	 * @return this label for chaining
	 */
	public Label textColor(final Color textColor) {
		setTextColor(textColor);
		return this;
	}

	/**
	 * Set the size of the font, in the unit of the {@code font-size} of the theme (rounded to a whole size).
	 * @param fontSize the size, 0 for the one of the theme (then the system's)
	 * @throws IllegalArgumentException for a negative size or one that is not a number
	 */
	public void setFontSize(final float fontSize) {
		if (!(fontSize >= 0.0f) || Float.isInfinite(fontSize)) {
			throw new IllegalArgumentException("Label.setFontSize(" + fontSize
					+ "): give a size above 0, or 0 for the one of the theme");
		}
		if (this.propertyFontSize == fontSize) {
			return;
		}
		this.propertyFontSize = fontSize;
		requestRedraw();
		requestLayout();
	}

	/**
	 * Show a plain text, as it is: a '&lt;' is a '&lt;', not the start of a tag (use {@link #setMarkup(String)} for
	 * bold, colors...).
	 * @param text the text ("" for none)
	 * @throws IllegalArgumentException for a null text
	 */
	public void setText(final String text) {
		applyText("setText", text, false);
	}

	/**
	 * Show a text written in markup: {@code <b>}, {@code <i>}, {@code <u>}, {@code <font color='...'>},
	 * {@code <br/>}, {@code <center>}... A '&lt;' of the text itself is written {@code &lt;}.
	 * @param markup the markup ("" for none)
	 * @throws IllegalArgumentException for a null markup
	 */
	public void setMarkup(final String markup) {
		applyText("setMarkup", markup, true);
	}

	private void applyText(final String call, final String text, final boolean markup) {
		if (text == null) {
			throw new IllegalArgumentException("Label." + call + "(null): give a text (\"\" for none)");
		}
		if (this.propertyValue.equals(text) && this.propertyMarkup == markup) {
			return;
		}
		this.propertyValue = text;
		this.propertyMarkup = markup;
		// the revision before the text: a language changed in between leaves an older revision, translated again later
		this.translatedRevision = this.propertyAutoTranslate && text.contains("_T{") ? ETranslate.getRevision() : -1;
		this.value = this.propertyAutoTranslate ? ETranslate.get(text) : text;
		if (this.hiddenWhenEmpty) {
			super.setVisible(!this.hiddenByApplication && !text.isEmpty());
		}
		requestRedraw();
		requestLayout();
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new Label with text.
	 * @param text the text to display
	 * @return a new Label
	 */
	public static Label create(final String text) {
		return new Label(text);
	}

	/**
	 * Create a page title: large and bold (the {@code Label.title} style of the theme).
	 * @param text the text to display
	 * @return a new Label
	 */
	public static Label title(final String text) {
		return styled(text, TITLE_STYLE);
	}

	/**
	 * Create a section heading: a little larger than the text, bold (the {@code Label.heading} style).
	 * @param text the text to display
	 * @return a new Label
	 */
	public static Label heading(final String text) {
		return styled(text, HEADING_STYLE);
	}

	/**
	 * Create a quiet text, in the muted color (the {@code Label.muted} style).
	 * @param text the text to display
	 * @return a new Label
	 */
	public static Label muted(final String text) {
		return styled(text, MUTED_STYLE);
	}

	/**
	 * Create an error message, in the danger color of the theme (the {@code Label.error} style): what a form says
	 * under a field the user must correct ({@code TextField.invalid(true)} marks the field).
	 * @param text the text to display (empty while there is no error: the label is then hidden, and takes no room
	 *        nor gap in a column, a row or a form; it shows again with its text)
	 * @return a new Label
	 */
	public static Label error(final String text) {
		final Label label = styled(text, ERROR_STYLE);
		label.hiddenWhenEmpty = true;
		label.setVisible(true);
		return label;
	}

	private static Label styled(final String text, final String styleName) {
		final Label label = new Label(text);
		label.setStyleName(styleName);
		return label;
	}

	/**
	 * Fluent method to show a plain text (see {@link #setText(String)}).
	 * @param text the text to display
	 * @return this label for chaining
	 */
	public Label text(final String text) {
		setText(text);
		return this;
	}

	/**
	 * Fluent method to show a text written in markup (see {@link #setMarkup(String)}).
	 * @param markup the markup to display
	 * @return this label for chaining
	 */
	public Label markup(final String markup) {
		setMarkup(markup);
		return this;
	}

	/**
	 * Fluent method to set the size of the font (see {@link #setFontSize(float)}).
	 * @param size the size, 0 for the one of the theme
	 * @return this label for chaining
	 */
	public Label fontSize(final float size) {
		setFontSize(size);
		return this;
	}

	/**
	 * Fluent method to enable/disable auto-translation.
	 * @param autoTranslate true to enable auto-translation
	 * @return this label for chaining
	 */
	public Label autoTranslate(final boolean autoTranslate) {
		setAutoTranslate(autoTranslate);
		return this;
	}

	/**
	 * Add a listener of {@link #CLICK}, called for each click. It lives as long as the widget, with nothing
	 * to keep; {@code subscribe(CLICK, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Label onClick(final Runnable listener) {
		subscribe(CLICK, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Label onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Label onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Label id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Label tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Label tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Label shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Label visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Label grow() {
		super.grow();
		return this;
	}

	@Override
	public Label grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Label stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Label stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Label align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Label minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Label minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Label minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Label maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Label maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Label maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Label width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Label height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Label widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Label heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Label clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Label clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Label focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Label tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Label style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Label disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Label cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
