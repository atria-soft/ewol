package org.atriasoft.ewol.widget;

import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A rating: stars from 0 to {@code max}, that the user sets with the pointer or the keyboard.
 * <pre>{@code
 * Rating.create().max(5).value(3.5).half(true).clearable(true)
 *         .onChange(stars -> review.setStars(stars));
 * Rating.create().value(4.2).readOnly(true);                    // a mean, shown
 * }</pre>
 *
 * <p>The stars are drawn (a star polygon of the theme's colors, no image): {@code star-color} for what is given,
 * {@code empty-color} for the rest, {@code hover-color} while the pointer previews a value. The value is shown rounded
 * to a whole star, or to a half star with {@link #setHalf(boolean) half(true)} (a half star is the left half of
 * the polygon); {@link #getValue()} keeps the exact value that was set.</p>
 *
 * <p>The mouse: the pointer over a star previews the value it would set; a click sets it; a click on the value it
 * already has clears it (to 0) when the rating is {@link #setClearable(boolean) clearable}. The keyboard (an editable
 * rating is a tab stop): Left and Right move by a star (a half star with {@code half}), Home clears (or gives the
 * first star when it is not clearable), End gives the last star. A {@link #setReadOnly(boolean) read-only} rating
 * shows the value, takes no focus and answers nothing.</p>
 *
 * <p>Event: {@link #CHANGE} ({@link #onChange}), with the new value, when the user changes it; {@link #setValue(double)}
 * never emits.</p>
 */
public final class Rating extends AbstractBox {
	/** The user changed the value (never a setter): the new value, from 0 to {@code max}. */
	public static final WidgetEvent<Double> CHANGE = WidgetEvent.of(Rating.class, "CHANGE");

	private static final float DEFAULT_STAR_SIZE = 20.0f;
	private static final float DEFAULT_GAP = 2.0f;
	/** The inner radius of the star, in outer radii. */
	private static final float INNER_RATIO = 0.45f;
	/** No preview. */
	private static final double NONE = -1.0;

	private final CompositingGC stars = new CompositingGC();
	private int max = 5;
	private double value = 0.0;
	private boolean half = false;
	private boolean readOnly = false;
	private boolean clearable = false;
	/** The value the pointer previews, {@link #NONE} when it is not over a star. */
	private double hover = NONE;

	/** A rating of five stars, at 0. */
	public Rating() {
		setMaxClickCount(1);
		applyEditable();
	}

	/** An editable rating is a tab stop; a read-only one takes no focus. */
	private void applyEditable() {
		setFocusable(!this.readOnly);
		setTabStop(!this.readOnly);
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	// ========================================================================
	// Properties
	// ========================================================================

	/** @return the number of stars */
	public int getMax() {
		return this.max;
	}

	/**
	 * Set the number of stars; the value is kept within it.
	 * @param max the number of stars, at least 1
	 */
	public void setMax(final int max) {
		this.max = Math.max(1, max);
		this.value = Math.min(this.value, this.max);
		this.hover = NONE;
		requestRedraw();
		requestLayout();
	}

	/** @return the value set, from 0 to {@link #getMax()}, exactly as it was given */
	public double getValue() {
		return this.value;
	}

	/**
	 * Set the value, from the code: {@link #CHANGE} is not emitted.
	 * @param value the stars, clamped between 0 and {@link #getMax()}
	 */
	public void setValue(final double value) {
		final double next = Double.isNaN(value) ? 0.0 : Math.max(0.0, Math.min(this.max, value));
		if (next != this.value) {
			this.value = next;
			requestRedraw();
		}
	}

	/** @return the value as drawn: {@link #getValue()} rounded to a whole star, or to a half star with half */
	public double getDisplayedValue() {
		return round(this.value);
	}

	/** @return the value the pointer previews, -1 when it is not over a star (the editable rating alone) */
	public double getHoverValue() {
		return this.hover;
	}

	/** @return whether the stars can be half */
	public boolean isHalf() {
		return this.half;
	}

	/**
	 * Show and take half stars: the value goes by 0.5.
	 * @param half true for half stars
	 */
	public void setHalf(final boolean half) {
		this.half = half;
		requestRedraw();
	}

	/** @return whether the user cannot change the value */
	public boolean isReadOnly() {
		return this.readOnly;
	}

	/**
	 * Show the value without letting the user change it: no focus, no tab stop, no hover preview.
	 * @param readOnly true for a read-only rating
	 */
	public void setReadOnly(final boolean readOnly) {
		this.readOnly = readOnly;
		this.hover = NONE;
		applyEditable();
		requestRedraw();
	}

	/** @return whether a click on the current value clears it */
	public boolean isClearable() {
		return this.clearable;
	}

	/**
	 * Let the user come back to 0: a click on the current value, Home and Left on the first star clear the rating.
	 * @param clearable true to allow it
	 */
	public void setClearable(final boolean clearable) {
		this.clearable = clearable;
	}

	private double step() {
		return this.half ? 0.5 : 1.0;
	}

	private double round(final double raw) {
		final double step = step();
		return Math.max(0.0, Math.min(this.max, Math.round(raw / step) * step));
	}

	private boolean isEditable() {
		return !this.readOnly && !isDisabled();
	}

	// ========================================================================
	// Geometry
	// ========================================================================

	private float starSize() {
		return px(getStyle().number("star-size", StyleState.NORMAL, DEFAULT_STAR_SIZE));
	}

	private float starGap() {
		return px(getStyle().number("gap", StyleState.NORMAL, DEFAULT_GAP));
	}

	@Override
	protected void measure() {
		final float size = starSize();
		measure(new Vector2f(this.max * size + (this.max - 1) * starGap(), size));
	}

	/**
	 * The value a position of the pointer stands for: the star under it (the nearest one in a gap), or its left half
	 * with half stars.
	 * @param x the position, relative to the widget
	 * @return the value, from the first star (or half star) to the last
	 */
	private double valueAt(final float x) {
		final float size = starSize();
		final float pitch = size + starGap();
		final float local = x - this.insidePositionStart.x();
		final int index = Math.max(0, Math.min(this.max - 1, (int) Math.floor(local / pitch)));
		final float within = local - index * pitch;
		if (this.half && within < size * 0.5f) {
			return index + 0.5;
		}
		return index + 1.0;
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	protected void onDraw() {
		super.onDraw();
		this.stars.draw(true);
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		regenerateDisplay();
	}

	@Override
	protected void regenerateDisplay() {
		super.regenerateDisplay();
		this.stars.clear();
		final Style style = getStyle();
		final int state = getStyleState();
		final Color filled = style.color("star-color", state, Color.NONE);
		final Color empty = style.color("empty-color", state, Color.NONE);
		final Color preview = style.color("hover-color", state, filled);
		final boolean previewing = this.hover != NONE && isEditable();
		final double shown = previewing ? this.hover : round(this.value);
		final float size = starSize();
		final float pitch = size + starGap();
		final float left = this.insidePositionStart.x();
		final float centerY = (this.insidePositionStart.y() + this.insidePositionStop.y()) * 0.5f;
		for (int iii = 0; iii < this.max; iii++) {
			final float centerX = left + iii * pitch + size * 0.5f;
			fillStar(centerX, centerY, size * 0.5f, false, empty);
			if (shown >= iii + 1) {
				fillStar(centerX, centerY, size * 0.5f, false, previewing ? preview : filled);
			} else if (shown >= iii + 0.5) {
				fillStar(centerX, centerY, size * 0.5f, true, previewing ? preview : filled);
			}
		}
		this.stars.flush();
	}

	/** One star (or its left half) filled with a color. */
	private void fillStar(final float centerX, final float centerY, final float radius, final boolean leftHalf,
			final Color color) {
		final int count = leftHalf ? 6 : 10;
		final float[] outline = new float[count * 2];
		for (int iii = 0; iii < count; iii++) {
			// from the top, counter-clockwise: an outer point, then an inner one
			final double angle = Math.PI * 0.5 + iii * Math.PI / 5.0;
			final float rr = iii % 2 == 0 ? radius : radius * INNER_RATIO;
			outline[iii * 2] = centerX + (float) (rr * Math.cos(angle));
			outline[iii * 2 + 1] = centerY + (float) (rr * Math.sin(angle));
		}
		this.stars.setPaintFillColor(color);
		this.stars.addShape(outline, new float[] { centerX - radius, centerY - radius, centerX + radius, centerY + radius },
				Insets.ZERO);
	}

	// ========================================================================
	// What the user does
	// ========================================================================

	/** The user chose a value: it is set, and emitted when it changed. */
	private void chooseByUser(final double chosen) {
		final double next = Math.max(0.0, Math.min(this.max, chosen));
		// against the stored value, not the displayed one: 4.2 is shown as 4 stars, a click on star 4 still sets 4
		if (next == this.value) {
			return;
		}
		this.value = next;
		requestRedraw();
		emit(CHANGE, next);
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final boolean over = isInside(relativePosition(event.pos()));
		if (event.status() == KeyStatus.leave || event.status() == KeyStatus.abort) {
			if (this.hover != NONE) {
				this.hover = NONE;
				requestRedraw();
			}
			return true;
		}
		if (event.inputId() == 0 || (event.inputId() == 1 && KeyStatus.move == event.status())) {
			if (isEditable()) {
				final double next = over ? valueAt(relativePosition(event.pos()).x()) : NONE;
				if (next != this.hover) {
					this.hover = next;
					requestRedraw();
				}
			}
			return over;
		}
		if (event.inputId() != 1 || !over) {
			return false;
		}
		if (KeyStatus.pressSingle == event.status() && isEditable()) {
			requestFocus(FocusCause.POINTER);
			final double picked = valueAt(relativePosition(event.pos()).x());
			if (this.clearable && picked == round(this.value)) {
				chooseByUser(0.0);
			} else {
				chooseByUser(picked);
			}
			// the preview comes back with the next move of the pointer
			this.hover = NONE;
			requestRedraw();
			return true;
		}
		return KeyStatus.down == event.status() || KeyStatus.up == event.status() || KeyStatus.pressSingle == event.status();
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down || !isEditable()) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return false;
		}
		final double current = round(this.value);
		final double least = this.clearable ? 0.0 : step();
		final KeyKeyboard type = event.type();
		if (type == KeyKeyboard.LEFT) {
			// Left never raises the value: from 0 (or the first star) of a rating that cannot be cleared it stays
			chooseByUser(Math.min(current, Math.max(least, current - step())));
		} else if (type == KeyKeyboard.RIGHT) {
			chooseByUser(current + step());
		} else if (type == KeyKeyboard.START) {
			chooseByUser(least);
		} else if (type == KeyKeyboard.END) {
			chooseByUser(this.max);
		} else {
			return false;
		}
		return true;
	}

	@Override
	protected void onGetFocus() {
		requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		requestRedraw();
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a rating of five stars, at 0.
	 * @return a new Rating
	 */
	public static Rating create() {
		return new Rating();
	}

	/**
	 * Fluent {@link #setMax(int)}.
	 * @param max the number of stars
	 * @return this rating
	 */
	public Rating max(final int max) {
		setMax(max);
		return this;
	}

	/**
	 * Fluent {@link #setValue(double)}.
	 * @param value the stars
	 * @return this rating
	 */
	public Rating value(final double value) {
		setValue(value);
		return this;
	}

	/**
	 * Fluent {@link #setHalf(boolean)}.
	 * @param half true for half stars
	 * @return this rating
	 */
	public Rating half(final boolean half) {
		setHalf(half);
		return this;
	}

	/**
	 * Fluent {@link #setReadOnly(boolean)}.
	 * @param readOnly true for a read-only rating
	 * @return this rating
	 */
	public Rating readOnly(final boolean readOnly) {
		setReadOnly(readOnly);
		return this;
	}

	/**
	 * Fluent {@link #setClearable(boolean)}.
	 * @param clearable true to let the user clear the rating
	 * @return this rating
	 */
	public Rating clearable(final boolean clearable) {
		setClearable(clearable);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called when the user changes the value, with the new value.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Rating onChange(final Consumer<Double> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public Rating borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public Rating borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public Rating background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public Rating transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public Rating border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Rating cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public Rating padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Rating padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public Rating padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public Rating margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Rating margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public Rating margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public Rating onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Rating onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Rating id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Rating tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Rating tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Rating shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Rating visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Rating grow() {
		super.grow();
		return this;
	}

	@Override
	public Rating grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Rating stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Rating stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Rating align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Rating minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Rating minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Rating minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Rating maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Rating maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Rating maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Rating width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Rating height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Rating widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Rating heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Rating clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Rating clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Rating focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Rating tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Rating style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Rating disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Rating cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
