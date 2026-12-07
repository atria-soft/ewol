package test.atriasoft.ewol.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.atriasoft.etk.Configs;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.compositing.BorderImage;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import test.atriasoft.ewol.EwolTestContext;

/**
 * A theme pack: a folder (or a zip of it) holding theme.json and its files, named relative to it; a pack extends a
 * stock theme or another pack and keeps its files.
 */
class ThemePackTest {
	/** A PNG of one pixel. */
	private static final byte[] PIXEL = Base64.getDecoder().decode(
			"iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8DwHwAFBQIAX8jx0gAAAABJRU5ErkJggg==");

	@TempDir
	Path folder;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@AfterEach
	void backToTheStockTheme() {
		ThemeManager.set(Theme.LIGHT);
	}

	private static void write(final Path file, final String text) throws IOException {
		Files.createDirectories(file.getParent());
		Files.writeString(file, text, StandardCharsets.UTF_8);
	}

	private static void png(final Path file) throws IOException {
		Files.createDirectories(file.getParent());
		Files.write(file, PIXEL);
	}

	/** A pack "wood": a frame in images/, a button that draws it. */
	private Path woodPack() throws IOException {
		final Path pack = this.folder.resolve("wood");
		png(pack.resolve("images/frame.png"));
		write(pack.resolve("theme.json"), """
				{
					"name": "wood",
					"extends": "dark",
					"styles": {
						"Button": { "border-image": "url(images/frame.png) 4 fill / 8px", "text-color": "#F0E0C0" }
					}
				}""");
		return pack;
	}

	private static Uri frameOf(final Theme theme, final String styleName) {
		final Style style = theme.style(styleName);
		final Object value = style.get("border-image", StyleState.NORMAL);
		assertTrue(value instanceof BorderImage, String.valueOf(value));
		return ((BorderImage) value).source();
	}

	@Test
	void aFolderIsLoadedAndItsFilesAreRelativeToIt() throws Exception {
		final Path pack = woodPack();
		final Theme theme = ThemeManager.load(pack);
		assertEquals("wood", ThemeManager.get().getName());
		assertEquals(new Uri("FILE", pack.toAbsolutePath().toString()).toString(), theme.getFolder().toString());
		final Uri frame = frameOf(theme, "Button");
		assertEquals("FILE", frame.getGroup());
		assertEquals(pack.resolve("images/frame.png").toAbsolutePath().toString(), frame.getPath());
		assertTrue(frame.exist());
		assertEquals(List.of(), theme.validate());
		// the stock theme it extends is under it
		assertNotNull(theme.color("primary"));
	}

	@Test
	void theFontOfAPackDrawsTheTextsOfTheStylesThatNameIt() throws Exception {
		// a pack whose buttons write in its own font (an SVG font of esvg, copied as the pack's file)
		final Path pack = this.folder.resolve("scribe");
		Files.createDirectories(pack.resolve("fonts"));
		Files.write(pack.resolve("fonts/Scribe.svg"), Uri.getAllData(new Uri("FONTS", "FreeMono.svg", "esvg")));
		write(pack.resolve("theme.json"), """
				{
					"name": "scribe",
					"extends": "dark",
					"styles": {
						"Button": { "font-family": "url(fonts/Scribe.svg), serif" },
						"Label.title": { "font-family": "url(fonts/Scribe.svg), serif" }
					}
				}""");
		final Theme theme = ThemeManager.load(pack);
		assertEquals(List.of(), theme.validate());
		final String scribe = "url(" + new Uri("FILE", pack.resolve("fonts/Scribe.svg").toAbsolutePath().toString()) + ")";
		// the label of a button inherits the font of the button's style, as in CSS
		final Label inButton = new Label("Start");
		final Button button = new Button();
		button.setContent(inButton);
		assertEquals(scribe, inButton.getEffectiveFontName());
		// a title by its own style
		final Label title = new Label("Title");
		title.style("Label.title");
		assertEquals(scribe, title.getEffectiveFontName());
		// a plain label: the font of the configuration
		assertEquals(Configs.getConfigFonts().getName(), new Label("Body").getEffectiveFontName());
	}

	@Test
	void theFileFormGivesTheSameTheme() throws Exception {
		final Path pack = woodPack();
		final Theme theme = Theme.load(new Uri("FILE", pack.resolve("theme.json").toAbsolutePath().toString()));
		assertEquals(pack.resolve("images/frame.png").toAbsolutePath().toString(), frameOf(theme, "Button").getPath());
	}

	@Test
	void aZipIsLoadedAsItsFolder() throws Exception {
		final Path pack = woodPack();
		final Path zip = this.folder.resolve("wood.zip");
		try (OutputStream file = Files.newOutputStream(zip); ZipOutputStream out = new ZipOutputStream(file)) {
			for (final String name : List.of("theme.json", "images/frame.png")) {
				out.putNextEntry(new ZipEntry(name));
				out.write(Files.readAllBytes(pack.resolve(name)));
				out.closeEntry();
			}
		}
		final Theme theme = ThemeManager.load(zip);
		assertEquals("wood", theme.getName());
		assertTrue(frameOf(theme, "Button").exist());
		assertEquals(List.of(), ThemeManager.validate(zip));
	}

	@Test
	void aZipCanNotWriteOutOfItsFolder() throws Exception {
		final Path zip = this.folder.resolve("evil.zip");
		try (OutputStream file = Files.newOutputStream(zip); ZipOutputStream out = new ZipOutputStream(file)) {
			out.putNextEntry(new ZipEntry("../escaped.json"));
			out.write("{}".getBytes(StandardCharsets.UTF_8));
			out.closeEntry();
		}
		assertThrows(IllegalArgumentException.class, () -> Theme.load(zip));
	}

	@Test
	void aPackExtendingAPackKeepsTheFilesOfEach() throws Exception {
		woodPack();
		final Path gold = this.folder.resolve("gold");
		png(gold.resolve("rim.png"));
		write(gold.resolve("theme.json"), """
				{
					"name": "gold",
					"extends": "../wood",
					"styles": {
						"Panel": { "border-image": "url(rim.png) 4 fill / 8px" }
					}
				}""");
		final Theme theme = Theme.load(gold);
		assertEquals(this.folder.resolve("wood/images/frame.png").toAbsolutePath().toString(),
				frameOf(theme, "Button").getPath());
		assertEquals(gold.resolve("rim.png").toAbsolutePath().toString(), frameOf(theme, "Panel").getPath());
		assertEquals(List.of(), theme.validate());
	}

	@Test
	void aMissingFileIsAProblem() throws Exception {
		final Path pack = this.folder.resolve("broken");
		write(pack.resolve("theme.json"), """
				{
					"name": "broken",
					"extends": "light",
					"styles": {
						"Button": { "border-image": "url(images/nothing.png) 4 fill / 8px", "sound-click": "url(click.wav)" }
					}
				}""");
		final List<String> problems = ThemeManager.validate(pack);
		assertEquals(2, problems.size(), problems.toString());
		assertTrue(problems.stream().anyMatch(problem -> problem.startsWith(
				"Theme 'broken', Button 'border-image': the file 'FILE:") && problem.endsWith(
						"images/nothing.png' does not exist")), problems.toString());
		assertTrue(problems.stream().anyMatch(problem -> problem.startsWith(
				"Theme 'broken', Button 'sound-click': the file 'FILE:") && problem.endsWith(
						"/broken/click.wav' does not exist")), problems.toString());
		// validating does not switch
		assertEquals(Theme.LIGHT, ThemeManager.get().getName());
	}

	@Test
	void aPackInAJarIsReadThroughTheApplication() throws Exception {
		final Path pack = woodPack();
		final Path jar = this.folder.resolve("game.jar");
		final String anchor = JarAnchor.class.getName().replace('.', '/') + ".class";
		try (OutputStream file = Files.newOutputStream(jar); JarOutputStream out = new JarOutputStream(file)) {
			out.putNextEntry(new JarEntry(anchor));
			try (InputStream in = JarAnchor.class.getClassLoader().getResourceAsStream(anchor)) {
				out.write(in.readAllBytes());
			}
			out.closeEntry();
			for (final String name : List.of("theme.json", "images/frame.png")) {
				out.putNextEntry(new JarEntry("game/data/theme/wood/" + name));
				out.write(Files.readAllBytes(pack.resolve(name)));
				out.closeEntry();
			}
		}
		// the platform loader as parent: the anchor class comes from the jar, as the main class of a game would
		try (URLClassLoader loader = new URLClassLoader(new URL[] { jar.toUri().toURL() },
				ClassLoader.getPlatformClassLoader())) {
			final Class<?> game = loader.loadClass(JarAnchor.class.getName());
			assertEquals(loader, game.getClassLoader());
			final Class<?> previous = Uri.getApplicationClass();
			final String previousBase = Uri.getApplicationBasePath();
			Uri.setApplication(game, "game/");
			try {
				final Theme theme = ThemeManager.load(new Uri("DATA", "theme/wood"));
				assertEquals("wood", theme.getName());
				final Uri frame = frameOf(theme, "Button");
				assertEquals("DATA:theme/wood/images/frame.png", frame.toString());
				assertTrue(frame.exist(), "read from the jar");
				assertEquals(List.of(), ThemeManager.validate(new Uri("DATA", "theme/wood")));
				// an application set, the pack not in it: where it was searched, no hint on setApplication
				final IllegalArgumentException absent = assertThrows(IllegalArgumentException.class,
						() -> Theme.load(new Uri("DATA", "theme/stone")));
				assertEquals("Theme not found: DATA:theme/stone/theme.json (searched application:game/data/theme/stone/theme.json)",
						absent.getMessage());
				// no application: the hint
				Uri.setApplication(null, "");
				final IllegalArgumentException missing = assertThrows(IllegalArgumentException.class,
						() -> Theme.load(new Uri("DATA", "theme/wood")));
				assertTrue(missing.getMessage().startsWith("Theme not found: DATA:theme/wood/theme.json (searched nowhere"),
						missing.getMessage());
				assertTrue(missing.getMessage().contains("call Uri.setApplication(Main.class"), missing.getMessage());
				// another group: no hint on the application
				final IllegalArgumentException themeGroup = assertThrows(IllegalArgumentException.class,
						() -> Theme.load(new Uri("THEME", "nothing")));
				assertFalse(themeGroup.getMessage().contains("setApplication"), themeGroup.getMessage());
			} finally {
				Uri.setApplication(previous, previousBase);
			}
		}
	}

	@Test
	void aPathWithAGroupIsReadAsIs() throws Exception {
		final Path pack = this.folder.resolve("grouped");
		write(pack.resolve("theme.json"), """
				{ "name": "grouped", "extends": "light", "icons": { "close": "THEME:icon/close.svg?lib=ewol" } }""");
		final Theme theme = Theme.load(pack);
		assertEquals("THEME", theme.iconUri("close").getGroup());
		assertEquals(List.of(), theme.validate());
	}

	@Test
	void aThemeWithoutPackReadsItsFilesInData() {
		final Theme theme = Theme.builtin(Theme.LIGHT);
		assertNull(theme.getFolder());
		assertEquals("DATA:images/frame.png", theme.fileUri("images/frame.png").toString());
	}

	@Test
	void aBareSoundPathStaysInItsPack() throws Exception {
		final Path chime = this.folder.resolve("chime");
		Files.createDirectories(chime.resolve("sounds"));
		Files.write(chime.resolve("sounds/click.wav"), new byte[] { 0 });
		write(chime.resolve("theme.json"), """
				{ "name": "chime", "extends": "light", "styles": { "Button": { "sound-click": "sounds/click.wav" } } }""");
		write(this.folder.resolve("bell/theme.json"), """
				{ "name": "bell", "extends": "../chime" }""");
		final Theme theme = Theme.load(this.folder.resolve("bell"));
		final Object sound = theme.style("Button").get("sound-click", StyleState.NORMAL);
		assertTrue(sound instanceof Uri, String.valueOf(sound));
		assertEquals(chime.resolve("sounds/click.wav").toAbsolutePath().toString(), ((Uri) sound).getPath());
		assertEquals(List.of(), theme.validate());
	}

	@Test
	void anExtendsCycleIsAProblemNotACrash() throws Exception {
		write(this.folder.resolve("first/theme.json"), """
				{ "name": "first", "extends": "../second" }""");
		write(this.folder.resolve("second/theme.json"), """
				{ "name": "second", "extends": "../first" }""");
		final Theme theme = Theme.load(this.folder.resolve("first"));
		assertEquals("first", theme.getName());
		assertTrue(theme.validate().stream().anyMatch(problem -> problem.startsWith(
				"Theme 'second': 'extends' '../first' extends itself (")), theme.validate().toString());
		write(this.folder.resolve("self/theme.json"), """
				{ "name": "self", "extends": "./theme.json" }""");
		final List<String> problems = ThemeManager.validate(this.folder.resolve("self"));
		assertEquals(1, problems.size(), problems.toString());
		assertTrue(problems.get(0).contains("extends itself"), problems.toString());
	}

	@Test
	void theQueryOfABarePathIsKept() throws Exception {
		final Theme theme = Theme.load(woodPack());
		final Uri icon = theme.fileUri("icon/close.svg?lib=ewol");
		assertEquals(this.folder.resolve("wood/icon/close.svg").toAbsolutePath().toString(), icon.getPath());
		assertTrue(icon.toString().endsWith("?lib=ewol"), icon.toString());
	}

	@Test
	void theFilesGivenToDeriveStayInData() throws Exception {
		final Theme theme = Theme.load(woodPack()).derive("mine", Map.of(), Map.of(), Map.of(),
				Map.of("close", "url(app/close.svg)"));
		assertEquals("DATA:app/close.svg", theme.iconUri("close").toString());
		// the pack's own files are still in the pack
		assertTrue(frameOf(theme, "Button").exist());
	}

	@Test
	void aZipOfTheFinderIsReadAndUnpackedOnce() throws Exception {
		final Path pack = woodPack();
		final Path zip = this.folder.resolve("finder.zip");
		try (OutputStream file = Files.newOutputStream(zip); ZipOutputStream out = new ZipOutputStream(file)) {
			for (final String name : List.of("theme.json", "images/frame.png")) {
				out.putNextEntry(new ZipEntry("wood/" + name));
				out.write(Files.readAllBytes(pack.resolve(name)));
				out.closeEntry();
			}
			// the extras of macOS: a folder beside the pack, a hidden file in it
			for (final String name : List.of("__MACOSX/wood/._theme.json", "wood/.DS_Store")) {
				out.putNextEntry(new ZipEntry(name));
				out.write(new byte[] { 0 });
				out.closeEntry();
			}
		}
		final Theme theme = Theme.load(zip);
		assertTrue(frameOf(theme, "Button").exist());
		assertEquals(theme.getFolder().toString(), Theme.load(zip).getFolder().toString());
	}

	@Test
	void aPackThatCanNotBeReadLeavesTheThemeAsItWas() {
		ThemeManager.set(Theme.DARK);
		assertThrows(IllegalArgumentException.class, () -> ThemeManager.load(this.folder.resolve("nothing")));
		assertEquals(Theme.DARK, ThemeManager.get().getName());
		assertFalse(ThemeManager.validate(this.folder.resolve("nothing")).isEmpty());
	}
}

/** The main class of a game in a jar: a class of its own (no outer class) so that another loader can define it. */
final class JarAnchor {
	private JarAnchor() {}
}
