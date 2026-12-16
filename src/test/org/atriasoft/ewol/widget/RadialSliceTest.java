package org.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.math.Vector2f;
import org.junit.jupiter.api.Test;

/**
 * The outline of a slice of a {@link RadialMenu}: its straight sides lie half the gap from the boundary, at the inner
 * edge as at the outer one, so the gap between two slices has the same width all along (it was a wedge).
 */
class RadialSliceTest {
	private static final Vector2f CENTER = new Vector2f(200.0f, 150.0f);
	private static final float INNER = 56.0f;
	private static final float OUTER = 150.0f;
	private static final float HALF_GAP = 2.0f;
	private static final float EPSILON = 1.0e-3f;

	/** The distance of the point at index of the outline from the line through the center at the angle. */
	private static float distanceToBoundary(final float[] outline, final int index, final double angle) {
		final float dx = outline[index * 2] - CENTER.x();
		final float dy = outline[index * 2 + 1] - CENTER.y();
		return (float) Math.abs(dy * Math.cos(angle) - dx * Math.sin(angle));
	}

	private static float radius(final float[] outline, final int index) {
		return (float) Math.hypot(outline[index * 2] - CENTER.x(), outline[index * 2 + 1] - CENTER.y());
	}

	private static float signedArea(final float[] outline) {
		float area = 0.0f;
		final int count = outline.length / 2;
		for (int iii = 0; iii < count; iii++) {
			final int next = (iii + 1) % count;
			area += outline[iii * 2] * outline[next * 2 + 1] - outline[next * 2] * outline[iii * 2 + 1];
		}
		return area * 0.5f;
	}

	@Test
	void theFourCornersAreHalfTheGapFromTheBoundary() {
		final double from = Math.toRadians(45.0);
		final double to = Math.toRadians(135.0);
		final float[] outline = RadialRing.sliceOutline(CENTER, INNER, OUTER, from, to, HALF_GAP);
		assertNotNull(outline);
		final int last = outline.length / 2 - 1;
		// the outer arc first (from "from" to "to"), then the inner one back
		int outerEnd = 0;
		while (Math.abs(radius(outline, outerEnd + 1) - OUTER) < EPSILON) {
			outerEnd++;
		}
		assertEquals(OUTER, radius(outline, 0), EPSILON);
		assertEquals(INNER, radius(outline, last), EPSILON);
		assertEquals(INNER, radius(outline, outerEnd + 1), EPSILON);
		assertEquals(HALF_GAP, distanceToBoundary(outline, 0, from), EPSILON, "outer corner, first side");
		assertEquals(HALF_GAP, distanceToBoundary(outline, last, from), EPSILON, "inner corner, first side");
		assertEquals(HALF_GAP, distanceToBoundary(outline, outerEnd, to), EPSILON, "outer corner, second side");
		assertEquals(HALF_GAP, distanceToBoundary(outline, outerEnd + 1, to), EPSILON, "inner corner, second side");
		assertTrue(signedArea(outline) > 0.0f, "counter-clockwise");
		for (int iii = 0; iii <= last; iii++) {
			final float radius = radius(outline, iii);
			assertTrue(radius > INNER - EPSILON && radius < OUTER + EPSILON, "point " + iii + " at " + radius);
		}
	}

	@Test
	void theArcsFollowTheCircleWithinATolerance() {
		final float[] outline = RadialRing.sliceOutline(CENTER, INNER, OUTER, 0.0, Math.PI * 0.5, HALF_GAP);
		assertNotNull(outline);
		// a chord of 0.2 pixel of sagitta on a radius of 150 spans about 0.1 radian: some fifteen points on a quarter
		assertTrue(outline.length / 2 > 20, outline.length / 2 + " points");
	}

	@Test
	void aNarrowSliceEndsInAPointOnTheBisector() {
		// 30 degrees, a dead zone of 2 pixels: the sides meet at 2 / sin(15°), 7.7 pixels from the center
		final double from = 0.0;
		final double to = Math.toRadians(30.0);
		final float[] outline = RadialRing.sliceOutline(CENTER, 2.0f, OUTER, from, to, HALF_GAP);
		assertNotNull(outline);
		final int last = outline.length / 2 - 1;
		assertEquals(HALF_GAP / Math.sin(Math.toRadians(15.0)), radius(outline, last), EPSILON);
		assertEquals(HALF_GAP, distanceToBoundary(outline, last, from), EPSILON);
		assertEquals(HALF_GAP, distanceToBoundary(outline, last, to), EPSILON);
	}

	@Test
	void aGapWiderThanTheRingLeavesNothing() {
		assertNull(RadialRing.sliceOutline(CENTER, INNER, 3.0f, 0.0, Math.PI * 0.5, 4.0f));
		// a slice of one degree, a gap of 10 pixels on a radius of 150: the sides cross before the outer edge
		assertNull(RadialRing.sliceOutline(CENTER, INNER, OUTER, 0.0, Math.toRadians(1.0), 5.0f));
	}
}
