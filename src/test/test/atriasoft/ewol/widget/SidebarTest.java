/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Badge;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Sidebar;
import org.atriasoft.ewol.widget.SidebarGroup;
import org.atriasoft.ewol.widget.SidebarItem;
import org.atriasoft.ewol.widget.SidebarVariant;
import org.atriasoft.ewol.widget.DrawerSide;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.UserInput;

/** The sidebar: items, active one, collapse to a rail, keyboard, narrow mode, drag of the edge. */
class SidebarTest {
	private final List<String> events = new ArrayList<>();
	private Sidebar sidebar;
	private Label page;
	private Button trigger;
	private SidebarItem home;
	private SidebarItem inbox;
	private SidebarItem projects;
	private SidebarItem atria;
	private SidebarItem ewol;
	private SidebarItem settings;
	private boolean actionRan = false;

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

	private HeadlessUi show(final boolean withTrigger) {
		this.home = SidebarItem.create("home", "Home").key("home");
		this.inbox = SidebarItem.create("folder", "Inbox").key("inbox").badge(12).action("plus", () -> this.actionRan = true);
		this.atria = SidebarItem.create(null, "Atria").key("atria");
		this.ewol = SidebarItem.create(null, "Ewol").key("ewol");
		this.projects = SidebarItem.create("folder", "Projects").key("projects").add(this.atria, this.ewol);
		this.settings = SidebarItem.create("settings", "Settings").key("settings");
		this.page = Label.create("Page").stretch();
		this.sidebar = new Sidebar().add(SidebarGroup.create("Platform").add(this.home, this.inbox, this.projects))
				.add(SidebarGroup.create("Other").add(this.settings)).content(this.page);
		this.sidebar.onSelect(key -> this.events.add("select " + key));
		this.sidebar.onCollapse(collapsed -> this.events.add("collapse " + collapsed));
		this.sidebar.onResize(width -> this.events.add("resize"));
		this.trigger = this.sidebar.trigger();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Sidebar").size(1000, 600).tabFromNothing(true).content(this.sidebar));
		if (withTrigger) {
			this.sidebar.setContent(Column.of(this.trigger, this.page));
			ui.frame();
		}
		ui.frame();
		return ui;
	}

	@Test
	void settersEmitNothing() {
		final HeadlessUi ui = show(false);
		this.sidebar.setActive("inbox");
		this.sidebar.setCollapsed(true);
		this.sidebar.setPanelWidth(300);
		this.projects.setExpanded(true);
		this.sidebar.setVariant(SidebarVariant.FLOATING);
		this.sidebar.setSide(DrawerSide.RIGHT);
		ui.frame();
		assertTrue(this.events.isEmpty());
		assertEquals("inbox", this.sidebar.getActive());
		assertTrue(this.inbox.isActive());
		assertFalse(this.actionRan);
	}

	@Test
	void aClickChoosesAnItemAndHighlightsIt() {
		final HeadlessUi ui = show(false);
		ui.click(this.home.getRow());
		assertEquals(List.of("select home"), this.events);
		assertEquals("home", this.sidebar.getActive());
		ui.click(this.settings.getRow());
		assertFalse(this.home.isActive());
		assertTrue(this.settings.isActive());
		assertEquals(List.of("select home", "select settings"), this.events);
		this.sidebar.setActive(null);
		assertNull(this.sidebar.getActive());
		assertFalse(this.settings.isActive());
	}

	@Test
	void aFolderFoldsAndUnfoldsAndNeverSelects() {
		final HeadlessUi ui = show(false);
		assertFalse(this.projects.isExpanded());
		ui.click(this.projects.getRow());
		assertTrue(this.projects.isExpanded());
		assertTrue(this.events.isEmpty(), "unfolding is not a choice");
		ui.frame();
		ui.click(this.atria.getRow());
		assertEquals(List.of("select atria"), this.events);
		ui.click(this.projects.getRow());
		assertFalse(this.projects.isExpanded());
		assertTrue(this.atria.isActive(), "the active sub-item stays marked while folded");
	}

	@Test
	void activatingASubItemUnfoldsItsFolder() {
		show(false);
		this.sidebar.setActive("ewol");
		assertTrue(this.projects.isExpanded());
		assertTrue(this.events.isEmpty());
	}

	@Test
	void theBadgeShowsTheCountAndTheActionShowsOnHover() {
		final HeadlessUi ui = show(false);
		final Badge badge = ui.find(Badge.class);
		assertNotNull(badge);
		assertTrue(badge.isVisible());
		assertEquals("12", badge.getText());
		this.inbox.setBadge(0);
		ui.frame();
		assertFalse(badge.isVisible());
		ui.hover(this.inbox.getRow());
		ui.frame();
		final Button action = ui.find(Button.class, button -> "Sidebar.action".equals(button.getStyleName()));
		assertNotNull(action, "shown under the pointer");
		ui.click(action);
		assertTrue(this.actionRan);
		assertTrue(this.events.isEmpty(), "the action is not a choice");
	}

	@Test
	void theTriggerCollapsesToARailAndBack() {
		final HeadlessUi ui = show(true);
		final float wide = this.page.getOrigin().x();
		assertTrue(wide >= 250, "expanded: the page sits after the panel");
		ui.click(this.trigger);
		ui.frame();
		assertTrue(this.sidebar.isCollapsed());
		assertEquals(List.of("collapse true"), this.events);
		assertTrue(this.page.getOrigin().x() < 120, "a rail is narrow");
		ui.click(this.trigger);
		ui.frame();
		assertFalse(this.sidebar.isCollapsed());
		assertEquals(List.of("collapse true", "collapse false"), this.events);
		assertTrue(this.page.getOrigin().x() >= 250);
	}

	@Test
	void ctrlBCollapsesAndTheKeysCanChangeOrGo() {
		final HeadlessUi ui = show(false);
		ui.press("ctrl+b");
		ui.frame();
		assertTrue(this.sidebar.isCollapsed());
		assertEquals(List.of("collapse true"), this.events);
		ui.press("ctrl+b");
		assertFalse(this.sidebar.isCollapsed());
		this.sidebar.setCollapseShortcut("ctrl+e");
		ui.press("ctrl+b");
		assertFalse(this.sidebar.isCollapsed(), "the old keys do nothing");
		ui.press("ctrl+e");
		assertTrue(this.sidebar.isCollapsed());
		this.sidebar.setCollapseShortcut(null);
		ui.press("ctrl+e");
		assertTrue(this.sidebar.isCollapsed(), "turned off");
	}

	@Test
	void theRailHidesTheLabelsAndSaysThemInATooltip() {
		final HeadlessUi ui = show(false);
		final Label label = ui.find(Label.class, text -> "Home".equals(text.getText()));
		assertNotNull(label);
		assertTrue(label.isVisible());
		assertNull(this.home.getRow().getTooltip());
		final Label group = ui.find(Label.class, text -> "Platform".equals(text.getText()));
		assertNotNull(group);
		this.sidebar.setCollapsed(true);
		ui.frame();
		assertFalse(label.isVisible());
		assertEquals("Home", this.home.getRow().getTooltip());
		assertFalse(group.isVisible(), "a group label has no place in the rail");
		this.sidebar.setCollapsed(false);
		ui.frame();
		assertTrue(label.isVisible());
		assertNull(this.home.getRow().getTooltip());
	}

	@Test
	void theCollapseSlideFollowsTheMotionSetting() {
		final HeadlessUi ui = show(true);
		this.sidebar.setCollapsed(true);
		ui.frame();
		assertTrue(this.page.getOrigin().x() < 120, "instant when the animations are off");
		this.sidebar.setCollapsed(false);
		ui.frame();
		final AtomicLong clock = new AtomicLong(0L);
		ThemeManager.setAnimationClock(clock::get);
		ThemeManager.setAnimations(true);
		ui.frame();
		this.sidebar.setCollapsed(true);
		ui.frame();
		assertTrue(this.page.getOrigin().x() > 200, "the collapse has not gone far at its start");
		clock.set(1_000_000_000L);
		ui.frame();
		ui.frame();
		assertTrue(this.page.getOrigin().x() < 120, "the collapse is over");
	}

	@Test
	void theKeyboardWalksTheItems() {
		final HeadlessUi ui = show(false);
		ui.press("tab");
		assertSame(this.home.getRow(), ui.getFocusedWidget(), "Tab enters on the first item");
		ui.press("down");
		assertSame(this.inbox.getRow(), ui.getFocusedWidget());
		ui.press("down");
		assertSame(this.projects.getRow(), ui.getFocusedWidget());
		ui.press("right");
		assertTrue(this.projects.isExpanded());
		assertSame(this.projects.getRow(), ui.getFocusedWidget());
		ui.frame();
		ui.press("down");
		assertSame(this.atria.getRow(), ui.getFocusedWidget());
		ui.press("left");
		assertSame(this.projects.getRow(), ui.getFocusedWidget(), "Left goes back to the folder");
		ui.press("left");
		assertFalse(this.projects.isExpanded(), "and folds it");
		ui.press("down");
		assertSame(this.settings.getRow(), ui.getFocusedWidget());
		ui.press("enter");
		assertEquals(List.of("select settings"), this.events);
		ui.press("home");
		assertSame(this.home.getRow(), ui.getFocusedWidget());
		ui.press("up");
		assertSame(this.home.getRow(), ui.getFocusedWidget(), "it stops at the first");
	}

	@Test
	void oneTabStopForTheWholeList() {
		final HeadlessUi ui = show(false);
		ui.press("tab");
		ui.press("tab");
		assertTrue(ui.getFocusedWidget() != this.inbox.getRow(), "Tab leaves the list instead of walking it");
	}

	@Test
	void underTheBreakpointItIsADrawerOpenedByTheTrigger() {
		final HeadlessUi ui = show(true);
		assertFalse(this.sidebar.isNarrow());
		ui.resize(500, 600);
		ui.frame();
		ui.frame();
		assertTrue(this.sidebar.isNarrow());
		assertEquals(0.0f, this.page.getOrigin().x(), 60.0f, "the page has the whole width");
		assertFalse(this.sidebar.isDrawerOpen());
		ui.click(this.trigger);
		ui.frame();
		assertTrue(this.sidebar.isDrawerOpen());
		assertTrue(this.events.isEmpty() || !this.events.contains("collapse true"));
		ui.click(this.settings.getRow());
		ui.frame();
		assertFalse(this.sidebar.isDrawerOpen(), "choosing an item closes the drawer");
		assertTrue(this.events.contains("select settings"));
		ui.resize(1000, 600);
		ui.frame();
		ui.frame();
		assertFalse(this.sidebar.isNarrow());
		assertTrue(this.page.getOrigin().x() >= 250);
	}

	@Test
	void theBreakpointCanBeChangedOrTurnedOff() {
		final HeadlessUi ui = show(false);
		this.sidebar.setBreakpoint(1200);
		ui.frame();
		ui.frame();
		assertTrue(this.sidebar.isNarrow());
		this.sidebar.setBreakpoint(0);
		ui.frame();
		ui.frame();
		assertFalse(this.sidebar.isNarrow());
	}

	@Test
	void draggingTheEdgeResizesBetweenTheLimits() {
		final HeadlessUi ui = show(false);
		this.sidebar.setMinWidth(200);
		this.sidebar.setMaxWidth(400);
		final float width = this.sidebar.getPanelWidth();
		assertEquals(256.0f, width, 0.5f);
		UserInput.mouse(this.sidebar, KeyStatus.down, 1, new Vector2f(width, 300));
		UserInput.mouse(this.sidebar, KeyStatus.move, 1, new Vector2f(320, 300));
		assertEquals(320.0f, this.sidebar.getPanelWidth(), 0.5f);
		UserInput.mouse(this.sidebar, KeyStatus.move, 1, new Vector2f(900, 300));
		assertEquals(400.0f, this.sidebar.getPanelWidth(), 0.5f, "the maximum");
		UserInput.mouse(this.sidebar, KeyStatus.move, 1, new Vector2f(10, 300));
		assertEquals(200.0f, this.sidebar.getPanelWidth(), 0.5f, "the minimum");
		UserInput.mouse(this.sidebar, KeyStatus.up, 1, new Vector2f(10, 300));
		ui.frame();
		assertEquals(200.0f, this.page.getOrigin().x(), 2.0f);
		assertEquals(List.of("resize", "resize", "resize"), this.events);
		this.events.clear();
		this.sidebar.setPanelWidth(300);
		this.sidebar.setPanelWidth(1000);
		assertEquals(400.0f, this.sidebar.getPanelWidth(), 0.5f);
		assertTrue(this.events.isEmpty(), "the setter emits nothing");
	}

	@Test
	void aFixedWidthIgnoresTheDrag() {
		show(false);
		this.sidebar.setResizable(false);
		UserInput.mouse(this.sidebar, KeyStatus.down, 1, new Vector2f(256, 300));
		UserInput.mouse(this.sidebar, KeyStatus.move, 1, new Vector2f(320, 300));
		assertEquals(256.0f, this.sidebar.getPanelWidth(), 0.5f);
	}

	@Test
	void theRightSidePutsThePanelAfterThePage() {
		final HeadlessUi ui = show(false);
		this.sidebar.setSide(DrawerSide.RIGHT);
		ui.frame();
		assertEquals(0.0f, this.page.getOrigin().x(), 40.0f);
		assertTrue(this.home.getRow().getOrigin().x() > 600);
	}

	@Test
	void itemsAddedAfterTheBindingWorkLikeTheOthers() {
		final HeadlessUi ui = show(false);
		final SidebarGroup extra = SidebarGroup.create("Extra");
		this.sidebar.add(extra);
		final SidebarItem late = SidebarItem.create("home", "Late").key("late");
		extra.add(late);
		final SidebarItem sub = SidebarItem.create(null, "Sub").key("sub");
		this.projects.add(sub);
		this.projects.setExpanded(true);
		ui.frame();
		final Label label = ui.find(Label.class, text -> "Late".equals(text.getText()));
		assertTrue(label.isVisible());
		ui.click(late.getRow());
		assertEquals(List.of("select late"), this.events);
		ui.click(sub.getRow());
		assertEquals(List.of("select late", "select sub"), this.events);
		assertEquals("sub", this.sidebar.getActive());
		ui.press("tab");
		ui.press("end");
		assertSame(late.getRow(), ui.getFocusedWidget(), "the keyboard reaches an item added late");
		ui.press("up");
		assertNotSame(late.getRow(), ui.getFocusedWidget());
		ui.press("down");
		assertSame(late.getRow(), ui.getFocusedWidget());
		this.sidebar.setCollapsed(true);
		ui.frame();
		assertFalse(label.isVisible(), "the rail hides the label of an item added late");
		assertEquals("Late", late.getRow().getTooltip());
	}

	@Test
	void aSidebarBuiltCollapsedStartsAsARailWithoutSliding() {
		final Window window = Window.create("Collapsed").size(1000, 600).content(Label.create("x"));
		final HeadlessUi ui = HeadlessUi.show(window);
		final AtomicLong clock = new AtomicLong(0L);
		ThemeManager.setAnimationClock(clock::get);
		ThemeManager.setAnimations(true);
		final Label body = Label.create("Body").stretch();
		final Sidebar rail = new Sidebar().add(SidebarGroup.create("G").add(SidebarItem.create("home", "Home").key("home")))
				.collapsed(true).content(body);
		window.setContent(rail);
		ui.frame();
		assertTrue(rail.isCollapsed());
		assertTrue(body.getOrigin().x() < 120, "the first layout is already a rail: " + body.getOrigin().x());
		assertTrue(ui.findAll(Label.class, text -> "Home".equals(text.getText())).isEmpty(), "the rail shows no label");
	}

	@Test
	void theTriggerTooltipSaysWhatItDoesNow() {
		final HeadlessUi ui = show(true);
		assertTrue(this.trigger.getTooltip().toLowerCase().contains("collapse"));
		ui.click(this.trigger);
		ui.frame();
		assertTrue(this.trigger.getTooltip().toLowerCase().contains("expand"), this.trigger.getTooltip());
		ui.click(this.trigger);
		ui.frame();
		assertTrue(this.trigger.getTooltip().toLowerCase().contains("collapse"));
		ui.resize(500, 600);
		ui.frame();
		ui.frame();
		assertTrue(this.sidebar.isNarrow());
		assertTrue(this.trigger.getTooltip().toLowerCase().contains("open"), this.trigger.getTooltip());
		ui.click(this.trigger);
		ui.frame();
		assertTrue(this.trigger.getTooltip().toLowerCase().contains("close"), this.trigger.getTooltip());
	}

	@Test
	void ctrlBOpensAndClosesTheDrawerInTheNarrowMode() {
		final HeadlessUi ui = show(true);
		ui.resize(500, 600);
		ui.frame();
		ui.frame();
		assertTrue(this.sidebar.isNarrow());
		ui.press("ctrl+b");
		ui.frame();
		assertTrue(this.sidebar.isDrawerOpen(), "Ctrl+B opens the drawer");
		ui.press("ctrl+b");
		ui.frame();
		assertFalse(this.sidebar.isDrawerOpen(), "and closes it, though a pop-up is open");
		assertFalse(this.events.contains("collapse true"), "the narrow mode does not collapse");
	}

	@Test
	void aFolderOfTheRailExpandsTheSidebarAndOpensTheFolder() {
		final HeadlessUi ui = show(true);
		this.sidebar.setCollapsed(true);
		ui.frame();
		ui.click(this.projects.getRow());
		ui.frame();
		assertFalse(this.sidebar.isCollapsed());
		assertTrue(this.projects.isExpanded());
		assertEquals(List.of("collapse false"), this.events, "the user's click is reported, no item is chosen");
		assertTrue(this.page.getOrigin().x() >= 250);
	}

	@Test
	void inTheRailAFolderShowsTheMarkOfItsActiveSubItem() {
		final HeadlessUi ui = show(false);
		this.sidebar.setActive("atria");
		assertFalse(this.projects.isActive(), "expanded: the sub-item has the mark");
		this.sidebar.setCollapsed(true);
		ui.frame();
		assertTrue(this.projects.isActive(), "the rail shows the folder as active");
		this.sidebar.setCollapsed(false);
		ui.frame();
		assertFalse(this.projects.isActive());
		assertTrue(this.atria.isActive());
	}

	@Test
	void theVariantsChangeTheLookWithoutChangingTheItems() {
		final HeadlessUi ui = show(false);
		for (final SidebarVariant variant : SidebarVariant.values()) {
			this.sidebar.setVariant(variant);
			ui.frame();
			assertEquals(variant, this.sidebar.getVariant());
			assertTrue(this.home.getRow().getSize().x() > 100, variant + " row " + this.home.getRow().getSize());
		}
		assertTrue(this.events.isEmpty());
	}
}
