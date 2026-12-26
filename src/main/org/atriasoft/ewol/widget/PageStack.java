package org.atriasoft.ewol.widget;

import java.util.function.IntFunction;

import org.atriasoft.etk.math.Vector2f;

/**
 * The pages of a {@link TabView} or a {@link Carousel} (INTERNAL): one page shown at a time, the others hidden (so that
 * the search of a test, Tab, the timers and the mouse skip them). It keeps the size of its largest page whichever page
 * shows, so that the view does not jump from one page to the next. While a carousel slides, two pages show, side by
 * side, moved by {@link #slideTo(float)}.
 */
final class PageStack extends MultiContainer {
	/** The page shown, -1 for none. */
	private int current = -1;
	/** The page that leaves during a slide, -1 for none. */
	private int leaving = -1;
	/** How far the slide went, from 0 (the leaving page in place) to 1 (the current page in place). */
	private float progress = 1.0f;
	/** The side the current page comes from: 1 from the right (forward), -1 from the left. */
	private int direction = 1;
	/** The pages of the slide were placed by a layout since it started: the frames only move them. */
	private boolean slidePlaced;
	/** The shift of the current page and of the leaving one as placed now, in whole pixels. */
	private int currentShift;
	private int leavingShift;
	/** Who takes the focus left in a page that goes, given the page shown then (-1 for none); null: nobody. */
	private IntFunction<Widget> focusHeir;

	PageStack() {
		this.propertyStretch = true;
		this.propertyGrow = 1.0f;
	}

	/** The sizes of the hidden ones count too (see {@link #measure()}). */
	@Override
	boolean measuresHidden() {
		return true;
	}

	/** The largest of the pages, the hidden ones included: the view keeps one size. */
	@Override
	protected void measure() {
		this.minSize = Vector2f.ZERO;
		this.maxSize = Vector2f.MAX_VALUE;
		for (final Widget it : this.subWidget) {
			if (it != null) {
				LayoutPass.measureEvenHidden(it);
				this.minSize = Vector2f.max(it.measuredMinSizeShown(), this.minSize);
			}
		}
	}

	/** The pages in the whole stack; during a slide the two pages side by side, moved by the progress. */
	@Override
	protected void onLayout() {
		final Vector2f base = this.origin.add(this.offset);
		final boolean sliding = this.leaving >= 0 && this.progress < 1.0f;
		this.currentShift = sliding ? shiftOf(this.current) : 0;
		this.leavingShift = sliding ? shiftOf(this.leaving) : 0;
		this.slidePlaced = sliding;
		for (int iii = 0; iii < this.subWidget.size(); iii++) {
			final Widget it = this.subWidget.get(iii);
			if (it == null || !it.isVisible()) {
				continue;
			}
			final int shift = !sliding ? 0 : iii == this.current ? this.currentShift : iii == this.leaving ? this.leavingShift : 0;
			final boolean fill = it.fillsSlot();
			it.layoutInSlot(base.add(new Vector2f(shift, 0.0f)), this.size, fill, fill, getChildAlign());
		}
	}

	/** The shift of a page of the slide at its progress, in whole pixels. */
	private int shiftOf(final int index) {
		final float width = this.size.x();
		if (index == this.current) {
			return Math.round(this.direction * width * (1.0f - this.progress));
		}
		if (index == this.leaving) {
			return Math.round(-this.direction * width * this.progress);
		}
		return 0;
	}

	/** @return the page shown, -1 for none */
	int getCurrent() {
		return this.current;
	}

	/** @return the number of pages */
	int count() {
		return this.subWidget.size();
	}

	/** @return the page at an index */
	Widget page(final int index) {
		return this.subWidget.get(index);
	}

	/**
	 * Add a page, hidden unless it is the first one.
	 * @param page the page
	 */
	void addPage(final Widget page) {
		final boolean first = this.subWidget.isEmpty();
		page.setVisible(first);
		add(page);
		if (first) {
			this.current = 0;
		}
	}

	/**
	 * Remove a page; the page shown stays shown, or its neighbour when it is the one removed.
	 * @param index the index of the page
	 */
	void removePage(final int index) {
		final Widget page = this.subWidget.get(index);
		stopSlide();
		final boolean focusLost = isInside(focused(), page);
		remove(page);
		page.setVisible(true);
		if (this.subWidget.isEmpty()) {
			this.current = -1;
		} else if (index < this.current || this.current >= this.subWidget.size()) {
			this.current--;
		}
		if (this.current >= 0) {
			this.subWidget.get(this.current).setVisible(true);
		}
		if (focusLost) {
			giveFocusAway(page);
		}
	}

	/**
	 * Show a page at once (no slide), hide the others. A focus left in a page that hides goes to the heir
	 * ({@link #setFocusHeir}), or is released: never on a widget the user cannot see.
	 * @param index the page to show
	 */
	void show(final int index) {
		stopSlide();
		final Widget focused = focused();
		Widget lost = null;
		for (int iii = 0; iii < this.subWidget.size(); iii++) {
			if (iii != index && isInside(focused, this.subWidget.get(iii))) {
				lost = this.subWidget.get(iii);
			}
		}
		this.current = index;
		for (int iii = 0; iii < this.subWidget.size(); iii++) {
			this.subWidget.get(iii).setVisible(iii == index);
		}
		if (lost != null) {
			giveFocusAway(lost);
		}
		requestLayout();
		requestRedraw();
	}

	/**
	 * Name who takes the focus left in a page that goes (hidden or removed): the tab of the new page, the carousel.
	 * @param heir the widget for the page shown then (-1 for none), null when the focus is only released
	 */
	void setFocusHeir(final IntFunction<Widget> heir) {
		this.focusHeir = heir;
	}

	private Widget focused() {
		return isDisposed() ? null : getWidgetManager().focusGet();
	}

	private static boolean isInside(final Widget widget, final Widget ancestor) {
		for (Widget it = widget; it != null; it = it.getParentWidget()) {
			if (it == ancestor) {
				return true;
			}
		}
		return false;
	}

	/** The focus was in a page that went: to the heir when it takes it, else released. */
	private void giveFocusAway(final Widget page) {
		final Widget heir = this.focusHeir == null ? null : this.focusHeir.apply(this.current);
		if (heir != null && !heir.isDisposed() && heir.isFocusable() && !heir.isDisabled()) {
			heir.requestFocus(FocusCause.OTHER);
		}
		if (isInside(focused(), page)) {
			getWidgetManager().focusRelease();
		}
	}

	/**
	 * Start a slide toward a page: it shows with the page shown now, side by side ({@link #slideTo(float)}).
	 * @param index the page that comes
	 * @param towards 1 when it comes from the right (the next page), -1 from the left
	 */
	void startSlide(final int index, final int towards) {
		final int from = this.current;
		show(index);
		if (from >= 0 && from != index) {
			this.leaving = from;
			this.direction = towards;
			this.progress = 0.0f;
			this.slidePlaced = false;
			this.subWidget.get(from).setVisible(true);
		}
	}

	/**
	 * Move the slide under way.
	 * @param progress from 0 (the leaving page in place) to 1 (the slide is over: the leaving page is hidden)
	 */
	void slideTo(final float progress) {
		if (this.leaving < 0) {
			return;
		}
		if (progress >= 1.0f) {
			stopSlide();
			return;
		}
		this.progress = progress;
		if (!this.slidePlaced) {
			// the first frame: the page that comes was hidden, it has never been placed at this size
			onLayout();
			requestRedrawTree();
			return;
		}
		// the next ones only move the two pages: no layout of their widgets at each frame
		final int newCurrent = shiftOf(this.current);
		final int newLeaving = shiftOf(this.leaving);
		if (newCurrent != this.currentShift) {
			this.subWidget.get(this.current).shiftTree(new Vector2f(newCurrent - this.currentShift, 0.0f));
			this.currentShift = newCurrent;
		}
		if (newLeaving != this.leavingShift) {
			this.subWidget.get(this.leaving).shiftTree(new Vector2f(newLeaving - this.leavingShift, 0.0f));
			this.leavingShift = newLeaving;
		}
		requestRedraw();
	}

	/** Two pages lie side by side while they slide: the incoming one is outside the view on purpose. */
	@Override
	protected boolean childrenStack() {
		return isSliding();
	}

	/** @return true while two pages slide */
	boolean isSliding() {
		return this.leaving >= 0;
	}

	/** End the slide under way, if any: the leaving page is hidden, the current one in place. */
	void stopSlide() {
		if (this.leaving < 0) {
			return;
		}
		final int was = this.leaving;
		this.leaving = -1;
		this.progress = 1.0f;
		this.slidePlaced = false;
		if (was < this.subWidget.size() && was != this.current) {
			this.subWidget.get(was).setVisible(false);
		}
		requestLayout();
		requestRedrawTree();
	}
}
