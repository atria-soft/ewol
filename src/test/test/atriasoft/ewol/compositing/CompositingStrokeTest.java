package test.atriasoft.ewol.compositing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.compositing.CompositingDrawing.StrokeCap;
import org.atriasoft.ewol.compositing.CompositingDrawing.StrokeJoin;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The strokes of CompositingDrawing (polyline, lineTo) are anti-aliased whatever the samples of the window: a ramp of
 * one pixel on each side, clear at its outer edge, the ink across a line equal to its width, and the joints of a
 * polyline neither open nor blended twice.
 */
class CompositingStrokeTest {
	/** How far the ramp of a stroke goes past its edge (CompositingDrawing.AA_HALF). */
	private static final float RAMP = 0.5f;

	/** A painter that gives the triangles it made. */
	private static final class ProbeGC extends CompositingGC {
		ProbeGC() {
			setColor(Color.BLACK);
		}

		int vertexCount() {
			return this.outTriangles.size();
		}

		Vector3f vertexAt(final int index) {
			return this.outTriangles.get(index);
		}

		float alphaOf(final int index) {
			return this.outColors.get(index).a();
		}

		/** @return the alpha of every triangle that holds the point, summed (more than one: blended twice) */
		float coverage(final float x, final float y) {
			float sum = 0.0f;
			for (int iii = 0; iii + 2 < this.outTriangles.size(); iii += 3) {
				final Vector3f a = this.outTriangles.get(iii);
				final Vector3f b = this.outTriangles.get(iii + 1);
				final Vector3f c = this.outTriangles.get(iii + 2);
				if (inside(a, b, c, x, y)) {
					sum += alphaAt(iii, a, b, c, x, y);
				}
			}
			return sum;
		}

		/** @return the ink along a ray: the coverage summed over its length */
		float ink(final float startX, final float startY, final float dirX, final float dirY, final float length) {
			final float step = 0.005f;
			float sum = 0.0f;
			for (float ttt = 0.0f; ttt < length; ttt += step) {
				sum += coverage(startX + dirX * ttt, startY + dirY * ttt) * step;
			}
			return sum;
		}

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

	/** The vertices at the outer edge of the ramp, half a pixel past the line, are clear; the others opaque. */
	@Test
	void theVerticesOfAStrokeCarryAFringeClearAtItsEdge() {
		final float width = 2.0f;
		final ProbeGC gc = new ProbeGC();
		gc.polyline(new float[] { 10, 20, 50, 20 }, width, StrokeJoin.MITER, StrokeCap.BUTT);
		assertTrue(gc.vertexCount() > 0, "something drawn");
		final float edge = width * 0.5f + RAMP;
		float farthest = 0.0f;
		for (int iii = 0; iii < gc.vertexCount(); iii++) {
			final Vector3f point = gc.vertexAt(iii);
			final float away = Math.abs(point.y() - 20.0f);
			farthest = Math.max(farthest, away);
			final boolean outerEdge = Math.abs(away - edge) < 1e-4f || point.x() < 10.0f - 1e-4f || point.x() > 50.0f + 1e-4f;
			assertEquals(outerEdge ? 0.0f : 1.0f, gc.alphaOf(iii), 1e-4f, "the alpha of the vertex " + point);
		}
		assertEquals(edge, farthest, 1e-4f, "the fringe goes half a pixel past the line");
		// the alpha falls to nothing at the edge, and is whole half a pixel inside it
		assertEquals(0.0f, gc.coverage(30.0f, 20.0f + edge - 0.01f), 0.02f);
		assertEquals(1.0f, gc.coverage(30.0f, 20.0f + width * 0.5f - RAMP - 0.01f), 1e-3f);
		// the ends fade the same way along the line
		assertEquals(0.0f, gc.coverage(10.0f - RAMP + 0.01f, 20.0f), 0.02f);
		assertEquals(1.0f, gc.coverage(10.0f + RAMP + 0.01f, 20.013f), 1e-3f);
	}

	/** The ink across a line is its width: a thin line keeps as much as the bare quad it once was. */
	@Test
	void theInkAcrossALineIsItsWidth() {
		for (final float width : new float[] { 0.5f, 1.0f, 1.5f, 2.0f, 4.0f }) {
			final ProbeGC gc = new ProbeGC();
			gc.polyline(new float[] { 10, 20, 50, 20 }, width, StrokeJoin.MITER, StrokeCap.BUTT);
			assertEquals(width, gc.ink(30.0f, 20.0f - width - 2.0f, 0.0f, 1.0f, 2.0f * width + 4.0f), 0.02f,
					"across a line of " + width);
			// along it: its length, the ramps of the flat ends centred on its ends
			if (width >= 1.5f) {
				assertEquals(40.0f, gc.ink(5.0f, 20.013f, 1.0f, 0.0f, 50.0f), 0.05f, "along a line of " + width);
			}
		}
		// a line of one pixel is fully opaque on its axis, as before
		final ProbeGC gc = new ProbeGC();
		gc.polyline(new float[] { 10, 20, 50, 20 }, 1.0f, StrokeJoin.MITER, StrokeCap.BUTT);
		assertEquals(1.0f, gc.coverage(30.0f, 20.013f), 0.02f);
	}

	/**
	 * Around the joints of a zigzag, no point is blended twice (the alpha of the triangles over it sums to one at most)
	 * and the outer side of each joint is whole (no gap), for both joints.
	 */
	@Test
	void theJointsOfAPolylineNeitherOpenNorOverlap() {
		final float width = 4.0f;
		final float half = width * 0.5f;
		final float[] path = { 10, 10, 30, 30, 50, 10, 70, 30, 75, 12 };
		for (final StrokeJoin join : StrokeJoin.values()) {
			final ProbeGC gc = new ProbeGC();
			gc.polyline(path, width, join, StrokeCap.ROUND);
			// a grid over the whole path, off the vertices
			for (float yyy = 4.0371f; yyy < 37.0f; yyy += 0.2513f) {
				for (float xxx = 4.0193f; xxx < 80.0f; xxx += 0.2491f) {
					final float coverage = gc.coverage(xxx, yyy);
					assertTrue(coverage <= 1.0f + 1e-3f, join + ": blended twice at " + xxx + ", " + yyy + ": " + coverage);
				}
			}
			// each joint is whole inside the core: every way around it when round; across both segments and along them
			// when sharp (a sharp turn past the miter limit is cut flat, a bevel)
			final float core = half - RAMP - 0.05f;
			for (int point = 1; point < path.length / 2 - 1; point++) {
				final float x = path[2 * point];
				final float y = path[2 * point + 1];
				for (int angle = 0; angle < 360; angle += 5) {
					final double radians = Math.toRadians(angle + 0.37);
					final float dx = (float) Math.cos(radians);
					final float dy = (float) Math.sin(radians);
					if (join == StrokeJoin.MITER && !acrossOrAlong(path, point, dx, dy)) {
						continue;
					}
					assertEquals(1.0f, gc.coverage(x + dx * core, y + dy * core), 1e-3f,
							join + ": a gap at the joint " + point + ", " + angle + " degrees");
				}
			}
			// the round ends fade as the sides
			assertEquals(1.0f, gc.coverage(10.0f - 0.71f * core, 10.0f - 0.69f * core), 1e-3f);
			assertEquals(0.0f, gc.coverage(10.0f - 0.7071f * (half + RAMP + 0.05f), 10.0f - 0.7071f * (half + RAMP + 0.05f)), 1e-6f);
		}
	}

	/**
	 * @return whether a direction from a joint goes back along the segment before it or on along the one after it (the
	 *     points there are inside one of the two segments; the wedge outside both is the corner, round, sharp or cut)
	 */
	private static boolean acrossOrAlong(final float[] path, final int point, final float dx, final float dy) {
		final float d0x = path[2 * point] - path[2 * point - 2];
		final float d0y = path[2 * point + 1] - path[2 * point - 1];
		final float d1x = path[2 * point + 2] - path[2 * point];
		final float d1y = path[2 * point + 3] - path[2 * point + 1];
		return dx * d0x + dy * d0y <= 0.0f || dx * d1x + dy * d1y >= 0.0f;
	}

	/**
	 * A turn back between short segments draws no spike: its outer corner is cut flat (or round), its inner corner kept
	 * within the segments, every vertex near the path.
	 */
	@Test
	void aSharpTurnDrawsNoSpike() {
		final float width = 3.0f;
		final float[] path = { 10, 10, 13, 10, 10.5f, 10.3f, 10.5f, 30.0f };
		for (final StrokeJoin join : StrokeJoin.values()) {
			final ProbeGC gc = new ProbeGC();
			gc.polyline(path, width, join, StrokeCap.BUTT);
			for (int iii = 0; iii < gc.vertexCount(); iii++) {
				final Vector3f vertex = gc.vertexAt(iii);
				float nearest = Float.MAX_VALUE;
				for (int point = 0; point < path.length / 2; point++) {
					nearest = Math.min(nearest, (float) Math.hypot(vertex.x() - path[2 * point], vertex.y() - path[2 * point + 1]));
				}
				final float alongTheWay = distanceToPath(path, vertex.x(), vertex.y());
				assertTrue(alongTheWay <= width * 0.5f + RAMP + 1e-3f || nearest <= (width * 0.5f + RAMP) * 1.5f,
						join + ": a vertex far from the path " + vertex);
			}
		}
	}

	private static float distanceToPath(final float[] path, final float x, final float y) {
		float best = Float.MAX_VALUE;
		for (int point = 0; point + 1 < path.length / 2; point++) {
			final float ax = path[2 * point];
			final float ay = path[2 * point + 1];
			final float bx = path[2 * point + 2];
			final float by = path[2 * point + 3];
			final float lengthSquared = (bx - ax) * (bx - ax) + (by - ay) * (by - ay);
			final float ttt = Math.max(0.0f, Math.min(1.0f, ((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / lengthSquared));
			best = Math.min(best, (float) Math.hypot(x - (ax + ttt * (bx - ax)), y - (ay + ttt * (by - ay))));
		}
		return best;
	}

	/** lineTo draws the same stroke whatever its direction (a leftward line was once skewed). */
	@Test
	void lineToHasItsWidthLeftwardToo() {
		final float width = 2.0f;
		final float[][] lines = { { 10, 20, 50, 20 }, { 50, 20, 10, 20 }, { 50, 20, 10, 40 }, { 10, 40, 50, 20 } };
		for (final float[] line : lines) {
			final ProbeGC gc = new ProbeGC();
			gc.setThickness(width);
			gc.setPos(new Vector2f(line[0], line[1]));
			gc.lineTo(new Vector2f(line[2], line[3]));
			final float dx = line[2] - line[0];
			final float dy = line[3] - line[1];
			final float length = (float) Math.sqrt(dx * dx + dy * dy);
			final float nx = -dy / length;
			final float ny = dx / length;
			final float midX = (line[0] + line[2]) * 0.5f;
			final float midY = (line[1] + line[3]) * 0.5f;
			final String what = line[0] + "," + line[1] + " to " + line[2] + "," + line[3];
			assertEquals(width, gc.ink(midX - nx * 4.0f, midY - ny * 4.0f, nx, ny, 8.0f), 0.02f, "across " + what);
			assertEquals(length, gc.ink(line[0] - dx / length * 3.0f, line[1] - dy / length * 3.0f, dx / length, dy / length,
					length + 6.0f), 0.05f, "along " + what);
		}
	}
}
