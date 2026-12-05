package guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.atriasoft.etk.Uri;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Image;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

/**
 * The guide ({@code doc/GUIDE.md}) and its examples: each block of Java code of the guide is a file of this folder,
 * included word for word (its {@code package} line aside), so an example that no longer compiles breaks the build of
 * the tests, and a guide that no longer shows its file fails here. Each example then runs without a screen: its window
 * is shown and laid out (no widget without room), and the actions the guide describes are done.
 *
 * <p>After a change of an example, {@code -Dewol.guide.update=true} writes the files back into the guide.</p>
 */
class GuideExamplesTest {
	private static final Path GUIDE = Path.of("doc/GUIDE.md");
	private static final Path EXAMPLES = Path.of("src/test/guide");
	/** A block of the guide: the marker that names its file, then the fenced code. */
	private static final Pattern BLOCK = Pattern.compile(
			"<!-- example: ([A-Za-z]+\\.java) -->\\n```java\\n(.*?)```\\n", Pattern.DOTALL);
	private static final Pattern FENCE = Pattern.compile("```java\\n");
	/** The files of this folder that are no example of the guide. */
	private static final List<String> NOT_IN_GUIDE = List.of("GuideExamplesTest.java", "ReferenceTest.java");

	@AfterAll
	static void restore() {
		ThemeManager.set(Theme.LIGHT);
		ETranslate.removePath("guide");
	}

	/** The code of an example as the guide shows it: the file without its package line. */
	private static String shown(final Path file) throws IOException {
		final String text = Files.readString(file, StandardCharsets.UTF_8);
		return text.replaceFirst("\\Apackage guide;\\n\\n", "");
	}

	@Test
	void everyBlockOfTheGuideIsAnExampleWordForWord() throws IOException {
		final String guide = Files.readString(GUIDE, StandardCharsets.UTF_8);
		final Matcher fences = FENCE.matcher(guide);
		int fenceCount = 0;
		while (fences.find()) {
			fenceCount++;
		}
		final Matcher blocks = BLOCK.matcher(guide);
		final StringBuilder updated = new StringBuilder();
		final TreeSet<String> included = new TreeSet<>();
		final List<String> problems = new ArrayList<>();
		int last = 0;
		while (blocks.find()) {
			final String name = blocks.group(1);
			included.add(name);
			final Path file = EXAMPLES.resolve(name);
			if (!Files.exists(file)) {
				problems.add("the guide includes " + name + ", which is not in " + EXAMPLES);
				continue;
			}
			final String code = shown(file);
			if (!code.equals(blocks.group(2))) {
				problems.add("the block of " + name + " is not the file " + file);
			}
			updated.append(guide, last, blocks.start(2)).append(code);
			last = blocks.end(2);
		}
		updated.append(guide.substring(last));
		if (fenceCount != countBlocks(guide)) {
			problems.add((fenceCount - countBlocks(guide)) + " block(s) of Java in the guide have no "
					+ "<!-- example: File.java --> marker: an example of the guide is a file of " + EXAMPLES);
		}
		try (Stream<Path> files = Files.list(EXAMPLES)) {
			for (final Path file : files.toList()) {
				final String name = file.getFileName().toString();
				if (name.endsWith(".java") && !NOT_IN_GUIDE.contains(name) && !included.contains(name)) {
					problems.add(name + " is in " + EXAMPLES + " but not in the guide");
				}
			}
		}
		if (Boolean.getBoolean("ewol.guide.update")) {
			Files.writeString(GUIDE, updated.toString(), StandardCharsets.UTF_8);
			return;
		}
		if (!problems.isEmpty()) {
			fail(String.join("\n", problems) + "\n(-Dewol.guide.update=true writes the files into the guide)");
		}
	}

	private static int countBlocks(final String guide) {
		final Matcher blocks = BLOCK.matcher(guide);
		int count = 0;
		while (blocks.find()) {
			count++;
		}
		return count;
	}

	@Test
	void theDependencyOfTheGuideIsTheVersionOfEwol() throws IOException {
		final String pom = Files.readString(Path.of("pom.xml"), StandardCharsets.UTF_8);
		final Matcher version = Pattern.compile("<artifactId>ewol</artifactId>\\s*<version>([^<]+)</version>").matcher(pom);
		assertTrue(version.find(), "the version of ewol in pom.xml");
		final String guide = Files.readString(GUIDE, StandardCharsets.UTF_8);
		assertTrue(Pattern.compile("<groupId>org\\.atriasoft</groupId>\\s*<artifactId>ewol</artifactId>\\s*<version>"
				+ Pattern.quote(version.group(1)) + "</version>").matcher(guide).find(),
				"the guide gives the dependency org.atriasoft:ewol:" + version.group(1));
	}

	@Test
	void hello() {
		final HeadlessUi ui = HeadlessUi.show(Hello::window);
		ui.click(ui.button("Click me"));
		ui.find(Label.class, label -> label.getText().equals("Clicked!"));
	}

	@Test
	void layout() {
		final HeadlessUi ui = HeadlessUi.show(Layout::window);
		final ListView<?> list = ui.find(ListView.class);
		// the list takes the free height, the half-width field half of the width
		assertTrue(list.getSize().y() > 200, "the list grows: " + list.getSize());
		final TextField half = ui.find(TextField.class, field -> "Half of the width".equals(field.getPlaceholder()));
		assertEquals(ui.getWindow().getSize().x() / 2 - 12, half.getSize().x(), 2.0f);
	}

	@Test
	void containers() {
		HeadlessUi.show(Containers::window);
	}

	@Test
	void inputs() {
		final HeadlessUi ui = HeadlessUi.show(Inputs::window);
		final TextField name = ui.find(TextField.class);
		ui.click(name).type("Ann");
		ui.find(Label.class, label -> label.getText().equals("Typing: Ann"));
		ui.press("enter");
		ui.find(Label.class, label -> label.getText().equals("Hello Ann"));
		ui.click(ui.button("Reset"));
		assertEquals("", name.getText());
		// the setter did not emit: the status still says hello
		ui.find(Label.class, label -> label.getText().equals("Hello Ann"));
	}

	@Test
	void lists() {
		final HeadlessUi ui = HeadlessUi.show(Lists::window);
		@SuppressWarnings("unchecked")
		final ListView<Lists.City> cities = ui.find(ListView.class);
		assertEquals(5, cities.getItemCount());
		ui.click(ui.find(TextField.class)).type("r");
		assertEquals(List.of("Paris", "Berlin", "Hamburg", "Rome"), cities.getItems().stream().map(Lists.City::name).toList());
		ui.click(cities).press("down");                   // the first row
		ui.find(Label.class, label -> label.getText().endsWith(" is in Germany") || label.getText().endsWith(" is in France")
				|| label.getText().endsWith(" is in Italy"));
	}

	@Test
	void dialogs() {
		final HeadlessUi ui = HeadlessUi.show(Dialogs::window);
		ui.click(ui.button("Delete"));
		assertEquals(1, ui.getWindow().getPopupCount());
		ui.checkLayout();
		ui.click(ui.find(Dialog.class).getPrimaryButton());
		assertEquals(0, ui.getWindow().getPopupCount());
		assertTrue(ui.getWindow().notifications().hasActiveToasts(), "the toast of the deletion");
		ui.click(ui.button("Rename"));
		// the field of the prompt: find looks in the pop-up on top first
		ui.find(TextField.class).setText("");
		ui.press("enter");
		assertEquals(1, ui.getWindow().getPopupCount(), "an empty name keeps the prompt open");
		ui.type("hill").press("enter");
		assertEquals(0, ui.getWindow().getPopupCount());
		ui.find(Label.class, label -> label.getText().equals("hill"));
		ui.click(ui.button("Settings"));
		ui.checkLayout();
		ui.press("escape");
		assertEquals(0, ui.getWindow().getPopupCount());
		ui.click(ui.button("Open"));
		ui.find(FileChooser.class);
		ui.press("escape");
		assertEquals(0, ui.getWindow().getPopupCount());
	}

	@Test
	void menus() {
		final HeadlessUi ui = HeadlessUi.show(Menus::window);
		ui.press("ctrl+s");
		ui.find(Label.class, label -> label.getText().equals("Saved"));
		ui.press("ctrl+e");
		ui.find(Label.class, label -> label.getText().equals("Exported"));
		ui.click(ui.button("File"));
		ui.chooseMenuItem("New");
		ui.find(Label.class, label -> label.getText().equals("New"));
		ui.press("F5");
		ui.find(Label.class, label -> label.getText().equals("Refreshed"));
		ui.click(ui.button("More"));
		ui.chooseMenuItem("Rename");
		ui.find(Label.class, label -> label.getText().equals("Rename"));
		assertTrue(ui.findAll(Menu.class).isEmpty(), "an item closes its menu");
	}

	@Test
	void popovers() {
		HeadlessUi.show(Popovers::window);
	}

	@Test
	void loading() {
		final HeadlessUi ui = HeadlessUi.show(Loading::window);
		ui.click(ui.button("Load"));
		@SuppressWarnings("unchecked")
		final ListView<String> items = ui.find(ListView.class);
		ui.waitUntil(() -> items.getItemCount() == 20, Duration.ofSeconds(10));
		assertTrue(ui.getWindow().notifications().hasActiveToasts(), "the toast of the end");
		ui.waitFor(Duration.ofMillis(1100));
		assertFalse(ui.find(Label.class, label -> label.getText().matches("\\d\\d:\\d\\d:\\d\\d")).getText().isEmpty());
	}

	@Test
	void theming() {
		final HeadlessUi ui = HeadlessUi.show(Theming::window);
		ui.click(ui.button("Dark"));
		assertEquals(Theme.DARK, ThemeManager.getBase().getName());
		ui.click(ui.button("Light"));
		assertEquals(Theme.LIGHT, ThemeManager.getBase().getName());
		assertEquals("Button.success", ui.button("Confirm").getStyleName());
	}

	@Test
	void texts() {
		final HeadlessUi ui = HeadlessUi.show(Texts::window);
		ui.find(Label.class, label -> label.getText().equals("Bob <admin>") && !label.isMarkup());
	}

	@Test
	void pictures() {
		Uri.setApplication(Pictures.class, "guide/");
		final HeadlessUi ui = HeadlessUi.show(Pictures::window);
		final Image photo = ui.find(Image.class);
		assertEquals(160, photo.getSize().x(), 0.5f);
		assertEquals(2, ui.findAll(Image.class).size(), "the photo and the SVG");
	}

	@Test
	void translations() {
		Uri.setApplication(Translations.class, "guide/");
		ETranslate.addPath("guide", new Uri("TRANSLATE", "guide"));
		HeadlessUi.start();
		final Window window = Translations.window();
		assertEquals("Translations", window.getTitle());
		final HeadlessUi ui = HeadlessUi.show(window);
		ui.button("Quit");
		ui.find(Label.class, label -> label.getText().equals("Hello") || label.getText().equals("_T{guide.hello}"));
	}

	@Test
	void customWidgets() {
		final HeadlessUi ui = HeadlessUi.show(CustomWidgets::window);
		final CustomWidgets.Gauge gauge = ui.find(CustomWidgets.Gauge.class);
		final List<Double> changes = new ArrayList<>();
		gauge.subscribe(CustomWidgets.Gauge.CHANGE, changes::add);
		gauge.value(0.1);
		assertEquals(List.of(), changes, "a setter never emits");
		ui.click(gauge);
		assertEquals(1, changes.size());
		assertEquals(0.5, gauge.getValue(), 0.02);
		ui.find(Label.class, label -> label.getText().equals("50 %"));
	}
}
