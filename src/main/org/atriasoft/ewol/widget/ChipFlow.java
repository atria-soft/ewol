package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.atriasoft.etk.math.Vector2f;

/**
 * The content of a {@link MultiSelect}: its chips side by side, going to the next line when the next one does not fit,
 * then the "+N" chip and the search text. With a maximum of lines, the chips that would make another line are
 * hidden and counted by the "+N" chip.
 *
 * <p>The height depends on the width (the number of lines), which a measure made from the bottom up does not know:
 * the measure takes the width of the last layout, and a layout that finds another number of lines than the measure
 * asks for a new layout (as {@code Form} does for the texts it wraps). It converges at the second pass.</p>
 */
final class ChipFlow extends MultiContainer {
	private static final float MIN_SEARCH_WIDTH = 48.0f;

	/** Where the items go for a number of chips shown. */
	private static final class Plan {
		int shown;
		boolean hasMore;
		boolean hasSearch;
		/** Per item (the chips shown, the "+N" chip, the search): the left, the distance from the top, the size. */
		final List<float[]> boxes = new ArrayList<>();
		int lines = 1;
		float height = 0.0f;
	}

	private final List<Chip> chips = new ArrayList<>();
	private final Chip more;
	private final Widget search;
	private int maxLines = 2;
	private float gapX = 4.0f;
	private float gapY = 4.0f;
	private float lastWidth = 0.0f;
	private int measuredLines = 1;
	/** The size of the "+N" chip per text: planning a number of chips never changes its text (that asks for a layout). */
	private final Map<String, Vector2f> moreSizes = new HashMap<>();
	private float moreScale = 0.0f;

	ChipFlow(final Chip more, final Widget search) {
		super();
		this.more = more;
		this.search = search;
		this.more.setVisible(false);
		setChildren(List.of(this.more, this.search));
	}

	/** @param chips the chips of the chosen values, in order */
	void setChips(final List<Chip> chips) {
		this.chips.clear();
		this.chips.addAll(chips);
		final List<Widget> all = new ArrayList<>(chips);
		all.add(this.more);
		all.add(this.search);
		setChildren(all);
		requestLayout();
	}

	/** @return the number of chips shown by the last layout (the others are in the "+N" chip) */
	int getShownCount() {
		int count = 0;
		for (final Chip chip : this.chips) {
			if (chip.isVisible()) {
				count++;
			}
		}
		return count;
	}

	/** @return whether the "+N" chip shows */
	boolean isMoreShown() {
		return this.more.isVisible();
	}

	/** @return the number of lines of the last layout */
	int getLines() {
		return this.measuredLines;
	}

	/** @return the maximum number of lines of chips, 0 for no limit */
	int getMaxLines() {
		return this.maxLines;
	}

	/** @param maxLines the lines the chips make before the "+N" chip takes the rest, 0 for no limit */
	void setMaxLines(final int maxLines) {
		if (this.maxLines != maxLines) {
			this.maxLines = maxLines;
			requestLayout();
		}
	}

	/**
	 * @param gapX the room between two items of a line, in pixels of the screen
	 * @param gapY the room between two lines, in pixels of the screen
	 */
	void setGaps(final float gapX, final float gapY) {
		if (this.gapX != gapX || this.gapY != gapY) {
			this.gapX = gapX;
			this.gapY = gapY;
			requestLayout();
		}
	}

	// ========================================================================
	// Layout
	// ========================================================================

	private void setMoreText(final int hidden) {
		final String text = "+" + hidden;
		if (!text.equals(this.more.getText())) {
			this.more.setText(text);
		}
		LayoutPass.measureEvenHidden(this.more);
	}

	/**
	 * The size of the "+N" chip for a number of hidden chips. A text it has not shown yet is measured once (the text
	 * of a label asks for a layout when it changes: trying each number at each layout would never settle).
	 */
	private Vector2f moreSize(final int hidden) {
		final float scale = px(1.0f);
		if (scale != this.moreScale) {
			this.moreScale = scale;
			this.moreSizes.clear();
		}
		final String text = "+" + hidden;
		Vector2f size = this.moreSizes.get(text);
		if (size == null) {
			setMoreText(hidden);
			size = this.more.measuredMinSizeShown();
			this.moreSizes.put(text, size);
		}
		return size;
	}

	/** The items for a number of chips shown, in a width (0: no limit). */
	private Plan plan(final int shown, final float width) {
		final Plan plan = new Plan();
		plan.shown = shown;
		plan.hasMore = shown < this.chips.size();
		plan.hasSearch = this.search.isVisible();
		final Vector2f moreSize = plan.hasMore ? moreSize(this.chips.size() - shown) : Vector2f.ZERO;
		float x = 0.0f;
		float y = 0.0f;
		float lineHeight = 0.0f;
		final int items = shown + (plan.hasMore ? 1 : 0) + (plan.hasSearch ? 1 : 0);
		for (int iii = 0; iii < items; iii++) {
			final boolean isSearch = plan.hasSearch && iii == items - 1;
			final Widget item;
			if (iii < shown) {
				item = this.chips.get(iii);
			} else if (!isSearch) {
				item = this.more;
			} else {
				item = this.search;
			}
			// a chip hidden by the last layout still has its size: the plan counts it as shown
			final Vector2f least = item == this.more ? moreSize : item.measuredMinSizeShown();
			float itemWidth = isSearch ? Math.max(least.x(), px(MIN_SEARCH_WIDTH)) : least.x();
			if (width > 0.0f) {
				itemWidth = Math.min(itemWidth, width);
			}
			if (x > 0.0f && width > 0.0f && x + itemWidth > width) {
				y += lineHeight + this.gapY;
				x = 0.0f;
				lineHeight = 0.0f;
				plan.lines++;
			}
			if (isSearch && width > 0.0f) {
				// the search text takes the rest of the line
				itemWidth = Math.max(itemWidth, width - x);
			}
			plan.boxes.add(new float[] { x, y, itemWidth, least.y() });
			x += itemWidth + this.gapX;
			lineHeight = Math.max(lineHeight, least.y());
		}
		plan.height = y + lineHeight;
		return plan;
	}

	/** The plan that shows the most chips within the maximum of lines. */
	private Plan best(final float width) {
		for (final Chip chip : this.chips) {
			LayoutPass.measureEvenHidden(chip);
		}
		LayoutPass.measureEvenHidden(this.search);
		final int count = this.chips.size();
		if (this.maxLines <= 0 || width <= 0.0f) {
			return plan(count, width);
		}
		for (int shown = count; shown > 0; shown--) {
			final Plan plan = plan(shown, width);
			if (plan.lines <= this.maxLines) {
				return plan;
			}
		}
		return plan(0, width);
	}

	/** A new theme changes the size of the chips: the sizes of the "+N" chip measured with the old one are not valid. */
	@Override
	protected void onThemeChange() {
		super.onThemeChange();
		this.moreSizes.clear();
		this.moreScale = 0.0f;
		requestLayout();
	}

	/** The sizes of the hidden ones count too (see {@link #measure()}). */
	@Override
	boolean measuresHidden() {
		return true;
	}

	@Override
	protected void measure() {
		final Plan plan = best(this.lastWidth);
		this.measuredLines = plan.lines;
		this.minSize = new Vector2f(px(MIN_SEARCH_WIDTH), plan.height);
		this.maxSize = Vector2f.MAX_VALUE;
	}

	@Override
	protected void onLayout() {
		final float width = this.size.x();
		final Plan plan = best(width);
		if (plan.hasMore) {
			setMoreText(this.chips.size() - plan.shown);
		}
		for (int iii = 0; iii < this.chips.size(); iii++) {
			final Chip chip = this.chips.get(iii);
			final boolean shown = iii < plan.shown;
			if (chip.isVisible() != shown) {
				chip.setVisible(shown);
			}
		}
		if (this.more.isVisible() != plan.hasMore) {
			this.more.setVisible(plan.hasMore);
		}
		final Vector2f start = this.origin.add(this.offset);
		final float top = start.y() + this.size.y() - Math.max(0.0f, (this.size.y() - plan.height) / 2.0f);
		for (int iii = 0; iii < plan.boxes.size(); iii++) {
			final Widget item = itemOf(plan, iii);
			final float[] box = plan.boxes.get(iii);
			final float lineHeight = lineHeightOf(plan, box[1]);
			final float shift = (lineHeight - box[3]) / 2.0f;
			placeChild(item, new Vector2f(start.x() + box[0], top - box[1] - shift - box[3]),
					new Vector2f(box[2], box[3]));
		}
		if (Math.abs(width - this.lastWidth) > 0.5f || plan.lines != this.measuredLines) {
			this.lastWidth = width;
			this.measuredLines = plan.lines;
			requestLayout();
		}
	}

	private Widget itemOf(final Plan plan, final int index) {
		if (index < plan.shown) {
			return this.chips.get(index);
		}
		if (plan.hasMore && index == plan.shown) {
			return this.more;
		}
		return this.search;
	}

	/** The height of the line that starts at a distance from the top. */
	private static float lineHeightOf(final Plan plan, final float lineTop) {
		float height = 0.0f;
		for (final float[] box : plan.boxes) {
			if (box[1] == lineTop) {
				height = Math.max(height, box[3]);
			}
		}
		return height;
	}
}
