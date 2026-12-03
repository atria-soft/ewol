package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;

import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Composer;
import org.atriasoft.ewol.widget.ContainerToggle;
import org.atriasoft.ewol.widget.Gird;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Sizer;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Windows;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** A widget is in one place only: added to a container, it leaves the one it was in. */
class ContainerReparentTest {

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void aWidgetAddedToAnotherSizerLeavesTheFirst() {
		final Label label = Label.create("moving");
		final Sizer first = Sizer.vertical(label);
		final Sizer second = Sizer.vertical();
		second.add(label);
		assertEquals(List.of(), first.getSubWidgets());
		assertEquals(List.<Widget>of(label), second.getSubWidgets());
	}

	@Test
	void aWidgetAddedTwiceToTheSameSizerMovesToTheEnd() {
		final Label one = Label.create("one");
		final Label two = Label.create("two");
		final Sizer sizer = Sizer.vertical(one, two);
		sizer.add(one);
		assertEquals(List.<Widget>of(two, one), sizer.getSubWidgets());
		sizer.subWidgetAddStart(one);
		assertEquals(List.<Widget>of(one, two), sizer.getSubWidgets());
	}

	@Test
	void aChildOfTheSameSizerThatReplacesAnotherIsNotThereTwice() {
		final Label one = Label.create("one");
		final Label two = Label.create("two");
		final Label three = Label.create("three");
		final Sizer sizer = Sizer.vertical(one, two, three);
		sizer.subWidgetReplace(one, three);
		assertEquals(List.<Widget>of(three, two), sizer.getSubWidgets());
	}

	@Test
	void aWidgetSetInAnotherBoxLeavesTheFirst() {
		final Label label = Label.create("moving");
		final Box first = Box.panel(label);
		final Box second = new Box();
		second.setSubWidget(label);
		assertNull(first.getSubWidget());
		assertSame(label, second.getSubWidget());
	}

	@Test
	void theBoxConstructorMakesTheBoxTheParentOfItsChild() {
		final Label label = Label.create("child");
		final Box box = new Box(label);
		// the box is its parent: added elsewhere, the label leaves it
		final Sizer sizer = Sizer.vertical(label);
		assertNull(box.getSubWidget());
		assertEquals(List.<Widget>of(label), sizer.getSubWidgets());
	}

	@Test
	void aWidgetOfASplitPaneMovedToASizerLeavesThePane() {
		final Label label = Label.create("pane");
		final SplitPane split = SplitPane.create();
		split.setFirstWidget(label);
		final Sizer sizer = Sizer.vertical(label);
		assertNull(split.getFirstWidget());
		assertEquals(List.<Widget>of(label), sizer.getSubWidgets());
	}

	@Test
	void aWidgetSetInTheWindowLeavesItsSizer() {
		final Label label = Label.create("main");
		final Sizer sizer = Sizer.vertical(label);
		final Windows windows = new Windows() {};
		windows.setSubWidget(label);
		assertEquals(List.of(), sizer.getSubWidgets());
		assertEquals(List.<Widget>of(label), windows.getChildWidgets());
	}

	@Test
	void theContentMovedOutOfAComposerDoesNotDestroyIt() {
		final Label label = Label.create("content");
		final Composer composer = Composer.create();
		composer.setPropertyRemoveIfUnderRemove(true);
		composer.setSubWidget(label);
		final Sizer sizer = Sizer.vertical(label);
		assertNull(composer.getSubWidget());
		assertFalse(composer.isDestroyed());
		assertEquals(List.<Widget>of(label), sizer.getSubWidgets());
	}

	@Test
	void theLiveChildrenOfAnotherSizerCanBeGivenToSetSubWidgets() {
		final Label one = Label.create("one");
		final Label two = Label.create("two");
		final Sizer first = Sizer.horizontal(one, two);
		final Sizer second = Sizer.horizontal();
		// the list changes while the widgets move: it is copied first
		second.setSubWidgets(first.getSubWidgets());
		assertEquals(List.<Widget>of(one, two), second.getSubWidgets());
		assertEquals(List.of(), first.getSubWidgets());
		// its own children given back: kept, not emptied by the clear before
		second.setSubWidgets(second.getSubWidgets());
		assertEquals(List.<Widget>of(one, two), second.getSubWidgets());
		// listed twice: added once
		second.setSubWidgets(List.of(one, one));
		assertEquals(List.<Widget>of(one), second.getSubWidgets());
	}

	@Test
	void aWidgetMovedToTheOtherSideOfASplitPaneLeavesTheFirstSide() {
		final Label label = Label.create("side");
		final SplitPane split = new SplitPane();
		split.setFirstWidget(label);
		split.setSecondWidget(label);
		assertNull(split.getFirstWidget());
		assertSame(label, split.getSecondWidget());
		split.setFirstWidget(label);
		assertSame(label, split.getFirstWidget());
		assertNull(split.getSecondWidget());
		// still its parent: taken by a sizer, it leaves the pane
		Sizer.horizontal(label);
		assertNull(split.getFirstWidget());
	}

	@Test
	void aWidgetMovedToAnotherSlotOfAToggleLeavesTheFirstSlot() {
		final Label label = Label.create("slot");
		final ContainerToggle toggle = new ContainerToggle();
		toggle.setSubWidget(label, 0);
		toggle.setSubWidget(label, 1);
		assertNull(toggle.getSubWidgets()[0]);
		assertSame(label, toggle.getSubWidgets()[1]);
		Sizer.horizontal(label);
		assertNull(toggle.getSubWidgets()[1], "still its parent: taken by a sizer, it leaves the toggle");
	}

	@Test
	void aWidgetMovedToAnotherCellOfAGirdLeavesTheFirstCell() {
		final Label label = Label.create("cell");
		final Label other = Label.create("other");
		final Gird gird = new Gird();
		gird.subWidgetAdd(0, 0, label);
		gird.subWidgetAdd(1, 0, other);
		gird.subWidgetAdd(1, 1, label);
		assertEquals(List.<Widget>of(other, label), gird.getChildWidgets());
		Sizer.horizontal(label);
		assertEquals(List.<Widget>of(other), gird.getChildWidgets(), "still its parent: taken by a sizer, it leaves the grid");
	}
}
