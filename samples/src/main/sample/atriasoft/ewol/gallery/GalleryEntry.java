package sample.atriasoft.ewol.gallery;

import java.util.function.Supplier;

import org.atriasoft.ewol.widget.Widget;

/**
 * One component of the gallery: the live widget and the source code that builds it.
 *
 * <p>The code shown is never a copy: {@code factory} is a method of {@code source}, and the text is read from the
 * source file of that class, between {@code // gallery:begin ID} and {@code // gallery:end}.</p>
 *
 * @param id the name of the entry: the marker in the source, and the texts {@code showcase.gallery.ID.title} and
 *           {@code showcase.gallery.ID.desc}
 * @param family the family of the list
 * @param source the class whose source file holds the marked code
 * @param factory the method that builds the live widget
 * @param scenario the steps that show the entry moving (the site films them as a GIF), null for a still entry
 * @param canvasWidth the width of the picture of the site, in logical pixels; 0 for {@link #DEFAULT_CANVAS_WIDTH}
 * @param canvasHeight the height of the picture of the site, in logical pixels; 0 for {@link #DEFAULT_CANVAS_HEIGHT}
 */
public record GalleryEntry(String id, GalleryFamily family, Class<?> source, Supplier<Widget> factory,
		GalleryScenario scenario, int canvasWidth, int canvasHeight) {
	/** The width of the canvas the site draws an entry in, unless the entry asks another. */
	public static final int DEFAULT_CANVAS_WIDTH = 560;
	/** The height of the canvas the site draws an entry in, unless the entry asks another. */
	public static final int DEFAULT_CANVAS_HEIGHT = 320;

	/** An entry without a scenario, in the default canvas. */
	public GalleryEntry(final String id, final GalleryFamily family, final Class<?> source, final Supplier<Widget> factory) {
		this(id, family, source, factory, null, 0, 0);
	}

	/**
	 * @param steps what shows the entry moving
	 * @return the same entry with a scenario
	 */
	public GalleryEntry scenario(final GalleryScenario steps) {
		return new GalleryEntry(this.id, this.family, this.source, this.factory, steps, this.canvasWidth, this.canvasHeight);
	}

	/**
	 * @param width the width of the picture of the site, in logical pixels
	 * @param height its height
	 * @return the same entry with another canvas
	 */
	public GalleryEntry canvas(final int width, final int height) {
		return new GalleryEntry(this.id, this.family, this.source, this.factory, this.scenario, width, height);
	}

	/** @return the width of the canvas of the site, in logical pixels */
	public int width() {
		return this.canvasWidth > 0 ? this.canvasWidth : DEFAULT_CANVAS_WIDTH;
	}

	/** @return the height of the canvas of the site, in logical pixels */
	public int height() {
		return this.canvasHeight > 0 ? this.canvasHeight : DEFAULT_CANVAS_HEIGHT;
	}

	/** @return the key of the title of the entry */
	public String titleKey() {
		return "showcase.gallery." + this.id + ".title";
	}

	/** @return the key of the one-line description of the entry */
	public String descriptionKey() {
		return "showcase.gallery." + this.id + ".desc";
	}

	/** @return a new live widget */
	public Widget build() {
		return this.factory.get();
	}

	/** @return the source code that builds the widget, or an empty text when the markers are missing */
	public String code() {
		return GallerySource.snippet(this.source, this.id);
	}
}
