/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.testing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.testing.LayoutDump;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Carousel;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Stack;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The text dump of a layout: its format, and each flag (a case where it is raised, a case where it is not).
 */
class LayoutDumpTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	private static HeadlessUi show(final Window window) {
		return HeadlessUi.showUnchecked(window);
	}

	private static boolean flagged(final HeadlessUi ui, final String flag) {
		for (final LayoutDump.Problem problem : LayoutDump.problems(ui.getWindow())) {
			if (problem.has(flag)) {
				return true;
			}
		}
		return false;
	}

	private static String lineOf(final String dump, final String start) {
		for (final String line : dump.split("\n")) {
			if (line.stripLeading().startsWith(start)) {
				return line;
			}
		}
		throw new AssertionError("no line starts with " + start + " in:\n" + dump);
	}

	// ------------------------------------------------------------------ the format

	@Test
	void eachWidgetIsOneLineWithItsPlaceItsLeastSizeAndItsText() {
		final HeadlessUi ui = show(Window.create("Dump").size(300, 200)
				.content(Column.of(Label.create("Hello").id("greeting"), Button.create("Press", () -> {}))));
		final String dump = ui.dump();
		final String label = lineOf(dump, "Label#greeting");
		assertTrue(label.matches("\\s*Label#greeting {2}-?\\d+,-?\\d+ \\d+x\\d+ {2}min \\d+x\\d+ {2}\"Hello\".*"), label);
		assertTrue(lineOf(dump, "Button").contains("\"Press\"") || dump.contains("\"Press\""), dump);
		// the children are indented under their parent
		assertTrue(lineOf(dump, "Column").length() - lineOf(dump, "Column").stripLeading().length()
				< label.length() - label.stripLeading().length(), dump);
		// the last line sums up
		final String[] lines = dump.split("\n");
		assertTrue(lines[lines.length - 1].matches("\\d+ widgets, 0 problems"), dump);
	}

	@Test
	void theNumbersAreIntegersInLogicalPixels() {
		final HeadlessUi ui = show(Window.create("Dump").size(300, 200).content(Column.of(Label.create("x"))));
		for (final String line : ui.dump().split("\n")) {
			assertFalse(line.matches(".*\\d\\.\\d.*"), line);
		}
	}

	@Test
	void aTextIsCutAtFortyCharacters() {
		final String text = "0123456789012345678901234567890123456789ABCDEFGHIJ";
		final HeadlessUi ui = show(Window.create("Dump").size(600, 200).content(Column.of(Label.create(text))));
		final String dump = ui.dump();
		assertTrue(dump.contains("\"0123456789012345678901234567890123456789...\""), dump);
		assertFalse(dump.contains("ABCDEFGHIJ"), dump);
	}

	@Test
	void aHiddenWidgetIsNotListedButItsParentCountsIt() {
		final Label gone = Label.create("Gone").id("gone");
		final HeadlessUi ui = show(Window.create("Dump").size(300, 200).content(Column.of(gone, Label.create("Here"))));
		gone.setVisible(false);
		ui.frame();
		final String dump = ui.dump();
		assertFalse(dump.contains("Label#gone"), dump);
		assertTrue(lineOf(dump, "Column").contains("(1 hidden)"), dump);
	}

	@Test
	void theStyleClassAndTheStateAreGiven() {
		final Button button = Button.create("Off", () -> {}).variant(ButtonVariant.FLAT);
		button.disabled(true);
		final HeadlessUi ui = show(Window.create("Dump").size(300, 200).content(Column.of(button)));
		final String line = lineOf(ui.dump(), "Button");
		assertTrue(line.contains(".Button.flat"), line);
		assertTrue(line.contains("[disabled]"), line);
	}

	@Test
	void theMaximumDepthCutsTheTree() {
		final HeadlessUi ui = show(Window.create("Dump").size(300, 200)
				.content(Column.of(Row.of(Label.create("Deep")))));
		final String shallow = LayoutDump.of(ui.getWindow(), false, 1);
		assertFalse(shallow.contains("Label"), shallow);
		assertTrue(shallow.contains("Column"), shallow);
		assertTrue(shallow.contains("not listed"), shallow);
		assertTrue(LayoutDump.of(ui.getWindow()).contains("Label"));
	}

	@Test
	void theProblemsOnlyOptionListsTheFlaggedWidgetsWithTheirPath() {
		final Label label = Label.create("Out").id("out");
		final HeadlessUi ui = show(Window.create("Dump").size(300, 200).content(Column.of(label, Label.create("In"))));
		WidgetInternals.setOrigin(label, new Vector2f(5000, 5000));
		final String problems = ui.dumpProblems();
		assertTrue(problems.contains("Showcase") || problems.contains("Window"), problems);
		assertTrue(problems.contains("Column > Label#out"), problems);
		assertFalse(problems.contains("\"In\""), problems);
		assertTrue(problems.endsWith("1 problems") || problems.matches("(?s).*\\d+ widgets, [1-9]\\d* problems"), problems);
	}

	// ------------------------------------------------------------------ the flags

	@Test
	void cutIsRaisedForAWidgetSmallerThanItsLeastSize() {
		final Label label = Label.create("A text far too long for the window");
		final HeadlessUi ui = show(Window.create("Cut").size(400, 80).content(Row.of(label)));
		assertFalse(flagged(ui, "CUT"), ui.dump());
		// the layout gave it less than it needs
		WidgetInternals.setSize(label, new Vector2f(30, 22));
		assertTrue(flagged(ui, "CUT"), ui.dump());
		assertTrue(ui.dump().contains("CUT"), ui.dump());
	}

	@Test
	void cutIsNotRaisedWhenEveryWidgetHasItsRoom() {
		final HeadlessUi ui = show(Window.create("Room").size(400, 300).content(Row.of(Label.create("Short"))));
		assertFalse(flagged(ui, "CUT"), ui.dump());
	}

	@Test
	void outIsRaisedForAWidgetOutsideItsContainer() {
		final Label label = Label.create("Out");
		final HeadlessUi ui = show(Window.create("Out").size(300, 200).content(Column.of(label)));
		WidgetInternals.setOrigin(label, new Vector2f(900, 900));
		assertTrue(flagged(ui, "OUT"), ui.dump());
		assertTrue(ui.dump().contains("OUT("), ui.dump());
	}

	@Test
	void outIsNotRaisedInsideAContainerOrInAScrollView() {
		final HeadlessUi inside = show(Window.create("In").size(300, 200).content(Column.of(Label.create("In"))));
		assertFalse(flagged(inside, "OUT"), inside.dump());
		final Column tall = Column.create();
		for (int iii = 0; iii < 40; iii++) {
			tall.add(Button.create("Item " + iii, () -> {}));
		}
		final HeadlessUi scrolled = show(Window.create("Scroll").size(300, 200).content(ScrollView.create().content(tall)));
		assertFalse(flagged(scrolled, "OUT"), scrolled.dump());
	}

	@Test
	void outToleratesAPixelOfRoundingAndNoMore() {
		final Label label = Label.create("Edge");
		final Column column = Column.of(label);
		final HeadlessUi ui = show(Window.create("Edge").size(300, 200).content(column));
		final float right = column.getOrigin().x() + column.getSize().x() - label.getSize().x();
		WidgetInternals.setOrigin(label, new Vector2f(right + 0.9f, label.getOrigin().y()));
		assertFalse(flagged(ui, "OUT"), ui.dump());
		WidgetInternals.setOrigin(label, new Vector2f(right + 1.5f, label.getOrigin().y()));
		assertTrue(flagged(ui, "OUT"), ui.dump());
	}

	@Test
	void outIsNotRaisedForAWideContentOfAScrollView() {
		final Row wide = Row.create();
		for (int iii = 0; iii < 30; iii++) {
			wide.add(Button.create("Button number " + iii, () -> {}));
		}
		final HeadlessUi ui = show(Window.create("Wide").size(300, 200).content(ScrollView.create().content(wide)));
		assertFalse(flagged(ui, "OUT"), ui.dumpProblems());
		assertFalse(flagged(ui, "CUT"), ui.dumpProblems());
	}

	/** A container of an application that layers its children: it says so. */
	private static final class Layers extends Column {
		@Override
		protected boolean childrenStack() {
			return true;
		}
	}

	/** A container of an application that scrolls its content on the vertical axis only. */
	private static final class VerticalScroller extends Column {
		@Override
		protected boolean scrollsVertically() {
			return true;
		}
	}

	@Test
	void anApplicationContainerCanDeclareThatItStacksItsChildren() {
		final Label first = Label.create("First");
		final Label second = Label.create("Second");
		final HeadlessUi plain = show(Window.create("Plain").size(300, 200).content(Column.of(first, second)));
		WidgetInternals.setOrigin(second, first.getOrigin());
		assertTrue(flagged(plain, "OVERLAP"), plain.dump());
		final Label top = Label.create("Top");
		final Label bottom = Label.create("Bottom");
		final Layers layers = new Layers();
		layers.add(top, bottom);
		final HeadlessUi ui = show(Window.create("Layers").size(300, 200).content(layers));
		WidgetInternals.setOrigin(bottom, top.getOrigin());
		assertFalse(flagged(ui, "OVERLAP"), ui.dump());
		// a layer placed outside on purpose is no defect either
		WidgetInternals.setOrigin(bottom, new Vector2f(900, 900));
		assertFalse(flagged(ui, "OUT"), ui.dump());
	}

	@Test
	void anApplicationContainerCanDeclareTheAxisItScrolls() {
		final Label label = Label.create("Moved");
		final VerticalScroller scroller = new VerticalScroller();
		scroller.add(label);
		final HeadlessUi ui = show(Window.create("Axis").size(300, 200).content(scroller));
		final float y = label.getOrigin().y();
		final float x = label.getOrigin().x();
		WidgetInternals.setOrigin(label, new Vector2f(x, y + 900));
		assertFalse(flagged(ui, "OUT"), "scrolls vertically: " + ui.dump());
		WidgetInternals.setOrigin(label, new Vector2f(x + 900, y));
		assertTrue(flagged(ui, "OUT"), "not horizontally: " + ui.dump());
	}

	@Test
	void aSlidingCarouselIsNoOutAndNoOverlap() {
		final AtomicLong clock = new AtomicLong(1_000_000_000L);
		final Label second = Label.create("Second slide");
		final Carousel carousel = Carousel.create().slide(Label.create("First slide")).slide(second);
		final HeadlessUi ui = show(Window.create("Carousel").size(500, 300).content(carousel));
		try {
			ThemeManager.setAnimations(true);
			ThemeManager.setAnimationClock(clock::get);
			carousel.next();
			ui.frame();
			clock.addAndGet(50_000_000L);
			ui.frame();
			assertFalse(flagged(ui, "OUT"), ui.dump());
			assertFalse(flagged(ui, "OVERLAP"), ui.dump());
			ui.checkLayout();
		} finally {
			ThemeManager.setAnimations(false);
			ThemeManager.setAnimationClock(null);
		}
	}

	@Test
	void overlapIsReportedOnceForAPairOnTheLaterSibling() {
		final Label first = Label.create("First").id("first");
		final Label second = Label.create("Second").id("second");
		final HeadlessUi ui = show(Window.create("Overlap").size(300, 200).content(Column.of(first, second)));
		WidgetInternals.setOrigin(second, first.getOrigin());
		int reports = 0;
		for (final LayoutDump.Problem problem : LayoutDump.problems(ui.getWindow())) {
			if (problem.has("OVERLAP")) {
				reports++;
				assertEquals(second, problem.widget(), ui.dump());
			}
		}
		assertEquals(1, reports, ui.dump());
	}

	@Test
	void overlapIsRaisedForTwoSiblingsOnTheSameArea() {
		final Label first = Label.create("First");
		final Label second = Label.create("Second");
		final HeadlessUi ui = show(Window.create("Overlap").size(300, 200).content(Column.of(first, second)));
		WidgetInternals.setOrigin(second, first.getOrigin());
		assertTrue(flagged(ui, "OVERLAP"), ui.dump());
		assertTrue(ui.dump().contains("OVERLAP(Label"), ui.dump());
	}

	@Test
	void overlapIsNotRaisedForSiblingsThatTouchOrForAStack() {
		final HeadlessUi column = show(Window.create("Column").size(300, 200)
				.content(Column.of(Label.create("First"), Label.create("Second"))));
		assertFalse(flagged(column, "OVERLAP"), column.dump());
		final HeadlessUi stack = show(Window.create("Stack").size(300, 200)
				.content(Stack.create().add(Label.create("Over"), Box.panel(Label.create("Under")).minSize(160, 80))));
		assertFalse(flagged(stack, "OVERLAP"), stack.dump());
	}

	@Test
	void textIsRaisedForATextWiderThanItsWidget() {
		final HeadlessUi ui = show(Window.create("Text").size(400, 200)
				.content(Row.of(Label.create("A text of a certain length").width(30))));
		assertTrue(flagged(ui, "TEXT"), ui.dump());
		assertTrue(ui.dump().contains("TEXT("), ui.dump());
	}

	@Test
	void textIsNotRaisedForATextThatFits() {
		final HeadlessUi ui = show(Window.create("Text").size(400, 200).content(Row.of(Label.create("Fits"))));
		assertFalse(flagged(ui, "TEXT"), ui.dump());
	}

	@Test
	void contrastIsRaisedForAPaleTextOnAPaleBackground() {
		final HeadlessUi ui = show(Window.create("Contrast").size(300, 200).content(
				Box.panel(Label.create("Pale").textColor(new Color(0.9f, 0.9f, 0.9f, 1.0f)))
						.background(Color.WHITE)));
		assertTrue(flagged(ui, "CONTRAST"), ui.dump());
		assertTrue(ui.dump().contains("CONTRAST("), ui.dump());
	}

	@Test
	void contrastIsNotRaisedForADarkTextOnAPaleBackgroundOrForADisabledOne() {
		final HeadlessUi dark = show(Window.create("Contrast").size(300, 200).content(
				Box.panel(Label.create("Dark").textColor(Color.BLACK)).background(Color.WHITE)));
		assertFalse(flagged(dark, "CONTRAST"), dark.dump());
		final Label off = Label.create("Pale").textColor(new Color(0.9f, 0.9f, 0.9f, 1.0f));
		off.disabled(true);
		final HeadlessUi disabled = show(Window.create("Contrast").size(300, 200)
				.content(Box.panel(off).background(Color.WHITE)));
		assertFalse(flagged(disabled, "CONTRAST"), disabled.dump());
	}

	@Test
	void aLargeTextNeedsThreeToOneOnly() {
		// 0.55 gray on white is about 3.4:1: too pale for a small text, enough for a large one
		final Color gray = new Color(0.55f, 0.55f, 0.55f, 1.0f);
		final HeadlessUi small = show(Window.create("Small").size(400, 200)
				.content(Box.panel(Label.create("Small text").fontSize(12).textColor(gray)).background(Color.WHITE)));
		assertTrue(flagged(small, "CONTRAST"), small.dump());
		final HeadlessUi large = show(Window.create("Large").size(400, 200)
				.content(Box.panel(Label.create("Large text").fontSize(20).textColor(gray)).background(Color.WHITE)));
		assertFalse(flagged(large, "CONTRAST"), large.dump());
	}

	@Test
	void ignoredFlagsAreNeitherShownNorCounted() {
		final HeadlessUi ui = show(Window.create("Contrast").size(300, 200).content(
				Box.panel(Label.create("Pale").textColor(new Color(0.9f, 0.9f, 0.9f, 1.0f))).background(Color.WHITE)));
		assertTrue(ui.dumpProblems().contains("CONTRAST"), ui.dumpProblems());
		final String ignored = LayoutDump.of(ui.getWindow(), true, -1, List.of("CONTRAST"));
		assertFalse(ignored.contains("CONTRAST"), ignored);
		assertTrue(ignored.endsWith(", 0 problems"), ignored);
		assertTrue(LayoutDump.problems(ui.getWindow(), List.of("CONTRAST")).isEmpty());
		assertFalse(LayoutDump.problems(ui.getWindow(), List.of("OUT")).isEmpty());
	}

	@Test
	void theDumpReadsTheDisplayedTextWithoutTranslatingOrAskingForALayout() {
		ETranslate.setLanguage("EN");
		try {
			final Label label = Label.create("_T{ewol.common.cancel}").id("cancel");
			final HeadlessUi ui = show(Window.create("Text").size(300, 200).content(Column.of(label)));
			ETranslate.setLanguage("FR");
			// the label shows what its last measure took: the dump does not translate it before a frame
			assertTrue(ui.dump().contains("\"Cancel\""), ui.dump());
			ui.frame();
			assertTrue(ui.dump().contains("\"Annuler\""), ui.dump());
		} finally {
			ETranslate.setLanguage("EN");
		}
	}

	@Test
	void focusHiddenIsRaisedWhenTheFocusIsOnAHiddenWidget() {
		final Button button = Button.create("Focus", () -> {});
		final HeadlessUi ui = show(Window.create("Focus").size(300, 200).content(Column.of(button)));
		button.requestFocus();
		ui.frame();
		assertFalse(flagged(ui, "FOCUS-HIDDEN"), ui.dump());
		button.setVisible(false);
		assertTrue(flagged(ui, "FOCUS-HIDDEN"), ui.dump());
		assertTrue(ui.dumpProblems().contains("FOCUS-HIDDEN"), ui.dumpProblems());
	}

	// ------------------------------------------------------------------ checkLayout

	@Test
	void theMessageOfCheckLayoutGivesThePathOfTheWidget() {
		final AssertionError error = assertThrows(AssertionError.class, () -> HeadlessUi.show(() -> Window
				.create("Cut").size(120, 80).content(Row.of(Label.create("A text far too long for the window")))));
		assertTrue(error.getMessage().contains("Window > Row (built at LayoutDumpTest.java:"), error.getMessage());
		assertTrue(error.getMessage().contains("sticks out of the window"), error.getMessage());
	}

	@Test
	void problemsListsWhatTheDumpFlags() {
		final Label label = Label.create("Out");
		final HeadlessUi ui = show(Window.create("Out").size(300, 200).content(Column.of(label)));
		WidgetInternals.setOrigin(label, new Vector2f(900, 900));
		final List<LayoutDump.Problem> problems = LayoutDump.problems(ui.getWindow());
		assertEquals(1, problems.size(), ui.dump());
		assertEquals(label, problems.get(0).widget());
	}
}
