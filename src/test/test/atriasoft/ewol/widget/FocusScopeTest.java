package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.FloatingPanel;
import org.atriasoft.ewol.widget.FocusScope;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * {@link FocusScope}: Tab and Shift+Tab stay in a container while its scope is active, the focus goes in on activation
 * and comes back on deactivation or removal, an inner scope wins.
 */
class FocusScopeTest {
	private final TextField before = TextField.create();
	private final TextField first = TextField.create();
	private final TextField second = TextField.create();
	private final Button third = Button.create("Third");
	private final TextField after = TextField.create();
	private final Column panel = Column.of(this.first, this.second, this.third);
	private final Column root = Column.of(this.before, this.panel, this.after);
	private HeadlessUi ui;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
	}

	private void show() {
		this.ui = HeadlessUi.show(() -> Window.create("Scope").size(400, 400).content(this.root));
	}

	private Widget focused() {
		return this.ui.getFocusedWidget();
	}

	private void tab() {
		this.ui.press("tab");
	}

	private void shiftTab() {
		this.ui.press("shift+tab");
	}

	@Test
	void tabGoesRoundInsideWhileTheScopeIsActive() {
		show();
		this.before.requestFocus();
		final FocusScope scope = FocusScope.of(this.panel).trap(true);
		assertTrue(scope.isActive());
		assertSame(this.first, focused(), "the focus went to the first tab stop");
		tab();
		assertSame(this.second, focused());
		tab();
		assertSame(this.third, focused());
		tab();
		assertSame(this.first, focused(), "after the last, the first: never out of the panel");
		shiftTab();
		assertSame(this.third, focused(), "Shift+Tab goes round the other way");
		shiftTab();
		assertSame(this.second, focused());
	}

	@Test
	void withoutTheTrapTabGoesThroughTheWholeWindow() {
		show();
		this.third.requestFocus();
		tab();
		assertSame(this.after, focused());
		FocusScope.of(this.panel);
		this.third.requestFocus();
		tab();
		assertSame(this.after, focused(), "a scope not active changes nothing");
	}

	@Test
	void ofGivesTheSameScopeAndRefusesNull() {
		assertSame(FocusScope.of(this.panel), FocusScope.of(this.panel));
		assertNotSame(FocusScope.of(this.panel), FocusScope.of(this.root));
		assertThrows(IllegalArgumentException.class, () -> FocusScope.of(null));
		assertFalse(FocusScope.of(this.panel).isActive());
		assertSame(this.panel, FocusScope.of(this.panel).getContainer());
	}

	@Test
	void theFocusGoesBackWhenTheScopeIsReleased() {
		show();
		this.before.requestFocus();
		final FocusScope scope = FocusScope.of(this.panel).trap(true);
		tab();
		assertSame(this.second, focused());
		scope.trap(false);
		assertFalse(scope.isActive());
		assertSame(this.before, focused(), "back to the widget that had it before");
		this.third.requestFocus();
		tab();
		assertSame(this.after, focused(), "Tab goes through the window again");
	}

	@Test
	void aFocusMovedOutsideIsLeftAloneOnRelease() {
		show();
		this.before.requestFocus();
		final FocusScope scope = FocusScope.of(this.panel).trap(true);
		this.ui.click(this.after);
		assertSame(this.after, focused(), "the mouse is not trapped");
		scope.trap(false);
		assertSame(this.after, focused());
	}

	@Test
	void aTabFromOutsideEntersTheScope() {
		show();
		this.before.requestFocus();
		FocusScope.of(this.panel).trap(true);
		this.ui.click(this.after);
		tab();
		assertSame(this.first, focused());
		this.ui.click(this.before);
		shiftTab();
		assertSame(this.third, focused(), "backward from outside: the last one");
	}

	@Test
	void theChosenWidgetGetsTheFocusOnActivation() {
		show();
		this.before.requestFocus();
		FocusScope.of(this.panel).initialFocus(this.second).trap(true);
		assertSame(this.second, focused());
		tab();
		assertSame(this.third, focused());
	}

	@Test
	void aFocusAlreadyInsideStaysWhereItIs() {
		show();
		this.second.requestFocus();
		final FocusScope scope = FocusScope.of(this.panel).trap(true);
		assertSame(this.second, focused());
		scope.trap(false);
		assertSame(this.second, focused(), "nothing to give back: it was inside");
	}

	@Test
	void anInnerScopeWinsWhileBothAreActive() {
		final TextField innerOne = TextField.create();
		final TextField innerTwo = TextField.create();
		final Column inner = Column.of(innerOne, innerTwo);
		this.panel.add(inner);
		show();
		this.before.requestFocus();
		final FocusScope outer = FocusScope.of(this.panel).trap(true);
		assertSame(this.first, focused());
		final FocusScope innerScope = FocusScope.of(inner).trap(true);
		assertSame(innerOne, focused());
		tab();
		assertSame(innerTwo, focused());
		tab();
		assertSame(innerOne, focused(), "the inner scope keeps Tab");
		shiftTab();
		assertSame(innerTwo, focused());
		innerScope.trap(false);
		assertSame(this.first, focused(), "the focus went back to what had it in the outer scope");
		this.third.requestFocus();
		tab();
		assertSame(innerOne, focused(), "the outer scope covers the inner widgets");
		tab();
		tab();
		assertSame(this.first, focused(), "and goes round without leaving the panel");
		outer.trap(false);
		assertSame(this.before, focused());
	}

	@Test
	void aScopeRemovedWhileActiveReleasesTheFocus() {
		show();
		this.before.requestFocus();
		final FocusScope scope = FocusScope.of(this.panel).trap(true);
		tab();
		assertSame(this.second, focused());
		this.root.remove(this.panel);
		assertFalse(scope.isActive(), "the panel left: the scope ended at once");
		this.ui.frame();
		assertSame(this.before, focused(), "the focus is back where it was, at the next frame");
		tab();
		assertSame(this.after, focused(), "Tab is free again");
	}

	@Test
	void aScopeOfAWidgetThatEndsReleasesTheFocus() {
		show();
		this.after.requestFocus();
		final FocusScope scope = FocusScope.of(this.panel).trap(true);
		this.panel.dispose();
		assertFalse(scope.isActive());
		this.ui.frame();
		assertSame(this.after, focused());
	}

	@Test
	void aScopeRemovedWithAnAncestorEnds() {
		final Column holder = Column.of(this.panel);
		this.root.add(holder);
		show();
		this.before.requestFocus();
		final FocusScope scope = FocusScope.of(this.panel).trap(true);
		this.root.remove(holder);
		assertFalse(scope.isActive());
		this.ui.frame();
		assertSame(this.before, focused());
	}

	@Test
	void theFocusIsNotGivenBackToAWidgetThatLeavesWithTheContainer() {
		// P holds the button W and the form C; activating the scope on C remembers W, and removing P takes W away too
		final TextField formField = TextField.create();
		final Column form = Column.of(formField);
		final Button opener = Button.create("Open");
		final Column holder = Column.of(opener, form);
		this.root.add(holder);
		show();
		opener.requestFocus();
		final FocusScope scope = FocusScope.of(form).trap(true);
		assertSame(formField, focused());
		this.root.remove(holder);
		this.ui.frame();
		assertFalse(scope.isActive());
		assertNotSame(opener, focused(), "the button left with the holder: it does not get the focus back");
		assertFalse(opener.isFocused());
	}

	@Test
	void aListenerThatChangesTheContainerDuringTheRemovalDoesNotBreakIt() {
		// the focus goes back to `before`, whose focus listener adds a widget to the root: it must not run inside
		// root.remove(...) (a ListIterator) nor inside root.clear() (a for-each)
		final int[] heard = new int[1];
		this.before.onFocus(() -> {
			heard[0]++;
			this.root.add(TextField.create());
		});
		show();
		this.before.requestFocus();
		heard[0] = 0;
		FocusScope.of(this.panel).trap(true);
		this.root.remove(this.panel);
		assertEquals(0, heard[0], "nothing ran inside remove()");
		this.ui.frame();
		assertEquals(1, heard[0], "the focus went back once the container was done");
	}

	@Test
	void aListenerThatChangesTheContainerDuringAClearDoesNotBreakIt() {
		final int[] heard = new int[1];
		this.before.onFocus(() -> {
			heard[0]++;
			this.root.add(TextField.create());
		});
		show();
		this.before.requestFocus();
		FocusScope.of(this.panel).trap(true);
		heard[0] = 0;
		this.root.clear();
		assertEquals(0, heard[0], "nothing ran inside clear()");
		this.ui.frame();
		assertFalse(FocusScope.of(this.panel).isActive());
	}

	@Test
	void aScopeSetUpOnAnotherWindowBeforeItIsShownTrapsOnceItIs() {
		show();
		this.before.requestFocus();
		final TextField outside = TextField.create();
		final TextField one = TextField.create();
		final TextField two = TextField.create();
		final Column box = Column.of(one, two);
		final Window windowB = Window.create("B").size(400, 400).content(Column.of(outside, box));
		final FocusScope scope = FocusScope.of(box).trap(true);
		assertTrue(scope.isActive(), "registered with the window of the container, not the one shown");
		assertSame(this.before, focused(), "the window shown keeps its focus");
		this.ui.press("tab");
		assertSame(this.first, focused(), "and its own Tab is not narrowed by a scope of another window");
		final HeadlessUi uiB = HeadlessUi.show(windowB);
		outside.requestFocus();
		uiB.press("tab");
		assertSame(one, uiB.getFocusedWidget(), "a Tab from outside enters the scope");
		uiB.press("tab");
		assertSame(two, uiB.getFocusedWidget());
		uiB.press("tab");
		assertSame(one, uiB.getFocusedWidget(), "and goes round inside");
	}

	@Test
	void aScopeActiveInAnotherWindowEndsWhenItsContainerIsRemoved() {
		show();
		final Window windowA = this.ui.getWindow();
		this.before.requestFocus();
		final FocusScope scope = FocusScope.of(this.panel).trap(true);
		assertSame(this.first, focused());
		final TextField other = TextField.create();
		final HeadlessUi uiB = HeadlessUi.show(Window.create("B").size(400, 400).content(Column.of(other)));
		this.root.remove(this.panel);
		assertFalse(scope.isActive(), "the scope of window A ended, though B is the window shown");
		uiB.frame();
		assertNotSame(this.before, uiB.getFocusedWidget(),
				"the focus did not go back to a widget of the window that is not shown");
		final HeadlessUi uiA = HeadlessUi.show(windowA);
		this.before.requestFocus();
		uiA.press("tab");
		assertSame(this.after, uiA.getFocusedWidget(), "nothing of the scope is left in A: Tab goes through the window");
	}

	@Test
	void activatingBehindADialogRegistersWithoutStealingTheFocus() {
		show();
		this.before.requestFocus();
		final TextField dialogOne = TextField.create();
		final TextField dialogTwo = TextField.create();
		final Dialog dialog = Dialog.create().title("Modal").content(Column.of(dialogOne, dialogTwo))
				.addFooter(Button.create("OK"));
		dialog.show(this.ui.getWindow());
		dialogOne.requestFocus();
		final FocusScope scope = FocusScope.of(this.panel).trap(true);
		assertTrue(scope.isActive(), "registered");
		assertSame(dialogOne, focused(), "the dialog keeps its focus");
		tab();
		assertSame(dialogTwo, focused(), "and its Tab");
		dialog.close();
		this.ui.frame();
		this.before.requestFocus();
		tab();
		assertSame(this.first, focused(), "once the dialog is gone, a Tab from outside enters the scope");
	}

	@Test
	void activatingAContainerOutOfAnyWindowIsRefused() {
		show();
		final Column lost = Column.of(TextField.create());
		assertThrows(IllegalStateException.class, () -> FocusScope.of(lost).trap(true));
		assertFalse(FocusScope.of(lost).isActive());
	}

	@Test
	void aHiddenContainerIsNotATrap() {
		show();
		this.before.requestFocus();
		final FocusScope scope = FocusScope.of(this.panel).trap(true);
		this.panel.setVisible(false);
		this.before.requestFocus();
		tab();
		assertSame(this.after, focused(), "a hidden panel traps nothing");
		this.panel.setVisible(true);
		assertTrue(scope.isActive(), "it takes over when it is shown again");
		this.before.requestFocus();
		tab();
		assertSame(this.first, focused());
	}

	@Test
	void aDialogOnTopKeepsTabAndTheScopeGoesOnBelow() {
		show();
		this.before.requestFocus();
		FocusScope.of(this.panel).trap(true);
		final TextField dialogOne = TextField.create();
		final TextField dialogTwo = TextField.create();
		final Dialog dialog = Dialog.create().title("Modal").content(Column.of(dialogOne, dialogTwo))
				.addFooter(Button.create("OK"));
		dialog.show(this.ui.getWindow());
		dialogOne.requestFocus();
		tab();
		assertSame(dialogTwo, focused());
		tab();
		tab();
		assertSame(dialogOne, focused(), "Tab stays in the dialog, the scope below does not interfere");
		dialog.close();
		this.first.requestFocus();
		shiftTab();
		assertSame(this.third, focused(), "the scope traps again once the dialog is gone");
	}

	@Test
	void aScopeInADialogCanBeTurnedOnAndOff() {
		show();
		final TextField one = TextField.create();
		final TextField two = TextField.create();
		final Column form = Column.of(one, two);
		final Dialog dialog = Dialog.create().title("Form").content(Column.of(form, Button.create("Other")));
		dialog.show(this.ui.getWindow());
		final FocusScope scope = FocusScope.of(form).trap(true);
		assertSame(one, focused());
		tab();
		tab();
		assertSame(one, focused(), "the scope narrows the dialog to the form");
		scope.trap(false);
		two.requestFocus();
		tab();
		assertFalse(focused() == one || focused() == two, "the whole dialog again");
	}

	@Test
	void aScopeInAFloatingPanelTrapsTabAndEndsWithThePanel() {
		show();
		this.before.requestFocus();
		this.ui.frame();
		final TextField one = TextField.create();
		final TextField two = TextField.create();
		final Column content = Column.of(one, two);
		final FloatingPanel floating = FloatingPanel.create("scope").content(content).bounds(100, 80, 250, 200);
		floating.show(this.ui.getWindow());
		this.ui.frame();
		final FocusScope scope = FocusScope.of(content).trap(true);
		assertSame(one, focused(), "the focus goes into the panel");
		tab();
		assertSame(two, focused());
		tab();
		assertSame(one, focused(), "Tab stays in the content of the panel");
		shiftTab();
		assertSame(two, focused());
		floating.close();
		this.ui.frame();
		assertFalse(scope.isActive(), "the scope ends with the panel");
		assertSame(this.before, focused(), "the focus goes back to the widget that had it");
		tab();
		assertSame(this.first, focused(), "Tab goes through the whole window again");
	}
}
