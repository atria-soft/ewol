package org.atriasoft.ewol.widget;

import java.time.LocalDate;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.key.KeyStatus;

/**
 * One cell of a {@link Calendar} (INTERNAL): a day, a weekday name, a week number, a month or a year. Its look is the
 * style the calendar gives it ({@code Calendar.day}, {@code Calendar.day.selected}...: the kind of day is a style, not a
 * state, so that the pointer over a chosen day keeps its fill). It takes no focus: the calendar does, and tells it
 * whether it is the cell the keys act on.
 */
final class CalendarCell extends AbstractBox {
	private static final float DEFAULT_SIZE = 36.0f;

	private final Calendar owner;
	private final Label label = new Label("");
	/** The day this cell shows, null for another kind of cell. */
	private LocalDate date = null;
	/** The index of a month or a year cell in its page, -1 for another kind of cell. */
	private int index = -1;
	/** Whether the pointer acts on the cell. */
	private boolean interactive = false;
	/** Whether the keys of the calendar act on this cell (it shows the ring while the calendar has the focus). */
	private boolean current = false;

	CalendarCell(final Calendar owner) {
		this.owner = owner;
		this.label.setAlign(Alignment.CENTER);
		setPart(this.label);
		setFocusable(false);
		setTabStop(false);
		setStyleName("Calendar.day");
	}

	/**
	 * What the cell shows.
	 * @param text the text
	 * @param style the name of the style of the cell
	 * @param day the day of a day cell, null for another kind
	 * @param choice the index of a month or a year cell, -1 for another kind
	 * @param actionable whether a click acts on the cell
	 * @param current whether the keys act on this cell
	 */
	void show(final String text, final String style, final LocalDate day, final int choice, final boolean actionable,
			final boolean current) {
		if (!this.label.getText().equals(text)) {
			this.label.setText(text);
		}
		if (!style.equals(getStyleName())) {
			setStyleName(style);
		}
		this.date = day;
		this.index = choice;
		this.interactive = actionable;
		this.current = current;
		requestRedrawTree();
	}

	LocalDate getDate() {
		return this.date;
	}

	int getIndex() {
		return this.index;
	}

	boolean isCurrent() {
		return this.current;
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.current && this.owner.isFocusRingShown() && !disabled) {
			state |= StyleState.FOCUSED;
		}
		return state;
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (!this.interactive || event.inputId() != 1 || event.status() != KeyStatus.pressSingle) {
			return false;
		}
		this.owner.cellPressed(this);
		return true;
	}

	/** An interactive cell takes the input of its label. */
	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (!this.interactive || !isVisible()) {
			return null;
		}
		final Vector2f origin = getOrigin();
		final Vector2f size = getSize();
		final boolean inside = pos.x() >= origin.x() && pos.x() <= origin.x() + size.x() && pos.y() >= origin.y()
				&& pos.y() <= origin.y() + size.y();
		return inside ? this : null;
	}

	@Override
	protected void onHoverChange(final boolean hovered) {
		super.onHoverChange(hovered);
		this.owner.cellHover(this, hovered);
	}

	@Override
	protected void measure() {
		setLeastInside(getStyle().number("cell-width", StyleState.NORMAL, DEFAULT_SIZE),
				getStyle().number("cell-height", StyleState.NORMAL, DEFAULT_SIZE));
		super.measure();
	}
}
