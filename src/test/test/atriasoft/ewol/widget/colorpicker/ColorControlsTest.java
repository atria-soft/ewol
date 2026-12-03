package test.atriasoft.ewol.widget.colorpicker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.esignal.Connection;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorControl;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorPlane;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorPreview;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorStrip;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorSwatches;
import org.atriasoft.ewol.widget.meta.colorpicker.HsvColor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The square, the strips, the preview and the swatches of the color picker: the mouse, the arrows, what they tell.
 */
class ColorControlsTest {
	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static InputSystem mouse(final Widget dest, final KeyStatus status, final int button, final Vector2f pos) {
		return new InputSystem(KeyType.mouse, status, button, pos, dest, 0, new KeySpecial());
	}

	private static void layOut(final Widget widget, final float width, final float height) {
		widget.calculateMinMaxSize();
		widget.setSize(new Vector2f(width, height));
		widget.onChangeSize();
	}

	private static boolean press(final ColorControl control, final KeyKeyboard key, final boolean shift) {
		final KeySpecial special = new KeySpecial();
		special.setShiftLeft(shift);
		return control.onEventEntry(new EventEntry(special, key, KeyStatus.down, null));
	}

	// The square is 300 x 200 with a margin of 9 and a frame of 1: the colors lie in [10, 290] x [10, 190].

	@Test
	void theSquareFollowsTheMouseAndTellsTheSaturationAndTheValue() {
		final ColorPlane plane = ColorPlane.create();
		layOut(plane, 300, 200);
		plane.setModel(new HsvColor(120.0f, 0.0f, 0.0f, 0.5f));
		final List<HsvColor> told = new ArrayList<>();
		final Connection connection = plane.signalChanged.connect(told::add);
		plane.systemEventInput(mouse(plane, KeyStatus.down, 1, new Vector2f(150, 100)));
		assertEquals(1, told.size());
		assertEquals(0.5f, told.get(0).saturation(), 0.01f);
		assertEquals(0.5f, told.get(0).value(), 0.01f);
		// the hue and the alpha are the model's
		assertEquals(120.0f, told.get(0).hue(), 0.0f);
		assertEquals(0.5f, told.get(0).alpha(), 0.0f);
		// the drag goes on outside: clamped, saturation at the right, value at the bottom
		plane.systemEventInput(mouse(plane, KeyStatus.move, 1, new Vector2f(500, -50)));
		assertEquals(1.0f, told.get(1).saturation(), 0.0f);
		assertEquals(0.0f, told.get(1).value(), 0.0f);
		plane.systemEventInput(mouse(plane, KeyStatus.up, 1, new Vector2f(500, -50)));
		assertFalse(plane.isDragging());
		// the top left corner: no saturation, full value (white)
		plane.systemEventInput(mouse(plane, KeyStatus.down, 1, new Vector2f(-5, 400)));
		assertEquals(0.0f, plane.getModel().saturation(), 0.0f);
		assertEquals(1.0f, plane.getModel().value(), 0.0f);
		assertEquals(120.0f, plane.getModel().hue(), 0.0f);
		assertTrue(connection.isConnected());
	}

	@Test
	void theSquareMovesWithTheArrows() {
		final ColorPlane plane = ColorPlane.create();
		layOut(plane, 300, 200);
		plane.setModel(new HsvColor(10.0f, 0.5f, 0.5f, 1.0f));
		final List<HsvColor> told = new ArrayList<>();
		final Connection connection = plane.signalChanged.connect(told::add);
		assertTrue(press(plane, KeyKeyboard.RIGHT, false));
		assertEquals(0.51f, plane.getModel().saturation(), 1e-4f);
		assertTrue(press(plane, KeyKeyboard.UP, true));
		assertEquals(0.6f, plane.getModel().value(), 1e-4f);
		press(plane, KeyKeyboard.LEFT, true);
		press(plane, KeyKeyboard.DOWN, false);
		assertEquals(0.41f, plane.getModel().saturation(), 1e-4f);
		assertEquals(0.59f, plane.getModel().value(), 1e-4f);
		assertEquals(4, told.size());
		// at the edge nothing changes, nothing is told
		plane.setModel(new HsvColor(10.0f, 1.0f, 1.0f, 1.0f));
		told.clear();
		press(plane, KeyKeyboard.RIGHT, false);
		assertTrue(told.isEmpty());
		// other keys are not for it
		assertFalse(press(plane, KeyKeyboard.END, false));
		assertTrue(connection.isConnected());
	}

	@Test
	void theHueStripSetsTheHueAndKeepsTheRest() {
		final ColorStrip strip = ColorStrip.hue();
		layOut(strip, 300, 20);
		strip.setModel(new HsvColor(0.0f, 0.3f, 0.4f, 0.5f));
		final List<HsvColor> told = new ArrayList<>();
		final Connection connection = strip.signalChanged.connect(told::add);
		// the bar goes from 9 to 291
		strip.systemEventInput(mouse(strip, KeyStatus.down, 1, new Vector2f(150, 10)));
		assertEquals(180.0f, told.get(0).hue(), 2.0f);
		assertEquals(0.3f, told.get(0).saturation(), 0.0f);
		assertEquals(0.4f, told.get(0).value(), 0.0f);
		assertEquals(0.5f, told.get(0).alpha(), 0.0f);
		strip.systemEventInput(mouse(strip, KeyStatus.up, 1, new Vector2f(1000, 10)));
		assertEquals(360.0f, strip.getModel().hue(), 0.0f);
		// the arrows: a degree, ten with shift, round the circle
		strip.setModel(new HsvColor(0.0f, 1.0f, 1.0f, 1.0f));
		press(strip, KeyKeyboard.LEFT, false);
		assertEquals(359.0f, strip.getModel().hue(), 1e-3f);
		press(strip, KeyKeyboard.RIGHT, true);
		assertEquals(9.0f, strip.getModel().hue(), 1e-3f);
		assertTrue(connection.isConnected());
	}

	@Test
	void theAlphaStripSetsTheAlphaOnly() {
		final ColorStrip strip = ColorStrip.alpha();
		layOut(strip, 300, 20);
		strip.setModel(new HsvColor(200.0f, 0.3f, 0.4f, 1.0f));
		final List<HsvColor> told = new ArrayList<>();
		final Connection connection = strip.signalChanged.connect(told::add);
		strip.systemEventInput(mouse(strip, KeyStatus.down, 1, new Vector2f(-20, 10)));
		assertEquals(0.0f, told.get(0).alpha(), 0.0f);
		assertEquals(200.0f, told.get(0).hue(), 0.0f);
		press(strip, KeyKeyboard.RIGHT, false);
		assertEquals(1 / 255.0f, strip.getModel().alpha(), 1e-5f);
		press(strip, KeyKeyboard.RIGHT, true);
		assertEquals(11 / 255.0f, strip.getModel().alpha(), 1e-5f);
		// nothing under 0, nothing over 1
		strip.setModel(new HsvColor(0.0f, 0.0f, 0.0f, 0.0f));
		press(strip, KeyKeyboard.LEFT, false);
		assertEquals(0.0f, strip.getModel().alpha(), 0.0f);
		assertTrue(connection.isConnected());
	}

	@Test
	void theSquareAndTheStripsCanTakeTheFocus() {
		assertTrue(ColorPlane.create().getPropertyCanFocus());
		assertTrue(ColorStrip.hue().getPropertyCanFocus());
	}

	@Test
	void theOldHalfOfThePreviewIsClickable() {
		final ColorPreview preview = ColorPreview.create();
		layOut(preview, 100, 36);
		preview.setOldColor(Color.RED);
		preview.setNewColor(Color.BLUE);
		final int[] clicked = new int[1];
		final Connection connection = preview.signalOldClicked.connect(() -> clicked[0]++);
		preview.systemEventInput(mouse(preview, KeyStatus.pressSingle, 1, new Vector2f(80, 10)));
		assertEquals(0, clicked[0]);
		preview.systemEventInput(mouse(preview, KeyStatus.pressSingle, 1, new Vector2f(20, 10)));
		assertEquals(1, clicked[0]);
		// with no old color it is one color, not clickable
		preview.setOldColor(null);
		preview.systemEventInput(mouse(preview, KeyStatus.pressSingle, 1, new Vector2f(20, 10)));
		assertEquals(1, clicked[0]);
		assertTrue(connection.isConnected());
	}

	@Test
	void aSwatchTellsItsColor() {
		final ColorSwatches swatches = ColorSwatches.colors(10);
		layOut(swatches, 316, 24);
		swatches.setColors(List.of(Color.RED, Color.BLUE));
		final List<Color> picked = new ArrayList<>();
		final Connection connection = swatches.signalPick.connect(picked::add);
		// 10 cells and 9 gaps of 6 in 316: 26 each, the second from 32 to 58
		swatches.systemEventInput(mouse(swatches, KeyStatus.pressSingle, 1, new Vector2f(45, 12)));
		assertEquals(List.of(Color.BLUE), picked);
		// a gap, and a free cell, tell nothing
		swatches.systemEventInput(mouse(swatches, KeyStatus.pressSingle, 1, new Vector2f(29, 12)));
		swatches.systemEventInput(mouse(swatches, KeyStatus.pressSingle, 1, new Vector2f(150, 12)));
		assertEquals(1, picked.size());
		assertTrue(connection.isConnected());
	}

	@Test
	void theThemePaletteIsFilledByTheTheme() {
		final ColorSwatches swatches = ColorSwatches.themePalette(10);
		layOut(swatches, 316, 24);
		final List<Color> picked = new ArrayList<>();
		final Connection connection = swatches.signalPick.connect(picked::add);
		swatches.systemEventInput(mouse(swatches, KeyStatus.pressSingle, 1, new Vector2f(13, 12)));
		swatches.systemEventInput(mouse(swatches, KeyStatus.pressSingle, 1, new Vector2f(303, 12)));
		assertEquals(2, picked.size());
		assertEquals(org.atriasoft.ewol.theme.ThemeManager.color("text", null), picked.get(0));
		assertEquals(org.atriasoft.ewol.theme.ThemeManager.color("surface", null), picked.get(1));
		assertTrue(connection.isConnected());
	}
}
