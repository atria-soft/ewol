package test.atriasoft.ewol.widget.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Entry;
import org.atriasoft.ewol.widget.Sizer;
import org.atriasoft.ewol.widget.Windows;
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
	private Windows windows;
	private MenuBar bar;
	private Entry entry;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.bar = MenuBar.create()
				.menu("File", () -> MenuPopup.create()
						.item("New", null, "ctrl+n", () -> this.ran.add("new"))
						.item(MenuItem.create("Save").shortcut("Ctrl+S").enabled(this.saveEnabled)
								.onSelect(() -> this.ran.add("save")))
						.item("Reload", null, "F5", () -> this.ran.add("reload")))
				.menu("Edit", () -> MenuPopup.create()
						.item("Copy", null, "ctrl+c", () -> this.ran.add("copy"))
						.item(MenuItem.create("Grayed").shortcut("ctrl+g").enabled(false)
								.onSelect(() -> this.ran.add("grayed"))));
		this.entry = new Entry();
		this.windows = new Windows();
		this.windows.setSubWidget(Sizer.vertical(this.bar, this.entry));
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
