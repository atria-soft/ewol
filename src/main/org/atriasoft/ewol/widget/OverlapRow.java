package org.atriasoft.ewol.widget;

import org.atriasoft.etk.math.Vector2f;

/**
 * The row of an {@link AvatarGroup}: its children side by side, each one lying under the end of the previous one by
 * the overlap. A container draws its children in reverse and hits the first one first
 * ({@link MultiContainer#getWidgetAtPos}), so the first child is on top: what is seen is what the pointer finds. A
 * {@link LinearLayout} cannot do it: its gap is never negative.
 */
final class OverlapRow extends MultiContainer {
	private float overlap = 0.0f;

	OverlapRow() {
		super();
	}

	@Override
	protected boolean childrenStack() {
		return true;
	}

	/** @param overlap how much a child lies over the previous one, in pixels of the screen */
	void setOverlap(final float overlap) {
		if (this.overlap != overlap) {
			this.overlap = overlap;
			requestLayout();
		}
	}

	@Override
	protected void measure() {
		float width = 0.0f;
		float height = 0.0f;
		int shown = 0;
		for (final Widget child : getChildren()) {
			LayoutPass.measure(child);
			if (!child.isVisible()) {
				continue;
			}
			final Vector2f least = child.getMeasuredMinSize();
			width += least.x();
			height = Math.max(height, least.y());
			shown++;
		}
		if (shown > 1) {
			width -= this.overlap * (shown - 1);
		}
		this.minSize = new Vector2f(Math.max(0.0f, width), height);
		this.maxSize = this.minSize;
	}

	@Override
	protected void onLayout() {
		float along = 0.0f;
		for (final Widget child : getChildren()) {
			if (!child.isVisible()) {
				continue;
			}
			final Vector2f least = child.getMeasuredMinSize();
			final float shift = (this.size.y() - least.y()) / 2.0f;
			placeChild(child, this.origin.add(this.offset).add(along, Math.max(0.0f, shift)), least);
			along += least.x() - this.overlap;
		}
	}
}
