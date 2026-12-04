package guide;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Image;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;

public final class Pictures {
	public static void main(final String[] args) {
		// the resources of the application: src/main/resources/guide/data/photo.png is DATA:photo.png
		Uri.setApplication(Pictures.class, "guide/");
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		return Window.create("Pictures").size(480, 320).content(Column.of(
				// an image (PNG or JPEG), drawn at a size of 160 x 120 logical pixels; the ratio is kept
				Image.create(new Uri("DATA", "photo.png")).imageSize(160, 120),
				// an SVG: drawn at its size on the screen, sharp at any UI scale
				Image.create(new Uri("DATA", "logo.svg")).imageSize(48, 48),
				// icons of the theme, by name, tinted and sized
				Row.of(Icon.create("home"), Icon.create("settings").iconSize(32),
						Icon.create("alert").tint(Color.ORANGE)).gap(8)
		).gap(12).padding(12));
	}
}
