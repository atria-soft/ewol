/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

/**
 * The variants of a {@link Badge}, each a style of the theme (the roles of the palette: {@code primary},
 * {@code danger}, {@code success}, {@code warning}).
 */
public enum BadgeVariant {
	/** A quiet pill: the quiet fill of the theme ("Badge"). */
	NEUTRAL("Badge"),
	/** The accent color ("Badge.primary"). */
	PRIMARY("Badge.primary"),
	/** An alert, an error count ("Badge.danger"). */
	DANGER("Badge.danger"),
	/** A success, a done state ("Badge.success"). */
	SUCCESS("Badge.success"),
	/** A caution ("Badge.warning"). */
	WARNING("Badge.warning");

	private final String styleName;

	BadgeVariant(final String styleName) {
		this.styleName = styleName;
	}

	/** The theme style of the variant. */
	public String styleName() {
		return this.styleName;
	}
}
