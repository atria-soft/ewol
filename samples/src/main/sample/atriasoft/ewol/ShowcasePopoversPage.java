package sample.atriasoft.ewol;

import java.time.Duration;
import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.meta.PopoverPosition;
import org.atriasoft.ewol.widget.meta.PopoverTrigger;
import org.atriasoft.ewol.widget.notification.NotificationManager;

/** Tooltips, popovers and toasts; a timer and a load on another thread (Ewol.every, Ewol.runLater). */
final class ShowcasePopoversPage extends ShowcasePage {
	/** The timer of the page while it is shown. */
	private Subscription timer = null;

	@Override
	String titleKey() {
		return "showcase.page.popovers";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("popovers", 7);
	}

	@Override
	void fill(final List<Widget> sections) {
		final Button disabled = Button.create(tr("showcase.popovers.disabled")).tooltip(tr("showcase.popovers.never"));
		disabled.setDisabled(true);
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
						.popoverContent(() -> Column.of(Label.heading(tr("showcase.popovers.hover.title")),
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
						Button.create(tr("showcase.popovers.dismiss"), () -> notifications().closeAll()))));

		// A timer of the UI thread, stopped when the page goes (leave), and a load on a thread of its own that hands
		// its result over with Ewol.runLater.
		final Label shown = new Label(tr("showcase.popovers.shown", 0));
		final long start = System.nanoTime();
		this.timer = Ewol.every(Duration.ofSeconds(1),
				() -> shown.setText(tr("showcase.popovers.shown", (System.nanoTime() - start) / 1_000_000_000L)));
		final Label loadStatus = Label.muted(tr("showcase.popovers.load.none"));
		final Button load = Button.create(tr("showcase.popovers.load"), () -> {
			loadStatus.setText(tr("showcase.popovers.load.running"));
			final Thread loader = new Thread(() -> {
				// the slow work, on this thread: no widget here
				final int count = slowCount();
				Ewol.runLater(() -> loadStatus.setText(tr("showcase.popovers.load.done", count)));
			}, "showcase-loader");
			loader.setDaemon(true);
			loader.start();
		});
		sections.add(section(tr("showcase.popovers.threads"), shown, row(load, loadStatus)));
	}

	@Override
	void leave() {
		if (this.timer != null) {
			this.timer.unsubscribe();
			this.timer = null;
		}
	}

	/** What a loader does: something slow (a second and a half), off the UI thread. */
	private static int slowCount() {
		try {
			Thread.sleep(1500);
		} catch (final InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
		return 1234;
	}

	private static NotificationManager notifications() {
		return windows().notifications();
	}

	/** A button that opens, on a click, a popover of its own on the side asked. */
	private static Button popoverButton(final String text, final PopoverPosition position) {
		final Button button = Button.create(text);
		button.onClick(() -> Popover.create()
				.content(Column.of(Label.heading(text), Label.muted(tr("showcase.popovers.click.text"))).gap(4))
				.anchor(button.getOrigin(), button.getSize())
				.position(position)
				.show());
		return button;
	}
}
