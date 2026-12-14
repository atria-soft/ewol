/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.console;

/**
 * A line of the {@link Console}: its level and its text (one line, no line break).
 * @param level the level, which gives the colour
 * @param text the text; for an {@link ConsoleLevel#INPUT} line, what the user typed, without the prompt
 */
public record ConsoleLine(ConsoleLevel level, String text) {
}
