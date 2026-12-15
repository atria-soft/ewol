/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

/**
 * The tones of the dot of a {@link Timeline} item, each a style of the theme (the roles of the palette, as the
 * {@link BadgeVariant} of a badge).
 */
public enum TimelineTone {
	/** A quiet dot ("Timeline.dot"). */
	NEUTRAL("Timeline.dot"),
	/** The accent color, the default ("Timeline.dot.primary"). */
	PRIMARY("Timeline.dot.primary"),
	/** A success, a done event ("Timeline.dot.success"). */
	SUCCESS("Timeline.dot.success"),
	/** A caution ("Timeline.dot.warning"). */
	WARNING("Timeline.dot.warning"),
	/** An alert, a failure ("Timeline.dot.danger"). */
	DANGER("Timeline.dot.danger");

	private final String styleName;

	TimelineTone(final String styleName) {
		this.styleName = styleName;
	}

	/** The theme style of the dot of the tone. */
	public String styleName() {
		return this.styleName;
	}
}
