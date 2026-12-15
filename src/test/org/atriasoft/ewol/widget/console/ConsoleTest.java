package org.atriasoft.ewol.widget.console;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.internal.AppClipboard;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The console: threads, the bound, history, completion, sticking to the bottom, words, built-in commands, drop-down. */
class ConsoleTest {
	private Console console;
	private HeadlessUi ui;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
	}

	private void start() {
		this.console = Console.create();
		this.ui = HeadlessUi.show(() -> Window.create("Console").size(900, 600).content(this.console)).frame();
		this.console.focusInput();
		this.ui.frame();
	}

	private List<String> texts() {
		final List<String> texts = new ArrayList<>();
		for (final ConsoleLine line : this.console.lines()) {
			texts.add(line.text());
		}
		return texts;
	}

	private ConsoleLine last() {
		final List<ConsoleLine> lines = this.console.lines();
		return lines.get(lines.size() - 1);
	}

	@Test
	void aLogFromAnotherThreadLands() throws InterruptedException {
		start();
		final Thread thread = new Thread(() -> this.console.warn("from afar"));
		thread.start();
		thread.join();
		assertEquals(1, this.console.pending(), "queued, not taken by the thread that logged");
		this.ui.frame();
		assertEquals(0, this.console.pending(), "a frame takes it (Ewol.runLater)");
		assertEquals(List.of("from afar"), texts());
		assertEquals(ConsoleLevel.WARN, last().level());
	}

	@Test
	void aFloodOfLinesIsBoundedAndSaysHowManyWereDropped() throws InterruptedException {
		start();
		this.console.maxLines(50);
		final Thread thread = new Thread(() -> {
			for (int iii = 0; iii < 20000; iii++) {
				this.console.info("flood " + iii);
			}
		});
		thread.start();
		thread.join();
		assertTrue(this.console.pending() <= 49, "the queue is bounded: " + this.console.pending());
		this.ui.frame();
		assertEquals(0, this.console.pending());
		final List<String> texts = texts();
		assertTrue(texts.size() <= 50, "the log is bounded: " + texts.size());
		assertEquals("flood 19999", texts.get(texts.size() - 1), "the newest line stays");
		assertTrue(texts.get(0).endsWith("dropped (too many too fast)"), texts.get(0));
	}

	@Test
	void theLogIsBoundedAndTheOldestLinesGo() {
		start();
		this.console.maxLines(5);
		for (int iii = 0; iii < 12; iii++) {
			this.console.info("line " + iii);
			this.ui.frame();
		}
		assertEquals(List.of("line 7", "line 8", "line 9", "line 10", "line 11"), texts());
	}

	@Test
	void theDefaultBoundIsAThousandLines() {
		start();
		assertEquals(1000, this.console.getMaxLines());
		for (int iii = 0; iii < 1100; iii++) {
			this.console.debug("n" + iii);
		}
		assertEquals(1000, this.console.lines().size());
	}

	@Test
	void enterEchoesTheLineAndRunsTheCommand() {
		start();
		final List<String> seen = new ArrayList<>();
		this.console.command("say", "says", call -> seen.add(String.join("|", call.args())));
		this.ui.type("say a b").press("enter").frame();
		assertEquals(List.of("a|b"), seen);
		assertEquals(new ConsoleLine(ConsoleLevel.INPUT, "say a b"), this.console.lines().get(0));
		assertEquals("", this.console.getInput());
	}

	@Test
	void quotedWordsStayWhole() {
		start();
		final List<List<String>> seen = new ArrayList<>();
		this.console.command("say", "says", call -> seen.add(call.args()));
		this.ui.type("say \"hello big world\" end").press("enter").frame();
		assertEquals(List.of(List.of("hello big world", "end")), seen);
	}

	@Test
	void historyBrowsesWithUpAndDownAndKeepsTheDraft() {
		start();
		this.console.command("a", "", call -> { });
		this.ui.type("a one").press("enter").type("a two").press("enter").type("a two").press("enter").frame();
		assertEquals(List.of("a one", "a two"), this.console.history(), "no duplicate in a row");
		this.ui.type("draft").press("up").frame();
		assertEquals("a two", this.console.getInput());
		this.ui.press("up").frame();
		assertEquals("a one", this.console.getInput());
		this.ui.press("down").press("down").frame();
		assertEquals("draft", this.console.getInput(), "the draft comes back");
	}

	@Test
	void theHistoryIsBoundedAndSettable() {
		start();
		final List<String> many = new ArrayList<>();
		for (int iii = 0; iii < 150; iii++) {
			many.add("c" + iii);
		}
		this.console.setHistory(many);
		assertEquals(100, this.console.history().size());
		assertEquals("c50", this.console.history().get(0));
	}

	@Test
	void tabCompletesACommandName() {
		start();
		this.console.command("theme", "", call -> { });
		this.ui.type("th").press("tab").frame();
		assertEquals("theme ", this.console.getInput());
	}

	@Test
	void tabCompletesTheArgumentsAndListsOnTheSecondTab() {
		start();
		this.console.command("page", "", call -> { }, words -> List.of("alpha", "alpine", "beta"));
		this.ui.type("page a").press("tab").frame();
		assertEquals("page alp", this.console.getInput(), "the common prefix");
		this.ui.press("tab").frame();
		assertEquals("page alp", this.console.getInput());
		assertEquals("alpha  alpine", last().text(), "the second Tab lists the candidates");
		this.ui.type("h").press("tab").frame();
		assertEquals("page alpha ", this.console.getInput(), "one candidate completes");
	}

	@Test
	void theLogSticksToTheBottomUntilTheUserScrollsUp() {
		start();
		for (int iii = 0; iii < 200; iii++) {
			this.console.info("l" + iii);
		}
		this.ui.frame().frame();
		assertTrue(this.console.isSticking());
		this.ui.press("pageup").frame();
		assertFalse(this.console.isSticking(), "scrolled up");
		this.console.info("later");
		this.ui.frame();
		assertFalse(this.console.isSticking());
		assertTrue(this.console.unreadLines() >= 1);
		this.console.scrollToBottom();
		this.ui.frame();
		assertTrue(this.console.isSticking());
		assertEquals(0, this.console.unreadLines());
	}

	@Test
	void helpListsTheCommandsOrExplainsOne() {
		start();
		this.console.command("zap", "Zaps it", call -> { });
		this.ui.type("help").press("enter").frame();
		final List<String> all = texts();
		assertTrue(all.contains("  zap - Zaps it"), all.toString());
		assertTrue(all.stream().anyMatch(text -> text.startsWith("  clear - ")), all.toString());
		this.ui.type("help zap").press("enter").frame();
		assertEquals("zap - Zaps it", last().text());
	}

	@Test
	void anUnknownCommandAlwaysPrintsAnErrorAndOnInputOnlyObserves() {
		start();
		final List<String> heard = new ArrayList<>();
		this.console.onInput(heard::add);
		this.ui.type("nope").press("enter").frame();
		assertEquals(ConsoleLevel.ERROR, last().level());
		assertTrue(last().text().contains("nope"), last().text());
		assertEquals(List.of("nope"), heard, "the listener saw the line");
	}

	@Test
	void theFallbackTakesTheLinesThatAreNoCommand() {
		start();
		final List<String> taken = new ArrayList<>();
		this.console.fallback(call -> taken.add(call.name() + ":" + call.args()));
		this.ui.type("other a b").press("enter").frame();
		assertEquals(List.of("other:[a, b]"), taken);
		assertEquals(ConsoleLevel.INPUT, last().level(), "no error line: only the echo");
	}

	@Test
	void anExceptionWithoutMessageNamesItsClass() {
		start();
		this.console.command("boom", "", call -> {
			throw new IllegalStateException();
		});
		this.ui.type("boom").press("enter").frame();
		assertEquals("boom failed: IllegalStateException", last().text());
	}

	@Test
	void anApostropheInAWordIsNoQuoteAndAnUnclosedQuoteIsLiteral() {
		start();
		final List<List<String>> seen = new ArrayList<>();
		this.console.command("say", "", call -> seen.add(call.args()));
		this.ui.type("say it's fine").press("enter").type("say l'épée \"tail").press("enter")
				.type("say a \"\" b").press("enter").frame();
		assertEquals(List.of(List.of("it's", "fine"), List.of("l'épée", "\"tail"), List.of("a", "", "b")), seen);
		this.ui.type("say name \"\"").press("enter").frame();
		assertEquals(List.of("name", ""), seen.get(3), "an explicit empty word stays");
	}

	@Test
	void completionWorksWithQuotesAndSpaces() {
		start();
		this.console.command("page", "", call -> { }, words -> List.of("big cat", "big dog", "tiny"));
		this.ui.type("page ti").press("tab").frame();
		assertEquals("page tiny ", this.console.getInput());
		this.ui.press("ctrl+a").type("page \"big c").press("tab").frame();
		assertEquals("page \"big cat\" ", this.console.getInput());
	}

	@Test
	void tabWithNothingToCompleteAndShiftTabLeaveTheInput() {
		this.console = Console.create();
		final TextField next = TextField.create();
		this.ui = HeadlessUi.show(() -> Window.create("Tab").size(900, 600).content(Column.of(this.console, next))).frame();
		this.console.command("theme", "", call -> { });
		this.console.focusInput();
		this.ui.frame();
		this.ui.type("th").press("shift+tab").frame();
		assertEquals("th", this.console.getInput(), "Shift+Tab never completes");
		this.console.focusInput();
		this.ui.frame();
		this.ui.press("tab").frame();
		assertEquals("theme ", this.console.getInput(), "Tab completes");
		this.ui.press("ctrl+a").press("backspace").frame();
		this.ui.press("tab").frame();
		assertTrue(this.ui.getFocusedWidget() == next, "Tab on an empty line moves the focus: " + this.ui.getFocusedWidget());
	}

	@Test
	void ctrlCCopiesTheLogOnlyWhenTheInputHasNoSelection() {
		start();
		this.console.info("from the log");
		this.ui.frame();
		this.console.selectAll();
		AppClipboard.copy("before");
		this.ui.press("ctrl+c").frame();
		assertEquals("from the log", AppClipboard.paste());
		this.console.input("typed");
		((TextField) this.ui.getFocusedWidget()).selectAll();
		AppClipboard.copy("before");
		this.ui.press("ctrl+c").frame();
		assertEquals("typed", AppClipboard.paste(), "the selection of the input is the one copied");
	}

	@Test
	void typingInTheInputClearsTheSelectionOfTheLog() {
		start();
		this.console.info("a line");
		this.ui.frame();
		this.console.selectAll();
		assertEquals("a line", this.console.selectedText());
		this.ui.type("x").frame();
		assertEquals("", this.console.selectedText());
	}

	@Test
	void submitFromCodeKeepsTheFocusWhereItIs() {
		this.console = Console.create().command("ping", "", call -> call.print("pong"));
		final TextField outside = TextField.create();
		this.ui = HeadlessUi.show(() -> Window.create("Submit").size(900, 600).content(Column.of(this.console, outside))).frame();
		outside.requestFocus();
		this.ui.frame();
		this.console.submit("ping");
		this.ui.frame();
		assertTrue(this.ui.getFocusedWidget() == outside, "submit from code does not steal the focus");
		assertEquals("pong", last().text());
		this.console.focusInput();
		this.ui.frame();
		this.ui.type("ping").press("enter").frame();
		assertTrue(this.ui.getFocusedWidget() != outside, "the user's Enter keeps the focus on the input");
	}

	@Test
	void aLongLineWrapsOnTheWidthUnlessWrapIsOff() {
		start();
		this.console.info("short");
		this.console.info("x".repeat(1000));
		this.ui.frame();
		final int wrapped = this.console.log().rowCount();
		assertTrue(wrapped > 4, "the long line takes several rows: " + wrapped);
		assertTrue(this.console.log().drawnRows > 0 && this.console.log().drawnRows <= wrapped, "only the rows that show are drawn");
		assertEquals(2, this.console.lines().size(), "still two lines");
		this.console.wrap(false);
		this.ui.frame();
		assertEquals(2, this.console.log().rowCount(), "clipped: one row for each line");
		assertEquals(2, this.console.log().drawnRows);
		this.console.wrap(true);
		this.ui.frame();
		assertEquals(wrapped, this.console.log().rowCount());
	}

	@Test
	void theRowTableFollowsAppendsTrimsAndWidthChangesLikeAFullRebuild() {
		start();
		final ConsoleLog log = this.console.log();
		for (int iii = 0; iii < 60; iii++) {
			log.add(ConsoleLevel.INFO, ("word" + iii + " ").repeat(5 + (iii * 7) % 40));
		}
		assertArrayEquals(log.rowTableRebuilt(), log.rowTable(), "after the first lines");
		final int rowsBefore = log.rowCount();
		log.add(ConsoleLevel.INFO, "z".repeat(700));
		log.append(ConsoleLevel.INFO, "short");
		log.append(ConsoleLevel.INFO, "long ".repeat(80));
		assertArrayEquals(log.rowTableRebuilt(), log.rowTable(), "after an append");
		assertTrue(log.rowCount() > rowsBefore + 3);
		log.setMaxLines(40);
		assertArrayEquals(log.rowTableRebuilt(), log.rowTable(), "after a trim");
		log.add(ConsoleLevel.INFO, "after the trim ".repeat(30));
		assertArrayEquals(log.rowTableRebuilt(), log.rowTable(), "after an append following a trim");
		this.ui.resize(500, 600).frame();
		assertArrayEquals(log.rowTableRebuilt(), log.rowTable(), "after a narrower window");
		log.add(ConsoleLevel.INFO, "again ".repeat(60));
		assertArrayEquals(log.rowTableRebuilt(), log.rowTable(), "after an append at the new width");
		log.setWrap(false);
		assertArrayEquals(log.rowTableRebuilt(), log.rowTable(), "wrap off");
		assertEquals(log.size(), log.rowCount());
	}

	@Test
	void aConsoleWithoutWidthWrapsNothing() {
		this.console = Console.create();
		final ConsoleLog log = this.console.log();
		log.add(ConsoleLevel.INFO, "long ".repeat(50));
		log.add(ConsoleLevel.INFO, "z".repeat(300));
		assertEquals(2, log.rowCount(), "no width yet: one row for each line");
		assertArrayEquals(log.rowTableRebuilt(), log.rowTable());
	}

	/** @return the rows of {@link ConsoleLog#wrapRows} as texts */
	private static List<String> rowsOf(final String text, final int first, final int next) {
		final int[] parts = ConsoleLog.wrapRows(text, first, next);
		final List<String> out = new ArrayList<>();
		for (int iii = 0; iii < parts.length; iii += 2) {
			out.add(text.substring(parts[iii], parts[iii + 1]));
		}
		return out;
	}

	@Test
	void aLongLineWrapsOnTheSpacesAndCutsOnlyAWordLongerThanARow() {
		assertEquals(List.of("ran for much", "longer than", "planned and", "was stopped"), rowsOf("ran for much longer than planned and was stopped", 12, 11));
		assertEquals(List.of("a word", "fits"), rowsOf("a word fits", 6, 6), "a space just past the row ends it");
		assertEquals(List.of("a", "bb"), rowsOf("a     bb", 3, 3), "the spaces of the cut are dropped");
		assertEquals(List.of("abcd", "efgh", "ij x"), rowsOf("abcdefghij x", 4, 4), "a word longer than a row is cut where the row is full");
		assertEquals(List.of("  indented"), rowsOf("  indented", 20, 18), "the leading spaces of a line stay");
		assertEquals(List.of(""), rowsOf("", 5, 3));
		assertEquals(List.of("ab"), rowsOf("ab   ", 2, 2), "trailing spaces make no empty row");
	}

	@Test
	void aWrappedLineStaysOneLineForTheSelection() {
		start();
		this.console.info("first");
		this.console.info("y".repeat(700));
		this.console.info("last");
		this.ui.frame();
		this.console.selectAll();
		assertEquals("first\n" + "y".repeat(700) + "\nlast", this.console.selectedText());
	}

	@Test
	void draggingOverTheRowsSelectsTheLinesBetween() {
		start();
		// the log shows four rows: three lines fit, the first row shown is the first line
		for (int iii = 0; iii < 3; iii++) {
			this.console.info("line " + iii);
		}
		this.ui.frame();
		this.ui.drag(this.console.log().pointOfShownRow(0), this.console.log().pointOfShownRow(2)).frame();
		assertEquals("line 0\nline 1\nline 2", this.console.selectedText());
		this.ui.drag(this.console.log().pointOfShownRow(2), this.console.log().pointOfShownRow(1)).frame();
		assertEquals("line 1\nline 2", this.console.selectedText(), "upwards too");
	}

	@Test
	void clearAndCtrlLEmptyTheLog() {
		start();
		this.console.info("x");
		this.ui.frame();
		this.ui.press("ctrl+l").frame();
		assertEquals(List.of(), texts());
		this.console.info("y");
		this.ui.type("clear").press("enter").frame();
		assertEquals(List.of(), texts());
	}

	private TextField showDropDown() {
		this.console = Console.create();
		final TextField outside = TextField.create();
		this.ui = HeadlessUi.show(() -> {
			final Window window = Window.create("Drop").size(900, 600).content(outside);
			this.console.dropDown(window);
			return window;
		}).frame();
		return outside;
	}

	@Test
	void theKeyUnderEscapeOfTheFrenchKeyboardOpensItToo() {
		final TextField outside = showDropDown();
		this.ui.type("²").frame();
		assertEquals("", outside.getText(), "the key does not type");
		this.ui.waitUntil(() -> this.console.isDropDownOpen(), Duration.ofSeconds(5), "opens on the key");
	}

	@Test
	void dropDownCalledTwiceReplacesTheBindingAndRemoveDropDownFreesTheKeys() {
		final TextField outside = showDropDown();
		this.console.dropDown(this.ui.getWindow());
		this.ui.type("`").frame();
		this.ui.waitUntil(() -> this.console.isDropDownOpen(), Duration.ofSeconds(5), "opens once");
		assertFalse(this.console.isDropDownClosing(), "one binding: one toggle, not an open then a close");
		this.console.removeDropDown();
		assertFalse(this.console.isDropDownOpen(), "removing closes it");
		outside.requestFocus();
		this.ui.frame();
		this.ui.type("`").frame();
		assertFalse(this.console.isDropDownOpen(), "the key is free again");
		assertEquals("`", outside.getText(), "and types in the field");
	}

	@Test
	void aConsoleAlreadyInATreeCannotBeADropDown() {
		this.console = Console.create();
		final Window window = Window.create("In a tree").size(900, 600).content(this.console);
		assertThrows(IllegalStateException.class, () -> this.console.dropDown(window));
	}

	@Test
	void escapeSlidesTheDropDownAwayAndTheKeyTurnsAroundWhereItIs() {
		assumeTrue(ThemeManager.isAnimations(), "the slide needs the animations");
		showDropDown();
		this.ui.type("`").frame();
		this.ui.waitUntil(() -> this.console.dropDownShown() >= 1.0f, Duration.ofSeconds(5), "fully open");
		this.ui.press("escape").frame();
		assertTrue(this.console.isDropDownOpen() && this.console.isDropDownClosing(), "Escape slides, it does not cut");
		this.ui.waitUntil(() -> !this.console.isDropDownOpen(), Duration.ofSeconds(5), "closed");
		this.ui.type("`").frame();
		final float before = this.console.dropDownShown();
		this.ui.type("`").frame();
		assertTrue(this.console.isDropDownClosing(), "the key during the opening turns it around");
		assertTrue(this.console.dropDownShown() <= before + 0.5f, "from where it was, not from fully open: " + before + " "
				+ this.console.dropDownShown());
	}

	@Test
	void theDropDownKeyTogglesAndIsNeverTyped() {
		final TextField outside = showDropDown();
		// a plain key opens it while no text field has the focus (a field being typed in keeps its keys)
		this.ui.type("`").frame();
		assertEquals("", outside.getText(), "the key does not type");
		assertEquals("", this.console.getInput(), "nor in the line");
		this.ui.waitUntil(() -> this.console.isDropDownOpen(), Duration.ofSeconds(5), "the drop-down opens");
		this.ui.frame().frame();
		this.ui.type("ab").frame();
		assertEquals("ab", this.console.getInput());
		this.ui.type("`").frame();
		assertEquals("ab", this.console.getInput(), "the key is not typed in the line");
		this.ui.waitUntil(() -> !this.console.isDropDownOpen(), Duration.ofSeconds(5), "the drop-down closes");
	}
}
