package org.atriasoft.ewol.widget.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The command palette: opening, filtering, keys, running after the close, the choices step, the recent ones first. */
class CommandPaletteTest {
	private final List<String> log = new ArrayList<>();
	private CommandPalette palette;
	private TextField outside;
	private HeadlessUi ui;
	private boolean saveEnabled = true;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
	}

	private Command run(final String id, final String title, final String category) {
		return Command.of(id, title).category(category).action(() -> this.log.add(id + ":" + (this.palette.isOpen() ? "open" : "closed")));
	}

	private void start() {
		this.palette = CommandPalette.create().commands(
				run("file.open", "Open", "File"),
				run("file.save", "Save", "File").shortcut("ctrl+s").enabled(() -> this.saveEnabled),
				run("edit.reformat", "Reformat", "Edit"),
				Command.of("theme", "Change theme").choices(() -> List.of(run("theme.light", "Light", ""), run("theme.dark", "Dark", ""))));
		this.outside = TextField.create().id("outside");
		this.ui = HeadlessUi.show(() -> {
			final Window window = Window.create("Palette").size(900, 600).content(this.outside);
			this.palette.install(window);
			return window;
		}).frame();
		this.outside.requestFocus();
		this.ui.frame();
	}

	private void open() {
		this.ui.press("ctrl+k").frame();
	}

	private List<String> labels() {
		final CommandList list = this.ui.find(CommandList.class);
		final List<String> labels = new ArrayList<>();
		for (int iii = 0; iii < list.getRowCount(); iii++) {
			labels.add(list.getRow(iii).label());
		}
		return labels;
	}

	@Test
	void ctrlKOpensTheListWithAllTheCommandsAndTheFieldHasTheFocus() {
		start();
		assertFalse(this.palette.isOpen());
		open();
		assertTrue(this.palette.isOpen());
		// no text, nothing run yet: by category then title (a command with no category sorts first)
		assertEquals(List.of("Change theme", "Edit: Reformat", "File: Open", "File: Save"), labels());
		assertSame(this.ui.find(TextField.class, field -> field != this.outside), this.ui.getFocusedWidget());
	}

	@Test
	void typingFiltersWithAFuzzySearchAndTheBestIsFirst() {
		start();
		open();
		this.ui.type("fo").frame();
		final List<String> labels = labels();
		assertEquals("File: Open", labels.get(0), labels.toString());
		this.ui.type("x").frame();
		assertEquals(List.of(), labels(), "nothing matches \"fox\"");
	}

	@Test
	void upAndDownMoveTheHighlightAndWrap() {
		start();
		open();
		final CommandList list = this.ui.find(CommandList.class);
		assertEquals(0, list.getHighlighted());
		this.ui.press("down").frame();
		assertEquals(1, list.getHighlighted());
		this.ui.press("up").press("up").frame();
		assertEquals(list.getRowCount() - 1, list.getHighlighted(), "up from the first goes to the last");
	}

	@Test
	void enterRunsTheCommandAfterThePaletteClosedAndFocusComesBack() {
		start();
		open();
		this.ui.type("reformat").press("enter").frame();
		assertEquals(List.of("edit.reformat:closed"), this.log);
		assertFalse(this.palette.isOpen());
		assertSame(this.outside, this.ui.getFocusedWidget());
	}

	@Test
	void onRunFiresForTheUsersChoiceOnly() {
		start();
		final List<String> ran = new ArrayList<>();
		this.palette.onRun(command -> ran.add(command.getId()));
		open();
		this.ui.press("escape").frame();
		assertEquals(List.of(), ran);
		open();
		this.ui.type("save").press("enter").frame();
		assertEquals(List.of("file.save"), ran);
	}

	@Test
	void escapeClosesAndGivesTheFocusBack() {
		start();
		open();
		this.ui.press("escape").frame();
		assertFalse(this.palette.isOpen());
		assertEquals(List.of(), this.log);
		assertSame(this.outside, this.ui.getFocusedWidget());
	}

	@Test
	void aDisabledCommandIsNotListed() {
		this.saveEnabled = false;
		start();
		open();
		assertFalse(labels().contains("File: Save"), labels().toString());
		assertEquals(3, labels().size());
	}

	@Test
	void aCommandWithChoicesOpensAStepAndBackspaceGoesBack() {
		start();
		open();
		this.ui.type("theme").press("enter").frame();
		assertTrue(this.palette.isOpen(), "a command with choices does not close the palette");
		assertEquals(List.of("Dark", "Light"), labels());
		this.ui.press("backspace").frame();
		assertEquals(4, labels().size(), "back to the first step");
		assertEquals(List.of(), this.log);
	}

	@Test
	void aChoiceRunsAndIsRecorded() {
		start();
		open();
		this.ui.type("theme").press("enter").type("dark").press("enter").frame();
		assertEquals(List.of("theme.dark:closed"), this.log);
		assertEquals(List.of("theme.dark"), this.palette.recent());
	}

	@Test
	void theRecentCommandsComeFirstWhenThereIsNoText() {
		start();
		open();
		this.ui.type("save").press("enter").frame();
		open();
		assertEquals("File: Save", labels().get(0), labels().toString());
		assertEquals(List.of("file.save"), this.palette.recent());
	}

	@Test
	void aClickOnARowRunsItsCommand() {
		start();
		open();
		this.ui.type("open").frame();
		this.ui.click(this.ui.find(CommandList.class)).frame();
		assertEquals(List.of("file.open:closed"), this.log);
	}

	@Test
	void theWindowShortcutsAreSilentWhileItIsOpen() {
		start();
		open();
		this.ui.press("ctrl+k").frame();
		assertTrue(this.palette.isOpen());
	}
}
