/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;

/**
 * The streams of floats a compositing hands to its {@code UiVertices}: three floats per position, two per texture coordinate, four per
 * colour (the layout of the streams of the render API, lot R4.2d of gale/doc/RENDER_R4_EWOL.md).
 */
final class VertexFloats {
	private VertexFloats() {
	}

	static float[] positions(final List<Vector3f> points) {
		final float[] out = new float[points.size() * 3];
		for (int iii = 0; iii < points.size(); iii++) {
			final Vector3f point = points.get(iii);
			out[iii * 3] = point.x();
			out[iii * 3 + 1] = point.y();
			out[iii * 3 + 2] = point.z();
		}
		return out;
	}

	static float[] coordinates(final List<Vector2f> points) {
		final float[] out = new float[points.size() * 2];
		for (int iii = 0; iii < points.size(); iii++) {
			final Vector2f point = points.get(iii);
			out[iii * 2] = point.x();
			out[iii * 2 + 1] = point.y();
		}
		return out;
	}

	static float[] colors(final List<Color> paints) {
		final float[] out = new float[paints.size() * 4];
		for (int iii = 0; iii < paints.size(); iii++) {
			final Color paint = paints.get(iii);
			out[iii * 4] = paint.r();
			out[iii * 4 + 1] = paint.g();
			out[iii * 4 + 2] = paint.b();
			out[iii * 4 + 3] = paint.a();
		}
		return out;
	}
}
