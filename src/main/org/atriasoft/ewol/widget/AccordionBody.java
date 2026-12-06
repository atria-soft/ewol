package org.atriasoft.ewol.widget;

import org.atriasoft.etk.math.Vector2f;

/**
 * The body of a section of an {@link Accordion} (INTERNAL): its content at its natural height, shown through a window
 * whose height is the part of it that is open. The content keeps its full size while the body opens or closes, and the
 * clip of the body cuts its lower part: the text does not wrap again at each frame. A closed body is hidden, so that
 * the search of a test, Tab and the mouse skip it.
 */
final class AccordionBody extends CompoundWidget {
	/** How open the body is, from 0 (closed, hidden) to 1 (open). */
	private float fraction = 0.0f;
	/** The height of the content, as measured by the last layout. */
	private float natural = 0.0f;

	AccordionBody(final Widget content) {
		setPart(content);
		this.propertyStretch = true;
		setVisible(false);
	}

	/**
	 * Open the body to a fraction of its height.
	 * @param value from 0 (closed, hidden) to 1 (open)
	 */
	void setFraction(final float value) {
		final float clamped = Math.max(0.0f, Math.min(1.0f, value));
		if (clamped == this.fraction) {
			return;
		}
		this.fraction = clamped;
		final boolean shown = clamped > 0.0f;
		if (isVisible() != shown) {
			setVisible(shown);
		}
		requestLayout();
		requestRedraw();
	}

	/** @return how open the body is, from 0 to 1 */
	float getFraction() {
		return this.fraction;
	}

	/** @return true when the content is inside the body (a widget of the content, or the content itself) */
	boolean holds(final Widget widget) {
		for (Widget it = widget; it != null; it = it.getParentWidget()) {
			if (it == this) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected void measure() {
		super.measure();
		this.natural = this.minSize.y();
		final float height = this.fraction >= 1.0f ? this.natural : Math.round(this.natural * this.fraction);
		this.minSize = new Vector2f(this.minSize.x(), height);
	}

	/** The content at its natural height, its top on the top of the body: the clip cuts the bottom. */
	@Override
	protected void onLayout() {
		if (this.propertyHide) {
			return;
		}
		final Widget part = getPart();
		if (part == null) {
			return;
		}
		final Vector2f base = this.origin.add(this.offset);
		final float height = Math.max(this.natural, this.size.y());
		final boolean fill = part.fillsSlot();
		part.layoutInSlot(new Vector2f(base.x(), base.y() + this.size.y() - height), new Vector2f(this.size.x(), height), fill,
				fill, getChildAlign());
	}
}
