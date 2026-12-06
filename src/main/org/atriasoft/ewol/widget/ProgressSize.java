package org.atriasoft.ewol.widget;

import org.atriasoft.ewol.theme.Theme;

/**
 * The sizes of a {@link ProgressBar} and of a {@link ProgressCircle}, each a style of the theme (the thickness, the
 * diameter and the {@code font-size} of the value change): {@code ProgressBar.small}, {@code ProgressCircle.large}...
 */
public enum ProgressSize {
	/** A thin bar or a small ring, for a dense list or a table cell. */
	SMALL("small"),
	/** The usual bar or ring: the base style of the widget. */
	MEDIUM(""),
	/** A thick bar, whose value fits inside it, or a large ring with its value in the middle. */
	LARGE("large");

	private final String suffix;

	ProgressSize(final String suffix) {
		this.suffix = suffix;
	}

	/**
	 * The style of the size for a widget.
	 * @param base the style of the widget ("ProgressBar", "ProgressCircle")
	 * @return the base for the medium size, else the base and the size ("ProgressBar.small")
	 */
	public String styleName(final String base) {
		return this.suffix.isEmpty() ? base : base + "." + this.suffix;
	}

	/**
	 * The style a widget takes for this size, when the application also chose a style of its own: the size is kept apart
	 * from the style, so that {@code style("Upload").size(LARGE)} and {@code size(LARGE).style("Upload")} give the same
	 * widget.
	 * @param chosen the style the application chose ({@code style(...)}), null for none
	 * @param widgetStyle the style of the widget's class ("ProgressBar", "ProgressCircle")
	 * @param theme the current theme
	 * @return the medium size: the chosen style, else the widget's; another size: the chosen style and the size
	 *         ("Upload.large") if the theme defines it, else the widget's style and the size ("ProgressBar.large") if it
	 *         does, else the chosen style
	 */
	String resolve(final String chosen, final String widgetStyle, final Theme theme) {
		final String base = chosen == null ? widgetStyle : chosen;
		if (this.suffix.isEmpty()) {
			return base;
		}
		final String own = styleName(base);
		if (theme.hasStyle(own)) {
			return own;
		}
		final String widget = styleName(widgetStyle);
		return theme.hasStyle(widget) ? widget : base;
	}
}
