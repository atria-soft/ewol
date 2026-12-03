package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Sizer;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.meta.PopoverPosition;
import org.atriasoft.ewol.widget.meta.PopoverTrigger;
import org.atriasoft.ewol.widget.notification.NotificationManager;

/** Tooltips, popovers and toasts. */
final class ShowcasePopoversPage extends ShowcasePage {
	@Override
	String titleKey() {
		return "showcase.page.popovers";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("popovers", 5);
	}

	@Override
	void fill(final List<Widget> sections) {
		final Button disabled = Button.create(tr("showcase.popovers.disabled")).tooltip(tr("showcase.popovers.never"));
		disabled.setPropertyDisabled(true);
		sections.add(section(tr("showcase.popovers.tooltips"),
				buttons(Button.icon("settings", () -> {}).tooltip(tr("showcase.popovers.tip.settings")),
						Button.icon("save", () -> {}).tooltip(tr("showcase.popovers.tip.save.title"),
								tr("showcase.popovers.tip.save.text")),
						Button.create(tr("showcase.popovers.tip.long"), () -> {}).tooltip(
								tr("showcase.popovers.tip.long.title"), tr("showcase.popovers.tip.long.text")),
						disabled),
				new Label(tr("showcase.popovers.tip.label")).tooltip(tr("showcase.popovers.tip.label.text"))));

		sections.add(section(tr("showcase.popovers.popovers"),
				buttons(PopoverTrigger.create(Button.create(tr("showcase.popovers.hover")))
						.popoverContent(() -> Sizer.vertical(Label.heading(tr("showcase.popovers.hover.title")),
								Label.muted(tr("showcase.popovers.hover.text"))).gap(4))
						.hoverDelay(0.2f).position(PopoverPosition.BOTTOM),
						popoverButton(tr("showcase.popovers.top"), PopoverPosition.TOP),
						popoverButton(tr("showcase.popovers.right"), PopoverPosition.RIGHT),
						popoverButton(tr("showcase.popovers.bottom"), PopoverPosition.BOTTOM),
						popoverButton(tr("showcase.popovers.left"), PopoverPosition.LEFT))));

		sections.add(section(tr("showcase.popovers.toasts"),
				buttons(Button.create(tr("showcase.popovers.info"), () -> notifications().info(
						tr("showcase.popovers.info"), tr("showcase.popovers.info.text"))),
						Button.create(tr("showcase.popovers.warning"), () -> notifications().warning(
								tr("showcase.popovers.warning"), tr("showcase.popovers.warning.text"))),
						Button.create(tr("showcase.popovers.error"), () -> notifications().error(
								tr("showcase.popovers.error"), tr("showcase.popovers.error.text"))),
						Button.create(tr("showcase.popovers.stack"), () -> {
							notifications().info("1/3", tr("showcase.popovers.info.text"));
							notifications().warning("2/3", tr("showcase.popovers.warning.text"));
							notifications().error("3/3", tr("showcase.popovers.error.text"));
						}),
						Button.create(tr("showcase.popovers.dismiss"), () -> notifications().dismissAll()))));
	}

	private static NotificationManager notifications() {
		return windows().getNotification();
	}

	/** A button that opens, on a click, a popover of its own on the side asked. */
	private static Button popoverButton(final String text, final PopoverPosition position) {
		final Button button = Button.create(text);
		button.onClick(() -> Popover.create()
				.content(Sizer.vertical(Label.heading(text), Label.muted(tr("showcase.popovers.click.text"))).gap(4))
				.anchor(button.getOrigin(), button.getSize())
				.position(position)
				.show());
		return button;
	}
}
