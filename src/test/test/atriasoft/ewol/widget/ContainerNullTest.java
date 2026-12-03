package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Gird;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Layer;
import org.atriasoft.ewol.widget.Sizer;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Windows;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** A null child: set as the content of a container, it empties it; added to a list of children, it is refused. */
class ContainerNullTest {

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
		final Sizer sizer = Sizer.vertical(label);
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
		final Sizer sizer = Sizer.vertical();
		assertThrows(IllegalArgumentException.class, () -> sizer.add((Widget) null));
		assertThrows(IllegalArgumentException.class, () -> sizer.subWidgetAddStart(null));
		assertThrows(IllegalArgumentException.class, () -> Sizer.vertical(Label.create("a"), null));
		assertThrows(IllegalArgumentException.class, () -> new Layer().add((Widget) null));
		assertThrows(IllegalArgumentException.class, () -> Gird.create().add(0, 0, null));
		final Windows windows = new Windows() {};
		assertThrows(IllegalArgumentException.class, () -> windows.popUpWidgetPush(null));
	}
}
