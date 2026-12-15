/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.tour;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Popup;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.PopoverPosition;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What a {@link Tour} shows: a pop-up as large as the window (so that it is modal and nothing under it gets a click),
 * which dims the window with a hole around the target, holds the card of the step and draws the arrow of the card and
 * the dots of the steps. The hole and the card follow the target (a timer compares its rectangle every frame), and glide
 * from a step to the next one.
 */
final class TourOverlay extends Popup {
	private static final Logger LOGGER = LoggerFactory.getLogger(TourOverlay.class);
	private static final String STYLE_NAME = "Tour";
	private static final String VEIL_STYLE = "Tour.veil";
	private static final String SPOT_STYLE = "Tour.spot";
	private static final String CARD_STYLE = "Tour.card";
	private static final int CORNER_SEGMENTS = 12;
	private static final float ARROW_OVERLAP = 1.0f;
	private static final float ARROW_TIP_BORDER = 2.24f;
	private static final float ARROW_SIDE_BORDER = 1.12f;
	private static final float DOT_PITCH = 1.75f;
	private static final float WINDOW_INSET = 8.0f;
	/**
	 * The frames at most a target that has no size yet (its page was just shown) waits for the layout of the window: it is
	 * looked up again at each of them. A bound of the code, not a theme key.
	 */
	private static final int LOOKUP_FRAMES = 10;
	private static final float MIN_CARD_WIDTH = 80.0f;

	/** A rectangle in the pixels of the overlay (its bottom left corner, y up). */
	private record Rect(float x, float y, float w, float h) {
		float right() {
			return this.x + this.w;
		}

		float top() {
			return this.y + this.h;
		}

		float centerX() {
			return this.x + this.w * 0.5f;
		}

		float centerY() {
			return this.y + this.h * 0.5f;
		}

		Rect lerp(final Rect other, final float ratio) {
			return new Rect(this.x + (other.x - this.x) * ratio, this.y + (other.y - this.y) * ratio,
					this.w + (other.w - this.w) * ratio, this.h + (other.h - this.h) * ratio);
		}

		/** The place of this rectangle moved toward the one of the other, with the size of the other. */
		Rect slide(final Rect other, final float ratio) {
			return new Rect(this.x + (other.x - this.x) * ratio, this.y + (other.y - this.y) * ratio, other.w, other.h);
		}
	}

	/** Where the hole (null: none) and the card (the visible frame, not its margin) are, and the side of the card. */
	private record Placement(Rect hole, Rect card, PopoverPosition side) {
		/** The hole glides in place and size; the card only in place (it has its size from the start, so has its arrow). */
		Placement lerp(final Placement goal, final float ratio) {
			final Rect holeNow = this.hole == null || goal.hole == null ? goal.hole : this.hole.lerp(goal.hole, ratio);
			return new Placement(holeNow, this.card.slide(goal.card, ratio), goal.side);
		}
	}

	private final Tour tour;
	private final Box card = new Box();
	private final Column body = Column.create();
	private final StepDots dots = new StepDots();
	private final Button skip;
	private final Button previous;
	private final Button next;
	private final Button cross;
	private final CompositingGC veilShapes = new CompositingGC();
	private final CompositingGC arrowShapes = new CompositingGC();
	private final CompositingGC spotShapes = new CompositingGC();
	private Subscription follow = null;
	private Widget target = null;
	/** The target of the step when it was found shown but not laid out yet (its page just shown), waiting for the layout. */
	private Widget pendingTarget = null;
	private int pendingFrames = 0;
	/** The target was lost (removed, hidden with a parent) while its step shows: told once. */
	private boolean lostWarned = false;
	private int shownStep = -1;
	/** The width of the card (logical pixels) the card was built for. */
	private float builtWidth = 0.0f;
	/** The arrow drawn (tip, then the two points of its base), null for none: what the tests read. */
	private Vector2f[] arrowPoints = null;
	private List<float[]> veilRects = List.of();
	private float holeRadius = 0.0f;
	private Rect lastTarget = null;
	private Vector2f lastWindow = Vector2f.ZERO;
	private Placement shown = null;
	private Placement glideFrom = null;
	private long glideStart = 0L;
	private boolean gliding = false;
	private boolean shapesDirty = true;

	TourOverlay(final Tour tour) {
		this.tour = tour;
		setStyleName(STYLE_NAME);
		this.card.setStyleName(CARD_STYLE);
		this.card.setContent(this.body);
		setContent(this.card);
		this.skip = Button.create(ETranslate.tr("ewol.tour.skip"), () -> tour.userSkip()).variant(ButtonVariant.FLAT);
		this.skip.id("ewol-tour-skip");
		this.previous = Button.create(ETranslate.tr("ewol.tour.previous"), () -> tour.userPrevious());
		this.previous.id("ewol-tour-previous");
		this.next = Button.create(ETranslate.tr("ewol.tour.next"), () -> nextPressed()).variant(ButtonVariant.PRIMARY);
		this.next.id("ewol-tour-next");
		this.cross = Button.icon("close", () -> tour.userSkip()).variant(ButtonVariant.FLAT);
		this.cross.id("ewol-tour-close");
		this.cross.tooltip(ETranslate.tr("ewol.tour.close"));
		this.body.stretch();
		this.dots.stretch();
	}

	private void nextPressed() {
		if (this.tour.current() + 1 >= this.tour.steps().size()) {
			this.tour.userFinish();
		} else {
			this.tour.userNext();
		}
	}

	// ========================================================================
	// Showing and closing
	// ========================================================================

	@Override
	protected void onShowing() {
		sizePercent(100.0f, 100.0f);
		windowMargin(0.0f);
		this.shown = null;
		this.gliding = false;
		this.shownStep = -1;
		this.target = null;
		this.pendingTarget = null;
	}

	@Override
	protected void onShown() {
		this.follow = every(Duration.ZERO, () -> tick());
		showStep(this.tour.current());
	}

	@Override
	protected void onClosing(final CloseResult result) {
		if (this.follow != null) {
			this.follow.unsubscribe();
			this.follow = null;
		}
		this.target = null;
		this.pendingTarget = null;
		this.shownStep = -1;
		this.body.clear();
		// the focus went back where it was when the pop-up left the window (Window.focusAfterRemoval: only to a widget
		// still shown and enabled), before this call
		this.tour.overlayClosed(this);
	}

	/** @return whether this overlay is on its window and that window is the one displayed */
	boolean isDisplayed() {
		return !isDisposed() && isShowing() && WidgetInternals.isInDisplayedWindow(this);
	}

	/** Escape ends the tour, as a Skip, unless the tour says it does not. */
	@Override
	protected boolean onEscape() {
		if (this.tour.escapeCloses()) {
			this.tour.userSkip();
		}
		return true;
	}

	/** Left and Right go from a step to another, when the focus is in the card (a field of the content keeps them). */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		final Widget focused = getWidgetManager() == null ? null : getWidgetManager().focusGet();
		final boolean inCard = focused == null || focused == this || focused == this.skip || focused == this.previous
				|| focused == this.next || focused == this.cross;
		if (!inCard) {
			return false;
		}
		if (event.type() == KeyKeyboard.LEFT) {
			this.tour.userPrevious();
			return true;
		}
		if (event.type() == KeyKeyboard.RIGHT) {
			this.tour.userNext();
			return true;
		}
		return false;
	}

	void stepsChanged() {
		if (this.shownStep >= 0 && this.shownStep < this.tour.steps().size()) {
			rebuildCard(this.shownStep);
			requestLayout();
		}
	}

	void styleChanged() {
		this.shapesDirty = true;
		requestRedraw();
	}

	// ========================================================================
	// A step
	// ========================================================================

	/** Show a step: run its action, look its target up, rebuild the card, and glide to the new place. */
	void showStep(final int index) {
		final TourStep step = this.tour.steps().get(index);
		final Runnable before = step.beforeShow();
		if (before != null) {
			try {
				before.run();
			} catch (final Throwable ex) {
				LOGGER.error("Tour step {}: beforeShow threw", index, ex);
			}
		}
		if (!this.tour.owns(this, index)) {
			// the action closed the tour (or went to another step): nothing is left to show here
			return;
		}
		this.shownStep = index;
		this.lostWarned = false;
		this.pendingTarget = null;
		this.target = lookUpTarget(step, index);
		rebuildCard(index);
		this.lastTarget = null;
		startGlide();
		if (this.target != null) {
			scrollIntoView(this.target);
		}
		this.shapesDirty = true;
		requestLayout();
		requestRedraw();
		this.next.requestFocus();
	}

	/** Glide from the place shown to the one of the step, when the theme animates. */
	private void startGlide() {
		if (this.shown != null && ThemeManager.isAnimations() && moveMillis() > 0.0f) {
			this.glideFrom = this.shown;
			this.glideStart = ThemeManager.animationTime();
			this.gliding = true;
		} else {
			this.gliding = false;
		}
	}

	/**
	 * The target of the step, null for a centred card. A target that is shown but has no size yet (a page just selected by
	 * {@code beforeShow}, which the window has not laid out) is not given up: the window lays it out in the frames that
	 * follow, and {@link #tick()} takes it then.
	 */
	private Widget lookUpTarget(final TourStep step, final int index) {
		if (step.isCentered()) {
			return null;
		}
		final Widget found = findTarget(step);
		if (found != null && isShownInWindow(found)) {
			return found;
		}
		if (found != null && isDisplayed(found)) {
			this.pendingTarget = found;
			this.pendingFrames = LOOKUP_FRAMES;
			return null;
		}
		warnMissing(step, index);
		return null;
	}

	/** The widget of the step: the one it holds, else the one of its id in the window (null when there is none). */
	private Widget findTarget(final TourStep step) {
		if (step.target() != null) {
			return step.target();
		}
		final Window window = getShownWindow();
		final EwolObject object = window == null ? null : window.findById(step.targetId());
		return object instanceof final Widget widget ? widget : null;
	}

	private void warnMissing(final TourStep step, final int index) {
		this.tour.warn("Tour step " + index + ": the target " + (step.target() != null ? "widget" : "'" + step.targetId() + "'")
				+ " is not found or not shown, its card is centred");
	}

	/** The widget is under the window, shown (it and every widget around it, and the window displayed), size aside. */
	private boolean isDisplayed(final Widget widget) {
		final Window window = getShownWindow();
		if (window == null || widget.isDisposed() || !WidgetInternals.isInDisplayedWindow(widget)) {
			return false;
		}
		final List<Widget> path = new ArrayList<>();
		if (!pathTo(WidgetInternals.treeChildren(window), widget, path, 0)) {
			return false;
		}
		for (final Widget it : path) {
			if (!it.isVisible()) {
				return false;
			}
		}
		return true;
	}

	/** The widget is shown (see {@link #isDisplayed(Widget)}) and has a size. */
	private boolean isShownInWindow(final Widget widget) {
		if (!isDisplayed(widget)) {
			return false;
		}
		final Vector2f size = widget.getSize();
		return size.x() > 0.0f && size.y() > 0.0f;
	}

	/**
	 * A target waiting for the layout of the window: looked up again at each frame, taken when it has a size, given up
	 * (warning, centred card) after {@link #LOOKUP_FRAMES} frames.
	 */
	private void takePendingTarget() {
		if (this.pendingTarget == null) {
			return;
		}
		final Widget again = this.shownStep >= 0 ? findTarget(this.tour.steps().get(this.shownStep)) : null;
		final Widget widget = again != null ? again : this.pendingTarget;
		this.pendingTarget = widget;
		if (isShownInWindow(widget)) {
			this.pendingTarget = null;
			this.target = widget;
			scrollIntoView(widget);
			startGlide();
			applyPlacement();
			return;
		}
		this.pendingFrames--;
		if (this.pendingFrames <= 0 || !isDisplayed(widget)) {
			this.pendingTarget = null;
			warnMissing(this.tour.steps().get(this.shownStep), this.shownStep);
		}
	}

	private static boolean pathTo(final List<Widget> children, final Widget widget, final List<Widget> path, final int depth) {
		if (children == null || depth > 200) {
			return false;
		}
		for (final Widget child : children) {
			if (child == null) {
				continue;
			}
			path.add(child);
			// the tree walk of ewol, which goes through the parts of a compound widget (the pages of a tab view) too
			if (child == widget || pathTo(WidgetInternals.treeChildren(child), widget, path, depth + 1)) {
				return true;
			}
			path.remove(path.size() - 1);
		}
		return false;
	}

	/** Scroll each scroll view around the widget, the closest first, so that it shows (as the focus does). */
	private void scrollIntoView(final Widget widget) {
		final Window window = getShownWindow();
		if (window == null) {
			return;
		}
		final List<Widget> path = new ArrayList<>();
		if (!pathTo(WidgetInternals.treeChildren(window), widget, path, 0)) {
			return;
		}
		for (int iii = path.size() - 1; iii >= 0; iii--) {
			if (path.get(iii) instanceof final ScrollView scroll && scroll != widget) {
				scroll.scrollToShow(widget);
			}
		}
	}

	private void rebuildCard(final int index) {
		final TourStep step = this.tour.steps().get(index);
		final boolean last = index + 1 >= this.tour.steps().size();
		final float scale = Math.max(0.001f, px(1.0f));
		final Insets room = this.card.getBorderAggregation();
		final float cardWidth = cardWidth();
		this.builtWidth = cardWidth;
		final float inner = Math.max(MIN_CARD_WIDTH, cardWidth - (room.left() + room.right()) / scale - 2.0f);
		final float gap = getStyle().number("section-gap", StyleState.NORMAL, 8.0f);
		this.card.minWidth(cardWidth);
		this.body.clear();
		this.body.gap(gap);
		// the room of the cross is its own (its icon, its padding): measured, so that the title stops before it
		WidgetInternals.measure(this.cross);
		final float closeWidth = this.cross.getMeasuredMinSize().x() / scale;
		final Row header = Row.create();
		if (!step.title().isEmpty()) {
			final Label title = Label.heading(step.title());
			title.maxWidth(Math.max(MIN_CARD_WIDTH * 0.5f, inner - closeWidth));
			header.add(title);
		}
		header.add(Spacer.flex(), this.cross);
		header.stretch();
		this.body.add(header);
		if (!step.text().isEmpty()) {
			final Label text = Label.create(step.text());
			text.maxWidth(inner);
			this.body.add(text);
		}
		if (step.content() != null) {
			this.body.add(step.content());
		}
		final float dot = getStyle().number("dot-size", StyleState.NORMAL, 8.0f);
		this.dots.minSize(dot * DOT_PITCH * this.tour.steps().size(), dot + getStyle().number("dots-padding", StyleState.NORMAL, 4.0f));
		this.body.add(this.dots);
		this.dots.requestRedraw();
		final Row footer = Row.create();
		if (!last) {
			footer.add(this.skip);
		}
		footer.add(Spacer.flex());
		if (index > 0) {
			footer.add(this.previous);
		}
		this.next.setText(step.nextText() != null ? step.nextText() : ETranslate.tr(last ? "ewol.tour.finish" : "ewol.tour.next"));
		footer.add(this.next);
		footer.gap(gap).stretch();
		this.body.add(footer);
	}

	/**
	 * The width of the card in logical pixels: the one of the style, less than the window when it is narrower than the
	 * card with its inset on each side.
	 */
	private float cardWidth() {
		final float styled = getStyle().number("card-width", StyleState.NORMAL, 320.0f);
		final float windowWidth = getSize().x();
		if (windowWidth <= 0.0f) {
			return styled;
		}
		final float scale = Math.max(0.001f, px(1.0f));
		return Math.max(MIN_CARD_WIDTH, Math.min(styled, windowWidth / scale - 2.0f * WINDOW_INSET));
	}

	// ========================================================================
	// Placement: the hole around the target, the card beside it
	// ========================================================================

	private float moveMillis() {
		return getStyle().number("move-animation", StyleState.NORMAL, 200.0f);
	}

	/** The rectangle of the target with the room of the spot around it, in the pixels of the overlay; null when none. */
	private Rect targetRect() {
		final Widget widget = this.target;
		if (widget == null || !isStillShown(widget)) {
			return null;
		}
		final Vector2f size = widget.getSize();
		if (size.x() <= 0.0f || size.y() <= 0.0f) {
			return null;
		}
		final float pad = px(getStyle().number("spot-padding", StyleState.NORMAL, 6.0f));
		final Vector2f origin = widget.getOrigin().less(getOrigin());
		return new Rect(origin.x() - pad, origin.y() - pad, size.x() + 2.0f * pad, size.y() + 2.0f * pad);
	}

	/** The target is still in the window shown: not destroyed, taken out of the tree, nor under a widget that hides it. */
	private boolean isStillShown(final Widget widget) {
		return !widget.isDisposed() && widget.isVisible() && WidgetInternals.isInDisplayedWindow(widget);
	}

	private void tick() {
		try {
			if (this.shownStep < 0 || isDisposed()) {
				return;
			}
			takePendingTarget();
			if (Math.abs(cardWidth() - this.builtWidth) > 0.5f) {
				// the window got narrower or wider than the card: the card is built again for it (here, not in a layout)
				rebuildCard(this.shownStep);
				requestLayout();
			}
			final Rect now = targetRect();
			if (this.target != null && now == null && !this.lostWarned && !isStillShown(this.target)) {
				this.lostWarned = true;
				this.tour.warn("Tour step " + this.shownStep + ": the target left the window (removed, hidden or destroyed), its card is centred");
			}
			if (this.gliding) {
				applyPlacement();
				return;
			}
			if (now == null ? this.lastTarget != null : !now.equals(this.lastTarget) || !getSize().equals(this.lastWindow)) {
				applyPlacement();
			}
		} catch (final Throwable ex) {
			LOGGER.error("Tour: following the target failed", ex);
		}
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		applyPlacement();
	}

	/** Place the card (and keep the hole, the arrow and the dots to draw) where the target and the glide say. */
	private void applyPlacement() {
		final Vector2f window = getSize();
		if (this.shownStep < 0 || window.x() <= 0.0f || window.y() <= 0.0f) {
			return;
		}
		final Rect targetNow = targetRect();
		this.lastTarget = targetNow;
		this.lastWindow = window;
		final Insets margin = this.card.getMarginPx();
		final Vector2f measured = this.card.getMeasuredMinSize();
		// never wider than the window less its inset on each side (a window narrower than the card)
		final float visibleWidth = Math.max(0.0f,
				Math.min(measured.x() - margin.left() - margin.right(), window.x() - 2.0f * px(WINDOW_INSET)));
		final float visibleHeight = Math.max(0.0f, measured.y() - margin.top() - margin.bottom());
		final Placement goal = compute(targetNow, window, visibleWidth, visibleHeight);
		Placement now = goal;
		if (this.gliding && this.glideFrom != null) {
			final float elapsed = (ThemeManager.animationTime() - this.glideStart) / 1.0e6f;
			final float ratio = Math.max(0.0f, Math.min(1.0f, elapsed / Math.max(1.0f, moveMillis())));
			if (ratio >= 1.0f) {
				this.gliding = false;
			} else {
				final float eased = 1.0f - (1.0f - ratio) * (1.0f - ratio);
				now = this.glideFrom.lerp(goal, eased);
			}
		}
		this.shown = now;
		final Vector2f origin = new Vector2f(now.card.x - margin.left(), now.card.y - margin.bottom()).clipInteger();
		final Vector2f size = new Vector2f(visibleWidth + margin.left() + margin.right(),
				visibleHeight + margin.top() + margin.bottom());
		placeChild(this.card, origin.add(getOrigin()), size);
		this.shapesDirty = true;
		requestRedraw();
	}

	private Placement compute(final Rect targetNow, final Vector2f window, final float cardWidth, final float cardHeight) {
		final float width = window.x();
		final float height = window.y();
		Rect hole = null;
		if (targetNow != null) {
			final float left = Math.max(0.0f, targetNow.x);
			final float bottom = Math.max(0.0f, targetNow.y);
			final float right = Math.min(width, targetNow.right());
			final float top = Math.min(height, targetNow.top());
			if (right > left && top > bottom) {
				hole = new Rect(left, bottom, right - left, top - bottom);
			}
		}
		if (hole == null) {
			final Rect centred = new Rect(Math.max(0.0f, (width - cardWidth) * 0.5f),
					Math.min(height - cardHeight, Math.max(0.0f, (height - cardHeight) * 0.5f)), cardWidth, cardHeight);
			return new Placement(null, centred, null);
		}
		final float arrow = px(getStyle().number("arrow-size", StyleState.NORMAL, 8.0f));
		final PopoverPosition side = resolveSide(this.tour.steps().get(this.shownStep).position(), hole, width, height, cardWidth, cardHeight,
				arrow);
		float cardX;
		float cardY;
		switch (side) {
			case TOP:
				cardX = hole.centerX() - cardWidth * 0.5f;
				cardY = hole.top() + arrow;
				break;
			case LEFT:
				cardX = hole.x - arrow - cardWidth;
				cardY = hole.centerY() - cardHeight * 0.5f;
				break;
			case RIGHT:
				cardX = hole.right() + arrow;
				cardY = hole.centerY() - cardHeight * 0.5f;
				break;
			case BOTTOM:
			default:
				cardX = hole.centerX() - cardWidth * 0.5f;
				cardY = hole.y - arrow - cardHeight;
				break;
		}
		final float inset = px(WINDOW_INSET);
		// the left and top edges stay in the window: a card taller than the window overflows at the bottom
		cardX = Math.max(inset, Math.min(cardX, width - cardWidth - inset));
		cardY = Math.min(height - cardHeight - inset, Math.max(inset, cardY));
		return new Placement(hole, new Rect(cardX, cardY, cardWidth, cardHeight), side);
	}

	/**
	 * The side of the target the card is on: the one asked for, or by AUTO the one a popover takes: the first side with
	 * room for the card and its arrow (below, above, right, left), else the side with the most room.
	 */
	private static PopoverPosition resolveSide(final PopoverPosition asked, final Rect hole, final float width, final float height,
			final float cardWidth, final float cardHeight, final float arrow) {
		if (asked != null && asked != PopoverPosition.AUTO) {
			return asked;
		}
		final float below = hole.y;
		final float above = height - hole.top();
		final float right = width - hole.right();
		final float left = hole.x;
		if (below >= cardHeight + arrow) {
			return PopoverPosition.BOTTOM;
		}
		if (above >= cardHeight + arrow) {
			return PopoverPosition.TOP;
		}
		if (right >= cardWidth + arrow) {
			return PopoverPosition.RIGHT;
		}
		if (left >= cardWidth + arrow) {
			return PopoverPosition.LEFT;
		}
		final float most = Math.max(Math.max(below, above), Math.max(right, left));
		if (most == below) {
			return PopoverPosition.BOTTOM;
		}
		if (most == above) {
			return PopoverPosition.TOP;
		}
		return most == right ? PopoverPosition.RIGHT : PopoverPosition.LEFT;
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	protected void onRegenerateDisplay() {
		super.onRegenerateDisplay();
		if (this.shapesDirty) {
			this.shapesDirty = false;
			rebuildShapes();
		}
	}

	@Override
	protected void onDrawBox() {
		super.onDrawBox();
		this.veilShapes.draw(true);
		// the ring of the spot under the card: a card pushed onto the hole (a window too small) hides it
		this.spotShapes.draw(true);
	}

	/**
	 * The overlay and the card first, then the arrow over them: the arrow starts on the border of the card (its base
	 * covers it), so it is drawn after the card, as a popover draws its own.
	 */
	@Override
	protected void systemDraw(final DrawProperty displayProp) {
		super.systemDraw(displayProp);
		if (!isVisible()) {
			return;
		}
		final DrawProperty clip = clipOf(displayProp);
		if (clip.size().x() <= 0 || clip.size().y() <= 0) {
			return;
		}
		OverlayMotion.setViewPort(this, clip.origin(), clip.size());
		final int downOffsetX = (int) (getOrigin().x() - clip.origin().x());
		final int downOffsetY = (int) (getOrigin().y() - clip.origin().y());
		UiFrame.push();
		try {
			UiFrame.projection(Matrix4f.createMatrixOrtho(-clip.size().x() / 2, clip.size().x() / 2, -clip.size().y() / 2, clip.size().y() / 2,
					-500, 500));
			UiFrame.camera(Matrix4f.createMatrixTranslate(cameraTranslation(clip.size().x(), clip.size().y(), Vector2f.ZERO, downOffsetX,
					downOffsetY)));
			this.arrowShapes.draw(true);
		} finally {
			UiFrame.pop();
		}
	}

	private void rebuildShapes() {
		this.veilShapes.clear();
		this.arrowShapes.clear();
		this.spotShapes.clear();
		this.arrowPoints = null;
		this.veilRects = List.of();
		final Vector2f window = getSize();
		if (this.shown == null || window.x() <= 0.0f || window.y() <= 0.0f) {
			this.veilShapes.flush();
			this.arrowShapes.flush();
			this.spotShapes.flush();
			return;
		}
		final Rect hole = this.shown.hole;
		final Color veilColor = ThemeManager.style(VEIL_STYLE).color("background", StyleState.NORMAL, Color.NONE);
		final float radius = hole == null ? 0.0f
				: Math.max(0.0f, Math.min(px(getStyle().number("spot-radius", StyleState.NORMAL, 6.0f)), Math.min(hole.w, hole.h) * 0.5f));
		this.holeRadius = radius;
		if (this.tour.hasVeil()) {
			this.veilShapes.setColor(veilColor);
			final List<float[]> rects = new ArrayList<>();
			if (hole == null) {
				rects.add(new float[] { 0.0f, 0.0f, window.x(), window.y() });
			} else {
				rects.add(new float[] { 0.0f, 0.0f, window.x(), hole.y });
				rects.add(new float[] { 0.0f, hole.top(), window.x(), window.y() });
				rects.add(new float[] { 0.0f, hole.y, hole.x, hole.top() });
				rects.add(new float[] { hole.right(), hole.y, window.x(), hole.top() });
			}
			final List<float[]> drawn = new ArrayList<>();
			for (final float[] rect : rects) {
				if (rect[2] > rect[0] && rect[3] > rect[1]) {
					quad(this.veilShapes, rect[0], rect[1], rect[2], rect[3]);
					drawn.add(rect);
				}
			}
			this.veilRects = List.copyOf(drawn);
			if (hole != null) {
				if (radius > 0.0f) {
					corner(this.veilShapes, hole.x, hole.y, hole.x + radius, hole.y + radius, radius, 180.0f);
					corner(this.veilShapes, hole.right(), hole.y, hole.right() - radius, hole.y + radius, radius, 270.0f);
					corner(this.veilShapes, hole.right(), hole.top(), hole.right() - radius, hole.top() - radius, radius, 0.0f);
					corner(this.veilShapes, hole.x, hole.top(), hole.x + radius, hole.top() - radius, radius, 90.0f);
				}
			}
		}
		this.veilShapes.flush();
		if (hole != null) {
			final Style spot = ThemeManager.style(SPOT_STYLE);
			final float edge = px(spot.number("border-width", StyleState.NORMAL, 0.0f));
			if (edge > 0.0f) {
				this.spotShapes.setPaintFillColor(Color.NONE);
				this.spotShapes.setPaintStrokeColor(spot.color("border-color", StyleState.NORMAL, Color.NONE));
				this.spotShapes.addRectangle(new Vector2f(hole.x - edge, hole.y - edge), new Vector2f(hole.w + 2.0f * edge, hole.h + 2.0f * edge),
						new Insets(edge), new BorderRadius(radius + edge));
			}
		}
		this.spotShapes.flush();
		if (hole != null && this.shown.side != null) {
			drawArrow(hole);
		}
		this.arrowShapes.flush();
	}

	/** @return what the last drawing put on the window, null when nothing is placed yet (the tests read it) */
	Tour.Drawn drawn() {
		final Placement placed = this.shown;
		if (placed == null) {
			return null;
		}
		final Rect hole = placed.hole;
		final Rect frame = placed.card;
		return new Tour.Drawn(this.veilRects, hole == null ? null : new float[] { hole.x, hole.y, hole.right(), hole.top() }, this.holeRadius,
				new float[] { frame.x, frame.y, frame.right(), frame.top() }, placed.side,
				this.arrowPoints == null ? List.of() : List.of(this.arrowPoints));
	}

	private Color spotColor() {
		return ThemeManager.style(SPOT_STYLE).color("border-color", StyleState.NORMAL, Color.NONE);
	}

	/** One dot per step, the current one filled, centred in its row: a widget of the card, so that it is drawn with the card. */
	private final class StepDots extends Spacer {
		private final CompositingGC dotShapes = new CompositingGC();

		@Override
		protected void onDraw() {
			this.dotShapes.draw(true);
		}

		@Override
		protected void onRegenerateDisplay() {
			this.dotShapes.clear();
			final int count = TourOverlay.this.tour.steps().size();
			final Style cardStyle = ThemeManager.style(CARD_STYLE);
			final Color text = cardStyle.color("text-color", StyleState.NORMAL, Color.NONE);
			final Color idle = new Color(text.r(), text.g(), text.b(), text.a() * TourOverlay.this.getStyle().number("dot-idle-opacity", StyleState.NORMAL, 0.3f));
			final float dot = px(TourOverlay.this.getStyle().number("dot-size", StyleState.NORMAL, 8.0f));
			final float pitch = dot * DOT_PITCH;
			final float total = pitch * count - (pitch - dot);
			final float startX = (getSize().x() - total) * 0.5f;
			final float centerY = getSize().y() * 0.5f;
			for (int iii = 0; iii < count; iii++) {
				this.dotShapes.setColor(iii == TourOverlay.this.shownStep ? spotColor() : idle);
				disc(this.dotShapes, startX + iii * pitch + dot * 0.5f, centerY, dot * 0.5f);
			}
			this.dotShapes.flush();
		}
	}

	/** A filled disc: a fan of triangles around its centre. */
	private static void disc(final CompositingGC shapes, final float centerX, final float centerY, final float radius) {
		final Vector2f center = new Vector2f(centerX, centerY);
		Vector2f previous = arcPoint(centerX, centerY, radius, 0.0f);
		for (int iii = 1; iii <= 4 * CORNER_SEGMENTS; iii++) {
			final Vector2f point = arcPoint(centerX, centerY, radius, 90.0f * iii / CORNER_SEGMENTS);
			vertex(shapes, center);
			vertex(shapes, previous);
			vertex(shapes, point);
			previous = point;
		}
	}

	/** The arrow of the card toward the hole, drawn as the one of a popover (its base covers the border of the card). */
	private void drawArrow(final Rect hole) {
		final Rect frame = this.shown.card;
		final Style cardStyle = ThemeManager.style(CARD_STYLE);
		final float arrow = px(getStyle().number("arrow-size", StyleState.NORMAL, 8.0f));
		final float baseHalf = arrow * 0.5f;
		final float borderWidth = px(cardStyle.number("border-width", StyleState.NORMAL, 0.0f));
		final float corner = px(cardStyle.radius("border-radius", StyleState.NORMAL, BorderRadius.ZERO).getMax());
		final float margin = baseHalf + corner;
		Vector2f outward;
		Vector2f along;
		float edgeX;
		float edgeY;
		switch (this.shown.side) {
			case TOP:
				outward = new Vector2f(0.0f, -1.0f);
				along = new Vector2f(1.0f, 0.0f);
				edgeX = clampAcross(hole.centerX(), frame.x, frame.right(), margin);
				edgeY = frame.y;
				break;
			case LEFT:
				outward = new Vector2f(1.0f, 0.0f);
				along = new Vector2f(0.0f, 1.0f);
				edgeX = frame.right();
				edgeY = clampAcross(hole.centerY(), frame.y, frame.top(), margin);
				break;
			case RIGHT:
				outward = new Vector2f(-1.0f, 0.0f);
				along = new Vector2f(0.0f, 1.0f);
				edgeX = frame.x;
				edgeY = clampAcross(hole.centerY(), frame.y, frame.top(), margin);
				break;
			case BOTTOM:
			default:
				outward = new Vector2f(0.0f, 1.0f);
				along = new Vector2f(1.0f, 0.0f);
				edgeX = clampAcross(hole.centerX(), frame.x, frame.right(), margin);
				edgeY = frame.top();
				break;
		}
		final Vector2f edge = new Vector2f(edgeX, edgeY);
		final Vector2f tip = edge.add(outward.multiply(arrow));
		final Vector2f inner = edge.less(outward.multiply(px(ARROW_OVERLAP)));
		final Vector2f base1 = inner.less(along.multiply(baseHalf));
		final Vector2f base2 = inner.add(along.multiply(baseHalf));
		this.arrowPoints = new Vector2f[] { tip, base1, base2 };
		if (borderWidth > 0.0f) {
			this.arrowShapes.setColor(cardStyle.color("border-color", StyleState.NORMAL, Color.NONE));
			vertex(this.arrowShapes, tip.add(outward.multiply(borderWidth * ARROW_TIP_BORDER)));
			vertex(this.arrowShapes, base1.less(along.multiply(borderWidth * ARROW_SIDE_BORDER)));
			vertex(this.arrowShapes, base2.add(along.multiply(borderWidth * ARROW_SIDE_BORDER)));
		}
		this.arrowShapes.setColor(cardStyle.color("background", StyleState.NORMAL, Color.NONE));
		vertex(this.arrowShapes, tip);
		vertex(this.arrowShapes, base1);
		vertex(this.arrowShapes, base2);
	}

	private static float clampAcross(final float wanted, final float from, final float to, final float margin) {
		if (to - from <= 2.0f * margin) {
			return (from + to) * 0.5f;
		}
		return Math.max(from + margin, Math.min(wanted, to - margin));
	}

	private static void vertex(final CompositingGC shapes, final Vector2f position) {
		shapes.setPos(position);
		shapes.addVertex();
	}

	/** A rectangle of two triangles (no antialiased edge: two rectangles that touch leave no seam). */
	private static void quad(final CompositingGC shapes, final float left, final float bottom, final float right, final float top) {
		if (right <= left || top <= bottom) {
			return;
		}
		vertex(shapes, new Vector2f(left, bottom));
		vertex(shapes, new Vector2f(right, bottom));
		vertex(shapes, new Vector2f(right, top));
		vertex(shapes, new Vector2f(left, bottom));
		vertex(shapes, new Vector2f(right, top));
		vertex(shapes, new Vector2f(left, top));
	}

	/** What is left of a corner square of the hole outside its rounded corner: a fan from the corner over the arc. */
	private static void corner(final CompositingGC shapes, final float cornerX, final float cornerY, final float centerX, final float centerY,
			final float radius, final float startDegrees) {
		final Vector2f corner = new Vector2f(cornerX, cornerY);
		Vector2f previous = arcPoint(centerX, centerY, radius, startDegrees);
		for (int iii = 1; iii <= CORNER_SEGMENTS; iii++) {
			final Vector2f point = arcPoint(centerX, centerY, radius, startDegrees + 90.0f * iii / CORNER_SEGMENTS);
			vertex(shapes, corner);
			vertex(shapes, previous);
			vertex(shapes, point);
			previous = point;
		}
	}

	private static Vector2f arcPoint(final float centerX, final float centerY, final float radius, final float degrees) {
		final double angle = Math.toRadians(degrees);
		return new Vector2f(centerX + radius * (float) Math.cos(angle), centerY + radius * (float) Math.sin(angle));
	}
}
