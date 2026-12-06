package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Stack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/** A layer: every child in the same slot, the whole stack; nothing propagates up. */
class StackTest {
	private static final float DELTA = 0.01f;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void aChildThatGrowsFillsTheLayerTheOthersSitByTheirAlignment() {
		final Spacer back = Spacer.create().minSize(10, 10).grow();
		final Spacer middle = Spacer.create().minSize(40, 20);
		final Spacer corner = Spacer.create().minSize(10, 10).align(Alignment.TOP_RIGHT);
		final Stack layer = Stack.create().add(back, middle, corner);
		WidgetInternals.measure(layer);
		assertEquals(new Vector2f(40, 20), layer.getMeasuredMinSize(), "the largest child");
		WidgetInternals.setOrigin(layer, Vector2f.ZERO);
		WidgetInternals.setSize(layer, new Vector2f(300, 200));
		WidgetInternals.onLayout(layer);
		assertEquals(new Vector2f(300, 200), back.getSize());
		assertEquals(new Vector2f(40, 20), middle.getSize());
		assertEquals(new Vector2f(130, 90), middle.getOrigin(), "centered by default");
		assertEquals(new Vector2f(290, 190), corner.getOrigin(), "at the top right: the y axis goes up");
		assertEquals(0.0f, layer.getGrow(), "a child that grows does not make the layer grow");
	}

	@Test
	void aPercentIsOfTheStackNotOfTheWindow() {
		final Spacer half = Spacer.create().minSize(10, 10).widthPercent(50);
		final Stack layer = Stack.create().add(half);
		WidgetInternals.measure(layer);
		WidgetInternals.setOrigin(layer, Vector2f.ZERO);
		WidgetInternals.setSize(layer, new Vector2f(300, 200));
		WidgetInternals.onLayout(layer);
		assertEquals(150.0f, half.getSize().x(), DELTA, "half of the stack (300), the slot of each child");
	}
}
