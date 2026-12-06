package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.UserInput;

/** A box shaped by its style takes the pointer inside its contour only: a click in a cut corner is not on it. */
class ShapedBoxTest {
	private static final String DIAMOND = "test-shaped-diamond";
	private static final String HOVER_DIAMOND = "test-shaped-hover-diamond";

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
		ThemeManager.defineStyle(DIAMOND, StyleDefinition.create().extend("Button").set("shape", "diamond"));
		ThemeManager.defineStyle(HOVER_DIAMOND,
				StyleDefinition.create().extend("Button").set(StyleState.HOVER, "shape", "diamond"));
	}

	@AfterAll
	static void tearDownClass() {
		ThemeManager.removeStyle(DIAMOND);
		ThemeManager.removeStyle(HOVER_DIAMOND);
	}

	@Test
	void aShapeInAStateAloneIsIgnored() {
		// a contour that changed under the pointer would move the hit test: hover would flicker
		final Button button = Button.create("Hover", () -> {});
		button.setStyleName(HOVER_DIAMOND);
		HeadlessUi.show(() -> Window.create("Shapes").size(400, 300).content(button)).frame();
		final Vector2f origin = button.getOrigin();
		final Vector2f size = button.getSize();
		UserInput.hover(button);
		final Vector2f corner = new Vector2f(origin.x() + size.x() * 0.1f, origin.y() + size.y() * 0.1f);
		UserInput.mouse(button, KeyStatus.move, 0, corner);
		assertEquals(1, clicksAt(button, corner.x(), corner.y()), "a corner of the hovered button is still on it");
	}

	private static int clicksAt(final Button button, final float x, final float y) {
		final int[] clicks = { 0 };
		button.onClick(() -> clicks[0]++);
		UserInput.mouse(button, KeyStatus.pressSingle, 1, new Vector2f(x, y));
		return clicks[0];
	}

	@Test
	void aClickInACutCornerMissesTheBox() {
		final Button diamond = Button.create("Diamond", () -> {});
		diamond.setStyleName(DIAMOND);
		final Button plain = Button.create("Plain", () -> {});
		HeadlessUi.show(() -> Window.create("Shapes").size(400, 300).content(diamond)).frame();
		final Vector2f origin = diamond.getOrigin();
		final Vector2f size = diamond.getSize();
		final Vector2f center = UserInput.center(diamond);
		assertEquals(1, clicksAt(diamond, center.x(), center.y()), "the middle of the diamond");
		// near a corner of the box, outside the diamond
		assertEquals(0, clicksAt(diamond, origin.x() + size.x() * 0.1f, origin.y() + size.y() * 0.1f), "a cut corner");
		HeadlessUi.show(() -> Window.create("Shapes").size(400, 300).content(plain)).frame();
		final Vector2f plainOrigin = plain.getOrigin();
		final Vector2f plainSize = plain.getSize();
		assertEquals(1, clicksAt(plain, plainOrigin.x() + plainSize.x() * 0.1f, plainOrigin.y() + plainSize.y() * 0.1f),
				"the same place on a plain button");
	}
}
