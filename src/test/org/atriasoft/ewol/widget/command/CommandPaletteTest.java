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
	private Window window;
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
		startWith(run("file.open", "Open", "File"),
				run("file.save", "Save", "File").shortcut("ctrl+s").enabled(() -> this.saveEnabled),
				run("edit.reformat", "Reformat", "Edit"),
				Command.of("theme", "Change theme").choices(() -> List.of(run("theme.light", "Light", ""), run("theme.dark", "Dark", ""))));
	}

	private void startWith(final Command... commands) {
		this.palette = CommandPalette.create().commands(commands);
		this.outside = TextField.create().id("outside");
		this.ui = HeadlessUi.show(() -> {
			final Window window = Window.create("Palette").size(900, 600).content(this.outside);
			this.palette.install(window);
			window.shortcut("ctrl+j", () -> this.log.add("window:ctrl+j"));
			this.window = window;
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
		assertEquals(List.of("theme"), this.palette.recent(), "the command that opened the step is recorded, not its choice");
		open();
		assertEquals("Change theme", labels().get(0), labels().toString());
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
		this.ui.press("ctrl+j").frame();
		assertEquals(List.of(), this.log, "a window shortcut does not run under the open palette");
		assertTrue(this.palette.isOpen());
		this.ui.press("escape").frame();
		this.ui.press("ctrl+j").frame();
		assertEquals(List.of("window:ctrl+j"), this.log, "and runs again once it is closed");
	}

	@Test
	void aTieOfTheScoreIsBrokenByRecencyWhenThereIsAQuery() {
		startWith(run("a.run", "Run", "Alpha"), run("b.run", "Run", "Beta"));
		open();
		this.ui.type("run").frame();
		assertEquals(List.of("Alpha: Run", "Beta: Run"), labels());
		this.ui.press("down").press("enter").frame();
		open();
		this.ui.type("run").frame();
		assertEquals(List.of("Beta: Run", "Alpha: Run"), labels());
	}

	@Test
	void anActionThatThrowsIsLoggedAndTheRunEventStillFires() {
		startWith(Command.of("boom", "Boom").action(() -> {
			throw new IllegalStateException("boom");
		}));
		final List<String> ran = new ArrayList<>();
		this.palette.onRun(command -> ran.add(command.getId()));
		open();
		this.ui.press("enter").frame();
		assertFalse(this.palette.isOpen());
		assertEquals(List.of("boom"), ran);
		assertEquals(List.of("boom"), this.palette.recent());
	}

	@Test
	void aChoicesSupplierIsAskedOnceWhenTheStepOpensAndAFailureKeepsTheFirstStep() {
		final int[] calls = { 0 };
		final boolean[] fail = { false };
		startWith(Command.of("theme", "Change theme").choices(() -> {
			calls[0]++;
			if (fail[0]) {
				throw new IllegalStateException("no themes");
			}
			return List.of(run("theme.light", "Light", ""), run("theme.dark", "Dark", ""));
		}));
		open();
		this.ui.press("enter").frame();
		this.ui.type("d").type("a").type("r").frame();
		assertEquals(1, calls[0], "typing does not ask the supplier again");
		assertEquals(List.of("Dark"), labels());
		this.ui.press("escape").frame();
		fail[0] = true;
		open();
		this.ui.press("enter").frame();
		assertTrue(this.palette.isOpen());
		assertEquals(List.of("Change theme"), labels(), "the step did not open");
	}

	@Test
	void installTwiceKeepsOneBindingAndUninstallRemovesIt() {
		startWith(run("file.open", "Open", "File"));
		this.palette.install(this.window);
		this.palette.uninstall();
		this.ui.press("ctrl+k").frame();
		assertFalse(this.palette.isOpen(), "uninstalled: ctrl+k does nothing");
		this.palette.keys("ctrl+p");
		this.palette.install(this.window);
		this.ui.press("ctrl+p").frame();
		assertTrue(this.palette.isOpen());
		this.ui.press("escape").frame();
		this.palette.keys("ctrl+o");
		this.ui.press("ctrl+p").frame();
		assertFalse(this.palette.isOpen(), "keys() after install rebinds: the old keys are gone");
		this.ui.press("ctrl+o").frame();
		assertTrue(this.palette.isOpen());
	}

	@Test
	void bindShortcutsFollowsTheCommandsAndReplacesItsOwnBindings() {
		startWith(run("file.save", "Save", "File").shortcut("ctrl+s"));
		this.palette.bindShortcuts(this.window);
		this.palette.bindShortcuts(this.window);
		this.ui.press("ctrl+s").frame();
		assertEquals(List.of("file.save:closed"), this.log, "one binding after two calls");
		this.log.clear();
		this.palette.setCommands(List.of(run("file.print", "Print", "File").shortcut("ctrl+p")));
		this.ui.press("ctrl+s").frame();
		assertEquals(List.of(), this.log, "the old command is not bound any more");
		this.ui.press("ctrl+p").frame();
		assertEquals(List.of("file.print:closed"), this.log);
		this.palette.unbindShortcuts();
		this.ui.press("ctrl+p").frame();
		assertEquals(List.of("file.print:closed"), this.log);
	}

	@Test
	void theListMakesOneAtlasOfAllTheIconsWhateverTheHits() {
		startWith(run("file.save", "Save", "File").icon("save"), run("file.settings", "Settings", "File").icon("settings"),
				run("file.add", "Add", "File").icon("add"));
		open();
		final CommandList list = this.ui.find(CommandList.class);
		this.ui.type("s").frame();
		this.ui.type("e").frame();
		this.ui.type("t").frame();
		this.ui.press("backspace").press("backspace").frame();
		assertEquals(1, list.getAtlasRequests(), "the atlas is made once, not for each set of hits");
	}
}
