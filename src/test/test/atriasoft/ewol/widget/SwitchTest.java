/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Switch;
import org.atriasoft.ewol.widget.SwitchMark;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The switch: a click on it or its text, Space and Enter toggle it; CHANGE for the user only; the knob slides. */
class SwitchTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	private static HeadlessUi show(final Switch toggle) {
		return HeadlessUi.show(() -> Window.create("Switch").size(400, 200)
				.content(Column.of(toggle, Button.create("Other"))));
	}

	@Test
	void aClickOnTheTrackOrTheTextToggles() {
		final List<Boolean> events = new ArrayList<>();
		final Switch music = Switch.create("Music").onChange(events::add);
		final HeadlessUi ui = show(music);
		final SwitchMark mark = ui.find(SwitchMark.class);
		ui.click(mark);
		assertTrue(music.isChecked());
		assertTrue(mark.isFocused(), "a click gives the focus to the switch");
		ui.click(ui.find(Label.class, label -> "Music".equals(label.getText())));
		assertFalse(music.isChecked(), "a click on the text toggles too");
		assertEquals(List.of(true, false), events);
		ui.checkLayout();
	}

	@Test
	void spaceAndEnterToggleTheFocusedSwitch() {
		final List<Boolean> events = new ArrayList<>();
		final Switch music = Switch.create("Music").onChange(events::add);
		final HeadlessUi ui = show(music);
		ui.find(SwitchMark.class).requestFocus();
		ui.frame();
		ui.press("space");
		assertTrue(music.isChecked());
		ui.press("enter");
		assertFalse(music.isChecked());
		ui.press("ctrl+space");
		assertFalse(music.isChecked(), "a key with Control is a shortcut, not the switch's");
		assertEquals(List.of(true, false), events);
	}

	@Test
	void theSwitchIsATabStop() {
		final Switch music = Switch.create("Music");
		final HeadlessUi ui = show(music);
		final Button other = ui.button("Other");
		other.requestFocus();
		ui.frame();
		ui.press("shift+tab");
		assertTrue(ui.getFocusedWidget() instanceof SwitchMark, "Shift+Tab reaches the switch");
	}

	@Test
	void theSettersNeverEmit() {
		final List<Boolean> events = new ArrayList<>();
		final Switch music = Switch.create("Music").checked(true).onChange(events::add);
		assertTrue(music.isChecked());
		music.setChecked(false);
		music.toggle();
		assertTrue(music.isChecked());
		assertTrue(events.isEmpty());
	}

	@Test
	void aDisabledSwitchStaysAsItIs() {
		final List<Boolean> events = new ArrayList<>();
		final Switch music = Switch.create("Music").onChange(events::add);
		final HeadlessUi ui = show(music);
		music.setDisabled(true);
		ui.frame();
		final SwitchMark mark = ui.find(SwitchMark.class);
		assertTrue(mark.isDisabled(), "the track follows its switch");
		assertThrows(AssertionError.class, () -> ui.click(mark), "no click on a disabled switch");
		assertFalse(music.isChecked());
		assertTrue(events.isEmpty());
	}

	@Test
	void theTextFollowsTheLanguage() {
		final Switch toggle = Switch.create("_T{ewol.common.cancel}");
		final HeadlessUi ui = show(toggle);
		assertNotNull(ui.find(Label.class, label -> "Cancel".equals(label.getDisplayedText())));
		ETranslate.setLanguage("FR");
		ui.frame();
		assertNotNull(ui.find(Label.class, label -> "Annuler".equals(label.getDisplayedText())));
		assertEquals("_T{ewol.common.cancel}", toggle.getText());
		toggle.setText("");
		ui.frame();
		ui.checkLayout();
	}

	@Test
	void theKnobSlidesWhenTheUserTogglesAndJumpsForTheCode() {
		final AtomicLong clock = new AtomicLong(1_000_000_000L);
		final Switch music = Switch.create("Music");
		final HeadlessUi ui = show(music);
		final SwitchMark mark = ui.find(SwitchMark.class);
		try {
			ThemeManager.setAnimations(true);
			ThemeManager.setAnimationClock(clock::get);
			mark.requestFocus();
			ui.frame();
			ui.press("space");
			assertTrue(mark.isSliding(), "the user's toggle slides the knob");
			clock.addAndGet(1_000_000_000L);
			ui.frame();
			ui.frame();
			assertFalse(mark.isSliding(), "in place at the end");
			music.setChecked(false);
			assertFalse(mark.isSliding(), "the code's change jumps");
			ThemeManager.setAnimations(false);
			ui.press("space");
			assertFalse(mark.isSliding(), "no slide when the animations are off");
			assertTrue(music.isChecked());
		} finally {
			ThemeManager.setAnimations(false);
			ThemeManager.setAnimationClock(null);
		}
	}
}
