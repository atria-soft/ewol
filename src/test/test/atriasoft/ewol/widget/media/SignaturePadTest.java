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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.media.SignaturePad;
import org.atriasoft.ewol.widget.media.SignaturePoint;
import org.atriasoft.ewol.widget.media.SignatureStroke;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The signature pad: the strokes the pointer draws, undo and clear, the image, the events, the keys. */
class SignaturePadTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
	}

	private static HeadlessUi show(final SignaturePad pad) {
		return HeadlessUi.show(() -> Window.create("Pad").size(640, 420).content(Column.of(pad, Button.create("Other"))));
	}

	/** A point of the pad, in the coordinates of the window, from its bottom left corner. */
	private static Vector2f at(final SignaturePad pad, final float x, final float y) {
		return new Vector2f(pad.getOrigin().x() + x, pad.getOrigin().y() + y);
	}

	/** A stroke of the pointer: down, a few moves, up. */
	private static void draw(final HeadlessUi ui, final SignaturePad pad, final float... xy) {
		ui.pointerDown(at(pad, xy[0], xy[1]));
		for (int iii = 2; iii < xy.length; iii += 2) {
			ui.pointerDrag(at(pad, xy[iii], xy[iii + 1]));
		}
		ui.pointerUp(at(pad, xy[xy.length - 2], xy[xy.length - 1]));
	}

	private static SignatureStroke line(final float fromX, final float fromY, final float toX, final float toY) {
		final List<SignaturePoint> points = new ArrayList<>();
		for (int iii = 0; iii <= 10; iii++) {
			final float t = iii / 10.0f;
			points.add(new SignaturePoint(fromX + (toX - fromX) * t, fromY + (toY - fromY) * t, iii * 10L));
		}
		return new SignatureStroke(points);
	}

	@Test
	void aNewPadIsEmpty() {
		final SignaturePad pad = SignaturePad.create();
		show(pad);
		assertTrue(pad.isEmpty());
		assertTrue(pad.getStrokes().isEmpty());
		assertNull(pad.toInkImage(1.0f, 0.0f));
	}

	@Test
	void aDragDrawsAStrokeAndTellsItWhenThePenIsUp() {
		final SignaturePad pad = SignaturePad.create();
		final HeadlessUi ui = show(pad);
		final List<SignatureStroke> done = new ArrayList<>();
		pad.onStrokeEnd(done::add);
		ui.pointerDown(at(pad, 40, 60));
		ui.pointerDrag(at(pad, 80, 70));
		assertFalse(pad.isEmpty(), "a stroke being drawn counts");
		assertTrue(done.isEmpty());
		ui.pointerDrag(at(pad, 120, 90));
		ui.pointerUp(at(pad, 160, 80));
		assertEquals(1, done.size());
		assertEquals(1, pad.getStrokes().size());
		assertSame(done.get(0), pad.getStrokes().get(0));
		assertEquals(4, done.get(0).points().size());
		final SignaturePoint first = done.get(0).points().get(0);
		final SignaturePoint last = done.get(0).points().get(3);
		assertEquals(120.0f, last.x() - first.x(), 0.01f);
		assertEquals(20.0f, first.y() - last.y(), 0.01f, "the y axis goes down: a higher pointer is a smaller y");
		assertTrue(last.time() >= first.time());
	}

	@Test
	void pointsTooCloseAreKept_OnlyWhenTheyAreFarEnough() {
		final SignaturePad pad = SignaturePad.create();
		final HeadlessUi ui = show(pad);
		ui.pointerDown(at(pad, 40, 60));
		for (int iii = 1; iii <= 6; iii++) {
			ui.pointerDrag(at(pad, 40 + iii * 0.5f, 60));
		}
		ui.pointerUp(at(pad, 43, 60));
		final List<SignaturePoint> points = pad.getStrokes().get(0).points();
		for (int iii = 1; iii < points.size(); iii++) {
			final SignaturePoint a = points.get(iii - 1);
			final SignaturePoint b = points.get(iii);
			assertTrue(Math.hypot(b.x() - a.x(), b.y() - a.y()) >= SignaturePad.MIN_SPACING - 1e-3, "spacing at " + iii);
		}
		assertTrue(points.size() <= 3, "6 moves of half a pixel are " + points.size() + " points");
	}

	@Test
	void aClickIsADot() {
		final SignaturePad pad = SignaturePad.create();
		final HeadlessUi ui = show(pad);
		draw(ui, pad, 50, 50, 50, 50);
		assertEquals(1, pad.getStrokes().size());
		assertEquals(1, pad.getStrokes().get(0).points().size());
		assertNotNull(pad.toInkImage(1.0f, 1.0f));
	}

	@Test
	void theApiIsSilentAndTheUserIsNot() {
		final SignaturePad pad = SignaturePad.create();
		final HeadlessUi ui = show(pad);
		final AtomicInteger clears = new AtomicInteger();
		final AtomicInteger undos = new AtomicInteger();
		final AtomicInteger ends = new AtomicInteger();
		pad.onClear(clears::incrementAndGet).onUndo(stroke -> undos.incrementAndGet()).onStrokeEnd(stroke -> ends.incrementAndGet());
		pad.setStrokes(List.of(line(10, 10, 100, 40), line(10, 50, 100, 20)));
		assertEquals(2, pad.getStrokes().size());
		assertTrue(pad.undo());
		assertEquals(1, pad.getStrokes().size());
		pad.clear();
		assertTrue(pad.isEmpty());
		assertFalse(pad.undo(), "nothing to undo");
		assertEquals(0, clears.get() + undos.get() + ends.get(), "the program's calls emit nothing");
		draw(ui, pad, 40, 60, 90, 70, 140, 60);
		draw(ui, pad, 40, 100, 90, 110, 140, 100);
		assertEquals(2, ends.get());
		ui.press("ctrl+z");
		assertEquals(1, pad.getStrokes().size());
		assertEquals(1, undos.get());
		ui.press("delete");
		assertTrue(pad.isEmpty());
		assertEquals(1, clears.get());
		ui.press("delete");
		assertEquals(1, clears.get(), "nothing to clear: no event");
		ui.press("ctrl+z");
		assertEquals(1, undos.get(), "nothing to undo: no event");
	}

	@Test
	void theUndoGivesTheStrokeItRemoved() {
		final SignaturePad pad = SignaturePad.create();
		final HeadlessUi ui = show(pad);
		final List<SignatureStroke> removed = new ArrayList<>();
		pad.onUndo(removed::add);
		draw(ui, pad, 40, 60, 90, 70, 140, 60);
		final SignatureStroke stroke = pad.getStrokes().get(0);
		ui.press("ctrl+z");
		assertEquals(1, removed.size());
		assertSame(stroke, removed.get(0));
	}

	@Test
	void theStrokesAreARestorableValue() {
		final SignaturePad pad = SignaturePad.create();
		final HeadlessUi ui = show(pad);
		draw(ui, pad, 40, 60, 90, 70, 140, 60);
		final List<SignatureStroke> saved = List.copyOf(pad.getStrokes());
		final SignaturePad other = SignaturePad.create();
		show(other);
		other.setStrokes(saved);
		assertEquals(saved, other.getStrokes());
		assertThrows(UnsupportedOperationException.class, () -> other.getStrokes().clear());
		other.setStrokes(null);
		assertTrue(other.isEmpty());
	}

	@Test
	void setStrokesDropsAStrokeBeingDrawn() {
		final SignaturePad pad = SignaturePad.create();
		final HeadlessUi ui = show(pad);
		ui.pointerDown(at(pad, 40, 60));
		ui.pointerDrag(at(pad, 90, 70));
		pad.clear();
		assertTrue(pad.isEmpty());
		ui.pointerDrag(at(pad, 120, 70));
		ui.pointerUp(at(pad, 120, 70));
		assertTrue(pad.isEmpty(), "the rest of the old drag draws nothing");
	}

	@Test
	void theImageIsTransparentAndHoldsTheInkAtTheScale() {
		final SignaturePad pad = SignaturePad.create();
		show(pad);
		pad.setPenColor(new Color(1.0f, 0.0f, 0.0f, 1.0f));
		pad.setPenWidth(6.0f);
		pad.setStrokes(List.of(line(20, 30, 120, 30)));
		final BufferedImage one = pad.toImage(1.0f);
		final BufferedImage two = pad.toImage(2.0f);
		assertTrue(one.getWidth() > 100 && one.getHeight() > 50);
		assertEquals(one.getWidth() * 2, two.getWidth(), 2);
		assertEquals(one.getHeight() * 2, two.getHeight(), 2);
		assertEquals(0, one.getRGB(1, 1) >>> 24, "outside the ink: transparent");
		final int ink = one.getRGB(70, 30);
		assertEquals(255, ink >>> 24, "on the ink: opaque");
		assertEquals(255, (ink >> 16) & 0xFF, "in the color of the pen");
		assertEquals(0, ink & 0xFF);
		assertEquals(255, two.getRGB(140, 60) >>> 24);
		assertEquals(0, two.getRGB(140, 120) >>> 24);
	}

	@Test
	void theInkImageIsTightOnTheSignature() {
		final SignaturePad pad = SignaturePad.create();
		show(pad);
		pad.setPenWidth(4.0f);
		pad.setStrokes(List.of(line(20, 30, 120, 70)));
		final BufferedImage tight = pad.toInkImage(1.0f, 0.0f);
		assertEquals(104, tight.getWidth(), 6);
		assertEquals(44, tight.getHeight(), 6);
		final BufferedImage padded = pad.toInkImage(1.0f, 10.0f);
		assertEquals(tight.getWidth() + 20, padded.getWidth(), 2);
		assertEquals(tight.getHeight() + 20, padded.getHeight(), 2);
		final BufferedImage big = pad.toInkImage(3.0f, 0.0f);
		assertEquals(tight.getWidth() * 3, big.getWidth(), 6);
	}

	@Test
	void smoothingAndVariableWidthChangeTheInkNotTheStrokes() {
		final SignaturePad pad = SignaturePad.create();
		show(pad);
		pad.setStrokes(List.of(line(20, 30, 120, 30), line(20, 50, 120, 90)));
		final List<SignatureStroke> before = List.copyOf(pad.getStrokes());
		assertTrue(pad.isSmoothing());
		final BufferedImage smooth = pad.toImage(1.0f);
		pad.setSmoothing(false);
		assertFalse(pad.isSmoothing());
		assertNotNull(pad.toImage(1.0f));
		pad.setVariableWidth(true);
		assertTrue(pad.isVariableWidth());
		assertNotNull(pad.toImage(1.0f));
		assertEquals(before, pad.getStrokes());
		assertNotNull(smooth);
	}

	@Test
	void thePenComesFromTheThemeUntilItIsSet() {
		final SignaturePad pad = SignaturePad.create();
		show(pad);
		final float themeWidth = pad.getPenWidth();
		assertTrue(themeWidth > 0.0f);
		pad.setPenWidth(7.0f);
		assertEquals(7.0f, pad.getPenWidth(), 1e-6f);
		pad.setPenWidth(0.0f);
		assertEquals(themeWidth, pad.getPenWidth(), 1e-6f);
		final Color themeColor = pad.getPenColor();
		pad.setPenColor(new Color(0.0f, 0.0f, 1.0f, 1.0f));
		assertEquals(1.0f, pad.getPenColor().b(), 1e-6f);
		pad.setPenColor(null);
		assertEquals(themeColor, pad.getPenColor());
	}

	@Test
	void theHintIsTranslated() {
		final SignaturePad pad = SignaturePad.create();
		final HeadlessUi ui = show(pad);
		assertEquals("Sign here", pad.getHint());
		ETranslate.setLanguage("FR");
		ui.frame();
		assertEquals("Signez ici", pad.getHint());
		pad.setHint("Your signature");
		assertEquals("Your signature", pad.getHint());
		pad.setHint(null);
		assertEquals("Signez ici", pad.getHint());
	}

	@Test
	void aDisabledPadShowsItsStrokesAndTakesNoInput() {
		final SignaturePad pad = SignaturePad.create();
		final HeadlessUi ui = show(pad);
		pad.setStrokes(List.of(line(20, 30, 120, 30)));
		pad.setDisabled(true);
		final AtomicInteger events = new AtomicInteger();
		pad.onStrokeEnd(stroke -> events.incrementAndGet()).onUndo(stroke -> events.incrementAndGet());
		draw(ui, pad, 40, 60, 90, 70, 140, 60);
		ui.press("ctrl+z");
		assertEquals(1, pad.getStrokes().size());
		assertEquals(0, events.get());
		assertNotNull(pad.toImage(1.0f));
		pad.clear();
		assertTrue(pad.isEmpty());
		ui.frame();
	}

	@Test
	void thePointsStayInsideThePad() {
		final SignaturePad pad = SignaturePad.create();
		final HeadlessUi ui = show(pad);
		draw(ui, pad, 40, 60, pad.getSize().x() + 300, pad.getSize().y() + 300);
		final SignaturePoint last = pad.getStrokes().get(0).points().get(pad.getStrokes().get(0).points().size() - 1);
		assertTrue(last.x() >= 0.0f && last.x() <= pad.getSize().x(), "x " + last.x());
		assertTrue(last.y() >= 0.0f && last.y() <= pad.getSize().y(), "y " + last.y());
	}

	@Test
	void theInkIsUnderThePointerWhenTheInterfaceIsSmallerThanOne() {
		Ewol.setUiScale(0.75f);
		try {
			final SignaturePad pad = SignaturePad.create();
			final HeadlessUi ui = show(pad);
			// 75 pixels of the screen are 100 logical pixels at the scale 0.75
			draw(ui, pad, 20, 60, 57, 60, 95, 60);
			final List<SignaturePoint> points = pad.getStrokes().get(0).points();
			final SignaturePoint first = points.get(0);
			final SignaturePoint last = points.get(points.size() - 1);
			assertEquals(100.0f, last.x() - first.x(), 0.05f, "the points are in logical pixels, not in pixels of the screen");
			assertTrue(pad.toImage(1.0f).getWidth() > pad.getSize().x(),
					"an image of the area in logical pixels is wider than the pad in pixels: " + pad.toImage(1.0f).getWidth());
		} finally {
			Ewol.setUiScale(1.0f);
		}
	}

	@Test
	void undoIsNotClaimedWhenThereIsNothingToUndo() {
		final SignaturePad pad = SignaturePad.create();
		final AtomicInteger windowUndos = new AtomicInteger();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Pad").size(640, 420).content(Column.of(pad, Button.create("Other")))
				.shortcut("ctrl+z", windowUndos::incrementAndGet));
		draw(ui, pad, 40, 60, 90, 70, 140, 60);
		ui.press("ctrl+z");
		assertTrue(pad.isEmpty(), "a stroke to undo: the pad takes the key");
		assertEquals(0, windowUndos.get());
		ui.press("ctrl+z");
		assertEquals(1, windowUndos.get(), "nothing to undo: the key goes on to the shortcut of the window");
	}

	@Test
	void aStrokeInProgressEndsWhenThePadIsDisabled() {
		final SignaturePad pad = SignaturePad.create();
		final HeadlessUi ui = show(pad);
		ui.pointerDown(at(pad, 40, 60));
		ui.pointerDrag(at(pad, 90, 70));
		assertFalse(pad.isEmpty());
		pad.setDisabled(true);
		assertTrue(pad.isEmpty(), "the stroke in progress is dropped");
		pad.setDisabled(false);
		ui.pointerDrag(at(pad, 140, 60));
		ui.pointerUp(at(pad, 140, 60));
		assertTrue(pad.isEmpty(), "the pen is no longer down: the end of the old gesture draws nothing");
	}

	@Test
	void aStrokeInProgressEndsWhenAnAncestorIsDisabled() {
		final SignaturePad pad = SignaturePad.create();
		final Column column = Column.of(pad, Button.create("Other"));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Pad").size(640, 420).content(column));
		ui.pointerDown(at(pad, 40, 60));
		ui.pointerDrag(at(pad, 90, 70));
		column.setDisabled(true);
		ui.pointerDrag(at(pad, 140, 60));
		ui.pointerUp(at(pad, 140, 60));
		assertTrue(pad.isEmpty(), "the stroke ended with the input");
		column.setDisabled(false);
		draw(ui, pad, 40, 60, 90, 70);
		assertEquals(1, pad.getStrokes().size(), "the grab was released: the pad draws again");
	}

	@Test
	void theBaselineCanBeHidden() {
		final SignaturePad pad = SignaturePad.create().baseline(false).hint("");
		final HeadlessUi ui = show(pad);
		assertFalse(pad.isBaseline());
		ui.frame();
		pad.setBaseline(true);
		assertTrue(pad.isBaseline());
		ui.frame();
	}
}
