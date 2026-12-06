/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol;

import java.lang.reflect.Field;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.compositing.CompositingDrawing;

/**
 * Draw what a painter ({@link CompositingDrawing}, so {@code CompositingGC}) holds, without OpenGL: its triangles in
 * the order they were made, the last one over a point wins (the opaque colors of a frame, a fill or a band; the
 * anti-aliased fringes are not blended: a fringe counts where it is at least half opaque, with the color of its opaque
 * edge). The tests of ewol run without a graphic API,
 * so this is how a test sees what a widget would draw.
 */
public final class SoftwareRaster {
	private final List<Vector3f> triangles;
	private final List<Color> colors;

	/**
	 * Read the triangles a painter made (after its widget regenerated its display).
	 * @param painter the painter
	 */
	@SuppressWarnings("unchecked")
	public SoftwareRaster(final CompositingDrawing painter) {
		try {
			final Field triangles = CompositingDrawing.class.getDeclaredField("outTriangles");
			final Field colors = CompositingDrawing.class.getDeclaredField("outColors");
			triangles.setAccessible(true);
			colors.setAccessible(true);
			this.triangles = List.copyOf((List<Vector3f>) triangles.get(painter));
			this.colors = List.copyOf((List<Color>) colors.get(painter));
		} catch (final ReflectiveOperationException ex) {
			throw new IllegalStateException(ex);
		}
	}

	/**
	 * Read the painter a widget keeps in one of its fields.
	 * @param owner the widget
	 * @param type the class that declares the field
	 * @param name the name of the field
	 * @return the raster of its painter
	 */
	public static SoftwareRaster of(final Object owner, final Class<?> type, final String name) {
		try {
			final Field field = type.getDeclaredField(name);
			field.setAccessible(true);
			return new SoftwareRaster((CompositingDrawing) field.get(owner));
		} catch (final ReflectiveOperationException ex) {
			throw new IllegalStateException(ex);
		}
	}

	/**
	 * The color drawn at a point, in the coordinates of the painter.
	 * @param x the x of the point
	 * @param y the y of the point
	 * @return the color of the last triangle over it (its most opaque vertex), null when none is
	 */
	public Color colorAt(final float x, final float y) {
		Color found = null;
		for (int iii = 0; iii + 2 < this.triangles.size(); iii += 3) {
			final Vector3f a = this.triangles.get(iii);
			final Vector3f b = this.triangles.get(iii + 1);
			final Vector3f c = this.triangles.get(iii + 2);
			if (inside(a, b, c, x, y) && alphaAt(iii, a, b, c, x, y) >= 0.5f * maxAlpha(iii)) {
				found = mostOpaque(iii);
			}
		}
		return found;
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
		return wa * this.colors.get(index).a() + wb * this.colors.get(index + 1).a() + wc * this.colors.get(index + 2).a();
	}

	private float maxAlpha(final int index) {
		return mostOpaque(index).a();
	}

	private Color mostOpaque(final int index) {
		Color out = this.colors.get(index);
		for (int jjj = 1; jjj < 3; jjj++) {
			if (this.colors.get(index + jjj).a() > out.a()) {
				out = this.colors.get(index + jjj);
			}
		}
		return out;
	}

	/**
	 * Whether two painters drew the same triangles in the same colors.
	 * @param other the other raster
	 * @return true when nothing differs
	 */
	public boolean drawsTheSameAs(final SoftwareRaster other) {
		return this.triangles.equals(other.triangles) && this.colors.equals(other.colors);
	}

	/** @return the number of triangles */
	public int size() {
		return this.triangles.size() / 3;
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
