/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

/**
 * The variants of a {@link Button}, each a style of the theme.
 */
public enum ButtonVariant {
	/** The plain button: a surface with a frame ("Button"). */
	DEFAULT("Button"),
	/** The main action of a view: filled with the primary color ("Button.primary"). */
	PRIMARY("Button.primary"),
	/** A quieter action: a tinted surface without a frame ("Button.secondary"). */
	SECONDARY("Button.secondary"),
	/** A text button: no fill and no frame until hovered ("Button.flat"). */
	FLAT("Button.flat"),
	/** A destructive action: filled with the danger color ("Button.danger"). */
	DANGER("Button.danger");

	private final String styleName;

	ButtonVariant(final String styleName) {
		this.styleName = styleName;
	}

	/** The theme style of the variant. */
	public String styleName() {
		return this.styleName;
	}
}
