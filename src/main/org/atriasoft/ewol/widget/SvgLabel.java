/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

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
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SvgLabel extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(SvgLabel.class);
	private int colorDefaultBgText = -1;
	private int colorDefaultFgText = -1;
	private ResourceColorFile colorProperty;
	private boolean propertyAutoTranslate = true;

	private float propertyFontSize = 0.0f;
	private String propertyValue = "";
	/** The user clicked the label. */
	public static final WidgetEvent<Void> CLICK = WidgetEvent.of(SvgLabel.class, "CLICK");
	private CompositingText text = new CompositingText();
	private String value = "";
	/** The revision of the translations {@link #value} was translated with, -1 for none. */
	private int translatedRevision = -1;

	public SvgLabel() {
		this.colorProperty = own(ResourceColorFile.create(new Uri("THEME", "/color/Label.json", "ewol")));
		if (this.colorProperty != null) {
			this.colorDefaultFgText = this.colorProperty.request("foreground");
			this.colorDefaultBgText = this.colorProperty.request("background");
		}
		setMaxClickCount(1);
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
		setMaxClickCount(1);
		setFocusable(false);
		setText(newLabel);
	}

	@Override
	protected void measure() {
		// a new language: the _T{key} markers are translated again (as a Label does)
		if (this.propertyAutoTranslate && this.propertyValue.contains("_T{")
				&& this.translatedRevision != ETranslate.getRevision()) {
			this.value = ETranslate.get(this.propertyValue);
			this.translatedRevision = ETranslate.getRevision();
			requestRedraw();
		}
		// the font it is drawn with: its size decides of the one of the label from the first measure on
		this.text.setFontSize(Math.round(this.propertyFontSize));
		final Vector2f tmpMax = getAskedMaxSize();
		final Vector2f tmpMin = getAskedMinSize();
		LOGGER.debug("[{}] {{}} tmpMax: {}", getUid(), getClass().getCanonicalName(), tmpMax);
		if (tmpMax.x() <= 999999) {
			this.text.setTextAlignment(0, tmpMax.x() - 4, AlignMode.LEFT);
			LOGGER.debug("[{}] {{}}     force Alignment", getUid(), getClass().getCanonicalName());
		}
		final Vector2f minSize = this.text.calculateSizeDecorated(this.value);
		LOGGER.debug("[{}] {{}} minSize: {}", getUid(), getClass().getCanonicalName(), minSize);

		this.minSize = new Vector2f(FMath.avg(tmpMin.x(), 4 + minSize.x(), tmpMax.x()),
				FMath.avg(tmpMin.y(), 4 + minSize.y(), tmpMax.y()));
		LOGGER.trace("[{}] {{}} Result min size: {} < {} < {}", getUid(), getClass().getCanonicalName(), tmpMin,
				this.minSize, tmpMax);
	}

	/**
	 * @return the font size set on the label, 0 for the default one
	 */
	public float getFontSize() {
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
		if (this.colorProperty != null) {
			this.text.setDefaultColorFg(this.colorProperty.get(this.colorDefaultFgText));
			this.text.setDefaultColorBg(this.colorProperty.get(this.colorDefaultBgText));
		}
		this.text.setPos(tmpTextOrigin);
		LOGGER.trace("[{}] {{}} display at pos: {}", getUid(), this.value, tmpTextOrigin);
		this.text.setTextAlignment(tmpTextOrigin.x(), tmpTextOrigin.x() + localSize.x(), AlignMode.LEFT);
		this.text.setClipping(drawClippingPos, drawClippingSize);
		this.text.printDecorated(this.value);

		this.text.flush();
	}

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
		requestRedraw();
		requestLayout();
	}

	/**
	 * Set the size of the font, rounded to a whole size when the text is drawn (as {@link Label#setFontSize(float)}).
	 * @param propertyFontSize the size, 0 for the default one
	 * @throws IllegalArgumentException for a negative size or one that is not a number
	 */
	public void setFontSize(final float propertyFontSize) {
		if (!(propertyFontSize >= 0.0f) || Float.isInfinite(propertyFontSize)) {
			throw new IllegalArgumentException("SvgLabel.setFontSize(" + propertyFontSize
					+ "): give a size above 0, or 0 for the default one");
		}
		if (this.propertyFontSize == propertyFontSize) {
			return;
		}
		this.propertyFontSize = propertyFontSize;
		this.layoutState.fontChanged();
		requestRedraw();
		requestLayout();
	}

	public void setText(final String propertyValue) {
		if (this.propertyValue.equals(propertyValue)) {
			return;
		}
		if (this.propertyAutoTranslate) {
			this.value = ETranslate.get(propertyValue);
		} else {
			this.value = propertyValue;
		}
		requestRedraw();
		requestLayout();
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
	 * @param size the font size, 0 for the default one
	 * @return this label for chaining
	 */
	public SvgLabel fontSize(final float size) {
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
	public SvgLabel id(final String id) {
		super.id(id);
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

	@Override
	public SvgLabel cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
