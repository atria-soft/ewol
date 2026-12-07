package sample.atriasoft.ewol.gallery;

import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Image;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.SvgLabel;
import org.atriasoft.ewol.widget.Widget;

/** The gallery entries that show something: texts, icons, images. */
public final class GalleryDisplay {
	private GalleryDisplay() {
	}

	static List<GalleryEntry> entries() {
		final GalleryFamily family = GalleryFamily.DISPLAY;
		final Class<?> source = GalleryDisplay.class;
		return List.of(
				new GalleryEntry("label", family, source, GalleryDisplay::label),
				new GalleryEntry("svglabel", family, source, GalleryDisplay::svgLabel),
				new GalleryEntry("icon", family, source, GalleryDisplay::icon),
				new GalleryEntry("image", family, source, GalleryDisplay::image));
	}

	static Widget label() {
		// gallery:begin label
		return Column.of(
				Label.title("A title"),
				Label.heading("A heading"),
				Label.create("Plain text, shown as it is"),
				Label.muted("A quiet note"),
				Label.create("").markup("<b>Bold</b>, <i>italic</i> and <font color='red'>red</font>"),
				Label.create("Large").fontSize(24)).gap(6);
		// gallery:end
	}

	static Widget svgLabel() {
		// gallery:begin svglabel
		return Column.of(
				SvgLabel.create("A text drawn as vectors").fontSize(20),
				SvgLabel.create("Sharp at any scale")).gap(6);
		// gallery:end
	}

	static Widget icon() {
		// gallery:begin icon
		return Row.of(
				Icon.create("home"),
				Icon.create("settings").iconSize(32),
				Icon.create("alert").tint(Color.ORANGE)).gap(12);
		// gallery:end
	}

	static Widget image() {
		// gallery:begin image
		return Row.of(
				Image.create(new Uri("DATA", "mireC.png")).imageSize(160, 120),
				Image.create(new Uri("DATA", "mireC.png")).imageSize(80, 60)).gap(12);
		// gallery:end
	}
}
