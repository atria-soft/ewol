package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.Widget;
import org.junit.jupiter.api.Test;

/**
 * The camera of a widget: its point (0,0) must be at the corner of its viewport, also in a viewport of odd size,
 * else the last pixel column of the widget (the right border of a button 171 px wide) is clipped.
 */
class CameraTranslationTest {

	@Test
	void anOddViewportIsMovedByExactlyHalfItsSize() {
		final Vector3f odd = TestAccess.cameraTranslation(171, 37, Vector2f.ZERO, 0, 0);
		assertEquals(-85.5f, odd.x(), 0.0f);
		assertEquals(-18.5f, odd.y(), 0.0f);
		final Vector3f even = TestAccess.cameraTranslation(170, 36, Vector2f.ZERO, 0, 0);
		assertEquals(-85.0f, even.x(), 0.0f);
		assertEquals(-18.0f, even.y(), 0.0f);
	}

	@Test
	void theScrollOffsetIsCutToWholePixels() {
		final Vector3f scrolled = TestAccess.cameraTranslation(170, 36, new Vector2f(-3.6f, 2.4f), -5, 0);
		assertEquals(-85.0f - 8.0f, scrolled.x(), 0.0f);
		assertEquals(-18.0f + 2.0f, scrolled.y(), 0.0f);
		assertEquals(-1.0f, scrolled.z(), 0.0f);
	}
}
