package bench;

import org.atriasoft.etk.Uri;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

/**
 * Reference solution of task 09: a screen in English and French, switched at run time. A plain text is a
 * {@code _T{key}} marker, which follows the language by itself; a text with an argument or a count comes from
 * {@code tr} / {@code trn} and is written again when it changes (the language, the name, the count).
 */
public final class Task09 {
	private static int count;

	private Task09() {
	}

	public static Window window() {
		Uri.setApplication(Task09.class, "bench/");
		ETranslate.addPath("bench", new Uri("TRANSLATE", "bench"));
		count = 0;
		final Label greeting = Label.create("").id("greeting");
		final TextField name = TextField.create().text("Traveler").id("name");
		final Label counter = Label.create("").id("count");
		final Select<String> language = Select.create("English", "Français").id("language");
		language.value("fr".equalsIgnoreCase(ETranslate.getLanguageLoaded()) ? "Français" : "English");
		final Runnable refresh = () -> {
			greeting.setText(ETranslate.tr("bench.greeting", name.getText()));
			name.placeholder(ETranslate.tr("bench.name.placeholder"));
			counter.setText(ETranslate.trn("bench.count", count));
		};
		name.onChange(text -> refresh.run());
		final Button add = Button.create("_T{bench.add}", () -> {
			count++;
			refresh.run();
		}).id("add");
		final Button clear = Button.create("_T{bench.clear}", () -> Dialog
				.confirm(ETranslate.tr("bench.clear.title"), ETranslate.trn("bench.clear.message", count)).onConfirm(() -> {
					count = 0;
					refresh.run();
				}).show()).id("clear");
		language.onChange(value -> {
			ETranslate.setLanguage("Français".equals(value) ? "fr" : "en");
			refresh.run();
		});
		refresh.run();
		return Window.create("Tavern").size(460, 320).content(Column.of(
				Label.create("_T{bench.title}").id("title"),
				greeting,
				name,
				Row.of(add, clear).gap(8),
				counter,
				language
		).gap(12).padding(12));
	}
}
