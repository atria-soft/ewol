package sample.atriasoft.ewol;

import java.time.Duration;
import java.util.List;

import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Carousel;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.TabPlacement;
import org.atriasoft.ewol.widget.TabView;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.meta.PopoverPosition;

/**
 * Pages shown one at a time: a tab view (top and bottom bars, a disabled tab, many tabs, a "+" and a gear in the bar,
 * a bar at a side, icon tabs, closable tabs) and a carousel.
 */
final class ShowcasePagesPage extends ShowcasePage {
	@Override
	void fill(final List<Widget> sections) {
		final Label chosen = Label.muted(tr("showcase.pages.events.none"));
		final TabView settings = TabView.create()
				.tab("_T{showcase.pages.tab.general}", stack(CheckBox.create(tr("showcase.pages.hints")).checked(true),
						CheckBox.create(tr("showcase.pages.autosave"))))
				.tab("_T{showcase.pages.tab.audio}", stack(new Label(tr("showcase.pages.volume")),
						Slider.create().range(0, 100).value(80).stretch()))
				.tab("_T{showcase.pages.tab.video}", new Label(tr("showcase.pages.video")))
				.tab("_T{showcase.pages.tab.network}", new Label(tr("showcase.pages.network")))
				.tabDisabled(3, true)
				.onChange(index -> chosen.setText(tr("showcase.pages.events.tab", index + 1)));
		settings.minSize(460, 0);
		final TabView many = TabView.create().tabsAtBottom(true);
		for (int iii = 1; iii <= 30; iii++) {
			many.tab(tr("showcase.pages.chapter", iii), new Label(tr("showcase.pages.chapter.text", iii)));
		}
		// a "+" after the last tab adds a chapter and shows it (its tab scrolls into view); a gear at the end of the bar
		final Button add = Button.icon("add").tooltip(tr("showcase.pages.add"));
		add.onClick(() -> {
			final int number = many.getTabCount() + 1;
			many.tab(tr("showcase.pages.chapter", number), new Label(tr("showcase.pages.chapter.text", number)));
			many.select(many.getTabCount() - 1);
		});
		final Button gear = Button.icon("settings").tooltip(tr("showcase.pages.settings"));
		gear.onClick(() -> Popover.create()
				.content(CheckBox.create(tr("showcase.pages.bottom")).checked(many.isTabsAtBottom())
						.onChange(many::setTabsAtBottom))
				.anchor(gear.getOrigin(), gear.getSize())
				.position(PopoverPosition.AUTO)
				.show());
		many.afterTabs(add).barEnd(gear);
		many.minSize(460, 0);
		sections.add(section(tr("showcase.pages.tabs"), settings, chosen, many));
		sections.add(sideSection());
		sections.add(iconSection());
		sections.add(closableSection());

		final Label slideEvents = Label.muted(tr("showcase.pages.events.none"));
		final Carousel carousel = Carousel.create()
				.slide(card("showcase.pages.slide.1"))
				.slide(card("showcase.pages.slide.2"))
				.slide(card("showcase.pages.slide.3"))
				.slide(card("showcase.pages.slide.4"))
				.wrap(true)
				.autoPlay(Duration.ofSeconds(4))
				.onChange(index -> slideEvents.setText(tr("showcase.pages.events.slide", index + 1)));
		carousel.minSize(460, 0);
		sections.add(section(tr("showcase.pages.carousel"), carousel, slideEvents));
	}

	/** A bar at the left, which a switch moves to the right; the long text of a tab is cut and shown in its tooltip. */
	private static Widget sideSection() {
		final TabView side = TabView.create().tabsAt(TabPlacement.LEFT)
				.tab("_T{showcase.pages.tab.general}", new Label(tr("showcase.pages.side.general")))
				.tab("_T{showcase.pages.tab.audio}", new Label(tr("showcase.pages.side.audio")))
				.tab(tr("showcase.pages.side.long"), new Label(tr("showcase.pages.side.long.text")))
				.tab("_T{showcase.pages.tab.video}", new Label(tr("showcase.pages.video")));
		for (int iii = 1; iii <= 6; iii++) {
			side.tab(tr("showcase.pages.chapter", iii), new Label(tr("showcase.pages.chapter.text", iii)));
		}
		side.afterTabs(Button.icon("add").tooltip(tr("showcase.pages.add")));
		side.minSize(460, 180);
		final CheckBox right = CheckBox.create(tr("showcase.pages.side.right"));
		right.onChange(checked -> side.setTabPlacement(checked ? TabPlacement.RIGHT : TabPlacement.LEFT));
		return section(tr("showcase.pages.side"), right, side);
	}

	/** Tabs with an icon, and tabs with an icon alone (the text is their tooltip). */
	private static Widget iconSection() {
		final TabView icons = TabView.create()
				.tab("_T{showcase.pages.tab.general}", "home", new Label(tr("showcase.pages.icons.home")))
				.tab("_T{showcase.pages.tab.audio}", "settings", new Label(tr("showcase.pages.icons.audio")))
				.iconTab("add", "_T{showcase.pages.add}", new Label(tr("showcase.pages.icons.only")));
		icons.minSize(460, 0);
		return section(tr("showcase.pages.icons"), icons);
	}

	/** Closable tabs: the cross asks, the application removes; a "+" adds a tab. */
	private static Widget closableSection() {
		final TabView files = TabView.create().closableTabs(true);
		final int[] counter = new int[] { 0 };
		for (int iii = 0; iii < 3; iii++) {
			counter[0]++;
			files.tab(tr("showcase.pages.file", counter[0]), new Label(tr("showcase.pages.file.text", counter[0])));
		}
		files.onClose(files::removeTab);
		final Button add = Button.icon("add").tooltip(tr("showcase.pages.add.file"));
		add.onClick(() -> {
			counter[0]++;
			files.tab(tr("showcase.pages.file", counter[0]), new Label(tr("showcase.pages.file.text", counter[0])));
			files.select(files.getTabCount() - 1);
		});
		files.afterTabs(add);
		files.minSize(460, 0);
		return section(tr("showcase.pages.closable"), files);
	}

	/** A slide: a card of the theme with a text. */
	private static Widget card(final String key) {
		final Box card = Box.panel(Label.title(tr(key)));
		card.minSize(360, 120);
		return card;
	}
}
