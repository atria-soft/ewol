/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TabPlacement;
import org.atriasoft.ewol.widget.TabView;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The tab view's bar on four sides, the icon tabs and the closable tabs. */
class TabViewSideTest {
	private static final String CLOSE_TOOLTIP = "_T{ewol.tabview.close}";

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

	private static TabView threeTabs() {
		return TabView.create()
				.tab("General", page("General page"))
				.tab("Audio", page("Audio page"))
				.tab("Video", page("Video page"));
	}

	private static HeadlessUi show(final TabView tabs) {
		return HeadlessUi.show(() -> Window.create("Tabs").size(500, 300).content(tabs));
	}

	private static Label pageLabel(final HeadlessUi ui, final String text) {
		return ui.findAll(Label.class, label -> text.equals(label.getText())).get(0);
	}

	private static List<Icon> crosses(final HeadlessUi ui) {
		return ui.findAll(Icon.class, icon -> CLOSE_TOOLTIP.equals(icon.getTooltip()));
	}

	private static boolean hidden(final Icon cross) {
		return Color.NONE.equals(cross.getTint());
	}

	// ---- placement ----

	@Test
	void theBarStandsOnTheFourSides() {
		final TabView tabs = threeTabs();
		final HeadlessUi ui = show(tabs);
		assertEquals(TabPlacement.TOP, tabs.getTabPlacement());
		final Widget general = ui.button("General");
		final Widget audio = ui.button("Audio");
		final Widget pageText = pageLabel(ui, "General page");
		assertTrue(general.getOrigin().y() > pageText.getOrigin().y());
		assertEquals(general.getOrigin().y(), audio.getOrigin().y(), 0.5f);
		assertTrue(audio.getOrigin().x() > general.getOrigin().x());

		tabs.tabsAt(TabPlacement.BOTTOM);
		ui.frame();
		assertTrue(tabs.isTabsAtBottom());
		assertTrue(ui.button("General").getOrigin().y() < pageLabel(ui, "General page").getOrigin().y());

		tabs.tabsAt(TabPlacement.LEFT);
		ui.frame();
		assertFalse(tabs.isTabsAtBottom());
		assertEquals(TabPlacement.LEFT, tabs.getTabPlacement());
		final Widget first = ui.button("General");
		final Widget second = ui.button("Audio");
		final Widget third = ui.button("Video");
		assertTrue(first.getOrigin().x() < pageLabel(ui, "General page").getOrigin().x());
		assertEquals(first.getOrigin().x(), second.getOrigin().x(), 0.5f);
		assertEquals(first.getSize().x(), second.getSize().x(), 0.5f);
		assertEquals(first.getSize().x(), third.getSize().x(), 0.5f);
		assertTrue(first.getOrigin().y() > second.getOrigin().y());
		assertTrue(second.getOrigin().y() > third.getOrigin().y());
		ui.checkLayout();

		tabs.tabsAt(TabPlacement.RIGHT);
		ui.frame();
		assertTrue(ui.button("General").getOrigin().x() > pageLabel(ui, "General page").getOrigin().x());
		ui.checkLayout();

		// back to the top: the same strip as before
		tabs.setTabsAtBottom(false);
		ui.frame();
		assertEquals(TabPlacement.TOP, tabs.getTabPlacement());
		assertEquals(ui.button("General").getOrigin().y(), ui.button("Audio").getOrigin().y(), 0.5f);
		ui.checkLayout();
	}

	@Test
	void theTabsAtTheSidesStillChoosePages() {
		final List<Integer> events = new ArrayList<>();
		final TabView tabs = threeTabs().tabsAt(TabPlacement.LEFT).onChange(events::add);
		final HeadlessUi ui = show(tabs);
		ui.click(ui.button("Video"));
		assertEquals(2, tabs.getSelectedIndex());
		assertEquals(List.of(2), events);
		assertTrue(ui.button("Video").isChecked());
		assertFalse(ui.findAll(Label.class, label -> "Video page".equals(label.getText())).isEmpty());
	}

	@Test
	void aLongTextIsCutWithAnEllipsisAndGetsATooltip() {
		final String longText = "A very long title of a tab that cannot fit in the bar of a view at the side";
		final TabView tabs = TabView.create()
				.tab("Short", page("One"))
				.tab(longText, page("Two"))
				.tabsAt(TabPlacement.LEFT);
		final HeadlessUi ui = show(tabs);
		final List<Button> buttons = ui.findAll(Button.class);
		final Button shortTab = buttons.get(0);
		final Button longTab = buttons.get(1);
		assertTrue(longTab.getSize().x() <= 220.0f + 0.5f, "the bar is at most side-max-width: " + longTab.getSize().x());
		assertEquals(shortTab.getSize().x(), longTab.getSize().x(), 0.5f);
		final String shown = ((Label) longTab.getContent()).getText();
		assertTrue(shown.endsWith("…"), shown);
		assertTrue(longText.startsWith(shown.substring(0, shown.length() - 1)), shown);
		assertEquals(longText, longTab.getTooltip());
		assertNull(shortTab.getTooltip());
		assertEquals(longText, tabs.getTabText(1));
		// a short text only: the bar is as wide as the tab, but not under side-min-width
		final TabView small = TabView.create().tab("A", page("One")).tab("B", page("Two")).tabsAt(TabPlacement.LEFT);
		final HeadlessUi smallUi = show(small);
		assertTrue(smallUi.findAll(Button.class).get(0).getSize().x() >= 80.0f - 0.5f);
		smallUi.checkLayout();
	}

	@Test
	void aBarOfManyTabsScrollsAndTheChosenOneComesIntoView() {
		final TabView tabs = TabView.create().tabsAt(TabPlacement.LEFT);
		for (int iii = 0; iii < 30; iii++) {
			tabs.tab("Tab " + iii, page("Page " + iii));
		}
		final HeadlessUi ui = show(tabs);
		final float top = tabs.getOrigin().y() + tabs.getSize().y();
		final Button last = ui.button("Tab 29");
		assertTrue(last.getOrigin().y() < tabs.getOrigin().y(), "the last tab starts out of the view");
		tabs.select(29);
		ui.frame();
		ui.frame();
		final Button shownLast = ui.button("Tab 29");
		assertTrue(shownLast.getOrigin().y() >= tabs.getOrigin().y() - 0.5f, "the chosen tab is in view");
		assertTrue(shownLast.getOrigin().y() + shownLast.getSize().y() <= top + 0.5f);
		tabs.select(0);
		ui.frame();
		ui.frame();
		final Button shownFirst = ui.button("Tab 0");
		assertTrue(shownFirst.getOrigin().y() + shownFirst.getSize().y() <= top + 0.5f);
		assertTrue(shownFirst.getOrigin().y() >= tabs.getOrigin().y());
	}

	@Test
	void theKeysOfASideBarAreUpDownHomeAndEnd() {
		final List<Integer> events = new ArrayList<>();
		final TabView tabs = threeTabs().tabsAt(TabPlacement.LEFT).onChange(events::add);
		final HeadlessUi ui = show(tabs);
		ui.button("General").requestFocus();
		ui.frame();
		ui.press("right");
		ui.press("left");
		assertEquals(0, tabs.getSelectedIndex());
		ui.press("down");
		assertEquals(1, tabs.getSelectedIndex());
		assertSame(ui.button("Audio"), ui.getFocusedWidget());
		ui.press("end");
		assertEquals(2, tabs.getSelectedIndex());
		ui.press("down");
		assertEquals(2, tabs.getSelectedIndex());
		ui.press("up");
		assertEquals(1, tabs.getSelectedIndex());
		ui.press("home");
		assertEquals(0, tabs.getSelectedIndex());
		assertEquals(List.of(1, 2, 1, 0), events);
		// Left and Right still move along a bar on top
		tabs.tabsAt(TabPlacement.TOP);
		ui.frame();
		ui.press("right");
		assertEquals(1, tabs.getSelectedIndex());
		ui.press("down");
		assertEquals(1, tabs.getSelectedIndex());
	}

	@Test
	void aSideBarIsOneTabStop() {
		final Button inside = Button.create("Inside");
		final Button after = Button.create("After");
		final TabView tabs = TabView.create()
				.tab("General", inside)
				.tab("Audio", page("Audio page"))
				.tab("Video", page("Video page"))
				.tabsAt(TabPlacement.RIGHT);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tabs").size(500, 300)
				.content(Column.of(tabs, after)));
		// the bar at the right comes after the page in the order of the focus
		ui.button("General").requestFocus();
		ui.frame();
		ui.press("tab");
		assertSame(after, ui.getFocusedWidget());
		ui.press("shift+tab");
		assertSame(ui.button("General"), ui.getFocusedWidget());
		ui.press("shift+tab");
		assertSame(inside, ui.getFocusedWidget());
	}

	@Test
	void theSlotsFollowTheSideBar() {
		final Button plus = Button.create("+");
		final Button gear = Button.create("Gear");
		final TabView tabs = threeTabs().tabsAt(TabPlacement.LEFT).afterTabs(plus).barEnd(gear);
		final HeadlessUi ui = show(tabs);
		final Widget last = ui.button("Video");
		assertTrue(plus.getOrigin().y() < last.getOrigin().y(), "the slot is under the last tab");
		assertTrue(plus.getOrigin().y() > gear.getOrigin().y(), "the end slot is at the foot");
		assertTrue(gear.getOrigin().y() < tabs.getOrigin().y() + 40.0f, "the end slot sits at the foot of the bar");
		ui.checkLayout();
		// the slots go back to the row of a top bar
		tabs.tabsAt(TabPlacement.TOP);
		ui.frame();
		assertTrue(plus.getOrigin().x() > ui.button("Video").getOrigin().x());
		assertTrue(gear.getOrigin().x() > plus.getOrigin().x());
		ui.checkLayout();
	}

	// ---- icons ----

	@Test
	void aTabWithAnIconShowsItBeforeTheText() {
		final TabView tabs = TabView.create()
				.tab("General", "home", page("One"))
				.tab("Audio", page("Two"));
		final HeadlessUi ui = show(tabs);
		assertEquals("home", tabs.getTabIcon(0));
		assertNull(tabs.getTabIcon(1));
		final List<Icon> icons = ui.findAll(Icon.class);
		assertEquals(1, icons.size());
		final Icon icon = icons.get(0);
		assertEquals(16.0f, icon.getIconSize(), 0.01f);
		assertEquals(16.0f, icon.getSize().x(), 0.5f);
		final Button general = ui.button("General");
		assertTrue(icon.getOrigin().x() < ui.findAll(Label.class, label -> "General".equals(label.getText())).get(0).getOrigin().x());
		assertTrue(icon.getOrigin().x() >= general.getOrigin().x());
		assertEquals("General", tabs.getTabText(0));
		// the colour follows the text of the tab: the one shown and the others differ
		final Color chosen = icon.getTint();
		tabs.setTabIcon(1, "settings");
		ui.frame();
		final Icon other = ui.findAll(Icon.class).get(1);
		assertNotEquals(chosen, other.getTint());
		final Color enabled = other.getTint();
		tabs.setTabDisabled(1, true);
		ui.frame();
		assertNotEquals(enabled, other.getTint(), "a disabled tab dims its icon with its text");
		tabs.setTabIcon(0, null);
		ui.frame();
		assertNull(tabs.getTabIcon(0));
		assertEquals(1, ui.findAll(Icon.class).size());
		ui.checkLayout();
	}

	@Test
	void anIconTabHasNoTextButATooltip() {
		final TabView tabs = TabView.create()
				.iconTab("home", "Home", page("One"))
				.iconTab("settings", "Settings", page("Two"));
		final HeadlessUi ui = show(tabs);
		assertEquals("Home", tabs.getTabText(0));
		assertEquals(2, ui.findAll(Icon.class).size());
		assertTrue(ui.findAll(Label.class, label -> "Home".equals(label.getText())).isEmpty());
		final List<Button> buttons = ui.findAll(Button.class);
		assertEquals("Home", buttons.get(0).getTooltip());
		assertEquals("Settings", buttons.get(1).getTooltip());
		ui.click(buttons.get(1));
		assertEquals(1, tabs.getSelectedIndex());
		tabs.tabsAt(TabPlacement.LEFT);
		ui.frame();
		ui.checkLayout();
	}

	// ---- closing ----

	@Test
	void theCrossShowsOnTheChosenAndTheHoveredTabAndKeepsItsRoom() {
		final TabView tabs = TabView.create().closableTabs(true)
				.tab("General", page("One"))
				.tab("Audio", page("Two"))
				.tab("Video", page("Three"));
		final HeadlessUi ui = show(tabs);
		List<Icon> crosses = crosses(ui);
		assertEquals(3, crosses.size());
		assertTrue(tabs.isTabClosable(0));
		assertFalse(hidden(crosses.get(0)));
		assertTrue(hidden(crosses.get(1)));
		assertTrue(hidden(crosses.get(2)));
		final float width = ui.button("Audio").getSize().x();
		ui.hover(ui.button("Audio"));
		assertFalse(hidden(crosses(ui).get(1)));
		assertEquals(width, ui.button("Audio").getSize().x(), 0.01f);
		assertEquals(14.0f, crosses(ui).get(1).getIconSize(), 0.01f);
		tabs.select(2);
		ui.hover(ui.button("General"));
		ui.pointerMove(new Vector2f(1.0f, 1.0f));
		crosses = crosses(ui);
		assertTrue(hidden(crosses.get(0)));
		assertFalse(hidden(crosses.get(2)));
		assertEquals("_T{ewol.tabview.close}", crosses.get(0).getTooltip());
	}

	@Test
	void theCrossAsksToCloseAndTheViewRemovesNothing() {
		final List<Integer> closes = new ArrayList<>();
		final List<Integer> changes = new ArrayList<>();
		final TabView tabs = TabView.create().closableTabs(true)
				.tab("General", page("One"))
				.tab("Audio", page("Two"))
				.tab("Video", page("Three"))
				.onClose(closes::add)
				.onChange(changes::add);
		final HeadlessUi ui = show(tabs);
		ui.click(crosses(ui).get(0));
		assertEquals(List.of(0), closes);
		assertEquals(3, tabs.getTabCount());
		// the cross of a tab that is not the chosen one: the click closes it and does not choose it
		ui.hover(ui.button("Video"));
		ui.click(crosses(ui).get(2));
		assertEquals(List.of(0, 2), closes);
		assertEquals(0, tabs.getSelectedIndex());
		assertEquals(List.of(), changes);
		assertEquals(3, tabs.getTabCount());
		// the application removes the tab: the one after it comes
		tabs.removeTab(0);
		ui.frame();
		assertEquals(2, tabs.getTabCount());
		assertEquals(List.of(0, 2), closes);
		assertEquals("Audio", tabs.getTabText(0));
		assertEquals(0, tabs.getSelectedIndex(), "the page shown was the one removed: the one after it comes");
		assertEquals(List.of(), changes, "a removal of the code is not a choice of the user");
		assertTrue(pageLabel(ui, "Two").isVisible(), "the page of the tab that came is shown");
		assertTrue(ui.findAll(Label.class, label -> "Three".equals(label.getText())).isEmpty(), "the other page stays hidden");
		assertTrue(ui.findAll(Label.class, label -> "One".equals(label.getText())).isEmpty(), "the page removed is gone");
	}

	@Test
	void aTabThatSlidesUnderARestingPointerShowsItsCrossAndTheOneLeftHidesIt() {
		final TabView tabs = TabView.create().closableTabs(true)
				.tab("Alpha", page("One"))
				.tab("Bravo", page("Two"))
				.tab("Charlie", page("Three"))
				.tab("Delta", page("Four"));
		final HeadlessUi ui = show(tabs);
		tabs.select(3);
		ui.frame();
		final Button bravo = ui.button("Bravo");
		ui.hover(bravo);
		assertFalse(hidden(crosses(ui).get(1)), "the pointer is on Bravo");
		final Vector2f at = new Vector2f(bravo.getOrigin().x() + bravo.getSize().x() / 2.0f,
				bravo.getOrigin().y() + bravo.getSize().y() / 2.0f);
		tabs.removeTab(0);
		ui.frame();
		ui.frame();
		final List<Button> buttons = ui.findAll(Button.class);
		final List<Icon> crosses = crosses(ui);
		assertEquals(3, buttons.size());
		int under = -1;
		for (int iii = 0; iii < buttons.size(); iii++) {
			final Button button = buttons.get(iii);
			if (at.x() >= button.getOrigin().x() && at.x() <= button.getOrigin().x() + button.getSize().x()
					&& at.y() >= button.getOrigin().y() && at.y() <= button.getOrigin().y() + button.getSize().y()) {
				under = iii;
			}
		}
		assertNotEquals(-1, under, "the pointer is over a tab");
		assertNotEquals(0, under, "and it is not Bravo, which slid away");
		for (int iii = 0; iii < buttons.size(); iii++) {
			final boolean expected = iii == tabs.getSelectedIndex() || iii == under;
			assertEquals(expected, !hidden(crosses.get(iii)), "the cross of the tab " + iii);
		}
	}

	@Test
	void aMiddleClickAndDeleteAskToCloseToo() {
		final List<Integer> closes = new ArrayList<>();
		final TabView tabs = TabView.create()
				.tab("General", page("One"))
				.tab("Audio", page("Two"))
				.tab("Video", page("Three"))
				.onClose(closes::add);
		final HeadlessUi ui = show(tabs);
		// no cross, no close
		ui.middleClick(ui.button("Audio"));
		assertEquals(List.of(), closes);
		tabs.setTabClosable(1, true);
		ui.frame();
		assertTrue(tabs.isTabClosable(1));
		assertFalse(tabs.isTabClosable(0));
		ui.middleClick(ui.button("Audio"));
		assertEquals(List.of(1), closes);
		assertEquals(0, tabs.getSelectedIndex());
		assertEquals(3, tabs.getTabCount());
		// Delete on the focused tab
		ui.button("Audio").requestFocus();
		ui.frame();
		ui.press("delete");
		assertEquals(List.of(1, 1), closes);
		ui.button("Video").requestFocus();
		ui.frame();
		ui.press("delete");
		assertEquals(List.of(1, 1), closes);
		assertEquals(3, tabs.getTabCount());
	}

	@Test
	void theSettersNeverAskToClose() {
		final List<Integer> closes = new ArrayList<>();
		final TabView tabs = threeTabs().onClose(closes::add);
		final HeadlessUi ui = show(tabs);
		tabs.setTabClosable(0, true);
		tabs.setTabIcon(1, "home");
		tabs.removeTab(2);
		ui.frame();
		assertEquals(List.of(), closes);
	}

	@Test
	void aClosableSideBarInAColumnSettles() {
		final Label status = Label.muted("Nothing closed");
		final TabView files = TabView.create().tabsAt(TabPlacement.LEFT).closableTabs(true)
				.tab("Main.java", "file", page("class Main {}"))
				.tab("Notes.txt", "file", page("Things to do"))
				.tab("Readme.md", "file", page("How to build it"));
		final Button add = Button.icon("add").tooltip("New file");
		add.onClick(() -> files.tab("New.txt", "file", page("A new file")));
		files.afterTabs(add);
		files.minSize(380, 160);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tabs").size(520, 320)
				.content(Column.of(files, status).gap(8)));
		for (int iii = 0; iii < 10; iii++) {
			ui.frame();
		}
		ui.checkLayout();
		ui.click(ui.button("Notes.txt"));
		ui.click(add);
		assertEquals(4, files.getTabCount(), "the button adds a tab");
		assertEquals("New.txt", files.getTabText(3));
		for (int iii = 0; iii < 10; iii++) {
			ui.frame();
		}
		ui.checkLayout();
		assertTrue(ui.button("New.txt").getSize().x() > 0.0f, "the new tab is laid out");
		final float width = ui.button("New.txt").getSize().x();
		for (int iii = 0; iii < 10; iii++) {
			ui.frame();
		}
		assertEquals(width, ui.button("New.txt").getSize().x(), 0.01f, "the layout settled");
	}

	@Test
	void aTextCutForASideBarIsWholeAgainOnATopBarWithNoTooltip() {
		final String longText = "A very long title of a tab that cannot fit in the bar of a view at the side";
		final TabView tabs = TabView.create()
				.tab("Short", page("One"))
				.tab(longText, page("Two"))
				.tabsAt(TabPlacement.LEFT);
		final HeadlessUi ui = show(tabs);
		final Button longTab = ui.findAll(Button.class).get(1);
		assertTrue(((Label) longTab.getContent()).getText().endsWith("…"));
		assertEquals(longText, longTab.getTooltip());
		tabs.setTabPlacement(TabPlacement.TOP);
		ui.frame();
		ui.frame();
		assertEquals(longText, ((Label) longTab.getContent()).getText(), "the text is not cut any more");
		assertNull(longTab.getTooltip(), "and the tooltip that carried it is gone");
		tabs.setTabPlacement(TabPlacement.RIGHT);
		ui.frame();
		ui.frame();
		assertTrue(((Label) longTab.getContent()).getText().endsWith("…"), "a side again: cut again");
		assertEquals(longText, longTab.getTooltip());
	}

	@Test
	void aCloseCrossWorksOnASideBar() {
		final List<Integer> closes = new ArrayList<>();
		final TabView tabs = TabView.create().closableTabs(true)
				.tab("General", "home", page("One"))
				.tab("Audio", "settings", page("Two"))
				.tabsAt(TabPlacement.RIGHT)
				.onClose(closes::add);
		final HeadlessUi ui = show(tabs);
		ui.click(crosses(ui).get(0));
		assertEquals(List.of(0), closes);
		ui.checkLayout();
	}
}
