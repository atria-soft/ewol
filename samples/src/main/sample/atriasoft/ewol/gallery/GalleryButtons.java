package sample.atriasoft.ewol.gallery;

import java.util.List;

import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Avatar;
import org.atriasoft.ewol.widget.AvatarGroup;
import org.atriasoft.ewol.widget.AvatarSize;
import org.atriasoft.ewol.widget.AvatarStatus;
import org.atriasoft.ewol.widget.Badge;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Chip;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Stack;
import org.atriasoft.ewol.widget.Widget;

/** The gallery entries that act or label: buttons, groups of buttons, chips, badges, people. */
public final class GalleryButtons {
	private GalleryButtons() {
	}

	static List<GalleryEntry> entries() {
		final GalleryFamily family = GalleryFamily.BUTTONS;
		final Class<?> source = GalleryButtons.class;
		return List.of(
				new GalleryEntry("button", family, source, GalleryButtons::button),
				new GalleryEntry("buttongroup", family, source, GalleryButtons::buttonGroup),
				new GalleryEntry("chip", family, source, GalleryButtons::chip),
				new GalleryEntry("badge", family, source, GalleryButtons::badge),
				new GalleryEntry("avatar", family, source, GalleryButtons::avatar),
				new GalleryEntry("avatargroup", family, source, GalleryButtons::avatarGroup));
	}

	static Widget button() {
		// gallery:begin button
		final Label status = Label.muted("Press a button");
		final Button disabled = Button.create("Disabled");
		disabled.setDisabled(true);
		return Column.of(
				Row.of(
						Button.create("Default", () -> status.setText("Default")),
						Button.primary("Primary", () -> status.setText("Primary")),
						Button.danger("Danger", () -> status.setText("Danger")),
						Button.create("Flat", () -> status.setText("Flat")).variant(ButtonVariant.FLAT),
						Button.icon("save", () -> status.setText("Saved")).tooltip("Save"),
						disabled).gap(8),
				status).gap(8);
		// gallery:end
	}

	static Widget buttonGroup() {
		// gallery:begin buttongroup
		final Label status = Label.muted("View 1");
		final ButtonGroup view = ButtonGroup.single("Day", "Week", "Month")
				.onChange(index -> status.setText("View " + index));
		view.setSelectedIndex(1);
		final ButtonGroup style = ButtonGroup.multiple("Bold", "Italic", "Underline");
		return Column.of(Row.of(view, style).gap(16), status).gap(8);
		// gallery:end
	}

	static Widget chip() {
		// gallery:begin chip
		final Label status = Label.muted("No tag removed");
		final Row tags = Row.of().gap(6);
		for (final String name : new String[] {"Java", "Kotlin", "Rust"}) {
			final Chip chip = Chip.create(name).removable(true).selectable(true);
			chip.onRemove(() -> {
				tags.remove(chip);
				status.setText(name + " removed");
			});
			tags.add(chip);
		}
		return Column.of(tags, status).gap(8);
		// gallery:end
	}

	static Widget badge() {
		// gallery:begin badge
		final Badge unread = Badge.danger("").max(99).count(120);
		final Stack inbox = Stack.create().add(
				unread.align(Alignment.TOP_RIGHT),
				Button.create("Inbox", () -> unread.setCount(0)));
		return Row.of(inbox, Badge.create("beta"), Badge.success("ok"), Badge.warning("soon")).gap(14);
		// gallery:end
	}

	static Widget avatar() {
		// gallery:begin avatar
		return Row.of(
				Avatar.of("Ada Lovelace").status(AvatarStatus.ONLINE),
				Avatar.of("Grace Hopper"),
				Avatar.of("Alan Turing").variant(AvatarSize.LARGE)).gap(12);
		// gallery:end
	}

	static Widget avatarGroup() {
		// gallery:begin avatargroup
		return AvatarGroup.of(Avatar.of("Ada Lovelace"), Avatar.of("Grace Hopper"), Avatar.of("Alan Turing"),
				Avatar.of("Linus Torvalds")).max(3).variant(AvatarSize.SMALL);
		// gallery:end
	}
}
