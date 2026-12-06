package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TextArea;
import org.atriasoft.ewol.widget.Widget;

/** Text of several lines: a journal that wraps, a long log read only, the states of an area. */
final class ShowcaseNotesPage extends ShowcasePage {
	/** The lines of the log: enough to scroll, few enough to stay instant. */
	private static final int LOG_LINES = 500;

	@Override
	String titleKey() {
		return "showcase.page.notes";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("notes", 7);
	}

	@Override
	void fill(final List<Widget> sections) {
		final Label counted = Label.muted(tr("showcase.notes.events.none"));
		final TextArea journal = TextArea.create().id("journal").text(tr("showcase.notes.journal.text")).rows(7)
				.maxLength(4000).placeholder(tr("showcase.notes.journal.placeholder"))
				.onChange(text -> counted.setText(tr("showcase.notes.events.count", text.length())))
				.onSubmit(text -> counted.setText(tr("showcase.notes.events.saved", text.lines().count())));
		journal.stretch();
		final Button reset = Button.create(tr("showcase.notes.reset"), () -> {
			journal.setText(tr("showcase.notes.journal.text"));
			counted.setText(tr("showcase.notes.events.reset"));
		});
		sections.add(section(tr("showcase.notes.journal"), journal, row(reset, counted)));

		final StringBuilder log = new StringBuilder();
		for (int iii = 1; iii <= LOG_LINES; iii++) {
			if (iii > 1) {
				log.append('\n');
			}
			log.append(tr("showcase.notes.log.line", String.format("%04d", iii), iii % 7 == 0 ? "WARN" : "INFO",
					iii * 37 % 1000));
		}
		final TextArea logArea = TextArea.create().id("log").text(log.toString()).wrap(false).readOnly(true).rows(6);
		logArea.stretch();
		sections.add(section(tr("showcase.notes.log"), logArea));

		// Tab types a tab here: Shift+Tab, or Escape then Tab, leave
		final TextArea table = TextArea.create().id("table").text(tr("showcase.notes.tabs.text")).wrap(false)
				.insertsTabs(true).rows(4);
		table.stretch();
		sections.add(section(tr("showcase.notes.tabs"), table));

		final TextArea empty = TextArea.create().placeholder(tr("showcase.notes.states.placeholder")).rows(2);
		final TextArea invalid = TextArea.create().text(tr("showcase.notes.states.invalid.text")).invalid(true)
				.rows(2);
		final TextArea disabled = TextArea.create().text(tr("showcase.notes.states.disabled.text")).rows(2);
		disabled.disabled(true);
		empty.stretch();
		invalid.stretch();
		disabled.stretch();
		sections.add(section(tr("showcase.notes.states"), empty, invalid, disabled));
	}
}
