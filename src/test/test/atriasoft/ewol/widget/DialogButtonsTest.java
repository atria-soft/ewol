package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Popup;
import org.atriasoft.ewol.widget.PromptDialog;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.ColorPickerDialog;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.UserInput;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * The buttons of a dialog (each one closes it after its action; Enter presses the primary one, the cancel one does
 * what Escape does), the ready-made confirm, alert and prompt, and the size of a dialog: its content's, 80 % of the
 * window for a content that grows, the size asked for up to the window.
 */
class DialogButtonsTest {
	private static final Vector2f WINDOW = new Vector2f(1000, 500);
	private Window windows;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.windows = new Window() {};
		WidgetInternals.setSize(this.windows, WINDOW);
	}

	private static EntrySystem key(final char typed) {
		return new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), typed);
	}

	private static EntrySystem enter() {
		return key('\r');
	}

	private static EntrySystem escape() {
		return key((char) 0x1B);
	}

	private static List<Button> footer(final Dialog dialog) {
		final List<Button> buttons = new ArrayList<>();
		for (final Widget widget : dialog.getFooterWidgets()) {
			buttons.add((Button) widget);
		}
		return buttons;
	}

	/** A dialog and how it closed. */
	private final class Probe {
		final Dialog dialog;
		final List<String> events = new ArrayList<>();

		Probe(final Dialog dialog) {
			this.dialog = dialog;
			dialog.onConfirm(() -> this.events.add("confirm")).onCancel(() -> this.events.add("cancel"))
					.onClose(result -> this.events.add("close " + result));
			dialog.show(DialogButtonsTest.this.windows);
		}
	}

	@Test
	void aButtonRunsItsActionThenClosesConfirmed() {
		final List<String> done = new ArrayList<>();
		final Probe probe = new Probe(Dialog.create().title("Export").button("Later", () -> done.add("later"))
				.primaryButton("Export", () -> done.add("export")));
		UserInput.click(footer(probe.dialog).get(0));
		assertEquals(List.of("later"), done);
		assertEquals(List.of("confirm", "close CONFIRMED"), probe.events);
		assertFalse(probe.dialog.isShowing());
	}

	@Test
	void enterPressesThePrimaryButtonAndEscapeCancels() {
		final List<String> done = new ArrayList<>();
		final Probe probe = new Probe(Dialog.create().title("Export").cancelButton()
				.primaryButton("Export", () -> done.add("export")));
		assertTrue(WidgetInternals.systemEventEntry(probe.dialog, enter()));
		assertEquals(List.of("export"), done);
		assertEquals(List.of("confirm", "close CONFIRMED"), probe.events);
		final Probe other = new Probe(Dialog.create().title("Export").cancelButton().primaryButton("Export", () -> done.add("again")));
		assertTrue(WidgetInternals.systemEventEntry(other.dialog, escape()));
		assertEquals(List.of("cancel", "close CANCELLED"), other.events);
		assertEquals(List.of("export"), done);
	}

	@Test
	void theCancelButtonDoesWhatEscapeDoes() {
		final int[] asked = new int[1];
		final Probe probe = new Probe(Dialog.create().title("Edit").cancelButton("Close").primaryButton("Save"));
		probe.dialog.cancelAction(() -> asked[0]++);
		final Button cancel = footer(probe.dialog).get(0);
		UserInput.click(cancel);
		assertEquals(1, asked[0]);
		assertTrue(probe.dialog.isShowing());
		probe.dialog.cancelAction(null);
		UserInput.click(cancel);
		assertEquals(List.of("cancel", "close CANCELLED"), probe.events);
	}

	@Test
	void aBareCloseInTheActionOfAButtonClosesWithTheResultOfTheButton() {
		final Dialog[] holder = new Dialog[2];
		holder[0] = Dialog.create().title("Save").button("Later", () -> holder[0].close())
				.primaryButton("Save", () -> holder[0].close());
		final Probe probe = new Probe(holder[0]);
		UserInput.click(footer(holder[0]).get(0));
		assertEquals(List.of("confirm", "close CONFIRMED"), probe.events);
		probe.events.clear();
		holder[0].show(this.windows);
		holder[0].pressPrimaryButton();
		assertEquals(List.of("confirm", "close CONFIRMED"), probe.events);
		// outside an action, a bare close() cancels; close(result) gives the result asked, in an action too
		probe.events.clear();
		holder[0].show(this.windows);
		holder[0].close();
		assertEquals(List.of("cancel", "close CANCELLED"), probe.events);
		holder[1] = Dialog.create().title("Refuse").primaryButton("Save", () -> holder[1].close(CloseResult.CANCELLED));
		final Probe refused = new Probe(holder[1]);
		holder[1].pressPrimaryButton();
		assertEquals(List.of("cancel", "close CANCELLED"), refused.events);
	}

	@Test
	void cancellingInTheActionOfAButtonClosesCancelledNeverWithTheResultOfTheButton() {
		final Dialog[] holder = new Dialog[1];
		holder[0] = Dialog.create().title("Abandon").cancelAction(() -> holder[0].close())
				.button("Give up", () -> holder[0].cancel());
		final Probe probe = new Probe(holder[0]);
		UserInput.click(footer(holder[0]).get(0));
		assertEquals(List.of("cancel", "close CANCELLED"), probe.events);
		assertFalse(holder[0].isShowing());
		// the result of the button is back once the cancel is over: a bare close() of the next action confirms
		holder[0].button("Save", () -> holder[0].close());
		probe.events.clear();
		holder[0].show(this.windows);
		UserInput.click(footer(holder[0]).get(1));
		assertEquals(List.of("confirm", "close CONFIRMED"), probe.events);
	}

	@Test
	void closingTheTopPopupOrDestroyingInTheActionOfAButtonClosesCancelled() {
		final Dialog[] holder = new Dialog[1];
		holder[0] = Dialog.create().title("Top").primaryButton("Go", () -> this.windows.closeTopPopup());
		final Probe top = new Probe(holder[0]);
		holder[0].pressPrimaryButton();
		assertEquals(List.of("cancel", "close CANCELLED"), top.events);
		holder[0] = Dialog.create().title("Destroy").primaryButton("Go", () -> holder[0].dispose());
		final Probe destroyed = new Probe(holder[0]);
		holder[0].pressPrimaryButton();
		assertEquals(List.of("cancel", "close CANCELLED"), destroyed.events);
	}

	@Test
	void aBareCloseAfterAnActionThatThrewClosesCancelled() {
		final Dialog[] holder = new Dialog[1];
		holder[0] = Dialog.create().title("Fail").primaryButton("Go", () -> {
			throw new IllegalStateException("refused");
		});
		final Probe probe = new Probe(holder[0]);
		assertThrows(IllegalStateException.class, () -> holder[0].pressPrimaryButton());
		assertTrue(holder[0].isShowing());
		holder[0].close();
		assertEquals(List.of("cancel", "close CANCELLED"), probe.events);
	}

	@Test
	void enterOnAFocusedCancelButtonCancelsWhicheverEnterAwtOrOtherBackendsSend() {
		for (final char typed : new char[] { '\r', '\n' }) {
			final List<String> done = new ArrayList<>();
			final Probe probe = new Probe(Dialog.create().title("Delete").cancelButton()
					.primaryButton("Delete", () -> done.add("delete")));
			final Button cancel = footer(probe.dialog).get(0);
			cancel.requestFocus();
			assertTrue(cancel.isFocused());
			assertTrue(WidgetInternals.systemEventEntry(probe.dialog, key(typed)), "Enter " + (int) typed);
			assertEquals(List.of(), done, "the focused Cancel button took Enter, not the primary one");
			assertEquals(List.of("cancel", "close CANCELLED"), probe.events);
		}
	}

	@Test
	void thePrimaryButtonIsLastWithThePrimaryLookAndTheButtonsKeepAWidth() {
		final Dialog dialog = Dialog.create().primaryButton("OK").cancelButton().button("Help");
		final List<Button> buttons = footer(dialog);
		assertEquals(3, buttons.size());
		assertSame(dialog.getPrimaryButton(), buttons.get(2));
		assertEquals(ButtonVariant.PRIMARY.styleName(), dialog.getPrimaryButton().getStyleName());
		for (final Button button : buttons) {
			assertEquals(Dialog.BUTTON_MIN_WIDTH, button.getMinWidth(), 0.0f);
		}
		// confirmButton renames it, and gives it a look
		dialog.confirmButton("Delete", ButtonVariant.DANGER);
		assertEquals(ButtonVariant.DANGER.styleName(), dialog.getPrimaryButton().getStyleName());
	}

	@Test
	void anActionThatThrowsKeepsTheDialogOpen() {
		final Probe probe = new Probe(Dialog.create().primaryButton("Save", () -> {
			throw new IllegalStateException("disk full");
		}));
		assertThrows(IllegalStateException.class, () -> probe.dialog.pressPrimaryButton());
		assertTrue(probe.dialog.isShowing());
		assertEquals(List.of(), probe.events);
	}

	@Test
	void theWrongButtonCallsNameTheFix() {
		final Dialog dialog = Dialog.create().primaryButton("OK").cancelButton();
		final IllegalStateException twice = assertThrows(IllegalStateException.class, () -> dialog.primaryButton("Again"));
		assertTrue(twice.getMessage().contains("button(label, action)"), twice.getMessage());
		final IllegalStateException cancelTwice = assertThrows(IllegalStateException.class, () -> dialog.cancelButton("No"));
		assertTrue(cancelTwice.getMessage().contains("button(label, action)"), cancelTwice.getMessage());
		final IllegalStateException noPrimary = assertThrows(IllegalStateException.class, () -> Dialog.create().confirmButton("Go"));
		assertTrue(noPrimary.getMessage().contains("primaryButton(label, action)"), noPrimary.getMessage());
		final IllegalArgumentException noLabel = assertThrows(IllegalArgumentException.class, () -> Dialog.create().button(null, () -> {}));
		assertTrue(noLabel.getMessage().contains("button(label"), noLabel.getMessage());
		final IllegalArgumentException noAction = assertThrows(IllegalArgumentException.class, () -> Dialog.create().primaryButton("OK", null));
		assertTrue(noAction.getMessage().contains("primaryButton(label)"), noAction.getMessage());
		assertThrows(IllegalArgumentException.class, () -> Dialog.create().onConfirm(null));
		assertThrows(IllegalArgumentException.class, () -> Dialog.create().title(null));
	}

	@Test
	void aReadyMadeDialogHasItsCancelButtonAndRefusesASecondOne() {
		final ColorPickerDialog picker = ColorPickerDialog.create(Color.RED);
		final int pickerButtons = picker.getFooterWidgets().size();
		final IllegalStateException twice = assertThrows(IllegalStateException.class, picker::cancelButton);
		assertTrue(twice.getMessage().contains("button(label, action)"), twice.getMessage());
		assertThrows(IllegalStateException.class, () -> picker.primaryButton("Again"));
		assertEquals(pickerButtons, picker.getFooterWidgets().size());
		final FileChooser chooser = FileChooser.open();
		final int chooserButtons = chooser.getFooterWidgets().size();
		assertThrows(IllegalStateException.class, () -> chooser.cancelButton("No"));
		assertThrows(IllegalStateException.class, () -> chooser.primaryButton("Again"));
		assertEquals(chooserButtons, chooser.getFooterWidgets().size());
	}

	@Test
	void confirmHasCancelAndOk() {
		final Probe probe = new Probe(Dialog.confirm("Delete?", "This cannot be undone."));
		final List<Button> buttons = footer(probe.dialog);
		assertEquals(2, buttons.size());
		assertSame(probe.dialog.getPrimaryButton(), buttons.get(1));
		UserInput.click(buttons.get(1));
		assertEquals(List.of("confirm", "close CONFIRMED"), probe.events);
		final IllegalArgumentException none = assertThrows(IllegalArgumentException.class, () -> Dialog.confirm("Delete?", null));
		assertTrue(none.getMessage().contains("confirm(title, message)"), none.getMessage());
	}

	@Test
	void alertHasOneButtonThatEnterAndEscapeClose() {
		final Probe probe = new Probe(Dialog.alert("Saved", "The map is saved."));
		assertEquals(1, footer(probe.dialog).size());
		WidgetInternals.systemEventEntry(probe.dialog, escape());
		assertEquals(List.of("cancel", "close CANCELLED"), probe.events);
		final Probe other = new Probe(Dialog.alert("Saved", "The map is saved."));
		WidgetInternals.systemEventEntry(other.dialog, enter());
		assertEquals(List.of("confirm", "close CONFIRMED"), other.events);
	}

	@Test
	void aPromptGivesTheTextItsValidatorAccepted() {
		final List<String> texts = new ArrayList<>();
		final PromptDialog prompt = Dialog.prompt("Rename", "New name").text("map")
				.validator(text -> text.isBlank() ? "Give a name" : null).onConfirm(texts::add);
		final Probe probe = new Probe(prompt);
		// the field has the focus and its text is selected
		assertTrue(prompt.getField().isFocused());
		prompt.getField().setText(" ");
		assertTrue(WidgetInternals.systemEventEntry(prompt.getField(), enter()));
		assertTrue(prompt.isShowing(), "a refused text keeps the dialog open");
		assertEquals(List.of(), texts);
		prompt.getField().setText("valley");
		WidgetInternals.systemEventEntry(prompt.getField(), enter());
		assertEquals(List.of("valley"), texts);
		assertEquals(List.of("confirm", "close CONFIRMED"), probe.events);
		// shown again: the message of the last refusal is gone, the text stays
		prompt.show(this.windows);
		assertEquals("valley", prompt.getText());
		WidgetInternals.systemEventEntry(prompt, escape());
		assertEquals(List.of("valley"), texts);
		final IllegalArgumentException none = assertThrows(IllegalArgumentException.class, () -> Dialog.prompt("Rename", null));
		assertTrue(none.getMessage().contains("prompt(title, label)"), none.getMessage());
	}

	// ----------------------------------------------------------------------------------------------------
	// The size
	// ----------------------------------------------------------------------------------------------------

	private Vector2f frame(final Dialog dialog) {
		dialog.show(this.windows);
		WidgetInternals.onLayout(this.windows);
		return TestAccess.treeChildren(dialog).get(0).getSize();
	}

	@Test
	void aDialogIsAsLargeAsItsContent() {
		final Dialog dialog = Dialog.create().title("Saved").content(new Label("The map is saved.")).primaryButton("OK");
		final Vector2f size = frame(dialog);
		final Vector2f least = TestAccess.treeChildren(dialog).get(0).getMeasuredMinSize();
		assertEquals(Math.ceil(least.x() - 0.01f), size.x(), 0.01f);
		assertEquals(Math.ceil(least.y() - 0.01f), size.y(), 0.01f);
		assertTrue(size.x() < WINDOW.x() / 2, "a short message makes a small dialog: " + size);
	}

	@Test
	void aContentThatGrowsGetsEightyPercentOfTheWindow() {
		final Dialog dialog = Dialog.create().title("List").content(Column.of(new Label("rows")).grow()).primaryButton("OK");
		final Vector2f size = frame(dialog);
		assertEquals(WINDOW.x() * 0.8f, size.x(), 1.0f);
		assertEquals(WINDOW.y() * 0.8f, size.y(), 1.0f);
	}

	@Test
	void theSizeAskedForIsKeptUpToTheWindow() {
		final Dialog sized = Dialog.create().title("Sized").content(new Label("text")).size(600, 300);
		final Vector2f size = frame(sized);
		assertEquals(600, size.x(), 0.01f);
		assertEquals(300, size.y(), 0.01f);
		final Dialog percent = Dialog.create().title("Percent").content(new Label("text")).sizePercent(50, 50);
		final Vector2f half = frame(percent);
		assertEquals(500, half.x(), 0.01f);
		assertEquals(250, half.y(), 0.01f);
		final Dialog wide = Dialog.create().title("Wide").content(new Label("text")).minWidth(2000);
		assertEquals(WINDOW.x(), frame(wide).x(), 0.01f);
	}

	@Test
	void aFrameIsNeverNarrowerThanItsContent() {
		final Label wide = new Label("A content that cannot be narrower than its width");
		wide.setMinWidth(500);
		wide.setMinHeight(200);
		// a maximum under the content, or a size under it, does not cut it
		final Dialog capped = Dialog.create().title("Capped").content(wide).maxSize(300, 100).primaryButton("OK");
		final Vector2f size = frame(capped);
		assertTrue(size.x() >= 500, "the frame is as wide as its content: " + size);
		assertTrue(size.y() >= 200, "the frame is as high as its content: " + size);
		final Label other = new Label("Another content");
		other.setMinWidth(500);
		final Dialog sized = Dialog.create().title("Sized").content(other).size(300, 100).primaryButton("OK");
		assertTrue(frame(sized).x() >= 500, "a size asked for does not cut the content");
		final Label inPopup = new Label("In a popup");
		inPopup.setMinWidth(500);
		final Popup popup = Popup.create().content(inPopup).maxWidth(300);
		popup.show(this.windows);
		WidgetInternals.onLayout(this.windows);
		assertTrue(popup.getSize().x() >= 500, "a popup too: " + popup.getSize());
		// only the window can cut it
		final Label huge = new Label("Larger than the window");
		huge.setMinWidth(2000);
		assertEquals(WINDOW.x(), frame(Dialog.create().title("Huge").content(huge)).x(), 0.01f);
	}

	@Test
	void aDialogClosedIsShownAgainWithItsContentAndListeners() {
		final Label content = new Label("content");
		final Probe probe = new Probe(Dialog.create().title("Again").content(content).primaryButton("OK"));
		probe.dialog.close();
		probe.dialog.show(this.windows);
		assertSame(content, probe.dialog.getContent());
		WidgetInternals.systemEventEntry(probe.dialog, enter());
		assertEquals(List.of("cancel", "close CANCELLED", "confirm", "close CONFIRMED"), probe.events);
	}
}
