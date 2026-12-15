/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.qr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.Contrast;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.SoftwareRaster;

/** The QR code widget: whole pixel modules, centred, its quiet zone, the theme's colors, a text too long, the sizes. */
class QrCodeTest {
	private static final String URL = "https://github.com/atria-soft/ewol";
	/** The medieval pack of the Showcase, from the root of ewol (where the tests run). */
	private static final Path MEDIEVAL = Path.of("samples/src/resources/test-ewol/data/theme/medieval");

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		ThemeManager.reset();
		HeadlessUi.reset();
		Ewol.setUiScale(1.0f);
		ETranslate.setLanguage(null);
	}

	private static HeadlessUi show(final QrCode code, final float width, final float height) {
		return HeadlessUi.show(() -> Window.create("QR").size(width, height).content(Column.of(code.grow().stretch())));
	}

	private static Style style() {
		return ThemeManager.style("QrCode");
	}

	/** The side of the light square in modules. */
	private static int side(final QrCode code) {
		return code.getMatrix().getSize() + 2 * code.getQuietZone();
	}

	/** Each module drawn in its color at its place (row 0 at the top), the quiet zone light all around. */
	private static void assertDrawn(final QrCode code) {
		final SoftwareRaster raster = SoftwareRaster.of(code, QrCode.class, "shapes");
		final QrMatrix matrix = code.getMatrix();
		final Color dark = style().color("dark-color", StyleState.NORMAL);
		final Color light = style().color("light-color", StyleState.NORMAL);
		final int module = code.getDrawnModule();
		final Vector2f origin = code.getDrawnOrigin();
		final int quiet = code.getQuietZone();
		final int side = side(code);
		for (int row = 0; row < matrix.getSize(); row++) {
			for (int column = 0; column < matrix.getSize(); column++) {
				final float x = origin.x() + (quiet + column + 0.5f) * module;
				final float y = origin.y() + (side - quiet - row - 0.5f) * module;
				assertEquals(matrix.isDark(column, row) ? dark : light, raster.colorAt(x, y), "module " + column + ", " + row);
			}
		}
		for (int step = 0; step < side; step++) {
			final float along = (step + 0.5f) * module;
			final float near = (quiet * 0.5f) * module;
			final float far = (side - quiet * 0.5f) * module;
			assertEquals(light, raster.colorAt(origin.x() + along, origin.y() + near), "quiet zone, bottom");
			assertEquals(light, raster.colorAt(origin.x() + along, origin.y() + far), "quiet zone, top");
			assertEquals(light, raster.colorAt(origin.x() + near, origin.y() + along), "quiet zone, left");
			assertEquals(light, raster.colorAt(origin.x() + far, origin.y() + along), "quiet zone, right");
		}
		// nothing outside the light square
		assertNull(raster.colorAt(origin.x() - 0.5f, origin.y() + side * module * 0.5f));
		assertNull(raster.colorAt(origin.x() + side * module + 0.5f, origin.y() + side * module * 0.5f));
	}

	@Test
	void theModulesAreWholePixelsAndTheCodeIsCentred() {
		final QrCode code = QrCode.create(URL);
		final HeadlessUi ui = show(code, 401, 303);
		final Vector2f size = code.getSize();
		final int side = side(code);
		final int module = code.getDrawnModule();
		assertEquals((int) Math.floor(Math.min(size.x(), size.y()) / side), module);
		assertTrue(module > 3, "the code grows with the room: " + module);
		final Vector2f origin = code.getDrawnOrigin();
		final float extent = (float) side * module;
		// on whole pixels of the screen
		assertEquals(Math.round(code.getOrigin().x() + origin.x()), code.getOrigin().x() + origin.x(), 1e-3f);
		assertEquals(Math.round(code.getOrigin().y() + origin.y()), code.getOrigin().y() + origin.y(), 1e-3f);
		// centred, within the pixel that the rounding moved
		assertEquals((size.x() - extent) * 0.5f, origin.x(), 1.0f);
		assertEquals((size.y() - extent) * 0.5f, origin.y(), 1.0f);
		assertDrawn(code);
		ui.checkLayout();
	}

	@Test
	void theQuietZoneOfTheWidgetReplacesTheTheme() {
		final QrCode code = QrCode.create("HELLO");
		final HeadlessUi ui = show(code, 300, 300);
		assertEquals(4, code.getQuietZone(), "the theme's quiet zone");
		code.quietZone(1);
		ui.frame();
		assertEquals(1, code.getQuietZone());
		assertEquals(21 + 2, side(code));
		assertDrawn(code);
		code.quietZone(-1);
		ui.frame();
		assertEquals(4, code.getQuietZone());
		assertDrawn(code);
	}

	@Test
	void theColorsComeFromTheThemeAndFollowIt() {
		final QrCode code = QrCode.create(URL);
		final HeadlessUi ui = show(code, 300, 300);
		assertEquals(new Color(0.0f, 0.0f, 0.0f, 1.0f), style().color("dark-color", StyleState.NORMAL));
		assertEquals(new Color(1.0f, 1.0f, 1.0f, 1.0f), style().color("light-color", StyleState.NORMAL));
		assertDrawn(code);
		ThemeManager.set("dark");
		ui.frame();
		final Color dark = style().color("dark-color", StyleState.NORMAL);
		assertNotEquals(new Color(0.0f, 0.0f, 0.0f, 1.0f), dark, "the dark theme's own colors");
		assertTrue(Contrast.luminance(dark) < Contrast.luminance(style().color("light-color", StyleState.NORMAL)),
				"dark on light in the dark theme too");
		assertDrawn(code);
	}

	private static void assertContrast(final String theme) {
		final Color dark = style().color("dark-color", StyleState.NORMAL);
		final Color light = style().color("light-color", StyleState.NORMAL);
		assertTrue(Contrast.luminance(dark) < Contrast.luminance(light), theme + ": dark on light");
		final float ratio = Contrast.ratio(dark, light);
		assertTrue(ratio >= 7.0f, theme + ": " + ratio + ":1");
	}

	@Test
	void eachThemeKeepsAContrastOfSevenToOne() {
		assertContrast("light");
		ThemeManager.set("dark");
		assertContrast("dark");
		ThemeManager.load(MEDIEVAL);
		assertContrast("medieval");
		assertEquals(ThemeManager.color("ink", null), style().color("dark-color", StyleState.NORMAL), "the medieval ink");
	}

	@Test
	void aTextTooLongShowsTheMessageAndNoCode() {
		final QrCode code = QrCode.create("x".repeat(3000));
		final HeadlessUi ui = show(code, 400, 300);
		assertNull(code.getMatrix());
		assertEquals(0, code.getDrawnModule());
		assertEquals(0, SoftwareRaster.of(code, QrCode.class, "shapes").size(), "no code drawn");
		assertEquals("Too long for a QR code", ETranslate.tr("ewol.qrcode.tooLong"));
		assertEquals(ThemeManager.color("textDisabled", null), style().color("message-color", StyleState.NORMAL));
		assertTrue(code.getMeasuredMinSize().x() > 50, "the message has room: " + code.getMeasuredMinSize());
		ETranslate.setLanguage("FR");
		assertEquals("Trop long pour un code QR", ETranslate.tr("ewol.qrcode.tooLong"));
		// a shorter text: the code comes back
		code.setText("short");
		ui.frame();
		assertNotNull(code.getMatrix());
		assertTrue(code.getDrawnModule() > 0);
		assertDrawn(code);
	}

	@Test
	void aWidgetSmallerThanItsCodeDrawsNoCodeAndSaysSo() {
		final QrCode code = QrCode.create(URL);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("QR").size(400, 300).content(Column.of(code.maxSize(20, 20))));
		assertTrue(Math.min(code.getSize().x(), code.getSize().y()) < side(code), "the widget is smaller than the code: " + code.getSize());
		assertTrue(code.isTooSmall());
		assertEquals(0, code.getDrawnModule());
		assertEquals(0, SoftwareRaster.of(code, QrCode.class, "shapes").size(), "no module drawn");
		assertNotNull(code.getMatrix(), "the text fits a code: only the room is missing");
		assertEquals(QrEncoder.encode(URL, QrErrorCorrection.MEDIUM), code.getMatrix());
		assertEquals("Too small for this QR code", ETranslate.tr("ewol.qrcode.tooSmall"));
		ETranslate.setLanguage("FR");
		assertEquals("Trop petit pour ce code QR", ETranslate.tr("ewol.qrcode.tooSmall"));
		// given room, the code comes back
		code.maxSize(1000, 1000).grow().stretch();
		ui.frame();
		assertFalse(code.isTooSmall());
		assertTrue(code.getDrawnModule() >= 1);
		assertDrawn(code);
	}

	@Test
	void theCodeIsMadeOfWholePixelsAtAFractionalOriginAndAUiScale() {
		Ewol.setUiScale(1.5f);
		final QrCode code = QrCode.create(URL);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("QR").size(400, 300).content(Column.of(code.grow().stretch())));
		ui.checkLayout();
		assertEquals((float) side(code) * Math.round(1.5f * 3), code.getMeasuredMinSize().x(), 0.0f, "the least size follows the UI scale");
		// the layout puts widgets on whole pixels: place this one by hand, at a fractional origin and size
		WidgetInternals.setOrigin(code, new Vector2f(10.5f, 20.25f));
		WidgetInternals.setSize(code, new Vector2f(251.3f, 233.7f));
		WidgetInternals.onLayout(code);
		code.requestRedraw();
		WidgetInternals.systemRegenerateDisplay(code);
		final Vector2f origin = code.getOrigin();
		assertNotEquals(Math.round(origin.x()), origin.x(), 1e-3f, "the widget is at a fractional origin: " + origin);
		final int module = code.getDrawnModule();
		final int side = side(code);
		assertEquals((int) Math.floor(Math.min(code.getSize().x(), code.getSize().y()) / side), module);
		assertTrue(module >= 1);
		final Vector2f drawn = code.getDrawnOrigin();
		assertEquals(Math.round(origin.x() + drawn.x()), origin.x() + drawn.x(), 1e-3f);
		assertEquals(Math.round(origin.y() + drawn.y()), origin.y() + drawn.y(), 1e-3f);
		final float extent = (float) side * module;
		assertEquals((code.getSize().x() - extent) * 0.5f, drawn.x(), 1.0f);
		assertEquals((code.getSize().y() - extent) * 0.5f, drawn.y(), 1.0f);
		assertDrawn(code);
	}

	@Test
	void withoutAQuietZoneTheLightSquareHasNoRoundedCorners() {
		ThemeManager.load(MEDIEVAL);
		final QrCode code = QrCode.create("HELLO");
		final HeadlessUi ui = show(code, 300, 300);
		assertEquals(4, code.getQuietZone());
		assertTrue(code.getDrawnRadius() > 0.0f, "the medieval theme rounds the light square");
		code.quietZone(0);
		ui.frame();
		assertEquals(0.0f, code.getDrawnRadius(), 0.0f);
		assertTrue(code.getDrawnModule() >= 1);
		code.quietZone(-1);
		ui.frame();
		assertTrue(code.getDrawnRadius() > 0.0f);
	}

	@Test
	void theTextIsEncodedOnlyWhenItOrTheLevelChanges() {
		assertEquals(1, new QrCode().getEncodeCount(), "one encoding from the construction");
		final QrCode code = QrCode.create(URL);
		assertEquals(1, code.getEncodeCount(), "create(text) encodes once");
		final HeadlessUi ui = show(code, 300, 300);
		final int count = code.getEncodeCount();
		final QrMatrix matrix = code.getMatrix();
		ui.resize(500, 420);
		ui.frame();
		ui.frame();
		code.requestLayout();
		ui.frame();
		ThemeManager.set("dark");
		ui.frame();
		code.setText(URL);
		assertEquals(count, code.getEncodeCount(), "no encoding at a layout, a frame, a theme or the same text");
		assertSame(matrix, code.getMatrix());
		code.setText(URL + "/doc");
		assertEquals(count + 1, code.getEncodeCount());
		code.setErrorCorrection(QrErrorCorrection.HIGH);
		assertEquals(count + 2, code.getEncodeCount());
		assertEquals(QrErrorCorrection.HIGH, code.getMatrix().getErrorCorrection());
		code.setErrorCorrection(QrErrorCorrection.HIGH);
		assertEquals(count + 2, code.getEncodeCount());
		assertEquals(QrEncoder.encode(URL + "/doc", QrErrorCorrection.HIGH), code.getMatrix());
	}

	@Test
	void theLeastSizeIsTheCodeAtTheModuleSizeOfTheTheme() {
		final QrCode code = QrCode.create(URL);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("QR").size(600, 600)
				.content(Column.of(Button.create("Above"), code, Button.create("Below"))));
		final int module = Math.round(style().number("module-size", StyleState.NORMAL, 0.0f));
		assertEquals(3, module);
		final float least = (float) side(code) * module;
		assertEquals(least, code.getMeasuredMinSize().x(), 0.0f);
		assertEquals(least, code.getMeasuredMinSize().y(), 0.0f);
		assertEquals(least, code.getSize().y(), 0.0f, "no growth asked: the least size");
		assertEquals(module, code.getDrawnModule());
		assertDrawn(code);
		ui.checkLayout();
	}

	@Test
	void itTakesNoFocus() {
		final QrCode code = QrCode.create(URL);
		final Button first = Button.create("First");
		final Button second = Button.create("Second");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("QR").size(400, 400)
				.content(Column.of(first, code, second)));
		assertFalse(code.isFocusable());
		assertFalse(code.isTabStop());
		ui.click(first);
		ui.press("Tab");
		assertSame(second, ui.getFocusedWidget(), "Tab goes over the code");
		ui.click(code);
		assertNotSame(code, ui.getFocusedWidget());
	}

	@Test
	void theDefaultsAndANullText() {
		final QrCode code = new QrCode();
		assertEquals("", code.getText());
		assertEquals(QrErrorCorrection.MEDIUM, code.getErrorCorrection());
		assertNotNull(code.getMatrix(), "the empty text is a code");
		code.text(null);
		assertEquals("", code.getText());
		code.errorCorrection(QrErrorCorrection.QUARTILE).text("A");
		assertEquals("A", code.getText());
		assertEquals(QrErrorCorrection.QUARTILE, code.getErrorCorrection());
	}
}
