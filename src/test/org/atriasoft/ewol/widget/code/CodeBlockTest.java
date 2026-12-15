/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.code;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.internal.AppClipboard;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The code block: the tokenizer of each built-in language, a language of the application, the block and its keys. */
class CodeBlockTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	/** The tokens that are not plain, as "KIND:text", of a text. */
	private static List<String> tokens(final String language, final String text) {
		final String[] lines = text.split("\n", -1);
		final List<List<CodeToken>> found = CodeLanguages.get(language).tokenize(text);
		assertEquals(lines.length, found.size());
		final List<String> result = new ArrayList<>();
		for (int iii = 0; iii < lines.length; iii++) {
			for (final CodeToken token : found.get(iii)) {
				if (token.kind() != TokenKind.PLAIN) {
					result.add(token.kind() + ":" + lines[iii].substring(token.start(), token.end()));
				}
			}
		}
		return result;
	}

	private static HeadlessUi show(final CodeBlock block) {
		return HeadlessUi.show(() -> Window.create("Code").size(700, 500).content(block));
	}

	// ------------------------------------------------------------------ the languages

	@Test
	void javaColoursKeywordsStringsNumbersAndAnnotations() {
		final List<String> found = tokens("java", "@Override public int run() { return 0x1F + 2.5f; } // done\nString s = \"a\\\"b\";");
		assertTrue(found.contains("ANNOTATION:@Override"), found.toString());
		assertTrue(found.contains("KEYWORD:public"), found.toString());
		assertTrue(found.contains("TYPE:int"), found.toString());
		assertTrue(found.contains("KEYWORD:return"), found.toString());
		assertTrue(found.contains("NUMBER:0x1F"), found.toString());
		assertTrue(found.contains("NUMBER:2.5f"), found.toString());
		assertTrue(found.contains("COMMENT:// done"), found.toString());
		assertTrue(found.contains("STRING:\"a\\\"b\""), "the escaped quote stays in the string: " + found);
	}

	@Test
	void aBlockCommentSpansLines() {
		final List<String> found = tokens("java", "int a; /* one\ntwo int\nthree */ int b;");
		assertTrue(found.contains("COMMENT:/* one"), found.toString());
		assertTrue(found.contains("COMMENT:two int"), found.toString());
		assertTrue(found.contains("COMMENT:three */"), found.toString());
		assertEquals(2, found.stream().filter("TYPE:int"::equals).count(), "the int inside the comment is not a type: " + found);
	}

	@Test
	void everyBuiltInLanguageHasItsMultiLineThing() {
		assertTrue(tokens("c", "/* a\nb */ int x = 1;").contains("COMMENT:b */"));
		assertTrue(tokens("cpp", "auto s = R\"(a\nb)\"; int y = 2;").contains("STRING:b)\""));
		assertTrue(tokens("python", "x = \"\"\"a\nb\"\"\"\ny = 3").contains("STRING:b\"\"\""));
		assertTrue(tokens("xml", "<a><!-- one\ntwo --><b/></a>").contains("COMMENT:two -->"));
		assertTrue(tokens("json", "{\"k\": [1, -2.5e3, true, null, \"v\\n\"]}").contains("NUMBER:2.5e3"));
		assertTrue(tokens("shell", "echo \"$HOME\" # note\nls -la").contains("COMMENT:# note"));
		assertTrue(tokens("ewol-theme", "{ \"color\": \"#FF0000\", // c\n \"n\": 12 }").contains("COMMENT:// c"));
	}

	@Test
	void numbersTakeTheirUsualForms() {
		final List<String> found = tokens("python", "a = 1_000 + 0b101 + 3.14 + 2e10 + 0xFF");
		for (final String number : new String[] { "1_000", "0b101", "3.14", "2e10", "0xFF" }) {
			assertTrue(found.contains("NUMBER:" + number), number + " in " + found);
		}
	}

	@Test
	void aLanguageOfTheApplicationIsReadFromJson() {
		final CodeLanguage language = CodeLanguages.register("""
				{ "name": "mini", "aliases": ["mn"], "keywords": "when then", "lineComments": ["--"],
				  "strings": ["'"], "operators": "=<>" }
				""");
		assertNotNull(language);
		final List<String> found = tokens("mn", "when x = 'a' then -- go");
		assertTrue(found.contains("KEYWORD:when"), found.toString());
		assertTrue(found.contains("STRING:'a'"), found.toString());
		assertTrue(found.contains("COMMENT:-- go"), found.toString());
	}

	@Test
	void anUnknownLanguageIsPlain() {
		final CodeBlock block = CodeBlock.of("a b", "klingon");
		assertTrue(block.code().language().isPlain());
		assertEquals("klingon", block.getLanguage());
	}

	// ------------------------------------------------------------------ the block

	@Test
	void theGutterIsOnByDefaultAndSwitches() {
		final CodeBlock block = CodeBlock.of("a\nb\nc", "java");
		final HeadlessUi ui = show(block);
		assertTrue(block.getLineNumbers());
		assertTrue(block.view().gutterWidth() > 0.0f);
		final float with = block.view().textLeft();
		block.lineNumbers(false);
		ui.frame();
		assertEquals(0.0f, block.view().gutterWidth());
		assertTrue(block.view().textLeft() < with);
	}

	@Test
	void keywordsAndTypesAreBoldInTheStockThemeAndTheColumnsKeepTheirGrid() {
		final CodeBlock block = CodeBlock.of("public class A { // c\n}", "java");
		final HeadlessUi ui = show(block);
		ui.frame();
		assertTrue(block.view().isBold(TokenKind.KEYWORD));
		assertTrue(block.view().isBold(TokenKind.TYPE));
		assertFalse(block.view().isBold(TokenKind.COMMENT));
		assertFalse(block.view().isBold(TokenKind.PLAIN));
		// FreeMonoBold is 12.0 px wide where FreeMono is 12.6 at this size: the face does not keep the grid, the
		// run is drawn twice (1 px apart) instead
		assertFalse(block.view().boldUsesTheFace());
	}

	@Test
	void highlightedLinesAreNumberedFromOne() {
		final CodeBlock block = CodeBlock.of("a\nb\nc\nd", "java").highlight(2, 4);
		assertEquals(List.of(2, 4), block.getHighlight());
		block.highlightRange(1, 1);
		assertEquals(List.of(1, 2, 4), block.getHighlight());
		assertTrue(block.isHighlighted(0));
		assertFalse(block.isHighlighted(2));
		block.clearHighlight();
		assertTrue(block.getHighlight().isEmpty());
	}

	@Test
	void theSettersAreSilentAndTheCopyEmits() {
		final List<String> copied = new ArrayList<>();
		final CodeBlock block = CodeBlock.create().onCopy(copied::add);
		show(block);
		block.setText("int a;");
		block.setLanguage("java");
		block.setTabWidth(2);
		block.setTitle("A.java");
		assertTrue(copied.isEmpty());
		block.copyAll();
		assertTrue(copied.isEmpty(), "a copy by the application is not an event");
		assertEquals("int a;", AppClipboard.paste());
	}

	@Test
	void theKeysSelectAndCopy() {
		final List<String> copied = new ArrayList<>();
		final CodeBlock block = CodeBlock.of("hello world\nsecond line", "text").onCopy(copied::add);
		final HeadlessUi ui = show(block);
		block.requestFocus();
		ui.frame();
		ui.press("shift+right").press("shift+right").press("shift+right");
		assertEquals("hel", block.getSelectedText());
		ui.press("ctrl+c");
		assertEquals(List.of("hel"), copied);
		assertEquals("hel", AppClipboard.paste());
		ui.press("ctrl+a");
		assertEquals("hello world\nsecond line", block.getSelectedText());
		ui.press("ctrl+c");
		assertEquals("hello world\nsecond line", AppClipboard.paste());
		ui.press("shift+down");
		assertEquals(2, copied.size());
	}

	@Test
	void theMouseSelects() {
		final CodeBlock block = CodeBlock.of("hello world\nsecond line", "text");
		final HeadlessUi ui = show(block);
		final CodeView view = block.view();
		final Vector2f origin = view.getOrigin();
		final float y = origin.y() + view.textTop() - view.lineHeight() * 0.5f;
		final float x0 = origin.x() + view.textLeft() + view.cell() * 0.1f;
		ui.drag(new Vector2f(x0, y), new Vector2f(x0 + view.cell() * 5.0f, y));
		assertEquals("hello", block.getSelectedText());
	}

	@Test
	void theCopyButtonShowsOnHoverAndCopiesEverything() {
		final List<String> copied = new ArrayList<>();
		final CodeBlock block = CodeBlock.of("one\ntwo", "text").onCopy(copied::add);
		final HeadlessUi ui = show(block);
		ui.frame();
		ui.hover(block);
		ui.frame();
		final float[] rect = block.copyButtonRect();
		assertNotNull(rect, "the button shows on hover");
		final Vector2f origin = block.getOrigin();
		final Vector2f at = new Vector2f(origin.x() + rect[0] + rect[2] / 2.0f, origin.y() + rect[1] + rect[3] / 2.0f);
		ui.pointerMove(at).pointerDown(at).pointerUp(at);
		assertEquals(List.of("one\ntwo"), copied);
		assertTrue(block.isCopied());
		assertEquals("Copied", ETranslate.tr("ewol.code.copied"));
		block.expireCopied();
		assertFalse(block.isCopied());
	}

	@Test
	void theMethodCopiesAreSilentAndOnlyTheUsersCopyEmits() {
		final List<String> copied = new ArrayList<>();
		final CodeBlock block = CodeBlock.of("alpha beta", "text").onCopy(copied::add);
		show(block);
		block.select(0, 5);
		block.copySelection();
		assertEquals("alpha", AppClipboard.paste());
		assertTrue(copied.isEmpty(), "copySelection is the application's copy: no event");
		block.copyAll();
		assertTrue(copied.isEmpty());
	}

	@Test
	void theBlockShowsEveryRowUpToMaxLinesWithoutScrolling() {
		final CodeBlock block = CodeBlock.of("a\nb\nc", "java");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Code").size(700, 500).content(Column.of(block)));
		ui.frame();
		assertEquals(3, block.view().visibleRows(), "the three rows show");
		assertEquals(3, block.view().totalRows());
		block.scrollToLine(3);
		ui.frame();
		assertEquals(0.0f, block.view().scrollY(), "nothing to scroll");
	}

	@Test
	void theCopyPillStaysClearOfTheScrollbar() {
		final StringBuilder text = new StringBuilder();
		for (int iii = 0; iii < 60; iii++) {
			text.append("line ").append(iii).append('\n');
		}
		final List<String> copied = new ArrayList<>();
		final CodeBlock block = CodeBlock.of(text.toString(), "text").onCopy(copied::add);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Code").size(700, 500).content(Column.of(block)));
		ui.frame();
		ui.hover(block);
		ui.frame();
		final float[] rect = block.copyButtonRect();
		assertNotNull(rect);
		final float reserve = block.view().scrollbarReserve();
		assertTrue(rect[0] + rect[2] <= block.getSize().x() - reserve + 0.5f, "the pill ends before the scrollbar");
		final Vector2f origin = block.getOrigin();
		final Vector2f onBar = new Vector2f(origin.x() + block.getSize().x() - reserve + 2.0f, origin.y() + rect[1] + rect[3] / 2.0f);
		ui.pointerMove(onBar).pointerDown(onBar).pointerUp(onBar);
		assertTrue(copied.isEmpty(), "a press on the scrollbar does not copy");
		assertFalse(block.isCopied());
	}

	@Test
	void aClickRightOfAWrappedRowStaysOnTheRow() {
		final StringBuilder line = new StringBuilder();
		for (int iii = 0; iii < 80; iii++) {
			line.append("word").append(iii).append(' ');
		}
		final CodeBlock block = CodeBlock.of(line.toString(), "text").wrap(true);
		final HeadlessUi ui = show(block);
		ui.frame();
		final CodeView view = block.view();
		final float y = view.textTop() - view.lineHeight() * 0.5f;
		final int inside = view.offsetAt(new Vector2f(view.textLeft() + 1.0f, y));
		final int right = view.offsetAt(new Vector2f(view.textLeft() + 100_000.0f, y));
		assertEquals(0, inside);
		assertTrue(right <= view.wrapColumns(), "a click far right is at the end of the first row: " + right);
	}

	@Test
	void highlightsPastTheTextAreIgnoredAndBounded() {
		final CodeBlock block = CodeBlock.of("a\nb\nc\nd\ne\nf\ng\nh\ni\nj\nk\nl", "text");
		block.highlightRange(10, Integer.MAX_VALUE);
		assertEquals(List.of(10, 11, 12), block.getHighlight());
		block.addHighlight(1, 500, Integer.MAX_VALUE);
		assertEquals(List.of(1, 10, 11, 12), block.getHighlight());
		block.setText("x\ny");
		assertEquals(List.of(1), block.getHighlight());
	}

	@Test
	void registeringALanguageAgainReplacesItsAliases() {
		CodeLanguages.register("{ \"name\": \"zlang\", \"aliases\": [\"zl\", \"zz\"], \"keywords\": \"go\" }");
		assertTrue(CodeLanguages.find("zl").isPresent());
		CodeLanguages.register("{ \"name\": \"zlang\", \"aliases\": [\"zl2\"], \"keywords\": \"stop\" }");
		assertTrue(CodeLanguages.find("zl2").isPresent());
		assertTrue(CodeLanguages.find("zl").isEmpty(), "the old alias goes with the replaced language");
		assertTrue(CodeLanguages.find("zz").isEmpty());
		assertEquals(1, CodeLanguages.names().stream().filter("zlang"::equals).count());
	}

	@Test
	void anAliasThatIsAnotherLanguagesNameIsRefused() {
		CodeLanguages.register("{ \"name\": \"yfirst\", \"keywords\": \"go\" }");
		boolean refused = false;
		try {
			CodeLanguages.register("{ \"name\": \"ysecond\", \"aliases\": [\"yfirst\"], \"keywords\": \"stop\" }");
		} catch (final IllegalArgumentException ex) {
			refused = true;
		}
		assertTrue(refused, "an alias equal to another name is refused");
		assertEquals("yfirst", CodeLanguages.get("yfirst").name());
		assertTrue(CodeLanguages.find("ysecond").isEmpty(), "nothing was registered");
	}

	@Test
	void theTextsAreTranslated() {
		ETranslate.setLanguage("fr");
		assertEquals("Copier", ETranslate.tr("ewol.code.copy"));
		assertEquals("Copié", ETranslate.tr("ewol.code.copied"));
		assertEquals("Numéros de ligne", ETranslate.tr("ewol.code.line-numbers"));
	}

	@Test
	void wrapKeepsTheWholeTextInView() {
		final StringBuilder line = new StringBuilder();
		for (int iii = 0; iii < 60; iii++) {
			line.append("word").append(iii).append(' ');
		}
		final CodeBlock block = CodeBlock.of(line.toString(), "text").maxLines(3);
		final HeadlessUi ui = show(block);
		ui.frame();
		assertEquals(1, block.view().totalRows());
		block.wrap(true);
		ui.frame();
		assertTrue(block.view().totalRows() > 1, "the long line wraps: " + block.view().totalRows());
		assertEquals(0.0f, block.view().scrollX());
	}

	// ------------------------------------------------------------------ a big text

	@Test
	void aBigTextCostsWhatTheWindowShows() {
		final StringBuilder text = new StringBuilder();
		for (int iii = 0; iii < 10_000; iii++) {
			text.append("int value").append(iii).append(" = ").append(iii).append("; // comment\n");
		}
		final CodeBlock block = CodeBlock.of(text.toString(), "java");
		final HeadlessUi ui = show(block);
		ui.frame();
		assertEquals(10_000, block.getLineCount());
		final CodeText code = block.code();
		final int visible = block.view().visibleRows();
		assertTrue(block.drawnRows() <= visible + 2, "drew " + block.drawnRows() + " rows of " + visible);
		assertTrue(code.tokenizedLines <= visible + 2, "coloured " + code.tokenizedLines + " lines of " + visible);
		assertTrue(code.statesComputed <= visible + 2, "states read at the top: " + code.statesComputed);
		block.scrollToLine(9_000);
		ui.frame();
		assertTrue(block.drawnRows() <= visible + 2);
		assertTrue(code.cachedLines() <= 2 * visible + 4, "kept " + code.cachedLines() + " coloured lines");
		assertTrue(code.statesComputed <= 9_000 + visible + 2, "states read: " + code.statesComputed);
		final long start = System.nanoTime();
		for (int iii = 0; iii < 20; iii++) {
			block.scrollToLine(9_000 + iii);
			ui.frame();
		}
		final long perFrame = (System.nanoTime() - start) / 20;
		assertTrue(perFrame < 50_000_000L, "a frame took " + perFrame / 1000 + " µs");
	}
}
