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

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.FocusCause;
import org.atriasoft.ewol.widget.Toolbar;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The toolbar: items, tooltips, toggles, overflow in the ">>" menu and the arrows inside one tab stop. */
class ToolbarTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	private static Toolbar toolbar(final List<String> log) {
		final Toolbar bar = Toolbar.horizontal().stretch();
		for (int i = 0; i < 8; i++) {
			final String name = "Tool " + i;
			bar.button("b" + i, "check", name, () -> log.add(name));
		}
		return bar;
	}

	private static HeadlessUi show(final Toolbar bar, final float width) {
		return HeadlessUi.show(() -> Window.create("Toolbar").size(width, 300).content(Column.of(bar)));
	}

	@Test
	void everyItemShowsWhenThereIsRoom() {
		final List<String> log = new ArrayList<>();
		final Toolbar bar = toolbar(log);
		final HeadlessUi ui = show(bar, 900);
		assertEquals(8, bar.getItemCount());
		assertEquals(0, bar.getOverflowCount());
		ui.click(bar.getItemWidget("b3"));
		assertEquals(List.of("Tool 3"), log);
	}

	@Test
	void whatDoesNotFitGoesToTheMoreMenu() {
		final List<String> log = new ArrayList<>();
		final Toolbar bar = toolbar(log);
		final HeadlessUi ui = show(bar, 900);
		ui.resize(150, 300);
		ui.frame();
		assertTrue(bar.getOverflowCount() > 0, "overflow: " + bar.getOverflowCount());
		final Button more = ui.find(Button.class,
				(final Button button) -> button.getTooltip() != null && button.getTooltip().contains("toolbar.more"));
		ui.click(more);
		ui.selectMenuItem("Tool 7");
		assertEquals(List.of("Tool 7"), log);
		ui.resize(900, 300);
		ui.frame();
		assertEquals(0, bar.getOverflowCount());
	}

	@Test
	void aTooltipNamesTheActionAndItsKey() {
		final Toolbar bar = Toolbar.create().button("save", "check", "Save", "ctrl+s", () -> {
		});
		show(bar, 400);
		assertEquals("Save [Ctrl+S]", bar.getItemWidget("save").getTooltip());
	}

	@Test
	void aToggleReportsTheUserAndStaysSilentForTheCode() {
		final List<Boolean> events = new ArrayList<>();
		final Toolbar bar = Toolbar.create().toggle("grid", "check", "Grid", null, false, events::add);
		final HeadlessUi ui = show(bar, 400);
		bar.setToggled("grid", true);
		assertTrue(bar.isToggled("grid"));
		assertTrue(events.isEmpty());
		ui.click(bar.getItemWidget("grid"));
		assertFalse(bar.isToggled("grid"));
		assertEquals(List.of(false), events);
	}

	@Test
	void theArrowsMoveInsideOneTabStop() {
		final Toolbar bar = toolbar(new ArrayList<>());
		final HeadlessUi ui = show(bar, 900);
		bar.getItemWidget("b0").requestFocus(FocusCause.KEYBOARD);
		ui.frame();
		assertEquals(0, focusedIndex(bar, ui));
		ui.press("right");
		assertEquals(1, focusedIndex(bar, ui));
		ui.press("end");
		assertEquals(7, focusedIndex(bar, ui));
		ui.press("home");
		assertEquals(0, focusedIndex(bar, ui));
		ui.press("left");
		assertEquals(7, focusedIndex(bar, ui));
	}

	/** @return the number of the item that has the focus (b0 to b7), -1 for another widget */
	private static int focusedIndex(final Toolbar bar, final HeadlessUi ui) {
		for (int i = 0; i < 8; i++) {
			if (bar.getItemWidget("b" + i) == ui.getFocusedWidget()) {
				return i;
			}
		}
		return -1;
	}

	@Test
	void anItemTheApplicationHidesStaysHiddenAfterTheLayout() {
		final Toolbar bar = toolbar(new ArrayList<>());
		final HeadlessUi ui = show(bar, 900);
		bar.getItemWidget("b3").setVisible(false);
		ui.frame();
		ui.resize(901, 300);
		ui.frame();
		assertFalse(bar.getItemWidget("b3").isVisible(), "the layout showed the item again");
		assertFalse(bar.isItemVisible("b3"));
		assertTrue(bar.getItemWidget("b2").isVisible());
	}

	@Test
	void anItemHiddenByTheApplicationIsNotInTheMoreMenu() {
		final Toolbar bar = toolbar(new ArrayList<>());
		final HeadlessUi ui = show(bar, 900);
		ui.resize(150, 300);
		ui.frame();
		final int overflow = bar.getOverflowCount();
		assertTrue(overflow > 0);
		bar.setItemVisible("b7", false);
		ui.frame();
		assertEquals(overflow - 1, bar.getOverflowCount(), "a hidden item is not counted among the overflowed ones");
		ui.resize(900, 300);
		ui.frame();
		assertEquals(0, bar.getOverflowCount());
		assertFalse(bar.getItemWidget("b7").isVisible(), "the room gone back did not bring the hidden item back");
		bar.setItemVisible("b7", true);
		ui.frame();
		assertTrue(bar.getItemWidget("b7").isVisible());
		assertTrue(bar.isItemVisible("b7"));
	}

	@Test
	void theMoreButtonFitsInTheBarAtTheFirstOverflow() {
		final Toolbar bar = toolbar(new ArrayList<>());
		final HeadlessUi ui = show(bar, 900);
		ui.resize(150, 300);
		ui.frame();
		assertTrue(bar.getOverflowCount() > 0);
		final Button more = ui.find(Button.class,
				(final Button button) -> button.getTooltip() != null && button.getTooltip().contains("toolbar.more"));
		final float barRight = bar.getOrigin().x() + bar.getSize().x();
		assertTrue(more.getOrigin().x() + more.getSize().x() <= barRight + 0.5f,
				"the >> button ends at " + (more.getOrigin().x() + more.getSize().x()) + ", the bar at " + barRight);
		for (int i = 0; i < 8; i++) {
			final Button item = (Button) bar.getItemWidget("b" + i);
			if (item.isVisible()) {
				assertTrue(item.getOrigin().x() + item.getSize().x() <= more.getOrigin().x() + 0.5f,
						"b" + i + " overlaps the >> button");
			}
		}
	}

	@Test
	void anIdIsUsedOnce() {
		final Toolbar bar = Toolbar.create().button("a", "check", "A", () -> {
		});
		assertThrows(IllegalArgumentException.class, () -> bar.button("a", "check", "B", () -> {
		}));
	}
}
