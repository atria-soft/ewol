package sample.atriasoft.ewol.site;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The examples of the guide: each {@code <!-- example: File.java -->} marker of {@code doc/GUIDE.md} is followed by a
 * java block that is {@code src/test/guide/File.java} word for word ({@code GuideExamplesTest} compiles and runs it), so
 * the code is read from the file and the guide only gives the order and the heading the example belongs to.
 */
final class GuideExamples {
	private static final Pattern MARKER = Pattern.compile("<!-- example: ([A-Za-z0-9_]+\\.java) -->");
	private static final Pattern HEADING = Pattern.compile("^(#{1,6})\\s+(.*?)\\s*#*\\s*$");
	private static final Pattern LINK = Pattern.compile("\\[([^\\]]*)\\]\\([^)]*\\)");

	private GuideExamples() {
	}

	/**
	 * One example of the guide.
	 * @param file the file of {@code src/test/guide}
	 * @param title the title of the nearest heading above the marker (the subsection, else the section)
	 * @param anchor the GitHub slug of that heading
	 * @param section the title of the section ({@code ##}) the example is in
	 * @param sectionId the GitHub slug of that section
	 * @param code the source of the example
	 */
	record GuideExample(String file, String title, String anchor, String section, String sectionId, String code) {
	}

	/**
	 * Read the examples in the order of the guide.
	 * @param repo the root of the ewol repository
	 * @return the examples
	 * @throws IOException when the guide or an example file can not be read
	 */
	static List<GuideExample> read(final Path repo) throws IOException {
		final Path guide = repo.resolve("doc").resolve("GUIDE.md");
		if (!Files.isRegularFile(guide)) {
			throw new IOException("the guide " + guide + " does not exist: --repo=DIR is the root of the ewol repository");
		}
		final List<GuideExample> examples = new ArrayList<>();
		final Map<String, Integer> seen = new HashMap<>();
		boolean fence = false;
		String section = null;
		String sectionId = null;
		String sub = null;
		String subId = null;
		for (final String line : Files.readAllLines(guide, StandardCharsets.UTF_8)) {
			if (line.startsWith("```")) {
				fence = !fence;
				continue;
			}
			if (fence) {
				continue;
			}
			final Matcher heading = HEADING.matcher(line);
			if (heading.matches()) {
				final int level = heading.group(1).length();
				final String title = plain(heading.group(2));
				final String id = slug(title, seen);
				if (level == 2) {
					section = title;
					sectionId = id;
					sub = null;
					subId = null;
				} else if (level == 3) {
					sub = title;
					subId = id;
				}
				continue;
			}
			final Matcher marker = MARKER.matcher(line);
			if (marker.matches()) {
				if (section == null) {
					throw new IOException("an example of the guide is above its first section: " + line);
				}
				final String file = marker.group(1);
				final Path source = repo.resolve("src").resolve("test").resolve("guide").resolve(file);
				if (!Files.isRegularFile(source)) {
					throw new IOException("the guide names the example " + file + ", which " + source + " does not hold");
				}
				examples.add(new GuideExample(file, sub != null ? sub : section, sub != null ? subId : sectionId, section,
						sectionId, Files.readString(source, StandardCharsets.UTF_8)));
			}
		}
		return examples;
	}

	/** The text of a heading without its markdown: code quotes, emphasis, the target of a link. */
	private static String plain(final String text) {
		return LINK.matcher(text).replaceAll("$1").replace("`", "").replace("*", "").strip();
	}

	/** The anchor GitHub gives a heading: lower case, only letters, digits, hyphens and underscores, a hyphen for a space; {@code -1}, {@code -2} for a repeat. */
	private static String slug(final String title, final Map<String, Integer> seen) {
		final String base = title.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}\\s_-]", "").replaceAll("\\s", "-");
		final int count = seen.merge(base, 1, Integer::sum) - 1;
		return count == 0 ? base : base + "-" + count;
	}
}
