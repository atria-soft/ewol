package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.ewol.widget.Avatar;
import org.atriasoft.ewol.widget.AvatarGroup;
import org.atriasoft.ewol.widget.AvatarSize;
import org.atriasoft.ewol.widget.AvatarStatus;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.InputGroup;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.PinInput;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Skeleton;
import org.atriasoft.ewol.widget.SkeletonLoader;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;

/** Avatars, grouped buttons, fields with parts, a code in boxes and the placeholders of loading content. */
final class ShowcaseMorePage extends ShowcasePage {
	@Override
	String titleKey() {
		return "showcase.page.more";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("more", 10);
	}

	@Override
	void fill(final List<Widget> sections) {
		// Avatars
		final Avatar ada = Avatar.of("Ada Lovelace").status(AvatarStatus.ONLINE);
		final Avatar grace = Avatar.of("Grace Hopper").status(AvatarStatus.AWAY);
		final Avatar alan = Avatar.of("Alan Turing").status(AvatarStatus.BUSY);
		final AvatarGroup team = AvatarGroup.of(Avatar.of("Ada Lovelace"), Avatar.of("Grace Hopper"),
				Avatar.of("Alan Turing"), Avatar.of("Linus Torvalds"), Avatar.of("Margaret Hamilton")).max(3);
		sections.add(section(tr("showcase.more.avatars"),
				row(Avatar.of("Ada Lovelace").variant(AvatarSize.SMALL), Avatar.of("Ada Lovelace"),
						Avatar.of("Ada Lovelace").variant(AvatarSize.LARGE), Avatar.of("Bob")),
				row(ada, grace, alan, Avatar.of("Eve").status(AvatarStatus.OFFLINE)),
				row(team, Label.muted(tr("showcase.more.avatars.group")))));

		// Button groups
		final Label groupEvents = Label.muted(tr("showcase.more.events.none"));
		final ButtonGroup actions = ButtonGroup.of(Button.create(tr("showcase.more.cut")),
				Button.create(tr("showcase.more.copy")), Button.create(tr("showcase.more.paste")))
				.onChange(index -> groupEvents.setText(tr("showcase.more.group.action", index)));
		final ButtonGroup view = ButtonGroup.single(tr("showcase.more.day"), tr("showcase.more.week"),
				tr("showcase.more.month")).onChange(index -> groupEvents.setText(tr("showcase.more.group.choice", index)));
		view.setSelectedIndex(1);
		final ButtonGroup style = ButtonGroup.multiple(tr("showcase.more.bold"), tr("showcase.more.italic"),
				tr("showcase.more.underline")).onChange(index -> groupEvents.setText(tr("showcase.more.group.toggle", index)));
		style.setSelected(0, true);
		sections.add(section(tr("showcase.more.groups"), row(actions), row(view), row(style), groupEvents));

		// Input groups
		final InputGroup url = InputGroup.of(TextField.create().placeholder(tr("showcase.more.site"))).prefix("https://")
				.suffix(".org");
		final InputGroup mass = InputGroup.of(NumberField.create()).suffix("kg");
		final InputGroup search = InputGroup.of(Icon.create("search"), TextField.create()
				.placeholder(tr("showcase.more.search")), Button.primary(tr("showcase.more.go"), () -> { }));
		sections.add(section(tr("showcase.more.inputs"), url, row(mass), search,
				Label.muted(tr("showcase.more.inputs.note"))));

		// Pin input
		final Label pinEvents = Label.muted(tr("showcase.more.events.none"));
		final PinInput code = PinInput.create(6).onComplete(value -> pinEvents.setText(tr("showcase.more.pin.done", value)));
		final PinInput secret = PinInput.create(4).secret(true).alphanumeric(true);
		final PinInput bad = PinInput.create(4).invalid(true);
		bad.setValue("1234");
		sections.add(section(tr("showcase.more.pin"), row(code), pinEvents,
				row(secret, Label.muted(tr("showcase.more.pin.secret"))),
				row(bad, Label.muted(tr("showcase.more.pin.invalid")))));

		// Skeletons
		final SkeletonLoader card = SkeletonLoader.of(Skeleton.lines(3)).grow();
		final Button load = Button.create(tr("showcase.more.load"));
		load.onClick(() -> {
			if (card.isReady()) {
				card.loading();
				load.setText(tr("showcase.more.load"));
			} else {
				card.ready(Label.create(tr("showcase.more.loaded")));
				load.setText(tr("showcase.more.reload"));
			}
		});
		sections.add(section(tr("showcase.more.skeleton"), row(Skeleton.circle(48), card),
				row(Skeleton.block(160, 90), load), Label.muted(tr("showcase.more.skeleton.note"))));
	}
}
