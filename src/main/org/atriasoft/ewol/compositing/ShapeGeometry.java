/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.util.Arrays;
import java.util.List;

/**
 * The geometry of the contours of {@link BoxShape}: polygons given as x, y of each point, counter-clockwise (y going
 * up). Their triangles (ear clipping, so a concave polygon fills right), the vector that moves each point one pixel
 * outward (a miter, clamped at a sharp point), and the contour moved inward by a border.
 */
final class ShapeGeometry {
	/** Two points closer than this are one. */
	private static final float SAME = 1.0e-3f;

	private ShapeGeometry() {}

	/** The signed area of a polygon: positive when counter-clockwise (y going up). */
	static float signedArea(final float[] xy) {
		final int count = xy.length / 2;
		double area = 0.0;
		for (int iii = 0; iii < count; iii++) {
			final int next = (iii + 1) % count;
			area += (double) xy[iii * 2] * xy[next * 2 + 1] - (double) xy[next * 2] * xy[iii * 2 + 1];
		}
		return (float) (area * 0.5);
	}

	/**
	 * A polygon without two points at the same place in a row (the last and the first one included), turned
	 * counter-clockwise.
	 * @param points x, y of each point
	 * @return the polygon
	 */
	static float[] clean(final List<Float> points) {
		final float[] kept = new float[points.size()];
		int count = 0;
		for (int iii = 0; iii + 1 < points.size(); iii += 2) {
			final float xxx = points.get(iii);
			final float yyy = points.get(iii + 1);
			if (count >= 2 && Math.abs(kept[count - 2] - xxx) < SAME && Math.abs(kept[count - 1] - yyy) < SAME) {
				continue;
			}
			kept[count++] = xxx;
			kept[count++] = yyy;
		}
		while (count >= 4 && Math.abs(kept[count - 2] - kept[0]) < SAME && Math.abs(kept[count - 1] - kept[1]) < SAME) {
			count -= 2;
		}
		final float[] out = Arrays.copyOf(kept, count);
		if (signedArea(out) < 0.0f) {
			for (int iii = 0, jjj = out.length / 2 - 1; iii < jjj; iii++, jjj--) {
				final float xxx = out[iii * 2];
				final float yyy = out[iii * 2 + 1];
				out[iii * 2] = out[jjj * 2];
				out[iii * 2 + 1] = out[jjj * 2 + 1];
				out[jjj * 2] = xxx;
				out[jjj * 2 + 1] = yyy;
			}
		}
		return out;
	}

	/** The outward unit normal of the edge from point a to point b (its right side), x then y; null when a is b. */
	private static float[] normal(final float[] xy, final int a, final int b) {
		final float dx = xy[b * 2] - xy[a * 2];
		final float dy = xy[b * 2 + 1] - xy[a * 2 + 1];
		final float length = (float) Math.sqrt(dx * dx + dy * dy);
		if (length < 1.0e-6f) {
			return null;
		}
		return new float[] { dy / length, -dx / length };
	}

	/** The normals of the edge before and the edge after each point: n1x, n1y, n2x, n2y per point. */
	private static float[] edgeNormals(final float[] xy) {
		final int count = xy.length / 2;
		final float[] out = new float[count * 4];
		for (int iii = 0; iii < count; iii++) {
			final int prev = (iii + count - 1) % count;
			final int next = (iii + 1) % count;
			float[] before = normal(xy, prev, iii);
			float[] after = normal(xy, iii, next);
			if (before == null) {
				before = after;
			}
			if (after == null) {
				after = before;
			}
			if (before == null) {
				before = new float[] { 0.0f, 1.0f };
				after = before;
			}
			out[iii * 4] = before[0];
			out[iii * 4 + 1] = before[1];
			out[iii * 4 + 2] = after[0];
			out[iii * 4 + 3] = after[1];
		}
		return out;
	}

	/**
	 * The vector of each point that moves both edges at it one pixel outward (a miter), no longer than the limit (a
	 * sharp point is cut).
	 * @param xy the polygon, counter-clockwise
	 * @param limit the longest vector
	 * @return x, y of each vector
	 */
	static float[] miters(final float[] xy, final float limit) {
		final int count = xy.length / 2;
		final float[] normals = edgeNormals(xy);
		final float[] out = new float[count * 2];
		for (int iii = 0; iii < count; iii++) {
			final float n1x = normals[iii * 4];
			final float n1y = normals[iii * 4 + 1];
			final float n2x = normals[iii * 4 + 2];
			final float n2y = normals[iii * 4 + 3];
			final float denominator = 1.0f + n1x * n2x + n1y * n2y;
			float vx;
			float vy;
			if (denominator < 1.0e-3f) {
				// the contour turns back on itself: the point moves along the edge it ends
				vx = -n1y * limit;
				vy = n1x * limit;
			} else {
				vx = (n1x + n2x) / denominator;
				vy = (n1y + n2y) / denominator;
			}
			final float length = (float) Math.sqrt(vx * vx + vy * vy);
			if (length > limit) {
				vx *= limit / length;
				vy *= limit / length;
			}
			out[iii * 2] = vx;
			out[iii * 2 + 1] = vy;
		}
		return out;
	}

	/**
	 * The polygon moved by a distance along the miters, outward (a negative one inward).
	 * @param xy the polygon
	 * @param miters its miters ({@link #miters})
	 * @param distance the distance in pixels
	 * @return the moved polygon
	 */
	static float[] grow(final float[] xy, final float[] miters, final float distance) {
		final float[] out = new float[xy.length];
		for (int iii = 0; iii < xy.length; iii++) {
			out[iii] = xy[iii] + miters[iii] * distance;
		}
		return out;
	}

	/**
	 * The polygon moved inward by a border of a width per side: an edge moves by the width of the side it faces (a
	 * slanted one by a mix of the two), each point where its two edges meet, no farther than the limit times the width.
	 * @param xy the polygon, counter-clockwise
	 * @param left the width of the left side
	 * @param right the width of the right side
	 * @param bottom the width of the bottom side
	 * @param top the width of the top side
	 * @param limit the longest move, in widths
	 * @return the moved polygon (as many points; an edge shorter than the move collapses, its two points then meet)
	 */
	static float[] inset(final float[] xy, final float left, final float right, final float bottom, final float top,
			final float limit) {
		final int count = xy.length / 2;
		// each edge (from point k to point k + 1): its outward normal and how far it moves
		final float[] normals = new float[count * 2];
		final float[] moves = new float[count];
		final boolean[] alive = new boolean[count];
		int living = 0;
		for (int iii = 0; iii < count; iii++) {
			final float[] normal = normal(xy, iii, (iii + 1) % count);
			if (normal != null) {
				normals[iii * 2] = normal[0];
				normals[iii * 2 + 1] = normal[1];
				moves[iii] = normal[0] * normal[0] * (normal[0] > 0 ? right : left)
						+ normal[1] * normal[1] * (normal[1] > 0 ? top : bottom);
				alive[iii] = true;
				living++;
			}
		}
		final float[] out = new float[xy.length];
		if (living < 3) {
			System.arraycopy(xy, 0, out, 0, xy.length);
			return out;
		}
		// an edge shorter than the move turns over once moved: it goes, its neighbours meet, until none turns over
		for (int pass = 0; pass < count; pass++) {
			for (int iii = 0; iii < count; iii++) {
				insetPoint(xy, iii, normals, moves, alive, limit, out);
			}
			int dropped = 0;
			for (int iii = 0; iii < count && living - dropped > 3; iii++) {
				final int next = (iii + 1) % count;
				if (alive[iii] && (out[next * 2] - out[iii * 2]) * (xy[next * 2] - xy[iii * 2])
						+ (out[next * 2 + 1] - out[iii * 2 + 1]) * (xy[next * 2 + 1] - xy[iii * 2 + 1]) < 0.0f) {
					alive[iii] = false;
					dropped++;
				}
			}
			if (dropped == 0) {
				break;
			}
			living -= dropped;
		}
		return out;
	}

	/** One point of {@link #inset}: where the edges alive before and after it meet once moved. */
	private static void insetPoint(final float[] xy, final int point, final float[] normals, final float[] moves,
			final boolean[] alive, final float limit, final float[] out) {
		final int count = xy.length / 2;
		int before = (point + count - 1) % count;
		while (!alive[before]) {
			before = (before + count - 1) % count;
		}
		int after = point;
		while (!alive[after]) {
			after = (after + 1) % count;
		}
		final float px = xy[point * 2];
		final float py = xy[point * 2 + 1];
		final float n1x = normals[before * 2];
		final float n1y = normals[before * 2 + 1];
		final float n2x = normals[after * 2];
		final float n2y = normals[after * 2 + 1];
		// the move of the point along each normal that puts it on the moved edge
		final float d1 = (px - xy[before * 2]) * n1x + (py - xy[before * 2 + 1]) * n1y + moves[before];
		final float d2 = (px - xy[after * 2]) * n2x + (py - xy[after * 2 + 1]) * n2y + moves[after];
		final float widest = Math.max(Math.max(moves[before], moves[after]), Math.max(d1, d2));
		final float det = n1x * n2y - n1y * n2x;
		final float dot = n1x * n2x + n1y * n2y;
		float vx;
		float vy;
		if (Math.abs(det) < 1.0e-3f) {
			if (dot > 0.0f) {
				// one straight line: the mean of the two moves
				final float mean = (d1 + d2) * 0.5f;
				vx = (n1x + n2x) * 0.5f * mean;
				vy = (n1y + n2y) * 0.5f * mean;
			} else {
				vx = -n1y * widest * limit;
				vy = n1x * widest * limit;
			}
		} else {
			vx = (d1 * n2y - d2 * n1y) / det;
			vy = (n1x * d2 - n2x * d1) / det;
		}
		final float most = limit * widest;
		final float length = (float) Math.sqrt(vx * vx + vy * vy);
		if (length > most && length > 0.0f) {
			vx *= most / length;
			vy *= most / length;
		}
		out[point * 2] = px - vx;
		out[point * 2 + 1] = py - vy;
	}

	private static float cross(final float[] xy, final int a, final int b, final int c) {
		return (xy[b * 2] - xy[a * 2]) * (xy[c * 2 + 1] - xy[a * 2 + 1])
				- (xy[b * 2 + 1] - xy[a * 2 + 1]) * (xy[c * 2] - xy[a * 2]);
	}

	/**
	 * The first pair of edges of a closed polygon that cross each other (a proper crossing: edges that only touch at
	 * an end, or that lie on the same line, do not count).
	 * @param xy the polygon
	 * @return the indices of the first points of the two edges, null when no edges cross
	 */
	static int[] selfCrossing(final float[] xy) {
		final int count = xy.length / 2;
		for (int aaa = 0; aaa < count; aaa++) {
			final int aEnd = (aaa + 1) % count;
			for (int bbb = aaa + 2; bbb < count; bbb++) {
				final int bEnd = (bbb + 1) % count;
				if (bEnd == aaa) {
					continue;
				}
				final float d1 = cross(xy, aaa, aEnd, bbb);
				final float d2 = cross(xy, aaa, aEnd, bEnd);
				final float d3 = cross(xy, bbb, bEnd, aaa);
				final float d4 = cross(xy, bbb, bEnd, aEnd);
				if ((d1 > 0 && d2 < 0 || d1 < 0 && d2 > 0) && (d3 > 0 && d4 < 0 || d3 < 0 && d4 > 0)) {
					return new int[] { aaa, bbb };
				}
			}
		}
		return null;
	}

	/**
	 * The triangles of a polygon, counter-clockwise, concave or not (ear clipping): three indices of points per
	 * triangle, each counter-clockwise.
	 * @param xy the polygon (a simple one: its edges do not cross)
	 * @return the indices
	 */
	static int[] triangulate(final float[] xy) {
		final int count = xy.length / 2;
		if (count < 3) {
			return new int[0];
		}
		final int[] out = new int[(count - 2) * 3];
		int written = 0;
		final int[] prev = new int[count];
		final int[] next = new int[count];
		for (int iii = 0; iii < count; iii++) {
			prev[iii] = (iii + count - 1) % count;
			next[iii] = (iii + 1) % count;
		}
		int remaining = count;
		int current = 0;
		int tried = 0;
		while (remaining > 3) {
			int ear = -1;
			if (isEar(xy, prev[current], current, next[current], next)) {
				ear = current;
			} else {
				tried++;
				current = next[current];
				if (tried > remaining) {
					// no ear (a contour that crosses itself, or flat): a flat point goes first, else any one
					ear = current;
					for (int kkk = 0, point = current; kkk < remaining; kkk++, point = next[point]) {
						if (Math.abs(cross(xy, prev[point], point, next[point])) < 1.0e-6f) {
							ear = point;
							break;
						}
					}
				}
			}
			if (ear < 0) {
				continue;
			}
			out[written++] = prev[ear];
			out[written++] = ear;
			out[written++] = next[ear];
			next[prev[ear]] = next[ear];
			prev[next[ear]] = prev[ear];
			current = prev[ear];
			remaining--;
			tried = 0;
		}
		out[written++] = prev[current];
		out[written++] = current;
		out[written++] = next[current];
		return out;
	}

	/** Whether the point b, between a and c, is an ear: convex, and no other point of the polygon in a, b, c. */
	private static boolean isEar(final float[] xy, final int a, final int b, final int c, final int[] next) {
		if (cross(xy, a, b, c) <= 1.0e-6f) {
			return false;
		}
		for (int point = next[c]; point != a; point = next[point]) {
			if (samePlace(xy, point, a) || samePlace(xy, point, b) || samePlace(xy, point, c)) {
				continue;
			}
			if (cross(xy, a, b, point) >= 0.0f && cross(xy, b, c, point) >= 0.0f && cross(xy, c, a, point) >= 0.0f) {
				return false;
			}
		}
		return true;
	}

	private static boolean samePlace(final float[] xy, final int a, final int b) {
		return Math.abs(xy[a * 2] - xy[b * 2]) < SAME && Math.abs(xy[a * 2 + 1] - xy[b * 2 + 1]) < SAME;
	}
}
