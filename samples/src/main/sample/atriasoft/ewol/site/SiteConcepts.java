package sample.atriasoft.ewol.site;

import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.atriasoft.ewol.widget.code.CodeLanguage;

/**
 * The fragments of the concepts page: the files {@code site/concepts/NN-name.html} of the resources, in the order of
 * their names. A fragment is one {@code <section class="concept" id="name">} that starts with {@code <h2>Title</h2>};
 * the {@code <pre class="code" data-java>} blocks it holds are highlighted like the code of the gallery. The folder is
 * listed from a directory or from a jar, so no index file has to be kept.
 */
final class SiteConcepts {
	private static final String FOLDER = "site/concepts/";
	private static final Pattern NAME = Pattern.compile("\\d\\d-[^/]*\\.html");
	private static final Pattern SECTION = Pattern.compile("<section\\b([^>]*)>\\s*<h2>(.*?)</h2>", Pattern.DOTALL);
	private static final Pattern ID = Pattern.compile("\\bid=\"([^\"]+)\"");
	private static final Pattern CODE = Pattern.compile("<pre class=\"code\" data-java>(.*?)</pre>", Pattern.DOTALL);
	private static final Pattern TAG = Pattern.compile("<[^>]*>");

	private SiteConcepts() {
	}

	/**
	 * One concept.
	 * @param id the anchor of the section
	 * @param title the text of its {@code h2}, for the side menu
	 * @param html the fragment, its code blocks highlighted
	 */
	record Concept(String id, String title, String html) {
	}

	/**
	 * Read the fragments.
	 * @param java the language of the highlighted code
	 * @return the concepts, in the order of the file names (none when the folder does not exist)
	 * @throws IOException when a fragment can not be read or does not follow the contract
	 */
	static List<Concept> load(final CodeLanguage java) throws IOException {
		final List<Concept> concepts = new ArrayList<>();
		for (final String name : names()) {
			final String text;
			try (InputStream input = SiteConcepts.class.getResourceAsStream("/" + FOLDER + name)) {
				if (input == null) {
					throw new IOException("the fragment " + name + " is listed but can not be opened");
				}
				text = new String(input.readAllBytes(), StandardCharsets.UTF_8);
			}
			final Matcher section = SECTION.matcher(text);
			if (!section.find() || !section.group(1).contains("concept")) {
				throw new IOException("the fragment " + name + " must be one <section class=\"concept\" id=\"...\"> starting with <h2>");
			}
			final Matcher id = ID.matcher(section.group(1));
			if (!id.find()) {
				throw new IOException("the section of the fragment " + name + " has no id");
			}
			final String title = TAG.matcher(section.group(2)).replaceAll("").strip();
			concepts.add(new Concept(id.group(1), title, highlightCode(java, text)));
		}
		return concepts;
	}

	private static String highlightCode(final CodeLanguage java, final String html) {
		final Matcher matcher = CODE.matcher(html);
		final StringBuilder out = new StringBuilder();
		while (matcher.find()) {
			final String code = unescape(matcher.group(1));
			matcher.appendReplacement(out,
					Matcher.quoteReplacement("<pre class=\"code\">" + SiteWriter.highlight(java, code) + "</pre>"));
		}
		matcher.appendTail(out);
		return out.toString();
	}

	private static String unescape(final String text) {
		return text.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
				.replace("&amp;", "&");
	}

	/** The names of the fragments, sorted: the folder of the resources is a directory or a place in a jar. */
	private static List<String> names() throws IOException {
		final URL folder = SiteConcepts.class.getResource("/" + FOLDER);
		final List<String> names = new ArrayList<>();
		if (folder == null) {
			return names;
		}
		if (folder.getProtocol().equals("jar")) {
			final JarURLConnection connection = (JarURLConnection) folder.openConnection();
			connection.setUseCaches(false);
			try (JarFile jar = connection.getJarFile()) {
				final Enumeration<JarEntry> entries = jar.entries();
				for (final JarEntry entry : Collections.list(entries)) {
					final String path = entry.getName();
					if (!entry.isDirectory() && path.startsWith(FOLDER) && NAME.matcher(path.substring(FOLDER.length())).matches()) {
						names.add(path.substring(FOLDER.length()));
					}
				}
			}
		} else {
			final Path directory;
			try {
				directory = Path.of(folder.toURI());
			} catch (final URISyntaxException ex) {
				throw new IOException("the folder " + folder + " is not a path", ex);
			}
			try (Stream<Path> files = Files.list(directory)) {
				files.map(path -> path.getFileName().toString()).filter(name -> NAME.matcher(name).matches())
						.forEach(names::add);
			}
		}
		Collections.sort(names);
		return names;
	}
}
