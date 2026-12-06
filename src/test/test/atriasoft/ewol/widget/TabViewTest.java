/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TabView;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The tab view: a click or the keys show a page, CHANGE for the user only, one tab stop, texts that translate. */
class TabViewTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		ETranslate.setLanguage(null);
		HeadlessUi.reset();
	}

	private static Label page(final String text) {
		return Label.create(text);
	}

	private static TabView threeTabs(final List<Integer> events) {
		return TabView.create()
				.tab("General", page("General page"))
				.tab("Audio", page("Audio page"))
				.tab("Video", page("Video page"))
				.onChange(events::add);
	}

	private static boolean shown(final HeadlessUi ui, final String text) {
		return !ui.findAll(Label.class, label -> text.equals(label.getText())).isEmpty();
	}

	@Test
	void aClickOnATabShowsItsPageAndEmits() {
		final List<Integer> events = new ArrayList<>();
		final TabView tabs = threeTabs(events);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tabs").size(500, 300).content(tabs));
		assertEquals(0, tabs.getSelectedIndex());
		assertTrue(shown(ui, "General page"));
		assertFalse(shown(ui, "Audio page"));
		assertTrue(ui.button("General").isChecked());
		ui.click(ui.button("Audio"));
		assertEquals(1, tabs.getSelectedIndex());
		assertTrue(shown(ui, "Audio page"));
		assertFalse(shown(ui, "General page"));
		assertTrue(ui.button("Audio").isChecked());
		assertFalse(ui.button("General").isChecked());
		assertEquals(List.of(1), events);
		// the same tab again: nothing changes, no event
		ui.click(ui.button("Audio"));
		assertEquals(List.of(1), events);
		ui.checkLayout();
	}

	@Test
	void theSettersNeverEmit() {
		final List<Integer> events = new ArrayList<>();
		final TabView tabs = threeTabs(events);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tabs").size(500, 300).content(tabs));
		tabs.select(2);
		ui.frame();
		assertEquals(2, tabs.getSelectedIndex());
		assertTrue(shown(ui, "Video page"));
		tabs.setSelectedIndex(0);
		assertEquals(List.of(), events);
		assertThrows(IndexOutOfBoundsException.class, () -> tabs.select(3));
	}

	@Test
	void theArrowsHomeAndEndMoveAlongTheBar() {
		final List<Integer> events = new ArrayList<>();
		final TabView tabs = threeTabs(events);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tabs").size(500, 300).content(tabs));
		ui.button("General").requestFocus();
		ui.frame();
		ui.press("right");
		assertEquals(1, tabs.getSelectedIndex());
		assertSame(ui.button("Audio"), ui.getFocusedWidget());
		ui.press("end");
		assertEquals(2, tabs.getSelectedIndex());
		ui.press("right");
		// the last tab: Right stops there
		assertEquals(2, tabs.getSelectedIndex());
		ui.press("home");
		assertEquals(0, tabs.getSelectedIndex());
		ui.press("left");
		assertEquals(0, tabs.getSelectedIndex());
		assertEquals(List.of(1, 2, 0), events);
		assertSame(ui.button("General"), ui.getFocusedWidget());
	}

	@Test
	void aDisabledTabIsSkipped() {
		final List<Integer> events = new ArrayList<>();
		final TabView tabs = threeTabs(events).tabDisabled(1, true);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tabs").size(500, 300).content(tabs));
		ui.button("General").requestFocus();
		ui.frame();
		ui.press("right");
		assertEquals(2, tabs.getSelectedIndex());
		assertTrue(tabs.isTabDisabled(1));
		assertEquals(List.of(2), events);
	}

	@Test
	void ctrlTabGoesAroundFromInsideAPage() {
		final List<Integer> events = new ArrayList<>();
		final Button inside = Button.create("Inside");
		final TabView tabs = TabView.create()
				.tab("General", inside)
				.tab("Audio", page("Audio page"))
				.onChange(events::add);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tabs").size(500, 300).content(tabs));
		inside.requestFocus();
		ui.frame();
		ui.press("ctrl+tab");
		assertEquals(1, tabs.getSelectedIndex());
		// the page that had the focus is hidden: the focus goes to the tab of the new page
		assertSame(ui.button("Audio"), ui.getFocusedWidget());
		ui.press("ctrl+tab");
		assertEquals(0, tabs.getSelectedIndex());
		ui.press("ctrl+shift+tab");
		assertEquals(1, tabs.getSelectedIndex());
		assertEquals(List.of(1, 0, 1), events);
	}

	@Test
	void theBarIsOneTabStop() {
		final Button inside = Button.create("Inside");
		final Button after = Button.create("After");
		final TabView tabs = TabView.create()
				.tab("General", inside)
				.tab("Audio", page("Audio page"))
				.tab("Video", page("Video page"));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tabs").size(500, 300)
				.content(Column.of(tabs, after)));
		ui.button("General").requestFocus();
		ui.frame();
		ui.press("tab");
		assertSame(inside, ui.getFocusedWidget());
		ui.press("tab");
		assertSame(after, ui.getFocusedWidget());
		ui.press("shift+tab");
		ui.press("shift+tab");
		assertSame(ui.button("General"), ui.getFocusedWidget());
		// the tab of the page shown is the stop of the bar
		tabs.select(2);
		ui.frame();
		after.requestFocus();
		ui.frame();
		ui.press("shift+tab");
		assertSame(ui.button("Video"), ui.getFocusedWidget());
	}

	@Test
	void theTextsOfTheTabsFollowTheLanguage() {
		final TabView tabs = TabView.create()
				.tab("_T{ewol.common.cancel}", page("One"))
				.tab("_T{ewol.common.ok}", page("Two"));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tabs").size(500, 300).content(tabs));
		assertNotNull(ui.button("Cancel"));
		ETranslate.setLanguage("FR");
		ui.frame();
		assertNotNull(ui.button("Annuler"));
		assertEquals("_T{ewol.common.cancel}", tabs.getTabText(0));
	}

	@Test
	void theViewKeepsTheSizeOfItsLargestPage() {
		final TabView tabs = TabView.create()
				.tab("Small", page("x"))
				.tab("Large", Column.of(page("A much longer line of text"), page("two"), page("three")));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tabs").size(500, 300)
				.content(Column.of(tabs)));
		final Vector2f before = tabs.getSize();
		ui.click(ui.button("Large"));
		assertEquals(before, tabs.getSize());
		ui.checkLayout();
	}

	@Test
	void manyTabsScrollAndTheChosenOneComesIntoView() {
		final TabView tabs = TabView.create();
		for (int iii = 0; iii < 20; iii++) {
			tabs.tab("Tab number " + iii, page("Page " + iii));
		}
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tabs").size(400, 300).content(tabs));
		tabs.select(19);
		ui.frame();
		final Button last = ui.button("Tab number 19");
		final float right = tabs.getOrigin().x() + tabs.getSize().x();
		assertTrue(last.getOrigin().x() + last.getSize().x() <= right + 0.5f,
				"the last tab is scrolled into the bar: " + last.getOrigin() + " " + last.getSize() + " in " + right);
		ui.checkLayout();
	}

	private static float right(final Widget widget) {
		return widget.getOrigin().x() + widget.getSize().x();
	}

	@Test
	void theSlotAfterTheTabsFollowsThemThenStaysAtTheRightAndTheEndSlotStaysAtTheEnd() {
		final Button add = Button.create("+");
		final Button gear = Button.create("Gear");
		final TabView tabs = TabView.create().tab("One", page("Page 0")).afterTabs(add).barEnd(gear);
		final int[] added = { 1 };
		add.onClick(() -> {
			tabs.tab("Chapter number " + added[0], page("Page " + added[0]));
			tabs.select(tabs.getTabCount() - 1);
			added[0]++;
		});
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tabs").size(500, 300).content(tabs));
		assertSame(add, tabs.getAfterTabs());
		assertSame(gear, tabs.getBarEnd());
		// few tabs: the "+" right after the last one, the gear at the far right
		assertEquals(right(ui.button("One")), add.getOrigin().x(), 1.0f, "the + follows the last tab");
		assertEquals(right(tabs), right(gear), 1.0f, "the gear at the end of the bar");
		ui.click(add);
		ui.frame();
		assertEquals(2, tabs.getTabCount());
		assertEquals(1, tabs.getSelectedIndex());
		assertEquals(right(ui.button("Chapter number 1")), add.getOrigin().x(), 1.0f, "it follows the new last tab");
		// many tabs: the strip scrolls, the + stays just before the gear, the new tab comes into view
		for (int iii = 0; iii < 10; iii++) {
			ui.click(add);
			ui.frame();
		}
		assertEquals(12, tabs.getTabCount());
		assertEquals(gear.getOrigin().x(), right(add), 1.0f, "the + stays at the right end of the strip");
		assertEquals(right(tabs), right(gear), 1.0f);
		final Button last = ui.button("Chapter number 11");
		assertTrue(right(last) <= add.getOrigin().x() + 0.5f, "the tab added is scrolled into view, left of the +");
		assertTrue(last.getOrigin().x() >= tabs.getOrigin().x() - 0.5f);
		assertTrue(last.isChecked());
		// an empty slot leaves the bar
		tabs.setBarEnd(null);
		ui.frame();
		assertTrue(TestAccess.parentOf(gear) == null, "the gear left the bar");
		assertEquals(right(tabs), right(add), 1.0f, "the strip and the + take the room");
		ui.checkLayout();
	}

	@Test
	void theSlotsAreTabStopsAfterTheBar() {
		final Button add = Button.create("+");
		final Button gear = Button.create("Gear");
		final Button inside = Button.create("Inside");
		final TabView tabs = TabView.create().tab("One", inside).tab("Two", page("Two")).afterTabs(add).barEnd(gear);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tabs").size(500, 300).content(tabs));
		ui.button("One").requestFocus();
		ui.frame();
		ui.press("tab");
		assertSame(add, ui.getFocusedWidget(), "after the tab of the bar: the slot after the tabs");
		ui.press("tab");
		assertSame(gear, ui.getFocusedWidget(), "then the slot at the end");
		ui.press("tab");
		assertSame(inside, ui.getFocusedWidget(), "then the page");
		ui.press("shift+tab").press("shift+tab").press("shift+tab");
		assertSame(ui.button("One"), ui.getFocusedWidget());
		// Ctrl+Tab from a slot shows the next page; the focus stays on the slot
		gear.requestFocus();
		ui.press("ctrl+tab");
		assertEquals(1, tabs.getSelectedIndex());
		assertSame(gear, ui.getFocusedWidget());
		// the bar under the pages: the page first, then the tab, then the slots
		tabs.select(0);
		tabs.setTabsAtBottom(true);
		inside.requestFocus();
		ui.frame();
		ui.press("tab");
		assertSame(ui.button("One"), ui.getFocusedWidget());
		ui.press("tab");
		assertSame(add, ui.getFocusedWidget());
		ui.press("tab");
		assertSame(gear, ui.getFocusedWidget());
	}

	@Test
	void theBarGoesUnderThePages() {
		final TabView tabs = TabView.create().tab("One", page("First")).tab("Two", page("Second")).tabsAtBottom(true);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tabs").size(400, 300).content(tabs));
		final Label first = ui.find(Label.class, label -> "First".equals(label.getText()));
		assertNotNull(first);
		// y goes up: the tab is under the page
		assertTrue(ui.button("One").getOrigin().y() < first.getOrigin().y());
		tabs.removeTab(0);
		ui.frame();
		assertEquals(1, tabs.getTabCount());
		assertEquals(0, tabs.getSelectedIndex());
		assertFalse(shown(ui, "First"));
		assertTrue(shown(ui, "Second"));
	}

	@Test
	void aPageHiddenByTheCodeGivesItsFocusAway() {
		final TextField field = TextField.create();
		final TextField other = TextField.create();
		final TabView tabs = TabView.create().tab("One", field).tab("Two", page("Second")).tab("Three", other);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tabs").size(400, 300).content(tabs));
		field.requestFocus();
		ui.frame();
		assertTrue(field.isFocused());
		tabs.select(1);
		ui.frame();
		assertFalse(field.isFocused(), "no focus on a widget the user cannot see");
		assertSame(ui.button("Two"), ui.getFocusedWidget(), "the tab of the page shown takes it");
		// a removed page too
		tabs.select(2);
		other.requestFocus();
		ui.frame();
		assertTrue(other.isFocused());
		tabs.removeTab(2);
		ui.frame();
		assertFalse(other.isFocused());
		assertSame(ui.button("Two"), ui.getFocusedWidget());
	}
}
