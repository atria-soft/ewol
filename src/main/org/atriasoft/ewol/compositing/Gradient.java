/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.UnaryOperator;

import org.atriasoft.etk.Color;

/**
 * A gradient, as CSS draws one over a box: linear along a line through the center of the box, or radial from its
 * center. A theme writes it {@code linear-gradient(180deg, #fff, #ccc)} or {@code radial-gradient(@primary, @surface)}
 * (see doc/THEMES.md); a widget gives it to {@link CompositingDrawing#setFillGradient(Gradient)}.
 */
public final class Gradient {
	/** The two kinds of gradient. */
	public enum Kind {
		/** Along a line through the center of the box, at an angle. */
		LINEAR,
		/** From the center of the box out to the farthest corner. */
		RADIAL
	}

	/**
	 * A color stop.
	 * @param color the color
	 * @param position where it stands, from 0 (the start of the gradient) to 1 (its end)
	 */
	public record Stop(Color color, float position) {}

	/** The stops put between two stops of different colors and alphas, so that drawing them is a premultiplied mix. */
	private static final int ALPHA_STEPS = 10;

	private final Kind kind;
	private final float angle;
	/** A linear gradient toward a corner: -1 left, 1 right (0: a plain angle). */
	private final int cornerX;
	/** A linear gradient toward a corner: -1 bottom, 1 top (0: a plain angle). */
	private final int cornerY;
	private final boolean circle;
	private final List<Stop> stops;
	/** The stops drawn: what vertex colors, mixed straight by the GPU, need to give the premultiplied mix of CSS. */
	private final List<Stop> paintStops;

	private Gradient(final Kind kind, final float angle, final int cornerX, final int cornerY, final boolean circle,
			final List<Stop> stops) {
		if (stops.size() < 2) {
			throw new IllegalArgumentException("a gradient needs two colors at least, got " + stops.size());
		}
		this.kind = kind;
		this.angle = angle;
		this.cornerX = cornerX;
		this.cornerY = cornerY;
		this.circle = circle;
		// the positions never go back, as in CSS: a stop before the previous one stands on it
		final List<Stop> ordered = new ArrayList<>(stops.size());
		float last = Float.NEGATIVE_INFINITY;
		for (final Stop stop : stops) {
			last = Math.max(last, stop.position());
			ordered.add(stop.position() == last ? stop : new Stop(stop.color(), last));
		}
		this.stops = Collections.unmodifiableList(ordered);
		this.paintStops = Collections.unmodifiableList(paintStops(ordered));
	}

	/**
	 * The stops to draw: a transparent stop takes the color of its neighbours (two stops at its place when they
	 * differ), and stops of a premultiplied mix are put between two stops of different colors and alphas.
	 */
	private static List<Stop> paintStops(final List<Stop> stops) {
		final List<Stop> clear = new ArrayList<>(stops.size() + 2);
		for (int iii = 0; iii < stops.size(); iii++) {
			final Stop stop = stops.get(iii);
			if (stop.color().a() > 0.0f) {
				clear.add(stop);
				continue;
			}
			Color before = iii > 0 ? stops.get(iii - 1).color() : null;
			Color after = iii + 1 < stops.size() ? stops.get(iii + 1).color() : null;
			if (before == null || before.a() <= 0.0f) {
				before = after;
			}
			if (after == null || after.a() <= 0.0f) {
				after = before;
			}
			if (before == null || before.a() <= 0.0f) {
				clear.add(stop);
				continue;
			}
			clear.add(new Stop(before.withA(0.0f), stop.position()));
			if (!sameRgb(before, after)) {
				clear.add(new Stop(after.withA(0.0f), stop.position()));
			}
		}
		final List<Stop> out = new ArrayList<>(clear.size());
		out.add(clear.get(0));
		for (int iii = 1; iii < clear.size(); iii++) {
			final Stop previous = clear.get(iii - 1);
			final Stop stop = clear.get(iii);
			final float span = stop.position() - previous.position();
			if (span > 0.0f && previous.color().a() != stop.color().a() && !sameRgb(previous.color(), stop.color())) {
				for (int step = 1; step < ALPHA_STEPS; step++) {
					final float ratio = (float) step / ALPHA_STEPS;
					out.add(new Stop(premultipliedMix(previous.color(), stop.color(), ratio),
							previous.position() + span * ratio));
				}
			}
			out.add(stop);
		}
		return out;
	}

	private static boolean sameRgb(final Color first, final Color second) {
		return first.r() == second.r() && first.g() == second.g() && first.b() == second.b();
	}

	/**
	 * A linear gradient of colors spread evenly.
	 * @param angle the direction in degrees, as in CSS: 0 toward the top, 90 toward the right, 180 toward the bottom
	 * @param colors the colors, two at least
	 * @return the gradient
	 */
	public static Gradient linear(final float angle, final Color... colors) {
		return new Gradient(Kind.LINEAR, angle, 0, 0, false, evenly(colors));
	}

	/**
	 * A linear gradient with its stops.
	 * @param angle the direction in degrees, as in CSS: 0 toward the top, 90 toward the right, 180 toward the bottom
	 * @param stops the stops, two at least, their positions growing
	 * @return the gradient
	 */
	public static Gradient linear(final float angle, final List<Stop> stops) {
		return new Gradient(Kind.LINEAR, angle, 0, 0, false, stops);
	}

	/**
	 * A linear gradient toward a corner of the box (CSS {@code to top right}): its angle follows the proportions of the
	 * box, so that the middle line joins the two other corners.
	 * @param right toward the right (else the left)
	 * @param top toward the top (else the bottom)
	 * @param stops the stops, two at least, their positions growing
	 * @return the gradient
	 */
	public static Gradient linearToCorner(final boolean right, final boolean top, final List<Stop> stops) {
		final float angle = top ? (right ? 45.0f : 315.0f) : (right ? 135.0f : 225.0f);
		return new Gradient(Kind.LINEAR, angle, right ? 1 : -1, top ? 1 : -1, false, stops);
	}

	/**
	 * A radial gradient of colors spread evenly, from the center (the first color) to the farthest corner, along an
	 * ellipse of the proportions of the box.
	 * @param colors the colors, two at least
	 * @return the gradient
	 */
	public static Gradient radial(final Color... colors) {
		return new Gradient(Kind.RADIAL, 0.0f, 0, 0, false, evenly(colors));
	}

	/**
	 * A radial gradient with its stops.
	 * @param circle true for a circle (CSS {@code circle}), false for an ellipse of the proportions of the box
	 * @param stops the stops, two at least, their positions growing
	 * @return the gradient
	 */
	public static Gradient radial(final boolean circle, final List<Stop> stops) {
		return new Gradient(Kind.RADIAL, 0.0f, 0, 0, circle, stops);
	}

	private static List<Stop> evenly(final Color... colors) {
		final List<Stop> out = new ArrayList<>(colors.length);
		for (int iii = 0; iii < colors.length; iii++) {
			out.add(new Stop(colors[iii], colors.length == 1 ? 0.0f : (float) iii / (colors.length - 1)));
		}
		return out;
	}

	/** @return the kind */
	public Kind getKind() {
		return this.kind;
	}

	/** @return the direction of a linear gradient in degrees (0 toward the top, clockwise) */
	public float getAngle() {
		return this.angle;
	}

	/** @return whether a radial gradient is a circle (else an ellipse of the proportions of the box) */
	public boolean isCircle() {
		return this.circle;
	}

	/** @return whether a linear gradient goes toward a corner, its angle following the proportions of the box */
	public boolean isToCorner() {
		return this.cornerX != 0;
	}

	/** @return the stops, their positions growing */
	public List<Stop> getStops() {
		return this.stops;
	}

	/**
	 * The stops to draw, their positions growing: those of {@link #getStops()}, a transparent stop taking the color of
	 * its neighbours, and stops of the premultiplied mix put between two stops of different colors and alphas (vertex
	 * colors are mixed straight). The color is linear between two of them.
	 * @return the stops
	 */
	public List<Stop> getPaintStops() {
		return this.paintStops;
	}

	/**
	 * Whether the color is a linear function of the place: a linear gradient of two stops drawn at its two ends. A
	 * triangle of such a gradient is drawn exactly by its three corners; another one is split.
	 * @return true when linear
	 */
	public boolean isLinearOnly() {
		return this.kind == Kind.LINEAR && this.paintStops.size() == 2 && this.paintStops.get(0).position() <= 0.0f
				&& this.paintStops.get(1).position() >= 1.0f;
	}

	/**
	 * The lowest alpha of the stops: a gradient is opaque when it is 1.
	 * @return the alpha, 0 to 1
	 */
	public float minAlpha() {
		float out = 1.0f;
		for (final Stop stop : this.stops) {
			out = Math.min(out, stop.color().a());
		}
		return out;
	}

	/**
	 * The same gradient, each color changed ({@code mix(@base, @text, 0.1)} in a theme state changes each stop).
	 * @param change what to do to a color
	 * @return the new gradient
	 */
	public Gradient map(final UnaryOperator<Color> change) {
		final List<Stop> out = new ArrayList<>(this.stops.size());
		for (final Stop stop : this.stops) {
			out.add(new Stop(change.apply(stop.color()), stop.position()));
		}
		return new Gradient(this.kind, this.angle, this.cornerX, this.cornerY, this.circle, out);
	}

	/**
	 * A gradient between two others, stop by stop (the color mixed with its alpha, the position and the angle moved),
	 * for an animated transition. Only two gradients of the same kind and the same number of stops mix; others do not
	 * (a transition then jumps from one to the other at half way, as CSS does for values it cannot mix).
	 * @param from the gradient at 0
	 * @param to the gradient at 1
	 * @param ratio how far from {@code from} toward {@code to}, 0 to 1 (clamped)
	 * @return the gradient between, {@code from} at 0, {@code to} at 1; null when the two do not mix
	 */
	public static Gradient interpolate(final Gradient from, final Gradient to, final float ratio) {
		if (from.kind != to.kind || from.circle != to.circle || from.cornerX != to.cornerX || from.cornerY != to.cornerY
				|| from.stops.size() != to.stops.size()) {
			return null;
		}
		final float tt = Math.max(0.0f, Math.min(1.0f, ratio));
		if (tt <= 0.0f) {
			return from;
		}
		if (tt >= 1.0f) {
			return to;
		}
		final List<Stop> out = new ArrayList<>(from.stops.size());
		for (int iii = 0; iii < from.stops.size(); iii++) {
			final Stop first = from.stops.get(iii);
			final Stop second = to.stops.get(iii);
			out.add(new Stop(premultipliedMix(first.color(), second.color(), tt),
					first.position() + (second.position() - first.position()) * tt));
		}
		return new Gradient(from.kind, from.angle + (to.angle - from.angle) * tt, from.cornerX, from.cornerY,
				from.circle, out);
	}

	/**
	 * The color at a place along the gradient, the stops mixed with their alpha taken into account (as CSS does:
	 * a transparent stop does not darken its neighbour).
	 * @param position from 0 (start) to 1 (end), clamped
	 * @return the color
	 */
	public Color colorAt(final float position) {
		final Stop first = this.paintStops.get(0);
		if (position <= first.position()) {
			return first.color();
		}
		for (int iii = 1; iii < this.paintStops.size(); iii++) {
			final Stop stop = this.paintStops.get(iii);
			if (position <= stop.position()) {
				final Stop previous = this.paintStops.get(iii - 1);
				final float span = stop.position() - previous.position();
				final float ratio = span <= 0.0f ? 1.0f : (position - previous.position()) / span;
				return premultipliedMix(previous.color(), stop.color(), ratio);
			}
		}
		return this.paintStops.get(this.paintStops.size() - 1).color();
	}

	/**
	 * The color at a place along the gradient, taken in the span between two stops that holds {@code near}: a piece
	 * of a shape between two stops gives its points on a stop the color of its own side (a hard stop stays hard).
	 * @param position from 0 (start) to 1 (end)
	 * @param near a place inside the piece
	 * @return the color
	 */
	public Color colorAt(final float position, final float near) {
		final Stop first = this.paintStops.get(0);
		if (near <= first.position()) {
			return first.color();
		}
		for (int iii = 1; iii < this.paintStops.size(); iii++) {
			final Stop stop = this.paintStops.get(iii);
			if (near <= stop.position()) {
				final Stop previous = this.paintStops.get(iii - 1);
				final float span = stop.position() - previous.position();
				final float ratio = span <= 0.0f ? 1.0f : (position - previous.position()) / span;
				return premultipliedMix(previous.color(), stop.color(), ratio);
			}
		}
		return this.paintStops.get(this.paintStops.size() - 1).color();
	}

	/**
	 * The color at a point of a box, y going up.
	 * @param xxx the abscissa of the point
	 * @param yyy the ordinate of the point
	 * @param x0 the left of the box
	 * @param y0 the bottom of the box
	 * @param x1 the right of the box
	 * @param y1 the top of the box
	 * @return the color
	 */
	public Color colorAt(final float xxx, final float yyy, final float x0, final float y0, final float x1,
			final float y1) {
		return colorAt(positionAt(xxx, yyy, x0, y0, x1, y1));
	}

	/**
	 * Where a point of a box stands along the gradient, as CSS places it: a linear gradient runs along the line of its
	 * angle through the center, long enough for its two ends to touch the two farthest corners; a radial one grows
	 * from the center to the farthest corner.
	 * @return the position, 0 at the start and 1 at the end (out of 0..1 past them)
	 */
	public float positionAt(final float xxx, final float yyy, final float x0, final float y0, final float x1,
			final float y1) {
		final float width = Math.abs(x1 - x0);
		final float height = Math.abs(y1 - y0);
		final float dx = xxx - (x0 + x1) * 0.5f;
		final float dy = yyy - (y0 + y1) * 0.5f;
		if (this.kind == Kind.LINEAR) {
			float dirX;
			float dirY;
			if (this.cornerX != 0) {
				// CSS "to top right": the middle line joins the two other corners, the direction is across it
				dirX = this.cornerX * height;
				dirY = this.cornerY * width;
				final float norm = (float) Math.sqrt(dirX * dirX + dirY * dirY);
				if (norm <= 0.0f) {
					return 0.0f;
				}
				dirX /= norm;
				dirY /= norm;
			} else {
				final double rad = Math.toRadians(this.angle);
				// CSS: 0deg points up, angles turn clockwise; y goes up here
				dirX = (float) Math.sin(rad);
				dirY = (float) Math.cos(rad);
			}
			final float length = Math.abs(width * dirX) + Math.abs(height * dirY);
			if (length <= 0.0f) {
				return 0.0f;
			}
			return (dx * dirX + dy * dirY) / length + 0.5f;
		}
		if (this.circle) {
			final float radius = (float) Math.sqrt(width * width + height * height) * 0.5f;
			return radius <= 0.0f ? 0.0f : (float) Math.sqrt(dx * dx + dy * dy) / radius;
		}
		// the ellipse of the proportions of the box through its corners: radii of half the sides times sqrt(2)
		final float rx = width * 0.5f * (float) Math.sqrt(2.0);
		final float ry = height * 0.5f * (float) Math.sqrt(2.0);
		if (rx <= 0.0f || ry <= 0.0f) {
			return 0.0f;
		}
		final float ex = dx / rx;
		final float ey = dy / ry;
		return (float) Math.sqrt(ex * ex + ey * ey);
	}

	/** Two colors mixed as premultiplied colors: the color of a transparent one does not show. */
	private static Color premultipliedMix(final Color first, final Color second, final float ratio) {
		final float tt = Math.max(0.0f, Math.min(1.0f, ratio));
		final float alpha = first.a() + (second.a() - first.a()) * tt;
		if (alpha <= 0.0f) {
			return new Color(first.r() + (second.r() - first.r()) * tt, first.g() + (second.g() - first.g()) * tt,
					first.b() + (second.b() - first.b()) * tt, 0.0f);
		}
		final float red = (first.r() * first.a() + (second.r() * second.a() - first.r() * first.a()) * tt) / alpha;
		final float green = (first.g() * first.a() + (second.g() * second.a() - first.g() * first.a()) * tt) / alpha;
		final float blue = (first.b() * first.a() + (second.b() * second.a() - first.b() * first.a()) * tt) / alpha;
		return new Color(red, green, blue, alpha);
	}

	@Override
	public boolean equals(final Object other) {
		return other instanceof final Gradient gradient && gradient.kind == this.kind && gradient.angle == this.angle
				&& gradient.cornerX == this.cornerX && gradient.cornerY == this.cornerY && gradient.circle == this.circle && gradient.stops.equals(this.stops);
	}

	@Override
	public int hashCode() {
		return ((this.kind.hashCode() * 31 + Float.hashCode(this.angle)) * 31 + this.stops.hashCode()) * 9
				+ (this.cornerX + 1) * 3 + this.cornerY + 1 + (this.circle ? 1 : 0);
	}

	@Override
	public String toString() {
		final StringBuilder out = new StringBuilder(this.kind == Kind.LINEAR ? "linear-gradient(" : "radial-gradient(");
		if (this.cornerX != 0) {
			out.append("to ").append(this.cornerY > 0 ? "top " : "bottom ").append(this.cornerX > 0 ? "right" : "left");
		} else if (this.kind == Kind.LINEAR) {
			out.append(this.angle).append("deg");
		} else if (this.circle) {
			out.append("circle");
		}
		for (int iii = 0; iii < this.stops.size(); iii++) {
			if (iii > 0 || this.kind == Kind.LINEAR || this.circle) {
				out.append(", ");
			}
			out.append(this.stops.get(iii).color()).append(' ').append(this.stops.get(iii).position() * 100.0f)
					.append('%');
		}
		return out.append(')').toString();
	}
}
