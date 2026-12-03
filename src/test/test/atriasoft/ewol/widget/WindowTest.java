package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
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
		assertEquals("My App", windows.getPropertyTitle());
		assertEquals(List.<Widget>of(content), windows.getChildWidgets());
	}
}
