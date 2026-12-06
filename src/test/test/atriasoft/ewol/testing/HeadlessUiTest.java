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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.ScrollView;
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
	void aCutAtAUiScaleNamesTheWindowTheContentAndTheScale() {
		HeadlessUi.start();
		Ewol.setUiScale(1.5f);
		try {
			final AssertionError error = assertThrows(AssertionError.class, () -> HeadlessUi.show(() -> Window
					.create("Cut").size(120, 80).content(Row.of(Label.create("A text far too long for the window")))));
			final String message = error.getMessage();
			// Window.size is in logical pixels, multiplied by the scale when the window is shown
			assertTrue(message.contains("The window is 180x120 px (120x80 logical) at UI scale 1.5; its content needs "),
					message);
			assertTrue(message.contains("The window is too small: Window.size(w, h) is in logical pixels"), message);
			assertTrue(message.contains("give it at least 243x80,"), "the logical size the label needs: " + message);
		} finally {
			HeadlessUi.reset();
		}
	}

	@Test
	void typedTextGoesToTheFocusedFieldAndEnterSubmitsIt() {
		final StringBuilder submitted = new StringBuilder();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Type").size(300, 200)
				.content(Column.of(TextField.create().onSubmit(submitted::append))));
		final TextField field = ui.find(TextField.class);
		ui.click(field).type("Alice").press("enter");
		assertSame(field, ui.getFocusedWidget());
		assertEquals("Alice", submitted.toString());
	}

	@Test
	void theFocusedFieldTakesCtrlAFromTheWindow() {
		final AtomicInteger windowSelects = new AtomicInteger();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Select").size(300, 200)
				.content(Column.of(TextField.create().text("hello"), Label.create("Nothing")))
				.shortcut("ctrl+a", windowSelects::incrementAndGet));
		final TextField field = ui.find(TextField.class);
		ui.click(field).press("ctrl+a").type("x");
		assertEquals("x", field.getText(), "ctrl+a selected the whole text of the field");
		assertEquals(0, windowSelects.get(), "the window's ctrl+a does not run while a field has the focus");
		ui.clear(field);
		assertEquals("", field.getText());
		assertEquals(0, windowSelects.get());
	}

	@Test
	void theFocusedFieldTakesTheClipboardKeysFromTheWindow() {
		final AtomicInteger windowKeys = new AtomicInteger();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Paste").size(300, 200)
				.content(Column.of(TextField.create().text("abc"), Label.create("Nothing")))
				.shortcut("ctrl+c", windowKeys::incrementAndGet).shortcut("ctrl+x", windowKeys::incrementAndGet)
				.shortcut("ctrl+v", windowKeys::incrementAndGet).shortcut("ctrl+z", windowKeys::incrementAndGet)
				.shortcut("ctrl+y", windowKeys::incrementAndGet).shortcut("ctrl+shift+z", windowKeys::incrementAndGet));
		final TextField field = ui.find(TextField.class);
		ui.click(field).press("ctrl+a").press("ctrl+c").press("end").press("ctrl+v");
		assertEquals("abcabc", field.getText(), "the field pasted");
		ui.press("ctrl+a").press("ctrl+x");
		assertEquals("", field.getText(), "the field cut");
		ui.press("ctrl+z").press("ctrl+y").press("ctrl+shift+z");
		assertEquals(0, windowKeys.get(), "the window's shortcuts do not run while a field has the focus");
	}

	@Test
	void clearLetsAListenerRefillTheField() {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Refill").size(300, 200)
				.content(Column.of(TextField.create().text("42"))));
		final TextField field = ui.find(TextField.class);
		field.onChange(text -> {
			if (text.isEmpty()) {
				field.setText("0");
			}
		});
		ui.clear(field);
		assertEquals("0", field.getText());
	}

	@Test
	void findByIdWithoutAnIdNamesTheCall() {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Ids").size(300, 200)
				.content(Column.of(TextField.create().id("name"))));
		final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
				() -> ui.findById(TextField.class, null));
		assertTrue(error.getMessage().contains("HeadlessUi.findById(TextField.class, null)"), error.getMessage());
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
	void selectMenuItemRunsTheItemOrNamesTheItemsThereAre() {
		final StringBuilder chosen = new StringBuilder();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Menu").size(400, 300)
				.content(Column.of(MenuBar.create().menu("File", () -> Menu.create()
						.item("Open", () -> chosen.append("Open"))
						.item("Close", () -> chosen.append("Close"))))));
		ui.click(ui.button("File"));
		ui.selectMenuItem("Close");
		assertEquals("Close", chosen.toString());
		ui.click(ui.button("File"));
		final AssertionError error = assertThrows(AssertionError.class, () -> ui.selectMenuItem("Print"));
		assertTrue(error.getMessage().contains("Open") && error.getMessage().contains("Close"), error.getMessage());
	}

	@Test
	void selectMenuItemOfADisabledItemFailsInsteadOfLooping() {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Menu").size(400, 300)
				.content(Column.of(MenuBar.create().menu("Edit", () -> Menu.create().disabledItem("Redo")))));
		ui.click(ui.button("Edit"));
		final AssertionError error = assertThrows(AssertionError.class, () -> ui.selectMenuItem("Redo"));
		assertTrue(error.getMessage().contains("disabled"), error.getMessage());
		assertTrue(error.getMessage().contains("Redo"), error.getMessage());
	}

	private static Column fortyButtons(final AtomicInteger clicks, final Button[] all) {
		final Column column = Column.create();
		for (int iii = 0; iii < all.length; iii++) {
			final int number = iii;
			all[iii] = Button.create("Item " + iii, () -> clicks.set(number));
			column.add(all[iii]);
		}
		return column;
	}

	@Test
	void aWidgetScrolledOutOfTheViewCanNotBeClickedUntilItIsScrolledTo() {
		final AtomicInteger clicks = new AtomicInteger(-1);
		final Button[] all = new Button[40];
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Scroll").size(300, 200)
				.content(ScrollView.create().content(fortyButtons(clicks, all))));
		ui.click(all[0]);
		assertEquals(0, clicks.get());
		final AssertionError error = assertThrows(AssertionError.class, () -> ui.click(all[39]));
		assertTrue(error.getMessage().contains("scroll"), error.getMessage());
		assertTrue(error.getMessage().contains("Item 39"), error.getMessage());
		assertEquals(0, clicks.get(), "nothing was clicked");
		ui.scrollTo(all[39]);
		ui.click(all[39]);
		assertEquals(39, clicks.get());
	}

	@Test
	void aPositionOutsideAScrollViewOrTheWindowHitsNothing() {
		final AtomicInteger clicks = new AtomicInteger(-1);
		final Button[] all = new Button[40];
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Hit").size(300, 200)
				.content(ScrollView.create().content(fortyButtons(clicks, all)).maxHeight(100)));
		final Vector2f below = new Vector2f(all[39].getOrigin().x() + 5, all[39].getOrigin().y() + 5);
		assertEquals(null, WidgetInternals.getWidgetAtPos(ui.getWindow(), below), "below the view: nothing");
		assertEquals(null, WidgetInternals.getWidgetAtPos(ui.getWindow(), new Vector2f(-20, 5)), "left of the window");
		assertEquals(null, WidgetInternals.getWidgetAtPos(ui.getWindow(), new Vector2f(5, 5000)), "under the window");
	}

	@Test
	void aDisabledButtonCanNotBeClicked() {
		final AtomicInteger clicks = new AtomicInteger();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Disabled").size(300, 200)
				.content(Column.of(Button.create("Off", clicks::incrementAndGet).disabled(true))));
		final AssertionError error = assertThrows(AssertionError.class, () -> ui.click(ui.button("Off")));
		assertTrue(error.getMessage().contains("disabled"), error.getMessage());
		assertEquals(0, clicks.get());
	}

	@Test
	void aWidgetChangedFromAnotherThreadWithoutRunLaterThrows() throws InterruptedException {
		final Label status = Label.create("Loading");
		HeadlessUi.show(() -> Window.create("Threads").size(300, 200).content(Column.of(status)));
		final AtomicReference<Throwable> failure = new AtomicReference<>();
		final Thread worker = new Thread(() -> {
			try {
				status.setText("Loaded");
			} catch (final RuntimeException ex) {
				failure.set(ex);
			}
		}, "worker");
		worker.start();
		worker.join();
		assertTrue(failure.get() instanceof IllegalStateException, "the check of -ea: " + failure.get());
		assertTrue(failure.get().getMessage().contains("runLater"), failure.get().getMessage());
	}

	@Test
	void aLongErrorMessageOfAFormStaysInsideAWindowOf480Pixels() {
		final TextField name = TextField.create().placeholder("Name");
		final Form form = Form.create().row("Name", name).row("E-mail", TextField.create());
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Form").size(480, 320)
				.content(Column.of(form).padding(12)));
		form.error(name, "The name is required, give the first and the last name of the person, no more than that");
		ui.frame().frame();
		// the layout check fails for a widget that sticks out of its container or of the window
		ui.checkLayout();
		assertTrue(form.getSize().x() <= ui.getWindow().getSize().x(), "the form fits: " + form.getSize());
	}

	@Test
	void waitUntilRunsTheFramesThatBringTheResultOfAThread() {
		final Label status = Label.create("Loading");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Thread").size(300, 200).content(Column.of(status)));
		new Thread(() -> Ewol.runLater(() -> status.setText("Loaded"))).start();
		ui.waitUntil(() -> status.getText().equals("Loaded"), Duration.ofSeconds(5));
		final AssertionError plain = assertThrows(AssertionError.class, () -> ui.waitUntil(() -> false, Duration.ofMillis(50)));
		assertTrue(plain.getMessage().contains("PT0.05S") && plain.getMessage().contains("ms"), plain.getMessage());
		final AssertionError named = assertThrows(AssertionError.class,
				() -> ui.waitUntil(() -> false, Duration.ofMillis(50), "the contacts are loaded"));
		assertTrue(named.getMessage().contains("the contacts are loaded did not hold after"), named.getMessage());
		assertTrue(named.getMessage().contains("PT0.05S"), "the timeout is named: " + named.getMessage());
	}

	@Test
	void resetGivesBackTheThemeTheScaleAndTheLanguage() {
		HeadlessUi.start();
		Ewol.setUiScale(2.0f);
		ETranslate.setLanguage("ZZ");
		ThemeManager.set("dark");
		HeadlessUi.reset();
		assertEquals(1.0f, Ewol.getUiScale());
		assertTrue(!"dark".equals(ThemeManager.get().getName()), "the default theme: " + ThemeManager.get().getName());
		assertTrue(!"ZZ".equals(ETranslate.getLanguage()), "the language is detected again: " + ETranslate.getLanguage());
	}

	@Test
	void aStaleDriverSaysWhyAndWhatToDo() {
		final HeadlessUi first = HeadlessUi.show(() -> Window.create("First").size(300, 200).content(Column.of(Label.create("a"))));
		HeadlessUi.show(() -> Window.create("Second").size(300, 200).content(Column.of(Label.create("b"))));
		final IllegalStateException error = assertThrows(IllegalStateException.class, first::frame);
		assertTrue(error.getMessage().contains("stale") && error.getMessage().contains("parallel"), error.getMessage());
	}

	@Test
	void hoverRestsOnAWidgetAndShowsItsTooltipAfterTheDelay() {
		final Button save = Button.create("Save", () -> {}).tooltip("Save the file");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Hover").size(300, 200).content(Column.of(save)));
		assertFalse(ui.getWindow().getTooltipManager().isShown());
		ui.hover(save);
		assertTrue(ui.getWindow().getTooltipManager().isPending());
		ui.waitFor(Duration.ofMillis(900));
		assertTrue(ui.getWindow().getTooltipManager().isShown());
		// the card is found as any widget shown
		ui.find(Label.class, label -> label.getText().equals("Save the file"));
		save.disabled(true);
		assertThrows(AssertionError.class, () -> ui.hover(save));
	}

	@Test
	void aTextWithAMarkerIsFoundByWhatTheUserReads() {
		final Button button = Button.create("_T{ewol.common.ok}", () -> {});
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Marker").size(300, 200).content(Column.of(button)));
		final Label label = ui.find(Label.class);
		assertEquals("_T{ewol.common.ok}", label.getText());
		assertTrue(!label.getDisplayedText().contains("_T{"), label.getDisplayedText());
		assertSame(button, ui.button(label.getDisplayedText()));
		assertSame(button, ui.button("_T{ewol.common.ok}"));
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
