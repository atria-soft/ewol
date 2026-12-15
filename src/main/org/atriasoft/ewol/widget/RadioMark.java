package org.atriasoft.ewol.widget;

import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.theme.Transition;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * RadioMark widget — circular indicator for radio button selection.
 * Displays an empty circle when unselected and a filled dot inside when selected.
 *
 * <p>Unlike {@link CheckMark}, clicking this widget always sets the value to {@code true}
 * (deselection is managed by {@link RadioGroup}).</p>
 *
 * <p>Theme ({@code RadioMark} style): the ring fills the frame inside the padding, {@code ring-width} thick (logical
 * pixels), {@code ring-color} around {@code ring-fill}; the {@code checked} state gives the color of the ring when
 * checked, which the hover of the pointer does not change. The dot ({@code dot-color}) is {@code dot-scale} of the
 * ring's radius; it grows from nothing when the user checks the mark, and shrinks back when its group unchecks it, with
 * the item of the {@code transition} that names {@code dot} (none when the animations are off). Under the pointer, a
 * halo of {@code halo-color} fills the padding around the ring. The focus ring (the outline of the {@code focused}
 * state) lies {@code focus-offset} out of the frame, which holds the halo: it replaces {@code outline-offset}.</p>
 *
 * <p>Event: {@link #CHANGE} ({@link #onChange}), when the user checks it (a click); {@link #setChecked(boolean)}
 * never emits.</p>
 */
public final class RadioMark extends AbstractBox {
	private static final Logger LOGGER = LoggerFactory.getLogger(RadioMark.class);
	/** The name of the dot in a {@code transition} of the theme ({@code "dot 140ms ease-out"}). */
	public static final String DOT_TRANSITION = "dot";
	/** The ring and the dot when the theme sets no {@code ring-width} / {@code dot-scale}. */
	private static final float DEFAULT_RING_WIDTH = 2.0f;
	private static final float DEFAULT_DOT_SCALE = 0.5f;
	/** The distance of the focus ring to the frame when the theme sets no {@code focus-offset}. */
	private static final float DEFAULT_FOCUS_OFFSET = 2.0f;

	private final CompositingGC compositingCircle = new CompositingGC();

	private boolean propertyValue = false;
	private boolean isDown = false;
	/** How much the dot has grown now: 0 none (unchecked), 1 its whole size (checked). */
	private float shownDot = 0.0f;
	/** The growth under way, null when the dot stands still. */
	private Transition.Item growth = null;
	private float growthFrom = 0.0f;
	private long growthStart = 0;
	/** Whether the last drawing has the halo of the hover. */
	private boolean haloShown = false;

	/** The user checked the mark, or its group unchecked it (never a setter). */
	public static final WidgetEvent<Boolean> CHANGE = WidgetEvent.of(RadioMark.class, "CHANGE");

	/**
	 * Default constructor.
	 */
	public RadioMark() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		requestRedraw();
		setMaxClickCount(1);
		// a 16 px ring inside the padding and the border of the theme (the halo of the hover in the padding)
		setLeastInside(16.0f, 16.0f);
	}

	/** The mark is in a field the user must correct (a form says so): the danger state of the theme. */
	private boolean invalid = false;

	/** @return whether the mark takes the danger state */
	boolean isInvalid() {
		return this.invalid;
	}

	/** @param invalid whether the mark takes the danger state of its style */
	void setInvalid(final boolean invalid) {
		if (this.invalid != invalid) {
			this.invalid = invalid;
			followSound();
			requestRedraw();
		}
	}

	/** The ring of the focus lies {@code focus-offset} out of the frame (a frame that holds the halo of the hover). */
	@Override
	float outlineOffset(final Style style, final int state) {
		return style.number("focus-offset", state, DEFAULT_FOCUS_OFFSET);
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.invalid) {
			state |= StyleState.INVALID;
		}
		if (this.isDown) {
			state |= StyleState.PRESSED;
		}
		if (this.propertyValue) {
			state |= StyleState.CHECKED;
		}
		return state;
	}

	public boolean isChecked() {
		return this.propertyValue;
	}

	/**
	 * Check or uncheck the mark, from the code: {@link #CHANGE} is not emitted.
	 * @param checked the new state
	 */
	public void setChecked(final boolean checked) {
		this.growth = null;
		this.shownDot = checked ? 1.0f : 0.0f;
		if (this.propertyValue == checked) {
			return;
		}
		this.propertyValue = checked;
		requestRedraw();
	}

	/**
	 * Check or uncheck the mark on behalf of the user (a click on it or on its radio button, its group unchecking it
	 * after the user checked another radio): {@link #CHANGE} is emitted when the state changes, and the dot grows or
	 * shrinks when the theme animates it.
	 * @param checked the new state
	 */
	void setCheckedByUser(final boolean checked) {
		if (this.propertyValue == checked) {
			return;
		}
		final float from = this.shownDot;
		this.propertyValue = checked;
		startGrowth(from);
		requestRedraw();
		emit(CHANGE, checked);
	}

	/** Grow (or shrink) the dot from its size now to its end, when the theme animates it; else it jumps there. */
	private void startGrowth(final float from) {
		this.growth = null;
		this.shownDot = this.propertyValue ? 1.0f : 0.0f;
		if (!ThemeManager.isAnimations() || isDisposed()) {
			return;
		}
		final Transition.Item item = getTransition().find(DOT_TRANSITION);
		if (item == null || item.duration() <= 0.0f) {
			return;
		}
		this.growth = item;
		this.growthFrom = from;
		this.growthStart = ThemeManager.animationTime();
		this.shownDot = from;
	}

	/** The size of the dot at this frame (0 none, 1 whole); asks one more frame while it grows. */
	private float dotGrowth() {
		final float target = this.propertyValue ? 1.0f : 0.0f;
		final Transition.Item item = this.growth;
		if (item == null) {
			return target;
		}
		final float elapsed = (ThemeManager.animationTime() - this.growthStart) / 1_000_000.0f - item.delay();
		final float progress = Math.max(0.0f, Math.min(1.0f, elapsed / item.duration()));
		if (progress >= 1.0f) {
			this.growth = null;
			return target;
		}
		requestRedraw();
		return this.growthFrom + (target - this.growthFrom) * item.easing().apply(progress);
	}

	/** @return how much the dot was grown at the last drawing: 0 none (unchecked), 1 its whole size (checked) */
	public float getDotGrowth() {
		return this.shownDot;
	}

	/** @return true while the dot grows or shrinks (a user's choice with the animations on) */
	public boolean isGrowing() {
		return this.growth != null;
	}

	/** @return whether the last drawing has the halo of the hover around the ring */
	public boolean isHaloShown() {
		return this.haloShown;
	}

	@Override
	protected void onDraw() {
		super.onDraw();
		this.compositingCircle.draw(true);
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f relPos = relativePosition(event.pos());
		LOGGER.trace("Event on Input: {} relPos = {}", event, relPos);
		final boolean over = isInside(relPos);

		// the pointer leaves, or its state is reset (a popup opens): the press is over (hover is the base widget's)
		if (event.status() == KeyStatus.leave || event.status() == KeyStatus.abort) {
			if (this.isDown) {
				this.isDown = false;
				requestRedraw();
			}
			return true;
		}

		// a move of the pointer without a button down: hover is followed by the base widget
		if (event.inputId() == 0) {
			return over;
		}

		if (event.inputId() != 1) {
			return false;
		}

		if (KeyStatus.pressSingle == event.status() && over) {
			requestFocus(FocusCause.POINTER);
			// Radio: always set to true (deselection is managed by RadioGroup)
			setCheckedByUser(true);
			return true;
		}

		if (KeyStatus.down == event.status() && over) {
			requestFocus(FocusCause.POINTER);
			this.isDown = true;
			requestRedraw();
			return true;
		}

		if (KeyStatus.move == event.status()) {
			if (this.isDown) {
				requestRedraw();
			}
			return over;
		}

		if (KeyStatus.up == event.status() && this.isDown) {
			requestFocus(FocusCause.POINTER);
			this.isDown = false;
			requestRedraw();
			return true;
		}

		return false;
	}

	@Override
	protected void onGetFocus() {
		requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		this.isDown = false;
		requestRedraw();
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
		this.compositingCircle.clear();

		// the ring fills the frame inside the padding, the halo the frame (the padding around the ring)
		final Vector2f frameSize = this.overPositionStop.less(this.overPositionStart);
		final Vector2f insideSize = this.insidePositionStop.less(this.insidePositionStart);
		final float centerX = this.overPositionStart.x() + frameSize.x() * 0.5f;
		final float centerY = this.overPositionStart.y() + frameSize.y() * 0.5f;
		final float haloRadius = Math.max(0.0f, Math.min(frameSize.x(), frameSize.y()) * 0.5f);
		final float ringRadius = Math.max(0.0f, Math.min(haloRadius, Math.min(insideSize.x(), insideSize.y()) * 0.5f));

		final Style style = getStyle();
		final int state = getStyleState();
		// checked, the ring and the dot keep the accent under the pointer (hover and pressed outrank checked)
		final int markState = this.propertyValue ? state & ~(StyleState.HOVER | StyleState.PRESSED) : state;
		final Vector2f center = new Vector2f(centerX, centerY);
		final Color halo = style.color("halo-color", state, Color.NONE);
		this.haloShown = halo.a() > 0.0f && haloRadius > ringRadius;
		if (this.haloShown) {
			this.compositingCircle.setColor(halo);
			this.compositingCircle.setColorBg(halo);
			this.compositingCircle.setThickness(0);
			this.compositingCircle.setPos(center);
			this.compositingCircle.circle(haloRadius);
		}
		final float ringWidth = px(style.number("ring-width", markState, DEFAULT_RING_WIDTH));
		this.compositingCircle.setColor(style.color("ring-color", markState, Color.BLACK));
		this.compositingCircle.setColorBg(style.color("ring-fill", markState, Color.WHITE));
		this.compositingCircle.setThickness(ringWidth);
		this.compositingCircle.setPos(center);
		this.compositingCircle.circle(ringRadius);

		// the dot, grown as far as its animation is
		this.shownDot = dotGrowth();
		final float dotRadius = ringRadius * style.number("dot-scale", markState, DEFAULT_DOT_SCALE) * this.shownDot;
		if (dotRadius > 0.25f) {
			final Color dotColor = style.color("dot-color", markState, Color.BLUE);
			this.compositingCircle.setColor(dotColor);
			this.compositingCircle.setColorBg(dotColor);
			this.compositingCircle.setThickness(0);
			this.compositingCircle.setPos(center);
			this.compositingCircle.circle(dotRadius);
		}

		this.compositingCircle.flush();
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	public static RadioMark create() {
		return new RadioMark();
	}

	public RadioMark checked(final boolean checked) {
		setChecked(checked);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called for each change the user makes, with the new state. It lives as long as
	 * the widget, with nothing to keep; {@code subscribe(CHANGE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public RadioMark onChange(final Consumer<Boolean> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public RadioMark borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public RadioMark borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public RadioMark background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public RadioMark transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public RadioMark border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public RadioMark cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public RadioMark padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public RadioMark padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public RadioMark padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public RadioMark margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public RadioMark margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public RadioMark margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public RadioMark onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public RadioMark onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public RadioMark id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public RadioMark tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public RadioMark tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public RadioMark shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public RadioMark visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public RadioMark grow() {
		super.grow();
		return this;
	}

	@Override
	public RadioMark grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public RadioMark stretch() {
		super.stretch();
		return this;
	}

	@Override
	public RadioMark stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public RadioMark align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public RadioMark minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public RadioMark minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public RadioMark minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public RadioMark maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public RadioMark maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public RadioMark maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public RadioMark width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public RadioMark height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public RadioMark widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public RadioMark heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public RadioMark clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public RadioMark clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public RadioMark focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public RadioMark tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public RadioMark style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public RadioMark disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public RadioMark cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
