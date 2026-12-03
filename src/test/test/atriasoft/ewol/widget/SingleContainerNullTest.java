package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Grid;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Stack;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** A null child: set as the content of a container, it empties it; added to a list of children, it is refused. */
class SingleContainerNullTest {

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void settingANullContentEmptiesTheContainer() {
		final Label label = Label.create("content");
		final Box box = Box.panel(label);
		box.setSubWidget(null);
		assertNull(box.getSubWidget());
		// the label left the box: put in a sizer, it does not take the box's place back
		final Column sizer = Column.of(label);
		assertNull(box.getSubWidget());
		assertEquals(List.<Widget>of(label), sizer.getSubWidgets());
	}

	@Test
	void aNullChildEmptiesTheContainerToo() {
		final Box box = Box.panel(Label.create("content"));
		box.child(null);
		assertNull(box.getSubWidget());
	}

	@Test
	void addingANullWidgetIsRefused() {
		final Column sizer = Column.create();
		assertThrows(IllegalArgumentException.class, () -> sizer.add((Widget) null));
		assertThrows(IllegalArgumentException.class, () -> sizer.subWidgetAddStart(null));
		assertThrows(IllegalArgumentException.class, () -> Column.of(Label.create("a"), null));
		assertThrows(IllegalArgumentException.class, () -> new Stack().add((Widget) null));
		assertThrows(IllegalArgumentException.class, () -> Grid.create().add(0, 0, null));
		final Window windows = new Window() {};
		assertThrows(IllegalArgumentException.class, () -> windows.popUpWidgetPush(null));
	}
}
