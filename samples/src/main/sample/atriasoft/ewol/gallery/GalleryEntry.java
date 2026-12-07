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
 */
public record GalleryEntry(String id, GalleryFamily family, Class<?> source, Supplier<Widget> factory) {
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
