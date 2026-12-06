package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Badge;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Chip;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Rating;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Spinner;
import org.atriasoft.ewol.widget.Stack;
import org.atriasoft.ewol.widget.Widget;

/** The small widgets: a busy sign, badges, chips and stars. */
final class ShowcaseSmallPage extends ShowcasePage {
	private static final String[] TAGS = { "Java", "Kotlin", "Rust", "Go" };

	@Override
	String titleKey() {
		return "showcase.page.small";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("small", 4);
	}

	@Override
	void fill(final List<Widget> sections) {
		// Spinner
		final Spinner busy = Spinner.create(tr("showcase.small.loading"));
		sections.add(section(tr("showcase.small.spinner"), row(Spinner.create(), busy),
				Label.muted(tr("showcase.small.spinner.note"))));

		// Badges
		final Badge unread = Badge.danger("").max(99).hideAtZero(true).count(120);
		final Stack inbox = Stack.create().add(unread.align(Alignment.TOP_RIGHT),
				// room on the right for the badge, so that it does not cover the text
				Button.create(tr("showcase.small.inbox"), () -> unread.setCount(0)).padding(8, 54, 8, 20));
		sections.add(section(tr("showcase.small.badges"),
				row(inbox, Badge.create(tr("showcase.small.beta")), Badge.primary("3"), Badge.danger("12"),
						Badge.success("ok").max(9), Badge.warning("!")),
				Label.muted(tr("showcase.small.badges.note"))));

		// Chips
		final Label chipEvents = Label.muted(tr("showcase.small.events.none"));
		final Row tags = Row.of().gap(6);
		for (final String name : TAGS) {
			final Chip chip = Chip.create(name).removable(true).selectable(true);
			chip.onChange(on -> chipEvents.setText(tr(on ? "showcase.small.chip.on" : "showcase.small.chip.off", name)));
			chip.onRemove(() -> {
				tags.remove(chip);
				chipEvents.setText(tr("showcase.small.chip.removed", name));
			});
			tags.add(chip);
		}
		final Chip plain = Chip.create(tr("showcase.small.chip.plain"));
		final Chip fixed = Chip.create(tr("showcase.small.chip.selectable")).selectable(true);
		final Chip off = Chip.create(tr("showcase.small.chip.disabled")).removable(true).disabled(true);
		sections.add(section(tr("showcase.small.chips"), tags, row(plain, fixed, off), chipEvents));

		// Rating
		final Label score = Label.muted(tr("showcase.small.events.none"));
		final Rating rating = Rating.create().max(5).half(true).clearable(true)
				.onChange(value -> score.setText(tr("showcase.small.rating.value", value)));
		final Rating readOnly = Rating.create().max(5).value(3.5).half(true).readOnly(true);
		final Rating disabled = Rating.create().max(5).value(2).disabled(true);
		sections.add(section(tr("showcase.small.rating"), row(rating, score),
				row(readOnly, Label.muted(tr("showcase.small.rating.readonly"))),
				row(disabled, Label.muted(tr("showcase.small.rating.disabled")))));
	}
}
