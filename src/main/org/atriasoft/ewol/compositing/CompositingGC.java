/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CompositingGC extends CompositingDrawing {
	private static final Logger LOGGER = LoggerFactory.getLogger(CompositingGC.class);

	/** A plain fill color; it takes the place of a fill gradient. */
	@Override
	public void setPaintFillColor(final Color color) {
		setColor(color);
		this.fillGradient = null;
	}

	/** A plain stroke color; it takes the place of a stroke gradient. */
	@Override
	public void setPaintStrokeColor(final Color color) {
		setColorBg(color);
		this.strokeGradient = null;
	}

	/**
	 * Fill the next rectangles with a gradient over each of them (null: the fill color again).
	 * @param gradient the gradient
	 */
	public void setPaintFillGradient(final Gradient gradient) {
		setFillGradient(gradient);
	}

	/**
	 * Draw the stroke of the next rectangles with a gradient over each of them (null: the stroke color again).
	 * @param gradient the gradient
	 */
	public void setPaintStrokeGradient(final Gradient gradient) {
		setStrokeGradient(gradient);
	}

	/** Whether a fill shows: a gradient, or a color not transparent. */
	private boolean hasFill() {
		return this.fillGradient != null || this.color.a() != 0;
	}
	
	float strokeSize = 0;
	
	@Override
	public void setPaintStrokeWidth(final float width) {
		this.strokeSize = width;
	}

	@Override
	public void addLine(final Vector2f startPos, final Vector2f stopPos) {
		setPos(startPos);
		lineTo(stopPos);
	}

	/**
	 * A rectangle: filled with the fill color, its stroke (the stroke width, in the stroke color) inside it, along its
	 * four sides: what is drawn stays within position .. position + size, like the other addRectangle.
	 */
	@Override
	public void addRectangle(final Vector2f position, final Vector2f size) {
		if (this.fillGradient != null || this.strokeGradient != null) {
			// the gradients are drawn by the rounded shapes, here with square corners
			addRectangle(position, size, new Insets(this.strokeSize), BorderRadius.ZERO);
			return;
		}
		setPos(position);
		if (this.color.a() != 0) {
			rectangle(position.add(size));
		}
		if (this.strokeSize > 0) {
			// rectangleBorder centers its band on the line it is given: half a stroke inside the sides
			final float half = this.strokeSize * 0.5f;
			setPos(position.add(half, half));
			rectangleBorder(position.add(size).less(half, half), this.strokeSize);
		}
	}

	/**
	 * A rectangle with rounded corners (roundedCorner.x() is the radius, null or 0 for square corners): its stroke is
	 * inside it, along the sides and around the corners, as for {@link #addRectangle(Vector2f, Vector2f)}.
	 */
	@Override
	public void addRectangle(final Vector2f position, final Vector2f size, final Vector2f roundedCorner) {
		if (roundedCorner == null || roundedCorner.x() <= 0) {
			addRectangle(position, size);
		} else {
			setPos(position);
			final boolean hasBorder = this.strokeSize > 0;
			final Insets band = new Insets(this.strokeSize);
			if (hasFill()) {
				rectangleRadius(position.add(size), band, new BorderRadius(roundedCorner.x()),
						!hidesFillEdge(hasBorder, band));
			}
			if (hasBorder) {
				setPos(position);
				rectangleBorderRadius(position.add(size), this.strokeSize, roundedCorner.x());
			}
		}
	}

	/**
	 * A rectangle (position and size, as the two others) with a border width per side and a radius per corner: the
	 * border is inside it.
	 */
	@Override
	public void addRectangle(final Vector2f position, final Vector2f size, final Insets thickness, final BorderRadius radius) {
		final Vector2f positionStop = position.add(size);
		setPos(position);
		final boolean hasBorder = !thickness.isZero();
		if (hasFill()) {
			rectangleRadius(positionStop, thickness, radius, !hidesFillEdge(hasBorder, thickness));
		}
		if (hasBorder) {
			rectangleBorderRadius(positionStop, thickness, radius);
		}
	}

	/**
	 * A box of a shape ({@link BoxShape}): filled, its border (a width per side) inside its contour, as
	 * {@link #addRectangle(Vector2f, Vector2f, Insets, BorderRadius)} draws a rectangle; a plain shape (none, or round
	 * corners) is that rectangle.
	 * @param position the bottom left of the box
	 * @param size the size of the box (the box of the gradients)
	 * @param thickness the width of the border on each side
	 * @param radius the radius of the corners (the size of a corner shape)
	 * @param shape the shape, null for a rectangle
	 * @param scale the pixels of the screen of one pixel of the shape (the UI scale)
	 * @return the contour drawn ({@link BoxShape#outline}), null for a plain rectangle
	 */
	public float[] addShape(final Vector2f position, final Vector2f size, final Insets thickness, final BorderRadius radius,
			final BoxShape shape, final float scale) {
		if (shape == null || shape.isPlain()) {
			addRectangle(position, size, thickness, radius);
			return null;
		}
		final Vector2f stop = position.add(size);
		final float[] box = { position.x(), position.y(), stop.x(), stop.y() };
		final float[] outline = shape.outline(box[0], box[1], box[2], box[3], radius, scale);
		addShape(outline, box, thickness);
		return outline;
	}

	/**
	 * A contour ({@link BoxShape#outline}) filled, its border (a width per side) inside it.
	 * @param outline x, y of each point, counter-clockwise
	 * @param box the box of the gradients: x0, y0, x1, y1
	 * @param thickness the width of the border on each side
	 */
	public void addShape(final float[] outline, final float[] box, final Insets thickness) {
		final boolean hasBorder = !thickness.isZero();
		if (hasFill()) {
			if (hidesFillEdge(hasBorder, thickness)) {
				// a hard edge in the middle of the border, which hides it
				shapeFill(ShapeGeometry.inset(outline, thickness.left() * 0.5f, thickness.right() * 0.5f,
						thickness.bottom() * 0.5f, thickness.top() * 0.5f, SHAPE_INSET_LIMIT), box, this.color, this.fillGradient,
						false);
			} else {
				shapeFill(outline, box, this.color, this.fillGradient, true);
			}
		}
		if (hasBorder) {
			shapeBand(outline, ShapeGeometry.inset(outline, thickness.left(), thickness.right(), thickness.bottom(),
					thickness.top(), SHAPE_INSET_LIMIT), box, this.colorBg, this.strokeGradient);
		}
	}

	/**
	 * The fill of a box alone, in the fill color or gradient: what {@link #addShape(float[], float[], Insets)} and
	 * {@link #addRectangle(Vector2f, Vector2f, Insets, BorderRadius)} draw under their border, for a box whose border is
	 * drawn later, over a layer between them (an image).
	 * @param position the bottom left of the box
	 * @param size the size of the box
	 * @param thickness the width of the border on each side
	 * @param radius the radius of the corners (for a rectangle)
	 * @param outline the contour of the shape, null for a rectangle
	 * @param hardEdge true to stop the fill in the middle of the border ({@link #borderHidesFill(Insets)}), false for
	 *     the whole box, its edge fading over one pixel
	 */
	public void addFill(final Vector2f position, final Vector2f size, final Insets thickness, final BorderRadius radius,
			final float[] outline, final boolean hardEdge) {
		if (!hasFill()) {
			return;
		}
		final Vector2f stop = position.add(size);
		if (outline != null) {
			final float[] box = { position.x(), position.y(), stop.x(), stop.y() };
			if (hardEdge) {
				shapeFill(ShapeGeometry.inset(outline, thickness.left() * 0.5f, thickness.right() * 0.5f,
						thickness.bottom() * 0.5f, thickness.top() * 0.5f, SHAPE_INSET_LIMIT), box, this.color, this.fillGradient,
						false);
			} else {
				shapeFill(outline, box, this.color, this.fillGradient, true);
			}
		} else {
			setPos(position);
			rectangleRadius(stop, thickness, radius, !hardEdge);
		}
	}

	/**
	 * The border of a box alone, in the stroke color or gradient (the other half of
	 * {@link #addFill(Vector2f, Vector2f, Insets, BorderRadius, float[], boolean)}).
	 * @param position the bottom left of the box
	 * @param size the size of the box
	 * @param thickness the width of the border on each side
	 * @param radius the radius of the corners (for a rectangle)
	 * @param outline the contour of the shape, null for a rectangle
	 */
	public void addBorder(final Vector2f position, final Vector2f size, final Insets thickness, final BorderRadius radius,
			final float[] outline) {
		if (thickness.isZero()) {
			return;
		}
		final Vector2f stop = position.add(size);
		if (outline != null) {
			final float[] box = { position.x(), position.y(), stop.x(), stop.y() };
			shapeBand(outline, ShapeGeometry.inset(outline, thickness.left(), thickness.right(), thickness.bottom(),
					thickness.top(), SHAPE_INSET_LIMIT), box, this.colorBg, this.strokeGradient);
		} else {
			setPos(position);
			rectangleBorderRadius(stop, thickness, radius);
		}
	}

	/**
	 * Whether a border of this width in the current stroke color or gradient hides the edge of the fill under it.
	 * @param thickness the width of the border on each side
	 * @return true when the fill may stop in its middle
	 */
	public boolean borderHidesFill(final Insets thickness) {
		return hidesFillEdge(!thickness.isZero(), thickness);
	}

	/** The longest move of a point of a contour inside a border, in widths of the border (a sharp point is blunted). */
	private static final float SHAPE_INSET_LIMIT = 4.0f;

	/**
	 * An opaque border of one pixel at least on every side hides the edge of the fill: the fill then stops, hard, in
	 * the middle of the border, and the border fades over it on its inner side. Under a translucent, thinner or partial
	 * border the whole fill shows, its edge fading too ({@link CompositingDrawing#borderHidesFillEdge}).
	 */
	private boolean hidesFillEdge(final boolean hasBorder, final Insets band) {
		final float alpha = this.strokeGradient != null ? this.strokeGradient.minAlpha() : this.colorBg.a();
		return hasBorder && borderHidesFillEdge(band, alpha);
	}

	@Override
	public void addCircle(final Vector2f position, final float radius) {
		setPos(position);
		circle(radius);
		
	}

	@Override
	public void addEllipse(final Vector2f center, final Vector2f radius) {
		// TODO Auto-generated method stub
		
	}
}