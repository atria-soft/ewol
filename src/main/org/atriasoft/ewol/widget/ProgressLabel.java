package org.atriasoft.ewol.widget;

/** Where a {@link ProgressBar} shows its value as a text. */
public enum ProgressLabel {
	/** No text: the bar alone (the default). */
	NONE,
	/** In the bar, in the filled part (the bar should be large: {@link ProgressSize#LARGE}). */
	INSIDE,
	/** After the bar, which gives it room. */
	BESIDE
}
