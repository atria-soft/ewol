package org.atriasoft.ewol.event;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;

/**
 * A key, a key with modifiers (a chord), a modifier alone or a mouse button: the value of a key binding
 * ({@code KeyField}). It is written as a shortcut of {@link EventShortCut} ({@code Window.shortcut},
 * {@code HeadlessUi.press}) is, its parts joined by {@code +}, and {@link #toString()} gives the canonical form,
 * which {@link #parse(String)} reads back to an equal chord: {@code "ctrl+s"}, {@code "F5"}, {@code "w"},
 * {@code "shift+space"}, {@code "plus"}.
 *
 * <p>The canonical form: the modifiers in the order {@code ctrl}, {@code shift}, {@code alt}, {@code meta}, then the
 * key in lower case ({@code F1} to {@code F12} keep their capital), with the names of {@link EventShortCut}
 * ({@code space}, {@code enter}, {@code escape}, {@code left}, {@code pageup}, {@code home}...) and {@code plus} for
 * the plus key. A modifier alone is its name ({@code "shift"}, {@code "ctrl"}: a game binds them); a mouse button is
 * {@code mouse-left}, {@code mouse-middle} or {@code mouse-right}, with modifiers or not ({@code "ctrl+mouse-left"}).
 * A keyboard chord is a shortcut too: {@code window.shortcut(chord.toString(), action)} runs on it.</p>
 */
public final class KeyChord {
	/** The name of a mouse button: {@code mouse-left}, {@code mouse-middle}, {@code mouse-right}. */
	private static final String[] MOUSE_NAMES = { "mouse-left", "mouse-middle", "mouse-right" };
	private static final char DELETE = 0x7F;
	private static final char BACKSPACE = 0x08;
	private static final char ESCAPE = 0x1B;

	private final boolean ctrl;
	private final boolean shift;
	private final boolean alt;
	private final boolean meta;
	/** The key, canonical: {@code "s"}, {@code "F5"}, {@code "space"}, {@code "shift"}, {@code "mouse-left"}. */
	private final String key;
	/** The shortcut of a keyboard chord, null for a modifier alone or a mouse button. */
	private final EventShortCut shortcut;

	private KeyChord(final boolean ctrl, final boolean shift, final boolean alt, final boolean meta, final String key) {
		this.ctrl = ctrl;
		this.shift = shift;
		this.alt = alt;
		this.meta = meta;
		this.key = key;
		this.shortcut = isModifierOnly() || isMouse() ? null : EventShortCut.parse(null, toString());
	}

	/**
	 * Read a chord written as its parts joined by {@code +}, in any case ({@code "Ctrl+S"} is {@code "ctrl+s"}).
	 * @param text the chord ({@code "ctrl+s"}, {@code "F5"}, {@code "w"}, {@code "shift"}, {@code "mouse-right"};
	 *        {@code "ctrl++"} or {@code "+"} for the plus key)
	 * @return the chord, null when the text is none (no key, two keys, an unknown name, an empty part as in
	 *         {@code "ctrl+"}, null or blank)
	 */
	public static KeyChord parse(final String text) {
		if (text == null || text.isBlank()) {
			return null;
		}
		boolean ctrl = false;
		boolean shift = false;
		boolean alt = false;
		boolean meta = false;
		String key = null;
		String lastModifier = null;
		int modifiers = 0;
		// "ctrl++" is Control and the plus key, as EventShortCut reads it; "+" alone is the plus key
		final String trimmed = text.trim();
		final boolean plusKey = trimmed.equals("+") || trimmed.endsWith("++");
		final String body = plusKey ? trimmed.substring(0, Math.max(0, trimmed.length() - 2)) : trimmed;
		final List<String> parts = new ArrayList<>();
		if (!body.isEmpty()) {
			parts.addAll(List.of(body.split("\\+", -1)));
		}
		if (plusKey) {
			parts.add("+");
		}
		for (final String written : parts) {
			final String part = written.trim();
			if (part.isEmpty()) {
				// "ctrl+", "ctrl++s", "+s": a part is missing
				return null;
			}
			final String name = part.toLowerCase(Locale.ROOT);
			final String modifier = modifierName(name);
			if (modifier != null) {
				switch (modifier) {
					case "ctrl" -> ctrl = true;
					case "shift" -> shift = true;
					case "alt" -> alt = true;
					default -> meta = true;
				}
				lastModifier = modifier;
				modifiers++;
				continue;
			}
			if (key != null) {
				// two keys: no chord
				return null;
			}
			key = keyName(name);
			if (key == null) {
				return null;
			}
		}
		if (key == null) {
			// a modifier alone
			return modifiers == 1 ? new KeyChord(false, false, false, false, lastModifier) : null;
		}
		return new KeyChord(ctrl, shift, alt, meta, key);
	}

	/**
	 * Read a chord like {@link #parse(String)}, and refuse a text that is none.
	 * @param text the chord (not null)
	 * @return the chord, never null
	 * @throws IllegalArgumentException when the text names no chord, with the names there are
	 */
	public static KeyChord parseOrThrow(final String text) {
		final KeyChord chord = parse(text);
		if (chord == null) {
			throw new IllegalArgumentException("KeyChord: " + (text == null ? "null" : "\"" + text + "\"")
					+ " is not a key; join its parts with +: ctrl+s, F5, w, shift, mouse-left. The keys are "
					+ EventShortCut.KEY_NAMES + ", plus; a modifier alone; mouse-left, mouse-middle, mouse-right");
		}
		return chord;
	}

	/**
	 * The chord of a key pressed with modifiers, as the keyboard gives it.
	 * <p>A limit: with Control and Alt held, gale hands the control character AWT typed, and Ctrl+Alt+H, I, J and M
	 * type the ones of Backspace, Tab and Enter (0x08, 0x09, 0x0A, 0x0D), with no key code to tell them apart. They are
	 * read as those keys ({@code "ctrl+alt+backspace"}, {@code "ctrl+alt+tab"}, {@code "ctrl+alt+enter"}); the other
	 * letters with Ctrl+Alt are read as letters. Control alone has no such limit (gale gives the letter).</p>
	 * @param special the modifiers held (null: none)
	 * @param type the key ({@code CHARACTER} for a key that types one)
	 * @param character the character typed, for {@code CHARACTER}
	 * @param withModifiers false to drop the modifiers (a field that binds single keys only)
	 * @return the chord, null for a key that has no name ({@code VOLUME_UP}, a control character...)
	 */
	public static KeyChord of(final KeySpecial special, final KeyKeyboard type, final Character character,
			final boolean withModifiers) {
		final String modifier = modifierOf(type);
		if (modifier != null) {
			return new KeyChord(false, false, false, false, modifier);
		}
		final String name;
		if (type == KeyKeyboard.CHARACTER) {
			if (character == null) {
				return null;
			}
			char typed = character;
			// Control with Alt: gale keeps the control character AWT typed (Ctrl+Alt+S is 0x13)
			if (typed >= 1 && typed <= 26 && typed != BACKSPACE && typed != '\t' && typed != '\n' && typed != '\r'
					&& special != null && special.getCtrl()) {
				typed = (char) ('a' + typed - 1);
			}
			name = charName(typed);
		} else {
			name = moveName(type);
		}
		if (name == null) {
			return null;
		}
		final boolean keep = withModifiers && special != null;
		return new KeyChord(keep && special.getCtrl(), keep && special.getShift(), keep && special.getAlt(),
				keep && special.getMeta(), name);
	}

	/**
	 * The chord of a mouse button pressed with modifiers.
	 * @param special the modifiers held (null: none)
	 * @param button the button: 1 left, 2 middle, 3 right (the {@code inputId} of an {@link EventInput})
	 * @param withModifiers false to drop the modifiers
	 * @return the chord, null for another button (the wheel)
	 */
	public static KeyChord mouse(final KeySpecial special, final int button, final boolean withModifiers) {
		if (button < 1 || button > MOUSE_NAMES.length) {
			return null;
		}
		final boolean keep = withModifiers && special != null;
		return new KeyChord(keep && special.getCtrl(), keep && special.getShift(), keep && special.getAlt(),
				keep && special.getMeta(), MOUSE_NAMES[button - 1]);
	}

	/** @return whether Control is part of the chord */
	public boolean isCtrl() {
		return this.ctrl;
	}

	/** @return whether Shift is part of the chord */
	public boolean isShift() {
		return this.shift;
	}

	/** @return whether Alt is part of the chord */
	public boolean isAlt() {
		return this.alt;
	}

	/** @return whether Meta is part of the chord */
	public boolean isMeta() {
		return this.meta;
	}

	/**
	 * @return the key without its modifiers, canonical: {@code "s"}, {@code "F5"}, {@code "space"}, {@code "shift"}
	 *         (a modifier alone), {@code "mouse-left"}
	 */
	public String getKey() {
		return this.key;
	}

	/** @return whether the chord is a modifier alone ({@code "shift"}) */
	public boolean isModifierOnly() {
		return modifierName(this.key) != null;
	}

	/** @return whether the chord is a mouse button */
	public boolean isMouse() {
		return this.key.startsWith("mouse-");
	}

	/** @return the mouse button (1 left, 2 middle, 3 right), 0 for a key */
	public int getMouseButton() {
		for (int iii = 0; iii < MOUSE_NAMES.length; iii++) {
			if (MOUSE_NAMES[iii].equals(this.key)) {
				return iii + 1;
			}
		}
		return 0;
	}

	/**
	 * Whether a key of the keyboard is this chord: the same key with the same modifiers; a modifier alone is either
	 * of its keys (left or right), whatever else is held.
	 * @param special the modifiers held
	 * @param character the character typed (null for a key that types none)
	 * @param type the key
	 * @return true when it is this chord
	 */
	public boolean matches(final KeySpecial special, final Character character, final KeyKeyboard type) {
		if (isModifierOnly()) {
			return this.key.equals(modifierOf(type));
		}
		return this.shortcut != null && this.shortcut.matches(special, character, type);
	}

	/**
	 * Whether the press of a key is this chord for a game: the same key, the modifiers the chord names held, and any
	 * other modifier held too (Shift held to run does not stop {@code "w"} from walking). {@link #matches} is the
	 * strict test of a shortcut, where Ctrl+S is not S.
	 * @param special the modifiers held (null: none)
	 * @param character the character typed (null for a key that types none)
	 * @param type the key
	 * @return true when it is the key of this chord
	 */
	public boolean matchesKey(final KeySpecial special, final Character character, final KeyKeyboard type) {
		if (isMouse() || !holdsNamedModifiers(special)) {
			return false;
		}
		final KeyChord alone = of(special, type, character, false);
		return alone != null && this.key.equals(alone.getKey());
	}

	/**
	 * Whether the release of a key lets this chord go, whatever the modifiers held now (Control let go before
	 * {@code S}, Shift pressed while {@code W} walks): a game stops the action it started on {@link #matchesKey}.
	 * @param character the character of the key released (gale gives the one its press typed)
	 * @param type the key
	 * @return true when it is the key of this chord
	 */
	public boolean matchesRelease(final Character character, final KeyKeyboard type) {
		if (isMouse()) {
			return false;
		}
		// a control character can only come from Control (Ctrl+Alt+S typed 0x13): read it as its letter, Control let
		// go or not (the modifiers themselves are dropped)
		final KeySpecial control = new KeySpecial();
		control.setCtrlLeft(true);
		final KeyChord alone = of(control, type, character, false);
		return alone != null && this.key.equals(alone.getKey());
	}

	/**
	 * Whether a mouse button pressed with modifiers is this chord: the same button with the same modifiers, as
	 * {@link #matches} for a key.
	 * @param special the modifiers held (null: none)
	 * @param button the button (1 left, 2 middle, 3 right)
	 * @return true when it is this chord
	 */
	public boolean matchesMouse(final KeySpecial special, final int button) {
		final boolean ctrlHeld = special != null && special.getCtrl();
		final boolean shiftHeld = special != null && special.getShift();
		final boolean altHeld = special != null && special.getAlt();
		final boolean metaHeld = special != null && special.getMeta();
		return isMouse() && button == getMouseButton() && ctrlHeld == this.ctrl && shiftHeld == this.shift
				&& altHeld == this.alt && metaHeld == this.meta;
	}

	/**
	 * Whether a mouse button is this chord for a game, as {@link #matchesKey} for a key: the modifiers the chord names
	 * held, any other held too. A release needs no modifier: compare {@link #getMouseButton()}.
	 * @param special the modifiers held (null: none)
	 * @param button the button (1 left, 2 middle, 3 right)
	 * @return true when it is the button of this chord
	 */
	public boolean matchesButton(final KeySpecial special, final int button) {
		return isMouse() && button == getMouseButton() && holdsNamedModifiers(special);
	}

	/** Whether the modifiers this chord names are all held (the others do not count). */
	private boolean holdsNamedModifiers(final KeySpecial special) {
		if (special == null) {
			return !this.ctrl && !this.shift && !this.alt && !this.meta;
		}
		return (!this.ctrl || special.getCtrl()) && (!this.shift || special.getShift()) && (!this.alt || special.getAlt())
				&& (!this.meta || special.getMeta());
	}

	/** @return the canonical form ({@code "ctrl+shift+s"}), read back by {@link #parse(String)} */
	@Override
	public String toString() {
		final StringBuilder out = new StringBuilder();
		if (this.ctrl) {
			out.append("ctrl+");
		}
		if (this.shift) {
			out.append("shift+");
		}
		if (this.alt) {
			out.append("alt+");
		}
		if (this.meta) {
			out.append("meta+");
		}
		return out.append(this.key).toString();
	}

	@Override
	public boolean equals(final Object other) {
		return other instanceof final KeyChord chord && chord.toString().equals(toString());
	}

	@Override
	public int hashCode() {
		return toString().hashCode();
	}

	/** The canonical name of a modifier written in a chord, null for another name. */
	private static String modifierName(final String name) {
		return switch (name) {
			case "ctrl", "control" -> "ctrl";
			case "shift" -> "shift";
			case "alt" -> "alt";
			case "meta" -> "meta";
			default -> null;
		};
	}

	/** The canonical name of the modifier a key of the keyboard is, null for another key. */
	private static String modifierOf(final KeyKeyboard type) {
		if (type == null) {
			return null;
		}
		return switch (type) {
			case CTRL_LEFT, CTRL_RIGHT -> "ctrl";
			case SHIFT_LEFT, SHIFT_RIGHT -> "shift";
			case ALT_LEFT, ALT_RIGHT -> "alt";
			case META_LEFT, META_RIGHT -> "meta";
			default -> null;
		};
	}

	/** The canonical name of a key written in a chord (lower case already), null for a name that is no key. */
	private static String keyName(final String name) {
		for (final String mouse : MOUSE_NAMES) {
			if (mouse.equals(name)) {
				return mouse;
			}
		}
		if (name.length() == 1) {
			return charName(name.charAt(0));
		}
		final EventShortCut parsed = EventShortCut.parse(null, name);
		if (parsed == null) {
			return null;
		}
		if (parsed.keyboardMoveValue() != KeyKeyboard.UNKNOWN) {
			return moveName(parsed.keyboardMoveValue());
		}
		return parsed.unicodeValue() == null ? null : charName(parsed.unicodeValue());
	}

	/**
	 * The canonical name of a key that types a character, null for a control character without a name and for a blank
	 * one other than the space (U+3000, a no-break space: written alone it would read back as nothing).
	 */
	private static String charName(final char typed) {
		return switch (typed) {
			case DELETE -> "delete";
			case BACKSPACE -> "backspace";
			case ESCAPE -> "escape";
			case '\n', '\r' -> "enter";
			case '\t' -> "tab";
			case ' ' -> "space";
			case '+' -> "plus";
			default -> Character.isISOControl(typed) || !Character.isDefined(typed) || Character.isWhitespace(typed)
					|| Character.isSpaceChar(typed) ? null : String.valueOf(Character.toLowerCase(typed));
		};
	}

	/** The canonical name of a key that types no character, null for one without a name. */
	private static String moveName(final KeyKeyboard type) {
		return switch (type) {
			case F1, F2, F3, F4, F5, F6, F7, F8, F9, F10, F11, F12 -> type.name();
			case LEFT -> "left";
			case RIGHT -> "right";
			case UP -> "up";
			case DOWN -> "down";
			case PAGE_UP -> "pageup";
			case PAGE_DOWN -> "pagedown";
			case START -> "home";
			case END -> "end";
			case INSERT -> "insert";
			case PRINT -> "print";
			case STOP_DEFIL -> "arretdefil";
			case WAIT -> "wait";
			case CAP_LOCK -> "caplock";
			case CONTEXT_MENU -> "contextmenu";
			case NUM_LOCK -> "numlock";
			default -> null;
		};
	}
}
