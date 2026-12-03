package test.atriasoft.ewol.widget.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.MenuBar;
import org.atriasoft.ewol.widget.menu.MenuItem;
import org.atriasoft.ewol.widget.menu.MenuPopup;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The shortcut shown by a menu item runs it, through the whole key dispatch of the context: when the widget that has
 * the focus did not use the key, never for an item that may not run, nor while a pop-up is open.
 */
class MenuShortcutTest {
	private final List<String> ran = new ArrayList<>();
	private boolean saveEnabled = true;
	private Window windows;
	private MenuBar bar;
	private TextField entry;
	/** The pop-up the Open item shows. */
	private KeyRecorder dialog;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	/** The menus built from their factories. */
	private int builds = 0;

	/** A focused widget that tells the keys it gets. */
	private static final class KeyRecorder extends Widget {
		final List<String> seen = new ArrayList<>();

		KeyRecorder() {
			setPropertyCanFocus(true);
		}

		@Override
		protected boolean onEventEntry(final EventEntry event) {
			if (event.type() != KeyKeyboard.CHARACTER
					|| event.specialKey() != null && event.specialKey().getCtrl()) {
				// as a text field: a key held with Control is left to the shortcuts
				return false;
			}
			this.seen.add(event.status() + ":" + event.getChar());
			return true;
		}
	}

	@BeforeEach
	void setUp() {
		this.bar = MenuBar.create()
				.menu("File", () -> {
					this.builds++;
					return MenuPopup.create()
							.item("New", null, "ctrl+n", () -> this.ran.add("new"))
							.item(MenuItem.create("Save").shortcut("Ctrl+S").enabled(this.saveEnabled)
									.onSelect(() -> this.ran.add("save")))
							.item("Open", null, "ctrl+o", () -> {
								this.ran.add("open");
								this.windows.popUpWidgetPush(this.dialog);
							})
							.item("Reload", null, "F5", () -> this.ran.add("reload"));
				})
				.menu("Edit", () -> {
					this.builds++;
					return MenuPopup.create()
							.item("Undo", null, "ctrl+z", () -> this.ran.add("undo"))
							.item("Copy", null, "ctrl+c", () -> this.ran.add("copy"))
							.item(MenuItem.create("Grayed").shortcut("ctrl+g").enabled(false)
									.onSelect(() -> this.ran.add("grayed")));
				});
		this.dialog = new KeyRecorder();
		this.entry = new TextField();
		this.windows = new Window();
		this.windows.setSubWidget(Column.of(this.bar, this.entry));
		Ewol.getContext().setWindows(this.windows);
		Ewol.getContext().getWidgetManager().focusClear();
	}

	private static KeySpecial ctrl() {
		final KeySpecial special = new KeySpecial();
		special.setCtrlLeft(true);
		return special;
	}

	/** A key pressed and released, as gale sends it: Ctrl+letter is the letter with Control held. */
	private static void press(final KeySpecial special, final KeyKeyboard type, final char value) {
		Ewol.getContext().onKeyboard(special, type, value, KeyStatus.down);
		Ewol.getContext().onKeyboard(special, type, value, KeyStatus.up);
	}

	@Test
	void theShortcutOfAnItemRunsItEachTimeItIsPressed() {
		press(ctrl(), KeyKeyboard.CHARACTER, 's');
		press(ctrl(), KeyKeyboard.CHARACTER, 'n');
		press(ctrl(), KeyKeyboard.CHARACTER, 's');
		press(new KeySpecial(), KeyKeyboard.F5, (char) 0);
		assertEquals(List.of("save", "new", "save", "reload"), this.ran);
	}

	@Test
	void aFocusedTextFieldLeavesTheShortcutToTheMenuAndTypesNothing() {
		this.entry.keepFocus();
		press(ctrl(), KeyKeyboard.CHARACTER, 's');
		press(new KeySpecial(), KeyKeyboard.F5, (char) 0);
		assertEquals(List.of("save", "reload"), this.ran);
		assertEquals("", this.entry.getPropertyValue());
		// a letter without Control is the field's
		press(new KeySpecial(), KeyKeyboard.CHARACTER, 'n');
		assertEquals("n", this.entry.getPropertyValue());
		assertEquals(List.of("save", "reload"), this.ran);
	}

	@Test
	void aShortcutOfTheFocusedWidgetWinsOverTheMenu() {
		// the text field declares Ctrl+C itself
		this.entry.keepFocus();
		press(ctrl(), KeyKeyboard.CHARACTER, 'c');
		assertEquals(List.of(), this.ran);
		Ewol.getContext().getWidgetManager().focusClear();
		press(ctrl(), KeyKeyboard.CHARACTER, 'c');
		assertEquals(List.of("copy"), this.ran);
	}

	@Test
	void anItemThatMayNotRunIsNotRunByItsShortcut() {
		press(ctrl(), KeyKeyboard.CHARACTER, 'g');
		// the menu is built again at each key: an item disabled since is seen
		this.saveEnabled = false;
		press(ctrl(), KeyKeyboard.CHARACTER, 's');
		this.saveEnabled = true;
		press(ctrl(), KeyKeyboard.CHARACTER, 's');
		assertEquals(List.of("save"), this.ran);
	}

	@Test
	void aHiddenOrDisabledBarRunsNothing() {
		this.bar.setPropertyDisabled(true);
		press(ctrl(), KeyKeyboard.CHARACTER, 's');
		this.bar.setPropertyDisabled(false);
		this.bar.setPropertyHide(true);
		press(ctrl(), KeyKeyboard.CHARACTER, 's');
		assertEquals(List.of(), this.ran);
	}

	@Test
	void aBareModifierRunsNothingAndBuildsNoMenu() {
		// gale sends Control pressed alone with the ctrl flag set
		for (final KeyKeyboard modifier : new KeyKeyboard[] { KeyKeyboard.CTRL_LEFT, KeyKeyboard.CTRL_RIGHT,
				KeyKeyboard.ALT_LEFT, KeyKeyboard.SHIFT_LEFT, KeyKeyboard.META_LEFT }) {
			press(ctrl(), modifier, (char) 0);
		}
		assertEquals(0, this.builds);
		assertEquals(List.of(), this.ran);
	}

	@Test
	void aMenuIsBuiltOnlyForAKeyItShows() {
		// the first key offered learns the shortcuts of each menu: one build each
		press(ctrl(), KeyKeyboard.CHARACTER, 'k');
		assertEquals(2, this.builds);
		// a key no menu shows builds nothing more
		press(ctrl(), KeyKeyboard.CHARACTER, 'k');
		press(new KeySpecial(), KeyKeyboard.F9, (char) 0);
		assertEquals(2, this.builds);
		// a key the File menu shows: that menu only, as it is now
		press(ctrl(), KeyKeyboard.CHARACTER, 's');
		assertEquals(3, this.builds);
		assertEquals(List.of("save"), this.ran);
	}

	@Test
	void aHeldKeyRunsTheItemOnce() {
		this.entry.keepFocus();
		Ewol.getContext().onKeyboard(ctrl(), KeyKeyboard.CHARACTER, 's', KeyStatus.down);
		for (int iii = 0; iii < 3; iii++) {
			Ewol.getContext().onKeyboard(ctrl(), KeyKeyboard.CHARACTER, 's', KeyStatus.downRepeat);
		}
		Ewol.getContext().onKeyboard(ctrl(), KeyKeyboard.CHARACTER, 's', KeyStatus.up);
		assertEquals(List.of("save"), this.ran);
		assertEquals("", this.entry.getPropertyValue());
	}

	@Test
	void theReleaseOfTheKeyIsTakenWhateverTheModifiersAndAPopUpItOpened() {
		final KeyRecorder field = new KeyRecorder();
		this.windows.setSubWidget(Column.of(this.bar, field));
		field.keepFocus();
		// Control let go first: the S comes up without it, and is still not the field's
		Ewol.getContext().onKeyboard(ctrl(), KeyKeyboard.CHARACTER, 's', KeyStatus.down);
		Ewol.getContext().onKeyboard(new KeySpecial(), KeyKeyboard.CTRL_LEFT, (char) 0, KeyStatus.up);
		Ewol.getContext().onKeyboard(new KeySpecial(), KeyKeyboard.CHARACTER, 's', KeyStatus.up);
		assertEquals(List.of("save"), this.ran);
		assertEquals(List.of(), field.seen);
		// the next S is the field's again
		press(new KeySpecial(), KeyKeyboard.CHARACTER, 's');
		assertEquals(List.of("down:s", "up:s"), field.seen);
		// Ctrl+O opens a pop-up: the release of O does not reach it
		press(ctrl(), KeyKeyboard.CHARACTER, 'o');
		assertEquals(List.of("save", "open"), this.ran);
		assertEquals(List.of(), this.dialog.seen);
		press(new KeySpecial(), KeyKeyboard.CHARACTER, 'o');
		assertEquals(List.of("down:o", "up:o"), this.dialog.seen);
	}

	@Test
	void aTextFieldKeepsTheEditingShortcutsFromTheMenus() {
		this.entry.keepFocus();
		press(ctrl(), KeyKeyboard.CHARACTER, 'z');
		press(ctrl(), KeyKeyboard.CHARACTER, 'y');
		final KeySpecial ctrlShift = ctrl();
		ctrlShift.setShiftLeft(true);
		press(ctrlShift, KeyKeyboard.CHARACTER, 'Z');
		press(ctrl(), KeyKeyboard.CHARACTER, 'c');
		assertEquals(List.of(), this.ran, "the Undo of the document is not run while a field has the focus");
		assertEquals("", this.entry.getPropertyValue());
		Ewol.getContext().getWidgetManager().focusClear();
		press(ctrl(), KeyKeyboard.CHARACTER, 'z');
		assertEquals(List.of("undo"), this.ran);
	}

	@Test
	void aPopUpKeepsTheKeysAndAnOpenMenuRunsItsOwnItems() {
		final List<String> inPopup = new ArrayList<>();
		final MenuPopup open = MenuPopup.create().item("Here", null, "ctrl+h", () -> inPopup.add("here"));
		open.show(this.windows);
		press(ctrl(), KeyKeyboard.CHARACTER, 's');
		assertEquals(List.of(), this.ran);
		press(ctrl(), KeyKeyboard.CHARACTER, 'h');
		assertEquals(List.of("here"), inPopup);
		// the item closed its menu: the bar's shortcuts are back
		assertEquals(0, this.windows.popUpCount());
		press(ctrl(), KeyKeyboard.CHARACTER, 's');
		assertEquals(List.of("save"), this.ran);
	}
}
