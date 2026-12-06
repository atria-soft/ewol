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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.RadialItem;
import org.atriasoft.ewol.widget.RadialMenu;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The radial menu: the angles of the items, the hit test with its dead zone, the click and the hold modes, the stick, the
 * keys, the sub-ring, the clamp to the window edges, and events for the user only.
 */
class RadialMenuTest {
	private static final float CX = 400.0f;
	private static final float CY = 300.0f;

	private final List<String> events = new ArrayList<>();
	private RadialMenu menu;
	private HeadlessUi ui;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@BeforeEach
	void setUp() {
		ThemeManager.setAnimations(false);
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ThemeManager.setAnimations(true);
		ThemeManager.setAnimationClock(null);
	}

	private void show(final RadialItem... items) {
		this.menu = RadialMenu.create(items);
		this.menu.onSelect(item -> this.events.add("select:" + item.getLabel()));
		this.menu.onCancel(() -> this.events.add("cancel"));
		this.menu.onHover(item -> this.events.add("hover:" + item.getLabel()));
		this.ui = HeadlessUi.show(() -> Window.create("Radial").size(800, 600).content(Column.of(Button.create("Behind"))));
	}

	private void showFour() {
		show(RadialItem.of("A", "plus"), RadialItem.of("B", "home"), RadialItem.of("C", "delete"), RadialItem.of("D"));
	}

	private void open(final float x, final float y) {
		this.menu.open(this.ui.getWindow(), x, y);
		this.ui.frame();
	}

	/** A point of the ring: the direction of an item of a ring of four (0 up, 1 right, 2 down, 3 left), at a distance. */
	private static Vector2f dir(final int item, final float distance) {
		final float dx = item == 1 ? 1.0f : item == 3 ? -1.0f : 0.0f;
		final float dy = item == 0 ? 1.0f : item == 2 ? -1.0f : 0.0f;
		return new Vector2f(CX + dx * distance, CY + dy * distance);
	}

	private float mid() {
		return (this.menu.getInnerRadiusPx() + this.menu.getOuterRadiusPx()) * 0.5f;
	}

	private void click(final Vector2f point) {
		this.ui.pointerMove(point).pointerDown(point).pointerUp(point);
	}

	// ---- the maths ----

	@Test
	void itemsAreSpacedEvenlyClockwiseFromTheTop() {
		assertEquals(0.0, RadialMenu.itemAngle(0, 4), 1e-9);
		assertEquals(90.0, RadialMenu.itemAngle(1, 4), 1e-9);
		assertEquals(180.0, RadialMenu.itemAngle(2, 4), 1e-9);
		assertEquals(270.0, RadialMenu.itemAngle(3, 4), 1e-9);
		assertEquals(135.0, RadialMenu.itemAngle(3, 8), 1e-9);
		assertEquals(330.0, RadialMenu.itemAngle(11, 12), 1e-9);
		assertEquals(180.0, RadialMenu.itemAngle(1, 2), 1e-9);
	}

	@Test
	void hitTestFindsTheSliceAndHonoursTheDeadZone() {
		// the four slices, at the middle of the ring
		assertEquals(0, RadialMenu.itemAt(0, 100, 4, 50, 150, false));
		assertEquals(1, RadialMenu.itemAt(100, 0, 4, 50, 150, false));
		assertEquals(2, RadialMenu.itemAt(0, -100, 4, 50, 150, false));
		assertEquals(3, RadialMenu.itemAt(-100, 0, 4, 50, 150, false));
		// the dead zone, and beyond the ring
		assertEquals(-1, RadialMenu.itemAt(0, 10, 4, 50, 150, false));
		assertEquals(-1, RadialMenu.itemAt(0, 0, 4, 50, 150, true));
		assertEquals(-1, RadialMenu.itemAt(0, 200, 4, 50, 150, false));
		// the direction alone picks the slice without a bound
		assertEquals(0, RadialMenu.itemAt(0, 900, 4, 50, 150, true));
		assertEquals(1, RadialMenu.itemAt(900, 0, 4, 50, 150, true));
		// a slice is centered on its angle: eight items, 22 degrees is still the first, 23 the second
		assertEquals(0, RadialMenu.itemAtAngle(22.0, 8));
		assertEquals(1, RadialMenu.itemAtAngle(23.0, 8));
		assertEquals(0, RadialMenu.itemAtAngle(-22.0, 8));
		assertEquals(7, RadialMenu.itemAtAngle(-23.0, 8));
		assertEquals(0, RadialMenu.itemAtAngle(359.0, 8));
		assertEquals(0, RadialMenu.itemAtAngle(720.0, 8));
	}

	@Test
	void clampKeepsTheWholeRingInside() {
		assertEquals(400.0f, RadialMenu.clampCenter(400.0f, 0.0f, 800.0f, 150.0f));
		assertEquals(150.0f, RadialMenu.clampCenter(10.0f, 0.0f, 800.0f, 150.0f));
		assertEquals(650.0f, RadialMenu.clampCenter(790.0f, 0.0f, 800.0f, 150.0f));
		// a window smaller than the ring: its middle
		assertEquals(100.0f, RadialMenu.clampCenter(0.0f, 0.0f, 200.0f, 150.0f));
	}

	// ---- the items ----

	@Test
	void aRingHoldsTwoToTwelveItems() {
		assertThrows(IllegalArgumentException.class, () -> RadialMenu.create(RadialItem.of("one")));
		final RadialItem[] many = new RadialItem[13];
		for (int iii = 0; iii < many.length; iii++) {
			many[iii] = RadialItem.of("i" + iii);
		}
		assertThrows(IllegalArgumentException.class, () -> RadialMenu.create(many));
		assertThrows(IllegalArgumentException.class, () -> RadialItem.of("x").sub(RadialItem.of("only")));
		assertThrows(IllegalArgumentException.class, () -> RadialItem.of(null));
		// one level of sub-ring
		final RadialItem inner = RadialItem.of("in").sub(RadialItem.of("a"), RadialItem.of("b"));
		assertThrows(IllegalArgumentException.class, () -> RadialItem.of("out").sub(inner, RadialItem.of("c")));
		assertEquals(2, RadialMenu.create(RadialItem.of("a"), RadialItem.of("b")).getItems().size());
		assertEquals(12, RadialMenu.create(IntStream.range(0, 12).mapToObj(i -> RadialItem.of("i" + i))
				.toArray(RadialItem[]::new)).getItems().size());
	}

	@Test
	void openingWithoutItemsIsAnError() {
		this.menu = new RadialMenu();
		this.ui = HeadlessUi.show(() -> Window.create("Radial").size(800, 600).content(Column.of(Button.create("Behind"))));
		assertThrows(IllegalStateException.class, () -> this.menu.open(this.ui.getWindow(), 10.0f, 10.0f));
	}

	// ---- the opening and the silent API ----

	@Test
	void openAndCloseAreSilent() {
		showFour();
		open(CX, CY);
		assertTrue(this.menu.isShowing());
		assertEquals(CX, this.menu.getRingCenter().x(), 0.01f);
		assertEquals(CY, this.menu.getRingCenter().y(), 0.01f);
		assertEquals(-1, this.menu.getHighlightedIndex());
		this.menu.highlight(1);
		assertEquals(1, this.menu.getHighlightedIndex());
		assertEquals("B", this.menu.getHighlightedItem().getLabel());
		this.menu.close();
		this.ui.frame();
		assertFalse(this.menu.isShowing());
		open(CX, CY);
		assertEquals(-1, this.menu.getHighlightedIndex(), "a new opening starts with no highlight");
		this.menu.cancel();
		this.ui.frame();
		assertFalse(this.menu.isShowing());
		assertTrue(this.events.isEmpty(), "the API of the application emits nothing: " + this.events);
	}

	@Test
	void aDisabledItemCannotBeHighlightedByTheApi() {
		show(RadialItem.of("A"), RadialItem.of("B").disabled(true), RadialItem.of("C"));
		open(CX, CY);
		this.menu.highlight(1);
		assertEquals(-1, this.menu.getHighlightedIndex());
		this.menu.highlight(7);
		assertEquals(-1, this.menu.getHighlightedIndex());
		assertNull(this.menu.getHighlightedItem());
		assertTrue(this.events.isEmpty());
	}

	@Test
	void openingAgainWhileShownMovesTheRing() {
		showFour();
		open(CX, CY);
		this.menu.highlight(2);
		open(300.0f, 250.0f);
		assertEquals(300.0f, this.menu.getRingCenter().x(), 0.01f);
		assertEquals(250.0f, this.menu.getRingCenter().y(), 0.01f);
		assertEquals(-1, this.menu.getHighlightedIndex());
		assertEquals(1, this.ui.findAll(RadialMenu.class).size());
	}

	@Test
	void theRingStaysInsideTheWindow() {
		showFour();
		final float half = this.menu.getOuterRadiusPx() + this.menu.getEdgeMarginPx();
		open(5.0f, 5.0f);
		assertEquals(half, this.menu.getRingCenter().x(), 0.01f);
		assertEquals(half, this.menu.getRingCenter().y(), 0.01f);
		open(799.0f, 599.0f);
		assertEquals(800.0f - half, this.menu.getRingCenter().x(), 0.01f);
		assertEquals(600.0f - half, this.menu.getRingCenter().y(), 0.01f);
		open(CX, 3.0f);
		assertEquals(CX, this.menu.getRingCenter().x(), 0.01f);
		assertEquals(half, this.menu.getRingCenter().y(), 0.01f);
		// the slices follow the ring, not the point asked for
		this.ui.pointerMove(new Vector2f(CX, half + mid()));
		assertEquals(0, this.menu.getHighlightedIndex());
	}

	// ---- click mode ----

	@Test
	void hoveringAndClickingChoosesASlice() {
		showFour();
		open(CX, CY);
		this.ui.pointerMove(dir(1, mid()));
		assertEquals(1, this.menu.getHighlightedIndex());
		assertEquals(List.of("hover:B"), this.events);
		this.ui.pointerMove(dir(1, mid() + 5.0f));
		assertEquals(List.of("hover:B"), this.events, "the same item is no new hover");
		click(dir(2, mid()));
		assertEquals(List.of("hover:B", "hover:C", "select:C"), this.events);
		assertFalse(this.menu.isShowing(), "choosing closes the menu");
	}

	@Test
	void theDeadZoneAndTheOutsideCancel() {
		showFour();
		open(CX, CY);
		click(new Vector2f(CX + 5.0f, CY + 5.0f));
		assertEquals(List.of("cancel"), this.events);
		assertFalse(this.menu.isShowing());
		this.events.clear();
		open(CX, CY);
		click(dir(1, this.menu.getOuterRadiusPx() + 60.0f));
		assertEquals(List.of("cancel"), this.events, "a click outside the ring cancels");
		assertFalse(this.menu.isShowing());
	}

	@Test
	void escapeCancels() {
		showFour();
		open(CX, CY);
		this.ui.press("escape");
		assertEquals(List.of("cancel"), this.events);
		assertFalse(this.menu.isShowing());
	}

	@Test
	void aDisabledSliceIsNotChosenByAClick() {
		show(RadialItem.of("A"), RadialItem.of("B").disabled(true), RadialItem.of("C"), RadialItem.of("D"));
		open(CX, CY);
		click(dir(1, mid()));
		assertTrue(this.menu.isShowing());
		assertTrue(this.events.isEmpty(), "a disabled slice is no hover and no choice: " + this.events);
		assertEquals(-1, this.menu.getHighlightedIndex());
	}

	// ---- hold mode ----

	@Test
	void holdModeChoosesOnReleaseByDirectionBeyondTheRing() {
		showFour();
		this.menu.selectOnRelease(true);
		open(CX, CY);
		final Vector2f far = new Vector2f(CX - 300.0f, CY + 10.0f);
		this.ui.pointerMove(far);
		assertEquals(3, this.menu.getHighlightedIndex(), "the direction picks the slice, far beyond the outer radius");
		this.ui.pointerDown(far);
		assertTrue(this.menu.isShowing(), "pressing does not choose");
		this.ui.pointerUp(far);
		assertEquals(List.of("hover:D", "select:D"), this.events);
		assertFalse(this.menu.isShowing());
	}

	@Test
	void holdModeReleasedInTheDeadZoneCancels() {
		showFour();
		this.menu.selectOnRelease(true);
		open(CX, CY);
		this.ui.pointerMove(dir(1, mid()));
		this.ui.pointerMove(new Vector2f(CX + 4.0f, CY));
		assertEquals(-1, this.menu.getHighlightedIndex());
		this.ui.pointerDown(new Vector2f(CX + 4.0f, CY));
		this.ui.pointerUp(new Vector2f(CX + 4.0f, CY));
		assertEquals(List.of("hover:B", "cancel"), this.events);
		assertFalse(this.menu.isShowing());
	}

	@Test
	void holdModeEndsWithTheReleaseKey() {
		showFour();
		this.menu.selectOnRelease(true).releaseKey('Q');
		open(CX, CY);
		this.menu.pointAt(dir(2, 500.0f));
		assertEquals(2, this.menu.getHighlightedIndex());
		this.ui.press("q");
		assertEquals(List.of("hover:C", "select:C"), this.events);
		assertFalse(this.menu.isShowing());
	}

	@Test
	void holdModeReleaseWithoutAimCancels() {
		showFour();
		this.menu.selectOnRelease(true).releaseKey('q');
		open(CX, CY);
		this.ui.press("q");
		assertEquals(List.of("cancel"), this.events);
	}

	@Test
	void holdModeIgnoresTheRepeatedDownsOfTheReleaseKey() {
		showFour();
		this.menu.selectOnRelease(true).releaseKey('q');
		open(CX, CY);
		this.menu.pointAt(dir(2, 500.0f));
		// a held key arrives as downs flagged repeat (never as an up before the real release): they are nothing
		final EventEntry repeat = new EventEntry(new KeySpecial(), KeyKeyboard.CHARACTER, KeyStatus.down, 'q', true);
		for (int iii = 0; iii < 5; iii++) {
			assertTrue(TestAccess.onEventEntry(this.menu, repeat), "the repeat of the release key is used up");
		}
		assertTrue(this.menu.isShowing());
		assertEquals(List.of("hover:C"), this.events);
		// the real release ends the hold
		TestAccess.onEventEntry(this.menu, new EventEntry(new KeySpecial(), KeyKeyboard.CHARACTER, KeyStatus.up, 'q'));
		assertEquals(List.of("hover:C", "select:C"), this.events);
		assertFalse(this.menu.isShowing());
	}

	@Test
	void releaseIsNothingInClickMode() {
		showFour();
		open(CX, CY);
		this.menu.pointAt(dir(1, mid()));
		this.menu.release();
		assertTrue(this.menu.isShowing());
	}

	// ---- the stick ----

	@Test
	void theStickAimsLikeThePointer() {
		showFour();
		open(CX, CY);
		this.menu.aim(0.0, 1.0);
		assertEquals(0, this.menu.getHighlightedIndex());
		this.menu.aim(1.0, 0.0);
		assertEquals(1, this.menu.getHighlightedIndex());
		this.menu.aim(0.5, -1.0);
		assertEquals(2, this.menu.getHighlightedIndex());
		this.menu.aim(-1.0, 0.0);
		assertEquals(3, this.menu.getHighlightedIndex());
		this.menu.aim(0.1, 0.1);
		assertEquals(-1, this.menu.getHighlightedIndex(), "a stick at rest points at no item");
		assertEquals(List.of("hover:A", "hover:B", "hover:C", "hover:D"), this.events);
		this.menu.aim(0.0, 1.0);
		this.menu.confirm();
		assertEquals("select:A", this.events.get(this.events.size() - 1));
		assertFalse(this.menu.isShowing());
	}

	@Test
	void theStickSkipsADisabledItem() {
		show(RadialItem.of("A"), RadialItem.of("B").disabled(true), RadialItem.of("C"), RadialItem.of("D"));
		open(CX, CY);
		this.menu.aim(1.0, 0.0);
		assertEquals(-1, this.menu.getHighlightedIndex());
		this.menu.confirm();
		assertTrue(this.menu.isShowing());
		assertTrue(this.events.isEmpty());
	}

	// ---- the keyboard ----

	@Test
	void arrowsMoveTheHighlightAroundTheRingAndEnterChooses() {
		showFour();
		open(CX, CY);
		this.ui.press("down");
		assertEquals(0, this.menu.getHighlightedIndex());
		this.ui.press("right");
		assertEquals(1, this.menu.getHighlightedIndex());
		this.ui.press("up");
		assertEquals(0, this.menu.getHighlightedIndex());
		this.ui.press("left");
		assertEquals(3, this.menu.getHighlightedIndex(), "the ring wraps round");
		this.ui.press("enter");
		assertEquals(List.of("hover:A", "hover:B", "hover:A", "hover:D", "select:D"), this.events);
		assertFalse(this.menu.isShowing());
	}

	@Test
	void anArrowFromNothingStartsAtTheEnds() {
		showFour();
		open(CX, CY);
		this.ui.press("up");
		assertEquals(3, this.menu.getHighlightedIndex(), "counter-clockwise from nothing: the last item");
		this.ui.press("escape");
		open(CX, CY);
		this.ui.press("enter");
		assertTrue(this.menu.isShowing(), "Enter with nothing highlighted chooses nothing");
	}

	@Test
	void arrowsSkipDisabledItems() {
		show(RadialItem.of("A"), RadialItem.of("B").disabled(true), RadialItem.of("C"), RadialItem.of("D"));
		open(CX, CY);
		this.ui.press("down");
		this.ui.press("down");
		assertEquals(2, this.menu.getHighlightedIndex());
		this.ui.press("up");
		assertEquals(0, this.menu.getHighlightedIndex());
	}

	@Test
	void digitsAndShortcutsChoose() {
		show(RadialItem.of("A"), RadialItem.of("B").shortcut('x'), RadialItem.of("C").disabled(true), RadialItem.of("D"));
		open(CX, CY);
		this.ui.press("3");
		assertTrue(this.menu.isShowing(), "a disabled item is not chosen by its digit");
		this.ui.press("9");
		assertTrue(this.menu.isShowing(), "a digit beyond the ring is nothing");
		this.ui.press("4");
		assertEquals("select:D", this.events.get(this.events.size() - 1));
		this.events.clear();
		open(CX, CY);
		this.ui.press("X");
		assertEquals(List.of("hover:B", "select:B"), this.events);
	}

	@Test
	void theShortcutIsShownWithTheLabel() {
		show(RadialItem.of("Fire").shortcut('f'), RadialItem.of("Ice"));
		open(CX, CY);
		// the label of an item with a shortcut carries it: the item is chosen by that key
		this.ui.press("f");
		assertEquals("select:Fire", this.events.get(this.events.size() - 1));
	}

	@Test
	void theFocusStaysInTheMenuWhileOpen() {
		showFour();
		open(CX, CY);
		assertSame(this.menu, this.ui.getFocusedWidget());
		this.ui.press("tab");
		assertSame(this.menu, this.ui.getFocusedWidget(), "Tab does not leave the ring");
		assertEquals(0, this.menu.getHighlightedIndex(), "Tab goes to the next slice");
		this.ui.press("shift+tab");
		assertSame(this.menu, this.ui.getFocusedWidget());
		assertEquals(3, this.menu.getHighlightedIndex(), "Shift+Tab goes to the previous slice");
		assertTrue(this.menu.isShowing());
	}

	// ---- the sub-ring ----

	private void showWithSpells() {
		show(RadialItem.of("Attack"), RadialItem.of("Heal"),
				RadialItem.of("Spells").sub(RadialItem.of("Fire"), RadialItem.of("Ice"), RadialItem.of("Light")),
				RadialItem.of("Drop"));
	}

	@Test
	void anItemWithASubRingOpensItInPlace() {
		showWithSpells();
		open(CX, CY);
		this.ui.press("3");
		assertTrue(this.menu.isShowing());
		assertEquals(1, this.menu.getLevel());
		assertEquals(3, this.menu.getCurrentItems().size());
		assertEquals("Fire", this.menu.getCurrentItems().get(0).getLabel());
		assertEquals(-1, this.menu.getHighlightedIndex());
		assertEquals(List.of("hover:Spells"), this.events, "opening a sub-ring is no choice");
		assertEquals(CX, this.menu.getRingCenter().x(), 0.01f, "the sub-ring is in place");
		this.ui.press("2");
		assertEquals(List.of("hover:Spells", "hover:Ice", "select:Ice"), this.events);
		assertFalse(this.menu.isShowing());
	}

	@Test
	void backspaceAndTheDeadZoneGoBack() {
		showWithSpells();
		open(CX, CY);
		this.ui.press("3");
		this.ui.press("backspace");
		assertEquals(0, this.menu.getLevel());
		assertEquals(2, this.menu.getHighlightedIndex(), "back highlights the item that opened the sub-ring");
		assertTrue(this.menu.isShowing());
		this.ui.press("3");
		click(new Vector2f(CX + 3.0f, CY));
		assertEquals(0, this.menu.getLevel(), "a click in the dead zone goes back one level");
		assertTrue(this.menu.isShowing());
		assertFalse(this.events.contains("cancel"));
		// at the first level, back is a cancel
		this.ui.press("backspace");
		assertEquals("cancel", this.events.get(this.events.size() - 1));
		assertFalse(this.menu.isShowing());
	}

	@Test
	void escapeCancelsFromTheSubRing() {
		showWithSpells();
		open(CX, CY);
		this.ui.press("3");
		this.ui.press("escape");
		assertFalse(this.menu.isShowing());
		assertEquals("cancel", this.events.get(this.events.size() - 1));
		open(CX, CY);
		assertEquals(0, this.menu.getLevel(), "a new opening starts at the first level");
	}

	@Test
	void aClickOpensTheSubRingThenChoosesInIt() {
		showWithSpells();
		open(CX, CY);
		// the item 2 of four: the bottom
		click(dir(2, mid()));
		assertEquals(1, this.menu.getLevel());
		assertTrue(this.menu.isShowing());
		assertFalse(this.events.stream().anyMatch(e -> e.startsWith("select")));
		// three items: the first at the top
		click(dir(0, mid()));
		assertEquals("select:Fire", this.events.get(this.events.size() - 1));
		assertFalse(this.menu.isShowing());
	}

	@Test
	void holdModeReleaseOnASubRingItemOpensItThenClicksChoose() {
		showWithSpells();
		this.menu.selectOnRelease(true);
		open(CX, CY);
		final Vector2f down = dir(2, mid());
		this.ui.pointerMove(down);
		this.ui.pointerDown(down);
		this.ui.pointerUp(down);
		assertEquals(1, this.menu.getLevel(), "released on Spells: its ring opens");
		assertTrue(this.menu.isShowing());
		assertFalse(this.events.stream().anyMatch(e -> e.startsWith("select")), "the release is no second choice");
		click(dir(0, mid()));
		assertEquals("select:Fire", this.events.get(this.events.size() - 1));
	}

	// ---- the review of the lot ----

	@Test
	void aWheelNotchDoesNotEndTheHold() {
		showFour();
		this.menu.selectOnRelease(true);
		open(CX, CY);
		final Vector2f far = new Vector2f(CX - 300.0f, CY + 10.0f);
		this.ui.pointerMove(far);
		this.ui.pointerDown(far);
		// gale reports a wheel notch as the input 4 (down) or 5 (up) with the status up
		TestAccess.onEventInput(this.menu, new EventInput(KeyType.mouse, KeyStatus.up, 4, far, new KeySpecial()));
		TestAccess.onEventInput(this.menu, new EventInput(KeyType.mouse, KeyStatus.up, 5, far, new KeySpecial()));
		assertTrue(this.menu.isShowing(), "a wheel notch is not the release of the button");
		assertEquals(List.of("hover:D"), this.events);
		this.ui.pointerUp(far);
		assertEquals(List.of("hover:D", "select:D"), this.events);
	}

	@Test
	void aimAndPointAtDoNothingWhileClosed() {
		showFour();
		open(CX, CY);
		this.menu.close();
		this.events.clear();
		this.menu.aim(0.0, 1.0);
		this.menu.pointAt(dir(1, mid()));
		assertEquals(-1, this.menu.getHighlightedIndex(), "a closed menu highlights nothing");
		assertTrue(this.events.isEmpty(), "and tells nothing: " + this.events);
	}

	@Test
	void aClickInAnEmptiedSubRingGoesBack() {
		final RadialItem spells = RadialItem.of("Spells").sub(RadialItem.of("Fire"), RadialItem.of("Ice"));
		show(RadialItem.of("Attack"), RadialItem.of("Heal"), spells, RadialItem.of("Drop"));
		open(CX, CY);
		this.ui.press("3");
		assertEquals(1, this.menu.getLevel());
		spells.sub();
		assertTrue(this.menu.getCurrentItems().isEmpty());
		click(dir(0, mid()));
		assertTrue(this.menu.isShowing());
		assertEquals(0, this.menu.getLevel(), "a ring with no item has nothing to choose: back to the first level");
		assertEquals(-1, RadialMenu.itemAtAngle(10.0, 0));
		assertEquals(-1, RadialMenu.itemAt(0.0, 100.0, 0, 10.0, 200.0, false));
	}

	@Test
	void theReleaseKeyIsAnOrdinaryKeyOutsideAHold() {
		show(RadialItem.of("Quit").shortcut('q'), RadialItem.of("Other"));
		this.menu.releaseKey('q');
		open(CX, CY);
		this.ui.press("q");
		assertEquals("select:Quit", this.events.get(this.events.size() - 1), "in click mode the key is a shortcut");
		assertFalse(this.menu.isShowing());
	}

	@Test
	void escapeRunsTheCancelActionWhenOneIsSet() {
		showFour();
		this.menu.cancelAction(() -> this.events.add("action"));
		open(CX, CY);
		this.ui.press("escape");
		assertEquals(List.of("action"), this.events, "the action replaces the closing, as for every pop-up");
		assertTrue(this.menu.isShowing());
		this.menu.cancelAction(null);
		this.ui.press("escape");
		assertEquals(List.of("action", "cancel"), this.events);
		assertFalse(this.menu.isShowing());
	}

	@Test
	void aNullItemIsAnIllegalArgument() {
		assertThrows(IllegalArgumentException.class, () -> RadialMenu.create(RadialItem.of("A"), null, RadialItem.of("B")));
		assertThrows(IllegalArgumentException.class, () -> RadialMenu.create().items(RadialItem.of("A"), null));
	}

	@Test
	void aBadSubRingLeavesTheItemAsItWas() {
		final RadialItem item = RadialItem.of("Spells").sub(RadialItem.of("Fire"), RadialItem.of("Ice"));
		assertThrows(IllegalArgumentException.class, () -> item.sub(RadialItem.of("Alone")));
		assertThrows(IllegalArgumentException.class, () -> item.sub(RadialItem.of("A"), null));
		assertThrows(IllegalArgumentException.class,
				() -> item.sub(RadialItem.of("A"), RadialItem.of("B").sub(RadialItem.of("C"), RadialItem.of("D"))));
		assertEquals(2, item.getChildren().size(), "the refused call changed nothing");
		assertEquals("Fire", item.getChildren().get(0).getLabel());
	}

	@Test
	void anItemOfASubRingCannotHaveASubRingLater() {
		final RadialItem fire = RadialItem.of("Fire");
		RadialItem.of("Spells").sub(fire, RadialItem.of("Ice"));
		assertThrows(IllegalArgumentException.class, () -> fire.sub(RadialItem.of("A"), RadialItem.of("B")),
				"a sub-ring holds no other ring, whenever it is given");
		assertFalse(fire.hasChildren());
	}

	@Test
	void openingOverAnotherWindowWhileShownIsAnError() {
		showFour();
		open(CX, CY);
		final Window other = Window.create("Other").size(800, 600);
		assertThrows(IllegalStateException.class, () -> this.menu.open(other, CX, CY));
		assertTrue(this.menu.isShowing());
		assertSame(this.ui.getWindow(), TestAccess.parentOf(this.menu), "it stays over the first window");
	}

	@Test
	void theContentOfTheRingCannotBeReplaced() {
		showFour();
		assertThrows(IllegalArgumentException.class, () -> this.menu.content(Button.create("Foreign")));
		assertThrows(UnsupportedOperationException.class, () -> this.menu.clearContent());
		open(CX, CY);
		click(dir(1, mid()));
		assertEquals("select:B", this.events.get(this.events.size() - 1), "the ring still works");
	}
}
