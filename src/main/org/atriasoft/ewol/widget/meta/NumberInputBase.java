package org.atriasoft.ewol.widget.meta;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Entry;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Sizer;
import org.atriasoft.ewol.widget.model.SpinPosition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * @ingroup ewolWidgetGroup
 */
public class NumberInputBase extends Sizer {
	private static final Logger LOGGER = LoggerFactory.getLogger(NumberInputBase.class);
	/** The size of the minus and plus glyphs of the step buttons, in pixels. */
	private static final float STEP_ICON_SIZE = 14.0f;
	/** The step buttons take the height of the row, not the width. */
	private static final Vector2b STEP_EXPAND = new Vector2b(false, true);

	private SpinPosition propertySpinMode = SpinPosition.RIGHT_RIGHT;

	protected Entry widgetEntry = null;
	protected Button widgetButtonDown = null;
	protected Button widgetButtonUp = null;

	/**
	 * Constructor
	 */
	protected NumberInputBase() {
		setPropertyGravity(Gravity.CENTER);
		updateGui();
	}

	@JsonProperty("spin-mode")
	@JacksonXmlProperty(isAttribute = true, localName = "spin-mode")
	public SpinPosition getPropertySpinMode() {
		return this.propertySpinMode;
	}

	public void setPropertySpinMode(final SpinPosition propertySpinMode) {
		if (this.propertySpinMode == propertySpinMode) {
			return;
		}
		this.propertySpinMode = propertySpinMode;
		updateGui();
	}

	/**
	 * The icon of a step button: a glyph drawn in the text color of the button, sharper and
	 * better centered than a "-" or "+" of the font.
	 * @param name the icon of the theme ("minus" or "plus")
	 * @return the icon
	 */
	private static Icon stepIcon(final String name) {
		final Icon icon = Icon.create(name);
		icon.setPropertyIconSize(new Dimension2f(new Vector2f(STEP_ICON_SIZE, STEP_ICON_SIZE), Distance.PIXEL));
		// it takes the whole button (centered in it): the frame of the button then fills the height of the
		// entry next to it, not the height of the glyph
		icon.setPropertyExpand(Vector2b.TRUE);
		icon.setPropertyFill(Vector2b.TRUE);
		return icon;
	}

	protected void updateGui() {
		subWidgetRemoveAll();
		markToRedraw();
		requestUpdateSize();
		if (this.widgetEntry == null) {
			this.widgetEntry = new Entry();
			this.widgetEntry.setPropertyExpand(Vector2b.TRUE_FALSE);
			this.widgetEntry.setPropertyFill(Vector2b.TRUE);
			this.widgetEntry.setPropertyStyle("NumberInput.entry");
		}
		if (this.widgetButtonDown == null) {
			this.widgetButtonDown = new Button();
			this.widgetButtonDown.setPropertyStyle("NumberInput.down");
			this.widgetButtonDown.setPropertyExpand(Vector2b.FALSE);
			this.widgetButtonDown.setPropertyFill(Vector2b.TRUE);
			// as high as the entry (without making the whole input expand)
			this.widgetButtonDown.setPropertyExpandIfFree(STEP_EXPAND);
			this.widgetButtonDown.setSubWidget(stepIcon("minus"));
		}
		if (this.widgetButtonUp == null) {
			this.widgetButtonUp = new Button();
			this.widgetButtonUp.setPropertyStyle("NumberInput.up");
			this.widgetButtonUp.setPropertyExpand(Vector2b.FALSE);
			this.widgetButtonUp.setPropertyFill(Vector2b.TRUE);
			this.widgetButtonUp.setPropertyExpandIfFree(STEP_EXPAND);
			this.widgetButtonUp.setSubWidget(stepIcon("plus"));
		}
		switch (this.propertySpinMode) {
			case NONE_NONE:
				subWidgetAdd(this.widgetEntry);
				break;
			case NONE_RIGHT:
				subWidgetAdd(this.widgetEntry);
				subWidgetAdd(this.widgetButtonUp);
				break;
			case LEFT_NONE:
				subWidgetAdd(this.widgetButtonDown);
				subWidgetAdd(this.widgetEntry);
				break;
			case LEFT_RIGHT:
				subWidgetAdd(this.widgetButtonDown);
				subWidgetAdd(this.widgetEntry);
				subWidgetAdd(this.widgetButtonUp);
				break;
			case LEFT_LEFT:
				subWidgetAdd(this.widgetButtonDown);
				subWidgetAdd(this.widgetButtonUp);
				subWidgetAdd(this.widgetEntry);
				break;
			case RIGHT_RIGHT:
				subWidgetAdd(this.widgetEntry);
				subWidgetAdd(this.widgetButtonDown);
				subWidgetAdd(this.widgetButtonUp);
				break;
			default:
				break;
		}
	}

}
