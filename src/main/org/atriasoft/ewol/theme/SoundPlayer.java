/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.theme;

import org.atriasoft.etk.Uri;

/**
 * What plays the sounds of the interface: ewol plays nothing itself, it names the sound the theme gives to an event
 * and hands it to the player the application set ({@link ThemeManager#setSoundPlayer(SoundPlayer)}); without one the
 * interface is silent. The sounds are keys of a style, {@code "sound-click": "url(click.wav)"} (a path read as an
 * image path of the theme, see {@link Theme#fileUri(String)}), {@code none} for none:
 * <ul>
 *   <li>{@value #HOVER_KEY}: the pointer enters the widget (once per enter);</li>
 *   <li>{@value #CLICK_KEY}: the widget acts (the release of a click, Enter, Space);</li>
 *   <li>{@value #OPEN_KEY} and {@value #CLOSE_KEY}: an overlay (a dialog, a popup, a menu, a popover, a toast) opens
 *       or closes;</li>
 *   <li>{@value #ERROR_KEY}: a field becomes invalid.</li>
 * </ul>
 * The player is called on the UI thread: it starts the sound and returns at once (it must not wait for its end).
 */
@FunctionalInterface
public interface SoundPlayer {
	/** The key of the sound of the pointer entering a widget. */
	String HOVER_KEY = "sound-hover";
	/** The key of the sound of a widget acting (a button clicked). */
	String CLICK_KEY = "sound-click";
	/** The key of the sound of an overlay opening. */
	String OPEN_KEY = "sound-open";
	/** The key of the sound of an overlay closing. */
	String CLOSE_KEY = "sound-close";
	/** The key of the sound of a field becoming invalid. */
	String ERROR_KEY = "sound-error";

	/**
	 * Play a sound, without waiting for its end.
	 * @param sound the file the theme names
	 */
	void play(Uri sound);

	/**
	 * Whether a key is one of the sounds.
	 * @param key the key of the style
	 * @return true for the five sound keys
	 */
	static boolean isKey(final String key) {
		return HOVER_KEY.equals(key) || CLICK_KEY.equals(key) || OPEN_KEY.equals(key) || CLOSE_KEY.equals(key)
				|| ERROR_KEY.equals(key);
	}
}
