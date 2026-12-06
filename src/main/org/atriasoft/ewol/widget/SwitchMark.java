package org.atriasoft.ewol.widget;

import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.theme.Transition;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The track and the knob of a {@link Switch}: the box is the track (its background and border per state, the
 * {@code checked} state when on), the knob a disc that slides to the right end when on.
 *
 * <p>Theme ({@code SwitchMark} style): the box keys for the track, {@code knob-color} per state, {@code track-width}
 * and {@code track-height} (the frame, in logical pixels), the padding for the room around the knob; the knob slides
 * with the item of the {@code transition} that names {@code knob} (none when the animations are off).</p>
 *
 * <p>Event: {@link #CHANGE} ({@link #onChange}), when the user toggles it (a click, Space, Enter);
 * {@link #setChecked(boolean)} and {@link #toggle()} never emit.</p>
 */
public final class SwitchMark extends AbstractBox {
	/** The user turned the switch on or off (never a setter): the new state. */
	public static final WidgetEvent<Boolean> CHANGE = WidgetEvent.of(SwitchMark.class, "CHANGE");
	/** The name of the knob in a {@code transition} of the theme ({@code "knob 150ms ease-out"}). */
	public static final String KNOB_TRANSITION = "knob";

	/** The track when the theme sets no {@code track-width} / {@code track-height}. */
	private static final float DEFAULT_TRACK_WIDTH = 36.0f;
	private static final float DEFAULT_TRACK_HEIGHT = 20.0f;

	private final CompositingGC compositingKnob = new CompositingGC();
	private boolean propertyValue = false;
	private boolean isDown = false;
	private boolean invalid = false;
	/** Where the knob is drawn now, 0 at the left end (off), 1 at the right end (on). */
	private float shownPosition = 0.0f;
	/** The slide under way, null when the knob stands still. */
	private Transition.Item slide = null;
	private float slideFrom = 0.0f;
	private long slideStart = 0;

	public SwitchMark() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		setMaxClickCount(1);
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

	/** @return whether the switch is on */
	public boolean isChecked() {
		return this.propertyValue;
	}

	/** @return whether the switch takes the danger state */
	boolean isInvalid() {
		return this.invalid;
	}

	/** @param invalid whether the switch takes the danger state of its style */
	void setInvalid(final boolean invalid) {
		if (this.invalid != invalid) {
			this.invalid = invalid;
			followSound();
			requestRedraw();
		}
	}

	/**
	 * Turn the switch on or off, from the code: the knob jumps there and {@link #CHANGE} is not emitted.
	 * @param checked the new state
	 */
	public void setChecked(final boolean checked) {
		this.slide = null;
		this.shownPosition = checked ? 1.0f : 0.0f;
		if (this.propertyValue == checked) {
			return;
		}
		this.propertyValue = checked;
		requestRedraw();
	}

	/** Toggle the switch, from the code: {@link #CHANGE} is not emitted. */
	public void toggle() {
		setChecked(!this.propertyValue);
	}

	/** The user toggled the switch (a click on it or on the text of its {@link Switch}, Space, Enter): it emits. */
	void toggleByUser() {
		final float from = this.shownPosition;
		this.propertyValue = !this.propertyValue;
		startSlide(from);
		requestRedraw();
		emit(CHANGE, this.propertyValue);
	}

	/** Slide the knob from where it is to its end, when the theme animates it; else it jumps there. */
	private void startSlide(final float from) {
		this.slide = null;
		this.shownPosition = this.propertyValue ? 1.0f : 0.0f;
		if (!ThemeManager.isAnimations() || isDisposed()) {
			return;
		}
		final Transition.Item item = getTransition().find(KNOB_TRANSITION);
		if (item == null || item.duration() <= 0.0f) {
			return;
		}
		this.slide = item;
		this.slideFrom = from;
		this.slideStart = ThemeManager.animationTime();
		this.shownPosition = from;
	}

	/** The position of the knob at this frame (0 off, 1 on); asks one more frame while it slides. */
	private float knobPosition() {
		final float target = this.propertyValue ? 1.0f : 0.0f;
		final Transition.Item item = this.slide;
		if (item == null) {
			return target;
		}
		final float elapsed = (ThemeManager.animationTime() - this.slideStart) / 1_000_000.0f - item.delay();
		final float progress = Math.max(0.0f, Math.min(1.0f, elapsed / item.duration()));
		if (progress >= 1.0f) {
			this.slide = null;
			return target;
		}
		requestRedraw();
		return this.slideFrom + (target - this.slideFrom) * item.easing().apply(progress);
	}

	/** @return true while the knob slides (a user's toggle with the animations on) */
	public boolean isSliding() {
		return this.slide != null;
	}

	@Override
	protected void measure() {
		// the frame is the track of the theme: what is inside the padding and the border is its least size
		final Style style = getStyle();
		final float width = px(style.number("track-width", StyleState.NORMAL, DEFAULT_TRACK_WIDTH));
		final float height = px(style.number("track-height", StyleState.NORMAL, DEFAULT_TRACK_HEIGHT));
		final Vector2f around = getBorderInsideAggregation().toVector2f();
		measure(new Vector2f(Math.max(0.0f, width - around.x()), Math.max(0.0f, height - around.y())));
	}

	@Override
	protected void onDraw() {
		super.onDraw();
		this.compositingKnob.draw(true);
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final boolean over = isInside(relativePosition(event.pos()));
		// the pointer leaves, or its state is reset (a popup opens): the press is over
		if (event.status() == KeyStatus.leave || event.status() == KeyStatus.abort) {
			if (this.isDown) {
				this.isDown = false;
				requestRedraw();
			}
			return true;
		}
		if (event.inputId() == 0) {
			return over;
		}
		if (event.inputId() != 1) {
			return false;
		}
		if (KeyStatus.pressSingle == event.status() && over) {
			requestFocus(FocusCause.POINTER);
			toggleByUser();
			return true;
		}
		if (KeyStatus.down == event.status() && over) {
			requestFocus(FocusCause.POINTER);
			this.isDown = true;
			requestRedraw();
			return true;
		}
		if (KeyStatus.move == event.status()) {
			return over;
		}
		if (KeyStatus.up == event.status() && this.isDown) {
			this.isDown = false;
			requestRedraw();
			return true;
		}
		return false;
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.type() != KeyKeyboard.CHARACTER || event.status() != KeyStatus.down || event.getChar() == null) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return false;
		}
		// Space or Enter toggles; a held key does not flicker
		if (event.getChar() == ' ' || event.isEnter()) {
			if (!event.repeat()) {
				toggleByUser();
			}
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
		this.compositingKnob.clear();
		// the knob fills the height inside the padding and runs from one end of it to the other
		final Vector2f start = this.insidePositionStart;
		final Vector2f stop = this.insidePositionStop;
		final float height = Math.max(0.0f, stop.y() - start.y());
		final float radius = height * 0.5f;
		final float travel = Math.max(0.0f, stop.x() - start.x() - height);
		this.shownPosition = knobPosition();
		final float centerX = start.x() + radius + travel * this.shownPosition;
		final float centerY = start.y() + radius;
		final Color knob = getStyle().color("knob-color", getStyleState(), Color.WHITE);
		this.compositingKnob.setColor(knob);
		this.compositingKnob.setColorBg(knob);
		this.compositingKnob.setThickness(0);
		this.compositingKnob.setPos(new Vector2f(centerX, centerY));
		this.compositingKnob.circle(radius);
		this.compositingKnob.flush();
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new switch mark (off), without text: {@link Switch#create(String)} gives one with its text.
	 * @return a new SwitchMark
	 */
	public static SwitchMark create() {
		return new SwitchMark();
	}

	/**
	 * Fluent {@link #setChecked(boolean)}.
	 * @param checked true for on
	 * @return this switch mark
	 */
	public SwitchMark checked(final boolean checked) {
		setChecked(checked);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called for each change the user makes, with the new state. It lives as long as
	 * the widget, with nothing to keep; {@code subscribe(CHANGE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public SwitchMark onChange(final Consumer<Boolean> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public SwitchMark borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public SwitchMark borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public SwitchMark background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public SwitchMark transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public SwitchMark border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public SwitchMark cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public SwitchMark padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public SwitchMark padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public SwitchMark padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public SwitchMark margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public SwitchMark margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public SwitchMark margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public SwitchMark onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public SwitchMark onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public SwitchMark id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public SwitchMark tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public SwitchMark tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public SwitchMark shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public SwitchMark visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public SwitchMark grow() {
		super.grow();
		return this;
	}

	@Override
	public SwitchMark grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public SwitchMark stretch() {
		super.stretch();
		return this;
	}

	@Override
	public SwitchMark stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public SwitchMark align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public SwitchMark minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public SwitchMark minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public SwitchMark minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public SwitchMark maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public SwitchMark maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public SwitchMark maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public SwitchMark width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public SwitchMark height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public SwitchMark widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public SwitchMark heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public SwitchMark clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public SwitchMark clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public SwitchMark focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public SwitchMark tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public SwitchMark style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public SwitchMark disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public SwitchMark cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
