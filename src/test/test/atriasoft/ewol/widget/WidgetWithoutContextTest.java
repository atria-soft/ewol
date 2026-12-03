package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.ewol.widget.Label;
import org.atriasoft.gale.context.GaleContext;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** A widget built before the context exists (in main(), a static field) says where to build it. */
class WidgetWithoutContextTest {

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void aWidgetBuiltWithoutContextThrowsAnIllegalStateException() {
		final GaleContext context = GaleContext.getContext();
		GaleContext.setContext(null);
		try {
			final IllegalStateException error = assertThrows(IllegalStateException.class, () -> new Label("too early"));
			assertTrue(error.getMessage().contains("EwolApplication.onCreate"), error.getMessage());
			assertTrue(error.getMessage().contains("Label"), error.getMessage());
		} finally {
			GaleContext.setContext(context);
		}
	}
}
