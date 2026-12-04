/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.colorpicker;

import java.util.TreeSet;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.ThemeManager;

/**
 * What the widgets of the color picker draw with: gradients and checkerboards in a rounded rectangle, rings.
 *
 * <p>A gradient is a row of thin columns, each a quad whose four corners have their own color: the GPU
 * blends in between, so there is no banding, and the colors are computed exactly at the corners (the
 * saturation/value square and the hue strip are linear in a column). A rounded corner is made by shortening
 * the columns there, one pixel wide.</p>
 */
final class ColorPaint {
	/** The color of a point of a drawing, in the coordinates of the widget. */
	interface PointColor {
		Color at(float xxx, float yyy);
	}

	/** The width of a column of a gradient. */
	private static final float COLUMN = 2.0f;

	private static final Color CLEAR = new Color(0.0f, 0.0f, 0.0f, 0.0f);

	private ColorPaint() {
	}

	/**
	 * A length in logical pixels in pixels of the screen (the UI scale).
	 * @param logical the length in logical pixels
	 * @return the length in pixels of the screen
	 */
	static float scaled(final float logical) {
		return logical * Ewol.getUiScale();
	}

	/**
	 * Fill a rounded rectangle with a color that depends on the point.
	 * @param gc the layer to draw in
	 * @param x0 left
	 * @param y0 bottom
	 * @param x1 right
	 * @param y1 top
	 * @param radius the corner radius
	 * @param cutsX more columns limits (a color that jumps there), may be null
	 * @param cutsY more rows limits, may be null
	 * @param flat true: a quad takes the color of its center (a flat color or checkerboard); false: the color of
	 *        each corner, blended
	 * @param color the color of a point
	 */
	static void fill(final CompositingGC gc, final float x0, final float y0, final float x1, final float y1,
			final float radius, final float[] cutsX, final float[] cutsY, final boolean flat, final PointColor color) {
		if (x1 <= x0 || y1 <= y0) {
			return;
		}
		final float round = Math.max(0.0f, Math.min(radius, Math.min(x1 - x0, y1 - y0) * 0.5f));
		final TreeSet<Float> columns = new TreeSet<>();
		columns.add(x0);
		columns.add(x1);
		if (cutsX != null) {
			for (final float cut : cutsX) {
				if (cut > x0 && cut < x1) {
					columns.add(cut);
				}
			}
		}
		// one pixel columns in the corners, so that the rounding follows the circle
		for (float xxx = x0 + 1.0f; xxx < x0 + round; xxx += 1.0f) {
			columns.add(xxx);
		}
		for (float xxx = x1 - 1.0f; xxx > x1 - round; xxx -= 1.0f) {
			columns.add(xxx);
		}
		if (!flat) {
			for (float xxx = x0 + COLUMN; xxx < x1; xxx += COLUMN) {
				columns.add(xxx);
			}
		}
		final TreeSet<Float> rows = new TreeSet<>();
		if (cutsY != null) {
			for (final float cut : cutsY) {
				if (cut > y0 && cut < y1) {
					rows.add(cut);
				}
			}
		}
		Float left = null;
		for (final Float right : columns) {
			if (left != null && right - left > 0.01f) {
				fillColumn(gc, left, right, y0, y1, x0, x1, round, rows, flat, color);
			}
			left = right;
		}
	}

	private static void fillColumn(final CompositingGC gc, final float xa, final float xb, final float y0, final float y1,
			final float x0, final float x1, final float round, final TreeSet<Float> rows, final boolean flat,
			final PointColor color) {
		final float middle = (xa + xb) * 0.5f;
		final float edge = Math.min(middle - x0, x1 - middle);
		float inset = 0.0f;
		if (edge < round) {
			final float dist = round - edge;
			inset = round - (float) Math.sqrt(Math.max(0.0f, round * round - dist * dist));
		}
		final float low = y0 + inset;
		final float high = y1 - inset;
		if (high - low <= 0.01f) {
			return;
		}
		float bottom = low;
		for (final float cut : rows.tailSet(low, false)) {
			if (cut >= high) {
				break;
			}
			quad(gc, xa, xb, bottom, cut, flat, color);
			bottom = cut;
		}
		quad(gc, xa, xb, bottom, high, flat, color);
	}

	private static void quad(final CompositingGC gc, final float xa, final float xb, final float ya, final float yb,
			final boolean flat, final PointColor color) {
		if (flat) {
			final Color one = color.at((xa + xb) * 0.5f, (ya + yb) * 0.5f);
			gc.gradientQuad(new Vector2f(xa, ya), one, new Vector2f(xb, ya), one, new Vector2f(xb, yb), one,
					new Vector2f(xa, yb), one);
			return;
		}
		gc.gradientQuad(new Vector2f(xa, ya), color.at(xa, ya), new Vector2f(xb, ya), color.at(xb, ya),
				new Vector2f(xb, yb), color.at(xb, yb), new Vector2f(xa, yb), color.at(xa, yb));
	}

	/**
	 * A checkerboard in a rounded rectangle: what shows through a color that is not opaque.
	 * @param gc the layer
	 * @param x0 left
	 * @param y0 bottom
	 * @param x1 right
	 * @param y1 top
	 * @param radius the corner radius
	 */
	static void checker(final CompositingGC gc, final float x0, final float y0, final float x1, final float y1,
			final float radius) {
		final Style style = ThemeManager.style("ColorPicker.checker");
		final Color light = style.color("checker-light", 0, new Color(1.0f, 1.0f, 1.0f, 1.0f));
		final Color dark = style.color("checker-dark", 0, new Color(0.8f, 0.8f, 0.8f, 1.0f));
		final float cell = scaled(Math.max(2.0f, style.number("checker-size", 0, 6.0f)));
		final int countX = (int) Math.ceil((x1 - x0) / cell);
		final int countY = (int) Math.ceil((y1 - y0) / cell);
		final float[] cutsX = new float[countX];
		final float[] cutsY = new float[countY];
		for (int iii = 0; iii < countX; iii++) {
			cutsX[iii] = x0 + iii * cell;
		}
		for (int iii = 0; iii < countY; iii++) {
			cutsY[iii] = y0 + iii * cell;
		}
		fill(gc, x0, y0, x1, y1, radius, cutsX, cutsY, true, (final float xxx, final float yyy) -> {
			final int cellX = (int) Math.floor((xxx - x0) / cell);
			final int cellY = (int) Math.floor((yyy - y0) / cell);
			return ((cellX + cellY) & 1) == 0 ? light : dark;
		});
	}

	/**
	 * The frame of a rounded rectangle (nothing inside).
	 * @param gc the layer
	 * @param x0 left
	 * @param y0 bottom
	 * @param x1 right
	 * @param y1 top
	 * @param width the line width
	 * @param radius the corner radius
	 * @param color the line color
	 */
	static void frame(final CompositingGC gc, final float x0, final float y0, final float x1, final float y1,
			final float width, final float radius, final Color color) {
		if (width <= 0.0f || color == null || color.a() <= 0.0f) {
			return;
		}
		gc.setPaintFillColor(CLEAR);
		gc.setPaintStrokeColor(color);
		gc.addRectangle(new Vector2f(x0, y0), new Vector2f(x1 - x0, y1 - y0), new Insets(width), new BorderRadius(radius));
	}

	/**
	 * A plain rounded rectangle.
	 * @param gc the layer
	 * @param x0 left
	 * @param y0 bottom
	 * @param x1 right
	 * @param y1 top
	 * @param radius the corner radius
	 * @param color the color
	 */
	static void disc(final CompositingGC gc, final float x0, final float y0, final float x1, final float y1,
			final float radius, final Color color) {
		gc.setPaintFillColor(color);
		gc.setPaintStrokeColor(CLEAR);
		gc.addRectangle(new Vector2f(x0, y0), new Vector2f(x1 - x0, y1 - y0), new Insets(0.0f), new BorderRadius(radius));
	}

	/**
	 * The cursor of the square and of the strips: a light ring with a dark line on each side, so that it shows
	 * on a light color as well as on a dark one, around the color it picks.
	 * @param gc the layer
	 * @param centerX the x of its center
	 * @param centerY the y of its center
	 * @param radius the outer radius, the dark line included
	 * @param ring the color of the ring
	 * @param halo the color of the dark lines
	 * @param inside the color of the disc inside the ring, null for none
	 */
	static void cursor(final CompositingGC gc, final float centerX, final float centerY, final float radius,
			final Color ring, final Color halo, final Color inside) {
		final float cx = Math.round(centerX);
		final float cy = Math.round(centerY);
		final float ringWidth = scaled(2.0f);
		final float halo1 = scaled(1.0f);
		final float ringOuter = radius - halo1;
		final float ringInner = ringOuter - ringWidth;
		if (inside != null) {
			disc(gc, cx - ringInner, cy - ringInner, cx + ringInner, cy + ringInner, ringInner, inside);
		}
		frame(gc, cx - radius, cy - radius, cx + radius, cy + radius, halo1, radius, halo);
		frame(gc, cx - ringOuter, cy - ringOuter, cx + ringOuter, cy + ringOuter, ringWidth, ringOuter, ring);
		frame(gc, cx - ringInner, cy - ringInner, cx + ringInner, cy + ringInner, halo1, ringInner, halo);
	}
}
