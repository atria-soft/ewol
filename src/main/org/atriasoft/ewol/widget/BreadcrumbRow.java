package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;

/**
 * The line of a {@link Breadcrumb} (INTERNAL): the items with a separator before each one but the first. When they do
 * not all fit in the width, the middle ones go behind a "more" button: the first item, the button, then as many of the
 * last items as fit (the last one always shows).
 */
final class BreadcrumbRow extends MultiContainer {
	private final List<Widget> items = new ArrayList<>();
	/** The separator before the item of the same index (the first one is never shown). */
	private final List<Widget> separators = new ArrayList<>();
	private final Widget more;
	/** The separator before the "more" button: built again with the others when the theme changes. */
	private Widget moreSeparator;
	/** The items under the "more" button: from this index (included) to the other (excluded); equal for none. */
	private int hiddenFrom = 1;
	private int hiddenTo = 1;

	BreadcrumbRow(final Widget more, final Widget moreSeparator) {
		this.more = more;
		this.moreSeparator = moreSeparator;
		this.propertyStretch = true;
		this.propertyGrow = 1.0f;
		more.setVisible(false);
		moreSeparator.setVisible(false);
		setChildren(List.of(more, moreSeparator));
	}

	/**
	 * Give the items and the separators (the list of separators has the size of the list of items).
	 * @param newItems the item widgets, in order
	 * @param newSeparators the separator before each item
	 * @param newMoreSeparator the separator before the "more" button
	 */
	void setParts(final List<? extends Widget> newItems, final List<? extends Widget> newSeparators, final Widget newMoreSeparator) {
		this.moreSeparator = newMoreSeparator;
		newMoreSeparator.setVisible(false);
		this.items.clear();
		this.items.addAll(newItems);
		this.separators.clear();
		this.separators.addAll(newSeparators);
		final List<Widget> all = new ArrayList<>();
		all.addAll(this.items);
		all.addAll(this.separators);
		all.add(this.more);
		all.add(this.moreSeparator);
		setChildren(all);
		this.hiddenFrom = 1;
		this.hiddenTo = 1;
		requestLayout();
	}

	/** @return the index of the first item behind the "more" button */
	int getHiddenFrom() {
		return this.hiddenFrom;
	}

	/** @return the index after the last item behind the "more" button (equal to the first one when none is) */
	int getHiddenTo() {
		return this.hiddenTo;
	}

	private float widthOf(final Widget widget) {
		return widget.measuredMinSizeShown().x();
	}

	/** The sizes of the hidden ones count too (see {@link #measure()}). */
	@Override
	boolean measuresHidden() {
		return true;
	}

	@Override
	protected void measure() {
		float height = 0.0f;
		for (final Widget widget : this.subWidget) {
			if (widget != null) {
				LayoutPass.measureEvenHidden(widget);
				height = Math.max(height, widget.measuredMinSizeShown().y());
			}
		}
		// the least width is the collapsed line: the first item, the button, the last item
		float width = 0.0f;
		final int count = this.items.size();
		if (count > 0) {
			width = widthOf(this.items.get(0));
			if (count > 1) {
				width += widthOf(this.separators.get(count - 1)) + widthOf(this.items.get(count - 1));
			}
			if (count > 2) {
				// the collapsed line: the first item, the separator and the button, then the last item (and its separator)
				width += widthOf(this.moreSeparator) + widthOf(this.more);
			}
		}
		this.minSize = new Vector2f(width, height);
		this.maxSize = Vector2f.MAX_VALUE;
	}

	@Override
	protected void onLayout() {
		final int count = this.items.size();
		if (count == 0) {
			// nothing to show, nor to collapse: the "more" button and its separator go with the items
			this.hiddenFrom = 1;
			this.hiddenTo = 1;
			this.more.setVisible(false);
			this.moreSeparator.setVisible(false);
			return;
		}
		final float width = this.size.x();
		float full = widthOf(this.items.get(0));
		for (int iii = 1; iii < count; iii++) {
			full += widthOf(this.separators.get(iii)) + widthOf(this.items.get(iii));
		}
		int tailStart = 1;
		boolean collapsed = false;
		if (count > 2 && width > 0.0f && full > width) {
			collapsed = true;
			float budget = width - widthOf(this.items.get(0)) - widthOf(this.moreSeparator) - widthOf(this.more);
			tailStart = count;
			for (int iii = count - 1; iii >= 2; iii--) {
				final float cost = widthOf(this.separators.get(iii)) + widthOf(this.items.get(iii));
				if (iii < count - 1 && cost > budget) {
					break;
				}
				budget -= cost;
				tailStart = iii;
			}
		}
		this.hiddenFrom = 1;
		this.hiddenTo = collapsed ? tailStart : 1;
		if (this.more.isVisible() != collapsed) {
			this.more.setVisible(collapsed);
		}
		if (this.moreSeparator.isVisible() != collapsed) {
			this.moreSeparator.setVisible(collapsed);
		}
		final Vector2f start = this.origin.add(this.offset);
		final float height = this.size.y();
		float x = 0.0f;
		for (int iii = 0; iii < count; iii++) {
			final boolean shown = iii == 0 || iii >= (collapsed ? tailStart : 1);
			final Widget item = this.items.get(iii);
			final Widget separator = this.separators.get(iii);
			if (item.isVisible() != shown) {
				item.setVisible(shown);
			}
			if (separator.isVisible() != (shown && iii > 0)) {
				separator.setVisible(shown && iii > 0);
			}
			if (collapsed && iii == 1) {
				x = place(this.moreSeparator, start, x, height);
				x = place(this.more, start, x, height);
			}
			if (shown) {
				if (iii > 0) {
					x = place(separator, start, x, height);
				}
				x = place(item, start, x, height);
			}
		}
	}

	/** Place a widget at a distance from the left, centered in the height; return the distance after it. */
	private float place(final Widget widget, final Vector2f start, final float x, final float height) {
		final Vector2f least = widget.measuredMinSizeShown();
		placeChild(widget, new Vector2f(start.x() + x, start.y() + Math.max(0.0f, (height - least.y()) / 2.0f)), least);
		return x + least.x();
	}
}
