package test.atriasoft.ewol.widget.colorpicker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.ColorPickerDialog;
import org.atriasoft.ewol.widget.meta.colorpicker.HsvColor;
import org.atriasoft.ewol.widget.meta.colorpicker.RecentColors;
import org.atriasoft.ewol.widget.notification.Toast;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The eyedropper of the color picker: where its button shows, what a pick does to the value and to the listeners, how
 * a cancel, a failure, Escape and a second click end it.
 */
class EyedropperTest {
	private static final Color ORIGINAL = HsvColor.rgb8(0x2E, 0x7D, 0x32, 255);
	private static final Color PICKED = HsvColor.rgb8(0x12, 0x34, 0x56, 255);

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@BeforeEach
	@AfterEach
	void clean() {
		RecentColors.clear();
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	/** A picker in a window, its popup not opened yet. */
	private static final class Scene {
		final ColorPicker picker;
		final List<Color> told = new ArrayList<>();
		final HeadlessUi ui;

		Scene(final boolean supported, final boolean eyedropper) {
			this.picker = ColorPicker.create(ORIGINAL).eyedropper(eyedropper);
			this.picker.onChange(this.told::add);
			final ColorPicker one = this.picker;
			this.ui = HeadlessUi.show(() -> Window.create("Eyedropper").size(900, 900).content(Column.of(one)));
			this.ui.supportScreenPick(supported);
		}

		ColorPickerDialog open() {
			this.ui.click(this.picker);
			final ColorPickerDialog popup = this.ui.find(ColorPickerDialog.class);
			assertNotNull(popup, "the popup is open");
			return popup;
		}

		Button button(final ColorPickerDialog popup) throws ReflectiveOperationException {
			final Field one = ColorPickerDialog.class.getDeclaredField("eyedropperButton");
			one.setAccessible(true);
			return (Button) one.get(popup);
		}
	}

	@Test
	void theButtonShowsWhereTheScreenCanBePicked() throws ReflectiveOperationException {
		final Scene scene = new Scene(true, true);
		final ColorPickerDialog popup = scene.open();
		assertTrue(scene.picker.isEyedropper(), "on by default");
		assertTrue(popup.isEyedropperShown());
		assertTrue(scene.button(popup).isVisible());
		assertFalse(scene.button(popup).isChecked());
		assertFalse(scene.ui.isScreenPickPending(), "nothing is asked before the click");
	}

	@Test
	void theButtonIsHiddenWhereNothingCanBePicked() throws ReflectiveOperationException {
		final Scene scene = new Scene(false, true);
		final ColorPickerDialog popup = scene.open();
		assertFalse(popup.isEyedropperShown());
		assertFalse(scene.button(popup).isVisible());
	}

	@Test
	void theOptionTurnsTheButtonOff() throws ReflectiveOperationException {
		final Scene scene = new Scene(true, false);
		assertFalse(scene.picker.isEyedropper());
		final ColorPickerDialog popup = scene.open();
		assertFalse(popup.isEyedropper());
		assertFalse(scene.button(popup).isVisible());
	}

	@Test
	void aPickSetsTheValueAndTellsTheListener() throws ReflectiveOperationException {
		final Scene scene = new Scene(true, true);
		final ColorPickerDialog popup = scene.open();
		scene.ui.click(scene.button(popup));
		assertTrue(scene.ui.isScreenPickPending(), "the click starts the pick");
		assertTrue(popup.isPicking());
		assertTrue(scene.button(popup).isChecked(), "the button shows it waits");
		assertTrue(scene.told.isEmpty(), "nothing moved yet");
		scene.ui.pickScreenColor(PICKED);
		assertFalse(scene.ui.isScreenPickPending());
		assertFalse(popup.isPicking());
		assertFalse(scene.button(popup).isChecked());
		assertEquals(PICKED, scene.picker.getValue());
		assertEquals(List.of(PICKED), scene.told);
		assertEquals(PICKED, popup.getCurrentColor());
		assertTrue(scene.ui.toasts().isEmpty());
		// the dialog is still open: the user validates or cancels
		assertNotNull(scene.ui.find(ColorPickerDialog.class));
	}

	@Test
	void aCancelLeavesTheValueAndSaysNothing() throws ReflectiveOperationException {
		final Scene scene = new Scene(true, true);
		final ColorPickerDialog popup = scene.open();
		scene.ui.click(scene.button(popup));
		scene.ui.cancelScreenPick();
		assertFalse(popup.isPicking());
		assertEquals(ORIGINAL, scene.picker.getValue());
		assertTrue(scene.told.isEmpty());
		assertTrue(scene.ui.toasts().isEmpty(), "a cancel is silent");
		assertTrue(scene.button(popup).isVisible(), "the button stays");
	}

	@Test
	void aFailureLeavesTheValueAndTellsWithAToast() throws ReflectiveOperationException {
		final Scene scene = new Scene(true, true);
		final ColorPickerDialog popup = scene.open();
		scene.ui.click(scene.button(popup));
		scene.ui.failScreenPick("the portal said no");
		assertFalse(popup.isPicking());
		assertEquals(ORIGINAL, scene.picker.getValue());
		assertTrue(scene.told.isEmpty());
		final List<Toast> toasts = scene.ui.toasts();
		assertEquals(1, toasts.size());
		assertEquals("Eyedropper", toasts.get(0).getTitle());
		assertEquals("The color could not be picked.", toasts.get(0).getDescription(),
				"the message of gale is for the log, the user reads the translated text");
		assertTrue(scene.button(popup).isVisible(), "a failure may be a one-time thing: the button stays");
	}

	@Test
	void aFailureWithoutTextUsesTheSameText() throws ReflectiveOperationException {
		final Scene scene = new Scene(true, true);
		final ColorPickerDialog popup = scene.open();
		scene.ui.click(scene.button(popup));
		scene.ui.failScreenPick("");
		assertEquals("The color could not be picked.", scene.ui.toasts().get(0).getDescription());
	}

	@Test
	void escapeGivesThePickUpAndKeepsTheDialog() throws ReflectiveOperationException {
		final Scene scene = new Scene(true, true);
		final ColorPickerDialog popup = scene.open();
		scene.ui.click(scene.button(popup));
		assertTrue(scene.ui.isScreenPickPending());
		scene.ui.press("escape");
		assertFalse(scene.ui.isScreenPickPending(), "the pick is given up");
		assertFalse(popup.isPicking());
		assertFalse(scene.button(popup).isChecked());
		assertNotNull(scene.ui.find(ColorPickerDialog.class), "the first Escape only ends the pick");
		assertEquals(ORIGINAL, scene.picker.getValue());
		// a second Escape closes the dialog as it always did
		scene.ui.press("escape");
		assertTrue(scene.ui.findAll(ColorPickerDialog.class).isEmpty());
	}

	@Test
	void aSecondClickOnTheButtonGivesThePickUp() throws ReflectiveOperationException {
		final Scene scene = new Scene(true, true);
		final ColorPickerDialog popup = scene.open();
		scene.ui.click(scene.button(popup));
		scene.ui.click(scene.button(popup));
		assertFalse(scene.ui.isScreenPickPending());
		assertFalse(popup.isPicking());
		assertEquals(ORIGINAL, scene.picker.getValue());
		assertTrue(scene.told.isEmpty());
	}

	@Test
	void closingTheDialogGivesThePickUp() throws ReflectiveOperationException {
		final Scene scene = new Scene(true, true);
		final ColorPickerDialog popup = scene.open();
		scene.ui.click(scene.button(popup));
		popup.cancel();
		assertFalse(scene.ui.isScreenPickPending(), "no pick outlives its dialog");
		assertEquals(ORIGINAL, scene.picker.getValue());
	}

	@Test
	void theTooltipFollowsTheState() throws ReflectiveOperationException {
		final Scene scene = new Scene(true, true);
		final ColorPickerDialog popup = scene.open();
		final String idle = scene.button(popup).getTooltip();
		scene.ui.click(scene.button(popup));
		final String picking = scene.button(popup).getTooltip();
		assertEquals(ColorPickerDialog.TIP_EYEDROPPER, idle);
		assertEquals(ColorPickerDialog.TIP_PICKING, picking);
	}
}
