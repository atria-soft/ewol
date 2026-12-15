package sample.atriasoft.ewol.gallery;

import java.time.Duration;
import java.util.function.Predicate;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Widget;

/** The gestures of a scenario on {@link HeadlessUi}: the tests play every scenario of the gallery through it. */
public final class HeadlessGalleryDriver implements GalleryDriver {
	private static final long MAX_PAUSE_MILLIS = 100;

	private final HeadlessUi ui;

	/**
	 * @param ui the driver of the window that shows the entry
	 */
	public HeadlessGalleryDriver(final HeadlessUi ui) {
		this.ui = ui;
	}

	@Override
	public GalleryDriver hover(final Widget widget) {
		this.ui.hover(widget);
		return this;
	}

	@Override
	public GalleryDriver click(final Widget widget) {
		this.ui.click(widget);
		return this;
	}

	@Override
	public GalleryDriver clickAt(final Widget widget, final float fx, final float fy) {
		this.ui.frame();
		this.ui.click(new Vector2f(widget.getOrigin().x() + widget.getSize().x() * fx,
				widget.getOrigin().y() + widget.getSize().y() * fy));
		return this;
	}

	@Override
	public GalleryDriver type(final String text) {
		this.ui.type(text);
		return this;
	}

	@Override
	public GalleryDriver press(final String keys) {
		this.ui.press(keys);
		return this;
	}

	/** A test does not wait for the film: a pause is a few frames, never more than {@value #MAX_PAUSE_MILLIS} ms. */
	@Override
	public GalleryDriver pause(final Duration time) {
		this.ui.waitFor(Duration.ofMillis(Math.min(MAX_PAUSE_MILLIS, time.toMillis())));
		return this;
	}

	@Override
	public GalleryDriver drag(final Widget widget, final float dx, final float dy) {
		this.ui.frame();
		final Vector2f from = new Vector2f(widget.getOrigin().x() + widget.getSize().x() * 0.5f,
				widget.getOrigin().y() + widget.getSize().y() * 0.5f);
		this.ui.drag(from, new Vector2f(from.x() + dx, from.y() + dy));
		return this;
	}

	@Override
	public <W extends Widget> W find(final Class<W> type, final Predicate<? super W> test) {
		return this.ui.find(type, test);
	}

	@Override
	public Button button(final String text) {
		return this.ui.button(text);
	}
}
