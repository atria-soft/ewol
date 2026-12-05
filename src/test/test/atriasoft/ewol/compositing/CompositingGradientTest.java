package test.atriasoft.ewol.compositing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.Gradient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * A rounded rectangle filled or framed with a gradient: each point takes the color of the gradient there, the pieces
 * of a gradient that is not linear meet without crack or overlap.
 */
class CompositingGradientTest {
	private static final Vector2f POSITION = new Vector2f(10, 20);
	private static final Vector2f SIZE = new Vector2f(120, 60);
	private static final float X0 = POSITION.x();
	private static final float Y0 = POSITION.y();
	private static final float X1 = POSITION.x() + SIZE.x();
	private static final float Y1 = POSITION.y() + SIZE.y();
	private static final Color RED = new Color(1.0f, 0.0f, 0.0f, 1.0f);
	private static final Color GREEN = new Color(0.0f, 1.0f, 0.0f, 1.0f);
	private static final Color BLUE = new Color(0.0f, 0.0f, 1.0f, 1.0f);

	/** A painter that gives the triangles it made and their colors. */
	private static final class ProbeGC extends CompositingGC {
		List<Vector3f> points() {
			return this.outTriangles;
		}

		List<Color> colors() {
			return this.outColors;
		}

		/** The triangles that hold the point, strictly inside (a point on an edge is left aside by the caller). */
		int hits(final float x, final float y) {
			int out = 0;
			for (int iii = 0; iii + 2 < this.outTriangles.size(); iii += 3) {
				if (weights(iii, x, y) != null) {
					out++;
				}
			}
			return out;
		}

		/** The color of the first triangle that holds the point, interpolated there; null outside. */
		Color colorAt(final float x, final float y) {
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

	private static ProbeGC fill(final Gradient gradient) {
		final ProbeGC gc = new ProbeGC();
		gc.setPaintFillColor(RED);
		gc.setPaintFillGradient(gradient);
		gc.setPaintStrokeColor(Color.NONE);
		gc.addRectangle(POSITION, SIZE, Insets.ZERO, new BorderRadius(16));
		return gc;
	}

	private static void assertColor(final Color expected, final Color actual, final float tolerance,
			final String where) {
		assertTrue(Math.abs(expected.r() - actual.r()) <= tolerance && Math.abs(expected.g() - actual.g()) <= tolerance
				&& Math.abs(expected.b() - actual.b()) <= tolerance
				&& Math.abs(expected.a() - actual.a()) <= tolerance, where + ": " + expected + " != " + actual);
	}

	private static Color premultiplied(final Color color) {
		return new Color(color.r() * color.a(), color.g() * color.a(), color.b() * color.a(), color.a());
	}

	@Test
	void aTwoStopLinearGradientIsExactWithTheTrianglesOfAPlainFill() {
		final Gradient gradient = Gradient.linear(180, RED, BLUE);
		final ProbeGC plain = fill(null);
		final ProbeGC painted = fill(gradient);
		assertEquals(plain.points().size(), painted.points().size(), "no more triangles");
		for (int iii = 0; iii < painted.points().size(); iii++) {
			final Vector3f point = painted.points().get(iii);
			final Color expected = gradient.colorAt(point.x(), point.y(), X0, Y0, X1, Y1);
			final Color actual = painted.colors().get(iii);
			assertColor(expected.withA(actual.a()), actual, 0.001f, "vertex " + point);
		}
		// the top is red, the bottom blue
		assertColor(RED, painted.colorAt(70, Y1 - 2), 0.05f, "top");
		assertColor(BLUE, painted.colorAt(70, Y0 + 2), 0.05f, "bottom");
	}

	@Test
	void aGradientOfThreeStopsIsFollowedEverywhere() {
		for (final Gradient gradient : new Gradient[] { Gradient.linear(90, RED, GREEN, BLUE),
				Gradient.radial(RED, GREEN, BLUE), Gradient.linear(135, RED, GREEN, BLUE) }) {
			final ProbeGC gc = fill(gradient);
			for (float x = X0 + 4.13f; x < X1 - 4; x += 3.71f) {
				for (float y = Y0 + 4.29f; y < Y1 - 4; y += 3.37f) {
					if (gc.hits(x, y) == 0) {
						// a corner cut by its radius
						continue;
					}
					assertEquals(1, gc.hits(x, y), "one piece at " + x + "," + y + " of " + gradient);
					// the coverage is the fringe's near a rounded corner: the color is the gradient's everywhere
					final Color actual = gc.colorAt(x, y);
					assertColor(gradient.colorAt(x, y, X0, Y0, X1, Y1).withA(actual.a()), actual, 0.04f,
							gradient + " at " + x + "," + y);
				}
			}
		}
	}

	@Test
	void aHardStopStaysHard() {
		// red up to the middle, blue after it: a banner of two colors
		final Gradient gradient = Gradient.linear(90,
				List.of(new Gradient.Stop(RED, 0.0f), new Gradient.Stop(RED, 0.5f), new Gradient.Stop(BLUE, 0.5f),
						new Gradient.Stop(BLUE, 1.0f)));
		final ProbeGC gc = fill(gradient);
		final float middleX = (X0 + X1) * 0.5f;
		for (float y = Y0 + 3.3f; y < Y1 - 3; y += 5.1f) {
			assertColor(RED, gc.colorAt(middleX - 0.2f, y), 0.001f, "left of the stop at " + y);
			assertColor(BLUE, gc.colorAt(middleX + 0.2f, y), 0.001f, "right of the stop at " + y);
		}
	}

	@Test
	void aFadeToTransparentKeepsItsColor() {
		// the GPU mixes vertex colors straight: the transparent end must carry the color, not black
		final ProbeGC gc = fill(Gradient.linear(90, BLUE, Color.NONE));
		for (float x = X0 + 4.13f; x < X1 - 4; x += 7.3f) {
			final Color actual = gc.colorAt(x, (Y0 + Y1) * 0.5f + 1.3f);
			assertColor(BLUE.withA(actual.a()), actual, 0.001f, "at " + x);
		}
		// translucent stops of two colors: close to the premultiplied mix of CSS everywhere, as it shows (premultiplied)
		final Gradient translucent = Gradient.linear(90, RED, BLUE.withA(0.2f));
		final ProbeGC mixed = fill(translucent);
		for (float x = X0 + 4.13f; x < X1 - 4; x += 3.71f) {
			final float y = (Y0 + Y1) * 0.5f + 1.3f;
			assertColor(premultiplied(translucent.colorAt(x, y, X0, Y0, X1, Y1)), premultiplied(mixed.colorAt(x, y)),
					0.01f, "translucent at " + x);
		}
	}

	@Test
	void aBorderTakesItsGradientAllAround() {
		final Gradient gradient = Gradient.linear(90, RED, BLUE);
		final ProbeGC gc = new ProbeGC();
		gc.setPaintFillColor(Color.NONE);
		gc.setPaintStrokeColor(Color.BLACK);
		gc.setPaintStrokeGradient(gradient);
		gc.addRectangle(POSITION, SIZE, new Insets(4), new BorderRadius(12));
		// off the middle: the diagonal of a piece of the band crosses it
		final float middleY = (Y0 + Y1) * 0.5f + 3.3f;
		assertColor(RED, gc.colorAt(X0 + 2, middleY), 0.05f, "left side");
		assertColor(BLUE, gc.colorAt(X1 - 2, middleY), 0.05f, "right side");
		assertColor(gradient.colorAt(70.7f, Y1 - 2.2f, X0, Y0, X1, Y1), gc.colorAt(70.7f, Y1 - 2.2f), 0.02f,
				"top side");
	}

	@Test
	void aPlainColorTakesThePlaceOfTheGradient() {
		final ProbeGC gc = new ProbeGC();
		gc.setPaintFillGradient(Gradient.linear(90, RED, BLUE));
		gc.setPaintFillColor(GREEN);
		gc.setPaintStrokeColor(Color.NONE);
		gc.addRectangle(POSITION, SIZE, Insets.ZERO, new BorderRadius(8));
		assertColor(GREEN, gc.colorAt(X0 + 4, (Y0 + Y1) * 0.5f), 0.001f, "the plain color");
	}
}
