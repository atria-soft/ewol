/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.render.UiShapes;
import org.atriasoft.ewol.resource.UiVertices;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public abstract class CompositingDrawing extends CompositingDraw {
	private static final Logger LOGGER = LoggerFactory.getLogger(CompositingDrawing.class);

	/** Anti-aliasing fringe width in pixels for smooth edges on curved shapes. */
	private static final float AA_FRINGE = 1.0f;
	/** Arc length in pixels over which the fringe ramps from 0 to full. Smaller radius → larger angle, larger radius → smaller angle. */
	private static final float AA_FRINGE_ARC_LENGTH = 8.0f;

	protected static int vboIdColor = 1;
	protected static int vboIdCoord = 0;
	protected boolean clippingEnable = false; // !< true if the clipping must be activated
	protected Vector3f clippingPosStart = Vector3f.ZERO; // !< Clipping start position
	protected Vector3f clippingPosStop = Vector3f.ZERO; // !< Clipping stop position
	protected Color color = Color.BLACK; // !< The text foreground color
	protected Color colorBg = Color.NONE; // !< The text background color
	protected final List<Color> outColors = new ArrayList<>();
	protected final List<Vector3f> outTriangles = new ArrayList<>();
	
	protected Vector3f position = new Vector3f(0, 0, 0); // !< The current position to draw
	
	protected float thickness = 0; // !< when drawing line and other things
	
	protected final Vector3f[] triangle = new Vector3f[3]; // !< Register every system with a combinaison of tiangle
	
	protected final Color[] tricolor = new Color[3]; // !< Register every the associated color foreground
	
	protected int triElement = 0; // !< special counter of the single dot generated
	/** The vertices drawn, kept in buffers of the render device from one frame to the next (positions and colours). */
	protected UiVertices vertices;
	
	// internal API for the generation abstraction of triangles
	/**
	 * Basic ructor
	 */
	public CompositingDrawing() {
		for (int iii = 0; iii < 3; iii++) {
			this.triangle[iii] = this.position;
			this.tricolor[iii] = this.color;
		}
		this.vertices = own(UiVertices.create("[VBO] of ewol::compositing::Area"));
	}
	
	/**
	 * add a point reference at the current position (this is a vertex
	 *        reference at the current position
	 */
	public void addVertex() {
		internalSetColor(this.color);
		setPoint(this.position);
	}
	
	/**
	 * draw a 2D circle with the specify rafdius parameter.
	 * @param radius Distence to the dorder
	 * @param angleStart start angle of this circle ([0..2PI] otherwise ==> disable)
	 * @param angleStop stop angle of this circle ([0..2PI] otherwise ==> disable)
	 */
	public void circle(final float radius) {
		circle(radius, 0);
	}
	
	public void circle(final float radius, final float angleStart) {
		circle(radius, angleStart, 2.0f * FMath.PI);
	}

	public void circleBorderRaw(
			final Vector3f centerPos,
			final float radius,
			final float thickness,
			final float angleStart,
			final float angleStop) {
		circleBorderRaw(centerPos, radius, thickness, thickness, angleStart, angleStop);
	}
	
	public void circleBorderRaw(
			final Vector3f centerPos,
			final float radius,
			float thicknessStart,
			float thicknessStop,
			final float angleStart,
			final float angleStop) {
		final Color opaqueColor = this.tricolor[0];
		resetCount();
		if (thicknessStart < 0.001 && thicknessStop < 0.001) {
			return;
		}
		if (radius < 0.001) {
			return;
		}
		if (thicknessStart > radius) {
			thicknessStart = radius;
		}
		if (thicknessStop > radius) {
			thicknessStop = radius;
		}
		int nbOccurrence = (int) (radius * 2);
		if (nbOccurrence < 20) {
			nbOccurrence = 20;
		}
		final Color fringeColor = withZeroAlpha(opaqueColor);
		for (int iii = 0; iii < nbOccurrence; iii++) {
			final float ratio = (float) iii / (float) nbOccurrence;
			final float thickness = thicknessStart + ((thicknessStop - thicknessStart) * ratio);
			final float angleOne = angleStart + (angleStop * ratio);
			final float angleTwo = angleStart + (angleStop * (iii + 1) / nbOccurrence);

			final float cosOne = FMath.cos(angleOne);
			final float sinOne = FMath.sin(angleOne);
			final float cosTwo = FMath.cos(angleTwo);
			final float sinTwo = FMath.sin(angleTwo);

			final float outerRadius = radius;
			final float innerRadius = radius - thickness;
			// Fringe ramps up from 0 at arc edges to full after a radius-dependent angle
			final float arcAngle = angleStop * ratio;
			final float arcAngleEnd = angleStop * (1.0f - ratio);
			final float minEdgeAngle = Math.min(arcAngle, arcAngleEnd);
			final float fringeAngle = AA_FRINGE_ARC_LENGTH / Math.max(1.0f, outerRadius);
			final float fringeScale = Math.min(1.0f, minEdgeAngle / fringeAngle);
			final float maxFringe = Math.min(AA_FRINGE, thickness * 0.4f);
			final float fringe = maxFringe * fringeScale;
			// Fringe extends outward from original border edges
			final float outerFringeRadius = outerRadius + fringe;
			final float innerFringeRadius = Math.max(0f, innerRadius - fringe);

			// Solid border quad at original size
			final Vector3f ext1 = new Vector3f(centerPos.x() + cosOne * outerRadius, centerPos.y() + sinOne * outerRadius, 0);
			final Vector3f ext2 = new Vector3f(centerPos.x() + cosTwo * outerRadius, centerPos.y() + sinTwo * outerRadius, 0);
			final Vector3f int1 = new Vector3f(centerPos.x() + cosOne * innerRadius, centerPos.y() + sinOne * innerRadius, 0);
			final Vector3f int2 = new Vector3f(centerPos.x() + cosTwo * innerRadius, centerPos.y() + sinTwo * innerRadius, 0);

			internalSetColor(opaqueColor);
			setPoint(int1);
			setPoint(ext1);
			setPoint(ext2);
			setPoint(ext2);
			setPoint(int2);
			setPoint(int1);

			if (fringe > 0.3f) {
				// Outer fringe: outer(opaque) → outerFringe(transparent)
				final Vector3f fExt1 = new Vector3f(centerPos.x() + cosOne * outerFringeRadius, centerPos.y() + sinOne * outerFringeRadius, 0);
				final Vector3f fExt2 = new Vector3f(centerPos.x() + cosTwo * outerFringeRadius, centerPos.y() + sinTwo * outerFringeRadius, 0);

				internalSetColor(opaqueColor);
				setPoint(ext1);
				internalSetColor(fringeColor);
				setPoint(fExt1);
				setPoint(fExt2);
				internalSetColor(fringeColor);
				setPoint(fExt2);
				internalSetColor(opaqueColor);
				setPoint(ext2);
				setPoint(ext1);

				// Inner fringe: inner(opaque) → innerFringe(transparent)
				final Vector3f fInt1 = new Vector3f(centerPos.x() + cosOne * innerFringeRadius, centerPos.y() + sinOne * innerFringeRadius, 0);
				final Vector3f fInt2 = new Vector3f(centerPos.x() + cosTwo * innerFringeRadius, centerPos.y() + sinTwo * innerFringeRadius, 0);

				internalSetColor(opaqueColor);
				setPoint(int1);
				internalSetColor(fringeColor);
				setPoint(fInt1);
				setPoint(fInt2);
				internalSetColor(fringeColor);
				setPoint(fInt2);
				internalSetColor(opaqueColor);
				setPoint(int2);
				setPoint(int1);
			}
		}
		internalSetColor(opaqueColor);
	}
	
	public void circleRaw(final Vector3f centerPos, final float radius, final float angleStart, final float angleStop) {
		circleRaw(centerPos, radius, radius, angleStart, angleStop, true);
	}

	public void circleRaw(
			final Vector3f centerPos,
			final float radiusStart,
			final float radiusStop,
			final float angleStart,
			final float angleStop) {
		circleRaw(centerPos, radiusStart, radiusStop, angleStart, angleStop, true);
	}

	private void circleRaw(
			final Vector3f centerPos,
			final float radiusStart,
			final float radiusStop,
			final float angleStart,
			final float angleStop,
			final boolean antiAlias) {
		if (radiusStart < 0.001 && radiusStop < 0.001) {
			return;
		}
		final Color opaqueColor = this.tricolor[0];
		resetCount();
		int nbOccurrence = (int) (FMath.max(radiusStart, radiusStop) * 2);
		if (nbOccurrence < 20) {
			nbOccurrence = 20;
		}
		final Color fringeColor = antiAlias ? withZeroAlpha(opaqueColor) : null;
		final float invertOccurrence = 1.0f / nbOccurrence;
		for (int iii = 0; iii < nbOccurrence; iii++) {
			final float ratio = (float) iii * invertOccurrence;
			final float radius = radiusStart + ((radiusStart - radiusStop) * iii * invertOccurrence);
			final float angleOne = angleStart + (angleStop * iii * invertOccurrence);
			final float angleTwo = angleStart + (angleStop * (iii + 1) * invertOccurrence);

			final float cosOne = FMath.cos(angleOne);
			final float sinOne = FMath.sin(angleOne);
			final float cosTwo = FMath.cos(angleTwo);
			final float sinTwo = FMath.sin(angleTwo);

			// Solid triangle at original radius
			internalSetColor(opaqueColor);
			setPoint(new Vector3f(centerPos.x(), centerPos.y(), 0));
			setPoint(new Vector3f(centerPos.x() + cosOne * radius, centerPos.y() + sinOne * radius, 0));
			setPoint(new Vector3f(centerPos.x() + cosTwo * radius, centerPos.y() + sinTwo * radius, 0));

			if (antiAlias) {
				// Fringe ramps up from 0 at arc edges to full after a radius-dependent angle
				final float arcAngle = angleStop * ratio;
				final float arcAngleEnd = angleStop * (1.0f - ratio);
				final float minEdgeAngle = Math.min(arcAngle, arcAngleEnd);
				final float fringeAngle = AA_FRINGE_ARC_LENGTH / Math.max(1.0f, radius);
				final float fringeScale = Math.min(1.0f, minEdgeAngle / fringeAngle);
				final float fringe = AA_FRINGE * fringeScale;

				if (fringe > 0.3f) {
					final float fringeRadius = radius + fringe;
					final Vector3f e1 = new Vector3f(centerPos.x() + cosOne * radius, centerPos.y() + sinOne * radius, 0);
					final Vector3f e2 = new Vector3f(centerPos.x() + cosTwo * radius, centerPos.y() + sinTwo * radius, 0);
					final Vector3f f1 = new Vector3f(centerPos.x() + cosOne * fringeRadius, centerPos.y() + sinOne * fringeRadius, 0);
					final Vector3f f2 = new Vector3f(centerPos.x() + cosTwo * fringeRadius, centerPos.y() + sinTwo * fringeRadius, 0);

					internalSetColor(opaqueColor);
					setPoint(e1);
					internalSetColor(fringeColor);
					setPoint(f1);
					setPoint(f2);
					internalSetColor(fringeColor);
					setPoint(f2);
					internalSetColor(opaqueColor);
					setPoint(e2);
					setPoint(e1);
				}
			}
		}
		internalSetColor(opaqueColor);
	}

	public void circle(float radius, final float angleStart, float angleStop) {
		resetCount();
		
		if (radius < 0) {
			radius *= -1;
		}
		angleStop = angleStop - angleStart;

		final boolean hasBorder = this.thickness != 0 && this.color.a() != 0;
		if (angleStop >= 2.0f * FMath.PI - 0.001f) {
			// A whole circle is a rounded rectangle whose corners meet: one contour, one ramp all around.
			final float x0 = this.position.x() - radius;
			final float y0 = this.position.y() - radius;
			final float x1 = this.position.x() + radius;
			final float y1 = this.position.y() + radius;
			final BorderRadius round = new BorderRadius(radius);
			final Insets band = new Insets(Math.min(this.thickness, radius));
			if (this.colorBg.a() != 0) {
				final boolean hidden = hasBorder && borderHidesFillEdge(band, this.color.a());
				roundedFill(x0, y0, x1, y1, round, hidden ? band.multiply(0.5f) : Insets.ZERO, this.colorBg, !hidden);
			}
			if (hasBorder) {
				roundedBand(x0, y0, x1, y1, round, band, this.color, Float.NaN, Float.NaN);
			}
			internalSetColor(this.color);
			return;
		}
		// display background :
		if (this.colorBg.a() != 0) {
			internalSetColor(this.colorBg);
			circleRaw(this.position, radius, radius, angleStart, angleStop, !hasBorder);
		}

		// show if we have a border :
		if (!hasBorder) {
			return;
		}
		internalSetColor(this.color);
		circleBorderRaw(this.position, radius, this.thickness, angleStart, angleStop);
	}
	
	/**
	 * clear all the registered element in the current element
	 */
	@Override
	public void clear() {
		// call upper class
		super.clear();
		// reset Buffer :
		this.vertices.clear();
		this.outTriangles.clear();
		this.outColors.clear();
		
		// reset temporal variables :
		this.position = Vector3f.ZERO;
		
		this.clippingPosStart = Vector3f.ZERO;
		this.clippingPosStop = Vector3f.ZERO;
		this.clippingEnable = false;
		
		this.color = Color.BLACK;
		this.colorBg = Color.NONE;
		
		for (int iii = 0; iii < 3; iii++) {
			this.triangle[iii] = this.position;
			this.tricolor[iii] = this.color;
		}
	}
	
	/**
	 * Draw all the registered triangles of the current element, in the pass of the render API of the window (or of the off-screen target
	 * the veil of a pop-up stacks), with the projection and the camera of the scope of the widget being drawn ({@code UiFrame}).
	 */
	@Override
	public void draw(final boolean disableDepthTest) {
		// Nothing added (an empty Spacer), or released: nothing to draw
		if (isReleased() || this.vertices.count() <= 0) {
			return;
		}
		UiShapes.instance().draw(this.vertices, this.matrixApply, OverlayMotion.opacity());
	}
	
	/**
	 * Draw the registered triangles with a projection and a camera of their own: the background of a text under a perspective
	 * ({@code CompositingText.drawMatrix}), into the pass of the 3D view that is drawing when there is one.
	 * @param projection the projection, as the facade holds it
	 * @param camera the camera matrix
	 */
	public void draw(final Matrix4f projection, final Matrix4f camera) {
		if (isReleased() || this.vertices.count() <= 0) {
			return;
		}
		UiShapes.instance().draw(this.vertices, this.matrixApply, OverlayMotion.opacity(), projection, camera);
	}

	@Override
	public void flush() {
		// push data on the vertices: a stream of floats each, sent at the next update of the resources
		final int count = this.outTriangles.size();
		final float[] positions = new float[count * 3];
		for (int iii = 0; iii < count; iii++) {
			final Vector3f point = this.outTriangles.get(iii);
			positions[iii * 3] = point.x();
			positions[iii * 3 + 1] = point.y();
			positions[iii * 3 + 2] = point.z();
		}
		final float[] colors = new float[count * 4];
		for (int iii = 0; iii < count; iii++) {
			final Color paint = this.outColors.get(iii);
			colors[iii * 4] = paint.r();
			colors[iii * 4 + 1] = paint.g();
			colors[iii * 4 + 2] = paint.b();
			colors[iii * 4 + 3] = paint.a();
		}
		this.vertices.set(UiVertices.POSITIONS, positions);
		this.vertices.set(UiVertices.COLORS, colors);
		this.vertices.setCount(count);
		// Request GPU upload
		this.vertices.flush();
	}
	
	/**
	 * Lunch the generation of triangle
	 */
	private void generateTriangle() {
		this.triElement = 0;
		this.outTriangles.add(this.triangle[0]);
		this.outTriangles.add(this.triangle[1]);
		this.outTriangles.add(this.triangle[2]);
		this.outColors.add(this.tricolor[0]);
		this.outColors.add(this.tricolor[1]);
		this.outColors.add(this.tricolor[2]);
	}
	
	/**
	 * Get the foreground color of the font.
	 * @return Foreground color.
	 */
	public Color getColor() {
		return this.color;
	}
	
	/**
	 * Get the background color of the font.
	 * @return Background color.
	 */
	public Color getColorBg() {
		return this.colorBg;
	}
	
	/**
	 * get the current display position (sometime needed in the gui control)
	 * @return the current position.
	 */
	public Vector3f getPos() {
		return this.position;
	}
	
	/**
	 * set the Color of the current triangle drawing
	 * @param color Color to current dots generated
	 */
	private static Color withZeroAlpha(final Color c) {
		return new Color(c.r(), c.g(), c.b(), 0f);
	}

	private void internalSetColor(final Color color) {
		if (this.triElement < 1) {
			this.tricolor[0] = color;
		}
		if (this.triElement < 2) {
			this.tricolor[1] = color;
		}
		if (this.triElement < 3) {
			this.tricolor[2] = color;
		}
	}
	
	/**
	 * Relative drawing a line (special vector)
	 * @param vect Vector of the current line.
	 */
	public void lineRel(final float xxx, final float yyy) {
		lineTo(this.position.add(new Vector3f(xxx, yyy, 0)));
	}
	
	public void lineRel(final float xxx, final float yyy, final float zzz) {
		lineTo(this.position.add(new Vector3f(xxx, yyy, zzz)));
	}
	
	public void lineRel(final Vector2f vect) {
		lineRel(new Vector3f(vect.x(), vect.y(), 0));
	}
	
	public void lineRel(final Vector3f vect) {
		lineTo(this.position.add(vect));
	}
	
	public void lineTo(final float xxx, final float yyy) {
		lineTo(new Vector3f(xxx, yyy, 0));
	}
	
	public void lineTo(final float xxx, final float yyy, final float zzz) {
		lineTo(new Vector3f(xxx, yyy, zzz));
	}
	
	public void lineTo(final Vector2f dest) {
		lineTo(new Vector3f(dest.x(), dest.y(), 0));
	}
	
	/**
	 * draw a line to a specific position, as an antialiased stroke of the current thickness (see {@link #polyline}): its
	 * edges ramp over a pixel, so a thin axis-aligned line is soft; draw a crisp bar with {@link #rectangleWidth}.
	 * The line is flat: the z of the position and of {@code dest} is ignored (the 3D overloads keep it as the position
	 * only, and no caller draws a line out of the plane z = 0).
	 * @param dest Position of the end of the line.
	 */
	public void lineTo(final Vector3f dest) {
		resetCount();
		if (this.position.x() == dest.x() && this.position.y() == dest.y() && this.position.z() == dest.z()) {
			internalSetColor(this.color);
			return;
		}
		polyline(new float[] { this.position.x(), this.position.y(), dest.x(), dest.y() }, this.thickness, StrokeJoin.MITER,
				StrokeCap.BUTT);
		internalSetColor(this.color);
		this.position = dest;
	}

	// ------------------------------------------------------------------------------------------------------------
	// Strokes: a line of a width along a path, with the ramp of one pixel of the rounded shapes on each side (opaque
	// half a pixel inside its edge, clear half a pixel outside), at its ends too, whatever the samples of the window.
	// The path is one ribbon of cross-sections (two rails of each side: the inner edge of the ramp and its clear outer
	// edge): two segments meet at a joint without a seam nor an overlap. A line thinner than a pixel is drawn one pixel
	// wide with its alpha scaled down, so that it keeps its ink.
	// ------------------------------------------------------------------------------------------------------------

	/** How two segments of a stroke meet. */
	public enum StrokeJoin {
		/** A sharp corner, cut flat (a bevel) when its miter would be longer than four half widths. */
		MITER,
		/** A round corner. */
		ROUND
	}

	/** How a stroke ends. */
	public enum StrokeCap {
		/** Flat, at the end point. */
		BUTT,
		/** A half disc around the end point. */
		ROUND
	}

	/**
	 * A cross-section of a stroke: its center, the vector that moves a point by one along the left side (its normal, or
	 * a miter at a joint), the one of the right side, and whether the section is clear (the outer end of a flat cap).
	 */
	private record StrokeSection(float x, float y, float lx, float ly, float rx, float ry, boolean clear) {
	}

	/**
	 * Stroke a path of the color of {@link #setColor(Color)}, anti-aliased: the edges fade over one pixel.
	 * @param xy the points of the path: x0, y0, x1, y1... (a point equal to the one before, or not finite, is skipped)
	 * @param width the width of the line, in pixels
	 * @param join how its segments meet
	 * @param cap how it ends
	 */
	public void polyline(final float[] xy, final float width, final StrokeJoin join, final StrokeCap cap) {
		resetCount();
		if (xy == null || !(width > 0.0f)) {
			return;
		}
		final int given = xy.length / 2;
		final float[] px = new float[given];
		final float[] py = new float[given];
		int count = 0;
		for (int iii = 0; iii < given; iii++) {
			final float x = xy[2 * iii];
			final float y = xy[2 * iii + 1];
			if (!Float.isFinite(x) || !Float.isFinite(y)) {
				continue;
			}
			if (count > 0 && Math.abs(x - px[count - 1]) < 1.0e-4f && Math.abs(y - py[count - 1]) < 1.0e-4f) {
				continue;
			}
			px[count] = x;
			py[count] = y;
			count++;
		}
		if (count < 2) {
			return;
		}
		final float half = width * 0.5f;
		final float inner = Math.max(0.0f, half - AA_HALF);
		final float outer = Math.max(half, AA_HALF) + AA_HALF;
		final Color core = withAlpha(this.color, Math.min(1.0f, width));
		final Color clear = withZeroAlpha(this.color);
		final int segments = count - 1;
		final float[] dx = new float[segments];
		final float[] dy = new float[segments];
		final float[] length = new float[segments];
		for (int iii = 0; iii < segments; iii++) {
			final float ex = px[iii + 1] - px[iii];
			final float ey = py[iii + 1] - py[iii];
			length[iii] = (float) Math.sqrt(ex * ex + ey * ey);
			dx[iii] = ex / length[iii];
			dy[iii] = ey / length[iii];
		}
		final int arcSteps = arcSegments(outer);
		// the start
		StrokeSection previous;
		if (cap == StrokeCap.ROUND) {
			strokeRoundCap(px[0], py[0], -dy[0], dx[0], inner, outer, core, clear, 2 * arcSteps);
			previous = new StrokeSection(px[0], py[0], -dy[0], dx[0], dy[0], -dx[0], false);
		} else {
			final float shift = Math.min(AA_HALF, length[0] * 0.5f);
			previous = new StrokeSection(px[0] - dx[0] * AA_HALF, py[0] - dy[0] * AA_HALF, -dy[0], dx[0], dy[0], -dx[0], true);
			previous = strokeTo(previous, new StrokeSection(px[0] + dx[0] * shift, py[0] + dy[0] * shift, -dy[0], dx[0], dy[0],
					-dx[0], false), inner, outer, core, clear);
		}
		// the joints
		for (int iii = 1; iii < segments; iii++) {
			previous = strokeJoint(previous, px[iii], py[iii], dx[iii - 1], dy[iii - 1], dx[iii], dy[iii],
					0.5f * Math.min(length[iii - 1], length[iii]), join, arcSteps, inner, outer, core, clear);
		}
		// the end
		final int last = segments - 1;
		final float ex = px[count - 1];
		final float ey = py[count - 1];
		if (cap == StrokeCap.ROUND) {
			strokeTo(previous, new StrokeSection(ex, ey, -dy[last], dx[last], dy[last], -dx[last], false), inner, outer, core,
					clear);
			strokeRoundCap(ex, ey, dy[last], -dx[last], inner, outer, core, clear, 2 * arcSteps);
		} else {
			final float shift = Math.min(AA_HALF, length[last] * 0.5f);
			previous = strokeTo(previous, new StrokeSection(ex - dx[last] * shift, ey - dy[last] * shift, -dy[last], dx[last],
					dy[last], -dx[last], false), inner, outer, core, clear);
			strokeTo(previous, new StrokeSection(ex + dx[last] * AA_HALF, ey + dy[last] * AA_HALF, -dy[last], dx[last], dy[last],
					-dx[last], true), inner, outer, core, clear);
		}
	}

	/**
	 * The sections of a joint, drawn from the one before: one at a miter, two at a bevel, one per step of the arc of a
	 * round joint. The inner side of the turn takes the miter, its recess along the segments kept within the given
	 * limit (a very sharp turn between short segments would fold the ribbon over itself).
	 */
	private StrokeSection strokeJoint(final StrokeSection previous, final float x, final float y, final float d0x,
			final float d0y, final float d1x, final float d1y, final float recessLimit, final StrokeJoin join, final int arcSteps,
			final float inner, final float outer, final Color core, final Color clear) {
		final float n0x = -d0y;
		final float n0y = d0x;
		final float n1x = -d1y;
		final float n1y = d1x;
		final float cross = d0x * d1y - d0y * d1x;
		final float dot = d0x * d1x + d0y * d1y;
		if (Math.abs(cross) < 1.0e-6f && dot > 0.0f) {
			return strokeTo(previous, new StrokeSection(x, y, n0x, n0y, -n0x, -n0y, false), inner, outer, core, clear);
		}
		final boolean leftTurn = cross >= 0.0f;
		final float side = leftTurn ? 1.0f : -1.0f;
		// the miter of the left side: it moves both left edges by one (inward on a left turn, outward on a right one)
		final float denominator = 1.0f + dot;
		final float mx;
		final float my;
		if (denominator > 1.0e-6f) {
			mx = (n0x + n1x) / denominator;
			my = (n0y + n1y) / denominator;
		} else {
			// a U-turn: the inner side is back along the path, as far as the limit lets it
			mx = (d1x - d0x) * 1.0e6f * side;
			my = (d1y - d0y) * 1.0e6f * side;
		}
		// the inner side of the turn
		float ix = mx * side;
		float iy = my * side;
		final float recess = Math.abs(ix * d0x + iy * d0y) * outer;
		if (recess > recessLimit) {
			final float scale = recessLimit / recess;
			ix *= scale;
			iy *= scale;
		}
		final float miterLength2 = mx * mx + my * my;
		if (join == StrokeJoin.MITER && miterLength2 <= MITER_LIMIT * MITER_LIMIT) {
			final StrokeSection section = leftTurn ? new StrokeSection(x, y, ix, iy, -mx, -my, false)
					: new StrokeSection(x, y, mx, my, ix, iy, false);
			return strokeTo(previous, section, inner, outer, core, clear);
		}
		// a bevel, or the steps of an arc, on the outer side
		final float angle = Math.abs((float) Math.atan2(cross, dot)) * side;
		final float step = FMath.PI * 0.5f / arcSteps;
		final int steps = join == StrokeJoin.ROUND ? Math.max(1, (int) Math.ceil(Math.abs(angle) / step)) : 1;
		StrokeSection current = previous;
		for (int kkk = 0; kkk <= steps; kkk++) {
			final float turn = angle * kkk / steps;
			final float cos = (float) Math.cos(turn);
			final float sin = (float) Math.sin(turn);
			// the normal of the first segment turned toward the one of the second
			final float nx = n0x * cos - n0y * sin;
			final float ny = n0x * sin + n0y * cos;
			final StrokeSection section = leftTurn ? new StrokeSection(x, y, ix, iy, -nx, -ny, false)
					: new StrokeSection(x, y, nx, ny, ix, iy, false);
			current = strokeTo(current, section, inner, outer, core, clear);
		}
		return current;
	}

	/** The ribbon between two sections: the left ramp, the core, the right ramp. */
	private StrokeSection strokeTo(final StrokeSection from, final StrokeSection to, final float inner, final float outer,
			final Color core, final Color clear) {
		final Color fromColor = from.clear() ? clear : core;
		final Color toColor = to.clear() ? clear : core;
		final float fromLeftX = from.x() + from.lx() * inner;
		final float fromLeftY = from.y() + from.ly() * inner;
		final float fromRightX = from.x() + from.rx() * inner;
		final float fromRightY = from.y() + from.ry() * inner;
		final float toLeftX = to.x() + to.lx() * inner;
		final float toLeftY = to.y() + to.ly() * inner;
		final float toRightX = to.x() + to.rx() * inner;
		final float toRightY = to.y() + to.ry() * inner;
		quad(from.x() + from.lx() * outer, from.y() + from.ly() * outer, clear, fromLeftX, fromLeftY, fromColor, toLeftX, toLeftY,
				toColor, to.x() + to.lx() * outer, to.y() + to.ly() * outer, clear);
		if (inner > 0.0f) {
			quad(fromLeftX, fromLeftY, fromColor, fromRightX, fromRightY, fromColor, toRightX, toRightY, toColor, toLeftX, toLeftY,
					toColor);
		}
		quad(fromRightX, fromRightY, fromColor, from.x() + from.rx() * outer, from.y() + from.ry() * outer, clear,
				to.x() + to.rx() * outer, to.y() + to.ry() * outer, clear, toRightX, toRightY, toColor);
		return to;
	}

	/**
	 * A round cap: half a disc around a point, its core and its ramp, from the side (ux, uy) turning counter-clockwise
	 * to the opposite side.
	 */
	private void strokeRoundCap(final float x, final float y, final float ux, final float uy, final float inner,
			final float outer, final Color core, final Color clear, final int steps) {
		float ax = ux;
		float ay = uy;
		for (int kkk = 1; kkk <= steps; kkk++) {
			final float turn = FMath.PI * kkk / steps;
			final float cos = (float) Math.cos(turn);
			final float sin = (float) Math.sin(turn);
			final float bx = ux * cos - uy * sin;
			final float by = ux * sin + uy * cos;
			if (inner > 0.0f) {
				triangle(x, y, core, x + ax * inner, y + ay * inner, core, x + bx * inner, y + by * inner, core);
			}
			quad(x + ax * inner, y + ay * inner, core, x + ax * outer, y + ay * outer, clear, x + bx * outer, y + by * outer, clear,
					x + bx * inner, y + by * inner, core);
			ax = bx;
			ay = by;
		}
	}
	
	public void rectangle(final float xxx, final float yyy) {
		rectangle(new Vector3f(xxx, yyy, 0));
	}
	
	public void rectangle(final float xxx, final float yyy, final float zzz) {
		rectangle(new Vector3f(xxx, yyy, zzz));
	}
	
	public void rectangle(final Vector2f dest) {
		rectangle(dest.toVector3f());
	}
	
	/**
	 * draw a 2D rectangle to the position requested.
	 * @param dest Position the the end of the rectangle
	 */
	public void rectangle(final Vector3f dest) {
		internalSetColor(this.color);
		rectangleRaw(this.position, dest);
	}
	
	public void rectangleRaw(final Vector3f startPos, final Vector3f endPos) {
		resetCount();
		/*
		 * Bitmap position xA     xB
		 *              yC *------*
		 *                 |      |
		 *                 |      |
		 *              yD *------*
		 */
		float dxA = startPos.x();
		float dxB = endPos.x();
		if (dxA > dxB) {
			// inverse order :
			final float tmp = dxA;
			dxA = dxB;
			dxB = tmp;
		}
		float dyC = startPos.y();
		float dyD = endPos.y();
		if (dyC > dyD) {
			// inverse order :
			final float tmp = dyC;
			dyC = dyD;
			dyD = tmp;
		}
		if (this.clippingEnable) {
			if (dxA < this.clippingPosStart.x()) {
				dxA = this.clippingPosStart.x();
			}
			if (dxB > this.clippingPosStop.x()) {
				dxB = this.clippingPosStop.x();
			}
			if (dyC < this.clippingPosStart.y()) {
				dyC = this.clippingPosStart.y();
			}
			if (dyD > this.clippingPosStop.y()) {
				dyD = this.clippingPosStop.y();
			}
		}
		if (dyC >= dyD || dxA >= dxB) {
			return;
		}
		setPoint(new Vector3f(dxA, dyD, 0));
		setPoint(new Vector3f(dxA, dyC, 0));
		setPoint(new Vector3f(dxB, dyC, 0));
		
		setPoint(new Vector3f(dxB, dyC, 0));
		setPoint(new Vector3f(dxB, dyD, 0));
		setPoint(new Vector3f(dxA, dyD, 0));
	}
	
	public void drawQuad(final Vector3f pos1, final Vector3f pos2, final Vector3f pos3, final Vector3f pos4) {
		resetCount();
		setPoint(pos1);
		setPoint(pos2);
		setPoint(pos3);

		setPoint(pos1);
		setPoint(pos3);
		setPoint(pos4);
	}

	/**
	 * Draw a quad whose four corners have each their own color (blended in between by the GPU: a gradient, in
	 * two triangles, with no texture). The corners go around the quad, in either direction.
	 * @param pos0 the first corner
	 * @param color0 its color
	 * @param pos1 the next corner
	 * @param color1 its color
	 * @param pos2 the corner opposite to the first
	 * @param color2 its color
	 * @param pos3 the last corner
	 * @param color3 its color
	 */
	public void gradientQuad(final Vector2f pos0, final Color color0, final Vector2f pos1, final Color color1,
			final Vector2f pos2, final Color color2, final Vector2f pos3, final Color color3) {
		resetCount();
		shadowVertex(color0, pos0.x(), pos0.y());
		shadowVertex(color1, pos1.x(), pos1.y());
		shadowVertex(color2, pos2.x(), pos2.y());
		shadowVertex(color0, pos0.x(), pos0.y());
		shadowVertex(color2, pos2.x(), pos2.y());
		shadowVertex(color3, pos3.x(), pos3.y());
	}

	/** The share of the blur, from the core of a shadow outward, at which its alpha is {@link #SHADOW_MID_ALPHA}. */
	private static final float SHADOW_MID_STOP = 0.3f;
	/** The alpha of a shadow at {@link #SHADOW_MID_STOP}, relative to its core: a fast then slow fade (close to a blur). */
	private static final float SHADOW_MID_ALPHA = 0.45f;

	/**
	 * Draw a soft shadow: a rounded rectangle of the color whose edge fades to transparent over {@code blur}
	 * pixels, centered on the edge of the rectangle (like a CSS box-shadow: it spreads by half the blur around
	 * it). Made of colored vertices only, built once with the rest of the compositing: no texture, no cost
	 * per frame.
	 * @param start the bottom-left corner of the shape that casts the shadow
	 * @param stop the top-right corner of the shape
	 * @param radius the corner radius of the shape
	 * @param blur the width of the fading edge in pixels (0 for a hard shadow)
	 * @param color the color of the core of the shadow
	 */
	public void shadow(final Vector2f start, final Vector2f stop, final float radius, final float blur, final Color color) {
		if (color == null || color.a() <= 0.0f) {
			return;
		}
		final float half = Math.max(0.0f, blur) * 0.5f;
		final float halfX = Math.min(half, (stop.x() - start.x()) * 0.5f);
		final float halfY = Math.min(half, (stop.y() - start.y()) * 0.5f);
		// The core: the shape shrunk by half the blur, opaque; the fade goes from its edge outward over the blur.
		final float x0 = start.x() + halfX;
		final float y0 = start.y() + halfY;
		final float x1 = stop.x() - halfX;
		final float y1 = stop.y() - halfY;
		final float coreRadius = Math.max(0.0f, Math.min(radius - half, Math.min(x1 - x0, y1 - y0) * 0.5f));
		final int segments = Math.max(4, (int) ((coreRadius + blur) * 0.5f));
		resetCount();
		internalSetColor(color);
		// core: a cross and the four corner fans
		rectangleRaw(new Vector3f(x0 + coreRadius, y0, 0), new Vector3f(x1 - coreRadius, y1, 0));
		if (coreRadius > 0.0f) {
			rectangleRaw(new Vector3f(x0, y0 + coreRadius, 0), new Vector3f(x0 + coreRadius, y1 - coreRadius, 0));
			rectangleRaw(new Vector3f(x1 - coreRadius, y0 + coreRadius, 0), new Vector3f(x1, y1 - coreRadius, 0));
		}
		final float[] centerX = { x0 + coreRadius, x1 - coreRadius, x1 - coreRadius, x0 + coreRadius };
		final float[] centerY = { y0 + coreRadius, y0 + coreRadius, y1 - coreRadius, y1 - coreRadius };
		// start angle of each corner: bottom-left, bottom-right, top-right, top-left
		final float[] angle = { FMath.PI, FMath.PI * 1.5f, 0.0f, FMath.PI * 0.5f };
		if (coreRadius > 0.0f) {
			for (int corner = 0; corner < 4; corner++) {
				for (int iii = 0; iii < segments; iii++) {
					final float angleOne = angle[corner] + FMath.PI * 0.5f * iii / segments;
					final float angleTwo = angle[corner] + FMath.PI * 0.5f * (iii + 1) / segments;
					shadowVertex(color, centerX[corner], centerY[corner]);
					shadowVertex(color, centerX[corner] + FMath.cos(angleOne) * coreRadius,
							centerY[corner] + FMath.sin(angleOne) * coreRadius);
					shadowVertex(color, centerX[corner] + FMath.cos(angleTwo) * coreRadius,
							centerY[corner] + FMath.sin(angleTwo) * coreRadius);
				}
			}
		}
		if (blur <= 0.0f) {
			return;
		}
		final Color middle = new Color(color.r(), color.g(), color.b(), color.a() * SHADOW_MID_ALPHA);
		final Color clear = withZeroAlpha(color);
		final float[] box = { x0, y0, x1, y1 };
		shadowBand(box, centerX, centerY, angle, coreRadius, 0.0f, blur * SHADOW_MID_STOP, color, middle, segments);
		shadowBand(box, centerX, centerY, angle, coreRadius, blur * SHADOW_MID_STOP, blur, middle, clear, segments);
	}

	/**
	 * One band of the fading edge of a shadow: between the core grown by {@code inner} and by {@code outer}.
	 * @param box the core: x0, y0, x1, y1
	 * @param centerX the x of the center of each corner
	 * @param centerY the y of the center of each corner
	 * @param angle the start angle of each corner
	 * @param coreRadius the corner radius of the core
	 * @param inner the inner distance from the core
	 * @param outer the outer distance from the core
	 * @param innerColor the color on the inner edge
	 * @param outerColor the color on the outer edge
	 * @param segments the number of segments of a corner
	 */
	private void shadowBand(final float[] box, final float[] centerX, final float[] centerY, final float[] angle,
			final float coreRadius, final float inner, final float outer, final Color innerColor, final Color outerColor,
			final int segments) {
		final float x0 = box[0] + coreRadius;
		final float y0 = box[1] + coreRadius;
		final float x1 = box[2] - coreRadius;
		final float y1 = box[3] - coreRadius;
		final float inRadius = coreRadius + inner;
		final float outRadius = coreRadius + outer;
		// the four straight sides: bottom, right, top, left
		shadowQuad(x0, y0 - inRadius, x1, y0 - inRadius, x1, y0 - outRadius, x0, y0 - outRadius, innerColor, outerColor);
		shadowQuad(x1 + inRadius, y0, x1 + inRadius, y1, x1 + outRadius, y1, x1 + outRadius, y0, innerColor, outerColor);
		shadowQuad(x1, y1 + inRadius, x0, y1 + inRadius, x0, y1 + outRadius, x1, y1 + outRadius, innerColor, outerColor);
		shadowQuad(x0 - inRadius, y1, x0 - inRadius, y0, x0 - outRadius, y0, x0 - outRadius, y1, innerColor, outerColor);
		// the four rounded corners
		for (int corner = 0; corner < 4; corner++) {
			for (int iii = 0; iii < segments; iii++) {
				final float angleOne = angle[corner] + FMath.PI * 0.5f * iii / segments;
				final float angleTwo = angle[corner] + FMath.PI * 0.5f * (iii + 1) / segments;
				final float cosOne = FMath.cos(angleOne);
				final float sinOne = FMath.sin(angleOne);
				final float cosTwo = FMath.cos(angleTwo);
				final float sinTwo = FMath.sin(angleTwo);
				shadowQuad(centerX[corner] + cosOne * inRadius, centerY[corner] + sinOne * inRadius,
						centerX[corner] + cosTwo * inRadius, centerY[corner] + sinTwo * inRadius,
						centerX[corner] + cosTwo * outRadius, centerY[corner] + sinTwo * outRadius,
						centerX[corner] + cosOne * outRadius, centerY[corner] + sinOne * outRadius, innerColor, outerColor);
			}
		}
	}

	/** A quad of a shadow band: the first two points on the inner edge, the last two on the outer edge. */
	private void shadowQuad(final float ax, final float ay, final float bx, final float by, final float cx, final float cy,
			final float dx, final float dy, final Color innerColor, final Color outerColor) {
		resetCount();
		shadowVertex(innerColor, ax, ay);
		shadowVertex(innerColor, bx, by);
		shadowVertex(outerColor, cx, cy);
		shadowVertex(innerColor, ax, ay);
		shadowVertex(outerColor, cx, cy);
		shadowVertex(outerColor, dx, dy);
	}

	private void shadowVertex(final Color vertexColor, final float xxx, final float yyy) {
		internalSetColor(vertexColor);
		setPoint(new Vector3f(xxx, yyy, 0));
	}

	public void rectangleBorder(final Vector2f dest, final float borderWidth) {
		rectangleBorder(dest.toVector3f(), borderWidth);
	}

	public void rectangleBorder(final Vector3f dest, final float borderWidth) {
		/*
		 * Bitmap position xA             xB
		 *              yC *--------------* bottom
		 *                 |              |
		 *                 |   xpA    xpB |
		 *             ypC |   *------*   |
		 *                 |   |      |   |
		 *                 |   |      |   |
		 *      Left       |   |      |   |
		 *                 |   |      |   |
		 *             ypD |   *------*   |
		 *                 |              |
		 *                 |              |
		 *              yD *--------------* Top
		 */
		resetCount();
		internalSetColor(this.colorBg);
		float dxA = this.position.x();
		float dxB = dest.x();
		if (dxA > dxB) {
			// inverse order :
			final float tmp = dxA;
			dxA = dxB;
			dxB = tmp;
		}
		float dyC = this.position.y();
		float dyD = dest.y();
		if (dyC > dyD) {
			// inverse order :
			final float tmp = dyC;
			dyC = dyD;
			dyD = tmp;
		}
		float dxpA = dxA + borderWidth * 0.5f;
		float dxpB = dxB - borderWidth * 0.5f;
		float dypC = dyC + borderWidth * 0.5f;
		float dypD = dyD - borderWidth * 0.5f;
		dxA = dxA - borderWidth * 0.5f;
		dxB = dxB + borderWidth * 0.5f;
		dyC = dyC - borderWidth * 0.5f;
		dyD = dyD + borderWidth * 0.5f;
		if (this.clippingEnable) {
			if (dxA < this.clippingPosStart.x()) {
				dxA = this.clippingPosStart.x();
			}
			if (dxB > this.clippingPosStop.x()) {
				dxB = this.clippingPosStop.x();
			}
			if (dyC < this.clippingPosStart.y()) {
				dyC = this.clippingPosStart.y();
			}
			if (dyD > this.clippingPosStop.y()) {
				dyD = this.clippingPosStop.y();
			}
			if (dxpA < this.clippingPosStart.x()) {
				dxpA = this.clippingPosStart.x();
			}
			if (dxpB > this.clippingPosStop.x()) {
				dxpB = this.clippingPosStop.x();
			}
			if (dypC < this.clippingPosStart.y()) {
				dypC = this.clippingPosStart.y();
			}
			if (dypD > this.clippingPosStop.y()) {
				dypD = this.clippingPosStop.y();
			}
		}
		if (dyC >= dyD || dxA >= dxB) {
			return;
		}
		// Bottom border:
		setPoint(new Vector3f(dxA, dyC, 0));
		setPoint(new Vector3f(dxB, dyC, 0));
		setPoint(new Vector3f(dxpA, dypC, 0));

		setPoint(new Vector3f(dxB, dyC, 0));
		setPoint(new Vector3f(dxpA, dypC, 0));
		setPoint(new Vector3f(dxpB, dypC, 0));
		
		// Right border:
		setPoint(new Vector3f(dxpB, dypC, 0));
		setPoint(new Vector3f(dxB, dyC, 0));
		setPoint(new Vector3f(dxB, dyD, 0));

		setPoint(new Vector3f(dxpB, dypC, 0));
		setPoint(new Vector3f(dxB, dyD, 0));
		setPoint(new Vector3f(dxpB, dypD, 0));

		// Top border:
		setPoint(new Vector3f(dxpB, dypD, 0));
		setPoint(new Vector3f(dxB, dyD, 0));
		setPoint(new Vector3f(dxA, dyD, 0));

		setPoint(new Vector3f(dxpB, dypD, 0));
		setPoint(new Vector3f(dxA, dyD, 0));
		setPoint(new Vector3f(dxpA, dypD, 0));
		
		// Left border:
		setPoint(new Vector3f(dxpA, dypD, 0));
		setPoint(new Vector3f(dxA, dyD, 0));
		setPoint(new Vector3f(dxpA, dypC, 0));
		
		setPoint(new Vector3f(dxA, dyD, 0));
		setPoint(new Vector3f(dxpA, dypC, 0));
		setPoint(new Vector3f(dxA, dyC, 0));
	}
	
	/**
	 * A rectangle with rounded corners, filled with the color, from the position to dest.
	 * @param dest the other corner of the rectangle
	 * @param radius the radius of the four corners
	 */
	public void rectangleRadius(final Vector2f dest, final float radius) {
		rectangleRadius(dest.toVector3f(), radius, true);
	}

	public void rectangleRadius(final Vector2f dest, final float radius, final boolean antiAlias) {
		rectangleRadius(dest.toVector3f(), radius, antiAlias);
	}

	public void rectangleRadius(final Vector3f dest, final float radius) {
		rectangleRadius(dest, radius, true);
	}

	/**
	 * A rectangle with rounded corners, filled with the color, from the position to dest.
	 * @param dest the other corner of the rectangle
	 * @param radius the radius of the four corners
	 * @param antiAlias true for an edge that fades over one pixel, false for a hard edge (a fill drawn under a border)
	 */
	public void rectangleRadius(final Vector3f dest, final float radius, final boolean antiAlias) {
		roundedFill(this.position.x(), this.position.y(), dest.x(), dest.y(), new BorderRadius(radius), Insets.ZERO,
				this.color, this.fillGradient, antiAlias);
		internalSetColor(this.color);
	}

	public void rectangleRadius(final Vector2f dest, final Insets thickness, final BorderRadius radius) {
		rectangleRadius(dest, thickness, radius, true);
	}

	/**
	 * A rectangle with a radius per corner, filled with the color, from the position to dest.
	 * @param dest the other corner of the rectangle
	 * @param thickness the border drawn over this fill by {@link #rectangleBorderRadius(Vector2f, Insets, BorderRadius)}
	 * @param radius the radius of each corner
	 * @param antiAlias true: the whole rectangle, its edge fading over one pixel; false: a hard edge in the middle of
	 *     the border, so that an opaque border hides it and fades over the fill on its inner side
	 */
	public void rectangleRadius(final Vector2f dest, final Insets thickness, final BorderRadius radius, final boolean antiAlias) {
		roundedFill(this.position.x(), this.position.y(), dest.x(), dest.y(), radius,
				antiAlias ? Insets.ZERO : thickness.multiply(0.5f), this.color, this.fillGradient, antiAlias);
		internalSetColor(this.color);
	}

	/**
	 * The border of a rectangle with a radius per corner, from the position to dest, inside it, in the background
	 * color: a band of the thickness of each side, around the corners as CSS draws it (the inner corner is an
	 * ellipse when the two sides differ).
	 * @param dest the other corner of the rectangle
	 * @param thickness the width of the band on each side
	 * @param radius the radius of each corner (outside the band)
	 */
	public void rectangleBorderRadius(final Vector2f dest, final Insets thickness, final BorderRadius radius) {
		roundedBand(this.position.x(), this.position.y(), dest.x(), dest.y(), radius, thickness, this.colorBg,
				this.strokeGradient, Float.NaN, Float.NaN);
		internalSetColor(this.colorBg);
	}

	/**
	 * The border of {@link #rectangleBorderRadius(Vector2f, Insets, BorderRadius)}, open on its top side between two
	 * abscissas (the title of a frame sits there).
	 * @param dest the other corner of the rectangle
	 * @param thickness the width of the band on each side
	 * @param radius the radius of each corner (outside the band)
	 * @param gapStart the abscissa where the opening of the top side starts
	 * @param gapStop the abscissa where it stops
	 */
	public void rectangleBorderRadius(final Vector2f dest, final Insets thickness, final BorderRadius radius,
			final float gapStart, final float gapStop) {
		roundedBand(this.position.x(), this.position.y(), dest.x(), dest.y(), radius, thickness, this.colorBg,
				this.strokeGradient, gapStart, gapStop);
		internalSetColor(this.colorBg);
	}

	/**
	 * The border of a rectangle with rounded corners, from the position to dest, inside it: a band of the thickness
	 * along the sides and around the corners (in the stroke color).
	 * @param dest the other corner of the rectangle
	 * @param thickness the width of the band
	 * @param radius the radius of the corners (outside the band)
	 */
	public void rectangleBorderRadius(final Vector2f dest, final float thickness, final float radius) {
		rectangleBorderRadius(dest.toVector3f(), thickness, radius);
	}

	public void rectangleBorderRadius(final Vector3f dest, final float thickness, final float radius) {
		roundedBand(this.position.x(), this.position.y(), dest.x(), dest.y(), new BorderRadius(radius),
				new Insets(thickness), this.colorBg, this.strokeGradient, Float.NaN, Float.NaN);
		internalSetColor(this.colorBg);
	}

	// ------------------------------------------------------------------------------------------------------------
	// Rounded shapes: one contour per shape and a ramp of one pixel all along it, sides and corners alike, so that an
	// edge is opaque half a pixel inside and clear half a pixel outside (the coverage of a pixel, near enough). A side
	// on the pixel grid stays sharp; a curve gets the shades of grey that hide its steps.
	// ------------------------------------------------------------------------------------------------------------

	/** Half the width of the ramp of an edge, in pixels. */
	private static final float AA_HALF = 0.5f;
	/**
	 * Whether a border hides the edge of the fill under it, which may then stop hard in its middle: only an opaque
	 * border at least one pixel wide on every side (a thinner one is drawn as a translucent line of one pixel, a side
	 * without border shows the fill's edge). Otherwise the fill is drawn whole, its edge fading.
	 * @param band the width of the border on each side, in pixels
	 * @param alpha the alpha of the border's color
	 * @return true when the fill may stop hard under the border
	 */
	protected static boolean borderHidesFillEdge(final Insets band, final float alpha) {
		final float thinnest = Math.min(Math.min(band.top(), band.bottom()), Math.min(band.left(), band.right()));
		return alpha >= 1.0f && thinnest >= 2.0f * AA_HALF;
	}

	/** The largest distance, in pixels, between the arc of a corner and the chords that draw it. */
	private static final float ARC_TOLERANCE = 0.05f;
	/** The corners, counter-clockwise from the bottom right one: the angle where each arc starts. */
	static final float[] CORNER_ANGLE = { FMath.PI * 1.5f, 0.0f, FMath.PI * 0.5f, FMath.PI };
	/** The side of each corner along x: +1 right, -1 left. */
	static final float[] CORNER_SX = { 1.0f, 1.0f, -1.0f, -1.0f };
	/** The side of each corner along y: +1 top, -1 bottom. */
	static final float[] CORNER_SY = { -1.0f, 1.0f, 1.0f, -1.0f };

	/**
	 * The contour of a rounded rectangle, counter-clockwise: for each point its place and the vector that moves it one
	 * pixel outward (the normal of the arc, a miter at a sharp corner).
	 */
	private static final class Contour {
		final float[] x;
		final float[] y;
		final float[] nx;
		final float[] ny;
		int count = 0;
		/** Index of the point that ends the opening of the top side, -1 when the contour is closed. */
		int gapStop = -1;

		Contour(final int capacity) {
			this.x = new float[capacity];
			this.y = new float[capacity];
			this.nx = new float[capacity];
			this.ny = new float[capacity];
		}

		void add(final float px, final float py, final float vx, final float vy) {
			this.x[this.count] = px;
			this.y[this.count] = py;
			this.nx[this.count] = vx;
			this.ny[this.count] = vy;
			this.count++;
		}
	}

	/** The chords of a quarter of a circle of this radius, for the arc to stay within {@link #ARC_TOLERANCE}. */
	static int arcSegments(final float radius) {
		if (radius < 0.5f) {
			return 1;
		}
		final double step = 2.0 * Math.acos(1.0 - Math.min(1.0, ARC_TOLERANCE / radius));
		return Math.max(2, Math.min(64, (int) Math.ceil(Math.PI * 0.5 / step)));
	}

	/**
	 * The radii of the corners (bottom right, top right, top left, bottom left), shrunk all together as CSS does when
	 * two of them do not fit along a side.
	 */
	static float[] cornerRadii(final BorderRadius radius, final float width, final float height) {
		final float[] out = { Math.max(0.0f, radius.bottomRight()), Math.max(0.0f, radius.topRight()),
				Math.max(0.0f, radius.topLeft()), Math.max(0.0f, radius.bottomLeft()) };
		float scale = 1.0f;
		scale = fitScale(scale, out[2] + out[1], width);
		scale = fitScale(scale, out[3] + out[0], width);
		scale = fitScale(scale, out[2] + out[3], height);
		scale = fitScale(scale, out[1] + out[0], height);
		for (int iii = 0; iii < 4; iii++) {
			out[iii] *= scale;
		}
		return out;
	}

	private static float fitScale(final float scale, final float sum, final float length) {
		if (sum > length && sum > 0.0f) {
			return Math.min(scale, Math.max(0.0f, length) / sum);
		}
		return scale;
	}

	/** The inset of a corner along x (its left or right side) and along y (its top or bottom side). */
	private static float insetX(final Insets inset, final int corner) {
		return CORNER_SX[corner] > 0 ? inset.right() : inset.left();
	}

	private static float insetY(final Insets inset, final int corner) {
		return CORNER_SY[corner] > 0 ? inset.top() : inset.bottom();
	}

	/**
	 * The contour of the rectangle x0,y0 .. x1,y1 shrunk by the inset, its corners the ellipses CSS gives inside a
	 * border (the radius less the inset of each side); with an opening of the top side from gapStart to gapStop (NaN:
	 * none), its two ends given as two more points.
	 * @param band the widths of a band drawn between this contour and another one (null: a fill): at a sharp corner
	 *     where its two sides differ, the first point of the corner moves along the side coming in and the last one
	 *     along the side going out, so that each side keeps its own width up to the corner (a side without border
	 *     draws nothing there, rather than the fading line a miter between two widths gives)
	 */
	private static Contour buildContour(final float x0, final float y0, final float x1, final float y1,
			final float[] radii, final int[] segments, final Insets inset, final Insets band, final float gapStart,
			final float gapStop) {
		int capacity = 2;
		for (int corner = 0; corner < 4; corner++) {
			capacity += segments[corner] + 1;
		}
		final Contour out = new Contour(capacity);
		final float ix0 = Math.min(x0 + inset.left(), (x0 + x1) * 0.5f);
		final float ix1 = Math.max(x1 - inset.right(), (x0 + x1) * 0.5f);
		final float iy0 = Math.min(y0 + inset.bottom(), (y0 + y1) * 0.5f);
		final float iy1 = Math.max(y1 - inset.top(), (y0 + y1) * 0.5f);
		for (int corner = 0; corner < 4; corner++) {
			final float sx = CORNER_SX[corner];
			final float sy = CORNER_SY[corner];
			final float rx = Math.min(Math.max(0.0f, radii[corner] - insetX(inset, corner)), (ix1 - ix0) * 0.5f);
			final float ry = Math.min(Math.max(0.0f, radii[corner] - insetY(inset, corner)), (iy1 - iy0) * 0.5f);
			final float cx = sx > 0 ? ix1 - rx : ix0 + rx;
			final float cy = sy > 0 ? iy1 - ry : iy0 + ry;
			final boolean sharp = rx < 0.01f || ry < 0.01f;
			final boolean bySide = sharp && band != null && insetX(band, corner) != insetY(band, corner);
			// counter-clockwise, the bottom right and top left corners come along their bottom and top sides
			final boolean inAlongY = corner == 0 || corner == 2;
			final int count = segments[corner];
			for (int jjj = 0; jjj <= count; jjj++) {
				final float angle = CORNER_ANGLE[corner] + FMath.PI * 0.5f * jjj / count;
				final float cos = FMath.cos(angle);
				final float sin = FMath.sin(angle);
				if (bySide && (jjj == 0 || jjj == count)) {
					// the side coming in (first point) or going out (last point) alone
					final boolean alongY = jjj == 0 ? inAlongY : !inAlongY;
					out.add(cx + rx * cos, cy + ry * sin, alongY ? 0.0f : sx, alongY ? sy : 0.0f);
				} else if (sharp) {
					// both sides meet at a point: moving it by (±1, ±1) moves each side by one pixel
					out.add(cx + rx * cos, cy + ry * sin, sx, sy);
				} else {
					final float vx = ry * cos;
					final float vy = rx * sin;
					final float norm = (float) Math.sqrt(vx * vx + vy * vy);
					out.add(cx + rx * cos, cy + ry * sin, vx / norm, vy / norm);
				}
			}
			if (corner == 1 && !Float.isNaN(gapStart) && !Float.isNaN(gapStop)) {
				// the top side runs from the end of the top right corner (here) to the start of the top left one
				final float right = out.x[out.count - 1];
				final float left = ix0 + Math.min(Math.max(0.0f, radii[2] - insetX(inset, 2)), (ix1 - ix0) * 0.5f);
				final float stop = Math.min(gapStop + AA_HALF, right);
				final float start = Math.max(gapStart - AA_HALF, left);
				if (start < stop) {
					out.add(stop, iy1, 0.0f, 1.0f);
					out.gapStop = out.count - 1;
					out.add(start, iy1, 0.0f, 1.0f);
				}
			}
		}
		return out;
	}

	private static Color withAlpha(final Color color, final float alpha) {
		return new Color(color.r(), color.g(), color.b(), color.a() * alpha);
	}

	private void vertex(final float xxx, final float yyy, final Color color) {
		if (this.paint != null) {
			// the color of the gradient here, the alpha given being the coverage (an edge fades)
			internalSetColor(withAlpha(this.paint.colorAt(xxx, yyy, this.paintX0, this.paintY0, this.paintX1,
					this.paintY1), color.a()));
		} else {
			internalSetColor(color);
		}
		setPoint(new Vector3f(xxx, yyy, 0));
	}

	// ------------------------------------------------------------------------------------------------------------
	// Gradients: a rounded fill or band drawn with a gradient takes, at each vertex, the color of the gradient there.
	// A gradient linear on the whole box (two stops, at its ends) is exact on any triangle; another one is drawn by
	// smaller triangles: each edge of the contour is split to GRADIENT_STEP pixels at most, and the fan of a fill cut
	// in rings. The points of an edge or a ray are the same for the two triangles beside it: no crack.
	// ------------------------------------------------------------------------------------------------------------

	/** The longest edge, in pixels, of a piece of a gradient that is not linear. */
	private static final float GRADIENT_STEP = 8.0f;
	/** The most parts an edge, or the fan of a fill, is cut into. */
	private static final int GRADIENT_MAX_SPLITS = 32;
	/** The coverage of a gradient's vertices: the alpha of the color given to a vertex scales the gradient's. */
	private static final Color FULL = Color.WHITE;

	/** The gradient of the shape being built, null for plain colors. */
	private Gradient paint = null;
	private float paintX0;
	private float paintY0;
	private float paintX1;
	private float paintY1;
	/** The gradient of the next rounded fills, null to fill with the color. */
	protected Gradient fillGradient = null;
	/** The gradient of the next rounded borders, null to draw them with the background color. */
	protected Gradient strokeGradient = null;

	/**
	 * Fill the next rounded rectangles ({@link #rectangleRadius}) with a gradient over their box rather than with the
	 * color; a plain color again with null.
	 * @param gradient the gradient, null for none
	 */
	public void setFillGradient(final Gradient gradient) {
		this.fillGradient = gradient;
	}

	/**
	 * Draw the next rounded borders ({@link #rectangleBorderRadius}) with a gradient over their box rather than with
	 * the background color; the color again with null.
	 * @param gradient the gradient, null for none
	 */
	public void setStrokeGradient(final Gradient gradient) {
		this.strokeGradient = gradient;
	}

	/** The number of parts of each edge of the contour (the opening of a band stays whole). */
	private static int[] edgeSplits(final Contour contour) {
		final int[] out = new int[contour.count];
		for (int iii = 0; iii < contour.count; iii++) {
			final int next = (iii + 1) % contour.count;
			if (iii == contour.gapStop) {
				out[iii] = 1;
				continue;
			}
			final float length = (float) Math.hypot(contour.x[next] - contour.x[iii], contour.y[next] - contour.y[iii]);
			out[iii] = Math.max(1, Math.min(GRADIENT_MAX_SPLITS, (int) Math.ceil(length / GRADIENT_STEP)));
		}
		return out;
	}

	/**
	 * The contour with its edges split in the parts given: a point added on an edge moves outward along the normal of
	 * the edge (a counter-clockwise contour: its right side).
	 */
	private static Contour refine(final Contour contour, final int[] splits) {
		int capacity = 0;
		for (final int split : splits) {
			capacity += split;
		}
		final Contour out = new Contour(capacity);
		for (int iii = 0; iii < contour.count; iii++) {
			out.add(contour.x[iii], contour.y[iii], contour.nx[iii], contour.ny[iii]);
			if (iii == contour.gapStop) {
				out.gapStop = out.count - 1;
			}
			final int parts = splits[iii];
			if (parts <= 1) {
				continue;
			}
			final int next = (iii + 1) % contour.count;
			final float dx = contour.x[next] - contour.x[iii];
			final float dy = contour.y[next] - contour.y[iii];
			final float length = (float) Math.sqrt(dx * dx + dy * dy);
			final float vx = length > 0.0f ? dy / length : contour.nx[iii];
			final float vy = length > 0.0f ? -dx / length : contour.ny[iii];
			for (int jjj = 1; jjj < parts; jjj++) {
				final float ratio = (float) jjj / parts;
				out.add(contour.x[iii] + dx * ratio, contour.y[iii] + dy * ratio, vx, vy);
			}
		}
		return out;
	}

	/**
	 * Whether a gradient needs smaller triangles than the shape's own: a radial one (a linear one is cut along its
	 * stops, triangle by triangle, exactly).
	 */
	private static boolean needsSplit(final Gradient gradient) {
		return gradient != null && gradient.getKind() == Gradient.Kind.RADIAL;
	}

	/**
	 * A triangle, left out when it has no area (a side of length zero, as the straight side between the two round ends
	 * of a pill, or a band whose core is empty): it would draw nothing, and a point lies on all three of its sides.
	 */
	private void triangle(final float ax, final float ay, final Color ca, final float bx, final float by, final Color cb,
			final float cx, final float cy, final Color cc) {
		final float area = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
		if (Math.abs(area) < 1.0e-6f) {
			return;
		}
		if (this.paint != null && !this.paint.isLinearOnly()) {
			sliceLinear(ax, ay, ca.a(), bx, by, cb.a(), cx, cy, cc.a());
			return;
		}
		vertex(ax, ay, ca);
		vertex(bx, by, cb);
		vertex(cx, cy, cc);
	}

	/**
	 * A triangle of a gradient of several stops, cut along the line of each stop: the color is linear on each piece,
	 * so drawn exactly by its corners (a hard stop stays hard). An edge is cut at the same point for the two triangles
	 * beside it: no crack. The position along a radial gradient is not linear on a triangle, but nearly so on the small
	 * ones it is drawn with: its stops are cut where the position, linear between the corners, reaches them.
	 * @param ka the coverage of the first corner (the alpha that scales the gradient's)
	 */
	private void sliceLinear(final float ax, final float ay, final float ka, final float bx, final float by,
			final float kb, final float cx, final float cy, final float kc) {
		// the polygon left to draw: x, y, coverage, position along the gradient; a triangle cut by lines has 5 at most
		float[] xs = { ax, bx, cx };
		float[] ys = { ay, by, cy };
		float[] ks = { ka, kb, kc };
		float[] ps = { positionOf(ax, ay), positionOf(bx, by), positionOf(cx, cy) };
		int count = 3;
		for (final Gradient.Stop stop : this.paint.getPaintStops()) {
			final float line = stop.position();
			// the part under the line is drawn, the part over it is cut by the next lines
			final float[][] under = new float[4][count + 2];
			final float[][] over = new float[4][count + 2];
			int underCount = 0;
			int overCount = 0;
			for (int iii = 0; iii < count; iii++) {
				final int next = (iii + 1) % count;
				final boolean here = ps[iii] <= line;
				if (here) {
					underCount = put(under, underCount, xs[iii], ys[iii], ks[iii], ps[iii]);
				}
				if (ps[iii] >= line) {
					overCount = put(over, overCount, xs[iii], ys[iii], ks[iii], ps[iii]);
				}
				if ((ps[iii] < line && ps[next] > line) || (ps[iii] > line && ps[next] < line)) {
					final float ratio = (line - ps[iii]) / (ps[next] - ps[iii]);
					final float mx = xs[iii] + (xs[next] - xs[iii]) * ratio;
					final float my = ys[iii] + (ys[next] - ys[iii]) * ratio;
					final float mk = ks[iii] + (ks[next] - ks[iii]) * ratio;
					underCount = put(under, underCount, mx, my, mk, line);
					overCount = put(over, overCount, mx, my, mk, line);
				}
			}
			emitFan(under, underCount);
			xs = over[0];
			ys = over[1];
			ks = over[2];
			ps = over[3];
			count = overCount;
			if (count < 3) {
				return;
			}
		}
		emitFan(new float[][] { xs, ys, ks, ps }, count);
	}

	private float positionOf(final float xxx, final float yyy) {
		return this.paint.positionAt(xxx, yyy, this.paintX0, this.paintY0, this.paintX1, this.paintY1);
	}

	private static int put(final float[][] polygon, final int count, final float xxx, final float yyy,
			final float coverage, final float position) {
		polygon[0][count] = xxx;
		polygon[1][count] = yyy;
		polygon[2][count] = coverage;
		polygon[3][count] = position;
		return count + 1;
	}

	/**
	 * A convex polygon between two stops as a fan from its first point, its triangles without area left out: each
	 * point takes the color of the gradient in the span of the polygon.
	 */
	private void emitFan(final float[][] polygon, final int count) {
		if (count < 3) {
			return;
		}
		float near = 0.0f;
		for (int iii = 0; iii < count; iii++) {
			near += polygon[3][iii];
		}
		near /= count;
		for (int iii = 1; iii + 1 < count; iii++) {
			final float ax = polygon[0][0];
			final float ay = polygon[1][0];
			final float bx = polygon[0][iii];
			final float by = polygon[1][iii];
			final float cx = polygon[0][iii + 1];
			final float cy = polygon[1][iii + 1];
			if (Math.abs((bx - ax) * (cy - ay) - (by - ay) * (cx - ax)) < 1.0e-6f) {
				continue;
			}
			spanVertex(ax, ay, polygon[2][0], polygon[3][0], near);
			spanVertex(bx, by, polygon[2][iii], polygon[3][iii], near);
			spanVertex(cx, cy, polygon[2][iii + 1], polygon[3][iii + 1], near);
		}
	}

	private void spanVertex(final float xxx, final float yyy, final float coverage, final float position,
			final float near) {
		internalSetColor(withAlpha(this.paint.colorAt(position, near), coverage));
		setPoint(new Vector3f(xxx, yyy, 0));
	}

	private void quad(final float ax, final float ay, final Color ca, final float bx, final float by, final Color cb,
			final float cx, final float cy, final Color cc, final float dx, final float dy, final Color cd) {
		triangle(ax, ay, ca, bx, by, cb, cx, cy, cc);
		triangle(cx, cy, cc, dx, dy, cd, ax, ay, ca);
	}

	/**
	 * Fills the rectangle x0,y0 .. x1,y1 shrunk by the inset, with a radius per corner.
	 * @param antiAlias true for an edge that fades over one pixel (opaque half a pixel inside, clear half a pixel
	 *     outside), false for a hard edge
	 */
	protected void roundedFill(final float startX, final float startY, final float stopX, final float stopY,
			final BorderRadius radius, final Insets inset, final Color color, final boolean antiAlias) {
		roundedFill(startX, startY, stopX, stopY, radius, inset, color, null, antiAlias);
	}

	/**
	 * Fills the rectangle x0,y0 .. x1,y1 shrunk by the inset, with a radius per corner, with a color or a gradient.
	 * @param gradient the gradient over the whole rectangle (the inset left aside), null to fill with the color
	 * @param antiAlias true for an edge that fades over one pixel (opaque half a pixel inside, clear half a pixel
	 *     outside), false for a hard edge
	 */
	protected void roundedFill(final float startX, final float startY, final float stopX, final float stopY,
			final BorderRadius radius, final Insets inset, final Color plain, final Gradient gradient,
			final boolean antiAlias) {
		final Color color = gradient != null ? FULL : plain;
		if (color.a() <= 0.0f) {
			return;
		}
		final float x0 = Math.min(startX, stopX);
		final float x1 = Math.max(startX, stopX);
		final float y0 = Math.min(startY, stopY);
		final float y1 = Math.max(startY, stopY);
		final float[] radii = cornerRadii(radius, x1 - x0, y1 - y0);
		final int[] segments = new int[4];
		for (int corner = 0; corner < 4; corner++) {
			segments[corner] = arcSegments(radii[corner]);
		}
		final Contour built = buildContour(x0, y0, x1, y1, radii, segments, inset, null, Float.NaN, Float.NaN);
		final boolean split = needsSplit(gradient);
		final Contour contour = split ? refine(built, edgeSplits(built)) : built;
		final float centerX = (x0 + inset.left() + x1 - inset.right()) * 0.5f;
		final float centerY = (y0 + inset.bottom() + y1 - inset.top()) * 0.5f;
		final float half = antiAlias
				? Math.min(AA_HALF, 0.5f * Math.min(x1 - x0 - inset.left() - inset.right(), y1 - y0 - inset.bottom() - inset.top()))
				: 0.0f;
		int rings = 1;
		if (split) {
			float reach = 0.0f;
			for (int iii = 0; iii < contour.count; iii++) {
				reach = Math.max(reach, (float) Math.hypot(contour.x[iii] - centerX, contour.y[iii] - centerY));
			}
			rings = Math.max(1, Math.min(GRADIENT_MAX_SPLITS, (int) Math.ceil(reach / GRADIENT_STEP)));
		}
		final Color clear = withZeroAlpha(color);
		beginPaint(gradient, x0, y0, x1, y1);
		try {
			resetCount();
			for (int iii = 0; iii < contour.count; iii++) {
				final int next = (iii + 1) % contour.count;
				final float ax = contour.x[iii] - contour.nx[iii] * half;
				final float ay = contour.y[iii] - contour.ny[iii] * half;
				final float bx = contour.x[next] - contour.nx[next] * half;
				final float by = contour.y[next] - contour.ny[next] * half;
				fanSlice(centerX, centerY, ax, ay, bx, by, rings, color);
				if (half > 0.0f) {
					quad(ax, ay, color, bx, by, color, //
							contour.x[next] + contour.nx[next] * half, contour.y[next] + contour.ny[next] * half, clear, //
							contour.x[iii] + contour.nx[iii] * half, contour.y[iii] + contour.ny[iii] * half, clear);
				}
			}
		} finally {
			this.paint = null;
		}
	}

	/** The shapes built next take their colors from the gradient over the box (none with null). */
	private void beginPaint(final Gradient gradient, final float x0, final float y0, final float x1, final float y1) {
		this.paint = gradient;
		this.paintX0 = x0;
		this.paintY0 = y0;
		this.paintX1 = x1;
		this.paintY1 = y1;
	}

	/**
	 * The triangle center, a, b of a fan, cut in rings around the center: the first a triangle, the next ones quads
	 * between two rays (a ray is cut at the same places for the two slices beside it).
	 */
	private void fanSlice(final float cx, final float cy, final float ax, final float ay, final float bx, final float by,
			final int rings, final Color color) {
		if (rings <= 1) {
			triangle(cx, cy, color, ax, ay, color, bx, by, color);
			return;
		}
		float a0x = cx;
		float a0y = cy;
		float b0x = cx;
		float b0y = cy;
		for (int ring = 1; ring <= rings; ring++) {
			final float ratio = (float) ring / rings;
			final float a1x = cx + (ax - cx) * ratio;
			final float a1y = cy + (ay - cy) * ratio;
			final float b1x = cx + (bx - cx) * ratio;
			final float b1y = cy + (by - cy) * ratio;
			if (ring == 1) {
				triangle(cx, cy, color, a1x, a1y, color, b1x, b1y, color);
			} else {
				quad(a0x, a0y, color, a1x, a1y, color, b1x, b1y, color, b0x, b0y, color);
			}
			a0x = a1x;
			a0y = a1y;
			b0x = b1x;
			b0y = b1y;
		}
	}

	/**
	 * The band inside the rectangle x0,y0 .. x1,y1, of the thickness of each side, around corners of the radius: its
	 * outer and inner edges fade over one pixel; where the band is thinner than a pixel it is a line of one pixel whose
	 * alpha is the thickness. With an opening of the top side from gapStart to gapStop (NaN: none), whose two ends
	 * fade too.
	 */
	protected void roundedBand(final float startX, final float startY, final float stopX, final float stopY,
			final BorderRadius radius, final Insets thickness, final Color color, final float gapStart,
			final float gapStop) {
		roundedBand(startX, startY, stopX, stopY, radius, thickness, color, null, gapStart, gapStop);
	}

	/**
	 * The band of {@link #roundedBand(float, float, float, float, BorderRadius, Insets, Color, float, float)}, of a
	 * color or of a gradient over the whole rectangle (null: the color).
	 */
	protected void roundedBand(final float startX, final float startY, final float stopX, final float stopY,
			final BorderRadius radius, final Insets thickness, final Color plain, final Gradient gradient,
			final float gapStart, final float gapStop) {
		final Color color = gradient != null ? FULL : plain;
		if (color.a() <= 0.0f || thickness.getMax() <= 0.0f) {
			return;
		}
		final float x0 = Math.min(startX, stopX);
		final float x1 = Math.max(startX, stopX);
		final float y0 = Math.min(startY, stopY);
		final float y1 = Math.max(startY, stopY);
		final float[] radii = cornerRadii(radius, x1 - x0, y1 - y0);
		final int[] segments = new int[4];
		for (int corner = 0; corner < 4; corner++) {
			segments[corner] = arcSegments(radii[corner]);
		}
		final Contour builtOuter = buildContour(x0, y0, x1, y1, radii, segments, Insets.ZERO, thickness, gapStart,
				gapStop);
		final Contour builtInner = buildContour(x0, y0, x1, y1, radii, segments, thickness, thickness, gapStart,
				gapStop);
		if (builtInner.count != builtOuter.count) {
			// the opening fits outside the band but not inside it (a corner too round): drawn closed
			roundedBand(x0, y0, x1, y1, radius, thickness, plain, gradient, Float.NaN, Float.NaN);
			return;
		}
		// a gradient that is not linear: both edges of the band split alike, from the outer one
		final int[] splits = needsSplit(gradient) ? edgeSplits(builtOuter) : null;
		final Contour outer = splits != null ? refine(builtOuter, splits) : builtOuter;
		final Contour inner = splits != null ? refine(builtInner, splits) : builtInner;
		drawBand(outer, inner, color, gradient, x0, y0, x1, y1);
	}

	/**
	 * The band between two contours of as many points, the inner one inside the outer one (point by point): its two
	 * edges fade over one pixel, a part thinner than a pixel is a line of one pixel whose alpha is the width. A contour
	 * with an opening ({@link Contour#gapStop}) gives an open band whose ends fade.
	 * @param color the color, or the coverage of the gradient
	 * @param gradient the gradient over the box x0,y0 .. x1,y1, null for the color
	 */
	private void drawBand(final Contour outer, final Contour inner, final Color color, final Gradient gradient,
			final float x0, final float y0, final float x1, final float y1) {
		final int count = outer.count;
		// per point: the opaque edges of the band (a: outer side, b: inner side), the clear ones, and the color
		final float[] ax = new float[count];
		final float[] ay = new float[count];
		final float[] bx = new float[count];
		final float[] by = new float[count];
		final float[] oax = new float[count];
		final float[] oay = new float[count];
		final float[] obx = new float[count];
		final float[] oby = new float[count];
		final Color[] tint = new Color[count];
		for (int iii = 0; iii < count; iii++) {
			final float onx = outer.nx[iii];
			final float ony = outer.ny[iii];
			final float inx = inner.nx[iii];
			final float iny = inner.ny[iii];
			final float dx = outer.x[iii] - inner.x[iii];
			final float dy = outer.y[iii] - inner.y[iii];
			// the width of the band across this point (a miter vector is longer than one: back to one)
			final float onorm = (float) Math.sqrt(onx * onx + ony * ony);
			final float width = Math.max(0.0f, (dx * onx + dy * ony) / (onorm * onorm));
			if (width >= 2.0f * AA_HALF) {
				ax[iii] = outer.x[iii] - onx * AA_HALF;
				ay[iii] = outer.y[iii] - ony * AA_HALF;
				bx[iii] = inner.x[iii] + inx * AA_HALF;
				by[iii] = inner.y[iii] + iny * AA_HALF;
				oax[iii] = outer.x[iii] + onx * AA_HALF;
				oay[iii] = outer.y[iii] + ony * AA_HALF;
				obx[iii] = inner.x[iii] - inx * AA_HALF;
				oby[iii] = inner.y[iii] - iny * AA_HALF;
				tint[iii] = color;
			} else {
				// a line of one pixel: a ramp of one pixel on each side of its middle, as the band of exactly one pixel
				// above (its core empty), so that the two meet where the width of an arc rounds just under one
				final float mx = (outer.x[iii] + inner.x[iii]) * 0.5f;
				final float my = (outer.y[iii] + inner.y[iii]) * 0.5f;
				ax[iii] = mx;
				ay[iii] = my;
				bx[iii] = mx;
				by[iii] = my;
				oax[iii] = mx + onx * 2.0f * AA_HALF;
				oay[iii] = my + ony * 2.0f * AA_HALF;
				obx[iii] = mx - inx * 2.0f * AA_HALF;
				oby[iii] = my - iny * 2.0f * AA_HALF;
				tint[iii] = withAlpha(color, width / (2.0f * AA_HALF));
			}
		}
		final Color clear = withZeroAlpha(color);
		beginPaint(gradient, x0, y0, x1, y1);
		try {
			resetCount();
			final boolean open = outer.gapStop >= 0;
			// an open band runs from the start of the opening (the point after gapStop) round to its stop
			final int first = open ? (outer.gapStop + 1) % count : 0;
			final int segmentCount = open ? count - 1 : count;
			for (int kkk = 0; kkk < segmentCount; kkk++) {
				final int iii = (first + kkk) % count;
				final int next = (iii + 1) % count;
				quad(ax[iii], ay[iii], tint[iii], ax[next], ay[next], tint[next], //
						bx[next], by[next], tint[next], bx[iii], by[iii], tint[iii]);
				quad(ax[iii], ay[iii], tint[iii], ax[next], ay[next], tint[next], //
						oax[next], oay[next], clear, oax[iii], oay[iii], clear);
				quad(bx[iii], by[iii], tint[iii], bx[next], by[next], tint[next], //
						obx[next], oby[next], clear, obx[iii], oby[iii], clear);
			}
			if (open) {
				// the two ends of the band fade over one pixel into the opening, along the top side
				final int last = outer.gapStop;
				capBand(ax[first], ay[first], bx[first], by[first], AA_HALF, tint[first], clear);
				capBand(ax[last], ay[last], bx[last], by[last], -AA_HALF, tint[last], clear);
			}
		} finally {
			this.paint = null;
		}
	}

	private void capBand(final float ax, final float ay, final float bx, final float by, final float shift,
			final Color color, final Color clear) {
		quad(ax, ay, color, bx, by, color, bx + shift, by, clear, ax + shift, ay, clear);
	}

	// ------------------------------------------------------------------------------------------------------------
	// Shapes ({@link BoxShape}): a polygon, counter-clockwise, drawn as the rounded shapes are: a ramp of one pixel all
	// along its edge (each point moved along its miter), its inside cut in triangles by ear clipping (a concave shape
	// fills right), its border the band between it and the polygon moved inward by the border. A radial gradient cuts
	// each triangle in smaller ones, every side in as many parts: no crack between neighbours.
	// ------------------------------------------------------------------------------------------------------------

	/** The longest miter of the edge of a fill or a border: a sharper point is blunted. */
	private static final float MITER_LIMIT = 4.0f;
	/** The longest miter of a shadow or a glow. */
	private static final float SHADOW_MITER_LIMIT = 2.0f;
	/** The most parts a side of a triangle of a shape is cut into, for a gradient that is not linear. */
	private static final int SHAPE_MAX_SPLITS = 16;

	private static Contour contourOf(final float[] xy, final float[] miters) {
		final Contour out = new Contour(xy.length / 2);
		for (int iii = 0; iii < xy.length / 2; iii++) {
			out.add(xy[iii * 2], xy[iii * 2 + 1], miters[iii * 2], miters[iii * 2 + 1]);
		}
		return out;
	}

	/** The coordinate (0: x, 1: y) of the point at the ratio from point a to point b. */
	private static float along(final float[] xy, final int a, final int b, final float ratio, final int axis) {
		return xy[a * 2 + axis] + (xy[b * 2 + axis] - xy[a * 2 + axis]) * ratio;
	}

	/**
	 * Fills a polygon ({@link BoxShape#outline}) with a color or a gradient.
	 * @param outline x, y of each point, counter-clockwise
	 * @param box the box of the gradient: x0, y0, x1, y1
	 * @param plain the color (no gradient)
	 * @param gradient the gradient over the box, null to fill with the color
	 * @param antiAlias true for an edge that fades over one pixel, false for a hard edge (under an opaque border)
	 */
	protected void shapeFill(final float[] outline, final float[] box, final Color plain, final Gradient gradient,
			final boolean antiAlias) {
		final Color color = gradient != null ? FULL : plain;
		final int count = outline.length / 2;
		if (color.a() <= 0.0f || count < 3) {
			return;
		}
		final float[] miters = ShapeGeometry.miters(outline, MITER_LIMIT);
		final float half = antiAlias ? AA_HALF : 0.0f;
		final float[] core = ShapeGeometry.grow(outline, miters, -half);
		final float[] fringe = ShapeGeometry.grow(outline, miters, half);
		final int[] triangles = ShapeGeometry.triangulate(outline);
		int splits = 1;
		if (needsSplit(gradient)) {
			float longest = 0.0f;
			for (int iii = 0; iii < triangles.length; iii++) {
				final int a = triangles[iii];
				final int b = triangles[iii % 3 == 2 ? iii - 2 : iii + 1];
				longest = Math.max(longest, (float) Math.hypot(outline[b * 2] - outline[a * 2], outline[b * 2 + 1] - outline[a * 2 + 1]));
			}
			splits = Math.max(1, Math.min(SHAPE_MAX_SPLITS, (int) Math.ceil(longest / GRADIENT_STEP)));
		}
		final Color clear = withZeroAlpha(color);
		beginPaint(gradient, box[0], box[1], box[2], box[3]);
		try {
			resetCount();
			for (int iii = 0; iii + 2 < triangles.length; iii += 3) {
				splitTriangle(core, triangles[iii], triangles[iii + 1], triangles[iii + 2], splits, color,
						(box[0] + box[2]) * 0.5f, (box[1] + box[3]) * 0.5f);
			}
			if (half > 0.0f) {
				for (int iii = 0; iii < count; iii++) {
					final int next = (iii + 1) % count;
					for (int part = 0; part < splits; part++) {
						final float from = (float) part / splits;
						final float to = (float) (part + 1) / splits;
						quad(along(core, iii, next, from, 0), along(core, iii, next, from, 1), color, //
								along(core, iii, next, to, 0), along(core, iii, next, to, 1), color, //
								along(fringe, iii, next, to, 0), along(fringe, iii, next, to, 1), clear, //
								along(fringe, iii, next, from, 0), along(fringe, iii, next, from, 1), clear);
					}
				}
			}
		} finally {
			this.paint = null;
		}
	}

	/**
	 * The triangle a, b, c of the points, cut in splits × splits smaller ones (each side in splits equal parts), for a
	 * radial gradient: the small one over its center is cut again at the center, where the position is not linear at
	 * all (a cone), so that each piece has the center at a corner.
	 */
	private void splitTriangle(final float[] xy, final int a, final int b, final int c, final int splits, final Color color,
			final float centerX, final float centerY) {
		final float ax = xy[a * 2];
		final float ay = xy[a * 2 + 1];
		if (splits <= 1) {
			triangle(ax, ay, color, xy[b * 2], xy[b * 2 + 1], color, xy[c * 2], xy[c * 2 + 1], color);
			return;
		}
		final float ux = (xy[b * 2] - ax) / splits;
		final float uy = (xy[b * 2 + 1] - ay) / splits;
		final float vx = (xy[c * 2] - ax) / splits;
		final float vy = (xy[c * 2 + 1] - ay) / splits;
		for (int iii = 0; iii < splits; iii++) {
			for (int jjj = 0; iii + jjj < splits; jjj++) {
				final float px = ax + ux * iii + vx * jjj;
				final float py = ay + uy * iii + vy * jjj;
				centeredTriangle(px, py, px + ux, py + uy, px + vx, py + vy, color, centerX, centerY);
				if (iii + jjj + 1 < splits) {
					centeredTriangle(px + ux, py + uy, px + ux + vx, py + uy + vy, px + vx, py + vy, color, centerX, centerY);
				}
			}
		}
	}

	/** A triangle of one color, in three around the center when it holds it, on a side too ({@link #splitTriangle}). */
	private void centeredTriangle(final float ax, final float ay, final float bx, final float by, final float cx,
			final float cy, final Color color, final float centerX, final float centerY) {
		final float ab = (bx - ax) * (centerY - ay) - (by - ay) * (centerX - ax);
		final float bc = (cx - bx) * (centerY - by) - (cy - by) * (centerX - bx);
		final float ca = (ax - cx) * (centerY - cy) - (ay - cy) * (centerX - cx);
		// inside or on a side (then one of the three is flat, and dropped)
		final float near = 1.0e-3f;
		if (ab > -near && bc > -near && ca > -near || ab < near && bc < near && ca < near) {
			triangle(ax, ay, color, bx, by, color, centerX, centerY, color);
			triangle(bx, by, color, cx, cy, color, centerX, centerY, color);
			triangle(cx, cy, color, ax, ay, color, centerX, centerY, color);
			return;
		}
		triangle(ax, ay, color, bx, by, color, cx, cy, color);
	}

	/**
	 * The border of a polygon: the band between it and the polygon moved inward by the border
	 * ({@link ShapeGeometry#inset}), of a color or a gradient.
	 * @param outer the polygon, counter-clockwise
	 * @param inner the polygon moved inward, as many points
	 * @param box the box of the gradient: x0, y0, x1, y1
	 * @param plain the color (no gradient)
	 * @param gradient the gradient over the box, null for the color
	 */
	protected void shapeBand(final float[] outer, final float[] inner, final float[] box, final Color plain,
			final Gradient gradient) {
		final Color color = gradient != null ? FULL : plain;
		if (color.a() <= 0.0f || outer.length < 6 || inner.length != outer.length) {
			return;
		}
		final Contour builtOuter = contourOf(outer, ShapeGeometry.miters(outer, MITER_LIMIT));
		final Contour builtInner = contourOf(inner, ShapeGeometry.miters(inner, MITER_LIMIT));
		final int[] splits = needsSplit(gradient) ? edgeSplits(builtOuter) : null;
		drawBand(splits != null ? refine(builtOuter, splits) : builtOuter, splits != null ? refine(builtInner, splits) : builtInner,
				color, gradient, box[0], box[1], box[2], box[3]);
	}

	/**
	 * A ring along a polygon, in the background color: the band from {@code offset} pixels out of it inward over the
	 * width (the focus outline of a shaped box).
	 * @param outline the polygon, counter-clockwise
	 * @param offset how far out of the polygon the outer edge of the ring lies (0: on it)
	 * @param width the width of the ring
	 */
	public void shapeRing(final float[] outline, final float offset, final float width) {
		if (outline.length < 6 || width <= 0.0f || this.colorBg.a() <= 0.0f) {
			return;
		}
		final float[] miters = ShapeGeometry.miters(outline, MITER_LIMIT);
		drawBand(contourOf(ShapeGeometry.grow(outline, miters, offset), miters),
				contourOf(ShapeGeometry.grow(outline, miters, offset - width), miters), this.colorBg, null, 0, 0, 0, 0);
		internalSetColor(this.colorBg);
	}

	/**
	 * The soft shadow of a polygon, as {@link #shadow(Vector2f, Vector2f, float, float, Color)} for a box: the polygon
	 * grown by the spread, its edge fading to transparent over the blur, centered on it.
	 * @param outline the polygon, counter-clockwise
	 * @param spread how far the shadow grows out of the polygon (a glow), 0 for none
	 * @param blur the width of the fading edge in pixels (0 for a hard shadow)
	 * @param color the color of the core of the shadow
	 */
	public void shapeShadow(final float[] outline, final float spread, final float blur, final Color color) {
		if (color == null || color.a() <= 0.0f || outline.length < 6) {
			return;
		}
		float minX = Float.MAX_VALUE;
		float minY = Float.MAX_VALUE;
		float maxX = -Float.MAX_VALUE;
		float maxY = -Float.MAX_VALUE;
		for (int iii = 0; iii + 1 < outline.length; iii += 2) {
			minX = Math.min(minX, outline[iii]);
			maxX = Math.max(maxX, outline[iii]);
			minY = Math.min(minY, outline[iii + 1]);
			maxY = Math.max(maxY, outline[iii + 1]);
		}
		final float[] miters = ShapeGeometry.miters(outline, SHADOW_MITER_LIMIT);
		final float half = Math.max(0.0f, blur) * 0.5f;
		// the core: the polygon shrunk by half the blur (not so far that it turns inside out), opaque
		final float core = Math.max(spread - half, -0.2f * Math.min(maxX - minX, maxY - minY));
		final float[] coreRing = ShapeGeometry.grow(outline, miters, core);
		final int[] triangles = ShapeGeometry.triangulate(outline);
		resetCount();
		for (final int index : triangles) {
			shadowVertex(color, coreRing[index * 2], coreRing[index * 2 + 1]);
		}
		if (blur <= 0.0f) {
			return;
		}
		final float far = spread + half;
		final float middle = core + (far - core) * SHADOW_MID_STOP;
		final Color middleColor = withAlpha(color, SHADOW_MID_ALPHA);
		shapeShadowBand(outline, miters, core, middle, color, middleColor);
		shapeShadowBand(outline, miters, middle, far, middleColor, withZeroAlpha(color));
	}

	private void shapeShadowBand(final float[] xy, final float[] miters, final float inner, final float outer,
			final Color innerColor, final Color outerColor) {
		final int count = xy.length / 2;
		for (int iii = 0; iii < count; iii++) {
			final int next = (iii + 1) % count;
			shadowQuad(xy[iii * 2] + miters[iii * 2] * inner, xy[iii * 2 + 1] + miters[iii * 2 + 1] * inner,
					xy[next * 2] + miters[next * 2] * inner, xy[next * 2 + 1] + miters[next * 2 + 1] * inner,
					xy[next * 2] + miters[next * 2] * outer, xy[next * 2 + 1] + miters[next * 2 + 1] * outer,
					xy[iii * 2] + miters[iii * 2] * outer, xy[iii * 2 + 1] + miters[iii * 2 + 1] * outer, innerColor,
					outerColor);
		}
	}
	
	public void rectangleWidth(final float xxx, final float yyy) {
		rectangleWidth(new Vector3f(xxx, yyy, 0));
	}
	
	public void rectangleWidth(final float xxx, final float yyy, final float zzz) {
		rectangleWidth(new Vector3f(xxx, yyy, zzz));
	}
	
	public void rectangleWidth(final Vector2f size) {
		rectangleWidth(new Vector3f(size.x(), size.y(), 0));
	}
	
	/**
	 * draw a 2D rectangle to the requested size.
	 * @param size size of the rectangle
	 */
	public void rectangleWidth(final Vector3f size) {
		rectangle(this.position.add(size));
	}
	
	/**
	 * in case of some error the count can be reset
	 */
	private void resetCount() {
		this.triElement = 0;
	}
	
	public void setClipping(final Vector2f pos, final Vector2f posEnd) {
		setClipping(new Vector3f(pos.x(), pos.y(), -1), new Vector3f(posEnd.x(), posEnd.y(), 1));
	}
	
	/**
	 * Request a clipping area for the text (next draw only)
	 * @param pos Start position of the clipping
	 * @param posEnd End position of the clipping
	 */
	public void setClipping(final Vector3f pos, final Vector3f posEnd) {
		// note the internal system all time request to have a bounding all time in the
		// same order
		this.clippingPosStop = Vector3f.max(pos, posEnd);
		this.clippingPosStart = Vector3f.min(pos, posEnd);
		this.clippingEnable = true;
	}
	
	/**
	 * enable/Disable the clipping (without lose the current clipping
	 *        position)
	 * newMode The new status of the clipping
	 */
	public void setClippingMode(final boolean newMode) {
		this.clippingEnable = newMode;
	}
	
	public void setClippingWidth(final Vector2f pos, final Vector2f width) {
		setClippingWidth(new Vector3f(pos.x(), pos.y(), -1), new Vector3f(width.x(), width.y(), 2));
	}
	
	/**
	 * Request a clipping area for the text (next draw only)
	 * @param pos Start position of the clipping
	 * @param width Width size of the clipping
	 */
	public void setClippingWidth(final Vector3f pos, final Vector3f width) {
		setClipping(pos, pos.add(width));
	}
	
	/**
	 * set the Color of the current foreground font
	 * @param color Color to set on foreground (for next print)
	 */
	public void setColor(final Color color) {
		this.color = color;
	}
	
	/**
	 * set the background color of the font (for selected Text (not the
	 *        global BG))
	 * @param color Color to set on background (for next print)
	 */
	public void setColorBg(final Color color) {
		this.colorBg = color;
	}

	/**
	 * Set the color used for the next drawing primitives (drawQuad, circleBorderRaw, etc.).
	 * Unlike {@link #setColor(Color)} which only stores the foreground color,
	 * this method immediately applies the color to the triangle color buffer.
	 * @param color Color to apply for next drawing operations
	 */
	public void setDrawingColor(final Color color) {
		internalSetColor(color);
	}

	/**
	 * internal add of the specific point
	 * @param point The requeste dpoint to add
	 */
	private void setPoint(final Vector3f point) {
		this.triangle[this.triElement] = point;
		this.triElement++;
		if (this.triElement >= 3) {
			generateTriangle();
		}
	}
	
	public void setPos(final float xxx, final float yyy) {
		setPos(new Vector3f(xxx, yyy, 0));
	}
	
	public void setPos(final float xxx, final float yyy, final float zzz) {
		setPos(new Vector3f(xxx, yyy, zzz));
	}
	
	public void setPos(final Vector2f pos) {
		setPos(new Vector3f(pos.x(), pos.y(), 0));
	}
	
	/**
	 * set position for the next text written
	 * @param pos Position of the text (in 3D)
	 */
	public void setPos(final Vector3f pos) {
		this.position = pos;
	}
	
	public void setRelPos(final float xxx, final float yyy) {
		this.position = this.position.add(xxx, yyy, 0);
	}
	
	/**
	 * set relative position for the next text writen
	 * @param pos ofset apply of the text (in 3D)
	 */
	public void setRelPos(final float xxx, final float yyy, final float zzz) {
		this.position = this.position.add(xxx, yyy, zzz);
	}
	
	public void setRelPos(final Vector2f pos) {
		setRelPos(new Vector3f(pos.x(), pos.y(), 0));
	}
	
	public void setRelPos(final Vector3f pos) {
		this.position = this.position.add(pos);
	}
	
	/**
	 * Specify the line thickness for the next elements
	 * @param thickness The thickness desired for the next print
	 */
	public void setThickness(final float thickness) {
		this.thickness = thickness;
		// thickness must be positive
		if (this.thickness < 0) {
			this.thickness *= -1;
		}
	}
	
	
}