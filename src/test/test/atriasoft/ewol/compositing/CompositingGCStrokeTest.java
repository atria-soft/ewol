package test.atriasoft.ewol.compositing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The three addRectangle of CompositingGC stroke the same way: inside the rectangle, a band of the stroke width along
 * every side (around the corners too when they are rounded).
 */
class CompositingGCStrokeTest {
	private static final Vector2f POSITION = new Vector2f(10, 10);
	private static final Vector2f SIZE = new Vector2f(40, 20);
	private static final float STROKE = 6.0f;
	/** The anti-aliased fringe of a rounded shape goes this far outside it, fading to clear (CompositingDrawing.AA_HALF). */
	private static final float FRINGE = 0.5f;

	/** A painter that gives the triangles it made. */
	private static final class ProbeGC extends CompositingGC {
		ProbeGC() {
			setPaintFillColor(Color.NONE);
			setPaintStrokeColor(Color.BLACK);
			setPaintStrokeWidth(STROKE);
		}

		/**
		 * @return the ink across the band along a ray: the alpha of the triangles summed, from the start over the
		 *     length (the core and the fringes of a band do not overlap)
		 */
		float ink(final float startX, final float startY, final float dirX, final float dirY, final float length) {
			final float step = 0.005f;
			float sum = 0.0f;
			for (float ttt = 0.0f; ttt < length; ttt += step) {
				final float x = startX + dirX * ttt;
				final float y = startY + dirY * ttt;
				for (int iii = 0; iii + 2 < this.outTriangles.size(); iii += 3) {
					final Vector3f a = this.outTriangles.get(iii);
					final Vector3f b = this.outTriangles.get(iii + 1);
					final Vector3f c = this.outTriangles.get(iii + 2);
					if (inside(a, b, c, x, y)) {
						sum += alphaAt(iii, a, b, c, x, y) * step;
					}
				}
			}
			return sum;
		}

		/** @return min x, min y, max x, max y of the points drawn */
		float[] bounds() {
			final float[] out = { Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE };
			for (final Vector3f point : this.outTriangles) {
				out[0] = Math.min(out[0], point.x());
				out[1] = Math.min(out[1], point.y());
				out[2] = Math.max(out[2], point.x());
				out[3] = Math.max(out[3], point.y());
			}
			return out;
		}

		/**
		 * @return whether a triangle paints the point (x, y): it lies in the triangle and the alpha of the vertices,
		 *     interpolated there, is not zero (the clear edge of an anti-aliased fringe paints nothing)
		 */
		boolean covers(final float x, final float y) {
			for (int iii = 0; iii + 2 < this.outTriangles.size(); iii += 3) {
				final Vector3f a = this.outTriangles.get(iii);
				final Vector3f b = this.outTriangles.get(iii + 1);
				final Vector3f c = this.outTriangles.get(iii + 2);
				if (inside(a, b, c, x, y) && alphaAt(iii, a, b, c, x, y) > 0.01f) {
					return true;
				}
			}
			return false;
		}

		/** The alpha of the triangle starting at index, interpolated at (x, y). */
		private float alphaAt(final int index, final Vector3f a, final Vector3f b, final Vector3f c, final float x,
				final float y) {
			final float area = side(a, b, c.x(), c.y());
			if (area == 0.0f) {
				return 0.0f;
			}
			final float wa = side(b, c, x, y) / area;
			final float wb = side(c, a, x, y) / area;
			final float wc = 1.0f - wa - wb;
			return wa * this.outColors.get(index).a() + wb * this.outColors.get(index + 1).a()
					+ wc * this.outColors.get(index + 2).a();
		}

		private static float side(final Vector3f a, final Vector3f b, final float x, final float y) {
			return (b.x() - a.x()) * (y - a.y()) - (b.y() - a.y()) * (x - a.x());
		}

		private static boolean inside(final Vector3f a, final Vector3f b, final Vector3f c, final float x, final float y) {
			final float d1 = side(a, b, x, y);
			final float d2 = side(b, c, x, y);
			final float d3 = side(c, a, x, y);
			final boolean negative = d1 < 0 || d2 < 0 || d3 < 0;
			final boolean positive = d1 > 0 || d2 > 0 || d3 > 0;
			return !(negative && positive);
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	/** The middle of each side, just inside the rectangle and just outside the band. */
	private static void assertBandInside(final ProbeGC gc) {
		final float midX = POSITION.x() + SIZE.x() * 0.5f;
		final float midY = POSITION.y() + SIZE.y() * 0.5f;
		final float left = POSITION.x();
		final float bottom = POSITION.y();
		final float right = POSITION.x() + SIZE.x();
		final float top = POSITION.y() + SIZE.y();
		// each side has its band, the whole stroke width inside
		assertTrue(gc.covers(left + 0.5f, midY), "left side");
		assertTrue(gc.covers(left + STROKE - 0.5f, midY), "left side, its whole width");
		assertTrue(gc.covers(right - 0.5f, midY), "right side");
		assertTrue(gc.covers(midX, bottom + 0.5f), "bottom side");
		assertTrue(gc.covers(midX, top - 0.5f), "top side");
		assertTrue(gc.covers(midX, top - STROKE + 0.5f), "top side, its whole width");
		// nothing outside the rectangle, nothing past the band
		assertFalse(gc.covers(left - 0.5f, midY), "outside the left side");
		assertFalse(gc.covers(midX, top + 0.5f), "outside the top side");
		assertFalse(gc.covers(left + STROKE + 0.5f, midY), "inside the band");
		assertFalse(gc.covers(midX, midY), "the middle");
	}

	@Test
	void aSquareRectangleIsStrokedInside() {
		final ProbeGC gc = new ProbeGC();
		gc.addRectangle(POSITION, SIZE);
		final float[] bounds = gc.bounds();
		assertEquals(POSITION.x(), bounds[0], 1e-4);
		assertEquals(POSITION.y(), bounds[1], 1e-4);
		assertEquals(POSITION.x() + SIZE.x(), bounds[2], 1e-4);
		assertEquals(POSITION.y() + SIZE.y(), bounds[3], 1e-4);
		assertBandInside(gc);
	}

	@Test
	void aRoundedRectangleIsStrokedInsideAsTheOthers() {
		final ProbeGC gc = new ProbeGC();
		gc.addRectangle(POSITION, SIZE, new Vector2f(8, 8));
		final float[] bounds = gc.bounds();
		// only the soft fringe past the edge, sides and arcs alike
		assertTrue(bounds[0] >= POSITION.x() - FRINGE - 1e-4, "left " + bounds[0]);
		assertTrue(bounds[1] >= POSITION.y() - FRINGE - 1e-4, "bottom " + bounds[1]);
		assertTrue(bounds[2] <= POSITION.x() + SIZE.x() + FRINGE + 1e-4, "right " + bounds[2]);
		assertTrue(bounds[3] <= POSITION.y() + SIZE.y() + FRINGE + 1e-4, "top " + bounds[3]);
		assertBandInside(gc);
	}

	/**
	 * A thin border carries as much ink across an arc as across a side: the width of an arc of a band of one pixel
	 * rounds just under one, and its line once faded over half the ramp, half as dark as the sides.
	 */
	@Test
	void aThinBorderIsAsDarkAlongTheArcsAsAlongTheSides() {
		final float radius = 24.0f;
		final Vector2f size = new Vector2f(96, 64);
		for (final float width : new float[] { 0.5f, 1.0f, 2.0f }) {
			final ProbeGC gc = new ProbeGC();
			gc.addRectangle(POSITION, size, new Insets(width), new BorderRadius(radius));
			final float side = gc.ink(POSITION.x() - 2.0f, POSITION.y() + size.y() * 0.5f, 1.0f, 0.0f, width + 4.0f);
			// across the bottom left arc, at 45 degrees, from outside to inside
			final float diagonal = (float) Math.sqrt(0.5);
			final float distance = radius + 2.0f;
			final float arc = gc.ink(POSITION.x() + radius - diagonal * distance, POSITION.y() + radius - diagonal * distance,
					diagonal, diagonal, width + 4.0f);
			assertEquals(width, side, 0.03f, "the ink across the side, border " + width);
			assertEquals(width, arc, 0.03f, "the ink across the arc, border " + width);
		}
	}

	/**
	 * A border on one side alone (the line under the bar of a TabView, the underline of its tab): the side keeps its
	 * whole width up to the corners, and the sides without border draw nothing, not even the fading line that a miter
	 * between two widths once drew up the right and left sides.
	 */
	@Test
	void aBorderOnOneSideAloneDrawsNothingAlongTheOthers() {
		final Vector2f size = new Vector2f(96, 30);
		final float right = POSITION.x() + size.x();
		for (final float width : new float[] { 1.0f, 2.0f }) {
			for (final BorderRadius radius : new BorderRadius[] { BorderRadius.ZERO, new BorderRadius(4, 4, 0, 0) }) {
				final ProbeGC gc = new ProbeGC();
				gc.addRectangle(POSITION, size, new Insets(0, 0, width, 0), radius);
				final String what = "border " + width + ", radius " + radius;
				// the bottom side, in its middle and one pixel from its right end: its whole width
				assertEquals(width, gc.ink(POSITION.x() + size.x() * 0.5f, POSITION.y() - 2.0f, 0.0f, 1.0f, width + 4.0f),
						0.03f, "the bottom side, " + what);
				assertEquals(width, gc.ink(right - 1.0f, POSITION.y() - 2.0f, 0.0f, 1.0f, width + 4.0f), 0.03f,
						"the end of the bottom side, " + what);
				// across the right and left sides, above the bottom one: nothing
				for (final float yyy : new float[] { POSITION.y() + width + 1.5f, POSITION.y() + size.y() * 0.5f }) {
					assertEquals(0.0f, gc.ink(right + 2.0f, yyy, -1.0f, 0.0f, 6.0f), 0.01f, "the right side, " + what);
					assertEquals(0.0f, gc.ink(POSITION.x() - 2.0f, yyy, 1.0f, 0.0f, 6.0f), 0.01f, "the left side, " + what);
				}
			}
		}
	}

	@Test
	void theInsetsVersionStrokesTheSameBand() {
		final ProbeGC gc = new ProbeGC();
		gc.addRectangle(POSITION, SIZE, new Insets(STROKE), new BorderRadius(8));
		assertBandInside(gc);
	}
}
