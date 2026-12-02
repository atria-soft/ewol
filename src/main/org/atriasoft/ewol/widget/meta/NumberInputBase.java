package org.atriasoft.ewol.widget.meta;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.DimensionBorderRadius;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Entry;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Sizer;
import org.atriasoft.ewol.widget.Widget;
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

	/** The focus ring of the whole input: the entry's own one would be cut where its steps join it. */
	private final CompositingGC focusRing = new CompositingGC();
	/** Whether the ring was drawn for a focused entry (the entry marks itself, not the input). */
	private boolean drawnFocused = false;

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

	/**
	 * @return whether the entry of the input has the focus (the whole input then shows its ring)
	 */
	public boolean isEntryFocused() {
		return this.widgetEntry != null && this.widgetEntry.isFocused();
	}

	/**
	 * The frame of the whole input, in the input: from the frame of its first part to the one of
	 * its last (their margins, the room of the ring, around it).
	 * @return the start and the stop of the frame, null without a part
	 */
	public Vector2f[] getFrameBounds() {
		Vector2f start = null;
		Vector2f stop = null;
		for (final Widget part : this.subWidget) {
			if (!(part instanceof final Box box)) {
				continue;
			}
			final Insets margin = box.getPropertyMargin().getPixel();
			final Vector2f partStart = box.getOrigin().less(this.origin).add(margin.left(), margin.bottom());
			final Vector2f partStop = box.getOrigin().less(this.origin).add(box.getSize()).less(margin.right(),
					margin.top());
			start = start == null ? partStart : Vector2f.min(start, partStart);
			stop = stop == null ? partStop : Vector2f.max(stop, partStop);
		}
		return start == null ? null : new Vector2f[] { start, stop };
	}

	@Override
	public void onRegenerateDisplay() {
		super.onRegenerateDisplay();
		final boolean focused = isEntryFocused();
		if (!needRedraw() && focused == this.drawnFocused) {
			return;
		}
		this.drawnFocused = focused;
		this.focusRing.clear();
		if (focused) {
			drawFocusRing();
		}
		this.focusRing.flush();
	}

	/**
	 * The ring of the style of the input in the focused state ({@code outline-width},
	 * {@code outline-color}, {@code outline-offset} out of the frame, {@code border-radius} of the
	 * frame), around the entry and its steps together.
	 */
	private void drawFocusRing() {
		final Style style = getStyle();
		final int state = StyleState.FOCUSED;
		final float width = style.number("outline-width", state, 0.0f);
		final Color color = style.color("outline-color", state);
		final Vector2f[] bounds = getFrameBounds();
		if (width <= 0.0f || color == null || color.a() <= 0.0f || bounds == null) {
			return;
		}
		final float offset = style.number("outline-offset", state, 0.0f);
		final DimensionBorderRadius radius = style.radius("border-radius", state, null);
		final BorderRadius frameRadius = radius == null ? new BorderRadius(0.0f) : radius.getPixel();
		this.focusRing.setPaintFillColor(Color.NONE);
		this.focusRing.setPaintStrokeColor(color);
		this.focusRing.addRectangle(bounds[0].less(offset, offset), bounds[1].add(offset, offset), new Insets(width),
				Box.ringRadius(frameRadius, offset));
	}

	@Override
	protected void onDraw() {
		this.focusRing.draw(true);
	}

}
