/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Accordion;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The accordion: one section open or several, the keys, TOGGLE for the user only, silent setters, the slide. */
class AccordionTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		ETranslate.setLanguage(null);
		HeadlessUi.reset();
	}

	private static Accordion three(final List<String> events) {
		return Accordion.create()
				.section("One", Label.create("First content"))
				.section("Two", Label.create("Second content"))
				.section("Three", Label.create("Third content"))
				.onToggle((index, open) -> events.add(index + (open ? "+" : "-")));
	}

	private static HeadlessUi show(final Accordion accordion) {
		return HeadlessUi.show(() -> Window.create("Accordion").size(500, 400).content(accordion));
	}

	private static boolean shown(final HeadlessUi ui, final String text) {
		return !ui.findAll(Label.class, label -> text.equals(label.getText()) && label.isVisible()).isEmpty();
	}

	@Test
	void oneSectionIsOpenAtATimeByDefault() {
		final List<String> events = new ArrayList<>();
		final Accordion accordion = three(events).allowAllClosed(false);
		final HeadlessUi ui = show(accordion);
		// the first one is open to begin with: "all closed" is not allowed
		assertTrue(accordion.isOpen(0));
		assertFalse(accordion.isOpen(1));
		assertTrue(shown(ui, "First content"));
		assertFalse(shown(ui, "Second content"));
		ui.click(ui.button("Two"));
		assertFalse(accordion.isOpen(0));
		assertTrue(accordion.isOpen(1));
		assertTrue(shown(ui, "Second content"));
		assertFalse(shown(ui, "First content"));
		assertEquals(List.of("0-", "1+"), events, "the section the user opened, and the one it closed");
		// the only open section cannot be closed
		ui.click(ui.button("Two"));
		assertTrue(accordion.isOpen(1));
		assertEquals(List.of("0-", "1+"), events);
		ui.checkLayout();
	}

	@Test
	void severalSectionsStayOpenInTheMultipleMode() {
		final List<String> events = new ArrayList<>();
		final Accordion accordion = three(events).multiple(true).allowAllClosed(true);
		final HeadlessUi ui = show(accordion);
		assertFalse(accordion.isOpen(0), "nothing is open to begin with when all may be closed");
		ui.click(ui.button("One"));
		ui.click(ui.button("Three"));
		assertTrue(accordion.isOpen(0));
		assertTrue(accordion.isOpen(2));
		assertTrue(shown(ui, "First content"));
		assertTrue(shown(ui, "Third content"));
		ui.click(ui.button("One"));
		assertFalse(accordion.isOpen(0));
		assertTrue(accordion.isOpen(2));
		assertEquals(List.of("0+", "2+", "0-"), events);
		ui.click(ui.button("Three"));
		assertFalse(accordion.isOpen(2), "all may be closed");
		ui.checkLayout();
	}

	@Test
	void theSettersNeverEmit() {
		final List<String> events = new ArrayList<>();
		final Accordion accordion = three(events).allowAllClosed(false);
		final HeadlessUi ui = show(accordion);
		accordion.setOpen(2, true);
		ui.frame();
		assertTrue(accordion.isOpen(2));
		assertFalse(accordion.isOpen(0), "one at a time: the first closed");
		assertTrue(shown(ui, "Third content"));
		accordion.setOpen(2, false);
		assertTrue(accordion.isOpen(2), "the last open section stays open");
		accordion.setMultiple(true);
		accordion.setOpen(0, true);
		assertTrue(accordion.isOpen(0) && accordion.isOpen(2));
		assertEquals(List.of(), events);
		assertThrows(IndexOutOfBoundsException.class, () -> accordion.setOpen(3, true));
	}

	@Test
	void aDisabledSectionDoesNotOpen() {
		final List<String> events = new ArrayList<>();
		final Accordion accordion = three(events);
		accordion.setSectionDisabled(1, true);
		final HeadlessUi ui = show(accordion);
		assertTrue(accordion.isSectionDisabled(1));
		assertTrue(ui.button("Two").isDisabled(), "the user cannot click it");
		accordion.setOpen(1, false);
		assertFalse(accordion.isOpen(1));
		assertEquals(List.of(), events);
		// the keys pass over it
		ui.button("One").requestFocus();
		ui.frame();
		ui.press("down");
		assertSame(ui.button("Three"), ui.getFocusedWidget());
	}

	@Test
	void theKeysToggleAndMoveBetweenTheHeaders() {
		final List<String> events = new ArrayList<>();
		final Accordion accordion = three(events);
		final HeadlessUi ui = show(accordion);
		ui.button("One").requestFocus();
		ui.frame();
		ui.press("down");
		assertSame(ui.button("Two"), ui.getFocusedWidget());
		assertEquals(List.of(), events, "moving the focus opens nothing");
		ui.press("enter");
		assertTrue(accordion.isOpen(1));
		assertSame(ui.button("Two"), ui.getFocusedWidget());
		ui.press("end");
		assertSame(ui.button("Three"), ui.getFocusedWidget());
		ui.press("down");
		assertSame(ui.button("Three"), ui.getFocusedWidget(), "no wrap");
		ui.press("space");
		assertTrue(accordion.isOpen(2));
		assertFalse(accordion.isOpen(1));
		ui.press("home");
		assertSame(ui.button("One"), ui.getFocusedWidget());
		ui.press("up");
		assertSame(ui.button("One"), ui.getFocusedWidget());
		assertEquals(List.of("1+", "1-", "2+"), events, "opening a section closes the other: both are told");
	}

	@Test
	void theGapOfTheHeadersComesFromTheThemeAndFollowsASwitch() {
		final Accordion accordion = three(new ArrayList<>());
		final HeadlessUi ui = show(accordion);
		final List<Row> headers = ui.findAll(Row.class);
		assertEquals(3, headers.size());
		for (final Row row : headers) {
			assertEquals(8.0f, row.getGap());
		}
		ThemeManager.set(Theme.parse("{ \"extends\": \"light\", \"styles\": { \"Accordion.header\": { \"gap\": 20 } } }"));
		ui.frame();
		for (final Row row : headers) {
			assertEquals(20.0f, row.getGap(), "the new theme");
		}
		ui.checkLayout();
	}

	@Test
	void everyHeaderIsATabStop() {
		final Accordion accordion = three(new ArrayList<>());
		final HeadlessUi ui = show(accordion);
		ui.button("One").requestFocus();
		ui.frame();
		ui.press("tab");
		assertSame(ui.button("Two"), ui.getFocusedWidget());
		ui.press("tab");
		assertSame(ui.button("Three"), ui.getFocusedWidget());
	}

	@Test
	void theHeightSlidesThenSettles() {
		final AtomicLong clock = new AtomicLong(1_000_000_000L);
		final Label content = Label.create("Second content");
		final Accordion accordion = Accordion.create()
				.section("One", Label.create("First content"))
				.section("Two", content);
		final HeadlessUi ui = show(accordion);
		try {
			ThemeManager.setAnimations(true);
			ThemeManager.setAnimationClock(clock::get);
			ui.click(ui.button("Two"));
			ui.frame();
			clock.addAndGet(60_000_000L);
			ui.frame();
			final float early = accordion.getSize().y();
			clock.addAndGet(1_000_000_000L);
			ui.frame();
			ui.frame();
			final float settled = accordion.getSize().y();
			assertTrue(accordion.isOpen(1));
			assertTrue(content.isVisible());
			assertTrue(settled > 0 && early > 0);
			clock.addAndGet(1_000_000_000L);
			ui.frame();
			assertEquals(settled, accordion.getSize().y(), 0.5f, "the height is stable at the end");
			ui.checkLayout();
		} finally {
			ThemeManager.setAnimations(false);
			ThemeManager.setAnimationClock(null);
		}
	}
}
