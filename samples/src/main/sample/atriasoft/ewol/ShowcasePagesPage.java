package sample.atriasoft.ewol;

import java.time.Duration;
import java.util.List;

import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Carousel;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.TabView;
import org.atriasoft.ewol.widget.Widget;

/** Pages shown one at a time: a tab view (top and bottom bars, a disabled tab, many tabs) and a carousel. */
final class ShowcasePagesPage extends ShowcasePage {
	@Override
	String titleKey() {
		return "showcase.page.pages";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("pages", 4);
	}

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
		for (int iii = 1; iii <= 14; iii++) {
			many.tab(tr("showcase.pages.chapter", iii), new Label(tr("showcase.pages.chapter.text", iii)));
		}
		many.minSize(460, 0);
		sections.add(section(tr("showcase.pages.tabs"), settings, chosen, many));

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

	/** A slide: a card of the theme with a text. */
	private static Widget card(final String key) {
		final Box card = Box.panel(Label.title(tr(key)));
		card.minSize(360, 120);
		return card;
	}
}
