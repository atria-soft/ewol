package test.atriasoft.ewol;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.atriasoft.etk.Configs;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.context.EwolApplication;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.GaleContext;

/**
 * Test context for running unit tests without a graphical context.
 * This class initializes a minimal Ewol context that allows widget creation
 * in unit tests.
 */
public class EwolTestContext {

	private static boolean initialized = false;
	/** The windows of the tests: a widget holds its parent weakly, so a window nobody holds may be collected. */
	private static final List<Window> WINDOWS = new CopyOnWriteArrayList<>();

	/**
	 * A window a test can show an overlay over: it is kept alive for the whole run (a window held only by an
	 * overlay's weak parent could be collected under the test).
	 * @return a new window
	 */
	public static Window window() {
		final Window window = new Window() {};
		WINDOWS.add(window);
		return window;
	}

	/**
	 * Put a window in place of the current one, as {@code EwolContext.show(window)} does, or none (null: the state
	 * before the application shows one, which show(...) refuses).
	 * @param window the window, null for none
	 */
	public static void setCurrentWindow(final Window window) {
		if (window != null) {
			Ewol.getContext().show(window);
			return;
		}
		try {
			final Method replace = EwolContext.class.getDeclaredMethod("replaceWindow", Window.class);
			replace.setAccessible(true);
			replace.invoke(Ewol.getContext(), (Object) null);
		} catch (final ReflectiveOperationException ex) {
			throw new IllegalStateException("EwolContext.replaceWindow is not there any more", ex);
		}
	}

	/**
	 * Initialize the test context. This method is idempotent - it can be called
	 * multiple times but will only initialize the context once.
	 */
	public static synchronized void init() {
		if (initialized) {
			return;
		}
		// Initialize ewol libraries (Uri, Gale, Esvg)
		Ewol.init();
		// Configure a default font for widgets that need text rendering
		Configs.getConfigFonts().set("FreeSherif", 12);
		// Create a test application
		EwolApplication testApp = new TestEwolApplication();
		// Create the EwolContext first
		EwolContext ewolContext = new EwolContext(testApp);
		// Create the test Gale context with the EwolContext as the application
		new EwolTestGaleContext(ewolContext);
		initialized = true;
	}

	/**
	 * Minimal Ewol application for testing.
	 */
	private static class TestEwolApplication implements EwolApplication {
		@Override
		public void onCreate(EwolContext context) {}

		@Override
		public void onDestroy(EwolContext context) {}

		@Override
		public void onPause(EwolContext context) {}

		@Override
		public void onResume(EwolContext context) {}

		@Override
		public void onStart(EwolContext context) {}

		@Override
		public void onStop(EwolContext context) {}
	}

	/**
	 * Minimal Gale context for testing.
	 * This creates a GaleContext that uses an EwolContext as its application.
	 */
	private static class EwolTestGaleContext extends GaleContext {

		public EwolTestGaleContext(EwolContext ewolContext) {
			super(ewolContext, new String[0]);
			// GaleContext.setContext(this) is already called in the super constructor
		}

		@Override
		public int run() {
			return 0;
		}
	}
}
