/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.theme;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

import org.atriasoft.ewol.Ewol;
import org.junit.jupiter.api.Test;

/**
 * The stock icons that come from the Material icons: black shapes that the widgets recolor with the text color of the
 * theme (a menu item, an {@code Icon}), listed in the NOTICE of their folder with the licence next to them.
 */
class StockIconsTest {
	private static final Path FOLDER = Path.of("src/resources/resources/ewol/theme/icon");
	/** The icons the Showcase and the samples draw that were redrawn from the Material icons (lot U5). */
	private static final List<String> MATERIAL = List.of("add", "calendar", "delete", "edit", "file-open", "menu", "save", "search",
			"settings", "upload", "volume", "window-maximize", "window-restore");

	private static String read(final String name) throws IOException {
		try (InputStream in = Ewol.class.getResourceAsStream("/resources/ewol/theme/icon/" + name + ".svg")) {
			assertTrue(in != null, "the icon " + name + " is bundled with ewol");
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	@Test
	void aMaterialIconIsWellFormedAndBlackSoThatTheThemeRecolorsIt() throws Exception {
		for (final String name : MATERIAL) {
			final String svg = StockIconsTest.read(name);
			DocumentBuilderFactory.newInstance().newDocumentBuilder()
					.parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
			assertTrue(svg.contains("fill=\"#000000\""), name + " is drawn in black, the color the widgets replace");
			assertFalse(svg.contains("#ffffff") || svg.contains("#FFFFFF"), name + " has one color, no white to replace");
		}
	}

	@Test
	void theLicenceAndTheNoticeNameEveryMaterialIcon() throws IOException {
		assertTrue(Files.isRegularFile(StockIconsTest.FOLDER.resolve("LICENSE-material-design-icons")),
				"the licence of the Material icons is next to them");
		final String notice = Files.readString(StockIconsTest.FOLDER.resolve("NOTICE.txt"), StandardCharsets.UTF_8)
				.replace('\n', ' ');
		for (final String name : MATERIAL) {
			assertTrue(notice.matches(".*\\b" + name + "\\b.*"), "NOTICE.txt names " + name);
		}
	}
}
