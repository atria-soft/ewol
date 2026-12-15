package guide;

import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TagsInput;
import org.atriasoft.ewol.widget.Window;

public final class TagLabels {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("No label").id("status");
		final Label refused = Label.muted("").id("refused");
		// free texts as chips: Enter or a comma adds one, a suggestion list helps, a validator and a maximum refuse
		final TagsInput labels = TagsInput.create()
				.suggestions(List.of("bug", "feature", "docs", "ui", "ux", "performance"))
				.validator(text -> text.length() > 16 ? "16 characters at most" : null)
				.maxTags(5)
				.placeholder("Add a label")
				.stretch()
				.id("labels")
				.onChange(tags -> status.setText(tags.isEmpty() ? "No label" : String.join(", ", tags)))
				.onRefuse(refusal -> refused.setText(refusal.message()));
		labels.setTags(List.of("bug"));                         // a setter never emits: the status is not touched
		return Window.create("Labels").size(460, 440).content(Column.of(labels, status, refused).gap(14).padding(14));
	}
}
