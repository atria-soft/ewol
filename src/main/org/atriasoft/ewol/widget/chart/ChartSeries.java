/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.chart;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.atriasoft.etk.Color;

/**
 * One series of a {@link Chart}: a name, its values and how it looks.
 * <pre>{@code
 * ChartSeries.of("Sales", 12, 18, 9, 24);                       // one value per category of the model
 * ChartSeries.xy("Speed", new double[] { 0, 1.5, 3 }, new double[] { 2, 4, 3 });   // points (x, y)
 * ChartSeries.of("Target", 15, 15, 15, 15).kind(ChartType.LINE);                   // a line over bars
 * }</pre>
 *
 * <p>A series has values over the categories of its model (the value {@code i} is at the category {@code i}), or
 * points {@code (x, y)} on a numeric x axis. Its color is the theme's ({@code series-0}..{@code series-7} of the
 * {@code Chart} style, by its rank) unless {@link #setColor(Color) set}; a hidden series is out of the plot and
 * greyed in the legend. Its kind ({@link #setKind(ChartType)}) is the chart's unless set: bars and lines on the same
 * axes.</p>
 *
 * <p>The setters are silent (no event): the chart that shows the series draws it again.</p>
 */
public final class ChartSeries {
	private String name;
	private double[] xs;
	private double[] ys;
	private Color color = null;
	private ChartType kind = null;
	private boolean visible = true;
	private final List<Runnable> listeners = new ArrayList<>();

	private ChartSeries(final String name, final double[] xs, final double[] ys) {
		this.name = name == null ? "" : name;
		this.xs = xs;
		this.ys = ys;
	}

	/**
	 * A series of values over the categories of its model.
	 * @param name the name, shown in the legend and the crosshair box
	 * @param values the value of each category, in order
	 * @return a new series
	 */
	public static ChartSeries of(final String name, final double... values) {
		return new ChartSeries(name, null, values == null ? new double[0] : values.clone());
	}

	/**
	 * A series of points on a numeric x axis.
	 * @param name the name, shown in the legend and the crosshair box
	 * @param xs the x of each point, growing
	 * @param ys the y of each point (as many as xs: the shorter one wins)
	 * @return a new series
	 */
	public static ChartSeries xy(final String name, final double[] xs, final double[] ys) {
		final int count = Math.min(xs == null ? 0 : xs.length, ys == null ? 0 : ys.length);
		return new ChartSeries(name, Arrays.copyOf(xs == null ? new double[0] : xs, count),
				Arrays.copyOf(ys == null ? new double[0] : ys, count));
	}

	/** @return the name */
	public String getName() {
		return this.name;
	}

	/**
	 * Set the name.
	 * @param name the name shown in the legend
	 */
	public void setName(final String name) {
		this.name = name == null ? "" : name;
		changed();
	}

	/** @return whether the series is made of points (x, y), not of values over categories */
	public boolean isXY() {
		return this.xs != null;
	}

	/** @return the number of values (or points) */
	public int size() {
		return this.ys.length;
	}

	/**
	 * The y of a value.
	 * @param index the rank of the value (or point)
	 * @return its y, NaN out of the series
	 */
	public double getY(final int index) {
		return index >= 0 && index < this.ys.length ? this.ys[index] : Double.NaN;
	}

	/**
	 * The x of a value: its x for a series of points, its rank for a series over categories.
	 * @param index the rank of the value (or point)
	 * @return its x
	 */
	public double getX(final int index) {
		return this.xs == null ? index : this.xs[index];
	}

	/** @return a copy of the values (the y of the points) */
	public double[] getValues() {
		return this.ys.clone();
	}

	/**
	 * Set the values over the categories: the series is no more made of points.
	 * @param values the value of each category
	 */
	public void setValues(final double... values) {
		this.xs = null;
		this.ys = values == null ? new double[0] : values.clone();
		changed();
	}

	/**
	 * Set the points.
	 * @param xs the x of each point, growing
	 * @param ys the y of each point
	 */
	public void setPoints(final double[] xs, final double[] ys) {
		final int count = Math.min(xs == null ? 0 : xs.length, ys == null ? 0 : ys.length);
		this.xs = Arrays.copyOf(xs == null ? new double[0] : xs, count);
		this.ys = Arrays.copyOf(ys == null ? new double[0] : ys, count);
		changed();
	}

	/**
	 * Add a value at the end (a series over categories) and drop the first ones beyond a count: a live series.
	 * @param value the new value
	 * @param keep the most values kept (0 or less: all)
	 */
	public void push(final double value, final int keep) {
		final int start = keep > 0 ? Math.max(0, this.ys.length + 1 - keep) : 0;
		final double[] next = new double[this.ys.length + 1 - start];
		System.arraycopy(this.ys, start, next, 0, this.ys.length - start);
		next[next.length - 1] = value;
		this.xs = null;
		this.ys = next;
		changed();
	}

	/** @return the color set, null for the theme's */
	public Color getColor() {
		return this.color;
	}

	/**
	 * Set the color.
	 * @param color the color, null for the theme's palette
	 */
	public void setColor(final Color color) {
		this.color = color;
		changed();
	}

	/** @return the kind set, null for the chart's */
	public ChartType getKind() {
		return this.kind;
	}

	/**
	 * Draw this series as bars or as a line whatever the chart's type: a mixed chart.
	 * @param kind the kind, null for the chart's
	 */
	public void setKind(final ChartType kind) {
		this.kind = kind;
		changed();
	}

	/** @return whether the series is drawn */
	public boolean isVisible() {
		return this.visible;
	}

	/**
	 * Show or hide the series (a click on its legend item does it too, and emits {@link Chart#SERIES_TOGGLE}).
	 * @param visible false to hide it
	 */
	public void setVisible(final boolean visible) {
		if (this.visible != visible) {
			this.visible = visible;
			changed();
		}
	}

	/**
	 * Fluent {@link #setColor(Color)}.
	 * @param color the color
	 * @return this series
	 */
	public ChartSeries color(final Color color) {
		setColor(color);
		return this;
	}

	/**
	 * Fluent {@link #setKind(ChartType)}.
	 * @param kind the kind
	 * @return this series
	 */
	public ChartSeries kind(final ChartType kind) {
		setKind(kind);
		return this;
	}

	/**
	 * Fluent {@link #setVisible(boolean)}.
	 * @param visible false to hide it
	 * @return this series
	 */
	public ChartSeries visible(final boolean visible) {
		setVisible(visible);
		return this;
	}

	void addListener(final Runnable listener) {
		this.listeners.add(listener);
	}

	void removeListener(final Runnable listener) {
		this.listeners.remove(listener);
	}

	private void changed() {
		for (final Runnable listener : List.copyOf(this.listeners)) {
			listener.run();
		}
	}
}
