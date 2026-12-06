package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Badge;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Chip;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Rating;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Spinner;
import org.atriasoft.ewol.widget.Stack;
import org.atriasoft.ewol.widget.Window;

public final class SmallWidgets {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("No tag removed").id("status");
		// a tag: removable (the cross, Delete, Backspace), selectable (a click, Space, Enter)
		final Row tags = Row.of().gap(6).id("tags");
		for (final String name : new String[] {"Java", "Kotlin", "Rust"}) {
			final Chip chip = Chip.create(name).removable(true).selectable(true);
			chip.onRemove(() -> {                      // the chip never removes itself: the application does
				tags.remove(chip);
				status.setText(name + " removed");
			});
			tags.add(chip);
		}
		// a badge over the corner of another widget: a Stack, aligned to the corner; the first child is on top
		final Badge unread = Badge.danger("").max(99).hideAtZero(true).count(120).id("unread");
		final Stack inbox = Stack.create().add(
				unread.align(Alignment.TOP_RIGHT),
				Button.create("Inbox", () -> unread.setCount(0)));    // a setter never emits
		// stars: hover previews, click sets, Left and Right step; onChange is for the user only
		final Label score = Label.create("Score: 0").id("score");
		final Rating rating = Rating.create().max(5).half(true).clearable(true).id("rating")
				.onChange(value -> score.setText("Score: " + value));
		// a busy sign: it turns while shown, still with the animations off
		final Spinner busy = Spinner.create("Loading…").id("busy");
		return Window.create("Small widgets").size(460, 320).content(Column.of(
				tags,
				Row.of(inbox, Badge.create("beta"), Badge.success("ok").max(9)).gap(14).align(Alignment.LEFT),
				Row.of(rating, score).gap(12),
				busy,
				status
		).gap(14).padding(14));
	}
}
