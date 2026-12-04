package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.UserInput;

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
	void theFiveEventsComeFromTheMouse() {
		final List<String> seen = new ArrayList<>();
		this.button.onHoverEnter(() -> seen.add("enter")).onPress(() -> seen.add("press"))
				.onRelease(() -> seen.add("release")).onClick(() -> seen.add("click"))
				.onHoverLeave(() -> seen.add("leave"));
		UserInput.hover(this.button);
		UserInput.press(this.button);
		UserInput.release(this.button);
		UserInput.click(this.button);
		UserInput.mouse(this.button, KeyStatus.leave, 0, UserInput.center(this.button));
		assertEquals(List.of("enter", "press", "release", "click", "leave"), seen);
	}

	@Test
	void testCreateWithAction() {
		final int[] clicks = { 0 };
		final Button save = Button.create("Save", () -> clicks[0]++);
		assertEquals("Save", ((Label) save.getSubWidget()).getText());
		UserInput.click(save);
		assertEquals(1, clicks[0], "the action runs on a click");
		assertNull(save.getStyleName(), "the plain button has no variant");
	}

	@Test
	void testIconButtonTakesTheCompactStyle() {
		final int[] clicks = { 0 };
		final Button close = Button.icon("close", () -> clicks[0]++);
		assertTrue(close.getSubWidget() instanceof Icon);
		assertEquals("Button.icon", close.getStyle().getName());
		UserInput.click(close);
		assertEquals(1, clicks[0]);
	}

	@Test
	void testPrimaryAndDangerVariants() {
		final Button ok = Button.primary("OK", () -> {});
		assertEquals(ButtonVariant.PRIMARY.styleName(), ok.getStyleName());
		final Button del = Button.danger("Delete", () -> {});
		assertEquals(ButtonVariant.DANGER.styleName(), del.getStyleName());
		assertTrue(del.getSubWidget() instanceof Label);
	}

	@Test
	void testANullActionIsIgnored() {
		final Button[] buttons = { Button.create("A", null), Button.icon("home", null), Button.primary("B", null),
				Button.danger("C", null), Button.createLabelButton("D") };
		for (final Button one : buttons) {
			assertDoesNotThrow(() -> UserInput.click(one), "a click on a button without action does nothing");
		}
		assertThrows(IllegalArgumentException.class, () -> Button.createLabelButton("E").onClick(null),
				"a listener given to onClick is never null");
	}
}
