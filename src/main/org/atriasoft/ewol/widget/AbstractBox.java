/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.List;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.BackgroundImage;
import org.atriasoft.ewol.compositing.BorderImage;
import org.atriasoft.ewol.compositing.BoxShape;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingTextured;
import org.atriasoft.ewol.compositing.Gradient;
import org.atriasoft.ewol.compositing.NineSlice;
import org.atriasoft.ewol.resource.ResourceThemeImage;
import org.atriasoft.gale.render.Wrap;
import org.atriasoft.ewol.theme.SoundPlayer;
import org.atriasoft.ewol.theme.StateTransition;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.theme.Transition;
import org.atriasoft.ewol.theme.Unset;

/**
 * The look of a {@link Box} (a background, a frame of a border and a radius, a padding, a margin, the shadow and the
 * focus outline of its style) around a part of its own: the base of the widgets that look like a box but show what they
 * decide (a {@link Select}, a {@link Section}, a {@link TextField}). {@link Box} is the one whose part is the
 * application's (its content). The values set here win over the theme ({@code setX(null)} gives one back to it).
 *
 * <p>An author extends it as a {@link CompoundWidget}: build the part in the constructor and give it with
 * {@link #setPart(Widget)}; the part is laid out inside the padding and the border.</p>
 */
public abstract class AbstractBox extends CompoundWidget {
	CompositingGC vectorialDraw = new CompositingGC();

	Vector2f overPositionStart = Vector2f.ZERO;
	Vector2f overPositionStop = Vector2f.ZERO;
	Vector2f insidePositionStart = Vector2f.ZERO;
	Vector2f insidePositionStop = Vector2f.ZERO;

	/**
	 * Whether a position (relative to the widget) is inside its frame, the margin excluded: what
	 * a subclass asks in its own pointer handling.
	 * @param value the position, relative to the widget
	 * @return true when inside
	 */
	protected boolean isInside(final Vector2f value) {
		return value.x() > this.overPositionStart.x() //
				&& value.y() > this.overPositionStart.y() //
				&& value.x() < this.overPositionStop.x() //
				&& value.y() < this.overPositionStop.y()
				&& (this.shapeOutline == null || BoxShape.contains(this.shapeOutline, value.x(), value.y()));
	}

	/** The pointer is over the frame of the box: its margin excluded, the shape of the frame followed. */
	@Override
	protected boolean isHoverHit(final Vector2f pos) {
		return isInside(relativePosition(pos));
	}

	/**
	 * The pointer entered or left the box: the sound of the theme ({@code sound-hover}), and the box drawn again with
	 * what it holds (its text takes the color of the new state).
	 */
	@Override
	protected void onHoverChange(final boolean hovered) {
		super.onHoverChange(hovered);
		followSound();
		requestRedrawTree();
	}

	/** The contour of the frame when the style gives it a shape ({@link BoxShape#outline}), null for a rectangle. */
	private float[] shapeOutline = null;

	/**
	 * The shape of the frame: the style's {@code shape}, else its {@code corner-shape}; null for a rectangle with round
	 * corners. Read in the normal state whatever the current one (as the radius): a contour that changed under the
	 * pointer would move the hit test, and hover would flicker.
	 * @return the shape, null for none
	 */
	protected BoxShape getShape() {
		final Style style = getStyle();
		if (style.get(Theme.SHAPE_KEY, StyleState.NORMAL) instanceof final BoxShape shape && !shape.isPlain()) {
			return shape;
		}
		if (style.get(Theme.CORNER_SHAPE_KEY, StyleState.NORMAL) instanceof final BoxShape corners
				&& !corners.isPlain()) {
			return corners;
		}
		return null;
	}

	/** Forgets the contour of the frame, for a subclass that draws its frame itself (a legend {@code Section}). */
	protected void resetShape() {
		this.shapeOutline = null;
	}

	/** A box without part yet: the constructor of the subclass gives it ({@link #setPart(Widget)}). */
	protected AbstractBox() {}

	// Style properties: a field holds the value the application set, or an
	// Unset value (told by identity) while the theme's value is taken.

	private Insets propertyBorderWidth = Unset.INSETS;

	/**
	 * The border width, in logical pixels: the one set on the box, else the style's {@code border-width}.
	 * @return the width of each side
	 */
	public Insets getBorderWidth() {
		return resolveInsets(this.propertyBorderWidth, "border-width");
	}

	/**
	 * Set the border width, in logical pixels; it wins over the theme.
	 * @param propertyBorder the width of each side, null to take the theme's again
	 */
	public void setBorderWidth(final Insets propertyBorder) {
		final Insets next = propertyBorder == null ? Unset.INSETS : propertyBorder;
		if (sameSetting(this.propertyBorderWidth, next)) {
			return;
		}
		this.propertyBorderWidth = next;
		requestRedraw();
		requestLayout();
	}

	private BorderRadius propertyBorderRadius = Unset.RADIUS;

	/**
	 * The corner radius, in logical pixels: the one set on the box, else the style's {@code border-radius}.
	 * @return the radius of each corner
	 */
	public BorderRadius getCornerRadius() {
		if (Unset.isSet(this.propertyBorderRadius)) {
			return this.propertyBorderRadius;
		}
		return getStyle().radius("border-radius", StyleState.NORMAL, BorderRadius.ZERO);
	}

	/**
	 * Set the corner radius, in logical pixels; it wins over the theme.
	 * @param propertyBorderRadius the radius of each corner, null to take the theme's again
	 */
	public void setCornerRadius(final BorderRadius propertyBorderRadius) {
		final BorderRadius next = propertyBorderRadius == null ? Unset.RADIUS : propertyBorderRadius;
		if (sameSetting(this.propertyBorderRadius, next)) {
			return;
		}
		this.propertyBorderRadius = next;
		requestRedraw();
	}

	private Color propertyBorderColor = Unset.COLOR;

	/**
	 * The border color: the one set on the box, else the style's {@code border-color} in the current state.
	 * @return the color
	 */
	public Color getBorderColor() {
		return resolveColor(this.propertyBorderColor, "border-color");
	}

	/**
	 * Set the border color; it wins over the theme in every state (and the box
	 * then draws no focus outline of the theme: it owns its frame).
	 * @param propertyBorderColor the color, null to take the theme's again
	 */
	public void setBorderColor(final Color propertyBorderColor) {
		final Color next = propertyBorderColor == null ? Unset.COLOR : propertyBorderColor;
		if (sameSetting(this.propertyBorderColor, next)) {
			return;
		}
		this.propertyBorderColor = next;
		requestRedraw();
	}

	private Color propertyColor = Unset.COLOR;

	/**
	 * The background color: the one set on the box, else the style's {@code background} in the current state.
	 * @return the color
	 */
	public Color getBackground() {
		return resolveColor(this.propertyColor, "background");
	}

	/**
	 * The background gradient: the style's {@code background} in the current state when it is a gradient and no
	 * color is set on the box ({@link #getBackground()} then gives its middle color).
	 * @return the gradient, null for a plain background
	 */
	public Gradient getBackgroundGradient() {
		return !Unset.isSet(this.propertyColor) && themeValue("background") instanceof final Gradient gradient ? gradient
				: null;
	}

	/**
	 * The border gradient: the style's {@code border-color} in the current state when it is a gradient and no
	 * color is set on the box.
	 * @return the gradient, null for a plain border
	 */
	public Gradient getBorderGradient() {
		return !Unset.isSet(this.propertyBorderColor) && themeValue("border-color") instanceof final Gradient gradient
				? gradient
				: null;
	}

	/** The animated look between two states (see {@link StateTransition}). */
	private final StateTransition motion = new StateTransition();
	/** The state its sounds were played for ({@link #followSound()}), -1 before the first. */
	private int soundState = -1;
	/** The transition set on the box, null for the style's. */
	private Transition propertyTransition = null;

	/**
	 * The transition of the box: the one set on it, else the style's in the current state ({@code transition}).
	 * @return the transition, {@link Transition#NONE} when nothing is animated
	 */
	public Transition getTransition() {
		return this.propertyTransition != null ? this.propertyTransition
				: Transition.of(getStyle(), getStyleState());
	}

	/**
	 * Set the transition of the box, in the syntax of CSS ({@code "background 500ms ease-out, glow-color 300ms"},
	 * {@code "all 200ms"}, {@code "none"}); it wins over the style's in every state.
	 * @param css the transition, null to take the style's again
	 * @throws IllegalArgumentException for a bad value (the message says why)
	 */
	public void setTransition(final String css) {
		this.propertyTransition = css == null ? null : Transition.parse(css);
	}

	/**
	 * A key of the style as drawn now: during a transition between two states, the value between them; else the
	 * style's in the current state.
	 * @param key the key
	 * @return the value, null when the style sets none
	 */
	protected Object themeValue(final String key) {
		if (this.motion.animates(key)) {
			return this.motion.value(key);
		}
		return getStyle().get(key, getStyleState());
	}

	private float themeNumber(final String key, final float fallback) {
		final Object value = themeValue(key);
		if (value instanceof final Float number) {
			return number;
		}
		if (value instanceof final List<?> list && list.size() == 1 && list.get(0) instanceof final Float number) {
			return number;
		}
		return fallback;
	}

	@Override
	protected Color getThemeTextColor(final int state) {
		if (this.motion.animates("text-color")) {
			return Style.toColor(this.motion.value("text-color"));
		}
		return super.getThemeTextColor(state);
	}

	/**
	 * Follow the state at each drawing: start a transition when it changed, play its sounds ({@link #followSound()}),
	 * and ask for one more frame while a transition runs (none when idle). A widget that draws without
	 * {@link #onRegenerateDisplay()} of this class calls it before it draws.
	 */
	protected final void followState() {
		followSound();
		final Style style = getStyle();
		final int state = getStyleState();
		final int previous = this.motion.getState();
		final boolean changed = previous != -1 && previous != state;
		final Transition transition = changed ? getTransition() : null;
		if (this.motion.update(style, state, transition, ThemeManager.animationTime())) {
			if (this.motion.animates("text-color")) {
				requestRedrawTree();
			} else {
				requestRedraw();
			}
		}
	}

	/**
	 * Play the sounds of a change of state: the pointer entering ({@code sound-hover}), a field becoming invalid
	 * ({@code sound-error}). Called where the state changes (the pointer enters or leaves, the field is marked), so a
	 * state that flips and back between two frames is heard; and at each drawing, for a change nobody told.
	 */
	protected final void followSound() {
		final int state = getStyleState();
		final int previous = this.soundState;
		this.soundState = state;
		if (previous == -1 || previous == state) {
			return;
		}
		if ((state & StyleState.HOVER) != 0 && (previous & StyleState.HOVER) == 0) {
			ThemeManager.playSound(getStyle(), SoundPlayer.HOVER_KEY, state);
		}
		if ((state & StyleState.INVALID) != 0 && (previous & StyleState.INVALID) == 0) {
			ThemeManager.playSound(getStyle(), SoundPlayer.ERROR_KEY, state);
		}
	}

	/**
	 * Set the background color; it wins over the theme in every state. The text
	 * and the icons inside it keep the theme's text color if it is readable on
	 * it, else take white or near-black (see {@link Widget#getInheritedTextColor()}).
	 * @param propertyColor the color, null to take the theme's again
	 */
	public void setBackground(final Color propertyColor) {
		final Color next = propertyColor == null ? Unset.COLOR : propertyColor;
		if (sameSetting(this.propertyColor, next)) {
			return;
		}
		this.propertyColor = next;
		// The text inside may change color with it.
		requestRedrawTree();
	}

	/** @return whether the application set a background color on this box (the theme's one is then not used) */
	boolean isBackgroundSet() {
		return Unset.isSet(this.propertyColor);
	}

	@Override
	protected Color getAppBackgroundColor() {
		return Unset.isSet(this.propertyColor) && this.propertyColor.a() > 0.0f ? this.propertyColor : null;
	}

	@Override
	protected boolean hasThemeBackground(final int state) {
		return !Unset.isSet(this.propertyColor) && super.hasThemeBackground(state);
	}

	private Insets propertyMargin = Unset.INSETS;

	/**
	 * The margin, in logical pixels: the one set on the box, else the style's {@code margin}.
	 * @return the margin of each side
	 */
	public Insets getMargin() {
		return resolveInsets(this.propertyMargin, "margin");
	}

	/**
	 * Set the margin, in logical pixels; it wins over the theme.
	 * @param propertyMargin the margin of each side, null to take the theme's again
	 */
	public void setMargin(final Insets propertyMargin) {
		final Insets next = propertyMargin == null ? Unset.INSETS : propertyMargin;
		if (sameSetting(this.propertyMargin, next)) {
			return;
		}
		this.propertyMargin = next;
		requestRedraw();
		requestLayout();
	}

	Insets propertyPadding = Unset.INSETS;
	/** The least size of the inside, in logical pixels (see {@link #setLeastInside(float, float)}). */
	private Vector2f leastInside = Vector2f.ZERO;

	/**
	 * The padding, in logical pixels: the one set on the box, else the style's {@code padding}.
	 * @return the padding of each side
	 */
	public Insets getPadding() {
		return resolveInsets(this.propertyPadding, "padding");
	}

	/**
	 * Set the padding, in logical pixels; it wins over the theme.
	 * @param propertyPadding the padding of each side, null to take the theme's again
	 */
	public void setPadding(final Insets propertyPadding) {
		final Insets next = propertyPadding == null ? Unset.INSETS : propertyPadding;
		if (sameSetting(this.propertyPadding, next)) {
			return;
		}
		this.propertyPadding = next;
		requestRedraw();
		requestLayout();
	}

	/** Whether a setter would change nothing: the same value already set (a value equal to the theme's is still set). */
	private static boolean sameSetting(final Object current, final Object next) {
		if (current == next) {
			return true;
		}
		return Unset.isSet(current) && Unset.isSet(next) && current.equals(next);
	}

	/**
	 * A color property: the value set on the box, else the style's in the current state.
	 * @param explicit the field
	 * @param key the style property
	 * @return the color
	 */
	protected Color resolveColor(final Color explicit, final String key) {
		if (Unset.isSet(explicit)) {
			return explicit;
		}
		final Color out = Style.toColor(themeValue(key));
		return out != null ? out : Color.NONE;
	}

	/**
	 * An inset property: the value set on the box, else the style's base one
	 * (insets change the layout, they do not change with the state).
	 * @param explicit the field
	 * @param key the style property
	 * @return the insets
	 */
	protected Insets resolveInsets(final Insets explicit, final String key) {
		if (Unset.isSet(explicit)) {
			return explicit;
		}
		return getStyle().insets(key, StyleState.NORMAL, Insets.ZERO);
	}

	/** @return the border width in pixels of the screen (the UI scale applied) */
	public Insets getBorderWidthPx() {
		return px(getBorderWidth());
	}

	/** @return the corner radius in pixels of the screen (the UI scale applied) */
	public BorderRadius getCornerRadiusPx() {
		return px(getCornerRadius());
	}

	/** @return the margin in pixels of the screen (the UI scale applied) */
	public Insets getMarginPx() {
		return px(getMargin());
	}

	/** @return the padding in pixels of the screen (the UI scale applied) */
	public Insets getPaddingPx() {
		return px(getPadding());
	}

	/**
	 * The least size: the one of the child (or {@code childMinSize}, the larger), with the margin, the padding and the
	 * border around it.
	 * @param childMinSize the least size of what is inside when it is not a child widget (a text of a subclass)
	 */
	protected void measure(final Vector2f childMinSize) {
		super.measure();
		final Vector2f inside = this.minSize.max(childMinSize).max(px(this.leastInside));
		this.minSize = inside.add(getBorderAggregation().toVector2f());
		this.maxSize = Vector2f.MAX_VALUE;
		requestRedraw();
	}

	@Override
	protected void measure() {
		measure(Vector2f.ZERO);
	}

	/**
	 * The least size of the inside of the box (within its padding and border), in logical pixels: the natural size a
	 * subclass gives its content (the square of a check box). The padding, the border and the margin of the theme
	 * come around it. Unlike {@link #minSize(float, float)}, which is the least size of the whole box and belongs to
	 * the application, it is not a property.
	 * @param width the least width of the inside
	 * @param height the least height of the inside
	 */
	protected void setLeastInside(final float width, final float height) {
		final Vector2f inside = new Vector2f(Math.max(0.0f, width), Math.max(0.0f, height));
		if (inside.equals(this.leastInside)) {
			// a widget that sets it at each measure (the theme gives it) must not ask for a layout again and again
			return;
		}
		this.leastInside = inside;
		requestLayout();
	}

	/**
	 * The margin, the padding and the border together, in pixels of the screen.
	 * @return the room around the child on each side
	 */
	public Insets getBorderAggregation() {
		return getPaddingPx().add(getMarginPx()).add(getBorderWidthPx());
	}

	/**
	 * The padding and the border together, in pixels of the screen (inside the frame).
	 * @return the room between the frame and the child on each side
	 */
	public Insets getBorderInsideAggregation() {
		return getPaddingPx().add(getBorderWidthPx());
	}

	/**
	 * A box places its child by its own default (centered), not by the box's {@link #align}: that one places the box
	 * in its parent.
	 */
	@Override
	protected Alignment getChildAlign() {
		return getDefaultChildAlign();
	}

	@Override
	protected void onLayout() {
		requestRedraw();
		if (this.propertyHide) {
			return;
		}
		final Insets offsetSubWidget = getBorderAggregation();
		final Vector2f insideSize = Vector2f.max(Vector2f.ZERO, this.size.less(offsetSubWidget.toVector2f()));
		this.insidePositionStart = this.origin.add(offsetSubWidget.getOrigin()).clipInteger();
		this.insidePositionStop = this.insidePositionStart.add(insideSize);
		if (this.subWidget != null) {
			final boolean fill = this.subWidget.fillsSlot();
			this.subWidget.layoutInSlot(this.insidePositionStart.add(this.offset), insideSize, fill, fill,
					getChildAlign());
		}
	}

	@Override
	protected void onRegenerateDisplay() {
		// Always regenerate children first (they may need redraw even if we don't)
		super.regenerateDisplay();

		if (!consumeRedraw()) {
			return;
		}
		// Regenerate our own display (box background, border, etc.)
		regenerateDisplay();
	}

	@Override
	protected void regenerateDisplay() {
		// Note: super.regenerateDisplay() is called from onRegenerateDisplay() to ensure
		// children are always regenerated, even when Box itself doesn't need redraw.
		final Insets localMargin = getMarginPx();
		Vector2f renderSize = this.size;
		this.overPositionStart = localMargin.getOrigin();
		renderSize = renderSize.less(localMargin.toVector2f());
		this.overPositionStart = this.overPositionStart.clipInteger();
		this.overPositionStop = this.overPositionStart.add(renderSize.clipInteger());
		final Insets offsetSubWidget = getBorderInsideAggregation();
		this.insidePositionStart = this.overPositionStart.add(offsetSubWidget.getOrigin());
		this.insidePositionStop = this.overPositionStop.less(offsetSubWidget.getEnd());

		followState();
		// remove data of the previous composition:
		this.vectorialDraw.clear();
		final BorderRadius radius = getCornerRadiusPx();
		final BoxShape shape = getShape();
		this.shapeOutline = shape == null ? null
				: shape.outline(this.overPositionStart.x(), this.overPositionStart.y(), this.overPositionStop.x(),
						this.overPositionStop.y(), radius, px(1.0f));
		drawShadow(radius);
		this.vectorialDraw.setPaintFillColor(getBackground());
		this.vectorialDraw.setPaintFillGradient(getBackgroundGradient());
		this.vectorialDraw.setPaintStrokeColor(getBorderColor());
		this.vectorialDraw.setPaintStrokeGradient(getBorderGradient());
		if (drawImages(radius)) {
			this.vectorialDraw.flush();
			return;
		}
		if (this.shapeOutline != null) {
			this.vectorialDraw.addShape(this.shapeOutline, new float[] { this.overPositionStart.x(),
					this.overPositionStart.y(), this.overPositionStop.x(), this.overPositionStop.y() }, getBorderWidthPx());
		} else {
			this.vectorialDraw.addRectangle(this.overPositionStart, this.overPositionStop.less(this.overPositionStart),
					getBorderWidthPx(), radius);
		}
		drawOutline(this.vectorialDraw, radius);
		this.vectorialDraw.flush();
	}

	/**
	 * Draw the shadow and the glow of the style in the current state under the box frame. The shadow
	 * ({@code shadow-color}, {@code shadow-blur}, {@code shadow-offset}: the elevation of a popup, a dialog, a toast)
	 * spreads around the frame by half the blur, and is moved by the offset (a number moves it down, {@code [x, y]}
	 * right and down). The glow ({@code glow-color}, {@code glow-blur}, {@code glow-spread}: a hovered or focused
	 * button of a game) is a shadow that is not moved, the frame grown by the spread. A widget draws only inside
	 * itself, so the style keeps room for them in the margin.
	 * @param radius the corner radius of the box
	 */
	protected void drawShadow(final BorderRadius radius) {
		drawShadowAndGlow(this.vectorialDraw, this.overPositionStart, this.overPositionStop, radius.getMax(),
				this.shapeOutline);
	}

	/**
	 * Draw the shadow and the glow of the style in the current state around a frame (see
	 * {@link #drawShadow(BorderRadius)}); a widget whose frame is not its own box (a dialog) gives it here, with the
	 * layer to draw it on.
	 * @param target the layer to draw it on
	 * @param start the bottom left of the frame, in the widget
	 * @param stop the top right of the frame, in the widget
	 * @param radius the largest corner radius of the frame, pixels
	 * @return whether something was drawn
	 */
	protected boolean drawShadowAndGlow(final CompositingGC target, final Vector2f start, final Vector2f stop,
			final float radius) {
		return drawShadowAndGlow(target, start, stop, radius, null);
	}

	/** The shadow and the glow of a frame, along its contour when it has a shape (null: the rounded rectangle). */
	private boolean drawShadowAndGlow(final CompositingGC target, final Vector2f start, final Vector2f stop,
			final float radius, final float[] outline) {
		boolean drawn = false;
		final Color color = Style.toColor(themeValue("shadow-color"));
		if (color != null && color.a() > 0.0f) {
			final float blur = px(themeNumber("shadow-blur", 0.0f));
			final Vector2f offset = shadowOffset(themeValue("shadow-offset"));
			// y goes up: an offset down is a smaller y
			final Vector2f move = new Vector2f(px(offset.x()), -px(offset.y()));
			if (outline != null) {
				target.shapeShadow(moved(outline, move), 0.0f, blur, color);
			} else {
				target.shadow(start.add(move), stop.add(move), radius, blur, color);
			}
			drawn = true;
		}
		final Color glow = Style.toColor(themeValue("glow-color"));
		if (glow != null && glow.a() > 0.0f) {
			final float blur = px(themeNumber("glow-blur", 0.0f));
			final float spread = px(themeNumber("glow-spread", 0.0f));
			if (outline != null) {
				target.shapeShadow(outline, spread, blur, glow);
			} else {
				target.shadow(start.less(spread, spread), stop.add(spread, spread), radius + spread, blur, glow);
			}
			drawn = true;
		}
		return drawn;
	}

	/** A contour moved by a vector. */
	private static float[] moved(final float[] outline, final Vector2f move) {
		final float[] out = outline.clone();
		for (int iii = 0; iii + 1 < out.length; iii += 2) {
			out[iii] += move.x();
			out[iii + 1] += move.y();
		}
		return out;
	}

	/** The offset of a shadow: a number moves it down, a list {@code [x, y]} right and down. */
	protected static Vector2f shadowOffset(final Object value) {
		if (value instanceof final Float down) {
			return new Vector2f(0.0f, down);
		}
		if (value instanceof final List<?> list && list.size() == 1 && list.get(0) instanceof final Float down) {
			return new Vector2f(0.0f, down);
		}
		if (value instanceof final List<?> list && list.size() == 2 && list.get(0) instanceof final Float right
				&& list.get(1) instanceof final Float down) {
			return new Vector2f(right, down);
		}
		return Vector2f.ZERO;
	}

	/** The outline offset of a box follows a transition between two states, as its other keys. */
	@Override
	float outlineOffset(final Style style, final int state) {
		return themeNumber("outline-offset", 0.0f);
	}

	/** The ring lies around the frame: the margin between the frame and the widget's edges takes it first. */
	@Override
	protected float focusRingOverflow() {
		final float ring = super.focusRingOverflow();
		if (ring <= 0.0f) {
			return 0.0f;
		}
		final float room = Math.min(Math.min(this.overPositionStart.x(), this.overPositionStart.y()),
				Math.min(this.size.x() - this.overPositionStop.x(), this.size.y() - this.overPositionStop.y()));
		return Math.max(0.0f, ring - Math.max(0.0f, room));
	}

	/**
	 * The corners of a ring drawn {@code offset} pixels out of a frame: a round corner grows by
	 * the offset (the ring follows it), a square one stays square (the side of an entry joined
	 * to its step buttons).
	 * @param radius the corners of the frame
	 * @param offset how far out the ring lies
	 * @return the corners of the ring
	 */
	static BorderRadius ringRadius(final BorderRadius radius, final float offset) {
		if (offset == 0.0f) {
			return radius;
		}
		return new BorderRadius(growCorner(radius.topLeft(), offset), growCorner(radius.topRight(), offset),
				growCorner(radius.bottomRight(), offset), growCorner(radius.bottomLeft(), offset));
	}

	private static float growCorner(final float corner, final float offset) {
		return corner <= 0.0f ? 0.0f : Math.max(0.0f, corner + offset);
	}

	/** The ring of the focus is drawn around a group this box belongs to ({@link InputGroup}): none of its own. */
	private boolean ringByGroup = false;

	/**
	 * A group that draws one focus ring around its parts takes the ring of this box away.
	 * @param byGroup true when the group draws the ring
	 */
	void setRingByGroup(final boolean byGroup) {
		if (this.ringByGroup != byGroup) {
			this.ringByGroup = byGroup;
			requestRedraw();
		}
	}

	/**
	 * Draw the outline of the style in the current state ({@code outline-width}
	 * and {@code outline-color}, the focus ring of the themes). It lies inside
	 * the box frame, unless {@code outline-offset} moves it out by that many
	 * pixels (into the margin, which must leave room for it). A box whose border
	 * color the application set owns its frame: no outline of the theme. A box without image draws it on its main
	 * layer; a box with images on the layer over them, so the ring stays on top. While the focus ring of the keyboard
	 * shows, the outline is that ring: it is drawn on the ring layer, over the whole layer of the window
	 * ({@link #onRegenerateFocusRing(CompositingGC)}).
	 * @param target the layer to draw it on
	 * @param radius the corner radius of the box
	 */
	protected void drawOutline(final CompositingGC target, final BorderRadius radius) {
		if (isFocusRingShown()) {
			return;
		}
		addOutline(target, radius);
	}

	/** The outline of the box is the focus ring of the keyboard while it shows. */
	@Override
	protected void onRegenerateFocusRing(final CompositingGC target) {
		addOutline(target, getCornerRadiusPx());
	}

	/** The outline of the style in the current state on a layer (see {@link #drawOutline(CompositingGC, BorderRadius)}). */
	private void addOutline(final CompositingGC target, final BorderRadius radius) {
		if (Unset.isSet(this.propertyBorderColor) || this.ringByGroup) {
			// in a group the group draws the ring, the focused one and the invalid one (InputGroup.ringState)
			return;
		}
		final float width = px(themeNumber("outline-width", 0.0f));
		final Color color = Style.toColor(themeValue("outline-color"));
		if (width <= 0.0f || color == null || color.a() <= 0.0f) {
			return;
		}
		final float offset = px(outlineOffset());
		if (this.shapeOutline != null) {
			target.setPaintStrokeColor(color);
			target.shapeRing(this.shapeOutline, offset, width);
			return;
		}
		final BorderRadius ringRadius = ringRadius(radius, offset);
		target.setPaintFillColor(Color.NONE);
		target.setPaintStrokeColor(color);
		final Vector2f ringStart = this.overPositionStart.less(offset, offset);
		target.addRectangle(ringStart, this.overPositionStop.add(offset, offset).less(ringStart), new Insets(width), ringRadius);
	}

	// ========================================================================
	// Images of the theme (border-image, background-image)
	// ========================================================================

	/** The layer of the background image, made when a style first gives one. */
	private CompositingTextured backgroundImageDraw = null;
	/** The layer of the frame cut in nine, made when a style first gives one. */
	private CompositingTextured borderImageDraw = null;
	/** The plain border and the outline over the images, made with them. */
	private CompositingGC overImagesDraw = null;

	/**
	 * The frame cut in nine of the style in the current state: {@code border-image} and its longhands, layer by layer
	 * as the CSS cascade ({@link BorderImage#cascade}).
	 * @return the frame, null for none
	 */
	protected BorderImage getBorderImage() {
		final BorderImage out = BorderImage.cascade(getStyle().layers(getStyleState()));
		return out.isDrawn() ? out : null;
	}

	/**
	 * The background image of the style in the current state ({@code background-image}, {@code background-size},
	 * {@code background-repeat}, {@code background-position}). These four keys are independent (there is no shorthand
	 * here), so each is resolved alone in the state, as in CSS.
	 * @return the image, null for none
	 */
	protected BackgroundImage getBackgroundImage() {
		final Style style = getStyle();
		final int state = getStyleState();
		BackgroundImage out = BackgroundImage.EMPTY;
		for (final String key : BackgroundImage.KEYS) {
			if (style.get(key, state) instanceof final BackgroundImage part) {
				out = out.over(part);
			}
		}
		return out.isDrawn() ? out : null;
	}

	/**
	 * Draw the images of the style, when it has some: the fill (color, gradient) on the main layer, the background
	 * image over it clipped by the same contour, the frame cut in nine (in place of the plain border, as CSS), then the
	 * plain border and the outline over them. A box without image keeps its single layer (the layers of the images are
	 * released).
	 * @param radius the corner radius of the box
	 * @return false when the style has no image: nothing was drawn
	 */
	private boolean drawImages(final BorderRadius radius) {
		final BorderImage borderImage = getBorderImage();
		final BackgroundImage backgroundImage = getBackgroundImage();
		if (borderImage == null && backgroundImage == null) {
			releaseImageLayers();
			return false;
		}
		final boolean nearest = Boolean.TRUE.equals(getStyle().get(Theme.IMAGE_RENDERING_KEY, getStyleState()));
		final Vector2f start = this.overPositionStart;
		final Vector2f stop = this.overPositionStop;
		final Vector2f size = stop.less(start);
		final Insets border = getBorderWidthPx();
		if (borderImage != null) {
			this.vectorialDraw.setPaintStrokeColor(Color.NONE);
			this.vectorialDraw.setPaintStrokeGradient(null);
		}
		final boolean hardEdge = this.vectorialDraw.borderHidesFill(border);
		this.vectorialDraw.addFill(start, size, border, radius, this.shapeOutline, hardEdge);
		if (backgroundImage != null) {
			if (this.backgroundImageDraw == null) {
				this.backgroundImageDraw = new CompositingTextured();
			}
			this.backgroundImageDraw.clear();
			final ResourceThemeImage image = this.backgroundImageDraw.setImage(backgroundImage.source(), nearest,
					backgroundImage.tilesX() ? Wrap.REPEAT : Wrap.CLAMP_TO_BORDER,
					backgroundImage.tilesY() ? Wrap.REPEAT : Wrap.CLAMP_TO_BORDER);
			if (image != null) {
				final float[] tile = backgroundImage.tile(start.x(), start.y(), stop.x(), stop.y(), image.getImageWidth(),
						image.getImageHeight(), px(1.0f));
				this.backgroundImageDraw.addImageFill(start, size, border, radius, this.shapeOutline, hardEdge, tile, 1.0f);
			}
			this.backgroundImageDraw.flush();
		} else if (this.backgroundImageDraw != null) {
			this.backgroundImageDraw.release();
			this.backgroundImageDraw = null;
		}
		if (borderImage != null) {
			if (this.borderImageDraw == null) {
				this.borderImageDraw = new CompositingTextured();
			}
			this.borderImageDraw.clear();
			final ResourceThemeImage image = this.borderImageDraw.setImage(borderImage.source(), nearest, Wrap.CLAMP_TO_EDGE,
					Wrap.CLAMP_TO_EDGE);
			if (image != null) {
				for (final NineSlice.Quad quad : NineSlice.layout(start.x(), start.y(), stop.x(), stop.y(), image.getImageWidth(),
						image.getImageHeight(), borderImage.sliceOrZero(), px(borderImage.widthOrSlice()), borderImage.fillsMiddle(),
						borderImage.repeatXOrStretch(), borderImage.repeatYOrStretch(), nearest ? 0.0f : 0.5f)) {
					this.borderImageDraw.addQuad(quad, 1.0f);
				}
			}
			this.borderImageDraw.flush();
		} else if (this.borderImageDraw != null) {
			this.borderImageDraw.release();
			this.borderImageDraw = null;
		}
		if (this.overImagesDraw == null) {
			this.overImagesDraw = new CompositingGC();
		}
		this.overImagesDraw.clear();
		if (borderImage == null) {
			this.overImagesDraw.setPaintStrokeColor(getBorderColor());
			this.overImagesDraw.setPaintStrokeGradient(getBorderGradient());
			this.overImagesDraw.addBorder(start, size, border, radius, this.shapeOutline);
		}
		drawOutline(this.overImagesDraw, radius);
		this.overImagesDraw.flush();
		return true;
	}

	/** Release the layers of the images (a style that has none any more). */
	private void releaseImageLayers() {
		if (this.backgroundImageDraw != null) {
			this.backgroundImageDraw.release();
			this.backgroundImageDraw = null;
		}
		if (this.borderImageDraw != null) {
			this.borderImageDraw.release();
			this.borderImageDraw = null;
		}
		if (this.overImagesDraw != null) {
			this.overImagesDraw.release();
			this.overImagesDraw = null;
		}
	}

	@Override
	protected void onDraw() {
		onDrawBox();
		// an image made in this frame is sent to the graphic card at the next update: one more frame draws it
		if ((this.backgroundImageDraw != null && this.backgroundImageDraw.isWaitingForImage())
				|| (this.borderImageDraw != null && this.borderImageDraw.isWaitingForImage())) {
			getWidgetManager().markDrawingIsNeeded();
		}
		super.onDraw();
	}

	/**
	 * Draw the box itself, under its content: its main layer (shadow, fill, border), then the layers of its images and
	 * what lies over them. A widget that draws over its box but under its content overrides it and calls it first.
	 */
	protected void onDrawBox() {
		if (this.vectorialDraw != null) {
			this.vectorialDraw.draw(true);
		}
		if (this.backgroundImageDraw != null) {
			this.backgroundImageDraw.draw(true);
		}
		if (this.borderImageDraw != null) {
			this.borderImageDraw.draw(true);
		}
		if (this.overImagesDraw != null) {
			this.overImagesDraw.draw(true);
		}
	}

	// ========================================================================
	// Fluent API methods
	// ========================================================================

	/**
	 * Fluent method to set the same border width on the four sides, in logical pixels.
	 * @param width the border width
	 * @return this widget for chaining
	 */
	public AbstractBox borderWidth(final float width) {
		setBorderWidth(new Insets(width, width, width, width));
		return this;
	}

	/**
	 * Fluent method to set the border color.
	 * @param color the border color
	 * @return this widget for chaining
	 */
	public AbstractBox borderColor(final Color color) {
		setBorderColor(color);
		return this;
	}

	/**
	 * Fluent method to set the background color.
	 * @param color the background color
	 * @return this widget for chaining
	 */
	public AbstractBox background(final Color color) {
		setBackground(color);
		return this;
	}

	/**
	 * Fluent method to set the transition between the states, in the syntax of CSS ({@link #setTransition(String)}):
	 * {@code button.transition("background 500ms ease-out")}.
	 * @param css the transition, null to take the style's again
	 * @return this widget for chaining
	 */
	public AbstractBox transition(final String css) {
		setTransition(css);
		return this;
	}

	// The values given here win over the theme (setXxx(null) gives a property back to the theme).

	/**
	 * Fluent method to set the border width and color.
	 * @param width the border width in logical pixels
	 * @param color the border color
	 * @return this widget for chaining
	 */
	public AbstractBox border(final float width, final Color color) {
		setBorderWidth(new Insets(width, width, width, width));
		setBorderColor(color);
		return this;
	}

	/**
	 * Fluent method to set the corner radius, in logical pixels: one value for the four corners, or four (top left,
	 * top right, bottom right, bottom left).
	 * @param radius the radius of the corners
	 * @return this widget for chaining
	 */
	public AbstractBox cornerRadius(final float... radius) {
		if (radius.length == 1) {
			setCornerRadius(new BorderRadius(radius[0], radius[0], radius[0], radius[0]));
		} else if (radius.length == 4) {
			setCornerRadius(new BorderRadius(radius[0], radius[1], radius[2], radius[3]));
		} else {
			throw new IllegalArgumentException("cornerRadius takes one value or four, not " + radius.length);
		}
		return this;
	}

	/**
	 * Fluent method to set the same padding on the four sides.
	 * @param padding the padding in logical pixels
	 * @return this widget for chaining
	 */
	public AbstractBox padding(final float padding) {
		setPadding(new Insets(padding, padding, padding, padding));
		return this;
	}

	/**
	 * Fluent method to set the padding.
	 * @param vertical the top and bottom padding in logical pixels
	 * @param horizontal the left and right padding in logical pixels
	 * @return this widget for chaining
	 */
	public AbstractBox padding(final float vertical, final float horizontal) {
		setPadding(new Insets(vertical, horizontal, vertical, horizontal));
		return this;
	}

	/**
	 * Fluent method to set the padding of each side.
	 * @param top the top padding in logical pixels
	 * @param right the right padding in logical pixels
	 * @param bottom the bottom padding in logical pixels
	 * @param left the left padding in logical pixels
	 * @return this widget for chaining
	 */
	public AbstractBox padding(final float top, final float right, final float bottom, final float left) {
		setPadding(new Insets(top, right, bottom, left));
		return this;
	}

	/**
	 * Fluent method to set the same margin on the four sides.
	 * @param margin the margin in logical pixels
	 * @return this widget for chaining
	 */
	public AbstractBox margin(final float margin) {
		setMargin(new Insets(margin, margin, margin, margin));
		return this;
	}

	/**
	 * Fluent method to set the margin.
	 * @param vertical the top and bottom margin in logical pixels
	 * @param horizontal the left and right margin in logical pixels
	 * @return this widget for chaining
	 */
	public AbstractBox margin(final float vertical, final float horizontal) {
		setMargin(new Insets(vertical, horizontal, vertical, horizontal));
		return this;
	}

	/**
	 * Fluent method to set the margin of each side.
	 * @param top the top margin in logical pixels
	 * @param right the right margin in logical pixels
	 * @param bottom the bottom margin in logical pixels
	 * @param left the left margin in logical pixels
	 * @return this widget for chaining
	 */
	public AbstractBox margin(final float top, final float right, final float bottom, final float left) {
		setMargin(new Insets(top, right, bottom, left));
		return this;
	}
}
