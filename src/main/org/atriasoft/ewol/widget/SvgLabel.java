/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.compositing.AlignMode;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.resource.ResourceColorFile;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SvgLabel extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(SvgLabel.class);
	protected int colorDefaultBgText = -1;
	protected int colorDefaultFgText = -1;
	protected ResourceColorFile colorProperty;
	protected boolean propertyAutoTranslate = true;

	protected int propertyFontSize = 0;
	protected String propertyValue = "";
	/** The user clicked the label. */
	public static final WidgetEvent<Void> CLICK = WidgetEvent.of(SvgLabel.class, "CLICK");
	protected CompositingText text = new CompositingText();
	protected String value = "";

	public SvgLabel() {
		this.colorProperty = own(ResourceColorFile.create(new Uri("THEME", "/color/Label.json", "ewol")));
		if (this.colorProperty != null) {
			this.colorDefaultFgText = this.colorProperty.request("foreground");
			this.colorDefaultBgText = this.colorProperty.request("background");
		}
		setMouseLimit(1);
		setFocusable(false);
	}

	/**
	 * Constructor
	 * @param newLabel The displayed decorated text.
	 */
	public SvgLabel(final String newLabel) {
		this.colorProperty = own(ResourceColorFile.create(new Uri("THEME", "/color/Label.json", "ewol")));
		if (this.colorProperty != null) {
			this.colorDefaultFgText = this.colorProperty.request("foreground");
			this.colorDefaultBgText = this.colorProperty.request("background");
		}
		setMouseLimit(1);
		setFocusable(false);
		setText(newLabel);
	}

	@Override
	public void calculateMinMaxSize() {
		final Vector2f tmpMax = getAskedMaxSize();
		final Vector2f tmpMin = getAskedMinSize();
		LOGGER.debug("[{}] {{}} tmpMax: {}", getId(), getClass().getCanonicalName(), tmpMax);
		if (tmpMax.x() <= 999999) {
			this.text.setTextAlignment(0, tmpMax.x() - 4, AlignMode.LEFT);
			LOGGER.debug("[{}] {{}}     force Alignment", getId(), getClass().getCanonicalName());
		}
		final Vector2f minSize = this.text.calculateSizeDecorated(this.value);
		LOGGER.debug("[{}] {{}} minSize: {}", getId(), getClass().getCanonicalName(), minSize);

		this.minSize = new Vector2f(FMath.avg(tmpMin.x(), 4 + minSize.x(), tmpMax.x()),
				FMath.avg(tmpMin.y(), 4 + minSize.y(), tmpMax.y()));
		LOGGER.trace("[{}] {{}} Result min size: {} < {} < {}", getId(), getClass().getCanonicalName(), tmpMin,
				this.minSize, tmpMax);
	}

	public int getFontSize() {
		return this.propertyFontSize;
	}

	public String getText() {
		return this.propertyValue;
	}

	public boolean isAutoTranslate() {
		return this.propertyAutoTranslate;
	}

	@Override
	protected void onDraw() {
		this.text.draw();
	}

	@Override
	public boolean onEventInput(final EventInput event) {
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
	public void onRegenerateDisplay() {
		if (!needRedraw()) {
			return;
		}
		this.text.clear();
		final int paddingSize = 2;

		final Vector2f tmpMax = getAskedMaxSize();
		// to know the size of one line :
		final Vector2f minSize = this.text.calculateSize('A');

		//minSize.setX(etk::max(minSize.x(), this.minSize.x()));
		//minSize.setY(etk::max(minSize.y(), this.minSize.y()));
		if (tmpMax.x() <= 999999) {
			this.text.setTextAlignment(0, tmpMax.x() - 2 * paddingSize, AlignMode.LEFT);
		}
		final Vector2f currentTextSize = this.text.calculateSizeDecorated(this.value);

		Vector2i localSize = new Vector2i((int) this.minSize.x(), (int) this.minSize.y());

		// the label covers its whole size; the text sits in it by the alignment (the label's, else its parent's)
		Vector2f tmpTextOrigin = getContentAlign().offset(this.size.less(this.minSize));
		localSize = new Vector2i((int) this.size.x(), (int) this.size.y());
		tmpTextOrigin = tmpTextOrigin.add(paddingSize, paddingSize);
		localSize = localSize.less(2 * paddingSize, 2 * paddingSize);

		tmpTextOrigin = tmpTextOrigin.withY(tmpTextOrigin.y() + (this.minSize.y() - 2 * paddingSize) - minSize.y());

		final Vector2f textPos = new Vector2f(tmpTextOrigin.x(), tmpTextOrigin.y());

		final Vector2f drawClippingPos = new Vector2f(paddingSize, paddingSize);
		final Vector2f drawClippingSize = new Vector2f((this.size.x() - paddingSize), (this.size.y() - paddingSize));

		// clean the element
		this.text.reset();
		if (this.propertyFontSize != 0) {
			this.text.setFontSize(this.propertyFontSize);
		}
		if (this.colorProperty != null) {
			this.text.setDefaultColorFg(this.colorProperty.get(this.colorDefaultFgText));
			this.text.setDefaultColorBg(this.colorProperty.get(this.colorDefaultBgText));
		}
		this.text.setPos(tmpTextOrigin);
		LOGGER.trace("[{}] {{}} display at pos: {}", getId(), this.value, tmpTextOrigin);
		this.text.setTextAlignment(tmpTextOrigin.x(), tmpTextOrigin.x() + localSize.x(), AlignMode.LEFT);
		this.text.setClipping(drawClippingPos, drawClippingSize);
		this.text.printDecorated(this.value);

		this.text.flush();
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
	@JacksonXmlProperty(isAttribute = true, localName = "value")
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
	 * Create a new SvgLabel.
	 * @return a new SvgLabel
	 */
	public static SvgLabel create() {
		return new SvgLabel();
	}

	/**
	 * Create a new SvgLabel with text.
	 * @param text the text to display
	 * @return a new SvgLabel
	 */
	public static SvgLabel create(final String text) {
		return new SvgLabel(text);
	}

	/**
	 * Fluent method to set text.
	 * @param text the text to display
	 * @return this label for chaining
	 */
	public SvgLabel text(final String text) {
		setText(text);
		return this;
	}

	/**
	 * Fluent method to set font size.
	 * @param size the font size
	 * @return this label for chaining
	 */
	public SvgLabel fontSize(final int size) {
		setFontSize(size);
		return this;
	}

	/**
	 * Add a listener of {@link #CLICK}, called for each click. It lives as long as the widget, with nothing
	 * to keep; {@code subscribe(CLICK, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public SvgLabel onClick(final Runnable listener) {
		subscribe(CLICK, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public SvgLabel onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public SvgLabel onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public SvgLabel tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public SvgLabel tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public SvgLabel shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public SvgLabel visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public SvgLabel grow() {
		super.grow();
		return this;
	}

	@Override
	public SvgLabel grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public SvgLabel stretch() {
		super.stretch();
		return this;
	}

	@Override
	public SvgLabel stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public SvgLabel align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public SvgLabel minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public SvgLabel minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public SvgLabel minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public SvgLabel maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public SvgLabel maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public SvgLabel maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public SvgLabel width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public SvgLabel height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public SvgLabel widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public SvgLabel heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public SvgLabel clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public SvgLabel clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public SvgLabel focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public SvgLabel tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public SvgLabel style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public SvgLabel disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
