package bench.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.TextField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class Task09Acceptance extends AcceptanceBase {
	@BeforeEach
	void english() {
		ETranslate.setLanguage("en");
	}

	@AfterEach
	void restore() {
		ETranslate.setLanguage("en");
	}

	private static String label(final HeadlessUi ui, final String id) {
		return byId(ui, Label.class, id).getDisplayedText();
	}

	/** The button with this id shows exactly this text (the test finds buttons by text). */
	private static void assertButton(final HeadlessUi ui, final String id, final String text) {
		final Button byText = ui.button(text);
		assertSame(byId(ui, Button.class, id), byText, "the button " + id + " reads " + text);
	}

	private static void assertEnglish(final HeadlessUi ui, final int count) {
		assertEquals("Welcome to the tavern", label(ui, "title"));
		assertButton(ui, "add", "Add an item");
		assertButton(ui, "clear", "Clear");
		assertEquals(count == 1 ? "1 item" : count + " items", label(ui, "count"));
	}

	private static void assertFrench(final HeadlessUi ui, final int count) {
		assertEquals("Bienvenue à la taverne", label(ui, "title"));
		assertButton(ui, "add", "Ajouter un objet");
		assertButton(ui, "clear", "Vider");
		assertEquals(count <= 1 ? count + " objet" : count + " objets", label(ui, "count"));
	}

	@Test
	void startsInEnglish() {
		final HeadlessUi ui = show("bench.Task09");
		assertEnglish(ui, 0);
		assertEquals("Hello, Traveler!", label(ui, "greeting"));
		assertEquals("Traveler", byId(ui, TextField.class, "name").getText());
		assertEquals("English", String.valueOf(byId(ui, Select.class, "language").getValue()));
		ui.checkLayout();
	}

	@Test
	void greetingFollowsTheField() {
		final HeadlessUi ui = show("bench.Task09");
		enter(ui, byId(ui, TextField.class, "name"), "Arthur");
		assertEquals("Hello, Arthur!", label(ui, "greeting"));
		choose(ui, byId(ui, Select.class, "language"), "Français");
		assertEquals("Bonjour, Arthur !", label(ui, "greeting"), "the typed name is kept");
		enter(ui, byId(ui, TextField.class, "name"), "Lancelot");
		assertEquals("Bonjour, Lancelot !", label(ui, "greeting"));
	}

	@Test
	void switchingChangesEverythingAtOnceAndKeepsTheState() {
		final HeadlessUi ui = show("bench.Task09");
		ui.click(ui.button("Add an item"));
		ui.click(byId(ui, Button.class, "add"));
		ui.click(byId(ui, Button.class, "add"));
		assertEnglish(ui, 3);
		choose(ui, byId(ui, Select.class, "language"), "Français");
		assertFrench(ui, 3);
		assertEquals("3 objets", label(ui, "count"));
		assertEquals("Français", String.valueOf(byId(ui, Select.class, "language").getValue()));
		ui.checkLayout();
		choose(ui, byId(ui, Select.class, "language"), "English");
		assertEnglish(ui, 3);
		ui.checkLayout();
	}

	@Test
	void thePlaceholderIsTranslated() {
		final HeadlessUi ui = show("bench.Task09");
		final TextField name = byId(ui, TextField.class, "name");
		assertEquals("Your name", name.getPlaceholder());
		choose(ui, byId(ui, Select.class, "language"), "Français");
		assertEquals("Votre nom", name.getPlaceholder());
	}

	@Test
	void clearConfirmsInTheLanguageOfTheMoment() {
		final HeadlessUi ui = show("bench.Task09");
		for (int i = 0; i < 3; i++) {
			ui.click(byId(ui, Button.class, "add"));
		}
		choose(ui, byId(ui, Select.class, "language"), "Français");
		ui.click(byId(ui, Button.class, "clear"));
		assertShows(ui, "Vider la liste ?");
		assertShows(ui, "Les 3 objets seront perdus.");
		ui.click(ui.button("Annuler"));
		assertEquals("3 objets", label(ui, "count"), "Cancel keeps the list");
		ui.click(byId(ui, Button.class, "clear"));
		ui.click(ui.button("OK"));
		assertEquals("0 objet", label(ui, "count"));
		choose(ui, byId(ui, Select.class, "language"), "English");
		ui.click(byId(ui, Button.class, "add"));
		ui.click(byId(ui, Button.class, "add"));
		ui.click(byId(ui, Button.class, "add"));
		ui.click(byId(ui, Button.class, "clear"));
		assertShows(ui, "Clear the list?");
		assertShows(ui, "The 3 items will be lost.");
		ui.click(ui.button("Cancel"));
		assertTrue(ui.findAll(Label.class).stream().anyMatch(l -> "3 items".equals(l.getDisplayedText())));
		ui.checkLayout();
	}

	@Test
	void builtInFrench() {
		ETranslate.setLanguage("fr");
		final HeadlessUi ui = show("bench.Task09");
		assertFrench(ui, 0);
		assertEquals("Français", String.valueOf(byId(ui, Select.class, "language").getValue()), "the choice starts on the language of the build");
		assertEquals("Bonjour, Traveler !", label(ui, "greeting"));
		ui.checkLayout();
	}
}
