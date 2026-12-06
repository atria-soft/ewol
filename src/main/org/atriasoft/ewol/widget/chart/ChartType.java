/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.chart;

/** How a series is drawn: the type of a {@link Chart}, or the kind of one {@link ChartSeries} in a mixed chart. */
public enum ChartType {
	/** Bars, side by side per category (or stacked). */
	BAR,
	/** A line through the values, with points, an area or a smooth curve as options. */
	LINE
}
