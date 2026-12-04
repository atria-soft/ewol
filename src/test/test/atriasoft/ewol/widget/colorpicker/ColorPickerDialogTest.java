package test.atriasoft.ewol.widget.colorpicker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TestEvents;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.ColorPickerDialog;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorField;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorPreview;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorStrip;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorHex;
import org.atriasoft.ewol.widget.meta.colorpicker.HsvColor;
import org.atriasoft.ewol.widget.meta.colorpicker.RecentColors;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.UserInput;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * The color picker dialog: what it tells the listeners, how Cancel gives the original color back, the hex
 * field, the recent colors.
 */
class ColorPickerDialogTest {
	private static final Color ORIGINAL = HsvColor.rgb8(0x2E, 0x7D, 0x32, 255);
	private static final Color RED = HsvColor.rgb8(255, 0, 0, 255);
	private static final Color BLUE = HsvColor.rgb8(0, 0, 255, 255);

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	@AfterEach
	void clearRecents() {
		RecentColors.clear();
	}

	private static EntrySystem key(final char typed) {
		return new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), typed);
	}

	private static EntrySystem escape() {
		return key((char) 0x1B);
	}

	private static EntrySystem enter() {
		return key('\r');
	}

	/** A popup shown over a window, and what it said. */
	private static final class Probe {
		final ColorPickerDialog popup;
		final List<Color> changed = new ArrayList<>();
		final List<Color> validated = new ArrayList<>();
		final int[] cancelled = new int[1];
		final Window window = EwolTestContext.window();

		Probe(final Color color) {
			this.popup = ColorPickerDialog.create(color);
			this.popup.onChange(this.changed::add);
			this.popup.onConfirm(this.validated::add);
			this.popup.onCancel(() -> this.cancelled[0]++);
			this.popup.show(this.window);
		}

		ColorField field(final String name) throws ReflectiveOperationException {
			final Field one = ColorPickerDialog.class.getDeclaredField(name);
			one.setAccessible(true);
			return (ColorField) one.get(this.popup);
		}

		void type(final ColorField field, final String text) {
			for (final char one : text.toCharArray()) {
				TestAccess.onEventEntry(field, new EventEntry(new KeySpecial(), KeyKeyboard.CHARACTER, KeyStatus.down, one));
			}
		}
	}

	@Test
	void theWholeDialogFitsItsFrameOf400() throws ReflectiveOperationException {
		final Probe probe = new Probe(ORIGINAL);
		final Window window = probe.window;
		WidgetInternals.setSize(window, new Vector2f(1280, 900));
		WidgetInternals.onLayout(window);
		final Widget frame = probe.popup.getChildren().get(0);
		assertEquals(400, frame.getSize().x(), 0.5f, "the frame keeps its 400 px");
		final float right = frame.getOrigin().x() + frame.getSize().x();
		// the four channels, the hex code and the buttons of the footer end inside the frame
		final List<Widget> inside = new ArrayList<>(probe.popup.getFooterWidgets());
		inside.add(probe.field("hexField"));
		final Field channelsField = ColorPickerDialog.class.getDeclaredField("channels");
		channelsField.setAccessible(true);
		for (final Object channel : (List<?>) channelsField.get(probe.popup)) {
			final Field one = channel.getClass().getDeclaredField("field");
			one.setAccessible(true);
			inside.add((Widget) one.get(channel));
		}
		for (final Widget widget : inside) {
			assertTrue(widget.getOrigin().x() + widget.getSize().x() <= right + 0.5f,
					widget.getClass().getSimpleName() + " ends at " + (widget.getOrigin().x() + widget.getSize().x())
							+ ", the frame at " + right);
			assertTrue(widget.getOrigin().x() >= frame.getOrigin().x() - 0.5f, widget.getClass().getSimpleName());
		}
	}

	@Test
	void theHexFieldIsWiderThanItsWidestCodeSoThatItNeverScrolls() throws ReflectiveOperationException {
		final Method measure = TextField.class.getDeclaredMethod("measureText", String.class);
		measure.setAccessible(true);
		final ColorField hex = new ColorField().maxLength(9);
		WidgetInternals.measure(hex);
		// the width of the text: the natural size without the margin, the padding and the border around it
		final float text = hex.getMeasuredMinSize().x() - hex.getBorderAggregation().toVector2f().x();
		float widest = 0.0f;
		for (final char glyph : "#0123456789ABCDEFabcdef".toCharArray()) {
			widest = Math.max(widest, (Float) measure.invoke(hex, String.valueOf(glyph)));
		}
		assertTrue(text >= 9 * widest + 2.0f - 0.01f, "9 glyphs of " + widest + " px and a margin, in " + text);
		for (final String code : new String[] { "#DDDDDDDD", "#00000000", "#FFFFFFFF", "#BBBBBBBB", "#dddddddd" }) {
			final float width = (Float) measure.invoke(hex, code);
			assertTrue(width < text, code + " is " + width + " px, the text of the field " + text);
		}
		// a placeholder wider than the code is the width
		final ColorField help = new ColorField().maxLength(3).placeholder("a very long placeholder");
		WidgetInternals.measure(help);
		final float helpText = help.getMeasuredMinSize().x() - help.getBorderAggregation().toVector2f().x();
		assertTrue(helpText > (Float) measure.invoke(help, "a very long placeholder"));
		// in the dialog, the field leaves its widest code in view
		final Probe probe = new Probe(ORIGINAL);
		WidgetInternals.setSize(probe.window, new Vector2f(1280, 900));
		WidgetInternals.onLayout(probe.window);
		final ColorField inDialog = probe.field("hexField");
		final float room = inDialog.getSize().x() - inDialog.getBorderAggregation().toVector2f().x();
		assertTrue((Float) measure.invoke(inDialog, "#DDDDDDDD") < room);
	}

	@Test
	void theOldColorOfThePreviewTellsThatAClickRestoresIt() throws ReflectiveOperationException {
		final Probe probe = new Probe(ORIGINAL);
		final Field one = ColorPickerDialog.class.getDeclaredField("preview");
		one.setAccessible(true);
		assertEquals(ColorPickerDialog.TIP_OLD, ((Widget) one.get(probe.popup)).getTooltip());
	}

	@Test
	void aNewPopupHasAUsefulTitleAndNoColorMovedYet() {
		final Probe probe = new Probe(ORIGINAL);
		assertEquals("Choose a color", probe.popup.getTitle());
		assertEquals(ORIGINAL, probe.popup.getCurrentColor());
		assertEquals(ORIGINAL, probe.popup.getOriginalColor());
		assertTrue(probe.changed.isEmpty());
		// the title can be changed
		assertEquals("Body color", probe.popup.title("Body color").getTitle());
	}

	@Test
	void everyChangeIsTold() {
		final Probe probe = new Probe(ORIGINAL);
		probe.popup.pick(RED);
		probe.popup.pick(BLUE);
		assertEquals(List.of(RED, BLUE), probe.changed);
		assertEquals(BLUE, probe.popup.getCurrentColor());
		// the same color again is not a change
		probe.popup.pick(BLUE);
		assertEquals(2, probe.changed.size());
	}

	@Test
	void cancelGivesTheOriginalColorBack() {
		final Probe probe = new Probe(ORIGINAL);
		probe.popup.pick(RED);
		probe.popup.pick(BLUE);
		probe.popup.cancel();
		assertEquals(List.of(RED, BLUE, ORIGINAL), probe.changed);
		assertEquals(1, probe.cancelled[0]);
		assertTrue(probe.validated.isEmpty());
		assertEquals(ORIGINAL, probe.popup.getCurrentColor());
		// and once only
		probe.popup.cancel();
		assertEquals(3, probe.changed.size());
		assertEquals(1, probe.cancelled[0]);
	}

	@Test
	void escapeCancelsAndRestores() {
		final Probe probe = new Probe(ORIGINAL);
		probe.popup.pick(RED);
		assertTrue(WidgetInternals.systemEventEntry(probe.popup, escape()));
		assertEquals(List.of(RED, ORIGINAL), probe.changed);
		assertEquals(1, probe.cancelled[0]);
	}

	@Test
	void cancelWithoutChangeSaysNothingMoved() {
		final Probe probe = new Probe(ORIGINAL);
		probe.popup.cancel();
		assertTrue(probe.changed.isEmpty());
		assertEquals(1, probe.cancelled[0]);
	}

	@Test
	void cancelAfterComingBackToTheOriginalColorIsQuiet() {
		final Probe probe = new Probe(HsvColor.rgb8(10, 20, 30, 255));
		probe.popup.pick(RED);
		probe.popup.pick(HsvColor.rgb8(10, 20, 30, 255));
		assertEquals(2, probe.changed.size());
		probe.popup.cancel();
		// the listeners already have it
		assertEquals(2, probe.changed.size());
		assertEquals(1, probe.cancelled[0]);
	}

	@Test
	void clickingTheOldColorGoesBackToIt() {
		final Probe probe = new Probe(ORIGINAL);
		probe.popup.pick(RED);
		// the preview tells the popup, which goes back to the original color
		final ColorPreview preview = findPreview(probe.popup);
		UserInput.mouse(preview, KeyStatus.pressSingle, 1, preview.getOrigin().add(2, 8));
		assertEquals(ORIGINAL, probe.popup.getCurrentColor());
		assertEquals(ORIGINAL, probe.changed.get(probe.changed.size() - 1));
	}

	private static ColorPreview findPreview(final ColorPickerDialog popup) {
		try {
			final Field one = ColorPickerDialog.class.getDeclaredField("preview");
			one.setAccessible(true);
			return (ColorPreview) one.get(popup);
		} catch (final ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	@Test
	void selectValidatesAndPutsTheColorInTheRecents() {
		final Probe probe = new Probe(ORIGINAL);
		probe.popup.pick(RED);
		probe.popup.select();
		assertEquals(List.of(RED), probe.validated);
		assertEquals(0, probe.cancelled[0]);
		assertEquals(1, RecentColors.get().size());
		assertTrue(HsvColor.same8(RED, RecentColors.get().get(0)));
		// a closed popup says nothing more
		probe.popup.cancel();
		assertEquals(0, probe.cancelled[0]);
		assertEquals(1, probe.validated.size());
	}

	@Test
	void enterSelects() {
		final Probe probe = new Probe(ORIGINAL);
		probe.popup.pick(BLUE);
		assertTrue(WidgetInternals.systemEventEntry(probe.popup, enter()));
		assertEquals(List.of(BLUE), probe.validated);
	}

	@Test
	void enterInTheHexFieldSelectsOnce() throws ReflectiveOperationException {
		final Probe probe = new Probe(ORIGINAL);
		final ColorField hex = probe.field("hexField");
		hex.requestFocus();
		hex.setText("#0000FF");
		assertTrue(WidgetInternals.systemEventEntry(hex, enter()));
		assertEquals(List.of(BLUE), probe.validated);
		assertEquals(BLUE, probe.popup.getCurrentColor());
	}

	@Test
	void enterInTheHexFieldWithAnInvalidCodeOnlyPutsTheColorBack() throws ReflectiveOperationException {
		final Probe probe = new Probe(ORIGINAL);
		final ColorField hex = probe.field("hexField");
		hex.requestFocus();
		hex.setText("#12");
		assertTrue(WidgetInternals.systemEventEntry(hex, enter()));
		assertTrue(probe.validated.isEmpty());
		assertEquals(ColorHex.format(ORIGINAL), hex.getText());
		// the corrected code is valid: the next Enter selects
		assertTrue(WidgetInternals.systemEventEntry(hex, enter()));
		assertEquals(List.of(ORIGINAL), probe.validated);
	}

	@Test
	void enterInAChannelFieldSelectsOnceAndCorrectsAnInvalidNumber() throws ReflectiveOperationException {
		final Probe probe = new Probe(ORIGINAL);
		final Field channelsField = ColorPickerDialog.class.getDeclaredField("channels");
		channelsField.setAccessible(true);
		final List<?> channels = (List<?>) channelsField.get(probe.popup);
		final Field fieldOfChannel = channels.get(0).getClass().getDeclaredField("field");
		fieldOfChannel.setAccessible(true);
		final ColorField red = (ColorField) fieldOfChannel.get(channels.get(0));
		red.requestFocus();
		// 300 is not a channel: it is put back, nothing is selected
		red.setText("300");
		assertTrue(WidgetInternals.systemEventEntry(red, enter()));
		assertTrue(probe.validated.isEmpty());
		assertEquals("46", red.getText());
		// 255 is: it is applied, then selected once
		red.setText("255");
		assertTrue(WidgetInternals.systemEventEntry(red, enter()));
		assertEquals(1, probe.validated.size());
		assertEquals(255, HsvColor.to8(probe.validated.get(0).r()));
		// a number with a blank around it is the same number: one Enter is enough
		final Probe other = new Probe(ORIGINAL);
		final List<?> otherChannels = (List<?>) channelsField.get(other.popup);
		final ColorField otherRed = (ColorField) fieldOfChannel.get(otherChannels.get(0));
		otherRed.requestFocus();
		otherRed.setText(" 255");
		assertTrue(WidgetInternals.systemEventEntry(otherRed, enter()));
		assertEquals(1, other.validated.size());
	}

	@Test
	void selectingWithoutChangeDoesNotPushTheOriginalInTheRecents() {
		final Probe probe = new Probe(ORIGINAL);
		probe.popup.select();
		assertEquals(List.of(ORIGINAL), probe.validated);
		assertTrue(RecentColors.get().isEmpty());
	}

	@Test
	void aCancelledColorIsNotRemembered() {
		final Probe probe = new Probe(ORIGINAL);
		probe.popup.pick(RED);
		probe.popup.cancel();
		assertTrue(RecentColors.get().isEmpty());
	}

	@Test
	void theRecentColorsOfAPopupAreTheNextPopupsSwatches() throws ReflectiveOperationException {
		final Probe first = new Probe(ORIGINAL);
		first.popup.pick(RED);
		first.popup.select();
		final Probe second = new Probe(ORIGINAL);
		second.popup.pick(BLUE);
		second.popup.select();
		assertEquals(2, RecentColors.get().size());
		assertTrue(HsvColor.same8(BLUE, RecentColors.get().get(0)));
		assertTrue(HsvColor.same8(RED, RecentColors.get().get(1)));
	}

	@Test
	void theHexFieldIsNotRewrittenWhileTyping() throws ReflectiveOperationException {
		final Probe probe = new Probe(ORIGINAL);
		final ColorField hex = probe.field("hexField");
		assertEquals("#2E7D32", hex.getText());
		hex.setText("");
		probe.type(hex, "#FF0000");
		// a full #RRGGBB is a color: the popup follows, the text stays as typed
		assertEquals(RED, probe.popup.getCurrentColor());
		assertEquals("#FF0000", hex.getText());
		assertFalse(hex.isInvalid());
		// the alpha can be typed after: the field does not add "FF" under the fingers
		probe.type(hex, "80");
		assertEquals("#FF000080", hex.getText());
		assertEquals(128, HsvColor.to8(probe.popup.getCurrentColor().a()));
	}

	@Test
	void theHexFieldAppliesAtSixAndEightDigitsWhileTyping() throws ReflectiveOperationException {
		final Probe probe = new Probe(ORIGINAL);
		final ColorField hex = probe.field("hexField");
		hex.setText("");
		probe.type(hex, "#FF000");
		// five digits: nothing moved, nothing told, nothing shown invalid
		assertEquals(ORIGINAL, probe.popup.getCurrentColor());
		assertTrue(probe.changed.isEmpty());
		assertFalse(hex.isInvalid());
		probe.type(hex, "0");
		assertEquals(1, probe.changed.size());
		probe.type(hex, "8");
		// seven digits: still the six-digit color, not invalid yet
		assertEquals(RED, probe.popup.getCurrentColor());
		assertFalse(hex.isInvalid());
		probe.type(hex, "0");
		assertEquals(2, probe.changed.size());
		assertEquals(128, HsvColor.to8(probe.popup.getCurrentColor().a()));
	}

	@Test
	void theShortHexCodesApplyAtTheCommit() throws ReflectiveOperationException {
		final Probe probe = new Probe(ORIGINAL);
		final ColorField hex = probe.field("hexField");
		hex.setText("");
		probe.type(hex, "#123");
		assertFalse(hex.isInvalid());
		assertEquals(ORIGINAL, probe.popup.getCurrentColor());
		TestEvents.emit(hex, ColorField.COMMIT);
		assertEquals(HsvColor.rgb8(0x11, 0x22, 0x33, 255), probe.popup.getCurrentColor());
		assertEquals("#112233", hex.getText());
		// #RGBA
		hex.setText("");
		probe.type(hex, "#1234");
		assertEquals(HsvColor.rgb8(0x11, 0x22, 0x33, 255), probe.popup.getCurrentColor());
		TestEvents.emit(hex, ColorField.COMMIT);
		assertEquals("#11223344", hex.getText());
		assertEquals(HsvColor.rgb8(0x11, 0x22, 0x33, 0x44), probe.popup.getCurrentColor());
	}

	@Test
	void theHexFieldIsInvalidOnlyWhenTheTextCannotBecomeACode() throws ReflectiveOperationException {
		final Probe probe = new Probe(ORIGINAL);
		final ColorField hex = probe.field("hexField");
		hex.setText("");
		probe.type(hex, "#12");
		// too short, but it can still grow
		assertFalse(hex.isInvalid());
		probe.type(hex, "z");
		assertTrue(hex.isInvalid());
		assertTrue((hex.getStyleState() & StyleState.INVALID) != 0);
		assertEquals(ORIGINAL, probe.popup.getCurrentColor());
		// the commit gives back the color's code
		TestEvents.emit(hex, ColorField.COMMIT);
		assertFalse(hex.isInvalid());
		assertEquals("#2E7D32", hex.getText());
		// a too short text is refused at the commit, and the color did not move
		hex.setText("");
		probe.type(hex, "12");
		TestEvents.emit(hex, ColorField.COMMIT);
		assertEquals(ORIGINAL, probe.popup.getCurrentColor());
		assertEquals("#2E7D32", hex.getText());
		// more than eight digits (the eighth already gave a color)
		hex.setText("");
		hex.maxLength(20);
		probe.type(hex, "#123456789");
		assertTrue(hex.isInvalid());
	}

	@Test
	void aHexWithoutAlphaKeepsTheAlpha() throws ReflectiveOperationException {
		final Probe probe = new Probe(HsvColor.rgb8(1, 2, 3, 100));
		final ColorField hex = probe.field("hexField");
		assertEquals("#01020364", hex.getText());
		hex.setText("");
		probe.type(hex, "ff0000");
		assertEquals(HsvColor.rgb8(255, 0, 0, 100), probe.popup.getCurrentColor());
	}

	@Test
	void theChannelFieldsSetTheColor() throws ReflectiveOperationException {
		final Probe probe = new Probe(HsvColor.rgb8(10, 20, 30, 255));
		// the fields are, in order, R, G, B, A, in the popup's list of channels
		final Field list = ColorPickerDialog.class.getDeclaredField("channels");
		list.setAccessible(true);
		final List<?> channels = (List<?>) list.get(probe.popup);
		final Field fieldOf = channels.get(0).getClass().getDeclaredField("field");
		fieldOf.setAccessible(true);
		final ColorField red = (ColorField) fieldOf.get(channels.get(0));
		final ColorField alpha = (ColorField) fieldOf.get(channels.get(3));
		assertEquals("10", red.getText());
		red.setText("");
		probe.type(red, "200");
		// typed, not committed: the color has not moved (no intermediate 2, 20)
		assertTrue(probe.changed.isEmpty());
		assertEquals(HsvColor.rgb8(10, 20, 30, 255), probe.popup.getCurrentColor());
		TestEvents.emit(red, ColorField.COMMIT);
		assertEquals(HsvColor.rgb8(200, 20, 30, 255), probe.popup.getCurrentColor());
		assertEquals(1, probe.changed.size());
		// above 255: invalid while typing, refused at the commit
		red.setText("");
		probe.type(red, "300");
		assertTrue(red.isInvalid());
		assertEquals(HsvColor.rgb8(200, 20, 30, 255), probe.popup.getCurrentColor());
		TestEvents.emit(red, ColorField.COMMIT);
		assertFalse(red.isInvalid());
		assertEquals("200", red.getText());
		assertEquals(1, probe.changed.size());
		// up and down step now, kept in 0-255
		red.requestFocus();
		UserInput.key(red, KeyKeyboard.UP);
		assertEquals(201, HsvColor.to8(probe.popup.getCurrentColor().r()));
		UserInput.key(red, KeyKeyboard.DOWN);
		assertEquals(200, HsvColor.to8(probe.popup.getCurrentColor().r()));
		TestEvents.emit(red, ColorField.STEP, 10);
		assertEquals(210, HsvColor.to8(probe.popup.getCurrentColor().r()));
		assertEquals("210", red.getText());
		TestEvents.emit(red, ColorField.STEP, 300);
		assertEquals(255, HsvColor.to8(probe.popup.getCurrentColor().r()));
		TestEvents.emit(red, ColorField.STEP, -1000);
		assertEquals(0, HsvColor.to8(probe.popup.getCurrentColor().r()));
		alpha.setText("");
		probe.type(alpha, "64");
		TestEvents.emit(alpha, ColorField.COMMIT);
		assertEquals(64, HsvColor.to8(probe.popup.getCurrentColor().a()));
	}

	@Test
	void aGreyPickedKeepsTheHueOfTheSquareAndTheStrip() throws ReflectiveOperationException {
		final Probe probe = new Probe(HsvColor.rgb8(255, 128, 0, 255));
		final float hue = HsvColor.fromColor(HsvColor.rgb8(255, 128, 0, 255)).hue();
		probe.popup.pick(HsvColor.rgb8(100, 100, 100, 255));
		assertEquals("#646464", ColorHex.format(probe.popup.getCurrentColor()));
		final Field one = ColorPickerDialog.class.getDeclaredField("hueStrip");
		one.setAccessible(true);
		final ColorStrip strip = (ColorStrip) one
				.get(probe.popup);
		assertEquals(hue, strip.getModel().hue(), 0.0f);
	}

	// ----------------------------------------------------------------------------------------------------
	// ColorPicker, the button
	// ----------------------------------------------------------------------------------------------------

	/** A ColorPicker that gives its popup, shown over a window of its own. */
	private static final class OpenPicker extends ColorPicker {
		ColorPickerDialog open() {
			final ColorPickerDialog popup = createPopup();
			popup.show(EwolTestContext.window());
			return popup;
		}
	}

	@Test
	void theButtonHasTheColorItHadAfterACancel() {
		final OpenPicker picker = new OpenPicker();
		picker.setValue(ORIGINAL);
		final List<Color> told = new ArrayList<>();
		picker.onChange(told::add);
		final ColorPickerDialog popup = picker.open();
		popup.pick(RED);
		popup.pick(BLUE);
		assertEquals(BLUE, picker.getValue());
		popup.cancel();
		assertEquals(ORIGINAL, picker.getValue());
		// the listeners saw the live colors and then the original one
		assertEquals(List.of(RED, BLUE, ORIGINAL), told);
	}

	@Test
	void theButtonKeepsTheSelectedColor() {
		final OpenPicker picker = new OpenPicker();
		picker.setValue(ORIGINAL);
		final List<Color> told = new ArrayList<>();
		picker.onChange(told::add);
		final ColorPickerDialog popup = picker.open();
		popup.pick(RED);
		popup.select();
		assertEquals(RED, picker.getValue());
		// told once, by the live change: the selection of the same color does not say it again
		assertEquals(List.of(RED), told);
	}

	@Test
	void theButtonRestoresEvenIfThePopupSaidNothing() {
		// a popup that is cancelled after the button was changed by another way
		final OpenPicker picker = new OpenPicker();
		picker.setValue(ORIGINAL);
		final ColorPickerDialog popup = picker.open();
		picker.setValue(BLUE);
		popup.cancel();
		assertEquals(ORIGINAL, picker.getValue());
	}
}
