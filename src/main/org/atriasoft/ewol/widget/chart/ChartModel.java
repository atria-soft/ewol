/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.chart;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The data of a {@link Chart}: the categories of the x axis and the series.
 * <pre>{@code
 * final ChartModel model = ChartModel.of("Jan", "Feb", "Mar")
 *         .add(ChartSeries.of("North", 12, 18, 9))
 *         .add(ChartSeries.of("South", 7, 11, 15));
 * Chart.create(model);
 * model.getSeries(0).setValues(14, 18, 10);   // the chart draws it again
 * }</pre>
 *
 * <p>The categories name the values of the series made {@link ChartSeries#of over categories}; a model whose series
 * are made of {@link ChartSeries#xy points} has a numeric x axis instead. The setters, of the model and of its series,
 * are silent: the chart draws again, no event is emitted.</p>
 */
public final class ChartModel {
	private final List<String> categories = new ArrayList<>();
	private final List<ChartSeries> series = new ArrayList<>();
	private final List<WeakReference<Runnable>> listeners = new ArrayList<>();
	/** Given to each series: a change of one is a change of the model. */
	private final Runnable relay = this::changed;

	/** An empty model: no category, no series. */
	public ChartModel() {}

	/**
	 * A model with categories.
	 * @param categories the names of the categories, in order
	 * @return a new model
	 */
	public static ChartModel of(final String... categories) {
		final ChartModel model = new ChartModel();
		model.categories.addAll(Arrays.asList(categories));
		return model;
	}

	/** @return the categories (a copy) */
	public List<String> getCategories() {
		return List.copyOf(this.categories);
	}

	/**
	 * Set the categories.
	 * @param categories the names of the categories, in order
	 */
	public void setCategories(final List<String> categories) {
		this.categories.clear();
		if (categories != null) {
			this.categories.addAll(categories);
		}
		changed();
	}

	/**
	 * The name of a category.
	 * @param index its rank
	 * @return its name, the rank plus one when the model has fewer categories than values
	 */
	public String getCategory(final int index) {
		return index >= 0 && index < this.categories.size() ? this.categories.get(index) : Integer.toString(index + 1);
	}

	/** @return the series (a copy), in their order */
	public List<ChartSeries> getSeries() {
		return List.copyOf(this.series);
	}

	/**
	 * A series.
	 * @param index its rank
	 * @return the series
	 */
	public ChartSeries getSeries(final int index) {
		return this.series.get(index);
	}

	/** @return the number of series */
	public int getSeriesCount() {
		return this.series.size();
	}

	/**
	 * Add a series at the end.
	 * @param added the series
	 * @return this model
	 */
	public ChartModel add(final ChartSeries added) {
		this.series.add(added);
		added.addListener(this.relay);
		changed();
		return this;
	}

	/**
	 * Remove a series.
	 * @param removed the series
	 */
	public void remove(final ChartSeries removed) {
		if (this.series.remove(removed)) {
			removed.removeListener(this.relay);
			changed();
		}
	}

	/** Remove every series (the categories stay). */
	public void clear() {
		for (final ChartSeries one : this.series) {
			one.removeListener(this.relay);
		}
		this.series.clear();
		changed();
	}

	/** @return whether a series is made of points (x, y): the x axis is numeric */
	public boolean isNumeric() {
		for (final ChartSeries one : this.series) {
			if (one.isXY()) {
				return true;
			}
		}
		return false;
	}

	/** @return whether there is nothing to draw: no series with a value */
	public boolean isEmpty() {
		for (final ChartSeries one : this.series) {
			if (one.size() > 0) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Listen to the model. It is held weakly: the owner (a chart) keeps the listener in a field for as long as it lives,
	 * and the model forgets it once it is collected (a chart that is gone leaves nothing behind).
	 */
	void addListener(final Runnable listener) {
		this.listeners.add(new WeakReference<>(listener));
	}

	void removeListener(final Runnable listener) {
		this.listeners.removeIf(reference -> {
			final Runnable held = reference.get();
			return held == null || held == listener;
		});
	}

	private void changed() {
		for (final WeakReference<Runnable> reference : List.copyOf(this.listeners)) {
			final Runnable listener = reference.get();
			if (listener == null) {
				// its chart is gone: forgotten
				this.listeners.remove(reference);
			} else {
				listener.run();
			}
		}
	}
}
