package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Image;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;

/** Buttons and theme: the variants, the states, the icon buttons, an image and icons, the Panel and Label styles. */
final class ShowcaseButtonsPage extends ShowcasePage {
	@Override
	String titleKey() {
		return "showcase.page.buttons";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("buttons", 3);
	}

	@Override
	void fill(final List<Widget> sections) {
		sections.add(section(tr("showcase.buttons.variants"),
				variants(false),
				variants(true),
				row(toggle(), CheckBox.create(tr("showcase.buttons.checkbox")).checked(true))));
		sections.add(section(tr("showcase.buttons.icons"),
				ToolbarSample.create(),
				buttons(iconButton("settings", tr("showcase.buttons.settings")),
						iconButton("home", tr("showcase.buttons.home")))));
		final Box card = Box.panel(stack(
				Label.heading(tr("showcase.buttons.card.title")),
				Label.muted(tr("showcase.buttons.card.text")),
				row(Button.primary(tr("showcase.buttons.save"), () -> {}),
						Button.danger(tr("showcase.buttons.delete"), () -> {}),
						Button.create(tr("showcase.common.cancel"), () -> {}))));
		card.stretch();
		sections.add(section(tr("showcase.buttons.images"),
				row(Image.create(new Uri("DATA", "mireC.png")).imageSize(160, 120),
						Icon.create("home").iconSize(32), Icon.create("alert").iconSize(32).tint(Color.ORANGE))));
		sections.add(section(tr("showcase.buttons.styles"),
				Label.title("Label.title"),
				Label.heading("Label.heading"),
				new Label(tr("showcase.buttons.body")),
				Label.muted("Label.muted"),
				card));
	}

	private static Widget variants(final boolean disabled) {
		final String suffix = disabled ? " (" + tr("showcase.buttons.off") + ")" : "";
		return row(variant(tr("showcase.buttons.default") + suffix, ButtonVariant.DEFAULT, disabled),
				variant(tr("showcase.buttons.primary") + suffix, ButtonVariant.PRIMARY, disabled),
				variant(tr("showcase.buttons.secondary") + suffix, ButtonVariant.SECONDARY, disabled),
				variant(tr("showcase.buttons.flat") + suffix, ButtonVariant.FLAT, disabled),
				variant(tr("showcase.buttons.danger") + suffix, ButtonVariant.DANGER, disabled));
	}

	private static Button variant(final String text, final ButtonVariant variant, final boolean disabled) {
		final Button button = Button.create(text, () -> info(tr("showcase.buttons.clicked"), text)).variant(variant);
		button.setDisabled(disabled);
		return button;
	}

	/** An icon button of its own size: a click shows a toast, the mouse at rest a tooltip. */
	private static Button iconButton(final String icon, final String tip) {
		final Button button = Button.icon(icon, () -> info(tr("showcase.buttons.clicked"), icon)).tooltip(tip);
		return button;
	}

	/** A button that keeps its "checked" state: the look of a selected item or a toggle. */
	private static Button toggle() {
		final Button button = Button.create(tr("showcase.buttons.toggle")).checked(true);
		button.onClick(() -> button.checked(!button.isChecked()));
		return button;
	}
}
