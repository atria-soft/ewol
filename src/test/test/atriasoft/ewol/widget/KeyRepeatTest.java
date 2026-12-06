package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.TextArea;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * A held key, as gale sends it: one {@code down}, a {@code downRepeat} for each auto-repeat, one {@code up}. Editing
 * and moving repeat (Backspace in a field), acting does not (Enter on a button, the Enter that submits a field).
 */
class KeyRepeatTest {
	private Window window;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.window = new Window();
		EwolTestContext.setCurrentWindow(this.window);
	}

	private static void character(final char typed, final KeyStatus status) {
		Ewol.getContext().onKeyboard(new KeySpecial(), KeyKeyboard.CHARACTER, typed, status);
	}

	private static void move(final KeyKeyboard key, final KeyStatus status) {
		Ewol.getContext().onKeyboard(new KeySpecial(), key, null, status);
	}

	/** Holds a character key: one down, some repeats, one up. */
	private static void hold(final char typed, final int repeats) {
		character(typed, KeyStatus.down);
		for (int iii = 0; iii < repeats; iii++) {
			character(typed, KeyStatus.downRepeat);
		}
		character(typed, KeyStatus.up);
	}

	@Test
	void aHeldBackspaceDeletesOneCharacterPerRepeat() {
		final TextField field = TextField.create().text("abcdef");
		this.window.setContent(Column.of(field));
		field.requestFocus();
		move(KeyKeyboard.END, KeyStatus.down);
		move(KeyKeyboard.END, KeyStatus.up);
		hold((char) 0x08, 3);
		assertEquals("ab", field.getText(), "the press and its three repeats");
	}

	@Test
	void aHeldLetterTypesOnePerRepeat() {
		final TextField field = TextField.create();
		this.window.setContent(Column.of(field));
		field.requestFocus();
		hold('x', 2);
		assertEquals("xxx", field.getText());
	}

	@Test
	void aHeldArrowMovesOncePerRepeat() {
		final TextField field = TextField.create().text("abcdef");
		this.window.setContent(Column.of(field));
		field.requestFocus();
		move(KeyKeyboard.END, KeyStatus.down);
		move(KeyKeyboard.END, KeyStatus.up);
		move(KeyKeyboard.LEFT, KeyStatus.down);
		move(KeyKeyboard.LEFT, KeyStatus.downRepeat);
		move(KeyKeyboard.LEFT, KeyStatus.up);
		character('_', KeyStatus.down);
		character('_', KeyStatus.up);
		assertEquals("abcd_ef", field.getText());
	}

	@Test
	void aHeldEnterActivatesAButtonOnce() {
		final List<String> clicks = new ArrayList<>();
		final Button button = Button.create("go", () -> clicks.add("click"));
		this.window.setContent(Column.of(button));
		button.requestFocus();
		hold('\n', 4);
		assertEquals(List.of("click"), clicks);
		hold('\n', 0);
		assertEquals(List.of("click", "click"), clicks, "a new press acts again");
	}

	@Test
	void aHeldEnterSubmitsAFieldOnce() {
		final List<String> submits = new ArrayList<>();
		final TextField field = TextField.create().text("abc");
		field.onSubmit(submits::add);
		this.window.setContent(Column.of(field));
		field.requestFocus();
		hold('\n', 3);
		assertEquals(List.of("abc"), submits);
		assertEquals("abc", field.getText());
	}

	@Test
	void aHeldEnterInATextAreaInsertsOneLinePerRepeat() {
		final TextArea area = TextArea.create();
		this.window.setContent(Column.of(area));
		area.requestFocus();
		hold('\n', 2);
		assertEquals("\n\n\n", area.getText());
	}
}
