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
	/** The anti-aliased fringe of the arcs goes this far outside their band (CompositingDrawing.AA_FRINGE). */
	private static final float FRINGE = 1.0f;

	/** A painter that gives the triangles it made. */
	private static final class ProbeGC extends CompositingGC {
		ProbeGC() {
			setPaintFillColor(Color.NONE);
			setPaintStrokeColor(Color.BLACK);
			setPaintStrokeWidth(STROKE);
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

		/** @return whether a triangle covers the point (x, y) */
		boolean covers(final float x, final float y) {
			for (int iii = 0; iii + 2 < this.outTriangles.size(); iii += 3) {
				if (inside(this.outTriangles.get(iii), this.outTriangles.get(iii + 1), this.outTriangles.get(iii + 2), x, y)) {
					return true;
				}
			}
			return false;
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
		// the sides at the edge, only the soft fringe of the arcs past it
		assertTrue(bounds[0] >= POSITION.x() - FRINGE - 1e-4, "left " + bounds[0]);
		assertTrue(bounds[1] >= POSITION.y() - FRINGE - 1e-4, "bottom " + bounds[1]);
		assertTrue(bounds[2] <= POSITION.x() + SIZE.x() + FRINGE + 1e-4, "right " + bounds[2]);
		assertTrue(bounds[3] <= POSITION.y() + SIZE.y() + FRINGE + 1e-4, "top " + bounds[3]);
		assertBandInside(gc);
	}

	@Test
	void theInsetsVersionStrokesTheSameBand() {
		final ProbeGC gc = new ProbeGC();
		gc.addRectangle(POSITION, POSITION.add(SIZE), new Insets(STROKE), new BorderRadius(8));
		assertBandInside(gc);
	}
}
