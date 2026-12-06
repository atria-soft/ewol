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

/** Reference solution of task 09: a screen in English and French, switched at run time. */
public final class Task09 {
	private static int count;

	private Task09() {
	}

	public static Window window() {
		Uri.setApplication(Task09.class, "bench/");
		ETranslate.addPath("bench", new Uri("TRANSLATE", "bench"));
		count = 0;
		final Label title = Label.create("").id("title");
		final Label greeting = Label.create("").id("greeting");
		final TextField name = TextField.create().text("Traveler").id("name");
		final Button add = Button.create("").id("add");
		final Button clear = Button.create("").id("clear");
		final Label counter = Label.create("").id("count");
		final Select<String> language = Select.create("English", "Français").id("language");
		language.value("fr".equalsIgnoreCase(ETranslate.getLanguageLoaded()) ? "Français" : "English");
		final Runnable refresh = () -> {
			title.setText(ETranslate.tr("bench.title"));
			greeting.setText(ETranslate.tr("bench.greeting", name.getText()));
			name.placeholder(ETranslate.tr("bench.name.placeholder"));
			add.label(ETranslate.tr("bench.add"));
			clear.label(ETranslate.tr("bench.clear"));
			counter.setText(ETranslate.trn("bench.count", count));
		};
		name.onChange(text -> refresh.run());
		add.onClick(() -> {
			count++;
			refresh.run();
		});
		clear.onClick(() -> Dialog.confirm(ETranslate.tr("bench.clear.title"), ETranslate.trn("bench.clear.message", count))
				.onConfirm(() -> {
					count = 0;
					refresh.run();
				}).show());
		language.onChange(value -> {
			ETranslate.setLanguage("Français".equals(value) ? "fr" : "en");
			refresh.run();
		});
		refresh.run();
		return Window.create("Tavern").size(460, 320).content(Column.of(
				title,
				greeting,
				name,
				Row.of(add, clear).gap(8),
				counter,
				language
		).gap(12).padding(12));
	}
}
