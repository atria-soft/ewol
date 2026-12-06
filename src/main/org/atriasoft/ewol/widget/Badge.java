package org.atriasoft.ewol.widget;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.gale.context.Cursor;

/**
 * A small count or word on a pill: the number of unread messages, "new", "beta".
 * <pre>{@code
 * final Badge unread = Badge.danger("0").hideAtZero(true);
 * unread.setCount(inbox.size());              // "3", then "99+" past the max, hidden at zero
 * Stack.create().add(unread.align(Alignment.TOP_RIGHT), bell);   // over the corner of another widget: first = on top
 * }</pre>
 *
 * <p>The look is the style: {@link BadgeVariant} names it ({@code Badge}, {@code Badge.primary}, {@code Badge.danger},
 * {@code Badge.success}, {@code Badge.warning}), as {@link ButtonVariant} does for a button. The pill is never narrower
 * than it is high: one digit is a disc. A badge is not interactive: it takes no focus and no tab stop.</p>
 *
 * <p>A count ({@link #setCount(int)}) is shown as its number, or {@code max+} ({@code "99+"}) past {@link #getMax()};
 * with {@link #setHideAtZero(boolean)} the badge hides itself when the count is zero or less and shows again for
 * more. A text ({@link #setText(String)}, a plain text or a {@code _T{key}}) is shown as it is. Setters never emit:
 * a badge has no event.</p>
 */
public final class Badge extends AbstractBox {
	/** The count a badge shows before {@code "+"}: 99 gives {@code "99+"} from 100 on. */
	public static final int DEFAULT_MAX = 99;

	private final Label label;
	private int count = -1;
	private int max = DEFAULT_MAX;
	private boolean hideAtZero = false;
	/** The badge is hidden by the zero count, and is shown again when the count grows. */
	private boolean hiddenByCount = false;
	/** The application hid the badge ({@link #setVisible}): the count does not show it again. */
	private boolean hiddenByApplication = false;

	/** An empty badge. */
	public Badge() {
		this("");
	}

	/**
	 * A badge with its text.
	 * @param text a plain text or a {@code _T{key}}
	 */
	public Badge(final String text) {
		this.label = new Label(text == null ? "" : text);
		this.label.setAlign(Alignment.CENTER);
		setPart(this.label);
		setFocusable(false);
		setTabStop(false);
	}

	@Override
	protected void measure() {
		super.measure();
		// a pill is as wide as it is high at least: one digit makes a disc
		if (this.minSize.x() < this.minSize.y()) {
			this.minSize = new Vector2f(this.minSize.y(), this.minSize.y());
		}
	}

	/** @return the text shown, as given (a {@code _T{key}} stays one); for a count, the number or its {@code max+} */
	public String getText() {
		return this.label.getText();
	}

	/**
	 * Show a text (a word, a number already formatted); it ends the count.
	 * @param text a plain text or a {@code _T{key}}
	 */
	public void setText(final String text) {
		this.count = -1;
		showHidden(false);
		this.label.setText(text == null ? "" : text);
	}

	/** @return the count last set, -1 when the badge shows a text */
	public int getCount() {
		return this.count;
	}

	/**
	 * Show a count: its number, or {@code max+} when it passes {@link #getMax()}; the badge hides when
	 * {@link #isHideAtZero()} and the count is zero or less.
	 * @param count the count (a negative one is zero)
	 */
	public void setCount(final int count) {
		this.count = Math.max(0, count);
		this.label.setText(shownCount());
		showHidden(this.hideAtZero && this.count == 0);
	}

	private String shownCount() {
		if (this.count > this.max) {
			return this.max + "+";
		}
		return Integer.toString(this.count);
	}

	/** @return the count above which the badge shows {@code max+} */
	public int getMax() {
		return this.max;
	}

	/**
	 * The count above which the badge shows {@code max+}: 99 shows "99+" from 100.
	 * @param max the greatest count shown as a number, at least 1
	 */
	public void setMax(final int max) {
		this.max = Math.max(1, max);
		if (this.count >= 0) {
			this.label.setText(shownCount());
		}
	}

	/** @return whether the badge hides when its count is zero */
	public boolean isHideAtZero() {
		return this.hideAtZero;
	}

	/**
	 * Hide the badge while its count is zero or less (a bell with nothing new); a badge that shows a text is not hidden.
	 * @param hideAtZero true to hide at zero
	 */
	public void setHideAtZero(final boolean hideAtZero) {
		this.hideAtZero = hideAtZero;
		showHidden(hideAtZero && this.count == 0);
	}

	/** Hide or show the badge as the count says; a badge the application hid itself stays hidden. */
	private void showHidden(final boolean hide) {
		this.hiddenByCount = hide;
		super.setVisible(!this.hiddenByApplication && !this.hiddenByCount);
	}

	/**
	 * Show or hide the badge. This is the application's choice: it is kept when the count hides and shows the badge, so
	 * a badge hidden here stays hidden whatever the count does.
	 * @param visible false to hide the badge until the application shows it again
	 */
	@Override
	public void setVisible(final boolean visible) {
		this.hiddenByApplication = !visible;
		super.setVisible(!this.hiddenByApplication && !this.hiddenByCount);
	}

	/** A badge is only to be seen: the pointer goes to what is under it (the widget it covers in a stack). */
	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		return null;
	}

	/**
	 * Choose the variant of the badge (a style of the theme).
	 * @param variant the variant
	 */
	public void setVariant(final BadgeVariant variant) {
		setStyleName(variant == null ? null : variant.styleName());
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a badge with its text.
	 * @param text a plain text or a {@code _T{key}}
	 * @return a new Badge
	 */
	public static Badge create(final String text) {
		return new Badge(text);
	}

	/**
	 * Create an empty badge.
	 * @return a new Badge
	 */
	public static Badge create() {
		return new Badge();
	}

	/**
	 * Create a badge of the primary variant.
	 * @param text a plain text or a {@code _T{key}}
	 * @return a new Badge
	 */
	public static Badge primary(final String text) {
		return create(text).variant(BadgeVariant.PRIMARY);
	}

	/**
	 * Create a badge of the danger variant.
	 * @param text a plain text or a {@code _T{key}}
	 * @return a new Badge
	 */
	public static Badge danger(final String text) {
		return create(text).variant(BadgeVariant.DANGER);
	}

	/**
	 * Create a badge of the success variant.
	 * @param text a plain text or a {@code _T{key}}
	 * @return a new Badge
	 */
	public static Badge success(final String text) {
		return create(text).variant(BadgeVariant.SUCCESS);
	}

	/**
	 * Create a badge of the warning variant.
	 * @param text a plain text or a {@code _T{key}}
	 * @return a new Badge
	 */
	public static Badge warning(final String text) {
		return create(text).variant(BadgeVariant.WARNING);
	}

	/**
	 * Fluent {@link #setText(String)}.
	 * @param text a plain text or a {@code _T{key}}
	 * @return this badge
	 */
	public Badge text(final String text) {
		setText(text);
		return this;
	}

	/**
	 * Fluent {@link #setCount(int)}.
	 * @param count the count
	 * @return this badge
	 */
	public Badge count(final int count) {
		setCount(count);
		return this;
	}

	/**
	 * Fluent {@link #setMax(int)}.
	 * @param max the greatest count shown as a number
	 * @return this badge
	 */
	public Badge max(final int max) {
		setMax(max);
		return this;
	}

	/**
	 * Fluent {@link #setHideAtZero(boolean)}.
	 * @param hideAtZero true to hide at zero
	 * @return this badge
	 */
	public Badge hideAtZero(final boolean hideAtZero) {
		setHideAtZero(hideAtZero);
		return this;
	}

	/**
	 * Fluent {@link #setVariant(BadgeVariant)}.
	 * @param variant {@link BadgeVariant#DANGER}, {@link BadgeVariant#SUCCESS}...
	 * @return this badge
	 */
	public Badge variant(final BadgeVariant variant) {
		setVariant(variant);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public Badge borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public Badge borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public Badge background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public Badge transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public Badge border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Badge cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public Badge padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Badge padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public Badge padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public Badge margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Badge margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public Badge margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public Badge onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Badge onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Badge id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Badge tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Badge tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Badge shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Badge visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Badge grow() {
		super.grow();
		return this;
	}

	@Override
	public Badge grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Badge stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Badge stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Badge align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Badge minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Badge minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Badge minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Badge maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Badge maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Badge maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Badge width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Badge height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Badge widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Badge heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Badge clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Badge clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Badge focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Badge tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Badge style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Badge disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Badge cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
