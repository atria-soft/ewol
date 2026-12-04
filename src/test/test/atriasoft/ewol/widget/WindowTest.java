package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.Popover;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** A window is built as the documentation shows it, without a subclass. */
class WindowTest {

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void aWindowIsBuiltWithoutASubclass() {
		final Label content = Label.create("content");
		final Window windows = new Window().title("My App").content(content);
		assertEquals("My App", windows.getTitle());
		assertEquals(List.<Widget>of(content), windows.getChildren());
	}

	@Test
	void anyPopupClosesWhereverItIsInTheStack() {
		final Window window = new Window().content(Label.create("main"));
		final Label first = Label.create("first");
		final Label second = Label.create("second");
		final Dialog dialog = Dialog.alert("Title", "Text");
		final List<CloseResult> closed = new ArrayList<>();
		dialog.onClose(closed::add);
		window.showPopup(first);
		dialog.show(window);
		window.showPopup(second);
		assertEquals(3, window.getPopupCount());
		assertTrue(window.closePopup(first), "a widget under the top one");
		assertFalse(window.isPopup(first));
		assertFalse(first.isDisposed());
		assertTrue(window.closePopup(dialog), "an overlay closes, CANCELLED");
		assertEquals(List.of(CloseResult.CANCELLED), closed);
		assertEquals(1, window.getPopupCount());
		assertFalse(window.closePopup(first), "not a pop-up any more");
		assertFalse(window.closePopup(Label.create("never shown")));
		assertTrue(window.isPopup(second));
	}

	@Test
	void aPopoverClosesThroughTheWindowToo() {
		final Window window = new Window().content(Label.create("main"));
		final Popover popover = Popover.create().content(Label.create("tip"));
		final List<CloseResult> closed = new ArrayList<>();
		popover.onClose(closed::add);
		assertFalse(window.closePopup(popover), "not shown");
		popover.show(window);
		assertFalse(window.isPopup(popover), "a popover is in its own layer");
		assertTrue(window.closePopup(popover));
		assertFalse(popover.isShowing());
		assertEquals(List.of(CloseResult.CANCELLED), closed);
		assertFalse(window.closePopup(popover), "closed already");
	}
}
