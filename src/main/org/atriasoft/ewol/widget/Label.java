/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlText;
import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.Padding;
import org.atriasoft.ewol.compositing.AlignMode;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.TextBase;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Unset;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Label extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(Label.class);
	/** The style of a quiet text (the muted text color). */
	public static final String MUTED_STYLE = "Label.muted";
	/** The style of a page title (large and bold). */
	public static final String TITLE_STYLE = "Label.title";
	/** The style of a section heading (a little larger than the text, bold). */
	public static final String HEADING_STYLE = "Label.heading";
	public SignalEmpty signalPressed = new SignalEmpty();
	private String propertyValue = "";
	private int propertyFontSize = 0;
	private final CompositingText textCompose = new CompositingText();
	private String value = "";
	// Last measure of the decorated text: it only depends on the text, the width limit and the font (with its glyphs).
	private String measuredValue = null;
	private float measuredAlignmentStop = 0.0f;
	private long measuredFontRevision = -1;
	private Vector2f measuredSize = Vector2f.ZERO;

	/** The text color set on the label, Unset to take the one of the widgets around it (theme). */
	protected Color propertyTextColor = Unset.COLOR;
	protected boolean propertyAutoTranslate = true;
	
	public Label() {
		this("---");
	}
	
	public Label(final String label) {
		setMouseLimit(1);
		setFocusable(false);
		setText(label);
	}
	
	@Override
	public void calculateMinMaxSize() {
		LOGGER.trace("calculateMinMaxSize !!! data = '{}'", this.value);
		final Vector2f tmpMax = this.propertyMaxSize.getPixel();
		final Vector2f tmpMin = this.propertyMinSize.getPixel();
		//EWOL_DEBUG("[" + getId() + "] {" + getObjectType() + "} tmpMax : " + tmpMax);
		final float alignmentStop;
		if (tmpMax.x() <= 999999) {
			alignmentStop = tmpMax.x() - 4;
			//EWOL_DEBUG("[" + getId() + "] {" + getObjectType() + "}     force Alignment ");
		} else {
			alignmentStop = 0;
		}
		this.textCompose.setTextAlignment(0, alignmentStop, AlignMode.LEFT);
		// The font of the style first: the measure below is the one of the font the text is drawn with.
		applyFont();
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
		this.textCompose.flush();
		minSize = minSize.add(2, 2);
		//EWOL_DEBUG("[" + getId() + "] {" + getObjectType() + "} minSize : " + minSize);
		
		this.minSize = new Vector2f(FMath.avg(tmpMin.x(), 4 + minSize.x(), tmpMax.x()), //
				FMath.avg(tmpMin.y(), 4 + minSize.y(), tmpMax.y()));
		LOGGER.trace("[{}] Result min size : {}", getId(), this.minSize);
	}
	
	/**
	 * The font size set on the label, 0 when none is set (then the style's {@code font-size} applies).
	 * @return the size, 0 for the one of the theme or the system
	 */
	public int getFontSize() {
		return this.propertyFontSize;
	}

	/**
	 * The font size the text is drawn with: the one set on the label, else the style's {@code font-size},
	 * else 0 (the system default). It goes through {@link CompositingText#setFont}, which changes the metrics
	 * revision the cached measure depends on.
	 */
	private int getEffectiveFontSize() {
		if (this.propertyFontSize != 0) {
			return this.propertyFontSize;
		}
		final float size = getStyle().number("font-size", StyleState.NORMAL, 0.0f);
		return size > 0.0f ? Math.round(size) : 0;
	}

	/** Gives the font of the label (set, or style's) to the text composition. */
	private void applyFont() {
		this.textCompose.setFontSize(getEffectiveFontSize());
	}

	/** The text as drawn: the value, in bold if the style's {@code font-bold} says so. */
	private String getMarkup() {
		if (getStyle().bool("font-bold", StyleState.NORMAL, false)) {
			return "<b>" + this.value + "</b>";
		}
		return this.value;
	}
	
	public String getText() {
		return this.propertyValue;
	}
	
	public boolean isAutoTranslate() {
		return this.propertyAutoTranslate;
	}
	
	@Override
	protected void onDraw() {
		this.textCompose.draw();
	}
	
	@Override
	public boolean onEventInput(final EventInput event) {
		//LOGGER.debug("Event on Label ...");
		if (event.inputId() == 1) {
			if (KeyStatus.pressSingle == event.status()) {
				// nothing to do ...
				this.signalPressed.emit();
				return true;
			}
		}
		return false;
	}
	
	@Override
	public void onRegenerateDisplay() {
		if (!needRedraw()) {
			return;
		}
		this.textCompose.clear();
		applyFont();
		//final int paddingSize = 2;
		final Padding padding = new Padding(2, 2, 2, 2);
		
		final Vector2f tmpMax = this.propertyMaxSize.getPixel();
		// to know the size of one line :
		final Vector2f minSize = this.textCompose.calculateSize('A');
		
		//minSize.setX(etk::max(minSize.x(), this.minSize.x()));
		//minSize.setY(etk::max(minSize.y(), this.minSize.y()));
		if (tmpMax.x() <= 999999) {
			this.textCompose.setTextAlignment(0, tmpMax.x() - padding.x(), AlignMode.LEFT);
		}
		
		//Vector2f localSize = this.minSize.clipInteger();
		Vector2f tmpSizeShaper = this.minSize;
		
		// no change for the text origin :
		Vector2f tmpTextOrigin = new Vector2f((this.size.x() - minSize.x()) * 0.5f,
				(this.size.y() - minSize.y()) * 0.5f);
		Vector2f delta = this.propertyGravity.gravityGenerateDelta(this.size.less(this.minSize));
		
		if (this.propertyFill.x()) {
			tmpSizeShaper = tmpSizeShaper.withX(this.size.x());
			delta = delta.withX(0.0f);
			tmpTextOrigin = tmpTextOrigin.withX(0);
		}
		if (this.propertyFill.y()) {
			tmpSizeShaper = tmpSizeShaper.withY(this.size.y());
			delta = delta.withY(0.0f);
			//tmpTextOrigin = tmpTextOrigin.withY(this.size.y() - 2 * paddingSize - currentTextSize.y());
		}
		final Vector2f tmpOriginShaper = delta;
		final Vector2f tmpSizeText = tmpSizeShaper.less(padding.x(), padding.y());
		
		tmpTextOrigin = tmpOriginShaper;//tmpTextOrigin.add(paddingSize, paddingSize, 0);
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
		LOGGER.trace("[{}] '{}' display at pos={}, size={}", getId(), this.value, tmpTextOrigin, this.size);
		this.textCompose.setTextAlignment(tmpTextOrigin.x(), tmpTextOrigin.x() + tmpSizeText.x(), AlignMode.LEFT);
		this.textCompose.setClipping(drawClippingPos, drawClippingSize);
		this.textCompose.printDecorated(getMarkup());
		this.textCompose.flush();
	}
	
	@JsonProperty("auto-translate")
	@JacksonXmlProperty(isAttribute = true, localName = "auto-translate")
	public void setAutoTranslate(final boolean propertyAutoTranslate) {
		if (this.propertyAutoTranslate == propertyAutoTranslate) {
			return;
		}
		this.propertyAutoTranslate = propertyAutoTranslate;
		if (propertyAutoTranslate) {
			this.value = ETranslate.get(this.propertyValue);
		} else {
			this.value = this.propertyValue;
		}
		markToRedraw();
		requestUpdateSize();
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
	@JsonProperty("text-color")
	@JacksonXmlProperty(isAttribute = true, localName = "text-color")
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
		markToRedraw();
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

	@JsonProperty("font-size")
	@JacksonXmlProperty(isAttribute = true, localName = "font-size")
	public void setFontSize(final int propertyFontSize) {
		if (this.propertyFontSize == propertyFontSize) {
			return;
		}
		this.propertyFontSize = propertyFontSize;
		markToRedraw();
		requestUpdateSize();
	}
	
	@JsonProperty("value")
	@JacksonXmlText
	public void setText(final String propertyValue) {
		if (this.propertyValue.equals(propertyValue)) {
			return;
		}
		if (this.propertyAutoTranslate) {
			this.value = ETranslate.get(propertyValue);
		} else {
			this.value = propertyValue;
		}
		markToRedraw();
		requestUpdateSize();
		this.propertyValue = propertyValue;
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Escape a plain text to give it to a label, which parses its text as markup:
	 * {@code Label.create(Label.escape("a < b"))} shows a literal '&lt;'.
	 * @param text the plain text
	 * @return the text with '&amp;', '&lt;' and '&gt;' as entities
	 */
	public static String escape(final String text) {
		return TextBase.escapeMarkup(text);
	}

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

	private static Label styled(final String text, final String styleName) {
		final Label label = new Label(text);
		label.setStyleName(styleName);
		return label;
	}

	/**
	 * Fluent method to set text value.
	 * @param text the text to display
	 * @return this label for chaining
	 */
	public Label text(final String text) {
		setText(text);
		return this;
	}

	/**
	 * Fluent method to set font size.
	 * @param size the font size (0 for system default)
	 * @return this label for chaining
	 */
	public Label fontSize(final int size) {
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
	 * Fluent method to connect a pressed callback.
	 * @param callback the callback to invoke when pressed
	 * @return this label for chaining
	 */
	public Label onPressed(final Runnable callback) {
		keepConnection(this.signalPressed.connect(callback));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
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
	public Label expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public Label expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public Label expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public Label fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public Label fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public Label fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public Label expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public Label expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public Label expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public Label gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public Label visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Label minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public Label minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public Label minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public Label minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public Label maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public Label maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public Label maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public Label maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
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
	// END fluent overrides
}
