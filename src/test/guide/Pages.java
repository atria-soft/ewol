package guide;

import java.time.Duration;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Carousel;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.TabView;
import org.atriasoft.ewol.widget.Window;

public final class Pages {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.create("Page 1");
		// a tab view: one page shown at a time; the bar is one tab stop, Left/Right move along it
		final TabView settings = TabView.create()
				.tab("General", Column.of(CheckBox.create("Show the hints").checked(true)).gap(8))
				.tab("Audio", Column.of(Label.create("Volume"), Slider.create().range(0, 100).value(80).stretch()))
				.tab("Video", Label.create("Nothing to set yet"))
				.onChange(index -> status.setText("Page " + (index + 1)));
		// the slots of the bar: a "+" right after the last tab, a gear at the far end; both are tab stops
		settings.afterTabs(Button.icon("add", () -> {
			settings.tab("New " + (settings.getTabCount() + 1), Label.create("A new page"));
			settings.select(settings.getTabCount() - 1);   // shown, its tab scrolled into view
		}).tooltip("Add a page"));
		settings.barEnd(Button.icon("settings", () -> status.setText("Settings")).tooltip("Settings"));
		// a carousel: arrows and dots; auto-play pauses under the pointer and while the focus is inside
		final Carousel tips = Carousel.create()
				.slide(Label.create("Tip: Ctrl+Tab goes to the next tab"))
				.slide(Label.create("Tip: the dots jump to a slide"))
				.slide(Label.create("Tip: the arrow keys move a focused carousel"))
				.wrap(true)
				.autoPlay(Duration.ofSeconds(5));
		return Window.create("Pages").size(560, 400)
				.content(Column.of(settings.grow(), status, tips).gap(12).padding(12));
	}
}
