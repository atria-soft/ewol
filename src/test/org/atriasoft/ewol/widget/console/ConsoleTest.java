package org.atriasoft.ewol.widget.console;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.testing.HeadlessUi;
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
	void anUnknownCommandPrintsAnErrorUnlessSomebodyListens() {
		start();
		this.ui.type("nope").press("enter").frame();
		assertEquals(ConsoleLevel.ERROR, last().level());
		assertTrue(last().text().contains("nope"), last().text());
		final List<String> heard = new ArrayList<>();
		this.console.onInput(heard::add);
		final int before = this.console.lines().size();
		this.ui.type("other").press("enter").frame();
		assertEquals(List.of("other"), heard);
		assertEquals(before + 1, this.console.lines().size(), "only the echo");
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

	@Test
	void theDropDownKeyTogglesAndIsNeverTyped() {
		this.console = Console.create();
		final TextField outside = TextField.create();
		this.ui = HeadlessUi.show(() -> {
			final Window window = Window.create("Drop").size(900, 600).content(outside);
			this.console.dropDown(window);
			return window;
		}).frame();
		// a plain key opens it while no text field has the focus (a field being typed in keeps its keys)
		this.ui.type("`").frame();
		assertEquals("", outside.getText(), "the key does not type");
		this.ui.waitUntil(() -> this.console.isDropDownOpen(), Duration.ofSeconds(5), "the drop-down opens");
		this.ui.frame().frame();
		this.ui.type("ab").frame();
		assertEquals("ab", this.console.getInput());
		this.ui.type("`").frame();
		assertEquals("ab", this.console.getInput(), "the key is not typed in the line");
		this.ui.waitUntil(() -> !this.console.isDropDownOpen(), Duration.ofSeconds(5), "the drop-down closes");
	}
}
