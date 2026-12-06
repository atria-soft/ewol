package org.atriasoft.ewol.widget;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.key.KeyStatus;

/**
 * One segment of a {@link DateInput} (INTERNAL): the day, the month or the year. Its look is the style the input gives
 * it ({@code DateInput.segment}, {@code .empty} for a placeholder, {@code .active} for the segment the keys act on).
 * It takes no focus: the input does.
 */
final class DateSegment extends AbstractBox {
	private static final float DEFAULT_WIDTH = 26.0f;
	/** The year has four digits, the others two. */
	private static final float YEAR_FACTOR = 1.7f;

	private final DateInput owner;
	private final int position;
	private final Label label = new Label("");
	private boolean wide = false;

	DateSegment(final DateInput owner, final int position) {
		this.owner = owner;
		this.position = position;
		this.label.setAlign(Alignment.CENTER);
		setPart(this.label);
		setFocusable(false);
		setTabStop(false);
		setStyleName("DateInput.segment");
	}

	/**
	 * What the segment shows.
	 * @param text the text
	 * @param style the name of the style of the segment
	 * @param year whether the segment is the year (it is wider)
	 */
	void show(final String text, final String style, final boolean year) {
		if (!this.label.getText().equals(text)) {
			this.label.setText(text);
		}
		if (!style.equals(getStyleName())) {
			setStyleName(style);
		}
		this.wide = year;
		requestRedrawTree();
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (event.inputId() != 1 || event.status() != KeyStatus.pressSingle) {
			return false;
		}
		this.owner.segmentPressed(this.position);
		return true;
	}

	/** A segment takes the clicks of its label. */
	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (!isVisible()) {
			return null;
		}
		final Vector2f origin = getOrigin();
		final Vector2f size = getSize();
		final boolean inside = pos.x() >= origin.x() && pos.x() <= origin.x() + size.x() && pos.y() >= origin.y()
				&& pos.y() <= origin.y() + size.y();
		return inside ? this : null;
	}

	@Override
	protected void measure() {
		final float width = getStyle().number("min-width", StyleState.NORMAL, DEFAULT_WIDTH);
		setLeastInside(this.wide ? width * YEAR_FACTOR : width, 0);
		super.measure();
	}
}
