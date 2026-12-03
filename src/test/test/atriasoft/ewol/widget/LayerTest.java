package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Layer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** A layer expands on the axes its children expand on, each on its own axis. */
class LayerTest {

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static Vector2b expandOfALayerHolding(final boolean x, final boolean y) {
		final Label child = Label.create("child");
		child.expand(x, y);
		final Layer layer = Layer.create().add(child);
		layer.calculateMinMaxSize();
		return layer.canExpand();
	}

	@Test
	void aChildExpandingOnOneAxisMakesTheLayerExpandOnThatAxis() {
		assertEquals(new Vector2b(false, true), expandOfALayerHolding(false, true));
		assertEquals(new Vector2b(true, false), expandOfALayerHolding(true, false));
		assertEquals(new Vector2b(true, true), expandOfALayerHolding(true, true));
		assertEquals(new Vector2b(false, false), expandOfALayerHolding(false, false));
	}
}
