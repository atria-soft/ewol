/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicLong;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.RadioMark;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The mark of a radio: its ring and dot from the theme, the dot that grows, the halo under the pointer. */
class RadioMarkTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		ThemeManager.setAnimations(false);
		ThemeManager.setAnimationClock(null);
		HeadlessUi.reset();
	}

	private static RadioGroup<String> group() {
		return RadioGroup.<String>vertical().add("a", "Apple").add("b", "Berry");
	}

	private static HeadlessUi show(final RadioGroup<String> radios) {
		return HeadlessUi.show(() -> Window.create("Radio").size(300, 300).content(Column.of(radios)));
	}

	private static RadioMark mark(final RadioGroup<String> radios, final int index) {
		return radios.getRadioButtons().get(index).getIndicator();
	}

	@Test
	void theStockThemeGivesTheRingTheDotAndTheHalo() {
		final Style style = ThemeManager.style("RadioMark");
		assertEquals(2.0f, style.number("ring-width", StyleState.NORMAL, 0.0f), 1e-6f);
		assertEquals(0.5f, style.number("dot-scale", StyleState.NORMAL, 0.0f), 1e-6f);
		assertEquals(2.0f, style.number("focus-offset", StyleState.NORMAL, 0.0f), 1e-6f, "the focus ring lies 2 out of the frame");
		assertEquals(0.0f, style.number("outline-offset", StyleState.FOCUSED, 0.0f), 1e-6f, "no literal offset left in the focused state");
		assertEquals(0.0f, style.color("halo-color", StyleState.NORMAL, Color.NONE).a(), 1e-6f, "no halo at rest");
		assertTrue(style.color("halo-color", StyleState.HOVER, null).a() > 0.0f, "a halo under the pointer");
		assertEquals(style.color("dot-color", StyleState.CHECKED, null), style.color("ring-color", StyleState.CHECKED, null),
				"checked, the ring takes the accent of the dot");
	}

	@Test
	void theDotGrowsWhenTheUserChoosesAndShrinksOnTheOther() {
		final AtomicLong clock = new AtomicLong(1_000_000_000L);
		final RadioGroup<String> radios = group();
		final HeadlessUi ui = show(radios);
		ui.select(radios, "a");
		final RadioMark first = mark(radios, 0);
		final RadioMark second = mark(radios, 1);
		assertEquals(1.0f, first.getDotGrowth(), 1e-6f, "the code's choice: the whole dot at once");
		assertEquals(0.0f, second.getDotGrowth(), 1e-6f);
		ThemeManager.setAnimations(true);
		ThemeManager.setAnimationClock(clock::get);
		ui.click(second);
		ui.frame();
		assertTrue(second.isGrowing(), "the user's choice grows the dot");
		assertTrue(first.isGrowing(), "and shrinks the one it replaces");
		assertEquals(0.0f, second.getDotGrowth(), 1e-6f, "from nothing");
		assertEquals(1.0f, first.getDotGrowth(), 1e-6f, "from its whole size");
		clock.addAndGet(70_000_000L);
		ui.frame();
		assertTrue(second.getDotGrowth() > 0.0f && second.getDotGrowth() < 1.0f, "halfway: " + second.getDotGrowth());
		assertTrue(first.getDotGrowth() > 0.0f && first.getDotGrowth() < 1.0f, "halfway: " + first.getDotGrowth());
		clock.addAndGet(1_000_000_000L);
		ui.frame();
		ui.frame();
		assertFalse(second.isGrowing(), "grown at the end");
		assertEquals(1.0f, second.getDotGrowth(), 1e-6f);
		assertEquals(0.0f, first.getDotGrowth(), 1e-6f);
		ThemeManager.setAnimations(false);
		ui.click(first);
		ui.frame();
		assertFalse(first.isGrowing(), "no growth when the animations are off");
		assertEquals(1.0f, first.getDotGrowth(), 1e-6f);
	}

	@Test
	void theHaloFollowsThePointer() {
		final RadioGroup<String> radios = group();
		final HeadlessUi ui = show(radios);
		final RadioMark mark = mark(radios, 0);
		ui.frame();
		assertFalse(mark.isHaloShown(), "no halo at rest");
		ui.hover(mark);
		ui.frame();
		assertTrue(mark.isHaloShown(), "a halo under the pointer");
		ui.pointerMove(new Vector2f(290.0f, 10.0f));
		ui.frame();
		assertFalse(mark.isHaloShown(), "gone with the pointer");
	}
}
