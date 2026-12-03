package org.atriasoft.ewol.widget;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.DimensionBorderRadius;
import org.atriasoft.etk.DimensionInsets;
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

	protected DimensionInsets propertyBorderWidth = Unset.INSETS;

	/**
	 * The border width: the one set on the box, else the style's {@code border-width}.
	 * @return the width
	 */
	@JsonProperty("border-width")
	@JacksonXmlProperty(isAttribute = true, localName = "border-width")
	public DimensionInsets getPropertyBorderWidth() {
		return resolveInsets(this.propertyBorderWidth, "border-width");
	}

	/**
	 * Set the border width; it wins over the theme.
	 * @param propertyBorder the width, null to take the theme's again
	 */
	public void setPropertyBorderWidth(final DimensionInsets propertyBorder) {
		final DimensionInsets next = propertyBorder == null ? Unset.INSETS : propertyBorder;
		if (sameSetting(this.propertyBorderWidth, next)) {
			return;
		}
		this.propertyBorderWidth = next;
		markToRedraw();
		requestUpdateSize();
	}

	protected DimensionBorderRadius propertyBorderRadius = Unset.RADIUS;

	/**
	 * The corner radius: the one set on the box, else the style's {@code border-radius}.
	 * @return the radius
	 */
	@JsonProperty("border-radius")
	@JacksonXmlProperty(isAttribute = true, localName = "border-radius")
	public DimensionBorderRadius getPropertyBorderRadius() {
		if (Unset.isSet(this.propertyBorderRadius)) {
			return this.propertyBorderRadius;
		}
		return getStyle().radius("border-radius", StyleState.NORMAL, DimensionBorderRadius.ZERO);
	}

	/**
	 * Set the corner radius; it wins over the theme.
	 * @param propertyBorderRadius the radius, null to take the theme's again
	 */
	public void setPropertyBorderRadius(final DimensionBorderRadius propertyBorderRadius) {
		final DimensionBorderRadius next = propertyBorderRadius == null ? Unset.RADIUS : propertyBorderRadius;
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
	public Color getPropertyBorderColor() {
		return resolveColor(this.propertyBorderColor, "border-color");
	}

	/**
	 * Set the border color; it wins over the theme in every state (and the box
	 * then draws no focus outline of the theme: it owns its frame).
	 * @param propertyBorderColor the color, null to take the theme's again
	 */
	public void setPropertyBorderColor(final Color propertyBorderColor) {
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
	public Color getPropertyColor() {
		return resolveColor(this.propertyColor, "background");
	}

	/**
	 * Set the background color; it wins over the theme in every state. The text
	 * and the icons inside it keep the theme's text color if it is readable on
	 * it, else take white or near-black (see {@link Widget#getInheritedTextColor()}).
	 * @param propertyColor the color, null to take the theme's again
	 */
	public void setPropertyColor(final Color propertyColor) {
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

	protected DimensionInsets propertyMargin = Unset.INSETS;

	/**
	 * The margin: the one set on the box, else the style's {@code margin}.
	 * @return the margin
	 */
	@JsonProperty("margin")
	@JacksonXmlProperty(isAttribute = true, localName = "margin")
	public DimensionInsets getPropertyMargin() {
		return resolveInsets(this.propertyMargin, "margin");
	}

	/**
	 * Set the margin; it wins over the theme.
	 * @param propertyMargin the margin, null to take the theme's again
	 */
	public void setPropertyMargin(final DimensionInsets propertyMargin) {
		final DimensionInsets next = propertyMargin == null ? Unset.INSETS : propertyMargin;
		if (sameSetting(this.propertyMargin, next)) {
			return;
		}
		this.propertyMargin = next;
		markToRedraw();
		requestUpdateSize();
	}

	protected DimensionInsets propertyPadding = Unset.INSETS;

	/**
	 * The padding: the one set on the box, else the style's {@code padding}.
	 * @return the padding
	 */
	@JsonProperty("padding")
	@JacksonXmlProperty(isAttribute = true, localName = "padding")
	public DimensionInsets getPropertyPadding() {
		return resolveInsets(this.propertyPadding, "padding");
	}

	/**
	 * Set the padding; it wins over the theme.
	 * @param propertyPadding the padding, null to take the theme's again
	 */
	public void setPropertyPadding(final DimensionInsets propertyPadding) {
		final DimensionInsets next = propertyPadding == null ? Unset.INSETS : propertyPadding;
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
	protected DimensionInsets resolveInsets(final DimensionInsets explicit, final String key) {
		if (Unset.isSet(explicit)) {
			return explicit;
		}
		return getStyle().insets(key, StyleState.NORMAL, DimensionInsets.ZERO);
	}

	protected void calculateMinMaxSizeChild(Vector2f childMinSize) {
		super.calculateMinMaxSize();
		childMinSize = this.minSize.max(childMinSize);
		final Insets borderSize = getPropertyBorderWidth().getPixel();
		final Insets padding = getPropertyPadding().getPixel();
		final Insets margin = getPropertyMargin().getPixel();
		
		final Vector2f calculatedBoxMinSize = childMinSize.add(margin.toVector2f()).add(padding.toVector2f())
				.add(borderSize.toVector2f());
		
		this.minSize = calculatedBoxMinSize;
		this.maxSize = Vector2f.max(this.minSize, this.propertyMaxSize.getPixel());
		markToRedraw();
	}
	
	@Override
	public void calculateMinMaxSize() {
		calculateMinMaxSizeChild(Vector2f.ZERO);
	}
	
	public Insets getBorderAggregation() {
		final Insets localPadding = getPropertyPadding().getPixel();
		final Insets localMargin = getPropertyMargin().getPixel();
		final Insets localBorderSize = getPropertyBorderWidth().getPixel();
		return localPadding.add(localMargin).add(localBorderSize);
	}
	
	public Insets getBorderInsideAggregation() {
		final Insets localPadding = getPropertyPadding().getPixel();
		final Insets localBorderSize = getPropertyBorderWidth().getPixel();
		return localPadding.add(localBorderSize);
	}

	@Override
	public void onChangeSize() {
		markToRedraw();
		if (this.propertyHide) {
			return;
		}
		final Insets offsetSubWidget = getBorderAggregation();
		Vector2f subWidgetSize = Vector2f.ZERO;
		if (this.subWidget != null) {
			subWidgetSize = this.subWidget.getCalculateMinSize();
			if (this.subWidget.canExpand().x() && this.propertyFill.x()) {
				subWidgetSize = subWidgetSize.withX(this.size.x());
			} else {
				subWidgetSize = subWidgetSize.withX(this.minSize.x());
			}
			if (this.subWidget.canExpand().y() && this.propertyFill.y()) {
				subWidgetSize = subWidgetSize.withY(this.size.y());
			} else {
				subWidgetSize = subWidgetSize.withY(this.minSize.y());
			}
		} else {
			if (canExpand().x() && this.propertyFill.x()) {
				subWidgetSize = subWidgetSize.withX(this.size.x());
			} else {
				subWidgetSize = subWidgetSize.withX(this.minSize.x());
			}
			if (canExpand().y() && this.propertyFill.y()) {
				subWidgetSize = subWidgetSize.withY(this.size.y());
			} else {
				subWidgetSize = subWidgetSize.withY(this.minSize.y());
			}
		}
		subWidgetSize = subWidgetSize.less(offsetSubWidget.toVector2f());
		subWidgetSize = subWidgetSize.clipInteger();

		final Vector2f freeSizeWithoutWidget = this.size.less(offsetSubWidget.toVector2f()).less(subWidgetSize);
		this.insidePositionStart = this.origin.add(this.propertyGravity.gravityGenerateDelta(freeSizeWithoutWidget));
		this.insidePositionStart = this.insidePositionStart.add(offsetSubWidget.getOrigin());
		this.insidePositionStart = this.insidePositionStart.clipInteger();
		this.insidePositionStop = this.insidePositionStart.add(subWidgetSize);
		
		if (this.subWidget != null) {
			this.subWidget.setOrigin(this.insidePositionStart);
			this.subWidget.setSize(subWidgetSize);
			this.subWidget.onChangeSize();
		}
	}

	protected Vector2f calculateOriginRendering(final Vector2f renderSize) {
		return this.propertyGravity.gravityGenerateDelta(this.size.less(renderSize));
	}
	
	protected Vector2f calculateSizeRendering() {
		Vector2f tmpRenderSize = this.minSize;
		if (this.propertyFill.x()) {
			tmpRenderSize = tmpRenderSize.withX(this.size.x());
		}
		if (this.propertyFill.y()) {
			tmpRenderSize = tmpRenderSize.withY(this.size.y());
		}
		return tmpRenderSize;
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
		final Insets localMargin = getPropertyMargin().size();
		Vector2f renderSize = calculateSizeRendering();
		this.overPositionStart = calculateOriginRendering(renderSize);
		this.overPositionStart = this.overPositionStart.add(localMargin.getOrigin());
		renderSize = renderSize.less(localMargin.toVector2f());
		this.overPositionStart = this.overPositionStart.clipInteger();
		this.overPositionStop = this.overPositionStart.add(renderSize.clipInteger());
		final Insets offsetSubWidget = getBorderInsideAggregation();
		this.insidePositionStart = this.overPositionStart.add(offsetSubWidget.getOrigin());
		this.insidePositionStop = this.overPositionStop.less(offsetSubWidget.getEnd());

		// remove data of the previous composition:
		this.vectorialDraw.clear();
		final BorderRadius radius = getPropertyBorderRadius().getPixel();
		drawShadow(radius);
		this.vectorialDraw.setPaintFillColor(getPropertyColor());
		this.vectorialDraw.setPaintStrokeColor(getPropertyBorderColor());
		this.vectorialDraw.addRectangle(this.overPositionStart, this.overPositionStop,
				getPropertyBorderWidth().getPixel(), radius);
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
		final float blur = style.number("shadow-blur", state, 0.0f);
		final float offset = style.number("shadow-offset", state, 0.0f);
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
		final float width = style.number("outline-width", state, 0.0f);
		final Color color = style.color("outline-color", state);
		if (width <= 0.0f || color == null || color.a() <= 0.0f) {
			return;
		}
		final float offset = style.number("outline-offset", state, 0.0f);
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
		box.setPropertyStyle(PANEL_STYLE);
		if (child != null) {
			box.setSubWidget(child);
		}
		return box;
	}

	// ========================================================================
	// Fluent API methods
	// ========================================================================

	/**
	 * Fluent method to set border width.
	 * @param borderWidth the border width
	 * @return this box for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Box> T borderWidth(final DimensionInsets borderWidth) {
		setPropertyBorderWidth(borderWidth);
		return (T) this;
	}

	/**
	 * Fluent method to set border radius.
	 * @param borderRadius the border radius
	 * @return this box for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Box> T borderRadius(final DimensionBorderRadius borderRadius) {
		setPropertyBorderRadius(borderRadius);
		return (T) this;
	}

	/**
	 * Fluent method to set border color.
	 * @param color the border color
	 * @return this box for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Box> T borderColor(final Color color) {
		setPropertyBorderColor(color);
		return (T) this;
	}

	/**
	 * Fluent method to set background color.
	 * @param color the background color
	 * @return this box for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Box> T color(final Color color) {
		setPropertyColor(color);
		return (T) this;
	}

	/**
	 * Fluent method to set margin.
	 * @param margin the margin
	 * @return this box for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Box> T margin(final DimensionInsets margin) {
		setPropertyMargin(margin);
		return (T) this;
	}

	/**
	 * Fluent method to set padding.
	 * @param padding the padding
	 * @return this box for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Box> T padding(final DimensionInsets padding) {
		setPropertyPadding(padding);
		return (T) this;
	}

	// Pixel shortcuts: they go through the setters above, so a value given here wins over the
	// theme (and null-like "unset" is still done with the setPropertyXxx(null) setters).

	/**
	 * Fluent method to set the background color (same as {@link #color(Color)}).
	 * @param color the background color
	 * @return this box for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Box> T background(final Color color) {
		setPropertyColor(color);
		return (T) this;
	}

	/**
	 * Fluent method to set the border width and color.
	 * @param width the border width in pixels
	 * @param color the border color
	 * @return this box for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Box> T border(final float width, final Color color) {
		setPropertyBorderWidth(new DimensionInsets(width));
		setPropertyBorderColor(color);
		return (T) this;
	}

	/**
	 * Fluent method to set the corner radius.
	 * @param radius the radius in pixels
	 * @return this box for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Box> T radius(final float radius) {
		setPropertyBorderRadius(new DimensionBorderRadius(radius));
		return (T) this;
	}

	/**
	 * Fluent method to set the same padding on the four sides.
	 * @param padding the padding in pixels
	 * @return this box for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Box> T padding(final float padding) {
		setPropertyPadding(new DimensionInsets(padding));
		return (T) this;
	}

	/**
	 * Fluent method to set the padding.
	 * @param vertical the top and bottom padding in pixels
	 * @param horizontal the left and right padding in pixels
	 * @return this box for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Box> T padding(final float vertical, final float horizontal) {
		setPropertyPadding(new DimensionInsets(vertical, horizontal));
		return (T) this;
	}

	/**
	 * Fluent method to set the padding of each side.
	 * @param top the top padding in pixels
	 * @param right the right padding in pixels
	 * @param bottom the bottom padding in pixels
	 * @param left the left padding in pixels
	 * @return this box for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Box> T padding(final float top, final float right, final float bottom, final float left) {
		setPropertyPadding(new DimensionInsets(top, right, bottom, left));
		return (T) this;
	}

	/**
	 * Fluent method to set the same margin on the four sides.
	 * @param margin the margin in pixels
	 * @return this box for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Box> T margin(final float margin) {
		setPropertyMargin(new DimensionInsets(margin));
		return (T) this;
	}

	/**
	 * Fluent method to set the margin.
	 * @param vertical the top and bottom margin in pixels
	 * @param horizontal the left and right margin in pixels
	 * @return this box for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Box> T margin(final float vertical, final float horizontal) {
		setPropertyMargin(new DimensionInsets(vertical, horizontal));
		return (T) this;
	}

	/**
	 * Fluent method to set the margin of each side.
	 * @param top the top margin in pixels
	 * @param right the right margin in pixels
	 * @param bottom the bottom margin in pixels
	 * @param left the left margin in pixels
	 * @return this box for chaining
	 */
	@SuppressWarnings("unchecked")
	public <T extends Box> T margin(final float top, final float right, final float bottom, final float left) {
		setPropertyMargin(new DimensionInsets(top, right, bottom, left));
		return (T) this;
	}
}
