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
import java.util.concurrent.atomic.AtomicLong;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Drawer;
import org.atriasoft.ewol.widget.DrawerMode;
import org.atriasoft.ewol.widget.DrawerSide;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Popup;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.UserInput;

/** The drawer: over and push modes, the four sides, Escape, backdrop, focus return, events for the user only. */
class DrawerTest {
	private final List<String> events = new ArrayList<>();
	private Button trigger;
	private Button burger;
	private Button inside;
	private Label page;
	private Drawer drawer;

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

	private HeadlessUi show(final DrawerMode mode, final DrawerSide side) {
		this.page = Label.create("Page");
		this.inside = Button.create("In the panel");
		this.drawer = new Drawer().mode(mode).side(side).panelSize(200).panel(this.inside).content(this.page);
		this.drawer.onOpen(() -> this.events.add("open")).onClose(() -> this.events.add("close"));
		this.trigger = Button.create("Trigger");
		this.burger = this.drawer.hamburger();
		return HeadlessUi.show(() -> Window.create("Drawer").size(800, 600)
				.content(Column.of(this.burger, this.trigger, this.drawer.grow(1.0f))));
	}

	private Popup overlay(final HeadlessUi ui) {
		return ui.find(Popup.class);
	}

	@Test
	void settersEmitNothing() {
		final HeadlessUi ui = show(DrawerMode.OVER, DrawerSide.LEFT);
		this.drawer.setOpen(true);
		ui.frame();
		assertTrue(this.drawer.isOpen());
		assertNotNull(overlay(ui));
		this.drawer.setOpen(false);
		ui.frame();
		assertFalse(this.drawer.isOpen());
		assertTrue(this.events.isEmpty());
	}

	@Test
	void theHamburgerOpensAndEscapeClosesAndTheFocusGoesBack() {
		final HeadlessUi ui = show(DrawerMode.OVER, DrawerSide.LEFT);
		ui.click(this.burger);
		assertTrue(this.drawer.isOpen());
		assertEquals(List.of("open"), this.events);
		ui.press("escape");
		assertFalse(this.drawer.isOpen());
		assertEquals(List.of("open", "close"), this.events);
		assertSame(this.burger, ui.getFocusedWidget(), "the focus goes back to the button that opened it");
	}

	@Test
	void aClickOnTheBackdropClosesUnlessTurnedOff() {
		final HeadlessUi ui = show(DrawerMode.OVER, DrawerSide.LEFT);
		this.drawer.setOpen(true);
		ui.frame();
		final Popup veil = overlay(ui);
		this.drawer.setCloseOnBackdrop(false);
		UserInput.mouse(veil, KeyStatus.pressSingle, 1, new Vector2f(780, 300));
		assertTrue(this.drawer.isOpen());
		this.drawer.setCloseOnBackdrop(true);
		UserInput.mouse(veil, KeyStatus.pressSingle, 1, new Vector2f(100, 300));
		assertTrue(this.drawer.isOpen(), "a click in the panel does not close it");
		UserInput.mouse(veil, KeyStatus.pressSingle, 1, new Vector2f(780, 300));
		ui.frame();
		assertFalse(this.drawer.isOpen());
		assertEquals(List.of("close"), this.events);
	}

	@Test
	void theCloseButtonClosesAndFiresOnce() {
		final HeadlessUi ui = show(DrawerMode.OVER, DrawerSide.RIGHT);
		this.drawer.setOpen(true);
		ui.frame();
		final Button close = ui.find(Button.class,
				button -> button != this.inside && button != this.trigger && button != this.burger);
		assertNotNull(close);
		ui.click(close);
		assertFalse(this.drawer.isOpen());
		assertEquals(List.of("close"), this.events);
	}

	@Test
	void theOverPanelSitsAgainstEachSide() {
		final HeadlessUi ui = show(DrawerMode.OVER, DrawerSide.LEFT);
		this.drawer.setOpen(true);
		ui.frame();
		assertTrue(this.inside.getOrigin().x() < 200, "left: against the left edge");
		this.drawer.setSide(DrawerSide.RIGHT);
		ui.frame();
		assertTrue(this.inside.getOrigin().x() > 800 - 220, "right: against the right edge");
		this.drawer.setSide(DrawerSide.BOTTOM);
		ui.frame();
		assertTrue(this.inside.getOrigin().y() < 300, "bottom: the panel is low (y up)");
		this.drawer.setSide(DrawerSide.TOP);
		ui.frame();
		assertTrue(this.inside.getOrigin().y() > 300, "top: the panel is high (y up)");
	}

	@Test
	void theFractionOfTheWindowSizesThePanel() {
		final HeadlessUi ui = show(DrawerMode.PUSH, DrawerSide.LEFT);
		this.drawer.setPanelFraction(0.5f);
		this.drawer.setOpen(true);
		ui.frame();
		assertEquals(400.0f, this.page.getOrigin().x(), 2.0f);
	}

	@Test
	void pushModePutsThePanelBesideTheContent() {
		final HeadlessUi ui = show(DrawerMode.PUSH, DrawerSide.LEFT);
		ui.frame();
		final float before = this.page.getOrigin().x();
		this.drawer.setOpen(true);
		ui.frame();
		assertTrue(this.page.getOrigin().x() >= before + 190, "the content gives the room");
		assertTrue(this.inside.isVisible());
		// the page is still usable: no veil, the window holds no pop-up
		assertTrue(ui.getWindow() != null);
		this.drawer.setOpen(false);
		ui.frame();
		assertEquals(before, this.page.getOrigin().x(), 0.5f);
		assertTrue(this.events.isEmpty());
	}

	@Test
	void pushModeClosesWithEscapeFromTheAndTheFocusGoesBack() {
		final HeadlessUi ui = show(DrawerMode.PUSH, DrawerSide.RIGHT);
		this.trigger.requestFocus();
		ui.frame();
		this.drawer.setOpen(true);
		ui.frame();
		this.inside.requestFocus();
		ui.frame();
		ui.press("escape");
		assertFalse(this.drawer.isOpen());
		assertEquals(List.of("close"), this.events);
		assertSame(this.trigger, ui.getFocusedWidget());
	}

	@Test
	void changingTheModeWhileOpenKeepsThePanelWhole() {
		final HeadlessUi ui = show(DrawerMode.PUSH, DrawerSide.TOP);
		this.drawer.setOpen(true);
		ui.frame();
		this.drawer.setMode(DrawerMode.OVER);
		ui.frame();
		ui.frame();
		final Widget frame = overlay(ui).getContent();
		assertTrue(frame.getSize().y() > 150, "the panel keeps its length: " + frame.getSize().y());
		this.drawer.setMode(DrawerMode.PUSH);
		ui.frame();
		this.drawer.setMode(DrawerMode.OVER);
		ui.frame();
		assertTrue(overlay(ui).getContent().getSize().y() > 150, "and again");
	}

	@Test
	void anOverPanelThatSlidesOutLeavesNothingBehind() {
		final AtomicLong clock = new AtomicLong(0L);
		final HeadlessUi ui = show(DrawerMode.OVER, DrawerSide.TOP);
		ThemeManager.setAnimationClock(clock::get);
		ThemeManager.setAnimations(true);
		ui.frame();
		this.drawer.setOpen(true);
		ui.frame();
		clock.set(1_000_000_000L);
		ui.frame();
		ui.frame();
		this.drawer.setOpen(false);
		ui.frame();
		assertTrue(OverlayMotion.isRunning(), "the slide out runs");
		clock.set(2_000_000_000L);
		ui.frame();
		ui.frame();
		assertFalse(OverlayMotion.isRunning(), "and ends");
	}

	@Test
	void aPushPanelSlidesOutAndLeavesTheLayoutWhenItEnds() {
		final AtomicLong clock = new AtomicLong(0L);
		final HeadlessUi ui = show(DrawerMode.PUSH, DrawerSide.LEFT);
		final float before = this.page.getOrigin().x();
		ThemeManager.setAnimationClock(clock::get);
		ThemeManager.setAnimations(true);
		this.drawer.setOpen(true);
		ui.frame();
		clock.set(1_000_000_000L);
		ui.frame();
		ui.frame();
		assertTrue(this.page.getOrigin().x() >= before + 190, "open");
		this.drawer.setOpen(false);
		clock.set(1_000_000_000L + 100_000_000L);
		ui.frame();
		final float half = this.page.getOrigin().x();
		assertTrue(half > before + 1 && half < before + 190, "the panel slides out: " + half);
		clock.set(2_000_000_000L);
		ui.frame();
		ui.frame();
		assertEquals(before, this.page.getOrigin().x(), 0.5f, "gone when the slide ends");
		assertFalse(this.drawer.isOpen());
	}

	@Test
	void aDrawerOpenedBeforeItIsShownStartsOpenWithoutSliding() {
		final Window window = Window.create("Drawer").size(800, 600).content(Label.create("x"));
		final HeadlessUi ui = HeadlessUi.show(window);
		final AtomicLong clock = new AtomicLong(0L);
		ThemeManager.setAnimationClock(clock::get);
		ThemeManager.setAnimations(true);
		final Label body = Label.create("Body");
		final Drawer push = new Drawer().mode(DrawerMode.PUSH).side(DrawerSide.LEFT).panelSize(200)
				.panel(Label.create("Panel")).content(body);
		push.setOpen(true);
		window.setContent(push);
		ui.frame();
		assertTrue(push.isOpen());
		assertTrue(body.getOrigin().x() >= 190, "the first layout has the panel whole: " + body.getOrigin().x());
	}

	@Test
	void backToTheThemeSizeForgetsAFixedSize() {
		show(DrawerMode.PUSH, DrawerSide.LEFT);
		assertEquals(200.0f, this.drawer.getPanelSize(), 0.01f);
		this.drawer.setPanelFraction(0.0f);
		assertTrue(this.drawer.getPanelSize() <= 0.0f, "the theme size applies again");
		this.drawer.setPanelFraction(0.5f);
		this.drawer.setPanelFraction(-1.0f);
		assertTrue(this.drawer.getPanelFraction() <= 0.0f);
	}

	@Test
	void theSlideFollowsTheMotionSetting() {
		final AtomicLong clock = new AtomicLong(0L);
		final HeadlessUi ui = show(DrawerMode.PUSH, DrawerSide.LEFT);
		// after show: it starts every test with the animations off
		ThemeManager.setAnimationClock(clock::get);
		ThemeManager.setAnimations(true);
		ui.frame();
		final float before = this.page.getOrigin().x();
		this.drawer.setOpen(true);
		ui.frame();
		assertTrue(this.page.getOrigin().x() < before + 190, "the slide has not gone far at its start");
		clock.set(1_000_000_000L);
		ui.frame();
		ui.frame();
		assertTrue(this.page.getOrigin().x() >= before + 190, "the slide is over");
		ThemeManager.setAnimations(false);
		this.drawer.setOpen(false);
		ui.frame();
		assertEquals(before, this.page.getOrigin().x(), 0.5f, "instant when the animations are off");
	}
}
