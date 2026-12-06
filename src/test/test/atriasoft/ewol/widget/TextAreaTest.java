/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ScrollableWidget;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TextArea;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The text area: typing, line breaks, the wrap at the words, Up and Down keeping their column through the wrapped
 * lines, Home and End of the line on the screen, the selection by keys and by the mouse, the clipboard, the cursor kept
 * in view, the placeholder and its translation, read only, CHANGE for the user only, and a big text that stays fast.
 */
class TextAreaTest {
	private static final String SENTENCE = "The quick brown fox jumps over the lazy dog and runs far away into the dark "
			+ "forest where nobody can find it again before the night falls on the hills";

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	/** A window with the area (200 px wide unless the test sizes it) and a button after it (the next tab stop). */
	private static HeadlessUi show(final TextArea area) {
		return HeadlessUi.show(() -> Window.create("Notes").size(500, 400)
				.content(Column.of(area, Button.create("Other"), TextField.create())));
	}

	private static HeadlessUi showFocused(final TextArea area) {
		final HeadlessUi ui = show(area);
		ui.click(area);
		assertSame(area, ui.getFocusedWidget());
		return ui;
	}

	private static void pointer(final Vector2f point, final KeyStatus status) {
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 1, point, status);
	}

	/** Quick clicks of the left button at a point of the window (2 a double click, 3 a triple). */
	private static void clickAt(final HeadlessUi ui, final Vector2f point, final int count) {
		for (int iii = 0; iii < count; iii++) {
			pointer(point, KeyStatus.down);
			pointer(point, KeyStatus.up);
		}
		Ewol.getContext().resetIOEvent();
		ui.frame();
	}

	private static int caretLine(final TextArea area) {
		return TestAccess.textAreaCaretLine(area);
	}

	private static int lineCount(final TextArea area) {
		return TestAccess.textAreaLineCount(area);
	}

	/** The position the line on the screen starts at. */
	private static int lineStart(final TextArea area, final int line) {
		int pos = 0;
		for (int iii = 0; iii < line; iii++) {
			final String text = TestAccess.textAreaLine(area, iii);
			pos += text.length();
			if (area.getText().length() > pos && area.getText().charAt(pos) == '\n') {
				pos++;
			}
		}
		return pos;
	}

	private static float scrollY(final TextArea area) {
		return TestAccess.scrollOrigin(TestAccess.textAreaView(area)).y();
	}

	@Test
	void typingAndEnterMakeLines() {
		final TextArea area = TextArea.create().width(300);
		final HeadlessUi ui = showFocused(area);
		ui.type("first\nsecond");
		assertEquals("first\nsecond", area.getText());
		assertEquals(2, lineCount(area));
		assertEquals(1, caretLine(area));
		ui.press("backspace").press("ctrl+backspace");
		assertEquals("first\n", area.getText());
		ui.press("backspace");
		assertEquals("first", area.getText());
		ui.press("home").press("delete");
		assertEquals("irst", area.getText());
	}

	@Test
	void changeIsTheUsersOnly() {
		final List<String> changes = new ArrayList<>();
		final TextArea area = TextArea.create().text("abc").onChange(changes::add);
		final HeadlessUi ui = showFocused(area);
		area.setText("hello");
		area.select(0, 2);
		area.setPlaceholder("Notes");
		area.setRows(3);
		ui.frame();
		assertTrue(changes.isEmpty(), "a setter emits nothing");
		ui.press("ctrl+end").type("!");
		ui.press("enter");
		assertEquals(List.of("hello!", "hello!\n"), changes);
		ui.press("left").press("right");
		assertEquals(2, changes.size(), "a move changes nothing");
	}

	@Test
	void aLongParagraphWrapsAtTheWords() {
		final TextArea area = TextArea.create().text(SENTENCE).width(200);
		final HeadlessUi ui = show(area);
		ui.frame();
		final int lines = lineCount(area);
		assertTrue(lines > 2, "wrapped in " + lines + " lines");
		final StringBuilder joined = new StringBuilder();
		for (int iii = 0; iii < lines; iii++) {
			final String line = TestAccess.textAreaLine(area, iii);
			assertFalse(line.startsWith(" "), "a line starts at a word: [" + line + "]");
			if (iii + 1 < lines) {
				assertTrue(line.endsWith(" "), "a line ends after its last word: [" + line + "]");
			}
			joined.append(line);
		}
		assertEquals(SENTENCE, joined.toString());
		// a word longer than the line is cut
		area.setText("x".repeat(300));
		ui.frame();
		assertTrue(lineCount(area) > 2);
		// wider: fewer lines, the text is the same
		area.setText(SENTENCE);
		area.setWidth(400);
		ui.frame();
		assertTrue(lineCount(area) < lines, lineCount(area) + " < " + lines);
	}

	@Test
	void withoutWrapALineScrollsSideways() {
		final TextArea area = TextArea.create().text(SENTENCE + "\nshort").wrap(false).width(200);
		final HeadlessUi ui = showFocused(area);
		assertEquals(2, lineCount(area));
		ui.press("ctrl+home").press("end");
		assertEquals(SENTENCE.length(), area.getCaretPosition());
		assertTrue(TestAccess.scrollOrigin(TestAccess.textAreaView(area)).x() > 0.0f, "scrolled to the end of the line");
		ui.press("home");
		assertEquals(0.0f, TestAccess.scrollOrigin(TestAccess.textAreaView(area)).x());
		area.setWrap(true);
		ui.frame();
		assertTrue(lineCount(area) > 2);
	}

	@Test
	void upAndDownKeepTheirColumn() {
		final TextArea area = TextArea.create().text("abcdefghij\nab\nabcdefghij").width(300);
		final HeadlessUi ui = showFocused(area);
		area.select(8, 8);
		ui.press("down");
		assertEquals(13, area.getCaretPosition(), "the end of the short line");
		ui.press("down");
		assertEquals(22, area.getCaretPosition(), "the column comes back after the short line");
		ui.press("up").press("up");
		assertEquals(8, area.getCaretPosition());
		ui.press("up");
		assertEquals(0, area.getCaretPosition(), "Up on the first line goes to the start");
		ui.press("ctrl+end").press("down");
		assertEquals(area.getText().length(), area.getCaretPosition());
	}

	@Test
	void upAndDownGoThroughTheWrappedLines() {
		final TextArea area = TextArea.create().text(SENTENCE).width(200);
		final HeadlessUi ui = showFocused(area);
		area.select(3, 3);
		ui.frame();
		assertEquals(0, caretLine(area));
		ui.press("down");
		assertEquals(1, caretLine(area));
		final int second = lineStart(area, 1);
		assertTrue(area.getCaretPosition() > second && area.getCaretPosition() < second + 8,
				"near the start of the second line: " + area.getCaretPosition());
		ui.press("down").press("up").press("up");
		assertEquals(3, area.getCaretPosition());
	}

	@Test
	void homeAndEndAreThoseOfTheLineOnTheScreen() {
		final TextArea area = TextArea.create().text(SENTENCE).width(200);
		final HeadlessUi ui = showFocused(area);
		final int second = lineStart(area, 1);
		final int third = lineStart(area, 2);
		area.select(second + 2, second + 2);
		ui.press("home");
		assertEquals(second, area.getCaretPosition());
		assertEquals(1, caretLine(area));
		ui.press("end");
		assertEquals(third - 1, area.getCaretPosition(), "before the space the line wraps at");
		assertEquals(1, caretLine(area));
		ui.press("shift+home");
		assertEquals(TestAccess.textAreaLine(area, 1).trim(), area.getSelectedText());
		ui.press("ctrl+end");
		assertEquals(SENTENCE.length(), area.getCaretPosition());
		ui.press("ctrl+shift+home");
		assertEquals(SENTENCE, area.getSelectedText());
	}

	@Test
	void theKeysSelect() {
		final TextArea area = TextArea.create().text("hello world\nsecond line");
		final HeadlessUi ui = showFocused(area);
		ui.press("ctrl+home").press("shift+right").press("shift+right");
		assertEquals("he", area.getSelectedText());
		ui.press("ctrl+shift+right");
		assertEquals("hello", area.getSelectedText());
		ui.press("shift+down");
		// the nearest position under the end of "hello" (the font is proportional)
		assertTrue(area.getSelectedText().startsWith("hello world\nsec"), area.getSelectedText());
		assertEquals(1, caretLine(area));
		ui.press("right");
		assertEquals("", area.getSelectedText(), "an arrow ends the selection");
		ui.press("ctrl+a");
		assertEquals(area.getText(), area.getSelectedText());
		ui.type("new");
		assertEquals("new", area.getText());
	}

	@Test
	void theClipboardKeepsTheLines() {
		final TextArea area = TextArea.create().text("one\ntwo");
		final HeadlessUi ui = showFocused(area);
		ui.press("ctrl+a").press("ctrl+c").press("ctrl+end").press("enter").press("ctrl+v");
		assertEquals("one\ntwo\none\ntwo", area.getText());
		area.select(0, 4);
		ui.press("ctrl+x");
		assertEquals("two\none\ntwo", area.getText());
		ui.press("ctrl+end").press("ctrl+v");
		assertEquals("two\none\ntwoone\n", area.getText());
	}

	@Test
	void theMouseSelects() {
		final TextArea area = TextArea.create().text("alpha beta gamma\nsecond paragraph here").width(300);
		final HeadlessUi ui = showFocused(area);
		clickAt(ui, TestAccess.textAreaPoint(area, 8), 1);
		assertEquals(8, area.getCaretPosition());
		clickAt(ui, TestAccess.textAreaPoint(area, 8), 2);
		assertEquals("beta", area.getSelectedText());
		clickAt(ui, TestAccess.textAreaPoint(area, 20), 3);
		assertEquals("second paragraph here", area.getSelectedText());
		// a drag from "beta" to "second"
		pointer(TestAccess.textAreaPoint(area, 6), KeyStatus.down);
		pointer(TestAccess.textAreaPoint(area, 12), KeyStatus.move);
		pointer(TestAccess.textAreaPoint(area, 23), KeyStatus.move);
		pointer(TestAccess.textAreaPoint(area, 23), KeyStatus.up);
		Ewol.getContext().resetIOEvent();
		ui.frame();
		assertEquals("beta gamma\nsecond", area.getSelectedText());
	}

	@Test
	void theCursorStaysInView() {
		final StringBuilder text = new StringBuilder();
		for (int iii = 0; iii < 100; iii++) {
			text.append("line ").append(iii).append('\n');
		}
		final TextArea area = TextArea.create().text(text.toString()).rows(5);
		final HeadlessUi ui = showFocused(area);
		assertEquals(0.0f, scrollY(area));
		ui.press("ctrl+end");
		assertTrue(scrollY(area) > 0.0f);
		int[] visible = TestAccess.textAreaVisible(area);
		assertTrue(caretLine(area) >= visible[0] && caretLine(area) < visible[0] + visible[1] + 1,
				"line " + caretLine(area) + " in " + visible[0] + "+" + visible[1]);
		ui.press("ctrl+home");
		assertEquals(0.0f, scrollY(area));
		ui.press("pagedown");
		visible = TestAccess.textAreaVisible(area);
		assertEquals(visible[1], caretLine(area), "Page Down moves by a view");
		assertTrue(visible[0] > 0);
		// the wheel scrolls without moving the cursor
		final int caret = area.getCaretPosition();
		final float before = scrollY(area);
		final Vector2f center = area.getOrigin().add(area.getSize().multiply(0.5f));
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 4, center, KeyStatus.down);
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 4, center, KeyStatus.up);
		ui.frame();
		assertTrue(scrollY(area) > before, "the wheel scrolls down");
		assertEquals(caret, area.getCaretPosition());
	}

	@Test
	void aDragPastTheBottomScrolls() {
		final StringBuilder text = new StringBuilder();
		for (int iii = 0; iii < 50; iii++) {
			text.append("line ").append(iii).append('\n');
		}
		final TextArea area = TextArea.create().text(text.toString()).rows(4);
		final HeadlessUi ui = showFocused(area);
		pointer(TestAccess.textAreaPoint(area, 2), KeyStatus.down);
		final Vector2f below = new Vector2f(area.getOrigin().x() + 20, area.getOrigin().y() - 30);
		pointer(below, KeyStatus.move);
		ui.frame();
		pointer(below, KeyStatus.move);
		ui.frame();
		pointer(below, KeyStatus.up);
		Ewol.getContext().resetIOEvent();
		ui.frame();
		assertTrue(scrollY(area) > 0.0f, "scrolled down");
		assertTrue(area.getSelectedText().startsWith("ne 0\nline 1"), area.getSelectedText());
	}

	@Test
	void thePlaceholderShowsWhileEmptyAndIsTranslated() {
		final TextArea area = TextArea.create().placeholder("_T{ewol.common.cancel}");
		final HeadlessUi ui = show(area);
		ui.frame();
		assertEquals("Cancel", TestAccess.textAreaPlaceholderShown(area));
		ETranslate.setLanguage("FR");
		ui.frame();
		assertEquals("Annuler", TestAccess.textAreaPlaceholderShown(area));
		area.setText("x");
		ui.frame();
		assertNull(TestAccess.textAreaPlaceholderShown(area));
	}

	@Test
	void readOnlyMovesSelectsAndCopiesOnly() {
		final List<String> changes = new ArrayList<>();
		final TextArea area = TextArea.create().text("fixed\ntext").readOnly(true).onChange(changes::add);
		final HeadlessUi ui = showFocused(area);
		ui.type("abc\n").press("backspace").press("delete");
		assertEquals("fixed\ntext", area.getText());
		ui.press("ctrl+home").press("shift+end").press("ctrl+x");
		assertEquals("fixed", area.getSelectedText());
		assertEquals("fixed\ntext", area.getText(), "a cut copies only");
		area.setReadOnly(false);
		ui.press("ctrl+end").press("ctrl+v");
		assertEquals("fixed\ntextfixed", area.getText());
		assertEquals(List.of("fixed\ntextfixed"), changes);
	}

	@Test
	void tabMovesTheFocusAndEscapeKeepsTheText() {
		final TextArea area = TextArea.create().text("keep");
		final HeadlessUi ui = showFocused(area);
		ui.press("escape");
		assertEquals("keep", area.getText());
		ui.press("tab");
		assertEquals("keep", area.getText(), "Tab types nothing");
		assertSame(ui.button("Other"), ui.getFocusedWidget());
		ui.press("shift+tab");
		assertSame(area, ui.getFocusedWidget());
	}

	@Test
	void insertsTabsTypesATabAndLeavesByShiftTabOrEscapeThenTab() {
		final List<String> changes = new ArrayList<>();
		final TextArea area = TextArea.create().text("ab").insertsTabs(true).onChange(changes::add);
		final HeadlessUi ui = showFocused(area);
		ui.press("ctrl+end").press("tab");
		assertEquals("ab\t", area.getText(), "Tab inserts a tab");
		assertSame(area, ui.getFocusedWidget());
		assertEquals(List.of("ab\t"), changes);
		// over a selection: the tab takes its place
		area.select(0, 2);
		ui.press("tab");
		assertEquals("\t\t", area.getText());
		// Escape, then Tab: the way out, nothing typed
		ui.press("escape").press("tab");
		assertEquals("\t\t", area.getText());
		assertSame(ui.button("Other"), ui.getFocusedWidget(), "Escape then Tab goes to the next widget");
		// back by Shift+Tab, which never types
		ui.press("shift+tab");
		assertSame(area, ui.getFocusedWidget());
		ui.press("shift+tab");
		assertEquals("\t\t", area.getText());
		assertTrue(ui.getFocusedWidget() != area, "Shift+Tab goes to the widget before");
		// Escape then another key: Tab types again
		area.requestFocus();
		ui.press("ctrl+end").press("escape").press("x").press("tab");
		assertEquals("\t\tx\t", area.getText());
		assertSame(area, ui.getFocusedWidget());
	}

	@Test
	void escapeThatClosesAPopoverStillLetsTabOut() {
		final TextArea area = TextArea.create().text("ab").insertsTabs(true);
		final HeadlessUi ui = showFocused(area);
		final Popover popover = Popover.create().content(Label.create("A popover")).anchor(new Vector2f(100, 100));
		popover.show();
		ui.frame();
		assertTrue(popover.isShowing());
		// the window takes Escape to close the popover: the area never sees it, and still lets the next Tab out
		ui.press("escape");
		assertFalse(popover.isShowing(), "Escape closes the popover");
		assertSame(area, ui.getFocusedWidget());
		ui.press("tab");
		assertEquals("ab", area.getText(), "nothing typed");
		assertSame(ui.button("Other"), ui.getFocusedWidget(), "Escape then Tab leaves the area");
	}

	@Test
	void anEscapeIsForgottenOnAClickOrAFocusChange() {
		final TextArea area = TextArea.create().text("ab").insertsTabs(true);
		final HeadlessUi ui = showFocused(area);
		// Escape, then a click in the area: Tab types again
		ui.press("ctrl+end").press("escape");
		ui.click(area);
		ui.press("ctrl+end").press("tab");
		assertEquals("ab\t", area.getText(), "a click forgets the Escape");
		assertSame(area, ui.getFocusedWidget());
		// Escape, then the focus goes away and comes back (not by Tab): Tab types again
		ui.press("escape");
		ui.button("Other").requestFocus();
		area.requestFocus();
		ui.press("ctrl+end").press("tab");
		assertEquals("ab\t\t", area.getText(), "a focus change forgets the Escape");
		assertSame(area, ui.getFocusedWidget());
	}

	@Test
	void aPastedTabIsKeptOnlyWithInsertsTabs() {
		final TextArea area = TextArea.create().text("a\tb");
		final HeadlessUi ui = showFocused(area);
		ui.press("ctrl+a").press("ctrl+c").press("ctrl+end").press("ctrl+v");
		assertEquals("a\tba    b", area.getText(), "without the option a tab pasted becomes four spaces");
		ui.press("tab");
		assertSame(ui.button("Other"), ui.getFocusedWidget(), "without the option Tab leaves");
		area.setInsertsTabs(true);
		area.setText("a\tb");
		area.requestFocus();
		ui.press("ctrl+a").press("ctrl+c").press("ctrl+end").press("ctrl+v");
		assertEquals("a\tba\tb", area.getText(), "with the option the tab is kept");
	}

	@Test
	void aTabGoesToTheNextTabStopEveryFourSpaces() {
		final TextArea area = TextArea.create().text("\tX\ni\tX\n    \tX\n    X\n        X").wrap(false).width(400);
		final HeadlessUi ui = show(area);
		ui.frame();
		final float four = TestAccess.textAreaPoint(area, lineStart(area, 3) + 4).x();
		final float eight = TestAccess.textAreaPoint(area, lineStart(area, 4) + 8).x();
		assertEquals(four, TestAccess.textAreaPoint(area, 1).x(), 0.01f, "a tab at the start: to the first stop");
		assertEquals(four, TestAccess.textAreaPoint(area, lineStart(area, 1) + 2).x(), 0.01f, "after a letter");
		assertEquals(eight, TestAccess.textAreaPoint(area, lineStart(area, 2) + 5).x(), 0.01f,
				"a stop the text reaches exactly is passed: the next one");
	}

	@Test
	void ctrlEnterSubmitsAndMaxLengthLimits() {
		final List<String> submitted = new ArrayList<>();
		final TextArea area = TextArea.create().maxLength(5).onSubmit(submitted::add);
		final HeadlessUi ui = showFocused(area);
		ui.type("ab\ncdefg");
		assertEquals("ab\ncd", area.getText());
		ui.press("ctrl+enter");
		assertEquals(List.of("ab\ncd"), submitted);
		assertEquals("ab\ncd", area.getText(), "Ctrl+Enter breaks no line");
	}

	@Test
	void theInvalidStateAndTheRows() {
		final TextArea area = TextArea.create().invalid(true).rows(2);
		final TextArea taller = TextArea.create().rows(8);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Rows").size(500, 600).content(Column.of(area, taller)));
		ui.frame();
		assertTrue(area.isInvalid());
		assertTrue(taller.getSize().y() > area.getSize().y() * 2.0f, taller.getSize().y() + " > 2 * " + area.getSize().y());
	}

	@Test
	void aBigTextStaysFast() {
		final StringBuilder text = new StringBuilder();
		for (int iii = 0; iii < 10_000; iii++) {
			text.append("Line ").append(iii).append(" of a long text that wraps once or twice in a narrow area.\n");
		}
		final TextArea area = TextArea.create().text(text.toString()).width(250).rows(8);
		final HeadlessUi ui = showFocused(area);
		assertTrue(lineCount(area) > 10_000, lineCount(area) + " lines");
		int[] visible = TestAccess.textAreaVisible(area);
		assertTrue(visible[2] <= visible[1] + 2, "drew " + visible[2] + " lines of " + visible[1] + " visible");
		ui.press("ctrl+end");
		visible = TestAccess.textAreaVisible(area);
		assertTrue(visible[0] > 10_000, "scrolled to the end: " + visible[0]);
		assertTrue(visible[2] <= visible[1] + 2);
		area.select(50_000, 50_000);
		ui.frame();
		// a key wraps its paragraph again, not the text
		final int wrappedBefore = TestAccess.textAreaParagraphsWrapped(area);
		ui.type("x");
		assertEquals(wrappedBefore + 1, TestAccess.textAreaParagraphsWrapped(area));
		// a key costs little (the frame drawn included): measured after a warm-up
		ui.type("warmup");
		final long start = System.nanoTime();
		final int keys = 20;
		for (int iii = 0; iii < keys; iii++) {
			ui.type("y");
		}
		final long perKey = (System.nanoTime() - start) / keys;
		assertTrue(perKey < 20_000_000L, "a key took " + perKey / 1000 + " µs");
		// a new width wraps again; a frame with nothing new wraps nothing
		ui.frame();
		final int wrapped = TestAccess.textAreaParagraphsWrapped(area);
		ui.frame().frame();
		assertEquals(wrapped, TestAccess.textAreaParagraphsWrapped(area));
	}

	/** A text of numbered lines ("line 0\nline 1\n..."). */
	private static String numberedLines(final int count, final String suffix) {
		final StringBuilder text = new StringBuilder();
		for (int iii = 0; iii < count; iii++) {
			text.append("line ").append(iii).append(suffix).append('\n');
		}
		return text.toString();
	}

	@Test
	void aClickNearTheScrollbarPlacesTheCursor() {
		final TextArea area = TextArea.create().text(numberedLines(100, "")).rows(5).width(300);
		final HeadlessUi ui = showFocused(area);
		ui.press("ctrl+home");
		final ScrollableWidget view = TestAccess.textAreaView(area);
		final float right = view.getOrigin().x() + view.getSize().x();
		// 12 px from the right edge: left of the drawn bar, inside its old grab zone
		clickAt(ui, new Vector2f(right - 12.0f, TestAccess.textAreaPoint(area, lineStart(area, 2)).y()), 1);
		assertEquals(2, caretLine(area), "the click went to the text, not to the scrollbar");
		assertEquals(0.0f, scrollY(area), "nothing scrolled");
		// on the drawn bar the click still grabs it
		final int caret = area.getCaretPosition();
		clickAt(ui, new Vector2f(right - 3.0f, TestAccess.textAreaPoint(area, lineStart(area, 2)).y()), 1);
		assertEquals(caret, area.getCaretPosition(), "a click on the bar moves no cursor");
	}

	@Test
	void aClickOverTheBottomBarStripPlacesTheCursor() {
		final TextArea area = TextArea.create().text(numberedLines(5, " " + SENTENCE + SENTENCE)).wrap(false).rows(5)
				.width(300);
		final HeadlessUi ui = showFocused(area);
		ui.press("ctrl+home");
		assertEquals(0, caretLine(area));
		final ScrollableWidget view = TestAccess.textAreaView(area);
		final float x = TestAccess.textAreaPoint(area, 0).x() + 5.0f;
		// 12 px above the bottom edge: above the drawn bar, inside its old grab zone
		clickAt(ui, new Vector2f(x, view.getOrigin().y() + 12.0f), 1);
		assertTrue(caretLine(area) > 0, "the click went to a line of the bottom, not to the scrollbar");
		assertEquals(0.0f, TestAccess.scrollOrigin(view).x(), "nothing scrolled");
	}

	private static void assertValidUtf16(final String text) {
		for (int iii = 0; iii < text.length(); iii++) {
			final char cur = text.charAt(iii);
			if (Character.isHighSurrogate(cur)) {
				assertTrue(iii + 1 < text.length() && Character.isLowSurrogate(text.charAt(iii + 1)),
						"a lone high surrogate at " + iii + " in [" + text + "]");
				iii++;
			} else {
				assertFalse(Character.isLowSurrogate(cur), "a lone low surrogate at " + iii + " in [" + text + "]");
			}
		}
	}

	@Test
	void anEmojiIsNeverCutInTwo() {
		final String emoji = "😀";
		final TextArea area = TextArea.create().text("a" + emoji + "b").width(300);
		final HeadlessUi ui = showFocused(area);
		// a click on the emoji, then a key (the headless font gives the emoji no width)
		final Vector2f before = TestAccess.textAreaPoint(area, 1);
		final Vector2f after = TestAccess.textAreaPoint(area, 3);
		clickAt(ui, new Vector2f(before.x() + (after.x() - before.x()) * 0.75f, before.y()), 1);
		final int caret = area.getCaretPosition();
		assertTrue(caret == 1 || caret == 3, "the cursor stands beside the emoji, not inside: " + caret);
		ui.type("x");
		assertValidUtf16(area.getText());
		assertEquals(5, area.getText().length());
		// a font that draws the emoji, each half 10 px wide: the right half of the emoji lands after it
		final String text = "a" + emoji + "b";
		assertEquals(3, TestAccess.textAreaOffsetAt(text, 10.0f, 25.0f), "the right half of the emoji");
		assertEquals(1, TestAccess.textAreaOffsetAt(text, 10.0f, 15.0f), "its left half");
		assertEquals(3, TestAccess.textAreaOffsetAt(text, 10.0f, 21.0f), "its middle, just past");
		// a line of emoji wraps between them, never inside one
		final List<String> lines = TestAccess.textAreaWrappedLines(emoji.repeat(20), 10.0f, 50.0f);
		assertTrue(lines.size() > 1, lines.size() + " lines");
		for (final String line : lines) {
			assertValidUtf16(line);
		}
		// 45 px: the char after 40 px is the low half of an emoji
		final List<String> odd = TestAccess.textAreaWrappedLines("a" + emoji.repeat(20), 10.0f, 45.0f);
		assertTrue(odd.size() > 1, odd.size() + " lines");
		for (final String line : odd) {
			assertValidUtf16(line);
		}
	}

	@Test
	void theWindowsOtherShortcutsRunFromTheArea() {
		final List<String> ran = new ArrayList<>();
		final TextArea area = TextArea.create().text("text");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Shortcuts").size(500, 400)
				.content(Column.of(area, Button.create("Other"))).shortcut("ctrl+w", () -> ran.add("close"))
				.shortcut("ctrl+shift+a", () -> ran.add("all")).shortcut("ctrl+v", () -> ran.add("paste")));
		ui.click(area);
		assertSame(area, ui.getFocusedWidget());
		ui.press("ctrl+w").press("ctrl+shift+a").press("ctrl+v");
		assertEquals(List.of("close", "all"), ran, "the area keeps Ctrl+V only");
	}

	@Test
	void changeOnlyWhenTheTextChanges() {
		final List<String> changes = new ArrayList<>();
		final TextArea area = TextArea.create().text("abc").onChange(changes::add);
		final HeadlessUi ui = showFocused(area);
		ui.press("ctrl+a").press("ctrl+c").press("ctrl+v");
		assertEquals("abc", area.getText());
		area.select(1, 2);
		ui.type("b");
		assertEquals("abc", area.getText());
		assertTrue(changes.isEmpty(), "the same text: no CHANGE " + changes);
		ui.type("x");
		assertEquals(List.of("abxc"), changes);
	}

	@Test
	void aSelectionFromTheNextLinePaintsNothingOnAWrappedLine() {
		final TextArea area = TextArea.create().text(SENTENCE).width(200);
		final HeadlessUi ui = show(area);
		ui.frame();
		assertTrue(lineCount(area) > 2);
		final int second = lineStart(area, 1);
		area.select(second, second + 3);
		assertNull(TestAccess.textAreaSelectionOnLine(area, 0), "nothing painted on the line above");
		assertTrue(TestAccess.textAreaSelectionOnLine(area, 1) != null);
		// one more character before: the end of the line above is selected
		area.select(second - 1, second + 3);
		assertTrue(TestAccess.textAreaSelectionOnLine(area, 0) != null);
		// a paragraph end taken by the selection paints its break
		area.setText("ab\ncd");
		area.select(1, 4);
		final float[] first = TestAccess.textAreaSelectionOnLine(area, 0);
		assertTrue(first != null && first[1] > first[0]);
	}

	@Test
	void selectAllForgetsTheColumnOfUpAndDown() {
		final TextArea area = TextArea.create().text("0123456789\nabcdefghijklmnopqrstuvwxyz\nlast line of the text")
				.width(400);
		final HeadlessUi ui = showFocused(area);
		ui.press("ctrl+home").press("right").press("right").press("down");
		assertEquals(1, caretLine(area));
		ui.press("ctrl+a").press("up");
		assertEquals(1, caretLine(area));
		assertTrue(area.getCaretPosition() > lineStart(area, 1) + 8,
				"Up went from the end of the text, not from the old column: " + area.getCaretPosition());
	}

	@Test
	void anOwnStyleRestylesTheText() {
		ThemeManager.defineStyle("MyArea", StyleDefinition.create().extend("TextArea").set("font-size", 40));
		try {
			final TextArea plain = TextArea.create().text("plain");
			final TextArea mine = TextArea.create().text("mine").style("MyArea");
			final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Styles").size(500, 600)
					.content(Column.of(plain, mine)));
			ui.frame();
			assertSame(mine.getStyle(), TestAccess.textAreaView(mine).getStyle());
			assertTrue(TestAccess.textAreaLineHeight(mine) > TestAccess.textAreaLineHeight(plain) * 1.5f,
					TestAccess.textAreaLineHeight(mine) + " > 1.5 * " + TestAccess.textAreaLineHeight(plain));
		} finally {
			ThemeManager.removeStyle("MyArea");
		}
	}
}
