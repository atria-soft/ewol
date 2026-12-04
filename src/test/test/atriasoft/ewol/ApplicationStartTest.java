package test.atriasoft.ewol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.context.EwolApplication;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The start of an application: {@code Ewol.run(args, app -> app.show(window))}, {@code Window.create}, {@code show}. */
class ApplicationStartTest {
	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void anApplicationIsItsOnCreateAlone() {
		// every callback but onCreate has a default: an application is a lambda
		final StringBuilder created = new StringBuilder();
		final EwolApplication application = context -> created.append("created");
		application.onCreate(null);
		application.onPause(null);
		application.onResume(null);
		application.onStart(null);
		application.onStop(null);
		application.onDestroy(null);
		assertEquals("created", created.toString());
	}

	@Test
	void aWindowIsCreatedWithItsTitleAndItsSize() {
		final Label content = Label.create("content");
		final Window window = Window.create("Users").size(800, 600).content(content);
		assertEquals("Users", window.getTitle());
		assertEquals(800, window.getWidth());
		assertEquals(600, window.getHeight());
		assertEquals(List.<Widget>of(content), window.getChildWidgets());
	}

	@Test
	void showMakesTheWindowCurrentAndSizesTheWindowOfTheSystem() {
		final EwolContext context = new EwolContext(application -> {}) {};
		try {
			final Window window = Window.create("Users").size(640, 480);
			context.show(window);
			assertSame(window, context.getWindows());
			assertEquals("Users", context.getTitle());
			assertEquals(new Vector2f(640, 480), context.getSize());
			// a window without size keeps the size of the system
			final Window other = Window.create("Other");
			context.show(other);
			assertSame(other, context.getWindows());
			assertEquals(new Vector2f(640, 480), context.getSize());
		} finally {
			context.onDestroy(null);
		}
	}

	@Test
	void showWithoutWindowAndRunWithoutOnCreateThrowAndNameTheFix() {
		final IllegalArgumentException none = assertThrows(IllegalArgumentException.class,
				() -> Ewol.getContext().show(null));
		assertTrue(none.getMessage().contains("Window.create"), none.getMessage());
		final IllegalArgumentException run = assertThrows(IllegalArgumentException.class,
				() -> Ewol.run(new String[0], (Consumer<EwolContext>) null));
		assertTrue(run.getMessage().contains("app.show"), run.getMessage());
	}
}
