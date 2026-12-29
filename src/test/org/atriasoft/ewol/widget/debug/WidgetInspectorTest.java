package org.atriasoft.ewol.widget.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.gale.context.GaleContext;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Each window makes an inspector, that hardly anybody shows: it loads nothing until then. */
class WidgetInspectorTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	private static int resources() {
		return GaleContext.getContext().getResourcesManager().getResourceCount();
	}

	@Test
	void nothingIsLoadedUntilItShows() {
		final int before = WidgetInspectorTest.resources();
		final WidgetInspector inspector = new WidgetInspector();
		inspector.onWindowChangeSize(new Vector2f(400.0f, 300.0f));
		inspector.onRegenerateDisplay();
		assertFalse(inspector.isEnabled());
		assertEquals(before, WidgetInspectorTest.resources());

		inspector.toggle();
		inspector.onRegenerateDisplay();
		assertTrue(WidgetInspectorTest.resources() > before, "it writes with a font once it shows");
	}
}
