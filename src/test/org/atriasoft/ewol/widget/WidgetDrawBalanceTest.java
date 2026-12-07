package org.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** A widget whose drawing throws leaves the matrix stack of the frame as it found it. */
class WidgetDrawBalanceTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	private static final class Throwing extends Widget {
		@Override
		protected void onDraw() {
			throw new IllegalStateException("boom");
		}
	}

	@Test
	void aWidgetThatThrowsWhileItIsDrawnPopsItsScope() {
		final UiFrame ui = UiFrame.begin(null);
		try {
			final Matrix4f before = Matrix4f.createMatrixScale(5.0f, 5.0f, 1.0f);
			UiFrame.projection(before);
			final Throwing widget = new Throwing();
			widget.origin = new Vector2f(0.0f, 0.0f);
			widget.size = new Vector2f(40.0f, 30.0f);
			final DrawProperty clip = new DrawProperty(new Vector2i(100, 100), Vector2i.ZERO, new Vector2i(100, 100));
			assertThrows(IllegalStateException.class, () -> widget.systemDraw(clip));
			assertSame(Matrix4f.IDENTITY, ui.camera(), "the camera of the scope is reset");
			// the projection stack was popped: the scope that was pushed gave back the projection it had when it was opened
			assertSame(before, ui.projection());
		} finally {
			ui.end();
		}
	}
}
