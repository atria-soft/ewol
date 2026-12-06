package test.atriasoft.ewol.compositing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.compositing.BorderImage.Repeat;
import org.atriasoft.ewol.compositing.BoxShape;
import org.atriasoft.ewol.compositing.CompositingTextured;
import org.atriasoft.ewol.compositing.NineSlice;
import org.atriasoft.ewol.resource.ResourceThemeImage;
import org.atriasoft.gale.render.Wrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * An image in a box: its fill takes the contour of the box (round corners, a shape) and each vertex gets the texture
 * coordinates of where it lies on the tile; the pieces of a frame cut in nine keep theirs.
 */
class CompositingTexturedTest {
	private static final Vector2f POSITION = new Vector2f(10, 20);
	private static final Vector2f SIZE = new Vector2f(120, 60);
	private static final float X0 = POSITION.x();
	private static final float Y0 = POSITION.y();
	private static final float X1 = POSITION.x() + SIZE.x();
	private static final float Y1 = POSITION.y() + SIZE.y();
	/** The tile is the box: u from 0 at its left to 1 at its right, v from 0 at its top to 1 at its bottom. */
	private static final float[] TILE_IS_BOX = { X0, Y1, SIZE.x(), SIZE.y() };
	private static final float EPSILON = 1e-4f;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	/** Every vertex maps to the point of the tile where it lies; the fringe (a pixel) at most outside [0, 1]. */
	private static void assertMapped(final CompositingTextured draw, final float[] tile) {
		final List<Vector3f> points = draw.getVertices();
		final List<Vector2f> uvs = draw.getCoordinates();
		assertFalse(points.isEmpty());
		assertEquals(points.size(), uvs.size());
		for (int iii = 0; iii < points.size(); iii++) {
			final Vector3f point = points.get(iii);
			final Vector2f uv = uvs.get(iii);
			assertEquals((point.x() - tile[0]) / tile[2], uv.x(), EPSILON);
			assertEquals((tile[1] - point.y()) / tile[3], uv.y(), EPSILON);
			assertTrue(point.x() >= X0 - 1 && point.x() <= X1 + 1 && point.y() >= Y0 - 1 && point.y() <= Y1 + 1, "inside the box");
		}
	}

	@Test
	void roundedFillIsClippedByItsCorners() {
		final CompositingTextured draw = new CompositingTextured();
		draw.addImageFill(POSITION, SIZE, Insets.ZERO, new BorderRadius(14), null, false, TILE_IS_BOX, 1.0f);
		assertMapped(draw, TILE_IS_BOX);
		float minU = Float.MAX_VALUE;
		float maxU = -Float.MAX_VALUE;
		for (final Vector2f uv : draw.getCoordinates()) {
			minU = Math.min(minU, uv.x());
			maxU = Math.max(maxU, uv.x());
		}
		// the whole width, the fringe at most a pixel out
		assertTrue(minU <= 0.0f && minU >= -1.0f / SIZE.x() - EPSILON, "u starts at 0: " + minU);
		assertTrue(maxU >= 1.0f && maxU <= 1.0f + 1.0f / SIZE.x() + EPSILON, "u ends at 1: " + maxU);
		// no vertex in the cut corner: the arc of radius 14 passes 14 (sqrt 2 - 1) = 5.8 from the corner
		for (final Vector3f point : draw.getVertices()) {
			final float distance = (float) Math.hypot(point.x() - X0, point.y() - Y1);
			assertTrue(distance > 4.0f, "a vertex in the cut corner: " + point);
		}
		draw.release();
	}

	@Test
	void hardEdgeStopsInTheMiddleOfTheBorder() {
		final CompositingTextured draw = new CompositingTextured();
		draw.addImageFill(POSITION, SIZE, new Insets(4), BorderRadius.ZERO, null, true, TILE_IS_BOX, 1.0f);
		assertMapped(draw, TILE_IS_BOX);
		for (final Vector3f point : draw.getVertices()) {
			assertTrue(point.x() >= X0 + 2 - EPSILON && point.x() <= X1 - 2 + EPSILON, "half the border in: " + point);
		}
		draw.release();
	}

	@Test
	void shapedFillFollowsItsContour() {
		final BoxShape shape = BoxShape.parse("hexagon");
		final float[] outline = shape.outline(X0, Y0, X1, Y1, new BorderRadius(14), 1.0f);
		final float[] tile = { X0 + 5, Y1 - 3, 16, 16 };
		final CompositingTextured draw = new CompositingTextured();
		draw.addImageFill(POSITION, SIZE, Insets.ZERO, new BorderRadius(14), outline, false, tile, 1.0f);
		assertMapped(draw, tile);
		// a tile of 16 over a box of 120: u reaches about 7.5 (the texture repeats)
		float maxU = 0;
		for (final Vector2f uv : draw.getCoordinates()) {
			maxU = Math.max(maxU, uv.x());
		}
		assertTrue(maxU > 7.0f && maxU < 8.0f, "tiled: " + maxU);
		// the hexagon has no vertex at the corners of the box
		for (final Vector3f point : draw.getVertices()) {
			assertTrue(Math.hypot(point.x() - X0, point.y() - Y1) > 2.0f, "a vertex in the cut corner: " + point);
		}
		draw.release();
	}

	@Test
	void quadsOfAFrameKeepTheirCoordinates() {
		final CompositingTextured draw = new CompositingTextured();
		for (final NineSlice.Quad quad : NineSlice.layout(X0, Y0, X1, Y1, 30, 30, new Insets(10), new Insets(10), true,
				Repeat.STRETCH, Repeat.STRETCH, 0)) {
			draw.addQuad(quad, 1.0f);
		}
		assertEquals(9 * 6, draw.getVertices().size());
		// the first vertex is the bottom left of the top left corner: (X0, Y1 - 10), (0, 1/3) in the image
		assertEquals(new Vector3f(X0, Y1 - 10, 0), draw.getVertices().get(0));
		assertEquals(0.0f, draw.getCoordinates().get(0).x(), EPSILON);
		assertEquals(1.0f / 3, draw.getCoordinates().get(0).y(), EPSILON);
		draw.release();
	}

	@Test
	void missingImageIsNotDrawn() {
		final CompositingTextured draw = new CompositingTextured();
		assertNull(draw.setImage(new Uri("DATA", "no-such-frame.png", "ewol"), false, Wrap.REPEAT, Wrap.REPEAT));
		final ResourceThemeImage image = draw.getImage();
		assertFalse(image.isValid());
		assertFalse(draw.isWaitingForImage());
		draw.release();
	}

	@Test
	void theImagesOfTheStatesAreKept() {
		// a style that switches its image on hover goes back to the texture it already has, not a new one
		final CompositingTextured draw = new CompositingTextured();
		draw.setImage(new Uri("DATA", "no-such-normal.png", "ewol"), false, Wrap.REPEAT, Wrap.REPEAT);
		final ResourceThemeImage normal = draw.getImage();
		draw.setImage(new Uri("DATA", "no-such-hover.png", "ewol"), false, Wrap.REPEAT, Wrap.REPEAT);
		final ResourceThemeImage hover = draw.getImage();
		assertFalse(normal == hover);
		draw.setImage(new Uri("DATA", "no-such-normal.png", "ewol"), false, Wrap.REPEAT, Wrap.REPEAT);
		assertTrue(normal == draw.getImage());
		assertFalse(normal.isReleased());
		assertFalse(hover.isReleased());
		draw.release();
	}
}
