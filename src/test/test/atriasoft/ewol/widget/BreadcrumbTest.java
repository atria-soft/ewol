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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeKeys;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Breadcrumb;
import org.atriasoft.ewol.widget.Breadcrumb.Item;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.Menu;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The breadcrumb: a link per item, the last one current, a menu for what does not fit, SELECT for the user only. */
class BreadcrumbTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		ETranslate.setLanguage(null);
		HeadlessUi.reset();
	}

	private static List<Item> items() {
		return List.of(Item.of("Home"), Item.of("Projects"), Item.of("Atria"), Item.of("Ewol"), Item.of("Widgets"),
				Item.withValue("Breadcrumb", 42));
	}

	private static HeadlessUi show(final Breadcrumb crumb, final int width) {
		return HeadlessUi.show(() -> Window.create("Breadcrumb").size(width, 200).content(crumb));
	}

	@Test
	void aClickOnALinkEmitsItsIndexButNotTheCurrentItem() {
		final List<Integer> events = new ArrayList<>();
		final Breadcrumb crumb = Breadcrumb.create().onSelect(events::add);
		crumb.setItems(items());
		final HeadlessUi ui = show(crumb, 900);
		assertEquals(0, crumb.getCollapsedCount());
		ui.click(ui.button("Projects"));
		assertEquals(List.of(1), events);
		ui.click(ui.button("Breadcrumb"));
		assertEquals(List.of(1), events, "the current item is not a link");
		assertFalse(ui.button("Breadcrumb").isFocusable() && ui.button("Breadcrumb").isTabStop());
		ui.checkLayout();
	}

	@Test
	void setItemsNeverEmitsAndKeepsTheValue() {
		final List<Integer> events = new ArrayList<>();
		final Breadcrumb crumb = Breadcrumb.create().onSelect(events::add);
		final HeadlessUi ui = show(crumb, 900);
		crumb.setItems(items());
		ui.frame();
		assertEquals(List.of(), events);
		assertEquals(6, crumb.getItems().size());
		assertEquals(42, crumb.getItems().get(5).value());
		crumb.setItems(List.of(Item.of("Only")));
		ui.frame();
		assertEquals(1, crumb.getItems().size());
		assertEquals(List.of(), events);
	}

	@Test
	void theMiddleItemsCollapseInANarrowWindowAndOpenAMenu() {
		final List<Integer> events = new ArrayList<>();
		final Breadcrumb crumb = Breadcrumb.create().onSelect(events::add);
		crumb.setItems(items());
		final HeadlessUi ui = show(crumb, 900);
		assertEquals(0, crumb.getCollapsedCount());
		ui.resize(260, 200);
		ui.frame();
		final int hidden = crumb.getCollapsedCount();
		assertTrue(hidden >= 1, "some items collapsed: " + hidden);
		assertEquals(1, ui.findAll(Button.class, b -> b.isVisible() && "Home".equals(textOf(b))).size(),
				"the first item stays");
		assertEquals(1, ui.findAll(Button.class, b -> b.isVisible() && "Breadcrumb".equals(textOf(b))).size(),
				"the last item stays");
		ui.click(ui.button("…"));
		final Menu menu = ui.find(Menu.class);
		assertNotNull(menu);
		assertEquals(hidden, menu.getItems().size());
		final String first = menu.getItems().get(0).getText();
		assertEquals("Projects", first);
		ui.selectMenuItem(first);
		assertEquals(List.of(1), events);
		// wide again: everything is back
		ui.resize(900, 200);
		ui.frame();
		assertEquals(0, crumb.getCollapsedCount());
	}

	private static List<Button> shownButtons(final HeadlessUi ui, final String text) {
		return ui.findAll(Button.class, b -> b.isVisible() && text.equals(textOf(b)));
	}

	@Test
	void anEmptiedBreadcrumbHidesTheMoreButtonAndItsSeparator() {
		final Breadcrumb crumb = Breadcrumb.create();
		crumb.setItems(items());
		final HeadlessUi ui = show(crumb, 900);
		ui.resize(260, 200);
		ui.frame();
		assertEquals(1, shownButtons(ui, "…").size(), "collapsed: the button shows");
		crumb.setItems(List.of());
		ui.frame();
		assertEquals(0, shownButtons(ui, "…").size(), "nothing to fold: no button");
		assertEquals(0, crumb.getCollapsedCount());
		assertEquals(0, ui.findAll(Icon.class, Widget::isVisible).size(), "nor separator");
		ui.checkLayout();
	}

	@Test
	void theLeastWidthIsTheCollapsedLine() {
		final Breadcrumb crumb = Breadcrumb.create();
		crumb.setItems(List.of(Item.of("Aaa"), Item.of("Bbb"), Item.of("Ccc"), Item.of("Ddd")));
		final HeadlessUi ui = show(crumb, 900);
		ui.resize(20, 200);
		ui.frame();
		assertEquals(2, crumb.getCollapsedCount());
		final Button last = ui.button("Ddd");
		final float used = last.getOrigin().x() + last.getSize().x() - crumb.getOrigin().x();
		assertEquals(used, crumb.getMeasuredMinSize().x(), 0.5f, "the last separator counts once");
	}

	@Test
	void aThemeSwitchChangesTheSeparatorsAndTheGapOfTheIcons() {
		final Breadcrumb crumb = Breadcrumb.create();
		crumb.setItems(List.of(Item.of("Home", "home"), Item.of("Projects"), Item.of("Atria"), Item.of("Ewol")));
		final HeadlessUi ui = show(crumb, 900);
		assertEquals(0, ui.findAll(Label.class, label -> "/".equals(label.getText())).size(), "chevrons");
		assertEquals(6.0f, ui.findAll(Row.class).get(0).getGap());
		ThemeManager.set(Theme.parse("""
				{ "extends": "light", "styles": {
				  "Breadcrumb": { "separator-text": "/" },
				  "Breadcrumb.item": { "gap": 20 } } }
				"""));
		ui.frame();
		assertEquals(3, ui.findAll(Label.class, label -> "/".equals(label.getText())).size(), "a slash between the items");
		assertEquals(20.0f, ui.findAll(Row.class).get(0).getGap());
		ui.resize(260, 200);
		ui.frame();
		assertEquals(1, shownButtons(ui, "…").size());
		// a slash before each shown item but the first, and one before the more button
		assertEquals(4 - crumb.getCollapsedCount(), ui.findAll(Label.class, label -> label.isVisible() && "/".equals(label.getText())).size(),
				"the one before the more button too");
		ui.checkLayout();
	}

	@Test
	void theSeparatorTextKeyLeavesTheColorKeyOfTheOtherWidgetsAlone() {
		assertEquals(ThemeKeys.Type.PARSED, ThemeKeys.get("separator-text").type());
		assertEquals(ThemeKeys.Type.COLOR, ThemeKeys.get("separator").type());
	}

	private static String textOf(final Widget widget) {
		if (widget instanceof final Label label) {
			return label.getText();
		}
		for (final Widget child : TestAccess.treeChildren(widget)) {
			final String text = textOf(child);
			if (!text.isEmpty()) {
				return text;
			}
		}
		return "";
	}

	@Test
	void theArrowsMoveBetweenTheLinks() {
		final List<Integer> events = new ArrayList<>();
		final Breadcrumb crumb = Breadcrumb.create().onSelect(events::add);
		crumb.setItems(items());
		final HeadlessUi ui = show(crumb, 900);
		ui.button("Home").requestFocus();
		ui.frame();
		ui.press("right");
		assertSame(ui.button("Projects"), ui.getFocusedWidget());
		ui.press("end");
		assertSame(ui.button("Widgets"), ui.getFocusedWidget(), "the last link: the current item is not reachable");
		ui.press("left");
		assertSame(ui.button("Ewol"), ui.getFocusedWidget());
		ui.press("home");
		assertSame(ui.button("Home"), ui.getFocusedWidget());
		ui.press("left");
		assertSame(ui.button("Home"), ui.getFocusedWidget());
		ui.press("enter");
		assertEquals(List.of(0), events);
	}
}
