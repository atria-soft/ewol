package test.atriasoft.ewol.author;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.backend3d.FacadeMode;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.render.RenderApi;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.SoftwareRaster;
import test.atriasoft.ewol.UserInput;

/**
 * The surface of a widget author, from a package of its own: the widgets (here and in AuthorWidgets) use only what a
 * subclass sees (the protected hooks and the static helpers of Widget), never org.atriasoft.ewol.internal, which only
 * the driving code of the tests below uses (WidgetInternals: lay the window out, regenerate and draw it, give it an
 * event, without a loop). If one of the widgets stops compiling, the author surface lost a piece.
 * <p>
 * Nothing is drawn by OpenGL here (no graphic API under the tests): the painters of the widgets are read back by
 * SoftwareRaster and composed into a picture at the places the draw calls gave them. The same widgets are drawn for
 * real, by OpenGL in a virtual X server, by AuthorRender (tools/author-render.sh).
 */
class AuthorWidgetTest {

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

	private static RenderApi previousApi;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
		// No window runs under the tests, so the OpenGL facade would call OpenGL itself (and abort the JVM, no context is
		// current): it is told, as a window of the null backend does, to call nothing. This and WidgetInternals are the only
		// things of the driving code that an author does not use.
		previousApi = FacadeMode.set(RenderApi.NONE);
	}

	@AfterAll
	static void tearDownClass() {
		FacadeMode.set(previousApi);
	}

	@AfterEach
	void stopListening() {
		AuthorWidgets.trace = null;
	}

	@Test
	void anAuthorContainerLaysItsChildrenOutWithTheHelpers() {
		final Clicker clicker = new Clicker();
		final Label label = new Label("text");
		final AuthorWidgets.Halves halves = new AuthorWidgets.Halves();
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

	// ---- the widgets of AuthorWidgets: an author widget that draws, its container, a replaced system drawing ----

	/** The row laid out in a window of 600 x 200, regenerated and drawn once, the calls noted. */
	private static final class Drawn {
		final AuthorWidgets.Halves row = AuthorWidgets.row();
		final AuthorWidgets.Swatch swatch = (AuthorWidgets.Swatch) this.row.getChildren().get(0);
		final AuthorWidgets.Frame frame = (AuthorWidgets.Frame) this.row.getChildren().get(1);
		final AuthorWidgets.Swatch inside = (AuthorWidgets.Swatch) this.frame.getContent();
		final AuthorWidgets.Scene scene = (AuthorWidgets.Scene) this.row.getChildren().get(2);
		final Window window = EwolTestContext.window();
		final List<String> regenerated = new ArrayList<>();
		final List<String> drawn = new ArrayList<>();

		Drawn() {
			this.window.setContent(this.row);
			WidgetInternals.setSize(this.window, new Vector2f(600, 200));
			WidgetInternals.onLayout(this.window);
			AuthorWidgets.trace = this.regenerated;
			WidgetInternals.systemRegenerateDisplay(this.window);
			AuthorWidgets.trace = this.drawn;
			final Vector2i all = new Vector2i(600, 200);
			WidgetInternals.systemDraw(this.window, new DrawProperty(all, Vector2i.ZERO, all));
			AuthorWidgets.trace = null;
		}
	}

	@Test
	void theHooksOfTheAuthorWidgetsRunInTheOrderOfTheTree() {
		final Drawn run = new Drawn();
		// every widget built what it draws, the container before its child
		assertEquals(4, run.regenerated.size(), run.regenerated.toString());
		assertTrue(run.regenerated.contains("Scene.onRegenerateDisplay"));
		assertTrue(run.regenerated.indexOf("Frame.onRegenerateDisplay") < run.regenerated.lastIndexOf("Swatch.onRegenerateDisplay"));
		// the container draws itself, then its child (drawChild), each inside the call of the one before
		final int frame = run.drawn.indexOf("Frame.systemDraw");
		assertEquals(List.of("Frame.systemDraw", "Frame.onDraw", "Swatch.onDraw"), run.drawn.subList(frame, frame + 3), run.drawn.toString());
		// the replaced drawing: the system draw, then its own drawing, and the onDraw of the widget never
		final int scene = run.drawn.indexOf("Scene.systemDraw");
		assertEquals(List.of("Scene.systemDraw", "Scene.systemDrawWidget"), run.drawn.subList(scene, scene + 2), run.drawn.toString());
		assertFalse(run.scene.onDrawCalled, "the replaced drawing does not run onDraw");
		assertEquals(1, run.drawn.stream().filter("Scene.systemDraw"::equals).count());
		// the author widget drew once, the child of the container once
		assertEquals(2, run.drawn.stream().filter("Swatch.onDraw"::equals).count());
	}

	@Test
	void theAuthorWidgetsAreDrawnWithTheLimitsTheirParentsGive() {
		final Drawn run = new Drawn();
		final Vector2f rowOrigin = run.row.getOrigin();
		final Vector2f rowSize = run.row.getSize();
		final int part = (int) (rowSize.x() / 3);
		final int top = (int) rowSize.y();
		// the row gives each widget the limits of the row; the container gives its child its own
		assertEquals(new Vector2i((int) rowOrigin.x(), (int) rowOrigin.y()), run.swatch.lastDraw.origin());
		assertEquals(new Vector2i((int) rowSize.x(), top), run.swatch.lastDraw.size());
		assertEquals(new Vector2i((int) rowOrigin.x() + part, (int) rowOrigin.y()), run.frame.childDraw.origin());
		assertEquals(new Vector2i(part, top), run.frame.childDraw.size());
		assertSame(run.frame.childDraw, run.inside.lastDraw);
		assertEquals(new Vector2i((int) rowSize.x(), top), run.scene.lastDraw.size());
		// the child sits in the margin of the container, the scene sets its viewport inside its area
		final float margin = run.inside.getOrigin().x() - run.frame.getOrigin().x();
		assertTrue(margin >= AuthorWidgets.Frame.MARGIN, "the margin of the container");
		assertEquals(run.frame.getSize().x() - 2 * margin, run.inside.getSize().x(), 0.5f);
		assertEquals(run.scene.getOrigin().x() + AuthorWidgets.Scene.INSET, run.scene.viewOrigin.x(), 0.5f);
		assertEquals(run.scene.getSize().x() - 2 * AuthorWidgets.Scene.INSET, run.scene.viewSize.x(), 0.5f);
	}

	@Test
	void thePainterOfEachAuthorWidgetGivesTheColorsOfThePicture() {
		final Drawn run = new Drawn();
		final Color background = run.window.getStyle().color("background", run.window.getStyleState(), Color.GRAY);
		final BufferedImage image = new BufferedImage(600, 200, BufferedImage.TYPE_INT_ARGB);
		for (int yyy = 0; yyy < image.getHeight(); yyy++) {
			for (int xxx = 0; xxx < image.getWidth(); xxx++) {
				image.setRGB(xxx, yyy, argb(background));
			}
		}
		// as the frame draws them: the painters of the widgets at the origins of the draw calls
		compose(image, run.swatch.painter, run.swatch.getOrigin(), run.swatch.getSize());
		compose(image, run.frame.painter, run.frame.getOrigin(), run.frame.getSize());
		compose(image, run.inside.painter, run.inside.getOrigin(), run.inside.getSize());
		compose(image, run.scene.painter, run.scene.viewOrigin, run.scene.viewSize);
		final List<String> wrong = AuthorWidgets.check(image, 1.0, AuthorWidgets.probes(run.swatch, run.frame, run.inside, run.scene, background));
		assertTrue(wrong.isEmpty(), wrong.toString());
		// the check does see a wrong pixel: the author widget is not blue, and the picture has no place outside it
		final List<AuthorWidgets.Probe> lies = List.of(new AuthorWidgets.Probe("a wrong color", run.swatch.getOrigin().x() + 5, run.swatch.getOrigin().y() + 5, Color.BLUE),
				new AuthorWidgets.Probe("outside", 5000, 5, Color.BLUE));
		assertEquals(2, AuthorWidgets.check(image, 1.0, lies).size());
	}

	@Test
	void theContainerSeesTheInputOfItsChildAreaBeforeTheChild() {
		final Drawn run = new Drawn();
		UserInput.click(run.inside);
		assertEquals(1, run.frame.inputs, "the container saw the click on its child");
		assertEquals(1, run.inside.clicks, "and the child still got it");
		// on the margin of the container: the container alone
		final Vector2f margin = run.frame.getOrigin().add(2, 2);
		UserInput.mouse(run.frame, KeyStatus.pressSingle, 1, margin);
		assertEquals(2, run.frame.inputs);
		assertEquals(1, run.inside.clicks);
		// outside the container: it does not see it
		UserInput.click(run.swatch);
		assertEquals(2, run.frame.inputs);
		assertEquals(1, run.swatch.clicks);
	}

	private static int argb(final Color color) {
		return 0xFF000000 | Math.round(color.r() * 255) << 16 | Math.round(color.g() * 255) << 8 | Math.round(color.b() * 255);
	}

	/** Paint what a painter drew into the picture at the origin of its widget (window coordinates, y up). */
	private static void compose(final BufferedImage image, final CompositingGC painter, final Vector2f origin,
			final Vector2f size) {
		final SoftwareRaster raster = new SoftwareRaster(painter);
		for (int yyy = 0; yyy < size.y(); yyy++) {
			for (int xxx = 0; xxx < size.x(); xxx++) {
				final Color color = raster.colorAt(xxx + 0.5f, yyy + 0.5f);
				if (color != null) {
					image.setRGB((int) origin.x() + xxx, image.getHeight() - 1 - ((int) origin.y() + yyy), argb(color));
				}
			}
		}
	}
}
