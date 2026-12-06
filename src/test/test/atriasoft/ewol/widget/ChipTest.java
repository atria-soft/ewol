/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Chip;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.UserInput;

/** The chip: a tag with a text and an optional cross; selectable; keys; events for the user only. */
class ChipTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	private static HeadlessUi show(final Chip chip) {
		return HeadlessUi.show(() -> Window.create("Chip").size(400, 200)
				.content(Column.of(chip, Button.create("Other"))));
	}

	@Test
	void aClickOnASelectableChipTogglesItAndEmitsForTheUser() {
		final List<Boolean> events = new ArrayList<>();
		final Chip chip = Chip.create("Java").selectable(true).onChange(events::add);
		final HeadlessUi ui = show(chip);
		ui.click(chip);
		assertTrue(chip.isChecked());
		assertTrue(chip.isFocused(), "a click gives the focus to a selectable chip");
		ui.click(chip);
		assertFalse(chip.isChecked());
		assertEquals(List.of(true, false), events);
		ui.checkLayout();
	}

	@Test
	void theCodeNeverEmits() {
		final List<Boolean> events = new ArrayList<>();
		final List<String> removed = new ArrayList<>();
		final Chip chip = Chip.create("Java").selectable(true).removable(true).onChange(events::add)
				.onRemove(() -> removed.add("x"));
		show(chip);
		chip.setChecked(true);
		chip.toggle();
		chip.checked(true);
		chip.text("Kotlin").selectable(true).removable(true);
		assertTrue(events.isEmpty(), "setters and toggle() are silent");
		assertTrue(removed.isEmpty());
		assertEquals("Kotlin", chip.getText());
	}

	@Test
	void aChipThatIsNotSelectableIgnoresClicksAndSpace() {
		final List<Boolean> events = new ArrayList<>();
		final Chip chip = Chip.create("Tag").onChange(events::add);
		final HeadlessUi ui = show(chip);
		ui.click(chip);
		assertFalse(chip.isChecked());
		assertTrue(events.isEmpty());
		assertFalse(chip.isFocusable(), "neither selectable nor removable: no tab stop");
		assertFalse(chip.isTabStop());
	}

	@Test
	void spaceAndEnterToggleAndDeleteRemoves() {
		final List<Boolean> events = new ArrayList<>();
		final List<String> removed = new ArrayList<>();
		final Chip chip = Chip.create("Java").selectable(true).removable(true).onChange(events::add)
				.onRemove(() -> removed.add("x"));
		final HeadlessUi ui = show(chip);
		assertTrue(chip.isTabStop());
		chip.requestFocus();
		ui.frame();
		ui.press("space");
		assertTrue(chip.isChecked());
		ui.press("enter");
		assertFalse(chip.isChecked());
		ui.press("ctrl+space");
		assertFalse(chip.isChecked(), "a key with Control is a shortcut, not the chip's");
		assertEquals(List.of(true, false), events);
		ui.press("delete");
		assertEquals(1, removed.size());
		ui.press("backspace");
		assertEquals(2, removed.size());
		assertEquals(1, ui.findAll(Chip.class).size(), "the chip never removes itself: the application decides");
	}

	@Test
	void aRemovableChipIsATabStopEvenIfNotSelectable() {
		final Chip chip = Chip.create("Tag").removable(true);
		final HeadlessUi ui = show(chip);
		assertTrue(chip.isTabStop());
		final Button other = ui.button("Other");
		other.requestFocus();
		ui.frame();
		ui.press("shift+tab");
		assertTrue(ui.getFocusedWidget() == chip, "Shift+Tab reaches the chip");
		chip.setRemovable(false);
		assertFalse(chip.isTabStop());
	}

	@Test
	void theCrossRemoves() {
		final List<String> removed = new ArrayList<>();
		final Chip chip = Chip.create("Java").removable(true).onRemove(() -> removed.add("x"));
		final HeadlessUi ui = show(chip);
		final Icon cross = ui.find(Icon.class);
		assertTrue(cross.isVisible());
		ui.click(cross);
		assertEquals(1, removed.size());
		assertFalse(chip.isChecked());
		ui.checkLayout();
	}

	@Test
	void theCrossIsHiddenUntilRemovable() {
		final Chip chip = Chip.create("Java");
		final HeadlessUi ui = show(chip);
		assertTrue(ui.findAll(Icon.class).isEmpty(), "no cross shown");
		chip.setRemovable(true);
		ui.frame();
		assertEquals(1, ui.findAll(Icon.class).size());
	}

	@Test
	void theCrossTooltipIsTranslated() {
		final Chip chip = Chip.create("Java").removable(true);
		show(chip);
		assertEquals("Remove", ETranslate.tr("ewol.chip.remove"));
		final Icon cross = HeadlessUi.show(() -> Window.create("Chip").size(400, 200).content(chip)).find(Icon.class);
		assertEquals("_T{ewol.chip.remove}", cross.getTooltip());
		ETranslate.setLanguage("FR");
		assertEquals("Retirer", ETranslate.tr("ewol.chip.remove"));
	}

	@Test
	void theTextCanBeTranslated() {
		final Chip chip = Chip.create("_T{ewol.common.cancel}");
		final HeadlessUi ui = show(chip);
		assertNotNull(ui.find(Label.class, label -> "Cancel".equals(label.getDisplayedText())));
		ETranslate.setLanguage("FR");
		ui.frame();
		assertNotNull(ui.find(Label.class, label -> "Annuler".equals(label.getDisplayedText())));
	}

	@Test
	void aDisabledChipDoesNothing() {
		final List<Boolean> events = new ArrayList<>();
		final List<String> removed = new ArrayList<>();
		final Chip chip = Chip.create("Java").selectable(true).removable(true).onChange(events::add)
				.onRemove(() -> removed.add("x"));
		chip.setDisabled(true);
		final HeadlessUi ui = show(chip);
		UserInput.click(chip);
		UserInput.click(ui.find(Icon.class));
		chip.requestFocus();
		ui.press("space");
		ui.press("delete");
		assertTrue(events.isEmpty());
		assertTrue(removed.isEmpty());
	}
}
