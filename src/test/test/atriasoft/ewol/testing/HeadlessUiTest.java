/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.testing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.atriasoft.ewol.Ewol;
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
import org.atriasoft.ewol.widget.notification.Toast;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The driver of a window without a screen: a click goes where the mouse would send it and fails where the user could
 * not click, a key goes where the keyboard would send it, the layout check finds a widget the layout cuts.
 */
class HeadlessUiTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@Test
	void aClickReachesTheButtonUnderThePointer() {
		final AtomicInteger clicks = new AtomicInteger();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Click").size(300, 200)
				.content(Column.of(Button.create("Press", clicks::incrementAndGet))));
		ui.click(ui.button("Press"));
		assertEquals(1, clicks.get());
	}

	@Test
	void aDialogOverTheButtonStopsTheClick() {
		final AtomicInteger clicks = new AtomicInteger();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Dialog").size(400, 300)
				.content(Column.of(Button.create("Behind", clicks::incrementAndGet))));
		final Button behind = ui.button("Behind");
		Dialog.alert("Note", "Over the button").show();
		final AssertionError error = assertThrows(AssertionError.class, () -> ui.click(behind));
		assertTrue(error.getMessage().contains("a pop-up is open over the window"), error.getMessage());
		assertEquals(0, clicks.get());
	}

	@Test
	void aHiddenButtonCanNotBeClicked() {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Hidden").size(300, 200)
				.content(Column.of(Button.create("Shown", () -> {}))));
		final Button button = ui.button("Shown");
		button.setVisible(false);
		final AssertionError error = assertThrows(AssertionError.class, () -> ui.click(button));
		assertTrue(error.getMessage().contains("hidden"), error.getMessage());
	}

	@Test
	void aWidgetTheLayoutCutsFailsTheShow() {
		final AssertionError error = assertThrows(AssertionError.class, () -> HeadlessUi.show(() -> Window
				.create("Cut").size(120, 80).content(Row.of(Label.create("A text far too long for the window")))));
		assertTrue(error.getMessage().contains("Row (built at HeadlessUiTest.java:"), error.getMessage());
		assertTrue(error.getMessage().contains("sticks out of the window"), error.getMessage());
	}

	@Test
	void typedTextGoesToTheFocusedFieldAndEnterSubmitsIt() {
		final StringBuilder submitted = new StringBuilder();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Type").size(300, 200)
				.content(Column.of(TextField.create().onSubmit(submitted::append))));
		final TextField field = ui.find(TextField.class);
		ui.click(field).type("Alice").press("enter");
		assertSame(field, ui.focused());
		assertEquals("Alice", submitted.toString());
	}

	@Test
	void aShortcutOfTheWindowRunsFromAKeyPress() {
		final AtomicInteger saves = new AtomicInteger();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Keys").size(300, 200)
				.content(Column.of(Label.create("Nothing"))).shortcut("ctrl+s", saves::incrementAndGet));
		ui.press("ctrl+s");
		assertEquals(1, saves.get());
		assertThrows(IllegalArgumentException.class, () -> ui.press("ctrl+"));
	}

	@Test
	void chooseMenuItemRunsTheItemOrNamesTheItemsThereAre() {
		final StringBuilder chosen = new StringBuilder();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Menu").size(400, 300)
				.content(Column.of(MenuBar.create().menu("File", () -> Menu.create()
						.item("Open", () -> chosen.append("Open"))
						.item("Close", () -> chosen.append("Close"))))));
		ui.click(ui.button("File"));
		ui.chooseMenuItem("Close");
		assertEquals("Close", chosen.toString());
		ui.click(ui.button("File"));
		final AssertionError error = assertThrows(AssertionError.class, () -> ui.chooseMenuItem("Print"));
		assertTrue(error.getMessage().contains("Open") && error.getMessage().contains("Close"), error.getMessage());
	}

	@Test
	void chooseMenuItemOfADisabledItemFailsInsteadOfLooping() {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Menu").size(400, 300)
				.content(Column.of(MenuBar.create().menu("Edit", () -> Menu.create().disabledItem("Redo")))));
		ui.click(ui.button("Edit"));
		final AssertionError error = assertTimeoutPreemptively(Duration.ofSeconds(10),
				() -> assertThrows(AssertionError.class, () -> ui.chooseMenuItem("Redo")));
		assertTrue(error.getMessage().contains("disabled"), error.getMessage());
		assertTrue(error.getMessage().contains("Redo"), error.getMessage());
	}

	@Test
	void waitUntilRunsTheFramesThatBringTheResultOfAThread() {
		final Label status = Label.create("Loading");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Thread").size(300, 200).content(Column.of(status)));
		new Thread(() -> Ewol.runLater(() -> status.setText("Loaded"))).start();
		ui.waitUntil(() -> status.getText().equals("Loaded"), Duration.ofSeconds(5));
		assertThrows(AssertionError.class, () -> ui.waitUntil(() -> false, Duration.ofMillis(50)));
	}

	@Test
	void findNamesWhatIsMissing() {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Find").size(300, 200)
				.content(Column.of(Button.create("One", () -> {}))));
		final AssertionError noField = assertThrows(AssertionError.class, () -> ui.find(TextField.class));
		assertTrue(noField.getMessage().contains("no TextField is shown"), noField.getMessage());
		final AssertionError noButton = assertThrows(AssertionError.class, () -> ui.button("Two"));
		assertTrue(noButton.getMessage().contains("\"One\""), noButton.getMessage());
	}

	@Test
	void anOpenDialogAndAToastCanBeFoundWithoutAScreen() {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("States").size(400, 300)
				.content(Column.of(Button.create("Base", () -> {}))));
		assertFalse(ui.getWindow().notifications().hasActiveToasts());
		Toast.info("Saved", "It is saved").show();
		ui.frame();
		assertTrue(ui.getWindow().notifications().hasActiveToasts());
		Dialog.alert("Note", "A dialog").show();
		ui.frame();
		ui.find(Dialog.class);
	}
}
