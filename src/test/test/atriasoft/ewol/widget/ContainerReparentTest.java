package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;

import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Composer;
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
}
