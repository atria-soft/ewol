package sample.atriasoft.ewol;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.code.CodeBlock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import sample.atriasoft.ewol.gallery.Gallery;
import sample.atriasoft.ewol.gallery.GalleryEntry;
import sample.atriasoft.ewol.gallery.GalleryFamily;
import sample.atriasoft.ewol.gallery.GallerySource;

/**
 * The gallery: every component of ewol, live, beside the code that builds it. At the left a searchable list by
 * family; at the right the live widget and its source. The source is read from the file that builds the widget (see
 * {@link GallerySource}), so what is shown is what runs.
 */
final class ShowcaseGalleryPage extends ShowcasePage {
	private static final Logger LOGGER = LoggerFactory.getLogger(ShowcaseGalleryPage.class);
	/** What the window keeps for the title, the padding and the search field around the list. */
	private static final int LIST_MARGIN = 240;
	private static final int LIST_MIN_HEIGHT = 200;
	private static final int WINDOW_DEFAULT_HEIGHT = 700;

	private final List<GalleryEntry> entries = Gallery.entries();
	/** The widgets are made again by each {@link #fill}: a page is built anew each time it is shown. */
	private Column list;
	private Column detail;
	private final Map<String, Button> buttons = new HashMap<>();
	private String filter = "";
	private String selected = "";

	/** Selects an entry by its name (used by the tests and the dump); an unknown name changes nothing. */
	void select(final String id) {
		for (final GalleryEntry entry : this.entries) {
			if (entry.id().equals(id)) {
				this.selected = id;
				showEntry(entry);
				markSelected();
				return;
			}
		}
	}

	/** @return the entries of the gallery */
	List<GalleryEntry> entries() {
		return this.entries;
	}

	@Override
	void fill(final List<Widget> sections) {
		this.list = Column.create().gap(2);
		this.detail = Column.create().gap(8);
		this.buttons.clear();
		final TextField search = TextField.create().placeholder(tr("showcase.gallery.search")).text(this.filter)
				.onChange(text -> {
					this.filter = text;
					fillList();
				});
		search.stretch();
		fillList();
		// the page sits in a ScrollView of the Showcase, which gives a content no height to fill: the list takes the
		// height of the window (less what surrounds it), and scrolls by itself
		final ScrollView listScroll = new ScrollView() {
			@Override
			protected void measure() {
				super.measure();
				// the window is not yet there while the Showcase builds its first page: a default until the next layout
				final Window shown = ShowcasePage.windows();
				final float window = shown == null ? px(WINDOW_DEFAULT_HEIGHT) : shown.getSize().y();
				final float height = Math.max(px(LIST_MIN_HEIGHT), window - px(LIST_MARGIN));
				this.minSize = new Vector2f(this.minSize.x(), height);
			}
		};
		listScroll.content(this.list).showHorizontal(false).grow(1.0f);
		final Column left = Column.of(search, listScroll).gap(6);
		left.minWidth(260).grow(0.0f);
		if (this.selected.isEmpty()) {
			this.selected = this.entries.get(0).id();
		}
		select(this.selected);
		this.detail.grow(1.0f);
		sections.add(Row.of(Box.panel(left).stretch(), this.detail).gap(12).stretch());
	}

	private boolean matches(final GalleryEntry entry) {
		if (this.filter.isBlank()) {
			return true;
		}
		final String wanted = this.filter.strip().toLowerCase(Locale.ROOT);
		return entry.id().contains(wanted) || tr(entry.titleKey()).toLowerCase(Locale.ROOT).contains(wanted)
				|| tr(entry.descriptionKey()).toLowerCase(Locale.ROOT).contains(wanted);
	}

	private void fillList() {
		this.list.clear();
		this.buttons.clear();
		for (final GalleryFamily family : GalleryFamily.values()) {
			boolean titled = false;
			for (final GalleryEntry entry : this.entries) {
				if (entry.family() != family || !matches(entry)) {
					continue;
				}
				if (!titled) {
					this.list.add(Label.muted(tr(family.titleKey())));
					titled = true;
				}
				final Button button = Button.create(tr(entry.titleKey()), () -> select(entry.id()))
						.variant(entry.id().equals(this.selected) ? ButtonVariant.SECONDARY : ButtonVariant.FLAT);
				button.stretch();
				this.buttons.put(entry.id(), button);
				this.list.add(button);
			}
		}
		if (this.buttons.isEmpty()) {
			this.list.add(Label.muted(tr("showcase.gallery.none")));
		}
	}

	/** The selected entry takes the secondary look of the theme, the others stay flat. */
	private void markSelected() {
		for (final Map.Entry<String, Button> item : this.buttons.entrySet()) {
			item.getValue().variant(item.getKey().equals(this.selected) ? ButtonVariant.SECONDARY : ButtonVariant.FLAT);
		}
	}

	private void showEntry(final GalleryEntry entry) {
		this.detail.clear();
		this.detail.add(Label.heading(tr(entry.titleKey())));
		this.detail.add(Label.muted(tr(entry.descriptionKey())));
		try {
			this.detail.add(Box.panel(entry.build()).stretch());
		} catch (final Throwable ex) {
			LOGGER.error("The gallery entry {} does not build", entry.id(), ex);
			this.detail.add(Label.muted(tr("showcase.gallery.error") + " " + ex));
		}
		String code = "";
		try {
			code = entry.code();
		} catch (final Throwable ex) {
			LOGGER.error("The code of the gallery entry {} cannot be read", entry.id(), ex);
		}
		if (code.isEmpty()) {
			code = tr("showcase.gallery.nosource");
		}
		this.detail.add(CodeBlock.of(code, "java").title(entry.id() + ".java").lineNumbers(false).stretch());
	}
}
