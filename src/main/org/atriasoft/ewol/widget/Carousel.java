package org.atriasoft.ewol.widget;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.OpenAnimation;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * Pages that slide, one shown at a time, with an arrow on each side and a dot per page under them: the slideshow of a
 * menu screen, the pictures of a level, the steps of a tutorial.
 *
 * <pre>{@code
 * final Carousel shots = Carousel.create()
 *         .slide(Image.create("DATA:///shots/forest.png"))
 *         .slide(Image.create("DATA:///shots/castle.png"))
 *         .wrap(true)                               // the last page leads to the first
 *         .autoPlay(Duration.ofSeconds(5))          // a page every 5 s
 *         .onChange(index -> caption.setText(captions.get(index)));
 * }</pre>
 *
 * <p>The arrows show the page before and after; a dot shows its page. The carousel is a tab stop: focused, Left and Right
 * show the page before and after, Home and End the first and the last. Without {@link #wrap(boolean)} the arrows stop at
 * the ends (the arrow toward nothing is disabled).</p>
 *
 * <p>Auto-play ({@link #autoPlay(Duration)}) shows the next page each period, the first after the last (a slideshow
 * loops, with or without wrap). It pauses while the pointer is over the carousel and while the focus is in it (in a
 * page, or on the carousel from the keyboard: the focus a click on an arrow or a dot gives does not pause it), and
 * each action of the user starts the period again. Its timer is the widget's ({@link #every(Duration, Runnable)}): it
 * waits while the carousel is not displayed and stops with its window.</p>
 *
 * <p>The pages slide side by side along the style's {@code slide-animation} ({@code "slide 300ms ease-in-out"},
 * {@code none} for a page shown at once); nothing slides when the animations are off ({@code ThemeManager
 * .setAnimations(false)}, the reduced motion of the user). The carousel keeps the size of its largest page.</p>
 *
 * <p>Event (the user's action only: a setter, {@link #next()}, {@link #previous()} and auto-play never emit):
 * {@link #CHANGE} ({@link #onChange}), the index of the page shown. Its look: the styles {@code Carousel} (the frame and
 * its focus ring), {@code Carousel.arrow} (the arrows, button styles) and {@code Carousel.dot} (a dot: its "checked"
 * state is the page shown).</p>
 */
public final class Carousel extends AbstractBox {
	/** The user showed another page (an arrow, a dot, a key; never a setter or auto-play): its index. */
	public static final WidgetEvent<Integer> CHANGE = WidgetEvent.of(Carousel.class, "CHANGE");
	/** The style of the arrows. */
	public static final String ARROW_STYLE = "Carousel.arrow";
	/** The style of a dot (a button style: its "checked" state is the page shown). */
	public static final String DOT_STYLE = "Carousel.dot";

	private final PageStack pages = new PageStack();
	private final Button previousArrow = Button.icon("chevron-left");
	private final Button nextArrow = Button.icon("chevron-right");
	private final Row dots = Row.create();
	private final List<Button> dotButtons = new ArrayList<>();
	private boolean propertyWrap;
	private Duration propertyAutoPlay;
	private Subscription autoTimer;
	private Subscription slideTimer;
	private OpenAnimation slideAnimation;
	private long slideStart;

	/**
	 * An empty carousel: add its pages with {@link #slide(Widget)}.
	 */
	public Carousel() {
		setupArrow(this.previousArrow, "_T{ewol.carousel.previous}", -1);
		setupArrow(this.nextArrow, "_T{ewol.carousel.next}", 1);
		final Row middle = Row.create();
		middle.add(this.previousArrow, this.pages, this.nextArrow);
		middle.grow();
		middle.stretch();
		this.dots.align(Alignment.CENTER);
		final Column main = Column.create();
		main.add(middle, this.dots);
		setPart(main);
		this.propertyStretch = true;
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		// a focus left in a page that goes (from the code too, or auto-play) goes to the carousel
		this.pages.setFocusHeir(index -> this);
		updateControls();
	}

	/**
	 * Create an empty carousel.
	 * @return a new Carousel
	 */
	public static Carousel create() {
		return new Carousel();
	}

	private void setupArrow(final Button arrow, final String tooltip, final int step) {
		arrow.setStyleName(ARROW_STYLE);
		arrow.setTabStop(false);
		arrow.setFocusable(false);
		arrow.setTooltip(tooltip);
		arrow.align(Alignment.CENTER);
		arrow.onClick(() -> stepByUser(step));
	}

	// ========================================================================
	// Pages
	// ========================================================================

	/**
	 * Add a page at the end, with its dot; the first page added shows.
	 * @param page the page
	 * @return this carousel for chaining
	 */
	public Carousel slide(final Widget page) {
		addSlide(page);
		return this;
	}

	/**
	 * Add a page at the end, with its dot; the first page added shows.
	 * @param page the page
	 */
	public void addSlide(final Widget page) {
		if (page == null) {
			throw new IllegalArgumentException("Carousel.slide(null): give the page to show");
		}
		final Button dot = Button.create();
		dot.setStyleName(DOT_STYLE);
		dot.setTabStop(false);
		dot.setFocusable(false);
		dot.align(Alignment.CENTER);
		dot.onClick(() -> dotClicked(dot));
		this.dotButtons.add(dot);
		this.dots.add(dot);
		this.pages.addPage(page);
		updateControls();
	}

	/**
	 * Remove a page and its dot; the page shown stays shown, or the one after it when it is the one removed.
	 * @param index the index of the page
	 */
	public void removeSlide(final int index) {
		checkIndex(index, "removeSlide");
		final Button dot = this.dotButtons.remove(index);
		this.dots.remove(dot);
		this.pages.removePage(index);
		updateControls();
	}

	/**
	 * @return the number of pages
	 */
	public int getSlideCount() {
		return this.dotButtons.size();
	}

	// ========================================================================
	// Selection
	// ========================================================================

	/**
	 * @return the index of the page shown, -1 when the carousel has none
	 */
	public int getSelectedIndex() {
		return this.pages.getCurrent();
	}

	/**
	 * Show a page at once, from the code (no slide; {@link #CHANGE} is not emitted).
	 * @param index the index of the page
	 */
	public void setSelectedIndex(final int index) {
		checkIndex(index, "setSelectedIndex");
		stopSlide();
		this.pages.show(index);
		updateControls();
	}

	/**
	 * Show a page at once, from the code (no slide; {@link #CHANGE} is not emitted).
	 * @param index the index of the page
	 * @return this carousel for chaining
	 */
	public Carousel select(final int index) {
		setSelectedIndex(index);
		return this;
	}

	/**
	 * Slide to the next page, from the code ({@link #CHANGE} is not emitted); at the last page, the first with
	 * {@link #wrap(boolean)}, else nothing.
	 */
	public void next() {
		step(1, false);
	}

	/**
	 * Slide to the page before, from the code ({@link #CHANGE} is not emitted); at the first page, the last with
	 * {@link #wrap(boolean)}, else nothing.
	 */
	public void previous() {
		step(-1, false);
	}

	/**
	 * @return true when the last page leads to the first and the first to the last
	 */
	public boolean isWrap() {
		return this.propertyWrap;
	}

	/**
	 * Make the last page lead to the first, and the first to the last (off by default: the arrows stop at the ends).
	 * @param wrap true to loop
	 */
	public void setWrap(final boolean wrap) {
		this.propertyWrap = wrap;
		updateControls();
	}

	/**
	 * Fluent form of {@link #setWrap(boolean)}.
	 * @param wrap true to loop
	 * @return this carousel for chaining
	 */
	public Carousel wrap(final boolean wrap) {
		setWrap(wrap);
		return this;
	}

	/**
	 * @return the period of auto-play, null when it is off
	 */
	public Duration getAutoPlay() {
		return this.propertyAutoPlay;
	}

	/**
	 * Show the next page each period by itself (the first after the last), paused while the pointer is over the
	 * carousel or the focus in it.
	 * @param period the time a page shows; null or zero turns auto-play off
	 */
	public void setAutoPlay(final Duration period) {
		if (period != null && period.isNegative()) {
			throw new IllegalArgumentException("Carousel.autoPlay(" + period
					+ "): give the time a page shows (Duration.ofSeconds(5)), or null to turn auto-play off");
		}
		this.propertyAutoPlay = period == null || period.isZero() ? null : period;
		restartAutoPlay();
	}

	/**
	 * Fluent form of {@link #setAutoPlay(Duration)}.
	 * @param period the time a page shows; null or zero turns auto-play off
	 * @return this carousel for chaining
	 */
	public Carousel autoPlay(final Duration period) {
		setAutoPlay(period);
		return this;
	}

	/**
	 * Listen to the user showing another page.
	 * @param listener receives the index of the page shown; null removes the listener
	 * @return this carousel for chaining
	 */
	public Carousel onChange(final IntConsumer listener) {
		subscribe(CHANGE, listener == null ? null : (final Integer index) -> listener.accept(index));
		return this;
	}

	// ========================================================================
	// Inside
	// ========================================================================

	private void checkIndex(final int index, final String call) {
		if (index < 0 || index >= this.dotButtons.size()) {
			throw new IndexOutOfBoundsException("Carousel." + call + "(" + index + "): the carousel has "
					+ this.dotButtons.size() + " page(s), give an index from 0");
		}
	}

	/** The index a step leads to from the page shown, -1 for none (an end without wrap). */
	private int target(final int step, final boolean loop) {
		final int size = this.dotButtons.size();
		final int current = this.pages.getCurrent();
		if (size == 0 || current < 0) {
			return -1;
		}
		final int next = current + step;
		if (next >= 0 && next < size) {
			return next;
		}
		return loop ? Math.floorMod(next, size) : -1;
	}

	private void step(final int step, final boolean user) {
		final int index = target(step, this.propertyWrap);
		if (index >= 0) {
			go(index, step, user);
		}
	}

	private void stepByUser(final int step) {
		requestFocus(FocusCause.POINTER);
		step(step, true);
	}

	private void dotClicked(final Button dot) {
		final int index = this.dotButtons.indexOf(dot);
		if (index < 0) {
			return;
		}
		requestFocus(FocusCause.POINTER);
		go(index, index >= this.pages.getCurrent() ? 1 : -1, true);
	}

	/** Show a page, sliding when the theme and the animations allow it; emit for the user. */
	private void go(final int index, final int direction, final boolean user) {
		if (index == this.pages.getCurrent()) {
			if (user) {
				restartAutoPlay();
			}
			return;
		}
		final OpenAnimation animation = isDisposed() ? null : slideAnimation();
		if (animation == null) {
			stopSlide();
			this.pages.show(index);
		} else {
			this.pages.startSlide(index, direction);
			this.slideAnimation = animation;
			this.slideStart = ThemeManager.animationTime();
			if (this.slideTimer == null) {
				this.slideTimer = every(Duration.ZERO, this::slideFrame);
			}
		}
		updateControls();
		if (user) {
			restartAutoPlay();
			emit(CHANGE, index);
		}
	}

	/** The slide of the style, null when nothing slides (none, or the animations off). */
	private OpenAnimation slideAnimation() {
		if (!ThemeManager.isAnimations()) {
			return null;
		}
		if (getStyle().get(OpenAnimation.SLIDE_KEY, StyleState.NORMAL) instanceof final OpenAnimation animation
				&& animation.isSlide() && !animation.isNone()) {
			return animation;
		}
		return null;
	}

	/** A frame of the slide under way. */
	private void slideFrame() {
		final OpenAnimation animation = this.slideAnimation;
		if (animation == null || !this.pages.isSliding()) {
			stopSlide();
			return;
		}
		final float elapsed = (ThemeManager.animationTime() - this.slideStart) / 1_000_000.0f;
		if (elapsed >= animation.getDuration()) {
			stopSlide();
			return;
		}
		this.pages.slideTo(animation.shown(elapsed, false));
	}

	private void stopSlide() {
		this.pages.stopSlide();
		this.slideAnimation = null;
		if (this.slideTimer != null) {
			this.slideTimer.unsubscribe();
			this.slideTimer = null;
		}
	}

	private void restartAutoPlay() {
		if (this.autoTimer != null) {
			this.autoTimer.unsubscribe();
			this.autoTimer = null;
		}
		if (this.propertyAutoPlay != null && !isDisposed()) {
			this.autoTimer = every(this.propertyAutoPlay, this::autoStep);
		}
	}

	/** A period of auto-play went: the next page, unless the user is on the carousel. */
	private void autoStep() {
		if (isHovered() || hasFocusInside() || this.dotButtons.size() < 2) {
			return;
		}
		final int index = target(1, true);
		if (index >= 0) {
			go(index, 1, false);
		}
	}

	/**
	 * Whether the user works in the carousel: a widget of a page has the focus, or the carousel itself got it from the
	 * keyboard. A click on an arrow or a dot gives the carousel the focus too (its keys work), but does not pause it:
	 * the pointer gone, auto-play goes on.
	 */
	private boolean hasFocusInside() {
		final Widget focused = getWidgetManager().focusGet();
		if (focused == this && focused.isFocusFromPointer()) {
			return false;
		}
		for (Widget it = focused; it != null; it = it.getParentWidget()) {
			if (it == this) {
				return true;
			}
		}
		return false;
	}

	/** The dots follow the page shown; an arrow toward nothing is disabled; one page or none shows no control. */
	private void updateControls() {
		final int current = this.pages.getCurrent();
		final int size = this.dotButtons.size();
		for (int iii = 0; iii < size; iii++) {
			this.dotButtons.get(iii).setChecked(iii == current);
		}
		final boolean several = size > 1;
		this.previousArrow.setVisible(several);
		this.nextArrow.setVisible(several);
		this.dots.setVisible(several);
		this.previousArrow.setDisabled(target(-1, this.propertyWrap) < 0);
		this.nextArrow.setDisabled(target(1, this.propertyWrap) < 0);
	}

	/** A click gives the focus without the ring: the ring tells the keyboard user where the keys go. */
	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	/** A click on the carousel outside its controls and pages still reaches it (it takes the focus). */
	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		final Widget hit = super.getWidgetAtPos(pos);
		if (hit != null || this.propertyHide) {
			return hit;
		}
		return isInside(relativePosition(pos)) ? this : null;
	}

	/** Left and Right, Home and End, while the carousel itself has the focus. */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down || !isFocused() || this.dotButtons.isEmpty()) {
			return super.onEventEntry(event);
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getAlt() || special.getAltGr() || special.getMeta())) {
			return super.onEventEntry(event);
		}
		final int current = this.pages.getCurrent();
		final int last = this.dotButtons.size() - 1;
		switch (event.type()) {
			case LEFT -> step(-1, true);
			case RIGHT -> step(1, true);
			case START -> go(0, current > 0 ? -1 : 1, true);
			case END -> go(last, current < last ? 1 : -1, true);
			default -> {
				return super.onEventEntry(event);
			}
		}
		return true;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public Carousel borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public Carousel borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public Carousel background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public Carousel transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public Carousel border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Carousel cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public Carousel padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Carousel padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public Carousel padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public Carousel margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Carousel margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public Carousel margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public Carousel onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Carousel onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Carousel id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Carousel tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Carousel tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Carousel shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Carousel visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Carousel grow() {
		super.grow();
		return this;
	}

	@Override
	public Carousel grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Carousel stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Carousel stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Carousel align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Carousel minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Carousel minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Carousel minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Carousel maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Carousel maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Carousel maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Carousel width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Carousel height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Carousel widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Carousel heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Carousel clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Carousel clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Carousel focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Carousel tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Carousel style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Carousel disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Carousel cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
