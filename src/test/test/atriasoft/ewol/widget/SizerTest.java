package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Sizer;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Widget;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** How a sizer lays its children out: each once, in its own share, never in the whole sizer first. */
class SizerTest {

	private static final float DELTA = 0.01f;
	/** A panel of a lab: the window high, a footer under a scrolling column of controls. */
	private static final Vector2f PANEL = new Vector2f(330, 760);
	private static final float FOOTER = 138;
	private static final float CONTENT = 2204;

	/** A spacer that tells every size it was laid out in. */
	private static final class SizeProbe extends Spacer {
		private final List<Vector2f> sizes = new ArrayList<>();

		@Override
		public void onChangeSize() {
			super.onChangeSize();
			this.sizes.add(getSize());
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static void minSize(final Widget widget, final float x, final float y) {
		widget.setPropertyMinSize(new Dimension2f(new Vector2f(x, y), Distance.PIXEL));
	}

	/** Lays {@code sizer} out as a window does: its least sizes measured, then placed in {@code size}. */
	private static void layout(final Sizer sizer, final Vector2f size) {
		sizer.calculateMinMaxSize();
		sizer.setOrigin(Vector2f.ZERO);
		sizer.setSize(size);
		sizer.onChangeSize();
	}

	@Test
	void eachChildIsLaidOutOnceInItsOwnShare() {
		final Sizer column = new Sizer(Sizer.DisplayMode.VERTICAL);
		final SizeProbe top = new SizeProbe();
		top.setPropertyExpand(Vector2b.TRUE);
		top.setPropertyFill(Vector2b.TRUE);
		final SizeProbe bottom = new SizeProbe();
		minSize(bottom, 50, FOOTER);
		column.subWidgetAdd(top);
		column.subWidgetAdd(bottom);
		layout(column, PANEL);
		assertEquals(List.of(new Vector2f(PANEL.x(), PANEL.y() - FOOTER)), top.sizes,
				"the piece that expands gets the rest, and only that");
		assertEquals(List.of(new Vector2f(50, FOOTER)), bottom.sizes, "the other one its least size, and only that");
	}

	@Test
	void aScrollViewKeepsItsOffsetWhenTheSizerIsLaidOutAgain() {
		final Sizer panel = new Sizer(Sizer.DisplayMode.VERTICAL);
		final ScrollView scroll = new ScrollView();
		scroll.setPropertyShowHorizontal(false);
		scroll.setPropertyExpand(Vector2b.TRUE);
		scroll.setPropertyFill(Vector2b.TRUE);
		final Spacer content = new Spacer();
		minSize(content, 300, CONTENT);
		scroll.setSubWidget(content);
		final Spacer footer = new Spacer();
		minSize(footer, 300, FOOTER);
		panel.subWidgetAdd(scroll);
		panel.subWidgetAdd(footer);
		layout(panel, PANEL);
		scroll.scrollToBottom();
		final float bottom = CONTENT - (PANEL.y() - FOOTER);
		assertEquals(bottom, scroll.getScrollOffset().y(), DELTA, "scrolled to the bottom");
		// A click changed a text: the window is laid out again, nothing moved.
		layout(panel, PANEL);
		assertEquals(bottom, scroll.getScrollOffset().y(), DELTA, "the offset kept, the content where it was");
	}
}
