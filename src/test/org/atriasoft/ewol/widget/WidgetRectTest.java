package org.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Field;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.gale.render.PixelRect;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The rectangle a 3D view takes from the frame follows the opening and closing of its pop-up, in every scroll mode. */
class WidgetRectTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void settle() throws ReflectiveOperationException {
		set("scale", 1.0f);
	}

	private static void set(final String name, final float value) throws ReflectiveOperationException {
		final Field field = OverlayMotion.class.getDeclaredField(name);
		field.setAccessible(true);
		field.setFloat(null, value);
	}

	/** A 3D view stand-in: it records the rectangle of the widget, the way the view asks the frame, and how often it is drawn. */
	private static final class View extends ScrollableWidget {
		PixelRect seen = null;
		int draws = 0;

		View(final ScrollMode mode) {
			scrollingMode(mode);
			this.origin = new Vector2f(40.0f, 20.0f);
			this.size = new Vector2f(100.0f, 60.0f);
		}

		@Override
		protected void onDraw() {
			this.draws++;
			this.seen = UiFrame.current().widgetRect();
		}
	}

	private static final DrawProperty CLIP = new DrawProperty(new Vector2i(400, 300), Vector2i.ZERO, new Vector2i(400, 300));

	private static View draw(final ScrollableWidget.ScrollMode mode) {
		final UiFrame ui = UiFrame.begin(null);
		try {
			final View view = new View(mode);
			view.systemDraw(CLIP);
			assertNull(ui.widgetRect(), "the rectangle is given back when the widget is drawn");
			return view;
		} finally {
			ui.end();
		}
	}

	@Test
	void theRectangleIsTheWidgetOneInEveryModeWhenNothingMoves() {
		for (final ScrollableWidget.ScrollMode mode : ScrollableWidget.ScrollMode.values()) {
			final View view = draw(mode);
			assertEquals(new PixelRect(40, 20, 100, 60), view.seen, mode.name());
			assertEquals(1, view.draws, mode + " is drawn once");
		}
	}

	@Test
	void theRectangleIsScaledAroundTheCenterOfThePopupThatOpens() throws ReflectiveOperationException {
		set("scale", 0.5f);
		set("centerX", 200.0f);
		set("centerY", 150.0f);
		try {
			// as the viewport of the 2D drawing: 200 + (40 - 200) * 0.5, 150 + (20 - 150) * 0.5, half the size
			assertEquals(new PixelRect(120, 85, 50, 30), draw(ScrollableWidget.ScrollMode.NORMAL).seen);
		} finally {
			set("centerX", 0.0f);
			set("centerY", 0.0f);
		}
	}
}
