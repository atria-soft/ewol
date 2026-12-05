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

	@Override
	public void setPaintFillColor(final Color color) {
		setColor(color);
	}

	@Override
	public void setPaintStrokeColor(final Color color) {
		setColorBg(color);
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
			if (this.color.a() != 0) {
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
		if (this.color.a() != 0) {
			rectangleRadius(positionStop, thickness, radius, !hidesFillEdge(hasBorder, thickness));
		}
		if (hasBorder) {
			rectangleBorderRadius(positionStop, thickness, radius);
		}
	}

	/**
	 * An opaque border of one pixel at least on every side hides the edge of the fill: the fill then stops, hard, in
	 * the middle of the border, and the border fades over it on its inner side. Under a translucent, thinner or partial
	 * border the whole fill shows, its edge fading too ({@link CompositingDrawing#borderHidesFillEdge}).
	 */
	private boolean hidesFillEdge(final boolean hasBorder, final Insets band) {
		return hasBorder && borderHidesFillEdge(band, this.colorBg.a());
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