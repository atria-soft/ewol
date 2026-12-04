package org.atriasoft.ewol.widget;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventTime;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Unset;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Box extends SingleContainer {
	private static final Logger LOGGER = LoggerFactory.getLogger(Box.class);
	protected CompositingGC vectorialDraw = new CompositingGC();

	public static class BoxParameter {
		public Float margin;
		public Float padding;
		public Float borderWidth;
		public Float borderRadius;
		public String borderColor;
		public String color;
	}

	/**
	 * Periodic call to update grapgic display
	 * @param event Time generic event
	 */
	protected static void periodicCall(final Box self, final EventTime event) {
		LOGGER.trace("Periodic call on Entry({})", event);
		self.markToRedraw();
	}
	
	Vector2f overPositionStart = Vector2f.ZERO;
	Vector2f overPositionStop = Vector2f.ZERO;
	Vector2f insidePositionStart = Vector2f.ZERO;
	Vector2f insidePositionStop = Vector2f.ZERO;
	
	public boolean isInside(final Vector2f value) {
		return value.x() > this.overPositionStart.x() //
				&& value.y() > this.overPositionStart.y() //
				&& value.x() < this.overPositionStop.x() //
				&& value.y() < this.overPositionStop.y();
	}

	/**
	 * Constructor
	 */
	public Box() {}
	
	/**
	 * Constructor with his subWidget
	 */
	public Box(final Widget subWidget) {
		super(subWidget);
	}

	// Style properties: a field holds the value the application set, or an
	// Unset value (told by identity) while the theme's value is taken.

	protected Insets propertyBorderWidth = Unset.INSETS;

	/**
	 * The border width, in logical pixels: the one set on the box, else the style's {@code border-width}.
	 * @return the width of each side
	 */
	@JsonProperty("border-width")
	@JacksonXmlProperty(isAttribute = true, localName = "border-width")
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
		markToRedraw();
		requestUpdateSize();
	}

	protected BorderRadius propertyBorderRadius = Unset.RADIUS;

	/**
	 * The corner radius, in logical pixels: the one set on the box, else the style's {@code border-radius}.
	 * @return the radius of each corner
	 */
	@JsonProperty("border-radius")
	@JacksonXmlProperty(isAttribute = true, localName = "border-radius")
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
		markToRedraw();
	}

	protected Color propertyBorderColor = Unset.COLOR;

	/**
	 * The border color: the one set on the box, else the style's {@code border-color} in the current state.
	 * @return the color
	 */
	@JsonProperty("border-color")
	@JacksonXmlProperty(isAttribute = true, localName = "border-color")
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
		markToRedraw();
	}

	protected Color propertyColor = Unset.COLOR;

	/**
	 * The background color: the one set on the box, else the style's {@code background} in the current state.
	 * @return the color
	 */
	@JsonProperty("color")
	@JacksonXmlProperty(isAttribute = true, localName = "color")
	public Color getBackground() {
		return resolveColor(this.propertyColor, "background");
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
		markToRedrawTree();
	}

	@Override
	protected Color getAppBackgroundColor() {
		return Unset.isSet(this.propertyColor) && this.propertyColor.a() > 0.0f ? this.propertyColor : null;
	}

	@Override
	protected boolean hasThemeBackground(final int state) {
		return !Unset.isSet(this.propertyColor) && super.hasThemeBackground(state);
	}

	protected Insets propertyMargin = Unset.INSETS;

	/**
	 * The margin, in logical pixels: the one set on the box, else the style's {@code margin}.
	 * @return the margin of each side
	 */
	@JsonProperty("margin")
	@JacksonXmlProperty(isAttribute = true, localName = "margin")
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
		markToRedraw();
		requestUpdateSize();
	}

	protected Insets propertyPadding = Unset.INSETS;
	/** The least size of the inside, in logical pixels (see {@link #setLeastInside(float, float)}). */
	private Vector2f leastInside = Vector2f.ZERO;

	/**
	 * The padding, in logical pixels: the one set on the box, else the style's {@code padding}.
	 * @return the padding of each side
	 */
	@JsonProperty("padding")
	@JacksonXmlProperty(isAttribute = true, localName = "padding")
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
		markToRedraw();
		requestUpdateSize();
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
		return getStyle().color(key, getStyleState(), Color.NONE);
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
	protected void calculateMinMaxSizeChild(final Vector2f childMinSize) {
		super.calculateMinMaxSize();
		final Vector2f inside = this.minSize.max(childMinSize).max(px(this.leastInside));
		this.minSize = inside.add(getBorderAggregation().toVector2f());
		this.maxSize = Vector2f.MAX_VALUE;
		markToRedraw();
	}

	@Override
	public void calculateMinMaxSize() {
		calculateMinMaxSizeChild(Vector2f.ZERO);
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
		this.leastInside = new Vector2f(Math.max(0.0f, width), Math.max(0.0f, height));
		requestUpdateSize();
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
	public Alignment getChildAlign() {
		return getDefaultChildAlign();
	}

	@Override
	public void onChangeSize() {
		markToRedraw();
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
	public void onRegenerateDisplay() {
		// Always regenerate children first (they may need redraw even if we don't)
		super.regenerateDisplay();

		if (!needRedraw()) {
			return;
		}
		// Regenerate our own display (box background, border, etc.)
		regenerateDisplay();
	}

	@Override
	public void regenerateDisplay() {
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

		// remove data of the previous composition:
		this.vectorialDraw.clear();
		final BorderRadius radius = getCornerRadiusPx();
		drawShadow(radius);
		this.vectorialDraw.setPaintFillColor(getBackground());
		this.vectorialDraw.setPaintStrokeColor(getBorderColor());
		this.vectorialDraw.addRectangle(this.overPositionStart, this.overPositionStop,
				getBorderWidthPx(), radius);
		drawOutline(radius);
		this.vectorialDraw.flush();
	}
	
	/**
	 * Draw the shadow of the style in the current state under the box frame
	 * ({@code shadow-color}, {@code shadow-blur}, {@code shadow-offset}: the
	 * elevation of a popup, a dialog, a toast). It spreads around the frame by
	 * half the blur, and is moved down by the offset: a widget draws only inside
	 * itself, so the style keeps room for it in the margin.
	 * @param radius the corner radius of the box
	 */
	protected void drawShadow(final BorderRadius radius) {
		final Style style = getStyle();
		final int state = getStyleState();
		final Color color = style.color("shadow-color", state);
		if (color == null || color.a() <= 0.0f) {
			return;
		}
		final float blur = px(style.number("shadow-blur", state, 0.0f));
		final float offset = px(style.number("shadow-offset", state, 0.0f));
		this.vectorialDraw.shadow(this.overPositionStart.less(0, offset), this.overPositionStop.less(0, offset),
				radius.getMax(), blur, color);
	}

	/**
	 * The corners of a ring drawn {@code offset} pixels out of a frame: a round corner grows by
	 * the offset (the ring follows it), a square one stays square (the side of an entry joined
	 * to its step buttons).
	 * @param radius the corners of the frame
	 * @param offset how far out the ring lies
	 * @return the corners of the ring
	 */
	public static BorderRadius ringRadius(final BorderRadius radius, final float offset) {
		if (offset == 0.0f) {
			return radius;
		}
		return new BorderRadius(growCorner(radius.topLeft(), offset), growCorner(radius.topRight(), offset),
				growCorner(radius.bottomRight(), offset), growCorner(radius.bottomLeft(), offset));
	}

	private static float growCorner(final float corner, final float offset) {
		return corner <= 0.0f ? 0.0f : Math.max(0.0f, corner + offset);
	}

	/**
	 * Draw the outline of the style in the current state ({@code outline-width}
	 * and {@code outline-color}, the focus ring of the themes). It lies inside
	 * the box frame, unless {@code outline-offset} moves it out by that many
	 * pixels (into the margin, which must leave room for it). A box whose border
	 * color the application set owns its frame: no outline of the theme.
	 * @param radius the corner radius of the box
	 */
	protected void drawOutline(final BorderRadius radius) {
		if (Unset.isSet(this.propertyBorderColor)) {
			return;
		}
		final Style style = getStyle();
		final int state = getStyleState();
		final float width = px(style.number("outline-width", state, 0.0f));
		final Color color = style.color("outline-color", state);
		if (width <= 0.0f || color == null || color.a() <= 0.0f) {
			return;
		}
		final float offset = px(style.number("outline-offset", state, 0.0f));
		final BorderRadius ringRadius = ringRadius(radius, offset);
		this.vectorialDraw.setPaintFillColor(Color.NONE);
		this.vectorialDraw.setPaintStrokeColor(color);
		this.vectorialDraw.addRectangle(this.overPositionStart.less(offset, offset),
				this.overPositionStop.add(offset, offset), new Insets(width), ringRadius);
	}

	@Override
	protected void onDraw() {
		if (this.vectorialDraw != null) {
			this.vectorialDraw.draw(true);
		}
		super.onDraw();
	}

	/** The style of a card: a framed, rounded surface with room around its content. */
	public static final String PANEL_STYLE = "Panel";

	/**
	 * Create a panel (a card): a box in the theme's {@code Panel} style (surface, frame, radius and padding)
	 * around a child. Every value of it can still be set on the box, and wins over the theme.
	 * @param child the content, null for an empty panel
	 * @return a new Box
	 */
	public static Box panel(final Widget child) {
		final Box box = new Box();
		box.setStyleName(PANEL_STYLE);
		if (child != null) {
			box.setSubWidget(child);
		}
		return box;
	}

	// ========================================================================
	// Fluent API methods
	// ========================================================================

	/**
	 * Fluent method to set the same border width on the four sides, in logical pixels.
	 * @param width the border width
	 * @return this box for chaining
	 */
	public Box borderWidth(final float width) {
		setBorderWidth(new Insets(width, width, width, width));
		return this;
	}

	/**
	 * Fluent method to set the border color.
	 * @param color the border color
	 * @return this box for chaining
	 */
	public Box borderColor(final Color color) {
		setBorderColor(color);
		return this;
	}

	/**
	 * Fluent method to set the background color.
	 * @param color the background color
	 * @return this box for chaining
	 */
	public Box background(final Color color) {
		setBackground(color);
		return this;
	}

	// The values given here win over the theme (setXxx(null) gives a property back to the theme).

	/**
	 * Fluent method to set the border width and color.
	 * @param width the border width in logical pixels
	 * @param color the border color
	 * @return this box for chaining
	 */
	public Box border(final float width, final Color color) {
		setBorderWidth(new Insets(width, width, width, width));
		setBorderColor(color);
		return this;
	}

	/**
	 * Fluent method to set the corner radius, in logical pixels: one value for the four corners, or four (top left,
	 * top right, bottom right, bottom left).
	 * @param radius the radius of the corners
	 * @return this box for chaining
	 */
	public Box cornerRadius(final float... radius) {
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
	 * @return this box for chaining
	 */
	public Box padding(final float padding) {
		setPadding(new Insets(padding, padding, padding, padding));
		return this;
	}

	/**
	 * Fluent method to set the padding.
	 * @param vertical the top and bottom padding in logical pixels
	 * @param horizontal the left and right padding in logical pixels
	 * @return this box for chaining
	 */
	public Box padding(final float vertical, final float horizontal) {
		setPadding(new Insets(vertical, horizontal, vertical, horizontal));
		return this;
	}

	/**
	 * Fluent method to set the padding of each side.
	 * @param top the top padding in logical pixels
	 * @param right the right padding in logical pixels
	 * @param bottom the bottom padding in logical pixels
	 * @param left the left padding in logical pixels
	 * @return this box for chaining
	 */
	public Box padding(final float top, final float right, final float bottom, final float left) {
		setPadding(new Insets(top, right, bottom, left));
		return this;
	}

	/**
	 * Fluent method to set the same margin on the four sides.
	 * @param margin the margin in logical pixels
	 * @return this box for chaining
	 */
	public Box margin(final float margin) {
		setMargin(new Insets(margin, margin, margin, margin));
		return this;
	}

	/**
	 * Fluent method to set the margin.
	 * @param vertical the top and bottom margin in logical pixels
	 * @param horizontal the left and right margin in logical pixels
	 * @return this box for chaining
	 */
	public Box margin(final float vertical, final float horizontal) {
		setMargin(new Insets(vertical, horizontal, vertical, horizontal));
		return this;
	}

	/**
	 * Fluent method to set the margin of each side.
	 * @param top the top margin in logical pixels
	 * @param right the right margin in logical pixels
	 * @param bottom the bottom margin in logical pixels
	 * @param left the left margin in logical pixels
	 * @return this box for chaining
	 */
	public Box margin(final float top, final float right, final float bottom, final float left) {
		setMargin(new Insets(top, right, bottom, left));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from SingleContainer
	@Override
	public Box child(final Widget widget) {
		super.child(widget);
		return this;
	}

	// from Widget
	@Override
	public Box onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Box onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Box tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Box tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Box shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Box visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Box grow() {
		super.grow();
		return this;
	}

	@Override
	public Box grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Box stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Box stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Box align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Box minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Box minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Box minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Box maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Box maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Box maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Box width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Box height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Box widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Box heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Box clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Box clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Box focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Box tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Box style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Box disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
