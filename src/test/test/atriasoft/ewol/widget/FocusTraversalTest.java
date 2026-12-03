package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Entry;
import org.atriasoft.ewol.widget.Gird;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberInput;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Sizer;
import org.atriasoft.ewol.widget.Tick;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.WidgetManager;
import org.atriasoft.ewol.widget.Windows;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.menu.MenuBar;
import org.atriasoft.ewol.widget.menu.MenuPopup;
import org.atriasoft.ewol.widget.meta.PopoverTrigger;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import test.atriasoft.ewol.EwolTestContext;

/**
 * Tab and Shift+Tab move the focus between the tab stops of a form, through the whole key dispatch of the context
 * (the window's shortcuts, the focused widget and its parents first): in the order of the tree, around, inside the
 * pop-up on top, past what is disabled or hidden; a widget that wants Tab keeps it, and a game view or the window
 * that has the focus gets Tab as any other key.
 */
class FocusTraversalTest {
	private TestWindows windows;

	/** A window that sees the keys first (its shortcuts) and then as the outermost parent of the focused widget. */
	private static final class TestWindows extends Windows {
		final List<String> seen = new ArrayList<>();
		boolean takeTabAsShortcut = false;

		@Override
		public boolean onEventShortCut(final KeySpecial special, final Character unicodeValue, final KeyKeyboard kbMove,
				final boolean isDown) {
			if (this.takeTabAsShortcut && isDown && unicodeValue != null && unicodeValue == '\t') {
				this.seen.add("shortcut");
				return true;
			}
			return super.onEventShortCut(special, unicodeValue, kbMove, isDown);
		}

		@Override
		protected boolean onEventEntry(final EventEntry event) {
			if (event.status() == KeyStatus.down && event.getChar() != null && event.getChar() == '\t') {
				this.seen.add("entry");
			}
			return super.onEventEntry(event);
		}
	}

	/** The view of a game: it takes the focus, it is no tab stop, it may leave Tab unused. */
	private static final class GameView extends Widget {
		final List<EventEntry> keys = new ArrayList<>();
		final boolean consume;

		GameView(final boolean consume) {
			this.consume = consume;
			setPropertyCanFocus(true);
		}

		@Override
		protected boolean onEventEntry(final EventEntry event) {
			if (event.status() == KeyStatus.down) {
				this.keys.add(event);
			}
			return this.consume;
		}
	}

	/** An entry that completes on Tab, as a path field does. */
	private static final class CompletingEntry extends Entry {
		int completions = 0;

		@Override
		public boolean onEventEntry(final EventEntry event) {
			if (event.type() == KeyKeyboard.CHARACTER && event.status() == KeyStatus.down && event.getChar() == '\t') {
				this.completions++;
				return true;
			}
			return super.onEventEntry(event);
		}
	}

	/** An entry whose commit, when it loses the focus, disables some widgets (a form that locks what is done). */
	private static final class CommittingEntry extends Entry {
		final List<Widget> disabledOnCommit = new ArrayList<>();

		@Override
		protected void onLostFocus() {
			super.onLostFocus();
			for (final Widget widget : this.disabledOnCommit) {
				widget.setPropertyDisabled(true);
			}
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.windows = new TestWindows();
		Ewol.getContext().setWindows(this.windows);
	}

	@AfterEach
	void tearDown() {
		this.windows.getPopoverManager().removeAll();
	}

	private static WidgetManager manager() {
		return Ewol.getContext().getWidgetManager();
	}

	private static Widget focused() {
		return manager().focusGet();
	}

	/** Whether a widget is in a tree (its children, as the traversal walks them). */
	private static boolean isIn(final Widget root, final Widget widget) {
		if (root == widget) {
			return true;
		}
		for (final Widget child : root.getChildWidgets()) {
			if (child != null && isIn(child, widget)) {
				return true;
			}
		}
		return false;
	}

	private static void arrow(final KeyKeyboard type) {
		// gale sends a move key with the character 0
		Ewol.getContext().onKeyboard(new KeySpecial(), type, (char) 0, KeyStatus.down);
		Ewol.getContext().onKeyboard(new KeySpecial(), type, (char) 0, KeyStatus.up);
	}

	private static void minSize(final Widget widget, final float x, final float y) {
		widget.setPropertyMinSize(new Dimension2f(new Vector2f(x, y), Distance.PIXEL));
	}

	/** Whether a widget lies in the part of a scroll view that shows (no horizontal bar: the whole height). */
	private static boolean isShownIn(final ScrollView scroll, final Widget widget) {
		final float bottom = scroll.getOrigin().y();
		final float top = bottom + scroll.getSize().y();
		return widget.getOrigin().y() >= bottom - 0.5f && widget.getOrigin().y() + widget.getSize().y() <= top + 0.5f;
	}

	private static void key(final KeySpecial special, final KeyStatus status) {
		Ewol.getContext().onKeyboard(special, KeyKeyboard.CHARACTER, '\t', status);
	}

	private static void press(final KeySpecial special) {
		key(special, KeyStatus.down);
		key(special, KeyStatus.up);
	}

	private static void tab() {
		press(new KeySpecial());
	}

	private static void shiftTab() {
		final KeySpecial special = new KeySpecial();
		special.setShiftLeft(true);
		press(special);
	}

	@Test
	void tabFollowsTheOrderOfTheTreeAndWrapsAround() {
		final Entry name = Entry.create();
		final Button browse = Button.create("Browse");
		final CheckBox hidden = CheckBox.create("Hidden");
		final Entry filter = Entry.create();
		this.windows.setSubWidget(Sizer.vertical(name, Sizer.horizontal(new Label("a label"), browse, hidden), filter));
		name.keepFocus();
		tab();
		assertSame(browse, focused());
		tab();
		// the box of the check box is its tab stop
		assertInstanceOf(Tick.class, focused());
		assertTrue(isIn(hidden, focused()));
		tab();
		assertSame(filter, focused());
		tab();
		assertSame(name, focused(), "after the last one, the first");
		shiftTab();
		assertSame(filter, focused(), "before the first one, the last");
		shiftTab();
		assertTrue(isIn(hidden, focused()));
		// the key up moves nothing
		key(new KeySpecial(), KeyStatus.up);
		assertTrue(isIn(hidden, focused()));
	}

	@Test
	void disabledHiddenAndNonFocusableWidgetsAreSkipped() {
		final Button first = Button.create("first");
		final Button disabled = Button.create("disabled").disabled(true);
		final Button hidden = Button.create("hidden");
		hidden.setPropertyHide(true);
		final Button inDisabled = Button.create("in a disabled box");
		final Sizer disabledBox = Sizer.vertical(inDisabled).disabled(true);
		final Button inHidden = Button.create("in a hidden box");
		final Sizer hiddenBox = Sizer.vertical(inHidden);
		hiddenBox.setPropertyHide(true);
		final Button notAStop = Button.create("not a stop").tabStop(false);
		final Button last = Button.create("last");
		this.windows.setSubWidget(
				Sizer.vertical(first, disabled, hidden, disabledBox, hiddenBox, new Label("text"), notAStop, last));
		assertTrue(disabled.isTabStop(), "a stop, passed over while it is disabled");
		assertFalse(notAStop.isTabStop());
		assertTrue(last.isTabStop());
		first.keepFocus();
		tab();
		assertSame(last, focused());
		tab();
		assertSame(first, focused());
		shiftTab();
		assertSame(last, focused());
		// a widget shown again is a stop again
		hidden.setPropertyHide(false);
		shiftTab();
		assertSame(hidden, focused());
	}

	@Test
	void theStepButtonsOfANumberInputAreNoStops() {
		final Button before = Button.create("before");
		final NumberInput number = NumberInput.create();
		final Button after = Button.create("after");
		this.windows.setSubWidget(Sizer.horizontal(before, number, after));
		before.keepFocus();
		tab();
		assertInstanceOf(Entry.class, focused());
		assertTrue(isIn(number, focused()));
		tab();
		assertSame(after, focused());
	}

	@Test
	void tabStaysInTheDialogOnTop() {
		final Button below = Button.create("below");
		this.windows.setSubWidget(Sizer.vertical(below, Button.create("below too")));
		below.keepFocus();
		final Entry login = Entry.create();
		final Entry password = Entry.create();
		final Button ok = Button.create("OK");
		final Dialog dialog = Dialog.create().title("Sign in").content(Sizer.vertical(login, password)).footer(ok);
		this.windows.popUpWidgetPush(dialog);
		// the dialog itself has the focus: Tab goes to its first field (the close button of its title is no stop)
		assertSame(dialog, focused());
		tab();
		assertSame(login, focused());
		tab();
		assertSame(password, focused());
		tab();
		assertSame(ok, focused());
		tab();
		assertSame(login, focused(), "Tab never leaves the dialog");
		shiftTab();
		assertSame(ok, focused());
		// from the dialog itself, Shift+Tab goes to its last one
		dialog.keepFocus();
		shiftTab();
		assertSame(ok, focused());
		// a focus left below a dialog goes into it
		below.keepFocus();
		tab();
		assertSame(login, focused());
		// the dialog closed, the focus goes back to the widget that had it before: Tab goes on from there
		this.windows.popUpWidgetPop();
		assertSame(below, focused());
		tab();
		assertInstanceOf(Button.class, focused());
		assertTrue(focused() != below && isIn(this.windows, focused()));
	}

	@Test
	void theFocusGoesBackOnlyWhenTheLastPopUpCloses() {
		final Entry field = Entry.create();
		this.windows.setSubWidget(Sizer.vertical(field, Button.create("other")));
		field.keepFocus();
		final Entry first = Entry.create();
		final Dialog outer = Dialog.create().title("Outer").content(Sizer.vertical(first)).footer(Button.create("OK"));
		this.windows.popUpWidgetPush(outer);
		first.keepFocus();
		final Dialog inner = Dialog.create().title("Inner").content(Sizer.vertical(Entry.create()))
				.footer(Button.create("OK"));
		this.windows.popUpWidgetPush(inner);
		tab();
		assertTrue(isIn(inner, focused()));
		// a pop-up on a pop-up: the one under it gets the focus, as before
		this.windows.popUpWidgetPop();
		assertSame(outer, focused());
		// the last one: the field of the main widget has it again
		this.windows.popUpWidgetPop();
		assertSame(field, focused());
		// a widget disabled while the dialog was open does not get it back
		final Dialog again = Dialog.create().title("Again").content(Sizer.vertical(Entry.create()))
				.footer(Button.create("OK"));
		this.windows.popUpWidgetPush(again);
		field.setPropertyDisabled(true);
		tab();
		this.windows.popUpWidgetPop();
		assertNull(focused());
	}

	@Test
	void focusFirstOnTabGivesTheFocusFromNothing() {
		final Button one = Button.create("one");
		final Button two = Button.create("two");
		this.windows.setSubWidget(Sizer.horizontal(one, two));
		// off by default: the window keeps Tab, nothing focused stays so
		assertFalse(this.windows.getPropertyFocusFirstOnTab());
		tab();
		assertSame(this.windows, focused());
		manager().focusClear();
		tab();
		assertNull(focused());
		this.windows.focusFirstOnTab(true);
		tab();
		assertSame(one, focused(), "from nothing: the first stop");
		manager().focusRelease();
		assertSame(this.windows, focused());
		shiftTab();
		assertSame(two, focused(), "from the window: Shift+Tab, the last one");
	}

	@Test
	void aStopDisabledByTheCommitOfTheFieldIsPassedOver() {
		final CommittingEntry entry = new CommittingEntry();
		final Button locked = Button.create("locked");
		final Button next = Button.create("next");
		this.windows.setSubWidget(Sizer.vertical(entry, locked, next));
		entry.disabledOnCommit.add(locked);
		entry.keepFocus();
		tab();
		assertSame(next, focused());
		// everything else disabled: the field keeps the focus, never nobody
		locked.setPropertyDisabled(false);
		entry.disabledOnCommit.add(next);
		entry.keepFocus();
		tab();
		assertSame(entry, focused());
	}

	@Test
	void tabScrollsTheStopIntoView() {
		final List<Button> buttons = new ArrayList<>();
		final Sizer column = Sizer.vertical();
		for (int iii = 0; iii < 30; iii++) {
			final Button button = Button.create("button " + iii);
			minSize(button, 100, 40);
			buttons.add(button);
			column.subWidgetAdd(button);
		}
		final ScrollView scroll = new ScrollView();
		scroll.setPropertyShowHorizontal(false);
		scroll.setPropertyExpand(Vector2b.TRUE);
		scroll.setPropertyFill(Vector2b.TRUE);
		scroll.setSubWidget(column);
		final Sizer panel = Sizer.vertical(scroll);
		this.windows.setSubWidget(panel);
		panel.calculateMinMaxSize();
		panel.setOrigin(Vector2f.ZERO);
		panel.setSize(new Vector2f(200, 300));
		panel.onChangeSize();
		assertEquals(0.0f, scroll.getScrollOffset().y(), 0.01f, "the top shows");
		buttons.get(0).keepFocus();
		assertTrue(isShownIn(scroll, buttons.get(0)));
		assertFalse(isShownIn(scroll, buttons.get(10)));
		for (int iii = 0; iii < 10; iii++) {
			tab();
		}
		assertSame(buttons.get(10), focused());
		assertTrue(isShownIn(scroll, buttons.get(10)), "scrolled down to it");
		assertTrue(scroll.getScrollOffset().y() > 0.0f);
		// around to the first one: back to the top
		for (int iii = 10; iii < 30; iii++) {
			tab();
		}
		assertSame(buttons.get(0), focused());
		assertTrue(isShownIn(scroll, buttons.get(0)));
		assertEquals(0.0f, scroll.getScrollOffset().y(), 0.01f);
		// Shift+Tab: the last one, at the bottom
		shiftTab();
		assertSame(buttons.get(29), focused());
		assertTrue(isShownIn(scroll, buttons.get(29)));
	}

	@Test
	void aRadioGroupIsOneStopAndTheArrowsMoveInIt() {
		final Button before = Button.create("before");
		final RadioGroup group = RadioGroup.vertical().addRadio("small").addRadio("medium").addRadio("large");
		final Button after = Button.create("after");
		this.windows.setSubWidget(Sizer.vertical(before, group, after));
		final List<RadioButton> radios = group.getRadioButtons();
		// none checked: the first one
		before.keepFocus();
		tab();
		assertSame(radios.get(0).getIndicator(), focused());
		tab();
		assertSame(after, focused(), "one stop for the whole group");
		// one checked: that one
		group.setPropertySelectedIndex(1);
		shiftTab();
		assertSame(radios.get(1).getIndicator(), focused());
		arrow(KeyKeyboard.DOWN);
		assertSame(radios.get(2).getIndicator(), focused());
		assertEquals(2, group.getPropertySelectedIndex(), "the arrow checks it");
		arrow(KeyKeyboard.DOWN);
		assertSame(radios.get(0).getIndicator(), focused(), "around the group");
		arrow(KeyKeyboard.UP);
		assertSame(radios.get(2).getIndicator(), focused());
		radios.get(1).getIndicator().setPropertyDisabled(true);
		arrow(KeyKeyboard.LEFT);
		assertSame(radios.get(0).getIndicator(), focused(), "a disabled radio is passed over");
		assertEquals(0, group.getPropertySelectedIndex());
		tab();
		assertSame(after, focused());
		shiftTab();
		assertSame(radios.get(0).getIndicator(), focused());
		shiftTab();
		assertSame(before, focused());
	}

	@Test
	void theButtonsOfAMenuBarAreNoStops() {
		final MenuBar bar = MenuBar.create().menu("File", () -> MenuPopup.create().item("New", () -> {}))
				.menu("Edit", () -> MenuPopup.create().item("Copy", () -> {}));
		final Entry entry = Entry.create();
		final Button button = Button.create("button");
		this.windows.setSubWidget(Sizer.vertical(bar, entry, button));
		entry.keepFocus();
		tab();
		assertSame(button, focused());
		tab();
		assertSame(entry, focused(), "the bar is passed over");
	}

	@Test
	void aStopInAGirdIsReached() {
		final Button first = Button.create("first");
		final Button inGird = Button.create("in the grid");
		final Gird gird = Gird.create(2).add(0, 0, new Label("name")).add(1, 0, inGird);
		this.windows.setSubWidget(Sizer.vertical(first, gird));
		first.keepFocus();
		tab();
		assertSame(inGird, focused());
		gird.setPropertyDisabled(true);
		assertTrue(inGird.isDisabled(), "a widget in a disabled grid is disabled: it has the grid as parent");
	}

	@Test
	void aPopoverIsAScopeOfItsOwn() {
		final Button main = Button.create("main");
		this.windows.setSubWidget(Sizer.vertical(main, Button.create("main too")));
		final Button one = Button.create("one");
		final Button two = Button.create("two");
		Popover.create().content(Sizer.vertical(one, new Label("tip"), two)).show();
		one.keepFocus();
		tab();
		assertSame(two, focused());
		tab();
		assertSame(one, focused());
	}

	@Test
	void tabGivesTheFocusOnBehalfOfTheKeyboard() {
		final Entry entry = Entry.create();
		final Button button = Button.create("help");
		final PopoverTrigger trigger = PopoverTrigger.create(button).popoverContent(() -> new Label("tip"));
		this.windows.setSubWidget(Sizer.vertical(entry, trigger));
		entry.keepFocus();
		assertFalse(this.windows.getPopoverManager().hasActivePopovers());
		tab();
		assertSame(button, focused());
		assertTrue(this.windows.getPopoverManager().hasActivePopovers(), "a focus from Tab opens the popover");
		tab();
		assertSame(entry, focused());
		assertFalse(this.windows.getPopoverManager().hasActivePopovers());
	}

	@Test
	void aWidgetThatWantsTabKeepsIt() {
		final CompletingEntry path = new CompletingEntry();
		final Button next = Button.create("next");
		this.windows.setSubWidget(Sizer.vertical(path, next));
		path.keepFocus();
		tab();
		assertEquals(1, path.completions);
		assertSame(path, focused());
		assertEquals(List.of("entry"), this.windows.seen, "the window saw it first, as the outermost parent");
	}

	@Test
	void theWindowShortcutsHaveTabFirst() {
		final Button one = Button.create("one");
		this.windows.setSubWidget(Sizer.vertical(one, Button.create("two")));
		this.windows.takeTabAsShortcut = true;
		one.keepFocus();
		tab();
		assertSame(one, focused());
		assertEquals(List.of("shortcut"), this.windows.seen);
	}

	@Test
	void aGameViewThatHasTheFocusGetsTab() {
		for (final boolean consume : new boolean[] { false, true }) {
			final GameView view = new GameView(consume);
			final Button hud = Button.create("menu");
			this.windows.setSubWidget(Sizer.vertical(view, hud));
			view.keepFocus();
			tab();
			shiftTab();
			assertSame(view, focused(), "the focus stays on the game");
			assertEquals(2, view.keys.size());
			assertEquals('\t', view.keys.get(0).getChar());
			assertFalse(view.keys.get(0).specialKey().getShift());
			assertTrue(view.keys.get(1).specialKey().getShift());
			// held: the game sees the repeats
			key(new KeySpecial(), KeyStatus.down);
			key(new KeySpecial(), KeyStatus.downRepeat);
			key(new KeySpecial(), KeyStatus.up);
			assertEquals(4, view.keys.size());
			assertTrue(view.keys.get(3).repeat());
			assertSame(view, focused());
		}
	}

	@Test
	void theWindowThatHasTheFocusGetsTab() {
		final Button button = Button.create("button");
		this.windows.setSubWidget(Sizer.vertical(button));
		// nothing asked for the focus: the window has it (the default focus)
		assertSame(this.windows, focused());
		tab();
		assertSame(this.windows, focused());
		assertEquals(List.of("entry"), this.windows.seen);
	}

	@Test
	void controlTabIsLeftToTheApplication() {
		final Button one = Button.create("one");
		this.windows.setSubWidget(Sizer.vertical(one, Button.create("two")));
		one.keepFocus();
		final KeySpecial control = new KeySpecial();
		control.setCtrlLeft(true);
		press(control);
		final KeySpecial controlShift = new KeySpecial();
		controlShift.setCtrlLeft(true);
		controlShift.setShiftLeft(true);
		press(controlShift);
		assertSame(one, focused());
		assertEquals(List.of("entry", "entry"), this.windows.seen);
	}

	@Test
	void aHeldTabKeepsMoving() {
		final Button one = Button.create("one");
		final Button two = Button.create("two");
		final Button three = Button.create("three");
		this.windows.setSubWidget(Sizer.horizontal(one, two, three));
		one.keepFocus();
		key(new KeySpecial(), KeyStatus.down);
		key(new KeySpecial(), KeyStatus.downRepeat);
		key(new KeySpecial(), KeyStatus.downRepeat);
		key(new KeySpecial(), KeyStatus.up);
		assertSame(one, focused(), "down, two repeats: around once");
	}

	@Test
	void theApiMovesTheFocusToo() {
		final Button one = Button.create("one");
		final Button two = Button.create("two");
		this.windows.setSubWidget(Sizer.horizontal(one, two));
		// from the window itself: the first one, or the last one
		assertTrue(manager().focusNext());
		assertSame(one, focused());
		assertTrue(manager().focusPrevious());
		assertSame(two, focused());
		this.windows.setSubWidget(Sizer.horizontal(new Label("no stop")));
		assertFalse(manager().focusNext());
	}

	@Test
	void tabCompletesThePathTypedInTheFileChooser(@TempDir final Path dir) throws IOException {
		Files.createDirectories(dir.resolve("maps"));
		final FileChooser chooser = FileChooser.open().path(dir);
		this.windows.popUpWidgetPush(chooser);
		final KeySpecial control = new KeySpecial();
		control.setCtrlLeft(true);
		Ewol.getContext().onKeyboard(control, KeyKeyboard.CHARACTER, 'l', KeyStatus.down);
		Ewol.getContext().onKeyboard(control, KeyKeyboard.CHARACTER, 'l', KeyStatus.up);
		final Entry pathEntry = assertInstanceOf(Entry.class, focused());
		for (final char typed : "ma".toCharArray()) {
			Ewol.getContext().onKeyboard(new KeySpecial(), KeyKeyboard.CHARACTER, typed, KeyStatus.down);
			Ewol.getContext().onKeyboard(new KeySpecial(), KeyKeyboard.CHARACTER, typed, KeyStatus.up);
		}
		assertTrue(pathEntry.getPropertyValue().endsWith("/ma"), pathEntry.getPropertyValue());
		tab();
		assertTrue(pathEntry.getPropertyValue().endsWith("/maps/"), pathEntry.getPropertyValue());
		assertSame(pathEntry, focused(), "the completion took Tab");
		// nothing more to complete: Tab moves the focus on
		tab();
		assertTrue(pathEntry.getPropertyValue().endsWith("/maps/"), pathEntry.getPropertyValue());
		assertTrue(focused() != pathEntry && isIn(chooser, focused()), "the focus moved on");
		// Shift+Tab never completes: it goes back
		pathEntry.keepFocus();
		pathEntry.setPropertyValue(dir.resolve("ma").toString());
		shiftTab();
		assertTrue(pathEntry.getPropertyValue().endsWith("/ma"), pathEntry.getPropertyValue());
		assertTrue(focused() != pathEntry && isIn(chooser, focused()), "the focus moved back");
	}
}
