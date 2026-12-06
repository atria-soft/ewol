/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.event.KeyChord;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.junit.jupiter.api.Test;

/** The value of a key binding: read, written back the same, built from the keyboard and the mouse. */
class KeyChordTest {
	private static KeySpecial ctrl() {
		final KeySpecial special = new KeySpecial();
		special.setCtrlLeft(true);
		return special;
	}

	@Test
	void theCanonicalFormReadsBackTheSame() {
		for (final String text : new String[] { "ctrl+s", "F5", "w", "shift", "ctrl", "plus", "ctrl+plus", "space",
				"ctrl+shift+alt+meta+z", "mouse-left", "ctrl+mouse-right", "pageup", "home", "escape", "enter" }) {
			final KeyChord chord = KeyChord.parse(text);
			assertNotNull(chord, text);
			assertEquals(text, chord.toString(), "the canonical form of " + text);
			assertEquals(chord, KeyChord.parse(chord.toString()));
		}
	}

	@Test
	void otherSpellingsGiveTheCanonicalForm() {
		assertEquals("ctrl+s", KeyChord.parse("Ctrl+S").toString());
		assertEquals("ctrl+shift+s", KeyChord.parse("shift+control+s").toString(), "the modifiers in their order");
		assertEquals("F5", KeyChord.parse("f5").toString());
		assertEquals("ctrl+plus", KeyChord.parse("ctrl++").toString());
		assertEquals("home", KeyChord.parse("start").toString());
		assertEquals("escape", KeyChord.parse("esc").toString());
		assertEquals("delete", KeyChord.parse("del").toString());
	}

	@Test
	void aTextThatIsNoKeyIsRefused() {
		assertNull(KeyChord.parse(null));
		assertNull(KeyChord.parse(" "));
		assertNull(KeyChord.parse("ctrl+ss"));
		assertNull(KeyChord.parse("a+b"));
		assertNull(KeyChord.parse("ctrl+shift"), "two modifiers without a key");
		assertNull(KeyChord.parse("F13"));
		assertThrows(IllegalArgumentException.class, () -> KeyChord.parseOrThrow("ctrl+ss"));
	}

	@Test
	void aKeyboardChordIsAShortcutToo() {
		for (final String text : new String[] { "ctrl+s", "F5", "w", "ctrl+plus", "shift+space" }) {
			assertNotNull(EventShortCut.parse(null, KeyChord.parse(text).toString()), text);
		}
		final KeyChord save = KeyChord.parse("ctrl+s");
		assertTrue(save.matches(ctrl(), 's', KeyKeyboard.CHARACTER));
		assertFalse(save.matches(new KeySpecial(), 's', KeyKeyboard.CHARACTER));
		assertTrue(KeyChord.parse("F5").matches(new KeySpecial(), null, KeyKeyboard.F5));
		assertTrue(KeyChord.parse("shift").matches(new KeySpecial(), null, KeyKeyboard.SHIFT_RIGHT), "either key");
	}

	@Test
	void theKeyboardGivesItsChord() {
		assertEquals("ctrl+s", KeyChord.of(ctrl(), KeyKeyboard.CHARACTER, 's', true).toString());
		assertEquals("s", KeyChord.of(ctrl(), KeyKeyboard.CHARACTER, 's', false).toString(), "single keys only");
		assertEquals("w", KeyChord.of(new KeySpecial(), KeyKeyboard.CHARACTER, 'W', true).toString());
		assertEquals("F5", KeyChord.of(null, KeyKeyboard.F5, null, true).toString());
		assertEquals("shift", KeyChord.of(null, KeyKeyboard.SHIFT_LEFT, null, true).toString());
		assertEquals("left", KeyChord.of(null, KeyKeyboard.LEFT, null, true).toString());
		assertEquals("space", KeyChord.of(null, KeyKeyboard.CHARACTER, ' ', true).toString());
		// Control with Alt: AWT types the control character (Ctrl+Alt+S is 0x13)
		final KeySpecial ctrlAlt = ctrl();
		ctrlAlt.setAltLeft(true);
		assertEquals("ctrl+alt+s", KeyChord.of(ctrlAlt, KeyKeyboard.CHARACTER, (char) 0x13, true).toString());
		assertNull(KeyChord.of(null, KeyKeyboard.UNKNOWN, null, true));
	}

	@Test
	void theMouseGivesItsButtons() {
		assertEquals("mouse-left", KeyChord.mouse(null, 1, true).toString());
		assertEquals("ctrl+mouse-right", KeyChord.mouse(ctrl(), 3, true).toString());
		assertEquals("mouse-middle", KeyChord.mouse(ctrl(), 2, false).toString());
		assertNull(KeyChord.mouse(null, 4, true), "the wheel is no button");
		final KeyChord right = KeyChord.parse("ctrl+mouse-right");
		assertTrue(right.isMouse());
		assertEquals(3, right.getMouseButton());
		assertTrue(right.matchesMouse(ctrl(), 3));
		assertFalse(right.matchesMouse(new KeySpecial(), 3));
		assertFalse(right.matchesMouse(null, 3));
		assertFalse(right.matches(ctrl(), null, KeyKeyboard.CHARACTER));
		assertTrue(KeyChord.parse("mouse-left").matchesMouse(null, 1), "null: no modifier held");
		assertTrue(KeyChord.parse("mouse-left").matchesButton(ctrl(), 1), "a game ignores the modifiers it does not name");
		assertFalse(right.matchesButton(null, 3));
	}

	@Test
	void aGameKeyIgnoresTheOtherModifiers() {
		final KeySpecial shift = new KeySpecial();
		shift.setShiftLeft(true);
		final KeyChord forward = KeyChord.parse("w");
		assertFalse(forward.matches(shift, 'W', KeyKeyboard.CHARACTER), "a shortcut: Shift+W is not W");
		assertTrue(forward.matchesKey(shift, 'W', KeyKeyboard.CHARACTER), "a game: W walks while Shift runs");
		assertTrue(forward.matchesKey(null, 'w', KeyKeyboard.CHARACTER));
		assertTrue(forward.matchesRelease('W', KeyKeyboard.CHARACTER), "its release, whatever is held now");
		assertFalse(forward.matchesKey(shift, 's', KeyKeyboard.CHARACTER));
		final KeyChord save = KeyChord.parse("ctrl+s");
		assertFalse(save.matchesKey(new KeySpecial(), 's', KeyKeyboard.CHARACTER), "a modifier it names must be held");
		final KeySpecial ctrlShift = ctrl();
		ctrlShift.setShiftLeft(true);
		assertTrue(save.matchesKey(ctrlShift, 'S', KeyKeyboard.CHARACTER));
		assertTrue(save.matchesRelease((char) 0x13, KeyKeyboard.CHARACTER), "the control character of Ctrl+Alt+S");
		assertTrue(KeyChord.parse("shift").matchesKey(shift, null, KeyKeyboard.SHIFT_RIGHT));
		assertTrue(KeyChord.parse("shift").matchesRelease(null, KeyKeyboard.SHIFT_LEFT));
		assertTrue(KeyChord.parse("F5").matchesKey(ctrl(), null, KeyKeyboard.F5));
		assertFalse(KeyChord.parse("mouse-left").matchesKey(null, null, KeyKeyboard.CHARACTER));
	}

	@Test
	void aLonePlusAtTheEndIsNoKey() {
		assertNull(KeyChord.parse("ctrl+"), "a part is missing");
		assertNull(KeyChord.parse("ctrl+shift+"));
		assertNull(KeyChord.parse("+s"));
		assertNull(KeyChord.parse("ctrl++s"));
		assertEquals("ctrl+plus", KeyChord.parse("ctrl++").toString(), "the plus key");
		assertEquals("plus", KeyChord.parse("+").toString());
		assertEquals("plus", KeyChord.parse("plus").toString());
		assertEquals("ctrl+shift+plus", KeyChord.parse("ctrl+shift++").toString());
	}

	@Test
	void aBlankCharacterIsNoKey() {
		assertNull(KeyChord.of(null, KeyKeyboard.CHARACTER, '　', true), "an ideographic space");
		assertNull(KeyChord.of(null, KeyKeyboard.CHARACTER, ' ', true), "a no-break space");
		assertNull(KeyChord.parse("ctrl+　"));
		assertEquals("space", KeyChord.of(null, KeyKeyboard.CHARACTER, ' ', true).toString());
	}
}
