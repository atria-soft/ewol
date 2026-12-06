package org.atriasoft.ewol.widget;

/**
 * What a click on a day of a {@link Calendar} chooses.
 */
public enum RangeMode {
	/** One day: a click chooses it ({@link Calendar#CHANGE}). */
	SINGLE,
	/**
	 * A range of days: the first click is the first day, the second one the last day ({@link Calendar#RANGE_CHANGE}); the
	 * days between are highlighted, and while the second click has not come, the days up to the one under the pointer
	 * (the preview). A click while a range is complete starts a new one. A range with a forbidden day inside is
	 * refused: the preview stops before the first forbidden day, and a second click beyond it does nothing (the first
	 * day stays chosen).
	 */
	RANGE
}
