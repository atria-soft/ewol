package test.atriasoft.ewol.compositing;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.compositing.BoxShape;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.Gradient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The shapes of a box (corner kinds, polygons, SVG paths): each fills its contour without crack nor overlap, concave
 * or not; its border stays inside it; a gradient follows it; its shadow fades around it.
 */
class CompositingShapeTest {
	private static final Vector2f POSITION = new Vector2f(10, 20);
	private static final Vector2f SIZE = new Vector2f(120, 60);
	private static final float X0 = POSITION.x();
	private static final float Y0 = POSITION.y();
	private static final float X1 = POSITION.x() + SIZE.x();
	private static final float Y1 = POSITION.y() + SIZE.y();
	private static final BorderRadius RADIUS = new BorderRadius(14);
	private static final Color RED = new Color(1.0f, 0.0f, 0.0f, 1.0f);
	private static final Color GREEN = new Color(0.0f, 1.0f, 0.0f, 1.0f);
	private static final Color BLUE = new Color(0.0f, 0.0f, 1.0f, 1.0f);
	/** A five pointed star: concave, sharp points. */
	private static final String STAR = "M 50 0 L 61 35 L 98 35 L 68 57 L 79 91 L 50 70 L 21 91 L 32 57 L 2 35 L 39 35 Z";

	/** A painter that gives the triangles it made and their colors. */
	private static final class ProbeGC extends CompositingGC {
		List<Vector3f> points() {
			return this.outTriangles;
		}

		List<Color> colors() {
			return this.outColors;
		}

		int hits(final float x, final float y) {
			int out = 0;
			for (int iii = 0; iii + 2 < this.outTriangles.size(); iii += 3) {
				if (weights(iii, x, y) != null) {
					out++;
				}
			}
			return out;
		}

		/** The triangles over a point, or over a point next to it when it is on the edge of two of them. */
		int covers(final float x, final float y) {
			final int hits = hits(x, y);
			return hits != 0 ? hits : hits(x + 0.031f, y - 0.047f);
		}

		/** The color at a point (next to it when on the edge of two triangles), null where nothing is drawn. */
		Color colorAt(final float x, final float y) {
			final Color color = colorExactlyAt(x, y);
			return color != null ? color : colorExactlyAt(x + 0.031f, y - 0.047f);
		}

		private Color colorExactlyAt(final float x, final float y) {
			for (int iii = 0; iii + 2 < this.outTriangles.size(); iii += 3) {
				final float[] weight = weights(iii, x, y);
				if (weight != null) {
					final Color a = this.outColors.get(iii);
					final Color b = this.outColors.get(iii + 1);
					final Color c = this.outColors.get(iii + 2);
					return new Color(a.r() * weight[0] + b.r() * weight[1] + c.r() * weight[2],
							a.g() * weight[0] + b.g() * weight[1] + c.g() * weight[2],
							a.b() * weight[0] + b.b() * weight[1] + c.b() * weight[2],
							a.a() * weight[0] + b.a() * weight[1] + c.a() * weight[2]);
				}
			}
			return null;
		}

		private float[] weights(final int index, final float x, final float y) {
			final Vector3f a = this.outTriangles.get(index);
			final Vector3f b = this.outTriangles.get(index + 1);
			final Vector3f c = this.outTriangles.get(index + 2);
			final float area = side(a, b, c.x(), c.y());
			if (Math.abs(area) < 1.0e-6f) {
				return null;
			}
			final float wa = side(b, c, x, y) / area;
			final float wb = side(c, a, x, y) / area;
			final float wc = 1.0f - wa - wb;
			final float margin = 1.0e-4f;
			if (wa < margin || wb < margin || wc < margin) {
				return null;
			}
			return new float[] { wa, wb, wc };
		}

		private static float side(final Vector3f a, final Vector3f b, final float x, final float y) {
			return (b.x() - a.x()) * (y - a.y()) - (b.y() - a.y()) * (x - a.x());
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static BoxShape[] shapes() {
		return new BoxShape[] { BoxShape.parseCorners("bevel"), BoxShape.parseCorners("notch"),
				BoxShape.parseCorners("scoop"), BoxShape.parseCorners("squircle"),
				BoxShape.parseCorners("bevel round notch square"), BoxShape.parse("hexagon"), BoxShape.parse("octagon"),
				BoxShape.parse("diamond"), BoxShape.parse("arrow-right"), BoxShape.parse("chevron-left"),
				BoxShape.parse("banner"), BoxShape.parse("ribbon"), BoxShape.path(STAR),
				BoxShape.parse("polygon(0% 0%, 100% 0%, 100% 100%, 50% 30%, 0% 100%)"),
				BoxShape.parse("path('M 0 0 C 40 0 60 40 100 40 L 100 100 L 0 100 Z')") };
	}

	/** The distance from a point to the contour, negative inside. */
	private static float signedDistance(final float[] outline, final float x, final float y) {
		float best = Float.MAX_VALUE;
		final int count = outline.length / 2;
		for (int iii = 0; iii < count; iii++) {
			final int next = (iii + 1) % count;
			final float ax = outline[iii * 2];
			final float ay = outline[iii * 2 + 1];
			final float dx = outline[next * 2] - ax;
			final float dy = outline[next * 2 + 1] - ay;
			final float length = dx * dx + dy * dy;
			final float ratio = length <= 0.0f ? 0.0f : Math.max(0.0f, Math.min(1.0f, ((x - ax) * dx + (y - ay) * dy) / length));
			best = Math.min(best, (float) Math.hypot(x - ax - dx * ratio, y - ay - dy * ratio));
		}
		return BoxShape.contains(outline, x, y) ? -best : best;
	}

	/** Whether a point is near a point of the contour, where the fringe of a sharp point reaches farther (its miter). */
	private static boolean nearAPoint(final float[] outline, final float x, final float y) {
		for (int iii = 0; iii < outline.length / 2; iii++) {
			if (Math.hypot(x - outline[iii * 2], y - outline[iii * 2 + 1]) < 2.1) {
				return true;
			}
		}
		return false;
	}

	private static ProbeGC fill(final BoxShape shape, final Gradient gradient, final Insets border, final Color fill) {
		final ProbeGC gc = new ProbeGC();
		gc.setPaintFillColor(fill);
		gc.setPaintFillGradient(gradient);
		gc.setPaintStrokeColor(BLUE);
		gc.addShape(POSITION, SIZE, border, RADIUS, shape, 1.0f);
		return gc;
	}

	private static void assertColor(final Color expected, final Color actual, final float tolerance, final String where) {
		assertTrue(actual != null && Math.abs(expected.r() - actual.r()) <= tolerance
				&& Math.abs(expected.g() - actual.g()) <= tolerance && Math.abs(expected.b() - actual.b()) <= tolerance
				&& Math.abs(expected.a() - actual.a()) <= tolerance, where + ": " + expected + " != " + actual);
	}

	@Test
	void eachShapeFillsItsContourOnceWithoutCrack() {
		for (final Gradient gradient : new Gradient[] { null, Gradient.radial(RED, GREEN, BLUE) }) {
			for (final BoxShape shape : shapes()) {
				final ProbeGC gc = fill(shape, gradient, Insets.ZERO, RED);
				final float[] outline = shape.outline(X0, Y0, X1, Y1, RADIUS, 1.0f);
				for (float x = X0 - 3.13f; x < X1 + 3; x += 1.37f) {
					for (float y = Y0 - 3.29f; y < Y1 + 3; y += 1.41f) {
						final float distance = signedDistance(outline, x, y);
						final int hits = gc.covers(x, y);
						final String where = shape + " (" + gradient + ") at " + x + "," + y + " (" + distance + ")";
						if (distance < -0.6f) {
							assertEquals(1, hits, "inside: " + where);
						} else if (distance > 0.6f && !nearAPoint(outline, x, y)) {
							assertEquals(0, hits, "outside: " + where);
						} else {
							assertTrue(hits <= 1, "overlap: " + where);
						}
					}
				}
			}
		}
	}

	@Test
	void aBorderStaysInsideTheContour() {
		for (final BoxShape shape : shapes()) {
			final ProbeGC gc = fill(shape, null, new Insets(4), Color.NONE);
			final float[] outline = shape.outline(X0, Y0, X1, Y1, RADIUS, 1.0f);
			for (float x = X0 - 3.13f; x < X1 + 3; x += 1.37f) {
				for (float y = Y0 - 3.29f; y < Y1 + 3; y += 1.41f) {
					final float distance = signedDistance(outline, x, y);
					final String where = shape + " at " + x + "," + y + " (" + distance + ")";
					if (distance > 0.6f && !nearAPoint(outline, x, y)) {
						assertEquals(0, gc.covers(x, y), "outside: " + where);
					} else if (distance < -0.7f && distance > -3.3f) {
						assertTrue(gc.covers(x, y) >= 1, "in the band: " + where);
						// blue, its inner fringe fading (or thinner near a sharp point, where the move inward is limited)
						final Color band = gc.colorAt(x, y);
						assertColor(BLUE, new Color(band.r(), band.g(), band.b(), 1.0f), 0.001f, where);
						assertTrue(band.a() > 0.0f, where);
					} else if (distance < -17.0f) {
						assertEquals(0, gc.covers(x, y), "inside the band: " + where);
					}
				}
			}
		}
	}

	@Test
	void aBorderOverAFillHidesItsEdge() {
		final BoxShape shape = BoxShape.parse("hexagon");
		final ProbeGC gc = fill(shape, null, new Insets(4), RED);
		final float[] outline = shape.outline(X0, Y0, X1, Y1, RADIUS, 1.0f);
		// the fill stops hard in the middle of the border, nothing out of the contour
		for (float x = X0 - 3.13f; x < X1 + 3; x += 1.37f) {
			for (float y = Y0 - 3.29f; y < Y1 + 3; y += 1.41f) {
				if (signedDistance(outline, x, y) > 0.6f && !nearAPoint(outline, x, y)) {
					assertEquals(0, gc.covers(x, y), "outside at " + x + "," + y);
				}
			}
		}
		assertColor(RED, gc.colorAt((X0 + X1) * 0.5f + 0.3f, (Y0 + Y1) * 0.5f + 0.3f), 0.001f, "the middle");
	}

	@Test
	void aGradientFollowsTheShape() {
		for (final Gradient gradient : new Gradient[] { Gradient.linear(90, RED, GREEN, BLUE), Gradient.radial(RED, GREEN, BLUE) }) {
			for (final BoxShape shape : shapes()) {
				final ProbeGC gc = fill(shape, gradient, Insets.ZERO, RED);
				final float[] outline = shape.outline(X0, Y0, X1, Y1, RADIUS, 1.0f);
				for (float x = X0 + 2.13f; x < X1 - 2; x += 3.71f) {
					for (float y = Y0 + 2.29f; y < Y1 - 2; y += 3.37f) {
						if (signedDistance(outline, x, y) > -1.0f) {
							continue;
						}
						final Color actual = gc.colorAt(x, y);
						// a radial gradient is a cone: linear on small triangles only, less so near its center
						final float tolerance = gradient.getKind() == Gradient.Kind.RADIAL ? 0.08f : 0.01f;
						assertColor(gradient.colorAt(x, y, X0, Y0, X1, Y1), actual, tolerance,
								shape + " " + gradient + " at " + x + "," + y);
					}
				}
			}
		}
	}

	@Test
	void aPlainShapeIsTheRoundedRectangle() {
		final ProbeGC rectangle = new ProbeGC();
		rectangle.setPaintFillColor(RED);
		rectangle.setPaintStrokeColor(BLUE);
		rectangle.addRectangle(POSITION, SIZE, new Insets(3), RADIUS);
		for (final BoxShape shape : new BoxShape[] { null, BoxShape.NONE, BoxShape.parseCorners("round") }) {
			final ProbeGC gc = fill(shape, null, new Insets(3), RED);
			assertEquals(rectangle.points(), gc.points(), "the same triangles for " + shape);
		}
		assertNull(new ProbeGC().addShape(POSITION, SIZE, Insets.ZERO, RADIUS, BoxShape.NONE, 1.0f));
	}

	@Test
	void theCornersAreCutByTheRadius() {
		final float[] bevel = BoxShape.parseCorners("bevel").outline(0, 0, 100, 50, new BorderRadius(10), 1.0f);
		assertEquals(8, bevel.length / 2);
		assertFalse(BoxShape.contains(bevel, 1, 1));
		assertTrue(BoxShape.contains(bevel, 6, 6));
		final float[] notch = BoxShape.parseCorners("notch").outline(0, 0, 100, 50, new BorderRadius(10), 1.0f);
		assertEquals(12, notch.length / 2);
		assertFalse(BoxShape.contains(notch, 9, 9));
		assertTrue(BoxShape.contains(notch, 11, 9));
		final float[] scoop = BoxShape.parseCorners("scoop").outline(0, 0, 100, 50, new BorderRadius(10), 1.0f);
		assertFalse(BoxShape.contains(scoop, 6, 6));
		assertTrue(BoxShape.contains(scoop, 9, 9));
		// four values: top left, top right, bottom right, bottom left (y goes up: the top left is at 0,50)
		final float[] mixed = BoxShape.parseCorners("bevel square square square").outline(0, 0, 100, 50,
				new BorderRadius(10), 1.0f);
		assertFalse(BoxShape.contains(mixed, 1, 49));
		assertTrue(BoxShape.contains(mixed, 99, 49));
		assertTrue(BoxShape.contains(mixed, 1, 1));
	}

	@Test
	void aPolygonIsInPercentAndPixels() {
		final float[] outline = BoxShape.parse("polygon(0% 0%, calc(100% - 10px) 0%, 100% 50%, calc(100% - 10px) 100%, 0 100%)")
				.outline(0, 0, 100, 40, BorderRadius.ZERO, 2.0f);
		// y goes down in the polygon (CSS), up in the contour; the pixels scaled by 2
		assertArrayEquals(new float[] { 0, 0, 80, 0, 100, 20, 80, 40, 0, 40 }, sorted(outline), 1.0e-4f);
	}

	/** The points from the one at the origin, counter-clockwise. */
	private static float[] sorted(final float[] outline) {
		int first = 0;
		for (int iii = 0; iii < outline.length / 2; iii++) {
			if (outline[iii * 2] == 0 && outline[iii * 2 + 1] == 0) {
				first = iii;
			}
		}
		final float[] out = new float[outline.length];
		for (int iii = 0; iii < outline.length / 2; iii++) {
			final int from = (first + iii) % (outline.length / 2);
			out[iii * 2] = outline[from * 2];
			out[iii * 2 + 1] = outline[from * 2 + 1];
		}
		return out;
	}

	@Test
	void aShadowFadesAroundTheShape() {
		final BoxShape shape = BoxShape.parse("hexagon");
		final float[] outline = shape.outline(X0, Y0, X1, Y1, RADIUS, 1.0f);
		final ProbeGC gc = new ProbeGC();
		gc.shapeShadow(outline, 0.0f, 8.0f, Color.BLACK);
		for (float x = X0 - 9.13f; x < X1 + 9; x += 1.37f) {
			for (float y = Y0 - 9.29f; y < Y1 + 9; y += 1.41f) {
				final float distance = signedDistance(outline, x, y);
				final int hits = gc.covers(x, y);
				assertTrue(hits <= 1, "overlap at " + x + "," + y);
				if (distance < -4.5f) {
					assertColor(Color.BLACK, gc.colorAt(x, y), 0.001f, "core at " + x + "," + y);
				} else if (distance > 8.5f) {
					assertEquals(0, hits, "beyond the blur at " + x + "," + y);
				} else if (distance > 0.5f && distance < 3.5f) {
					final Color color = gc.colorAt(x, y);
					assertTrue(color != null && color.a() > 0.0f && color.a() < 0.6f, "fading at " + x + "," + y + ": " + color);
				}
			}
		}
	}

	@Test
	void aGlowGrowsByItsSpread() {
		final float[] outline = BoxShape.parse("diamond").outline(X0, Y0, X1, Y1, RADIUS, 1.0f);
		final ProbeGC gc = new ProbeGC();
		gc.shapeShadow(outline, 6.0f, 0.0f, Color.WHITE);
		assertEquals(1, gc.covers((X0 + X1) * 0.5f + 0.3f, Y1 + 4.0f), "within the spread");
		assertEquals(0, gc.covers((X0 + X1) * 0.5f + 0.3f, Y1 + 8.0f), "beyond the spread");
	}
}
