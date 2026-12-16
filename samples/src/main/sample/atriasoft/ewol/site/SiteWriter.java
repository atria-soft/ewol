package sample.atriasoft.ewol.site;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.widget.code.CodeLanguage;
import org.atriasoft.ewol.widget.code.CodeLanguages;
import org.atriasoft.ewol.widget.code.CodeToken;
import org.atriasoft.ewol.widget.code.TokenKind;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import sample.atriasoft.ewol.gallery.GalleryEntry;
import sample.atriasoft.ewol.gallery.GalleryFamily;

/**
 * Writes the pages of the site from the pictures {@link SiteCapture} made: {@code index.html} (the components),
 * {@code concepts.html}, {@code ai.html} and {@code examples.html}, which share one header and footer
 * ({@code layout.html}), with their data inside so that they open from a file, then {@code style.css},
 * {@code site.js} and {@code site.json}.
 * Self-contained: no CDN, no framework. A picture that does not exist is left out of the page, so a partial capture (one
 * entry, one theme) and a run with no capture at all ({@code --page-only}) leave pages that work with what the folder
 * holds.
 */
final class SiteWriter {
	private static final String RESOURCES = "/site/";
	private static final String CONCEPTS_CSS = "concepts.css";
	private static final Pattern KEY = Pattern.compile("\\{\\{([A-Z_]+)\\}\\}");
	private static final String HELLO = """
			public static void main(final String[] args) {
				Ewol.run(args, app -> app.show(Window.create("Hello").size(400, 200).content(
						Column.of(Label.create("Hello, world!"), Button.primary("Quit", () -> Ewol.getContext().exit(0)))
								.gap(8).padding(12))));
			}
			""";

	private SiteWriter() {
	}

	/**
	 * A page of the site: its tab, its text, and what the shared layout needs.
	 * @param fragments the folder of the resources whose {@code NN-name.html} fragments are joined into the page (see
	 *        {@link SiteConcepts}), or null for a page that builds its content from its data
	 */
	private record Page(String file, String id, String tab, String title, String description, String body,
			String searchLabel, String sideLabel, String fragments) {
	}

	private static final List<Page> PAGES = List.of(
			new Page("index.html", "components", "Components", "ewol: a widget toolkit for Java",
					"Every component of ewol, a widget toolkit for Java desktop applications drawn on the GPU (Vulkan or OpenGL), in two themes, with the code that builds it.",
					"components.html", "Search a component", "Families", null),
			new Page("concepts.html", "concepts", "Concepts", "ewol: how it works",
					"How ewol works: the layers, the frame, the widget tree and its layout, the events, the themes, with diagrams.",
					"concepts.html", null, "Concepts", "site/concepts/"),
			new Page("ai.html", "ai", "AI", "ewol: building an interface with an AI",
					"Why an AI writes ewol interfaces right on the first try, how it checks them without a screen, and how to set up a project for it.",
					"ai.html", null, "With an AI", "site/ai/"),
			new Page("examples.html", "examples", "Examples", "ewol: examples of the guide",
					"The code examples of the ewol guide, compiled and run by its tests: copy them.",
					"examples.html", "Search an example", "Guide sections", null));

	/**
	 * Write the pages.
	 * @param out the folder of the site (its {@code img} folder holds the pictures)
	 * @param entries the entries of the gallery, in the order of the page
	 * @param themes the themes of the pictures, in the order of the switch
	 * @param repo the root of the ewol repository: its {@code doc/GUIDE.md} and {@code src/test/guide} give the examples
	 * @param ref the git reference (a branch or a tag) the links to the docs of the repository point to
	 * @throws IOException when a file can not be read or written
	 */
	static void write(final Path out, final List<GalleryEntry> entries, final List<String> themes, final Path repo,
			final String ref) throws IOException {
		final Map<String, Object> site = new LinkedHashMap<>();
		site.put("title", "ewol");
		site.put("version", System.getProperty("site.version", "unknown"));
		site.put("generated", LocalDate.now().toString());
		site.put("themes", themes);
		final List<Map<String, Object>> families = new ArrayList<>();
		for (final GalleryFamily family : GalleryFamily.values()) {
			final Map<String, Object> item = new LinkedHashMap<>();
			item.put("id", family.name().toLowerCase(Locale.ROOT));
			item.put("title", ETranslate.tr(family.titleKey()));
			families.add(item);
		}
		site.put("families", families);
		final CodeLanguage java = CodeLanguages.get("java");
		final List<Map<String, Object>> list = new ArrayList<>();
		for (final GalleryEntry entry : entries) {
			final Map<String, Object> item = new LinkedHashMap<>();
			item.put("id", entry.id());
			item.put("family", entry.family().name().toLowerCase(Locale.ROOT));
			item.put("title", ETranslate.tr(entry.titleKey()));
			item.put("description", ETranslate.tr(entry.descriptionKey()));
			final String code = entry.code();
			item.put("code", code);
			item.put("codeHtml", highlight(java, code));
			final Map<String, Object> images = new LinkedHashMap<>();
			for (final String theme : themes) {
				final Path png = out.resolve("img").resolve(entry.id() + "-" + theme + ".png");
				if (!Files.isRegularFile(png)) {
					continue;
				}
				final BufferedImage image = ImageIO.read(png.toFile());
				final Map<String, Object> shot = new LinkedHashMap<>();
				shot.put("png", "img/" + png.getFileName());
				shot.put("width", image.getWidth());
				shot.put("height", image.getHeight());
				final Path gif = out.resolve("img").resolve(entry.id() + "-" + theme + ".gif");
				if (entry.scenario() != null && Files.isRegularFile(gif)) {
					shot.put("gif", "img/" + gif.getFileName());
				}
				images.put(theme, shot);
			}
			item.put("images", images);
			list.add(item);
		}
		site.put("entries", list);

		final List<Map<String, Object>> examples = new ArrayList<>();
		for (final GuideExamples.GuideExample example : GuideExamples.read(repo)) {
			final Map<String, Object> item = new LinkedHashMap<>();
			item.put("id", example.file().replace(".java", ""));
			item.put("file", example.file());
			item.put("title", example.title());
			item.put("section", example.section());
			item.put("sectionId", example.sectionId());
			item.put("url", guideUrl(ref) + "#" + example.anchor());
			item.put("codeHtml", highlight(java, example.code()));
			item.put("text", example.code());
			examples.add(item);
		}
		final Map<String, Object> examplesData = new LinkedHashMap<>();
		examplesData.put("version", site.get("version"));
		examplesData.put("generated", site.get("generated"));
		examplesData.put("themes", themes);
		examplesData.put("examples", examples);
		requireUnique("index.html",
				Stream.concat(families.stream(), list.stream()).map(item -> String.valueOf(item.get("id"))).toList());
		final List<String> exampleAnchors = new ArrayList<>();
		final Set<String> sectionAnchors = new LinkedHashSet<>();
		for (final Map<String, Object> item : examples) {
			exampleAnchors.add(String.valueOf(item.get("id")));
			sectionAnchors.add("s-" + item.get("sectionId"));
		}
		exampleAnchors.addAll(sectionAnchors);
		requireUnique("examples.html", exampleAnchors);

		final ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
		final Map<String, Object> all = new LinkedHashMap<>(site);
		all.put("guideExamples", examples.stream().map(item -> {
			final Map<String, Object> copy = new LinkedHashMap<>(item);
			copy.remove("codeHtml");
			return copy;
		}).toList());
		Files.writeString(out.resolve("site.json"), mapper.writeValueAsString(all) + "\n", StandardCharsets.UTF_8);

		final Map<String, List<SiteConcepts.Concept>> fragments = new LinkedHashMap<>();
		for (final Page page : PAGES) {
			if (page.fragments() != null) {
				final List<SiteConcepts.Concept> sections = SiteConcepts.load(java, page.fragments());
				requireUnique(page.file(), sections.stream().map(SiteConcepts.Concept::id).toList());
				fragments.put(page.id(), sections);
			}
		}
		final Map<String, String> colors = new LinkedHashMap<>();
		for (final String theme : themes) {
			colors.put(theme, background(out, entries, theme));
		}
		final Map<String, String> shared = new LinkedHashMap<>();
		shared.put("REF", ref);
		shared.put("VERSION", String.valueOf(site.get("version")));
		shared.put("GENERATED", String.valueOf(site.get("generated")));
		shared.put("THEMES_JSON", inline(themes));
		shared.put("THEME_BUTTONS", themeButtons(themes));
		final boolean conceptCss = resourceExists(CONCEPTS_CSS);
		for (final Page page : PAGES) {
			final Map<String, String> values = new LinkedHashMap<>(shared);
			values.put("HELLO", highlight(java, HELLO));
			values.put("PAGE", page.id());
			values.put("TITLE", page.title());
			values.put("DESCRIPTION", page.description());
			values.put("TABS", tabs(page));
			values.put("SEARCH", page.searchLabel() == null ? ""
					: "\t\t<input id=\"search\" type=\"search\" placeholder=\"" + page.searchLabel() + "\" aria-label=\""
							+ page.searchLabel() + "\" autocomplete=\"off\">");
			values.put("SIDE_LABEL", page.sideLabel());
			values.put("EXTRA_CSS", page.fragments() != null && conceptCss
					? "<link rel=\"stylesheet\" href=\"" + CONCEPTS_CSS + "\">" : "");
			String side = "";
			String data = "{}";
			if (page.id().equals("components")) {
				data = inline(site);
			} else if (page.id().equals("examples")) {
				data = inline(examplesData);
			} else {
				final List<SiteConcepts.Concept> concepts = fragments.get(page.id());
				final StringBuilder sections = new StringBuilder();
				final StringBuilder menu = new StringBuilder();
				for (final SiteConcepts.Concept concept : concepts) {
					// a fragment may link to the docs at the version of the site: {{REF}}
					sections.append(render(concept.html().strip(), shared)).append('\n');
					menu.append("<a href=\"#").append(concept.id()).append("\"><span>").append(concept.title())
							.append("</span></a>");
				}
				side = menu.toString();
				values.put("SECTIONS", concepts.isEmpty() ? "\t\t<p class=\"none\">Nothing here yet.</p>"
						: sections.toString());
			}
			values.put("SIDE", side);
			values.put("DATA", data);
			values.put("MAIN", render(resource(page.body()), values));
			Files.writeString(out.resolve(page.file()), render(resource("layout.html"), values), StandardCharsets.UTF_8);
		}
		final Map<String, String> bg = new LinkedHashMap<>();
		for (final String theme : themes) {
			bg.put("BG_" + theme.toUpperCase(Locale.ROOT), colors.get(theme));
		}
		Files.writeString(out.resolve("style.css"), render(resource("style.css"), bg), StandardCharsets.UTF_8);
		Files.writeString(out.resolve("site.js"), resource("site.js"), StandardCharsets.UTF_8);
		if (conceptCss) {
			Files.writeString(out.resolve(CONCEPTS_CSS), resource(CONCEPTS_CSS), StandardCharsets.UTF_8);
		}
		System.out.println("site: pages written in " + out + " (" + list.size() + " entries, " + examples.size()
				+ " examples, " + fragments.get("concepts").size() + " concepts, " + fragments.get("ai").size()
				+ " sections about AI)");
	}

	/**
	 * The anchors of a page (its sections, its cards) are unique, or a link of the side menu or of a card goes to the
	 * wrong place without a word.
	 * @param page the file of the page, for the message
	 * @param ids its anchors
	 * @throws IOException when two are the same
	 */
	private static void requireUnique(final String page, final List<String> ids) throws IOException {
		final Set<String> seen = new HashSet<>();
		for (final String id : ids) {
			if (!seen.add(id)) {
				throw new IOException("two anchors of " + page + " are '" + id + "': rename one");
			}
		}
	}

	private static String guideUrl(final String ref) {
		return "https://github.com/atria-soft/ewol/blob/" + ref + "/doc/GUIDE.md";
	}

	/** The tabs of the header: a link each, the one of the page marked. */
	private static String tabs(final Page current) {
		final StringBuilder html = new StringBuilder();
		for (final Page page : PAGES) {
			html.append("\t\t<a href=\"").append(page.file()).append('"');
			if (page == current) {
				html.append(" aria-current=\"page\"");
			}
			html.append('>').append(page.tab()).append("</a>\n");
		}
		return html.toString().stripTrailing();
	}

	private static String themeButtons(final List<String> themes) {
		final StringBuilder html = new StringBuilder();
		for (final String theme : themes) {
			html.append("\t\t\t<button type=\"button\" data-theme-button=\"").append(theme).append("\">")
					.append(Character.toUpperCase(theme.charAt(0))).append(theme.substring(1)).append("</button>\n");
		}
		return html.toString().stripTrailing();
	}

	/** JSON for the inside of a script element: the only sequence that ends it is </, written as <\/ (a valid escape in JSON). */
	private static String inline(final Object value) throws IOException {
		return new ObjectMapper().writeValueAsString(value).replace("</", "<\\/");
	}

	/** The template with each {@code {{KEY}}} replaced, in one pass (what a value holds is never read as a key). */
	private static String render(final String template, final Map<String, String> values) {
		final Matcher matcher = KEY.matcher(template);
		final StringBuilder out = new StringBuilder();
		while (matcher.find()) {
			final String value = values.get(matcher.group(1));
			matcher.appendReplacement(out, Matcher.quoteReplacement(value == null ? matcher.group() : value));
		}
		matcher.appendTail(out);
		return out.toString();
	}

	private static boolean resourceExists(final String name) {
		return SiteWriter.class.getResource(RESOURCES + name) != null;
	}

	/** The color the pictures of a theme have around them: the corner of the first picture, as {@code #rrggbb}. */
	private static String background(final Path out, final List<GalleryEntry> entries, final String theme)
			throws IOException {
		for (final GalleryEntry entry : entries) {
			final Path png = out.resolve("img").resolve(entry.id() + "-" + theme + ".png");
			if (Files.isRegularFile(png)) {
				final int rgb = ImageIO.read(png.toFile()).getRGB(0, 0) & 0xFFFFFF;
				return String.format(Locale.ROOT, "#%06x", rgb);
			}
		}
		return theme.equals("dark") ? "#111827" : "#f3f4f6";
	}

	private static String resource(final String name) throws IOException {
		try (InputStream input = SiteWriter.class.getResourceAsStream(RESOURCES + name)) {
			if (input == null) {
				throw new IOException("the resource " + RESOURCES + name + " is not on the class path");
			}
			return new String(input.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	/** The code as HTML: each token ewol's own highlighter finds is a {@code span} of its kind. */
	static String highlight(final CodeLanguage language, final String code) {
		final StringBuilder html = new StringBuilder();
		final List<List<CodeToken>> lines = language.tokenize(code.stripTrailing());
		final String[] texts = code.stripTrailing().split("\n", -1);
		for (int row = 0; row < texts.length; row++) {
			final String line = texts[row].endsWith("\r") ? texts[row].substring(0, texts[row].length() - 1) : texts[row];
			int at = 0;
			for (final CodeToken token : lines.get(row)) {
				if (token.start() > at) {
					html.append(escape(line.substring(at, token.start())));
				}
				if (token.kind() == TokenKind.PLAIN) {
					html.append(escape(line.substring(token.start(), token.end())));
				} else {
					html.append("<span class=\"tk-").append(token.kind().name().toLowerCase(Locale.ROOT)).append("\">")
							.append(escape(line.substring(token.start(), token.end()))).append("</span>");
				}
				at = token.end();
			}
			if (at < line.length()) {
				html.append(escape(line.substring(at)));
			}
			if (row < texts.length - 1) {
				html.append('\n');
			}
		}
		return html.toString();
	}

	private static String escape(final String text) {
		return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
