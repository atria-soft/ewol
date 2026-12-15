/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget.media;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.compositing.CompositingImage;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.media.ImageCropper;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.UserInput;

/** The image cropper: the frame and its handles, the ratio, the zoom, the rotations, the keys, the events. */
class ImageCropperTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
	}

	/** A 400 x 200 image, a different color per pixel column so a crop can be recognized. */
	private static BufferedImage picture() {
		final BufferedImage image = new BufferedImage(400, 200, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < 200; y++) {
			for (int x = 0; x < 400; x++) {
				image.setRGB(x, y, 0xFF000000 | (x % 256) << 16 | (y % 256) << 8 | 0x40);
			}
		}
		return image;
	}

	private static HeadlessUi show(final ImageCropper cropper) {
		return HeadlessUi.show(() -> Window.create("Cropper").size(640, 480).content(Column.of(cropper, Button.create("Other"))));
	}

	private static Object geometry(final ImageCropper cropper) throws ReflectiveOperationException {
		final Method method = ImageCropper.class.getDeclaredMethod("geometry");
		method.setAccessible(true);
		return method.invoke(cropper);
	}

	/** Where a point of the image is, in the coordinates of the window. */
	private static Vector2f at(final ImageCropper cropper, final double imageX, final double imageY) {
		try {
			final Object geometry = geometry(cropper);
			final Method toX = ImageCropper.class.getDeclaredMethod("toScreenX", geometry.getClass(), double.class);
			final Method toY = ImageCropper.class.getDeclaredMethod("toScreenY", geometry.getClass(), double.class);
			toX.setAccessible(true);
			toY.setAccessible(true);
			final float x = (Float) toX.invoke(cropper, geometry, imageX);
			final float y = (Float) toY.invoke(cropper, geometry, imageY);
			return new Vector2f(cropper.getOrigin().x() + x, cropper.getOrigin().y() + y);
		} catch (final ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static List<Rectangle> listen(final ImageCropper cropper) {
		final List<Rectangle> seen = new ArrayList<>();
		cropper.onCropChange(seen::add);
		return seen;
	}

	@Test
	void theFrameStartsOnAllTheImage() {
		final ImageCropper cropper = ImageCropper.create(picture());
		show(cropper);
		assertEquals(new Rectangle(0, 0, 400, 200), cropper.getCrop());
		assertEquals(1.0, cropper.getViewZoom(), 1e-9);
	}

	@Test
	void withoutAnImageThereIsNothingToCropAndNothingCrashes() {
		final ImageCropper cropper = ImageCropper.create();
		final HeadlessUi ui = show(cropper);
		assertNull(cropper.crop());
		assertTrue(cropper.getCrop().isEmpty());
		cropper.rotateRight();
		cropper.zoomIn();
		ui.frame();
	}

	@Test
	void aDragOfTheCornerResizesTheFrameAndTellsIt() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		final List<Rectangle> seen = listen(cropper);
		cropper.setCrop(100, 50, 200, 100);
		assertTrue(seen.isEmpty(), "a setter is silent");
		ui.drag(at(cropper, 300, 150), at(cropper, 340, 170));
		assertEquals(new Rectangle(100, 50, 240, 120), cropper.getCrop());
		assertFalse(seen.isEmpty());
		assertEquals(cropper.getCrop(), seen.get(seen.size() - 1));
	}

	@Test
	void aDragOfASideMovesOnlyThatSide() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		cropper.setCrop(100, 50, 200, 100);
		ui.drag(at(cropper, 100, 100), at(cropper, 130, 100));
		assertEquals(new Rectangle(130, 50, 170, 100), cropper.getCrop());
		ui.drag(at(cropper, 200, 50), at(cropper, 200, 70));
		assertEquals(new Rectangle(130, 70, 170, 80), cropper.getCrop());
	}

	@Test
	void aDragInsideTheFrameMovesIt() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		cropper.setCrop(100, 50, 100, 60);
		ui.drag(at(cropper, 150, 80), at(cropper, 190, 100));
		assertEquals(new Rectangle(140, 70, 100, 60), cropper.getCrop());
	}

	@Test
	void theFrameStaysInsideTheImage() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		cropper.setCrop(100, 50, 100, 60);
		ui.drag(at(cropper, 150, 80), at(cropper, 700, 500));
		assertEquals(new Rectangle(300, 140, 100, 60), cropper.getCrop());
		ui.drag(at(cropper, 350, 170), at(cropper, -500, -500));
		assertEquals(new Rectangle(0, 0, 100, 60), cropper.getCrop());
		ui.drag(at(cropper, 100, 60), at(cropper, 900, 900));
		final Rectangle crop = cropper.getCrop();
		assertTrue(crop.x + crop.width <= 400 && crop.y + crop.height <= 200, "resized " + crop);
	}

	@Test
	void theFrameKeepsItsMinimumSize() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		cropper.setMinCropSize(40);
		cropper.setCrop(100, 50, 200, 100);
		ui.drag(at(cropper, 300, 150), at(cropper, 10, 10));
		final Rectangle crop = cropper.getCrop();
		assertEquals(40, crop.width);
		assertEquals(40, crop.height);
		assertEquals(100, crop.x);
		assertEquals(50, crop.y);
		cropper.setCrop(10, 10, 3, 3);
		assertEquals(40, cropper.getCrop().width);
		assertEquals(40, cropper.getCrop().height);
	}

	@Test
	void aFixedRatioIsKeptByTheResizeFromACornerAndASide() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		cropper.setAspectRatio(2.0);
		assertEquals(new Rectangle(0, 0, 400, 200), cropper.getCrop());
		cropper.setCrop(100, 50, 100, 50);
		assertEquals(2.0, cropper.getAspectRatio(), 1e-9);
		ui.drag(at(cropper, 200, 100), at(cropper, 260, 130));
		Rectangle crop = cropper.getCrop();
		assertEquals(2.0, crop.width / (double) crop.height, 0.05, "corner " + crop);
		assertTrue(crop.width > 100);
		ui.drag(at(cropper, crop.x + crop.width, crop.y + crop.height / 2.0), at(cropper, crop.x + crop.width - 40, crop.y + crop.height / 2.0));
		crop = cropper.getCrop();
		assertEquals(2.0, crop.width / (double) crop.height, 0.05, "side " + crop);
	}

	@Test
	void theRatioCutsTheFrameAroundItsCenter() {
		final ImageCropper cropper = ImageCropper.create(picture());
		show(cropper);
		cropper.setAspectRatio(1.0);
		assertEquals(new Rectangle(100, 0, 200, 200), cropper.getCrop());
		cropper.setAspectRatio(0.0);
		cropper.setCrop(0, 0, 400, 200);
		assertEquals(new Rectangle(0, 0, 400, 200), cropper.getCrop());
	}

	@Test
	void theWheelZoomsAroundThePointerAndTheFrameIsNotTouched() {
		final ImageCropper cropper = ImageCropper.create(picture());
		show(cropper);
		final List<Rectangle> seen = listen(cropper);
		cropper.setCrop(100, 50, 100, 60);
		cropper.setViewZoom(4.0);
		final Vector2f point = at(cropper, 170, 90);
		UserInput.mouse(cropper, KeyStatus.down, 5, point);
		assertEquals(5.0, cropper.getViewZoom(), 1e-9);
		final Vector2f after = at(cropper, 170, 90);
		assertEquals(point.x(), after.x(), 2.0, "the point under the pointer stays there");
		assertEquals(point.y(), after.y(), 2.0);
		UserInput.mouse(cropper, KeyStatus.down, 4, point);
		assertEquals(4.0, cropper.getViewZoom(), 1e-9);
		assertEquals(new Rectangle(100, 50, 100, 60), cropper.getCrop());
		assertTrue(seen.isEmpty(), "the zoom is not a change of the crop");
	}

	@Test
	void theZoomHasLimitsAndTheButtonsCallIt() {
		final ImageCropper cropper = ImageCropper.create(picture());
		show(cropper);
		cropper.setViewZoom(0.1);
		assertEquals(1.0, cropper.getViewZoom(), 1e-9);
		cropper.setViewZoom(1000.0);
		assertEquals(16.0, cropper.getViewZoom(), 1e-9);
		cropper.resetView();
		assertEquals(1.0, cropper.getViewZoom(), 1e-9);
		cropper.zoomIn();
		assertEquals(1.25, cropper.getViewZoom(), 1e-9);
		cropper.zoomOut();
		assertEquals(1.0, cropper.getViewZoom(), 1e-9);
	}

	@Test
	void whenZoomedADragOutsideTheFramePansTheView() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		final List<Rectangle> seen = listen(cropper);
		cropper.setCrop(150, 80, 40, 40);
		cropper.setViewZoom(4.0);
		final Vector2f before = at(cropper, 150, 80);
		final Vector2f start = at(cropper, 230, 120);
		ui.drag(start, new Vector2f(start.x() - 30.0f, start.y() + 20.0f));
		final Vector2f after = at(cropper, 150, 80);
		assertEquals(before.x() - 30.0f, after.x(), 1.5);
		assertEquals(before.y() + 20.0f, after.y(), 1.5);
		assertEquals(new Rectangle(150, 80, 40, 40), cropper.getCrop());
		assertTrue(seen.isEmpty());
	}

	@Test
	void aQuarterTurnTurnsTheImageAndTheFrameWithIt() {
		final ImageCropper cropper = ImageCropper.create(picture());
		show(cropper);
		final List<Rectangle> seen = listen(cropper);
		cropper.setCrop(0, 0, 100, 50);
		cropper.rotateRight();
		assertEquals(200, cropper.getImage().getWidth());
		assertEquals(400, cropper.getImage().getHeight());
		assertEquals(new Rectangle(150, 0, 50, 100), cropper.getCrop());
		cropper.rotateLeft();
		assertEquals(400, cropper.getImage().getWidth());
		assertEquals(new Rectangle(0, 0, 100, 50), cropper.getCrop());
		assertTrue(seen.isEmpty(), "the API is silent");
		cropper.rotateRight();
		cropper.rotateRight();
		assertEquals(new Rectangle(300, 150, 100, 50), cropper.getCrop());
	}

	@Test
	void theCroppedPixelsAreTheOnesOfTheTurnedImage() {
		final ImageCropper cropper = ImageCropper.create(picture());
		show(cropper);
		cropper.setCrop(10, 20, 100, 50);
		final BufferedImage straight = cropper.crop();
		assertEquals(100, straight.getWidth());
		assertEquals(50, straight.getHeight());
		assertEquals(picture().getRGB(10, 20), straight.getRGB(0, 0));
		cropper.rotateRight();
		final BufferedImage turned = cropper.crop();
		assertEquals(50, turned.getWidth());
		assertEquals(100, turned.getHeight());
		// the top left pixel of the turned crop is the bottom left one of the straight crop
		assertEquals(straight.getRGB(0, 49), turned.getRGB(0, 0));
		assertEquals(straight.getRGB(99, 0), turned.getRGB(49, 99));
	}

	@Test
	void theFlipsMirrorTheImageAndTheFrame() {
		final ImageCropper cropper = ImageCropper.create(picture());
		show(cropper);
		cropper.setCrop(0, 0, 100, 50);
		cropper.flipHorizontal();
		assertEquals(new Rectangle(300, 0, 100, 50), cropper.getCrop());
		assertEquals(picture().getRGB(399, 0), cropper.getImage().getRGB(0, 0));
		cropper.flipVertical();
		assertEquals(new Rectangle(300, 150, 100, 50), cropper.getCrop());
		assertEquals(picture().getRGB(399, 199), cropper.getImage().getRGB(0, 0));
	}

	@Test
	void theRatioSurvivesATurn() {
		final ImageCropper cropper = ImageCropper.create(picture());
		show(cropper);
		cropper.setAspectRatio(2.0);
		cropper.rotateRight();
		final Rectangle crop = cropper.getCrop();
		assertEquals(2.0, crop.width / (double) crop.height, 0.05);
		assertTrue(crop.x >= 0 && crop.y >= 0 && crop.x + crop.width <= 200 && crop.y + crop.height <= 400, "inside " + crop);
	}

	@Test
	void theArrowsMoveTheFrameAndShiftResizesIt() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		final List<Rectangle> seen = listen(cropper);
		cropper.setCrop(100, 50, 100, 60);
		ui.pointerDown(at(cropper, 5, 5)).pointerUp(at(cropper, 5, 5));
		ui.press("right");
		assertTrue(cropper.getCrop().x > 100);
		assertEquals(50, cropper.getCrop().y);
		assertFalse(seen.isEmpty());
		final int width = cropper.getCrop().width;
		ui.press("shift+right");
		assertTrue(cropper.getCrop().width > width);
		final int height = cropper.getCrop().height;
		ui.press("shift+down");
		assertTrue(cropper.getCrop().height > height);
	}

	@Test
	void thePlusMinusAndRKeys() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		final List<Rectangle> seen = listen(cropper);
		ui.pointerDown(at(cropper, 5, 5)).pointerUp(at(cropper, 5, 5));
		UserInput.type(cropper, '+');
		assertEquals(1.25, cropper.getViewZoom(), 1e-9);
		UserInput.type(cropper, '-');
		assertEquals(1.0, cropper.getViewZoom(), 1e-9);
		assertTrue(seen.isEmpty());
		UserInput.type(cropper, 'r');
		assertEquals(200, cropper.getImage().getWidth());
		assertFalse(seen.isEmpty(), "a key is the user's: the frame turned");
		UserInput.type(cropper, 'R');
		assertEquals(400, cropper.getImage().getWidth());
		assertNotNull(ui);
	}

	@Test
	void aDisabledCropperTakesNoInputButTheApiStillWorks() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		final List<Rectangle> seen = listen(cropper);
		cropper.setCrop(100, 50, 100, 60);
		cropper.setDisabled(true);
		ui.drag(at(cropper, 150, 80), at(cropper, 250, 120));
		assertEquals(new Rectangle(100, 50, 100, 60), cropper.getCrop());
		UserInput.mouse(cropper, KeyStatus.down, 5, at(cropper, 150, 80));
		assertEquals(1.0, cropper.getViewZoom(), 1e-9);
		assertTrue(seen.isEmpty());
		cropper.setCrop(0, 0, 50, 50);
		assertEquals(new Rectangle(0, 0, 50, 50), cropper.getCrop());
		ui.frame();
	}

	@Test
	void shiftLeftAndUpShrinkAFrameOfAFixedRatio() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		cropper.setAspectRatio(2.0);
		cropper.setCrop(100, 50, 200, 100);
		ui.pointerDown(at(cropper, 5, 5)).pointerUp(at(cropper, 5, 5));
		final Rectangle start = cropper.getCrop();
		ui.press("shift+left");
		assertTrue(cropper.getCrop().width < start.width, "shift+left: " + cropper.getCrop());
		assertEquals(2.0, cropper.getCrop().width / (double) cropper.getCrop().height, 0.05);
		final Rectangle narrower = cropper.getCrop();
		ui.press("shift+up");
		assertTrue(cropper.getCrop().height < narrower.height, "shift+up: " + cropper.getCrop());
		assertEquals(2.0, cropper.getCrop().width / (double) cropper.getCrop().height, 0.05);
		final Rectangle smaller = cropper.getCrop();
		ui.press("shift+right");
		assertTrue(cropper.getCrop().width > smaller.width, "shift+right grows it again: " + cropper.getCrop());
	}

	@Test
	void aFlipOrATurnByKeyTellsItEvenWhenTheFrameNumbersStay() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		final List<Rectangle> seen = listen(cropper);
		ui.pointerDown(at(cropper, 5, 5)).pointerUp(at(cropper, 5, 5));
		assertEquals(new Rectangle(0, 0, 400, 200), cropper.getCrop());
		UserInput.type(cropper, 'h');
		assertEquals(1, seen.size(), "the frame covers all the image, flipped: same numbers, other picture");
		assertEquals(new Rectangle(0, 0, 400, 200), seen.get(0));
		UserInput.type(cropper, 'v');
		assertEquals(2, seen.size());
		UserInput.type(cropper, 'R');
		assertEquals(3, seen.size());
		assertEquals(200, cropper.getImage().getWidth());
		cropper.flipHorizontal();
		cropper.rotateRight();
		assertEquals(3, seen.size(), "the API stays silent");
	}

	@Test
	void altWithALetterNeitherTurnsNorFlips() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		final List<Rectangle> seen = listen(cropper);
		ui.pointerDown(at(cropper, 5, 5)).pointerUp(at(cropper, 5, 5));
		ui.press("alt+r");
		ui.press("alt+h");
		assertEquals(400, cropper.getImage().getWidth());
		assertTrue(seen.isEmpty());
	}

	@Test
	void theKeysAndTheWheelWaitForTheEndOfADrag() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		final List<Rectangle> seen = listen(cropper);
		cropper.setCrop(100, 50, 200, 100);
		ui.pointerDown(at(cropper, 300, 150));
		ui.pointerDrag(at(cropper, 330, 160));
		final Rectangle during = cropper.getCrop();
		UserInput.type(cropper, 'r');
		UserInput.type(cropper, '+');
		UserInput.mouse(cropper, KeyStatus.down, 5, at(cropper, 150, 80));
		assertEquals(400, cropper.getImage().getWidth(), "no turn during a drag");
		assertEquals(1.0, cropper.getViewZoom(), 1e-9, "no zoom during a drag");
		assertEquals(during, cropper.getCrop());
		ui.pointerUp(at(cropper, 330, 160));
		assertFalse(seen.isEmpty());
		UserInput.type(cropper, '+');
		assertEquals(1.25, cropper.getViewZoom(), 1e-9, "the keys work again");
	}

	@Test
	void aDragEndsWhenTheCropperIsDisabledOrGetsAnotherImage() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		cropper.setCrop(100, 50, 200, 100);
		ui.pointerDown(at(cropper, 300, 150));
		ui.pointerDrag(at(cropper, 330, 160));
		cropper.setDisabled(true);
		cropper.setDisabled(false);
		final Rectangle kept = cropper.getCrop();
		ui.pointerDrag(at(cropper, 380, 190));
		ui.pointerUp(at(cropper, 380, 190));
		assertEquals(kept, cropper.getCrop(), "the old gesture is over");
		ui.pointerDown(at(cropper, 330, 160));
		ui.pointerDrag(at(cropper, 360, 170));
		cropper.setImage(picture());
		final Rectangle fresh = cropper.getCrop();
		ui.pointerDrag(at(cropper, 380, 190));
		ui.pointerUp(at(cropper, 380, 190));
		assertEquals(fresh, cropper.getCrop(), "a new image ends the drag");
	}

	@Test
	void aDragEndsWhenAnAncestorIsDisabled() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final Column column = Column.of(cropper, Button.create("Other"));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Cropper").size(640, 480).content(column));
		cropper.setCrop(100, 50, 200, 100);
		ui.pointerDown(at(cropper, 300, 150));
		ui.pointerDrag(at(cropper, 330, 160));
		column.setDisabled(true);
		ui.pointerDrag(at(cropper, 350, 170));
		ui.pointerUp(at(cropper, 350, 170));
		column.setDisabled(false);
		final Rectangle kept = cropper.getCrop();
		ui.pointerDrag(at(cropper, 380, 190));
		assertEquals(kept, cropper.getCrop(), "no drag goes on: the grab was released");
		final List<Rectangle> seen = listen(cropper);
		ui.drag(at(cropper, kept.x + kept.width, kept.y + kept.height), at(cropper, 390, 195));
		assertFalse(seen.isEmpty(), "a new drag works");
	}

	/** Whether the four corners of a frame are inside the image turned by an angle (a pixel of tolerance). */
	private static boolean insideTurned(final BufferedImage image, final Rectangle crop, final double degrees) {
		final double rad = Math.toRadians(degrees);
		final double cos = Math.cos(rad);
		final double sin = Math.sin(rad);
		final double middleX = image.getWidth() * 0.5;
		final double middleY = image.getHeight() * 0.5;
		for (final double[] corner : new double[][] { { crop.x, crop.y }, { crop.x + crop.width, crop.y },
				{ crop.x + crop.width, crop.y + crop.height }, { crop.x, crop.y + crop.height } }) {
			final double dx = corner[0] - middleX;
			final double dy = corner[1] - middleY;
			final double sx = middleX + cos * dx + sin * dy;
			final double sy = middleY - sin * dx + cos * dy;
			if (sx < -1.0 || sx > image.getWidth() + 1.0 || sy < -1.0 || sy > image.getHeight() + 1.0) {
				return false;
			}
		}
		return true;
	}

	@Test
	void aFrameStoppedAtItsMinimumSideStillFitsInTheTurnedImage() {
		final ImageCropper cropper = ImageCropper.create(picture());
		show(cropper);
		cropper.setCrop(0, 90, 400, 20);
		cropper.setAngle(45.0);
		final Rectangle crop = cropper.getCrop();
		assertEquals(16, crop.height, crop.toString());
		assertTrue(crop.width < 268, "the long side shrinks to what fits: " + crop);
		assertTrue(insideTurned(cropper.getImage(), crop, cropper.getAngle()), "every corner inside " + crop);
	}

	@Test
	void aQuarterTurnKeepsTheFrameTheUserAskedFor() {
		final ImageCropper cropper = ImageCropper.create(picture());
		show(cropper);
		cropper.setCrop(50, 20, 200, 100);
		cropper.setAngle(30.0);
		cropper.rotateRight();
		cropper.setAngle(0.0);
		assertEquals(new Rectangle(80, 50, 100, 200), cropper.getCrop());
		cropper.rotateLeft();
		assertEquals(new Rectangle(50, 20, 200, 100), cropper.getCrop());
	}

	@Test
	void aLargerMinimumSizeOrARatioBringsTheAngleBackIn() {
		final BufferedImage square = new BufferedImage(120, 120, BufferedImage.TYPE_INT_ARGB);
		final ImageCropper cropper = ImageCropper.create(square);
		show(cropper);
		cropper.setAngle(40.0);
		cropper.setMinCropSize(100);
		assertTrue(cropper.getAngle() < 40.0, "the angle is capped: " + cropper.getAngle());
		assertTrue(insideTurned(square, cropper.getCrop(), cropper.getAngle()), "inside " + cropper.getCrop());
	}

	@Test
	void theAngleIsClampedToFortyFiveDegrees() {
		final ImageCropper cropper = ImageCropper.create(picture());
		show(cropper);
		cropper.setAngle(60.0);
		assertEquals(45.0, cropper.getAngle(), 1e-9);
		cropper.setAngle(-123.0);
		assertEquals(-45.0, cropper.getAngle(), 1e-9);
		cropper.setAngle(12.5);
		assertEquals(12.5, cropper.getAngle(), 1e-9);
		cropper.setAngle(Double.NaN);
		assertEquals(0.0, cropper.getAngle(), 1e-9);
		assertEquals(30.0, cropper.angle(30.0).getAngle(), 1e-9);
	}

	@Test
	void theFrameStaysInsideTheTurnedImage() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		cropper.setAngle(30.0);
		assertTrue(insideTurned(cropper.getImage(), cropper.getCrop(), 30.0), "turned " + cropper.getCrop());
		assertTrue(cropper.getCrop().width < 400 && cropper.getCrop().height < 200, "shrunk " + cropper.getCrop());
		// a drag of the frame, then of a corner, stays inside as well
		ui.drag(at(cropper, cropper.getCrop().x + 10, cropper.getCrop().y + 10), at(cropper, 900, 900));
		assertTrue(insideTurned(cropper.getImage(), cropper.getCrop(), 30.0), "moved " + cropper.getCrop());
		final Rectangle crop = cropper.getCrop();
		ui.drag(at(cropper, crop.x + crop.width, crop.y + crop.height), at(cropper, 900, 900));
		assertTrue(insideTurned(cropper.getImage(), cropper.getCrop(), 30.0), "resized " + cropper.getCrop());
		// a locked ratio is kept
		cropper.setAspectRatio(2.0);
		cropper.setAngle(-40.0);
		assertEquals(2.0, cropper.getCrop().width / (double) cropper.getCrop().height, 0.05);
		assertTrue(insideTurned(cropper.getImage(), cropper.getCrop(), -40.0), "ratio " + cropper.getCrop());
	}

	@Test
	void turningAndTurningBackGivesTheOriginalFrameAgain() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		cropper.setAngle(30.0);
		final Rectangle fitted = cropper.getCrop();
		assertTrue(fitted.width < 400, "shrunk " + fitted);
		cropper.setAngle(0.0);
		assertEquals(new Rectangle(0, 0, 400, 200), cropper.getCrop());
		// a wobble never shrinks the frame below the fit of its largest angle
		cropper.setAngle(30.0);
		cropper.setAngle(10.0);
		cropper.setAngle(30.0);
		cropper.setAngle(5.0);
		cropper.setAngle(30.0);
		assertEquals(fitted, cropper.getCrop());
		// the keys go back as well, and tell the frame
		cropper.setAngle(0.0);
		final List<Rectangle> seen = listen(cropper);
		ui.pointerDown(at(cropper, 5, 5)).pointerUp(at(cropper, 5, 5));
		for (int iii = 0; iii < 5; iii++) {
			UserInput.type(cropper, ']');
		}
		final int afterTurn = seen.size();
		assertTrue(afterTurn > 0);
		for (int iii = 0; iii < 5; iii++) {
			UserInput.type(cropper, '[');
		}
		assertEquals(0.0, cropper.getAngle(), 1e-9);
		assertEquals(new Rectangle(0, 0, 400, 200), cropper.getCrop());
	}

	@Test
	void aMovedFrameIsTheOneToFitAgain() {
		final ImageCropper cropper = ImageCropper.create(picture());
		show(cropper);
		cropper.setCrop(50, 40, 100, 80);
		cropper.setAngle(30.0);
		cropper.setAngle(0.0);
		assertEquals(new Rectangle(50, 40, 100, 80), cropper.getCrop());
	}

	@Test
	void theFreeAngleStopsWhereTheMinimumSizeStillFits() {
		final BufferedImage small = new BufferedImage(120, 120, BufferedImage.TYPE_INT_ARGB);
		final ImageCropper cropper = ImageCropper.create(small);
		cropper.setMinCropSize(100);
		show(cropper);
		cropper.setAngle(45.0);
		assertTrue(cropper.getAngle() < 45.0 && cropper.getAngle() > 5.0, "angle " + cropper.getAngle());
		assertTrue(cropper.getCrop().width >= 100 && cropper.getCrop().height >= 100, "size " + cropper.getCrop());
		assertTrue(insideTurned(cropper.getImage(), cropper.getCrop(), cropper.getAngle()), "inside " + cropper.getCrop());
	}

	@Test
	void withoutTheRotateRingADragBesideACornerDoesNotTurnTheImage() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		assertTrue(cropper.isRotateByDrag());
		cropper.rotateByDrag(false);
		assertFalse(cropper.isRotateByDrag());
		cropper.setCrop(100, 50, 200, 100);
		final Vector2f corner = at(cropper, 300, 150);
		final Vector2f center = at(cropper, 200, 100);
		final Vector2f start = new Vector2f(corner.x() + 15.0f, corner.y() - 15.0f);
		final double rad = Math.toRadians(-20.0);
		final double dx = start.x() - center.x();
		final double dy = start.y() - center.y();
		ui.drag(start, new Vector2f((float) (center.x() + Math.cos(rad) * dx - Math.sin(rad) * dy),
				(float) (center.y() + Math.sin(rad) * dx + Math.cos(rad) * dy)));
		assertEquals(0.0, cropper.getAngle(), 1e-9);
		assertEquals(new Rectangle(100, 50, 200, 100), cropper.getCrop());
	}

	@Test
	void theSetterIsSilentAndTheKeysAndTheDragTellTheAngle() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		final List<Double> seen = new ArrayList<>();
		cropper.onAngleChange(seen::add);
		cropper.setAngle(10.0);
		assertTrue(seen.isEmpty(), "a setter is silent");
		ui.pointerDown(at(cropper, 5, 5)).pointerUp(at(cropper, 5, 5));
		UserInput.type(cropper, ']');
		assertEquals(11.0, cropper.getAngle(), 1e-9);
		UserInput.type(cropper, '[');
		UserInput.type(cropper, '[');
		assertEquals(9.0, cropper.getAngle(), 1e-9);
		UserInput.type(cropper, '}');
		assertEquals(9.1, cropper.getAngle(), 1e-9);
		assertEquals(4, seen.size());
		assertEquals(9.1, seen.get(3), 1e-9);
	}

	@Test
	void aDragOutsideACornerTurnsTheImage() {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		final List<Double> seen = new ArrayList<>();
		cropper.onAngleChange(seen::add);
		cropper.setCrop(100, 50, 200, 100);
		final Vector2f corner = at(cropper, 300, 150);
		final Vector2f center = at(cropper, 200, 100);
		final Vector2f start = new Vector2f(corner.x() + 15.0f, corner.y() - 15.0f);
		final double rad = Math.toRadians(-20.0);
		final double dx = start.x() - center.x();
		final double dy = start.y() - center.y();
		final Vector2f end = new Vector2f((float) (center.x() + Math.cos(rad) * dx - Math.sin(rad) * dy),
				(float) (center.y() + Math.sin(rad) * dx + Math.cos(rad) * dy));
		ui.drag(start, end);
		assertEquals(20.0, cropper.getAngle(), 1.0);
		assertFalse(seen.isEmpty());
		assertTrue(insideTurned(cropper.getImage(), cropper.getCrop(), cropper.getAngle()));
		// the other way turns the other way
		final double back = Math.toRadians(20.0);
		final Vector2f again = new Vector2f(corner.x() + 15.0f, corner.y() - 15.0f);
		final double ax = again.x() - center.x();
		final double ay = again.y() - center.y();
		ui.drag(again, new Vector2f((float) (center.x() + Math.cos(back) * ax - Math.sin(back) * ay),
				(float) (center.y() + Math.sin(back) * ax + Math.cos(back) * ay)));
		assertEquals(0.0, cropper.getAngle(), 1.0);
	}

	@Test
	void theCropAtZeroDegreesIsTheOldCrop() {
		final BufferedImage source = picture();
		final ImageCropper cropper = ImageCropper.create(source);
		show(cropper);
		cropper.setCrop(30, 20, 120, 80);
		final BufferedImage crop = cropper.crop();
		assertEquals(120, crop.getWidth());
		assertEquals(80, crop.getHeight());
		for (int y = 0; y < 80; y++) {
			for (int x = 0; x < 120; x++) {
				assertEquals(source.getRGB(30 + x, 20 + y), crop.getRGB(x, y));
			}
		}
	}

	@Test
	void aQuarterTurnThroughTheFreeAnglePathMatchesTheQuarterTurn() {
		final BufferedImage source = new BufferedImage(60, 60, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < 60; y++) {
			for (int x = 0; x < 60; x++) {
				source.setRGB(x, y, 0xFF000000 | (x * 4) << 16 | (y * 4) << 8 | ((x * 7 + y * 3) % 256));
			}
		}
		final ImageCropper cropper = ImageCropper.create(source);
		show(cropper);
		cropper.rotateRight();
		final BufferedImage quarter = cropper.getImage();
		final BufferedImage free = ImageCropper.crop(source, 90.0, new Rectangle(0, 0, 60, 60));
		for (int y = 0; y < 60; y++) {
			for (int x = 0; x < 60; x++) {
				final int a = quarter.getRGB(x, y);
				final int b = free.getRGB(x, y);
				for (int shift = 0; shift <= 24; shift += 8) {
					assertTrue(Math.abs(((a >>> shift) & 0xff) - ((b >>> shift) & 0xff)) <= 1, "pixel " + x + "," + y);
				}
			}
		}
	}

	@Test
	void theTurnedCropIsBilinearAndInTheRightDirection() {
		// the red channel is x, the green one is y: a plane, so a bilinear sample is exact
		final BufferedImage source = new BufferedImage(200, 200, BufferedImage.TYPE_INT_RGB);
		for (int y = 0; y < 200; y++) {
			for (int x = 0; x < 200; x++) {
				source.setRGB(x, y, x << 16 | y << 8);
			}
		}
		final double degrees = 20.0;
		final double rad = Math.toRadians(degrees);
		final BufferedImage out = ImageCropper.crop(source, degrees, new Rectangle(80, 80, 40, 40));
		for (int row = 0; row < 40; row += 3) {
			for (int column = 0; column < 40; column += 3) {
				final double dx = 80 + column + 0.5 - 100.0;
				final double dy = 80 + row + 0.5 - 100.0;
				final double expectedX = 100.0 + Math.cos(rad) * dx + Math.sin(rad) * dy - 0.5;
				final double expectedY = 100.0 - Math.sin(rad) * dx + Math.cos(rad) * dy - 0.5;
				final int rgb = out.getRGB(column, row);
				assertEquals(expectedX, (rgb >> 16) & 0xff, 2.0, "red at " + column + "," + row);
				assertEquals(expectedY, (rgb >> 8) & 0xff, 2.0, "green at " + column + "," + row);
			}
		}
	}

	@Test
	void aTurnedCropHasTheSizeOfTheFrameAndNoEmptyCorner() {
		final ImageCropper cropper = ImageCropper.create(picture());
		show(cropper);
		cropper.setAngle(33.0);
		final BufferedImage crop = cropper.crop();
		assertEquals(cropper.getCrop().width, crop.getWidth());
		assertEquals(cropper.getCrop().height, crop.getHeight());
		assertEquals(0xFF, crop.getRGB(0, 0) >>> 24);
		assertEquals(0xFF, crop.getRGB(crop.getWidth() - 1, crop.getHeight() - 1) >>> 24);
	}

	private static Object fieldOf(final Object owner, final Class<?> type, final String name) throws ReflectiveOperationException {
		final Field field = type.getDeclaredField(name);
		field.setAccessible(true);
		return field.get(owner);
	}

	/** How far a point of the screen is outside the turned image, in pixels of the image (negative inside). */
	private static double outsideTurned(final ImageCropper cropper, final Object geometry, final Vector3f point, final double degrees)
			throws ReflectiveOperationException {
		final Method toX = ImageCropper.class.getDeclaredMethod("toImageX", geometry.getClass(), float.class);
		final Method toY = ImageCropper.class.getDeclaredMethod("toImageY", geometry.getClass(), float.class);
		toX.setAccessible(true);
		toY.setAccessible(true);
		final double dx = (Double) toX.invoke(cropper, geometry, point.x()) - 200.0;
		final double dy = (Double) toY.invoke(cropper, geometry, point.y()) - 100.0;
		final double rad = Math.toRadians(degrees);
		// back to the picture, as the cropper does
		final double u = Math.cos(rad) * dx + Math.sin(rad) * dy;
		final double v = -Math.sin(rad) * dx + Math.cos(rad) * dy;
		return Math.max(Math.abs(u) - 200.0, Math.abs(v) - 100.0);
	}

	@Test
	void theEdgeOfATurnedImageFadesOutInsteadOfCuttingHard() throws ReflectiveOperationException {
		final ImageCropper cropper = ImageCropper.create(picture());
		final HeadlessUi ui = show(cropper);
		// upright: one quad, every corner opaque
		ui.frame();
		final CompositingImage upright = (CompositingImage) fieldOf(cropper, ImageCropper.class, "picture");
		for (final Color color : (Color[]) fieldOf(upright, CompositingImage.class, "vboDataColors")) {
			assertEquals(1.0f, color.a(), 1e-6f);
		}
		cropper.setAngle(30.0);
		ui.frame();
		final CompositingImage picture = (CompositingImage) fieldOf(cropper, ImageCropper.class, "picture");
		final Color[] colors = (Color[]) fieldOf(picture, CompositingImage.class, "vboDataColors");
		final Vector3f[] coords = (Vector3f[]) fieldOf(picture, CompositingImage.class, "vboDataCoords");
		final Object geometry = geometry(cropper);
		int faded = 0;
		int opaque = 0;
		for (int iii = 0; iii < colors.length; iii++) {
			final double outside = outsideTurned(cropper, geometry, coords[iii], 30.0);
			if (colors[iii].a() <= 1e-6f) {
				faded++;
				// the fringe is a band less than a pixel wide just outside the edge of the image
				assertTrue(outside > 0.0 && outside <= 1.0, "a faded corner is just outside the turned image: " + outside);
			} else if (colors[iii].a() >= 1.0f - 1e-6f) {
				opaque++;
				assertTrue(outside <= 1e-3, "an opaque corner is inside the turned image: " + outside);
			}
		}
		assertTrue(faded > 0, "the edge of the turned image has a transparent fringe");
		assertTrue(opaque > 0, "the inside of the turned image stays opaque");
	}

	@Test
	void aFlipMirrorsTheAngleAndTheControlsDrawAndTurn() {
		final ImageCropper cropper = ImageCropper.create(picture()).angleControls(true);
		final HeadlessUi ui = show(cropper);
		final List<Double> seen = new ArrayList<>();
		cropper.onAngleChange(seen::add);
		cropper.setAngle(15.0);
		cropper.flipHorizontal();
		assertEquals(-15.0, cropper.getAngle(), 1e-9);
		assertTrue(seen.isEmpty());
		assertTrue(cropper.isAngleControls());
		ui.frame();
		// the reset button is under the picture, at the bottom right of the widget
		final Vector2f origin = cropper.getOrigin();
		final Vector2f size = cropper.getSize();
		ui.pointerDown(new Vector2f(origin.x() + size.x() - 30.0f, origin.y() + 18.0f))
				.pointerUp(new Vector2f(origin.x() + size.x() - 30.0f, origin.y() + 18.0f));
		assertEquals(0.0, cropper.getAngle(), 1e-9);
		assertEquals(1, seen.size());
		assertEquals(0.0, seen.get(0), 1e-9);
		// the picture still takes the drag of its frame above the controls
		final List<Rectangle> crops = listen(cropper);
		cropper.setCrop(100, 50, 100, 60);
		ui.drag(at(cropper, 150, 80), at(cropper, 170, 90));
		assertFalse(crops.isEmpty());
		cropper.angleControls(false);
		ui.frame();
	}

	@Test
	void aNewImageResetsTheFrameAndTheView() {
		final ImageCropper cropper = ImageCropper.create(picture());
		show(cropper);
		cropper.setCrop(100, 50, 100, 60);
		cropper.setViewZoom(3.0);
		cropper.setImage(new BufferedImage(80, 60, BufferedImage.TYPE_INT_ARGB));
		assertEquals(new Rectangle(0, 0, 80, 60), cropper.getCrop());
		assertEquals(1.0, cropper.getViewZoom(), 1e-9);
	}
}
