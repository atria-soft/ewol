package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;

import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Image;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/** An image without a size of its own: the size of the picture, or one side asked and the other in proportion. */
class ImageNaturalSizeTest {
	private static final float DELTA = 1.0f;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@AfterEach
	void backToOne() {
		Ewol.setUiScale(1.0f);
	}

	private static Vector2f least(final Image image) {
		WidgetInternals.measure(image);
		return image.getMeasuredMinSize();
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

	@Test
	void theNaturalSizeOfABitmapIsInLogicalPixelsLikeEverythingElse() {
		final Image bitmap = new Image();
		bitmap.setSource(new BufferedImage(48, 30, BufferedImage.TYPE_INT_ARGB));
		assertEquals(new Vector2f(48, 30), least(bitmap), "scale 1: one pixel of the bitmap, one of the screen");
		Ewol.setUiScale(2.0f);
		assertEquals(new Vector2f(96, 60), least(bitmap), "scale 2: twice as large");
		Ewol.setUiScale(1.5f);
		assertEquals(new Vector2f(72, 45), least(bitmap), "scale 1.5");
		// one side asked: the other follows at the proportions, the asked side being scaled already
		final Image wide = new Image();
		wide.setSource(new BufferedImage(48, 30, BufferedImage.TYPE_INT_ARGB));
		wide.minWidth(96);
		Ewol.setUiScale(2.0f);
		assertEquals(new Vector2f(192, 120), least(wide));
	}

	@Test
	void theNaturalSizeOfAnSvgFollowsTheScale() {
		final Uri source = new Uri("THEME", "icon/home.svg", "ewol");
		final Vector2f one = least(Image.create(source));
		Ewol.setUiScale(2.0f);
		final Vector2f two = least(Image.create(source));
		assertEquals(2.0f * one.x(), two.x(), DELTA);
		assertEquals(2.0f * one.y(), two.y(), DELTA);
	}
}
