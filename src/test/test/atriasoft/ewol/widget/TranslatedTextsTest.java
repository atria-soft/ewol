/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.internal.TranslatedText;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.FocusCause;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.MultiSelect;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.TabView;
import org.atriasoft.ewol.widget.TagsInput;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.MenuItem;
import org.atriasoft.ewol.widget.meta.MultiSelectPopup;
import org.atriasoft.ewol.widget.meta.MultiSelectRow;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Every widget that shows a text it was given translates its {@code _T{key}} markers, and follows the language: the
 * buttons, the check boxes, the radio buttons, the menu items, the tab titles, the rows of a list, the items of a
 * select.
 */
class TranslatedTextsTest {
	private static final String CANCEL = "_T{ewol.common.cancel}";
	private static final String OK = "_T{ewol.common.ok}";

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		ETranslate.setLanguage("EN");
		HeadlessUi.reset();
	}

	private static HeadlessUi show(final Widget content) {
		return HeadlessUi.show(() -> Window.create("Texts").size(500, 400).content(content)).frame();
	}

	/** The texts of the labels shown in the window. */
	private static List<String> labels(final HeadlessUi ui) {
		return ui.findAll(Label.class).stream().map(Label::getDisplayedText).toList();
	}

	/** The widget shows "Cancel", then "Annuler" once the language is French. */
	private static void followsTheLanguage(final HeadlessUi ui, final Supplier<List<String>> shown) {
		assertTrue(shown.get().contains("Cancel"), "translated: " + shown.get());
		ETranslate.setLanguage("FR");
		ui.frame();
		assertTrue(shown.get().contains("Annuler"), "translated again in French: " + shown.get());
	}

	@Test
	void theHelperTranslatesTheMarkersAndLeavesAPlainText() {
		assertEquals("Cancel", TranslatedText.of(CANCEL));
		assertEquals("Cancel now", TranslatedText.of("_T{ewol.common.cancel} now"));
		assertEquals("plain", TranslatedText.of("plain"));
		final TranslatedText text = new TranslatedText(CANCEL);
		assertEquals("Cancel", text.get());
		ETranslate.setLanguage("FR");
		assertEquals("Annuler", text.get(), "the text follows the language");
		text.setEnabled(false);
		assertEquals(CANCEL, text.get(), "a text not translated shows its markers");
	}

	@Test
	void aButtonTranslatesItsText() {
		final HeadlessUi ui = show(Button.create(CANCEL));
		followsTheLanguage(ui, () -> labels(ui));
	}

	@Test
	void aCheckBoxTranslatesItsText() {
		final HeadlessUi ui = show(CheckBox.create(CANCEL));
		followsTheLanguage(ui, () -> labels(ui));
	}

	@Test
	void aRadioButtonTranslatesItsText() {
		final HeadlessUi ui = show(RadioButton.create(CANCEL));
		followsTheLanguage(ui, () -> labels(ui));
	}

	@Test
	void aTabTitleIsTranslated() {
		final HeadlessUi ui = show(TabView.create().tab(OK, Label.create("one")).tab(CANCEL, Label.create("two")));
		followsTheLanguage(ui, () -> labels(ui));
	}

	@Test
	void aMenuItemTranslatesItsText() {
		final MenuItem item = MenuItem.create(CANCEL);
		final HeadlessUi ui = show(Column.of(item));
		assertEquals(CANCEL, item.getText(), "the text given is kept");
		followsTheLanguage(ui, () -> List.of(item.getDisplayedText()));
	}

	@Test
	void aMenuItemAlreadyLaidOutIsLaidOutAgainWhenTheLanguageChanges() {
		final MenuItem item = MenuItem.create(CANCEL);
		final HeadlessUi ui = show(Row.of(item));
		final float english = item.getSize().x();
		ETranslate.setLanguage("FR");
		// nothing reads the item's text: only its own frame follows the language
		ui.frame();
		ui.frame();
		assertNotEquals(english, item.getSize().x(), 0.01f, "the item is measured again with the French text");
		assertEquals("Annuler", item.getDisplayedText());
	}

	@Test
	void theRowsOfAListAreTranslated() {
		final ListView<String> list = ListView.create(OK, CANCEL);
		final HeadlessUi ui = show(list);
		ui.click(list);
		// the letters typed find a row by the text it shows
		ui.type("c");
		assertEquals(1, list.getSelectedIndex(), "C finds the row that shows Cancel");
		ETranslate.setLanguage("FR");
		final ListView<String> french = ListView.create(OK, CANCEL);
		final HeadlessUi frenchUi = show(french);
		frenchUi.click(french);
		frenchUi.type("a");
		assertEquals(1, french.getSelectedIndex(), "A finds the row that shows Annuler");
	}

	private static List<String> rowLabels(final MultiSelectPopup popup) {
		final List<String> out = new ArrayList<>();
		for (final MultiSelectRow row : popup.getRows()) {
			out.add(row.label());
		}
		return out;
	}

	@Test
	void theRowsOfAMultiSelectPopupAreTranslatedAndSearched() {
		final MultiSelect<String> select = MultiSelect.<String>create().option("ok", OK).option("cancel", CANCEL);
		select.stretch();
		final HeadlessUi ui = show(Column.of(select));
		ui.click(select);
		final MultiSelectPopup popup = ui.find(MultiSelectPopup.class);
		assertEquals(List.of("OK", "Cancel"), rowLabels(popup), "the rows show the texts, not the markers");
		// the search finds a row by the text it shows
		ui.type("canc");
		assertEquals(List.of("Cancel"), rowLabels(popup));
		assertEquals(0, popup.getRows().get(0).matchStart());
		assertEquals(4, popup.getRows().get(0).matchLength());
	}

	@Test
	void theSuggestionsOfATagsInputAreTranslatedAndSearched() {
		final TagsInput input = TagsInput.create().suggestions(List.of(OK, CANCEL));
		final HeadlessUi ui = show(input);
		ui.click(input);
		ui.type("canc");
		assertTrue(input.isPopupOpen(), "the typed text is looked for in the text the row shows");
		final MultiSelectPopup popup = ui.find(MultiSelectPopup.class);
		assertEquals(List.of("Cancel"), rowLabels(popup));
		assertEquals(4, popup.getRows().get(0).matchLength());
	}

	@Test
	void theItemsOfASelectAreTranslated() {
		final Select<String> select = Select.create(OK, CANCEL);
		final HeadlessUi ui = show(select);
		select.requestFocus(FocusCause.KEYBOARD);
		ui.frame();
		ui.type("c");
		assertEquals(1, select.getSelectedIndex(), "C finds the item that shows Cancel");
		followsTheLanguage(ui, () -> labels(ui));
	}
}
