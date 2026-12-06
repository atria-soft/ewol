/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.awt.Shape;
import java.awt.geom.PathIterator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.atriasoft.esvg.internal.SvgPathParser;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.math.FMath;

/**
 * The shape of a box other than a rectangle with round corners: a kind per corner (CSS {@code corner-shape}: a
 * chamfer, a notch, a scoop, a squircle, the size given by {@code border-radius}), a polygon in percent of the box (CSS
 * {@code clip-path: polygon(...)}), the contour of an SVG path stretched to the box ({@code path('M ...')}), or a
 * shape of a name ({@code hexagon}, {@code banner}...). A theme writes it in the keys {@code corner-shape} and
 * {@code shape} of a box (see doc/THEMES.md); the box draws its fill, border, gradient, shadow and glow along it, and
 * takes the clicks inside it only.
 *
 * <p>The contour is a polygon, counter-clockwise, y going up as in the drawing ({@link #outline}).</p>
 */
public final class BoxShape {
	/** The kind of a corner (CSS {@code corner-shape}), its size being the radius of the corner. */
	public enum Corner {
		/** A quarter of a circle (the usual rounded corner). */
		ROUND,
		/** A straight cut across the corner (a chamfer). */
		BEVEL,
		/** A square notch cut into the corner. */
		NOTCH,
		/** A quarter of a circle cut into the corner (concave). */
		SCOOP,
		/** A superellipse: between round and square. */
		SQUIRCLE,
		/** A square corner, whatever the radius. */
		SQUARE;

		/** @return the name of the kind in a theme ({@code bevel}) */
		public String keyword() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** The shapes known by their name; each fits its box. */
	public enum Preset {
		/** Six sides, the points on the left and on the right. */
		HEXAGON,
		/** Eight sides: the corners cut. */
		OCTAGON,
		/** A rhombus touching the middle of each side. */
		DIAMOND,
		/** A tag pointing right. */
		ARROW_RIGHT,
		/** A tag pointing left. */
		ARROW_LEFT,
		/** A chevron pointing right (a notch on its left). */
		CHEVRON_RIGHT,
		/** A chevron pointing left. */
		CHEVRON_LEFT,
		/** A hanging banner: a V cut into its bottom side. */
		BANNER,
		/** A horizontal ribbon: a V cut into each end. */
		RIBBON;

		/** @return the name of the shape in a theme ({@code arrow-right}) */
		public String keyword() {
			return name().toLowerCase(Locale.ROOT).replace('_', '-');
		}
	}

	/** No shape: the box is a rectangle with round corners. */
	public static final BoxShape NONE = new BoxShape(null, null, null, "none");

	/** The corners in the order of CSS: top left, top right, bottom right, bottom left; null for another shape. */
	private final Corner[] corners;
	private final Preset preset;
	/** A polygon: per point the x as a share of the width and pixels, then the y the same (y going down). */
	private final float[] points;
	private final String text;

	private BoxShape(final Corner[] corners, final Preset preset, final float[] points, final String text) {
		this.corners = corners;
		this.preset = preset;
		this.points = points;
		this.text = text;
	}

	/**
	 * A kind per corner, as CSS {@code corner-shape}: one for the four, or four (top left, top right, bottom right,
	 * bottom left).
	 * @param kinds the kinds
	 * @return the shape
	 */
	public static BoxShape corners(final Corner... kinds) {
		if (kinds.length != 1 && kinds.length != 4) {
			throw new IllegalArgumentException("one or four corner kinds, got " + kinds.length);
		}
		final Corner[] four = kinds.length == 1 ? new Corner[] { kinds[0], kinds[0], kinds[0], kinds[0] } : kinds.clone();
		final StringBuilder name = new StringBuilder();
		for (final Corner kind : kinds) {
			if (kind == null) {
				throw new IllegalArgumentException("a corner kind is missing");
			}
			name.append(name.length() == 0 ? "" : " ").append(kind.keyword());
		}
		return new BoxShape(four, null, null, name.toString());
	}

	/**
	 * A shape of a name.
	 * @param preset the shape
	 * @return the shape
	 */
	public static BoxShape preset(final Preset preset) {
		return new BoxShape(null, preset, null, preset.keyword());
	}

	/**
	 * The value of the theme key {@code corner-shape}: one to four words among {@code round}, {@code bevel},
	 * {@code notch}, {@code scoop}, {@code squircle}, {@code square}.
	 * @param text the value
	 * @return the shape
	 * @throws IllegalArgumentException when a word is not a kind, or there are two or three of them
	 */
	public static BoxShape parseCorners(final String text) {
		final String[] words = text.trim().split("\\s+");
		final Corner[] kinds = new Corner[words.length];
		for (int iii = 0; iii < words.length; iii++) {
			kinds[iii] = corner(words[iii]);
		}
		return corners(kinds);
	}

	/**
	 * A kind of corner by its name.
	 * @param word the name ({@code bevel})
	 * @return the kind
	 * @throws IllegalArgumentException when it is none
	 */
	public static Corner corner(final String word) {
		for (final Corner kind : Corner.values()) {
			if (kind.keyword().equals(word.trim().toLowerCase(Locale.ROOT))) {
				return kind;
			}
		}
		throw new IllegalArgumentException("unknown corner kind '" + word + "' (round, bevel, notch, scoop, squircle, square)");
	}

	/**
	 * The value of the theme key {@code shape}: {@code none}, a name ({@code hexagon}, {@code octagon},
	 * {@code diamond}, {@code arrow-right}, {@code arrow-left}, {@code chevron-right}, {@code chevron-left},
	 * {@code banner}, {@code ribbon}), {@code polygon(x y, x y, ...)} (each coordinate {@code 50%}, {@code 12px} or
	 * {@code calc(100% - 12px)}, y going down from the top as in CSS) or {@code path('M ... Z')} (an SVG path, its bounds
	 * stretched to the box).
	 * @param text the value
	 * @return the shape
	 * @throws IllegalArgumentException when the value is none of these, with the reason
	 */
	public static BoxShape parse(final String text) {
		final String value = text.trim();
		if ("none".equalsIgnoreCase(value)) {
			return NONE;
		}
		for (final Preset preset : Preset.values()) {
			if (preset.keyword().equalsIgnoreCase(value)) {
				return preset(preset);
			}
		}
		final int open = value.indexOf('(');
		if (open > 0 && value.endsWith(")")) {
			final String function = value.substring(0, open).trim().toLowerCase(Locale.ROOT);
			final String args = value.substring(open + 1, value.length() - 1).trim();
			if ("polygon".equals(function)) {
				return polygon(args, value);
			}
			if ("path".equals(function)) {
				return path(unquote(args), value);
			}
		}
		throw new IllegalArgumentException("unknown shape '" + value + "' (none, hexagon, octagon, diamond, arrow-right, "
				+ "arrow-left, chevron-right, chevron-left, banner, ribbon, polygon(x y, ...), path('M ...'))");
	}

	private static String unquote(final String text) {
		if (text.length() >= 2 && (text.startsWith("'") && text.endsWith("'") || text.startsWith("\"") && text.endsWith("\""))) {
			return text.substring(1, text.length() - 1);
		}
		return text;
	}

	/** The size of the box on which a polygon is checked for crossing edges. */
	private static final float CROSSING_BOX = 1000.0f;

	private static BoxShape polygon(final String args, final String text) {
		final List<String> pairs = new ArrayList<>(Arrays.asList(args.split(",")));
		if (!pairs.isEmpty() && ("nonzero".equals(pairs.get(0).trim()) || "evenodd".equals(pairs.get(0).trim()))) {
			pairs.remove(0);
		}
		if (pairs.size() < 3) {
			throw new IllegalArgumentException("a polygon needs three points at least, got " + pairs.size());
		}
		final float[] out = new float[pairs.size() * 4];
		for (int iii = 0; iii < pairs.size(); iii++) {
			final List<String> xy = splitPair(pairs.get(iii).trim());
			if (xy.size() != 2) {
				throw new IllegalArgumentException("a point of a polygon is 'x y', got '" + pairs.get(iii).trim() + "'");
			}
			coordinate(xy.get(0), out, iii * 4);
			coordinate(xy.get(1), out, iii * 4 + 2);
		}
		// the edges must not cross: checked on a large box, where the pixels weigh little against the shares
		final float[] reference = new float[pairs.size() * 2];
		for (int iii = 0; iii < pairs.size(); iii++) {
			reference[iii * 2] = out[iii * 4] * CROSSING_BOX + out[iii * 4 + 1];
			reference[iii * 2 + 1] = out[iii * 4 + 2] * CROSSING_BOX + out[iii * 4 + 3];
		}
		final int[] crossing = ShapeGeometry.selfCrossing(reference);
		if (crossing != null) {
			throw new IllegalArgumentException("the edges of a polygon must not cross: the edge from point "
					+ (crossing[0] + 1) + " crosses the edge from point " + (crossing[1] + 1));
		}
		return new BoxShape(null, null, out, text);
	}

	/** The two coordinates of a point, split on the spaces outside parentheses. */
	private static List<String> splitPair(final String pair) {
		final List<String> out = new ArrayList<>();
		int depth = 0;
		int start = 0;
		for (int iii = 0; iii <= pair.length(); iii++) {
			final char letter = iii < pair.length() ? pair.charAt(iii) : ' ';
			if (letter == '(') {
				depth++;
			} else if (letter == ')') {
				depth--;
			} else if (Character.isWhitespace(letter) && depth == 0) {
				if (iii > start) {
					out.add(pair.substring(start, iii));
				}
				start = iii + 1;
			}
		}
		return out;
	}

	/** A coordinate: {@code 50%}, {@code 12px}, {@code 12} or {@code calc(100% - 12px)}, as a share and pixels. */
	private static void coordinate(final String text, final float[] out, final int index) {
		final String value = text.trim().toLowerCase(Locale.ROOT);
		if (value.startsWith("calc(") && value.endsWith(")")) {
			final String inner = value.substring(5, value.length() - 1).trim();
			final List<String> parts = splitPair(inner);
			if (parts.size() != 3 || !"+".equals(parts.get(1)) && !"-".equals(parts.get(1))) {
				throw new IllegalArgumentException("calc() of a polygon is 'a + b' or 'a - b', got '" + text + "'");
			}
			final float[] left = new float[2];
			final float[] right = new float[2];
			coordinate(parts.get(0), left, 0);
			coordinate(parts.get(2), right, 0);
			final float sign = "+".equals(parts.get(1)) ? 1.0f : -1.0f;
			out[index] = left[0] + sign * right[0];
			out[index + 1] = left[1] + sign * right[1];
			return;
		}
		try {
			if (value.endsWith("%")) {
				out[index] = Float.parseFloat(value.substring(0, value.length() - 1)) / 100.0f;
				out[index + 1] = 0.0f;
			} else {
				out[index] = 0.0f;
				out[index + 1] = Float.parseFloat(value.endsWith("px") ? value.substring(0, value.length() - 2) : value);
			}
		} catch (final NumberFormatException ex) {
			throw new IllegalArgumentException("bad coordinate '" + text + "' (50%, 12px, calc(100% - 12px))");
		}
	}

	/**
	 * The contour of an SVG path: its largest closed part (by area; holes and other parts are left out), its curves
	 * flattened, stretched to the box.
	 * @param data the path ({@code M 10 0 L 20 20 L 0 20 Z})
	 * @return the shape
	 * @throws IllegalArgumentException when the path does not parse or holds no area
	 */
	public static BoxShape path(final String data) {
		return path(data, "path('" + data + "')");
	}

	private static BoxShape path(final String data, final String text) {
		final Shape shape;
		try {
			shape = SvgPathParser.parsePath(data);
		} catch (final RuntimeException ex) {
			throw new IllegalArgumentException("bad SVG path '" + data + "': " + ex.getMessage());
		}
		final double extent = Math.max(shape.getBounds2D().getWidth(), shape.getBounds2D().getHeight());
		final PathIterator iterator = shape.getPathIterator(null, Math.max(1.0e-4, extent / 400.0));
		final double[] segment = new double[6];
		List<Float> current = new ArrayList<>();
		float[] best = null;
		float bestArea = 0.0f;
		// where the last subpath started: a line after a close starts there (Java2D gives no move for it)
		float startX = 0.0f;
		float startY = 0.0f;
		while (true) {
			final boolean done = iterator.isDone();
			final int type = done ? PathIterator.SEG_MOVETO : iterator.currentSegment(segment);
			if (type == PathIterator.SEG_MOVETO || type == PathIterator.SEG_CLOSE) {
				final float[] part = new float[current.size()];
				for (int iii = 0; iii < part.length; iii++) {
					part[iii] = current.get(iii);
				}
				final float area = Math.abs(ShapeGeometry.signedArea(part));
				if (part.length >= 6 && area > bestArea) {
					best = part;
					bestArea = area;
				}
				current = new ArrayList<>();
			}
			if (done) {
				break;
			}
			if (type == PathIterator.SEG_MOVETO) {
				startX = (float) segment[0];
				startY = (float) segment[1];
			} else if (type == PathIterator.SEG_LINETO && current.isEmpty()) {
				current.add(startX);
				current.add(startY);
			}
			if (type == PathIterator.SEG_MOVETO || type == PathIterator.SEG_LINETO) {
				current.add((float) segment[0]);
				current.add((float) segment[1]);
			}
			iterator.next();
		}
		if (best == null || bestArea <= 0.0f) {
			throw new IllegalArgumentException("the SVG path '" + data + "' holds no area");
		}
		float minX = Float.MAX_VALUE;
		float minY = Float.MAX_VALUE;
		float maxX = -Float.MAX_VALUE;
		float maxY = -Float.MAX_VALUE;
		for (int iii = 0; iii < best.length; iii += 2) {
			minX = Math.min(minX, best[iii]);
			maxX = Math.max(maxX, best[iii]);
			minY = Math.min(minY, best[iii + 1]);
			maxY = Math.max(maxY, best[iii + 1]);
		}
		final float width = Math.max(1.0e-6f, maxX - minX);
		final float height = Math.max(1.0e-6f, maxY - minY);
		final float[] out = new float[best.length * 2];
		for (int iii = 0; iii < best.length / 2; iii++) {
			out[iii * 4] = (best[iii * 2] - minX) / width;
			out[iii * 4 + 2] = (best[iii * 2 + 1] - minY) / height;
		}
		return new BoxShape(null, null, out, text);
	}

	/** @return whether the shape is a rectangle with round corners (none, or every corner round) */
	public boolean isPlain() {
		if (this.corners != null) {
			for (final Corner kind : this.corners) {
				if (kind != Corner.ROUND) {
					return false;
				}
			}
			return true;
		}
		return this.preset == null && this.points == null;
	}

	/** @return whether the shape is a kind per corner, sized by the radius of the box */
	public boolean isCornerShape() {
		return this.corners != null;
	}

	/**
	 * The kind of a corner of a corner shape.
	 * @param index 0 top left, 1 top right, 2 bottom right, 3 bottom left
	 * @return the kind, null for a shape that is not a corner shape
	 */
	public Corner corner(final int index) {
		return this.corners == null ? null : this.corners[index];
	}

	/** The corners of the contour, counter-clockwise from the bottom right one: their index in the order of CSS. */
	private static final int[] CSS_CORNER = { 2, 1, 0, 3 };

	/**
	 * The contour of the shape over the box x0,y0 .. x1,y1 (y going up): a polygon, counter-clockwise, without two
	 * points at the same place.
	 * @param x0 the left of the box
	 * @param y0 the bottom of the box
	 * @param x1 the right of the box
	 * @param y1 the top of the box
	 * @param radius the radius of the corners (the size of a corner shape; the other shapes leave it aside)
	 * @param scale the pixels of the screen of one pixel of the shape (the UI scale)
	 * @return x, y of each point
	 */
	public float[] outline(final float x0, final float y0, final float x1, final float y1, final BorderRadius radius,
			final float scale) {
		final float width = Math.max(0.0f, x1 - x0);
		final float height = Math.max(0.0f, y1 - y0);
		final List<Float> out = new ArrayList<>();
		if (this.corners != null) {
			final float[] radii = CompositingDrawing.cornerRadii(radius, width, height);
			for (int corner = 0; corner < 4; corner++) {
				cornerPoints(out, this.corners[CSS_CORNER[corner]], corner, radii[corner], x0, y0, x1, y1);
			}
		} else {
			final float[] down = this.preset != null ? presetPoints(this.preset, width, height) : polygonPoints(width, height, scale);
			for (int iii = 0; iii + 1 < down.length; iii += 2) {
				out.add(x0 + down[iii]);
				out.add(y1 - down[iii + 1]);
			}
		}
		return ShapeGeometry.clean(out);
	}

	private float[] polygonPoints(final float width, final float height, final float scale) {
		if (this.points == null) {
			return new float[] { 0, 0, width, 0, width, height, 0, height };
		}
		final float[] out = new float[this.points.length / 2];
		for (int iii = 0; iii < out.length / 2; iii++) {
			out[iii * 2] = this.points[iii * 4] * width + this.points[iii * 4 + 1] * scale;
			out[iii * 2 + 1] = this.points[iii * 4 + 2] * height + this.points[iii * 4 + 3] * scale;
		}
		return out;
	}

	/** The points of a shape of a name, from the top left of the box, y going down. */
	private static float[] presetPoints(final Preset preset, final float w, final float h) {
		switch (preset) {
			case HEXAGON: {
				final float d = Math.min(h * 0.2887f, w * 0.5f);
				return new float[] { d, 0, w - d, 0, w, h * 0.5f, w - d, h, d, h, 0, h * 0.5f };
			}
			case OCTAGON: {
				final float c = Math.min(w, h) * 0.2929f;
				return new float[] { c, 0, w - c, 0, w, c, w, h - c, w - c, h, c, h, 0, h - c, 0, c };
			}
			case DIAMOND:
				return new float[] { w * 0.5f, 0, w, h * 0.5f, w * 0.5f, h, 0, h * 0.5f };
			case ARROW_RIGHT: {
				final float d = Math.min(h * 0.5f, w * 0.5f);
				return new float[] { 0, 0, w - d, 0, w, h * 0.5f, w - d, h, 0, h };
			}
			case ARROW_LEFT:
				return mirror(presetPoints(Preset.ARROW_RIGHT, w, h), w);
			case CHEVRON_RIGHT: {
				final float d = Math.min(h * 0.5f, w / 3.0f);
				return new float[] { 0, 0, w - d, 0, w, h * 0.5f, w - d, h, 0, h, d, h * 0.5f };
			}
			case CHEVRON_LEFT:
				return mirror(presetPoints(Preset.CHEVRON_RIGHT, w, h), w);
			case BANNER: {
				final float d = Math.min(h / 3.0f, w * 0.4f);
				return new float[] { 0, 0, w, 0, w, h, w * 0.5f, h - d, 0, h };
			}
			case RIBBON: {
				final float d = Math.min(h * 0.4f, w * 0.25f);
				return new float[] { 0, 0, w, 0, w - d, h * 0.5f, w, h, 0, h, d, h * 0.5f };
			}
			default:
				return new float[] { 0, 0, w, 0, w, h, 0, h };
		}
	}

	private static float[] mirror(final float[] down, final float width) {
		final float[] out = down.clone();
		for (int iii = 0; iii < out.length; iii += 2) {
			out[iii] = width - out[iii];
		}
		return out;
	}

	/**
	 * The points of a corner, counter-clockwise: from its start on one side to its end on the other, each kind at the
	 * same distance back from the corner of the box along each side (the radius).
	 */
	private static void cornerPoints(final List<Float> out, final Corner kind, final int corner, final float radius,
			final float x0, final float y0, final float x1, final float y1) {
		final float sx = CompositingDrawing.CORNER_SX[corner];
		final float sy = CompositingDrawing.CORNER_SY[corner];
		final float kx = sx > 0 ? x1 : x0;
		final float ky = sy > 0 ? y1 : y0;
		if (kind == Corner.SQUARE || radius < 0.01f) {
			out.add(kx);
			out.add(ky);
			return;
		}
		if (kind == Corner.BEVEL || kind == Corner.NOTCH) {
			// the start of the corner on its first side, the end on its second one: the radius back from the corner
			final float startAngle = CompositingDrawing.CORNER_ANGLE[corner];
			final float startX = kx - sx * radius * (1.0f - Math.abs(FMath.cos(startAngle)));
			final float startY = ky - sy * radius * (1.0f - Math.abs(FMath.sin(startAngle)));
			final float endX = kx - sx * radius * (1.0f - Math.abs(FMath.cos(startAngle + FMath.PI * 0.5f)));
			final float endY = ky - sy * radius * (1.0f - Math.abs(FMath.sin(startAngle + FMath.PI * 0.5f)));
			out.add(startX);
			out.add(startY);
			if (kind == Corner.NOTCH) {
				out.add(kx - sx * radius);
				out.add(ky - sy * radius);
			}
			out.add(endX);
			out.add(endY);
			return;
		}
		final int segments = CompositingDrawing.arcSegments(radius) * (kind == Corner.SQUIRCLE ? 2 : 1);
		for (int jjj = 0; jjj <= segments; jjj++) {
			final float angle = CompositingDrawing.CORNER_ANGLE[corner] + FMath.PI * 0.5f * jjj / segments;
			// along the corner, from its first side (c = 0, s = 1) to its second one (c = 1, s = 0)
			final float c = Math.max(0.0f, sx * FMath.cos(angle));
			final float s = Math.max(0.0f, sy * FMath.sin(angle));
			final float backX;
			final float backY;
			if (kind == Corner.SCOOP) {
				backX = radius * s;
				backY = radius * c;
			} else if (kind == Corner.SQUIRCLE) {
				backX = radius * (1.0f - (float) Math.sqrt(c));
				backY = radius * (1.0f - (float) Math.sqrt(s));
			} else {
				backX = radius * (1.0f - c);
				backY = radius * (1.0f - s);
			}
			out.add(kx - sx * backX);
			out.add(ky - sy * backY);
		}
	}

	/**
	 * Whether a point is inside a contour (even-odd rule).
	 * @param outline x, y of each point of the contour
	 * @param x the x of the point
	 * @param y the y of the point
	 * @return true when inside
	 */
	public static boolean contains(final float[] outline, final float x, final float y) {
		boolean inside = false;
		final int count = outline.length / 2;
		for (int iii = 0, jjj = count - 1; iii < count; jjj = iii++) {
			final float xi = outline[iii * 2];
			final float yi = outline[iii * 2 + 1];
			final float xj = outline[jjj * 2];
			final float yj = outline[jjj * 2 + 1];
			if (yi > y != yj > y && x < (xj - xi) * (y - yi) / (yj - yi) + xi) {
				inside = !inside;
			}
		}
		return inside;
	}

	@Override
	public boolean equals(final Object other) {
		return other instanceof final BoxShape shape && shape.text.equals(this.text);
	}

	@Override
	public int hashCode() {
		return this.text.hashCode();
	}

	/** @return the shape as a theme writes it */
	@Override
	public String toString() {
		return this.text;
	}
}
