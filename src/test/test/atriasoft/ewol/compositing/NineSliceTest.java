package test.atriasoft.ewol.compositing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.atriasoft.etk.Insets;
import org.atriasoft.ewol.compositing.BorderImage.Repeat;
import org.atriasoft.ewol.compositing.NineSlice;
import org.atriasoft.ewol.compositing.NineSlice.Quad;
import org.atriasoft.ewol.compositing.NineSlice.Segment;
import org.junit.jupiter.api.Test;

/** A frame cut in nine: where its pieces lie on the screen, the part of the image each shows, how its edges tile. */
class NineSliceTest {
	private static final float EPSILON = 1e-4f;

	@Test
	void stretchIsOnePiece() {
		final List<Segment> out = NineSlice.tiles(10, 110, 30, Repeat.STRETCH);
		assertEquals(1, out.size());
		assertEquals(new Segment(10, 110, 0, 1), out.get(0));
	}

	@Test
	void roundTakesTheNearestWholeCountAndEndsOnTheBound() {
		// 100 / 30 = 3.33: three tiles of 33.3
		final List<Segment> three = NineSlice.tiles(10, 110, 30, Repeat.ROUND);
		assertEquals(3, three.size());
		assertEquals(10, three.get(0).start(), EPSILON);
		assertEquals(110, three.get(2).stop());
		for (final Segment segment : three) {
			assertEquals(100.0f / 3, segment.stop() - segment.start(), EPSILON);
			assertEquals(0, segment.from());
			assertEquals(1, segment.to());
		}
		// 100 / 40 = 2.5: rounds to three; a tile longer than the length: one tile
		assertEquals(3, NineSlice.tiles(0, 100, 40, Repeat.ROUND).size());
		assertEquals(1, NineSlice.tiles(0, 100, 400, Repeat.ROUND).size());
	}

	@Test
	void repeatCentersWholeTilesAndCutsTheEnds() {
		// 100 long, tiles of 30: a tile on the middle (35..65), one each side (5..35, 65..95), cut ones at the ends
		final List<Segment> out = NineSlice.tiles(0, 100, 30, Repeat.REPEAT);
		assertEquals(5, out.size());
		assertEquals(round(new Segment(0, 5, 25.0f / 30, 1)), round(out.get(0)));
		assertEquals(round(new Segment(35, 65, 0, 1)), round(out.get(2)));
		assertEquals(round(new Segment(95, 100, 0, 5.0f / 30)), round(out.get(4)));
		// no gap, no overlap
		for (int iii = 1; iii < out.size(); iii++) {
			assertEquals(out.get(iii - 1).stop(), out.get(iii).start(), EPSILON);
		}
	}

	@Test
	void repeatOfATinyTileIsCapped() {
		assertTrue(NineSlice.tiles(0, 100000, 0.001f, Repeat.REPEAT).size() <= 513);
		assertTrue(NineSlice.tiles(0, 100000, 0.001f, Repeat.ROUND).size() <= 512);
	}

	private static Segment round(final Segment segment) {
		return new Segment(r(segment.start()), r(segment.stop()), r(segment.from()), r(segment.to()));
	}

	private static float r(final float value) {
		return Math.round(value * 10000) / 10000.0f;
	}

	/** A 30×30 image cut at 10 on each side, in a 100×60 box from (0, 0), the frame 10 wide: nine quads. */
	@Test
	void stretchedFrameHasNinePiecesOnTheGrid() {
		final List<Quad> quads = NineSlice.layout(0, 0, 100, 60, 30, 30, new Insets(10), new Insets(10), true, Repeat.STRETCH,
				Repeat.STRETCH, 0);
		assertEquals(9, quads.size());
		// the first is the top left corner: the top left 10×10 of the image (v = 0 at its top)
		assertEquals(new Quad(0, 50, 10, 60, 0, 0, 1.0f / 3, 1.0f / 3), quads.get(0));
		// the top edge, stretched over 10..90
		assertEquals(new Quad(10, 50, 90, 60, 1.0f / 3, 0, 2.0f / 3, 1.0f / 3), quads.get(1));
		// the bottom right corner
		assertEquals(new Quad(90, 0, 100, 10, 2.0f / 3, 2.0f / 3, 1, 1), quads.get(8));
		// the middle (the 5th) only with fill
		assertEquals(new Quad(10, 10, 90, 50, 1.0f / 3, 1.0f / 3, 2.0f / 3, 2.0f / 3), quads.get(4));
		assertEquals(8, NineSlice.layout(0, 0, 100, 60, 30, 30, new Insets(10), new Insets(10), false, Repeat.STRETCH,
				Repeat.STRETCH, 0).size());
	}

	@Test
	void roundEdgesTileAtTheScaleOfTheFrame() {
		// frame 20 wide for a slice of 10: the middle part (10 px of the image) is 20 on the screen
		final List<Quad> quads = NineSlice.layout(0, 0, 100, 100, 30, 30, new Insets(10), new Insets(20), false, Repeat.ROUND,
				Repeat.ROUND, 0);
		// 4 corners + top and bottom 60 / 20 = 3 tiles each + left and right 3 each
		assertEquals(4 + 4 * 3, quads.size());
		// the left edge tiles from the top down: its first tile touches the top corner
		final List<Quad> left = quads.stream().filter(q -> q.x0() == 0 && q.y0() >= 20 && q.y1() <= 80).toList();
		assertEquals(3, left.size());
		assertEquals(80, left.get(0).y1(), EPSILON);
		assertEquals(1.0f / 3, left.get(0).vTop(), EPSILON);
		assertEquals(2.0f / 3, left.get(0).vBottom(), EPSILON);
	}

	@Test
	void widthsTooWideForTheBoxAreScaledDownTogether() {
		// two widths of 40 in a box 50 wide: both 25 (factor 0.625), the top and bottom too
		final List<Quad> quads = NineSlice.layout(0, 0, 50, 200, 30, 30, new Insets(10), new Insets(40), false,
				Repeat.STRETCH, Repeat.STRETCH, 0);
		final Quad topLeft = quads.get(0);
		assertEquals(25, topLeft.x1(), EPSILON);
		assertEquals(200 - 25, topLeft.y0(), EPSILON);
	}

	@Test
	void texelInsetMovesEachPartInside() {
		final List<Quad> quads = NineSlice.layout(0, 0, 100, 100, 30, 30, new Insets(10), new Insets(10), false,
				Repeat.STRETCH, Repeat.STRETCH, 0.5f);
		final Quad topLeft = quads.get(0);
		assertEquals(0.5f / 30, topLeft.uLeft(), EPSILON);
		assertEquals(9.5f / 30, topLeft.uRight(), EPSILON);
		assertEquals(0.5f / 30, topLeft.vTop(), EPSILON);
	}

	@Test
	void emptySlicesDrawNoCorner() {
		// slices 0 on the left and right: only the top, middle and bottom rows of one column
		final List<Quad> quads = NineSlice.layout(0, 0, 100, 100, 30, 30, new Insets(10, 0, 10, 0), new Insets(10, 0, 10, 0),
				true, Repeat.STRETCH, Repeat.STRETCH, 0);
		assertEquals(3, quads.size());
		for (final Quad quad : quads) {
			assertEquals(0, quad.x0());
			assertEquals(100, quad.x1());
		}
	}
}
