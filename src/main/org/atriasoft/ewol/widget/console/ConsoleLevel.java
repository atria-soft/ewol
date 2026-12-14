/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.console;

/**
 * The level of a line of the {@link Console}: it gives the colour of the line (the theme key {@link #colorKey()}).
 */
public enum ConsoleLevel {
	/** A detail for who looks for a problem. */
	DEBUG("debug-color"),
	/** A plain message. */
	INFO("info-color"),
	/** Something that may go wrong. */
	WARN("warn-color"),
	/** Something that went wrong. */
	ERROR("error-color"),
	/** The echo of a line the user typed (with the prompt in front of it). */
	INPUT("input-color");

	private final String colorKey;

	ConsoleLevel(final String colorKey) {
		this.colorKey = colorKey;
	}

	/** @return the key of the colour of this level in the style {@code Console} */
	public String colorKey() {
		return this.colorKey;
	}
}
