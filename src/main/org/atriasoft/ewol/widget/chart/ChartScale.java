/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.chart;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The arithmetic of the axes of a {@link Chart}, without drawing: "nice" ticks (steps of 1, 2 or 5 times a power of
 * ten), the default labels, and the points of a long series kept for the screen (the first, the last, the lowest and
 * the highest of each column of pixels).
 */
public final class ChartScale {
	/** The ticks of an axis: its limits, the step between two ticks and the value of each tick. */
	public record Ticks(double min, double max, double step, double[] values) {}

	/** Below this span an axis has no width: it is widened around its value. */
	private static final double FLAT = 1e-12;
	/** The most decimals of a label: a step of 2e-13 (the smallest of an axis wider than FLAT) needs 13. */
	private static final int MAX_DECIMALS = 15;
	/** The pieces of each span of a smooth curve. */
	private static final int SMOOTH_STEPS = 8;
	/** The slack, in pixels, of a point on the edge of the plot (the rounding of the float): it is inside. */
	private static final float CLIP_TOLERANCE = 1e-3f;

	private ChartScale() {}

	/**
	 * The nice step for a span cut in about {@code count} intervals: 1, 2 or 5 times a power of ten, at least the
	 * span divided by the count.
	 * @param span the span of the axis (max - min)
	 * @param count the number of intervals wanted (at least 1)
	 * @return the step, 1 for a span of 0 or less
	 */
	public static double niceStep(final double span, final int count) {
		final double raw = span / Math.max(1, count);
		if (!(raw > 0.0) || Double.isInfinite(raw)) {
			return 1.0;
		}
		final double power = Math.pow(10.0, Math.floor(Math.log10(raw)));
		final double fraction = raw / power;
		final double nice;
		if (fraction <= 1.0 + 1e-9) {
			nice = 1.0;
		} else if (fraction <= 2.0 + 1e-9) {
			nice = 2.0;
		} else if (fraction <= 5.0 + 1e-9) {
			nice = 5.0;
		} else {
			nice = 10.0;
		}
		return nice * power;
	}

	/**
	 * The ticks of an axis whose limits follow the data: they widen to the nice step around it.
	 * @param min the lowest value to show
	 * @param max the highest value to show
	 * @param count the number of intervals wanted
	 * @return the ticks, from the widened min to the widened max
	 */
	public static Ticks auto(final double min, final double max, final int count) {
		double low = min;
		double high = max;
		if (Double.isNaN(low) || Double.isNaN(high) || Double.isInfinite(low) || Double.isInfinite(high)) {
			low = 0.0;
			high = 1.0;
		}
		if (high - low < FLAT) {
			final double around = Math.abs(low) < FLAT ? 1.0 : Math.abs(low) * 0.1;
			low -= around;
			high += around;
			if (min >= 0.0 && low < 0.0) {
				low = 0.0;
			}
		}
		final double step = niceStep(high - low, count);
		final double niceMin = Math.floor(low / step + 1e-9) * step;
		final double niceMax = Math.ceil(high / step - 1e-9) * step;
		return new Ticks(clean(niceMin, step), clean(niceMax, step), step, between(niceMin, niceMax, step));
	}

	/**
	 * The ticks of an axis whose limits are given: the nice multiples of the step between them.
	 * @param min the lowest value of the axis
	 * @param max the highest value of the axis
	 * @param count the number of intervals wanted
	 * @return the ticks, between min and max (they may not fall on them)
	 */
	public static Ticks fixed(final double min, final double max, final int count) {
		final double low = Math.min(min, max);
		final double high = Math.max(min, max) - Math.min(min, max) < FLAT ? low + 1.0 : Math.max(min, max);
		final double step = niceStep(high - low, count);
		return new Ticks(low, high, step, between(Math.ceil(low / step - 1e-9) * step, high, step));
	}

	/** The multiples of the step from a first one up to the max, rounded to the step. */
	private static double[] between(final double first, final double max, final double step) {
		final int count = Math.max(0, (int) Math.floor((max - first) / step + 1e-9) + 1);
		final double[] values = new double[Math.min(count, 1000)];
		for (int iii = 0; iii < values.length; iii++) {
			values[iii] = clean(first + iii * step, step);
		}
		return values;
	}

	/**
	 * A value on the grid of the step, without the dust of the floating point (0.30000000000000004), nor -0. It is
	 * rounded to the decimals of the step, never fewer (a step of 2e-12 keeps 12 of them).
	 */
	private static double clean(final double value, final double step) {
		final double rounded = Math.rint(value / step) * step;
		final double scale = Math.pow(10.0, decimals(step));
		final double result = Math.rint(rounded * scale) / scale;
		return result == 0.0 ? 0.0 : result;
	}

	/**
	 * The number of decimals the labels of a step need: 0 for 5, 1 for 0.5, 2 for 0.25.
	 * @param step the step of the ticks
	 * @return the decimals, at most 15
	 */
	public static int decimals(final double step) {
		for (int iii = 0; iii < MAX_DECIMALS; iii++) {
			final double scaled = Math.abs(step) * Math.pow(10.0, iii);
			// relative: a step of 2e-12 is not "whole" at 0 decimals
			if (Math.abs(scaled - Math.rint(scaled)) <= 1e-6 * scaled) {
				return iii;
			}
		}
		return MAX_DECIMALS;
	}

	/**
	 * The default label of a value of an axis: as many decimals as the step needs, no "-0".
	 * @param value the value
	 * @param step the step of the ticks
	 * @return the label
	 */
	public static String format(final double value, final double step) {
		final String text = String.format(Locale.ROOT, "%." + decimals(step) + "f", value);
		if (text.matches("-0(\\.0*)?")) {
			return text.substring(1);
		}
		return text;
	}

	/**
	 * The default label of a value read on the chart (the crosshair box): one decimal from 100, two from 1, four
	 * below, without the zeros at the end, no "-0".
	 * @param value the value
	 * @return the label
	 */
	public static String formatValue(final double value) {
		final double size = Math.abs(value);
		final int decimals = size >= 100.0 ? 1 : size >= 1.0 ? 2 : 4;
		String text = String.format(Locale.ROOT, "%." + decimals + "f", value);
		if (text.indexOf('.') >= 0) {
			int end = text.length();
			while (text.charAt(end - 1) == '0') {
				end--;
			}
			if (text.charAt(end - 1) == '.') {
				end--;
			}
			text = text.substring(0, end);
		}
		if ("-0".equals(text)) {
			return "0";
		}
		return text;
	}

	/**
	 * A smooth curve through points (x, y) whose x grow: a monotone cubic one (Fritsch-Butland), {@link #SMOOTH_STEPS}
	 * pieces a span. y stays a function of x and never goes beyond the two values of its span, so the curve never
	 * leaves the range of the data (a plot) and a flat part stays flat.
	 * @param points the points, at least two, each {x, y}
	 * @return the points of the curve, the given ones included
	 */
	public static List<float[]> smooth(final List<float[]> points) {
		final int count = points.size();
		if (count < 2) {
			return new ArrayList<>(points);
		}
		final double[] width = new double[count - 1];
		final double[] slope = new double[count - 1];
		for (int iii = 0; iii < count - 1; iii++) {
			width[iii] = points.get(iii + 1)[0] - points.get(iii)[0];
			slope[iii] = width[iii] > 0.0 ? (points.get(iii + 1)[1] - points.get(iii)[1]) / width[iii] : 0.0;
		}
		final double[] tangent = new double[count];
		tangent[0] = slope[0];
		tangent[count - 1] = slope[count - 2];
		for (int iii = 1; iii < count - 1; iii++) {
			if (width[iii - 1] <= 0.0 || width[iii] <= 0.0 || slope[iii - 1] * slope[iii] <= 0.0) {
				// a peak, a valley or a flat part: horizontal, so the curve does not overshoot it
				tangent[iii] = 0.0;
			} else {
				final double first = 2.0 * width[iii] + width[iii - 1];
				final double second = width[iii] + 2.0 * width[iii - 1];
				tangent[iii] = (first + second) / (first / slope[iii - 1] + second / slope[iii]);
			}
		}
		final List<float[]> out = new ArrayList<>();
		out.add(points.get(0));
		for (int iii = 0; iii < count - 1; iii++) {
			final float[] from = points.get(iii);
			final float[] to = points.get(iii + 1);
			if (width[iii] > 0.0) {
				for (int step = 1; step < SMOOTH_STEPS; step++) {
					final double t = (double) step / SMOOTH_STEPS;
					final double t2 = t * t;
					final double t3 = t2 * t;
					final double y = (2 * t3 - 3 * t2 + 1) * from[1] + (t3 - 2 * t2 + t) * width[iii] * tangent[iii]
							+ (-2 * t3 + 3 * t2) * to[1] + (t3 - t2) * width[iii] * tangent[iii + 1];
					out.add(new float[] { (float) (from[0] + width[iii] * t), (float) y });
				}
			}
			out.add(to);
		}
		return out;
	}

	/**
	 * The part of a path between two x: a segment that crosses an edge is cut there (the y interpolated), the points
	 * beyond are dropped.
	 * @param path the points, each {x, y}, the x growing
	 * @param left the x of the left edge
	 * @param right the x of the right edge
	 * @return the points inside, with those where the path meets the edges; empty when it never comes in
	 */
	public static List<float[]> clip(final List<float[]> path, final float left, final float right) {
		final List<float[]> out = new ArrayList<>();
		for (int iii = 0; iii < path.size(); iii++) {
			final float[] point = path.get(iii);
			if (iii > 0) {
				final float[] before = path.get(iii - 1);
				final float dx = point[0] - before[0];
				if (dx != 0.0f) {
					// where the segment meets each edge, in the order of the walk
					final float atLeft = (left - before[0]) / dx;
					final float atRight = (right - before[0]) / dx;
					final boolean leftFirst = atLeft <= atRight;
					for (int pass = 0; pass < 2; pass++) {
						final boolean isLeft = (pass == 0) == leftFirst;
						final float at = isLeft ? atLeft : atRight;
						if (at > 0.0f && at < 1.0f) {
							out.add(new float[] { isLeft ? left : right, before[1] + (point[1] - before[1]) * at });
						}
					}
				}
			}
			if (point[0] >= left - CLIP_TOLERANCE && point[0] <= right + CLIP_TOLERANCE) {
				out.add(point);
			}
		}
		return out;
	}

	/**
	 * The points of a long series that the screen shows: per column of pixels the first, the lowest, the highest and
	 * the last one (the shape of the curve and its peaks stay). A series no longer than four points a column is kept
	 * whole. A value that is not finite is no lowest nor highest, and is kept (once for a run of them) so that the line
	 * still breaks there.
	 * @param xs the x of each point, growing
	 * @param ys the y of each point
	 * @param xMin the x of the left edge of the plot
	 * @param xMax the x of the right edge
	 * @param columns the width of the plot in pixels
	 * @return the indices of the points kept, growing
	 */
	public static int[] decimate(final double[] xs, final double[] ys, final double xMin, final double xMax,
			final int columns) {
		final int count = Math.min(xs.length, ys.length);
		if (columns <= 0 || count <= columns * 4 || !(xMax > xMin)) {
			final int[] all = new int[count];
			for (int iii = 0; iii < count; iii++) {
				all[iii] = iii;
			}
			return all;
		}
		int[] kept = new int[columns * 4 + 8];
		int size = 0;
		// the first non-finite value of each run of them: kept, so that the line still breaks there
		int[] gaps = new int[8];
		int gapCount = 0;
		boolean inGap = false;
		int column = Integer.MIN_VALUE;
		int first = -1;
		int low = -1;
		int high = -1;
		int last = -1;
		for (int iii = 0; iii <= count; iii++) {
			if (iii < count && !(Double.isFinite(xs[iii]) && Double.isFinite(ys[iii]))) {
				if (!inGap) {
					if (gapCount == gaps.length) {
						gaps = Arrays.copyOf(gaps, gapCount * 2);
					}
					gaps[gapCount++] = iii;
				}
				inGap = true;
				continue;
			}
			inGap = false;
			// a point out of the plot falls in a column of its own on each side
			final int here = iii < count
					? Math.max(-1, Math.min(columns, (int) Math.floor((xs[iii] - xMin) / (xMax - xMin) * columns)))
					: Integer.MAX_VALUE;
			if (here != column) {
				// the points of the column that ends, and the gaps met since the last flush, in order
				final int[] group = new int[(first >= 0 ? 4 : 0) + gapCount];
				int length = 0;
				if (first >= 0) {
					group[length++] = first;
					group[length++] = low;
					group[length++] = high;
					group[length++] = last;
				}
				for (int jjj = 0; jjj < gapCount; jjj++) {
					group[length++] = gaps[jjj];
				}
				gapCount = 0;
				Arrays.sort(group);
				for (final int index : group) {
					if (size == 0 || kept[size - 1] != index) {
						if (size == kept.length) {
							kept = Arrays.copyOf(kept, size * 2);
						}
						kept[size++] = index;
					}
				}
				if (iii == count) {
					break;
				}
				column = here;
				first = iii;
				low = iii;
				high = iii;
			}
			// the lowest and the highest are chosen among the finite values only
			if (ys[iii] < ys[low]) {
				low = iii;
			}
			if (ys[iii] > ys[high]) {
				high = iii;
			}
			last = iii;
		}
		return Arrays.copyOf(kept, size);
	}
}
