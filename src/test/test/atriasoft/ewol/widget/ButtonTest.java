package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.*;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

class ButtonTest {

	private Button button;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		button = new Button();
	}

	@Test
	void testDefaultState() {
		assertFalse(button.isPressed(), "Button should not be pressed by default");
		assertFalse(button.isHovered(), "Button should not be hovered by default");
	}

	@Test
	void testCreateLabelButton() {
		final Button labelButton = Button.createLabelButton("Test Label");
		assertNotNull(labelButton, "Label button should not be null");
		assertNotNull(labelButton.getSubWidget(), "Label button should have a sub widget");
		assertTrue(labelButton.getSubWidget() instanceof Label, "Sub widget should be a Label");
	}

	@Test
	void testSignalsNotNull() {
		assertNotNull(button.signalClick, "signalClick should not be null");
		assertNotNull(button.signalDown, "signalDown should not be null");
		assertNotNull(button.signalUp, "signalUp should not be null");
		assertNotNull(button.signalEnter, "signalEnter should not be null");
		assertNotNull(button.signalLeave, "signalLeave should not be null");
	}

	@Test
	void testCreateWithAction() {
		final int[] clicks = { 0 };
		final Button save = Button.create("Save", () -> clicks[0]++);
		assertEquals("Save", ((Label) save.getSubWidget()).getPropertyValue());
		save.signalClick.emit();
		assertEquals(1, clicks[0], "the action runs on a click");
		assertNull(save.getPropertyStyle(), "the plain button has no variant");
	}

	@Test
	void testIconButtonTakesTheCompactStyle() {
		final int[] clicks = { 0 };
		final Button close = Button.icon("close", () -> clicks[0]++);
		assertTrue(close.getSubWidget() instanceof Icon);
		assertEquals("Button.icon", close.getStyle().getName());
		close.signalClick.emit();
		assertEquals(1, clicks[0]);
	}

	@Test
	void testPrimaryAndDangerVariants() {
		final Button ok = Button.primary("OK", () -> {});
		assertEquals(ButtonVariant.PRIMARY.styleName(), ok.getPropertyStyle());
		final Button del = Button.danger("Delete", () -> {});
		assertEquals(ButtonVariant.DANGER.styleName(), del.getPropertyStyle());
		assertTrue(del.getSubWidget() instanceof Label);
	}

	@Test
	void testANullActionIsIgnored() {
		final Button[] buttons = { Button.create("A", null), Button.icon("home", null), Button.primary("B", null),
				Button.danger("C", null), Button.createLabelButton("D").onClick(null) };
		for (final Button one : buttons) {
			assertDoesNotThrow(() -> one.signalClick.emit(), "a click on a button without action does nothing");
		}
	}
}
