package org.atriasoft.ewol.internal;

import org.atriasoft.gale.context.ClipBoard;
import org.atriasoft.gale.context.ClipboardList;

/**
 * The clipboard of the widgets that copy a text ({@code TextField}, {@code TextArea}, {@code CodeBlock}), shared so
 * that a text copied in one pastes in another.
 * <p>gale's {@code ClipBoard} is a stub (set and request do nothing, get gives null), so a copy is kept here as well:
 * a text copied in one widget of the application pastes in another. When gale's clipboard gives a text, that one wins
 * (the clipboard of the system).</p>
 */
public final class AppClipboard {
	/** The last text copied or cut in a widget of the application. */
	private static String copied = "";

	private AppClipboard() {}

	/**
	 * Put a text on the clipboard (a copy, a cut).
	 * @param text the text, not empty
	 */
	public static void copy(final String text) {
		copied = text;
		ClipBoard.set(ClipboardList.CLIPBOARD_STD, text);
	}

	/**
	 * The text of the clipboard: the system's when gale gives one, else the last one copied in the application.
	 * @return the text, empty for none
	 */
	public static String paste() {
		final String system = ClipBoard.get(ClipboardList.CLIPBOARD_STD);
		if (system != null && !system.isEmpty()) {
			return system;
		}
		return copied;
	}
}
