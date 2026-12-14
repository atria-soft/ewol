package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/** The shortcuts of a widget: read by their parts in any case, matched without a NullPointerException. */
class ShortcutTest {

	/** A widget with shortcuts of its own, which tells the keys of the shortcut that ran. */
	private static final class ShortcutWidget extends Widget {
		final List<String> messages = new ArrayList<>();

		ShortcutWidget(final String... shortcuts) {
			for (final String shortcut : shortcuts) {
				shortcut(shortcut, () -> this.messages.add(shortcut));
			}
		}
	}

	private ShortcutWidget widget;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.widget = new ShortcutWidget("ctrl+s", "Ctrl+Shift+Z", "alt+F4", "F5", "ctrl+alt+delete", "PAGEUP");
	}

	private static KeySpecial held(final boolean ctrl, final boolean shift, final boolean alt) {
		final KeySpecial special = new KeySpecial();
		special.setCtrlLeft(ctrl);
		special.setShiftLeft(shift);
		special.setAltLeft(alt);
		return special;
	}

	private boolean press(final KeySpecial special, final KeyKeyboard type, final Character value) {
		final boolean down = WidgetInternals.onEventShortCut(this.widget, special, value, type, true);
		WidgetInternals.onEventShortCut(this.widget, special, value, type, false);
		return down;
	}

	@Test
	void aShortcutIsRemovedByItsKeys() {
		assertFalse(this.widget.removeShortcut("ctrl+q"));
		assertTrue(this.widget.removeShortcut("CTRL+S"));
		assertFalse(press(held(true, false, false), KeyKeyboard.CHARACTER, 's'));
		assertTrue(press(held(true, true, false), KeyKeyboard.CHARACTER, 'Z'));
		assertEquals(List.of("Ctrl+Shift+Z"), this.widget.messages);
	}

	@Test
	void aShortcutAddedTwiceIsRemovedWhole() {
		this.widget.shortcut("F6", () -> this.widget.messages.add("a"));
		this.widget.shortcut("F6", () -> this.widget.messages.add("b"));
		assertTrue(this.widget.removeShortcut("F6"));
		assertFalse(this.widget.removeShortcut("F6"));
		assertFalse(press(new KeySpecial(), KeyKeyboard.F6, null));
	}

	@Test
	void aLetterWithItsModifiersIsMatched() {
		assertTrue(press(held(true, false, false), KeyKeyboard.CHARACTER, 's'));
		// Shift gives the capital letter
		assertTrue(press(held(true, true, false), KeyKeyboard.CHARACTER, 'Z'));
		assertEquals(List.of("ctrl+s", "Ctrl+Shift+Z"), this.widget.messages);
	}

	@Test
	void theLetterWithoutItsModifiersIsNoShortcut() {
		assertFalse(press(held(false, false, false), KeyKeyboard.CHARACTER, 's'));
		assertFalse(press(held(true, true, false), KeyKeyboard.CHARACTER, 'S'));
		assertEquals(List.of(), this.widget.messages);
	}

	@Test
	void aFunctionKeyIsMatchedWithoutANullPointerException() {
		// a key that types no character comes with 0, or with null from an application
		assertTrue(press(held(false, false, false), KeyKeyboard.F5, (char) 0));
		assertTrue(press(held(false, false, true), KeyKeyboard.F4, null));
		assertFalse(press(held(false, false, false), KeyKeyboard.F4, (char) 0));
		assertFalse(press(held(false, false, false), KeyKeyboard.UP, (char) 0));
		assertTrue(press(held(false, false, false), KeyKeyboard.PAGE_UP, (char) 0));
		assertEquals(List.of("F5", "alt+F4", "PAGEUP"), this.widget.messages);
	}

	@Test
	void deleteIsTheCharacterItTypes() {
		assertTrue(press(held(true, false, true), KeyKeyboard.CHARACTER, (char) 0x7F));
		assertEquals(List.of("ctrl+alt+delete"), this.widget.messages);
	}

	@Test
	void controlWithAltMayComeAsAControlCharacter() {
		// gale keeps the control character AWT typed when Alt is held with Control
		final ShortcutWidget chord = new ShortcutWidget("ctrl+alt+s", "ctrl+h");
		assertTrue(WidgetInternals.onEventShortCut(chord, held(true, false, true), (char) 0x13, KeyKeyboard.CHARACTER, true));
		// its release, the same control character, ends it
		assertTrue(WidgetInternals.onEventShortCut(chord, held(true, false, true), (char) 0x13, KeyKeyboard.CHARACTER, false));
		// Backspace (0x08) held with Control is not Ctrl+H
		assertFalse(WidgetInternals.onEventShortCut(chord, held(true, false, false), (char) 0x08, KeyKeyboard.CHARACTER, true));
		assertEquals(List.of("ctrl+alt+s"), chord.messages);
	}

	@Test
	void theFirstReleaseOfALetterIsNotTakenAsTheEndOfAShortcut() {
		// a 'c' typed alone: its release goes on (it was taken while the shortcut was born active)
		final ShortcutWidget entry = new ShortcutWidget("ctrl+c");
		assertFalse(WidgetInternals.onEventShortCut(entry, held(false, false, false), 'c', KeyKeyboard.CHARACTER, false));
	}

	@Test
	void aTextThatIsNoShortcutIsRefused() {
		assertNull(EventShortCut.parse(null, ""));
		assertNull(EventShortCut.parse(null, "ctrl+"));
		assertNull(EventShortCut.parse(null, "ctrl+shift"));
		assertNull(EventShortCut.parse(null, "ctrl+nothing"));
		assertNull(EventShortCut.parse(null, "s+t"));
		assertEquals('+', EventShortCut.parse(null, "ctrl++").unicodeValue());
	}
}
