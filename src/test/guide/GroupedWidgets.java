package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Avatar;
import org.atriasoft.ewol.widget.AvatarGroup;
import org.atriasoft.ewol.widget.AvatarSize;
import org.atriasoft.ewol.widget.AvatarStatus;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.InputGroup;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.PinInput;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Skeleton;
import org.atriasoft.ewol.widget.SkeletonLoader;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

public final class GroupedWidgets {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Nothing yet").id("status");
		// people: initials from the name, a color from the palette that stays the same for a name
		final Avatar ada = Avatar.of("Ada Lovelace").status(AvatarStatus.ONLINE).id("ada");
		final AvatarGroup team = AvatarGroup.of(ada, Avatar.of("Grace Hopper"), Avatar.of("Alan Turing"),
				Avatar.of("Linus Torvalds")).max(3).variant(AvatarSize.SMALL).id("team");   // "+1", its tooltip names it
		// attached buttons: one choice among several (arrows move and choose), or several choices
		final ButtonGroup view = ButtonGroup.single("Day", "Week", "Month").id("view")
				.onChange(index -> status.setText("View " + index));      // user actions only
		view.setSelectedIndex(1);                                         // a setter never emits
		final ButtonGroup style = ButtonGroup.multiple("Bold", "Italic").id("style");
		// a field with parts: one frame, one focus ring over all of it
		final NumberField weight = NumberField.create().id("weight");
		final InputGroup url = InputGroup.of(TextField.create().placeholder("example")).prefix("https://")
				.suffix(".org");
		final InputGroup mass = InputGroup.of(weight).suffix("kg");
		// a code of N boxes: typing advances, Backspace goes back, a paste fills all
		final PinInput code = PinInput.create(4).id("code")
				.onComplete(value -> status.setText("Code " + value));
		// grey shapes while the data loads, then the content takes their place
		final SkeletonLoader card = SkeletonLoader.of(Skeleton.lines(3)).id("card");
		final Row profile = Row.of(Skeleton.circle(40), card).gap(12);
		return Window.create("Grouped widgets").size(520, 460).content(Column.of(
				Row.of(ada, team).gap(16),
				Row.of(view, style).gap(16),
				url,
				mass,
				code,
				profile,
				Button.create("Loaded", () -> card.ready(Label.create("Ada Lovelace, mathematician"))),
				status
		).gap(12).padding(14));
	}
}
