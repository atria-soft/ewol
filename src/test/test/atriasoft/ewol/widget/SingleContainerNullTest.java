package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.List;

import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Grid;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Stack;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.Popover;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** A null child is refused everywhere, before anything changes; clearContent() empties a single-child container. */
class SingleContainerNullTest {

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void aNullContentIsRefusedAndClearContentEmpties() {
		final Label label = Label.create("content");
		final Box box = Box.panel(label);
		assertThrows(IllegalArgumentException.class, () -> box.setContent(null));
		assertThrows(IllegalArgumentException.class, () -> box.content(null));
		assertThrows(IllegalArgumentException.class, () -> new Box(null));
		assertSame(label, box.getContent(), "refused: nothing changed");
		box.clearContent();
		assertNull(box.getContent());
		// the label left the box: put in a sizer, it does not take the box's place back
		final Column sizer = Column.of(label);
		assertNull(box.getContent());
		assertEquals(List.<Widget>of(label), sizer.getChildren());
		box.clearContent();
		assertNull(box.getContent(), "an empty container stays empty");
	}

	@Test
	void theWindowTheDialogAndThePopoverEmptyWithClearContent() {
		final Label inWindow = Label.create("window");
		final Window window = new Window().content(inWindow);
		assertThrows(IllegalArgumentException.class, () -> window.setContent(null));
		window.clearContent();
		assertEquals(List.of(), window.getChildren());
		final Label body = Label.create("body");
		final Dialog dialog = Dialog.create().content(body);
		assertThrows(IllegalArgumentException.class, () -> dialog.content(null));
		dialog.clearContent();
		assertNull(dialog.getContent());
		assertNull(TestAccess.parentOf(body));
		final Label tip = Label.create("tip");
		final Popover popover = Popover.create().content(tip);
		assertThrows(IllegalArgumentException.class, () -> popover.setContent(null));
		popover.clearContent();
		assertNull(TestAccess.parentOf(tip));
	}

	@Test
	void aNullAmongSeveralChildrenIsRefusedBeforeTheFirstIsAdded() {
		final Label first = Label.create("first");
		final Label last = Label.create("last");
		final Column sizer = Column.create();
		assertThrows(IllegalArgumentException.class, () -> sizer.add(first, null, last));
		assertEquals(List.of(), sizer.getChildren());
		assertNull(TestAccess.parentOf(first), "nothing was added");
		final Label kept = Label.create("kept");
		sizer.add(kept);
		assertThrows(IllegalArgumentException.class, () -> sizer.setChildren(Arrays.asList(first, null)));
		assertEquals(List.<Widget>of(kept), sizer.getChildren(), "the children stay");
		assertThrows(IllegalArgumentException.class, () -> sizer.replace(kept, null));
		assertEquals(List.<Widget>of(kept), sizer.getChildren());
		final Section section = Section.create("Section");
		assertThrows(IllegalArgumentException.class, () -> section.add(first, null));
		assertNull(TestAccess.parentOf(first), "nothing was added to the body");
	}

	@Test
	void addingANullWidgetIsRefused() {
		final Column sizer = Column.create();
		assertThrows(IllegalArgumentException.class, () -> sizer.add((Widget) null));
		assertThrows(IllegalArgumentException.class, () -> sizer.insert(0, null));
		assertThrows(IllegalArgumentException.class, () -> Column.of(Label.create("a"), null));
		assertThrows(IllegalArgumentException.class, () -> new Stack().add((Widget) null));
		assertThrows(IllegalArgumentException.class, () -> Grid.create().add(null, 0, 0));
		final Window windows = new Window() {};
		assertThrows(IllegalArgumentException.class, () -> windows.showPopup(null));
	}
}
