/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.atomic.AtomicInteger;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuBar;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.notification.Toast;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Who gets a shortcut: the window, then the widget that has the focus, then its containers from the nearest to the
 * farthest (up to the root of a pop-up). A pop-up is modal: nothing under it gets a shortcut. A popover, a toast and
 * an open menu are no pop-up over the keys of the window except the menu, which takes the keyboard.
 */
class ShortcutScopeTest {
	private final AtomicInteger windowDelete = new AtomicInteger();
	private final AtomicInteger windowSave = new AtomicInteger();
	private final AtomicInteger columnSave = new AtomicInteger();
	private final AtomicInteger columnDelete = new AtomicInteger();
	private final AtomicInteger rowSave = new AtomicInteger();
	private final AtomicInteger buttonSave = new AtomicInteger();
	private final AtomicInteger otherSave = new AtomicInteger();
	private final Button inner = Button.create("Inner", () -> {});
	private final Button outside = Button.create("Outside", () -> {});
	private final TextField field = TextField.create();
	private final Row row = Row.of(this.inner);
	private final Column column = Column.of(this.row, this.field);
	private final Column other = Column.of(this.outside);

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	private HeadlessUi show() {
		this.column.shortcut("ctrl+s", this.columnSave::incrementAndGet);
		this.column.shortcut("delete", this.columnDelete::incrementAndGet);
		this.other.shortcut("ctrl+s", this.otherSave::incrementAndGet);
		return HeadlessUi.show(() -> Window.create("Scope").size(500, 400)
				.content(Column.of(this.column, this.other))
				.shortcut("delete", this.windowDelete::incrementAndGet)
				.shortcut("ctrl+s", this.windowSave::incrementAndGet));
	}

	private HeadlessUi showWithoutWindowKeys() {
		this.column.shortcut("ctrl+s", this.columnSave::incrementAndGet);
		this.column.shortcut("delete", this.columnDelete::incrementAndGet);
		this.other.shortcut("ctrl+s", this.otherSave::incrementAndGet);
		return HeadlessUi.show(() -> Window.create("Scope").size(500, 400).content(Column.of(this.column, this.other)));
	}

	// ---- a modal pop-up: the window and what is under it stay silent

	@Test
	void aDialogHoldsTheShortcutsOfTheWindowAndOfWhatIsUnderIt() {
		final HeadlessUi ui = show();
		ui.click(this.inner);
		final Dialog dialog = Dialog.confirm("Delete?", "Sure?");
		dialog.show();
		ui.frame();
		ui.press("delete").press("ctrl+s");
		assertEquals(0, this.windowDelete.get(), "the window under the dialog");
		assertEquals(0, this.windowSave.get(), "the window under the dialog");
		assertEquals(0, this.columnSave.get(), "a container under the dialog");
		dialog.close();
		ui.frame();
		ui.click(this.inner);
		ui.press("ctrl+s");
		assertEquals(1, this.windowSave.get(), "the dialog is closed");
	}

	@Test
	void theShortcutsOfThePopupAndOfItsContentRun() {
		final HeadlessUi ui = show();
		final AtomicInteger dialogKey = new AtomicInteger();
		final AtomicInteger contentKey = new AtomicInteger();
		final AtomicInteger buttonKey = new AtomicInteger();
		final Button inside = Button.create("In dialog", () -> {});
		inside.shortcut("ctrl+b", buttonKey::incrementAndGet);
		final Column body = Column.of(inside);
		body.shortcut("ctrl+c", contentKey::incrementAndGet);
		final Dialog dialog = Dialog.create().title("Own").content(body).button("Close");
		dialog.shortcut("ctrl+d", dialogKey::incrementAndGet);
		dialog.show();
		ui.frame();
		inside.requestFocus();
		ui.press("ctrl+d").press("ctrl+c").press("ctrl+b");
		assertEquals(1, dialogKey.get(), "the dialog");
		assertEquals(1, contentKey.get(), "a container of its content");
		assertEquals(1, buttonKey.get(), "a widget of its content");
	}

	@Test
	void aWidgetUnderTheDialogThatKeepsTheFocusGetsNoShortcut() {
		final HeadlessUi ui = show();
		ui.click(this.inner);
		this.inner.shortcut("ctrl+s", this.buttonSave::incrementAndGet);
		Dialog.alert("Note", "A dialog").show();
		ui.frame();
		this.inner.requestFocus();
		ui.press("ctrl+s");
		assertEquals(0, this.buttonSave.get());
		assertEquals(0, this.columnSave.get());
		assertEquals(0, this.windowSave.get());
	}

	@Test
	void aToastAndAPopoverAreNoPopupForTheWindowShortcuts() {
		final HeadlessUi ui = show();
		ui.click(this.inner);
		Toast.info("Hello", "A toast").show();
		Popover.create().content(Label.create("A popover")).anchor(new org.atriasoft.etk.math.Vector2f(100, 100)).show();
		ui.frame();
		ui.press("ctrl+s");
		assertEquals(1, this.windowSave.get(), "a toast and a popover block nothing");
	}

	@Test
	void anOpenMenuTakesTheKeyboardFromTheWindow() {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Menu").size(400, 300)
				.content(Column.of(MenuBar.create().menu("File", () -> Menu.create().item("Open", () -> {}))))
				.shortcut("ctrl+s", this.windowSave::incrementAndGet));
		ui.click(ui.button("File"));
		ui.press("ctrl+s");
		assertEquals(0, this.windowSave.get());
	}

	// ---- the containers of the focused widget

	@Test
	void theShortcutOfTheContainerRunsWithTheFocusOnAChild() {
		final HeadlessUi ui = showWithoutWindowKeys();
		ui.click(this.field);
		ui.press("ctrl+s");
		assertEquals(1, this.columnSave.get());
		assertEquals(0, this.otherSave.get());
	}

	@Test
	void theShortcutOfTheContainerRunsWithTheFocusOnAGrandChild() {
		final HeadlessUi ui = showWithoutWindowKeys();
		ui.click(this.inner);
		ui.press("ctrl+s");
		assertEquals(1, this.columnSave.get());
	}

	@Test
	void theShortcutOfAContainerDoesNotRunOutsideIt() {
		final HeadlessUi ui = showWithoutWindowKeys();
		ui.click(this.outside);
		ui.press("ctrl+s");
		assertEquals(0, this.columnSave.get());
		assertEquals(1, this.otherSave.get());
	}

	@Test
	void theFocusedWidgetAnswersBeforeItsNearestContainer() {
		final HeadlessUi ui = showWithoutWindowKeys();
		this.row.shortcut("ctrl+s", this.rowSave::incrementAndGet);
		this.inner.shortcut("ctrl+s", this.buttonSave::incrementAndGet);
		ui.click(this.inner);
		ui.press("ctrl+s");
		assertEquals(1, this.buttonSave.get(), "the focused widget first");
		assertEquals(0, this.rowSave.get());
		assertEquals(0, this.columnSave.get());
	}

	@Test
	void theNearestContainerAnswersBeforeTheFarthest() {
		final HeadlessUi ui = showWithoutWindowKeys();
		this.row.shortcut("ctrl+s", this.rowSave::incrementAndGet);
		ui.click(this.inner);
		ui.press("ctrl+s");
		assertEquals(1, this.rowSave.get(), "the nearest container");
		assertEquals(0, this.columnSave.get(), "the key is used: it goes no further");
	}

	@Test
	void theShortcutOfTheWindowIsServedBeforeTheContainers() {
		final HeadlessUi ui = show();
		ui.click(this.inner);
		ui.press("ctrl+s");
		assertEquals(1, this.windowSave.get());
		assertEquals(0, this.columnSave.get());
	}

	@Test
	void aTextKeyOfTheFocusedFieldIsNotAShortcutOfItsContainers() {
		final HeadlessUi ui = showWithoutWindowKeys();
		ui.click(this.field).type("ab");
		ui.press("delete").press("backspace");
		assertEquals(0, this.columnDelete.get(), "Delete edits the field");
		ui.press("ctrl+s");
		assertEquals(1, this.columnSave.get(), "a key with Control stays a shortcut");
		ui.click(this.inner);
		ui.press("delete");
		assertEquals(1, this.columnDelete.get(), "a button edits no text");
	}
}
