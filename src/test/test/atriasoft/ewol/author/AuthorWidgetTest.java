package test.atriasoft.ewol.author;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.MultiContainer;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.UserInput;

/**
 * The surface of a widget author, from a package of its own: the two widgets below use only what a subclass sees
 * (the protected hooks and the static helpers of Widget), never org.atriasoft.ewol.internal, which only the test
 * driver uses to lay the window out without a loop. If one of them stops compiling, the author surface lost a piece.
 */
class AuthorWidgetTest {

	/** A container of an application: its children side by side, each as wide as the widest one asks. */
	static final class Halves extends MultiContainer {
		@Override
		protected void measure() {
			float width = 0;
			float height = 0;
			for (final Widget child : getChildren()) {
				measureChild(child);
				width = Math.max(width, child.getMeasuredMinSize().x());
				height = Math.max(height, child.getMeasuredMinSize().y());
			}
			this.minSize = new Vector2f(width * getChildren().size(), height);
			this.maxSize = Vector2f.MAX_VALUE;
		}

		@Override
		protected void onLayout() {
			final List<Widget> children = getChildren();
			if (children.isEmpty()) {
				return;
			}
			final float part = getSize().x() / children.size();
			for (int iii = 0; iii < children.size(); iii++) {
				placeChild(children.get(iii), getOrigin().add(part * iii, 0), new Vector2f(part, getSize().y()));
			}
		}
	}

	/** A control of an application: it draws a square and counts its clicks. */
	static final class Clicker extends Widget {
		private final CompositingGC draw = new CompositingGC();
		int clicks = 0;

		Clicker() {
			setMaxClickCount(1);
		}

		@Override
		protected void measure() {
			super.measure();
			this.minSize = px(new Vector2f(30, 20));
		}

		@Override
		protected boolean onEventInput(final EventInput event) {
			if (event.inputId() == 1 && event.status() == KeyStatus.pressSingle) {
				this.clicks++;
				requestRedraw();
				return true;
			}
			return false;
		}

		@Override
		protected void onRegenerateDisplay() {
			if (!consumeRedraw()) {
				return;
			}
			this.draw.clear();
			this.draw.setPaintFillColor(this.clicks % 2 == 0 ? Color.BLUE : Color.RED);
			this.draw.addRectangle(Vector2f.ZERO, getSize());
			this.draw.flush();
		}

		@Override
		protected void onDraw() {
			this.draw.draw();
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void anAuthorContainerLaysItsChildrenOutWithTheHelpers() {
		final Clicker clicker = new Clicker();
		final Label label = new Label("text");
		final Halves halves = new Halves();
		halves.add(clicker, label);
		final Window window = EwolTestContext.window();
		window.setContent(halves);
		WidgetInternals.setSize(window, new Vector2f(400, 300));
		WidgetInternals.onLayout(window);

		assertSame(halves, window.getContent());
		assertEquals(2, halves.getChildren().size());
		// each child has half of the container, side by side
		final float half = halves.getSize().x() / 2;
		assertEquals(half, clicker.getSize().x(), 0.5f);
		assertEquals(halves.getOrigin().x(), clicker.getOrigin().x(), 0.5f);
		assertEquals(halves.getOrigin().x() + half, label.getOrigin().x(), 0.5f);
		assertTrue(halves.getMeasuredMinSize().x() >= 60.0f, "two children of 30 at least");
	}

	@Test
	void anAuthorControlGetsItsClicksAndDraws() {
		final Clicker clicker = new Clicker();
		final Window window = EwolTestContext.window();
		window.setContent(clicker);
		WidgetInternals.setSize(window, new Vector2f(200, 100));
		WidgetInternals.onLayout(window);
		UserInput.click(clicker);
		UserInput.click(clicker);
		assertEquals(2, clicker.clicks);
		assertTrue(clicker.isRedrawNeeded());
	}
}
