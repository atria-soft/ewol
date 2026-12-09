package sample.atriasoft.ewol.site;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
 * Writes the page of the site from the pictures {@link SiteCapture} made: {@code index.html} (with its data inside, so
 * that it opens from a file), {@code style.css}, {@code site.js} and {@code site.json}. Self-contained: no CDN, no
 * framework. A picture that does not exist is left out of the page, so a partial capture (one entry, one theme) leaves
 * a page that works with what the folder holds.
 */
final class SiteWriter {
	private static final String RESOURCES = "/site/";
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
	 * Write the page.
	 * @param out the folder of the site (its {@code img} folder holds the pictures)
	 * @param entries the entries of the gallery, in the order of the page
	 * @param themes the themes of the pictures, in the order of the switch
	 * @throws IOException when a file can not be read or written
	 */
	static void write(final Path out, final List<GalleryEntry> entries, final List<String> themes) throws IOException {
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
		final ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
		Files.writeString(out.resolve("site.json"), mapper.writeValueAsString(site) + "\n", StandardCharsets.UTF_8);
		// inside a script element: the only sequence that ends it is </, written as <\/ (a valid escape in JSON)
		final String inline = new ObjectMapper().writeValueAsString(site).replace("</", "<\\/");
		final Map<String, String> colors = new LinkedHashMap<>();
		for (final String theme : themes) {
			colors.put(theme, background(out, entries, theme));
		}
		final String index = resource("index.html").replace("{{HELLO}}", highlight(java, HELLO))
				.replace("{{DATA}}", inline);
		Files.writeString(out.resolve("index.html"), index, StandardCharsets.UTF_8);
		String style = resource("style.css");
		for (final String theme : themes) {
			style = style.replace("{{BG_" + theme.toUpperCase(Locale.ROOT) + "}}", colors.get(theme));
		}
		Files.writeString(out.resolve("style.css"), style, StandardCharsets.UTF_8);
		Files.writeString(out.resolve("site.js"), resource("site.js"), StandardCharsets.UTF_8);
		System.out.println("site: page written in " + out + " (" + list.size() + " entries)");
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
