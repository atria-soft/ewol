package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Image;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** An image without a size of its own: the size of the picture, or one side asked and the other in proportion. */
class ImageNaturalSizeTest {
	private static final float DELTA = 1.0f;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static Vector2f least(final Image image) {
		image.calculateMinMaxSize();
		return image.getCalculateMinSize();
	}

	@Test
	void oneSideAskedGivesTheOtherAtTheProportionsOfThePicture() {
		final Uri source = new Uri("THEME", "icon/home.svg", "ewol");
		final Vector2f natural = least(Image.create(source));
		assertTrue(natural.x() > 0.0f && natural.y() > 0.0f, "the size of the picture itself: " + natural);
		final Vector2f wide = least(Image.create(source).minWidth(2.0f * natural.x()));
		assertEquals(2.0f * natural.x(), wide.x(), DELTA);
		assertEquals(2.0f * natural.y(), wide.y(), DELTA, "the height follows, not 0");
		final Vector2f high = least(Image.create(source).minHeight(natural.y() / 2.0f));
		assertEquals(natural.x() / 2.0f, high.x(), DELTA, "the width follows, not 0");
	}
}
