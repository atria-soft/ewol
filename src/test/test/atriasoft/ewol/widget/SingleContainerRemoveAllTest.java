package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.LinearLayout;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** Emptying a sizer redraws it, as removing its children one by one does. */
class SingleContainerRemoveAllTest {

	/** A sizer that tells whether it asked to be drawn again. */
	private static final class RedrawProbe extends LinearLayout {
		RedrawProbe() {
			super(DisplayMode.VERTICAL);
		}

		boolean redrawAsked() {
			return needRedraw();
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void removingAllTheChildrenRedrawsTheSizer() {
		final RedrawProbe sizer = new RedrawProbe();
		sizer.add(Label.create("one"), Label.create("two"));
		// the drawing of the sizer with its children
		sizer.redrawAsked();
		assertFalse(sizer.redrawAsked());
		sizer.subWidgetRemoveAll();
		assertEquals(List.of(), sizer.getSubWidgets());
		assertTrue(sizer.redrawAsked(), "the emptied sizer is still drawn with its children");
	}
}
