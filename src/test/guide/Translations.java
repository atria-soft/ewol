package guide;

import org.atriasoft.etk.Uri;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;

public final class Translations {
	public static void main(final String[] args) {
		// guide/translate/guide/EN.json, FR.json... in the resources: { "guide.hello": "Hello", ... }
		Uri.setApplication(Translations.class, "guide/");
		ETranslate.addPath("guide", new Uri("TRANSLATE", "guide"));
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final int files = 3;
		// a text with arguments or a count comes from tr / trn: the code writes it again when the language changes
		final Label count = Label.create(ETranslate.trn("guide.files", files));
		ETranslate.onLanguageChange(count, (label, language) -> label.setText(ETranslate.trn("guide.files", files)));
		final Window window = Window.create(ETranslate.tr("guide.title")).size(400, 220).content(Column.of(
				Label.create("_T{guide.hello}"),             // a _T{key} marker follows the language by itself
				count,
				Button.create("_T{guide.quit}", () -> Ewol.getContext().exit(0)),
				Row.of(Button.create("English", () -> ETranslate.setLanguage("EN")),
						Button.create("Français", () -> ETranslate.setLanguage("FR"))).gap(8)
		).gap(8).padding(12));
		// the listener is held until its owner is collected: use the owner it is given (self), never capture the owner
		// or a widget that holds it (this would keep it alive); widgets inside it and plain values (files) may be captured
		ETranslate.onLanguageChange(window, (self, language) -> self.title(ETranslate.tr("guide.title")));
		return window;
	}
}
