package guide;

import org.atriasoft.etk.Uri;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;

public final class Translations {
	public static void main(final String[] args) {
		// guide/translate/guide/EN.json, FR.json... in the resources: { "guide.hello": "Hello", ... }
		Uri.setApplication(Translations.class, "guide/");
		ETranslate.addPath("guide", new Uri("TRANSLATE", "guide"));
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		return Window.create(ETranslate.tr("guide.title")).size(400, 200).content(Column.of(
				Label.create("_T{guide.hello}"),                          // a label translates its _T{key} markers
				Button.create(ETranslate.tr("guide.quit"), () -> Ewol.getContext().exit(0))
		).gap(8).padding(12));
	}
}
