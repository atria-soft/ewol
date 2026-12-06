package org.atriasoft.ewol.widget;

import org.atriasoft.gale.context.ClipBoard;
import org.atriasoft.gale.context.ClipboardList;
import org.atriasoft.gale.key.KeySpecial;

/**
 * What the text inputs of ewol ({@link TextField}, {@link TextArea}) share: the characters that are text, the words
 * (a double click, Ctrl+arrows, Ctrl+Backspace) and the clipboard.
 * <p>The clipboard: gale's {@code ClipBoard} is a stub (set and request do nothing, get gives null), so a copy is kept
 * here as well, for the inputs of the application: a text copied in one input pastes in another. When gale's clipboard
 * gives a text, that one wins (the clipboard of the system).</p>
 */
final class TextEditing {
	/** The last text copied or cut in an input of the application. */
	private static String copied = "";

	private TextEditing() {}

	/**
	 * Whether a character typed is text to insert: a printable character (neither a control character nor the
	 * U+FFFF AWT hands for a key that types nothing), typed without Control, or with Control and AltGr. gale hands the
	 * letter of a key held with Control alone (Ctrl+Z comes as a z): a shortcut, never text. AltGr types the third
	 * symbol of a key (@, #, [, €...); X11 hands it without Control, Windows with Control. A key held with Control and
	 * the left Alt is a shortcut too (Windows' Control+Alt for AltGr is not supported). Return, Backspace and Delete
	 * are no text: they edit whatever the keys held.
	 * @param typed the character typed
	 * @param special the keys held, null if unknown
	 * @return true when the character is inserted
	 */
	static boolean isText(final char typed, final KeySpecial special) {
		if (Character.isISOControl(typed) || !Character.isDefined(typed)) {
			return false;
		}
		return special == null || !special.getCtrl() || special.getAltGr();
	}

	/**
	 * Whether a key is held with Control (AltGr aside: it types a symbol).
	 * @param special the keys held, null if unknown
	 * @return true for Control without AltGr
	 */
	static boolean withControl(final KeySpecial special) {
		return special != null && special.getCtrl() && !special.getAltGr();
	}

	/**
	 * Whether a character belongs to a word: a letter or a digit of any language, or an underscore.
	 * @param value the character
	 * @return true for a character of a word
	 */
	static boolean isWordChar(final char value) {
		return Character.isLetterOrDigit(value) || value == '_';
	}

	/**
	 * The start of the word a position touches (a double click selects from there).
	 * @param text the text
	 * @param pos a position, 0 to the length
	 * @return the first character of the word, {@code pos} when it touches none
	 */
	static int wordStart(final CharSequence text, final int pos) {
		int start = pos;
		while (start > 0 && isWordChar(text.charAt(start - 1))) {
			start--;
		}
		return start;
	}

	/**
	 * The end of the word a position touches.
	 * @param text the text
	 * @param pos a position, 0 to the length
	 * @return the position after its last character, {@code pos} when it touches none
	 */
	static int wordEnd(final CharSequence text, final int pos) {
		int end = pos;
		while (end < text.length() && isWordChar(text.charAt(end))) {
			end++;
		}
		return end;
	}

	/**
	 * Where Ctrl+Left goes and where Ctrl+Backspace deletes to: the start of the word before, the spaces and the signs
	 * between passed over.
	 * @param text the text
	 * @param pos the position of the cursor
	 * @return the start of the previous word, 0 when there is none
	 */
	static int previousWord(final CharSequence text, final int pos) {
		int at = pos;
		while (at > 0 && !isWordChar(text.charAt(at - 1))) {
			at--;
		}
		return wordStart(text, at);
	}

	/**
	 * Where Ctrl+Right goes and where Ctrl+Delete deletes to: the end of the next word, the spaces and the signs before
	 * it passed over.
	 * @param text the text
	 * @param pos the position of the cursor
	 * @return the end of the next word, the length when there is none
	 */
	static int nextWord(final CharSequence text, final int pos) {
		int at = pos;
		while (at < text.length() && !isWordChar(text.charAt(at))) {
			at++;
		}
		return wordEnd(text, at);
	}

	/**
	 * The position one character before, a pair of surrogates (an emoji) taken whole.
	 * @param text the text
	 * @param pos a position, 0 to the length
	 * @return the position before, 0 at the start
	 */
	static int previousChar(final CharSequence text, final int pos) {
		if (pos <= 0) {
			return 0;
		}
		if (pos >= 2 && Character.isLowSurrogate(text.charAt(pos - 1)) && Character.isHighSurrogate(text.charAt(pos - 2))) {
			return pos - 2;
		}
		return pos - 1;
	}

	/**
	 * The position one character after, a pair of surrogates taken whole.
	 * @param text the text
	 * @param pos a position, 0 to the length
	 * @return the position after, the length at the end
	 */
	static int nextChar(final CharSequence text, final int pos) {
		if (pos >= text.length()) {
			return text.length();
		}
		if (pos + 1 < text.length() && Character.isHighSurrogate(text.charAt(pos))
				&& Character.isLowSurrogate(text.charAt(pos + 1))) {
			return pos + 2;
		}
		return pos + 1;
	}

	/**
	 * The line ends of a text made {@code \n} ({@code \r\n} and a lone {@code \r} too): the only line end of the
	 * inputs.
	 * @param text the text, null for none
	 * @return the text with {@code \n} line ends, empty for null
	 */
	static String unixLines(final String text) {
		if (text == null) {
			return "";
		}
		if (text.indexOf('\r') < 0) {
			return text;
		}
		return text.replace("\r\n", "\n").replace('\r', '\n');
	}

	/**
	 * Put a text on the clipboard (a copy, a cut).
	 * @param text the text, not empty
	 */
	static void copy(final String text) {
		copied = text;
		ClipBoard.set(ClipboardList.CLIPBOARD_STD, text);
	}

	/**
	 * The text of the clipboard: the system's when gale gives one, else the last one copied in the application.
	 * @return the text, empty for none
	 */
	static String paste() {
		final String system = ClipBoard.get(ClipboardList.CLIPBOARD_STD);
		if (system != null && !system.isEmpty()) {
			return system;
		}
		return copied;
	}
}
