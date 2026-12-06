package bench.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.PromptDialog;
import org.junit.jupiter.api.Test;

class Task03Acceptance extends AcceptanceBase {
	private static String item(final HeadlessUi ui) {
		return byId(ui, Label.class, "item").getText();
	}

	private static boolean dialogOpen(final HeadlessUi ui) {
		return !ui.findAll(Dialog.class).isEmpty();
	}

	@Test
	void startsOnValley() {
		final HeadlessUi ui = show("bench.Task03");
		assertEquals("valley", item(ui));
		assertFalse(dialogOpen(ui));
		assertFalse(ui.button("Rename").isDisabled());
		assertFalse(ui.button("Delete").isDisabled());
	}

	@Test
	void cancelledDeleteChangesNothing() {
		final HeadlessUi ui = show("bench.Task03");
		ui.click(ui.button("Delete"));
		assertTrue(dialogOpen(ui), "Delete opens a dialog");
		assertShows(ui, "Delete valley?");
		assertShows(ui, "This cannot be undone.");
		ui.click(ui.button("Cancel"));
		assertFalse(dialogOpen(ui), "Cancel closes the dialog");
		assertEquals("valley", item(ui));
		assertFalse(ui.getWindow().notifications().hasActiveToasts(), "a cancelled delete shows no toast");
		ui.click(ui.button("Delete"));
		ui.press("escape");
		assertFalse(dialogOpen(ui), "Escape closes the dialog");
		assertEquals("valley", item(ui));
	}

	@Test
	void confirmedDeleteDeletes() {
		final HeadlessUi ui = show("bench.Task03");
		ui.click(ui.button("Delete"));
		ui.click(ui.button("Delete"));
		assertFalse(dialogOpen(ui), "the confirmation closes the dialog");
		assertEquals("(deleted)", item(ui));
		assertTrue(ui.getWindow().notifications().hasActiveToasts(), "a toast tells the deletion");
		assertToast(ui, "Deleted", "valley is deleted");
		assertTrue(ui.button("Rename").isDisabled(), "Rename is disabled after the delete");
		assertTrue(ui.button("Delete").isDisabled(), "Delete is disabled after the delete");
		ui.checkLayout();
	}

	@Test
	void renameValidatesThenRenames() {
		final HeadlessUi ui = show("bench.Task03");
		ui.click(ui.button("Rename"));
		final PromptDialog prompt = ui.find(PromptDialog.class);
		assertShows(ui, "Rename");
		assertEquals("valley", prompt.getField().getText(), "the field starts with the current name");

		enter(ui, prompt.getField(), "  ");
		ui.click(ui.button("OK"));
		assertTrue(dialogOpen(ui), "a blank name keeps the dialog open");
		assertShows(ui, "Give a name");
		assertEquals("valley", item(ui));

		enter(ui, prompt.getField(), "castle");
		ui.click(ui.button("OK"));
		assertFalse(dialogOpen(ui), "a valid name closes the dialog");
		assertEquals("castle", item(ui));
		assertTrue(ui.getWindow().notifications().hasActiveToasts(), "a toast tells the rename");
		assertToast(ui, "Renamed", "valley is now castle");

		ui.click(ui.button("Rename"));
		assertEquals("castle", ui.find(PromptDialog.class).getField().getText(), "the dialog starts with the new name");
		ui.press("escape");
		assertFalse(dialogOpen(ui));
		assertEquals("castle", item(ui));
		ui.checkLayout();
	}
}
