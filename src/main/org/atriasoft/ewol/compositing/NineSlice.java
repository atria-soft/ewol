/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Insets;
import org.atriasoft.ewol.compositing.BorderImage.Repeat;

/**
 * The geometry of a frame cut in nine from an image (CSS {@code border-image}): four corners of the size of the frame's
 * widths, four edges stretched, repeated or rounded along the sides, the middle when filled. Pure geometry: the quads
 * and their texture coordinates, the drawing is {@link CompositingTextured#addQuad}.
 * <p>
 * The pieces of a side share their bounds exactly (no gap between them); against bleeding, each piece samples its own
 * part of the image only, moved in by {@code texelInset} pixels of the image on each side (half a texel when the image
 * is filtered linearly, none for the nearest texel).
 */
public final class NineSlice {
	/** The most tiles along one side (a tiny tile on a huge box). */
	private static final int MAX_TILES = 512;

	private NineSlice() {}

	/**
	 * A rectangle of the frame and the part of the image it shows.
	 * @param x0 left
	 * @param y0 bottom
	 * @param x1 right
	 * @param y1 top
	 * @param uLeft the texture coordinate at the left
	 * @param vTop the texture coordinate at the top (v goes down the image)
	 * @param uRight the texture coordinate at the right
	 * @param vBottom the texture coordinate at the bottom
	 */
	public record Quad(
			float x0,
			float y0,
			float x1,
			float y1,
			float uLeft,
			float vTop,
			float uRight,
			float vBottom) {}

	/**
	 * A part of a side: where it lies and which part of its tile it shows (0 at the start of the tile, 1 at its end).
	 * @param start where it starts
	 * @param stop where it stops
	 * @param from the part of the tile at the start
	 * @param to the part of the tile at the stop
	 */
	public record Segment(
			float start,
			float stop,
			float from,
			float to) {}

	/**
	 * The tiles covering a length.
	 * @param start the start of the length
	 * @param stop its end
	 * @param tile the length of a tile at its scale (0 or less: one piece stretched)
	 * @param mode stretch (one piece), repeat (tiles of that length centered, cut at both ends) or round (a whole
	 *     number of tiles, the nearest, scaled to fill)
	 * @return the segments, from the start; none for an empty length
	 */
	public static List<Segment> tiles(final float start, final float stop, final float tile, final Repeat mode) {
		final List<Segment> out = new ArrayList<>();
		final float length = stop - start;
		if (length <= 0.0f) {
			return out;
		}
		if (mode == Repeat.STRETCH || tile <= 0.0f || Float.isNaN(tile) || Float.isInfinite(tile)) {
			out.add(new Segment(start, stop, 0.0f, 1.0f));
			return out;
		}
		if (mode == Repeat.ROUND) {
			final int count = Math.min(MAX_TILES, Math.max(1, Math.round(length / tile)));
			for (int iii = 0; iii < count; iii++) {
				// the last bound is stop itself: no gap from the rounding
				final float from = start + length * iii / count;
				final float to = iii == count - 1 ? stop : start + length * (iii + 1) / count;
				out.add(new Segment(from, to, 0.0f, 1.0f));
			}
			return out;
		}
		// repeat: one tile centered on the middle, the others around it, cut at the ends
		final float effective = Math.max(tile, length / MAX_TILES);
		final float center = (start + stop) * 0.5f;
		final int before = (int) Math.ceil((length * 0.5f - effective * 0.5f) / effective);
		float tileStart = center - effective * 0.5f - Math.max(0, before) * effective;
		while (tileStart < stop) {
			final float tileStop = tileStart + effective;
			final float from = Math.max(start, tileStart);
			final float to = Math.min(stop, tileStop);
			if (to > from) {
				out.add(new Segment(from, to, (from - tileStart) / effective, (to - tileStart) / effective));
			}
			tileStart = tileStop;
		}
		return out;
	}

	/**
	 * The quads of a frame.
	 * @param x0 the left of the box
	 * @param y0 the bottom of the box
	 * @param x1 the right of the box
	 * @param y1 the top of the box
	 * @param imageWidth the width of the image, in its pixels
	 * @param imageHeight the height of the image, in its pixels
	 * @param slice the cut of the image in its pixels (top, right, bottom, left)
	 * @param width the widths of the frame in pixels of the screen (top, right, bottom, left); scaled down together
	 *     when two opposite ones do not fit in the box (CSS)
	 * @param fill whether the middle is drawn
	 * @param repeatX the mode of the top and bottom edges and of the middle along x
	 * @param repeatY the mode of the left and right edges and of the middle along y
	 * @param texelInset how far each piece samples inside its part of the image, in pixels of the image
	 * @return the quads: corners, edges, then the middle
	 */
	public static List<Quad> layout(final float x0, final float y0, final float x1, final float y1, final int imageWidth,
			final int imageHeight, final Insets slice, final Insets width, final boolean fill, final Repeat repeatX,
			final Repeat repeatY, final float texelInset) {
		final List<Quad> out = new ArrayList<>();
		if (x1 <= x0 || y1 <= y0 || imageWidth <= 0 || imageHeight <= 0) {
			return out;
		}
		// the cut, inside the image (the second of two opposite slices gets what the first left)
		final float sliceLeft = clamp(slice.left(), 0, imageWidth);
		final float sliceRight = clamp(slice.right(), 0, imageWidth - sliceLeft);
		final float sliceTop = clamp(slice.top(), 0, imageHeight);
		final float sliceBottom = clamp(slice.bottom(), 0, imageHeight - sliceTop);
		// the widths, scaled down together when two opposite ones overlap
		float factor = 1.0f;
		final float boxWidth = x1 - x0;
		final float boxHeight = y1 - y0;
		if (width.left() + width.right() > boxWidth) {
			factor = Math.min(factor, boxWidth / (width.left() + width.right()));
		}
		if (width.top() + width.bottom() > boxHeight) {
			factor = Math.min(factor, boxHeight / (width.top() + width.bottom()));
		}
		final float left = Math.max(0, width.left() * factor);
		final float right = Math.max(0, width.right() * factor);
		final float top = Math.max(0, width.top() * factor);
		final float bottom = Math.max(0, width.bottom() * factor);
		// the bounds of the columns and rows on the screen (rows from the top)
		final float[] xs = { x0, x0 + left, x1 - right, x1 };
		final float[] ys = { y1, y1 - top, y0 + bottom, y0 };
		// the bounds of the parts of the image, in its pixels (v from the top)
		final float[] us = { 0, sliceLeft, imageWidth - sliceRight, imageWidth };
		final float[] vs = { 0, sliceTop, imageHeight - sliceBottom, imageHeight };
		// the scale of each edge: its width on the screen for a pixel of the image
		final float scaleTop = scale(top, sliceTop);
		final float scaleBottom = scale(bottom, sliceBottom);
		final float scaleLeft = scale(left, sliceLeft);
		final float scaleRight = scale(right, sliceRight);
		final float middleWidth = us[2] - us[1];
		final float middleHeight = vs[2] - vs[1];
		for (int row = 0; row < 3; row++) {
			for (int column = 0; column < 3; column++) {
				final boolean middleColumn = column == 1;
				final boolean middleRow = row == 1;
				if (middleColumn && middleRow && !fill) {
					continue;
				}
				final float dx0 = xs[column];
				final float dx1 = xs[column + 1];
				final float dyTop = ys[row];
				final float dyBottom = ys[row + 1];
				if (dx1 <= dx0 || dyTop <= dyBottom || us[column + 1] <= us[column] || vs[row + 1] <= vs[row]) {
					continue;
				}
				final float[] partU = inset(us[column], us[column + 1], texelInset, imageWidth);
				final float[] partV = inset(vs[row], vs[row + 1], texelInset, imageHeight);
				// along x: the middle column tiles (top edge's scale, else the bottom's); along y the middle row
				final List<Segment> alongX;
				if (middleColumn) {
					final float edgeScale = row == 2 ? scaleBottom : row == 0 ? scaleTop : firstValid(scaleTop, scaleBottom);
					alongX = tiles(dx0, dx1, middleWidth * edgeScale, repeatX);
				} else {
					alongX = List.of(new Segment(dx0, dx1, 0.0f, 1.0f));
				}
				final List<Segment> alongY;
				if (middleRow) {
					final float edgeScale = column == 2 ? scaleRight : column == 0 ? scaleLeft : firstValid(scaleLeft, scaleRight);
					// tiled from the top: the segments run down from the top of the row
					alongY = tiles(-dyTop, -dyBottom, middleHeight * edgeScale, repeatY);
				} else {
					alongY = List.of(new Segment(-dyTop, -dyBottom, 0.0f, 1.0f));
				}
				for (final Segment segmentY : alongY) {
					for (final Segment segmentX : alongX) {
						out.add(new Quad(segmentX.start(), -segmentY.stop(), segmentX.stop(), -segmentY.start(),
								lerp(partU, segmentX.from()), lerp(partV, segmentY.from()), lerp(partU, segmentX.to()),
								lerp(partV, segmentY.to())));
					}
				}
			}
		}
		return out;
	}

	private static float clamp(final float value, final float low, final float high) {
		return Math.max(low, Math.min(high, value));
	}

	/** The screen length of a pixel of the image for an edge, NaN when it has no slice. */
	private static float scale(final float screen, final float image) {
		return image > 0 ? screen / image : Float.NaN;
	}

	/** The first scale that is a number and not zero, else 1. */
	private static float firstValid(final float first, final float second) {
		if (!Float.isNaN(first) && first > 0) {
			return first;
		}
		if (!Float.isNaN(second) && second > 0) {
			return second;
		}
		return 1.0f;
	}

	/** A part of the image, moved in by the inset on both sides (to its middle when too thin), as texture coordinates. */
	private static float[] inset(final float from, final float to, final float texelInset, final float size) {
		float start = from;
		float stop = to;
		if (to - from > 2 * texelInset) {
			start += texelInset;
			stop -= texelInset;
		} else {
			start = stop = (from + to) * 0.5f;
		}
		return new float[] { start / size, stop / size };
	}

	private static float lerp(final float[] range, final float ratio) {
		return range[0] + (range[1] - range[0]) * ratio;
	}
}
