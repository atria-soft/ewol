package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;

import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.WidgetManager;
import org.atriasoft.ewol.widget.notification.DefaultNotificationManager;
import org.atriasoft.ewol.widget.notification.Toast;
import org.atriasoft.ewol.widget.notification.ToastConfig;
import org.atriasoft.ewol.widget.notification.ToastTestAccess;
import org.atriasoft.ewol.widget.notification.ToastType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * A toast is a card of the configured width, the edge margin away from the window border; the
 * margin around it (the room of its shadow) does not take the clicks, and a toast that does not
 * change is not built again on each frame.
 */
class ToastTest {
	private static final Vector2f WINDOW = new Vector2f(800, 600);

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static Vector2f frameOrigin(final Toast toast) {
		final Box box = ToastTestAccess.rootBox(toast);
		final Insets margin = ToastTestAccess.shadowMargin(toast);
		return box.getOrigin().add(margin.left(), margin.bottom());
	}

	private static Vector2f frameSize(final Toast toast) {
		return ToastTestAccess.rootBox(toast).getSize().less(ToastTestAccess.shadowMargin(toast).toVector2f());
	}

	@Test
	void theCardHasTheConfiguredWidthAtTheEdgeMargin() {
		final ToastConfig config = new ToastConfig();
		final DefaultNotificationManager manager = new DefaultNotificationManager(config);
		manager.onWindowChangeSize(WINDOW);
		final Toast toast = manager.show(ToastType.INFO, "Saved", "The map is saved");
		final Vector2f frame = frameOrigin(toast);
		final Vector2f size = frameSize(toast);
		assertEquals(config.getWidth(), size.x(), 0.01f);
		assertEquals(WINDOW.x() - config.getEdgeMargin().x(), frame.x() + size.x(), 0.01f);
		assertEquals(config.getEdgeMargin().y(), frame.y(), 0.01f);
		manager.closeAll();
	}

	@Test
	void theShadowAroundTheCardLeavesTheClicksToWhatIsUnder() {
		final DefaultNotificationManager manager = new DefaultNotificationManager(new ToastConfig());
		manager.onWindowChangeSize(WINDOW);
		final Toast toast = manager.show(ToastType.WARNING, "Low memory", "Close a map");
		final Vector2f frame = frameOrigin(toast);
		final Vector2f size = frameSize(toast);
		assertTrue(ToastTestAccess.shadowMargin(toast).bottom() > 4, "the toast keeps room for its shadow");
		assertNotNull(manager.getWidgetAtPos(frame.add(size.multiply(0.5f))));
		// in the shadow, under the card and beside it
		assertNull(manager.getWidgetAtPos(new Vector2f(frame.x() + 20, frame.y() - 4)));
		assertNull(manager.getWidgetAtPos(new Vector2f(frame.x() - 3, frame.y() + 10)));
		manager.closeAll();
	}

	@Test
	void anIdleToastDoesNotAskForARedraw() {
		final DefaultNotificationManager manager = new DefaultNotificationManager(new ToastConfig());
		manager.onWindowChangeSize(WINDOW);
		manager.show(ToastType.ERROR, "Failed", "The file is locked");
		final WidgetManager widgetManager = Ewol.getContext().getWidgetManager();
		// the first frame builds the toast
		manager.onRegenerateDisplay();
		widgetManager.isDrawingNeeded();
		// the next ones have nothing to build again, nor ask for another frame
		manager.onRegenerateDisplay();
		assertFalse(widgetManager.isDrawingNeeded());
		manager.closeAll();
	}

	@Test
	void closeAllKeepsAToastShownByAnOnCloseListener() {
		final DefaultNotificationManager manager = new DefaultNotificationManager(new ToastConfig());
		manager.onWindowChangeSize(WINDOW);
		final Toast[] later = new Toast[1];
		final Toast first = manager.show(ToastType.INFO, "First", "closes, then says so");
		first.onClose(result -> later[0] = manager.show(ToastType.INFO, "Then", "shown by the listener"));
		manager.show(ToastType.INFO, "Second", "closed too");
		manager.closeAll();
		assertFalse(first.isShowing());
		assertNotNull(later[0]);
		assertTrue(later[0].isShowing(), "the toast of the listener is not lost");
		assertTrue(manager.hasActiveToasts());
		manager.closeAll();
		assertFalse(manager.hasActiveToasts());
	}

	@Test
	void getToastsGivesTheShownOnesNotTheQueue() {
		final DefaultNotificationManager manager = new DefaultNotificationManager(new ToastConfig().maxVisibleToasts(3));
		manager.onWindowChangeSize(WINDOW);
		final Toast first = manager.show(ToastType.INFO, "1", "shown");
		manager.show(ToastType.INFO, "2", "shown");
		manager.show(ToastType.INFO, "3", "shown");
		final Toast fourth = manager.show(ToastType.INFO, "4", "queued behind the three");
		assertEquals(List.of("1", "2", "3"), manager.getToasts().stream().map(Toast::getTitle).toList());
		assertTrue(manager.hasActiveToasts());
		// the first one leaves: the queued one is shown
		first.close();
		assertEquals(List.of("2", "3", "4"), manager.getToasts().stream().map(Toast::getTitle).toList());
		assertTrue(manager.getToasts().contains(fourth));
		manager.closeAll();
		assertTrue(manager.getToasts().isEmpty());
	}

	@Test
	void showingNoToastNamesTheFix() {
		final DefaultNotificationManager manager = new DefaultNotificationManager(new ToastConfig());
		final IllegalArgumentException none = assertThrows(IllegalArgumentException.class, () -> manager.show((Toast) null));
		assertTrue(none.getMessage().contains("Toast.info(title, text)"), none.getMessage());
	}

	@Test
	void whatTheManagerReadsOfAToastIsNotPublic() {
		final Set<String> internals = Set.of("getShadowMargin", "advanceTime", "getRootBox", "layoutAt",
				"getCalculatedMinSize", "regenerate", "draw");
		for (final Method method : Toast.class.getMethods()) {
			assertFalse(internals.contains(method.getName()), "Toast." + method.getName() + " is public");
		}
	}
}
