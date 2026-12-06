package guide;

import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.MultiSelect;
import org.atriasoft.ewol.widget.Window;

public final class MultiChoice {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Nothing chosen").id("status");
		// the chosen values show as chips, the options (with a group, an icon, a disabled one) in a list that stays open
		final MultiSelect<String> skills = MultiSelect.<String>create()
				.option(MultiSelect.Option.of("java", "Java").group("Languages"))
				.option(MultiSelect.Option.of("kotlin", "Kotlin").group("Languages"))
				.option(MultiSelect.Option.of("rust", "Rust").group("Languages"))
				.option(MultiSelect.Option.of("cobol", "Cobol").group("Languages").disabled(true))
				.option(MultiSelect.Option.of("sql", "SQL").group("Data"))
				.option(MultiSelect.Option.of("nosql", "NoSQL").group("Data"))
				.placeholder("Pick up to three skills")
				.maxChosen(3)                                  // at three, the other options are disabled
				.stretch()
				.id("skills")
				.onChange(chosen -> status.setText(chosen.isEmpty() ? "Nothing chosen" : String.join(", ", chosen)));
		skills.setChosen(List.of("java"));                      // a setter never emits: the status is not touched
		return Window.create("Multiple choice").size(460, 440).content(Column.of(skills, status).gap(14).padding(14));
	}
}
