package test.atriasoft.ewol.author;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.ewol.widget.MultiContainer;
import org.atriasoft.ewol.widget.SingleContainer;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The widgets of an application author, written from a package of its own: they use only what a subclass sees (the
 * protected hooks of Widget and its protected static helpers), never org.atriasoft.ewol.internal. They are shared by
 * the test of the surface (AuthorWidgetTest, without any graphic API) and by the real rendering (AuthorRender, in a
 * virtual X server): the same classes are laid out, drawn and read back at known places.
 */
final class AuthorWidgets {
	/** The colors of the pictures: a pixel read back tells which widget drew it. */
	static final Color SWATCH = Color.RED;
	static final Color FRAME = Color.GREEN;
	static final Color INSIDE = Color.BLUE;
	static final Color SCENE = Color.YELLOW;

	/** Where the widgets note their calls (null: nobody listens); a test sets it, then reads the order of the calls. */
	static volatile List<String> trace = null;

	private AuthorWidgets() {}

	static void note(final String call) {
		final List<String> sink = AuthorWidgets.trace;
		if (sink != null) {
			sink.add(call);
		}
	}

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

	/** A widget of an application that draws: it fills its area with a color, built in onRegenerateDisplay. */
	static final class Swatch extends Widget {
		final CompositingGC painter = new CompositingGC();
		private final Color color;
		/** The limits the widget was drawn with the last time (what its parents let it draw). */
		DrawProperty lastDraw = null;
		int clicks = 0;

		Swatch(final Color color) {
			this.color = color;
			setMaxClickCount(1);
		}

		@Override
		protected void measure() {
			super.measure();
			this.minSize = px(new Vector2f(40, 40));
		}

		@Override
		protected boolean onEventInput(final EventInput event) {
			if (event.inputId() == 1 && event.status() == KeyStatus.pressSingle) {
				this.clicks++;
				return true;
			}
			return false;
		}

		@Override
		protected void onRegenerateDisplay() {
			if (!consumeRedraw()) {
				return;
			}
			AuthorWidgets.note("Swatch.onRegenerateDisplay");
			this.painter.clear();
			this.painter.setPaintFillColor(this.color);
			this.painter.addRectangle(Vector2f.ZERO, getSize());
			this.painter.flush();
		}

		@Override
		protected void systemDraw(final DrawProperty displayProp) {
			this.lastDraw = displayProp;
			super.systemDraw(displayProp);
		}

		@Override
		protected void onDraw() {
			AuthorWidgets.note("Swatch.onDraw");
			this.painter.draw();
		}
	}

	/**
	 * A container of an application: one child inside a margin. It measures and places the child with the helpers,
	 * regenerates and draws it itself, and sees the input of the whole area (its margin, and the child's before the
	 * child: an event goes through the parents first).
	 */
	static final class Frame extends SingleContainer {
		static final float MARGIN = 20;
		final CompositingGC painter = new CompositingGC();
		private final Color color;
		/** The limits the container was drawn with the last time. */
		DrawProperty lastDraw = null;
		/** The limits it gave its child. */
		DrawProperty childDraw = null;
		int inputs = 0;

		Frame(final Color color, final Widget child) {
			this.color = color;
			setMaxClickCount(1);
			setContent(child);
		}

		@Override
		protected void measure() {
			final Widget child = getContent();
			measureChild(child);
			final float margin = px(MARGIN);
			this.minSize = child.getMeasuredMinSize().add(2 * margin, 2 * margin);
			this.maxSize = Vector2f.MAX_VALUE;
		}

		@Override
		protected void onLayout() {
			final float margin = px(MARGIN);
			placeChild(getContent(), getOrigin().add(margin, margin),
					new Vector2f(getSize().x() - 2 * margin, getSize().y() - 2 * margin));
		}

		@Override
		protected boolean onEventInput(final EventInput event) {
			this.inputs++;
			// not used: the child (or the container under it) still gets it
			return false;
		}

		@Override
		protected void onRegenerateDisplay() {
			if (consumeRedraw()) {
				AuthorWidgets.note("Frame.onRegenerateDisplay");
				this.painter.clear();
				this.painter.setPaintFillColor(this.color);
				this.painter.addRectangle(Vector2f.ZERO, getSize());
				this.painter.flush();
			}
			regenerateChild(getContent());
		}

		@Override
		protected void systemDraw(final DrawProperty displayProp) {
			if (!isVisible()) {
				return;
			}
			AuthorWidgets.note("Frame.systemDraw");
			this.lastDraw = displayProp;
			// its own drawing (onDraw, in its own viewport), then the child within the limits of this container
			systemDrawWidget(displayProp);
			this.childDraw = displayProp.withLimit(getOrigin(), getSize());
			drawChild(getContent(), this.childDraw);
		}

		@Override
		protected void onDraw() {
			AuthorWidgets.note("Frame.onDraw");
			this.painter.draw();
		}
	}

	/**
	 * A widget that replaces the system drawing, as the 3D scene of ege does: it sets its own viewport (its area,
	 * inset), its own projection and camera, and draws its scene there; the onDraw of the widget is never called.
	 */
	static final class Scene extends Widget {
		static final float INSET = 12;
		final CompositingGC painter = new CompositingGC();
		/** The limits the widget was drawn with the last time, and the viewport it set. */
		DrawProperty lastDraw = null;
		Vector2f viewOrigin = null;
		Vector2f viewSize = null;
		boolean onDrawCalled = false;

		@Override
		protected void measure() {
			super.measure();
			this.minSize = px(new Vector2f(60, 60));
		}

		private Vector2f viewSizeNow() {
			final float inset = px(INSET);
			return new Vector2f(Math.max(0, getSize().x() - 2 * inset), Math.max(0, getSize().y() - 2 * inset));
		}

		@Override
		protected void onRegenerateDisplay() {
			if (!consumeRedraw()) {
				return;
			}
			AuthorWidgets.note("Scene.onRegenerateDisplay");
			this.painter.clear();
			this.painter.setPaintFillColor(SCENE);
			this.painter.addRectangle(Vector2f.ZERO, viewSizeNow());
			this.painter.flush();
		}

		@Override
		protected void systemDraw(final DrawProperty displayProp) {
			AuthorWidgets.note("Scene.systemDraw");
			systemDrawWidget(displayProp);
		}

		@Override
		protected void systemDrawWidget(final DrawProperty displayProp) {
			AuthorWidgets.note("Scene.systemDrawWidget");
			this.lastDraw = displayProp;
			if (!isVisible()) {
				return;
			}
			final DrawProperty limit = displayProp.withLimit(getOrigin(), getSize());
			final Vector2f view = viewSizeNow();
			if (limit.size().x() <= 0 || limit.size().y() <= 0 || view.x() <= 0 || view.y() <= 0) {
				return;
			}
			// the viewport of the scene: the area of the widget, inset (the margin keeps what is behind it)
			final float inset = px(INSET);
			this.viewOrigin = new Vector2f(limit.origin().x() + inset, limit.origin().y() + inset);
			this.viewSize = view;
			// through the scope of ewol (UiFrame), which the compositings of the render API read: not the matrices of the facade
			UiFrame.push();
			UiFrame.viewport(this.viewOrigin.x(), this.viewOrigin.y(), this.viewSize.x(), this.viewSize.y());
			UiFrame.projection(Matrix4f.createMatrixOrtho(-view.x() / 2, view.x() / 2, -view.y() / 2, view.y() / 2, -500, 500));
			UiFrame.camera(Matrix4f.createMatrixTranslate(cameraTranslation(view.x(), view.y(), Vector2f.ZERO, 0, 0)));
			this.painter.draw();
			UiFrame.pop();
		}

		@Override
		protected void onDraw() {
			this.onDrawCalled = true;
		}
	}

	/** The window's content: a swatch, a frame around another swatch, a scene; side by side. */
	static Halves row() {
		final Halves halves = new Halves();
		halves.add(new Swatch(SWATCH), new Frame(FRAME, new Swatch(INSIDE)), new Scene());
		return halves;
	}

	/** A place of the picture and the color it must have there: the window's coordinates (y up), as the widgets give them. */
	record Probe(String name, float x, float y, Color expected) {}

	/**
	 * The places where the picture of {@link #row()} says who drew what, from the widgets once laid out and drawn.
	 * @param swatch the first widget of the row
	 * @param frame the container
	 * @param inside the child of the container
	 * @param scene the replaced drawing
	 * @param background what the window clears to
	 * @return the places, each with its color
	 */
	static List<Probe> probes(final Swatch swatch, final Frame frame, final Swatch inside, final Scene scene, final Color background) {
		final List<Probe> probes = new ArrayList<>();
		probes.add(new Probe("the author widget", swatch.getOrigin().x() + swatch.getSize().x() / 2,
				swatch.getOrigin().y() + swatch.getSize().y() / 2, SWATCH));
		final float margin = inside.getOrigin().x() - frame.getOrigin().x();
		probes.add(new Probe("the margin of the container", frame.getOrigin().x() + margin / 2, frame.getOrigin().y() + margin / 2, FRAME));
		final float insideMiddle = inside.getOrigin().y() + inside.getSize().y() / 2;
		probes.add(new Probe("just left of the child", inside.getOrigin().x() - 2, insideMiddle, FRAME));
		probes.add(new Probe("just inside the child", inside.getOrigin().x() + 2, insideMiddle, INSIDE));
		probes.add(new Probe("the child in the container", inside.getOrigin().x() + inside.getSize().x() / 2, insideMiddle, INSIDE));
		probes.add(new Probe("the replaced drawing", scene.getOrigin().x() + scene.getSize().x() / 2,
				scene.getOrigin().y() + scene.getSize().y() / 2, SCENE));
		probes.add(new Probe("just inside its viewport", scene.viewOrigin.x() + 2, scene.viewOrigin.y() + 2, SCENE));
		probes.add(new Probe("just outside its viewport", scene.viewOrigin.x() - 2, scene.viewOrigin.y() - 2, background));
		probes.add(new Probe("the corner of its area", scene.getOrigin().x() + 2, scene.getOrigin().y() + 2, background));
		return probes;
	}

	/**
	 * Read a picture at the places of the probes.
	 * @param image the picture, top-down
	 * @param scale pixels of the picture per unit of the window's coordinates
	 * @param probes the places and their colors
	 * @return what is wrong, one line each (empty: every pixel is the color expected, to 4 levels of 8 bits)
	 */
	static List<String> check(final BufferedImage image, final double scale, final List<Probe> probes) {
		final List<String> wrong = new ArrayList<>();
		for (final Probe probe : probes) {
			final int px = (int) Math.floor(probe.x() * scale);
			final int py = image.getHeight() - 1 - (int) Math.floor(probe.y() * scale);
			if (px < 0 || py < 0 || px >= image.getWidth() || py >= image.getHeight()) {
				wrong.add(probe.name() + ": (" + px + ", " + py + ") is outside the picture");
				continue;
			}
			final int argb = image.getRGB(px, py);
			final int[] got = { (argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF };
			final int[] want = { Math.round(probe.expected().r() * 255), Math.round(probe.expected().g() * 255),
					Math.round(probe.expected().b() * 255) };
			for (int iii = 0; iii < 3; iii++) {
				if (Math.abs(got[iii] - want[iii]) > 4) {
					wrong.add(String.format("%s: pixel (%d, %d) is #%02X%02X%02X, expected #%02X%02X%02X", probe.name(), px, py, got[0],
							got[1], got[2], want[0], want[1], want[2]));
					break;
				}
			}
		}
		return wrong;
	}
}
