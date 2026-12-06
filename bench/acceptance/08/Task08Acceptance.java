package bench.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.Test;

class Task08Acceptance extends AcceptanceBase {
	private static void assertInsets(final float value, final Insets insets, final String what) {
		assertEquals(value, insets.top(), 0.01f, what + " (top)");
		assertEquals(value, insets.right(), 0.01f, what + " (right)");
		assertEquals(value, insets.bottom(), 0.01f, what + " (bottom)");
		assertEquals(value, insets.left(), 0.01f, what + " (left)");
	}

	private static void assertRadius(final float value, final BorderRadius radius, final String what) {
		assertEquals(value, radius.topLeft(), 0.01f, what + " (top left)");
		assertEquals(value, radius.topRight(), 0.01f, what + " (top right)");
		assertEquals(value, radius.bottomRight(), 0.01f, what + " (bottom right)");
		assertEquals(value, radius.bottomLeft(), 0.01f, what + " (bottom left)");
	}

	private static void assertButton(final Button button, final String what) {
		assertColor("#6B3E1E", button.getBackground(), what + " background");
		assertColor("#C9A227", button.getBorderColor(), what + " border color");
		assertInsets(2, button.getBorderWidth(), what + " border width");
		assertRadius(3, button.getCornerRadius(), what + " corner radius");
		assertColor("#F3E5C0", button.getStyle().color("text-color", StyleState.NORMAL, Color.BLACK), what + " text color");
		assertColor("#8B5A2B", button.getStyle().color("background", StyleState.HOVER, Color.BLACK), what + " hover background");
	}

	private static void assertField(final TextField field, final String what) {
		assertColor("#F3E5C0", field.getBackground(), what + " background");
		assertColor("#5A3A1E", field.getBorderColor(), what + " border color");
		assertInsets(2, field.getBorderWidth(), what + " border width");
		assertRadius(0, field.getCornerRadius(), what + " corner radius");
	}

	private static void assertLabels(final Label title, final Label plain, final String what) {
		assertColor("#C9A227", title.getTextColor(), what + " title color");
		assertEquals(36f, title.getStyle().number("font-size", StyleState.NORMAL, 0f), 0.01f, what + " title font size");
		assertColor("#E8D8B0", plain.getTextColor(), what + " label color");
		assertEquals(18f, plain.getStyle().number("font-size", StyleState.NORMAL, 0f), 0.01f, what + " label font size");
	}

	@Test
	void theLookIsInstalledByWindow() {
		final Button before = Button.create("Before");
		final Color stock = before.getBackground();
		assertNotEquals("#6B3E1E", String.format("#%02X%02X%02X", Math.round(stock.r() * 255), Math.round(stock.g() * 255),
				Math.round(stock.b() * 255)), "before window() a button has the stock look");
		final Window window = build("bench.Task08");
		assertColor("#1E140D", window.getStyle().color("background", StyleState.NORMAL, Color.WHITE), "window background");
		assertButton(Button.create("After"), "a new button");
		assertField(TextField.create(), "a new text field");
		assertLabels(Label.title("T"), Label.create("L"), "a new");
	}

	@Test
	void theWidgetsOfTheScreenHaveTheLook() {
		final HeadlessUi ui = show("bench.Task08");
		assertButton(byId(ui, Button.class, "enter"), "Enter");
		assertButton(byId(ui, Button.class, "retreat"), "Retreat");
		assertField(byId(ui, TextField.class, "name"), "the field");
		assertLabels(byId(ui, Label.class, "banner"), byId(ui, Label.class, "motto"), "the screen's");
		assertEquals("Castle Gate", byId(ui, Label.class, "banner").getText());
		assertEquals("Speak, friend, and enter", byId(ui, Label.class, "motto").getText());
		assertEquals("Your name", byId(ui, TextField.class, "name").getPlaceholder());
		ui.checkLayout();
	}

	@Test
	void enterWelcomesTheName() {
		final HeadlessUi ui = show("bench.Task08");
		ui.click(byId(ui, TextField.class, "name")).type("Arthur");
		ui.click(byId(ui, Button.class, "enter"));
		assertEquals("Welcome, Arthur", byId(ui, Label.class, "motto").getText());
		ui.checkLayout();
	}
}
