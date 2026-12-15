package sample.atriasoft.ewol.site;

import java.awt.image.BufferedImage;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;

import sample.atriasoft.ewol.gallery.GalleryDriver;

/**
 * The gestures of a scenario on the real window of the tool: the events go to the context as the system gives them
 * (the way {@code HeadlessUi} sends them, on the UI thread), and the frames of the window are filmed while the scenario
 * runs, about {@value #FPS} a second. The scenario runs on the thread of the tool; everything that touches a widget
 * goes through the UI thread.
 */
final class SiteDriver implements GalleryDriver {
	/** Pictures a second of the film. */
	static final int FPS = 15;
	private static final long FRAME_MILLIS = 1000 / FPS;
	/** The steps of a drag, so that the film shows the widget following the pointer. */
	private static final int DRAG_STEPS = 10;

	/** A picture of the film and the time it was drawn at, in milliseconds since the start of the film. */
	record Shot(BufferedImage image, long millis) {
	}

	private final EwolContext context;
	private final Window window;
	private final List<Shot> shots = new ArrayList<>();
	private final long start = System.nanoTime();
	private long lastShot = -FRAME_MILLIS;

	SiteDriver(final EwolContext context, final Window window) {
		this.context = context;
		this.window = window;
	}

	/** @return the pictures of the film so far */
	List<Shot> shots() {
		return this.shots;
	}

	/** Film the window as it is now, at most {@value #FPS} times a second. */
	void record() {
		final long wait = this.lastShot + FRAME_MILLIS - now();
		if (wait > 0) {
			Ui.sleep(wait);
		}
		final BufferedImage image = Ui.capture();
		this.lastShot = now();
		this.shots.add(new Shot(image, this.lastShot));
	}

	private long now() {
		return (System.nanoTime() - this.start) / 1_000_000;
	}

	@Override
	public GalleryDriver hover(final Widget widget) {
		move(center(widget));
		record();
		return this;
	}

	@Override
	public GalleryDriver click(final Widget widget) {
		return clickPoint(center(widget));
	}

	@Override
	public GalleryDriver clickAt(final Widget widget, final float fx, final float fy) {
		return clickPoint(at(widget, fx, fy));
	}

	/** Move the pointer to a point and click there. */
	private GalleryDriver clickPoint(final Vector2f point) {
		move(point);
		record();
		Ui.run(() -> {
			this.context.onPointer(new KeySpecial(), KeyType.mouse, 1, point, KeyStatus.down);
			this.context.onPointer(new KeySpecial(), KeyType.mouse, 1, point, KeyStatus.up);
			// the next click is a new one, whatever the time between them
			this.context.resetIOEvent();
		});
		record();
		return this;
	}

	@Override
	public GalleryDriver type(final String text) {
		for (int iii = 0; iii < text.length(); iii++) {
			final char value = text.charAt(iii);
			Ui.run(() -> {
				this.context.onKeyboard(new KeySpecial(), KeyKeyboard.CHARACTER, value, KeyStatus.down);
				this.context.onKeyboard(new KeySpecial(), KeyKeyboard.CHARACTER, value, KeyStatus.up);
			});
			record();
		}
		return this;
	}

	@Override
	public GalleryDriver press(final String keys) {
		Ui.run(() -> {
			final EventShortCut key = EventShortCut.parseOrThrow("SiteDriver.press(\"" + keys + "\")", keys);
			final KeyKeyboard type = key.keyboardMoveValue() == KeyKeyboard.UNKNOWN ? KeyKeyboard.CHARACTER
					: key.keyboardMoveValue();
			this.context.onKeyboard(new KeySpecial(key.specialKey()), type, key.unicodeValue(), KeyStatus.down);
			this.context.onKeyboard(new KeySpecial(key.specialKey()), type, key.unicodeValue(), KeyStatus.up);
		});
		record();
		return this;
	}

	@Override
	public GalleryDriver pause(final Duration time) {
		final long end = now() + time.toMillis();
		do {
			record();
		} while (now() < end);
		return this;
	}

	@Override
	public GalleryDriver drag(final Widget widget, final float dx, final float dy) {
		final Vector2f from = center(widget);
		move(from);
		record();
		Ui.run(() -> this.context.onPointer(new KeySpecial(), KeyType.mouse, 1, from, KeyStatus.down));
		record();
		Vector2f point = from;
		for (int iii = 1; iii <= DRAG_STEPS; iii++) {
			point = new Vector2f(from.x() + dx * iii / DRAG_STEPS, from.y() + dy * iii / DRAG_STEPS);
			final Vector2f step = point;
			Ui.run(() -> this.context.onPointer(new KeySpecial(), KeyType.mouse, 1, step, KeyStatus.move));
			record();
		}
		final Vector2f end = point;
		Ui.run(() -> {
			this.context.onPointer(new KeySpecial(), KeyType.mouse, 1, end, KeyStatus.up);
			this.context.resetIOEvent();
		});
		record();
		return this;
	}

	@Override
	public <W extends Widget> W find(final Class<W> type, final Predicate<? super W> test) {
		final List<W> all = Ui.call(() -> WidgetSearch.findAll(this.window, type, test));
		if (all.isEmpty()) {
			throw new AssertionError("SiteDriver: no " + type.getSimpleName() + " is shown in the window");
		}
		return all.get(0);
	}

	@Override
	public Button button(final String text) {
		return find(Button.class, button -> hasText(button, text));
	}

	private static boolean hasText(final Button button, final String text) {
		for (final Label label : WidgetSearch.within(button, Label.class)) {
			if (text.equals(label.getText()) || text.equals(label.getDisplayedText())) {
				return true;
			}
		}
		return false;
	}

	/** The pointer moves to a point, as the mouse does before it presses. */
	private void move(final Vector2f point) {
		Ui.run(() -> this.context.onPointer(new KeySpecial(), KeyType.mouse, 0, point, KeyStatus.move));
	}

	/** @return the center of a widget in the coordinates of the window, read on the UI thread */
	private Vector2f center(final Widget widget) {
		return at(widget, 0.5f, 0.5f);
	}

	/** @return a point of a widget given as fractions of its size, in the coordinates of the window, read on the UI thread */
	private Vector2f at(final Widget widget, final float fx, final float fy) {
		return Ui.call(() -> {
			final Vector2f size = widget.getSize();
			final Vector2f origin = widget.getOrigin();
			if (size.x() <= 0 || size.y() <= 0 || !widget.isVisible()) {
				throw new AssertionError("SiteDriver: the widget " + widget.getClass().getSimpleName()
						+ " is hidden or laid out empty (" + size + ")");
			}
			return new Vector2f(origin.x() + size.x() * fx, origin.y() + size.y() * fy);
		});
	}
}
