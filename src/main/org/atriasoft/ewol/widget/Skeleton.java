package org.atriasoft.ewol.widget;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.gale.context.Cursor;

/**
 * A grey placeholder shown where content is still loading: lines of text, a disc (a picture, an {@link Avatar}) or a
 * sized block. A lighter band moves across it (the shimmer).
 * <pre>{@code
 * Skeleton.lines(3);              // three lines, the last one shorter
 * Skeleton.circle(40);            // a disc
 * Skeleton.block(200, 120);       // a rectangle
 * SkeletonLoader.of(Skeleton.lines(3)).ready(realContent);   // the swap, when the data is there
 * }</pre>
 *
 * <p>The shimmer runs only while the skeleton is shown: the timer ({@link Widget#every}) is started by the layout
 * and stopped when the skeleton is hidden, disposed or taken out of the window, so a skeleton nobody sees costs
 * nothing. With the animations off ({@link ThemeManager#setAnimations(boolean)}, the reduced motion of a player)
 * there is no timer and the shapes stay plain grey. A skeleton never takes the focus and gives no input.</p>
 *
 * <p>Text lines fill the width they are given; a circle and a block have the size asked for. Theme
 * ({@code Skeleton} style, {@code Skeleton.circle} for the disc): {@code background} (the grey), {@code highlight}
 * (the band), {@code shimmer-width} (the band, as a fraction of the shape), {@code period} (a pass, in milliseconds),
 * {@code border-radius}, {@code line-height}, {@code line-gap}, {@code last-line-width} (percent of the width).</p>
 */
public final class Skeleton extends CompoundWidget {
	private static final float DEFAULT_PERIOD = 1500.0f;
	private static final float DEFAULT_LINE_HEIGHT = 14.0f;
	private static final float DEFAULT_LINE_GAP = 8.0f;
	private static final float DEFAULT_LAST_LINE = 60.0f;
	private static final String BAR_STYLE = "Skeleton";
	private static final String CIRCLE_STYLE = "Skeleton.circle";

	private final LinearLayout column = new LinearLayout(DisplayMode.VERTICAL);
	private final List<SkeletonBar> bars = new ArrayList<>();
	/** The line count of a text skeleton, 0 for a disc or a block. */
	private int lineCount = 0;
	/** The timer of the shimmer, null while there is none (the animations are off, or the skeleton is hidden). */
	private Subscription timer;

	/** An empty skeleton: give it a shape with the factory methods. */
	private Skeleton() {
		setPart(this.column);
		setFocusable(false);
		setTabStop(false);
		ThemeManager.onAnimationsChange(this, (skeleton, on) -> skeleton.requestLayout());
	}

	/**
	 * Lines of text: they fill the width given, the last one is shorter ({@code last-line-width}) when there are
	 * several.
	 * @param count the number of lines (1 or more)
	 * @return a new Skeleton
	 */
	public static Skeleton lines(final int count) {
		final Skeleton skeleton = new Skeleton();
		skeleton.setLineCount(count);
		// a text takes the width it is given
		skeleton.setStretch(true);
		return skeleton;
	}

	/**
	 * A disc.
	 * @param diameter its diameter, in logical pixels
	 * @return a new Skeleton
	 */
	public static Skeleton circle(final float diameter) {
		final Skeleton skeleton = new Skeleton();
		final SkeletonBar bar = new SkeletonBar(CIRCLE_STYLE);
		bar.setShapeSize(diameter, diameter);
		skeleton.bars.add(bar);
		skeleton.column.add(bar);
		return skeleton;
	}

	/**
	 * A rectangle.
	 * @param width its width, in logical pixels
	 * @param height its height, in logical pixels
	 * @return a new Skeleton
	 */
	public static Skeleton block(final float width, final float height) {
		final Skeleton skeleton = new Skeleton();
		final SkeletonBar bar = new SkeletonBar(BAR_STYLE);
		bar.setShapeSize(width, height);
		skeleton.bars.add(bar);
		skeleton.column.add(bar);
		return skeleton;
	}

	/** @return the number of lines of a text skeleton, 0 for a disc or a block */
	public int getLineCount() {
		return this.lineCount;
	}

	private void setLineCount(final int count) {
		if (count < 1) {
			throw new IllegalArgumentException("Skeleton.lines(" + count + "): a text has at least one line");
		}
		this.lineCount = count;
		this.column.clear();
		this.bars.clear();
		for (int iii = 0; iii < count; iii++) {
			final SkeletonBar bar = new SkeletonBar(BAR_STYLE);
			bar.setStretch(true);
			this.bars.add(bar);
			if (iii == count - 1 && count > 1) {
				// the last line is a part of the width: a row that holds the bar at its percent
				final LinearLayout shortRow = new LinearLayout(DisplayMode.HORIZONTAL);
				shortRow.setStretch(true);
				shortRow.add(bar);
				this.column.add(shortRow);
			} else {
				this.column.add(bar);
			}
		}
		requestLayout();
	}

	/** The theme gives the heights, the gap and the width of the last line. */
	private void applyShape() {
		if (this.lineCount == 0) {
			return;
		}
		final float height = getStyle().number("line-height", StyleState.NORMAL, DEFAULT_LINE_HEIGHT);
		this.column.setGap(getStyle().number("line-gap", StyleState.NORMAL, DEFAULT_LINE_GAP));
		final float last = getStyle().number("last-line-width", StyleState.NORMAL, DEFAULT_LAST_LINE);
		for (int iii = 0; iii < this.bars.size(); iii++) {
			final SkeletonBar bar = this.bars.get(iii);
			bar.setShapeSize(0.0f, height);
			bar.setWidthPercent(iii == this.bars.size() - 1 && this.bars.size() > 1 ? last : 0.0f);
		}
	}

	// ========================================================================
	// The shimmer
	// ========================================================================

	@Override
	protected void onDispose() {
		stopTimer();
		super.onDispose();
	}

	@Override
	public void setVisible(final boolean visible) {
		super.setVisible(visible);
		if (!visible) {
			// shown again, the layout it asks for starts the timer
			stopTimer();
			showPhase(-1.0f);
		}
	}

	@Override
	protected void measure() {
		applyShape();
		syncTimer();
		super.measure();
	}

	/** Start the timer when the animations are on and the skeleton is shown; stop it otherwise. */
	private void syncTimer() {
		// a placeholder inside a hidden layout is not seen either: its parents count
		final boolean wanted = ThemeManager.isAnimations() && isShownInTree();
		if (wanted && this.timer == null) {
			this.timer = every(Duration.ZERO, this::tick);
		} else if (!wanted) {
			stopTimer();
			showPhase(-1.0f);
		}
	}

	private void stopTimer() {
		final Subscription running = this.timer;
		this.timer = null;
		if (running != null) {
			running.unsubscribe();
		}
	}

	private void showPhase(final float phase) {
		for (final SkeletonBar bar : this.bars) {
			bar.setPhase(phase);
		}
	}

	/** One frame: the band goes where the clock of the animations says it is. */
	private void tick() {
		try {
			if (!ThemeManager.isAnimations() || !isShownInTree()) {
				stopTimer();
				showPhase(-1.0f);
				return;
			}
			final float period = Math.max(1.0f, getStyle().number("period", StyleState.NORMAL, DEFAULT_PERIOD));
			final double elapsed = ThemeManager.animationTime() / 1_000_000.0;
			showPhase((float) ((elapsed % period) / period));
		} catch (final Throwable ex) {
			// the loop stops the timer of an action that throws: forget it, the next layout starts a new one
			this.timer = null;
			requestLayout();
			throw ex;
		}
	}

	/** @return whether the shimmer has a timer: it runs while the skeleton is shown, never when the animations are off */
	public boolean isShimmering() {
		// in a hidden parent the timer waits: it is not laid out there, and nothing moves
		return this.timer != null && isShownInTree();
	}

	/** @return where the band lies at the last frame, 0 to 1; negative while the shapes are plain */
	public float getPhase() {
		return this.bars.isEmpty() ? -1.0f : this.bars.get(0).getPhase();
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Skeleton onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Skeleton onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Skeleton id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Skeleton tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Skeleton tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Skeleton shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Skeleton visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Skeleton grow() {
		super.grow();
		return this;
	}

	@Override
	public Skeleton grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Skeleton stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Skeleton stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Skeleton align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Skeleton minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Skeleton minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Skeleton minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Skeleton maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Skeleton maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Skeleton maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Skeleton width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Skeleton height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Skeleton widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Skeleton heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Skeleton clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Skeleton clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Skeleton focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Skeleton tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Skeleton style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Skeleton disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Skeleton cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
