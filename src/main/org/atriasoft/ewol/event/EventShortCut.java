package org.atriasoft.ewol.event;

import java.util.Locale;

import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;

public class EventShortCut {
	/** The keys that come as a character of their own (gale hands them as {@code KeyKeyboard.CHARACTER}). */
	private static final char DELETE = 0x7F;
	private static final char BACKSPACE = 0x08;
	private static final char ESCAPE = 0x1B;

	private final String message; //!< data link with the event
	private final KeySpecial specialKey; //!< special board key
	private final Character unicodeValue; //!< 0 if not used
	private final KeyKeyboard keyboardMoveValue; //!< ewol::EVENT_KB_MOVE_TYPE_NONE if not used
	public boolean isActive; //!< If true, we need to filter the up key of ascii element (not control)

	public EventShortCut(final String message, final KeySpecial specialKey, final Character unicodeValue,
			final KeyKeyboard keyboardMoveValue, final boolean isActive) {
		this.message = message;
		this.specialKey = specialKey;
		this.unicodeValue = unicodeValue;
		this.keyboardMoveValue = keyboardMoveValue;
		this.isActive = isActive;
	}

	/**
	 * Read a shortcut written as its parts joined by {@code +}, in any case: the modifiers {@code ctrl}
	 * ({@code control}), {@code shift}, {@code alt}, {@code meta}, then one key: a character ({@code s}), a function
	 * key ({@code F1} to {@code F12}), {@code left}, {@code right}, {@code up}, {@code down}, {@code pageup},
	 * {@code pagedown}, {@code start} ({@code home}), {@code end}, {@code insert}, {@code print}, {@code contextmenu},
	 * {@code numlock}, {@code caplock}, {@code wait}, {@code arretdefil}, or a key that types a character of its own:
	 * {@code delete} ({@code del}), {@code backspace}, {@code escape} ({@code esc}), {@code enter} ({@code return}),
	 * {@code tab}, {@code space}, {@code plus} (the plus key, also written {@code ctrl++}). Examples: {@code ctrl+s}, {@code Ctrl+Shift+Z}, {@code alt+F4}, {@code ctrl+alt+delete}.
	 * @param message The message of the shortcut ({@code null}: the text itself).
	 * @param text The shortcut.
	 * @return The shortcut, null if the text is no shortcut (no key, or a part that is none).
	 */
	public static EventShortCut parse(final String message, final String text) {
		if (text == null || text.isBlank()) {
			return null;
		}
		final KeySpecial specialKey = new KeySpecial();
		Character unicodeValue = null;
		KeyKeyboard keyboardMoveValue = KeyKeyboard.UNKNOWN;
		boolean haveKey = false;
		// "ctrl++" is Control and the plus key: the text ends with two + (and "ctrl+" names no key)
		final String[] parts = text.trim().split("\\+", -1);
		for (int iii = 0; iii < parts.length; iii++) {
			String part = parts[iii].trim();
			if (part.isEmpty() && iii == parts.length - 1 && iii >= 2 && parts[iii - 1].isBlank()) {
				part = "+";
			}
			if (part.isEmpty()) {
				continue;
			}
			final String name = part.toLowerCase(Locale.ROOT);
			switch (name) {
				case "ctrl", "control" -> specialKey.setCtrlLeft(true);
				case "shift" -> specialKey.setShiftLeft(true);
				case "alt" -> specialKey.setAltLeft(true);
				case "meta" -> specialKey.setMetaLeft(true);
				default -> {
					if (haveKey) {
						// two keys: no shortcut
						return null;
					}
					haveKey = true;
					final KeyKeyboard move = moveKey(name);
					if (move != null) {
						keyboardMoveValue = move;
					} else {
						final Character typed = typedKey(name);
						if (typed == null) {
							return null;
						}
						unicodeValue = typed;
					}
				}
			}
		}
		if (!haveKey) {
			return null;
		}
		return new EventShortCut(message == null ? text : message, specialKey, unicodeValue, keyboardMoveValue, false);
	}

	/**
	 * The names of the keys a shortcut is written with: what {@link #parse(String, String)} reads, for the message of
	 * a text that is no shortcut.
	 */
	public static final String KEY_NAMES = "modifiers: ctrl, shift, alt, meta; then one key: a character (s, 1), "
			+ "F1 to F12, left, right, up, down, pageup, pagedown, home (start), end, insert, print, contextmenu, "
			+ "numlock, caplock, wait, arretdefil, delete (del), backspace, escape (esc), enter (return), tab, space, plus";

	/**
	 * Read a shortcut like {@link #parse(String, String)}, and refuse a text that is none, with the keys there are.
	 * @param what who asks, for the message ({@code "MenuItem.shortcut(\"ctrl+ss\")"})
	 * @param text the shortcut (not null)
	 * @return the shortcut, never null
	 * @throws IllegalArgumentException when the text names no shortcut
	 */
	public static EventShortCut parseOrThrow(final String what, final String text) {
		final EventShortCut parsed = text == null ? null : parse(text, text);
		if (parsed == null) {
			throw new IllegalArgumentException(what + ": " + (text == null ? "null" : "\"" + text + "\"")
					+ " is not a shortcut; join its keys with +: ctrl+s, ctrl+shift+z, alt+F4, F2. The keys are "
					+ KEY_NAMES);
		}
		return parsed;
	}

	/** The key of the keyboard that types no character, null for another name. */
	private static KeyKeyboard moveKey(final String name) {
		if (name.length() >= 2 && name.charAt(0) == 'f' && name.substring(1).chars().allMatch(Character::isDigit)) {
			final int number = Integer.parseInt(name.substring(1));
			return number >= 1 && number <= 12 ? KeyKeyboard.valueOf("F" + number) : null;
		}
		return switch (name) {
			case "left" -> KeyKeyboard.LEFT;
			case "right" -> KeyKeyboard.RIGHT;
			case "up" -> KeyKeyboard.UP;
			case "down" -> KeyKeyboard.DOWN;
			case "pageup", "page_up" -> KeyKeyboard.PAGE_UP;
			case "pagedown", "page_down" -> KeyKeyboard.PAGE_DOWN;
			case "start", "home" -> KeyKeyboard.START;
			case "end" -> KeyKeyboard.END;
			case "insert" -> KeyKeyboard.INSERT;
			case "print" -> KeyKeyboard.PRINT;
			case "arretdefil" -> KeyKeyboard.STOP_DEFIL;
			case "wait" -> KeyKeyboard.WAIT;
			case "caplock" -> KeyKeyboard.CAP_LOCK;
			case "contextmenu" -> KeyKeyboard.CONTEXT_MENU;
			case "numlock" -> KeyKeyboard.NUM_LOCK;
			default -> null;
		};
	}

	/** The character a key types, lower case; null for a name that is no key. */
	private static Character typedKey(final String name) {
		if (name.length() == 1) {
			return name.charAt(0);
		}
		return switch (name) {
			case "delete", "del" -> DELETE;
			case "backspace" -> BACKSPACE;
			case "escape", "esc" -> ESCAPE;
			case "enter", "return" -> '\n';
			case "tab" -> '\t';
			case "space" -> ' ';
			case "plus" -> '+';
			default -> null;
		};
	}

	/**
	 * Whether a key is the one of this shortcut, whatever the modifiers held.
	 * @param unicodeValue The character typed (0 or null for a key that types none).
	 * @param kbMove The key.
	 * @return true if it is the key of the shortcut
	 */
	public boolean isKey(final Character unicodeValue, final KeyKeyboard kbMove) {
		if (this.keyboardMoveValue != KeyKeyboard.UNKNOWN) {
			return this.keyboardMoveValue == kbMove;
		}
		if (this.unicodeValue == null || unicodeValue == null || kbMove != KeyKeyboard.CHARACTER) {
			return false;
		}
		final char typed = Character.toLowerCase(unicodeValue.charValue());
		// Enter comes as '\n' or '\r'
		if (this.unicodeValue.charValue() == '\n') {
			return typed == '\n' || typed == '\r';
		}
		final char key = Character.toLowerCase(this.unicodeValue.charValue());
		if (key == typed) {
			return true;
		}
		// Control with Alt: gale keeps the control character AWT typed (Ctrl+Alt+S is 0x13), for a letter of a
		// shortcut that holds both (Backspace, 0x08, is never Ctrl+H)
		return key >= 'a' && key <= 'z' && this.specialKey.getCtrl() && this.specialKey.getAlt()
				&& typed == key - 'a' + 1;
	}

	/**
	 * Whether a key pressed with the modifiers held is this shortcut.
	 * @param special The modifiers held.
	 * @param unicodeValue The character typed (0 or null for a key that types none).
	 * @param kbMove The key.
	 * @return true if it is the shortcut
	 */
	public boolean matches(final KeySpecial special, final Character unicodeValue, final KeyKeyboard kbMove) {
		return special != null && this.specialKey.getShift() == special.getShift()
				&& this.specialKey.getCtrl() == special.getCtrl() && this.specialKey.getAlt() == special.getAlt()
				&& this.specialKey.getMeta() == special.getMeta() && isKey(unicodeValue, kbMove);
	}

	public String message() {
		return this.message;
	}

	public KeySpecial specialKey() {
		return this.specialKey;
	}

	public Character unicodeValue() {
		return this.unicodeValue;
	}

	public KeyKeyboard keyboardMoveValue() {
		return this.keyboardMoveValue;
	}
}
