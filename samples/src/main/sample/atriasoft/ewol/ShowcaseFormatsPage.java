package sample.atriasoft.ewol;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etranslate.Formats;
import org.atriasoft.etranslate.Formats.ByteUnits;
import org.atriasoft.etranslate.Formats.DurationStyle;
import org.atriasoft.etranslate.Formats.ListKind;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.FocusScope;
import org.atriasoft.ewol.widget.Grid;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RelativeTimeLabel;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Switch;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;

/**
 * Formats and focus: the sizes, numbers, durations, relative times and lists of {@link Formats} in the language of
 * the Showcase (the page is built again when it changes), a relative time that ticks, and a box whose Tab is trapped
 * by a {@link FocusScope}.
 */
final class ShowcaseFormatsPage extends ShowcasePage {
	@Override
	String titleKey() {
		return "showcase.page.formats";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("formats", 5);
	}

	@Override
	void fill(final List<Widget> sections) {
		// the samples and the focus scope side by side, so the page stays short
		final Section samples = section(tr("showcase.formats.samples"), samples(),
				Label.muted(tr("showcase.formats.samples.note")));
		final Section scope = section(tr("showcase.formats.scope"), scope());
		samples.grow().stretch();
		scope.grow().stretch();
		sections.add(Row.of(samples, scope).gap(12).stretch());
		sections.add(section(tr("showcase.formats.relative"), relative(),
				Label.muted(tr("showcase.formats.relative.note"))));
	}

	/** The table of samples: each line is written by {@link Formats} when the page is built, in the language of the moment. */
	private static Grid samples() {
		final Grid table = Grid.create().columns(0, 1).gap(8);
		table.addRow(Label.create(tr("showcase.formats.bytes.si")), Label.create(Formats.bytes(1_500_000)));
		table.addRow(Label.create(tr("showcase.formats.bytes.bin")),
				Label.create(Formats.bytes(1_572_864, ByteUnits.BINARY)));
		table.addRow(Label.create(tr("showcase.formats.bytes.small")), Label.create(Formats.bytes(999)));
		table.addRow(Label.create(tr("showcase.formats.number")), Label.create(Formats.number(1234567.891, 2)));
		table.addRow(Label.create(tr("showcase.formats.percent")), Label.create(Formats.percent(0.256, 1)));
		table.addRow(Label.create(tr("showcase.formats.duration.short")),
				Label.create(Formats.duration(Duration.ofMinutes(65))));
		table.addRow(Label.create(tr("showcase.formats.duration.clock")),
				Label.create(Formats.duration(Duration.ofSeconds(7509), DurationStyle.CLOCK)));
		table.addRow(Label.create(tr("showcase.formats.duration.long")),
				Label.create(Formats.duration(Duration.ofSeconds(309), DurationStyle.LONG)));
		final List<String> colors = List.of(tr("showcase.formats.red"), tr("showcase.formats.green"),
				tr("showcase.formats.blue"));
		table.addRow(Label.create(tr("showcase.formats.list.and")), Label.create(Formats.list(colors)));
		table.addRow(Label.create(tr("showcase.formats.list.or")), Label.create(Formats.list(colors, ListKind.OR)));
		return table;
	}

	/** A relative time that ticks (a minute is told 45 seconds after), buttons that move its moment, and a table. */
	private static Widget relative() {
		final RelativeTimeLabel live = new RelativeTimeLabel(Instant.now().minusSeconds(40));
		final Button justNow = Button.create(tr("showcase.formats.moment.now"), () -> live.setInstant(Instant.now()));
		final Button fortySeconds = Button.create(tr("showcase.formats.moment.40s"),
				() -> live.setInstant(Instant.now().minusSeconds(40)));
		final Button yesterday = Button.create(tr("showcase.formats.moment.day"),
				() -> live.setInstant(Instant.now().minus(Duration.ofHours(30))));
		final Button soon = Button.create(tr("showcase.formats.moment.soon"),
				() -> live.setInstant(Instant.now().plus(Duration.ofDays(3)).plusSeconds(30)));
		final Button old = Button.create(tr("showcase.formats.moment.old"),
				() -> live.setInstant(Instant.now().minus(Duration.ofDays(800))));
		final Instant now = Instant.now();
		// two pairs (offset, told) per row
		final Grid table = Grid.create().columns(0, 0, 0, 1).gap(8);
		final long[] offsets = { -30, -180, -5 * 3600, -86_400, -3 * 86_400, -14 * 86_400, -150 * 86_400L,
				2 * 86_400, 800 * 86_400L };
		for (int iii = 0; iii < offsets.length; iii += 2) {
			final List<Widget> cells = new ArrayList<>();
			for (int jjj = iii; jjj < Math.min(iii + 2, offsets.length); jjj++) {
				final long seconds = offsets[jjj];
				final String offset = (seconds < 0 ? "-" : "+")
						+ Formats.duration(Duration.ofSeconds(Math.abs(seconds)));
				cells.add(Label.create(offset));
				cells.add(Label.create(Formats.relative(now.plusSeconds(seconds), now)));
			}
			table.addRow(cells.toArray(new Widget[0]));
		}
		return stack(
				row(Label.create(tr("showcase.formats.moment")), live),
				row(justNow, fortySeconds, yesterday, soon, old),
				table);
	}

	/** A box of three fields whose Tab is trapped by a switch, between two fields that are not in it. */
	private static Widget scope() {
		final TextField outsideBefore = TextField.create().placeholder(tr("showcase.formats.scope.outside"));
		final TextField one = TextField.create().placeholder(tr("showcase.formats.scope.one"));
		final TextField two = TextField.create().placeholder(tr("showcase.formats.scope.two"));
		final TextField three = TextField.create().placeholder(tr("showcase.formats.scope.three"));
		final TextField outsideAfter = TextField.create().placeholder(tr("showcase.formats.scope.outside"));
		final Box box = Box.panel(stack(one, two, three));
		final FocusScope focusScope = FocusScope.of(box);
		final Label state = Label.muted(tr("showcase.formats.scope.off"));
		final Switch trap = Switch.create(tr("showcase.formats.scope.trap")).onChange(on -> {
			focusScope.trap(on);
			state.setText(tr(on ? "showcase.formats.scope.on" : "showcase.formats.scope.off"));
		});
		return stack(outsideBefore, box, outsideAfter, trap, state);
	}
}
