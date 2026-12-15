package sample.atriasoft.ewol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Table;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.chart.Sunburst;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import sample.atriasoft.ewol.gallery.Gallery;
import sample.atriasoft.ewol.gallery.GalleryEntry;
import sample.atriasoft.ewol.gallery.GalleryFamily;
import sample.atriasoft.ewol.gallery.HeadlessGalleryDriver;
import sample.atriasoft.ewol.gallery.GallerySource;

/** The gallery: every entry builds, shows its own code, has its texts, and its layout holds. */
class GalleryTest {
	@BeforeAll
	static void setUpClass() {
		Uri.setApplication(Showcase.class, "test-ewol/");
		HeadlessUi.start();
	}

	@Test
	void entriesHaveUniqueIds() {
		final Set<String> ids = new HashSet<>();
		for (final GalleryEntry entry : Gallery.entries()) {
			assertTrue(ids.add(entry.id()), "duplicate id " + entry.id());
		}
		assertTrue(ids.size() >= 80, "the gallery has " + ids.size() + " entries");
	}

	@Test
	void everyMarkerHasAnEntryAndEveryEntryHasItsMarker() {
		final Set<String> entryIds = new HashSet<>();
		for (final GalleryEntry entry : Gallery.entries()) {
			entryIds.add(entry.id());
		}
		final Set<String> markers = new HashSet<>();
		for (final Class<?> source : Gallery.sources()) {
			markers.addAll(GallerySource.markers(source));
		}
		assertEquals(entryIds, markers);
	}

	@Test
	void everyMarkerIsClosed() {
		for (final Class<?> source : Gallery.sources()) {
			assertTrue(GallerySource.available(source), "no source file for " + source.getName());
			assertEquals(GallerySource.markers(source).size(), GallerySource.endCount(source),
					"gallery:begin and gallery:end differ in " + source.getName());
		}
	}

	@Test
	void aMarkerWithoutEndIsAnError() {
		final List<String> file = List.of("class A {", "\t// gallery:begin open", "\tint a;", "}");
		assertThrows(IllegalStateException.class, () -> GallerySource.snippet(file, "open"));
		final List<String> closed = List.of("class A {", "\t// gallery:begin shut", "\tint a;", "\t// gallery:end", "}");
		assertEquals("int a;\n", GallerySource.snippet(closed, "shut"));
	}

	@Test
	void aMissingSourceGivesNoCodeAndNoMarker() {
		final String code = GallerySource.snippet(String.class, "any");
		assertEquals("", code);
		assertTrue(GallerySource.markers(String.class).isEmpty());
	}

	@Test
	void everyEntryShowsItsCode() {
		for (final GalleryEntry entry : Gallery.entries()) {
			final String code = entry.code();
			assertNotNull(code, entry.id());
			assertFalse(code.isBlank(), "no code for " + entry.id());
			assertFalse(code.contains("gallery:"), "a marker in the code of " + entry.id());
			final int lines = code.split("\n").length;
			assertTrue(lines >= 1 && lines <= 40, entry.id() + " has " + lines + " lines");
		}
	}

	@Test
	void everyEntryHasItsTextsInBothLanguages() throws IOException {
		for (final String language : List.of("EN", "FR")) {
			final Map<String, String> texts = texts(language);
			for (final GalleryFamily family : GalleryFamily.values()) {
				assertTrue(texts.containsKey(family.titleKey()), language + ": " + family.titleKey());
			}
			for (final GalleryEntry entry : Gallery.entries()) {
				assertTrue(texts.containsKey(entry.titleKey()), language + ": " + entry.titleKey());
				assertTrue(texts.containsKey(entry.descriptionKey()), language + ": " + entry.descriptionKey());
				assertFalse(texts.get(entry.titleKey()).isBlank(), language + ": " + entry.titleKey());
				assertFalse(texts.get(entry.descriptionKey()).isBlank(), language + ": " + entry.descriptionKey());
			}
			assertTrue(texts.containsKey("showcase.page.gallery"), language);
			assertTrue(texts.containsKey("showcase.gallery.search"), language);
			assertTrue(texts.containsKey("showcase.gallery.help.1"), language);
			assertTrue(texts.containsKey("showcase.gallery.none"), language);
			assertTrue(texts.containsKey("showcase.gallery.nosource"), language);
			assertTrue(texts.containsKey("showcase.gallery.error"), language);
		}
	}

	@Test
	void everyEntryBuildsAndLaysOut() {
		for (final GalleryEntry entry : Gallery.entries()) {
			final HeadlessUi ui = HeadlessUi.showUnchecked(Window.create(entry.id()).size(900, 700)
					.content(Column.of(entry.build()).padding(12)));
			ui.frame();
			final String problems = ui.dumpProblems();
			assertTrue(problems.endsWith("0 problems"), entry.id() + ":\n" + problems);
			ui.checkLayout();
		}
	}

	@Test
	void thePageShowsEveryEntryWithoutProblem() {
		Showcase.addTranslations();
		final ShowcaseGalleryPage page = new ShowcaseGalleryPage();
		page.bind("gallery");
		final HeadlessUi ui = HeadlessUi.showUnchecked(Window.create("Gallery").size(1280, 900)
				.content(ScrollView.create().content(page.create(Label.create("tools"))).showHorizontal(false)));
		for (final GalleryEntry entry : page.entries()) {
			page.select(entry.id());
			ui.frame();
			final String problems = ui.dumpProblems();
			assertTrue(problems.endsWith("0 problems"), entry.id() + " in the page:\n" + problems);
		}
	}

	@Test
	void everyScenarioFindsItsWidgets() {
		int played = 0;
		for (final GalleryEntry entry : Gallery.entries()) {
			if (entry.scenario() == null) {
				continue;
			}
			final HeadlessUi ui = HeadlessUi.showUnchecked(Window.create(entry.id())
					.size(entry.width() + 48, entry.height() + 48).content(Column.of(entry.build()).padding(24)));
			try {
				entry.scenario().play(new HeadlessGalleryDriver(ui));
			} catch (final AssertionError | RuntimeException ex) {
				throw new AssertionError("the scenario of " + entry.id() + " failed: " + ex.getMessage(), ex);
			}
			played++;
		}
		assertTrue(played >= 10, "the gallery has " + played + " scenarios");
	}

	@Test
	void theTableEditScenarioEditsANameFirst() {
		final GalleryEntry entry = Gallery.entries().stream().filter(item -> "tableedit".equals(item.id())).findFirst()
				.orElseThrow();
		final HeadlessUi ui = HeadlessUi.showUnchecked(Window.create(entry.id())
				.size(entry.width() + 48, entry.height() + 48).content(Column.of(entry.build()).padding(24)));
		final List<Integer> columns = new ArrayList<>();
		final Table<?> table = ui.find(Table.class);
		table.onCellEdit(edit -> columns.add(edit.column()));
		entry.scenario().play(new HeadlessGalleryDriver(ui));
		assertFalse(columns.isEmpty(), "the scenario edits cells");
		assertEquals(0, columns.get(0), "its first edit is a name, not a toggle of Done: " + columns);
		assertFalse(columns.contains(1), "nothing toggles Done: " + columns);
	}

	@Test
	void theSunburstScenarioEndsOnAZoomedRing() {
		final GalleryEntry entry = Gallery.entries().stream().filter(item -> "sunburst".equals(item.id())).findFirst()
				.orElseThrow();
		final HeadlessUi ui = HeadlessUi.showUnchecked(Window.create(entry.id())
				.size(entry.width() + 48, entry.height() + 48).content(Column.of(entry.build()).padding(24)));
		final Sunburst chart = ui.find(Sunburst.class);
		assertSame(chart.getRoot(), chart.getCenter(), "the chart starts on its root");
		entry.scenario().play(new HeadlessGalleryDriver(ui));
		assertNotNull(chart.getCenter());
		assertNotSame(chart.getRoot(), chart.getCenter(), "the film ends on a zoomed ring, not on the root view");
	}

	@Test
	void everyEntryBuildsAWidgetEachTime() {
		for (final GalleryEntry entry : Gallery.entries()) {
			final Widget first = entry.build();
			final Widget second = entry.build();
			assertNotNull(first, entry.id());
			assertTrue(first != second, entry.id() + " builds the same widget twice");
		}
	}

	private static Map<String, String> texts(final String language) throws IOException {
		final String path = "/test-ewol/translate/showcase/gallery/" + language + ".json";
		try (InputStream input = GalleryTest.class.getResourceAsStream(path)) {
			assertNotNull(input, path);
			return new ObjectMapper().readValue(input, new TypeReference<Map<String, String>>() {
			});
		}
	}
}
