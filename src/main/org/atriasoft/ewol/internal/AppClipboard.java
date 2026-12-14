package org.atriasoft.ewol.internal;

import org.atriasoft.gale.context.ClipBoard;
import org.atriasoft.gale.context.ClipboardList;

/**
 * The clipboard of the widgets that copy a text ({@code TextField}, {@code TextArea}, {@code CodeBlock}), shared so
 * that a text copied in one pastes in another.
 * <p>It is gale's {@code ClipBoard} ({@code CLIPBOARD_STD}) and nothing else: under the SDL window the clipboard of the system (a
 * text copied in another program pastes here and the other way round; when the system holds no text, nothing pastes), elsewhere
 * (the headless window of a test) the last text copied in the process. There is no copy of ewol's own: it would paste a text the system no
 * longer holds.</p>
 */
public final class AppClipboard {
	private AppClipboard() {}

	/**
	 * Put a text on the clipboard (a copy, a cut).
	 * @param text the text, not empty
	 */
	public static void copy(final String text) {
		ClipBoard.set(ClipboardList.CLIPBOARD_STD, text);
	}

	/**
	 * The text of the clipboard.
	 * @return the text, empty for none
	 */
	public static String paste() {
		final String text = ClipBoard.get(ClipboardList.CLIPBOARD_STD);
		return text == null ? "" : text;
	}
}
