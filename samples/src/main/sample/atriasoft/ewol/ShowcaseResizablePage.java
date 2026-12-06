package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Resizable;
import org.atriasoft.ewol.widget.Resizable.Edge;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.Widget;

/**
 * Boxes the user resizes: the default grip (right and bottom), every edge with a minimum and a maximum, one edge with a
 * band and no grip, and a split pane whose bar takes the keys.
 */
final class ShowcaseResizablePage extends ShowcasePage {
	@Override
	String titleKey() {
		return "showcase.page.resizable";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("resizable", 7);
	}

	@Override
	void fill(final List<Widget> sections) {
		// the default: the right and bottom edges, the corner between them
		final Label plainSize = Label.muted(tr("showcase.resizable.size", 300, 140));
		final Resizable plain = Resizable.of(Box.panel(Label.create(tr("showcase.resizable.plain")))).width(300).height(140)
				.minSize(160, 80).onResize(resize -> plainSize
						.setText(tr("showcase.resizable.size", Math.round(resize.width()), Math.round(resize.height()))));
		sections.add(section(tr("showcase.resizable.default"), row(plain), plainSize));
		// every edge, between a minimum and a maximum
		final Label limitedSize = Label.muted(tr("showcase.resizable.size", 280, 160));
		final Resizable limited = Resizable.of(Box.panel(Label.create(tr("showcase.resizable.limits")))).width(280).height(160)
				.edges(Edge.LEFT, Edge.RIGHT, Edge.TOP, Edge.BOTTOM).minSize(200, 100).maxSize(420, 240)
				.onResize(resize -> limitedSize
						.setText(tr("showcase.resizable.size", Math.round(resize.width()), Math.round(resize.height()))));
		sections.add(section(tr("showcase.resizable.edges"), row(limited), limitedSize));
		// one edge, no grip drawn: the band is there, the cursor says so
		final Resizable quiet = Resizable.of(Box.panel(Label.create(tr("showcase.resizable.quiet")))).width(240).height(80)
				.edges(Edge.RIGHT).gripVisible(false).minWidth(120).maxWidth(520);
		sections.add(section(tr("showcase.resizable.invisible"), row(quiet)));
		// the bar of a split pane: Tab, then the arrows
		final SplitPane split = SplitPane.horizontal().first(Box.panel(Label.create(tr("showcase.resizable.first"))))
				.second(Box.panel(Label.create(tr("showcase.resizable.second"))));
		split.minHeight(100);
		split.minWidth(420);
		sections.add(section(tr("showcase.resizable.split"), split));
	}
}
