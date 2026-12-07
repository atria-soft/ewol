/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.render;

import org.atriasoft.etk.math.Matrix4f;

/**
 * The one place where the projection of ewol, written for the depth range [-1, 1] of the facade, becomes the range [0, 1] of the render
 * API (decision Q-R4-2 of gale/doc/RENDER_R4.md, lot R4.2c of RENDER_R4_EWOL.md). Only the row of z changes, to
 * {@code z' = (z + w) / 2}: x, y and w stay as they were, bit for bit, so what is drawn lands on the same pixels; the volume that is
 * clipped (z from -w to w before, from 0 to w after) is the same one. Same arithmetic as the one of ege's {@code ClipSpace}.
 */
public final class ClipSpace {
	private ClipSpace() {
	}

	/**
	 * Convert a projection to the depth range [0, 1].
	 * @param projection the projection, for the range [-1, 1]
	 * @return the same projection with the row of z changed
	 */
	public static Matrix4f zeroToOne(final Matrix4f projection) {
		return new Matrix4f(projection.a1(), projection.b1(), projection.c1(), projection.d1(), //
				projection.a2(), projection.b2(), projection.c2(), projection.d2(), //
				0.5f * (projection.a3() + projection.a4()), 0.5f * (projection.b3() + projection.b4()), //
				0.5f * (projection.c3() + projection.c4()), 0.5f * (projection.d3() + projection.d4()), //
				projection.a4(), projection.b4(), projection.c4(), projection.d4());
	}
}
